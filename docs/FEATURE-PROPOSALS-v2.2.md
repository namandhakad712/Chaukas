# CHAUKAS · FEATURE PROPOSALS — v2.2 / v2.3

**`DOCS/FEATURE-PROPOSALS-V2.2.MD · v1.0 · 2026-12-03`**
**`BASELINE: v2.1.0 · HEAD 5a37655 · RANKED BY (IMPACT ON A FIRST-TIME-SMARTPHONE USER) ÷ (ENGINEERING COST)`**

One-line thesis: ten features, zero of which need a server, one of which (F4) every other one leans on — the ledger must grow up before anything smart can sit on top of it.

How to read this: ranked list, best ratio first. `S` ≤ 2 engineer-days, `M` ≤ 1 sprint, `L` > 1 sprint. ROADMAP items are referenced, never re-bet: H1.1 onboarding<60s, H1.2 coverage matrix + provenance chips, H1.3 confidence UX, H1.4 family delivery ladder, H1.5 regional QA, H2.1 download hardening, H2.2 cloud privacy, H2.4 battery budget, H3.3 voice-call shield, H3.5 monetization decision. The privacy kill rule applied to every sketch: **no message body ever crosses the app boundary** — not to storage by default, not to a share sheet, not to a family chat.

**KILLED IN REVIEW (proposed, then executed):** full-body storage for the inbox detail view (replaced by title + opt-in excerpt); relaying message excerpts to the family contact (relay sends judgment metadata only, per H1.4); auto-exporting the digest on generation (share stays user-initiated); caching message text alongside verdicts (cache stores hash→judgment only); any "explain this message with AI" chat surface (ROADMAP kill list, respected).

---

## F1 · `SHIELD HEARTBEAT`

**Thesis:** a shield that dies silently is worse than no shield — the app must know it is dead and say so within hours, not weeks.

**User story:** Ravi, 19, first Android, Indore — his Xiaomi killed the listener in a battery purge three weeks ago; he still believes the shield is up because the app's last-open state said PROTECTED.

**Design sketch.** A WorkManager periodic job (6 h) + a check on every `onListenerConnected` that verifies five vitals: listener grant, notifications enabled (POST_NOTIFICATIONS), channel present, brain file on disk, blocklist readable. `heartbeat_last_ok` lands in prefs. On failure: one high-priority notification — "SHIELD PAUSED · <reason> · 2 tap mein wapas" — whose tap opens F6's Permission Center. On HOME, the existing state chip ([ShieldScreens.kt:564-574](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)) gains a verification age line: `SHIELD UP · VERIFIED 4M AGO` / amber `VERIFIED 9H AGO`. Kit: Term vitals block reusing the bench's env-dump pattern ([DebugScreen.kt:92-103](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/DebugScreen.kt)); the pulse dot already exists. Motion: the pulse dot pauses when a vital is down — motion is state.

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| A | Listener revoked → user notified | ≤ 6 h (≤ 1 min via test broadcast) | emulator revoke + logcat |
| B | POST_NOTIFICATIONS denied → notified | same job, same SLA | API 33 emulator |
| C | HOME chip verification age | ≤ 2 ticks stale (10 s tick) | UI state audit |
| D | Battery cost of the 6 h job | < 0.1%/day | BatteryManager soak |
| E | Network calls in heartbeat | 0 | grep gate + manifest |

**Cost:** S — WorkManager + five pref/system reads + one notification; the vitals queries already exist (`ShieldStore.listenerGranted`, `batteryExempt`, `brainArmed`, [ShieldStore.kt:92-110](../android_app/app/src/main/kotlin/com/frugalshield/context/ShieldStore.kt)).
**Risks:** OEM job-killers may kill WorkManager too — the on-unlock fallback check (cheap broadcast) covers the worst OEMs; ROADMAP open question #3's soak will tell us.
**ROADMAP:** mitigation for open question #3 (does the listener survive OEM killers?) — not a duplicate of any Horizon item.
**Kit-law compliance:** amber PAUSED state shown, not hidden (honesty law); no red ground for a paused shield (§2.3 — the scam owns red).

---

## F2 · `TRUST-BUT-VERIFY`

**Thesis:** the bharosa bypass is a substring match on a spoofable field checked before every other rule — tighten it to exact DLT shape, scope it to SMS packages, and record every bypass it grants.

