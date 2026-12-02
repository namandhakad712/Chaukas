# CHAUKAS · ROADMAP

**`DOCS/ROADMAP.MD · v1.0 · 2026-12-02`**
**`BASELINE: v2.0.1 (versionCode 6, HEAD 5b4aace+) · v2.1.0 IS THE FIRST SLOT THIS PLAN FILLS`**

One-line thesis: the verdict engine already works on the phone — the next six months are about getting real traffic into it reliably, closing the distribution hole, and never breaking the `UPLOADS 0 BYTES` promise while we scale.

**How to read this doc**

- Every TODAY claim traces to a file at HEAD. If a claim could not be confirmed in code, it is marked `verify`.
- Horizon items may SET target metrics; TODAY carries only numbers that exist in the repo (gate reports, code constants).
- Acceptance criteria are tables because a bet without a number is a wish.

---

## 1 · TODAY — v2.0.1 BASELINE (`WHAT ACTUALLY SHIPS`)

1. **Live capture.** `ScamNotificationGuard` (NotificationListenerService) watches exactly 7 packages: AOSP SMS, Google Messages, Samsung Messages, WhatsApp, Telegram, Truecaller, Messenger. paytm is NOT watched. [android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt]
2. **Two-stage cascade.** Stage 1 is one compiled regex engine (~15 pattern families: DLT header allow-list, apk-link / shortener / raw-IP / brand-lookalike / bad-domain hard-catches, OTP/txn/delivery/PNR benign shapes, urgency/threat/money escalators) feeding Stage 2. The README's "RULES 60+" is showcase copy — count in code is ~15 families; `verify` before quoting anywhere. [filter/Stage1RuleEngine.kt]
3. **The INT4 brain.** ONNX Runtime 1.32 + XNNPACK, mmap lazy-load from `filesDir/models/`, 4 intra-op threads, SEQ_LEN 256, 60 s idle auto-unload, and a fallback tokenizer that keeps the pipeline alive if the HF binding is missing. [ml/DecisionOnnxRunner.kt]
4. **Model distribution is manual.** There is no downloader and no PAD asset pack in gradle. S05 honestly prints "PAD payload not attached to this build — sideload model file or install via Play". The 397 MB INT4 lives in the GitHub release as models-int4.zip (352 MB) — a user must fetch it themselves. This is the single biggest hole in the product today. [DecisionOnnxRunner.get, ui/screens/SetupScreens.kt S05, app/build.gradle.kts]
5. **Hybrid router.** OFFLINE (default) / HYBRID (uncertainty band p ∈ [0.35, 0.65], fail-safe fusion: the more-suspicious reading wins) / ONLINE (local verdict is the floor; any failure silently falls back). Rate limit 12 calls / rolling 10 min; single-flight on text hash; counters bumped in one place only. [online/HybridRouter.kt]
6. **Cloud is any OpenAI-compatible endpoint.** HTTPS enforced for public hosts, HTTP only for loopback/RFC1918; API key in Android-Keystore-backed EncryptedSharedPreferences. The FULL message text is sent verbatim — no redaction layer exists. [online/OnlineScamAi.kt, online/KeyStoreHelper.kt]
7. **Vernacular alerts.** 7 pre-baked bilingual Hindi+English copy cards (6 scam categories + rule fallback), zero generation latency, delivered as heads-up notifications (no SYSTEM_ALERT_WINDOW — Play-safe). Actions: block sender, dial 1930, prefilled family SMS via `smsto:` intent — no SEND_SMS permission. [ui/VernacularAlertOverlay.kt]
8. **Bharosa bypass + blocklist.** 6 default trusted DLT headers pass before engine and model (0 ms OTP path, zero OTP false positives by design); the user's blocklist is checked before every other rule. [context/TrustedSenderStore.kt, Stage1RuleEngine.isBlocked]
9. **Honest ledgers.** 20-row activity ring buffer (ts/category/source/isScam — no content), ₹-demand regex extraction into a counter (amount stored, text never), quiet hours 22:00–07:00 honoured by the Guard, and the S14 family plan carries a visible ROADMAP tag because billing does not exist. [context/RecentActivityStore.kt, context/ShieldStore.kt, ui/screens/LifeScreens.kt S14]
10. **Receipts corpus.** Frozen 1000-row gold suite gates every rebuild (Macro-F1 0.9721, OTP/bank FPR 0.0, ECE 0.038, peak RSS 416 MB inside the 1.3 GB memory jail) plus an ADB benchmark farm. All latency numbers are harness numbers — the real-ARM64 bench is still open. [artifacts/phase_4_report.json, benchmark_harness/]

