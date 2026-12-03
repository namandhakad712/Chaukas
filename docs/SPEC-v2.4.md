# CHAUKAS · EXECUTION SPEC — v2.4.0

**`DOCS/SPEC-V2.4.MD · v1.0 · 2026-12-03`**
**`BASELINE: v2.3.0 · HEAD 3b62b2b · versionCode 9 → v2.4.0 SHIPS AS versionCode 10`**
**`AUTHOR: product-thinking, round 3 · READER: one solo engineer, one session`**

Four specs, zero open questions. Every hook was re-verified at HEAD `3b62b2b` by reading the file — v2.3.0 moved the furniture again (daily ring did not exist, threshold gates lived in two exact spots, notification ids 4001/4002 are taken). Citation format is `File.kt:NN` relative to `android_app/app/src/main/kotlin/com/frugalshield/` unless the path is written out.

Theme of this release: **the receipt layer grows a calendar.** v2.3.0 made the shield honest about *what* it saw (200-row inbox, honest receipts, heartbeat). v2.4.0 makes it honest about *when* — a shield for Bharat should answer "is hafte kya hua?" and "Maa ke phone pe kya chal raha hai?" without a server, and should put its own state one swipe from the user's thumb. All counters and windows below are date-keyed, which also closes the known UX-review P2 (Home prints "TODAY · n SCANNED" from lifetime counters, [ShieldScreens.kt:630](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt) reads `stat_scanned`).

Brand voice is law here as in the app ([DESIGN_SPEC](../design/CHAUKAS-DESIGN-KIT/01-SPEC/DESIGN_SPEC.md) §5): Hinglish user-facing copy, mono = machine truth, serif = human truth, **0 blur / 0 shadow** (§1 rule 1), **one verdict colour per screen** (§1 rule 2), **PAUSED shown, not hidden** (§5 honesty law), **red belongs to the scam** (§2.3) — digest/tile/dial are the shield's own paperwork, so they are amber-and-green only. Motion only where it is state (§1 rule 6) — nothing in this release adds a new animation.

---

## 0 · SHARED GROUND — read once, serves all four specs

**Where state lives.** Prefs file `"frugalshield"` ([context/ShieldStore.kt:26](../android_app/app/src/main/kotlin/com/frugalshield/context/ShieldStore.kt); [online/KeyStoreHelper.kt:108-109](../android_app/app/src/main/kotlin/com/frugalshield/online/KeyStoreHelper.kt) `plain()`), counters via `bumpCounter`/`counter` ([KeyStoreHelper.kt:133-137](../android_app/app/src/main/kotlin/com/frugalshield/online/KeyStoreHelper.kt)). Live counter inventory at HEAD: `stat_scanned`, `stat_blocked`, `stat_online_used`, `stat_net_ok/attempt/fail/offline/cache_hit`, `stat_corrected`, `stat_corrected_suppressed`, plus `stat_rs_flagged`/`stat_inf_runs` ([ShieldStore.kt:54-55](../android_app/app/src/main/kotlin/com/frugalshield/context/ShieldStore.kt)). `rupeesFlagged` is a lifetime `mutableIntStateOf` fed by `ShieldStore.addRupees` ([ShieldStore.kt:37](../android_app/app/src/main/kotlin/com/frugalshield/context/ShieldStore.kt), [:73-78](../android_app/app/src/main/kotlin/com/frugalshield/context/ShieldStore.kt), called from [service/ScamNotificationGuard.kt:182-186](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt)) — it grows forever; SPEC 1 adds the dated view without touching it.

**Notification ids and channels.** `4001` = scam alert ([ui/VernacularAlertOverlay.kt:156](../android_app/app/src/main/kotlin/com/frugalshield/ui/VernacularAlertOverlay.kt)), `4002` = heartbeat PAUSED ([sys/ShieldHeartbeat.kt:135](../android_app/app/src/main/kotlin/com/frugalshield/sys/ShieldHeartbeat.kt)). Channel ids live in `ChaukasChannelIds` ([sys/ShieldHeartbeat.kt:92-96](../android_app/app/src/main/kotlin/com/frugalshield/sys/ShieldHeartbeat.kt)): `scam_alerts` / `scam_alerts_quiet` / `shield_heartbeat`; the one channel-family block is created ONCE in `ChaukasApp.createChannels` ([ChaukasApp.kt:63-79](../android_app/app/src/main/kotlin/com/frugalshield/ChaukasApp.kt)). SPEC 1 adds `weekly_digest` there — fourth channel, still one family, documented.

**Deep-link plumbing.** Notification content intents carry `putExtra("goto", route)` ([sys/ShieldHeartbeat.kt:117-123](../android_app/app/src/main/kotlin/com/frugalshield/sys/ShieldHeartbeat.kt), [ui/VernacularAlertOverlay.kt:131-137](../android_app/app/src/main/kotlin/com/frugalshield/ui/VernacularAlertOverlay.kt)); `MainActivity.onCreate` reads it ([ui/MainActivity.kt:66](../android_app/app/src/main/kotlin/com/frugalshield/ui/MainActivity.kt)) and the start-destination whitelist is **`setOf("home","feed","family","more")`** at [ui/MainActivity.kt:74](../android_app/app/src/main/kotlin/com/frugalshield/ui/MainActivity.kt). Route `"weekly"` is already registered ([ui/MainActivity.kt:147](../android_app/app/src/main/kotlin/com/frugalshield/ui/MainActivity.kt)) but **not whitelisted** — SPEC 1 must add it or the digest tap lands on the last tab instead of S15.

**Toolchain pins** unchanged from SPEC-v2.3 §0 ([android_app/app/build.gradle.kts](../android_app/app/build.gradle.kts): AGP 8.5.2 / Kotlin 1.9.24 / compileSdk 34 / minSdk 29 / targetSdk 34, versionCode 9 / versionName "2.3.0" at [:18-19](../android_app/app/build.gradle.kts)). WorkManager 2.9.1 (the SPEC-v2.3 §1.1 decision) is in and proven by the heartbeat — SPEC 1's worker adds **no new dependency**. QS TileService is framework (no dependency). No new `proguard-rules.pro` lines.

