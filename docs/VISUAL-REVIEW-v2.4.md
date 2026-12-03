# CHAUKAS · VISUAL REVIEW — v2.4.0
**Reviewer:** brutal visual pass, frames + code + measured contrast
**Date:** 2026-12-03 · **Scope:** 16 frames (`docs/assets/screens/s01…s18-{dark,light}.png`), DESIGN_SPEC v2 laws, kit sources (`design/CHAUKAS-DESIGN-KIT/`), and the Compose implementation (`android_app/.../ui/`).
**Method:** every contrast claim below was computed (WCAG relative luminance, `scripts/chaukas_contrast_audit.py`), not eyeballed. Spec bars: ink ≥ 7:1, ink2 ≥ 4.5:1 (§6), 4.5 normal / 3.0 large text (≥18sp).

**Verdict keys:** ✅ honour it · ⚠️ drift, fix in v2.4 · 💥 law break · 🧊 frames stale (code already moved — re-render, don't "fix" code back to the PNG)

---

## 0 · READ ME FIRST — the frames are stale

All 16 PNGs were rendered from an **older, showcase-faithful build**. The shipped code has since moved (honesty law passes), so several "findings" visible in frames are already dead. Do **not** port frame behaviour back into code. Divergences found:

| Frame shows | Code ships | Evidence |
|---|---|---|
| Fabricated status chrome `09:41 · SHIELD · JIO 4G · 87%` in every frame | Real `HH:mm` + `SHIELD · ON-DEVICE`, no carrier/battery (QA-2 re-audit) | s01–s18 all; `ui/kit/Atoms.kt:81-96` |
| `SIMULATE SCAM` / `RESET` links on Home | Removed — mono meta shows `VIEW LEDGER →` or `LIVE · <category>` | s06-dark/s06-light; `ui/screens/ShieldScreens.kt:636-651` |
| Latin serif lockup `Chau|kas` with colliding glyphs | Devanagari `चौक|कस` 52sp Noto Sans Devanagari (law §2.5) | s01 both; `ui/screens/SetupScreens.kt:238-254` |
| Family = fake device cards `MAA · REDMI 9A`, `BETA · GALAXY A13`, `MANAGE` pill | `YE PHONE · CHAUKAS` (real listener state) + `FAMILY CONTACT` + `ROADMAP` tag | s14 both; `ui/screens/LifeScreens.kt:470-577` |
| Weekly tiles `POTENTIAL LOSS BLOCKED` / `SCAMS CAUGHT · MISSED`, `EXPORT PDF · SHARE WITH FAMILY` | `POTENTIAL LOSS FLAGGED` / `BLOCKED · SCANNED`, `EXPORT · SHARE SHEET` | s15 both; `ui/screens/LifeScreens.kt:683-684,720-724` |
| Privacy receipt `NETWORK PACKETS…0`, `LOGS RETAINED…NONE` | Real counters: `CLOUD CALLS (OPT-IN) n OF m`, `INFERENCE RUNS ON … THIS DEVICE · n` | s18 both; `ui/screens/LifeScreens.kt:1098-1108` |
| Risk index subtitle `ELEVATED — PARCEL WAVE IN MH` (invented weather) | Honest ratio copy `ELEVATED — n/m BLOCKED` etc. | s06-dark; `ui/screens/ShieldScreens.kt:688-696` |

**Action:** fix list below is code-first; re-render all 16 frames after it lands so the next review isn't auditing ghosts.

---

## 1 · Measured contrast audit (the ₹10-13k phone lens)

Spec §6: ink ≥ 7:1, ink2 ≥ 4.5:1. Cheap-phone reality: ~400-nit LCD, high ambient light, 8–9sp mono labels. Measured pairs:

| Pair | Ratio | Verdict |
|---|---|---|
| Dark kicker `#3A4EFF` on `#06070C` (9sp mono, every screen head) | **3.56** | 💥 below ink2 |
| Dark kicker → `#6B7BFF` cobaltBright (proposed) | 5.66 | ✅ fix target |
| Dark muted `#8B8FA3` on bg / card (mono 8sp timestamps, Term) | 6.28 / 6.01 | ✅ |
| Dark body ink@80% on card (MessageRow body) | 10.12 | ✅ |
| **DANGER pill: `#FFF5F7` on `#FF5470` (dark)** — BLOCK & REPORT, UNDO | **2.91** | 💥 worst pair in app |
| DANGER pill light: `#FFF5F7` on `#D6214F` | 4.69 | ✅ |
| Light amber `#B97E1F` on paper (weekly % values, 9sp) | **3.06** | 💥 below ink2 |
| Light green `#0E9F5D` on card (SAFE chips, 8sp) | **3.28** | ⚠️ below 4.5 |
| Light red `#D6214F` on paper/card (CRITICAL kicker, serif line 2) | 4.43 / 4.80 | ⚠️ borderline at micro sizes, fine at 25sp |
| Dark ink3 (muted@62%) on bg | 2.99 | 💥 (see §5 — used for tertiary only; keep it that way) |
| Panic step desc: muted on surface@0.9 over alarm art (worst ring) | 5.00–5.69 | ✅ passes — calmer than it looks |
| Hairline `line` vs card, dark / light | 1.21 / 1.45 | structural, not text — see DO NOT TOUCH |
| FamilyScreen empty-ledger line, light: hardcoded `greenDark` on light card | **1.67** | 💥 invisible (code-only, no frame) |

The pattern: **dark polarity's killer is text-on-signal-hue (DANGER pill); light polarity's killer is signal-hue-on-paper at 8–9sp.** Both are one-line fixes.

---

## 2 · Per-screen review

### S01 — Splash · `s01-dark.png`, `s01-light.png` · code `SetupScreens.kt:187-288`

**Works, honour it.**
- Ramp law §3.4 holds in code: `TEMPLE_DARK` ends `#E9E7DE` (ink), `TEMPLE_LIGHT` ends `#F2F1EC` (paper) — light mode is not an inverted dark (`ui/dither/Dither.kt:35-36`).
- Two directional scrims (96dp top / 288dp bottom) are exactly the ONE gradient the spec allows (§1.4); no blur, no shadow anywhere.
- Boot terminal with dot-leaders (`bootLine`, `SetupScreens.kt:101-104`) + real states (`MODEL v2 INT4 / RULES 16 FAMILIES / LISTENER`) is the honesty law done right. `BEGIN SETUP →` as a single inverted chip — correct CTA hierarchy.

**Breaks.**
- 💥 **Kicker/wordmark exposure window.** The bottom text block is ≈300dp tall; the scrim is 288dp (`SetupScreens.kt:216`). The top line (`ON-DEVICE SCAM SHIELD · BHARAT`, ink@80%, 9sp) sits above the scrim's strong zone — in the frames it lands directly on the temple's lit sky/columns. In light frames (s01-light) the old latin lockup is genuinely hard to read over the cobalt columns; the Devanagari wordmark is denser and fares better, but the kicker still rides raw art. Fix: §4 fix #9 (raise scrim).
- ⚠️ **Boot highlight says AMBER for a healthy state.** `LISTENER … ARMED` is highlighted `Signals.warn` when armed and `Signals.dan` when disarmed (`SetupScreens.kt:281`). Amber is the SUSPECT verdict hue (§2.1) — "armed and healthy" wearing the suspect colour trains the user backwards. Armed → `Signals.safe`.
- 🧊 Cobalt `कस` half of the wordmark over the bright temple band measures ≈3.5:1 at 52sp — passes large-text 3.0, and it's brand (cobalt accent is kit S01 DNA). Leave the hue; the scrim fix protects it.

**Light vs dark parity:** scene ramps are correct; light frame's legibility problem is text-over-art, not the ramp. No inversion smell.

**Outdoor:** splash is pre-permission; no critical info rides on 8sp text here. Fine.

---

### S05 — Onboarding / Brain · `s05-dark.png`, `s05-light.png` · code `SetupScreens.kt:665-767`

**Works.**
- Spiral scene carries the "brain" metaphor with no text on art; light spiral is a genuinely *tuned* ramp (ink-weighted, not inverted). Body copy below the fold on clean ground.
- StatCells: mono key 8sp muted + value 11sp semibold — kit Brain pattern, honest values (0.6B / 397 MB / 61 ms / ₹0 · OFFLINE).
- `bootLine` alignment in Term is clean; progress bar is a true state (full cobalt = weights on disk), no fake animation.

**Breaks.**
- 💥 **`SPIRAL_LIGHT` ends at `#FFFFFF`** (`ui/dither/Dither.kt:39`) — law §3.4: "In light mode the paper tone is the ramp's LAST stop, not white." The light frame shows the halo washing to pure white at the edges instead of settling on paper. Same class of drift: `BLOOM_LIGHT` ends `#FBFAF7` (card, not paper). Fix in §4 #4.
- ⚠️ **Two primary pills, no hierarchy.** Frames show `ARM THE CORE · WI-FI` (PRIMARY) **and** `CONTINUE · RULES-ONLY MODE →` (PRIMARY default tone) stacked. Code: `SetupScreens.kt:756` and `:760-764`. Kit law §4: primary = THE inverted chip; two identical-weight 44dp pills = no decision. The bottom CONTINUE must demote to GHOST while `!armed`.
- ⚠️ **DATA COST tile wraps both label and value** (s05 both frames: `DATA` / `COST` over two lines, `₹0 ·` / `OFFLINE` over two) while the other three tiles are single-line — the 2×2 grid reads lopsided. `StatCell` is a horizontal Row (`SetupScreens.kt:771-782`); `DATA COST` (9 chars) + `₹0 · OFFLINE` (12 chars) don't fit ~147dp of content width. Fix: value `OFFLINE` and label `DATA COST · ₹0`, or shorten label to `COST`.
- ⚠️ `letterSpacing 1.4sp` on the native language names (`SetupScreens.kt:411`) — tracking on Indic scripts can break conjunct shaping on older Android renders. Use 0 for native strings, tracking belongs to the mono Latin voice.

**Parity:** dark spiral is Moody-monumental, light is airy — correct per §5 of the laws. No issue beyond the white-end ramp.

**Outdoor:** values at 11sp semibold mono survive; the 8sp keys are paired with position + the value — acceptable per §6 ("micro-chips, never the sole carrier").

---

### S06 — Home stream · `s06-dark.png`, `s06-light.png` · code `ShieldScreens.kt:509-732`

**Works.**
- Risk index card: dither panel + 1dp vertical hairline divider + serif figure (`ShieldScreens.kt:655-698`) — kit 1:1, and the threat variant swaps ORB→ALARM *without* a second ground (§2.3 done right). Light frame's alarm rings land pink-on-white with the paper ramp — correct.
- Threat state arrives three ways per law: red chip `THREAT ACTIVE`, red status dot, red LIVE row border (`Signals.dan @0.6`, `ShieldScreens.kt:419-421`) — no red background wash.
- Stream honesty: real ledger rows first, `DEMO CORPUS · KIT SHOWCASE` mono label before kit rows (`:724`), corpus kill-switch in Settings.
- One glance test: status chip top-right + risk figure + CRITICAL badges = readable at arm's length. ✅

**Breaks.**
- ⚠️ **`· verified` lowercase inside the mono voice.** Sender strings are `"HDFC-BNK · verified"` etc. (`ShieldScreens.kt:131,167,188`), rendered by `MonoText` — machine truth must be uppercase (§1.3), and MessageRow *also* paints a cobalt `✓` when `verified=true` (`:436-441`), so the frame shows double indication: "HDFC-BNK · verified ✓". Fix: strip ` · verified` from all three strings, keep the cobalt glyph (§4 #5).
- ⚠️ **Sender line has no ellipsis and off-grid tracking.** `MonoText(m.from, size=9, tracking=0.08f, maxLines=1)` (`:432-435`): kit mono tracking is 0.14 (0.18 tabs); 0.08 is unkit. With `maxLines=1` and no `overflow`, long real categories (`IMPERSONATION_URGENCY`, `SHIELD STATUS UNKNOWN · 12H`) hard-clip mid-glyph on 360dp devices. Fix in §4 #5.
- ⚠️ Frames-only: `SIMULATE SCAM` red link + invented `PARCEL WAVE IN MH` subtitle — already fixed in code (🧊, §0). The red link was also a second accent on a green-verdict screen; good riddance.
- ⚠️ Dark orb: `paintOrb` ink `#A6B0FA`@12–62% alpha over card — on a dim panel it reads slightly muddy at 92dp, but it is kit T2 DNA. Leave.

**Parity:** light frame is *not* an inverted dark — chips, rings and hairlines all re-picked. ✅ One nit: light SAFE chip 3.28:1 at 8sp (§1) — pair with the dot (already) and it passes §6's "colour never the only signal".

**Outdoor:** the 11sp/1.6 Inter body at ink@80% (10.1:1) is the best-reading text block in the app. The weak points in sun are the 8sp timestamps (6.28 — OK) and the amber SUSPECT chip on light (3.06 class, §1). Acceptable; do not shrink further.

---

### S09 — Verdict (digital arrest) · `s09-dark.png`, `s09-light.png` · code `ShieldScreens.kt:877-1045`

(Note: brief called s09 "feed/ledger"; the frame is the kit S09 VERDICT screen. Feed = s06/s15 territory; verdict reviewed as shipped.)

**Works.**
- One-verdict discipline is *textbook*: kicker, badge, serif line 2, term verdict line, BLOCK pill, outline pill — all one red; nothing else on the screen carries hue. This is the best law-compliance in the app.
- Term block: `├/└` tree with `padEnd(26)` alignment (`:987-994`), footer hairline + dim model line (`Atoms.kt:313-324`), cobalt blinking caret — kit verdict panel verbatim.
- Serif voice: `Police video call ka / scene hai — jhooth.` — line 1 ink, line 2 red, 25sp Instrument Serif. The two-line split from `splitHeadline` keeps the kit rhythm.
- Honest receipt after QA blocker-1: `DIALLED 1930 · REPORT IT, STAY ON LINE`, no fabricated REF.

**Breaks.**
- 💥 **DANGER fill pill 2.91:1 in dark.** `BLOCK & REPORT TO 1930` — the single most important action in the product — is white-on-`#FF5470` (`Atoms.kt:198`), the worst measured pair in the app (§1). The same token in light (4.69) passes. Fix §4 #1.
- ⚠️ **Dead floor.** Both frames: ~40% of the screen below `LIVE CALL → OPEN PANIC SHIELD` is empty ground (actions column isn't bottom-anchored, and the *demo* verdict has no receipt tiles, while the real `VerdictEntryScreen` gets two `StatTile`s at `:1125-1128`). Rhythm law (§2.6 grid) expects the panel to end on a receipt. Fix: give demo verdicts the same SCANNED/ENGINE tile row, or bottom-anchor the actions column.
- ⚠️ Evidence body is mono 10sp/1.65 sentence-case (`:933-941`). This is a transcript — mono + sentence case is defensible (machine transcript, DO NOT uppercase it), and 10.12:1 measured. But 10sp mono on a ₹10k screen in sun is the weakest *critical* text in the flow (it's the scam text the user must verify). Consider 10.5–11sp for the body only. Not a law break; a judgement call — flagging, not mandating.

**Parity:** light frame card `#FBFAF7` + mono ink = excellent; dark is fine except the pill. Amber appears nowhere. ✅

**Outdoor:** the red pill is *worse* outdoors (LCD red dropout + 2.91 base). This is the #1 outdoor-readability bug in the app.

---

### S12 — Panic lock · `s12-dark.png`, `s12-light.png` · code `ShieldScreens.kt:1203-1365`

**Works.**
- Full-bleed ALARM ramp on the same two grounds (no panic ground — §2.3 exactly as written); status bar floats on art; the two scrims are the only gradients allowed.
- `bg-card/90` glow-through is kit law for s12 (`:1166-1170`, kit screens.tsx panic cards) and *measures* safe: muted desc text on the translucent card over the brightest ring = 5.00 (dark) / 5.17 (light). My instinct said "unreadable"; the math says it passes — the dither texture under 90% surface is perceptual noise, not a contrast failure.
- Hold-to-dismiss: real fill fraction (40ms tick, +3.5/−6), anti-tapdoor copy `SCAMMERS SAY: "TAP THE WHITE BUTTON."` in mono — machine truth, correct voice. Amber numerals 01/02/03 are kit T4 DNA.
- Serif reassurance `Sab theek hoga. Bas 3 kaam.` with `3 kaam` red — voice vs truth separation intact.

**Breaks.**
- 💥 **`fps = 26` on the ALARM scene** (`:1245`). The engine law caps dither at 24fps (§3, `DitherCanvas` spec; every other call site uses ≤24). 26 isn't a visual difference anyone can see, but it's a written cap and the low-RAM fallback divides from it. Fix §4 #6 (one character).
- ⚠️ The 2-line dismiss warning (9sp mono, muted) sits on the *bottom scrim alone* (alpha .85→bg). Measured over bright rings: 5.17 — passes, but the second line wraps onto the ring band in light frames; nudge the scrim height 160→180dp if you touch this file anyway. Low priority.
- ⚠️ DANGER small pills (`END THE CALL`, `ALERT MAA + PAPA`, `DIAL 1930`) inherit the 2.91:1 dark fill from Atoms — on the *emergency* screen. Same single fix (§4 #1) repairs S12, S09, Inbox UNDO and Trusted UNDO at once.

**Parity:** light panic = pink wash, dark = crimson night; both keep ink-legible serif headline. ✅

**Outdoor:** red-on-red art + red pills — S12 in sunlight relies on the serif headline and the 56dp hold pill outline. After fix #1 the pills carry it. The hold pill's 1px `#FF5470 @0.6` border will vanish in direct sun; the 25% red fill behind it is the real affordance — acceptable.

---

### S14 — Family · `s14-dark.png`, `s14-light.png` · code `LifeScreens.kt:399-599`

**Works (code, post-stale-frames).**
- Honest device card: `YE PHONE · CHAUKAS` + real listener state, `PROTECTED ✓` green pair, `PAUSED ⏸` amber + `RESUME` ghost — verdict = hue + label + dot (§6) ✅. PAUSED is shown, not hidden (§5 honesty).
- Family Plan card carries a mono `ROADMAP` tag instead of a lying MANAGE pill — honesty law honoured (the PNG's `MANAGE` pill was the old lie).
- Real alert ledger in a Term block with `→ BLOCKED` lines — receipts, not vibes.

**Breaks.**
- 💥 **Bloom header scrim too shallow — kicker rides the hot core.** Code scrims the bottom 96dp (`LifeScreens.kt:443-451`) and bottom-aligns the text block (~70dp tall). But `BLOOM_DARK` peaks at `#E9E7DE` — a *cream hot core* (`Dither.kt:38`) that breathes across the panel; `FAMILY GUARD` (ink@80%, 9sp) sits where the gradient is still nearly transparent. s14-dark shows it plainly: `GUARD` crosses the white-hot bloom center and evaporates (measured ≈1.2:1 at the crossing). Fix §4 #9 (scrim 96→150dp + steeper stop).
- 💥 **Empty-ledger highlight is polarity-blind.** `highlight = mapOf(0 to BrandGround.greenDark)` (`LifeScreens.kt:558`) — in LIGHT polarity that's `#4ADE80` on `#FBFAF7` = **1.67:1** (§1). The polite "ledger khaali — ab tak koi scam nahi aaya" line is invisible on paper. Every other signal pick in the app is polarity-aware (`Signals.safe`); this one forgot. Fix §4 #3.
- ⚠️ Frames-only: fake `MAA · REDMI 9A` cards — already gone (🧊).

**Parity:** light bloom is a soft blue stain on paper — lovely; dark bloom is the problem child. After the scrim fix, parity holds.

**Outdoor:** after fixes #3/#9, the screen's critical text (PROTECTED/PAUSED pair at 8sp) is green 11:1 / amber 8.9:1 on card in dark; in light, PAUSED amber 3.06 — pair it with the ⏸ glyph (already) and RESUME pill; acceptable.

---

### S15 — Weekly report · `s15-dark.png`, `s15-light.png` · code `LifeScreens.kt:615-751`

**Works.**
- Amber quant bars with `pct%` right-aligned (`:695-716`) — T4 DNA exactly as SCREENS.md:135-139 briefs ("categories as amber quant bars").
- Serif `₹1.4L`-style figures in StatTiles (`formatRupeesLakh`, `:284-289`) — content law §5 ("₹1.4L saved beats 37 blocks") honoured, and the numbers are the *real* store counters.
- Mosaic card: **deliberate** — SCREENS.md sanctions the mosaic as "live data texture, not a chart image", and the palette is a 1:1 port of the kit painter (`dither.ts:437-460`: greens + accents `#ea580c/#ec4899/#d9a441`). The pink cells that made me flinch are the kit's own T6 accents. DO NOT TOUCH (§6 of this review).
- `EXPORT · SHARE SHEET` ghost pill with real share text. Single CTA. ✅

**Breaks.**
- 💥 **Light-mode amber % values at 3.06:1.** `MonoText("$pct%", size=9, color=s.warn)` (`:699`) — amberLight `#B97E1F` on paper (§1). These percentages are the *information* of the screen; 8–9sp amber-on-paper fails ink2 outdoors and indoors. Fix §4 #10 (ink the number, keep amber in the bar).
- ⚠️ **StatTile label wrap inconsistency.** `POTENTIAL LOSS FLAGGED` / `BLOCKED · SCANNED` at 8sp + 0.14em wrap to two lines at half-card width while the serif figures sit on line 1 — the PNG shows the same 2-line wrap. It's consistent *between* tiles, so it's a minor rhythm note, not a bug. If touched: `IntrinsicSize.Min` row (already used) + shorter labels (`LOSS FLAGGED`, `BLOCKED/SCANNED`).
- ⚠️ **Dead floor again** (~35% empty below EXPORT in both frames). Same class as S09. Anchor or accept.
- 🧊 Tile figures/labels + EXPORT label differ from frames (§0).

**Parity:** dark mosaic is vivid; light mosaic is pastel-washed (shimmer alpha over `#FBFAF7`) — art-side, kit-faithful, leave it. The *functional* parity gap is the amber % pair, above.

**Outdoor:** after #10 the screen's only hue-carried data is the bars (thick, amber, fine). Figures serif 26sp — great. This becomes the most sun-proof screen in the app.

---

### S18 — Privacy proof · `s18-dark.png`, `s18-light.png` · code `LifeScreens.kt:1078-1171`, `AboutScreen.kt`

**Works.**
- Dot-leader receipt in Term with **real** counters (🧊 frames show older lines; code is honest now) + green highlights only on the "0 / THIS DEVICE" truths — machine truth, right voice, right colour.
- QuantMatrix seal with the 2dp cream spine (`Atoms.kt:356-384`) — kit `quant-matrix.tsx` verbatim, amber palette + dim green cells; measured dim-cell label 4.70:1 ✅.
- Serif voice split: `Judge yahin hai — aapke andar.` ink + `Koi server nahi dekh raha.` *italic cobalt* (`LifeScreens.kt:1113-1121`) — serif italic = voice, exactly §1.3. Beautiful.
- `EXPORT PROOF · JSON` disabled-after-export state (`enabled = !exported`) — honest button states.

**Breaks.**
- ⚠️ **Cobalt voice text in dark is 3.56:1.** The italic cobalt span and the cobalt `Bas.` in the headline use `cobaltDark #3A4EFF` (`LifeScreens.kt:1082`, same root cause as kickers). At 20sp+ it passes WCAG large (3.0) but thin Instrument Serif italic on a cheap AMOLED at 30% saturation crushes; cobaltBrightDark `#6B7BFF` (5.66) keeps the brand world (§2.4 lists cobalt-bright as in-world) and reads. Fix rides §4 #2.
- ⚠️ **Serif word-spacing collapse on the longest line.** s18 frames render `Judge yahin hai — aapke andar.` with near-collapsed word gaps (Instrument Serif's narrow space glyph at display size + `-0.02em`). Same visible in `Koi server nahi`. Not measurable from code (no bug — tracking is per-glyph); flag for on-device verification at 20sp. If confirmed: split into two lines at the em-dash and let the italic own line 2.
- ⚠️ AboutScreen (`ui/AboutScreen.kt:43-45`) opens with a full-width `← BACK` **PRIMARY pill** at the top — the only screen whose first element is a big primary button for *going back*. Kit pattern is the mono `← SHIELD` link (ShieldScreens `:899-903`). Demote to GHOST SM or the mono link for voice consistency.

**Parity:** the receipt + seal + serif trio holds in both grounds; light is arguably the better-looking screen in the set. Only the cobalt-emphasis contrast differs materially.

**Outdoor:** receipt mono 9.5sp muted on card (6.01) fine; green highlights on light card 3.28 at 9.5sp — borderline, but they're paired with literal `0`/`THIS DEVICE` text. Acceptable.

---

## 3 · Typography + rhythm audit

**Mono = machine truth (§1.3) violations:**
1. `· verified` lowercase in sender strings — `ShieldScreens.kt:131,167,188`. Fix: delete (cobalt ✓ already carries it).
2. `InboxScreen.kt:126` — `SubText("Ledger: ${entries.size}/200 rows · on-device only …")`: a count + system fact in Inter body. Machine truth → `MonoText(size=8, …)`.
3. `ShieldScreens.kt:433` — sender tracking 0.08 vs kit 0.14 grid; `:631` TODAY-line tracking 0.12 vs 0.14. Two off-grid values in one file; normalize to 0.14 (0.18 tabs only in TabBar).

**All-caps tracking consistency:** `MonoText` default 0.14 ✓; Pill 0.16 ✓ (kit); TabBar 0.18 ✓; FilterRow 0.14 ✓. The drift is only the two ShieldScreens values above. Verdict: kit-clean except sender.

**Mixed-language (Hinglish) line breaks:**
- Manual `\n` breaks in headlines are correct and consistent (`Chaukas ka brain\naa raha hai.`, `Unka phone,\naapki nazar.`, `Sab aapke\nhaath mein.`) — no widow words anywhere in the set. ✅
- `splitHeadline` splits at ` — ` for the two-line serif verdict — and every `categoryHeadline` string carries exactly one ` — ` except `BENIGN` (`Ye message bilkul theek hai. Kuch mat karo.` → falls to `(sentence, "")`, single line, head1 suppressed) ✓.
- Risk: `bootLine(label, status, width=26)` — `RULES 16 FAMILIES` (17) + `LOADED` (6) leaves 2 dots → coerced to 3 → the line exceeds its own 26-col grid and wraps on ≤360dp widths, breaking the dot-leader alignment. Widen `width` to 28 or shorten the label (`RULES 16 FAM`).

**Number rendering in StatTile (S15):**
- Serif 26sp figures for ₹/counts — kit Brain/weekly pattern, tabular enough at these lengths. `formatRupeesLakh` switches format class per magnitude (`₹1.4L`, `₹12,400`, `₹0`) — serif handles all three; keep.
- Two different `StatTile` composables exist (LifeScreens serif-figure version `:606-612`, ShieldScreens mono k/v version `:491-502`). Same name, different law. Not user-visible drift, but rename one (`StatKV` vs `StatFigure`) before someone "unifies" them wrongly.
- Receipt tiles on verdict screens (`StatTile("SCANNED", clockTime…)`) put a *time* under the key SCANNED — reads as a count slot. Relabel key to `AT` or swap value to `relTime`. Minor honesty-of-label fix.

**Hanging indents in Term blocks:** the `├/└` tree + `padEnd(26)` gives aligned evidence columns at 9.5sp — verified in s09 frames, alignment holds at 2× DPI. The boot dot-leaders align only while labels fit (see bootLine note). No hanging-indent system exists in the kit; do not invent one.

**Rhythm / dead floors:** S09, S15, S18 all end their scroll column with 30-40% empty ground (frames). Cause: `Column.weight(1f)` scroll body with content shorter than the viewport and no bottom-anchored element. Kit screens resolve this with a bottom receipt row. Cheapest consistent fix: add the two-tile receipt row (as VerdictEntryScreen already has) to demo verdicts, and let S15/S18 keep their floor (they read as "report ended"). Only S09's demo variant is a real miss.

---

## 4 · THE 10 HIGHEST-IMPACT FIXES (ranked; readability > polish)

**#1 — Repaint the DANGER pill fill (repairs S09, S12, Inbox UNDO, Trusted UNDO in one line)**
- File: `ui/kit/Atoms.kt:198` · Effort **S** · Laws: §6 contrast (ink on action), §2.3 (danger = the verdict action)
- Measured: `#FFF5F7` on `#FF5470` = **2.91:1** (dark). The same white on the *light* signal red = 4.69:1 and passes. The dark red is a border/verdict hue, not a fill-behind-text hue.
```kotlin
PillTone.DANGER -> { bg = Color(0xFFD6214F); fg = Color(0xFFFFF5F7); border = null }
```
(One hue both grounds: `#D6214F` is the paper signal red AND the alarm ramp's core stop — still unmistakably danger on night ground. Verdict chips/badges keep `Signals.dan` per-ground.)

**#2 — Kickers + cobalt emphasis → cobaltBright in dark**
- Files: `ui/kit/Atoms.kt:140` (ScreenHead), `ui/screens/SetupScreens.kt:89-90` (`cobalt()`), `ui/AboutScreen.kt:47`, `ui/screens/LifeScreens.kt:1082` · Effort **S** · Laws: §6 ink2 ≥ 4.5, §2.4 (cobalt-bright is in-world)
- Measured: `#3A4EFF` on `#06070C` = 3.56 → `#6B7BFF` = **5.66**. Every screen head, the splash mono echo, the S18 italic voice span.
```kotlin
val cobalt = if (isDarkPolarity()) BrandGround.cobaltBrightDark else BrandGround.cobaltLight
```
(Light stays `#2B3FFF` = 5.70 — already fine.)

**#3 — Polarity-blind highlight in Family ledger (invisible text on paper)**
- File: `ui/screens/LifeScreens.kt:556-560` · Effort **S** · Laws: §5 dual polarity, §6
- `greenDark #4ADE80` on light card = **1.67:1**. Use the signal set, which already resolves per ground:
```kotlin
highlight = if (ledger.isEmpty()) mapOf(0 to Signals.safe)
            else ledger.indices.associate { it to Signals.dan },
```

**#4 — Ramp last-stop law: light ramps must end on paper, not white**
- File: `ui/dither/Dither.kt:37,39` · Effort **S** · Law: §3.4 verbatim ("paper tone is the ramp's LAST stop, not white")
```kotlin
private val BLOOM_LIGHT  = listOf(0x2B3FFF, 0x5560FF, 0x8E9AF7, 0xC7CDFB, 0xE3E6FB, 0xF2F1EC).map { rgb(it) }
private val SPIRAL_LIGHT = listOf(0x2B3FFF, 0x5560FF, 0x8E9AF7, 0xC7CDFB, 0xE3E6FB, 0xF2F1EC).map { rgb(it) }
```

**#5 — Sender line: dedupe `· verified`, ellipsis, on-grid tracking**
- File: `ui/screens/ShieldScreens.kt:131,167,188` (strings) + `:432-441` (MessageRow) · Effort **S** · Laws: §1.3 mono uppercase, §2.5 tracking grid, §6 clipping
```kotlin
MonoText(m.from, size = 9, tracking = 0.12f, weight = FontWeight.SemiBold,
         color = MaterialTheme.colorScheme.onBackground, maxLines = 1,
         overflow = TextOverflow.Ellipsis)
```
and drop `· verified` from the three `RowMsg` strings (the cobalt `✓` at `:436-441` is the verified mark).

**#6 — Panic fps back under the engine cap**
- File: `ui/screens/ShieldScreens.kt:1245` (`fps = 26`) · Effort **S** (one char) · Law: §3 24fps cap
- `fps = 24`. Nobody can see the difference; the cap is written law and the low-RAM tier divides from it.

**#7 — Inbox time label says "…AGO ago"**
- File: `ui/screens/InboxScreen.kt:77` · Effort **S** · Law: §1.3 mono = truth (a false string is the worst kind)
- `relTime` already returns `NOW` / `5M AGO` / `2H AGO` (`ShieldScreens.kt:304-312`), so the row renders `blocked 5M AGO ago` / `blocked NOW ago`:
```kotlin
SubText("blocked · ${clockTime(ts)} · ${relTime(ts, System.currentTimeMillis())}")
```

**#8 — S05: one primary CTA + unwrapped DATA COST tile**
- File: `ui/screens/SetupScreens.kt:756-764` and `:745` · Effort **S** · Laws: §4 (primary = the one inverted chip), §2.6 grid
```kotlin
// bottom slot:
Pill(if (live.armed) "ENTER THE SHIELD →" else "CONTINUE · RULES-ONLY MODE →",
     Modifier.fillMaxWidth(),
     tone = if (live.armed) PillTone.PRIMARY else PillTone.GHOST) { go("home") }
// DATA COST tile: value "OFFLINE", label "DATA COST · ₹0"
```
While armed, both slots are primary *by state* (RE-RUN BENCH is already GHOST SM) — fine.

**#9 — Bloom header scrim: protect the kicker from the hot core (S14)**
- File: `ui/screens/LifeScreens.kt:443-451` · Effort **M** (tune, then re-render) · Laws: §1.4 (body never on bare dither), §1.6
- 96dp of gradient can't cover a 70dp text block against a cream-hot core that *breathes*; s14-dark shows `GUARD` crossing the core.
```kotlin
Box(Modifier.fillMaxWidth().height(150.dp).align(Alignment.BottomCenter)
    .background(Brush.verticalGradient(
        0f to Color.Transparent,
        0.45f to MaterialTheme.colorScheme.background.copy(alpha = 0.55f),
        1f to MaterialTheme.colorScheme.background)))
```
(Replaces the 96dp box. Same allowed-gradient class. Also fixes the same exposure window on Splash if you mirror it at `SetupScreens.kt:216`: 288→320dp.)

**#10 — Light-polarity micro values: ink the number, keep hue in the shape**
- File: `ui/screens/LifeScreens.kt:699` (weekly %), audit pass over `s.warn`-as-text on light · Effort **S/M** · Law: §6 "colour is never the only signal", ink2 ≥ 4.5
- amberLight `#B97E1F` on paper at 9sp = **3.06**. The bar already carries the amber; the number doesn't have to:
```kotlin
MonoText("$pct%", size = 9,
    color = if (isDarkPolarity()) s.warn else MaterialTheme.colorScheme.onSurfaceVariant)
```
Same audit verdict for `PAUSED ⏸` on light (paired with glyph + RESUME pill → acceptable, leave), and SAFE chips on light (3.28 but always paired with dot+label → acceptable per §6; do **not** repaint the signal set).

---

## 5 · New-surface parity — InboxScreen + heartbeat row (code-only review)

### `InboxScreen` (`ui/screens/InboxScreen.kt`, 129 lines)

**Kit usage — mostly clean.** `StatusBar` → `ScreenHead` (kicker/title 1:1) → filter `Pill`s (PRIMARY/GHOST SM, exactly the kit segmented pattern) → `HairRow` rows → `Term` empty-state → footer note. Dots are the 6dp `CircleShape` pattern used on Home/Family. No blur, no shadow, no hand-rolled colors (`Signals.dan/safe` only). Hairline borders 1dp. Verdict: **structure is kit-native; four drifts:**

1. ⚠️ The `…AGO ago` bug — §4 #7.
2. ⚠️ **Verdict = dot only.** Rows carry a 6dp dot + uppercase title, but no verdict *label* — law §6 says verdict = hue + label + dot. The Home feed rows (MessageRow) all carry `RiskBadge`. Fix: reuse `RiskBadge(if (e.isScam) RiskLevel.CRITICAL else RiskLevel.SAFE)` in the trailing slot for rows without a correction pill (rows with `NOT A SCAM` already have a pill — badge + pill stacks fine in the same Row).
3. ⚠️ **Footer counts in Inter.** `SubText("Ledger: ${entries.size}/200 …")` — machine truth → `MonoText(size=8, tracking=0.14f, color=onSurfaceVariant)` (§1.3). Same for the `RECENTLY BLOCKED · 24H UNDO WINDOW` line? No — that one is already MonoText 9 ✓.
4. ⚠️ `UNDO` uses `PillTone.DANGER` — semantically right (undoing a block re-admits a scam sender) and it inherits the 2.91:1 dark fill; fixed globally by §4 #1.
5. Note, not a fix: title metadata `(titles[ts] ?: e.category).uppercase()` can be long; the trailing pill Row uses `Column.weight(1f)` so it wraps — but `MonoText` has no `maxLines` cap here. Add `maxLines = 2` to keep a 3-line category from ballooning the row.

### Heartbeat row (`ShieldScreens.kt:553-585`, rendered via MessageRow)

**Honest and kit-native.** Three states — `HEARTBEAT · NO DATA YET` (SAFE), `SHIELD STATUS UNKNOWN · nH` (SUSPECT), `HEARTBEAT · VERIFIED nH AGO` (SAFE) — all real pref reads, stamped from a `LaunchedEffect` (side effect correctly out of composition, QA round-3 P2). Amber→red region escalation matches `ShieldHeartbeat.kt:21-22` ("green ≤7h, amber >7h, red UNKNOWN"). Drifts:

1. ⚠️ Long sender + no ellipsis + 0.08 tracking — same MessageRow fix as §4 #5 (`SHIELD STATUS UNKNOWN · 12H` is 27 chars; at 0.12 tracking on a 360dp screen it fits with the 8sp SYS time, but *only* with ellipsis as the backstop).
2. ⚠️ **`SHIELD STATUS UNKNOWN` badge is SUSPECT-amber while the headline says UNKNOWN** — the store doc (`ShieldHeartbeat.kt:22`) promises "red 'UNKNOWN'" for the dead case. Currently `>= 7L` → SUSPECT for *all* ages, no red tier. Visual honesty gap: add `hbAgeH >= 24L` → `RiskLevel.CRITICAL` so the row escalates to red as documented, or amend the doc. (One-line `when` change; flagging for v2.4 since it's a truth-in-chrome issue, not styling.)
3. ✅ Deliberate, keep: the heartbeat wears message clothing (carded row in the stream) — that is the documented v2.2.0 "ledger doubles as the status surface" decision. It sits *above* the live row, correct priority. `SYS` time label = machine truth ✓.
4. ✅ Body copy `all vitals green — 6h worker on watch` in Inter 11 — human-truth voice for a human-facing status. Correct.

---

## 6 · DO NOT TOUCH — looks odd, is law

1. **Dither pixel crispness + roughness.** `FilterQuality.None` nearest-neighbour upscale (`Dither.kt:525`), Bayer grain, bloom jitter (`+0.05` noise term), alarm `(x+y)%9` banding. The roughness IS the brand (§3: "crisp pixels are the brand"). No smoothing, no blur, ever.
2. **MOSAIC pink/orange accents on S15.** `MOSAIC_ACCENTS = #EA580C / #EC4899 / #D9A441` (`Dither.kt:325`) is a **1:1 port of the kit painter** (`04-COMPONENTS/showcase/lib/dither.ts:449` — same three accents, same greens, same `seed > 0.86` gate). The rainbow confetti reads off-law until you open the kit source; it isn't. Leave.
3. **Amber step numerals (01/02/03) on S04/S05/S12** — kit T4 DNA carried through `amberSignal()` (`SetupScreens.kt:92-95`), including on the red panic screen. Two hues on a threat screen would normally break §2's one-verdict rule; the kit's own panic card sanctions amber numerals as texture, not verdict. Leave.
4. **QuantMatrix dim green cells + cream 2dp spine** (`Atoms.kt:333-383`) — kit `quant-matrix.tsx` verbatim (dim = `0x2916A34A` alpha cell, `#AA4ADE80` digits, spine `#B3E9E7DE`). Measured 4.70:1. Leave.
5. **Carded message rows on Home/Feed.** DESIGN_SPEC §4 says risk-feed rows are "hairline-separated, never carded individually" — but the kit's own S06/S08 sources (`screens.tsx:178-202`) card each row, and the app ports those. The spec-internal tension resolves **in favor of the kit component source**. Do not "fix" to hairline rows in v2.4.
6. **Sentence-case mono inside Term evidence transcripts** (S09 scam body, boot lines). Mono-voice uppercase applies to *labels/badges/timestamps*; transcripts are quoted machine output. Uppercasing a scam SMS would falsify evidence. Leave.
7. **Panic cards at 90% surface alpha (glow-through)** — kit `bg-card/90` law for s12; measured safe (5.0–5.69 worst ring). Do not make opaque "for readability".
8. **Two-tone wordmark** (`चौक` ink + `कस` cobalt) and the serif-italic tagline voice. Brand.
9. **Tab bar inactive dots at 4dp `Chrome.line`** — near-invisible by design; the active cobalt dot + 0.18em label carries state. The greyscale test (§7.3) still passes via label weight/colour. Leave.
10. **Hairlines at 1.21–1.45 contrast.** They vanish in direct sun — that is fine; structure in Monumental night is carried by surface steps + position, not by boosting borders. Do NOT add `line2` everywhere or you'll get a wireframe; `line2` exists for wells/strong strokes only.
11. **`bg/95` TabBar scrim + 48dp rows** — kit chrome law. Leave.
12. **The `<DemoCorpus>` honesty labels.** They add noise to Home/Feed; they are the honesty law. Anyone tempted to "clean them up" should re-read §5.

---

## 7 · Closing verdict

The implementation is far more law-abiding than the frames suggest — the honesty-law refactor already fixed the worst *truth* violations; what remains are **five measured contrast failures** (DANGER fill, dark kickers, light amber %, the Family polarity bug, the light ramp white-end) that all cost one line each, plus the S14 scrim and the S09 dead floor as the only layout work. No blur, no shadow, no invented hues found in shipped code. Fix the ten, re-render the 16 frames, and v2.4 ships the cleanest dither-serif-mono system I've reviewed on Android.