**User story:** Imran, 34, delivery rider, Hyderabad — a WhatsApp contact saved as "HDFC-BNK" sends him a "KYC update" link today and the shield waves it through because `isTrusted` is a `contains()` match on the notification title ([TrustedSenderStore.kt:41-45](../android_app/app/src/main/kotlin/com/frugalshield/context/TrustedSenderStore.kt), consulted before everything at [ScamNotificationGuard.kt:80-83](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt)).

**Design sketch.** Four changes. (1) `isTrusted` becomes exact-match after normalisation, accepting only DLT-header shape (`XX-XXXXXX` 140-series headers) and the seeded defaults. (2) The bypass runs only for SMS packages (`com.android.mms`, Google/Samsung Messages) — a social app's title can never silence the engine, because notification titles there are user-controlled contact names. (3) Every bypass appends a ledger row (`source = "bharosa"`) so the inbox shows what was skipped — this is H1.2's provenance chip landing in the store, not just the UI. (4) The blocklist gains its undo (F4) and the family-alert constant finally says Chaukas (H1.4 criterion E; the string still reads "FrugalShield" at [VernacularAlertOverlay.kt:150-152](../android_app/app/src/main/kotlin/com/frugalshield/ui/VernacularAlertOverlay.kt)). Kit: S17 rows gain a mono `BYPASSED · 0 ms` provenance chip; no new screens.

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| A | Spoofed header `HDFC-BNK-FAKE` via WhatsApp | routed to neural, never bypassed | Stage1Verdict unit fixture |
| B | Real DLT header via SMS | bypass preserved (0 ms OTP path) | existing OTP FPR 0.0 gate stays green |
| C | Every bypass has a ledger row | 100% | unit test on Guard |
| D | Brand constant says Chaukas | grep gate in CI | H1.4-E reuse |
| E | Gold-suite verdict drift from (1)+(2) | 0 regression | frozen 1000-row suite |

**Cost:** S — one regex, one package guard, one append call, one string fix.
**Risks:** real-world DLT headers vary (`SBINB` has no dash) — the accepted-shape set must be derived from `TrustedSenderStore.DEFAULTS` + the `verifiedSenders` regex tokens already compiled in [Stage1RuleEngine.kt:36-42](../android_app/app/src/main/kotlin/com/frugalshield/filter/Stage1RuleEngine.kt), not invented separately.
**ROADMAP:** implements H1.2's design implication (provenance chip) at the store level and H1.4-E; the bypass hole itself appears in no Horizon item.
**Kit-law compliance:** mono provenance chips are machine truth in the mono slot (§1.3); nothing visual changes elsewhere.

---

## F3 · `SILENT-NOT-SUPPRESSED`

**Thesis:** quiet hours must degrade delivery, never delete protection — a 2 AM digital-arrest escalation deserves a soundless heads-up, not a ledger row nobody reads until breakfast.

**User story:** Meena, 61, pensioner, Patna — she enabled "QUIET HOURS" for her sleep and does not know the switch currently zeroes out every scam alert between 22:00 and 07:00 ([ScamNotificationGuard.kt:101](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt), :121; [ShieldStore.kt:113-114](../android_app/app/src/main/kotlin/com/frugalshield/context/ShieldStore.kt)).

**Design sketch.** Two channels: `scam_alerts_critical` (heads-up, sound suppressed during quiet hours via a quiet AudioAttributes variant) and `scam_alerts_morning` (SUSPECT verdicts queue into one bundled 07:00 catch-up card — "Raat mein 3 shakki messages the. Sab dekho."). The Guard's `if (!quietHoursActive())` gates become channel *choosers*, never skip-branches. Kit: the S13 template card for CRITICAL gains a mono `DELIVERED SILENT · QUIET HOURS` state line; the morning card reuses the S13 SUSPECT template geometry.

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| A | CRITICAL scam during quiet hours | heads-up visible, sound off | emulator, ringer-off assertion |
| B | SUSPECT during quiet hours | 0 immediate posts; 1 bundled card at 07:00 | unit test across midnight |
| C | Scams appearing only in ledger during quiet | 0 | Guard unit matrix |
| D | Morning catch-up content | counts + categories only, 0 message text | schema lint |
| E | Notification channels created | exactly 3, documented | NotificationManager audit |

