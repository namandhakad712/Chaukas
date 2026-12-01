#!/usr/bin/env python3
"""Phase 3b: train the multi-head decision head on cached backbone embeddings.

Heads (single forward pass at inference — one Linear stack over pooled 1024-d):
  scam_prob     Linear(1024,1)  -> sigmoid              (binary: is_scam)
  category      Linear(1024,6)  -> CE over 6 classes    (BENIGN + 5 taxonomies; OTHER_SCAM
                                                           mapped to a 7th logit internally)
  risk_score    Linear(1024,1)  -> sigmoid*100          (ordinal proxy, regressed to 0-100)

Training: class-weighted CE + aux CE + MSE; AdamW; early stop on val Macro-F1.
Writes: training/runs/head.pt, metrics.json
"""
import argparse, json, os, time
import numpy as np
import torch
import torch.nn as nn
import torch.nn.functional as F

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PROC = os.path.join(ROOT, "data/processed")
RUNS = os.path.join(ROOT, "training/runs")

CATEGORIES = ["BENIGN", "DIGITAL_ARREST_COERCION", "UPI_COLLECT_AND_QR_TRAP",
              "FAKE_KYC_AND_UTILITY_CUT", "INVESTMENT_TASK_AND_LOAN_SCAM", "IMPERSONATION_URGENCY"]

class DecisionHead(nn.Module):
    def __init__(self, in_dim=1024, n_cat=6, hidden=256, dropout=0.15):
        super().__init__()
        self.trunk = nn.Sequential(
            nn.Linear(in_dim, hidden), nn.LayerNorm(hidden), nn.GELU(), nn.Dropout(dropout),
        )
        self.scam_head = nn.Linear(hidden, 1)
        self.cat_head = nn.Linear(hidden, n_cat)
        self.risk_head = nn.Linear(hidden, 1)

    def forward(self, pooled):                      # pooled [B, in_dim] fp32
        z = self.trunk(pooled)
        return {
            "scam_logit": self.scam_head(z).squeeze(-1),
            "cat_logits": self.cat_head(z),          # [B, 6]
            "risk_raw": self.risk_head(z).squeeze(-1),
        }

    @torch.no_grad()
    def predict(self, pooled):
        out = self.forward(pooled)
        return {
            "scam_prob": torch.sigmoid(out["scam_logit"]),
            "cat_probs": torch.softmax(out["cat_logits"], dim=-1),
            "risk_score": torch.sigmoid(out["risk_raw"]) * 100.0,
        }

def load_split(split):
    d = np.load(os.path.join(PROC, f"emb_{split}.npz"), allow_pickle=True)
    pooled = torch.from_numpy(d["pooled"].astype(np.float32))
    labels = torch.from_numpy(d["labels"].astype(np.int64))
    rows = [json.loads(l) for l in open(os.path.join(PROC, f"{split}.jsonl"))]
    assert len(rows) == len(labels)
    # map category string -> 6-way index; OTHER_SCAM / anything unknown -> handled below
    cat_idx = []
    for r in rows:
        if r["label"] == 0:
            cat_idx.append(0)                        # BENIGN
        elif r["category"] in CATEGORIES[1:]:
            cat_idx.append(CATEGORIES.index(r["category"]))
        else:
            cat_idx.append(-1)                       # OTHER_SCAM -> ignored in CE
    cat_idx = torch.tensor(cat_idx, dtype=torch.long)
    risk = torch.tensor([r["risk_score"] for r in rows], dtype=torch.float32)
    return pooled, labels, cat_idx, risk, rows

