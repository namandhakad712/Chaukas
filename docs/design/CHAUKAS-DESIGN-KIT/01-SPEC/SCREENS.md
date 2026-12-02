# Screen Briefs — S01–S18

Every screen, its job, the design decision, and the state to watch.
Renders: `05-SCREENS-PNG/` (each screen in both polarities).
Interactive reference: `06-LIVE-SPEC/chaukas-ui-system.html`.
React sources: `04-COMPONENTS/screens.tsx` (18 screen components +
`SCREENS` registry with these notes).

| # | Screen | Polarity notes |
|---|---|---|
| S01 | Splash · Brand load | temple scene, boot terminal |
| S02 | Onboarding · 1/3 | bloom dissolves into dither |
| S03 | Language · Bhasha | Hinglish preselected |
| S04 | Permissions · Notification access | policy-safe listener path |
| S05 | Brain download · 380MB INT4 | spiral scene, real progress |
| S06 | Shield Home · Safe state | orb green, badge stream |
| S07 | Shield Home · Coercion alert | same component, red polarity |
| S08 | Scan feed · Filters | day-grouped ledger |
| S09 | Verdict · Digital Arrest (red) | rule trace, 1930 report |
| S10 | Verdict · UPI Collect (amber) | lookalike handle highlighted |
| S11 | Verdict · SBI OTP (safe) | green, quiet, "do nothing" |
| S12 | PANIC LOCK | alarm-ramp red, hold-to-dismiss |
| S13 | Heads-up notifications | 3 templates previewed |
| S14 | Family Guard · Mummy-Papa Kavach | device cards + ledger |
| S15 | Weekly Report · Hafte ka hisaab | ₹ framing, quant bars |
| S16 | Settings · Controls | live grants + polarity seg |
| S17 | Trusted Senders · DLT whitelist | bypass list |
| S18 | Privacy Proof · 0 bytes sent | hard numbers, quant seal |

---

## S01 · Splash — brand the shield in 3 seconds
- **Purpose:** what is this, for whom — before a single word.
- **Decision:** T1 monumentalism — the temple IS the firewall. No
  gradient hero; the dither art is the brand. Boot terminal prints
  real system values, never lorem: `142 rules · INT4 · listener armed`.
- **Watch:** every terminal line is a true state; art panel gets a
  directional scrim behind the wordmark.

## S02 · Onboarding — value before access
- **Purpose:** explain the shield before asking for anything.
- **Decision:** verdict-first Hinglish headline. Three pillars = the
  three engine layers (listener → rules+model → action). T5 editorial
  DNA: black pill CTA, bloom dissolving into dither.
- **Watch:** CTA is the inverted chip; art supports, never competes.

## S03 · Language — code-mixed India is the default
- **Purpose:** Hinglish/Devanagari first-class, not an afterthought.
- **Decision:** Hinglish preselected. The 0.6B model is natively
  code-mixed, so verdict lines adapt without retraining.
- **Watch:** one tap per language; the CONTINUE label rewrites itself
  in the chosen tongue; Devanagari renders in Noto Sans Devanagari.

## S04 · Permissions — NotificationListenerService, never READ_SMS
- **Purpose:** get notification access granted without ever touching
  READ_SMS (Play-policy-safe path).
- **Decision:** each grant states its reason. The Android system dialog
  is mocked inline: DENY gets a rebuttal card, not a dead end.
- **Watch:** grants flow into S16 as live status rows.

## S05 · Brain download — 380MB onto a metered plan
- **Purpose:** get the INT4 model onto a 64GB phone on mobile data.
- **Decision:** Play Asset Delivery, Wi-Fi only, mmap'd weights,
  550MB RAM cap. Rules-only mode if skipped — the shield still works.
- **Watch:** ARM THE CORE runs a real animated download; terminal
  closes with sha256 + latency. Spiral scene runs during download.

## S06 · Shield Home · Safe — answer "kya chal raha hai?" in one glance
- **Purpose:** risk index + badge stream, then get out of the way.
- **Decision:** scanning never blocks the inbox; rows open full
  verdicts on tap. Orb scene = green steady pulse.
- **Watch:** tap any message → its real verdict screen (S09/S10/S11).

## S07 · Shield Home · Alert — same screen under threat
- **Purpose:** threat state without a separate scary mode.
- **Decision:** state flips the chip, the risk index, the stream — one
  component, two polarities. Orb becomes red pulse; a LIVE row slides
  in on top (CBI video-call coercion message, ₹2,40,000 demand).
