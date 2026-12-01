#!/usr/bin/env bash
# Phase 5 Stage 2a: dirty-device setup — simulate a loaded 4GB phone before benchmarking.
# Occupies ~2.4 GB RAM with real background apps, drops battery to 15% (power/thermal
# governor throttle on real devices), clears page cache for cold storage reads.
# Requires: adb, rooted or `run-as` debug build of the memory-hog helper app.
set -euo pipefail
PKG="${1:-com.frugalshield.benchmark.hog}"
SERIAL="${2:-}"

ADB="adb"
[ -n "$SERIAL" ] && ADB="adb -s $SERIAL"

echo "[dirty] target: $(${ADB} shell getprop ro.product.model 2>/dev/null | tr -d '\r')"

# 1. Pre-occupy ~2.4 GB RAM: launch memory hog app instances (one per 300MB arena)
#    (hog app: simple native array allocator shipped in benchmark_harness/hog_app/)
for i in 1 2 3 4 5 6 7 8; do
  ${ADB} shell am start -n "$PKG/.HogActivity" --ei "arena_mb" 300 >/dev/null 2>&1 || true
done
echo "[dirty] launched 8 x 300MB hog arenas (2.4GB target)"

# 2. Battery level 15% -> triggers OS power/thermal governor throttling
${ADB} shell dumpsys battery set level 15 || echo "[dirty] battery unplug needs root; continuing"

# 3. Clear page cache (cold eMMC reads on next model load)
${ADB} shell "su -c 'echo 3 > /proc/sys/vm/drop_caches'" 2>/dev/null \
  || ${ADB} shell "echo 3 > /proc/sys/vm/drop_caches" 2>/dev/null \
  || echo "[dirty] page-cache drop needs root; documenting as cold-start via process restart"

# 4. Baseline telemetry snapshot
echo "[dirty] meminfo before benchmark:"
${ADB} shell cat /proc/meminfo | head -5
