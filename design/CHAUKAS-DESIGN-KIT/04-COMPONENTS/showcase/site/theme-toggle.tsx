"use client";

import * as React from "react";
import { useTheme } from "next-themes";
import { Moon, Sun } from "lucide-react";

export function ThemeToggle() {
  const { resolvedTheme, setTheme } = useTheme();
  const [mounted, setMounted] = React.useState(false);
  React.useEffect(() => setMounted(true), []);

  const isDark = mounted ? resolvedTheme === "dark" : true;

  return (
    <button
      onClick={() => setTheme(isDark ? "light" : "dark")}
      aria-label={isDark ? "Switch to light mode" : "Switch to dark mode"}
      className="group hairline mono-label inline-flex h-9 items-center gap-2.5 rounded-full bg-card px-3.5 transition-colors hover:bg-secondary focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ring"
    >
      <span className="relative inline-flex h-4 w-4 items-center justify-center">
        {mounted ? (
          isDark ? (
            <Moon className="h-3.5 w-3.5 text-periwinkle" aria-hidden />
          ) : (
            <Sun className="h-3.5 w-3.5 text-amber-signal" aria-hidden />
          )
        ) : (
          <Moon className="h-3.5 w-3.5" aria-hidden />
        )}
      </span>
      <span className="hidden sm:inline">{isDark ? "DARK" : "LIGHT"}</span>
      <span
        className={`pulse-dot inline-block h-1.5 w-1.5 rounded-full ${isDark ? "bg-periwinkle" : "bg-cobalt"}`}
        aria-hidden
      />
    </button>
  );
}
