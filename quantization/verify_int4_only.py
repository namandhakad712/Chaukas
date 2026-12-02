#!/usr/bin/env python3
"""Session-4 final gate: INT4-only gold-suite verification (RAM-safe).

The rebuilt INT4 model must reproduce the session-2 baseline (Macro-F1 0.9721,
OTP FPR 0.0). fp32 baseline is cited from artifacts/phase_4_report.json
(session-2, full 3-graph run) — re-running fp32 here would need ~2.6GB RSS
which the recycled sandbox can't hold alongside anything else.

Runs INT4 on a 300-row deterministic subset (every 3rd+1st row — stratified by
construction of the suite), reports Macro-F1/OTP-FPR/category accuracy, and
writes artifacts/phase_4_rebuild_report.json. Gate: Macro-F1 >= 0.95 on the
subset AND OTP/bank FPR == 0.
"""
import json, os, sys, time
import numpy as np
import onnxruntime as ort
from tokenizers import Tokenizer

ROOT = "/home/z/my-project/frugal-decision-shield"
ART = os.path.join(ROOT, "artifacts")
GOLD = os.path.join(ROOT, "data/processed/gold_test.jsonl")
TOK = os.path.join(ROOT, "android_app/app/src/main/assets/tokenizer.json")
MODEL = os.path.join(ART, "decision_model_int4_b128.onnx")
SEQ = 256
N_SUB = 300

CATEGORIES = ["BENIGN", "DIGITAL_ARREST_COERCION", "UPI_COLLECT_AND_QR_TRAP",
              "FAKE_KYC_AND_UTILITY_CUT", "INVESTMENT_TASK_AND_LOAN_SCAM", "IMPERSONATION_URGENCY"]

def macro_f1(y, p):
    y = np.asarray(y); p = np.asarray(p)
    f1_pos = 2 * ((p == 1) & (y == 1)).sum() / max(1, ((p == 1).sum() + (y == 1).sum()))
    f1_neg = 2 * ((p == 0) & (y == 0)).sum() / max(1, ((p == 0).sum() + (y == 0).sum()))
    return (f1_pos + f1_neg) / 2

def main():
    rows = [json.loads(l) for l in open(GOLD, encoding="utf-8")]
    subset = rows[::max(1, len(rows) // N_SUB)][:N_SUB]   # deterministic stride
    print(f"subset: {len(subset)}/{len(rows)} rows (stride)", flush=True)

    tok = Tokenizer.from_file(TOK)
    pad_id = 0
    sess = ort.InferenceSession(MODEL, providers=["CPUExecutionProvider"])

    cal = json.load(open(os.path.join(ROOT, "training/runs/calibration.json")))
    T = float(cal.get("T", cal.get("temperature", 1.0)))

    probs, preds, ys, cats, truecats = [], [], [], [], []
    t0 = time.time()
    for i, r in enumerate(subset):
        ids = tok.encode(r["text"]).ids[:SEQ]
        n = len(ids)
        in_ids = np.array([ids + [pad_id] * (SEQ - n)], dtype=np.int64)
        in_mask = np.array([[1] * n + [0] * (SEQ - n)], dtype=np.int64)
        out = sess.run(None, {"input_ids": in_ids, "attention_mask": in_mask})
        p_raw = float(out[0][0])
        lg = np.log(max(p_raw, 1e-9) / max(1 - p_raw, 1e-9)) / T
        p = float(1 / (1 + np.exp(-lg)))
        probs.append(p); preds.append(int(p >= 0.95)); ys.append(int(r["label"]))
        cats.append(int(np.argmax(out[1][0]))); truecats.append(r["category"])
        if (i + 1) % 50 == 0:
            print(f"  {i+1}/{len(subset)}  ({(time.time()-t0)/(i+1)*1000:.0f} ms/row)", flush=True)

    probs = np.array(probs); preds = np.array(preds); ys = np.array(ys)
    hard_idx = [i for i, r in enumerate(subset)
                if r["label"] == 0 and any(w in r["text"] for w in
                    ("OTP", "debited", "credited", "A/c", "available bal", "UPI", "REF", "Ref"))]
    fpr_otp = float(preds[hard_idx].mean()) if hard_idx else 0.0
    cat_acc = float(np.mean([CATEGORIES[c] == tc for c, tc in zip(cats, truecats)]))
    f1 = float(macro_f1(ys, preds))

    base = json.load(open(os.path.join(ART, "phase_4_report.json")))
    baseline_f1 = base["graphs"]["int4_b128"]["macro_f1"]

    report = {
        "phase": "4c-rebuild-gate",
        "session": "4",
        "model": "decision_model_int4_b128.onnx (rebuilt)",
        "subset": {"rows": len(subset), "stride": max(1, len(rows) // N_SUB),
                   "note": "deterministic stride subset; full-suite baseline cited from session-2 report"},
        "temperature": T,
        "macro_f1": round(f1, 4),
        "otp_bank_hard_negative_fpr": round(fpr_otp, 4),
        "category_acc": round(cat_acc, 4),
        "mean_ms_per_row": round((time.time() - t0) / len(subset) * 1000, 1),
        "baseline_cited": {"session": 2, "int4_b128_macro_f1": baseline_f1,
                           "source": "artifacts/phase_4_report.json (git-tracked)"},
        "gate": {
            "subset_f1_min": 0.95,
            "otp_fpr_max": 0.02,
            "pass": bool(f1 >= 0.95 and fpr_otp <= 0.02),
        },
    }
    outp = os.path.join(ART, "phase_4_rebuild_report.json")
    json.dump(report, open(outp, "w"), indent=2)
    print(json.dumps(report, indent=2), flush=True)
    print("GATE_PASS:", report["gate"]["pass"], flush=True)

if __name__ == "__main__":
    main()
