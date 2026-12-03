# CHAUKAS · EXECUTION SPEC — v2.3.0

**`DOCS/SPEC-V2.3.MD · v1.0 · 2026-12-03`**
**`BASELINE: v2.2.0 · HEAD 95beff3 · versionCode 8 → v2.3.0 SHIPS AS versionCode 9`**
**`AUTHOR: product-thinking, round 2 · READER: one solo engineer, one session`**

Three specs, zero open questions. Every hook below was re-verified at HEAD `95beff3` by reading the file — the round-1 docs ([UX-REVIEW-v2.2.md](UX-REVIEW-v2.2.md), [FEATURE-PROPOSALS-v2.2.md](FEATURE-PROPOSALS-v2.2.md)) were written against v2.1.0 (`5a37655`) and v2.2.0 moved the furniture (address-only block keys, `net/ApiClient`, PermStep 01). Do not trust the old line numbers; trust these. Citation format is `File.kt:NN` relative to `android_app/app/src/main/kotlin/com/frugalshield/` unless the path is written out.

Brand voice is law here as in the app ([DESIGN_SPEC](design/CHAUKAS-DESIGN-KIT/01-SPEC/DESIGN_SPEC.md) §5): Hinglish user-facing copy, mono = machine truth, serif = human truth, **0 blur / 0 shadow** (§1 rule 1), **one verdict colour per screen** (§1 rule 2), **PAUSED shown, not hidden** (§5 honesty law), **red belongs to the scam** (§2.3 threat styling) — the shield's own failures are amber. Motion only where it is state (§1 rule 6).

---

## 0 · SHARED GROUND — read this once, it serves all three specs

**Where state lives.** One plain prefs file `"frugalshield"` holds almost everything: switches (`notif_alarm`/`notif_quiet`/`notif_family`, [context/ShieldStore.kt:51-53](../android_app/app/src/main/kotlin/com/frugalshield/context/ShieldStore.kt)), counters (`stat_scanned`, `stat_blocked`, `stat_online_used` via [online/KeyStoreHelper.kt:133-137](../android_app/app/src/main/kotlin/com/frugalshield/online/KeyStoreHelper.kt) `bumpCounter`; `stat_rs_flagged`/`stat_inf_runs` [context/ShieldStore.kt:54-55](../android_app/app/src/main/kotlin/com/frugalshield/context/ShieldStore.kt)), flags `onboarding_done` ([ui/MainActivity.kt:69](../android_app/app/src/main/kotlin/com/frugalshield/ui/MainActivity.kt) read, [:168](../android_app/app/src/main/kotlin/com/frugalshield/ui/MainActivity.kt) write), `session_last_tab` ([:115](../android_app/app/src/main/kotlin/com/frugalshield/ui/MainActivity.kt), [:171](../android_app/app/src/main/kotlin/com/frugalshield/ui/MainActivity.kt)), `family_contact`, `engine_mode` ([online/KeyStoreHelper.kt:112-118](../android_app/app/src/main/kotlin/com/frugalshield/online/KeyStoreHelper.kt)), and the activity ring `recent_activity` ([context/RecentActivityStore.kt:22](../android_app/app/src/main/kotlin/com/frugalshield/context/RecentActivityStore.kt)). Secrets live in `"frugalshield_secure"` (EncryptedSharedPreferences, [online/KeyStoreHelper.kt:47](../android_app/app/src/main/kotlin/com/frugalshield/online/KeyStoreHelper.kt)). The blocklist lives in its own file **`"frugalshield_blocklist"`** ([filter/BlockSenderStore.kt:20](../android_app/app/src/main/kotlin/com/frugalshield/filter/BlockSenderStore.kt)) so a Keystore wipe can't take it down (store header, [:11](../android_app/app/src/main/kotlin/com/frugalshield/filter/BlockSenderStore.kt)).

**The two-channel wrinkle.** `ChaukasApp.createChannels` registers `chaukas_alerts` / `chaukas_critical` / `chaukas_transfer` ([ChaukasApp.kt:26-28](../android_app/app/src/main/kotlin/com/frugalshield/ChaukasApp.kt), [:53-71](../android_app/app/src/main/kotlin/com/frugalshield/ChaukasApp.kt)) — but the scam alert **actually posts to channel id `"scam_alerts"`**, created inside `VernacularAlertOverlay.show` ([ui/VernacularAlertOverlay.kt:98-106](../android_app/app/src/main/kotlin/com/frugalshield/ui/VernacularAlertOverlay.kt), constant `CHANNEL_ID` at [:148](../android_app/app/src/main/kotlin/com/frugalshield/ui/VernacularAlertOverlay.kt), used by the builder at [:132](../android_app/app/src/main/kotlin/com/frugalshield/ui/VernacularAlertOverlay.kt)). The `chaukas_alerts` channel is currently a showcase orphan. The heartbeat checks the channel that matters: **`scam_alerts`**. (Cleaning up the orphan is a one-line hygiene commit, not in scope.)

**Toolchain pins** ([android_app/app/build.gradle.kts](../android_app/app/build.gradle.kts)): AGP 8.5.2 / Kotlin 1.9.24 / Gradle 8.7 (root `build.gradle.kts:3-4`, `gradle-wrapper.properties`), `compileSdk = 34` ([build.gradle.kts:12](../android_app/app/build.gradle.kts)), `minSdk = 29` / `targetSdk = 34` ([:16-17](../android_app/app/build.gradle.kts)), Compose BOM `2024.06.00` ([:102-103](../android_app/app/build.gradle.kts)), lifecycle `2.8.2` ([:110](../android_app/app/build.gradle.kts)), core-ktx `1.13.1` ([:98](../android_app/app/build.gradle.kts)). Release is minified; `proguard-rules.pro` carries only the ONNX/tokenizer `-keep`s and six Tink `-dontwarn`s ([app/proguard-rules.pro:1-10](../android_app/app/proguard-rules.pro)).

**Navigation** is a string-route `NavHost` in `ChaukasGraph` ([ui/MainActivity.kt:100-160](../android_app/app/src/main/kotlin/com/frugalshield/ui/MainActivity.kt)): tabs `SHIELD/FEED/FAMILY/MORE` ([ui/kit/Atoms.kt:92](../android_app/app/src/main/kotlin/com/frugalshield/ui/kit/Atoms.kt)) map to routes `home/feed/family/more` via `tabRoute` ([ui/screens/ShieldScreens.kt:290-295](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)); screen composables registered at [ui/MainActivity.kt:132-159](../android_app/app/src/main/kotlin/com/frugalshield/ui/MainActivity.kt). Real entries travel as an encoded string payload `entry/{payload}` ([ui/MainActivity.kt:151-159](../android_app/app/src/main/kotlin/com/frugalshield/ui/MainActivity.kt)) serialized 4-field CSV by `serializeEntry` ([ui/screens/ShieldScreens.kt:316-317](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)).

