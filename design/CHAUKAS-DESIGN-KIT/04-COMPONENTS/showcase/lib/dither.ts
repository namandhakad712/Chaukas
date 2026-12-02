/**
 * DITHER ENGINE
 * A real ordered (Bayer 8×8) dithering engine + procedural scene painters
 * synthesised from the six analysed X posts:
 *   - temple  → T1 Cobalt Dither Monumentalism (GabeTognon)
 *   - bloom   → T2 brain-wave bloom / T5 dither orchid (praveenisomer)
 *   - spiral  → T6 "Asymmetric Decryption" ripple
 *   - orb     → T2 "Node Inspector" particle sphere
 *   - flow    → T6 "Neural Vectoring" amber flow field
 *   - voxels  → T6 "Cognitive Node Clustering"
 *   - mosaic  → T6 "Volumetric Data Mapping"
 */

export type RGB = [number, number, number];
export type SceneMode = "light" | "dark";

export function hexToRgb(hex: string): RGB {
  const h = hex.replace("#", "");
  return [
    parseInt(h.slice(0, 2), 16),
    parseInt(h.slice(2, 4), 16),
    parseInt(h.slice(4, 6), 16),
  ];
}

/** Classic Bayer 8×8 threshold matrix, normalized to 0..1 */
export const BAYER8: number[] = (() => {
  const m = [
    [0, 32, 8, 40, 2, 34, 10, 42],
    [48, 16, 56, 24, 50, 18, 58, 26],
    [12, 44, 4, 36, 14, 46, 6, 38],
    [60, 28, 52, 20, 62, 30, 54, 22],
    [3, 35, 11, 43, 1, 33, 9, 41],
    [51, 19, 59, 27, 49, 17, 57, 25],
    [15, 47, 7, 39, 13, 45, 5, 37],
    [63, 31, 55, 23, 61, 29, 53, 21],
  ];
  return m.flat().map((v) => (v + 0.5) / 64);
})();

/** Map grayscale luminance through a color ramp using Bayer thresholding (in place). */
export function ditherToRamp(src: ImageData, ramp: RGB[], out?: ImageData): ImageData {
  const { width: w, height: h, data: sd } = src;
  const dst = out && out.width === w && out.height === h ? out : new ImageData(w, h);
  const dd = dst.data;
  const n = ramp.length - 1;
  for (let y = 0; y < h; y++) {
    const row = y * w;
    const by = (y & 7) * 8;
    for (let x = 0; x < w; x++) {
      const i = (row + x) * 4;
      const lum = (0.2126 * sd[i] + 0.7152 * sd[i + 1] + 0.0722 * sd[i + 2]) / 255;
      const scaled = Math.max(0, Math.min(n, lum * n));
      const base = Math.floor(scaled);
      const frac = scaled - base;
      const thr = BAYER8[by + (x & 7)];
      const idx = frac > thr ? base + 1 : base;
      const c = ramp[idx];
      dd[i] = c[0];
      dd[i + 1] = c[1];
      dd[i + 2] = c[2];
      dd[i + 3] = 255;
    }
  }
  return dst;
}

/* ------------------------------------------------------------------ */
/* Shared palette ramps (grayscale luminance → brand ramp)            */
/* ------------------------------------------------------------------ */

const RAMP = {
  // Ordered DARK → LIGHT so that luminance 0 maps to index 0.
  templeLight: ["#131a3a", "#1b2a7a", "#2b3fff", "#5560ff", "#8e9af7", "#b9bff2", "#f2f1ec"].map(hexToRgb),
  templeDark: ["#06070c", "#10173c", "#1b2a7a", "#2b3fff", "#6b7bff", "#a6b0fa", "#e9e7de"].map(hexToRgb),
  bloomLight: ["#2b3fff", "#5560ff", "#8e9af7", "#c7cdfb", "#e3e6fb", "#fbfaf7"].map(hexToRgb),
  bloomDark: ["#06070c", "#131a3a", "#1b2a7a", "#2b3fff", "#6b7bff", "#a6b0fa", "#e9e7de"].map(hexToRgb),
  spiralLight: ["#2b3fff", "#5560ff", "#8e9af7", "#c7cdfb", "#e3e6fb", "#ffffff"].map(hexToRgb),
  spiralDark: ["#0c0e16", "#131a3a", "#1b2a7a", "#2b3fff", "#6b7bff", "#a6b0fa"].map(hexToRgb),
  alarmDark: ["#160409", "#4a0a16", "#8f1027", "#d6214f", "#ff5470", "#ffc2cd"].map(hexToRgb),
  alarmLight: ["#6e0f24", "#b8163c", "#d6214f", "#ff7d97", "#ffd4dc", "#fff4f5"].map(hexToRgb),
} as const;

