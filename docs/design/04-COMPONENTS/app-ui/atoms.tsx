"use client";

import * as React from "react";
import type { ScreenId } from "./screens";

/* ------------------------------------------------------------------ */
/* PHONE CHROME                                                        */
/* ------------------------------------------------------------------ */

/** Android status bar — carrier, shield state, battery. */
export function StatusBar({ threat }: { threat?: boolean }) {
  return (
    <div className="relative z-10 flex items-center justify-between px-5 pb-1 pt-3">
      <span className="font-mono text-[9px] tracking-[0.14em] text-foreground/90">09:41</span>
      <span className="flex items-center gap-1.5 font-mono text-[8px] uppercase tracking-[0.14em] text-muted-foreground">
        <span
          className={`pulse-dot inline-block h-1.5 w-1.5 rounded-full ${threat ? "bg-signal-red" : "bg-signal-green"}`}
          aria-hidden
        />
        {threat ? "THREAT" : "SHIELD"}
        <span aria-hidden>·</span>JIO 4G<span aria-hidden>·</span>87%
      </span>
    </div>
  );
}

const TABS: { id: ScreenId; label: string }[] = [
  { id: "home", label: "SHIELD" },
  { id: "feed", label: "FEED" },
  { id: "family", label: "FAMILY" },
  { id: "settings", label: "MORE" },
];

/** Bottom tab bar — 44px+ targets, signal-square indicators. */
export function TabBar({ active, go }: { active: ScreenId; go: (id: ScreenId) => void }) {
  return (
    <nav className="relative z-10 grid shrink-0 grid-cols-4 border-t bg-background/95" aria-label="App tabs">
      {TABS.map((t) => {
        const on = active === t.id;
        return (
          <button
            key={t.id}
            onClick={() => go(t.id)}
            aria-current={on ? "page" : undefined}
            className={`flex h-12 flex-col items-center justify-center gap-1 font-mono text-[8px] uppercase tracking-[0.18em] transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ring ${
              on ? "text-foreground" : "text-muted-foreground hover:text-foreground"
            }`}
          >
            <span className={`h-1 w-1 rounded-full ${on ? "bg-cobalt" : "bg-border"}`} aria-hidden />
            {t.label}
          </button>
        );
      })}
    </nav>
  );
}

/* ------------------------------------------------------------------ */
/* TYPE + BADGES                                                       */
/* ------------------------------------------------------------------ */

/** Section head inside a screen: mono kicker, serif Hinglish headline. */
export function ScreenHead({
  kicker,
  title,
  sub,
}: {
  kicker: string;
  title: React.ReactNode;
  sub?: string;
}) {
  return (
    <div className="px-5 pb-3 pt-4">
      <p className="mono-label mb-2 text-cobalt">{kicker}</p>
      <h3 className="serif-display text-[26px] leading-[1.05]">{title}</h3>
      {sub ? <p className="mt-2 text-[11px] leading-relaxed text-muted-foreground">{sub}</p> : null}
    </div>
  );
}

const LEVELS = {
  critical: { label: "CRITICAL", cls: "border-signal-red/40 text-signal-red", dot: "bg-signal-red" },
  suspect: { label: "SUSPECT", cls: "border-amber-signal/40 text-amber-signal", dot: "bg-amber-signal" },
  safe: { label: "SAFE", cls: "border-signal-green/40 text-signal-green", dot: "bg-signal-green" },
} as const;

export type RiskLevel = keyof typeof LEVELS;

/** Verdict badge — one glance, one colour. */
export function RiskBadge({ level }: { level: RiskLevel }) {
  const l = LEVELS[level];
  return (
    <span
      className={`inline-flex items-center gap-1.5 rounded-full border px-2 py-0.5 font-mono text-[8px] tracking-[0.14em] ${l.cls}`}
    >
      <span className={`h-1 w-1 rounded-full ${l.dot}`} aria-hidden />
      {l.label}
    </span>
  );
}

