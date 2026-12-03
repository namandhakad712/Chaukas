# CHAUKAS · UX REVIEW — THE v2.2 PASS

**`DOCS/UX-REVIEW-V2.2.MD · v1.0 · 2026-12-03`**
**`BASELINE: v2.1.0 · HEAD 5a37655 · REVIEWED AS A DESIGN LEAD WOULD: ₹12K PHONE CLASS · 4 GB LPDDR4X · 720p · ONE HAND · NOON SUNLIGHT`**

One-line thesis: the verdict engine is finished enough; the interface around it still tells three small lies, buries the one real downloader in a debug bench, and leaves the user's single most important tap — on the scam alert itself — wired to nothing.

How to read this: every claim traces to a file and line I read at HEAD `5a37655`. Where a fix is already betted on the ROADMAP (H1.x/H2.x/H3.x), I reference it and stop — I do not re-bet it. Where I say "do X", X is what ships in v2.2, not an option to consider.

The laws I judge by are the kit's own ([DESIGN_SPEC.md](../design/CHAUKAS-DESIGN-KIT/01-SPEC/DESIGN_SPEC.md)): 0 blur/0 shadow; one verdict colour per screen; mono = machine truth, serif = human truth; honesty law (every number a real value, PAUSED shown not hidden); motion is state. The verdicts below are almost all honesty-law breaks, because that is the law this codebase wrote for itself.

---

## 1 · `MOMENT 01` — THE FIRST 60 SECONDS

**What happens today.** Cold start fires the Android 13+ POST_NOTIFICATIONS dialog *before* a single screen of value has been shown — `MainActivity.onCreate` calls `requestAlertPermissionIfNeeded()` at [MainActivity.kt:67](../android_app/app/src/main/kotlin/com/frugalshield/ui/MainActivity.kt) (implementation :76-85), before `setContent`. The splash boot terminal then prints three "real system values" ([SetupScreens.kt:271-283](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/SetupScreens.kt)): `MODEL v2 INT4 … READY/RULES-ONLY`, `RULES 60+ … LOADED`, `LISTENER … ARMED/DISARMED`. S04 walks listener → battery → model; each step states its reason and denial gets a rebuttal, not a dead end — the best-structured permission screen I have audited this year.

**Where it stumbles.**

- The most product-critical permission in the app — the one that makes the scam alert visible at all — is asked blind at t=0, is **absent from S04** (its three steps are listener/battery/model, [SetupScreens.kt:509-550](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/SetupScreens.kt)), and is absent from S16's grant rows ([LifeScreens.kt:786-793](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)). A "don't allow" at second zero silently disarms every S13 alert forever, and no screen ever says so.
- The boot terminal claims `RULES 60+ LOADED` ([SetupScreens.kt:273](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/SetupScreens.kt), repeated :658 and in the S02 pillars :297). The shipped engine is ~16 precompiled regex families ([Stage1RuleEngine.kt:36-77](../android_app/app/src/main/kotlin/com/frugalshield/filter/Stage1RuleEngine.kt)), and ROADMAP TODAY #2 already flags "60+" as showcase copy. The app's own honesty law, broken by the app's own boot screen.
- S05's `ARM THE CORE · WI-FI` button does not download anything — it reveals a note string (`padNoteShown = true`, [SetupScreens.kt:737](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/SetupScreens.kt)). Meanwhile a real, resumable, SHA-gated system-DownloadManager transfer **exists and works** — but lives only in the debug bench ([DebugScreen.kt:137-148](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/DebugScreen.kt) → [ModelTransfer.kt:95-101](../android_app/app/src/main/kotlin/com/frugalshield/sys/ModelTransfer.kt)). H2.1 built the machinery; the setup flow never got told.
- Copy drift on the same object: S04 step 03 says "380 MB" ([SetupScreens.kt:547](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/SetupScreens.kt)); S05 says 397 MB (:655, :722).
- The deny-rebuttal asserts "bina listener sirf ~40% scams pakde jayenge" ([SetupScreens.kt:482-483](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/SetupScreens.kt)). No artifact in `artifacts/` backs 40%. A receipt without a receipt file is a slogan.