/* ------------------------------------------------------------------ */
/* DITHERED SCENES (rendered small, dithered, upscaled)               */
/* ------------------------------------------------------------------ */

/** T1 — monumental temple, dithered sphere, tiny human for scale. */
export function paintTemple(ctx: CanvasRenderingContext2D, w: number, h: number, t: number, mode: SceneMode) {
  const img = ctx.createImageData(w, h);
  const d = img.data;
  const cx = w * 0.5;
  const groundY = h * 0.72;

  // Sphere (sun) with horizontal scan lines — from T1 photo 3
  const sx = w * 0.24;
  const sy = h * 0.26;
  const sr = Math.min(w, h) * 0.17;

  // Temple geometry
  const tw = w * 0.42; // total width
  const tx = cx - tw / 2;
  const colW = tw / 9;
  const baseH = h * 0.06;
  const colTop = h * 0.34;
  const pedH = h * 0.1;

  for (let y = 0; y < h; y++) {
    for (let x = 0; x < w; x++) {
      let lum: number;
      // Sky gradient
      lum = 0.9 - (y / h) * 0.42;
      // Cloud band (photo 4 cumulus)
      const cy = h * 0.3;
      const cloud = Math.exp(-Math.pow((y - cy) / (h * 0.09), 2)) *
        (0.55 + 0.45 * Math.sin(x / w * 9 + Math.sin(x / w * 23) * 1.7 + t * 0.05));
      lum += cloud * 0.14;

      // Dithered sphere
      const ds = Math.hypot(x - sx, y - sy);
      if (ds < sr) {
        const sph = 0.92 - (ds / sr) * 0.55;
        lum = (y % 3 < 1.4) ? sph * 0.72 : sph; // scan lines
      } else if (ds < sr * 1.06) {
        lum = 0.72 - (ds - sr) / (sr * 0.06) * 0.3; // halo
      }

      // Ground
      if (y > groundY) {
        lum = 0.32 - ((y - groundY) / (h - groundY)) * 0.14;
        // ground fog
        const fog = Math.exp(-Math.pow((y - groundY) / (h * 0.05), 2));
        lum += fog * 0.34;
      }

      // Temple — dark monumental mass with rim light
      if (y > colTop && y <= groundY + baseH) {
        const inX = x >= tx && x <= tx + tw;
        if (inX) {
          // pediment
          if (y < colTop + pedH + baseH) {
            const pedTop = colTop + baseH;
            const relY = y - pedTop;
            const halfW = ((pedH - relY) / pedH) * (tw / 2) + colW * 0.5;
            if (relY >= 0 && Math.abs(x - cx) <= halfW) lum = 0.1;
          }
          // entablature (rim-lit)
          const entY = colTop + pedH + baseH;
          if (y >= entY && y < entY + baseH * 0.9) lum = 0.86;
          // columns
          if (y >= entY + baseH * 0.9 && y < groundY) {
            const ci = Math.floor((x - tx) / colW);
            const inCol = (x - tx) / colW - ci;
            if (inCol > 0.22 && inCol < 0.78 && ci >= 0 && ci <= 8) {
              lum = 0.16 + (x % 3 === 0 ? 0.1 : 0);
              if (inCol < 0.3 || inCol > 0.7) lum = 0.3; // fluting
            } else {
              lum = 0.4;
            }
          }
          // stylobate steps
          if (y >= groundY && y < groundY + baseH) lum = 0.22;
        }
      }

      // Tiny human silhouette — monumental scale contrast
      const hx = cx + tw * 0.62;
      const hy = groundY + baseH;
      const hh = h * 0.045;
      if (x >= hx && x <= hx + hh * 0.3 && y >= hy - hh && y <= hy) {
        const rel = (y - (hy - hh)) / hh;
        if (rel < 0.28 || (x - hx) / (hh * 0.3) > (rel < 0.45 ? 0.15 : 0.05)) lum = 0.04;
      }

      // Vignette
      const vg = Math.hypot((x - cx) / w * 2, (y - h * 0.55) / h * 2);
      lum -= Math.max(0, vg - 0.72) * 0.9;

      const g = Math.max(0, Math.min(1, lum)) * 255;
      const i = (y * w + x) * 4;
      d[i] = d[i + 1] = d[i + 2] = g;
      d[i + 3] = 255;
    }
  }
  const ramp = mode === "light" ? RAMP.templeLight : RAMP.templeDark;
  const dithered = ditherToRamp(img, ramp, img);
  ctx.putImageData(dithered, 0, 0);
}