**Cost:** S — channel split + one conditional + one catch-up builder over the existing ledger.
**Risks:** OEM do-not-disturb may still swallow heads-ups (device matrix verify, ROADMAP open question #3's soak); the catch-up builder must not become a second inbox (F4 is the inbox; the card links to it).
**ROADMAP:** new bet; interacts with H2.4 (battery-neutral — no extra wakeups, it rides the existing Guard path).
**Kit-law compliance:** one verdict colour per screen preserved (the quiet variant differs only in sound, not styling); quiet state is a mono label, never a hidden mode (honesty law).

---

## F4 · `NOTIFICATION INBOX`

**Thesis:** the shield has no memory worth the name and no undo — a 500-row verdict ledger with per-row provenance, a 10-second undo, and a "not a scam" correction turns the feed from a diary into a courtroom record.

**User story:** Sunita, 52, on her daughter's old Redmi, Bhopal — she tapped "🚫 Block" under a WhatsApp scam alert last month and has silently lost WhatsApp scanning ever since, because `BlockSenderStore.unblock` has zero call sites (verified by grep) and the ledger forgets everything after 20 rows ([RecentActivityStore.kt:23](../android_app/app/src/main/kotlin/com/frugalshield/context/RecentActivityStore.kt)).

**Design sketch.** New store `VerdictLedger`: JSONL at `filesDir/ledger/verdicts.jsonl`, ring 500, schema `{ts, pkg, senderTitle, category, verdict, probBand, path, latencyMs, fp?, ack?}` — the notification *title* only (already visible in the user's shade; metadata, not body), message text **never**, plus a per-row opt-in `excerpt96` field default OFF. New screen `inbox` (route + tab-bar entry under FEED as a segmented view): kit feed rows + H1.2 provenance chip, `FilterRow` verdict filters, per-entry actions `NOT A SCAM` (records fp, offers unblock of the exact `block_addr`/`block_pkg` keys this verdict produced), `FORGET` (row wipe), and detail view per H1.3's three-tier disclosure. Block confirmation from the alert gains a 10-second undo snackbar (`WhatsApp block kiya — UNDO`). HOME's `VIEW LEDGER →` points here. Motion: undo snackbar uses the hold-fill pattern inverted (quick, 10 s linear drain).

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| A | Rows retained | ≥ 500 (vs 20 today) | store unit test |
| B | Message body fields in schema | 0, by construction | schema lint (H2.3's lint pattern) |
| C | Undo restores a block | ≤ 10 s window, 1 tap | instrumented test |
| D | "NOT A SCAM" unblocks exactly the keys this verdict created | 1:1 | unit test vs BlockSenderStore keys |
| E | Inbox open latency on 4 GB device | ≤ 300 ms cold | adb bench |
| F | Detail view shows raw p only behind one tap | H1.3 criterion A passes | UI grep |

**Cost:** M — new store + one screen + Guard/Router append-path changes; the JSON serialization patterns exist in `RecentActivityStore` and the privacy-proof exporter.
**Risks:** title strings for WhatsApp are contact names (PII-adjacent) — they already sit in the user's shade and in the blocklist prefs; document that stance in the manifest comment H1.2 requires anyway. Storage growth bounded by the ring.
**ROADMAP:** the ledger beyond 20 rows extends TODAY #9; detail-view disclosure is H1.3's surface; NOT a scam feeds no retraining (no egress, no server) — the correction is local UX only.
**Kit-law compliance:** rows are hairline-separated kit rows, verdict = hue + label + dot (§6 greyscale-safe); FORGET is a destructive ghost pill, never red (§2.4 — red is the scam's colour).

---

## F5 · `BADA AKSHAR`

**Thesis:** an app whose stated audience is Mummy-Papa ships 11px body text and 8px mono chips — a type-scale setting with three stops turns the kit's smallest law into its widest door.

**User story:** Meena, 61, pensioner, Patna — she can read her grandson's WhatsApp at arm's length but needs reading glasses for the verdict headline that tells her the call she is on is a scam.

**Design sketch.** `type_scale` pref with a `Seg` on S16 — `AKSHAR · SAADA (1.0) / BADA (1.35) / SABSE BADA (1.7)` — applied as a `LocalDensity` fontScale override at the `DitherTheme` root ([DitherTheme.kt](../android_app/app/src/main/kotlin/com/frugalshield/ui/theme/DitherTheme.kt)), so every screen scales mechanically. Floors at 1.35: mono chips 8→11sp, body 11→15sp, verdict serif 25→32sp. The 8px chip floors matter because of spec §6's own rule that micro-chips must never be the sole carrier — at 1.7 the DEMO/inbox labels finally clear 12sp. Kit: Seg component exists ([Atoms.kt:233-234](../android_app/app/src/main/kotlin/com/frugalshield/ui/kit/Atoms.kt)); no new screens; screenshot pass per locale rides H1.5-B.

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| A | Tap targets at 1.7 | ≥ 44 dp everywhere | layout inspector sweep |
| B | Verdict headline truncation at 1.7 | 0 in hi/bn/ta on 720p | screenshot set (H1.5-B) |
| C | Setting survives process death | yes | prefs + unit test |
| D | One-glance test at 1.35 (spec §7.4) | verdict readable < 1 s, 3 reviewers ≥ 55 yrs | manual pass |
| E | Dither scenes unaffected (art, not type) | unchanged fps/pixel budget | DitherCanvas audit |

**Cost:** M — the override is small; the cost is the truncation sweep across 18 screens × 3 stops × 2 polarities, which is exactly the pass H1.5 already wants.
**Risks:** long Hinglish headlines wrap at 1.7 — headline strings were built as two serif lines precisely so they can stack; verify, don't assume.
**ROADMAP:** unblocks H1.5-F's deferred visual pass and gives H2.5's copy A/B a bigger-text arm it currently cannot render.
**Kit-law compliance:** scales the existing scale, adds no second accent, no third ground; mono/serif separation intact at every stop.

---

## F6 · `PERMISSION CENTER`

**Thesis:** every grant the shield needs, on one screen, with live state, honest denial states, and OEM-specific rescue paths — because the current ask is a blind dialog at t=0 and three scattered rows.

**User story:** Ravi, 19, first Android, Indore — denied POST_NOTIFICATIONS in second zero ([MainActivity.kt:67](../android_app/app/src/main/kotlin/com/frugalshield/ui/MainActivity.kt) fires it before any screen, :76-85) and has never been told his scam alerts are invisible; his Xiaomi additionally killed the listener (F1's client).

**Design sketch.** New `vitals` screen: a Term header `SHIELD VITALS · 3/4 GREEN`, then four kit rows in the S04 `PermStep` pattern — NOTIFICATION ACCESS, ALERT VISIBILITY (POST_NOTIFICATIONS via `NotificationManager.areNotificationsEnabled()`), BATTERY EXEMPTION, APP AUTOSTART (OEM deep-link: MIUI `com.miui.securitycenter` autostart, Samsung "never sleeping apps", Realme similar; capability-detected, hidden where absent). Usage-stats row renders `FUTURE · CALL SHIELD` amber (H3.3 owns it). Each denied row gets the S04 deny-rebuttal treatment. Setup rewiring: POST_NOTIFICATIONS leaves `onCreate` and becomes S04's step 01, before the listener. S16's grant rows (:786-793) become links into this screen. Kit: PermStep rows + Seg-free; the vitals count as a mono kicker; F1's heartbeat notification deep-links here.

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| A | Alert-critical grants visible on one screen | 100% | UI audit |
| B | POST_NOTIFICATIONS ask position | never before S02 completes | instrumented funnel |
| C | Denied POST_NOTIFICATIONS state on S16/vitals | amber PAUSED shown, not hidden | screenshot |
| D | OEM autostart intent opens on Xiaomi C-class | yes or honestly hidden | device matrix |
| E | Install → all grants attempted | ≤ 3 taps per grant (H1.1-A budget) | scripted run |

**Cost:** M — one new screen + one moved dialog + per-OEM intents; the state queries all exist or are one-liners.
**Risks:** OEM autostart intents are unofficial and version-fragile — capability-detect and hide rather than crash; never request READ_SMS to "make it easier" (kill list).
**ROADMAP:** executes the UI side of H1.1 (setup re-order) and pre-builds the permission surface H3.3's READ_PHONE_STATE/PACKAGE_USAGE_STATS flows will plug into.
**Kit-law compliance:** one screen, hairline rows, mono truth; amber for paused, red reserved for threats (§2.3).

---

## F7 · `VERDICT CACHE`

**Thesis:** the same scam text arrives five times in one family WhatsApp group — the second through fifth verdicts should cost 0 ms and 0 joules, not five model wake-ups.

**User story:** Arjun, 23, student, Pune — the "KBC ₹25,00,000" forward hits his college groups all evening; today each copy wakes the 397 MB INT4 separately (mmap + inference per text, [DecisionOnnxRunner](../android_app/app/src/main/kotlin/com/frugalshield/ml/DecisionOnnxRunner.kt)) on a phone that is also trying to render the alarm dither.

**Design sketch.** A cache in front of the router's neural stage, keyed on SHA-256 of the exact notification text (normalisation: trim + collapse internal whitespace only — OTP/amount digits are verdict-bearing, never stripped). State machine:

```
MISS ──▶ INFLIGHT ──▶ HIT_FRESH ──(ttl 6h)──▶ EXPIRED ──▶ re-evaluate
                      │                                    ▲
                      └──(ruleVer bump)──▶ FLUSHED ────────┘
INFLIGHT dedupe: concurrent identical texts share one evaluation (the
single-flight pattern already exists for online calls, HybridRouter.kt:77-88)
```

Storage: in-memory LRU 256 + persisted `filesDir/cache/verdict-cache.json`, values are judgment-only `{verdict, category, probBand, path, ts, ruleVer}` — **hash→judgment, never text** (a hash of a message is no more reversible than the category token already stored). Hit/miss/stale counters feed F2's stats. Online verdicts cache with 24 h TTL and their model tag, so an offline phone never serves a stale cloud opinion.

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| A | Repeat-text verdict latency | ≤ 5 ms | unit bench vs 61 ms baseline |
| B | Hit-rate on a realistic replay corpus (10% duplicate forwards) | ≥ 25% | fixture replay in CI |
| C | Cache file size | ≤ 512 KB | size assert |
| D | Text fields in cache schema | 0 | schema lint |
| E | ruleVer bump → full flush | 100% evicted | unit test |
| F | Model-wake reduction in a 24 h soak | ≥ 20% fewer inferences | logcat (feeds H2.4's budget) |

**Cost:** M — hash + LRU + one persistence file + Guard/Router hooks; the single-flight precedent exists.
**Risks:** cache poisoning is impossible (all writes come from the local pipeline itself); wrong-then-cached verdicts persist 6 h max, and F4's "NOT A SCAM" can flush the offending key immediately.
**ROADMAP:** serves H2.4's inference budget; the 60 s idle-unload behaviour is untouched (cache answers without waking the brain at all).
**Kit-law compliance:** invisible by design — no UI beyond F2's stats; the honesty law applies to its hit-rate receipt, which will be printed, not asserted.

---

## F8 · `SCREEN STATS`

**Thesis:** an app that sells receipts must keep receipts on itself — per-screen renders, verdict latency histogram, engine-path mix and cache hit-rate, all local, all in the debug bench, exportable only by hand.

**User story:** Kumar, 45, shopkeeper, Coimbatore — never opens the bench, but the build he was shipped was gated on it: the team that says "61 ms" must own a device-side histogram that can contradict the marketing, or the claim is a slogan with a badge.

**Design sketch.** A `MetricsStore`: daily JSON at `filesDir/metrics/stats-YYYY-MM.json` (rolled 90 days, ~2 KB/day) + the existing prefs counters. Exact metrics:

| METRIC | DEFINITION | SOURCE |
|---|---|---|
| `verdict_latency_ms` | histogram buckets `≤25 / 26-50 / 51-80 / 81-150 / 151-300 / >300`, per path (rules / neural_local / hybrid_both / neural_online), p50+p95 printed | Guard t0 (:86-89) + `HybridRouter.Verdict.latencyMs` — both computed today and dropped |
| `engine_path_mix` | counts per router `Path` + bharosa bypass count | `HybridRouter.Path` at :35 |
| `cache` | hits / misses / stale_serves / flushes | F7 |
| `screen` | per-route enter count + median dwell ms; render count per composable (debug-only `SideEffect` counter) | route hook in MainActivity's existing `LaunchedEffect(currentRoute)` ([MainActivity.kt:165-173](../android_app/app/src/main/kotlin/com/frugalshield/ui/MainActivity.kt)) |
| `egress` | `stat_online_used` surfaced as `CLOUD CALLS · n` + bytes-sent estimate (chars redacted × calls) | counter exists at [HybridRouter.kt:128](../android_app/app/src/main/kotlin/com/frugalshield/online/HybridRouter.kt), shown nowhere |
| `corrections` | fp count + undos + forgets | F4 |

Bench UI: a `SCREEN STATS · LAST 7 DAYS` section on the debug bench — QuantMatrix for path mix, Term block for the histogram (p50/p95 buckets), StatTiles for cache hit-rate and egress. Export = the S15/S18 share-sheet pattern, user-initiated only.

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| A | Stats captured | all 6 metric families in the daily file | unit test |
| B | Message content in any metric | 0 fields, by construction | schema lint (H2.3-B pattern) |
| C | Metrics write cost | ≤ 1 write per verdict, ≤ 2 KB/day | file audit on soak |
| D | Bench renders p50/p95 | real numbers within 1 tick | UI audit |
| E | Egress receipt matches router counters | exact | cross-counter test |
| F | Export | share sheet only, 0 automatic sends | grep gate |

**Cost:** M — the plumbing is three hook points + one store; the work is schema discipline and the lint.
**Risks:** render-count instrumentation can distort recomposition (debug-only, compile-flag gated); daily files on a 32 GB phone are noise either way.
**ROADMAP:** generalises the local funnel counters H1.1-D and H2.5-B already assume; the egress row is the honest backbone H2.2-E wants on S18 — F8 feeds it, H2.2 styles it.
**Kit-law compliance:** mono histogram, amber quant cells, zero blur; the bench's own footer line ("nothing here leaves the device unless you send it") stays literally true.

---

## F9 · `SMART DIGEST`

**Thesis:** the family summary that today would be a screenshot of lifetime numbers becomes a real weekly Hinglish digest — window-filtered, content-free, shareable through the ladder the family already uses.

**User story:** Pooja, 38, working mother, Nagpur — she set herself as her mother's family contact but learns of danger only when she happens to call; a Sunday-morning card telling her "is hafte 4 shakki messages, ₹40,000 ka jhunsa roka gaya" turns the shield from an app on Mummy's phone into a habit in Pooja's.

**Design sketch.** WorkManager weekly job (Sunday 10:00 ± 30 min) builds the digest from F4's VerdictLedger with a strict 7-day window: scanned/blocked counts, top-3 category quant bars (reuse the S15 bar geometry), ₹-flagged in-window, corrections count, and one serif line — "is hafte ka sabse bada khatra: KYC jhunsa." Delivery is a *silent-channel notification on the user's own phone* with two actions: `SHARE` (the H1.4 ladder: WhatsApp intent → prefilled `smsto:` → clipboard) and `DISMISS`. Stored locally `filesDir/digests/*.txt` (keep 8). The S15 screen gains `PICHLE HAFTE · DIGEST` link. The family *relay* (sending it to Mummy-Papa's child's phone automatically) is explicitly **not** this feature — H3.5/H1.4 own delivery; F9 owns the content.

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| A | Fires Sunday ± 30 min | 4/4 weeks on emulator | WorkManager test |
| B | Numbers are window-filtered | 0 lifetime-counter leaks (grep gate on `stat_scanned` in digest builder) | unit test |
| C | Message content in digest | 0 — categories, counts, ₹ only | schema lint |
| D | Ladder rungs | WA → SMS → clipboard, airplane-mode rung works | H1.4 device matrix reuse |
| E | Digest size | ≤ 1 notification, ≤ 500 chars text | builder assert |
| F | Opt-out | one switch on S13, default ON, honest state label | UI audit |

**Cost:** M/L — WorkManager + window aggregation over the new ledger + ladder integration; L only because the window-aggregation cannot exist before F4 lands (sequence F4 → F9).
**Risks:** a zero-week digest must still be worth opening ("koi scam nahi aaya — shield so raha nahi, kaam kar raha hai") — write the empty state first; digest text in the app language per H1.5's copy review.
**ROADMAP:** consumes H1.4's ladder and H3.5's free-relay decision as content, adds neither's plumbing; ₹ framing follows the content law (rupees beat blocks).
**Kit-law compliance:** amber quant bars, serif headline, mono counts; never delivered during quiet hours (F3's morning channel owns timing), never red.

---

## F10 · `1930 COMPANION`

**Thesis:** the app must stop printing a fabricated reference number for a report it never filed, and start helping the user file a real one — dial, checklist, ack number, dossier.

**User story:** Imran, 34, delivery rider, Hyderabad — after losing ₹9,999 to a collect-request scam he tapped BLOCK & REPORT, saw `REPORTED ✓ · REF 1930-881242` ([ShieldScreens.kt:1046-1048](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)), and assumed the system had done the rest; the fake REF is the kit's showcase string wearing a real screen's uniform.

**Design sketch.** The verdict screen's report action becomes a three-state receipt. State 1 `DIAL 1930` → on return, `CALL PLACED ✓ · ACK NOT YET RECORDED` (amber, honest). State 2: a checklist Term block — what 1930/cybercrime.gov.in will ask (number, platform, amount, time, screenshot) — every field content-free; the amount line pre-fills from the existing ₹-extraction regex ([ScamNotificationGuard.kt:138-144](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt)). State 3: an inline field where the user types the acknowledgment number they received → stored on the ledger entry (`ack` in F4's schema), rendered as `ACK · <user-entered>` mono chip, included in the dossier export (ts, category, amount, ack — no message text). Kit: Term checklist + OutlinedTextField pattern from the family contact editor; DIALLED state is amber, ACK RECORDED is green, red stays unused.

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| A | Fabricated REF strings in the app | 0 (grep gate: the `1930-881242` constant dies) | CI grep |
| B | Ack number persists per verdict entry | yes, shown on re-open | store unit test |
| C | Dossier export | share sheet, 0 message text | schema lint |
| D | States | DIALLED → ACK-RECORDED only after user entry; never auto-✓ | UI audit |
| E | Checklist locale coverage | hi + en at v2.2; bn/ta/te via H1.5-E cadence | string audit |

**Cost:** S/M — one screen-section, one field, one store hook; the cost is copy QA, not plumbing.
**Risks:** users may expect the app to file the complaint for them — it cannot (no egress, no account); the checklist must say so in one line ("File aap khud hoti hai — ye kittab aapke saath hai").
**ROADMAP:** executes the honesty-law counterpart of H1.4-E for the report path; complements S18's export pattern.
**Kit-law compliance:** every state is a mono receipt; no invented numbers anywhere (the exact law the current constant breaks); amber for pending, green for recorded — the scam's red never touches the user's own paperwork.

---

## RANKING RATIONALE (ONE TABLE, NO APOLOGY)

| RANK | FEATURE | COST | IMPACT VECTOR | WHY HERE |
|---|---|---|---|---|
| 1 | F1 SHIELD HEARTBEAT | S | silent-failure kill | the #1 way the product fails nobody notices |
| 2 | F2 TRUST-BUT-VERIFY | S | closes a real bypass | a substring match guarding the whole pipeline |
| 3 | F3 SILENT-NOT-SUPPRESSED | S | night-time safety | suppression is the one verb a shield must not know |
| 4 | F4 NOTIFICATION INBOX | M | memory + undo + corrections | the surface six other bets stand on |
| 5 | F5 BADA AKSHAR | M | elder reach | 11px body text vs a 61-year-old audience |
| 6 | F6 PERMISSION CENTER | M | setup completion + OEM survival | the blind ask + the Xiaomi purge |
| 7 | F7 VERDICT CACHE | M | latency + battery on 4 GB | duplicate forwards are the realistic traffic |
| 8 | F8 SCREEN STATS | M | honesty infrastructure | receipts for the receipts-claiming app |
| 9 | F9 SMART DIGEST | M/L | family retention | needs F4 first; the emotional flywheel |
| 10 | F10 1930 COMPANION | S/M | report-path trust | kills the last fabricated string in the app |

Sequencing note for v2.2: F1, F2, F3, F10 are one engineer-week combined and touch no shared store — they can land independently and immediately. F4 is the v2.2 keystone; F5/F6 ride the same release; F7/F8/F9 are the v2.3 line once the ledger they measure exists.
