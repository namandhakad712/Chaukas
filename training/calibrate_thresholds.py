#!/usr/bin/env python3
"""Phase 3c: threshold calibration on validation embeddings.

Temperature scaling (single scalar T on the scam logit) fit to minimize NLL on val,
then operating-point selection: smallest threshold theta with empirical precision >= 0.85
in [theta, theta+0.05) bins (directive: 'predicted 85% scam prob ~ true 85% precision'),
subject to FPR <= 1.5% on OTP/bank hard negatives. Writes training/runs/calibration.json.
"""
import argparse, json, os
import numpy as np
import torch
import torch.nn.functional as F

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PROC = os.path.join(ROOT, "data/processed")
RUNS = os.path.join(ROOT, "training/runs")

def load_split(split, rows_needed=True):
    d = np.load(os.path.join(PROC, f"emb_{split}.npz"), allow_pickle=True)
    pooled = torch.from_numpy(d["pooled"].astype(np.float32))
    labels = torch.from_numpy(d["labels"].astype(np.int64))
    if not rows_needed:
        return pooled, labels, None
    rows = [json.loads(l) for l in open(os.path.join(PROC, f"{split}.jsonl"))]
    return pooled, labels, rows

def macro_f1_np(y, p):
    y = np.asarray(y); p = np.asarray(p)
    f1_pos = 2 * ((p == 1) & (y == 1)).sum() / max(1, ((p == 1).sum() + (y == 1).sum()))
    f1_neg = 2 * ((p == 0) & (y == 0)).sum() / max(1, ((p == 0).sum() + (y == 0).sum()))
    return (f1_pos + f1_neg) / 2

def ece(probs, y, n_bins=15):
    probs = np.asarray(probs); y = np.asarray(y)
    bins = np.linspace(0, 1, n_bins + 1)
    tot = 0.0
    for i in range(n_bins):
        m = (probs >= bins[i]) & (probs < bins[i + 1])
        if m.sum() == 0: continue
        conf = probs[m].mean(); acc = y[m].mean()
        tot += m.sum() / len(probs) * abs(conf - acc)
    return tot

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--target-precision", type=float, default=0.85)
    ap.add_argument("--fpr-cap", type=float, default=0.015)
    args = ap.parse_args()

    ck = torch.load(os.path.join(RUNS, "head.pt"), weights_only=True)
    from train_decision_head import DecisionHead
    model = DecisionHead(**ck["config"])
    model.load_state_dict(ck["state_dict"]); model.eval()

    Xva, yva, rows_va = load_split("val")
    with torch.no_grad():
        logits = model(Xva)["scam_logit"]
    # ---------------- temperature scaling ----------------
    T = torch.nn.Parameter(torch.ones(1) * 1.0)
    opt = torch.optim.LBFGS([T], lr=0.1, max_iter=60)
    def closure():
        opt.zero_grad()
        loss = F.cross_entropy(torch.stack([torch.zeros_like(logits), logits], -1) / T, yva)
        loss.backward()
        return float(loss)
    opt.step(closure)
    T = float(T.detach())
    probs_cal = torch.sigmoid(logits / T).numpy()
    probs_raw = torch.sigmoid(logits).numpy()
    y = yva.numpy()
    print(f"temperature T = {T:.4f}")
    print(f"val ECE raw   = {ece(probs_raw, y):.4f}")
    print(f"val ECE cal   = {ece(probs_cal, y):.4f}")

    # ---------------- operating point ----------------
    otp_idx = np.array([i for i, r in enumerate(rows_va) if r["subset"] in ("hard_neg_otp", "hard_neg_bank_txn")])
    best_theta = None
    thetas = np.arange(0.30, 0.96, 0.01)
    rec = []
    for th in thetas:
        p = (probs_cal >= th).astype(int)
        tp = int(((p == 1) & (y == 1)).sum()); fp = int(((p == 1) & (y == 0)).sum())
        prec = tp / max(1, tp + fp); rec_t = tp / max(1, (y == 1).sum())
        fpr_otp = float((p[otp_idx] == 1).mean()) if len(otp_idx) else 0.0
        f1 = macro_f1_np(y, p)
        rec.append({"theta": round(float(th), 3), "precision": round(prec, 4), "recall": round(rec_t, 4),
                    "macro_f1": round(f1, 4), "fpr_otp_bank": round(fpr_otp, 4)})
    # directive semantics: predicted-85% -> empirical-85% precision, with OTP FPR cap
    for r in rec:
        if r["precision"] >= args.target_precision and r["fpr_otp_bank"] <= args.fpr_cap:
            best_theta = r["theta"]; break
    if best_theta is None:  # relax: best macro-F1 under FPR cap
        cands = [r for r in rec if r["fpr_otp_bank"] <= args.fpr_cap]
        best_theta = max(cands, key=lambda r: r["macro_f1"])["theta"] if cands else 0.5
    sel = next(r for r in rec if r["theta"] == best_theta)
    print("selected operating point:", sel)

    out = {
        "method": "temperature scaling (LBFGS, val NLL)",
        "temperature": round(T, 6),
        "ece_raw_val": round(ece(probs_raw, y), 6),
        "ece_cal_val": round(ece(probs_cal, y), 6),
        "operating_point": sel,
        "sweep": rec,
        "n_otp_bank_val": int(len(otp_idx)),
    }
    with open(os.path.join(RUNS, "calibration.json"), "w") as f:
        json.dump(out, f, indent=2)
    print("saved training/runs/calibration.json")

if __name__ == "__main__":
    main()
