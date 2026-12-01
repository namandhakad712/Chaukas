#!/usr/bin/env python3
"""Phase 3d: FP16 baseline evaluation on the gold suite (runs from cached embeddings or live model).

Reports: Macro-F1, FPR on OTP/bank hard negatives, ECE, category accuracy, per-category P/R,
and single-message CPU latency via the full live model (tokenize -> pooled -> head).
Writes artifacts/phase_3_report.json.
"""
import argparse, json, os, sys, time
import numpy as np
import torch

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(ROOT, "training"))
PROC = os.path.join(ROOT, "data/processed")
RUNS = os.path.join(ROOT, "training/runs")
ART = os.path.join(ROOT, "artifacts")

CATEGORIES = ["BENIGN", "DIGITAL_ARREST_COERCION", "UPI_COLLECT_AND_QR_TRAP",
              "FAKE_KYC_AND_UTILITY_CUT", "INVESTMENT_TASK_AND_LOAN_SCAM", "IMPERSONATION_URGENCY"]

def ece(probs, y, n_bins=15):
    probs = np.asarray(probs); y = np.asarray(y)
    bins = np.linspace(0, 1, n_bins + 1)
    tot = 0.0
    for i in range(n_bins):
        m = (probs >= bins[i]) & (probs < bins[i + 1])
        if m.sum() == 0: continue
        tot += m.sum() / len(probs) * abs(probs[m].mean() - y[m].mean())
    return tot

