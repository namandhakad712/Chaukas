# MEMORY — Chaukas / FrugalShield

**Session 16 (2026-12-05): v2.7.0 SHIPPED — Messages chat UI, haptics, perf round, trilingual guides, 106/106 QA**

- v2.7.0 LIVE: https://github.com/namandhakad712/Chaukas/releases/tag/v2.7.0
  (APK code 13 + 3 guide PDFs + QA report + SHA, all 201). HEAD 7e06b28.
- SANDBOX RECYCLE ate everything mid-session (repo+SDK+keystore+gradle cache
  gone; download/ survived). Recovery path that worked: re-clone → restore
  perf-swarm backups from download/perf-swarm-v2.7/ (7 files, ShieldMigrations
  lives INSIDE ShieldStore.kt:187) → SDK rebuild → keystore #3. KEY #3 NOW:
  v2.5/v2.6/v2.7 users must uninstall before cross-version install. Keystore
  + creds stored in TWO places: download/frugal-decision-shield-pack/keystore/
  AND download/keystore-backup-v270/.
- Owner renames: mascot चौकू/Chaukoo → **चौकस/Chaukas** (Chaukoo reads
  inappropriate). Guides rebuilt trilingual: HINGLISH (primary) / EN / HI,
  9 pages each, all gates pass; source HTMLs + chaukas-fonts.css in download/.
- MessagesScreen (owner demand): Google-Messages chat ledger, newest at
  bottom, ALL/SAFE/SUSPECT/SCAM filters, color verdict + bold risk-% chip
  (bandOf <25/<75/≥75), tap-expand provenance. Honest implied scores (rules
  95 / priors 72 / fallback 60 / unavailable 50 / benign 2). No SMS body in
  storage by law — bubbles show judgment lines + stored sender titles.
- ui/Haptics.kt: tick 12ms / confirm 28ms / alarm 90-70-90 (SCAM only),
  API-29+ guarded, system setting aware; VIBRATE permission added.
  scam_alerts channel vibration [0,480,160,120,160,480] (immutable-channel
  caveat: fresh installs only; setVibrate mirror per-notification).
- Perf round: boot-prefs single handle, memoised Home reads, derivedStateOf,
  remember streams, spring(0.8)+ANIMATOR_DURATION_SCALE gate, UpdateManager
  backoff+structured IO, 105 dead strings trimmed (re-trim skipped in restore
  — needs lint artifacts, negligible size).
- QA: FULL suite 106/106 (43 qa + 26 ui + 22 core + 10 stage1 + 5 migration).
  12k SMS in 614ms; crashlog cap 10; DayStats ≤30; upgrade prefs all shapes.
  Report: download/Chaukas-2.7.0-QA-Stress-Report.md.
- Leak FIXED: CoercionSignalTracker.unregister() (telephony handles released
  in Guard.onDestroy; verified ×50 idempotent). NOTE: B-swarm repaired my
  restore artifacts — CoercionSignalTracker PhoneStateListener needs fully-
  qualified name (no import), and DitherTheme lives at ui/theme/ NOT ui/.
- P2 KNOWN (v2.8): VllmSr.kt:68 quadratic redact regex (25.4s @ 100k chars,
  CrashLog path only); ShieldStore.kt:88,94 non-atomic counter += (₹ receipt
  race, audit-reproduced); P3: RecentActivityStore same-ms title collapse,
  CrashLog.clear() recreates dir.
- README top = docs/launch.gif (PIL-generated, scripts/make_launch_gif.py,
  82KB 288x512 20-frame).
- DitherTheme restore gotcha: perf backup path ui/DitherTheme.kt was WRONG
  (real: ui/theme/DitherTheme.kt) — when restoring backups, verify packages
  match before cp.
- NEXT (v2.8): fix 2×P2 + 2×P3, baseline profile, R8 with device-tested keep
  rules, real-device smoke test on KE5k (owner: adb logcat if issues).


**Session 15 (2026-12-04): v2.6.0 SHIPPED — launch-crash diagnosed+fixed, real icon, safe-mode airbag, visual guide**

- v2.6.0 LIVE: https://github.com/namandhakad712/Chaukas/releases/tag/v2.6.0
  (APK code 12 + visual guide PDF + SHA). 32/32 tests. APK 58.6 MB (minify OFF by design).
