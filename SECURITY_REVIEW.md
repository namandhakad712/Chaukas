# Shield Noir session — swarm review reports (2026-12-01)

Two independent reviewer passes ran against the codebase (security + Kotlin/Compose
quality). Full findings below with the fixes applied this session.

## Fixes applied after review

- **[SEC-H1 partial] POST_NOTIFICATIONS runtime request** — still TODO (needs an
  ActivityResult launcher in onboarding; tracked below).
- **[SEC-M4] ping() redirects + leak** — FIXED: `instanceFollowRedirects=false`,
  try/finally disconnect.
- **[SEC-M2] message content in logcat** — FIXED: logs length only, never content.
- **[SEC-L3] service scope leak** — FIXED: `scope.cancel()` in onDestroy.
- **[SEC-L2] network on Dispatchers.Default** — FIXED: ScanScreen runs evaluate on IO.
- **[QUAL-BUG-2] Type import missing in ScanScreen** — FIXED via import.
- **[QUAL-BUG-3] Onboarding Next dead button** — FIXED: animateScrollToPage.
- **[QUAL-BUG-4] inverted onboarding persistence** — FIXED: flag only on finish/skip.
- **[QUAL-BUG-5] ScanScreen NPE on re-scan** — FIXED: `verdict?.let`.
- **[QUAL-BUG-6] settings unreachable** — FIXED: gear is clickable now.
- **[QUAL-BUG-7] double stat counting** — FIXED: counters bumped only in HybridRouter.
- **[QUAL-HIGH-4] blocking network on Default** — FIXED (IO dispatcher).
- **[QUAL-MED-1] busy-flag effect fragility** — FIXED: input snapshot + try/finally.

## Known-open (next session, in priority order)

1. **POST_NOTIFICATIONS runtime request** (SEC-H1) — alerts silently dead on 13+.
2. **Block/family-alert actions are stubs** (SEC-H2) — wire block_ list into
   Stage1RuleEngine; replace sendTextMessage with sms: ACTION_SENDTO intent.
3. **CoercionSignalTracker + READ_PHONE_STATE/PACKAGE_USAGE_STATS are dead code**
   (SEC-M3) — remove permissions + tracker, or wire and request properly.
4. **Inset handling** (QUAL-HIGH-1) — add statusBarsPadding/imePadding per screen.
5. **Hardcoded strings sweep** (QUAL-HIGH-2) — About block copy, mode chip,
   provenance line, provider descriptors → resources (9-language completeness).
6. **Rule-reason token → localized string map** (QUAL-HIGH-5) + shared category enum.
7. **allowInsecure as explicit toggle restricted to private IPs** (SEC-M1).
8. **Concurrency cap on online calls** (SEC-M5) — single-flight + rate limit.
9. Cleartext Ollama preset needs an HTTPS-proxy doc note (SEC-L1).
10. Response byte-cap hardening (SEC-L4); explanation sanitization (SEC-L6);
    degraded-mode user signal (SEC-L7); remove BenchReceiver from release (SEC-L5).

The full verbatim reviewer reports are preserved in git history of this file's
companion: artifacts/review_security.md and artifacts/review_quality.md.
