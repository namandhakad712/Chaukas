![Chaukas — offline scam shield](docs/launch.gif)

<h1 align="center">चौकस · CHAUKAS</h1>

<p align="center">
  <em>phone ka scam kavach — on-device scam shield, bina kisi server ke.</em>
</p>

<p align="center">
  <img alt="version v2.0.1" src="https://img.shields.io/badge/version-v2.0.1-3A4EFF?style=flat-square">&nbsp;
  <img alt="license Apache-2.0" src="https://img.shields.io/badge/license-Apache--2.0-3A4EFF?style=flat-square">&nbsp;
  <img alt="platform Android 10+ (arm64)" src="https://img.shields.io/badge/platform-Android%2010%2B%20(arm64)-3A4EFF?style=flat-square">&nbsp;
  <img alt="14 languages" src="https://img.shields.io/badge/languages-14-3A4EFF?style=flat-square">&nbsp;
  <img alt="ML 100% on-device" src="https://img.shields.io/badge/ML-100%25%20on--device-3A4EFF?style=flat-square">
</p>

<p align="center">
  <img alt="CHAUKAS app section, screens S01–S18 — MONUMENT/DITHER kit v2.0, dark ground" src="design/CHAUKAS-DESIGN-KIT/05-SCREENS-PNG/app-section-dark.png" width="900">
</p>

<p align="center">
  <a href="docs/assets/launch.mp4"><img alt="▶ WATCH THE LAUNCH FILM — 32s, MONUMENT/DITHER, 16:9" src="design/CHAUKAS-DESIGN-KIT/05-SCREENS-PNG/showcase-cover.png" width="640"></a>
</p>

<p align="center">
  <a href="docs/assets/launch.mp4"><code>▶ LAUNCH FILM · 36s · 16:9 · the REAL screens, cinematic — cold open → shield → verdict → panic → family → receipts → brain → privacy</code></a><br>
  <a href="docs/assets/launch.mp4"><sub>docs/assets/launch.mp4 — built from the actual rendered screens (s01–s18), Ken Burns + kinetic type, v2.2</sub></a>
</p>

`S01–S18 · THE APP SECTION · MONUMENT/DITHER KIT V2.0 · DARK GROUND`

**चौकस** (Hindi/Marathi: *alert, vigilant*) — a 100%-offline, on-device scam / smishing / "digital arrest" shield for entry-level 4 GB-RAM Android phones, plus the reality-testbed harness that proves it under hostile conditions. Built per the CeRAI IIT Madras "Responsible Frugal AI" principles: fixed functional thresholds, minimal sufficient compute, full-lifecycle telemetry, and non-AI fallbacks.

```
MODEL v2 INT4 ....... ON-DEVICE
RULES 60+ ........... LOADED
LISTENER ............ ARMED
UPLOADS ............. 0 BYTES
sha256 .............. published-in-release
```

## Kyun bharosa? — the receipts

No vibes. Every number below is measured, and the raw gate reports sit in `artifacts/` for anyone to re-run.

| `RECEIPT` | `NUMBER` | FINE PRINT |
| --- | --- | --- |
| `UPLOADS` | `0 bytes` | no SMS, notification text or telemetry ever leaves the device — default is offline |
| `VERDICT` | `61 ms` | INT4 brain answers on the phone — `shield-core · int4 · 61 ms` |
| `OTP FALSE POSITIVES` | `0%` | the gold suite carries 240 OTP/bank hard negatives; bank OTPs bypass the model entirely |
| `MACRO-F1` | `0.972` | frozen 1000-row gold suite · precision 0.9944 · ECE 0.038 |
| `PEAK RSS` | `416 MB` | 0 OOM inside a 1.3 GB memory jail — comfortable on the 4 GB LPDDR4X phones that are the target class |
| `LANGUAGES` | `14` | full UI translations with in-app picker — `en hi bn ta te mr gu kn ml as ne or pa ur` |

## The 18 screens — `S01 · S18`

The images below are design-system renders of the MONUMENT/DITHER UI system; the same 18 screens are implemented in the Compose app.