- Tecno Spark 6 Go KE5k (API 29) instant crash ROOT CAUSES (not guesses):
  (1) R8 full-mode + EMPTY proguard-rules.pro — mapping.txt proved the
  crashing build ran R8 → ClassNotFound. minify/shrink now OFF; do NOT
  re-enable without device-tested keep rules. (2) OrtEnvironment eager in
  DecisionOnnxRunner ctor reachable during composition; UnsatisfiedLinkError
  is an Error → past catch(Exception). Now lazy + brainArmed catches Throwable
  → RULES-ONLY degrade.
- Airbag: ChaukasApp.installLaunchAirbag() chained AFTER CrashLog.install —
  launch-path crash <15 s → one-shot safe_mode pref → restart → SafeModeRoot
  renders zero-resource fallback (tap-to-retry clears pref). NEVER try/catch
  around composables (K1 compiler rejects; airbag is pref-gated, not try).
- Launcher icon was fake (2 solid colors). Now adaptive: drawable/ic_launcher_{fg,bg,mono}.xml
  + legacy PNGs (scripts/make_icons.py). Verified in-APK: Gc.png center pixel
  cream (233,231,222). @android:drawable/ic_secure removed from ShieldTileService.
- Signing key ROTATED (old keystore lost in sandbox recycle): v2.5.0 users must
  uninstall first. Keystore + creds live in download/frugal-decision-shield-pack/keystore/.
- Visual guide v2.6: 9 pages, mascot चौकू pure-SVG (swappable faces/arms via <use>),
  built by swarm via html2poster per-page + pages.merge (pagedjs still broken —
  --nopaged or poster route). Source HTML + chaukas-fonts.css in download/.
- Play Protect: honest posture — sideload warning is expected; app sends nothing
  off-device; guide page 9 documents "More details → Install anyway".
- Sandbox realities: download/frugal-decision-shield-pack/keystore/ CAN vanish on
  recycle (recovered by regenerating); android-sdk platforms dir can half-wipe
  (package.xml present, android.jar gone) → manual fix: rm -rf platforms/android-34,
  unzip platform-34-ext7_r03.zip from dl.google.com.
- NEXT (v2.7): on-device smoke test still impossible in sandbox (no emulator);
  ask owner for `adb logcat` from the KE5k if v2.6.0 still misbehaves. UX-REVIEW
  fixes #4-15, stringResource wiring, F5 BADA AKSHAR, F7 verdict cache,Play App Signing.


**Session 14 (2026-12-04): v2.5.0 SHIPPED — human-review UX, real i18n, worst-case battery, beginner guide**

- v2.5.0 LIVE: https://github.com/namandhakad712/Chaukas/releases/tag/v2.5.0
  (APK code 11 + bilingual guide PDF + SHA). HEAD bc594f0. 32/32 tests green.
- UX-REVIEW-v2.5.md: 3-persona human review (first-timer/panic/elder-share),
  TOP-15 ranked. MUST-1/2/3 ALL LANDED: red SHIELD BAND HAI row replaces the
  lying green all-clear when listener off; family SMS = warm Hinglish ending
  in "paisa ya OTP maangna = scam. Shak ho to turant 1930"; panic reachable
  from any scam verdict + THREAT chip + deep link. Fix #4-15 in the doc for v2.6.
- i18n swarm fixed the COSMETIC language window: S03 now applies immediately
  (AppCompatDelegate.setApplicationLocales + appcompat 1.7 was already in
  deps), two-way sync API 33+, application-context locale wrap, S03 rows =
  native + EN name + selected tone, 14 locales x 119 voice keys native-quality,
  alert notification pills + family SMS draft localized end-to-end, RTL: mono
  counters pinned LTR, app_languages.xml order fixed, "9 languages" bug fixed.
  Remaining backlog: hardcoded Compose surfaces (Home/verdict/panic) still
  don't consume stringResource — wiring = per-call-site swap, keys all exist.
- Worst-case battery +5 tests (32/32): LANGS integrity, rupees-format edges,
  engine-dial hostile prefs (REAL BUG: missing trim() in EngineDial — fixed),
  adversarial Stage1 (empty/10k/emoji/zero-width/homoglyphs), hostile sender
  fields. Keystore.properties does NOT survive clone reset — regenerate from
  keystore-pack credentials before any release build.
- Delivered Chaukas-Guide-v2.5.pdf (8 pages EN+हिन्दी, creative-flow route,
  Devanagari TTF fetched from google/fonts → ~/.local/share/fonts + pack).
  Noto Devanagari NOT in sandbox system fonts — re-fetch if fonts vanish.
