#!/usr/bin/env bash
# Phase 5 Stage 1: strict container jail (cgroups v2).
# Hard limits matching the 4GB-RAM Android envelope:
#   memory+swap 1.3 GB | 1.5 CPUs | 90 MB/s disk read
# Usage: ./run_strict_jail.sh /path/to/model.onnx /path/to/tokenizer.json /path/to/gold.jsonl [out.json]
set -euo pipefail

MODEL="${1:?bind model path}"
TOKENIZER="${2:?tokenizer.json path}"
GOLD="${3:?gold_eval_suite.jsonl path}"
OUT="${4:-/jail_results/edge_jail_report.json}"

IMAGE="${JAIL_IMAGE:-frugal-jail}"
mkdir -p "$(dirname "$OUT")"

exec docker run --rm \
  --name frugal-jail \
  --memory="1.3g" \
  --memory-swap="1.3g" \
  --cpus="1.5" \
  --device-read-bps "${DEV:-/dev/sda}:90mb" \
  --network none \
  --read-only \
  -v "$MODEL":/jail/model.onnx:ro \
  -v "$TOKENIZER":/jail/tokenizer.json:ro \
  -v "$GOLD":/jail/gold_eval_suite.jsonl:ro \
  -v "$(dirname "$OUT")":/jail_results \
  "$IMAGE" \
  --model /jail/model.onnx --tokenizer /jail/tokenizer.json \
  --gold /jail/gold_eval_suite.jsonl --out /jail_results/$(basename "$OUT")
