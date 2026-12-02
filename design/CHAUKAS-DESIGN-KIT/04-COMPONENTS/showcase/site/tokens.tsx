"use client";

import * as React from "react";
import { useTheme } from "next-themes";

interface Swatch {
  varName: string;
  label: string;
  light: string;
  dark: string;
}

const CORE: Swatch[] = [
  { varName: "--cobalt", label: "COBALT", light: "#2b3fff", dark: "#3a4eff" },
  { varName: "--cobalt-bright", label: "COBALT BRIGHT", light: "#5560ff", dark: "#6b7bff" },
  { varName: "--periwinkle", label: "PERIWINKLE", light: "#8e9af7", dark: "#a6b0fa" },
  { varName: "--indigo-deep", label: "INDIGO DEEP", light: "#131a3a", dark: "#10173c" },
  { varName: "--amber-signal", label: "AMBER SIGNAL", light: "#b97e1f", dark: "#d9a441" },
];

const STATUS: Swatch[] = [
  { varName: "--signal-green", label: "GREEN / OK", light: "#0e9f5d", dark: "#4ade80" },
  { varName: "--signal-red", label: "RED / ALERT", light: "#d6214f", dark: "#ff5470" },
  { varName: "--background", label: "GROUND", light: "#f2f1ec", dark: "#06070c" },
  { varName: "--card", label: "CARD", light: "#fbfaf7", dark: "#0c0e16" },
  { varName: "--foreground", label: "INK", light: "#101018", dark: "#e9e7de" },
];

function SwatchRow({ title, items }: { title: string; items: Swatch[] }) {
  return (
    <div>
      <p className="mono-label mb-3 text-muted-foreground">{title}</p>
      <div className="grid grid-cols-2 gap-2.5 sm:grid-cols-3 lg:grid-cols-5">
        {items.map((s) => (
          <div key={s.varName} className="hairline overflow-hidden rounded-xl bg-card">
            <div className="h-16 w-full" style={{ background: `var(${s.varName})` }} aria-hidden />
            <div className="p-2.5">
              <p className="mono-label text-[9px] font-semibold">{s.label}</p>
              <p className="mono-label mt-1 text-[9px] text-muted-foreground">
                {s.light.toUpperCase()} / {s.dark.toUpperCase()}
              </p>
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}

export function Tokens() {
  const { resolvedTheme } = useTheme();
  const [mounted, setMounted] = React.useState(false);
  React.useEffect(() => setMounted(true), []);
  const isDark = mounted && resolvedTheme === "dark";

  return (
    <section id="tokens" className="scroll-mt-16 border-t py-24 sm:py-32" aria-label="Design tokens">
      <div className="mx-auto max-w-7xl px-4 sm:px-6">
        <div className="mb-14 flex flex-col gap-4 md:flex-row md:items-end md:justify-between">
          <div>
            <p className="mono-label mb-3 text-cobalt">02 — TOKENS</p>
            <h2 className="serif-display text-4xl sm:text-5xl md:text-6xl">
              One system, <em className="text-cobalt">two grounds</em>
            </h2>
          </div>
          <p className="mono-label text-muted-foreground">
            SHOWING:{" "}
            {mounted
              ? isDark
                ? "DARK GROUND (T1/T4)"
                : "LIGHT GROUND (T2/T5)"
              : "DARK / LIGHT GROUND"}{" "}
            — TOGGLE THE THEME
          </p>
        </div>

        <div className="flex flex-col gap-10">
          <SwatchRow title="BRAND RAMPS" items={CORE} />
          <SwatchRow title="GROUND & SIGNAL" items={STATUS} />

          {/* Typography scale */}
          <div>
            <p className="mono-label mb-3 text-muted-foreground">TYPE SCALE — SERIF VOICE × MONO VOICE</p>
            <div className="hairline divide-y overflow-hidden rounded-2xl bg-card">
              {[
                { name: "DISPLAY / SERIF", demo: "Monumentalism", cls: "serif-display text-6xl sm:text-7xl", spec: "INSTRUMENT SERIF 400 · TRACKING −0.02EM" },
                { name: "HEADLINE / SERIF", demo: "Quantize the cascade", cls: "serif-display text-4xl italic", spec: "INSTRUMENT SERIF ITALIC · 36PX" },
                { name: "BODY / SANS", demo: "Systemic volatility begins as microscopic perturbation, captured at inception.", cls: "text-base", spec: "INTER 400 · 16PX / 1.6" },
                { name: "LABEL / MONO", demo: "EXPORT_REPORT · NEURAL_MAPPING", cls: "mono-label text-xs font-medium", spec: "IBM PLEX MONO 500 · 11PX · TRACKING 0.14EM" },
              ].map((row) => (
                <div key={row.name} className="flex flex-col gap-2 p-5 sm:flex-row sm:items-center sm:justify-between">
                  <div className="min-w-0">
                    <p className={`truncate ${row.cls}`}>{row.demo}</p>
                  </div>
                  <div className="shrink-0 sm:text-right">
                    <p className="mono-label text-[9px] text-cobalt">{row.name}</p>
                    <p className="mono-label mt-1 text-[9px] text-muted-foreground">{row.spec}</p>
                  </div>
                </div>
              ))}
            </div>
          </div>

          {/* Geometry tokens */}
          <div>
            <p className="mono-label mb-3 text-muted-foreground">GEOMETRY — RADIUS, HAIRLINE, SURFACE</p>
            <div className="grid grid-cols-2 gap-2.5 sm:grid-cols-4">
              {[
                { label: "RADIUS SM", cls: "rounded-md" },
                { label: "RADIUS MD", cls: "rounded-lg" },
                { label: "RADIUS XL", cls: "rounded-2xl" },
                { label: "PILL / FULL", cls: "rounded-full" },
              ].map((g) => (
                <div key={g.label} className="hairline flex flex-col items-center gap-3 rounded-2xl bg-card p-4">
                  <div className={`h-12 w-full border-2 border-cobalt bg-secondary ${g.cls}`} aria-hidden />
                  <p className="mono-label text-[9px] text-muted-foreground">{g.label}</p>
                </div>
              ))}
            </div>
          </div>
        </div>
      </div>
    </section>
  );
}
