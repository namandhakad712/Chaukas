#!/usr/bin/env python3
"""Jail-internal inference runner: single-batch cold start + N hot inferences with
RSS/latency telemetry. Runs INSIDE the constrained environment (Docker cgroup jail on
real hardware; userspace supervisor jail in this sandbox — see run_local_jail.sh).
Reads /proc/self/* for memory and I/O counters (no privileges required).
"""
import argparse, json, os, resource, time

# Jail memory ceiling self-application (userspace-jail mode): the supervisor passes
# JAIL_MEM_MB; Docker mode ignores it (cgroup memory.max is the ceiling there).
_mb = os.environ.get("JAIL_MEM_MB")
if _mb:
    _lim = int(_mb) * 1024 * 1024
    resource.setrlimit(resource.RLIMIT_AS, (_lim, _lim))
import numpy as np

def rss_mb():
    with open("/proc/self/status") as f:
        for line in f:
            if line.startswith("VmRSS:"):
                return float(line.split()[1]) / 1024.0
    return 0.0

def read_io_bytes():
    try:
        with open("/proc/self/io") as f:
            d = dict(line.split(": ") for line in f.read().strip().split("\n"))
        return int(d.get("read_bytes", "0\n").strip()), int(d.get("rchar", "0\n").strip())
    except Exception:
        return 0, 0

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--model", required=True)
    ap.add_argument("--tokenizer", required=True)
    ap.add_argument("--gold", required=True)
    ap.add_argument("--out", required=True)
    ap.add_argument("--bursts", type=int, default=20)
    ap.add_argument("--per-burst", type=int, default=50)
    ap.add_argument("--seq-len", type=int, default=256)
    ap.add_argument("--threads", type=int, default=4)
    args = ap.parse_args()

    import onnxruntime as ort
    from tokenizers import Tokenizer

    rows = [json.loads(l) for l in open(args.gold)]
    tok = Tokenizer.from_file(args.tokenizer)
    tok.enable_padding(length=args.seq_len)
    tok.enable_truncation(max_length=args.seq_len)

    # ---------- cold start: model load + first inference ----------
    t_cold0 = time.perf_counter()
    rb0, _ = read_io_bytes()
    so = ort.SessionOptions()
    so.intra_op_num_threads = args.threads
    so.graph_optimization_level = ort.GraphOptimizationLevel.ORT_ENABLE_ALL
    sess = ort.InferenceSession(args.model, sess_options=so, providers=["CPUExecutionProvider"])
    t_loaded = time.perf_counter()

    enc = tok.encode(rows[0]["text"])
    ids = np.array([enc.ids], dtype=np.int64)
    mk = np.array([enc.attention_mask], dtype=np.int64)
    sess.run(None, {"input_ids": ids, "attention_mask": mk})
    t_first = time.perf_counter()
    rb1, _ = read_io_bytes()
    cold = {
        "model_load_ms": round((t_loaded - t_cold0) * 1000, 1),
        "first_inference_ms": round((t_first - t_loaded) * 1000, 1),
        "cold_start_total_ms": round((t_first - t_cold0) * 1000, 1),
        "model_read_bytes_during_load": rb1 - rb0,
        "rss_after_load_mb": round(rss_mb(), 1),
    }
    print("[cold]", json.dumps(cold), flush=True)

    # ---------- 20 bursts x 50 inferences, back-to-back ----------
    bursts = []
    sample = rows  # cycle through the whole suite
    si = 0
    for b in range(args.bursts):
        lat = []
        for j in range(args.per_burst):
            r = sample[si % len(sample)]; si += 1
            enc = tok.encode(r["text"])
            ids = np.array([enc.ids], dtype=np.int64)
            mk = np.array([enc.attention_mask], dtype=np.int64)
            t0 = time.perf_counter()
            sess.run(None, {"input_ids": ids, "attention_mask": mk})
            lat.append((time.perf_counter() - t0) * 1000)
        bursts.append({
            "burst": b + 1,
            "p50_ms": round(float(np.percentile(lat, 50)), 2),
            "p95_ms": round(float(np.percentile(lat, 95)), 2),
            "mean_ms": round(float(np.mean(lat)), 2),
            "rss_mb": round(rss_mb(), 1),
        })
        print(f"[burst {b+1:02d}] p50={bursts[-1]['p50_ms']}ms p95={bursts[-1]['p95_ms']}ms rss={bursts[-1]['rss_mb']}MB", flush=True)

    peak_rss = max(x["rss_mb"] for x in bursts)
    all_p50 = [x["p50_ms"] for x in bursts]
    report = {
        "environment": {
            "model": args.model, "threads": args.threads, "seq_len": args.seq_len,
            "bursts": args.bursts, "per_burst": args.per_burst,
            "cpu_count": os.cpu_count(),
            "rlimit_as_mb": round(resource.getrlimit(resource.RLIMIT_AS)[0] / 1e6, 0) if resource.getrlimit(resource.RLIMIT_AS)[0] != resource.RLIM_INFINITY else None,
            "cgroup_memory_max": _cgroup_mem(),
        },
        "cold_start": cold,
        "bursts": bursts,
        "summary": {
            "peak_rss_mb": round(peak_rss, 1),
            "latency_p50_ms_overall": round(float(np.mean(all_p50)), 2),
            "latency_p95_ms_overall": round(float(np.percentile([x['p95_ms'] for x in bursts], 50)), 2),
            "thermal_degradation_ratio": round((all_p50[-1] - all_p50[0]) / all_p50[0], 4),
        },
    }
    with open(args.out, "w") as f:
        json.dump(report, f, indent=2)
    print("[summary]", json.dumps(report["summary"]), flush=True)

def _cgroup_mem():
    for p in ("/sys/fs/cgroup/memory.max", "/sys/fs/cgroup/memory/memory.limit_in_bytes"):
        try:
            v = open(p).read().strip()
            return None if v == "max" else int(v)
        except Exception:
            continue
    return None

if __name__ == "__main__":
    main()