/** T2/T5 — organic bloom (brain-wave flower) dissolving into dither. */
export function paintBloom(ctx: CanvasRenderingContext2D, w: number, h: number, t: number, mode: SceneMode) {
  const img = ctx.createImageData(w, h);
  const d = img.data;
  const ox = w * 0.38;
  const oy = h * 0.55;
  const petals = 6;
  const breath = 1 + 0.06 * Math.sin(t * 0.9);

  for (let y = 0; y < h; y++) {
    for (let x = 0; x < w; x++) {
      const dx = x - ox;
      const dy = y - oy;
      const r = Math.hypot(dx, dy);
      const theta = Math.atan2(dy, dx);
      let lum = mode === "light" ? 0.97 : 0.04;

      // Petal field: distance to petal axis — monumental, bleeds off canvas
      const R = Math.max(w, h) * 0.46 * breath;
      for (let p = 0; p < petals; p++) {
        const a = (p / petals) * Math.PI * 2 + t * 0.07 + Math.sin(t * 0.5 + p) * 0.05;
        let da = theta - a;
        // wrap angle
        while (da > Math.PI) da -= Math.PI * 2;
        while (da < -Math.PI) da += Math.PI * 2;
        const petalLen = R * (0.75 + 0.3 * Math.sin(p * 2.4 + t * 0.4));
        const width = petalLen * 0.34;
        // petal-elliptical falloff
        const along = (dx * Math.cos(a) + dy * Math.sin(a)) / petalLen;
        const across = (-dx * Math.sin(a) + dy * Math.cos(a)) / width;
        const e = along * along + across * across;
        if (along > -0.15 && e < 1) {
          const inten = (1 - e) * (0.62 + 0.25 * Math.sin(p * 1.7 + t * 0.6));
          lum += (mode === "light" ? -1 : 1) * inten * 0.34;
        }
      }
      // Core
      const core = Math.exp(-Math.pow(r / (R * 0.16), 2));
      lum += (mode === "light" ? -1 : 1) * core * 0.5;
      // Dissolve at edges — particle scatter
      const edgeNoise = Math.sin(x * 12.9898 + y * 78.233) * 43758.5453;
      const jitter = (edgeNoise - Math.floor(edgeNoise)) - 0.5;
      lum += jitter * 0.05 * Math.min(1, r / (R * 0.9));

      // Fine dot grid overlay (halftone scaffold)
      if ((x + y) % 7 === 0 && (x * 3 + y * 5) % 11 < 3) {
        lum += (mode === "light" ? -1 : 1) * 0.035;
      }

      const g = Math.max(0, Math.min(1, lum)) * 255;
      const i = (y * w + x) * 4;
      d[i] = d[i + 1] = d[i + 2] = g;
      d[i + 3] = 255;
    }
  }
  const ramp = mode === "light" ? RAMP.bloomLight : RAMP.bloomDark;
  const dithered = ditherToRamp(img, ramp, img);
  ctx.putImageData(dithered, 0, 0);
}