- Sandbox quirks this session: /usr/share/fonts permission denied; pagedjs
  npm-installed into skill dir but script wants its own resolution — used
  --nopaged (Chromium native pagination, fine for flow docs); APK upload
  needs cd to release dir (relative @file).
- NEXT (v2.6): UX fixes #4-15 (onboarding explainer voice lines, settings
  ordering, undo discoverability), stringResource wiring of hardcoded
  Compose surfaces, visual fixes #4-10 from VISUAL-REVIEW-v2.4, F5 BADA
  AKSHAR sweep, F7 verdict cache, Play App Signing migration.


**Session 13 (2026-12-03): v2.4.0 SHIPPED — visual audit + four feature increments**

- v2.4.0 LIVE: https://github.com/namandhakad712/Chaukas/releases/tag/v2.4.0
  (APK code 10 + launch-v2.4.0.mp4). HEAD 322303f. 27/27 tests green.
- Visual swarm delivered docs/VISUAL-REVIEW-v2.4.md (362 lines, WCAG numbers
  computed by scripts/chaukas_contrast_audit.py; separates frame-ghosts from
  live bugs — all 16 PNG frames were stale vs shipped code). Top 3 landed:
  DANGER pill 0xFFD6214F (4.69:1 both grounds), family bloom scrim 150dp+0.55,
  dark cobalt → cobaltBrightDark. Remaining 7 fixes live in the doc for v2.5.
- Feature swarm delivered docs/SPEC-v2.4.md; F5-F10 verdicts: F9 absorbed as
  SPECs 1+2, F6 superseded by v2.3+tile, F5/F7/F10 carried to v2.5, F8 killed.
- Landed: context/DayStats.kt (date-keyed 30d ring riding bumpCounter/
  addRupees choke points — TODAY/weekly receipts honest at last), Saturday
  18:00 DigestWorker (goto=weekly whitelisted in MainActivity), family
  weekly smsto: share (aggregates only), sys/ShieldTileService (QS tile,
  API-34-branched startActivityAndCollapse), ml/EngineDial (CALM/BALANCED/
  TENSE → 0.70/0.60/0.50; router reads dial at fusion site; BALANCED pins
  calibrated 0.60), Settings 3-stop dial row.
- formatRupeesLakh made internal (cross-file use). Sandbox recycled TWICE
  mid-session: keystore r5 generated; full SDK repair chain (licenses hash
  files + cmdline-tools zip + platform reinstall) re-proven twice.
- NEXT (v2.5): visual fixes #4-10 from VISUAL-REVIEW (Term indent rhythm,
  StatTile number kerning, light-polarity parity), F5 BADA AKSHAR sweep,
  F7 verdict cache (beside model-asset publish), F10 1930 companion,
  round-4 audit spot check (pre-cleared), aab/debug artifacts + Play
  App Signing migration.


**Session 12 (2026-12-03): v2.3.0 SHIPPED — honesty layer + heartbeat + inbox + perf + tests**

- v2.3.0 LIVE: https://github.com/namandhakad712/Chaukas/releases/tag/v2.3.0
  (APK/AAB/debug + launch-v2.3.0.mp4; code 9). HEAD 3b62b2b. 26/26 JVM tests green.
- QA swarm round-3 verdict process: NO → NO → "NO, four small conditions" →
  all four landed in this release. Round-2 blockers (honesty layer) closed:
  real clock/status chrome, honest receipts (no REF/SENT fiction),
  CategoryMap → real six families BOTH branches + BENIGN for SAFE,
  rulesPriors counters, privacy screen real stat_net_*/crash retention,
  RULES 16 FAMILIES, notifAlarm quiet-channel variant, unblock reachable.
- Round-3 conditions closed: %20-not-+ ledger encode (+2 regression tests),
  both online branches mapped, offscreen dither gate WIRED (was dead code),
  NOT-A-SCAM gated on stored sender. Auditor: "passes round 4 without
  another full audit" — round-4 spot check remains open.
- NEW: SHIELD HEARTBEAT (work-runtime-ktx 2.9.1; worker touches no lateinit;
  passive stamps on Guard connect + Home resume; brain vital = armed→gone
  only, per thinker narrowing; Home VERIFIED nH AGO row). INBOX-lite:
  200-row ring, title metadata in SEPARATE store (row contract untouched;
  inbox_ledger pref kill-switch), 24h undoable blocks (recent_block_ keys),
  corrections silence sender 30d (correction_ keys, Guard consults first).
