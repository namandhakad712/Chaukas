#!/usr/bin/env python3
"""Phase 5 Stage 2b: thermal loop runner — 20 back-to-back bursts of 50 inferences
(1,000 total) on the dirty device, polling lmkd/telemetry between bursts.

Runs the app's benchmark entry point via `adb shell am instrument` (or the bundled
cli binary) and scrapes:
  /proc/meminfo, dumpsys meminfo <pkg>, CPU frequencies (/sys/devices/system/cpu/cpu*/cpufreq/
  scaling_cur_freq), battery temperature (dumpsys battery), am_kill events (logcat).

Outputs artifacts/adb_thermal_loops.json + per-burst telemetry for metrics.py.
"""
import argparse, json, os, re, subprocess, sys, time

def adb(serial, *args, timeout=60):
    cmd = ["adb"] + (["-s", serial] if serial else []) + list(args)
    return subprocess.run(cmd, capture_output=True, text=True, timeout=timeout).stdout

def meminfo(serial):
    out = adb(serial, "shell", "cat /proc/meminfo")
    d = {}
    for line in out.splitlines():
        parts = line.split()
        if len(parts) >= 2:
            d[parts[0].rstrip(":")] = int(parts[1])  # kB
    return d

def app_mem(serial, pkg):
    out = adb(serial, "shell", f"dumpsys meminfo {pkg}")
    m = re.search(r"TOTAL\s+([\d,]+)", out)
    return int(m.group(1).replace(",", "")) if m else None  # kB

def cpu_freqs(serial):
    out = adb(serial, "shell", "cat /sys/devices/system/cpu/cpu*/cpufreq/scaling_cur_freq")
    return [int(x) for x in out.split() if x.strip().isdigit()]

def battery_temp(serial):
    out = adb(serial, "shell", "dumpsys battery")
    m = re.search(r"temperature:\s*(\d+)", out)
    return int(m.group(1)) / 10.0 if m else None  # deg C

def run_burst(serial, pkg, method):
    if method == "instrument":
        out = adb(serial, "shell", "am", "instrument", "-w", "-e", "class",
                  f"{pkg}.benchmark.BenchmarkRunner#runBurst",
                  f"{pkg}.test/androidx.test.runner.AndroidJUnitRunner", timeout=300)
    else:  # cli
        out = adb(serial, "shell", f"run-as {pkg} ./benchmark_cli --burst 50 --json", timeout=300)
    try:
        j = out[out.index("{"):out.rindex("}") + 1]
        return json.loads(j)
    except Exception:
        return {"raw": out[-2000:]}

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--serial", default="")
    ap.add_argument("--pkg", default="com.frugalshield")
    ap.add_argument("--bursts", type=int, default=20)
    ap.add_argument("--method", choices=["instrument", "cli"], default="instrument")
    ap.add_argument("--out", default=None)
    args = ap.parse_args()
    out_path = args.out or os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                                        "..", "artifacts", "adb_thermal_loops.json")
    # clear am_kill events
    adb(args.serial, "logcat", "-b", "events", "-c")

    bursts = []
    for b in range(args.bursts):
        t0 = time.time()
        res = run_burst(args.serial, args.pkg, args.method)
        telem = {
            "burst": b + 1,
            "wall_s": round(time.time() - t0, 2),
            "meminfo_free_kb": meminfo(args.serial).get("MemFree"),
            "meminfo_available_kb": meminfo(args.serial).get("MemAvailable"),
            "app_total_kb": app_mem(args.serial, args.pkg),
            "cpu_freqs_khz": cpu_freqs(args.serial),
            "battery_temp_c": battery_temp(args.serial),
        }
        bursts.append({"telemetry": telem, "result": res})
        print(f"[burst {b+1:02d}]", json.dumps(telem), flush=True)

    kills = adb(args.serial, "logcat", "-b", "events", "-d")
    am_kills = [l for l in kills.splitlines() if "am_kill" in l and args.pkg in l]
    report = {
        "device": adb(args.serial, "shell", "getprop ro.product.model").strip(),
        "android": adb(args.serial, "shell", "getprop ro.build.version.release").strip(),
        "bursts": bursts,
        "am_kill_events": am_kills,
        "lmkd_kills_of_app": len(am_kills),
    }
    os.makedirs(os.path.dirname(os.path.abspath(out_path)), exist_ok=True)
    with open(out_path, "w") as f:
        json.dump(report, f, indent=2)
    print(f"[done] {len(bursts)} bursts; lmkd kills of app: {len(am_kills)} -> {out_path}")

if __name__ == "__main__":
    main()
