"use client";

import * as React from "react";

interface Post {
  id: string;
  author: string;
  handle: string;
  date: string;
  likes: string;
  caption: string;
  images: { src: string; alt: string }[];
  palette: string[];
  tags: string[];
}

const POSTS: Post[] = [
  {
    id: "T1",
    author: "Gabe",
    handle: "@GabeTognon",
    date: "SEP 07, 2026",
    likes: "3,777",
    caption:
      "I will never get tired of this style — Cobalt Dither Monumentalism. Four scenes: Parthenon, cathedral nave, fog monument, temple shore. One cobalt ramp, Bayer shading, humans at 1% scale.",
    images: [
      { src: "/source/t1_p1.jpg", alt: "Cobalt dithered Greek temple with tiny human silhouette" },
      { src: "/source/t1_p2.jpg", alt: "Cobalt dithered cathedral interior with light shafts" },
      { src: "/source/t1_p3.jpg", alt: "Foggy monumental gate with dithered sphere sun" },
      { src: "/source/t1_p4.jpg", alt: "Temple on a shore beneath a dithered cumulus cloud" },
    ],
    palette: ["#06070c", "#1b2a7a", "#2b3fff", "#a6b0fa", "#f2f1ec"],
    tags: ["MONUMENTALISM", "COBALT RAMP", "BAYER DITHER"],
  },
  {
    id: "T2",
    author: "Praveen Kumar",
    handle: "@praveenisomer",
    date: "NOV 29, 2026",
    likes: "92",
    caption:
      "Dither and Particle UI representing Brain waves. Gamma (30–100 Hz) cards with high-end Beta (12–30 Hz) — rhythmic impulses of millions of neurons, rebuilt as enterprise dashboard cards.",
    images: [
      { src: "/source/t2_f0.jpg", alt: "Light dashboard with dithered blue brain bloom and node inspector orb" },
      { src: "/source/t2_f1.jpg", alt: "Alternative frame with dark ink orb state" },
    ],
    palette: ["#f2f1ec", "#8e9af7", "#2b3fff", "#131a3a", "#0e9f5d"],
    tags: ["PARTICLE UI", "DASHBOARD", "SERIF × MONO"],
  },
  {
    id: "T3",
    author: "Praveen Kumar",
    handle: "@praveenisomer",
    date: "NOV 27, 2026",
    likes: "65",
    caption:
      "@figma dither shaders magic — coral, orchid, horse and hibiscus emerging from pure dot matrices. Stochastic and ordered dither in one shader kit.",
    images: [
      { src: "/source/t3_i1.jpg", alt: "Blue coral rendered in fine stochastic dither" },
      { src: "/source/t3_i2.jpg", alt: "Orange orchid halftone" },
      { src: "/source/t3_i3.jpg", alt: "Cobalt horse head dissolving into particles" },
      { src: "/source/t3_i4.jpg", alt: "Indigo hibiscus in fine halftone" },
    ],
    palette: ["#ffffff", "#2b3fff", "#ea580c", "#5560ff"],
    tags: ["SHADERS", "STOCHASTIC DITHER", "FIGMA"],
  },
  {
    id: "T4",
    author: "Praveen Kumar",
    handle: "@praveenisomer",
    date: "NOV 23, 2026",
    likes: "2,595",
    caption:
      "Brand identity explore for a computing intelligence company in fintech. One wing photographic, one wing quantized into numbered amber cells — chaos translated into discrete, executable matrices.",
    images: [
      { src: "/source/t4_f0.jpg", alt: "Moth with photographic left wing and quantized amber right wing" },
      { src: "/source/t4_f1.jpg", alt: "Second moth frame with numbered matrix wing" },
    ],
    palette: ["#0c1512", "#d9a441", "#b45309", "#16a34a", "#e9e7de"],
    tags: ["BRAND IDENTITY", "QUANTIZATION", "FINTECH"],
  },
  {
    id: "T5",
    author: "Praveen Kumar",
    handle: "@praveenisomer",
    date: "NOV 18, 2026",
    likes: "748",
    caption:
      "Dither + ASCII + Motion — a landing page: periwinkle orchid in halftone, serif headline, black pills, green toggle, dot-matrix chart panel and a four-column manifesto.",
    images: [
      { src: "/source/t5_f0.jpg", alt: "Editorial landing with giant periwinkle dither orchid" },
    ],
    palette: ["#ffffff", "#c7cdfb", "#8e9af7", "#101018", "#0e9f5d"],
    tags: ["LANDING", "EDITORIAL", "ASCII MOTION"],
  },
  {
    id: "T6",
    author: "Praveen Kumar",
    handle: "@praveenisomer",
    date: "NOV 16, 2026",
    likes: "79",
    caption:
      "Animation collection side by side — Neural Vectoring, Cognitive Node Clustering, Volumetric Data Mapping, Asymmetric Decryption. Four cards, two grounds, one system.",
    images: [
      { src: "/source/t6_f0.jpg", alt: "Four data-viz cards: flow field, voxel clusters, mosaic, ripple" },
      { src: "/source/t6_f1.jpg", alt: "Alternate quartet frame" },
    ],
    palette: ["#0c0e16", "#16a34a", "#ea580c", "#8e9af7", "#fbfaf7"],
    tags: ["DATA-VIZ", "MOTION", "CARD SYSTEM"],
  },
];

