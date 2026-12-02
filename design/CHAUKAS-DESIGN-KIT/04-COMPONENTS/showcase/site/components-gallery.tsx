"use client";

import { DitherCanvas } from "@/components/canvas/dither-canvas";
import { Switch } from "@/components/ui/switch";
import { TerminalBlock } from "./terminal-block";
import { QuantMatrix } from "./quant-matrix";
import { ArrowUpRight } from "lucide-react";

export function ComponentsGallery() {
  return (
    <section id="components" className="scroll-mt-16 border-t py-24 sm:py-32" aria-label="Component gallery">
      <div className="mx-auto max-w-7xl px-4 sm:px-6">
        <div className="mb-14 flex flex-col gap-4 md:flex-row md:items-end md:justify-between">
          <div>
            <p className="mono-label mb-3 text-cobalt">03 — COMPONENTS</p>
            <h2 className="serif-display text-4xl sm:text-5xl md:text-6xl">
              The working <em className="text-cobalt">parts</em>
            </h2>
          </div>
          <p className="max-w-sm text-sm leading-relaxed text-muted-foreground">
            Pills, signals, terminals, inspector cards — every element is live
            and themed. Flip the ground and watch each one re-render.
          </p>
        </div>

        {/* Controls row */}
        <div className="mb-5 grid gap-5 lg:grid-cols-3">
          <div className="hairline flex flex-col justify-between gap-6 rounded-2xl bg-card p-6">
            <p className="mono-label text-muted-foreground">BUTTONS — FILLED / OUTLINE / GHOST</p>
            <div className="flex flex-wrap items-center gap-3">
              <button className="mono-label inline-flex h-11 items-center rounded-full bg-primary px-6 text-primary-foreground transition-transform hover:scale-[1.02] focus-visible:outline-2 focus-visible:outline-ring">
                VIEW MANIFESTO
              </button>
              <button className="mono-label hairline inline-flex h-11 items-center rounded-full bg-card px-6 transition-colors hover:bg-secondary focus-visible:outline-2 focus-visible:outline-ring">
                LAUNCH TERMINAL
              </button>
              <button className="mono-label inline-flex h-9 items-center gap-1.5 rounded-full border px-4 transition-colors hover:bg-secondary focus-visible:outline-2 focus-visible:outline-ring">
                EXPORT_REPORT <ArrowUpRight className="h-3 w-3" aria-hidden />
              </button>
              <button className="mono-label inline-flex h-9 items-center rounded-full bg-signal-red px-4 text-white transition-opacity hover:opacity-90 focus-visible:outline-2 focus-visible:outline-ring">
                PURGE_CACHE
              </button>
            </div>
          </div>

          <div className="hairline flex flex-col justify-between gap-6 rounded-2xl bg-card p-6">
            <p className="mono-label text-muted-foreground">SWITCH — SIGNAL GREEN, AS IN T5</p>
            <div className="flex items-center justify-between gap-4">
              <label htmlFor="smart-alerts" className="text-sm font-medium">Smart Alerts</label>
              <Switch
                id="smart-alerts"
                defaultChecked
                className="data-[state=checked]:bg-signal-green data-[state=unchecked]:bg-muted"
              />
            </div>
            <div className="flex items-center justify-between gap-4">
              <label htmlFor="strict-mode" className="text-sm font-medium">Strict Dither</label>
              <Switch id="strict-mode" className="data-[state=checked]:bg-cobalt data-[state=unchecked]:bg-muted" />
            </div>
          </div>

          <div className="hairline flex flex-col justify-between gap-4 rounded-2xl bg-card p-6">
            <p className="mono-label text-muted-foreground">TERMINAL — TYPED SIGNAL LINES</p>
            <TerminalBlock />
          </div>
        </div>

        {/* Inspector cards */}
        <div className="grid grid-cols-1 gap-5 md:grid-cols-2 xl:grid-cols-4">
          {/* Node Inspector — T2 */}
          <article className="hairline flex flex-col overflow-hidden rounded-2xl bg-card">
            <header className="flex items-center justify-between border-b p-4">
              <p className="mono-label font-semibold">NODE INSPECTOR</p>
              <span className="mono-label hairline rounded-full px-2.5 py-1 text-[9px] text-muted-foreground">NEURAL_MAPPING</span>
            </header>
            <div className="p-4">
              <p className="serif-display mb-3 text-xl leading-snug">
                Real-time cognitive processing, visualizing active pathways.
              </p>
              <DitherCanvas scene="orb" fps={30} className="mx-auto aspect-square w-full rounded-lg bg-background" ariaLabel="Rotating particle orb" />
              <p className="mono-label mt-3 text-signal-green">COGNITIVE ROUTING INITIALIZED</p>
              <p className="mt-1.5 text-[11px] leading-relaxed text-muted-foreground">
                Routing context across 18 gateways. Execution nodes and assembly matrix ready.
              </p>
            </div>
          </article>

          {/* System Architecture — T2 */}
          <article className="hairline flex flex-col overflow-hidden rounded-2xl bg-card">
            <header className="flex items-center justify-between border-b p-4">
              <p className="mono-label font-semibold">SYSTEM ARCHITECTURE</p>
              <span className="mono-label hairline rounded-full px-2.5 py-1 text-[9px] text-muted-foreground">EXPORT_REPORT</span>
            </header>
            <div className="relative">
              <DitherCanvas scene="bloom" fps={16} offscreenWidth={190} className="h-40 w-full" ariaLabel="Dithered bloom artwork" />
              <div className="absolute inset-x-4 bottom-3 rounded-lg border bg-card/90 p-2.5 backdrop-blur-sm">
                <p className="mono-label text-[9px] text-cobalt">ACTIVE ORCHESTRATION</p>
              </div>
            </div>
            <div className="flex flex-1 flex-col gap-3 p-4">
              <p className="text-sm leading-relaxed text-muted-foreground">
                Continuous monitoring of model execution and data access across all secure endpoints.
              </p>
              <TerminalBlock className="mt-auto" />
            </div>
          </article>

          {/* Quantizing the Cascade — T4 */}
          <article className="hairline flex flex-col overflow-hidden rounded-2xl bg-card">
            <header className="flex items-center justify-between border-b p-4">
              <p className="mono-label font-semibold">QUANTIZING THE CASCADE</p>
              <span className="mono-label hairline rounded-full px-2.5 py-1 text-[9px] text-muted-foreground">MATRIX_88</span>
            </header>
            <QuantMatrix className="h-44 w-full" />
            <div className="flex flex-1 flex-col gap-3 p-4">
              <p className="serif-display italic text-lg text-amber-signal">dx/dt = σ(y−x) · dz/dt = xy−βz</p>
              <p className="text-[11px] leading-relaxed text-muted-foreground">
                Organic market anomalies captured at inception, translated into discrete, executable matrices.
              </p>
              <button className="mono-label mt-auto inline-flex h-9 items-center gap-1.5 self-start rounded-full border px-4 transition-colors hover:bg-secondary">
                EXPAND <ArrowUpRight className="h-3 w-3" aria-hidden />
              </button>
            </div>
          </article>

          {/* Asymmetric Decryption — T6 */}
          <article className="hairline flex flex-col overflow-hidden rounded-2xl bg-card">
            <header className="flex items-center justify-between border-b p-4">
              <p className="mono-label font-semibold">ASYMMETRIC DECRYPTION</p>
              <span className="mono-label hairline rounded-full px-2.5 py-1 text-[9px] text-muted-foreground">RIPPLE_FX</span>
            </header>
            <DitherCanvas scene="spiral" fps={18} offscreenWidth={210} className="h-44 w-full" ariaLabel="Dithered concentric ripple" />
            <div className="flex flex-1 flex-col gap-3 p-4">
              <p className="serif-display text-lg">Waves resolve into keys.</p>
              <p className="text-[11px] leading-relaxed text-muted-foreground">
                Cipher state rendered as ordered dither — legible only at the threshold.
              </p>
              <button className="mono-label mt-auto inline-flex h-9 items-center gap-1.5 self-start rounded-full border px-4 transition-colors hover:bg-secondary">
                TRACE <ArrowUpRight className="h-3 w-3" aria-hidden />
              </button>
            </div>
          </article>
        </div>
      </div>
    </section>
  );
}
