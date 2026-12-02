# CHAUKAS · MONUMENT/DITHER Design Kit  v1.0

The complete design knowledge for the **चौकस / CHAUKAS** scam-shield app
(offline scam detection for India, low-end Android) in one bundle —
**design only, no deployment code**. Built for handing to an
implementing agent: specs, tokens, fonts, engine, components, 36
rendered screens, and a single-file interactive spec.

---

## START HERE — reading order for the implementing agent

1. `01-SPEC/DESIGN_SPEC.md` — the law: philosophy, hard rules, tokens,
   engine rules, component laws, content laws.
2. `01-SPEC/tokens.json` + `01-SPEC/tokens.css` — the numbers. JSON is
   machine-readable; CSS is drop-in; `tokens.compose.kt` is the
   Jetpack Compose port.
3. `05-SCREENS-PNG/` — what every screen looks like, dark AND light.
   `montage-*.png` files give 9-at-a-time overviews.
4. `06-LIVE-SPEC/chaukas-ui-system.html` — open in any browser:
   all 18 screens, interactive, fonts embedded, both polarities.
   This is the ground truth for pixel QA.
5. `01-SPEC/SCREENS.md` — per-screen briefs (purpose / decision / watch).
6. `04-COMPONENTS/` + `04-COMPONENTS/COMPONENT_MAP.md` — reference
   implementation of atoms + all 18 screens (React/Tailwind).
7. `03-ENGINE/` — the Bayer dither engine + `PORTING.md` for
   Compose/RN targets.
8. `02-FONTS/` — the five families (OFL-1.1, ship-safe) + licenses.
9. `01-SPEC/SOURCES.md` — traceability: the six reference posts and
   which technique each contributed.

## Folder map

```
CHAUKAS-DESIGN-KIT/
├── README.md                  ← you are here
├── 01-SPEC/
│   ├── DESIGN_SPEC.md         the design language (the law)
│   ├── SCREENS.md             S01–S18 briefs
│   ├── tokens.json            machine-readable master tokens
│   ├── tokens.css             drop-in CSS variables + utilities
│   ├── tokens.compose.kt      Jetpack Compose port (M3 + signals)
│   └── SOURCES.md             reference DNA + links (no third-party images)
├── 02-FONTS/
│   ├── files/*.woff2          Inter, Space Grotesk, Noto Sans Devanagari,
│   │                          IBM Plex Mono, Instrument Serif
│   └── LICENSES.md            OFL-1.1 — safe to ship in the app
├── 03-ENGINE/
│   ├── dither.ts              Bayer 8×8 engine + 8 procedural scenes
│   ├── DitherCanvas.tsx       universal canvas component
│   └── PORTING.md             exact port guide (Compose / RN / Web)
├── 04-COMPONENTS/
│   ├── atoms.tsx              9 primitives (badge, pill, switch, term…)
│   ├── screens.tsx            all 18 screens + scam corpus + state
│   ├── app-ui.tsx             phone-frame app shell
│   ├── theme-provider.tsx     polarity provider (mounted gate)
│   ├── theme-toggle.tsx       signal-green switch
│   ├── terminal-block.tsx     terminal/status component
│   ├── quant-matrix.tsx       amber quant grid
│   ├── hero.tsx               monumental hero + scrim
│   ├── globals.css            brand-ground tokens + utilities
│   └── COMPONENT_MAP.md       what each file is + contracts
├── 05-SCREENS-PNG/
│   ├── s01…s18 × dark/light   36 renders of every screen
│   ├── montage-dark-S01-S09   overview sheets
│   ├── montage-light-S01-S09
│   ├── montage-dark-S10-S18
│   ├── montage-light-S10-S18
│   ├── montage-key-verdicts-both-polarities
│   └── showcase-*.png         foundations / specs / cover shots
└── 06-LIVE-SPEC/
    └── chaukas-ui-system.html single self-contained spec page
                                (fonts embedded, all screens, no network)
```

## The 20-second orientation

- **Look:** editorial hairline grid + Bayer-dither art. Zero blur, zero
  shadow, hard pixels.
- **Dark ground:** Obsidian `#0A0C11`. **Light ground:** Alabaster
  `#F6F4EF`. **Panic ground:** red collapse (S12 only).
- **Verdict language:** SAFE green · SUSPECT amber · CRITICAL red —
  badge + dot + hue, never hue alone.
- **Type:** IBM Plex Mono (machine truth) / Instrument Serif (human
  truth) / Inter (body) / Noto Sans Devanagari (हिन्दी).
- **Art:** temple, bloom, spiral, alarm (dithered) · orb, flow, voxels,
  mosaic (direct). All procedural, all theme-aware.

## Non-negotiables (agent must not "simplify" these away)

1. Real Bayer 8×8 ordered dithering — not CSS noise, not gradients.
2. Both polarities on every screen, tuned separately.
3. Mono-for-machine / serif-for-human type split.
4. One verdict colour per screen; panic ground only for S12.
5. Devanagari always in Noto Sans Devanagari.
6. `prefers-reduced-motion` support; art pauses offscreen; DPR ≤ 2.

## Version

`v1.0 · 2026-12 · Dual polarity · Compose-ready tokens`
Source language: MONUMENT/DITHER (six-reference synthesis).
