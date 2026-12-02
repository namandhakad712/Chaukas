"use client";

import * as React from "react";
import { ThemeToggle } from "./theme-toggle";

const LINKS = [
  { href: "#system", label: "System" },
  { href: "#tokens", label: "Tokens" },
  { href: "#components", label: "Components" },
  { href: "#signals", label: "Signals" },
  { href: "#editorial", label: "Editorial" },
  { href: "#app", label: "The App" },
  { href: "#source", label: "Source" },
];

export function Nav() {
  const [scrolled, setScrolled] = React.useState(false);
  React.useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 24);
    onScroll();
    window.addEventListener("scroll", onScroll, { passive: true });
    return () => window.removeEventListener("scroll", onScroll);
  }, []);

  return (
    <header
      className={`fixed inset-x-0 top-0 z-50 transition-all duration-500 ${
        scrolled
          ? "border-b bg-background/85 backdrop-blur-md"
          : "border-b border-transparent bg-transparent"
      }`}
    >
      <nav className="mx-auto flex h-14 max-w-7xl items-center justify-between gap-4 px-4 sm:px-6" aria-label="Primary">
        <a href="#top" className="mono-label flex items-center gap-2 font-semibold tracking-[0.2em]">
          <span className="inline-block h-2 w-2 rounded-full bg-cobalt" aria-hidden />
          MONUMENT<span className="text-muted-foreground">/</span>DITHER
        </a>
        <div className="hidden items-center gap-6 lg:flex">
          {LINKS.map((l) => (
            <a
              key={l.href}
              href={l.href}
              className="mono-label text-muted-foreground transition-colors hover:text-foreground"
            >
              {l.label}
            </a>
          ))}
        </div>
        <div className="flex items-center gap-3">
          <span className="mono-label hidden items-center gap-2 text-muted-foreground md:inline-flex">
            <span className="pulse-dot inline-block h-1.5 w-1.5 rounded-full bg-signal-green" aria-hidden />
            SYSTEMS NOMINAL
          </span>
          <ThemeToggle />
        </div>
      </nav>
    </header>
  );
}
