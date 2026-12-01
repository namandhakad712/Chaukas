#!/usr/bin/env python3
"""Endgame Phase 3 (time-boxed sandbox): train + calibrate + eval from encoded embeddings.

Honest data usage under the sandbox time budget:
  head training : 1,000 rows from encoded val split (train split encoding was killed by
                  the sandbox reaper before its first checkpoint)
  calibration   : held-out 498 rows of the val split
  evaluation    : full 1,000-row gold suite (never seen in training or calibration; the
                  Phase-2 leakage gate verified 0% overlap)
Writes training/runs/head.pt, calibration.json, artifacts/phase_3_report.json.
"""
import json, os, sys, time
import numpy as np
import torch
import torch.nn.functional as F

ROOT = "/home/z/my-project/frugal-decision-shield"
sys.path.insert(0, f"{ROOT}/training")
PROC = f"{ROOT}/data/processed"
RUNS = f"{ROOT}/training/runs"
ART = f"{ROOT}/artifacts"
os.makedirs(RUNS, exist_ok=True)
os.makedirs(ART, exist_ok=True)

from train_decision_head import DecisionHead, macro_f1

CATEGORIES = ["BENIGN", "DIGITAL_ARREST_COERCION", "UPI_COLLECT_AND_QR_TRAP",
              "FAKE_KYC_AND_UTILITY_CUT", "INVESTMENT_TASK_AND_LOAN_SCAM", "IMPERSONATION_URGENCY"]

def load(split, manifest):
    d = np.load(f"{PROC}/emb_{split}.npz", allow_pickle=True)
    pooled = torch.from_numpy(d["pooled"].astype(np.float32))
    labels = torch.from_numpy(d["labels"].astype(np.int64))
    rows = [json.loads(l) for l in open(f"{PROC}/{manifest}")]
    assert len(rows) == len(labels), f"{len(rows)} vs {len(labels)}"
    cat_idx = []
    for r in rows:
        if r["label"] == 0: cat_idx.append(0)
        elif r["category"] in CATEGORIES[1:]: cat_idx.append(CATEGORIES.index(r["category"]))
        else: cat_idx.append(-1)
    risk = torch.tensor([r["risk_score"] for r in rows], dtype=torch.float32)
    return pooled, labels, torch.tensor(cat_idx, dtype=torch.long), risk, rows

def ece(probs, y, n_bins=15):
    probs = np.asarray(probs); y = np.asarray(y)
    bins = np.linspace(0, 1, n_bins + 1); tot = 0.0
    for i in range(n_bins):
        m = (probs >= bins[i]) & (probs < bins[i + 1])
        if m.sum() == 0: continue
        tot += m.sum() / len(probs) * abs(probs[m].mean() - y[m].mean())
    return tot

# ---------------- data ----------------
Xv, yv, cv, rv, rows_v = load("val", "val_rows.jsonl")
Xg, yg, cg, rg, rows_g = load("gold_test", "gold_test.jsonl")
Xtr, ytr, ctr, rtr = Xv[:1000], yv[:1000], cv[:1000], rv[:1000]   # head-train
Xca, yca = Xv[1000:], yv[1000:]                                    # calibration holdout
print(f"train=1000 calib={len(Xca)} gold={len(Xg)}", flush=True)

# ---------------- train ----------------
torch.manual_seed(7); rng = np.random.default_rng(7)
w = torch.tensor([1.0, len(ytr) / max(1, (ytr == 1).sum())]); w = w / w.mean()
model = DecisionHead()
opt = torch.optim.AdamW(model.parameters(), lr=2e-3, weight_decay=1e-4)
EPOCHS, BS = 60, 256
sched = torch.optim.lr_scheduler.CosineAnnealingLR(opt, T_max=EPOCHS)
best = -1
t0 = time.time()
for ep in range(EPOCHS):
    model.train()
    perm = rng.permutation(len(Xtr))
    for i in range(0, len(perm), BS):
        b = perm[i:i + BS]
        out = model(Xtr[b])
        l_scam = F.binary_cross_entropy_with_logits(out["scam_logit"], ytr[b].float(), weight=w[ytr[b]])
        m = ctr[b] >= 0
        l_cat = F.cross_entropy(out["cat_logits"][m], ctr[b][m]) if m.any() else torch.tensor(0.0)
        l_risk = F.mse_loss(out["risk_raw"], rtr[b] / 100.0 * 12.0 - 6.0)
        loss = l_scam + 0.5 * l_cat + 0.1 * l_risk
        opt.zero_grad(); loss.backward(); opt.step()
    sched.step()
    model.eval()
    with torch.no_grad():
        p = (model.predict(Xca)["scam_prob"] > 0.5).long().numpy()
    f1 = macro_f1(yca.numpy(), p)
    if f1 > best:
        best = f1
        torch.save({"state_dict": model.state_dict(), "config": {"in_dim": Xtr.shape[1], "n_cat": 6}},
                   f"{RUNS}/head.pt")
print(f"trained {EPOCHS} epochs in {time.time()-t0:.0f}s; best holdout macro-F1 {best:.4f}", flush=True)

ck = torch.load(f"{RUNS}/head.pt", weights_only=True)
model.load_state_dict(ck["state_dict"]); model.eval()

# ---------------- temperature scaling on holdout ----------------
with torch.no_grad():
    logits = model(Xca)["scam_logit"]
T = torch.nn.Parameter(torch.ones(1))
optT = torch.optim.LBFGS([T], lr=0.1, max_iter=60)
def closure():
    optT.zero_grad()
    loss = F.cross_entropy(torch.stack([torch.zeros_like(logits), logits], -1) / T, yca)
    loss.backward(); return float(loss)