export function SourceArchive() {
  return (
    <section id="source" className="scroll-mt-16 border-t py-24 sm:py-32" aria-label="Source posts archive">
      <div className="mx-auto max-w-7xl px-4 sm:px-6">
        <div className="mb-14 flex flex-col gap-4 md:flex-row md:items-end md:justify-between">
          <div>
            <p className="mono-label mb-3 text-cobalt">07 — SOURCE</p>
            <h2 className="serif-display text-4xl sm:text-5xl md:text-6xl">
              The six <em className="text-cobalt">artifacts</em>
            </h2>
          </div>
          <p className="max-w-sm text-sm leading-relaxed text-muted-foreground">
            Every analysed post, archived with its extracted palette. Frames
            sampled directly from the videos — 26 keyframes in total.
          </p>
        </div>

        <div className="flex flex-col gap-10">
          {POSTS.map((p) => (
            <article key={p.id} className="hairline overflow-hidden rounded-2xl bg-card">
              <header className="flex flex-wrap items-center justify-between gap-3 border-b p-5">
                <div className="flex items-center gap-4">
                  <span className="mono-label rounded-full bg-cobalt px-3 py-1.5 text-[10px] font-semibold text-white">
                    {p.id}
                  </span>
                  <div>
                    <p className="text-sm font-semibold">
                      {p.author} <span className="text-muted-foreground">{p.handle}</span>
                    </p>
                    <p className="mono-label mt-0.5 text-[9px] text-muted-foreground">{p.date}</p>
                  </div>
                </div>
                <div className="flex items-center gap-4">
                  <span className="mono-label text-[10px] text-muted-foreground">♥ {p.likes}</span>
                  <a
                    href={
                      p.id === "T1"
                        ? "https://x.com/GabeTognon/status/2097068594718777535"
                        : `https://x.com/praveenisomer/status/${{
                            T2: "2127002136034910636",
                            T3: "2126337756360216618",
                            T4: "2124888201382777014",
                            T5: "2123061164276101240",
                            T6: "2122291088425951693",
                          }[p.id]}`
                    }
                    target="_blank"
                    rel="noreferrer"
                    className="mono-label hairline rounded-full px-3.5 py-1.5 text-[9px] transition-colors hover:bg-secondary"
                  >
                    OPEN ON X ↗
                  </a>
                </div>
              </header>

              <div className="grid grid-cols-1 gap-5 p-5 lg:grid-cols-[1fr_1.6fr]">
                <div className="flex flex-col gap-4">
                  <p className="text-sm leading-relaxed text-muted-foreground">{p.caption}</p>
                  <div className="flex flex-wrap gap-2">
                    {p.tags.map((t) => (
                      <span key={t} className="mono-label hairline rounded-full px-2.5 py-1 text-[9px] text-muted-foreground">
                        {t}
                      </span>
                    ))}
                  </div>
                  <div className="mt-auto">
                    <p className="mono-label mb-2 text-[9px] text-muted-foreground">EXTRACTED PALETTE</p>
                    <div className="flex gap-1.5" aria-label={`Palette of ${p.id}`}>
                      {p.palette.map((c) => (
                        <div
                          key={c}
                          className="h-8 flex-1 rounded-sm border"
                          style={{ backgroundColor: c, borderColor: "var(--border)" }}
                          title={c}
                        />
                      ))}
                    </div>
                  </div>
                </div>
                <div
                  className={`grid gap-2.5 ${
                    p.images.length >= 4
                      ? "grid-cols-2 sm:grid-cols-4"
                      : p.images.length === 2
                        ? "grid-cols-2"
                        : "grid-cols-1"
                  }`}
                >
                  {p.images.map((im) => (
                    <img
                      key={im.src}
                      src={im.src}
                      alt={im.alt}
                      loading="lazy"
                      className="h-40 w-full rounded-lg border object-cover sm:h-48"
                    />
                  ))}
                </div>
              </div>
            </article>
          ))}
        </div>
      </div>
    </section>
  );
}
