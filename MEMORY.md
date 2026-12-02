# MEMORY — Chaukas / FrugalShield

**Session 5 FINAL (2026-12-02): v1.1.0 SHIPPED TO GITHUB — code, release, Pages live**

⚠️ SANDBOX REALITY: recycled between sessions. `/home/z/my-project/` survives;
processes, `~/.gradle`, `~/.cache`, venv packages, `/tmp` and background jobs do
NOT. Large files in `download/` have been recycled mid-session too. The GitHub
remote is the only durable store — PUSH EARLY, PUSH OFTEN.

## LIVE STATE (verified HTTP 200 on 2026-12-02)

- Repo: https://github.com/namandhakad712/Chaukas (main)
  - `9b8e653` Shield Noir v1.1.0 code (UI + i18n + online AI + pipeline)
  - `6283959` docs site + screenshots
  - tag `v1.1.0`
- Release: https://github.com/namandhakad712/Chaukas/releases/tag/v1.1.0
  - Chaukas-v1.1.0.apk (66MB, badging-verified) + Chaukas-v1.1.0.aab (25MB)
  - models-int4.zip: 352MB UPLOADED (INT4 model + tokenizer + calibration + head.pt + both gate reports + SHA256SUMS)
- Pages: https://namandhakad712.github.io/Chaukas/ (from /docs on main)
- Metadata: description set, homepage → Pages, 18 topics
  (android, cybersecurity, digital-arrest, edge-ai, fraud-detection, frugal-ai,
  india, jetpack-compose, kotlin, llm, material3, multilingual, on-device-ai,
  onnx, openai-compatible, quantization, scam-prevention, upi-fraud)
- Token: user-supplied fine-grained PAT (in chat, NOT stored in repo). If lost,
  ask again — needed for release-asset upload and metadata edits.

## Session-5 model rebuild COMPLETE (all verified, all reproducible)

- HF rate-limited the sandbox IP (429 even serial+cooldown). ModelScope worked:
  https://modelscope.cn/api/v1/models/Qwen/Qwen3-0.6B-Base/repo?Revision=master&FilePath=<file>
  (resolve/master path serves HTML for big files — use the /api/v1/repo endpoint;
  resume with curl -C -, ~1MB/s; sha256 verified cd2a512003e2...)
- fp32 export 2.39GB (opset-18; the opset-downgrade step OOMs but the saved
  model is fine), reduce 1.92GB, INT4 b128 393.3MB — ORT-validated, outputs
  bit-identical to the session-4 rebuild (0.158/3.03/20.73): fully reproducible.
- models-int4.zip 352.5MB → uploaded to release (8 files incl. SHA256SUMS).
- Download counts at final check: apk 2, aab 3.

## Model rebuild pipeline (4GB-RAM safe, verified twice)

```bash
V=/home/z/.venv/bin/python3
$V -m pip install --no-cache-dir onnx onnxruntime tokenizers numpy
# (fp32 export ALSO needs: torch CPU from download.pytorch.org/whl/cpu,
#  transformers, onnxscript — install, export, then UNINSTALL to free disk)
$V quantization/export_onnx.py                      # -> artifacts/decision_model_fp32.onnx(.data) 2.39GB opset-18
$V quantization/reduce_for_quant.py --src artifacts/decision_model_fp32.onnx --out artifacts/decision_model_reduced.onnx
$V quantization/fix_external_data.py artifacts/decision_model_reduced.onnx   # proto-only path fix
$V quantization/quantize_int4_safe.py --src artifacts/decision_model_reduced.onnx --out artifacts/decision_model_int4_b128.onnx --block 128
$V quantization/fix_external_data.py artifacts/decision_model_int4_b128.onnx
$V quantization/verify_int4_only.py                # 300-row subset gate (ORT-only, torch-free)
bash scripts/package_models.sh                      # -> artifacts/models-int4.zip (~352MB, 8 files)
```

Gates already published (reports in repo + release):
- phase_4_report.json (session-2 full 1000-row suite): int4_b128 Macro-F1
  0.9721 == fp32, OTP/bank FPR 0.0, 397MB < 450MB budget — PASS
- phase_4_rebuild_report.json (session-4 rebuild, 300-row stride): Macro-F1
  0.9922, OTP/bank FPR 0.0, category acc 0.8867 — GATE PASS

Upload: POST binary to
https://uploads.github.com/repos/namandhakad712/Chaukas/releases/465830746/assets?name=models-int4.zip
with Authorization: Bearer <token>, Content-Type: application/zip.

## APK build (verified this session)

SDK: cmdline-tools + platforms;android-34 + build-tools;34.0.0 in
/home/z/my-project/android-sdk (reinstall if recycled: sdkmanager commands in
git history of this file). Then:
```bash
cd android_app && echo "sdk.dir=/home/z/my-project/android-sdk" > local.properties
./gradlew assembleDebug bundleDebug --no-daemon   # APK 66MB + AAB 25MB
```

## Gotchas (do not rediscover — learned the hard way, some twice)

- HF 429s on parallel downloads: fetch serially, verify size > 100KB.
- ONNX external-data paths get recorded as 'artifacts/<name>' → ORT doubles the
  segment. Fix with quantization/fix_external_data.py (proto-only rewrite;
  NEVER onnx.save_model — it chokes on existing offsets).
- ORT session = mmap (RAM-safe). python onnx.load(full model) = OOM at 4GB.
- HorizontalPager: @file:OptIn(ExperimentalFoundationApi) BEFORE package.
- `object Type`, never `val Type = object {}` (members don't resolve).
- M3 Typography has no body/metric slots — import + use design Type.*.
- gen_i18n.py fails closed on untranslated keys — that's by design.
- GitHub topics: rejected 'int4', 'indian-languages', 'cerai', 'open-source'
  as invalid; the 18 listed above all took.
- expression-body functions cannot `return` — use block bodies.
- Gradle: always --no-daemon (sandbox kills daemons between turns).
- render_screens.py regenerates docs/assets/*.png from design tokens
  (Carlito + NotoSansSC fonts present in sandbox).

## Open items (SECURITY_REVIEW.md, priority order) — the v1.2 backlog

1. POST_NOTIFICATIONS runtime request (alerts dead on Android 13+ without it)
2. Block/family-alert actions are stubs — wire block_ list into Stage1RuleEngine;
   family alert via sms: ACTION_SENDTO intent (no SEND_SMS permission needed)
3. CoercionSignalTracker dead code + READ_PHONE_STATE/PACKAGE_USAGE_STATS —
   remove or wire with proper permission flows
4. Inset handling per screen (statusBarsPadding/imePadding)
5. allowInsecure explicit toggle restricted to private-IP hosts
6. Single-flight + rate limit on online calls
7. Rule-reason tokens → localized string map
8. Release APK signing (debug-signed now) — generate a release keystore
9. Play Asset Delivery pack for the 397MB model (base APK ships without it)
10. Real-device ARM64 benchmark run (x86 numbers are indicative only)
