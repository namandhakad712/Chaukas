# MEMORY — Chaukas / FrugalShield

**Session 9 (2026-12-02): v2.0.1 SHIPPED — kit v2.0 (showcase-faithful) + review swarm**

- User sent UPDATED kit zip (v2.0, "showcase-faithful"). v2.0.1 LIVE:
  https://github.com/namandhakad712/Chaukas/releases/tag/v2.0.1 (APK 42.1MB /
  AAB 20.1MB / debug 67.4MB; code 6, label Chaukas). HEAD: 5b4aace+.
- SANDBOX RECYCLE GOTCHA: session-8 workspace was wiped — local repo reset to
  "Initial commit" AND .git objects corrupted (refs alive, tree gone; ls-tree
  HEAD empty). FIX: fresh `git clone` (remote has everything; remote URL
  carries the PAT via clone then set-url). NEVER trust a half-materialized
  checkout — `git ls-tree HEAD` is the corruption tell.
- KIT v2.0 DELTAS (design/CHAUKAS-DESIGN-KIT, now also docs/design/ copy):
  grounds renamed+re-valued (Monumental night #06070C / Editorial paper
  #F2F1EC), alpha-ink hairlines, signal set per ground, PANIC GROUND RETIRED
  (§2.3: alarm ramp + signal-red on the same grounds), RN primary target +
  tokens.react-native.ts, montages/live-spec HTML retired → individual renders
  (s01-s18×2 + app-section-* + showcase-*) + full showcase source tree +
  07-RUN/RUN-SHOWCASE.md. Engine/screens.tsx/atoms.tsx/globals.css UNCHANGED.
- SWARM (3 agents): vision reviewer (16 deviations incl. stale-spec-vs-source
  conflict — kit source+renders WON for feed-row cards), law auditor (16:
  FrugalShield brand leak in family SMS, garbled S17 banner, v1 design/
  package dead code, DISK 380 vs 397, credits "Shield Noir" ×14 locales),
  site fixer (montage/live-spec refs, docs/design flat-copy bug I made —
  git mv'd to docs/design/CHAUKAS-DESIGN-KIT/). ALL fixed in 5b4aace.
- Remaining known-good deviations: panic fps 26 (kit-exact), hold-fill ~1.14s
  (kit-exact math vs "2s" copy — kit has same mismatch), demo corpus v1.3
  strings (DEMO-labeled), Weekly dither visibility pause (lifecycle-only for
  now — scroll-offscreen pause needs a LazyList/scrollState hook, deferred).
- BUILD (4GB sandbox): ONE gradle task per invocation even with
  `-Dkotlin.compiler.execution.strategy=in-process --max-workers=1` —
  assembleRelease+bundleRelease+assembleDebug combined OOM-kills the daemon.
  ALWAYS `rm -rf app/build/outputs` before rebuilds + aapt2-badging after —
  stale artifacts masquerade (v2.0.0 fake caught twice).
- Design-system knowledge now lives in-repo: agents should read
  design/CHAUKAS-DESIGN-KIT/01-SPEC/DESIGN_SPEC.md (law) +
  04-COMPONENTS/app-ui/atoms.tsx (primitive contracts) +
  showcase/site/* (taste) before inventing new components.


**Session 8 (2026-12-02): v2.0.0 SHIPPED — MONUMENT/DITHER applied end to end**

- User directive: the uploaded CHAUKAS-DESIGN-KIT (made by another agent, user-confirmed)
  must be applied EXACTLY everywhere and kept IN-REPO. v2.0.0 LIVE:
  https://github.com/namandhakad712/Chaukas/releases/tag/v2.0.0
  (APK 42.1MB + AAB 20.1MB + debug 67.5MB; badging v2.0.0/code 5, label 'Chaukas')
- Commits: e1a9df5 (infra) → 7f518ff (18 screens+nav+site+README) → 2d855fe (pages fix)
- Kit lives at design/CHAUKAS-DESIGN-KIT/ (23 files read in full; 06-LIVE-SPEC is a
  672KB self-contained HTML showcase).
- APP: ui/theme/DitherTheme.kt (exact tokens port + LocalPolarity), Type.kt
  (PlexMono/Inter/InstrumentSerif/NotoDeva TTFs converted woff2→ttf via fonttools),
  ui/dither/Dither.kt (Bayer8 engine, 8 scenes exact math, FilterQuality.None,
  fps-cap, lifecycle pause), ui/kit/Atoms.kt (9 primitives + QuantMatrix),
  ui/screens/{Setup,Shield,Life}Screens.kt (S01-S18, written by 3 porting agents,
  wired to REAL state; kit corpus only under "DEMO CORPUS" labels), MainActivity
  full nav (panic route wrapped in DitherTheme(panic=true)), AboutScreen kit-styled.
  OLD Shield Noir screens + com.frugalshield.design package DELETED.
- Guard: bharosa bypass (TrustedSenderStore BEFORE rules), quiet-hours gate,
  ₹-demand extraction to counter (content never stored), stat_scanned/blocked on S1 path.
- SITE: docs/index.html rebuilt (inline JS temple engine port, kit montages,
  quant matrix; headless-Chromium verified 375px, zero blur/shadow). Pages serves
  /docs only → kit assets COPIED to docs/design/ (symlink escapes publish dir — 404).
- README rebuilt kit-voice (all old claims carried, stale ones dropped).
- BUILD GOTCHAS (session 8): sandbox 4GB — Gradle(-Xmx2048m) + Kotlin daemon both
  resident = OS OOM-kill mid-R8 → artifacts stale/missing with "daemon disappeared".
  FIX: `--no-daemon -Dkotlin.compiler.execution.strategy=in-process --max-workers=1`
  (single JVM, EXIT=0). ALWAYS aapt2-dump-badging artifacts after EXIT=1 — the
  outputs may be the PREVIOUS release's stale files (v1.3.0 masquerading!).
- Brand: app_name = "Chaukas"; applicationId stays com.frugalshield (update path).
- Kit voice: Hinglish headlines are brand voice (hardcoded, per DESIGN_SPEC §5);
  14-locale strings unchanged; S03 language screen binds the REAL 14 locales.
- Deferred: real-device screenshot pass (kit renders shown as design-system renders),
  PAD payload attach, family device sync backend (S14 shows ROADMAP tag honestly).


**Session 7 (2026-12-02): v1.3.0 SHIPPED — release signing + activity log + 14 languages**

- v1.3.0 release LIVE: https://github.com/namandhakad712/Chaukas/releases/tag/v1.3.0
  (signed APK 41.6MB + AAB 19.5MB + debug APK 9.1MB uploaded; badging-verified
  v1.3.0/code 4; apksigner cert SHA-256 == archived fingerprint)
- Commits: af6f704 (v1.3.0 features) → 0cf9561 (build fixes + docs 14 langs)
- v1.3 contents:
  A) RELEASE SIGNING: RSA-4096 30-yr keystore at
     download/frugal-decision-shield-pack/keystore/ (NEVER in git);
     android_app/keystore.properties gitignored; build.gradle.kts imports
     java.util.Properties (Kotlin DSL needs the top-level import, inline
     java.util.* fails) and applies signingConfig only if the file exists.
  B) RecentActivityStore (context/): SharedPreferences ring buffer, 20 rows
     "ts,category,source,isScam" — NO message content. Guard appends on every
     S1-Malicious + every neural verdict. HomeScreen renders real list with
     reasonLabel() token->R.string mapping + relativeTime().
  C) 13 new strings (reason_*/time_*/notif_*) in ALL locales; alert
     notification title = localized "Scam alert" prefix + baked copy title;
     channel description localized.
  D) ur (Urdu) + ne (Nepali) full 92-key locales -> 14 languages; locales_config
     + app_languages arrays; onboarding says 14. i18n generator REBUILT as
     scripts/gen_i18n_v13.py (harvests v1.2 XML -> injects v1.3 keys; fail-closed).