/** T6 — "Asymmetric Decryption" dithered ripple spiral. */
export function paintSpiral(ctx: CanvasRenderingContext2D, w: number, h: number, t: number, mode: SceneMode) {
  const img = ctx.createImageData(w, h);
  const d = img.data;
  const cx = w * 0.5;
  const cy = h * 0.5;
  const maxR = Math.min(w, h) * 0.48;
  for (let y = 0; y < h; y++) {
    for (let x = 0; x < w; x++) {
      const dx = x - cx;
      const dy = y - cy;
      const r = Math.hypot(dx, dy);
      const th = Math.atan2(dy, dx);
      let lum = mode === "light" ? 0.95 : 0.06;
      if (r < maxR) {
        const wave = Math.sin(th * 9 - r * 0.11 + t * 1.6) * 0.5 + 0.5;
        const falloff = 1 - r / maxR;
        lum += (mode === "light" ? -1 : 1) * wave * falloff * 0.85;
        // inner core
        const core = Math.exp(-Math.pow(r / (maxR * 0.08), 2));
        lum += (mode === "light" ? -1 : 1) * core * 0.4;
      }
      const g = Math.max(0, Math.min(1, lum)) * 255;
      const i = (y * w + x) * 4;
      d[i] = d[i + 1] = d[i + 2] = g;
      d[i + 3] = 255;
    }
  }
  const ramp = mode === "light" ? RAMP.spiralLight : RAMP.spiralDark;
  const dithered = ditherToRamp(img, ramp, img);
  ctx.putImageData(dithered, 0, 0);
}

/** CHAUKAS — Panic Pulse: fast expanding red rings for the coercion-lock screen. */
export function paintAlarm(ctx: CanvasRenderingContext2D, w: number, h: number, t: number, mode: SceneMode) {
  const img = ctx.createImageData(w, h);
  const d = img.data;
  const cx = w * 0.5;
  const cy = h * 0.5;
  const maxR = Math.hypot(w, h) * 0.55;
  const pulse = 0.5 + 0.5 * Math.sin(t * 4.2);
  for (let y = 0; y < h; y++) {
    for (let x = 0; x < w; x++) {
      const dx = x - cx;
      const dy = y - cy;
      const r = Math.hypot(dx, dy);
      const ring = Math.sin(r * 0.5 - t * 3.4) * 0.5 + 0.5;
      const falloff = 1 - Math.min(1, r / maxR);
      let lum = mode === "light" ? 0.96 : 0.08;
      lum += (mode === "light" ? -1 : 1) * ring * falloff * (0.5 + 0.5 * pulse);
      // heartbeat core, breathing outward
      const beat = Math.exp(-Math.pow((r - maxR * (0.05 + 0.1 * pulse)) / (maxR * 0.045), 2));
      lum += (mode === "light" ? -1 : 1) * beat * 0.55;
      // angular scanline interference
      if ((x + y) % 9 < 2) lum += (mode === "light" ? -1 : 1) * 0.06;
      const g = Math.max(0, Math.min(1, lum)) * 255;
      const i = (y * w + x) * 4;
      d[i] = d[i + 1] = d[i + 2] = g;
      d[i + 3] = 255;
    }
  }
  const ramp = mode === "light" ? RAMP.alarmLight : RAMP.alarmDark;
  const dithered = ditherToRamp(img, ramp, img);
  ctx.putImageData(dithered, 0, 0);
}

/* ------------------------------------------------------------------ */
/* DIRECT SCENES (particles drawn at display resolution)              */
/* ------------------------------------------------------------------ */

