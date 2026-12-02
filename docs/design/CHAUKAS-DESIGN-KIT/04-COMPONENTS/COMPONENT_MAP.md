# Component Map — `04-COMPONENTS/`

This is **real source code**, straight from the showcase (React 19 +
Tailwind v4 + TypeScript). It is the reference implementation your
agent should port to React Native — the mapping is 1:1
(`01-SPEC/tokens.react-native.ts` already carries the values).

```
04-COMPONENTS/
├── app-ui/                      ← THE APP (what you are building)
│   ├── atoms.tsx                9 primitives every screen uses
│   ├── screens.tsx              all 18 screens + ShieldState + scam corpus
│   ├── app-ui.tsx               stage: screen rail + PhoneFrame + rationale aside
│   └── theme-provider.tsx       polarity provider (next-themes wrapper)
└── showcase/                    ← THE WHOLE SHOWCASE SOURCE (the "taste")
    ├── app/layout.tsx           fonts wiring (next/font: Inter, Plex Mono, Instrument Serif)
    ├── app/page.tsx             page composition — section order + nav
    ├── app/globals.css          TOKEN SOURCE OF TRUTH (grounds + @theme + utilities + keyframes)
    ├── site/hero.tsx            monumental serif-over-dither hero + directional scrim
    ├── site/nav.tsx             sticky nav + SYSTEMS NOMINAL status
    ├── site/tokens.tsx          Section 02 — token layer (ramps, type scale, geometry)
    ├── site/components-gallery.tsx  Section 03 — pills, switch, terminal, inspector, quant matrix
    ├── site/signals.tsx         Section 04 — T6 data-viz quadriptych cards
    ├── site/editorial.tsx       Section 05 — editorial landing composition
    ├── site/analysis.tsx        Section 01 — six principles with live dither art
    ├── site/source-archive.tsx  Section 07 — source archive layout
    ├── site/footer.tsx          monumental bloom footer
    ├── site/terminal-block.tsx  typed terminal/status block
    ├── site/quant-matrix.tsx    amber numbered quant grid (T4 DNA)
    ├── site/theme-toggle.tsx    DARK/LIGHT pill toggle (Moon/Sun, pulse dot)
    ├── canvas/dither-canvas.tsx universal scene canvas (DPR, fps cap, theme-aware)
    ├── lib/dither.ts            BAYER 8×8 ENGINE + 8 procedural scene painters
    ├── site/app/*               app-ui copy (same as ../app-ui — kept for tree fidelity)
    └── tailwind.config.ts       tailwind wiring
```

Import aliases in the source: `@/components/...`, `@/lib/...` → these
map to `src/` in the original project. When porting, resolve to your
own paths.

## App atom contracts (`app-ui/atoms.tsx`)

- `StatusBar({ threat })` — time left, pulse dot + `SHIELD/THREAT`
  centre, `JIO 4G · 87%` right. 9px mono.
- `TabBar({ active, go })` — SHIELD / FEED / FAMILY / MORE; 48px rows,
  8px mono 0.18em, active dot cobalt.
- `ScreenHead({ kicker, title, sub })` — mono kicker cobalt +
  `serif-display` 26px/1.05 headline + optional 11px sub.
- `RiskBadge({ level })` — `critical | suspect | safe`; tinted pill +
  dot, 8px mono uppercase; colours resolve per ground.
- `Pill({ tone: primary|ghost|danger|success|outline-danger, size })` —
  h-44 primary, h-32 small; mono uppercase 0.16em.
- `Switch({ on, onChange, label })` — 20px track, 14px thumb, ON =
  signal-green + dark thumb.
- `Seg({ options, value, onChange, label })` — radiogroup pills; active
  segment inverted chip.
- `HairRow` — the only card: `rounded-xl` + hairline + `--card` + p-12.
- `Term({ lines })` — role="log", mono 9.5px/1.8, cobalt blinking caret.

## State contract (`app-ui/screens.tsx`)

`ShieldState` carries cross-screen truth: `lang`, `granted`, `battery`,
`armed`, `threat`, `hdfcTrusted`, `sensitivity`, the three notification
switches, and the `trusted` map. Actions on one screen mutate the same
state other screens read (ALWAYS TRUST on S11 → S17 row; grants on S04
→ S16 rows). The `SCREENS` registry holds each screen's
`purpose/decision/watch` notes — keep them; they are the UX contract.

## Data contract

The scam corpus (`Msg` rows) is demo-real: digital arrest, UPI collect,
BP-ESCO bill, customs parcel, KBC lottery, loan-APK, TRAI SIM-block,
Aadhaar-PAN, plus genuine bank/Swiggy/Jio messages for safe rows. Keep
these strings for design QA; the real app feeds rows from
`NotificationListenerService` through the same shape.

## External deps used by the showcase (all replaceable in RN)

- `next-themes` → replace with your polarity store (see
  `tokens.react-native.ts` PolarityProvider).
- `lucide-react` icons (`Moon`, `Sun`) → replace with equivalent SVGs
  (ISC license, attribution appreciated).
- Tailwind classes → StyleSheet / your RN styling; arbitrary values in
  the source (`text-[9px]`, `tracking-[0.14em]`) are literal specs.
