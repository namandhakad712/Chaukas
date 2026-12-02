"use client";

import { DitherCanvas } from "@/components/canvas/dither-canvas";
import { Switch } from "@/components/ui/switch";

const COLUMNS = [
  {
    h: "Stop trading noise, start trading signal",
    p: "Deploy trading shells. Build agentic workflows that compress the distance between sensing a perturbation and pricing it.",
  },
  {
    h: "Explore the industry, standard to mere ideas",
    p: "Push the industry standards 10 seconds deep. Our proprietary agent network reformats your view of the market.",
  },
  {
    h: "Our proprietary agents pore for you accumulation",
    p: "Fusing prices to memory leverage, the super cycle for decision ops. Digital precision over the public financial surface.",
  },
  {
    h: "\"See what triggers\" that moves the market",
    p: "You are there. Analysis head-start. It gives you compounding advantage before the newsroom even knows the headline.",
  },
];

export function Editorial() {
  return (
    <section id="editorial" className="scroll-mt-16 border-t py-24 sm:py-32" aria-label="Editorial layout">
      <div className="mx-auto max-w-7xl px-4 sm:px-6">
        <p className="mono-label mb-3 text-cobalt">05 — EDITORIAL</p>
        <h2 className="serif-display mb-10 text-4xl sm:text-5xl md:text-6xl">
          The landing, <em className="text-cobalt">composed</em>
        </h2>

        {/* Bloom banner */}
        <div className="hairline relative overflow-hidden rounded-2xl bg-card">
          <DitherCanvas
            scene="bloom"
            fps={20}
            offscreenWidth={300}
            className="h-[300px] w-full sm:h-[380px]"
            ariaLabel="Giant dithered orchid bloom bleeding off the canvas"
          />
          <div className="absolute inset-x-4 bottom-4 flex flex-wrap items-center justify-between gap-3">
            <div className="flex flex-wrap gap-2.5">
              <button className="mono-label inline-flex h-10 items-center rounded-full bg-primary px-5 text-primary-foreground transition-transform hover:scale-[1.02]">
                VIEW MANIFESTO
              </button>
              <button className="mono-label hairline inline-flex h-10 items-center rounded-full bg-card px-5 transition-colors hover:bg-secondary">
                LAUNCH TERMINAL
              </button>
            </div>
            <div className="flex items-center gap-2.5 rounded-full bg-card/85 px-4 py-2 backdrop-blur-sm">
              <Switch
                id="ed-alerts"
                defaultChecked
                aria-label="Smart alerts"
                className="data-[state=checked]:bg-signal-green data-[state=unchecked]:bg-muted"
              />
              <label htmlFor="ed-alerts" className="mono-label text-muted-foreground">SMART ALERTS</label>
            </div>
          </div>
        </div>

        {/* Headline + dot grid */}
        <div className="mt-10 grid gap-8 lg:grid-cols-[1.4fr_1fr]">
          <h3 className="serif-display max-w-2xl text-3xl leading-tight sm:text-4xl md:text-5xl">
            See the market move <em className="text-cobalt">long before</em> it
            becomes breaking news.
          </h3>
          <div
            className="hairline relative min-h-40 overflow-hidden rounded-2xl bg-card p-4"
            role="img"
            aria-label="Dot matrix chart placeholder"
          >
            <div
              className="absolute inset-4 opacity-60"
              style={{
                backgroundImage:
                  "radial-gradient(color-mix(in oklab, var(--cobalt) 55%, transparent) 1px, transparent 1px)",
                backgroundSize: "7px 7px",
              }}
              aria-hidden
            />
            <div className="absolute inset-x-4 bottom-4">
              <div className="h-8 w-2/3 rounded-sm bg-cobalt/20" aria-hidden />
              <div className="mt-1.5 h-5 w-1/3 rounded-sm bg-cobalt/35" aria-hidden />
            </div>
            <p className="mono-label absolute left-4 top-4 text-[9px] text-muted-foreground">SIGNAL_DENSITY.MATRIX</p>
          </div>
        </div>

        {/* Four-column manifesto */}
        <div className="mt-10 grid gap-8 border-t pt-10 sm:grid-cols-2 lg:grid-cols-4">
          {COLUMNS.map((c, i) => (
            <div key={i} className="flex flex-col gap-3">
              <span className="mono-label text-[9px] text-cobalt">0{i + 1}</span>
              <h4 className="text-sm font-semibold leading-snug">{c.h}</h4>
              <p className="text-[13px] leading-relaxed text-muted-foreground">{c.p}</p>
            </div>
          ))}
        </div>
      </div>
    </section>
  );
}