**The fix I'd ship in v2.2.** Move the POST_NOTIFICATIONS ask out of `onCreate` and into S04 as step 01, with its own reason line ("Bina iske — scam alert dikhega hi nahi"), its own live GRANTED ✓ row on S16, and a denial rebuttal exactly like the listener's. Print the real rule count — `RULES 16 FAMILIES · LOADED` — everywhere the kit says 60+. Wire S05's button to `ModelTransfer.start(ctx, allowMetered = false)` and render `ModelTransfer.progress` (the composable state already exists, [ModelTransfer.kt:66-70](../android_app/app/src/main/kotlin/com/frugalshield/sys/ModelTransfer.kt)); the UNPUBLISHED state stays honest exactly as built. Fix 380→397. H1.1 owns the flow re-order; this review owns the four small lies inside it.

---

## 2 · `MOMENT 02` — THE FIRST SCAM NOTIFICATION ARRIVES

**What happens today.** The Guard produces a heads-up notification from 7 pre-baked bilingual copy cards ([VernacularAlertOverlay.kt:20-72](../android_app/app/src/main/kotlin/com/frugalshield/ui/VernacularAlertOverlay.kt)) — zero generation latency, IMPORTANCE_HIGH, three action buttons: block, 1930, family. Quiet hours are honoured.

**Where it stumbles.**

- **The notification body has no tap target.** There is no `setContentIntent` anywhere in the codebase (verified by grep). Tapping the scariest notification the phone has ever shown does nothing; `setAutoCancel(true)` never fires because auto-cancel requires a content tap. The user must swipe it away or pick one of three irreversible-feeling actions. The single highest-intent tap in the product is wired to the void.
- The subtitle prints a raw `Risk score: 96/100` on the shade ([VernacularAlertOverlay.kt:131](../android_app/app/src/main/kotlin/com/frugalshield/ui/VernacularAlertOverlay.kt)) — exactly the "raw floats on alert surfaces" H1.3 criterion A bans. Reference H1.3; do not ship v2.2 without it.
- The icon is `android.R.drawable.ic_dialog_alert` (:128) — the same triangle as a thousand OEM warnings. Nothing marks it as "Chaukas spoke".
- Quiet hours are a boolean kill-switch: when `notifQuiet` is on and it is 23:00, a live digital-arrest escalation produces **zero** heads-up — the verdict is only appended to the ledger ([ScamNotificationGuard.kt:101](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt), :121; [ShieldStore.kt:113-114](../android_app/app/src/main/kotlin/com/frugalshield/context/ShieldStore.kt)). Suppression is the wrong verb for a scam shield. Silence, not silence-off.
- The block action stores the **entire package** plus the title-derived address ([AlertActionReceiver.kt:37-42](../android_app/app/src/main/kotlin/com/frugalshield/service/AlertActionReceiver.kt) → [BlockSenderStore.kt:25-30](../android_app/app/src/main/kotlin/com/frugalshield/filter/BlockSenderStore.kt)); the engine checks the package first ([Stage1RuleEngine.kt:122-128](../android_app/app/src/main/kotlin/com/frugalshield/filter/Stage1RuleEngine.kt)). One tap on "🚫 Block" under a WhatsApp scam therefore makes *every* WhatsApp notification from *anyone* an instant `Malicious` verdict, forever, and `BlockSenderStore.unblock` has **zero call sites** (verified by grep) — no screen can undo it. That is a false-positive landmine with no repair path.

**The fix I'd ship in v2.2.** `setContentIntent` deep-links to the verdict entry (`entry/{payload}` route already exists, [MainActivity.kt:151-159](../android_app/app/src/main/kotlin/com/frugalshield/ui/MainActivity.kt)) — one tap lands on the verdict, auto-cancel works. Block from a social-package alert blocks **only** the address (title); block the package only for SMS/DLT senders, and print what was blocked in the confirmation line. Unblock ships with the inbox (Feature F4). Quiet hours degrade to a silent channel — see F9.

---

## 3 · `MOMENT 03` — THE VERDICT SCREEN UNDER STRESS

**What happens today.** Real verdicts render through `VerdictEntryScreen`: category-derived serif headline, a rule-trace terminal (SOURCE/CATEGORY/MODEL), two stat tiles, and up to three actions ([ShieldScreens.kt:998-1073](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)). The layout is kit-exact and the two-serif-line headline discipline ("Police video call ka scene hai — jhooth.") survives the port beautifully.

**Where it stumbles.**

