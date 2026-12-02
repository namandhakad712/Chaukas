# CHAUKAS · MONUMENT/DITHER Design Kit  v2.0

**The original, showcase-faithful bundle.** Everything here is the real
code and real renders of the MONUMENT/DITHER showcase — including
Section 06 "THE APP" (the 18-screen interactive Chaukas app). Built to
hand to an implementing agent working on the **React Native Android
app**: real source, real screenshots, tokens, fonts, engine — design
only, no deployment code.

---

## START HERE — reading order for the implementing agent

1. `01-SPEC/DESIGN_SPEC.md` — the law: philosophy, hard rules, grounds,
   engine rules, component laws, content laws.
2. `01-SPEC/tokens.json` — the numbers (machine-readable). Then:
   - `01-SPEC/tokens.react-native.ts` — **primary port for your RN app**
     (colors, typography, geometry, ramps, polarity hook).
   - `01-SPEC/tokens.css` — web mapping (as in the showcase).
   - `01-SPEC/tokens.compose.kt` — only if a surface ships native Compose.
3. `05-SCREENS-PNG/` — **the real showcase screens**, all 18 in both
   polarities (`s01…s18-dark/light.png`), plus two wide shots of the
   stage (`app-section-*.png`) and system-section overviews
   (`showcase-*.png`).
4. `04-COMPONENTS/app-ui/` — the actual 18-screen app source
   (`atoms.tsx`, `screens.tsx`, `app-ui.tsx`, `theme-provider.tsx`).
5. `04-COMPONENTS/showcase/` — the entire showcase source. This is the
   "taste" folder: hero, tokens section, component gallery, signals
   quadriptych, editorial landing, footer — every component your agent
   can learn the theme from. Map in `04-COMPONENTS/COMPONENT_MAP.md`.
6. `03-ENGINE/` — the Bayer 8×8 dither engine + `PORTING.md` (exact
   Compose and **React Native/Skia** port guides).
7. `01-SPEC/SCREENS.md` — per-screen briefs (purpose / decision / watch).
8. `02-FONTS/` — the four families (OFL-1.1, ship-safe) + licenses.
9. `01-SPEC/SOURCES.md` — traceability: six reference posts and the
   technique each contributed (links only, no third-party images).

## Folder map

```
CHAUKAS-DESIGN-KIT/
├── README.md                  ← you are here
├── 01-SPEC/
│   ├── DESIGN_SPEC.md         the design language (the law)
│   ├── SCREENS.md             S01–S18 briefs
│   ├── tokens.json            machine-readable master tokens
│   ├── tokens.react-native.ts RN theme file (primary target)
│   ├── tokens.css             drop-in web CSS variables + utilities
│   ├── tokens.compose.kt      native Compose port (secondary)
│   └── SOURCES.md             reference DNA + links (no third-party images)
├── 02-FONTS/
│   ├── files/*.woff2          Inter, Space Grotesk, Noto Sans Devanagari,
│   │                          IBM Plex Mono, Instrument Serif
│   └── LICENSES.md            OFL-1.1 — safe to ship in the app
├── 03-ENGINE/
│   ├── dither.ts              Bayer 8×8 engine + 8 procedural scenes
│   ├── DitherCanvas.tsx       universal canvas component
│   └── PORTING.md             exact port guide (RN/Skia + Compose + Web)
├── 04-COMPONENTS/
│   ├── COMPONENT_MAP.md       full file map + contracts
│   ├── app-ui/                the 18-screen app source (atoms/screens/app-ui/provider)
│   └── showcase/              full showcase source (hero, gallery, signals,
│                              editorial, engine, globals.css, layout, page)
├── 05-SCREENS-PNG/
│   ├── s01…s18-dark/light.png 36 renders of the REAL showcase screens
│   ├── app-section-dark/light wide shots of the Section 06 stage
│   └── showcase-*.png         system/tokens/spec overview shots
└── 07-RUN/
    └── RUN-SHOWCASE.md        how to run the real showcase locally
```

## The 20-second orientation

- **Look:** editorial hairline grid + Bayer-dither art. Zero blur, zero
  shadow, hard pixels, monumental scale contrast.
- **Dark ground:** `#06070C` monumental night (default). **Light
  ground:** `#F2F1EC` editorial paper. Red threat styling rides the
  engine's alarm ramp — there is no separate red ground.
- **Verdict language:** SAFE `signal-green` · SUSPECT `amber-signal` ·
  CRITICAL `signal-red` — badge + dot + hue, never hue alone.
- **Type:** IBM Plex Mono (machine truth) / Instrument Serif (human
  truth) / Inter (body) / Noto Sans Devanagari (हिन्दी).
- **Art:** temple, bloom, spiral, alarm (dithered) · orb, flow, voxels,
  mosaic (direct). All procedural, all theme-aware, all in `dither.ts`.

## Non-negotiables (the agent must not "simplify" these away)

1. Real Bayer 8×8 ordered dithering — not CSS noise, not gradients.
2. Both polarities on every screen, tuned separately.
3. Mono-for-machine / serif-for-human type split.
4. One verdict colour per screen; red threat styling via alarm ramp.
5. Devanagari always in Noto Sans Devanagari.
6. `prefers-reduced-motion` support; art pauses offscreen; DPR ≤ 2.

## Version

`v2.0 · 2026-12 · Original showcase source bundle · RN-ready`
Synthesised from six reference posts — see `01-SPEC/SOURCES.md`.
