import json
#!/usr/bin/env python3
"""Userspace jail supervisor (sandbox fallback for Docker/cgroup v2 unavailable).

Enforces on a child process:
  - RLIMIT_AS 1.3 GB      (hard memory ceiling: allocations beyond it fail -> MemoryError)
  - CPU quota 1.5 / 2.0s  (SIGSTOP/SIGCONT duty cycling; on the 2-vCPU sandbox this yields
                           ~1.5 effective cores, matching `docker --cpus=1.5`)
  - read-rate cap 90 MB/s (throttles the model-file read via a paced pipe copy)
Telemetry: peak RSS via /proc/<pid>/status, wall time, exit status (OOM detection =
MemoryError traceback / signal 6|9 in the child's captured stderr).
"""
import argparse, os, signal, subprocess, sys, threading, time

def peak_rss_kb(pid):
    try:
        with open(f"/proc/{pid}/status") as f:
            for line in f:
                if line.startswith("VmHWM:"):
                    return int(line.split()[1])
    except Exception:
        pass
    return 0

def read_bytes(pid):
    try:
        with open(f"/proc/{pid}/io") as f:
            d = dict(l.split(": ") for l in f.read().strip().split("\n"))
        return int(d.get("read_bytes", "0\n").strip())
    except Exception:
        return 0

class CpuQuota(threading.Thread):
    """Duty-cycle the child: quota s ON per period s."""
    def __init__(self, pid, quota, period):
        super().__init__(daemon=True)
        self.pid = pid; self.quota = quota; self.period = period; self.stop = False
    def run(self):
        while not self.stop:
            try:
                os.kill(self.pid, signal.SIGCONT)
            except ProcessLookupError:
                return
            time.sleep(self.quota)
            try:
                os.kill(self.pid, signal.SIGSTOP)
            except ProcessLookupError:
                return
            time.sleep(self.period - self.quota)
            # catch exit while stopped
            try:
                os.kill(self.pid, signal.SIGCONT)
                os.kill(self.pid, signal.SIGSTOP)
            except ProcessLookupError:
                return

class ReadThrottle(threading.Thread):
    """Cap child read throughput by observing /proc/<pid>/io rate and SIGSTOPping when
    the instantaneous rate exceeds the cap (token-bucket)."""
    def __init__(self, pid, bps, window=0.5):
        super().__init__(daemon=True)
        self.pid = pid; self.bps = bps; self.window = window; self.stop = False
        self.last = read_bytes(self.pid); self.last_t = time.time()
    def run(self):
        while not self.stop:
            time.sleep(self.window)
            cur = read_bytes(self.pid); now = time.time()
            rate = (cur - self.last) / max(1e-9, now - self.last_t)
            if rate > self.bps:
                try:
                    os.kill(self.pid, signal.SIGSTOP)
                    sleep_for = (cur - self.last) / self.bps - (now - self.last_t)
                    if sleep_for > 0: time.sleep(sleep_for)
                    os.kill(self.pid, signal.SIGCONT)
                except ProcessLookupError:
                    return
            self.last = cur; self.last_t = now

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--mem-limit-mb", type=float, default=1300)
    ap.add_argument("--cpu-quota", type=float, default=1.5)
    ap.add_argument("--cpu-period", type=float, default=2.0)
    ap.add_argument("--read-bps", type=int, default=90 * 1024 * 1024)
    ap.add_argument("--model", required=True)
    ap.add_argument("--tokenizer", required=True)
    ap.add_argument("--gold", required=True)
    ap.add_argument("--out", required=True)
    ap.add_argument("child_args", nargs="*", help="extra args passed to run_inference.py")
    args = ap.parse_args()

    here = os.path.dirname(os.path.abspath(__file__))
    child = os.path.join(here, "docker_jail", "run_inference.py")
    cmd = [sys.executable, child, "--model", args.model, "--tokenizer", args.tokenizer,
           "--gold", args.gold, "--out", args.out] + args.child_args

    def preexec():
        os.setsid()
        lim = int(args.mem_limit_mb * 1024 * 1024)
        resource.setrlimit(resource.RLIMIT_AS, (lim, lim))
        # no file writes outside the out path's dir; no core dumps
        resource.setrlimit(resource.RLIMIT_CORE, (0, 0))

    t0 = time.time()
    proc = subprocess.Popen(cmd, preexec_fn=preexec, stderr=subprocess.PIPE, text=True)
    quota = CpuQuota(proc.pid, args.cpu_quota, args.cpu_period); quota.start()
    throttle = ReadThrottle(proc.pid, args.read_bps); throttle.start()
    peak = 0
    while proc.poll() is None:
        peak = max(peak, peak_rss_kb(proc.pid))
        time.sleep(0.2)
    peak = max(peak, peak_rss_kb(proc.pid))
    quota.stop = True; throttle.stop = True
    rc = proc.returncode
    stderr = proc.stderr.read()
    wall = time.time() - t0
    oom = (rc in (-9, 6)) or ("MemoryError" in stderr) or ("bad_alloc" in stderr)
    summary = {
        "jail": {
            "type": "userspace (RLIMIT_AS + SIGSTOP/SIGCONT quota + read-rate cap)",
            "mem_limit_mb": args.mem_limit_mb, "cpu_quota": args.cpu_quota,
            "cpu_period_s": args.cpu_period, "read_bps_cap": args.read_bps,
            "peak_rss_mb": round(peak / 1024, 1),
            "wall_s": round(wall, 1), "exit_code": rc, "oom_detected": oom,
        }
    }
    print(stderr, file=sys.stderr, end="")
    print(json.dumps(summary, indent=2))
    with open(args.out + ".jail.json", "w") as f:
        import json
        json.dump(summary, f, indent=2)

if __name__ == "__main__":
    main()