- **The user cannot check what was judged.** The body is a fixed apology — "Content is never stored — judgment only (privacy by architecture)" ([ShieldScreens.kt:1034](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)) — because the ledger stores only ts/category/source/isScam ([RecentActivityStore.kt:12-14](../android_app/app/src/main/kotlin/com/frugalshield/context/RecentActivityStore.kt)). An elder told "ye scam hai" two hours later cannot verify *which* message it was. Privacy law and verdict verifiability are currently the same variable, and the design never separated them.
- **The screen fabricates a receipt.** After merely opening the dialer, the button reports `REPORTED ✓ · REF 1930-881242` ([ShieldScreens.kt:1046-1048](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)) — the kit's showcase reference number, on the real screen. Nothing was reported; no such REF exists. On the highest-stakes screen in the product this is not a copy bug, it is a trust breach of the honesty law. (H1.4-E fixes the neighbouring "FrugalShield" brand constant in the family SMS body — [VernacularAlertOverlay.kt:150-152](../android_app/app/src/main/kotlin/com/frugalshield/ui/VernacularAlertOverlay.kt) still carries it; the fake REF needs the same treatment.)
- Machine truth sits in the human slot. The home-stream row renders the category token as the *sender* line and the engine name as the *body* line — `DIGITAL_ARREST_COERCION` / `on-device int4 · 5M AGO` ([ShieldScreens.kt:531-543](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)). Law §1.3 is exactly inverted: mono tokens where the serif human line belongs. The Hinglish headline already exists in `categoryHeadline` (:328-344) — it just never reaches the row.
- Neural verdicts show no confidence and no evidence line beyond the category token (:1012-1023) — H1.3 owns the three-tier disclosure; this review only records that the entry screen is currently the *least* informative surface in the app.

**The fix I'd ship in v2.2.** Store the notification *title* (the sender label already visible in the user's shade — metadata, not body) and an optional ≤96-char excerpt behind an explicit per-conversation opt-in, and render it on the entry screen with a `STORED LOCALLY · FORGET` affordance; default stays title-only. Replace the fake REF with a three-state receipt: `DIAL 1930` → `CALL PLACED ✓ (no ack yet)` → `ACK NO. ______` as a user-entered field (see F10). Map every ledger row through `categoryHeadline` before it reaches a RowMsg.

---

## 4 · `MOMENT 04` — PANIC DURING A LIVE CALL

**What happens today.** The alarm-ramp S12 is the best screen in the app: full-bleed dither, three numbered cards, hold-to-dismiss with a real fill, the "scammers say tap the white button" copy ([ShieldScreens.kt:1145-1303](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)). Spec §2.3's "information shrinks, actions grow" is genuinely achieved here.

**Where it stumbles.**

- Step 01 `END THE CALL` can never succeed: `tryEndCall` requires `MODIFY_PHONE_STATE`, which the manifest never requests ([ShieldScreens.kt:383-390](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)). Every tap returns false and lands on `SWITCH TO BANK APP — CALL SE HAT JAO ✓` — honest words, but marked `done`, `PillTone.SUCCESS`, green check (:1229-1234). A step that did nothing presents as done.
- **Panic is unreachable at panic time.** Mid-call, the user is in the dialer; the only Chaukas surface alive is the notification shade — and the scam alert's three actions (:135-137) contain no PANIC. The user must remember to re-open the app while being told by the scammer not to open any app. (H3.3 owns CallScreeningService; the shade-level PANIC action is not covered by it.)
- "ALERT MAA + PAPA" is hardcoded (:1239) while the family contact may be a brother, a spouse, or a neighbour — the label lies about who gets the draft.

**The fix I'd ship in v2.2.** Re-label step 01 `CALL KATDO / HATO` and never set `done` for the fallback path — the fallback is advice, not an achievement; show it as an amber sub-line instead of a green success pill. Add a fourth notification action `🆘 PANIC SHIELD` to CRITICAL-category alerts (notification actions are foreground-permitted; H1.4's ladder note already flags the background-start constraint). Read the contact's display name from prefs into the button, falling back to `FAMILY KO BATAO` when it is unset.

---

## 5 · `MOMENT 05` — FAMILY SETUP WITH A PARENT'S PHONE

**What happens today.** The FAMILY tab is the emotional heart of the product ("Unka phone, aapki nazar.", [LifeScreens.kt:451-458](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)) with a real PAUSED/PROTECTED card, a real contact editor, a real 3-row alert ledger — and a pairing fiction.

**Where it stumbles.**

