# MEMORY — Chaukas / FrugalShield

**Session 4 FINAL STATE (2026-12-01): Shield Noir v1.1.0 — code + models done, push pending PAT**

⚠️ SANDBOX REALITY: the sandbox gets recycled between sessions. Everything under
`/home/z/my-project/` SURVIVES; processes, `~/.gradle`, `~/.cache/huggingface`,
`/tmp` and background jobs DO NOT. Session 3 lost local commit ec9a1bd this way.
Session 4 re-landed everything and committed IMMEDIATELY — keep doing that.

## Git state (the source of truth)

- Remote: https://github.com/namandhakad712/Chaukas (public, main)
- Local commits (NOT yet pushed — no credential in sandbox):
  - `903da38` session-2 final state (already on remote)
  - `cd88024` Shield Noir v1.1.0: Compose UI + 9 languages + online AI + docs + README
  - `a052545` Models rebuilt end-to-end + drift gates + session-4 scripts
- **PUSH IS THE #1 NEXT ACTION** once a PAT is available:
  `git push https://<PAT>@github.com/namandhakad712/Chaukas.git main`

## Then: GitHub Release v1.1.0 (assets already built & verified)

Files in `download/frugal-decision-shield-pack/release/` (and repo artifacts/):
- `Chaukas-v1.1.0.apk` 66MB — badging VERIFIED: v1.1.0 (code 2), minSdk 29,
  arm64-v8a, 8 Indic locales present (bn gu hi kn ml mr ta te)
- `Chaukas-v1.1.0.aab` 25MB
- `models-int4.zip` 352MB — INT4 ONNX (393MB pair) + tokenizer.json +
  calibration.json + head.pt + phase_4_report.json + phase_4_rebuild_report.json
  + SHA256SUMS (8 files)
- `release-notes-v1.1.0.md` — full release notes draft

Release steps (with token): create tag v1.1.0, push, then REST API —
POST /repos/namandhakad712/Chaukas/releases (body from release notes), upload
assets via the browser_upload_url, then PATCH the repo metadata:
description "Offline-first scam shield for India — INT4 on-device model +
optional OpenAI-compatible online second opinion", homepage = Pages URL,
topics: android on-device-ai onnx quantization scam-prevention fraud-detection
digital-arrest upi-fraud kotlin jetpack-compose multilingual frugal-ai cerai
cybersecurity india llm edge-ai openai-compatible. Enable GitHub Pages from
docs/ (or copy docs/ to a gh-pages branch; index.html is self-contained except
assets/ screenshots which are in the repo).

## Session-4 verified results

Model pipeline (all re-run this session, 4GB-RAM-safe):
Qwen3-0.6B-Base (1.19GB safetensors re-fetched) → fp32 ONNX 2.39GB opset-18 →
embed-int8 reduction 1.92GB → INT4 block-128 393MB → ORT inference validated.

Gates:
- session-2 full-suite baseline (git-tracked phase_4_report.json): int4_b128
  Macro-F1 0.9721 == fp32, OTP/bank FPR 0.0, 397MB < 450MB — PASS
- session-4 rebuild gate (phase_4_rebuild_report.json): 300-row stride subset,
  Macro-F1 0.9922, OTP/bank FPR 0.0, category acc 0.8867 — GATE PASS
- APK/AAB build: BUILD SUCCESS 0 errors (Compose BOM 2024.06.00, compiler 1.5.14)

Intermediates DELETED to reclaim disk (regenerable via this pipeline):
`/home/z/.venv/bin/python3 quantization/export_onnx.py` →
`quantization/reduce_for_quant.py --src artifacts/decision_model_fp32.onnx --out artifacts/decision_model_reduced.onnx` →
`quantization/fix_external_data.py artifacts/decision_model_reduced.onnx` →
`quantization/quantize_int4_safe.py --src …reduced.onnx --out …int4_b128.onnx --block 128` →
fix_external_data again on the int4 file. Keep models-int4.zip (the release asset).

## Gotchas (do not rediscover)

- ONNX external-data paths written as 'artifacts/<name>' by reduce/quantize → ORT
  doubles the segment. Fix: quantization/fix_external_data.py (proto-only rewrite,
  NEVER onnx.save_model — it chokes on existing offsets).
- ORT session = mmap (RAM-safe); python onnx.load(full) = 2x model RAM = OOM.
- After uninstalling torch (disk pressure), verify scripts must be ORT-only
  (quantization/verify_drift_ort.py, verify_int4_only.py — tokenizers lib).
- pip uninstall of torch+transformers frees ~3.5GB when disk is tight post-export.
- /tmp harness session dirs can be killed by ENOSPC — watch df, keep >300MB free.
- HorizontalPager: @file:OptIn BEFORE package. `object Type` not `val Type = object`.
- M3 Typography has no body/metric slots — use design Type.* + import it.
- gen_i18n.py fails closed on untranslated keys (good) — add translations there.
- .gitignore excludes artifacts/*.onnx*, *.log, models-int4.zip, data/raw/models
  (HF weights) — big files go to release assets, never plain git (100MB limit).
- Screenshot regeneration: `python3 /home/z/my-project/scripts/render_screens.py`
  (writes docs/assets/*.png from design tokens; Carlito + NotoSansSC fonts).
- Locale regen: `python3 /home/z/my-project/scripts/gen_i18n.py`.

## Open items (SECURITY_REVIEW.md, priority order)

1. POST_NOTIFICATIONS runtime request (alerts dead on Android 13+ without it)
2. Block/family-alert actions are stubs — wire block_ list, sms: ACTION_SENDTO
3. CoercionSignalTracker dead code + permissions — remove or wire
4. Inset handling per screen (statusBarsPadding/imePadding)
5. allowInsecure explicit toggle restricted to private IPs
6. Single-flight + rate limit on online calls
7. Rule-reason tokens → localized string map