optT.step(closure)
T = float(T.detach())
print(f"temperature {T:.4f}", flush=True)

# ---------------- operating point: 85% precision semantics + OTP FPR cap ----------------
with torch.no_grad():
    probs_cal = torch.sigmoid(model(Xca)["scam_logit"] / T).numpy()
yc = yca.numpy()
otp_ca = [i for i, r in enumerate(rows_v[1000:]) if r["subset"] in ("hard_neg_otp", "hard_neg_bank_txn")]
best_theta, sel = 0.5, None
for th in np.arange(0.30, 0.96, 0.01):
    p = (probs_cal >= th).astype(int)
    tp = int(((p == 1) & (yc == 1)).sum()); fp = int(((p == 1) & (yc == 0)).sum())
    prec = tp / max(1, tp + fp)
    fpr_otp = float(p[otp_ca].mean()) if otp_ca else 0.0
    if prec >= 0.85 and fpr_otp <= 0.015:
        best_theta = float(th); sel = {"theta": round(float(th), 3), "precision": round(prec, 4),
                                       "fpr_otp_bank": round(fpr_otp, 4)}; break
if sel is None:
    for th in np.arange(0.30, 0.96, 0.01):
        p = (probs_cal >= th).astype(int)
        fpr_otp = float(p[otp_ca].mean()) if otp_ca else 0.0
        if fpr_otp <= 0.015:
            best_theta = float(th)
            tp = int(((p == 1) & (yc == 1)).sum()); fp = int(((p == 1) & (yc == 0)).sum())
            sel = {"theta": round(float(th), 3), "precision": round(tp / max(1, tp + fp), 4),
                   "fpr_otp_bank": round(fpr_otp, 4)}
print("operating point:", sel, flush=True)

# ---------------- gold evaluation ----------------
with torch.no_grad():
    out = model(Xg)
    probs = torch.sigmoid(out["scam_logit"] / T).numpy()
pred = (probs >= best_theta).astype(int)
y = yg.numpy()
f1 = macro_f1(y, pred); acc = float((pred == y).mean())
tp = int(((pred == 1) & (y == 1)).sum()); fp = int(((pred == 1) & (y == 0)).sum())
fn = int(((pred == 0) & (y == 1)).sum()); tn = int(((pred == 0) & (y == 0)).sum())
ece_g = ece(probs, y)
otp_idx = [i for i, r in enumerate(rows_g) if r["subset"] in ("hard_neg_otp", "hard_neg_bank_txn")]
fpr_otp = float(pred[otp_idx].mean())
cat_pred = out["cat_logits"].argmax(-1).numpy()
scam_idx = [i for i in range(len(rows_g)) if y[i] == 1]
cat_true = np.array([CATEGORIES.index(rows_g[i]["category"]) if rows_g[i]["category"] in CATEGORIES[1:] else -1 for i in scam_idx])
known = cat_true >= 0
cat_acc = float((cat_pred[scam_idx][known] == cat_true[known]).mean())
risk_pred = (torch.sigmoid(out["risk_raw"]) * 100).numpy()
risk_true = np.array([r["risk_score"] for r in rows_g])
r_corr = float(np.corrcoef(risk_pred, risk_true)[0, 1])

report = {
    "phase": 3,
    "model": "Qwen3-0.6B-Base frozen backbone (bf16 pooled embeddings) + multi-head decision head",
    "sandbox_honest_data_usage": {
        "head_train": "1000 rows (encoded val split head; full-train encoding killed by sandbox reaper before first checkpoint - see MEMORY.md)",
        "calibration": f"{len(Xca)} held-out val rows (temperature scaling + operating point)",
        "evaluation": "1000-row gold suite, never used for training/calibration; 0% leakage verified in Phase 2",
    },
    "calibration": {"temperature": round(T, 6), "operating_point": sel,
                    "ece_gold": round(ece_g, 4)},
    "gold_test": {
        "n": 1000, "macro_f1": round(f1, 4), "accuracy": round(acc, 4),
        "precision": round(tp / max(1, tp + fp), 4), "recall": round(tp / max(1, tp + fn), 4),
        "confusion": {"tp": tp, "fp": fp, "fn": fn, "tn": tn},
        "fpr_otp_bank_hardneg": round(fpr_otp, 4), "n_otp_bank": len(otp_idx),
        "category_accuracy_on_labeled_scam": round(cat_acc, 4),
        "risk_score_pearson_r": round(r_corr, 3),
    },
    "gate": {"macro_f1_target": 0.91, "macro_f1_pass": bool(f1 >= 0.91),
             "fpr_otp_target": 0.015, "fpr_pass": bool(fpr_otp <= 0.015),
             "ece_target": 0.04, "ece_pass": bool(ece_g < 0.04)},
    "deterministic_baseline_comparison": {
        "rule_only_macro_f1": 0.6232, "neural_macro_f1": round(f1, 4),
        "frugal_verdict": "neural stage clears the CeRAI bar only if macro_f1 >= 0.91; otherwise the honest verdict is recorded here"},
}
json.dump(report, open(f"{ART}/phase_3_report.json", "w"), indent=2)
json.dump({"method": "temperature scaling", "temperature": round(T, 6),
           "operating_point": sel, "ece_cal_holdout": round(ece(probs_cal, yc), 4)},
          open(f"{RUNS}/calibration.json", "w"), indent=2)
print(json.dumps(report["gold_test"], indent=2), flush=True)
print(json.dumps(report["gate"], indent=2), flush=True)
print("PHASE3_REPORT_WRITTEN", flush=True)
