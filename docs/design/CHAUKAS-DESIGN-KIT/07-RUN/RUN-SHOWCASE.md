# Run the real showcase locally

The kit contains the actual showcase source (`04-COMPONENTS/showcase/`).
To see it live — the fastest way to absorb the theme:

```bash
# 1. scaffold a Next.js + Tailwind v4 app (or copy the files into yours)
npm create next-app@latest showcase -- --ts --tailwind --app

# 2. copy the kit's design surface into src/
#    04-COMPONENTS/showcase/site/       → src/components/site/
#    04-COMPONENTS/showcase/canvas/     → src/components/canvas/
#    04-COMPONENTS/showcase/lib/        → src/lib/
#    04-COMPONENTS/showcase/app/layout.tsx, page.tsx, globals.css → src/app/
#    04-COMPONENTS/showcase/tailwind.config.ts → ./

# 3. install the three runtime deps the components use
npm i next-themes lucide-react

# 4. run
npm run dev
```

Notes:

- Fonts come from `next/font/google` (`layout.tsx`): Inter, IBM Plex
  Mono (400/500/600), Instrument Serif (400 + italic) — no font files
  needed at build time; the kit's woff2 files in `02-FONTS/files/` are
  for RN/Android packaging.
- The page renders sections in this order (see `page.tsx`): Hero →
  01 System → 02 Tokens → 03 Components → 04 Signals → 05 Editorial →
  06 The App (`<AppUI/>`) → 07 Source → Footer.
- The 18-screen app is `<AppUI/>` (`site/app/app-ui.tsx`) — interactive:
  grant the listener, arm the core, open verdicts, hold the panic lock.
  Both polarities flip live with the DARK/LIGHT toggle in the nav.
- Reference environment: Next.js 15 + React 19 + Tailwind v4.
  Node 20+.