**Debts already on the books:** `CoercionSignalTracker` is instantiated but `applyCoercionMultiplier` has zero call sites (the manifest documents the missing permissions honestly); `runStage2` in the Guard is dead code (HybridRouter owns Stage 2); the family-alert body constant still carries the old "FrugalShield" brand `verify`; demo corpus strings feed S06/S08/S09–S11 under explicit DEMO labels.

---

## 2 · HORIZON 1 — v2.1 + v2.2 (`UX BETS · THE NEXT TWO RELEASES`)

Thesis: the model is not the bottleneck — the minutes between install and the first real block are, and the family alert must survive a phone with no SMS plan.

### H1.1 · ONBOARDING → FIRST BLOCK < 60 S

**Problem.** Ramesh in Indore installs from a WhatsApp forward. Today the setup wall is S05 — 397 MB on a metered plan, and the honest state is "sideload it yourself". He never gets there. The shield must protect from second zero, brain or no brain.

**Bet.** Rules protect immediately; the model downloads in the background after the shield is armed. First block = a rules verdict on a real scam inside the first minute. The model step becomes a passive receipt, not a gate.

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| A | Cold install → listener granted → shield ARMED | ≤ 60 s, ≤ 3 taps | scripted emulator run + manual device log |
| B | Rules-only first block: seeded scam SMS during onboarding | overlay fires ≤ 5 s after grant | instrumented test with fixture corpus |
| C | Shield armed with model absent | rules-only banner prints `MODEL PENDING`, never fake READY | ShieldStore.brainArmed=false path test |
| D | Model-step abandonment | < 15% skip (local funnel counter) | KeyStoreHelper counter `funnel_model_skip` |

**Design implications.** Receipts law: ARMED must print the true pipeline (`RULES ONLY · MODEL PENDING`). Law §1.2 (one verdict colour per screen) — the banner is amber, not red; nothing is wrong. S05's spiral scene stays as art, not as a wall.
**Risk.** Rules-only recall on Hinglish scam text is unmeasured — ship the claim only after the fixture pass rate exists (H1.2 fixtures).

### H1.2 · NOTIFICATION-CATCHER COVERAGE MATRIX

**Problem.** paytm is not in WATCHED_PACKAGES. A "KYC expires today, tap to update" push from the real paytm app walks straight past the shield — and it is the exact pattern behind fake-KYC drainers.

**Bet.** A per-app fixture matrix of REAL captured notification shapes (title vs EXTRA_TEXT vs EXTRA_BIG_TEXT vs bundled), snapshot-tested in CI, with a documented checklist for adding an app.

| APP | WATCHED TODAY | FIXTURES NEEDED | TEST PLAN |
|---|---|---|---|
| SMS (AOSP/GMessages/Samsung) | yes | OTP, txn, digital-arrest Hinglish seeds | Stage1Verdict unit matrix |
| WhatsApp | yes | personal chat, "papa ka dost" forward, group msg with APK link | listener replay harness |
| Telegram | yes | task-scam job offers, loan-APK channel posts | same replay harness |
| paytm | NO | collect-request push, KYC/QR bait push | add pkg + fixtures + manual device pass |
| Truecaller / Messenger | yes | spam DM templates | replay harness |

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| A | Every watched package has golden fixtures | ≥ 10 per package, real captures only | repo fixture dir + CI snapshot test |
| B | paytm decision made | watched or documented-out with reason | PR + code comment in WATCHED_PACKAGES |
| C | Unknown-package policy | default-deny documented (no silent scope growth) | manifest comment updated |
| D | Fixture regression gate | no verdict change without explicit fixture update | CI diff on classification snapshot |