/** T2 — Node Inspector particle orb (gamma-wave sphere). */
export function paintOrb(ctx: CanvasRenderingContext2D, w: number, h: number, t: number, mode: SceneMode) {
  const N = 1100;
  const R = Math.min(w, h) * 0.36;
  const cx = w / 2;
  const cy = h / 2;
  const ink = mode === "light" ? "#131a3a" : "#a6b0fa";
  const cobalt = mode === "light" ? "#2b3fff" : "#5560ff";
  ctx.clearRect(0, 0, w, h);
  for (let i = 0; i < N; i++) {
    // Deterministic pseudo-random from index
    const a = (i * 2.39996) % (Math.PI * 2); // golden angle spiral
    const b = Math.acos(1 - 2 * ((i % N) / N));
    const rot = t * 0.5;
    // rotate around Y and X
    let x = Math.sin(b) * Math.cos(a + rot);
    let y = Math.cos(b);
    let z = Math.sin(b) * Math.sin(a + rot);
    const tilt = 0.45 * Math.sin(rot * 0.7);
    const y2 = y * Math.cos(tilt) - z * Math.sin(tilt);
    const z2 = y * Math.sin(tilt) + z * Math.cos(tilt);
    y = y2; z = z2;
    const wave = 0.5 + 0.5 * Math.sin(t * 2.2 + i * 0.37);
    const px = cx + x * R * (1 + 0.05 * wave);
    const py = cy + y * R * (1 + 0.05 * wave);
    const depth = (z + 1) / 2;
    const alpha = 0.12 + depth * 0.5;
    ctx.fillStyle = i % 17 === 0 ? cobalt : ink;
    ctx.globalAlpha = alpha * (0.5 + 0.5 * wave);
    const s = 1 + depth * 1.6 + (i % 23 === 0 ? 1.4 : 0);
    ctx.fillRect(px, py, s, s);
  }
  ctx.globalAlpha = 1;
}

/** T6 — Neural Vectoring: amber particle flow field. Always a dark-ground card, as in the source post. */
export function paintFlow(ctx: CanvasRenderingContext2D, w: number, h: number, t: number, mode: SceneMode, prev?: number) {
  void mode;
  if (prev === undefined) {
    ctx.fillStyle = "#0c0e16";
    ctx.fillRect(0, 0, w, h);
  } else {
    ctx.fillStyle = "rgba(12,14,22,0.055)";
    ctx.fillRect(0, 0, w, h);
  }
  const N = 520;
  const amber = ["#d9a441", "#b45309", "#e5c06b", "#c47b2a", "#d9a441"];
  const cool = ["#8e9af7", "#5560ff"];
  for (let i = 0; i < N; i++) {
    const seed = i * 12.9898;
    let x = ((Math.abs(Math.sin(seed)) * 43758.5453) % 1) * w;
    let y = ((Math.abs(Math.sin(seed * 1.7)) * 43758.5453) % 1) * h;
    // integrate along flow field (slow, smooth streams)
    for (let s = 0; s < 4; s++) {
      const fx = Math.sin(y * 0.014 + t * 0.28) + Math.cos((x + y) * 0.009 - t * 0.19);
      const fy = Math.cos(x * 0.013 - t * 0.24) + Math.sin((x - y) * 0.01 + t * 0.15);
      x += fx * 1.15;
      y += fy * 1.15;
    }
    x = ((x % w) + w) % w;
    y = ((y % h) + h) % h;
    ctx.fillStyle = i % 13 === 0 ? cool[i % 2] : amber[i % amber.length];
    ctx.globalAlpha = 0.4 + 0.4 * Math.sin(t * 1.3 + i);
    ctx.fillRect(x, y, 1.7, 1.7);
  }
  ctx.globalAlpha = 1;
}

/** T6 — Cognitive Node Clustering: colored voxel blocks assembling. */
export function paintVoxels(ctx: CanvasRenderingContext2D, w: number, h: number, t: number, mode: SceneMode) {
  ctx.fillStyle = mode === "light" ? "#fbfaf7" : "#0c0e16";
  ctx.fillRect(0, 0, w, h);
  const cell = Math.max(6, Math.min(w, h) / 34);
  const cols = Math.ceil(w / cell);
  const rows = Math.ceil(h / cell);
  const blobs = [
    { x: 0.3, y: 0.4, r: 0.3, c: "#16a34a" },
    { x: 0.62, y: 0.62, r: 0.26, c: "#ea580c" },
    { x: 0.72, y: 0.28, r: 0.2, c: "#ec4899" },
    { x: 0.18, y: 0.75, r: 0.18, c: "#15803d" },
  ];
  for (let gy = 0; gy < rows; gy++) {
    for (let gx = 0; gx < cols; gx++) {
      const px = gx * cell;
      const py = gy * cell;
      let best = 0;
      let color = "";
      for (const bl of blobs) {
        const bx = (bl.x + 0.08 * Math.sin(t * 0.4 + bl.x * 9)) * w;
        const by = (bl.y + 0.08 * Math.cos(t * 0.35 + bl.y * 7)) * h;
        const d = Math.hypot(px - bx, py - by) / (bl.r * Math.min(w, h));
        const v = Math.max(0, 1 - d);
        const noise = Math.sin(gx * 5.3 + gy * 2.7 + Math.floor(t * 1.2) * 3.1) * 0.5 + 0.5;
        const score = v * (0.55 + 0.45 * noise);
        if (score > best && score > 0.32) {
          best = score;
          color = bl.c;
        }
      }
      if (best > 0) {
        ctx.globalAlpha = Math.min(0.92, best * 1.15);
        // vary block sizes for voxel feel
        const big = (gx + gy) % 7 === 0;
        const pad = big ? 0 : 1;
        ctx.fillStyle = color;
        ctx.fillRect(px + pad, py + pad, cell - pad * 2, cell - pad * 2);
        if (big && best > 0.6) {
          ctx.globalAlpha = 0.25;
          ctx.fillStyle = "#ffffff";
          ctx.fillRect(px + cell * 0.55, py + cell * 0.18, cell * 0.3, cell * 0.3);
        }
      }
    }
  }
  ctx.globalAlpha = 1;
}