/* ------------------------------------------------------------------ */
/* CONTROLS                                                            */
/* ------------------------------------------------------------------ */

export function Pill({
  tone = "primary",
  size = "md",
  className,
  children,
  ...props
}: React.ButtonHTMLAttributes<HTMLButtonElement> & {
  tone?: "primary" | "ghost" | "danger" | "success" | "outline-danger";
  size?: "md" | "sm";
}) {
  const tones = {
    primary: "bg-primary text-primary-foreground hover:opacity-90",
    ghost: "hairline bg-card hover:bg-secondary",
    danger: "bg-signal-red text-[#fff5f7] hover:opacity-90",
    success: "bg-signal-green text-[#04120a] hover:opacity-90",
    "outline-danger": "border border-signal-red/50 text-signal-red hover:bg-signal-red/10",
  };
  return (
    <button
      {...props}
      className={`inline-flex items-center justify-center gap-2 rounded-full font-mono uppercase tracking-[0.16em] transition-all focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ring disabled:cursor-not-allowed disabled:opacity-50 ${
        size === "sm" ? "h-8 px-3.5 text-[9px]" : "h-11 px-5 text-[10px]"
      } ${tones[tone]} ${className ?? ""}`}
    >
      {children}
    </button>
  );
}

/** Signal-green switch — T5 toggle DNA, h-5 track, hard thumb. */
export function Switch({
  on,
  onChange,
  label,
}: {
  on: boolean;
  onChange: (v: boolean) => void;
  label: string;
}) {
  return (
    <button
      role="switch"
      aria-checked={on}
      aria-label={label}
      onClick={() => onChange(!on)}
      className={`relative inline-flex h-5 w-9 shrink-0 items-center rounded-full border transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ring ${
        on ? "border-transparent bg-signal-green" : "border-border bg-secondary"
      }`}
    >
      <span
        className={`inline-block h-3.5 w-3.5 rounded-full transition-transform ${
          on ? "translate-x-[19px] bg-[#04120a]" : "translate-x-[3px] bg-muted-foreground"
        }`}
      />
    </button>
  );
}

/** Segmented control — LOW/BALANCED/AGGRESSIVE, DARK/LIGHT. */
export function Seg({
  options,
  value,
  onChange,
  label,
}: {
  options: string[];
  value: string;
  onChange: (v: string) => void;
  label: string;
}) {
  return (
    <div
      role="radiogroup"
      aria-label={label}
      className="inline-flex shrink-0 items-center gap-0.5 rounded-full border border-border bg-secondary p-0.5"
    >
      {options.map((o) => (
        <button
          key={o}
          role="radio"
          aria-checked={value === o}
          onClick={() => onChange(o)}
          className={`h-7 rounded-full px-2.5 font-mono text-[8px] uppercase tracking-[0.14em] transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ring ${
            value === o ? "bg-primary text-primary-foreground" : "text-muted-foreground hover:text-foreground"
          }`}
        >
          {o}
        </button>
      ))}
    </div>
  );
}

/** Hairline card — 0dp elevation, 1px stroke. */
export function HairRow({ children, className }: { children: React.ReactNode; className?: string }) {
  return <div className={`hairline rounded-xl bg-card p-3 ${className ?? ""}`}>{children}</div>;
}

/** Typed terminal/status block with blinking cobalt caret. */
export function Term({
  lines,
  className,
  ariaLabel = "System status log",
}: {
  lines: React.ReactNode[];
  className?: string;
  ariaLabel?: string;
}) {
  return (
    <div
      role="log"
      aria-label={ariaLabel}
      className={`hairline rounded-lg bg-card p-3 font-mono text-[9.5px] leading-[1.8] ${className ?? ""}`}
    >
      {lines}
      <span className="caret-blink inline-block h-2.5 w-1.5 translate-y-0.5 bg-cobalt" aria-hidden />
    </div>
  );
}
