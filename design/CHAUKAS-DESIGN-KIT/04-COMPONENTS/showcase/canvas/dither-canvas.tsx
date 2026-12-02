"use client";

import * as React from "react";
import { useTheme } from "next-themes";
import {
  SCENES,
  paintTemple,
  paintBloom,
  paintSpiral,
  paintAlarm,
  paintOrb,
  paintFlow,
  paintVoxels,
  paintMosaic,
  type SceneId,
  type SceneMode,
} from "@/lib/dither";

interface DitherCanvasProps {
  scene: SceneId;
  className?: string;
  /** frames per second cap for dithered scenes */
  fps?: number;
  /** width of the dither grid in pixels (chunkiness) */
  offscreenWidth?: number;
  ariaLabel?: string;
}

/**
 * Universal scene canvas — DPR-aware, pauses offscreen, re-renders on theme
 * change, and renders dithered scenes through a real Bayer 8×8 pipeline.
 */
export function DitherCanvas({
  scene,
  className,
  fps = 24,
  offscreenWidth = 300,
  ariaLabel,
}: DitherCanvasProps) {
  const canvasRef = React.useRef<HTMLCanvasElement | null>(null);
  const wrapRef = React.useRef<HTMLDivElement | null>(null);
  const { resolvedTheme } = useTheme();
  const mode: SceneMode = resolvedTheme === "light" ? "light" : "dark";

  React.useEffect(() => {
    const canvas = canvasRef.current;
    const wrap = wrapRef.current;
    if (!canvas || !wrap) return;
    const ctx = canvas.getContext("2d");
    if (!ctx) return;

    const kind = SCENES[scene].kind;
    const off = document.createElement("canvas");
    const offCtx = off.getContext("2d", { willReadFrequently: true });
    let raf = 0;
    let visible = true;
    let last = 0;
    let prevFrame: number | undefined = undefined;
    let dpr = Math.min(2, window.devicePixelRatio || 1);

    const resize = () => {
      dpr = Math.min(2, window.devicePixelRatio || 1);
      const rect = wrap.getBoundingClientRect();
      const w = Math.max(2, Math.round(rect.width * dpr));
      const h = Math.max(2, Math.round(rect.height * dpr));
      if (canvas.width !== w || canvas.height !== h) {
        canvas.width = w;
        canvas.height = h;
        prevFrame = undefined;
      }
    };

    const paint = (now: number) => {
      raf = requestAnimationFrame(paint);
      const interval = 1000 / fps;
      if (now - last < interval) return;
      if (!visible) return;
      last = now;
      const t = now / 1000;

      if (kind === "dithered" && offCtx) {
        const rect = wrap.getBoundingClientRect();
        const aspect = rect.height / Math.max(1, rect.width);
        const ow = Math.max(24, offscreenWidth);
        const oh = Math.max(24, Math.round(ow * aspect));
        if (off.width !== ow || off.height !== oh) {
          off.width = ow;
          off.height = oh;
        }
        if (scene === "temple") paintTemple(offCtx, ow, oh, t, mode);
        else if (scene === "bloom") paintBloom(offCtx, ow, oh, t, mode);
        else if (scene === "spiral") paintSpiral(offCtx, ow, oh, t, mode);
        else if (scene === "alarm") paintAlarm(offCtx, ow, oh, t, mode);
        ctx.imageSmoothingEnabled = false;
        ctx.clearRect(0, 0, canvas.width, canvas.height);
        ctx.drawImage(off, 0, 0, canvas.width, canvas.height);
        ctx.imageSmoothingEnabled = true;
      } else {
        ctx.save();
        ctx.scale(dpr, dpr);
        const w = canvas.width / dpr;
        const h = canvas.height / dpr;
        if (scene === "orb") paintOrb(ctx, w, h, t, mode);
        else if (scene === "flow") {
          paintFlow(ctx, w, h, t, mode, prevFrame);
          prevFrame = now;
        } else if (scene === "voxels") paintVoxels(ctx, w, h, t, mode);
        else if (scene === "mosaic") paintMosaic(ctx, w, h, t, mode);
        ctx.restore();
      }
    };

    const io = new IntersectionObserver(
      ([entry]) => {
        visible = entry.isIntersecting;
      },
      { rootMargin: "80px" }
    );
    io.observe(wrap);

    const ro = new ResizeObserver(() => {
      resize();
    });
    ro.observe(wrap);
    resize();
    raf = requestAnimationFrame(paint);

    return () => {
      cancelAnimationFrame(raf);
      io.disconnect();
      ro.disconnect();
    };
  }, [scene, mode, fps, offscreenWidth]);

  return (
    <div ref={wrapRef} className={className}>
      <canvas
        ref={canvasRef}
        className="h-full w-full pixelated"
        role="img"
        aria-label={ariaLabel ?? `Dither scene: ${SCENES[scene].label}`}
      />
    </div>
  );
}