**Kill-switch convention (all four specs).** Each feature gates on a Boolean pref checked at every use (never cached at init). Flip surfaces: the debug bench (route `"debug"`, [ui/screens/DebugScreen.kt](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/DebugScreen.kt)) gains switch rows per spec below, and SPEC 1's digest also gets a user-facing row on S13 (it is a notification channel the user owns). Defaults: every switch ON. Bench env `Term` ([ui/screens/DebugScreen.kt:92-104](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/DebugScreen.kt)) gains one `> v2.4` line printing all four live states — the bench's own footer stays literally true.

---

## 0.5 · F5-F10 RE-EVALUATION — the promised verdicts, one table, no apology

F5-F10 were tagged "next tier" in [FEATURE-PROPOSALS-v2.2.md](FEATURE-PROPOSALS-v2.2.md) and never implemented. Round-3 re-read against the v2.3.0 tree:

| # | PROPOSAL | VERDICT | ONE-LINE REASON (anchored at HEAD) |
|---|---|---|---|
| F5 | BADA AKSHAR (type scale) | **KILL for v2.4 · carry to v2.5** | real elder-reach win, but the cost is the sweep: 18 screens × 3 stops × 2 polarities (v1.0 doc, §F5) — it is the *one* M that cannot share a session with the calendar bundle below; keep it as v2.5's headline |
| F6 | PERMISSION CENTER | **KILL (superseded)** | v2.3 shipped its core: S16 SHIELD STATUS card + FIX pill ([ui/screens/LifeScreens.kt:794-819](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)), Home ALERTS-OFF row ([ui/screens/ShieldScreens.kt:572-574](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)), heartbeat deep-links + passive self-heal ([sys/ShieldHeartbeat.kt:117-123](../android_app/app/src/main/kotlin/com/frugalshield/sys/ShieldHeartbeat.kt)); the residue (per-OEM autostart intents) is the most fragile, least measurable part — SPEC 3's tile delivers the same trust surface in 60 LOC |
| F7 | VERDICT CACHE | **KILL for v2.4 · carry to v2.5** | perf#3 landed the 5-min IDLE_UNLOAD debounce ([ml/DecisionOnnxRunner.kt:143-153](../android_app/app/src/main/kotlin/com/frugalshield/ml/DecisionOnnxRunner.kt)), so duplicate forwards no longer thrash-reload — F7's marginal win shrank; it is engine-adjacent M work that belongs beside the model-asset publish + round-4 audit |
| F8 | SCREEN STATS | **KILL for v2.4** | the bench already prints real counters ([ui/screens/DebugScreen.kt:100](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/DebugScreen.kt)); a device-side latency histogram is honesty-for-engineers, not value for a ₹10-13k phone owner — defer until H2.4's battery soak needs it |
| F9 | SMART DIGEST | **GO (modified)** — becomes SPEC 1 + SPEC 2 | its missing precondition shipped: the ledger exists ([context/RecentActivityStore.kt:36-50](../android_app/app/src/main/kotlin/com/frugalshield/context/RecentActivityStore.kt), 200 rows), so window aggregation is now possible; what lands is the worker + share text, not F9's stored-digest-files variant |
| F10 | 1930 COMPANION | **KILL for v2.4 · carry to v2.5** | its criterion A (fabricated REF strings) already died in v2.3 — honest receipts live at [ui/screens/ShieldScreens.kt:1022-1025](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt) and [:1102-1105](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt); the residue (ack checklist) rides v2.5 with the 1930 nudge (also killed for v2.4: without persisted report-state a "you reported none" nag would invent accountability — the exact fiction v2.3 removed) |

What beats them for v2.4: the four specs below are the *should-have* layer for the stated audience — a weekly habit loop for the family ladder, the family SMS without any new plumbing, the shield's state in Quick Settings (the single highest-trust-per-line surface Android offers), and an honest threshold the user controls. Combined cost: **M + S + S + S** — one session, no `L`.

---

## SPEC 1 · `HAAFTE KA HISAAB` — the week has a ledger, and TODAY means today

**Thesis.** S15 is titled "Hafte ka hisaab" ([ui/screens/LifeScreens.kt:652](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)) and Home prints "TODAY" ([ui/screens/ShieldScreens.kt:630](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)) — but both render lifetime counters, and `rupeesFlagged` grows forever. A scam shield that sells receipts must answer "this week" with *this week's* numbers, on the screen AND on a Saturday evening when the user is actually looking at their phone. One date-keyed ring serves Home, S15, the digest worker, and SPEC 2's family pill — four features, one store.

### 1.1 · DATA — `context/DailyStats.kt` (new) and the date-keyed ring

**New prefs keys, all in `"frugalshield"`, Int values, one key per day per metric:**

| KEY | TYPE | WRITTEN BY | MEANING |
|---|---|---|---|
| `ds_scan_YYYYMMDD` | Int | `DailyStats.bump` from the Guard | scans that day (mirrors `stat_scanned` sites) |
| `ds_block_YYYYMMDD` | Int | same | blocks that day (mirrors `stat_blocked` sites) |
| `ds_rs_YYYYMMDD` | Int | same | ₹ demanded by that day's flagged messages (mirrors `recordRupees`) |
| `ds_last_prune` | String | `DailyStats.prune` | day-key of last prune — gates the prefs scan to once/day |
| `digest_enabled` | Boolean, default true | S13 row + bench row | kill-switch |
| `digest_anchor_ms` | Long | `WeeklyDigest.enqueueWeekly` | last schedule anchor (drift guard) |
| `digest_last_ms` | Long | worker | last digest actually posted |
| (counter) `stat_digest_sent` | Int | worker | honest "sent" receipt |

`dayKey(ts: Long)` = `SimpleDateFormat("yyyyMMdd", Locale.US)` — the file already imports this pattern's sibling ([ui/screens/ShieldScreens.kt:99](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt), used by `relTime` [:304-312](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)).

