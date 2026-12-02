"use client";

import { DitherCanvas } from "@/components/canvas/dither-canvas";
import { ArrowUpRight } from "lucide-react";

const SIGNALS = [
  {
    id: "flow" as const,
    title: "Neural Vectoring",
    body: "Amber particle streams trace chaotic market vectors into ordered momentum. Dark-ground card, trails persist at 6% decay.",
    author: "A. JENTIC · ATOM",
    dark: true,
    fps: 30,
  },
  {
    id: "voxels" as const,
    title: "Cognitive Node Clustering",
    body: "Green, orange and pink voxel blocks assemble and disperse around gaussian attractors — clustering as a living texture.",
    author: "MEGAM CLUSTER",
    dark: false,
    fps: 20,
  },
  {
    id: "mosaic" as const,
    title: "Volumetric Data Mapping",
    body: "A treemap of shimmering cells. Density encodes volume; the shimmer is a heartbeat — data that breathes.",
    author: "DEWEY SIMONS",
    dark: false,
    fps: 14,
  },
  {
    id: "spiral" as const,
    title: "Asymmetric Decryption",
    body: "Concentric dithered ripples collapse into a core. The pattern is the key: legible only where the threshold resolves it.",
    author: "SILICA MONO",
    dark: false,
    fps: 18,
  },
];

export function Signals() {
  return (
    <section id="signals" className="scroll-mt-16 border-t py-24 sm:py-32" aria-label="Signals — data visualisation quartet">
      <div className="mx-auto max-w-7xl px-4 sm:px-6">
        <div className="mb-14 flex flex-col gap-4 md:flex-row md:items-end md:justify-between">
          <div>
            <p className="mono-label mb-3 text-cobalt">04 — SIGNALS</p>
            <h2 className="serif-display text-4xl sm:text-5xl md:text-6xl">
              Data, rendered as <em className="text-cobalt">texture</em>
            </h2>
          </div>
          <p className="max-w-sm text-sm leading-relaxed text-muted-foreground">
            The T6 animation quartet, rebuilt as a responsive card system —
            dark and light grounds intentionally mixed side by side, as in the
            original post.
          </p>
        </div>

        <div className="grid grid-cols-1 gap-5 sm:grid-cols-2 xl:grid-cols-4">
          {SIGNALS.map((s) => (
            <article
              key={s.id}
              className={`group overflow-hidden rounded-2xl border ${
                s.dark
                  ? "border-white/10 bg-[#0c0e16] text-[#e9e7de]"
                  : "border-border bg-card"
              }`}
            >
              <DitherCanvas
                scene={s.id}
                fps={s.fps}
                offscreenWidth={220}
                className="aspect-[4/5] w-full"
                ariaLabel={`${s.title} animation`}
              />
              <div className="flex flex-col gap-3 p-5">
                <h3 className="serif-display text-2xl">{s.title}</h3>
                <p className={`text-[13px] leading-relaxed ${s.dark ? "text-[#e9e7de]/60" : "text-muted-foreground"}`}>
                  {s.body}
                </p>
                <div className={`mt-2 flex items-center justify-between border-t pt-3 ${s.dark ? "border-white/10" : "border-border"}`}>
                  <span className={`mono-label text-[9px] ${s.dark ? "text-[#e9e7de]/50" : "text-muted-foreground"}`}>
                    {s.author}
                  </span>
                  <button
                    aria-label={`Expand ${s.title}`}
                    className={`inline-flex h-8 w-8 items-center justify-center rounded-full border transition-colors ${
                      s.dark
                        ? "border-white/20 text-[#e9e7de] hover:bg-white/10"
                        : "border-border hover:bg-secondary"
                    } focus-visible:outline-2 focus-visible:outline-ring`}
                  >
                    <ArrowUpRight className="h-3.5 w-3.5" aria-hidden />
                  </button>
                </div>
              </div>
            </article>
          ))}
        </div>
      </div>
    </section>
  );
}