def macro_f1(y, p):
    y = np.asarray(y); p = np.asarray(p)
    f1s = []
    for c in (0, 1):
        tp = ((p == c) & (y == c)).sum(); fp = ((p == c) & (y != c)).sum(); fn = ((p != c) & (y == c)).sum()
    # macro over the two binary classes
    f1_pos = 2 * ((p == 1) & (y == 1)).sum() / max(1, ((p == 1).sum() + (y == 1).sum()))
    f1_neg = 2 * ((p == 0) & (y == 0)).sum() / max(1, ((p == 0).sum() + (y == 0).sum()))
    return (f1_pos + f1_neg) / 2

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--epochs", type=int, default=40)
    ap.add_argument("--bs", type=int, default=512)
    ap.add_argument("--lr", type=float, default=2e-3)
    ap.add_argument("--wd", type=float, default=1e-4)
    ap.add_argument("--seed", type=int, default=7)
    args = ap.parse_args()
    torch.manual_seed(args.seed); rng = np.random.default_rng(args.seed)
    os.makedirs(RUNS, exist_ok=True)

    Xtr, ytr, ctr, rtr, rows_tr = load_split("train")
    Xva, yva, cva, rva, rows_va = load_split("val")
    print(f"train={len(Xtr)} val={len(Xva)} dim={Xtr.shape[1]}")

    # class weights (scam minority)
    w = torch.tensor([1.0, len(ytr) / max(1, (ytr == 1).sum())], dtype=torch.float32)
    w = w / w.mean()
    print("class weights:", w.tolist())

    model = DecisionHead()
    opt = torch.optim.AdamW(model.parameters(), lr=args.lr, weight_decay=args.wd)
    sched = torch.optim.lr_scheduler.CosineAnnealingLR(opt, T_max=args.epochs)

    best = {"f1": -1}
    hist = []
    for ep in range(args.epochs):
        model.train()
        perm = rng.permutation(len(Xtr))
        tot_loss = 0.0; nb = 0
        for i in range(0, len(perm), args.bs):
            b = perm[i:i + args.bs]
            out = model(Xtr[b])
            l_scam = F.binary_cross_entropy_with_logits(out["scam_logit"], ytr[b].float(), weight=w[ytr[b]])
            mask = ctr[b] >= 0
            if mask.any():
                l_cat = F.cross_entropy(out["cat_logits"][mask], ctr[b][mask])
            else:
                l_cat = torch.tensor(0.0)
            l_risk = F.mse_loss(out["risk_raw"], (rtr[b] / 100.0 * 12.0 - 6.0))  # map 0-100 -> (-6,6)
            loss = l_scam + 0.5 * l_cat + 0.1 * l_risk
            opt.zero_grad(); loss.backward(); opt.step()
            tot_loss += float(loss); nb += 1
        sched.step()

        model.eval()
        with torch.no_grad():
            pv = model.predict(Xva)
        pbin = (pv["scam_prob"] > 0.5).long().numpy()
        f1 = macro_f1(yva.numpy(), pbin)
        acc = float((pbin == yva.numpy()).mean())
        hist.append({"epoch": ep + 1, "loss": tot_loss / max(1, nb), "val_macro_f1": f1, "val_acc": acc})
        if f1 > best["f1"]:
            best = {"f1": f1, "epoch": ep + 1}
            torch.save({"state_dict": model.state_dict(), "config": {"in_dim": Xtr.shape[1], "n_cat": 6}}, os.path.join(RUNS, "head.pt"))
        if (ep + 1) % 5 == 0:
            print(f"ep{ep+1:3d} loss={tot_loss/max(1,nb):.4f} val_macro_f1={f1:.4f} val_acc={acc:.4f}", flush=True)

    print("best:", best)
    # final val metrics
    ck = torch.load(os.path.join(RUNS, "head.pt"), weights_only=True)
    model.load_state_dict(ck["state_dict"]); model.eval()
    with torch.no_grad():
        pv = model.predict(Xva)
    pbin = (pv["scam_prob"] > 0.5).long().numpy()
    # FPR on OTP/bank hard negatives
    otp_idx = [i for i, r in enumerate(rows_va) if r["subset"] in ("hard_neg_otp", "hard_neg_bank_txn")]
    fp_otp = float(((pbin[otp_idx] == 1)).mean()) if otp_idx else None
    metrics = {
        "run": "cached-embedding heads v1",
        "best_epoch": best["epoch"],
        "val_macro_f1": best["f1"],
        "val_acc": float((pbin == yva.numpy()).mean()),
        "val_fpr_otp_bank": fp_otp,
        "n_otp_bank_val": len(otp_idx),
        "history": hist,
        "args": vars(args),
    }
    with open(os.path.join(RUNS, "metrics.json"), "w") as f:
        json.dump(metrics, f, indent=2)
    print("val_fpr_otp_bank:", fp_otp, "n:", len(otp_idx))
    print("saved training/runs/head.pt + metrics.json")

if __name__ == "__main__":
    main()
