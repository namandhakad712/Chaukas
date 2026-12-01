#!/usr/bin/env python3
"""Phase 5 hero-metric computation (CeRAI frugal metrics).

Inputs: jail report (run_inference.py output + .jail.json supervisor summary) and/or
adb_thermal_loops.json. Outputs artifacts/edge_reality_report.json:
  - cold-start load time
  - peak RSS (must be <= 650 MB)
  - latency P50/P95 (must be <= 80 ms)
  - thermal degradation ratio = (L_loop20 - L_loop1) / L_loop1
  - effective accuracy = raw accuracy * (1 - lmk_crash_rate - timeout_rate)
"""
import argparse, json, os, sys
import numpy as np

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ART = os.path.join(ROOT, "artifacts")

def load(path):
    with open(path) as f:
        return json.load(f)

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--jail", default=os.path.join(ART, "edge_jail_report.json"))
    ap.add_argument("--jail-meta", default=os.path.join(ART, "edge_jail_report.json.jail.json"))
    ap.add_argument("--adb", default=os.path.join(ART, "adb_thermal_loops.json"))
    ap.add_argument("--raw-accuracy", type=float, required=True, help="gold-suite accuracy of the deployed graph")
    ap.add_argument("--timeout-ms", type=float, default=500.0, help="per-inference timeout defining 'timeout'")
    ap.add_argument("--out", default=os.path.join(ART, "edge_reality_report.json"))
    args = ap.parse_args()

    rep = {"inputs": {}, "hero_metrics": {}, "gates": {}}

    # ---------------- jail (or adb) telemetry ----------------
    bursts = None; cold = None
    if os.path.exists(args.jail):
        j = load(args.jail)
        bursts = j.get("bursts"); cold = j.get("cold_start")
        rep["inputs"]["jail_report"] = args.jail
    if os.path.exists(args.adb):
        a = load(args.adb)
        # adb format: bursts list with telemetry + result (p50/p95 from device)
        if a.get("bursts"):
            bursts = [{"p50_ms": b["result"].get("p50_ms"), "p95_ms": b["result"].get("p95_ms"),
                       "rss_mb": b["telemetry"].get("app_total_kb", 0) / 1024.0} for b in a["bursts"]]
            cold = a["bursts"][0]["result"].get("cold_start") if a["bursts"] else None
            rep["inputs"]["adb_report"] = args.adb
            rep["lmkd_kills"] = a.get("lmkd_kills_of_app", 0)
            rep["n_bursts_adb"] = len(a["bursts"])

    if bursts:
        p50s = [b["p50_ms"] for b in bursts if b.get("p50_ms")]
        p95s = [b["p95_ms"] for b in bursts if b.get("p95_ms")]
        rss = [b.get("rss_mb", 0) for b in bursts]
        hm = rep["hero_metrics"]
        hm["latency_p50_ms"] = round(float(np.mean(p50s)), 2)
        hm["latency_p95_ms"] = round(float(np.percentile(p95s, 50)), 2) if p95s else None
        hm["peak_rss_mb"] = round(float(max(rss)), 1) if rss else None
        hm["thermal_degradation_ratio"] = round((p50s[-1] - p50s[0]) / p50s[0], 4)
        if cold:
            hm["cold_start_total_ms"] = cold.get("cold_start_total_ms")
            hm["model_load_ms"] = cold.get("model_load_ms")

    if os.path.exists(args.jail_meta):
        meta = load(args.jail_meta)
        rep["jail_enforcement"] = meta.get("jail")
        rep["hero_metrics"]["peak_rss_mb"] = max(
            rep["hero_metrics"].get("peak_rss_mb") or 0, meta["jail"]["peak_rss_mb"])

    # ---------------- effective accuracy ----------------
    # raw accuracy from the deployed graph on gold suite; crash/timeout rates from telemetry
    raw_acc = args.raw_accuracy
    n_infer = 1000
    crash = rep.get("lmkd_kills", 0)
    crash_rate = crash / n_infer
    # timeouts: count burst results exceeding the timeout budget
    time_rate = 0.0
    if bursts:
        over = sum(1 for b in bursts if b.get("p95_ms") and b["p95_ms"] > args.timeout_ms)
        time_rate = over / len(bursts)
    eff = raw_acc * (1 - crash_rate - time_rate)
    rep["hero_metrics"]["effective_accuracy"] = round(eff, 4)
    rep["hero_metrics"]["raw_accuracy"] = raw_acc
    rep["hero_metrics"]["lmk_crash_rate"] = round(crash_rate, 4)
    rep["hero_metrics"]["timeout_rate"] = round(time_rate, 4)

    # ---------------- gates ----------------
    hm = rep["hero_metrics"]
    rep["gates"] = {
        "peak_rss_le_650mb": hm.get("peak_rss_mb") is not None and hm["peak_rss_mb"] <= 650,
        "p95_latency_le_80ms": hm.get("latency_p95_ms") is not None and hm["latency_p95_ms"] <= 80,
        "zero_oom_kills": rep.get("jail_enforcement", {}).get("oom_detected", True) is False,
        "effective_accuracy_ge_0.85": hm.get("effective_accuracy") is not None and hm["effective_accuracy"] >= 0.85,
    }
    with open(args.out, "w") as f:
        json.dump(rep, f, indent=2)
    print(json.dumps(rep, indent=2))

if __name__ == "__main__":
    main()
