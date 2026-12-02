"use client";

import { DitherCanvas } from "@/components/canvas/dither-canvas";
import { ArrowDown } from "lucide-react";

const TICKER = [
  "COBALT DITHER MONUMENTALISM",
  "BAYER 8×8 ORDERED DITHER",
  "SERIF × MONO DUALITY",
  "ORGANIC | QUANTIZED",
  "TINY HUMANS / GIANT TEMPLES",
  "SIGNALS OVER SURFACES",
];

export function Hero() {
  return (
    <section id="top" className="relative flex min-h-[100svh] flex-col overflow-hidden" aria-label="Introduction">
      {/* Dithered monumental temple — live scene */}
      <DitherCanvas
        scene="temple"
        fps={24}
        offscreenWidth={340}
        className="absolute inset-0 -z-10"
        ariaLabel="Dithered monumental temple in cobalt, a tiny human walking past for scale"
      />
      {/* Readability scrims */}
      <div className="pointer-events-none absolute inset-x-0 top-0 -z-10 h-40 bg-gradient-to-b from-background/95 via-background/60 to-transparent" aria-hidden />
      <div className="pointer-events-none absolute inset-x-0 bottom-0 -z-10 h-64 bg-gradient-to-t from-background via-background/70 to-transparent" aria-hidden />
      <div className="pointer-events-none absolute inset-y-24 left-0 -z-10 w-full bg-gradient-to-r from-background/85 via-background/45 to-transparent md:w-3/4" aria-hidden />

      <div className="mx-auto flex w-full max-w-7xl flex-1 flex-col justify-end px-4 pb-16 pt-32 sm:px-6">
        <p className="mono-label mb-6 text-foreground/85">
          A DESIGN SYSTEM RECONSTRUCTED FROM SIX POSTS · DEC 2026
        </p>
        <h1 className="serif-display max-w-5xl text-[13.5vw] leading-[0.9] sm:text-7xl md:text-8xl lg:text-[7.5rem]">
          Cobalt <em className="text-cobalt not-italic md:italic">Dither</em>
          <br />
          Monumentalism
        </h1>
        <div className="mt-8 flex flex-col gap-6 md:flex-row md:items-end md:justify-between">
          <p className="max-w-md text-sm leading-relaxed text-muted-foreground sm:text-base">
            Gradients rebuilt from ordered dots. Type paired like scripture and
            terminal output. Scale pushed until a human is a pixel. This is the
            whole system — UI, UX, motion, and both light and dark grounds.
          </p>
          <div className="flex items-center gap-3">
            <a
              href="#system"
              className="mono-label inline-flex h-11 items-center gap-2 rounded-full bg-primary px-6 text-primary-foreground transition-transform hover:scale-[1.02]"
            >
              ENTER THE SYSTEM <ArrowDown className="h-3.5 w-3.5" aria-hidden />
            </a>
            <a
              href="#source"
              className="mono-label hairline inline-flex h-11 items-center rounded-full bg-card px-6 transition-colors hover:bg-secondary"
            >
              SEE THE POSTS
            </a>
          </div>
        </div>
      </div>

      {/* Mono ticker */}
      <div className="relative border-t bg-background/70 backdrop-blur-sm">
        <div className="flex overflow-hidden py-3" aria-hidden>
          <div className="animate-ticker flex shrink-0 items-center gap-10 pr-10">
            {[...TICKER, ...TICKER].map((tk, i) => (
              <span key={i} className="mono-label flex items-center gap-10 text-muted-foreground">
                {tk} <span className="text-cobalt">◆</span>
              </span>
            ))}
          </div>
        </div>
      </div>
    </section>
  );
}