**Design implications.** Feed rows (spec §4) gain a mono 8px provenance chip per app — the user should see WHERE a verdict came from.
**Risk.** Notification extras vary wildly across OEM/app versions; fixtures must come from real captures, never invented strings, or the matrix lies.

### H1.3 · VERDICT CONFIDENCE UX — WHEN TO SHOW p, WHEN TO HIDE

**Problem.** A p-value is a UI bug for Mummy. But the power user filing a 1930 complaint wants the evidence line and the confidence.

**Bet.** Three-tier disclosure tied to the router's paths: rules verdicts show the reason token (deterministic — no probability exists); local-neural verdicts show badge + one Hinglish evidence line with p tucked behind a details tap; uncertainty-band verdicts say "pakka nahi — khud verify karo" honestly instead of false precision.

| VERDICT PATH | UI SHOWS | NEVER SHOWS |
|---|---|---|
| rules Malicious | reason chip (`apk-link`) + category copy card | any number |
| rules Benign | nothing — silence is the UX | — |
| local neural | verdict badge + evidence line; p behind one tap | raw p on the alert card |
| uncertainty band | honest "not sure" state + 1930 CTA | false precision |
| online (opt-in) | provenance chip `model: <name>` | the API key, raw JSON |

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| A | Raw floats on alert surfaces S07/S09/S10/S11 | 0 | UI grep + screenshot pass |
| B | One-glance test (spec §7.4) | verdict readable < 1 s at arm's length | manual pass, 5 reviewers |
| C | p shown only where calibration holds | detail view only, ECE-backed | gold-suite ECE ≤ 0.064 (int4, measured) |

**Design implications.** Law §1.3: mono type = machine truth, so probability lives as a mono micro-chip in the detail view only. Law §1.2: the details tap does not introduce a second accent colour.
**Risk.** Play reviewers and power users may read hidden p as dumbness — the detail tap must be one gesture away, and the evidence line must cite the concrete pattern (lookalike domain, urgency + money).

### H1.4 · FAMILY ALERT DELIVERY RELIABILITY

**Problem.** The "family ko batayein" action opens a prefilled SMS — which dies silently on a data-only Jio SIM (the default now), and nobody knows it failed. A coercion victim's family is exactly who must not be a silent failure.

**Bet.** A delivery ladder with honest state: WhatsApp share intent → prefilled SMS (`smsto:`) → clipboard + share sheet. The alert ledger records what actually happened (`SENT-VIA/WA`, `SENT-VIA/SMS`, `FAILED`) — never a fake checkmark.

| # | CASE | BEHAVIOUR | MEASURE |
|---|---|---|---|
| A | No family contact set | setup nudge fires on the first real alert | funnel counter |
| B | Data on, WhatsApp installed | WA share intent with drafted Hinglish alert | emulator test |
| C | No data, SMS plan | prefilled smsto: works offline | airplane-mode device test |
| D | Neither | clipboard + toast; ledger row FAILED | unit test |
| E | Brand | family text says Chaukas, not FrugalShield — fix the constant | grep gate in CI |