- **Watch:** nothing else moves — calm is the feature.

## S08 · Scan feed — trust is built on receipts
- **Purpose:** full history of every scan.
- **Decision:** day-grouped ledger (AAJ / KAL / dates) with mono
  counts; filters reuse the three verdict states.
- **Watch:** corpus covers BP-ESCO bill trap, UPI collect ₹9,999,
  HDFC OTP (safe), customs parcel fee, KBC lottery, Swiggy (safe).

## S09 · Verdict · Digital Arrest — 0.97 confidence in one line
- **Purpose:** explain a CRITICAL verdict plus evidence, enable action.
- **Decision:** headline names the exact trick; rule trace shows each
  trigger; report is two taps deep with the real 1930 helpline.
- **Watch:** model line reads `conf 0.97 · 58 ms` — inference happened
  on this phone.

## S10 · Verdict · UPI Collect — kill the "PIN daalo, paise aayenge" myth
- **Purpose:** stop the collect-request trap before a PIN is typed.
- **Decision:** lookalike handle highlighted inline; verdict names the
  trick in one Hinglish line.
- **Watch:** BLOCK & REPORT issues `REF 1930-881242` — the proof the
  bank asks for.

## S11 · Verdict · SAFE OTP — trust needs restraint
- **Purpose:** safe verdicts must be as clear as scam verdicts.
- **Decision:** green, quiet, no art, no drama. The action is
  literally "do nothing". Verified 140px sender IDs (SBI-BNK) pass
  rules first; model skips.
- **Watch:** ALWAYS TRUST adds the sender to the Bharosa list (S17) —
  cross-screen state.

## S12 · PANIC LOCK — zero-thinking steps
- **Purpose:** a live digital-arrest call needs actions, not info.
- **Decision:** the only full-red screen — red arrives via the engine's
  alarm ramp (dither pulse rings) + `signal-red` styling on the same
  grounds, not a separate background. Dismiss needs
  a 2-second HOLD-fill, because scammers coach victims to "tap the
  white button". One tap only ever does the safe thing.
- **Watch:** hold the pill — it fills for real. End call → alert
  family → dial 1930, each with feedback (DIALING… state).

## S13 · Heads-up alerts — alarm only when it matters
- **Purpose:** an alarm-fatigued user is a lost user.
- **Decision:** three pre-baked templates (silent / amber / alarm) —
  0ms generation, rendered exactly as Android will show them.
- **Watch:** quiet hours default OFF for elders; family alerts mirror
  every verdict.

## S14 · Family Guard — elders guarded remotely
- **Purpose:** the B2C2B wedge that pays for the free shield.
- **Decision:** device cards with honest states (PAUSED is shown, not
  hidden); alert ledger; ₹49/mo · 5 devices · parent pays.
- **Watch:** invite code `CHKS-4F9K` — family joins with one code;
  OEM battery-optimisation fix is a card, because Mummy's phone will
  kill the listener otherwise.

## S15 · Weekly report — retention through receipts
- **Purpose:** prove the shield's worth every week.
- **Decision:** blocked loss framed in ₹ (`₹1.4L` hero figure beats
  "37 blocks"); categories as amber quant bars — T4 DNA.
- **Watch:** the mosaic card is live data texture, not a chart image;
  local PDF export.

## S16 · Settings — power without clutter
- **Purpose:** every row reflects real system state.
- **Decision:** grants, model, battery, theme are live; the POLARITY
  segment is wired to the real dark/light toggle.
- **Watch:** flip DARK/LIGHT — the entire page re-renders both
  grounds. Shield status line: `shield-core v1.3 · int4 · 380MB · 61 ms`.

## S17 · Bharosa list — a scam shield must itself be trustable
- **Purpose:** zero false positives on bank OTPs.
- **Decision:** verified 140px bank sender IDs bypass the model
  entirely — 0ms, zero OTP false positives. Contacts and delivery
  apps share the list.
- **Watch:** HDFC-BNK mirrors the action taken on S11 — the list and
  verdicts share state.

## S18 · Privacy proof — 0 bytes sent, by architecture
- **Purpose:** the proof section: zero network, zero logs, zero export.
- **Decision:** terminal shows hard numbers (`0 packets`) instead of
  promises; the amber quant matrix seals it — T4's
  "organic | quantized" split as a signature.
- **Watch:** EXPORT PROOF — the JSON receipt is the marketing.
