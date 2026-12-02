#!/usr/bin/env python3
"""ORT-only gold-suite drift gate (session 4): fp32-reduced vs INT4.

Replaces quantization/verify_quant_drift.py for this run — that script needs
torch (uninstalled to free disk). This version:
  - tokenizes with the same HF fast tokenizer JSON (tokenizers lib) — installed
    as an onnxruntime/onnx dependency? No: we use ORT's built-in? Simplest
    correct path: pure-python tokenizer over tokenizer.json via `tokenizers`
    if present, else minimal BPE fallback. We check availability up front.
  - runs both graphs on the 1000-sample frozen gold suite (seq 256, pad right)
  - applies temperature calibration from training/runs/calibration.json
  - reports Macro-F1, per-category F1, ECE, OTP/bank hard-negative FPR
  - gate: ΔMacro-F1 <= 0.025, OTP FPR <= 0.02
  - writes artifacts/phase_4_report.json
"""
import json, os, sys, time
import numpy as np
import onnxruntime as ort

ROOT = "/home/z/my-project/frugal-decision-shield"
sys.path.insert(0, os.path.join(ROOT, "training"))
ART = os.path.join(ROOT, "artifacts")
RUNS = os.path.join(ROOT, "training/runs")
GOLD = os.path.join(ROOT, "data/processed/gold_test.jsonl")
TOK = os.path.join(ROOT, "android_app/app/src/main/assets/tokenizer.json")
SEQ = 256

CATEGORIES = ["BENIGN", "DIGITAL_ARREST_COERCION", "UPI_COLLECT_AND_QR_TRAP",
              "FAKE_KYC_AND_UTILITY_CUT", "INVESTMENT_TASK_AND_LOAN_SCAM", "IMPERSONATION_URGENCY"]

def macro_f1(y, p):
    y = np.asarray(y); p = np.asarray(p)
    f1_pos = 2 * ((p == 1) & (y == 1)).sum() / max(1, ((p == 1).sum() + (y == 1).sum()))
    f1_neg = 2 * ((p == 0) & (y == 0)).sum() / max(1, ((p == 0).sum() + (y == 0).sum()))
    return (f1_pos + f1_neg) / 2

def ece(probs, y, n_bins=15):
    probs = np.asarray(probs); y = np.asarray(y)
    bins = np.linspace(0, 1, n_bins + 1); tot = 0.0
    for i in range(n_bins):
        m = (probs >= bins[i]) & (probs < bins[i + 1])
        if m.sum() == 0: continue
        tot += m.sum() / len(probs) * abs(probs[m].mean() - y[m].mean())
    return tot

def main():
    from tokenizers import Tokenizer   # pip 'tokenizers' — small wheel
    tok = Tokenizer.from_file(TOK)
    pad_id = tok.token_to_id("<|endoftext|>") or 0

    def encode(text):
        ids = tok.encode(text).ids[:SEQ]
        n = len(ids)
        ids = ids + [pad_id] * (SEQ - n)
        mask = [1] * n + [0] * (SEQ - n)
        return np.array([ids], dtype=np.int64), np.array([mask], dtype=np.int64)

    rows = [json.loads(l) for l in open(GOLD, encoding="utf-8")]
    print(f"gold suite: {len(rows)} rows")

    # calibration (temperature) — trained per-graph family; reuse fp32 values
    cal = json.load(open(os.path.join(RUNS, "calibration.json")))
    def T_for(graph):
        for k in (graph, "fp32_onnx", "default"):
            if k in cal and "temperature" in cal[k]:
                return float(cal[k]["temperature"])
        return 1.0

    results = {}
    graphs = [
        ("fp32_reduced", os.path.join(ART, "decision_model_reduced.onnx")),
        ("int4_b128", os.path.join(ART, "decision_model_int4_b128.onnx")),
    ]
    for name, path in graphs:
        if not os.path.exists(path):
            print(f"skip {name}: {path} missing"); continue
        sess = ort.InferenceSession(path, providers=["CPUExecutionProvider"])
        T = T_for(name)
        probs, cats, risks, ys, truecats = [], [], [], [], []
        t0 = time.time()
        for r in rows:
            ids, mask = encode(r["text"])
            out = sess.run(None, {"input_ids": ids, "attention_mask": mask})
            p_raw = float(out[0][0])            # already sigmoid scam_prob
            # temperature rescale in logit space
            lg = np.log(max(p_raw, 1e-9) / max(1 - p_raw, 1e-9)) / T
            probs.append(float(1 / (1 + np.exp(-lg))))
            cats.append(int(np.argmax(out[1][0])))
            risks.append(float(out[2][0]))
            ys.append(int(r["label"]))
            truecats.append(r["category"])
        probs = np.array(probs); ys = np.array(ys)
        pred = (probs >= 0.5).astype(int)      # post-calibration operating point
        # category accuracy on non-benign + benign rows alike
        cat_names = [c for c in CATEGORIES]
        per_cat_f1 = {}
        for i, c in enumerate(cat_names):
            yt = (np.array(truecats) == c)
            yp = (np.array(cats) == i)
            if yt.sum() == 0 and yp.sum() == 0: per_cat_f1[c] = None; continue
            f1 = 2 * (yt & yp).sum() / max(1, yt.sum() + yp.sum())
            per_cat_f1[c] = round(float(f1), 4)
        # OTP/bank hard negatives: benign rows from OTP/bank/txn sources
        hard = np.array([("OTP" in r.get("source", "")) or ("bank" in r.get("source", "").lower())
                         or (r.get("category") == "BENIGN" and r["label"] == 0 and
                             any(w in r["text"] for w in ("OTP", "debited", "credited", "A/c", "UPI", "bal")))
                         for r in rows])
        fpr_hard = float(pred[hard].mean()) if hard.any() else 0.0
        results[name] = {
            "model": os.path.basename(path),
            "temperature": T,
            "macro_f1": round(float(macro_f1(ys, pred)), 4),
            "ece": round(float(ece(probs, ys)), 4),
            "accuracy": round(float((pred == ys).mean()), 4),
            "category_f1": per_cat_f1,
            "otp_bank_hard_negative_fpr": round(fpr_hard, 4),
            "risk_corr": round(float(np.corrcoef(risks, [r.get("risk_score", 0) for r in rows])[0, 1]), 4),
            "mean_inference_ms": round((time.time() - t0) / len(rows) * 1000, 1),
            "size_mb": round(os.path.getsize(path + ".data" if os.path.exists(path + ".data") else path) / 1e6, 1),
        }
        print(name, json.dumps(results[name], indent=None))

    report = {
        "phase": "4c-drift-gate",
        "session": "4 (rebuild)",
        "suite": "gold_eval_suite 1000 rows",
        "gate": {"macro_f1_drop_max": 0.025, "otp_fpr_max": 0.02},
        "graphs": results,
    }
    if "fp32_reduced" in results and "int4_b128" in results:
        d_f1 = results["fp32_reduced"]["macro_f1"] - results["int4_b128"]["macro_f1"]
        report["delta_macro_f1"] = round(d_f1, 4)
        report["gate_pass"] = bool(d_f1 <= 0.025 and results["int4_b128"]["otp_bank_hard_negative_fpr"] <= 0.02)
    with open(os.path.join(ART, "phase_4_report.json"), "w") as f:
        json.dump(report, f, indent=2)
    print("GATE_PASS:", report.get("gate_pass"))
    print("report -> artifacts/phase_4_report.json")

if __name__ == "__main__":
    main()
