"use client";

import * as React from "react";

interface QuantMatrixProps {
  compact?: boolean;
  className?: string;
}

const AMBER_CELLS = ["#d9a441", "#b45309", "#e5c06b", "#8a6a2f", "#c48f36"];
const GREEN_CELLS = ["#16a34a", "#15803d", "#22c55e"];

/**
 * T4 — the numbered quantization matrix: chaos translated into
 * "discrete, executable matrices". Cells re-roll their values live.
 */
export function QuantMatrix({ compact = false, className }: QuantMatrixProps) {
  const cols = compact ? 7 : 10;
  const rows = compact ? 7 : 8;
  const [tick, setTick] = React.useState(0);

  React.useEffect(() => {
    const id = setInterval(() => setTick((t) => t + 1), 1400);
    return () => clearInterval(id);
  }, []);

  const cells = React.useMemo(() => {
    const out: { v: number; bg: string; dim: boolean }[] = [];
    for (let i = 0; i < cols * rows; i++) {
      const s = Math.abs(Math.sin(i * 12.9898 + tick * 4.7) * 43758.5453) % 1;
      const v = Math.floor(s * 99);
      const active = s > 0.42;
      out.push({
        v,
        bg: active ? AMBER_CELLS[Math.floor(s * 40) % AMBER_CELLS.length] : GREEN_CELLS[Math.floor(s * 30) % GREEN_CELLS.length],
        dim: s < 0.42,
      });
    }
    return out;
  }, [tick, cols, rows]);

  return (
    <div
      className={`relative overflow-hidden bg-[#0c1512] ${className ?? ""}`}
      role="img"
      aria-label="Amber numbered quantization matrix, cells re-randomizing"
    >
      <div
        className="grid h-full w-full gap-px p-1"
        style={{ gridTemplateColumns: `repeat(${cols}, 1fr)`, gridTemplateRows: `repeat(${rows}, 1fr)` }}
      >
        {cells.map((c, i) => (
          <div
            key={i}
            className="flex items-center justify-center transition-colors duration-700"
            style={{
              backgroundColor: c.dim ? "rgba(22,163,74,0.16)" : c.bg,
              opacity: c.dim ? 0.6 : 1,
            }}
          >
            <span
              className="font-mono text-[8px] font-medium"
              style={{ color: c.dim ? "#4ade80aa" : "#0c1512" }}
            >
              {String(c.v).padStart(2, "0")}
            </span>
          </div>
        ))}
      </div>
      <div className="pointer-events-none absolute inset-0 border-l-2 border-[#e9e7de]/70" aria-hidden />
    </div>
  );
}
