#!/usr/bin/env bash
# Phase 5 Stage 1 (sandbox fallback): userspace jail equivalent of run_strict_jail.sh.
# The sandbox has no Docker daemon and a read-only cgroup fs, so limits are enforced by:
#   RLIMIT_AS            hard virtual-memory ceiling 1.3 GB (malloc fails / MemoryError -> OOM-equivalent)
#   SIGSTOP/SIGCONT      CPU quota: run 1.5s of CPU time per 2.0s wall (1.5/2.0 = 75% of 2 vCPU... 
#                        matches --cpus=1.5 on a 2-vCPU host)
#   token-bucket         disk read cap 90 MB/s enforced on the model file (eMMC 5.1 simulation)
#   network              none (sandbox is already offline-only for the process; no sockets opened)
# Usage: ./run_local_jail.sh <model.onnx> <tokenizer.json> <gold.jsonl> <out.json> [extra args...]
set -euo pipefail
MODEL="$1"; TOKENIZER="$2"; GOLD="$3"; OUT="$4"; shift 4

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
JAIL_PY="$SCRIPT_DIR/../jail_supervisor.py"

exec python3 "$JAIL_PY" \
    --mem-limit-mb 1300 \
    --cpu-quota 1.5 --cpu-period 2.0 \
    --read-bps $((90 * 1024 * 1024)) \
    --model "$MODEL" --tokenizer "$TOKENIZER" --gold "$GOLD" --out "$OUT" "$@"