- **`ADD DEVICE` copies a code nothing consumes.** `CHKS-XXXX` is generated locally ([LifeScreens.kt:409-415](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)) and placed on the clipboard (:572-575); there is no server, no scanner, no entry screen, no consumer anywhere in the codebase. The parent's phone setup flow does not exist; the button promises it does. Honesty law, again — and worse, on the screen whose entire purpose is trust.
- The FAMILY PLAN row still asks ₹49/mo · 5 devices with a ROADMAP tag ([LifeScreens.kt:546-559](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)) — H3.5 has already decided this copy dies; v2.2 should execute that decision, not wait for v2.3.
- The contact field is free text with a placeholder that invites garbage — "e.g. Mummy · +91 98XXXXXX21" ([LifeScreens.kt:495-501](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)); SAVE accepts anything (:504-509). A contact saved as "Mummy" makes `sendFamilySms` open a chooser with a dead address ([ShieldScreens.kt:370-380](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)) and the failure is invisible.
- The screen title says "aapki nazar" (your watch) but the ledger shows *this phone's* scams (:416-421). Nothing about the parent is watched; the copy sells surveillance the architecture doesn't have.

**The fix I'd ship in v2.2.** Delete the code-and-clipboard pairing theatre. Ship the honest v2.2 family flow: contact picked from the phone's contacts (ACTION_PICK — no contact upload, one local read), validated E.164 before SAVE with an inline error, a "send a test draft now" button that proves the ladder end-to-end, and the ₹49 row replaced by H3.5's `FREE · CONSIDER CONTRIBUTING` amber chip. Rename the promise to what exists: "Unke phone ka hisaab, aapke haath" once H1.4's relay lands; until then, copy says *drafts*, not *nazar*. (H1.4 owns the delivery ladder; the screen-level truths above are mine.)

---

## 6 · `MOMENT 06` — CLOUD KEY ENTRY

**What happens today.** The ProviderSheet ([LifeScreens.kt:1066-1143](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)) is opt-in by default-zero, presets are sensible, the key is masked and stored in EncryptedSharedPreferences ([KeyStoreHelper.kt:50-75](../android_app/app/src/main/kotlin/com/frugalshield/online/KeyStoreHelper.kt)), and the "PII redacted before send" claim is now **true** — `VllmSr.redact` is hard-wired into the request builder ([OnlineScamAi.kt:133-137](../android_app/app/src/main/kotlin/com/frugalshield/online/OnlineScamAi.kt)).

**Where it stumbles.**

- **SAVE validates nothing and reports nothing.** An empty model or key is written as a working config ([LifeScreens.kt:1127-1138](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)); there is no post-save ping (the ping lives 300 km away in the debug bench, [DebugScreen.kt:176-183](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/DebugScreen.kt)); no success/failure line ever returns. A typo'd key in HYBRID mode silently degrades to local-only and the user believes they have a second opinion that never existed.
- The engine-mode Seg (OFFLINE/HYBRID/ONLINE, [LifeScreens.kt:752-761](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)) and the provider config are independent controls. ONLINE + no key falls through to the local pipeline ([HybridRouter.kt:124-145](../android_app/app/src/main/kotlin/com/frugalshield/online/HybridRouter.kt)) — protection never gaps (good) — but the UI prints nothing; the user chose a mode the app cannot honour and was not told.

**The fix I'd ship in v2.2.** Make SAVE do three things: require non-blank model+key, run the existing ping inline, and show the result as a receipt line in the sheet (`PING OK · 412 ms` / `PING FAILED — local verdicts unchanged`). Add one coupled-state guard: setting HYBRID/ONLINE with no saved config opens the ProviderSheet instead of silently downgrading, and S16's engine row prints `HYBRID · NO PROVIDER — RUNNING LOCAL` (the PAUSED-shown-not-hidden law, applied to routing).

---

## 7 · `MOMENT 07` — THE UPDATE MOMENT

**What happens today.** S16 has an UPDATE row with real states (available / checked / first-check pending) and an `OPEN RELEASE →` pill ([LifeScreens.kt:804-816](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)); UpdateManager checks at cold start with 6 h backoff.

**Where it stumbles.**

