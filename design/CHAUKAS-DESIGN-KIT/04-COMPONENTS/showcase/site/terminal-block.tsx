"use client";

import * as React from "react";

const LINES = [
  { text: "[ Initiating secure data routing ]", cls: "text-signal-red" },
  { text: "[ Routing integrity verified 100% ]", cls: "text-muted-foreground" },
  { text: "[ Authenticated via AES-256 encryption ]", cls: "text-signal-green" },
  { text: "[ Stream resumed ]", cls: "text-muted-foreground" },
];

/** T2 — the typed terminal/status block with signal-colored mono lines. */
export function TerminalBlock({ className }: { className?: string }) {
  const [shown, setShown] = React.useState(0);

  React.useEffect(() => {
    if (shown < LINES.length) {
      const id = setTimeout(() => setShown((s) => s + 1), 900);
      return () => clearTimeout(id);
    }
    const id = setTimeout(() => setShown(0), 5200);
    return () => clearTimeout(id);
  }, [shown]);

  return (
    <div
      className={`hairline rounded-lg bg-background/60 p-3.5 font-mono text-[11px] leading-relaxed ${className ?? ""}`}
      role="log"
      aria-label="System terminal status"
    >
      {LINES.slice(0, shown).map((l, i) => (
        <p key={i} className={l.cls}>
          {l.text}
        </p>
      ))}
      <span className="caret-blink inline-block h-3 w-1.5 translate-y-0.5 bg-cobalt" aria-hidden />
    </div>
  );
}