/** T6 — Volumetric Data Mapping: shimmering green mosaic treemap. */
export function paintMosaic(ctx: CanvasRenderingContext2D, w: number, h: number, t: number, mode: SceneMode) {
  ctx.fillStyle = mode === "light" ? "#fbfaf7" : "#0c0e16";
  ctx.fillRect(0, 0, w, h);
  const gap = 2;
  const unit = Math.max(10, Math.min(w, h) / 18);
  const cols = Math.ceil(w / unit);
  const rows = Math.ceil(h / unit);
  const greens = ["#16a34a", "#15803d", "#22c55e", "#0e7490", "#14532d"];
  const accents = ["#ea580c", "#ec4899", "#d9a441"];
  for (let gy = 0; gy < rows; gy++) {
    for (let gx = 0; gx < cols; gx++) {
      const seed = Math.abs(Math.sin(gx * 12.9898 + gy * 78.233) * 43758.5453) % 1;
      // merged blocks: every few cells render double-size
      const merge = gx % 3 === 0 && gy % 3 === 0 && seed > 0.4;
      const cw = merge ? unit * 2 - gap : unit - gap;
      const ch = merge ? unit * 2 - gap : unit - gap;
      if (merge && (gx >= cols - 1 || gy >= rows - 1)) continue;
      const shimmer = 0.55 + 0.45 * Math.sin(t * (0.8 + seed) + gx * 1.3 + gy * 0.7);
      const isAccent = seed > 0.86;
      ctx.globalAlpha = (0.35 + 0.6 * shimmer) * (isAccent ? 0.9 : 0.85);
      ctx.fillStyle = isAccent ? accents[Math.floor(seed * 30) % accents.length] : greens[Math.floor(seed * 50) % greens.length];
      ctx.fillRect(gx * unit + 1, gy * unit + 1, cw, ch);
      // highlight chip
      if (seed > 0.7 && seed < 0.8) {
        ctx.globalAlpha = 0.3 * shimmer;
        ctx.fillStyle = "#e7f5ec";
        ctx.fillRect(gx * unit + 1, gy * unit + 1, cw * 0.4, ch * 0.4);
      }
    }
  }
  ctx.globalAlpha = 1;
}

export type SceneId = "temple" | "bloom" | "spiral" | "alarm" | "orb" | "flow" | "voxels" | "mosaic";
export type SceneKind = "dithered" | "direct";

export const SCENES: Record<SceneId, { kind: SceneKind; label: string }> = {
  temple: { kind: "dithered", label: "Cobalt Monumentalism" },
  bloom: { kind: "dithered", label: "Particle Bloom" },
  spiral: { kind: "dithered", label: "Asymmetric Decryption" },
  alarm: { kind: "dithered", label: "Panic Pulse" },
  orb: { kind: "direct", label: "Node Inspector Orb" },
  flow: { kind: "direct", label: "Neural Vectoring" },
  voxels: { kind: "direct", label: "Cognitive Node Clustering" },
  mosaic: { kind: "direct", label: "Volumetric Data Mapping" },
};