- The manual CHECK fires `UpdateManager.refresh` on a raw `Thread` from composition ([LifeScreens.kt:813](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)) with no loading state and no failure state — the row still says `CURRENT ✓` when the check couldn't reach GitHub (offline phone = permanently "current", the exact inversion of the truth it prints).
- An available update surfaces nowhere outside S16: no badge on the MORE tab, no notification. For an app whose update channel is "go to a GitHub release page" (a flow many first-time-smartphone users have never performed), silence equals staleness.
- v2.1.0's keystore rotation means every v2.0.x user must uninstall-then-install (MEMORY.md, session-10) — the one update that genuinely required words ships with no words.

**The fix I'd ship in v2.2.** Wrap the check in the IO scope that already exists on this screen's siblings, add three mono states — `CHECKING…`, `CURRENT ✓ (checked 14:32)`, `CHECK FAILED · RETRY` — and never print CURRENT without a successful check. When `upd.available`, put an amber dot on the MORE tab and let UpdateManager post one silent-channel notification. Add a `SIGNATURE CHANGED — UNINSTALL FIRST` terminal line to the update row for the rotation cohort; this is a receipts-law moment disguised as a release note.

---

## 8 · `MOMENT 08` — THE DEBUG BENCH

**What happens today.** The bench ([DebugScreen.kt](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/DebugScreen.kt)) is the best-engineered screen in the repo: lifecycle-gated 2 s poll (:68-77), a real env dump (:92-103), the working model transfer with five honest states (:113-149), an endpoint ping (:151-184), and a crash ledger with share/clear/force (:186-221). It already implements most of H2.1's criteria — resume, hash-gate, metered consent, honest progress.

**Where it stumbles.**

- It measures the *system* but not the *work*. There is no verdict latency histogram (the Guard already times Stage 1 at [ScamNotificationGuard.kt:86-89](../android_app/app/src/main/kotlin/com/frugalshield/service/ScamNotificationGuard.kt) and HybridRouter computes `latencyMs` at [HybridRouter.kt:95](../android_app/app/src/main/kotlin/com/frugalshield/online/HybridRouter.kt) — both are logged and then dropped), no cache stats (no cache), no per-screen render counts, and `stat_online_used` — the counter that proves how much text ever left the device — is bumped everywhere and shown nowhere.
- The bench's own honesty line ("Everything the shield knows about itself") is currently true only because the shield barely knows itself. F2 defines exactly what it should know; the bench's env/transfer/ping/crash bones are the right chassis to hang it on.

**The fix I'd ship in v2.2.** Add the F2 stats section to this screen — verdict latency p50/p95 histogram, engine-path mix, cache hit-rate, per-screen render counts, `stat_online_used` surfaced as `BYTES OF TEXT EGRESS · n calls` — and nothing leaves the device except by the existing share sheet. Do not restyle the bench; extend it.

---

## 9 · `MOMENT 09` — THE LEDGER THAT FORGETS

**What happens today.** FEED promises "Har scan ka record." ([ShieldScreens.kt:741](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)); WEEKLY renders "Hafte ka hisaab" with a mosaic card, lakh-formatted rupees and category bars ([LifeScreens.kt:597-722](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)).

**Where it stumbles.**

- The store is a 20-row ring ([RecentActivityStore.kt:23](../android_app/app/src/main/kotlin/com/frugalshield/context/RecentActivityStore.kt)); one busy morning of neural-routed notifications erases the entire history. A ledger that silently forgets is the opposite of a receipt.
- WEEKLY's numbers are not weekly: `stat_scanned`/`stat_blocked` are lifetime counters that are never reset ([KeyStoreHelper.kt:121-125](../android_app/app/src/main/kotlin/com/frugalshield/online/KeyStoreHelper.kt)), and the category percentages derive from the 20-row buffer ([LifeScreens.kt:600-615](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)) — "REPORT · WEEK 48" (:623) prints all-time numbers under a week label. The family screen's "X threats blocked is hafte" (:422-425) counts a 7-day window *inside the same 20 rows*.
- HOME's stats line says `TODAY · n SCANNED` ([ShieldScreens.kt:585](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)) against the same lifetime counters — TODAY is a lie by label.
- Zero state prints `₹0 LOST` ([ShieldScreens.kt:578](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)) — nothing was lost; that is the product's whole point. And the RISK INDEX is `blocked×100/scanned` (:529-530): a number that climbs when the inbox is *worse*, framed with subtitles (STEADY/ELEVATED/CRITICAL) that describe threat, while the red tint describes the app's success at catching it. One glance, zero conclusions.