- PERF: dither pre-alloc px buffer remember(small), onScreen gate via
  boundsInRoot (WIRED), fps tiers via rememberUpdatedState (not effect key
  — key flap snaps t), real <4GB gate = totalMem (memoryClass is heap!),
  bloom per-petal hoist (pixel-invariant), panic adaptive 40/250ms,
  graphicsLayer deferred reads (pulse/caret), IDLE_UNLOAD 5min debounce +
  onTrimMemory(≥RUNNING_LOW), ONLINE mode skips ESP build per scan.
- TESTS CAUGHT 2 REAL BUGS: 5-5 spaced mobiles (+91 98765 43210) leaked
  past redact → second regex added; "Hears 1000" phantom ₹ → \brs fix.
  Stage-1 URL rule is narrower than assumed → priors path adjudicates.
- RECURRING SANDBOX DAMAGE (session 12 again): keystore r4 generated
  (recycle-ephemeral; Play App Signing = production fix); SDK licenses dir
  wiped → write the 2 hash files directly; platforms/android-34 dir
  survives but package.xml truncates → rm + reinstall via cmdline-tools;
  gradle daemon OOM-kills after 2-3 consecutive builds → run
  assembleRelease alone, retry once.
- Release pipeline: one-command pattern proven (build → pack/release/ +
  SHA256SUMS → commit/tag/push per-command token → release API → 4×201).
- NEXT (v2.4): round-4 audit spot check (auditor pre-cleared), UX-review
  remaining P2s (TODAY vs lifetime counters date-keyed, update-check
  states landed already, engine-coupled provider guard), proposals
  F5-F10 from FEATURE-PROPOSALS, model asset publish + SHA pin (OTA gate
  honest UNPUBLISHED), Compose UI tests for inbox/heartbeat flows.


**Session 11 (2026-12-03): v2.2.0 SHIPPED — production-grade pass + real-screen launch film**

- v2.2.0 LIVE: https://github.com/namandhakad712/Chaukas/releases/tag/v2.2.0
  (APK/AAB/debug + **launch-v2.2.0.mp4 36s, 3.6MB**; code 8). HEAD 3963aab.
- **QA SWARM VERDICT WAS "NO"** — 4 P0s ALL CLOSED in this release:
  (1) reboot crash-loop → ShieldStore.init in ChaukasApp (idempotent);
  (2) dead alert actions → explicit component PendingIntents + Block keys on
  ADDRESS ONLY (package-block had silenced ALL of WhatsApp, no unblock path);
  (3) rules-only fail-safe → absent engine = neuralPriors verdict (≥2 of
  threat/money/urgency → SUSPECT 0.72), never isScam=false;
  (4) bounded ONNX spin-wait (was: one leaked worker per notification).
- P1/P2: vllm-sr → /v1/systemone dispatch (preset was unreachable by
  construction); POST_NOTIFICATIONS = PermStep 01 + Home ALERTS OFF row;
  ModelTransfer path = models/decision_model_int4.onnx (shared with runner);
  verify-on-poll rescues missed broadcasts; nav payloads Uri.encode +
  ledger comma-join parse; keystore wipe → engine OFFLINE + config_wiped;
  benign scans counted; RULE MATCH not 0.99; category map to 6 families;
  SHIELD STATUS card; debug bench stats (scans/blocked/cloud/net/cache-hit).
- **net/ApiClient** (v2.2.0 architecture): ONE transport — https-only law,
  ConnectivityManager gate (fail-fast), per-host exponential backoff ledger
  (429 Retry-After), 24h disk verdict cache keyed on REDACTED text,
  stat_net_* counters. VllmSr + OnlineScamAi ride it; objects keep parsing.
- **FILM v2.2 = REAL screens** (the "AI slop" verdict fixed): s01–s18 kit
  PNGs, editorial split alternating sides, eased Ken Burns (pre-scaled art
  + eased crop), kinetic serif line reveals, 0.5s crossfades w/ scale punch,
  dither ambient ONLY behind phone, light beat on s15, drone bed.
  Generator: scripts/make_launch_video_v22.py (dither_tile must be
  .resize((W,H)) — learned the hard way). 36s, 864 frames, 3.6MB.