**`DailyStats.bump(context, scanned: Int = 0, blocked: Int = 0, rs: Int = 0)`** — ONE `edit()` with up to three `putInt(+n)` + `apply()`; SharedPreferences batches to a single disk write, so the per-notification cost is one extra editor, not three. **Ring bound: 35 days (105 keys max).** `DailyStats.prune(context)` iterates `prefs.all` keys with prefix `ds_`, removes those older than 35 days, sets `ds_last_prune`; called from `ChaukasApp.onCreate` right after `ShieldStore.init` ([ChaukasApp.kt:40](../android_app/app/src/main/kotlin/com/frugalshield/ChaukasApp.kt)) — one cold-start scan, gated by `ds_last_prune != dayKey(now)` so it runs at most once per day. Readers: `DailyStats.today(ctx)` (3-tuple), `DailyStats.week(ctx)` (last 7 calendar days incl. today), `DailyStats.days(ctx, n: Int)` (ordered oldest-first list for the S15 view).

**Guard hooks — DailyStats mirrors the Guard's own counting sites exactly** (the router keeps lifetime single-source; the invariant is "ring sum == lifetime counters", and acceptance A unit-tests it):

1. Rule-path Benign branch ([service/ScamNotificationGuard.kt:127-130](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt)): after `bumpCounter("stat_scanned")` at [:128](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt) add `DailyStats.bump(this, scanned = 1)`.
2. Rule-path Malicious branch ([:131-147](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt)): `recordRupees(body)` at [:133](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt) becomes `val rs = recordRupees(body)` (signature change below), then `DailyStats.bump(this, scanned = 1, blocked = 1, rs = rs)` next to the existing bumps at [:134-135](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt).
3. Neural path ([:148-174](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt)): `if (v.isScam) recordRupees(body)` at [:161](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt) becomes `val rs = if (v.isScam) recordRupees(body) else 0`, then `DailyStats.bump(this, scanned = 1, blocked = if (v.isScam) 1 else 0, rs = rs)` next to the append at [:162](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt).
4. Correction-suppression branch ([:115-124](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt)) bumps nothing today — it bumps nothing in the ring either. Consistent.

**One supporting signature change:** `recordRupees` ([ScamNotificationGuard.kt:182-186](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt)) returns `Int` (the parsed amount, 0 when none) instead of `Unit`; it still calls `ShieldStore.addRupees(amount)` — the lifetime counter keeps its single source.

### 1.2 · WORKER — `sys/DigestWorker.kt` (new), `WeeklyDigest` object

**Scheduling.** `WeeklyDigest.enqueueWeekly(context)` — `PeriodicWorkRequestBuilder<DigestWorker>(7, TimeUnit.DAYS)` + `.setInitialDelay(delayToNextSaturday1830)` (next Saturday 18:30 local; today counts if before 18:30), unique name `"weekly_digest"`, `ExistingPeriodicWorkPolicy.KEEP`, write `digest_anchor_ms = now`. Called from `ChaukasApp.onCreate` inside the existing heartbeat-schedule block's guard ([ChaukasApp.kt:47-53](../android_app/app/src/main/kotlin/com/frugalshield/ChaukasApp.kt)) — gate on `onboarding_done && digest_enabled`. **Drift guard:** if the same cold-start finds `digest_anchor_ms` older than 8 days (OEM froze WM, clock changed), re-enqueue with `ExistingPeriodicWorkPolicy.REPLACE` to re-anchor on the next Saturday. Documented honestly: WorkManager periodic work has a flexible window — the digest lands Saturday evening ± hours, never on another day within a week.

**Worker body** (fail-safe like everything in `ChaukasApp` — every throw caught, always `Result.success()`; touches no lateinit singletons, per the startup-provider law the heartbeat already honours, [sys/ShieldHeartbeat.kt:24-29](../android_app/app/src/main/kotlin/com/frugalshield/sys/ShieldHeartbeat.kt)):

1. Kill-switch first: `digest_enabled == false` → return.
2. Build content from **`DailyStats.week(ctx)` only**: `scanned`, `blocked`, `rs`. Top category = `RecentActivityStore.readAll(ctx)` filtered to `isScam && ts >= now-7d`, grouped by `catBucket` — **move `catBucket` ([ui/screens/LifeScreens.kt:252-267](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)) from `private` to `internal`** so the worker and S15 share one bucket map (single source of truth; call sites unchanged). ISO week number reuses `isoWeek` ([LifeScreens.kt:270-275](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)), also `private` → `internal`.
3. Copy (Hinglish, brand voice per DESIGN_SPEC §5, locale keys ×14):
   - zero week: `"Koi scam nahi aaya — shield so raha nahi, kaam kar raha hai."`
   - hits: `"$blocked shakki message roke gaye · ₹X ka jhunsa roka gaya"` (X via the lakh formatter — **move `formatRupeesLakh` ([LifeScreens.kt:284-289](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)) to `internal` too**; "₹1.4L beats 37 blocks" is the content law it already encodes).
