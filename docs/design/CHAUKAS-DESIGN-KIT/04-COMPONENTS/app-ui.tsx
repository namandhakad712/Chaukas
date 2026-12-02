"use client";

import * as React from "react";
import { SCREENS, type ScreenId, type ShieldState, type ScreenProps } from "./screens";

const GROUPS: { name: string; ids: ScreenId[] }[] = [
  { name: "SETUP", ids: ["splash", "onboarding", "language", "permissions", "brain"] },
  { name: "SHIELD", ids: ["home", "home-alert", "feed"] },
  { name: "VERDICTS", ids: ["arrest", "upi", "otp", "panic"] },
  { name: "LIFE", ids: ["notifs", "family", "weekly", "settings", "trusted", "privacy"] },
];

const INITIAL: ShieldState = {
  lang: "HINGLISH",
  granted: false,
  battery: false,
  armed: false,
  threat: false,
  hdfcTrusted: false,
  sensitivity: "BALANCED",
  notifAlarm: true,
  notifQuiet: false,
  notifFamily: true,
  trusted: { icici: true, maa: true, boss: true, swiggy: true, amazon: true },
};

function PhoneFrame({ children }: { children: React.ReactNode }) {
  return (
    <div className="mx-auto w-full max-w-[390px]">
      <div className="relative aspect-[390/844] w-full overflow-hidden rounded-[2.6rem] border bg-background shadow-[0_40px_90px_-30px_rgba(0,0,0,0.5)]">
        {/* punch-hole camera */}
        <div className="absolute left-1/2 top-2.5 z-40 h-[18px] w-[18px] -translate-x-1/2 rounded-full bg-black ring-1 ring-white/15" aria-hidden />
        <div className="absolute inset-0">{children}</div>
      </div>
    </div>
  );
}

export function AppUI() {
  const [active, setActive] = React.useState<ScreenId>("splash");
  const [state, setState] = React.useState<ShieldState>(INITIAL);
  const go = React.useCallback((id: ScreenId) => setActive(id), []);
  const set = React.useCallback(function set<K extends keyof ShieldState>(k: K, v: ShieldState[K]) {
    setState((s) => ({ ...s, [k]: v }));
  }, []);

  const entry = SCREENS[active];
  const flat = React.useMemo(() => GROUPS.flatMap((g) => g.ids), []);
  const num = String(flat.indexOf(active) + 1).padStart(2, "0");
  const p: ScreenProps = { go, state, set };

  return (
    <section id="app" className="scroll-mt-16 border-t py-24 sm:py-32" aria-label="The complete Chaukas app UI">
      <div className="mx-auto max-w-7xl px-4 sm:px-6">
        <div className="mb-14 grid gap-6 md:grid-cols-2 md:items-end">
          <div>
            <p className="mono-label mb-3 text-cobalt">06 — THE APP</p>
            <h2 className="serif-display text-4xl sm:text-5xl md:text-6xl">
              Chaukas — the complete app,<br />
              <em className="text-cobalt">in dither</em>
            </h2>
          </div>
          <p className="max-w-md text-sm leading-relaxed text-muted-foreground md:justify-self-end">
            18 screens, zero mockup images. The on-device scam shield for Bharat, rebuilt on the
            same Bayer 8×8 engine as this showcase — interactive: grant the listener, arm the core,
            open verdicts, hold the panic lock. Both polarities flip live with the toggle up top.
          </p>
        </div>

        <div className="grid grid-cols-1 gap-10 lg:grid-cols-[230px_minmax(0,1fr)_300px]">
          {/* Screen index rail */}
          <div className="order-2 min-w-0 lg:order-1" role="navigation" aria-label="Screen index">
            {GROUPS.map((g) => (
              <div key={g.name} className="mb-5">
                <p className="mono-label mb-2 text-muted-foreground">{g.name}</p>
                <div className="flex flex-wrap gap-1.5 lg:flex-col">
                  {g.ids.map((id) => {
                    const e = SCREENS[id];
                    const on = id === active;
                    return (
                      <button
                        key={id}
                        onClick={() => setActive(id)}
                        aria-current={on ? "true" : undefined}
                        className={`flex shrink-0 items-center gap-2 rounded-full px-3 py-2 font-mono text-[9px] uppercase tracking-[0.14em] transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ring lg:rounded-lg ${
                          on
                            ? "bg-primary text-primary-foreground"
                            : "hairline bg-card text-muted-foreground hover:text-foreground"
                        }`}
                      >
                        <span className={on ? "opacity-70" : "text-cobalt"}>{e.num}</span>
                        {e.label}
                      </button>
                    );
                  })}
                </div>
              </div>
            ))}
          </div>

          {/* Live simulator */}
          <div className="order-1 min-w-0 lg:order-2">
            <div className="mb-4 flex items-center justify-between gap-3">
              <p className="mono-label">
                {num} — {entry.label}
              </p>
              <p className="mono-label hidden text-[9px] text-muted-foreground sm:block">
                RENDERED BY THE BAYER ENGINE
              </p>
            </div>
            <PhoneFrame>
              <div key={active} className="flex h-full flex-col">
                {entry.render(p)}
              </div>
            </PhoneFrame>
            <p className="mono-label mt-4 text-center text-[9px] text-muted-foreground">
              INTERACTIVE — TAP ROWS · GRANT ACCESS · ARM THE CORE · HOLD THE PANIC LOCK
            </p>
          </div>

          {/* Design rationale */}
          <aside className="order-3 min-w-0 space-y-5" aria-live="polite">
            <div>
              <p className="mono-label mb-1.5 text-cobalt">PURPOSE</p>
              <p className="text-[12.5px] leading-relaxed">{entry.note.purpose}</p>
            </div>
            <div>
              <p className="mono-label mb-1.5 text-cobalt">KEY DECISION</p>
              <p className="text-[12.5px] leading-relaxed text-muted-foreground">{entry.note.decision}</p>
            </div>
            <div>
              <p className="mono-label mb-1.5 text-amber-signal">WATCH</p>
              <p className="text-[12.5px] leading-relaxed text-muted-foreground">{entry.note.watch}</p>
            </div>
            <div className="hairline rounded-xl bg-card p-4">
              <p className="mono-label mb-2.5">UX CONTRACTS</p>
              <ul className="space-y-1.5 font-mono text-[9px] uppercase tracking-[0.12em] text-muted-foreground">
                <li>01 · DITHER SIGNAL — calm green, high-freq red</li>
                <li>02 · ZERO BLUR — 0dp elevation, 1px hairlines</li>
                <li>03 · COERCION LOCK — dismiss needs a 2s hold</li>
                <li>04 · VERDICT-FIRST — Hinglish, never paragraphs</li>
              </ul>
            </div>
          </aside>
        </div>
      </div>
    </section>
  );
}