**Kill-switch convention (all three specs).** Each feature gates on a Boolean pref, checked **at every use** (cheap `getBoolean`, never cached at init — a kill must apply without a process restart where feasible). The flip surface is the debug bench (`route "debug"`, reachable in release builds from S16's DEBUG BENCH row, [ui/screens/LifeScreens.kt:861-863](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)): three new `KitSwitchRow`s + one `Term` line printing each switch's live state. `adb` flip on debug builds works too (`run-as com.frugalshield`), but the bench is the no-PC path. Defaults: every switch ON.

---

## SPEC 1 · `SHIELD HEARTBEAT` — the shield that checks its own pulse

**Thesis.** Ravi's Xiaomi killed the listener three weeks ago and the app still says PROTECTED — a shield that dies silently is worse than no shield, so the app must verify its own vitals on a clock and say SHIELD PAUSED within hours, in amber, with the fix two taps away.

### 1.1 · DATA — exact keys, exact dependency decision

**New prefs keys, all in `"frugalshield"`** ([context/ShieldStore.kt:26](../android_app/app/src/main/kotlin/com/frugalshield/context/ShieldStore.kt) names the file):

| KEY | TYPE | WRITTEN BY | MEANING |
|---|---|---|---|
| `hb_last_check_ms` | Long | every check run, pass or fail | last time vitals were queried at all |
| `hb_last_ok_ms` | Long | only when all five vitals pass | last time the shield was **verified** healthy |
| `hb_last_gap` | String | on failure | machine token of the failing vital: `"listener"` \| `"post_notifications"` \| `"channel"` \| `"brain"` \| `"blocklist"` \| `""` when healthy |
| `hb_brain_was_armed` | Boolean | set true the first time `brainArmed` is observed true | gates the lost-brain alarm (below) |
| `hb_last_notif_ms` | Long | when a PAUSED notification posts | 24 h re-notify dedup |
| `hb_block_count` | Int | every healthy check | last known blocklist size — detects a wiped prefs file |
| `hb_enabled` | Boolean, default true | bench kill-switch row | kill-switch (§0 convention) |

Counters (via [KeyStoreHelper.kt:133-137](../android_app/app/src/main/kotlin/com/frugalshield/online/KeyStoreHelper.kt)): **`stat_hb_gaps`** (a vital failed), **`stat_hb_notified`** (a PAUSED notification actually posted). Nothing existing changes.

**WorkManager decision — ADD the dependency.** Verified absent today: the dependency block is [build.gradle.kts:93-121](../android_app/app/build.gradle.kts) (onnxruntime, core-ktx, appcompat, compose BOM, navigation, lifecycle, security-crypto, coroutines, junit) — no `androidx.work`. Exact line to add:

```kotlin
implementation("androidx.work:work-runtime-ktx:2.9.1")
```

Justification: **2.9.1 is the last WorkManager line built for `compileSdk 34`** (2.10.x requires 35 — the repo pins 34, [build.gradle.kts:12](../android_app/app/build.gradle.kts)) and its 2024 vintage matches the repo's other pins (BOM `2024.06.00`, lifecycle `2.8.2`). It ships consumer R8 rules → **zero new `proguard-rules.pro` lines** (the file currently only knows ONNX and Tink, [proguard-rules.pro:1-10](../android_app/app/proguard-rules.pro)); post-R8 dex cost ≈ 0.4-0.6 MB, acceptable. It persists work across reboots and process death for free. **Fallback if the team vetoes the dependency** (decided now so the session never stalls): `AlarmManager.setAndAllowWhileIdle` — deliberately *not* `setExact…` (no `SCHEDULE_EXACT_ALARM` permission, batched delivery is fine for a 6 h check) + persist `hb_next_check_ms` + reschedule from `BootCheckReceiver` and `ChaukasApp.onCreate`. Cost: ~80 extra LOC of hand-rolled persistence for strictly worse guarantees. WorkManager wins; the fallback stays in this paragraph, not in the code.

**Manifest** ([android_app/app/src/main/AndroidManifest.xml](../android_app/app/src/main/AndroidManifest.xml)): add `<uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />` after the existing pair at [:13-14](../android_app/app/src/main/AndroidManifest.xml) (least-privilege comment block above them gets one added line: "boot check = the heartbeat's alarm clock"), and register the new receiver after `AlertActionReceiver` at [:46-50](../android_app/app/src/main/AndroidManifest.xml):

```xml
<receiver android:name=".sys.BootCheckReceiver" android:exported="true">
    <intent-filter>
        <action android:name="android.intent.action.BOOT_COMPLETED" />
    </intent-filter>
</receiver>
```

`BOOT_COMPLETED` is a protected system broadcast, so `exported="true"` admits only the system.

### 1.2 · CLASSES — `sys/ShieldHeartbeat.kt` (new), `sys/BootCheckReceiver.kt` (new), three wiring edits

**`ShieldHeartbeat` (object + Worker in one file).**

`runNow(ctx): Boolean` — runs the five vitals in order, returns overall health, writes the keys above. Exact checks:

1. **Listener grant** → `ShieldStore.listenerGranted(ctx)` ([context/ShieldStore.kt:93-98](../android_app/app/src/main/kotlin/com/frugalshield/context/ShieldStore.kt), reads `Settings.Secure "enabled_notification_listeners"`). Gap token `"listener"`.
2. **POST_NOTIFICATIONS** → `ContextCompat.checkSelfPermission(POST_NOTIFICATIONS)` on API 33+ **and** `NotificationManagerCompat.areNotificationsEnabled(ctx)` (the master toggle that also exists pre-33). The exact re-check pattern already runs live on Home ([ui/screens/ShieldScreens.kt:547-551](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)) — copy it, don't reinvent. Gap token `"post_notifications"`.
3. **`scam_alerts` channel enabled** → `nm.getNotificationChannel("scam_alerts")` ([ui/VernacularAlertOverlay.kt:148](../android_app/app/src/main/kotlin/com/frugalshield/ui/VernacularAlertOverlay.kt) is the id): `null` → **recreate it with the exact params `show()` uses** (IMPORTANCE_HIGH + vibration, [ui/VernacularAlertOverlay.kt:98-106](../android_app/app/src/main/kotlin/com/frugalshield/ui/VernacularAlertOverlay.kt)) and count that as healthy; `importance == IMPORTANCE_NONE` → gap token `"channel"` (the user switched it off — show, don't silently re-enable).
4. **Brain armed** → `ShieldStore.brainArmed(ctx)` ([context/ShieldStore.kt:107-111](../android_app/app/src/main/kotlin/com/frugalshield/context/ShieldStore.kt)). **Soft vital, severity-split:** a phone that never downloaded the 397 MB brain is in the honest RULES-ONLY state S04/S16 already print — that is *expected*, not a gap (QA 2.3 made rules-only non-fatal; S05's download is opt-in). So: observe `brainArmed == true` → set `hb_brain_was_armed = true`, no alarm. `brainArmed == false && hb_brain_was_armed == true` → gap token `"brain"` (the brain **vanished** — ODR purge, storage clean; that regression deserves a shout). Never-armed → healthy-for-heartbeat purposes.
5. **Blocklist intact** → `BlockSenderStore.intact(ctx)` (new, below): prefs file opens, every key parses, and `hb_block_count > 0 && current == 0` ⇒ gap token `"blocklist"` (a silently emptied blocklist is data loss, and honesty law says say so). Run **`BlockSenderStore.pruneStale(ctx)` from SPEC 2 first**, so hygiene never reads as a gap. Write `hb_block_count` on every healthy check.

On overall failure: `hb_last_gap = token`, `bumpCounter("stat_hb_gaps")`, and — if `hb_last_notif_ms` older than 24 h — post the PAUSED notification and write `hb_last_notif_ms`, `bumpCounter("stat_hb_notified")`. On success: `hb_last_gap = ""`, `hb_last_ok_ms = hb_last_check_ms = now`.

**The PAUSED notification.** Its own channel **`chaukas_health`**, `IMPORTANCE_DEFAULT`, created in `ChaukasApp.createChannels` ([ChaukasApp.kt:53-71](../android_app/app/src/main/kotlin/com/frugalshield/ChaukasApp.kt)) with string `notif_channel_health` ("Shield health") in all 14 locale files. **Amber, never red** — this is the shield's own failure, and §2.3 reserves red for the scam. Copy (title prefix keeps the existing localized pattern, [res/values/strings.xml:109](../android_app/app/src/main/res/values/strings.xml)):

| gap | TITLE | BODY (Hinglish, honest, actionable) | FIX TARGET |
|---|---|---|---|
| `listener` | `SHIELD PAUSED · NOTIFICATION ACCESS OFF` | "Notification access band hai — scam alerts dikhte hi nahi. 2 tap mein wapas on karo." | `Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS` — the exact intent already in [ui/screens/LifeScreens.kt:200-208](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt) |
| `post_notifications` | `SHIELD PAUSED · ALERTS BLOCKED` | "Chaukas scam pakad raha hai par bata nahi pa raha. Notifications wapas on karo." | `Settings.ACTION_APP_NOTIFICATION_SETTINGS` + `EXTRA_APP_PACKAGE` — same as S16's FIX pill, [ui/screens/LifeScreens.kt:770-778](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt) |
| `channel` | `SHIELD PAUSED · ALERT CHANNEL OFF` | "Scam-alerts channel band hai — notification settings mein wapas on karo." | same app-notification-settings intent |
| `brain` | `BRAIN MISSING · RULES-ONLY MODE` | "397MB brain file nahi mili — rules engine kaam kar raha hai, par neural check band hai. Dobara download karo." | app open on route `brain` |
| `blocklist` | `SHIELD PAUSED · BLOCKLIST GAYAB` | "Blocked senders ki list padhi nahi ja rahi. App kholkar check karo." | app open on route `more` |

Two `PendingIntent`s per notification (explicit-component pattern is already proven for this exact bug class, [ui/VernacularAlertOverlay.kt:110-115](../android_app/app/src/main/kotlin/com/frugalshield/ui/VernacularAlertOverlay.kt)): content tap → `MainActivity` + `putExtra("nav_route", …)`; a second action pill `FIX NOW →` → the settings intent from the table. Notification id `4002` (`VernacularAlertOverlay` owns `4001`, [ui/VernacularAlertOverlay.kt:149](../android_app/app/src/main/kotlin/com/frugalshield/ui/VernacularAlertOverlay.kt)); re-post same id updates in place.

`enqueuePeriodic(ctx)` — `WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("chaukas_heartbeat", ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<HeartbeatWorker>(6, TimeUnit.HOURS).build())`. **No constraints** (no network, no charging — four pref/system reads must run on any phone, any state). `HeartbeatWorker(ctx, params) : CoroutineWorker` → `runNow(applicationContext)`, always `Result.success()` (every throw is caught inside — fail-safe like everything in `ChaukasApp`, [ChaukasApp.kt:4-6](../android_app/app/src/main/kotlin/com/frugalshield/ChaukasApp.kt)).

**`BootCheckReceiver`** — `goAsync()` + IO coroutine: `BlockSenderStore.pruneStale` (SPEC 2), then `runNow`, then `enqueuePeriodic` (KEEP makes re-enqueue idempotent). Then `resultTracker.finish()`. It must not crash-loop the boot — wrap the whole body in `runCatching` (the v2.2 boot crash-loop postmortem is in [ChaukasApp.kt:37-39](../android_app/app/src/main/kotlin/com/frugalshield/ChaukasApp.kt); a receiver is exactly that class of bug).

**Wiring edit 1 — `ChaukasApp.onCreate`** ([ChaukasApp.kt:33-51](../android_app/app/src/main/kotlin/com/frugalshield/ChaukasApp.kt)), after the `UpdateManager` block at [:45-50](../android_app/app/src/main/kotlin/com/frugalshield/ChaukasApp.kt): schedule **only if onboarding is done** — the flag is **`onboarding_done`** (read at [MainActivity.kt:68-69](../android_app/app/src/main/kotlin/com/frugalshield/ui/MainActivity.kt), written when the user first reaches `home`, [:165-173](../android_app/app/src/main/kotlin/com/frugalshield/ui/MainActivity.kt)). Guard both on it and `hb_enabled`:

```kotlin
val p = getSharedPreferences("frugalshield", Context.MODE_PRIVATE)
if (p.getBoolean("onboarding_done", false) && p.getBoolean("hb_enabled", true)) {
    ShieldHeartbeat.runNow(this)          // app-open passive check (OEM-killed WM)
    ShieldHeartbeat.enqueuePeriodic(this) // idempotent KEEP
}
```

**Wiring edit 2 — passive heartbeat from the service.** In `ScamNotificationGuard.onListenerConnected` ([service/ScamNotificationGuard.kt:48-55](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt)): a successful connect **proves** the listener vital — write `hb_last_ok_ms`/`hb_last_check_ms` and clear `hb_last_gap` if it was `"listener"`, via a one-liner `ShieldHeartbeat.noteListenerConnected(this)`.

**Wiring edit 3 — deep-link receive in MainActivity.** `onCreate` reads `intent?.getStringExtra("nav_route")` and `ChaukasGraph` gains one `LaunchedEffect` that navigates to it once after landing on `home` (pattern-compatible with the existing route-effect at [MainActivity.kt:165-173](../android_app/app/src/main/kotlin/com/frugalshield/ui/MainActivity.kt)). Add `override fun onNewIntent` setting the same field so a warm tap works.

### 1.3 · UI — the Home chip gets a truth age

The shield chip is [ui/screens/ShieldScreens.kt:578-589](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt) (pill + `PulseDot` + `SHIELD UP`/`THREAT ACTIVE`, `PulseDot` defined [:397-406](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)). Spec:

- **Threat branch unchanged** (`THREAT ACTIVE`, `Signals.dan`) — one verdict colour per screen (DESIGN_SPEC §1 rule 2); when a scam is live, the scam owns the screen.
- Otherwise render from the heartbeat prefs (read inside the existing 10 s tick recompute, [ShieldScreens.kt:511-514](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)):
  - **green** (`Signals.safe`), age = `now − hb_last_ok_ms` ≤ 7 h → `SHIELD UP · VERIFIED {relTime}` — `relTime` already exists ([ShieldScreens.kt:304-312](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt));
  - **amber** (`Signals.warn`), age > 7 h → `UNVERIFIED {relTime} · TAP TO CHECK`;
  - **red** (`Signals.dan`), `hb_last_check_ms == null` (never ran — WorkManager dead since install) → `UNKNOWN — HEARTBEAT LOST`. Red is allowed here by explicit decision: UNKNOWN is the one chip state where the *shield itself* is the danger, and the text carries the meaning so §6's "colour never the only signal" holds.
- Chip click target when not green: `go("more")` (S16's SHIELD STATUS row is the vitals table, [ui/screens/LifeScreens.kt:753-783](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)). Green chip stays non-clickable (no dead taps).
- **Motion is state:** `PulseDot` gains `alive: Boolean = true` — when the chip is amber/red the dot **freezes** (alpha fixed at 1f, no `infiniteTransition`), per DESIGN_SPEC §1 rule 6 (pulse dot = shield state; a paused shield must not pulse).
- **S16 SHIELD STATUS row** ([LifeScreens.kt:758-783](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)) sub-line gains one mono segment: `HEARTBEAT VERIFIED {relTime}` (or `HEARTBEAT LOST`), same re-query tick as its siblings — the row already re-queries real state per resume.

**Passive re-check on every resume (the OEM-killer edge).** WorkManager can be killed on aggressive OEMs; the app must heal the truth whenever it is open. `LifeScreens` already has the exact pattern — `onResumeTick()` bumps a state on every `ON_RESUME` so real grants are re-queried ([ui/screens/LifeScreens.kt:118-135](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)) — and Home already re-queries POST_NOTIFICATIONS per 10 s tick in part ([ShieldScreens.kt:547-551](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)). Spec: `HomeScreen` adopts `onResumeTick` (add the `remember(tick)`-keyed reads it already uses), and on each resume calls `ShieldHeartbeat.passiveCheck(ctx)` — vitals 1, 2, 3 only (cheap, no notification posting, no brain probe) — writing `hb_last_check_ms` and, on all-pass, `hb_last_ok_ms`. Result: while the user uses the app at all, the chip can never lie for more than one resume.

### 1.4 · COUNTERS

New only: `stat_hb_gaps`, `stat_hb_notified` (both in plain `"frugalshield"`, via [KeyStoreHelper.kt:133-137](../android_app/app/src/main/kotlin/com/frugalshield/online/KeyStoreHelper.kt)). `stat_scanned` / `stat_blocked` untouched — the heartbeat scans nothing.

### 1.5 · ACCEPTANCE CRITERIA

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| A | Listener revoked → PAUSED notif | bench "RUN HEARTBEAT NOW" pill (new, this spec's §1.6) → ≤ 2 s; real path ≤ 6 h | emulator: `settings put secure enabled_notification_listeners ""` |
| B | POST_NOTIFICATIONS denied → notif | same SLA | API 33 emulator, deny from settings |
| C | `scam_alerts` channel set to NONE → notif | same SLA; missing channel silently recreated | NotificationManager audit |
| D | Brain lost (armed → gone) → notif; never-armed → no notif | exact | unit test on `runNow` with fake prefs |
| E | Reboot → check runs | ≤ 30 s after boot | `BootCheckReceiver` logcat + `hb_last_check_ms` |
| F | Chip states | green ≤ 7 h / amber > 7 h / red never-checked, text per SPEC 1 §1.3 | UI audit, both polarities |
| G | Network calls in heartbeat | 0 | grep gate: no `net.` import in `sys/ShieldHeartbeat.kt` |
| H | Battery | < 0.1%/day (4 checks/day, no wakelock) | BatteryManager soak |
| I | Kill-switch `hb_enabled=false` | worker no-ops, chip renders legacy `SHIELD UP` | bench row flip, no restart |

### 1.6 · COST · RISKS · KILL-SWITCH

**Cost: S** (~250 LOC: one file, one receiver, three wiring edits, manifest line, one dependency, strings ×14, chip edit).

**Risks.** (1) OEMs kill WorkManager too — accepted: the passive ladder (resume checks, SPEC 1 §1.3, + `onListenerConnected`, §1.2) means an app the user actually opens self-heals; ROADMAP open question #3's soak remains the honest test. (2) Notification fatigue — 24 h dedup + amber IMPORTANCE_DEFAULT + one id (re-post updates) keeps a broken phone at max one nag per day. (3) Cry-wolf on the brain vital — gated by `hb_brain_was_armed` so a never-downloaded brain never alarms.

**Kill-switch.** `hb_enabled` (default true) checked in `runNow` (no-op), `enqueuePeriodic` (no-op), and the chip render (falls back to the v2.2 `SHIELD UP` text). Flip on the bench without an update.

**Bench row (part of this spec's UI):** DebugScreen gains one `KitSwitchRow` `HEARTBEAT` + a `Pill("RUN HEARTBEAT NOW", SM)` + one `Term` line `> heartbeat last_ok {relTime} · last_gap {token}` — the bench's env-dump pattern ([ui/screens/DebugScreen.kt:92-103](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/DebugScreen.kt)) is the chassis.

---

## SPEC 2 · `TRUST-BUT-VERIFY` — bharosa se poochho, phir bharosa karo

**Thesis.** The bypass that guards the whole pipeline is a `contains()` match on a user-controllable field checked before every other rule — a WhatsApp contact saved "HDFC-BNK" sails through with a KYC link today. Kill the substring, scope the bypass to real SMS apps, and make every granted bypass leave a receipt.

### 2.1 · THE HOLE, EXACTLY

`TrustedSenderStore.isTrusted` is `all(context).any { token.contains(it) }` on the notification **title** ([context/TrustedSenderStore.kt:41-45](../android_app/app/src/main/kotlin/com/frugalshield/context/TrustedSenderStore.kt)); the Guard consults it **first**, before Stage-1 rules, for **every** watched package — WhatsApp, Telegram, Paytm, GPay included ([service/ScamNotificationGuard.kt:78-83](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt); the watched set is [:176-182](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt)). A bypass `return`s silently — no ledger row, no counter ([ScamNotificationGuard.kt:80-83](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt)) — so Home has no way to know the engine was ever skipped.

### 2.2 · DATA — the exact DLT-shape match

**Rewrite `TrustedSenderStore.isTrusted`** ([TrustedSenderStore.kt:41-45](../android_app/app/src/main/kotlin/com/frugalshield/context/TrustedSenderStore.kt)):

```kotlin
// Accepted shapes:
//   EXACT      : token == stored entry (trim + uppercase, no substring)
//   DLT-3-SEG  : ^[A-Z]{2}-[A-Z0-9]{2,14}-[A-Z0-9]{2,15}$ AND middle
//                segment == a stored entry (the brief's example shape,
//                generalized to allow digits inside segments — some carrier
//                codes carry them). Operator-prefix variance: SBI ships as
//                VM-SBINB / AD-SBINB / SB-SBINB — the stable part is the
//                bank code, not the carrier prefix.
//   Anything else — including any 2-segment title not stored verbatim —
//   is NOT trusted. A bare 6-char short-code ("SBINB") is just EXACT.
private val DLT_3SEG = Regex("""^[A-Z]{2}-[A-Z0-9]{2,14}-[A-Z0-9]{2,15}$""")
fun isTrusted(ctx: Context, senderHeader: String?): Boolean {
    val t = senderHeader?.trim()?.uppercase(Locale.US) ?: return false
    val set = all(ctx)                                   // defaults + user rows
    if (t in set) return true                            // exact — the contains() dies
    if (DLT_3SEG.matches(t)) return t.split("-")[1] in set
    return false
}
```

Rationale anchored in the repo, not invented: `DEFAULTS` = `"HDFC-BNK","ICICI-BNK","SBI-BNK","SBINB","VM-SWIGGY","JD-IRCTC"` ([TrustedSenderStore.kt:22](../android_app/app/src/main/kotlin/com/frugalshield/context/TrustedSenderStore.kt)) mixes dashed showcase headers and bare bank short-codes; the engine's own `verifiedSenders` regex already carries the real 140-series tokens (`HDFCBK|SBIINB|…`, [filter/Stage1RuleEngine.kt:36-42](../android_app/app/src/main/kotlin/com/frugalshield/filter/Stage1RuleEngine.kt)). Spoof fixtures (become unit tests):

| TITLE | PKG | v2.2 RESULT | v2.3 RESULT |
|---|---|---|---|
| `HDFC-BNK-FAKE` | com.whatsapp | **BYPASSED** (contains "HDFC-BNK") | not trusted (3-seg, middle `BNK` ∉ set) |
| `HDFC-BANK` | com.whatsapp | BYPASSED | not trusted (no shape) |
| `HDFC-BNK` | com.android.mms | bypassed | **bypass preserved** (exact) |
| `VM-SBINB` | com.google.android.apps.messaging | bypassed (contains `SBINB`) | **bypass preserved** (3-seg, stem ∈ set) |
| `XX-SWIGGY` | com.whatsapp | BYPASSED | not trusted (package-scoped + not stored) |

**Package scoping.** The Guard's bypass line ([ScamNotificationGuard.kt:80](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt)) becomes:

```kotlin
if (pkg in SMS_PACKAGES && TrustedSenderStore.isTrusted(this, title)) { … }
```

with `SMS_PACKAGES` = the three `WATCHED_PACKAGES` entries with real SMS semantics ([ScamNotificationGuard.kt:176-182](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt)) — **`com.android.mms`, `com.google.android.apps.messaging`, `com.samsung.android.messaging`** — **plus** `Telephony.Sms.getDefaultSmsPackage(ctx)` resolved per post (user's chosen default SMS app; one `Telephony` call, cached per `onNotificationPosted`). `com.google.android.gms` is **deliberately not** added: it is not in the watched set, is not an SMS app, and widening the bypass to it would be exactly the surface this spec removes. A social app's title is a user-typed contact name — after this change it can never silence the engine.

**Ledger every bypass.** Inside the bypass branch, before `return`: `RecentActivityStore.append(ctx, "BHAROSA_PASS", "bharosa-allow", isScam = false, title = title)` (the 5-arg signature lands with SPEC 3 — if SPEC 2 is implemented first, append the 4-arg call and add `title` in SPEC 3's migration) and `KeyStoreHelper.bumpCounter(ctx, "stat_bharosa_allowed")`. The bypass becomes visible on Home's stream and in the INBOX (SPEC 3) with its own provenance chip — H1.2's provenance-chip promise finally reaching the store, not just the UI.

**Block timestamps + 90-day prune.** `BlockSenderStore.block` stores `Boolean true` today ([filter/BlockSenderStore.kt:25-30](../android_app/app/src/main/kotlin/com/frugalshield/filter/BlockSenderStore.kt)) — un-ageable. Migrate **values, not keys**: `block()` writes `putLong("block_addr:<lowercased addr>", now)`, `block_pkg:` keys likewise get a Long stamp ([BlockSenderStore.kt:27-28](../android_app/app/src/main/kotlin/com/frugalshield/filter/BlockSenderStore.kt)); `isBlocked` reads `getLong(key, 0L) > 0` with a legacy fallback (`getBoolean` in a `runCatching`, treated as `now` at migration). **The engine never sees values** — `Stage1RuleEngine.isBlocked` tests key membership only ([filter/Stage1RuleEngine.kt:122-128](../android_app/app/src/main/kotlin/com/frugalshield/filter/Stage1RuleEngine.kt)) and `snapshot()` returns keys ([BlockSenderStore.kt:50](../android_app/app/src/main/kotlin/com/frugalshield/filter/BlockSenderStore.kt)) — so this migration is transparent to the pipeline. New:

```kotlin
fun pruneStale(ctx: Context) {
    // block_addr entries older than 90 days with no re-offense die on boot.
    // re-offense = SPEC 3 ledger row: title.lowercase() == addr && isScam && ts > blockTs
    // pruned keys: Log.i + bumpCounter(ctx, "stat_blocks_pruned") — no silent deletion
}
```

Boot hooks: `BootCheckReceiver` (SPEC 1) and `ChaukasApp.onCreate` (after the heartbeat block, [ChaukasApp.kt:45-50](../android_app/app/src/main/kotlin/com/frugalshield/ChaukasApp.kt)) both call it — idempotent, cheap (one prefs scan).

### 2.3 · UNDO — `recent_blocks` + the trusted-screen section

**`recent_blocks` map.** `AlertActionReceiver`'s block branch ([service/AlertActionReceiver.kt:37-42](../android_app/app/src/main/kotlin/com/frugalshield/service/AlertActionReceiver.kt)) — which writes **address-only** keys since v2.2 (`EXTRA_ADDR`, [ui/VernacularAlertOverlay.kt:124-130](../android_app/app/src/main/kotlin/com/frugalshield/ui/VernacularAlertOverlay.kt)) — additionally records the block for undo: prefs `"frugalshield"`, key **`recent_blocks`**, value = `JSONObject { addr(lowercased): tsMs }` (`org.json`, no new dependency; JSON because a notification title may legally contain `:` or `|` — the CSV lessons of v2.2.0 live at [RecentActivityStore.kt:57-66](../android_app/app/src/main/kotlin/com/frugalshield/context/RecentActivityStore.kt)). Cap 20 entries, oldest evicted.

**UI — "RECENTLY BLOCKED" on the trusted screen.** `TrustedScreen` ([ui/screens/LifeScreens.kt:894-987](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)) gains a section between the trust rows and the add-sender card: mono kicker `RECENTLY BLOCKED · 24H UNDO`, then one `HairRow` per recent block ([:919-945](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt) row pattern) — `MonoText(addr, 10)` + `relTime` (import from [ShieldScreens.kt:304-312](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt) or duplicate the 5-line helper) + `Pill("UNDO", PillTone.GHOST, PillSize.SM)`. Entries expire from the UI at 24 h (map entry retained, row hidden — a stale UNDO is worse than none). UNDO action = `BlockSenderStore.unblock(ctx, null, addr)` ([BlockSenderStore.kt:32-37](../android_app/app/src/main/kotlin/com/frugalshield/filter/BlockSenderStore.kt)) + remove the `recent_blocks` entry. The engine picks the unblock up with **zero new plumbing** — the Guard re-reads the blocklist snapshot on every posted notification ([ScamNotificationGuard.kt:61-65](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt)). No red: `GHOST` pill, amber sub-line — undoing is maintenance, not danger (DESIGN_SPEC §2.3: red is threat styling). The same UNDO rides the INBOX correction path (SPEC 3 §3.3) — one store, two doors.

### 2.4 · UI — provenance chips (machine truth in the mono slot)

S17's rows ([LifeScreens.kt:918-946](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)) and the INBOX render the bypass provenance chip `BHAROSA ALLOW` as 8 px mono + `Signals.safe` dot (kit `RiskBadge` pattern, [ui/kit/Atoms.kt:148-165](../android_app/app/src/main/kotlin/com/frugalshield/ui/kit/Atoms.kt) — hue + label + dot, §6). No new screens, no new motion.

### 2.5 · COUNTERS

New: **`stat_bharosa_allowed`** (one per bypass), **`stat_blocks_pruned`** (one per aged-out block). Unchanged: `stat_scanned`/`stat_blocked` — a bypass is a *skip*, not a scan, and stays uncounted as one (its visibility is the ledger row + its own counter).

### 2.6 · ACCEPTANCE CRITERIA

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| A | Spoofed `HDFC-BNK-FAKE` via WhatsApp | routed to rules/neural, never bypassed | `Stage1Verdict` unit fixture on `isTrusted` |
| B | Real DLT header via the 3 SMS packages | bypass preserved, 0 ms OTP path | OTP FPR 0.0 gate stays green (gold suite) |
| C | Operator-prefixed `VM-SBINB` via SMS | bypass preserved (stem rule) | unit fixture |
| D | Every bypass → ledger row `source="bharosa-allow"` | 100% | Guard unit test: N bypasses ⇒ N rows |
| E | Gold-suite verdict drift from (match + scoping) | 0 regression | frozen 1000-row suite ([Stage1RuleEngineTest.kt](../android_app/app/src/test/kotlin/com/frugalshield/Stage1RuleEngineTest.kt)) |
| F | Block → UNDO (trusted screen) → next message from addr scanned again | ≤ 1 tick (Guard re-reads snapshot per post) | instrumented test |
| G | `block_addr` 90+ days, no re-offense | pruned on boot; `stat_blocks_pruned`+1 | unit test with injected clock |
| H | `block_addr` 90+ days **with** re-offense row | kept | unit test |
| I | Legacy boolean block entries | readable by `isBlocked` after migration | unit test |

### 2.7 · COST · RISKS · KILL-SWITCH

**Cost: S** (~200 LOC: one store rewrite, one Guard guard, one receiver line, one screen section, prune).

**Risks.** (1) Real-world DLT variance wider than two shapes (some banks send bare `-BNK` suffixes) — the failure mode is benign-by-design: an untrusted header just walks the normal pipeline, where `verifiedSenders` ([Stage1RuleEngine.kt:101-106](../android_app/app/src/main/kotlin/com/frugalshield/filter/Stage1RuleEngine.kt)) still grants Benign on clean transactional shape — **OTP FPR cannot regress from this change**, and E gates it. (2) Stem-equality trusts any operator-prefixed form of a stored stem — accepted: titles inside the 3 SMS packages come from the network header, not the user, and SPEC 3's correction path is the human override. (3) In-scope neighbour while touching this file: `FAMILY_ALERT_TEXT` still says "FrugalShield" ([ui/VernacularAlertOverlay.kt:155-157](../android_app/app/src/main/kotlin/com/frugalshield/ui/VernacularAlertOverlay.kt)) — one-string rename to "Chaukas", H1.4-E's leftover, ride along.

**Kill-switch.** `bharosa_strict` (default true). False → `isTrusted` returns the v2.2 `contains()` result and the Guard drops the `pkg in SMS_PACKAGES` clause (keep the old body as `isTrustedLegacy`, private). Bench row `BHAROSA STRICT` + Term state line.

---

## SPEC 3 · `NOTIFICATION INBOX — LITE` — "WHAT THE SHIELD SAW"

**Thesis.** FEED promises "Har scan ka record." ([ui/screens/ShieldScreens.kt:753-757](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)) and then forgets everything after 20 rows ([context/RecentActivityStore.kt:23](../android_app/app/src/main/kotlin/com/frugalshield/context/RecentActivityStore.kt)) with no title, no provenance, no undo, no correction — a 300-row ledger with per-row provenance and a working NOT-A-SCAM turns the diary into a courtroom record.

### 3.1 · DATA — the ledger, upgraded in place

**Decision: migrate `RecentActivityStore` from a prefs CSV string to a JSONL file — decided, justified.** The current store is one prefs string, `;`-joined rows, `,`-joined fields ([RecentActivityStore.kt:13](../android_app/app/src/main/kotlin/com/frugalshield/context/RecentActivityStore.kt), [:38](../android_app/app/src/main/kotlin/com/frugalshield/context/RecentActivityStore.kt)), and v2.2.0 **already had to hack it**: category/source can contain commas, so deserialize rejoins the middle fields ([RecentActivityStore.kt:57-66](../android_app/app/src/main/kotlin/com/frugalshield/context/RecentActivityStore.kt)). This spec adds the notification **title** — free text with commas, semicolons, Devanagari, emoji. A third CSV layer is a bug factory; prefs rewrite the *entire* ~45 KB string on **every** append (a 30-notification burst = ~1.4 MB of rewrites), while a file appends one line. Spec:

- **File:** `filesDir/ledger/verdicts.jsonl`. **Serialization (exact):** one JSON object per line, fixed key order, `org.json.JSONObject` (no new dependency):
  `{"ts":1700000000000,"cat":"MALICIOUS_LINK","src":"rules","scam":1,"ttl":"BP-ESCO BILL","cor":0}`
  `ts` Long · `cat` String (category/reason token) · `src` String (provenance) · `scam` 0|1 · `ttl` String|null (notification **title only**) · `cor` 0|1 (user corrected).
- **Ring 300.** Append = `File.appendText(line + "\n")` (single fsync-able write). Trim: when lines > **400**, rewrite keeping newest 300 (`write` to `verdicts.jsonl.tmp` → `renameTo` — crash-safe atomic swap). Bounded rewrite amortized to ~1 per 200 appends.
- **API (same object, same file):** `Entry` gains `title: String? = null` and `corrected: Boolean = false` (defaults keep every existing constructor call compiling); `append(ctx, category, source, isScam, title: String? = null)`; `readAll` returns newest-first as today; `markCorrected(ctx, ts)` (sets `cor:1` on the matching row — one bounded rewrite, user-initiated); `trimIfNeeded(ctx)` called from `ChaukasApp.onCreate`; `clear` unchanged.
- **One-time migration** (flag `ledger_migrated_v23` in `"frugalshield"`): if prefs key `recent_activity` ([RecentActivityStore.kt:22](../android_app/app/src/main/kotlin/com/frugalshield/context/RecentActivityStore.kt)) exists → parse legacy rows → append as `ttl=null, cor=0` → **remove the prefs key**. Home/FEED history survives.
- **PRIVACY LAW (state it in the store header, the screen footer, and the unit test):** the schema has **no body field** — title-only. The title is metadata the user's own shade already displays for every notification ([VernacularAlertOverlay.kt:134](../android_app/app/src/main/kotlin/com/frugalshield/ui/VernacularAlertOverlay.kt) prints category copy, never body); message bodies remain unparsed-at-rest exactly as the store header has always promised ([RecentActivityStore.kt:8-10](../android_app/app/src/main/kotlin/com/frugalshield/context/RecentActivityStore.kt)). Acceptance B is a schema-lint test: deserialize any line, assert the key set is **exactly** `{ts,cat,src,scam,ttl,cor}`.

### 3.2 · THE INBOX SCREEN

- **Route:** `"inbox"`, registered in `ChaukasGraph` after `feed` ([ui/MainActivity.kt:138](../android_app/app/src/main/kotlin/com/frugalshield/ui/MainActivity.kt)); not a tab — tabs stay `SHIELD/FEED/FAMILY/MORE` ([ui/kit/Atoms.kt:92](../android_app/app/src/main/kotlin/com/frugalshield/ui/kit/Atoms.kt)).
- **Entry point — the Feed header:** under `FeedScreen`'s `ScreenHead(kicker="LEDGER", title="Har scan ka\nrecord.", …)` ([ui/screens/ShieldScreens.kt:753-757](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)), add a right-aligned `MonoText("WHAT THE SHIELD SAW · FULL INBOX →", size=8, clickable { go("inbox") })` on the same row as the existing `FilterRow` ([ShieldScreens.kt:758-760](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)). Home's `VIEW LEDGER →` ([ShieldScreens.kt:614-619](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)) keeps pointing to `feed` (no rewiring of Home).
- **Composition (kit only):** `ScreenHead(kicker="INBOX", title="What the shield saw.", sub="Har verdict ka pura hisaab. Title tak hi — message body kabhi store nahi hoti.")` → `FilterRow` with **`ALL / FLAGGED / ALLOWED`** (component [ShieldScreens.kt:467-487](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)) → `LazyColumn` of rows → `TabBar(active = Tab.FEED)`.
- **Filter semantics (exact):** `FLAGGED` = `scam==1 && cor==0 && src!="bharosa-allow"`; `ALLOWED` = everything else (`scam==0 || cor==1 || src=="bharosa-allow"`); `ALL` = all 300.
- **Per-row** (kit `HairRow` [ui/kit/Atoms.kt:263-272](../android_app/app/src/main/kotlin/com/frugalshield/ui/kit/Atoms.kt)): line 1 = `MonoText(title ?: "(title not stored)", 9, SemiBold)` + right `MonoText(relTime, 8)`; line 2 = human label via `ledgerLabel` ([ui/screens/LifeScreens.kt:234-249](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)) + **provenance chip** (below) + `RiskBadge` when flagged ([ui/kit/Atoms.kt:148-165](../android_app/app/src/main/kotlin/com/frugalshield/ui/kit/Atoms.kt)); line 3 = action pills, `PillSize.SM`:

  **Provenance chip map** (mono 8 px + dot; source values are the real ones the pipeline emits — [online/HybridRouter.kt:119](../android_app/app/src/main/kotlin/com/frugalshield/online/HybridRouter.kt) `"rules"`, [:127](../android_app/app/src/main/kotlin/com/frugalshield/online/HybridRouter.kt) `"on-device int4"`, [:151](../android_app/app/src/main/kotlin/com/frugalshield/online/HybridRouter.kt) online model name, [:219](../android_app/app/src/main/kotlin/com/frugalshield/online/HybridRouter.kt) `"rules-only"`, [:238](../android_app/app/src/main/kotlin/com/frugalshield/online/HybridRouter.kt) `"none"`):

  | src | CHIP | TONE |
  |---|---|---|
  | `rules`, `rules-only` | `RULES` | neutral (onSurfaceVariant) |
  | `on-device int4` | `ON-DEVICE` | neutral |
  | any other model name | `CLOUD` | neutral |
  | `none` | `FALLBACK` | amber (`Signals.warn`) |
  | `bharosa-allow` | `BHAROSA ALLOW` | safe |
  | `user-corrected` | `USER CORRECTED` | safe |

  - **`UNDO BLOCK`** — only when the row's `ttl` is in `recent_blocks` within 24 h (SPEC 2 map): `BlockSenderStore.unblock(ctx, null, ttl)` + remove map entry.
  - **`NOT A SCAM`** — only when `scam==1 && cor==0 && ttl != null` (a pre-v2.3 row with `ttl=null` shows the honest disabled line "TITLE MISSING — CORRECTION UNAVAILABLE"): `BlockSenderStore.unblock(ctx, null, ttl)` (blocklist reverts, 1:1 with the key this verdict produced) + `CorrectionStore.record(ctx, ttl)` + `RecentActivityStore.markCorrected(ctx, ts)` + `bumpCounter("stat_corrected")`. Row re-renders under ALLOWED with the `USER CORRECTED` chip.
  - **`REPORT TO 1930`** — `dial1930(ctx)` ([ShieldScreens.kt:359-367](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt), `Intent.ACTION_DIAL` `tel:1930` — the same pattern the alert's phone action uses, [ui/VernacularAlertOverlay.kt:116-120](../android_app/app/src/main/kotlin/com/frugalshield/ui/VernacularAlertOverlay.kt)). **No prefilled note — stated plainly: `ACTION_DIAL` carries only the `tel:` URI and no text channel; the dialer ignores extras.** An SMS draft to 1930 (`smsto:`) is *not* an official reporting channel (reporting = the call or cybercrime.gov.in), so the app will not fake one; the checklist that 1930/cybercrime.gov.in will ask for (number, platform, amount, time) is F10's future surface, not this one.
  - Row tap → `go("entry/" + Uri.encode(rowJson))` — `VerdictEntryScreen` ([ui/screens/ShieldScreens.kt:1013-1087](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)) parses the wide JSON with fallback to legacy `parseEntry` ([ShieldScreens.kt:319-325](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)); when `ttl` present, the `from` line (:1046) shows the real title instead of `NOTIFICATION · <source>`, and the body apology (:1048) renders only for `ttl==null` rows. A `cor==1` row gets one extra mono state line: `USER CORRECTED · NOT A SCAM` — the verdict is history, the user's word is final, both shown.
- **Footer** (mono 8 px, `Term` footer pattern [ui/kit/Atoms.kt:304-316](../android_app/app/src/main/kotlin/com/frugalshield/ui/kit/Atoms.kt)): `TITLE METADATA ONLY · MESSAGE BODY NEVER STORED · NEVER LEAVES THIS DEVICE`.
- **Motion:** none new. Filter changes snap (DESIGN_SPEC §1 rule 6 — animation is state, and a filter swap is not state); corrections re-render in place.

### 3.3 · THE CORRECTION PATH — Guard consults before alerting

**`CorrectionStore`** (new tiny object, `context/CorrectionStore.kt`): prefs `"frugalshield"`, key **`corrections`**, value = `JSONObject { addr(lowercased) : tsMs }`, cap 200 (oldest evicted). `isCorrected(addr, withinDays=30): Boolean` and `record(ctx, addr)`.

**Guard consult** ([service/ScamNotificationGuard.kt](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt)) — on **both** alert paths, checked *before* the heads-up posts:

- Rule path ([ScamNotificationGuard.kt:96-111](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt)): if `CorrectionStore.isCorrected(title)` → skip the `stat_blocked` bump at [:100](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt) (move it inside the alert branch), append the ledger row with **`source = "user-corrected"`** replacing `"rules"` ([ScamNotificationGuard.kt:101](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt)), and skip `alertOverlay.show` ([:102-111](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt)). `stat_scanned` still bumps — the scan happened.
- Neural path ([ScamNotificationGuard.kt:113-139](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt)): same suppression around the `alertOverlay.show` at [:128-137](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt) and source override at [:127](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt). `stat_blocked` was bumped inside `HybridRouter.runLocal` ([online/HybridRouter.kt:191](../android_app/app/src/main/kotlin/com/frugalshield/online/HybridRouter.kt)) and **stays bumped, deliberately**: the engine's receipt is history and does not rewrite itself — CATCH RATE keeps the engine's truth; the user's final word lives in `stat_corrected` + the corrected row. (Documented tradeoff, not an oversight.)
- Re-alert edge: a correction does not outlive its evidence — a *new* scam shape from the same addr is still a row (visible), just silent, for 30 days; after 30 days the addr alerts again normally. The user can re-correct or block again; `corrections` is a judgment cache, not a trust list — bharosa stays the only auto-allow.

**Home truth fix (one line):** `liveScam` predicate ([ui/screens/ShieldScreens.kt:520](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)) gains `&& !it.corrected && it.source != "bharosa-allow"` — a corrected/bypassed row can never fire `THREAT ACTIVE` on Home.

### 3.4 · COUNTERS

New: **`stat_corrected`** (one per NOT-A-SCAM). Unchanged: `stat_scanned`, `stat_blocked` (see 3.3 for the deliberate exception), `stat_online_used`, `stat_bharosa_allowed` (SPEC 2). Home/FEED/S15 render from `readAll` — no counter changes needed there.

### 3.5 · ACCEPTANCE CRITERIA

| # | CRITERION | TARGET | MEASURE |
|---|---|---|---|
| A | Rows retained | ≥ 300 (vs 20 today) | store unit test: append 350, `readAll().size == 300` |
| B | Body fields in schema | 0, by construction | schema-lint test: key set exactly `{ts,cat,src,scam,ttl,cor}` |
| C | Migration | old ≤20 prefs rows → JSONL once, flag set, prefs key removed, titles `null` | unit test + manual upgrade from v2.2.0 build |
| D | INBOX open latency, 300 rows, 4 GB device | ≤ 300 ms cold | adb bench (`am start -n …/.ui/MainActivity` + report) |
| E | File rewrite cost | 1 line/append; full rewrite only past 400 lines | file-size + mtime audit on burst replay |
| F | NOT A SCAM | blocklist reverts 1:1 (`block_addr:<ttl>` gone), corrections+1, row `cor=1` | unit test vs BlockSenderStore keys |
| G | Corrected addr re-posts within 30 days | 0 heads-up; row `source="user-corrected"` | Guard unit matrix |
| H | Corrected/bypass rows on Home | never trigger `THREAT ACTIVE` | unit + UI audit (:520 predicate) |
| I | UNDO BLOCK visibility | exactly for `recent_blocks` entries < 24 h old | unit test |
| J | REPORT TO 1930 | `ACTION_DIAL` fires; 0 text claimed in any string | grep gate: no `sms_body` to 1930 |
| K | Titles in storage | notification title only; `null` for pre-migration rows | schema + fixture |
| L | Kill-switch `inbox_ledger=false` | Guard appends `ttl=null`, corrections unconsulted, INBOX renders disabled `Term` | bench flip |

### 3.6 · COST · RISKS · KILL-SWITCH

**Cost: M** (~450 LOC: store migration + one screen + Guard hooks + entry-screen touch — the M of this release; the JSON serialization patterns exist and the kit components all exist).

**Risks.** (1) Titles for WhatsApp/Telegram are contact names — PII-adjacent, but already displayed in the user's own shade and already stored when the user taps Block (`block_addr`, [BlockSenderStore.kt:28](../android_app/app/src/main/kotlin/com/frugalshield/filter/BlockSenderStore.kt)); stance documented in the store header; the field is nullable so the stricter v2.2 posture is one pref away. (2) Burst storms rewrite-bound, not unbounded (E). (3) Corrections could be mistaken for retraining input — there is none: no egress, no server; `stat_corrected` is a local receipt.

**Kill-switch.** `inbox_ledger` (default true). False → Guard appends with `ttl=null` (schema-valid), corrections map is neither written nor consulted (fail-open to alerting — safer), INBOX renders `ScreenHead` + one `Term` line `> INBOX DISABLED BY BENCH SWITCH · 20-ROW RING STILL RUNNING`. Bench row `INBOX LEDGER` + state line.

---

## IMPLEMENTATION ORDER — what blocks what

1. **SPEC 2 store-level first** (TrustedSenderStore exact-match + Guard package scoping + block-timestamp migration + `recent_blocks` + prune) — pure engine, zero UI; runs against the gold suite; SPEC 1's blocklist-vital needs the migrated timestamps, SPEC 3's UNDO needs `recent_blocks`.
2. **SPEC 1** (gradle dep → `sys/ShieldHeartbeat.kt` + `BootCheckReceiver` → manifest + `ChaukasApp` wiring → Home chip + bench row) — independent of 3, but lands after 2 so prune-before-check is real; SPEC 3's boot hooks ride the receiver built here.
3. **SPEC 3 storage** (JSONL 300-row ledger + migration + Guard title-passing) — must exist before any screen consumes the new fields; Home/FEED keep working unchanged through the migration.
4. **SPEC 3 UI + corrections** (INBOX route + Feed header link + row actions + `CorrectionStore` + Guard consult + Home `liveScam` fix) — needs 1's `recent_blocks` (UNDO) and 3's fields.
5. **Release pass:** acceptance tables A-… executed (emulator: revoke listener, deny POST_NOTIFICATIONS, kill channel, reboot, 350-row burst, correction/undo matrix), bench kill-switch rows verified in release build, version bump `2.3.0 / code 9` ([build.gradle.kts:18-19](../android_app/app/build.gradle.kts)), gold suite green, tag + release.