4. Notification: channel **`weekly_digest`** — add `const val DIGEST = "weekly_digest"` to `ChaukasChannelIds` ([sys/ShieldHeartbeat.kt:92-96](../android_app/app/src/main/kotlin/com/frugalshield/sys/ShieldHeartbeat.kt)) and create it in `createChannels` ([ChaukasApp.kt:63-79](../android_app/app/src/main/kotlin/com/frugalshield/ChaukasApp.kt)) with `IMPORTANCE_DEFAULT`, `enableVibration(false)` — a Saturday receipt is never a heads-up. **Notification id `4003`** (4001/4002 taken, see §0). Title `"HAAFTE KA HISAAB · WEEK $wk"`; BigTextStyle carries the numbers + one honesty line: `"Numbers sirf aapke phone ke — kahin upload nahi hote."` Content intent → `MainActivity` + `putExtra("goto", "weekly")` (heartbeat's explicit-component pattern, [sys/ShieldHeartbeat.kt:117-123](../android_app/app/src/main/kotlin/com/frugalshield/sys/ShieldHeartbeat.kt)). `setAutoCancel(true)` — swipe and tap both dismiss; no actions on the notification itself (share lives on S15, one tap deeper, user-initiated per the v1.0 kill list: no auto-export).
5. Write `digest_last_ms`, `bumpCounter("stat_digest_sent")`.

**Deep-link whitelist edit (required, one line):** [ui/MainActivity.kt:74](../android_app/app/src/main/kotlin/com/frugalshield/ui/MainActivity.kt) `setOf("home", "feed", "family", "more")` → `setOf("home", "feed", "family", "more", "weekly")`. Route `"weekly"` is already registered at [ui/MainActivity.kt:147](../android_app/app/src/main/kotlin/com/frugalshield/ui/MainActivity.kt).

### 1.3 · UI — S15 grows a calendar, Home stops lying about TODAY

**S15 `WeeklyScreen` ([ui/screens/LifeScreens.kt:614-751](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)):**

- **Relabel the lifetime tiles** ([LifeScreens.kt:683-684](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)): `"POTENTIAL LOSS FLAGGED"` → `"LIFETIME ₹ FLAGGED"`, `"BLOCKED · SCANNED"` → `"LIFETIME BLOCKED · SCANNED"`. Same values, honest names (§5 honesty law: the ₹ figure is demands flagged since install, not money saved).
- **New 30-day row** directly under it (same `Row` + two `StatTile` geometry, [LifeScreens.kt:679-685](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)): tile A = `₹` sum of `ds_rs` over 30 days, label `"30-DAY ₹ FLAGGED"`; tile B = blocked sum, label `"30-DAY BLOCKED"`. Values from `DailyStats.days(ctx, 30)` — re-read on the existing resume tick ([LifeScreens.kt:619-627](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt) `wtick`).
- **New `Term` block "PICHLE 14 DIN"** after the category bars ([LifeScreens.kt:688-716](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)): one line per day, oldest first — `> 02 DEC · 5 SCAN · 1 BLOCK · ₹12,400`; zero-days print `> 01 DEC · quiet din`. Highlight **today's line** in `Signals.warn` (amber, matching the bars — the only accent S15 already owns; one verdict colour per screen, §1 rule 2). Kit `Term` ([ui/kit/Atoms.kt:283-329](../android_app/app/src/main/kotlin/com/frugalshield/ui/kit/Atoms.kt)); 14 lines fit inside the existing `verticalScroll` column. Empty device → one line `> ring khaali — pehla scan aaj ho sakta hai`.
- **Export text** ([LifeScreens.kt:727-737](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)) gains one line: `"Last 30 days: ₹X flagged · Y blocked"` — computed from the ring, never from lifetime counters.

**Home TODAY fix ([ui/screens/ShieldScreens.kt:623-634](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)):** the mono line reads `TODAY · $scanned SCANNED · $blocked BLOCKED · ₹$rupees FLAGGED` from **lifetime** `stat_scanned`/`stat_blocked` ([:524-526](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)) and lifetime `rupeesFlagged` ([:526](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)). Spec:
- `scanned` / `blocked` / rupees in the TODAY line come from `DailyStats.today(ctx)` — same 10 s tick re-read ([ShieldScreens.kt:511-514](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)); money segment prints `₹0 TODAY` when today's `ds_rs` is 0 (the lifetime `₹X FLAGGED` label misreads as "you lost X today").
- **The RISK INDEX keeps lifetime reads** ([ShieldScreens.kt:529](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)): the blocked/scanned ratio is an install-to-date figure; re-read the lifetime counters under new locals (`scannedAll`/`blockedAll`) so TODAY semantics can never collapse the index to 00 every midnight. This is the one place the two counter families must stay visibly separate.

### 1.4 · S13 opt-out row (user-facing, not bench-buried)

`NotifsScreen` ([ui/screens/LifeScreens.kt:342-392](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)) gains a fourth `KitSwitchRow` after the FAMILY ALERTS row ([:383-386](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt) pattern): title `"WEEKLY DIGEST · SAT 18:30"`, sub `"Hafte ka hisaab — sirf numbers, kabhi content nahi"`, bound to `digest_enabled`. The digest is a notification; its off-switch belongs on the notification screen, not only in the bench.

### 1.5 · COUNTERS

New: **`stat_digest_sent`** (worker). Unchanged: `stat_scanned`/`stat_blocked`/`stat_rs_flagged` keep their exact bump sites; the ring *mirrors* them, never replaces them (S15 lifetime tiles, risk index, and privacy-proof export ([ui/screens/LifeScreens.kt:1144-1155](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)) still read the lifetime keys).

### 1.6 · ACCEPTANCE CRITERIA

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| A | Ring sum == lifetime counters after any replay | exact, all three metrics | unit test: synthetic bump sequence, `DailyStats` sums vs `stat_*` |
| B | Digest numbers are window-filtered | 0 lifetime leaks | unit test: ring with 5 days of data, lifetime counters poisoned with garbage — digest text contains only ring sums; grep gate: no `stat_scanned`/`stat_blocked`/`stat_rs_flagged` read in `sys/DigestWorker.kt` |
| C | Content in digest | 0 — counts, ₹, one category bucket | grep gate: no `readTitles` in the worker; body ≤ 3 lines assert |
| D | Fires Saturday 18:30 local ± hours | 4/4 weeks on emulator | `digest_last_ms` within window; drift guard re-anchors after an 8-day stall |
| E | Deep link | digest tap → S15 cold AND warm | emulator: force-stop, tap, verify route |
| F | Home TODAY == ring today | exact after synthetic bumps | unit test + UI audit |
| G | Risk index unaffected by midnight | ratio unchanged across a day rollover | unit test on the `scannedAll`/`blockedAll` split |
| H | 30-day prune | ≤ 35 day-keys × 3 after 40-day soak | store unit test with injected clock |
| I | Kill-switch `digest_enabled=false` | worker no-ops, S13 row off, scheduled work stays idle | bench flip, no restart |
| J | Battery | < 0.1%/day (one run/week, no wakelock) | BatteryManager soak |
| K | Notification fatigue | max 1/week, IMPORTANCE_DEFAULT, no vibration, tap-or-swipe dismissible | channel audit + emulator |

### 1.7 · COST · RISKS · KILL-SWITCH

**Cost: M** (~300 LOC: one store + one worker + Guard hook triplet + S15 view + Home relabel + S13 row + channel + strings ×14 — every primitive exists; no new dependency).

**Risks.** (1) Extreme weeks overflow the 200-row ledger, so the digest's *top category* can under-count (counts and ₹ come from the complete ring, so the headline numbers never under-count) — accepted, documented in the worker comment. (2) WM periodic drift — bounded by the anchor guard (D); the digest is "hafta ka", not clock-exact. (3) A zero week must still be worth the swipe — the empty-state line is written first and says the shield worked, matching F9's original insight. (4) ₹ framing — the ring counts *demanded* amounts (RUPEE_REGEX, [ScamNotificationGuard.kt:211](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt)); every label says FLAGGED, never SAVED ([ShieldScreens.kt:623](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt) precedent).

**Kill-switch.** `digest_enabled` (default true) — checked in `enqueueWeekly` (no-op), worker step 1 (no-op), S13 row render, and the S15 30-day views (fall back to lifetime-only rendering). Flip on S13 or the bench without a process restart.

---

## SPEC 2 · `FAMILY HISAAB` — "Maa ko bhejo", one tap, numbers only

**Thesis.** The family ladder exists (contact editor with digit validation, [ui/screens/LifeScreens.kt:494-547](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt); `smsto:` draft path, [ui/screens/ShieldScreens.kt:370-380](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)) but only carries *panic* drafts. The weekly habit loop needs its own rung: Pooja should not need a screenshot of lifetime numbers to tell Maa the shield is working — one pill on S14 builds an honest SMS draft from the week's ring. Privacy law unchanged: aggregates only, zero message metadata, zero titles.

### 2.1 · DATA

| KEY | TYPE | WRITTEN BY | MEANING |
|---|---|---|---|
| `fam_hisaab_last_ms` | Long | pill success | last share (drives a mono "last sent" line) |
| `fam_hisaab` | Boolean, default true | bench row | kill-switch |
| (counter) `stat_fam_hisaab` | Int | pill success | honest share receipt |

No new store — the draft body reads **only `DailyStats.week(ctx)`** (SPEC 1) and `isoWeek()` (internal-ized, [LifeScreens.kt:270-275](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)). The contact itself stays `family_contact` ([LifeScreens.kt:406](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt) read, [:519](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt) write) and goes **only** into the `smsto:` URI, exactly as `sendFamilySms` already handles ([ShieldScreens.kt:370-380](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)).

### 2.2 · UI — one `HairRow` on S14, between the ledger and FAMILY PLAN

Insert into `FamilyScreen`'s column between the alert-ledger `Term` ([ui/screens/LifeScreens.kt:549-561](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)) and the FAMILY PLAN card ([:564-577](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)):

- **Kicker:** mono `IS HAFTE · WEEK $wk` (8 px, `onSurfaceVariant` — S14 has no amber section; neutral mono, values already real from the ring).
- **Sub line (Inter, `SubText` pattern [LifeScreens.kt:139-149](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)):** `"$weekBlocked shakki roke · ₹$weekRs ka jhunsa · shield chalu hai"` — zero week renders `"koi scam nahi aaya — sab theek hai"`. Plus a second dim line when `fam_hisaab_last_ms > 0`: `"last sent ${relTime(fam_hisaab_last_ms, now)}"` (import the existing helper [ShieldScreens.kt:304-312](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt) — same-package internal, or duplicate the 5-line helper as v2.3's SPEC 2 did).
- **Trailing pill:** `Pill("MAA KO BHEJO →", PillTone.PRIMARY, PillSize.SM)` — but the label is honest about the contact state: when `family_contact` is blank the pill renders disabled (`enabled = false`) with text `"PEHLE CONTACT SET KARO"` (the same honest gating pattern the verdict screens use, [ShieldScreens.kt:1106-1114](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)).
- **onClick:** build the draft body, then call `sendFamilySms(ctx, body)`. That helper is file-private today ([ShieldScreens.kt:370](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)) — **one-word edit `private` → `internal`**, same package, zero behavior change.
- **Draft body (exact, aggregates only):**
  - hits: `"Chaukas · is hafte: $n shakki message roke gaye, ₹$x ka jhunsa roka gaya. Shield chalu hai."`
  - zero: `"Chaukas · is hafte koi scam nahi aaya. Shield chalu hai."`
  Assert ≤ 300 chars in the builder unit test. No categories, no titles, no senders — the SMS carries judgment aggregates, nothing else.
- On chooser success: write `fam_hisaab_last_ms`, `bumpCounter("stat_fam_hisaab")`, tick state.
- **Motion:** none new (§1 rule 6 — a pill press is not state).

### 2.3 · COUNTERS

New only: **`stat_fam_hisaab`**. `weekBlocks` ([LifeScreens.kt:423-426](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)) keeps its ledger-based definition for the card sub-line; the pill uses the ring (scans happen even when the ledger row is benign-suppressed) — the two lines are labelled differently on purpose: the card says "threats blocked is hafte", the pill says the ring's honest triple.

### 2.4 · ACCEPTANCE CRITERIA

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| A | Draft body == ring aggregates | exact | unit test vs `DailyStats.week` fixture |
| B | Content in body | 0 — counts + ₹ + one status line | schema assert: no `readTitles`, no ledger fields in the builder |
| C | Blank contact | pill disabled, honest label, chooser never fired | UI audit |
| D | Airplane mode | chooser still opens the draft (send is the user's tap) | emulator, radio off |
| E | Body length | ≤ 300 chars both variants | builder assert |
| F | Kill-switch `fam_hisaab=false` | row not rendered | bench flip |
| G | Privacy | `family_contact` value appears only in the `smsto:` URI | grep gate on the builder |

### 2.5 · COST · RISKS · KILL-SWITCH

**Cost: S** (~70 LOC + one visibility edit).

**Risks.** (1) The pill could be read as "the app sent Maa a message" — it never sends; the chooser opens a draft and the user presses Send (the AlertActionReceiver precedent, [service/AlertActionReceiver.kt:32-37](../android_app/app/src/main/kotlin/com/frugalshield/service/AlertActionReceiver.kt)); the success state says "DRAFT READY — PRESS SEND" like the verdict screens do ([ShieldScreens.kt:1107](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)). (2) Ring absent (SPEC 1 killed) → builder falls back to ledger `weekBlocks` and prints `₹0` — never crashes, never invents.

**Kill-switch.** `fam_hisaab` (default true) — false hides the row entirely. Bench row + Term state line.

---

## SPEC 3 · `SHIELD TILE` — the shield's truth, one swipe from anywhere

**Thesis.** Every other surface requires opening the app; the trust moment that matters most — "is my shield actually on?" — should live where the thumb already is. Quick Settings is the highest trust-per-line surface Android offers: one `TileService`, ~60 LOC, zero battery, and it reuses the exact truth Home already renders (listener grant + heartbeat age, [ui/screens/ShieldScreens.kt:554-585](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)). PAUSED shown, not hidden — in the shade.

### 3.1 · FILE — `sys/ShieldTile.kt` (new)

```kotlin
class ShieldTileService : TileService() {
    // onStartListening / onTileAdded / onStopListening -> refreshTile()
    // refreshTile():
    //   tile_enabled == false            -> STATE_UNAVAILABLE, subtitle "BENCH · OFF"
    //   !ShieldStore.listenerGranted(this) -> STATE_INACTIVE,  "PAUSED · LISTENER OFF"
    //   heartbeat age <= 7h              -> STATE_ACTIVE,    "SHIELD UP · VERIFIED {n}H AGO"
    //   heartbeat age > 7h               -> STATE_INACTIVE,  "UNVERIFIED · {n}H — TAP TO CHECK"
    //   heartbeat_last_ok == 0           -> STATE_INACTIVE,  "UNKNOWN — OPEN TO ARM"
    // onClick(): bumpCounter("stat_tile_opens"); startActivityAndCollapse(
    //   healthy -> MainActivity + putExtra("goto","home"),
    //   else    -> MainActivity + putExtra("goto","more"))  // SHIELD STATUS row, S16
}
```

- **Truth sources — the same two Home uses, no new logic:** `ShieldStore.listenerGranted` ([context/ShieldStore.kt:93-98](../android_app/app/src/main/kotlin/com/frugalshield/context/ShieldStore.kt)) and `heartbeat_last_ok` (written by [sys/ShieldHeartbeat.kt:35-46](../android_app/app/src/main/kotlin/com/frugalshield/sys/ShieldHeartbeat.kt), [service/ScamNotificationGuard.kt:63-66](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt), and Home's passive stamp [ShieldScreens.kt:562-568](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)). The 7 h threshold is the chip's own (heartbeat doc, [sys/ShieldHeartbeat.kt:22](../android_app/app/src/main/kotlin/com/frugalshield/sys/ShieldHeartbeat.kt)).
- **Tap targets mirror the heartbeat notification** ([sys/ShieldHeartbeat.kt:117-123](../android_app/app/src/main/kotlin/com/frugalshield/sys/ShieldHeartbeat.kt)): unhealthy → `"more"` (the S16 SHIELD STATUS card, [LifeScreens.kt:794-819](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)); healthy → `"home"`. **targetSdk 34 branch (minSdk 29):** SDK ≥ 34 uses `startActivityAndCollapse(Intent)` + `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TOP` (the PendingIntent overload is deprecated in 34); SDK < 34 uses the PendingIntent overload. Both wrapped in `runCatching` — a tile must never crash the shade.
- **Pull-state honesty (documented in the file header):** the tile refreshes on `onStartListening` (every shade open) — it does not push. Push lives with the heartbeat notification (SPEC-v2.3 §1); the tile is the *check*, not the *alarm*. A revoked listener therefore shows INACTIVE on the next shade open, which is exactly the contract.
- **No background work of any kind** — no WorkManager, no handlers, no receivers; the service exists only while the shade renders it. On a ₹10-13k phone this is the cheapest trust signal we can buy.

### 3.2 · MANIFEST

After the AlertActionReceiver block ([android_app/app/src/main/AndroidManifest.xml:46-49](../android_app/app/src/main/AndroidManifest.xml)):

```xml
<!-- Quick Settings tile: pull-state truth (listener grant + heartbeat age).
     System-bound only (protected intent action); zero background work. -->
<service
    android:name=".sys.ShieldTileService"
    android:exported="true"
    android:icon="@mipmap/ic_launcher"
    android:label="Chaukas Shield">
    <intent-filter>
        <action android:name="android.service.quicksettings.action.QS_TILE" />
    </intent-filter>
</service>
```

`exported="true"` is required and safe — only the system can bind a TileService (`BIND_QUICK_SETTINGS_TILE`-style binding is framework-internal), matching the BenchReceiver precedent ([AndroidManifest.xml:37-44](../android_app/app/src/main/AndroidManifest.xml)). No new permissions; the least-privilege comment block ([:4-12](../android_app/app/src/main/AndroidManifest.xml)) gains one line: "QS tile = pull-state, no work".

### 3.3 · COUNTERS

New only: **`stat_tile_opens`** (one per tap that launches the app). No counters in refresh paths — a shade render must never write prefs.

### 3.4 · ACCEPTANCE CRITERIA

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| A | Tile state == Home chip truth | same inputs, same verdict | listener revoked → INACTIVE on next shade open; heartbeat fresh → ACTIVE |
| B | Tap healthy → home; tap unhealthy → more (SHIELD STATUS) | exact | emulator both states |
| C | Unverified >7h | INACTIVE, honest subtitle, no invented green | set `heartbeat_last_ok` back 9 h |
| D | Never-checked (`heartbeat_last_ok=0`) | INACTIVE "UNKNOWN" | fresh install, shade open |
| E | Kill-switch `tile_enabled=false` | STATE_UNAVAILABLE + "BENCH · OFF", tap no-ops | bench flip |
| F | Background work in `ShieldTile.kt` | 0 (no WM/handler/receiver) | grep gate |
| G | Shade stability | 0 crashes across 50 shade opens, both polarities | emulator loop |
| H | POST_NOTIFICATIONS-denied device | tile still truthfully ACTIVE (alerts visibility is a separate vital) — subtitle unchanged; honesty split documented | API 33 emulator |

### 3.5 · COST · RISKS · KILL-SWITCH

**Cost: S** (~60 LOC + manifest block + no strings ×14 needed: tile label/subtitles are mono machine-truth in the `android:label` + `CharSequence` subtitle slot, hardcoded English-Hinglish like S16's rows per DESIGN_SPEC §5's hardcoded brand voice).

**Risks.** (1) OEM tile quirks (some launchers delay `onStartListening`) — the state is always recomputed from prefs on listen; a stale tile self-corrects on the next shade open. (2) The ACTIVE tile could over-promise when POST_NOTIFICATIONS is denied while the listener runs — accepted and *documented in the file header*: the tile mirrors the listener+heartbeat contract; alert visibility has its own Home/S16 surfaces ([ShieldScreens.kt:572-574](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt), [LifeScreens.kt:794-819](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)). Adding a third vital to the subtitle would trade 60 LOC for a wordy tile — the tap-to-fix path lands on the row that shows all four.

**Kill-switch.** `tile_enabled` (default true) — false renders UNAVAILABLE and no-ops taps. Bench row + Term state line.

---

## SPEC 4 · `ENGINE DIAL` — the threshold stops being a secret constant

**Thesis.** The engine's operating point is a hard-coded `DECISION_THRESHOLD = 0.60f` ([ml/DecisionOnnxRunner.kt:28](../android_app/app/src/main/kotlin/com/frugalshield/ml/DecisionOnnxRunner.kt)) that no user can see or move, while S16 already sells a row *called* SENSITIVITY that is actually engine *mode* ([ui/screens/LifeScreens.kt:831-841](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)). A shield for Bharat should let a noisy-phone owner turn the dial down and a high-risk trader turn it up — with the false-positive tradeoff stated in one honest line, not hidden in a float. Three stops: **CALM 0.70 · BALANCED 0.60 · TENSE 0.50**.

### 4.1 · DATA

| KEY | TYPE | WRITTEN BY | MEANING |
|---|---|---|---|
| `engine_dial` | String `"CALM"|"BALANCED"|"TENSE"`, default `"BALANCED"` | S16 Seg | user threshold stop |
| `dial_enabled` | Boolean, default true | bench row | kill-switch (false = locked at BALANCED) |
| (counter) `stat_dial_changes` | Int | Seg onChange | honest receipt of user intent |

New helpers in `KeyStoreHelper` (plain-prefs pattern, [KeyStoreHelper.kt:108-109](../android_app/app/src/main/kotlin/com/frugalshield/online/KeyStoreHelper.kt)):

```kotlin
fun engineDial(ctx: Context): String        // runCatching-validates, falls back "BALANCED"
fun setEngineDial(ctx: Context, dial: String)
fun threshold(ctx: Context): Float = when (engineDial(ctx)) {
    "CALM" -> 0.70f; "TENSE" -> 0.50f; else -> 0.60f
}  // dial_enabled==false -> 0.60f regardless (kill at the read, not the write)
```

**`DECISION_THRESHOLD` stays a const** ([DecisionOnnxRunner.kt:26-28](../android_app/app/src/main/kotlin/com/frugalshield/ml/DecisionOnnxRunner.kt)) — the calibrated operating point and its `calibrate_thresholds.py` provenance comment stay true; the dial is a user override read at the two gating sites, never a rewrite of the constant. `DecisionResult.isScam` ([DecisionOnnxRunner.kt:25](../android_app/app/src/main/kotlin/com/frugalshield/ml/DecisionOnnxRunner.kt)) keeps its default behavior (BALANCED) for any caller without context.

### 4.2 · ENGINE READS — exactly two gating sites (grep-verified at HEAD)

1. **`HybridRouter.runLocal`** ([online/HybridRouter.kt:216-228](../android_app/app/src/main/kotlin/com/frugalshield/online/HybridRouter.kt)): replace both `r.isScam` uses — the blocked-bump at [:219](../android_app/app/src/main/kotlin/com/frugalshield/online/HybridRouter.kt) and the Verdict field at [:221](../android_app/app/src/main/kotlin/com/frugalshield/online/HybridRouter.kt) — with `val scam = r.scamProbability >= KeyStoreHelper.threshold(context)` (the `context` param already exists at [:210](../android_app/app/src/main/kotlin/com/frugalshield/online/HybridRouter.kt)).
2. **HYBRID fusion** ([online/HybridRouter.kt:199](../android_app/app/src/main/kotlin/com/frugalshield/online/HybridRouter.kt)): `isScam = fusedProb >= DecisionResult.DECISION_THRESHOLD` → `>= KeyStoreHelper.threshold(context)`.

**Deliberately untouched:** the Stage-1 rule path (deterministic rules never consult a neural threshold — the Guard's Malicious branch, [ScamNotificationGuard.kt:131-147](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt)); the online provider gate (its own 0.6 confidence check, [HybridRouter.kt:105](../android_app/app/src/main/kotlin/com/frugalshield/online/HybridRouter.kt)); `rulesPriors` (its 2-of-3 logic is its own contract, [HybridRouter.kt:242-259](../android_app/app/src/main/kotlin/com/frugalshield/online/HybridRouter.kt)). The frozen 1000-row gold suite ([Stage1RuleEngineTest.kt](../android_app/app/src/test/kotlin/com/frugalshield/Stage1RuleEngineTest.kt)) cannot drift — rules never read the dial.

### 4.3 · UI — S16 tells the truth about both rows

`SettingsScreen` ([ui/screens/LifeScreens.kt:758-947](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)):

- **Rename the existing row** at [LifeScreens.kt:831](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt): title `"SENSITIVITY"` → `"ENGINE MODE"` (sub: `"OFFLINE / HYBRID / ONLINE · phone ke hisaab se"`). One string, zero logic — the row keeps its Seg and handler.
- **Insert directly below**, same `SettingRow` chassis ([LifeScreens.kt:153-173](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)): title `"THRESHOLD DIAL"`, `Seg(options = listOf("CALM","BALANCED","TENSE"), value = dial, onChange = { KeyStoreHelper.setEngineDial(ctx, it); dial = it; bumpCounter("stat_dial_changes") })` (Seg component, [ui/kit/Atoms.kt:242-265](../android_app/app/src/main/kotlin/com/frugalshield/ui/kit/Atoms.kt)). Sub line carries the machine truth + the honest tradeoff, e.g. `"BALANCED · alert bar 0.60 — TENSE = zyada alerts, galat alert bhi. CALM = shanti, par halka scam chup ho sakta hai."` (Hinglish inline, matching its siblings' hardcoded brand voice; no locale keys needed).
- **Kill-switch render:** when `dial_enabled == false`, the Seg is replaced by one `Term` line `"LOCKED · 0.60 (BENCH)"` — locked state shown, not hidden.
- State: `var dial by remember(tick) { mutableStateOf(KeyStoreHelper.engineDial(ctx)) }` on the existing resume tick ([LifeScreens.kt:760](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt) `tick` pattern) — a bench flip while S16 is open re-renders honestly.
- **Motion:** Seg presses snap (existing component behavior; filter-style swaps are not state, §1 rule 6).

### 4.4 · COUNTERS

New only: **`stat_dial_changes`**. Bench env `Term` ([ui/screens/DebugScreen.kt:92-104](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/DebugScreen.kt)) gains `> dial {engineDial} · thr {threshold} · changes {n}` — the dial's own receipt printed where all receipts live.

### 4.5 · ACCEPTANCE CRITERIA

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| A | Threshold mapping | CALM 0.70 / BALANCED 0.60 / TENSE 0.50 | unit test on `threshold(ctx)` |
| B | `runLocal` honours the dial | p=0.55: TENSE → isScam=true + blocked bump; CALM → false, no bump | router unit test with fake prefs |
| C | HYBRID fusion honours the dial | fused 0.55 crosses only in TENSE | unit test on :199 path |
| D | Rule path unaffected | Malicious rule verdicts alert at every dial stop | Guard unit matrix + gold suite stays green |
| E | Gold-suite drift | 0 regression | frozen 1000-row suite |
| F | Kill-switch `dial_enabled=false` | threshold(ctx) returns 0.60f at every read; S16 shows LOCKED Term | bench flip, no restart |
| G | S16 truth | ENGINE MODE row renamed; THRESHOLD DIAL prints live numeric | UI audit |
| H | Dial change receipt | `stat_dial_changes` +1 per Seg press | counter test |

### 4.6 · COST · RISKS · KILL-SWITCH

**Cost: S** (~90 LOC: three helpers, two one-line engine reads, one row insert + one rename, bench line).

**Risks.** (1) TENSE floods alerts on noisy phones — the honest sub-line says so, and the correction path already exists to tame it (NOT A SCAM, [ui/screens/InboxScreen.kt:115-121](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/InboxScreen.kt), 30-day silence per [ScamNotificationGuard.kt:115-124](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt)). (2) CALM can silence marginal scams — stated in the same line; the default stays BALANCED so the ship-state is unchanged. (3) Threshold ≠ calibration: the dial moves a decision cut, never the model — the provenance comment at [DecisionOnnxRunner.kt:26-28](../android_app/app/src/main/kotlin/com/frugalshield/ml/DecisionOnnxRunner.kt) keeps its meaning.

**Kill-switch.** `dial_enabled` (default true) — false forces 0.60f at the read helper (single choke point) and renders the LOCKED Term on S16. Bench row + Term state line.

---

## IMPLEMENTATION ORDER — what blocks what

1. **SPEC 1 data layer** (`context/DailyStats.kt` + `recordRupees` → Int + the three Guard hooks + `prune` in `ChaukasApp.onCreate`) — everything else reads the ring; runs against a new ring-vs-counters unit test (1.6-A) before any UI moves.
2. **SPEC 1 UI** (Home TODAY fix with the lifetime split, S15 relabels + 30-day row + PICHLE 14 DIN Term + export line) — independent of the worker; visibly closes the TODAY/lifetime P2.
3. **SPEC 1 worker + plumbing** (`sys/DigestWorker.kt`, channel + id 4003, `MainActivity.kt:74` whitelist edit, internal-ize `catBucket`/`isoWeek`/`formatRupeesLakh`, S13 row, bench line, strings ×14) — needs 1 for `week()`.
4. **SPEC 2 pill** (`private`→`internal` on `sendFamilySms`, S14 HairRow, builder + unit tests) — needs 1's `week()`; lands in minutes once the ring is real.
5. **SPEC 3 tile** (`sys/ShieldTile.kt` + manifest block) — independent; do it while strings bake.
6. **SPEC 4 dial** (KeyStoreHelper helpers → two router reads → S16 rename + insert → bench line) — last so the engine diff is isolated and re-runnable against the gold suite alone.
7. **Release pass:** every acceptance table executed (emulator: WM test-driver for the Saturday anchor, heartbeat-age fakes for the tile, threshold matrix for the router), all four kill-switch rows flipped in a release build, version bump `2.4.0 / code 10` ([build.gradle.kts:18-19](../android_app/app/build.gradle.kts)), gold suite green, tag + release.