**The fix I'd ship in v2.2.** Three label fixes and one store: `TODAY` → `TOTAL · n SCANNED · n BLOCKED` until a per-day counter exists (a `stat_scanned_day` bumped with a date-keyed reset is an S); `₹0 LOST` → `₹0 DEMANDED · BLOCKED`; WEEK shows only window-filtered numbers or prints `LIFETIME · NO WEEKLY DATA YET`. The RISK INDEX becomes what its math actually is — label it `CATCH RATE` with the subtitle grammar kept, because "73% of what arrived was a scam and we caught it" is a one-glance sentence; "--" until first scan stays.

---

## 10 · `MOMENT 10` — THE HOME SCREEN'S TWO TRUTHS

**What happens today.** Every real-traffic screen interleaves the kit's showcase corpus below the user's own rows: 6 demo messages on HOME, three demo days on FEED, separated by an 8 px mono label — `DEMO CORPUS · KIT SHOWCASE — TAP FOR DEMO VERDICTS` ([ShieldScreens.kt:679-682](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt), :791-814). On a fresh install — the state every real user's first week is spent in — the HOME stream is 100% fictional: convincing scam texts, CRITICAL badges, evening timestamps, routed to demo verdicts with demo action states.

**Where it stumbles.**

- Spec §6 is explicit: "labels 8px mono are micro-chips, never the sole carrier of critical info." The fiction/real distinction on the primary screen is carried by *only* that 8px label. A panicked parent scanning their first red card cannot be expected to parse it; worse, the demo verdict they reach has its own demo-labelled actions (block/1930/family, [ShieldScreens.kt:968-989](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)) — firable against a real phone from a fictional screen.
- The demo corpus also crowds out the empty-state: "NO REAL SCANS MATCH THIS FILTER YET" (:671-676) is one line above a wall of fake activity — the single worst possible signal pairing for a shield (your inbox says quiet; the screen says chaos).
- Cross-cutting, the type scale itself is below its audience: body Inter 11px and 8px mono chips are kit law (§2.5, §6), but the FAMILY tab's stated user is a 55-year-old on a 720p panel. The law that caps type also caps the product's reach.

**The fix I'd ship in v2.2.** Move the corpus out of the data stream into its own surface: a `LEARN` card on HOME ("Sample verdicts dekho — yeh aapka log nahi hai") navigating to a demo-only gallery, and delete `HOME_MSGS`/`FEED_DAYS` from both streams entirely; the empty state becomes the hero (kit's own "SHIELD ARMED — NO SCANS YET" is already the right sentence). Ship F6 (BADA AKSHAR) so the 8px floors are a setting, not a ceiling. The corpus is a great teaching asset mis-shelved as telemetry.

---

## 11 · THE VERDICT TABLE

| `#` | MOMENT | GRADE | BLOCKING FOR v2.2? |
|---|---|---|---|
| 01 | First 60 seconds | C+ | YES — blind POST_NOTIFICATIONS ask + S05 dead-end |
| 02 | First scam alert | D | YES — no contentIntent; block-the-package trap |
| 03 | Verdict under stress | C− | YES — fake REF; unverifiable verdict |
| 04 | Panic, live call | B | NO — but the false-success pill and shade PANIC ship |
| 05 | Family setup | D | YES — pairing fiction; ₹49 row already sentenced |
| 06 | Cloud key entry | B− | NO — validate + ping + coupled guard |
| 07 | Update moment | C | NO — states + tab badge + rotation note |
| 08 | Debug bench | B+ | NO — extend with F2, don't restyle |
| 09 | The forgetting ledger | C− | YES — TODAY/WEEK lies are cheap to kill |
| 10 | Home's two truths | D | YES — demo corpus leaves the data stream |

## 12 · WHAT I WOULD NOT TOUCH

The kit laws are doing real work: the PanicScreen hold-to-dismiss with its anti-scammer framing is the most original safety pattern I have reviewed on Android; `FallbackScreen` refusing to invent a verdict ([ShieldScreens.kt:1075-1093](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/ShieldScreens.kt)) is honesty law as art; the two-serif-line verdict headline is the correct emotional register for the audience; the dual-polarity toggle is wired to real state ([LifeScreens.kt:767-780](../android_app/app/src/main/kotlin/com/frugalshield/ui/screens/LifeScreens.kt)). The bones are worth the surgery. v2.2's job is not a new design language — it is making every mono line on every screen a statement the user could hold the app accountable for. That is the brand; ship the brand.
