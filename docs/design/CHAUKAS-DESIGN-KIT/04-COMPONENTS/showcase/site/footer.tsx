export function Footer() {
  return (
    <footer className="mt-auto border-t" aria-label="Footer">
      <div className="mx-auto flex max-w-7xl flex-col gap-6 px-4 py-10 sm:px-6 md:flex-row md:items-center md:justify-between">
        <div className="flex items-center gap-3">
          <span className="inline-block h-2 w-2 rounded-full bg-cobalt" aria-hidden />
          <p className="mono-label font-semibold tracking-[0.2em]">
            MONUMENT<span className="text-muted-foreground">/</span>DITHER
          </p>
        </div>
        <p className="mono-label text-[9px] text-muted-foreground">
          SYNTHESISED FROM 6 POSTS · @GABETOGNON · @PRAVEENISOMER · BAYER 8×8 · {new Date().getFullYear()}
        </p>
        <div className="flex gap-6">
          {["TOKENS", "COMPONENTS", "SOURCE"].map((l) => (
            <a
              key={l}
              href={`#${l.toLowerCase()}`}
              className="mono-label text-muted-foreground transition-colors hover:text-foreground"
            >
              {l}
            </a>
          ))}
        </div>
      </div>
    </footer>
  );
}
