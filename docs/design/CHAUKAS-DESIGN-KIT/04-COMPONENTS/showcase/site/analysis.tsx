"use client";

import { DitherCanvas } from "@/components/canvas/dither-canvas";
import { QuantMatrix } from "./quant-matrix";

interface Principle {
  idx: string;
  title: string;
  body: string;
  source: string;
  visual: React.ReactNode;
}

const RAMP_SWATCH = [
  { hex: "#06070c", name: "INK" },
  { hex: "#131a3a", name: "INDIGO DEEP" },
  { hex: "#1b2a7a", name: "ULTRAMARINE" },
  { hex: "#2b3fff", name: "COBALT" },
  { hex: "#6b7bff", name: "AZURE" },
  { hex: "#a6b0fa", name: "PERIWINKLE" },
  { hex: "#f2f1ec", name: "BONE" },
];

const PRINCIPLES: Principle[] = [
  {
    idx: "P.01",
    title: "Monumental Scale",
    body:
      "Classical mass against tiny humans. In UI: 7rem serif heroes above 0.6875rem mono labels — the same drama, expressed as type contrast.",
    source: "T1 · @GabeTognon · 3.7K likes",
    visual: <DitherCanvas scene="temple" fps={20} offscreenWidth={240} className="h-44 w-full rounded-lg" />,
  },
  {
    idx: "P.02",
    title: "One Hue, Many Dots",
    body:
      "No full-color imagery. A single cobalt ramp, seven steps, every gradient dithered between steps — depth without hue shift.",
    source: "T1 · T2 · T5 · @praveenisomer",
    visual: (
      <div className="flex min-h-44 flex-wrap items-end gap-1.5 rounded-lg bg-card p-4" aria-label="Cobalt luminance ramp swatches">
        {RAMP_SWATCH.map((s) => (
          <div key={s.hex} className="flex min-w-[64px] flex-1 flex-col items-center gap-2">
            <div
              className="h-24 w-full rounded-sm border"
              style={{ backgroundColor: s.hex, borderColor: "var(--border)" }}
            />
            <span className="mono-label text-[8px] tracking-[0.08em] text-muted-foreground">{s.name}</span>
          </div>
        ))}
      </div>
    ),
  },
  {
    idx: "P.03",
    title: "Dither as Ambient Light",
    body:
      "Enterprise dashboards don't need flat grays. A dithered bloom breathes behind cards on bone-white ground — the interface glows without gradients.",
    source: "T2 · @praveenisomer · brain waves",
    visual: (
      <div className="relative h-44 w-full overflow-hidden rounded-lg bg-background">
        <DitherCanvas scene="bloom" fps={18} offscreenWidth={200} className="absolute inset-0" />
        <div className="absolute inset-x-4 top-4 rounded-lg border bg-card/90 p-3 backdrop-blur-sm">
          <p className="mono-label mb-1 text-muted-foreground">SYSTEM ARCHITECTURE</p>
          <p className="text-[11px] leading-snug">Active orchestration across secure enterprise endpoints.</p>
        </div>
      </div>
    ),
  },
  {
    idx: "P.04",
    title: "Serif × Mono Duality",
    body:
      "Instrument-serif headlines read editorial; IBM Plex Mono carries labels, buttons, statuses. Two voices — poetry and machinery — never mixed.",
    source: "T2 · T5 · @praveenisomer",
    visual: (
      <div className="flex h-44 flex-col justify-center gap-3 rounded-lg border bg-card p-4">
        <p className="serif-display text-3xl leading-tight">
          The market moves <em className="text-cobalt">long before</em> the news.
        </p>
        <p className="mono-label text-signal-green">[ COGNITIVE ROUTING CHANNELS INITIALIZED ]</p>
        <p className="mono-label text-muted-foreground">FONT.SERIF=400 · FONT.MONO=500 · TRACKING 0.14EM</p>
      </div>
    ),
  },
  {
    idx: "P.05",
    title: "Organic | Quantized",
    body:
      "A moth: one wing photographic, one wing numbered amber cells. Every surface declares whether it is chaos or matrix — duality as brand.",
    source: "T4 · @praveenisomer · fintech identity",
    visual: (
      <div className="grid h-44 grid-cols-2 overflow-hidden rounded-lg border">
        <div className="dither-noise relative bg-[#0c1512]">
          <div className="absolute inset-0 flex items-center justify-center">
            <span className="serif-display text-5xl italic text-[#d9a441]">φ</span>
          </div>
          <p className="serif-display absolute bottom-2 left-3 text-sm italic text-[#e9e7de]/80">
            dx/dt = σ(y−x)
          </p>
        </div>
        <QuantMatrix compact />
      </div>
    ),
  },
  {
    idx: "P.06",
    title: "Living Signals",
    body:
      "Data-visualisation rendered as texture — flow fields, voxel clusters, mosaic treemaps, dithered ripples — all animating at 60fps on canvas.",
    source: "T6 · @praveenisomer · animation collection",
    visual: (
      <div className="grid h-44 grid-cols-4 gap-1.5 overflow-hidden rounded-lg">
        <DitherCanvas scene="flow" fps={24} className="h-full rounded-md border" ariaLabel="Amber flow field" />
        <DitherCanvas scene="voxels" fps={18} className="h-full rounded-md border" ariaLabel="Colored voxel clusters" />
        <DitherCanvas scene="mosaic" fps={14} className="h-full rounded-md border" ariaLabel="Green data mosaic" />
        <DitherCanvas scene="spiral" fps={16} offscreenWidth={110} className="h-full rounded-md border" ariaLabel="Dithered ripple spiral" />
      </div>
    ),
  },
];

export function Analysis() {
  return (
    <section id="system" className="scroll-mt-16 py-24 sm:py-32" aria-label="Design principles">
      <div className="mx-auto max-w-7xl px-4 sm:px-6">
        <div className="mb-14 flex flex-col gap-4 md:flex-row md:items-end md:justify-between">
          <div>
            <p className="mono-label mb-3 text-cobalt">01 — SYSTEM</p>
            <h2 className="serif-display text-4xl sm:text-5xl md:text-6xl">
              Six laws, extracted from <em className="text-cobalt">pixels</em>
            </h2>
          </div>
          <p className="max-w-sm text-sm leading-relaxed text-muted-foreground">
            Every frame of every post was inspected. These are the repeatable
            laws behind the vibes — the actual design system underneath.
          </p>
        </div>
        <div className="grid grid-cols-1 gap-5 md:grid-cols-2 xl:grid-cols-3">
          {PRINCIPLES.map((p) => (
            <article
              key={p.idx}
              className="hairline group flex flex-col gap-4 rounded-2xl bg-card p-5 transition-colors hover:bg-secondary/60"
            >
              <div className="flex items-center justify-between">
                <span className="mono-label text-cobalt">{p.idx}</span>
                <span className="mono-label text-[9px] text-muted-foreground">{p.source}</span>
              </div>
              {p.visual}
              <div>
                <h3 className="serif-display mb-2 text-2xl">{p.title}</h3>
                <p className="text-sm leading-relaxed text-muted-foreground">{p.body}</p>
              </div>
            </article>
          ))}
        </div>
      </div>
    </section>
  );
}
