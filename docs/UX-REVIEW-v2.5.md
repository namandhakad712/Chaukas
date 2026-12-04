# CHAUKAS · UX REVIEW — v2.5.0
**Reviewer:** human-review panel, three-persona walkthrough of the shipped v2.4.0 code
**Date:** 2026-12-04 · **Scope:** the real member flow — onboarding S01–S04 → listener grant → home S06 → first verdict S12/S09 → panic → family S14 → settings S18, plus the outbound surfaces (alert notification, family SMS, weekly report).
**Method:** walked the code in flow order (MainActivity → SetupScreens → ShieldScreens → LifeScreens → InboxScreen → VernacularAlertOverlay/AlertActionReceiver/stores), tapped every path on paper, counted taps, and asked one question per screen: *does the ₹10-13k, 45+, low-English-literacy member know what to do here?*

**Ground:** DESIGN-SPEC v2 voice laws (mono caps = machine truth, serif italic = human voice) and VISUAL-REVIEW-v2.4. Contrast, typography and ramp findings from that review are **not re-reported** here; where a v2.4 flag is still open *and* it breaks a persona path, it is noted once as "carried over" (§4 #1), not as a new finding.

**Verdict keys:** 💥 harms the member now · ⚠️ confusion/dead-end · ✅ already right (recorded so nobody "fixes" it back)

---

## 0 · One-paragraph verdict

The shield's *decisions* are honest and the panic screen is genuinely good design — but the app speaks **three languages the target member does not read**: Android-settings jargon ("POST_NOTIFICATIONS denied — alert path dark"), machine categories ("IMPERSONATION_URGENCY"), and — worst — the **outbound SMS to Maa is pure English**. A first-timer who skips notification access gets a **green all-clear Home** with no trace that the shield is blind, the panic screen is **unreachable for every scam that is not digital-arrest**, and blocking a sender from the alert gives **zero feedback and an undo buried 4 taps deep**. None of these cost more than a screen of code. Three must land in v2.5 (marked 💥🚨 in §4): the disarmed-shield all-clear, the English family/weekly SMS, and panic reachability.

---

## 1 · PERSONA 1 — FIRST-TIMER (never granted a notification-listener; doesn't know what a "verdict" is; taps CONTINUE before reading)

**Walkthrough in code order.**

1. **Cold start, before any value is shown** — `MainActivity.kt:70` calls `requestAlertPermissionIfNeeded()` in `onCreate`, so Android's "Allow Chaukas to send you notifications?" dialog fires **before the splash** (`MainActivity.kt:79-88`). The app's own onboarding law is "value before access" (S02 headline, `SetupScreens.kt:318-326`), and the first thing this user meets is a system permission. First-timers habitually tap DENY on cold-start dialogs; now the alert path is dark and they don't know it. 💥
2. **S01 Splash** — boot terminal lines are real and the amber-armed issue is v2.4 territory (not re-reported). `BEGIN SETUP →` single primary (`SetupScreens.kt:285`). ✅
3. **S02 Onboarding** — pillars are Hinglish and concrete ("Ek tap: block, 1930 report, family alert", `SetupScreens.kt:294-299`). ✅ The word "verdict" is used without a definition, but S02's sub ("Verdict yahin banega, aapke phone pe", `SetupScreens.kt:325`) plus the first real verdict screen's serif headline make it learnable. Acceptable.
4. **S03 Language** — 14 real locales, Hindi preselected (`SetupScreens.kt:364-379, 430`). ⚠️ One honesty gap: the sub promises *"Verdict lines isi bhasha mein aayenge"* (`SetupScreens.kt:437`) — but verdict copy is Hinglish regardless of the tag, and the alert overlay is Hindi+English only (`VernacularAlertOverlay.kt:20-78`). A Bengali selector picks বাংলা and still reads Hindi. The member was promised something that doesn't exist. 💥 (fix §4 #11)
5. **S04 Permissions** — the decision screen of the whole product. What the first-timer actually reads: step titles in mono English caps (`"SCAM ALERTS" / "NOTIFICATION ACCESS" / "BATTERY EXEMPTION" / "MODEL DOWNLOAD"`, `SetupScreens.kt:518-568`) and bodies that assume knowledge — *"Android listener API. READ_SMS permission — kabhi nahi manga."* (`SetupScreens.kt:531`), *"POST_NOTIFICATIONS — bina iske shield jeet bhi chup rahega"* (`:519`). **Not one plain-Hindi, serif-italic explainer exists on this screen.** The voice law reserves serif italic for exactly this human voice — and it is used only on Splash/S18. ⚠️ (fix §4 #7)
   - Tapping **GRANT** (`SetupScreens.kt:536-539`) dumps the user into the bare Android notification-access list with no warning of what they will see, that "Chaukas" must be found in a list, or that a scary Android warning ("read all your notifications") is next. Nobody has ever seen that screen; they bounce. 💥 (fix §4 #7)
   - The deny rebuttal exists (`LISTENER_REBUTTAL`, `SetupScreens.kt:482-483`, shown `:626-634`) — good instinct — but it is mono caps English-Hinglish *shouting* ("…SIRF ~40% SCAMS PAKDE JAYENGE…") in the machine voice, not the warm human one. ⚠️
   - The bottom CTA correctly demotes to GHOST when not ready (`SetupScreens.kt:637-643`). ✅ (v2.4 got this one right.)
6. **S05 Brain** — the skip path is the trap. `CONTINUE · RULES-ONLY MODE →` renders in the **default PRIMARY tone in both states** (`SetupScreens.kt:760-765`), and above it `ARM THE CORE · WI-FI` (`:756`) — tapping it shows only an English terminal note: *"PAD payload not attached to this build — sideload model file or install via Play"* (`SetupScreens.kt:651-652, 688-692`). A first-timer taps the big button, gets English jargon, and the download that was promised ("Chaukas ka brain aa raha hai", `:707-709`) never happens. ⚠️ (fix §4 #10)
7. **Skipped the listener → Home S06. This is the worst finding of the review.** The Home stream adds an `ALERTS OFF` row when POST_NOTIFICATIONS is denied (`ShieldScreens.kt:572-574`) but **no row when the notification-listener itself is off** — the single permission the product lives on. Worse: because the heartbeat worker only stamps vitals when the listener is granted (`ShieldScreens.kt:562-568`), `hbAgeH` stays `-1` and Home renders **"HEARTBEAT · NO DATA YET …" as a green SAFE row** (`ShieldScreens.kt:576-578`). The disarmed member sees a calm green shield. The risk index says "ARMED — NO SCANS YET" (`:693`). Nothing on this screen says "aapka shield band hai." 💥 (fix §4 #1, MUST)
8. **ALERTS OFF row → FIX path** (the question asked): the row body is *"POST_NOTIFICATIONS denied — alert path dark. GRANT in settings"* (`:573`) — machine-speak that never says "tap this row". The row routes to MORE (`:573`), where among ~15 English mono rows the user must find `SHIELD STATUS` (`LifeScreens.kt:809-834`); its sub is the machine string `"ALERTS OFF · LISTENER ON · …"` and the pill is named **FIX** — fixing *what*? Tapping FIX opens `ACTION_APP_NOTIFICATION_SETTINGS` (`:821-828`) — Android's per-app notification page, which this user has never seen, with no instruction. The `when`-chain fixes **one permission per tap** (`:820-831`), so a user with all three off makes three round-trips with no signpost that "ek baar mein ek chaabi khulti hai." Understandable to us; opaque to the member. 💥 (fix §4 #6)
9. **First verdict** — demo rows sit in the stream under an 8sp muted mono label (`ShieldScreens.kt:726-729`); the demo verdict then fires **real actions**: `BLOCK & REPORT TO 1930` actually opens the dialer (`ShieldScreens.kt:1028`), and the family pill drafts a real SMS (`:1034-1040`). A curious first-timer "blocks & reports" a message that was never on their phone. ⚠️ (fix §4 #15)
10. **Real verdict (first real scam)** — serif Hinglish headline is right (voice law holds). ⚠️ but the evidence card's body is *"Content is never stored — judgment only (privacy by architecture)"* (`ShieldScreens.kt:1092`) — English legalese in the slot where the demo showed the scam text. To the member this is noise where an explanation should be. (fix §4 #4)
11. **Row titles are machine tokens** — real ledger rows use `e.category` as the sender/title: `"DIGITAL_ARREST_COERCION"`, `"IMPERSONATION_URGENCY"` (`ShieldScreens.kt:532-541`, LIVE chip `:646`, Feed `:813-816`). A Hinglish mapper already exists (`ledgerLabel`, `LifeScreens.kt:234-249`) — it is just not wired into these rows. The member sees snake-case English where a human label was already written. 💥 (fix §4 #4)

**Irreversibility audit (undo where it matters):**
- ✅ Family contact editor: SAVE validates digits, CANCEL restores (`LifeScreens.kt:515-537`) — reversible.
- ⚠️ **NOT A SCAM** (`InboxScreen.kt:115-122`) silences a sender for 30 days (`RecentActivityStore.kt:60-67`) with **no confirmation and no undo** — one stray tap on a row mutes that sender's scam alerts for a month. (fix §4 #9)
- 💥 **Block from the alert notification is invisible + its undo is buried.** `ACTION_BLOCK_SENDER` (`AlertActionReceiver.kt:40-49`) writes the block with no toast, no confirmation — the notification just vanishes. The 24h undo lives only in `RECENTLY BLOCKED` lists (`InboxScreen.kt:70-85`, `LifeScreens.kt:1074-1090`); the Inbox itself is reachable only via Feed → `INBOX →` (`ShieldScreens.kt:795-800`) — 4+ hops from Home, and nothing anywhere tells the user undo exists. (fix §4 #8)
- ⚠️ Trusted list ADD (`LifeScreens.kt:1093-1111`) whitelists a sender with no warning; recoverable per-row via the switch, so tolerated.

---

## 2 · PERSONA 2 — PANIC USER (just got the scam call/SMS, hands shaking, 20 seconds to act)

**Walkthrough: what can this person actually do in 20 seconds?**

1. **Best case — the heads-up alert is on screen.** It is `PRIORITY_MAX` (`VernacularAlertOverlay.kt:144`) with three actions (`:147-149`). Issues, in order of harm:
   - **Action order is wrong for panic.** The first action is the block; **1930 — the one number the whole product orbits — is second** (`:147-148`). Shaking hands take the first button.
   - **The block action's label lies.** All six copies ship `action = "ब्लॉक करें और परिवार को सूचित करें / Block & Alert Family"` (`VernacularAlertOverlay.kt:27` etc.) but `ACTION_BLOCK_SENDER` **only blocks** (`AlertActionReceiver.kt:40-49`); no family draft is opened. The label also can't fit an action chip — Android truncates at ~25-30 chars, so the member reads half a promise. 💥 (fix §4 #12)
   - **No PANIC SHIELD action** — nothing on the notification opens the panic screen (see #4 below). ⚠️
   - Action labels are English except the block one; "👨‍👩‍👧 Family ko batayein" is the right register — but `notif_title_prefix` is English "Scam alert" (`strings.xml:109`). Minor.
2. **Notification cleared / missed → Home (threat state).** The status chip flips to red `THREAT ACTIVE` (`ShieldScreens.kt:609-619`) but the chip is **not clickable** — only the small `LIVE · <category>` line is (`:639-647`). Taps to a dialer: **LIVE row (1) → verdict (2) → BLOCK & REPORT TO 1930 (3)**. Three taps is acceptable; but **no screen surfaces 1930 directly from Home** in threat mode, and the fastest visible number is the serif risk figure. ⚠️ (folded into §4 #3)
3. **Verdict screen (UPI-collect, hands shaking).** `BLOCK & REPORT TO 1930` is the DANGER pill — correct hierarchy. After tapping, the honest receipt is one line: `DIALLED 1930 · REPORT IT, STAY ON LINE` (`ShieldScreens.kt:1106-1108`). **There is no "first 10 minutes" card anywhere** — nothing tells this person to (a) block the card / call the bank if money moved, (b) note the 1930 reference number, (c) file at cybercrime.gov.in within 24h, (d) warn the family. The panic screen has "3 kaam"; the verdict screen — where most scam victims actually are — has none. 💥 (fix §4 #13)
4. **Panic screen reachability — the structural gap.** The `panic` route is emitted from exactly two places: `verdict/arrest` demo and a real verdict with category `DIGITAL_ARREST_COERCION` (`ShieldScreens.kt:1041-1045, 1121-1125`). A UPI-collect victim, a KBC-lottery victim, a TRAI-SIM-block victim — **every non-arrest scam — has no path into the best screen in the app.** And the deep-link whitelist doesn't even accept the route: `MainActivity.kt:74` takes only `setOf("home", "feed", "family", "more", "weekly")`, so a `goto=panic` intent would be dropped. Meanwhile the settings screen promises the interaction doesn't exist: the ALARM template says *"Alert ko hold karo — Panic Shield ready"* (`LifeScreens.kt:349`) — there is no hold-to-panic on any notification. 💥 (fix §4 #3, MUST)
5. **Inside the panic screen — mostly ✅, note the details.**
   - ✅ Hold-to-dismiss with the anti-tapdoor copy (`SCAMMERS SAY: "TAP THE WHITE BUTTON."`, `ShieldScreens.kt:1324-1364`) — genuinely elder-safe against scammer coaching.
   - ✅ Steps are Hinglish and concrete; the family SMS body is warm native Hinglish ("Paisa mat bhejo, mere saath baat karo", `:1307-1309`).
   - ⚠️ `1930 DIAL` is step **03** — last, smallest (SM pill, `:1311-1319`). Defensible order (cut the call, defuse isolation, then report), but 1930 deserves equal weight; if the user's "END THE CALL" fallback fires (`SWITCH TO BANK APP…`, `:1297-1299`), there is no step for *the bank*. (covered by §4 #13)
   - ⚠️ `ALERT MAA + PAPA` hardcodes the recipients in the title (`:1304`) while the actual draft goes to the single `family_contact` — which, for the Maa persona in §3, is *Pooja*, or for a user who *is* Maa, is herself. Cosmetic now; note for v2.6 when multiple contacts land.
   - ✅ Quiet hours default OFF (`ShieldStore.kt:33, 52`) — night scams ring through. Correct default; recorded so nobody "safes" it.
6. **Undo window discoverability (panic context)** — same finding as §1.11: after a shaky-handed block from the alert, there is no signal whatsoever that the 24h undo exists (`AlertActionReceiver.kt:40-49`). (fix §4 #8)

**Tap count table (from Home, notification already cleared):**

| Scenario | Taps to a dialer | Path |
|---|---|---|
| Digital arrest | 3 | LIVE row → verdict → BLOCK & REPORT (dialer) |
| Digital arrest, wanting panic | 2 | LIVE row → verdict → OPEN PANIC SHIELD (`:1121-1125`) |
| **UPI collect** | 3 | LIVE row → verdict → BLOCK & REPORT |
| **UPI collect, panic wanted** | **— unreachable** | no route exists |
| Any scam, alert visible | 1 | notification action `📞 1930` (`VernacularAlertOverlay.kt:148`) |

---

## 3 · PERSONA 3 — ELDER SHARE (Maa receives the weekly SMS report; Pooja set it up)

**Walkthrough: Maa never opens the app. Her product is the SMS.**

1. **The weekly report she receives is English.** Two senders exist, both English-only:
   - Trusted screen share: *"Chaukas shield report (this week): 42 alerts scanned, 3 scams blocked, ₹9,999 of demanded money flagged. No message contents are ever shared. — sent from the Chaukas app"* (`LifeScreens.kt:1059-1061`).
   - Weekly screen share: *"CHAUKAS · Hafte ka hisaab — Week 49 / SMS scanned: … / scams blocked: … / Categories: DIGITAL ARREST 40% …"* (`LifeScreens.kt:742-752`).
   Maa (low English literacy, Hinglish comfortable) gets **"alerts scanned", "flagged", "message contents"** — zero parse. The first line even uses the English idiom her grandson doesn't use at home. And the report's one missing ingredient is the one an elder needs: **what to do if it happens to her**. 💥 (fix §4 #2, MUST — this includes the family alert SMS below)
2. **The panic-time family SMS is also English.** The notification's `Family ko batayein` action drafts: *"⚠️ Chaukas Alert: I may be receiving scam messages (possible digital-arrest/fraud attempt). Please call me and stay alert. — drafted by Chaukas"* (`VernacularAlertOverlay.kt:162-164`). On the single highest-stakes message in the product, Maa can read three words. (Ironically the *panic screen's* SMS is perfect Hinglish — `ShieldScreens.kt:1307-1309` — the two paths were written by different voices.) 💥 same fix.
3. **What Maa sees if she does open the app (Pooja's old phone handed down / her own install):**
   - Real ledger rows are machine tokens (`"DIGITAL_ARREST_COERCION"`, §1.11) — unreadable to her; the Hinglish mapper exists but isn't wired (`LifeScreens.kt:234-249` vs `ShieldScreens.kt:532-541`). 💥 same fix as §4 #4.
   - ✅ Family screen's own alert ledger is fine: it *does* use `ledgerLabel` ("digital arrest call → BLOCKED", `LifeScreens.kt:555-566`) — proof the mapper works; Home/Feed just never got it.
   - ⚠️ Family screen asks Maa to know "ROADMAP", "invite code", "ADD DEVICE" (`LifeScreens.kt:569-598`) — Pooja-facing features on a shared surface; harmless but noise. No fix required in v2.5 beyond #2's contact-card copy.
4. **Family contact flow — reversibility (the question asked):**
   - ✅ Editor validates digits-only and normalises to `+91…`, refusing the `"Mummy · +91…"` trap (`LifeScreens.kt:516-531`), with a Hinglish error line (`:511-514`); CANCEL restores. Reversible by re-editing.
   - 💥 **But nothing verifies the number works.** A single wrong digit silently routes **every future panic-time family draft and every family alert** to a stranger ("mere saath baat karo" to a wrong number, `:1307-1309`). One `TEST SMS` tap after SAVE closes the loop. (fix §4 #14)
   - ⚠️ There is no automated weekly send — the report goes only when Pooja remembers to tap (`LifeScreens.kt:735-760`). Roadmap note for v2.6 (scheduled Sunday draft), not a v2.5 code fix.
5. **Maa-facing copy tone check (voice law):** the app's Latin Hinglish ("Paisa mat bhejo, mere saath baat karo") is the correct register for SMS to Maa — short sentences, no English abstractions, verb-first imperatives. Devanagari is *not* required for these drafts (and breaks on some devices); the fix copies below stay Latin Hinglish to match the established voice, per DESIGN-SPEC §5.

---

## 4 · TOP-15 FIXES — ranked for v2.5.0

Ranked by (harm to the real member) × (breadth of the path affected). **💥🚨 = MUST land in v2.5.** Effort: S ≤ half a day, M ≈ 1-2 days. Every Kotlin snippet is paste-ready; Hindi copy is native Hinglish (the app's own voice), not translated.

---

### 1. 💥🚨 MUST — A disarmed shield shows a green all-clear (no LISTENER row on Home; heartbeat reads SAFE)
**Files:** `ui/screens/ShieldScreens.kt:569-588` (stream builder), heartbeat escalation carried over from VISUAL-REVIEW §5.2 (still open at `:579-581`)
**Saves:** First-timer (+ every persona — this is the product's one job)
**Effort:** S
The stream adds `ALERTS OFF` (POST_NOTIFICATIONS) but nothing for `listenerGranted == false` — the permission the shield IS. Meanwhile `HEARTBEAT · NO DATA YET` renders green SAFE (`:576-578`) precisely because the listener is off, so the skipped-grant path ends on a reassuring screen. Add the row, and rewrite the heartbeat copy in the human voice; while in the file, add the documented ≥24h → CRITICAL escalation (v2.4 §5.2 flagged it, code at `:579` still stops at SUSPECT).

```kotlin
// ShieldScreens.kt — inside buildList, before the ALERTS OFF row:
val listenerOn = remember(tick) { com.frugalshield.context.ShieldStore.listenerGranted(ctx) }
if (!listenerOn) add(
    RowMsg(
        "SHIELD BAND HAI",            // mono = machine truth
        "Notification access off — scam pakadna ruk gaya hai. Row par tap kariye, FIX le jayega.",
        RiskLevel.CRITICAL, "SYS", "more",
    )
)
```
```kotlin
// heartbeat copy (replace :576-585 when/else) + escalation:
when {
    hbAgeH < 0L -> add(RowMsg("HEARTBEAT · NO DATA YET",
        "pehla SMS scan hote hi yahan status dikhega", RiskLevel.SAFE, "SYS", "more"))
    hbAgeH >= 24L -> add(RowMsg("SHIELD KA PATA NAHI · ${hbAgeH}H",
        "phone ne shield ko ghanton se nahi dekha — zaroor check karein", RiskLevel.CRITICAL, "SYS", "more"))
    hbAgeH >= 7L -> add(RowMsg("SHIELD KA PATA NAHI · ${hbAgeH}H",
        "vitals check lost — OEM kill? FIX ke liye row par tap karein", RiskLevel.SUSPECT, "SYS", "more"))
    else -> add(RowMsg("HEARTBEAT · VERIFIED ${hbAgeH}H AGO",
        "sab kuch theek — 6h worker chala raha hai", RiskLevel.SAFE, "SYS", "more"))
}
```

### 2. 💥🚨 MUST — Every outbound SMS to Maa is English (weekly report ×2, family alert draft, verdict family draft)
**Files:** `ui/VernacularAlertOverlay.kt:162-164` (FAMILY_ALERT_TEXT) · `ui/screens/LifeScreens.kt:1059-1061` (Trusted share) · `LifeScreens.kt:742-752` (Weekly EXPORT) · `ui/screens/ShieldScreens.kt:1038` + `:1118` (verdict family drafts)
**Saves:** Elder Share (her entire product surface) + Panic (the family loop closes only if Maa understands)
**Effort:** M (four strings, three files — all copy, zero logic)
Keep Latin Hinglish (matches the app's established voice; survives all SMS pipes). Every draft must end in an instruction, because a report without a "what to do" is wallpaper.

```kotlin
// VernacularAlertOverlay.kt:162 — FAMILY_ALERT_TEXT:
const val FAMILY_ALERT_TEXT =
    "⚠️ Chaukas: mere phone par shak wala call/message aa raha hai (digital arrest / fraud ho sakta hai). " +
    "Ghabraiye mat — mujhe call kariye, koi paisa mat bhejiye. — Chaukas app"

// LifeScreens.kt:1059 — Trusted share:
val msg = "Chaukas · is hafte ka hisaab: ${wkAgg.scanned} SMS scan kiye, " +
    "${wkAgg.blocked} scam roke gaye, ₹${wkAgg.rupees} tak ka dhokha ruka. " +
    "Aapke message kabhi kisi ko nahi dikhte — sirf hisaab. " +
    "Yaad rakhiye: paisa ya OTP maangna = scam. Shak ho to turant 1930. — Chaukas"

// LifeScreens.kt:742 — Weekly EXPORT text: same pattern, keep the categories but
// append the 1930 instruction line above.

// ShieldScreens.kt:1038 & :1118 — verdict family draft:
val body = "$head0 ${if (head1.isNotEmpty()) "$head1 " else ""}" +
    "— paisa ya OTP maanga to scam hai. Kuch mat bhejiye, 1930 par batayein. (Chaukas)"
```

### 3. 💥🚨 MUST — Panic Shield is unreachable for every non-arrest scam, and the route isn't even deep-linkable
**Files:** `ui/MainActivity.kt:74` (route whitelist) · `ui/VernacularAlertOverlay.kt:147-149` (actions) · `ui/screens/ShieldScreens.kt:609-619` (dead THREAT chip) · promise broken at `ui/screens/LifeScreens.kt:349`
**Saves:** Panic user (UPI/KBC/TRAI victims = most scam volume in India)
**Effort:** M (three small touches across files)

```kotlin
// MainActivity.kt:74 — accept the panic + inbox routes:
alertRoute = gotoRoute?.takeIf { it in setOf("home", "feed", "family", "more", "weekly", "panic", "inbox") }
```
```kotlin
// VernacularAlertOverlay.kt — add a PANIC action for high-risk alerts,
// and put 1930 FIRST (hands take the first button):
.addAction(0, "📞 1930 Cyber Helpline", callHelpline)
.apply { block?.let { addAction(0, "🚫 Sender block karein", it) } }   // see fix #12
.addAction(0, "👨‍👩‍👧 Family ko batayein", alertFamily)
.apply {
    if (result.scamCategory == "DIGITAL_ARREST_COERCION" || result.riskScore >= 75) {
        val openPanic = PendingIntent.getActivity(context, 4,
            Intent(context, com.frugalshield.ui.MainActivity::class.java)
                .putExtra("goto", "panic")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        addAction(0, "🆘 PANIC SHIELD", openPanic)
    }
}
```
```kotlin
// ShieldScreens.kt:610-619 — make the THREAT chip an action (§2.3: on a threat
// screen everything is an action): wrap the chip Row in
// .clickable { go("panic") }
```
With this, the LifeScreens template line "Alert ko hold karo — Panic Shield ready" becomes truthful-in-spirit (tap alert → PANIC action), or reword it to "Alert kholein — Panic Shield ready hai" (`LifeScreens.kt:349`).

### 4. 💥 Ledger and verdict rows speak snake_case English the member can't read
**Files:** `ui/screens/ShieldScreens.kt:533, 539, 646, 814` (raw `e.category` as title) · `ShieldScreens.kt:1092` (English privacy legalese in the verdict evidence slot) · mapper already exists, private, at `ui/screens/LifeScreens.kt:234-249`
**Saves:** First-timer + Elder Share
**Effort:** S
```kotlin
// LifeScreens.kt:234 — widen visibility:
internal fun ledgerLabel(token: String): String = when (token) { ... }   // was: private fun

// ShieldScreens.kt — HomeScreen liveRow (:533), realRows (:539), LIVE chip (:646),
// FeedScreen rows (:814): replace `e.category` with `ledgerLabel(e.category)`
RowMsg(ledgerLabel(e.category), "${e.source} · ${relTime(e.timestampMs, now)}", ...)
```
```kotlin
// ShieldScreens.kt:1092 — evidence slot, human line:
body = "Message store nahi hota — sirf faisla record hota hai. (Privacy by design)"
```

### 5. 💥 POST_NOTIFICATIONS is asked at cold start, before any value is shown — against the app's own onboarding law
**File:** `ui/MainActivity.kt:70` (`requestAlertPermissionIfNeeded()` in `onCreate`; method `:79-88`)
**Saves:** First-timer (the habit-deny reflex now costs the alert path)
**Effort:** S
Delete the call at `MainActivity.kt:70`. PermissionsScreen step 01 already owns this ask (`SetupScreens.kt:516-528`), with the reason beside it — value before access, exactly as S02 preaches. Keep the method (harmless) or move the request behind `attemptedListener`-style state. Note the `alertsGranted` read in PermissionsScreen (`SetupScreens.kt:511-515`) is `remember { }` without a tick — after the user grants via the system dialog and returns, it should re-read; wire it to the existing `rememberResumeTick()`.

### 6. 💥 The ALERTS OFF → FIX path is a scavenger hunt with three locked doors and one key name
**Files:** `ui/screens/ShieldScreens.kt:572-574` (row copy) · `ui/screens/LifeScreens.kt:809-834` (SHIELD STATUS row + FIX when-chain)
**Saves:** First-timer
**Effort:** S
```kotlin
// ShieldScreens.kt:573 — the row must say what to do, in the member's voice:
RowMsg("ALERTS OFF", "Chaukas ki aane wali chetavni band hain. Row par tap kariye — FIX sabse pehle yahi kholega.",
    RiskLevel.SUSPECT, "SYS", "more")
```
```kotlin
// LifeScreens.kt — inside the scroll column, right after the SHIELD STATUS
// SettingRow (after :834), one serif-italic explainer when anything is off:
if (!allGood) {
    Text(
        "FIX dabaiye — hum ek-ek karke Android ki setting kholeinge. " +
            "Har FIX ke baad yahan wapas aake dobara FIX dabaiye, jab tak sab ON na ho.",
        style = TextStyle(fontFamily = InstrumentSerif, fontStyle = FontStyle.Italic,
            fontSize = 13.sp, lineHeight = 17.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(4.dp))
}
```
(Import `InstrumentSerif` — already in the theme package. The FIX pill itself stays; the explainer is the human voice the screen lacks.)

### 7. 💥 The listener grant handoff gives zero warning about the scariest screen in Android
**Files:** `ui/screens/SetupScreens.kt:485-492` (PermStep model), `:529-541` (step 02)
**Saves:** First-timer (this is where onboarding funnels die)
**Effort:** S
Add a serif-italic `hint` to each step — the plain-Hindi one-liner the voice law demands — and render it under the body:

```kotlin
private data class PermStep(
    val n: String, val title: String, val body: String,
    val hint: String = "",                       // NEW — serif italic, human voice
    val done: Boolean, val cta: String, val action: () -> Unit,
)
// step 02 hint:
hint = "Agli screen Android ki hogi — list mein 'Chaukas' dhoondh ke Allow dabaiye. " +
       "Dar ki baat nahi: SMS padhne ki permission nahi milti, sirf notification.",
// step 01 hint: "Android poochhega 'notifications bhejne do?' — Allow dabaiye, 2 second ka kaam."
// step 03 hint: "Android poochhega 'battery optimization...' — Allow dabaiye taaki shield soye nahi."
```
```kotlin
// in the step render loop (after :622):
if (s.hint.isNotBlank()) {
    Text(s.hint, style = TextStyle(fontFamily = InstrumentSerif,
        fontStyle = FontStyle.Italic, fontSize = 13.sp, lineHeight = 17.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}
```
Same treatment softens the shouty rebuttal (`SetupScreens.kt:482-483`) later if desired; the hint alone unblocks the flow.

### 8. 💥 Blocking from the alert is silent — and the 24h undo is a secret
**Files:** `service/AlertActionReceiver.kt:40-49` (no feedback) · undo surfaces `ui/screens/InboxScreen.kt:70-85`, `ui/screens/LifeScreens.kt:1074-1090`
**Saves:** Panic user + First-timer
**Effort:** S
```kotlin
// AlertActionReceiver.kt — end of ACTION_BLOCK_SENDER branch:
android.widget.Toast.makeText(
    context,
    "Sender block ho gaya ✓ — galti ho to 24 ghante tak INBOX mein UNDO milega",
    android.widget.Toast.LENGTH_LONG,
).show()
```
Plus one honest discovery hook: the Home `SHIELD BAND HAI`/`ALERTS OFF` rows already route to MORE; for undo, rename the Trusted-screen section header `RECENTLY BLOCKED · 24H UNDO` (`LifeScreens.kt:1076`) to `GALTI HO GAYI? · 24H UNDO` so the member recognises the situation, not the jargon.

### 9. ⚠️ NOT A SCAM = 30 days of silenced alerts, one tap, no confirmation, no undo
**Files:** `ui/screens/InboxScreen.kt:115-122` · mechanics `context/RecentActivityStore.kt:60-67`
**Saves:** First-timer
**Effort:** S
```kotlin
// InboxScreen.kt — two-tap confirm:
var pendingCorrect by remember { mutableStateOf<String?>(null) }
// in the row trailing slot, replace the single Pill with:
when (pendingCorrect) {
    title -> Pill("PAKKA? IS SENDER KE ALERTS 30 DIN BAND HONGE",
        tone = PillTone.DANGER, size = PillSize.SM) {
        RecentActivityStore.addCorrection(ctx, title!!)
        com.frugalshield.filter.BlockSenderStore.unblock(ctx, null, title)
        KeyStoreHelper.bumpCounter(ctx, "stat_corrected")
        pendingCorrect = null; tick++
    }
    else -> Pill("NOT A SCAM", tone = PillTone.GHOST, size = PillSize.SM) { pendingCorrect = title }
}
```
(Keep the guard at `:100` — a correction without a stored sender must still never show.)

### 10. ⚠️ ARM THE CORE is a dead end written in English jargon
**Files:** `ui/screens/SetupScreens.kt:651-654` (PAD_NOTE / RULES_ONLY_NOTE), `:687-692`, `:756`
**Saves:** First-timer
**Effort:** S
```kotlin
private const val RULES_ONLY_NOTE = "> RULES-ONLY MODE — shield phir bhi jaagi rahegi"
private val PAD_NOTE =
    "Ye test build mein model download abhi laga nahi hai. Ghabraiye mat — " +
    "bina brain ke bhi Chaukas 60+ rules se scam rokti hai."
```
And when `padNoteShown`, render the serif-italic line above the terminal (`SetupScreens.kt:688-692` region):
```kotlin
Text("Model download abhi is build mein nahi hai — aap CONTINUE kar sakte hain, shield rules se kaam karti rahegi.",
     style = TextStyle(fontFamily = InstrumentSerif, fontStyle = FontStyle.Italic,
         fontSize = 14.sp, lineHeight = 18.sp),
     color = MaterialTheme.colorScheme.onSurfaceVariant)
```

### 11. ⚠️ S03 promises verdicts "isi bhasha mein" — the app ships Hinglish to all 14 language choosers
**File:** `ui/screens/SetupScreens.kt:437` · reality `VernacularAlertOverlay.kt:20-78`, `ShieldScreens.kt:328-344`
**Saves:** First-timer (a broken promise on a trust product is expensive)
**Effort:** S (copy) · real i18n is roadmap
```kotlin
sub = "Verdict ab Hinglish mein aata hai — aapki bhasha jald aa rahi hai. Model code-mixed SMS natively samajhta hai.",
```
(Two honest lines now beat one untrue line; the roadmap already tracks per-language verdict copy.)

### 12. 💥 Alert action chips: wrong order, lying label, truncated promise
**Files:** `ui/VernacularAlertOverlay.kt:20-78` (each copy's `action` field), `:147-149` (action order)
**Saves:** Panic user
**Effort:** S
The block action's label says "और परिवार को सूचित करें / Block & Alert Family" but the receiver only blocks (`AlertActionReceiver.kt:40-49`) — and Android will truncate it to a half-promise anyway.
```kotlin
// in every AlertCopy: action = "Sender block karein"
// fallback copies (RULE_FALLBACK / fallback): action = "ठीक है / OK"  (unchanged)
// order at :147-149 → 1930 first, then block, then family (snippet in fix #3)
```

### 13. 💥 No "first 10 minutes" receipt after the verdict — the most-visited screen by real victims has no checklist
**Files:** `ui/screens/ShieldScreens.kt:1103-1131` (VerdictEntryScreen actions), same shape at `:1023-1045`
**Saves:** Panic user
**Effort:** S
After `reported` flips true, the screen currently shows one mono line and goes quiet. Add a 3-line receipt card (mono titles + Inter Hinglish, evidence-card style, zero new colours — red only):

```kotlin
if (reported) {
    HairRow(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MonoText("PEHLE 10 MINUTE", size = 9, tracking = 0.16f, color = Signals.dan, weight = FontWeight.SemiBold)
            SubText("01 · Bank — paisa gaya ho to app se card block / bank helpline turant.", size = 10)
            SubText("02 · 1930 — jo reference number mile, use note kar lein.", size = 10)
            SubText("03 · Parivaar — ek call: “aisa call aaya hai, ghabraiye mat.”", size = 10)
            SubText("24 ghante ke andar cybercrime.gov.in par likhna sabse tez saboot hai.", size = 10)
        }
    }
}
```

### 14. ⚠️ Wrong family number = every future panic draft goes to a stranger — no test send exists
**Files:** `ui/screens/LifeScreens.kt:516-537` (SAVE/CANCEL), helper `ShieldScreens.kt:370-380`
**Saves:** Elder Share + Panic
**Effort:** S
Validation already blocks nonsense (`:516-531`); what's missing is proof the number is *right*:
```kotlin
// after a successful SAVE (:524-527), set: var askTest by remember { mutableStateOf(false) }
askTest = true
// and render, when !editing && askTest:
HairRow(Modifier.fillMaxWidth()) {
    Column(Modifier.weight(1f)) {
        SubText("$contact save ho gaya. Ek TEST SMS bhej ke pakka kar lein?", size = 10)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("TEST SMS", tone = PillTone.PRIMARY, size = PillSize.SM) {
                sendFamilySms(ctx, "Chaukas TEST SMS — iske baad scam ke alerts isi number par aayenge.")
                askTest = false
            }
            Pill("THEEK HAI", tone = PillTone.GHOST, size = PillSize.SM) { askTest = false }
        }
    }
}
```

### 15. ⚠️ Demo verdicts fire real actions — the dialer and a family SMS draft, from messages that never existed
**Files:** `ui/screens/ShieldScreens.kt:1026-1028` (demo dial), `:1034-1040` (demo family draft)
**Saves:** First-timer + Elder Share (and the 1930 helpline)
**Effort:** S
Demo must teach the *shape* of the action without firing it:
```kotlin
// VerdictDemoScreen — replace the DANGER pill body (:1028) and family body (:1039):
) { reported = true }                    // demo: no dialer
...
) { familySent = true }                  // demo: no draft
// and relabel so no state lies:
Pill(if (reported) "DEMO · ASLI SCAM MEIN YAHAN 1930 DIAL HOTA" else "DEMO · BLOCK & REPORT TO 1930", ...)
Pill(when {
    familySent -> "DEMO · SMS DRAFT YAHAN KHULTA"
    !ShieldStore.notifFamily -> "FAMILY ALERTS OFF"
    else -> "DEMO · ASK FAMILY FIRST"
}, ...)
```

---

## 5 · Already right — do not regress (recorded for the next reviewer)

- Panic hold-to-dismiss + anti-tapdoor copy (`ShieldScreens.kt:1324-1364`) — elder-safe against scammer coaching.
- Quiet hours default OFF so night scams ring (`ShieldStore.kt:33, 52`).
- PermissionsScreen bottom CTA demotes to GHOST until grants are real (`SetupScreens.kt:637-643`).
- Family contact digit-validation + CANCEL restore (`LifeScreens.kt:515-537`).
- Panic-screen family SMS copy — the warmest, most native Hinglish in the app (`ShieldScreens.kt:1307-1309`); it is the template for fix #2.
- Family screen's own ledger already speaks Hinglish via `ledgerLabel` (`LifeScreens.kt:555-566`) — fix #4 just wires the same mapper into Home/Feed.
- Alert action "👨‍👩‍👧 Family ko batayein" is fail-safe (drafts, never silently sends; opens FAMILY when no contact, `AlertActionReceiver.kt:14-38`).

**Carried over from VISUAL-REVIEW-v2.4, still open, UX-relevant:** heartbeat ≥24h never escalates to CRITICAL (§5.2 of that review; absorbed into fix #1 here) and the Inbox "…AGO ago" time bug (§4 #7 there; the undo row is easier to trust once fixed).

**Closing:** v2.4 fixed what the app *looks like*. v2.5 is about what the app *says* — to the first-timer who skipped a grant, to the shaking hands on a live scam, and to Maa, whose entire experience of Chaukas is four English sentences. The three MUST items are copy-and-row work, not architecture: the shield stops lying about being off, Maa gets Hindi, and panic stops being a members-only screen for one scam category.
