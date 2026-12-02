# Component Map — `04-COMPONENTS/`

Reference implementation is **React + Tailwind** (the language of the
showcase). Port 1:1 to Compose/RN using `01-SPEC/tokens.compose.kt` +
the laws in `DESIGN_SPEC.md`. File-by-file:

| File | What it is | Key exports |
|---|---|---|
| `atoms.tsx` | The 9 primitives every screen is built from | `StatusBar`, `TabBar`, `ScreenHead`, `RiskBadge`, `Pill`, `Switch`, `Seg`, `HairRow`, `Term` |
| `screens.tsx` | All 18 screens + state + the real scam corpus | `SCREENS` registry, `ScreenId`, `ShieldState`, screen components `Splash`…`Privacy` |
| `app-ui.tsx` | Phone-frame app shell: theme wiring + navigation | `AppUI` |
| `theme-provider.tsx` | Dark/light polarity provider (mounted gate) | `ThemeProvider`, `useTheme` |
| `theme-toggle.tsx` | Signal-green polarity switch (T5 DNA) | `ThemeToggle` |
| `terminal-block.tsx` | Large terminal/status component (showcase DNA) | `TerminalBlock` |
| `quant-matrix.tsx` | Amber text-as-texture quant grid (T4 DNA) | `QuantMatrix` |
| `hero.tsx` | Monumental serif-over-dither hero with directional scrim | `Hero` |
| `globals.css` | Brand-ground token layer (cobalt dither palette + utilities) | `--cobalt`, `.hairline`, `.mono-label`, `.serif-display`, `.pixelated`, keyframes |

> Two token layers, on purpose:
> - **App chrome** tokens (Obsidian/Alabaster/Panic) live in
>   `01-SPEC/tokens.css` + `tokens.json` — these drive the 18 screens.
> - **Brand ground** tokens (cobalt world for dither art/marketing)
>   live in `globals.css` — these drive the engine ramps and showcase
>   surfaces.

## Atom contracts

- `StatusBar({ threat })` — time left, pulse dot + `SHIELD/THREAT`
  centre, `JIO 4G · 87%` right. 9px mono.
- `TabBar({ active, go })` — SHIELD / FEED / FAMILY / MORE; 48px rows,
  8px mono 0.18em, active dot cobalt.
- `ScreenHead({ kicker, title, sub })` — mono kicker cobalt +
  `serif-display` 26px/1.05 headline + optional 11px sub.
- `RiskBadge({ level })` — `critical | suspect | safe`; tinted pill +
  dot, 8px mono uppercase.
- `Pill({ tone: primary|ghost|danger|success|outline-danger, size })` —
  h-44 primary, h-32 small; mono uppercase 0.16em.
- `Switch({ on, onChange, label })` — 20px track, 14px thumb, ON =
  signal-green + dark thumb.
- `Seg({ options, value, onChange, label })` — radiogroup pills; active
  segment inverted.
- `HairRow` — the only card: `rounded-xl` + hairline + `--srf` + p-12.
- `Term({ lines })` — role="log", mono 9.5px/1.8, cobalt blinking caret.

## State contract

`ShieldState` carries cross-screen truth: `lang`, `granted`,
`battery`, `armed`, `threat`, `hdfcTrusted`, `sensitivity`, the three
notification switches, and the `trusted` map. Actions on one screen
must mutate the same state the other screens read (e.g. ALWAYS TRUST
on S11 → S17 row; grants on S04 → S16 rows).

## Data contract

The scam corpus in `screens.tsx` (`Msg` rows) is demo-real: digital
arrest, UPI collect, BP-ESCO bill, customs parcel, KBC lottery,
loan-APK, TRAI SIM-block, Aadhaar-PAN, plus genuine bank/Swiggy/Jio
messages for safe rows. Keep these strings for design QA; the real app
feeds rows from `NotificationListenerService` through the same shape.