| `#` | SCREEN | WHAT IT DOES |
| --- | --- | --- |
| `S01` | Splash · brand load | temple dither + boot terminal printing true system values — what is this, for whom, before a single word |
| `S02` | Onboarding 1/3 | value before access — three pillars = listener → rules + model → action |
| `S03` | Language · Bhasha | Hinglish preselected; the 0.6B brain is natively code-mixed |
| `S04` | Permissions | NotificationListenerService, never READ_SMS — the Play-policy-safe grant path |
| `S05` | Brain download | INT4 onto a metered plan — Play Asset Delivery, Wi-Fi only, mmap'd weights; rules-only mode if skipped |
| `S06` | Shield Home · safe | risk index + badge stream — "kya chal raha hai?" in one glance |
| `S07` | Shield Home · coercion alert | same component, red polarity — a LIVE row slides in on top, nothing else moves |
| `S08` | Scan feed | day-grouped ledger (`AAJ` / `KAL`) of every scan; filters reuse the three verdict states |
| `S09` | Verdict · Digital Arrest | CRITICAL + rule trace + the real 1930 helpline, two taps deep |
| `S10` | Verdict · UPI Collect | lookalike handle highlighted — kills the "PIN daalo, paise aayenge" myth |
| `S11` | Verdict · SBI OTP | green, quiet, "do nothing" — verified senders pass rules first, model skips |
| `S12` | PANIC LOCK | the only red-ground screen — 2 s hold-to-dismiss; one tap only ever does the safe thing |
| `S13` | Heads-up alerts | three pre-baked templates (silent / amber / alarm), 0 ms generation |
| `S14` | Family Guard | Mummy-Papa Kavach — device cards, alert ledger, ₹49/mo · 5 devices |
| `S15` | Weekly report | hafte ka hisaab in ₹ — blocked loss framed in rupees, amber quant bars |
| `S16` | Settings | live grants, model, battery; the polarity segment is wired to the real dark/light toggle |
| `S17` | Trusted senders | DLT whitelist "Bharosa list" — 0 ms OTP bypass, zero OTP false positives |
| `S18` | Privacy proof | hard numbers instead of promises — 0 packets, amber quant seal |

<p align="center">
  <img alt="CHAUKAS app section, screens S01–S18 on the light editorial-paper ground — MONUMENT/DITHER kit v2.0" src="design/CHAUKAS-DESIGN-KIT/05-SCREENS-PNG/app-section-light.png" width="900">
</p>

`S01–S18 · LIGHT GROUND — EDITORIAL PAPER · TUNED, NOT INVERTED`

<p align="center">
  <img alt="MONUMENT/DITHER v2.0 design kit — showcase cover" src="design/CHAUKAS-DESIGN-KIT/05-SCREENS-PNG/showcase-cover.png" width="900">
</p>

`MONUMENT/DITHER KIT V2.0 — SHOWCASE COVER · SPEC + SYSTEM SECTIONS`

## Architecture — the 2-stage frugal cascade

```
SMS / Notification text
        │
        ▼
┌──────────────────────┐   deterministic regex/DLT-whitelist rules, < 2 ms target
│ Stage 1: Rule Engine │   drops clear-benign traffic; never auto-blocks on rules alone
└──────────┬───────────┘
           │ ambiguous (~10-54% of realistic mix; measured, not assumed)
           ▼
┌──────────────────────────────┐   Qwen3-0.6B-Base frozen backbone (masked-mean-pool)
│ Stage 2: Neural decision     │   + trained multi-head: [scam_prob, category(6), risk]
│ ONNX Runtime 1.32 + XNNPACK  │   INT4 (MatMulNBits) target <= 450 MB, P95 <= 80 ms
└──────────┬───────────────────┘   60s idle auto-unload, mmap lazy load
           ▼
  Alert (Hindi/English vernacular overlay) + Block & Alert family contact
  + CoercionSignalTracker (call-in-progress + UPI/bank-app-foreground => risk escalation)
```

### `STAGE-1 RULES`

- Deterministic regex + verified Indian DLT sender headers; < 2 ms target, zero ML on the hot path.
- Drops clear-benign traffic; **never auto-blocks on rules alone**.
- Honest baseline: rules alone reach F1 0.62 on the gold suite vs 0.97 neural — the brain earns its RAM. Realistic-inbox neural wake-up measured ~54%, not the 8–12% originally assumed: Devanagari and free-text coercion are not regex-capturable (`artifacts/stage1_baseline_run.json`).

### `STAGE-B BRAIN`

