// ============================================================
// MONUMENT/DITHER · React Native theme — for the Chaukas Android app
// Exact values from the showcase globals.css. Use with a tiny
// polarity hook (usePolarity) and pass to components as props.
// Rules preserved: 0 blur/0 shadow (except the stage-level phone
// ambient), hairline strokes, one verdict colour per screen.
// ============================================================
import React from "react";

export type Polarity = "dark" | "light";

// ---------- Grounds ----------
export const Ground = {
  light: {
    background: "#f2f1ec",
    foreground: "#101018",
    card: "#fbfaf7",
    secondary: "#e8e6df",
    mutedForeground: "#5c5f70",
    border: "rgba(16,16,24,0.14)",
    input: "rgba(16,16,24,0.16)",
    ring: "#2b3fff",
    primary: "#101018",
    primaryForeground: "#fbfaf7",
    destructive: "#d6214f",
  },
  dark: {
    background: "#06070c",
    foreground: "#e9e7de",
    card: "#0c0e16",
    secondary: "#14161f",
    mutedForeground: "#8b8fa3",
    border: "rgba(233,231,222,0.12)",
    input: "rgba(233,231,222,0.14)",
    ring: "#6b7bff",
    primary: "#e9e7de",
    primaryForeground: "#06070c",
    destructive: "#ff5470",
  },
} as const;

// ---------- Brand palette (same in both grounds unless noted) ----------
export const Brand = {
  cobalt: { light: "#2b3fff", dark: "#3a4eff" },
  cobaltBright: { light: "#5560ff", dark: "#6b7bff" },
  periwinkle: { light: "#8e9af7", dark: "#a6b0fa" },
  indigoDeep: { light: "#131a3a", dark: "#10173c" },
  amberSignal: { light: "#b97e1f", dark: "#d9a441" },
  signalGreen: { light: "#0e9f5d", dark: "#4ade80" },
  signalRed: { light: "#d6214f", dark: "#ff5470" },
} as const;

// ---------- Dither ramps (dark→light order, ever) ----------
export const Ramps = {
  temple: {
    light: ["#131a3a", "#1b2a7a", "#2b3fff", "#5560ff", "#8e9af7", "#b9bff2", "#f2f1ec"],
    dark: ["#06070c", "#10173c", "#1b2a7a", "#2b3fff", "#6b7bff", "#a6b0fa", "#e9e7de"],
  },
  bloom: {
    light: ["#2b3fff", "#5560ff", "#8e9af7", "#c7cdfb", "#e3e6fb", "#fbfaf7"],
    dark: ["#06070c", "#131a3a", "#1b2a7a", "#2b3fff", "#6b7bff", "#a6b0fa", "#e9e7de"],
  },
  spiral: {
    light: ["#2b3fff", "#5560ff", "#8e9af7", "#c7cdfb", "#e3e6fb", "#ffffff"],
    dark: ["#0c0e16", "#131a3a", "#1b2a7a", "#2b3fff", "#6b7bff", "#a6b0fa"],
  },
  alarm: {
    light: ["#6e0f24", "#b8163c", "#d6214f", "#ff7d97", "#ffd4dc", "#fff4f5"],
    dark: ["#160409", "#4a0a16", "#8f1027", "#d6214f", "#ff5470", "#ffc2cd"],
  },
} as const;

// ---------- Typography ----------
export const Type = {
  families: {
    display: "InstrumentSerif",     // load via expo-font (OFL, in 02-FONTS)
    mono: "IBMPlexMono",
    body: "Inter",
    devanagari: "NotoSansDevanagari",
  },
  kicker: { fontFamily: "IBMPlexMono", fontSize: 11, textTransform: "uppercase", letterSpacing: 0.14 * 11, fontWeight: "500" },
  display: { fontFamily: "InstrumentSerif", letterSpacing: -0.02 * 26, fontSize: 26, lineHeight: 27 }, // -0.02em
  hero: { fontFamily: "InstrumentSerif", fontSize: 44, lineHeight: 46, letterSpacing: -0.02 * 44 },
  body: { fontFamily: "Inter", fontSize: 11, lineHeight: 17.6 },
  terminal: { fontFamily: "IBMPlexMono", fontSize: 9.5, lineHeight: 17 },
  microChip: { fontFamily: "IBMPlexMono", fontSize: 8, textTransform: "uppercase", letterSpacing: 0.14 * 8 },
} as const;

// ---------- Geometry ----------
export const Geo = {
  radius: { card: 12, terminal: 8, pill: 999 },
  hairlineWidth: 1,
  screenPadding: 20,
  gutter: 12,
  tabHeight: 48,
  pillHeight: 44,
  pillSmallHeight: 32,
  switchTrack: { width: 36, height: 20 },
  switchThumb: 14,
  minTap: 44,
  phone: { width: 390, height: 844, corner: 41.6 }, // 2.6rem
} as const;

// ---------- Motion constants ----------
export const Motion = {
  caretBlinkMs: 1000,      // step-end, 50% off
  pulseDotMs: 2200,
  tickerMs: 36000,
  holdFillMs: 2000,        // panic dismiss hold
  quantRerollMs: 1400,
  ditherFps: 24,
} as const;

// ---------- Polarity hook ----------
const Ctx = React.createContext<Polarity>("dark");
export const PolarityProvider = Ctx.Provider;
export const usePolarity = (): Polarity => React.useContext(Ctx);

/** Convenience: full themed token bundle. */
export function useTheme() {
  const p = usePolarity();
  return {
    polarity: p,
    ground: Ground[p],
    cobalt: Brand.cobalt[p],
    cobaltBright: Brand.cobaltBright[p],
    periwinkle: Brand.periwinkle[p],
    indigoDeep: Brand.indigoDeep[p],
    amberSignal: Brand.amberSignal[p],
    signalGreen: Brand.signalGreen[p],
    signalRed: Brand.signalRed[p],
    ramp: (name: keyof typeof Ramps) => Ramps[name][p],
    type: Type,
    geo: Geo,
    motion: Motion,
  };
}

/*
  RN notes (see 03-ENGINE/PORTING.md for the engine):
  - Text: RN letterSpacing is in px (em × fontSize) — pre-computed above.
  - textTransform works on RN Text; or uppercase strings directly.
  - Hairline: borderWidth: 1 (RN scales with dp; use PixelRatio.roundToNearestPixel(0.5) for sub-dp if needed).
  - DitherCanvas: port with react-native-skia — offscreen Skia surface ≤300px,
    FilterQuality.None upscale, fps ≤ 24, pause when unfocused.
  - Noto Sans Devanagari: register both weights with expo-font; wrap Hindi
    strings so fontFamily resolves to it (RN does NOT do per-glyph fallback
    like web — pick the family explicitly for Devanagari segments).
*/