- DOCS: editorial startup pass (type scale custom props, prose −45%, 8 real
  screens in phone frames w/ theme swap, 5 new components, sticky nav;
  29/29 playwright checks). docs/UX-REVIEW-v2.2.md (10 moments of truth)
  + docs/FEATURE-PROPOSALS-v2.2.md (10 ranked bets: SHIELD HEARTBEAT,
  TRUST-BUT-VERIFY, NOTIFICATION INBOX top-3).
- SIGNING: rotation-3 keystore (sandbox recycle ate rotation-2 pack; PAT
  lacks gist scope → vault idea dead). Keystore is recycle-EPHEMERAL;
  production path = Play App Signing (rotation pain disappears).
- SDK fragility after recycles: android.jar corrupts half-open → force
  reinstall platforms;android-34 + cmdline-tools; gradle daemon dies after
  3 consecutive builds → run assembleRelease alone.
- NEXT (v2.3): proposals 1-3 from FEATURE-PROPOSALS (heartbeat, trust-but-
  verify, inbox), model asset publish + real SHA pin (OTA gate is honest
  UNPUBLISHED until then), re-run QA swarm journeys 1-3.


**Session 10 (2026-12-02): v2.1.0 SHIPPED — system layer + launch film + light-mode site**

- v2.1.0 LIVE: https://github.com/namandhakad712/Chaukas/releases/tag/v2.1.0
  (APK 42.2MB / AAB 20.2MB / debug 67.5MB / **launch-v2.1.0.mp4 10.3MB**;
  code 7). HEAD: 466fe25+.
- **CERT ROTATION**: pre-v2.1 keystore lost in a sandbox recycle → NEW keystore
  (same DN), documented in keystore pack CREDENTIALS. v2.0.x installs need one
  uninstall. LESSON: keystore lives ONLY in download/ pack — recycle wiped it;
  consider an encrypted backup path OUTSIDE the sandbox for the next rotation.
- v2.1.0 SYSTEMS: ChaukasApp (crash handler+channels+auto-update),
  sys/CrashLog (redacted, share-sheet send), sys/UpdateManager (releases
  check, semver-safe), sys/ModelTransfer (SYSTEM DownloadManager OTA brain:
  streamed SHA-256 gate, atomic install, fail-closed pin → honest
  UNPUBLISHED state until the model asset is real — publishing the asset +
  real SHA pin is the next repo action), sys/VllmSr (System One
  /v1/systemone decision verdicts + strict norn-1 explainer + ping; PII
  redaction HARD-WIRED into OnlineScamAi too), ProviderSheet (B3 fix —
  config entry UI), DebugScreen (route 'debug', lifecycle-gated poll),
  session last-tab restore, paytm/PhonePe/GPay in WATCHED_PACKAGES.
- REVIEW SWARM (2 agents) verdict was FAIL with 4 blockers — all closed in
  466fe25: staging-path mismatch, 397MB readBytes OOM, unreachable provider
  config, raw-PII egress under a "PII redacted" label. SITE bug: toggle
  showed sun+moon together (CSS specificity) — fixed. FILM: generator now
  committed (scripts/make_launch_video.py), drone audio bed added.
- vLLM-SR API (app.vllm-sr.ai): OpenAI-compatible /v1 + System One typed
  decisions (/v1/systemone, no text gen, probabilities+confidence — ideal
  scam verdicts); free sk-vsr- key via PoW (user pastes; in-app PoW key
  creation = future); 429 Retry-After + daily UTC quotas; EVERYTHING is
  logged for training — redaction before egress is non-negotiable.
- FILM PIPELINE: scripts/make_launch_video.py (numpy Bayer 8×8 offscreen
  320px → NEAREST upscale; law-true scrims; 7 scenes) → ffmpeg h264+aac.
  Stream indices: video=0, lavfi sines=1/2 ([1:a][2:a] — [0:a] is the VIDEO).
- SITE: docs/index.html = dual polarity (CSS vars + [data-theme]), GSAP +
  fallbacks, 11 components, browser-verified 375px. live: Pages redeploys
  on push.
- ROADMAP at docs/ROADMAP.md (3 horizons + kill list; debts: paytm NOW
  watched, CoercionSignalTracker still unwired, runStage2 dead).
- PACK sync: download/frugal-decision-shield-pack/{release,keystore,docs,
  MEMORY,README}. Pack lost non-release dirs in the recycle (keystore had
  to be regenerated) — pack is NOT recycle-safe.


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