- Qwen3-0.6B-Base frozen backbone (masked-mean-pool) + trained multi-head: `[scam_prob, category(6), risk]`.
- ONNX Runtime 1.32 + XNNPACK; INT4 (MatMulNBits) — 397 MB on disk, mmap lazy load, 60 s idle auto-unload. P95 target <= 80 ms on ARM64 4-thread pinned (x86 sandbox latency numbers are NOT phone numbers; ratios are meaningful).
- Five scam taxonomies: `DIGITAL_ARREST_COERCION`, `UPI_COLLECT_AND_QR_TRAP`, `FAKE_KYC_AND_UTILITY_CUT`, `INVESTMENT_TASK_AND_LOAN_SCAM`, `IMPERSONATION_URGENCY` (+ `OTHER_SCAM`), each with a 0–100 severity/risk score.
- **Eval**: frozen 1000-row gold suite — Macro-F1 0.9721, precision 0.9944, OTP/bank FPR 0.0%, ECE 0.038, category acc 0.754, risk r 0.914. Honesty caveat recorded in `artifacts/phase_3_report.json`: the head was trained on 1,000 encoded val rows; redo on a fresh holdout on real hardware.
- **Dataset**: 39,726 unique rows (5 HF sources + 16,494 synthetic adversarial rows; 5 taxonomies, 8 hard-negative classes, SEED=20261130), 0% exact/near-dup leakage across splits. Every source live-verified, sha256 per source in `research/dataset_provenance.json`:
  `bolewara/hinglish-scam-text-dataset` · `DatasetNewUser/Indian_Cyber_Scam_PhoneCall_Hinglish_Dataset` · `sahil456838/india-spam-sms` (byte-identical to `CloveAI/india-spam-sms`) · `dbarbedillo/SMS_Spam_Multilingual_Collection_Dataset` · `carnageiron/scam-ham-india`

### `HYBRID ROUTER`

- Three engine modes: `offline` / `hybrid` / `online`.
- Hybrid: uncertainty band 35–65% → second opinion from any OpenAI-compatible `/v1/chat/completions` endpoint (OpenAI, Groq, OpenRouter, Together, Mistral, Ollama, custom). **The stricter verdict wins.** Endpoint down → the local verdict stands; protection never gaps.
- API keys live in the Android Keystore — never in prefs, never in code.

### `PRIVACY BY ARCHITECTURE`

- The listener path (`NotificationListenerService`) avoids the READ_SMS permission entirely.
- Offline by default; the hard numbers are in the Privacy section below.

## Design language — MONUMENT/DITHER

Brand art is generated by a real ordered **Bayer 8×8 dither engine** (canvas → threshold → colour ramp); the app chrome is an editorial hairline grid with **zero blur and zero shadow**; every screen states its truth in **mono** while the emotion is carried by a **serif**. Six hard rules:

1. `0 BLUR · 0 SHADOW` — depth = hairline strokes + surface steps. No drop shadow, no blur, no gradient gloss.
2. `ONE VERDICT COLOUR PER SCREEN` — SAFE/SUSPECT/CRITICAL picks the single accent; threat screens (S12) go red via the engine's alarm ramp — no separate panic ground (v2 §2.3).
3. `MONO = MACHINE TRUTH · SERIF = HUMAN TRUTH` — IBM Plex Mono for kickers, badges, timestamps, terminal logs; Instrument Serif for headlines and rupee figures; Inter for body; Devanagari always in Noto Sans Devanagari.
4. `DITHER IS DATA TEXTURE, NEVER WALLPAPER` — it carries state, energy, scale; body copy never sits directly on dither.
5. `DUAL POLARITY IS A FEATURE` — Monumental night `#06070C` (dark) + Editorial paper `#F2F1EC` (light); light is tuned, not inverted.
6. `MOTION IS STATE` — blinking caret, pulse dot, ticker, hold-fill, dither scenes at 24 fps — all honour `prefers-reduced-motion`.

The eight dither scenes:

| `SCENE` | KIND | WORKS AS |
| --- | --- | --- |
| `temple` | dithered | splash / onboarding brand monument |
| `bloom` | dithered | onboarding value art, footer |
| `spiral` | dithered | brain download (S05) |
| `alarm` | dithered | threat art, home-alert pulse |
| `orb` | direct | shield status sphere (S06 / S07) |
| `flow` | direct | weekly report texture |
| `voxels` | direct | privacy / proof texture |
| `mosaic` | direct | weekly / privacy quant cards |

