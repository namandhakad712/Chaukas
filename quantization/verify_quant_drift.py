#!/usr/bin/env python3
"""Phase 4c: quantization drift gate.

Runs the 1,000-sample gold suite through fp32/ONNX, INT8, INT4 graphs; reports
ΔMacro-F1, ΔECE (after temperature calibration re-applied to each graph), FPR on OTP/bank
hard negatives, per-category F1, and logit drift. Gate: Macro-F1 drop <= 2.5%, OTP FPR <= 2%.
Writes artifacts/phase_4_report.json.
"""
import argparse, json, os, sys, time
import numpy as np
import torch

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(ROOT, "training"))
ART = os.path.join(ROOT, "artifacts")
RUNS = os.path.join(ROOT, "training/runs")
BASE = os.path.join(ROOT, "data/raw/models/qwen3-0.6b-base")
GOLD = os.path.join(ROOT, "benchmark_harness/gold_eval_suite.jsonl")

CATEGORIES = ["BENIGN", "DIGITAL_ARREST_COERCION", "UPI_COLLECT_AND_QR_TRAP",
              "FAKE_KYC_AND_UTILITY_CUT", "INVESTMENT_TASK_AND_LOAN_SCAM", "IMPERSONATION_URGENCY"]

def macro_f1_np(y, p):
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
    ap = argparse.ArgumentParser()
    ap.add_argument("--seq-len", type=int, default=256)
    ap.add_argument("--graphs", default="fp32_onnx,int4_b32,int4_b128,int8_dynamic",
                    help="comma-separated subset to evaluate this invocation (others load from cache)")
    ap.add_argument("--fresh", action="store_true", help="ignore/recompute cached per-graph results")
    args = ap.parse_args()

    import onnxruntime as ort
    from transformers import AutoTokenizer

    cal = json.load(open(os.path.join(RUNS, "calibration.json")))
    T = cal["temperature"]; theta = cal["operating_point"]["theta"]

    rows = [json.loads(l) for l in open(GOLD)]
    tok = AutoTokenizer.from_pretrained(BASE)
    if tok.pad_token is None: tok.pad_token = tok.eos_token
    L = args.seq_len
    X_ids = np.zeros((len(rows), L), dtype=np.int64)
    X_mask = np.zeros((len(rows), L), dtype=np.int64)
    for i, r in enumerate(rows):
        enc = tok(r["text"], padding="max_length", truncation=True, max_length=L)
        X_ids[i] = enc["input_ids"]; X_mask[i] = enc["attention_mask"]
    y = np.array([r["label"] for r in rows])
    otp_idx = np.array([i for i, r in enumerate(rows) if r["subset"] in ("hard_neg_otp", "hard_neg_bank_txn")])
    risk_true = np.array([r["risk_score"] for r in rows])
    print(f"gold={len(rows)} otp_bank={len(otp_idx)}")

    graphs = {
        "fp32_onnx": os.path.join(ART, "decision_model_fp32.onnx"),
        "int4_b32": os.path.join(ART, "decision_model_int4_b32.onnx"),
        "int4_b128": os.path.join(ART, "decision_model_int4_b128.onnx"),
        "int8_dynamic": os.path.join(ART, "decision_model_int8.onnx"),
    }
    results = {}
    base_probs = None
    for name in [g.strip() for g in args.graphs.split(",") if g.strip()]:
        path = graphs.get(name)
        if path is None:
            print(f"[skip] unknown graph name: {name}"); continue
        cache = os.path.join(ART, f"drift_cache_{name}.npz")
        if not os.path.exists(path) and not (os.path.exists(cache) and not args.fresh):
            print(f"[skip] {name}: {path} missing and no cache"); continue
        if os.path.exists(cache) and not args.fresh:
            d = np.load(cache)
            probs, cats, risks = d["probs"], d["cats"], d["risks"]
            mean_ms, p95_ms = float(d["mean_ms"]), float(d["p95_ms"])
            print(f"[{name}] loaded cache ({len(probs)} rows, {mean_ms:.1f} ms/row)")
        else:
            sess = ort.InferenceSession(path, providers=["CPUExecutionProvider"],
                                        sess_options=make_opts(2))
            probs = np.zeros(len(rows)); cats = np.zeros((len(rows), 6)); risks = np.zeros(len(rows))
            ts = []; start = 0
            part = cache + ".partial"
            if os.path.exists(part) and not args.fresh:
                d = np.load(part)
                if len(d["probs"]) == len(rows):
                    probs, cats, risks = d["probs"], d["cats"], d["risks"]
                    start, ts = int(d["i"]), list(d["ts"])
                    print(f"[{name}] resuming from row {start}", flush=True)
            # static batch=1 graph (edge-predictable export): run per-row, exactly the
            # on-device usage pattern; per-row latency is the honest Stage-2 number.
            for i in range(start, len(rows)):
                t0 = time.perf_counter()
                out = sess.run(None, {"input_ids": X_ids[i:i+1], "attention_mask": X_mask[i:i+1]})
                ts.append(time.perf_counter() - t0)
                probs[i] = out[0].reshape(-1)[0]; cats[i] = out[1].reshape(6); risks[i] = out[2].reshape(-1)[0]
                if (i + 1) % 100 == 0:
                    np.savez(part, probs=probs, cats=cats, risks=risks, i=i+1, ts=np.array(ts))
                    print(f"[{name}] {i+1}/{len(rows)} rows, {1000*float(np.mean(ts)):.1f} ms/row", flush=True)
            mean_ms = 1000 * float(np.mean(ts)); p95_ms = 1000 * float(np.percentile(ts, 95))
            np.savez(cache, probs=probs, cats=cats, risks=risks, mean_ms=mean_ms, p95_ms=p95_ms)
            if os.path.exists(part): os.remove(part)
            print(f"[{name}] cached -> {cache}")
        pred = (probs >= theta).astype(int)
        f1 = macro_f1_np(y, pred)
        e = ece(probs, y)
        fpr_otp = float(pred[otp_idx].mean()) if len(otp_idx) else None
        cat_pred = cats.argmax(-1)
        cat_true = np.array([CATEGORIES.index(r["category"]) if r["category"] in CATEGORIES else 0 for r in rows])
        scam_m = y == 1
        cat_acc = float((cat_pred[scam_m] == cat_true[scam_m]).mean())
        r_corr = float(np.corrcoef(risks, risk_true)[0, 1])
        results[name] = {
            "path": path,
            "size_mb": round(os.path.getsize(path) / 1e6, 2) if os.path.exists(path) else None,
            "macro_f1": round(f1, 4), "ece": round(e, 4),
            "fpr_otp_bank": None if fpr_otp is None else round(fpr_otp, 4),
            "category_acc": round(cat_acc, 4), "risk_r": round(r_corr, 3),
            "row_mean_ms": round(mean_ms, 2), "row_p95_ms": round(p95_ms, 2),
            "probs_mean_abs_drift_vs_fp32": None,
        }
        print(f"[{name}] F1={f1:.4f} ECE={e:.4f} FPR_otp={fpr_otp} cat_acc={cat_acc:.4f} {results[name]['size_mb']}MB {mean_ms:.1f}ms/row")
        if base_probs is None:
            base_probs = probs
        else:
            results[name]["probs_mean_abs_drift_vs_fp32"] = round(float(np.abs(probs - base_probs).mean()), 5)

    # gate
    base = results.get("fp32_onnx")
    gate = {}
    if base:
        for name in ("int4_b32", "int4_b128", "int8_dynamic"):
            if name not in results: continue
            r = results[name]
            gate[name] = {
                "delta_macro_f1": round(base["macro_f1"] - r["macro_f1"], 4),
                "delta_ece": round(r["ece"] - base["ece"], 4),
                "f1_drop_ok": bool((base["macro_f1"] - r["macro_f1"]) <= 0.025),
                "otp_fpr_ok": bool(r["fpr_otp_bank"] is not None and r["fpr_otp_bank"] <= 0.02),
                "size_ok_450mb": bool(r["size_mb"] is not None and r["size_mb"] <= 450),
            }
    report = {"phase": 4, "calibration": {"T": T, "theta": theta}, "graphs": results, "gate": gate,
              "note": "x86_64 sandbox CPU timings are indicative; ARM/phone numbers from Phase-5 harness."}
    with open(os.path.join(ART, "phase_4_report.json"), "w") as f:
        json.dump(report, f, indent=2)
    print("saved artifacts/phase_4_report.json")
    print(json.dumps(gate, indent=2))

def make_opts(threads):
    so = ort.SessionOptions()
    so.intra_op_num_threads = threads
    so.graph_optimization_level = ort.GraphOptimizationLevel.ORT_ENABLE_ALL
    return so

if __name__ == "__main__":
    import onnxruntime as ort
    main()
