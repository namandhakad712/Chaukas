#!/usr/bin/env bash
# Package the v1.1.0 model release asset: models-int4.zip
# Contents: INT4 ONNX (+external data), tokenizer, calibration, decision head,
# gold-suite eval report, sha256 manifest. Excludes the 1.9-2.4GB intermediates.
set -euo pipefail
R=/home/z/my-project/frugal-decision-shield
OUT=$R/artifacts/models-int4
ZIP=$R/artifacts/models-int4.zip

rm -rf "$OUT" "$ZIP"
mkdir -p "$OUT"

cp "$R/artifacts/decision_model_int4_b128.onnx"      "$OUT/"
cp "$R/artifacts/decision_model_int4_b128.onnx.data" "$OUT/"
cp "$R/android_app/app/src/main/assets/tokenizer.json" "$OUT/"
cp "$R/training/runs/calibration.json"               "$OUT/" 2>/dev/null || true
cp "$R/training/runs/head.pt"                        "$OUT/" 2>/dev/null || true
cp "$R/artifacts/phase_4_report.json"                "$OUT/" 2>/dev/null || true

# manifest
cd "$OUT"
sha256sum * > SHA256SUMS.txt 2>/dev/null || true
du -sh "$OUT"

cd "$R/artifacts"
zip -q -r models-int4.zip models-int4
ls -la models-int4.zip | awk '{print $5/1e6" MB", $9}'
unzip -l models-int4.zip | tail -3