**Design implications.** Honesty law (ShieldStore header: "PAUSED is shown, not hidden") — FAILED is amber in the ledger, never hidden, never red (red is the scam's colour, law §1.2).
**Risk.** Background activity starts are restricted on Android 10+; the ladder must fire from notification actions (allowed) — verify on 14/15 before shipping.

### H1.5 · REGIONAL LANGUAGE QA LOOP

**Problem.** 14 locale files ship (92 keys each) but nobody has read a Telugu scam alert on a 4 GB phone at noon sunlight. Scam grammar is regional: TN = Aadhaar-expiry + loan apps; WB = chit-fund revival; the Hindi belt = KBC lottery and digital arrest.

**Bet.** A standing loop: per-language fixture pack (5 real scam texts per seeded language, sourced monthly from public cyber-cell advisories and news reports — never scraped private chats), snapshot verdicts, native-speaker review rotation.

| # | CHECK | CADENCE | GATE |
|---|---|---|---|
| A | Fixture verdicts per seeded locale | monthly | no regression on the pack |
| B | Locale UI pass (fonts, truncation, ur RTL) | per release | screenshots in PR |
| C | Native-speaker review of alert copy | quarterly | sign-off recorded in repo |
| D | New scam pattern ingestion | monthly | pattern → regex + fixture pair |

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| E | Seeded languages with real-corpus fixtures | hi, bn, ta, te, mr by v2.2 | fixture dir |
| F | ur RTL visual pass (deferred since v1.3) | closed in v2.x | screenshot set |
| G | Hardcoded English in alert actions | 0 | grep gate on overlay strings |

**Design implications.** Law §2.5: Devanagari always Noto Sans Devanagari; content law "Hinglish default voice" — regional verdict lines follow the same one-sentence + evidence shape.
**Risk.** Fixture sourcing without touching real users' private messages is a discipline, not a given — public advisories and synthetic seeds only.

---

## 3 · HORIZON 2 — v2.3–v2.5 (`SYSTEM BETS · THE QUARTER`)

Thesis: v2.x proved the judge works; this quarter makes the courthouse load-bearing — distribution, privacy, power, and the first honest copy experiment.

### H2.1 · MODEL DOWNLOAD MANAGER HARDENING

**Bet.** Today there is NO downloader (TODAY #4). Build a WorkManager fetch of the model archive with: sha256 fail-safe (wrong hash = delete + retry, never reach `filesDir/models/`), resume across reboot (HTTP Range against the release asset / future PAD), metered policy default Wi-Fi-only with explicit "download on data" consent, and a disk preflight (397 MB + working copy on a 32 GB phone with 4 GB free = refuse honestly).

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| A | Resume survives force-stop + reboot | yes, byte-exact continuation | adb soak test |
| B | Hash mismatch never reaches the model path | 0 loads on bad hash | fail-safe unit test |
| C | Metered bytes without consent | 0 | NetworkPolicy test |
| D | S05 progress honesty | real bytes/total, no fake bar | UI + terminal state audit |

**Design implications.** S05 spiral scene stays; the terminal prints REAL state (`DOWNLOADING 214/397 MB`, `HASH FAIL — RETRY 2`) — receipts law.
**Risk.** GitHub release-asset latency in India is real; PAD via Play (H3.4) fixes it properly but Play comes later — the downloader must stand alone first.

### H2.2 · CLOUD PRIVACY ARCHITECTURE

**Bet.** Today `OnlineScamAi` ships the full text verbatim (TODAY #6). Build the redaction pipeline in front of every cloud call: OTP/transactional digits masked, sender headers pseudonymized, amounts preserved (they carry the scam signal), optional strict mode = template-only requests; a per-day token budget guard on top of the existing 12-calls/10-min cap; key rotation UX (new key into encrypted prefs, old key wiped, rotation timestamp shown on S18).

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| A | PII leakage in redacted payloads | 0 on a 50-text unit suite | grep + manual audit suite |
| B | Daily budget enforced offline | hard cap, local counter | unit test across midnight |
| C | Keys in logs | 0 | log audit (`verify` current state) |
| D | Verdict quality delta with redaction ON | measured, published | gold-suite subset with/without |
| E | S18 receipt | prints redaction state as a receipt | UI audit |

**Design implications.** S18's quant-matrix receipt gains a `REDACTED FIELDS` row — honesty law; strict mode is a segmented control on S16 (spec §4 segmented control).
**Risk.** Over-redaction kills cloud verdict quality — measure the delta (criterion D) before defaulting strict mode ON for anyone.

### H2.3 · CRASH TELEMETRY ETHICS

**Bet.** Opt-in only (default OFF), local-first crash journal (ring buffer in filesDir), export = user-initiated share sheet. SMS/notification content never enters the journal — the Guard already logs reason tokens only; turn that contract into a lint test.

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| A | Network sends in the offline build | 0 | grep gate + manifest review |
| B | Content fields in journal schema | none, by construction | schema lint |
| C | Consent UX | one screen, one switch, plain Hinglish | copy review |
| D | Opt-in default | OFF | code + UI audit |

**Design implications.** S16 settings row with honest mono state `OPT-IN · OFF` — the same "PAUSED shown, not hidden" law.
**Risk.** Without telemetry we fly blind — that is the accepted price; local funnel counters carry the load, and the fly-blindness is itself a trust feature.

### H2.4 · BATTERY / THERMAL BUDGET

**Bet.** Enforce the 35–70 ms inference budget on real 4 GB ARM64 devices: adb_farm bench on 3 physical devices of the ₹8–12k class, battery scribe (BatteryManager deltas per 100 verdicts), thermal-throttle detection, and a guard rail — thermally throttled or battery < 15% flips to rules-only mode with an honest banner.

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| A | Inference latency on ARM64 | P50 ≤ 70 ms, P95 ≤ 120 ms | adb_farm report (replaces harness-only claim) |
| B | Battery cost in a 24 h soak with realistic traffic | < 1.5%/day | BatteryManager deltas |
| C | Idle unload verified in soak | session unloaded after 60 s | logcat |
| D | Thermal/battery guard rail | flips to rules-only, banner shown | forced-condition test |

**Design implications.** S16's battery row already reads live state — it must print the MEASURED number, not a promise (receipts law). Rules-only banner reuses H1.1's amber partial state.
**Risk.** The device class may miss P95 — then the SLA becomes documented per device class and Stage 1 routing tightens (more benign drops) instead of shipping a hot phone.

### H2.5 · ONBOARDING COPY A/B — HINDI vs HINGLISH

**Bet.** S02's three-pillar copy, two arms: pure Devanagari vs current Hinglish. Primary metric: permission-grant rate; secondary: model-step completion. Assignment is a local hash — no server, ever.

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| A | Assignment | deterministic local hash, sticky | unit test |
| B | Funnel separation | counters differentiate arms locally | KeyStoreHelper counters |
| C | Read discipline | pre-registered: ≥ 200 runs per arm before reading | note in repo, no peeking |
| D | Result receipt | outcome printed on S16 when read | UI state |

**Design implications.** Content law says "Hinglish is the default voice" — this is the first time we TEST that law instead of asserting it; whatever wins becomes the law's evidence, and the law updates.
**Risk.** Sample size on an offline app is tiny; pre-register patience (criterion C) or skip the read — a read at n=40 is numerology.

---

## 4 · HORIZON 3 — v3.x (`STRATEGIC BETS · THE HALF-YEAR`)

Thesis: v3 decides whether Chaukas stays one phone's shield or becomes a community's — without ever shipping a message to a server.

### H3.1 · FEDERATED RULE UPDATES (DP SKETCH)

**Bet.** Community blocklists without raw SMS upload: the device computes per-pattern-family hit counts (integers, never text), adds Laplace noise per a differential-privacy sketch, and only the noisy aggregate leaves IF the user opts into "community pulse". The server publishes aggregated prevalence; the rules engine auto-refreshes patterns above a prevalence floor.

**Sketch (documented, not shipped):** epsilon ≈ 1.0 per report; noise = Laplace(Δ=1, ε) on per-family counts; no per-sender buckets; report ≈ 200 bytes/month; prevalence floor set so a single noisy count can never flip a rule.

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| A | Text fields in the report schema | 0 | schema lint gate |
| B | DP mechanism distribution shape | unit-tested | statistical test on simulated reports |
| C | Opt-in default | OFF; S18 shows `COMMUNITY PULSE: OFF` | UI audit |
| D | Report size/frequency | ≤ 200 B, ≤ 1/month | payload audit |

**Design implications.** S18 receipt extends again — the privacy screen is the product's spine. Cobalt stays out of chrome (law §2.4); community pulse gets a mono receipt, not a celebration screen.
**Risk.** Noisy aggregates can be poisoned by fake installs — bound contribution to Play-signed installs (H3.4 dependency), or don't ship.

### H3.2 · ON-DEVICE DISTILLATION

**Bet.** Distill the cloud teacher's verdicts (d3-flash-class model run on the gold suite + regional fixtures) into the INT4 student; ship as a quarterly Play Asset refresh with the same gate ritual as every rebuild.

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| A | Student vs teacher on frozen gold suite | Macro-F1 within 2 points | phase-4-style gate report |
| B | OTP/bank false positives | 0.0, hard gate | gold suite — train never ships on any miss |
| C | Latency delta | ≤ +10 ms vs current INT4 | adb_farm |
| D | Provenance | sha256 published per refresh | release notes |

**Design implications.** S05 terminal gains a `BRAIN v<date>` line — receipts law; no auto-update without the hash gate (H2.1 machinery reused).
**Risk.** The teacher is itself biased on code-mixed text; the regional QA loop (H1.5) is the upstream dependency — skip a quarter rather than distill from a weak teacher.

### H3.3 · VOICE-CALL SHIELD

**Problem.** Digital arrest lives on the voice channel, and the coercion tracker is built but unwired (TODAY debts).

**Bet.** Two phases. First: wire `CoercionSignalTracker` properly — READ_PHONE_STATE + PACKAGE_USAGE_STATS with real permission flows, multiplier applied in the router. Second: Android CallScreeningService integration for incoming unknown-number calls — real-time digital-arrest keyword detection on screening events (no audio recording), 1930 CTA surfaced mid-call.

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| A | Coercion multiplier verifiably changes verdicts | yes on fixture | unit: same text ± call/bank-foreground context |
| B | Audio recording | never — metadata and screening events only | manifest + policy audit |
| C | Mid-call card | two actions only: CUT CALL / 1930 | UI audit |
| D | Battery delta with call screening | measured and published | soak test |

**Design implications.** Threat styling law §2.3: on a threat screen information shrinks, actions grow — the mid-call card is the purest expression of that law in the whole app.
**Risk.** Play policy on call screening plus OEM variance (Xiaomi's default dialer ignores CallScreeningService on some builds) — ship behind a capability check and say so honestly.

### H3.4 · PLAY STORE PUBLISHING PATH

**Bet.** Keep the manifest at INTERNET + POST_NOTIFICATIONS + NotificationListener — declare the stance in the listing: no READ_SMS ever; user-forwarded SMS (share-into-app) is the only SMS content that enters beyond notification text; the 397 MB brain ships as a PAD install-time pack.

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| A | Policy pre-review checklist | done before submission | repo doc |
| B | PAD pack carries the model | yes — kills the sideload flow | build.gradle + internal test track |
| C | Permissions declaration form | matches manifest exactly | submission artifact |
| D | First submission verdict | documented either way | repo note |

**Design implications.** S04 permission copy rewritten to Play-declaration language, same Hinglish voice; S05's sideload terminal state finally retires.
**Risk.** Play review of listener apps is opaque and slow — the GitHub-release path stays first-class regardless. Never a Play-only cliff; distribution redundancy is a feature of the threat model.

### H3.5 · MONETIZATION HONESTY

**Context.** The S14 card says ₹49/mo · 5 devices with an honest ROADMAP tag. The decision cannot stay deferred.

**Decision: keep the core free; family sync ships as a free relay; funding = donations, not a subscription.** Reasoning: (a) the buyer of a ₹49 plan is exactly the demographic the shield exists for — gating protection behind a paywall for elders collapses the value proposition; (b) a subscription needs a backend (billing, accounts, entitlement checks), which contradicts the 0-byte architecture — UPI/GitHub-Sponsors donations hold no server-side power over the user; (c) the trust brand (`UPLOADS 0 BYTES`) IS the product; monetization that requires identity breaks it. Family alert relay therefore extends H1.4's ladder (WhatsApp/SMS relay of verdicts to the family contact), never a gated tier.

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| A | Verdicts/alerts/rules behind a paywall | 0 — lint: no entitlement check on decision paths | CI gate |
| B | S14 plan chip | `FREE · CONSIDER CONTRIBUTING` amber mono | UI audit |
| C | Contribution ask | dismissible, never during an active threat | UX rule |

**Design implications.** S14 keeps device cards and the alert ledger; the ₹49 copy dies with this roadmap — an honest tag beats an aspirational price.
**Risk.** No revenue is a sustainability risk — accepted explicitly; the kill list (no ads, no data sale) makes every other path a betrayal of the receipts.

---

## 5 · KILL LIST (`WHAT WE DELIBERATELY WILL NOT DO`)

| NEVER | WHY, ONE LINE |
|---|---|
| Always-on VPN / packet filter | we judge messages, not packets — a VPN is battery theatre and a Play-policy magnet |
| Selling or "sharing" any data | the brand is `UPLOADS 0 BYTES`; one export button kills the company |
| Ads or offer walls anywhere | an ad SDK inside a scam shield is a scam with extra steps |
| Social-feed or browser content scanning | NotificationListener is the boundary; beyond it we are the malware |
| Auto-replying on the user's behalf | a shield that talks is a sock puppet with your name on it |
| Auto-blocking senders without a user action | rules never auto-block alone — the Stage-1 contract is law |
| READ_SMS / SEND_SMS / contact upload | the manifest documents their absence; they stay absent |
| Background audio or call recording | call shield reads metadata and screening events; a recording shield is a stalker |
| Chatbot companion in v2.x ("ask AI about this message") | the verdict is the product; a chatbot is an unbounded liability with no frugal budget |
| A third ground, neon gradients, glassmorphism, blur | the kit is law; taste drift is how design systems die |

---

## 6 · OPEN QUESTIONS (`GENUINE UNKNOWNS · WHAT EVIDENCE WOULD RESOLVE THEM`)

1. **What is real latency and RSS on the ₹8–12k ARM64 class?** All current numbers are harness numbers. Evidence: adb_farm run on 3 physical devices (H2.4 gate A).
2. **What is rules-only recall on Hinglish and regional scam text?** The gold suite proves the model, not the regex floor that H1.1 leans on. Evidence: per-language fixture pass rates (H1.2/H1.5).
3. **Does the listener survive OEM battery killers (Xiaomi/Realme/Samsung)?** A dead listener is a silently unshielded user. Evidence: 24 h device-matrix soak with reconnect counters.
4. **Do notification extras vary enough per app/OEM that paytm and WhatsApp need per-app parsers?** Evidence: real-capture fixtures across 5+ devices (H1.2).
5. **Will Play approve a NotificationListenerService scam-shield, and how long does review take?** Evidence: H3.4 pre-review plus one tracked submission; document the verdict whatever it is.
6. **Does redaction materially hurt cloud verdict quality?** Evidence: gold-suite subset with redaction on vs off (H2.2 criterion D) — decides strict-mode default.
7. **Will users opt into community pulse when the receipt is honest?** If opt-in < 5%, the federated bet (H3.1) dies and we say so. Evidence: local opt-in funnel counter.
8. **What does the family actually need — a sync backend or just the relay?** Evidence: 10 structured interviews with caregivers of elders before any H3.5 sync scope is written.