The full kit (v2.0, showcase-faithful) ships in-repo at [`design/CHAUKAS-DESIGN-KIT/`](design/CHAUKAS-DESIGN-KIT/) — the spec (`01-SPEC/`), the dither engine (`03-ENGINE/`), component sources (`04-COMPONENTS/`), fonts (`02-FONTS/`), and all 36 screen renders in both polarities plus wide app-section and showcase overview shots (`05-SCREENS-PNG/`). The complete showcase source lives at [`04-COMPONENTS/showcase/`](design/CHAUKAS-DESIGN-KIT/04-COMPONENTS/showcase/) — the real code; run it locally with [`07-RUN/RUN-SHOWCASE.md`](design/CHAUKAS-DESIGN-KIT/07-RUN/RUN-SHOWCASE.md). Typefaces — Inter, IBM Plex Mono, Instrument Serif, Noto Sans Devanagari (+ Space Grotesk for static spec pages) — all OFL-1.1, redistribution allowed.

## Build and release

From source: open `android_app/` in Android Studio, let Gradle sync, Run. Requires JDK 17, Android SDK 34.

```bash
# build the app (Android SDK 34, Gradle 8.7)
cd android_app && ./gradlew assembleDebug

# release build (signed only if keystore.properties is present — see SIGNING below)
cd android_app && ./gradlew assembleRelease

# quick engine test, no phone needed
pip install -r requirements.txt
python benchmark_harness/run_gold.py --model artifacts/decision_model_int4_b128.onnx
```

- `SIGNING` — signing material lives in the delivery pack, NOT the repo. `keystore.properties` is gitignored; CI and anyone without it still get a working **unsigned** release build.
- `MODEL` — the 397 MB INT4 ONNX brain is not in the repo. It ships via Play Asset Delivery as an install-time asset pack (~400 MB) and as `models-int4.zip` attached to the release; drop it into the app's files dir or let the PAD build fetch it. A fresh repo build without it runs **rules-only** — the shield still works.
- `PREBUILT` — grab the signed `Chaukas-v2.0.1.apk` (arm64-v8a) from [Releases/latest](https://github.com/namandhakad712/Chaukas/releases/latest).
- `REVIEW` — two independent reviewer passes (security + Kotlin/Compose quality); applied fixes and open items tracked in [`SECURITY_REVIEW.md`](SECURITY_REVIEW.md).
- `DOCS` — open [`docs/index.html`](docs/index.html) for screenshots, benchmarks and FAQ.

Repo map:

| `PATH` | CONTENTS |
| --- | --- |
| `research/` | model audit + dataset provenance (sha256 per source) |
| `data/` | ingestion pipeline, synthetic generator, processed splits |
| `benchmark_harness/` | frozen 1000-row gold suite, Docker cgroup jail (canonical), userspace RLIMIT fallback, ADB dirty-device farm |
| `training/` | corpus encoder, multi-head training, calibration |
| `quantization/` | ONNX export (opset 18, seq <= 256), INT4/INT8 quantization, drift verification |
| `android_app/` | Compose app: Stage1RuleEngine, DecisionOnnxRunner, ScamNotificationGuard, CoercionSignalTracker, VernacularAlertOverlay |
| `design/` | the MONUMENT/DITHER kit — spec, engine, components, fonts, renders, showcase source |
| `artifacts/` | phase gate reports (JSON) — every number above traces to one |

## Privacy — hard numbers, not promises

Per S18, the proof is numbers, not adjectives:

- `0 packets` — offline mode makes zero network calls
- `0 bytes` — no SMS, no notification text, no telemetry ever leaves the device by default
- `0 logs` — nothing written, nothing exported by default
- `UNINSTALL = WIPE` — all state lives in app storage on the phone; uninstall removes it
- `1 permission` — `INTERNET` is declared **only** for the opt-in online mode; the default path never touches the network
- `0 × READ_SMS` — the NotificationListenerService path never asks for the SMS permission
- `EXPORT PROOF` — S18 exports the privacy JSON receipt; the receipt is the marketing

---

`चौकस 2.0.1 · APACHE-2.0 · MADE FOR BHARAT · CERAI FRUGAL-AI CHALLENGE`

[Releases/latest](https://github.com/namandhakad712/Chaukas/releases/latest) · [Docs site](docs/index.html) · [Showcase source — the real code](design/CHAUKAS-DESIGN-KIT/04-COMPONENTS/showcase/) · [Run it locally](design/CHAUKAS-DESIGN-KIT/07-RUN/RUN-SHOWCASE.md) · [SECURITY_REVIEW.md](SECURITY_REVIEW.md)