def macro_f1_np(y, p):
    f1_pos = 2 * ((p == 1) & (y == 1)).sum() / max(1, ((p == 1).sum() + (y == 1).sum()))
    f1_neg = 2 * ((p == 0) & (y == 0)).sum() / max(1, ((p == 0).sum() + (y == 0).sum()))
    return (f1_pos + f1_neg) / 2

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--latency", action="store_true", help="measure live-model latency on 2-vCPU CPU")
    args = ap.parse_args()

    ck = torch.load(os.path.join(RUNS, "head.pt"), weights_only=True)
    from train_decision_head import DecisionHead
    model = DecisionHead(**ck["config"])
    model.load_state_dict(ck["state_dict"]); model.eval()
    cal = json.load(open(os.path.join(RUNS, "calibration.json")))
    T = cal["temperature"]; theta = cal["operating_point"]["theta"]

    d = np.load(os.path.join(PROC, "emb_gold_test.npz"), allow_pickle=True)
    X = torch.from_numpy(d["pooled"].astype(np.float32))
    y = d["labels"].astype(int)
    rows = [json.loads(l) for l in open(os.path.join(PROC, "gold_test.jsonl"))]
    assert len(rows) == len(y)

    with torch.no_grad():
        out = model(X)
        probs = torch.sigmoid(out["scam_logit"] / T).numpy()
    pred = (probs >= theta).astype(int)

    # ---- binary metrics ----
    macro_f1 = macro_f1_np(y, pred)
    acc = float((pred == y).mean())
    tp = int(((pred == 1) & (y == 1)).sum()); fp = int(((pred == 1) & (y == 0)).sum())
    fn = int(((pred == 0) & (y == 1)).sum()); tn = int(((pred == 0) & (y == 0)).sum())
    prec = tp / max(1, tp + fp); rec = tp / max(1, tp + fn)
    ece_v = ece(probs, y)

    # ---- FPR on OTP / bank hard negatives (the FPR-critical subset) ----
    otp_idx = [i for i, r in enumerate(rows) if r["subset"] in ("hard_neg_otp", "hard_neg_bank_txn")]
    fpr_otp = float(pred[otp_idx].mean()) if otp_idx else None

    # ---- category metrics (scam rows only, predicted category among 5 taxonomies) ----
    cat_pred = out["cat_logits"].argmax(-1).numpy()
    scam_idx = [i for i in range(len(rows)) if y[i] == 1]
    cat_true = []
    for i in scam_idx:
        c = rows[i]["category"]
        cat_true.append(CATEGORIES.index(c) if c in CATEGORIES[1:] else -1)
    cat_true = np.array(cat_true); cat_pred_s = cat_pred[scam_idx]
    known = cat_true >= 0
    cat_acc = float((cat_pred_s[known] == cat_true[known]).mean()) if known.any() else None
    per_cat = {}
    for ci, cname in enumerate(CATEGORIES[1:], start=1):
        m = cat_true == ci
        if m.sum():
            p = cat_pred_s[m]
            cat_prec = float((p == ci).mean())
            pred_as = int((cat_pred_s == ci).sum())
            hit = int((p == ci).sum())
            cat_rec = hit / max(1, pred_as)
            per_cat[cname] = {"support": int(m.sum()), "precision": round(cat_prec, 4), "recall_of_predictions": round(cat_rec, 4)}

    # ---- risk correlation ----
    risk_pred = (torch.sigmoid(out["risk_raw"]) * 100).numpy()
    risk_true = np.array([r["risk_score"] for r in rows])
    r_corr = float(np.corrcoef(risk_pred, risk_true)[0, 1]) if len(risk_pred) > 2 else None

    # ---- latency (live full pipeline, single message, batch=1) ----
    latency = None
    if args.latency:
        from transformers import AutoModel, AutoTokenizer
        base = os.path.join(ROOT, "data/raw/models/qwen3-0.6b-base")
        tok = AutoTokenizer.from_pretrained(base)
        if tok.pad_token is None: tok.pad_token = tok.eos_token
        bb = AutoModel.from_pretrained(base, dtype=torch.bfloat16); bb.eval()
        import random
        rnd = random.Random(0)
        sample_idx = rnd.sample(range(len(rows)), 60)
        ts = []
        with torch.no_grad():
            for i in sample_idx:  # warmup 5
                enc = tok(rows[i]["text"], return_tensors="pt", truncation=True, max_length=256)
                h = bb(input_ids=enc["input_ids"], attention_mask=enc["attention_mask"]).last_hidden_state
                pooled = h.mean(1).to(torch.float32)
                _ = model(pooled)
        for i in sample_idx:
            t0 = time.perf_counter()
            enc = tok(rows[i]["text"], return_tensors="pt", truncation=True, max_length=256)
            h = bb(input_ids=enc["input_ids"], attention_mask=enc["attention_mask"]).last_hidden_state
            pooled = h.mean(1).to(torch.float32)
            _ = model(pooled)
            ts.append((time.perf_counter() - t0) * 1000)
        latency = {"p50_ms": round(float(np.percentile(ts, 50)), 1), "p95_ms": round(float(np.percentile(ts, 95)), 1),
                   "mean_ms": round(float(np.mean(ts)), 1), "note": "2-vCPU x86_64 sandbox CPU, live bf16 model, b=1"}

    report = {
        "phase": 3,
        "model": "Qwen3-0.6B-Base frozen backbone + multi-head decision head (fp32 head on bf16 pooled)",
        "calibration": {"temperature": T, "theta": theta, "ece_gold": round(ece_v, 4), "ece_val": cal["ece_cal_val"]},
        "gold_test": {
            "n": len(rows),
            "macro_f1": round(macro_f1, 4), "accuracy": round(acc, 4),
            "precision": round(prec, 4), "recall": round(rec, 4),
            "confusion": {"tp": tp, "fp": fp, "fn": fn, "tn": tn},
            "fpr_otp_bank_hardneg": None if fpr_otp is None else round(fpr_otp, 4),
            "n_otp_bank": len(otp_idx),
            "category_accuracy_on_labeled_scam": None if cat_acc is None else round(cat_acc, 4),
            "per_category": per_cat,
            "risk_score_pearson_r": None if r_corr is None else round(r_corr, 3),
        },
        "latency": latency,
        "gate": {
            "macro_f1_target": 0.91, "macro_f1_pass": macro_f1 >= 0.91,
            "fpr_otp_target": 0.015,
            "fpr_pass": (fpr_otp is not None and fpr_otp <= 0.015),
            "ece_target": 0.04, "ece_pass": ece_v < 0.04,
        },
        "note": "CPU-only sandbox: latency measured on live bf16 model at batch=1 on 2 vCPU x86_64 (not ARM target; ARM numbers via Phase-5 harness on target-class hardware).",
    }
    os.makedirs(ART, exist_ok=True)
    with open(os.path.join(ART, "phase_3_report.json"), "w") as f:
        json.dump(report, f, indent=2)
    print(json.dumps({k: report[k] for k in ("calibration", "gold_test", "latency", "gate")}, indent=2))

if __name__ == "__main__":
    main()