- R8 GOTCHA: security-crypto's Tink pulls errorprone/javax.annotation compile
  annotations -> minifyReleaseWithR8 fails with "Missing class" unless
  proguard-rules.pro carries the 6 -dontwarn lines (they match
  build/outputs/mapping/release/missing_rules.txt exactly).
- GOTCHA (repeat x2): recycles wiped cmdline-tools AND truncated
  platforms/android-34 mid-session ("Failed to find target 'android-34'");
  full sdkmanager reinstall (cmdline-tools + licenses + platform + tools)
  is the fix. Pack release/ dir + docs also wiped once; repo is durable.
- Gradle daemon may get OOM-killed AFTER packaging: artifacts on disk can be
  complete+valid even when EXIT=1 with "daemon disappeared". ALWAYS verify
  outputs (apksigner/aapt2) before rebuilding blindly.
- Deferred to v1.4: ur RTL visual pass (Nastaliq), Play Asset Delivery model
  pack, real-ARM64 bench, Room migration if activity needs >20 rows.


**Session 6 (2026-12-02): v1.2.0 SHIPPED — 6 hardening fixes + 3 languages (12 total)**

- v1.2.0 release LIVE: https://github.com/namandhakad712/Chaukas/releases/tag/v1.2.0
  (APK 66MB + AAB 25MB uploaded; badging-verified v1.2.0/code 3, 11 Indic locales
  + en, permissions now only INTERNET + POST_NOTIFICATIONS)
- Commits: 02428d7 (v1.2.0 features) → 9f8e08d (key-name fix + docs 12 langs)
- v1.2 contents: POST_NOTIFICATIONS runtime ask; BlockSenderStore wired into
  Stage1RuleEngine (blocklist param, instant Malicious, refreshed on reconnect);
  family alert via prefilled smsto: intent (SEND_SMS dropped); dead permissions
  dropped; online single-flight + 10min/12call rate limit; http only to
  loopback/RFC1918; insets on all screens; pa/or/as locales (79 keys each).
- GOTCHA (new): regex sweeping values must NOT match the key attribute —
  onb_body_3's key got rewritten to onb_body_12 / onb_body_১২ (Bengali digits!)
  and broke the build. Fixed by restoring key names in all 12 locale files.
- GOTCHA (new): SDK dirs survive recycling only partially — platforms/android-34
  lost android.jar (empty shell) causing 'Cannot query the value of this
  provider'. Reinstall platform via sdkmanager when this error appears.
- gen_i18n.py now carries 12 locales inline (LANGS + T dict); inject/append
  scripts in /home/z/my-project/scripts/ document how to add more.

**Session 5 (2026-12-02): v1.1.0 SHIPPED — code, release, Pages live**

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
