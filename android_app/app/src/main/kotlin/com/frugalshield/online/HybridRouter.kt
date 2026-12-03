package com.frugalshield.online

/*
 * ─────────────────────────────────────────────────────────────────────────────
 *  HybridRouter — the three-stage decision waterfall
 * ─────────────────────────────────────────────────────────────────────────────
 *  OFFLINE  : rules -> on-device neural. The default; zero network.
 *  HYBRID   : rules -> on-device neural; only when the neural verdict lands in
 *             the uncertainty band does it ALSO ask the online model, and the
 *             more-suspicious verdict wins (fail-safe).
 *  ONLINE   : rules (instant hard catches) -> online AI. On any failure it
 *             silently falls back to the on-device model so protection never
 *             has a gap.
 *
 *  Uncertainty band: p in [0.35, 0.65] — outside it the local model is decisive
 *  (calibrated on the gold suite; ECE 0.037 fp32 / 0.064 int4).
 *
 *  Counters: stat_scanned / stat_blocked / stat_online_used are bumped HERE
 *  ONLY (single source of truth — callers must not double-count).
 */

import android.content.Context
import android.util.Log
import com.frugalshield.filter.Stage1RuleEngine
import com.frugalshield.filter.Stage1Verdict
import com.frugalshield.ml.DecisionResult
import com.frugalshield.ml.DecisionOnnxRunner

object HybridRouter {
    private const val TAG = "HybridRouter"
    private const val UNCERTAIN_LOW = 0.35f
    private const val UNCERTAIN_HIGH = 0.65f

    /** What handled the message — shown in the UI as a small provenance chip. */
    enum class Path { RULES, NEURAL_LOCAL, NEURAL_ONLINE, HYBRID_BOTH }

    data class Verdict(
        val isScam: Boolean,
        val probability: Float,       // fused scam probability 0..1
        val category: String,
        val explanation: String,      // human line (online) or rule reason
        val path: Path,
        val latencyMs: Long,
        val source: String,           // "rules" | "on-device int4" | model name
    )

    private val rules = Stage1RuleEngine()

    // ── Online call hygiene ───────────────────────────────────────────────────
    // Rate limit: max 12 online calls per rolling 10 minutes. The uncertainty
    // band should be rare (<10% of traffic); a flood means either a spam storm
    // or a bug — either way the local model handles it alone.
    private const val RATE_WINDOW_MS = 10 * 60 * 1000L
    private const val RATE_MAX_CALLS = 12

    // Single-flight: identical texts evaluated concurrently share one online
    // call (notification burst -> one judgment). Key = text hash.
    private val inFlight = java.util.concurrent.ConcurrentHashMap<String, Any>()
    private val callTimes = java.util.concurrent.ConcurrentLinkedDeque<Long>()

    private fun allowOnlineCall(): Boolean {
        val now = System.currentTimeMillis()
        while (true) {
            val oldest = callTimes.peekFirst() ?: break
            if (now - oldest > RATE_WINDOW_MS) callTimes.pollFirst() else break
        }
        return callTimes.size < RATE_MAX_CALLS
    }

    private fun noteOnlineCall() { callTimes.add(System.currentTimeMillis()) }

    /**
     * Single-flight + rate-limit wrapper. Leader runs the call (if under the
     * budget); a follower evaluating the same text concurrently gets null and
     * keeps the local verdict — the leader's fused verdict covers it.
     */
    private fun onlineCall(context: Context?, text: String, cfg: AiEndpointConfig, senderLabel: String?): OnlineVerdict? {
        val key = Integer.toHexString(text.hashCode())
        val sentinel = Any()
        if (inFlight.putIfAbsent(key, sentinel) != null) return null  // follower
        return try {
            // QA re-audit P1-5: skipped calls (radio down, host backoff) and
            // cache HITS must not burn the 12/10-min budget — pre-gate here,
            // note only when a real attempt is coming
            if (!com.frugalshield.net.ApiClient.isOnline(context)) return null
            if (com.frugalshield.net.ApiClient.hostBackedOff(cfg.baseUrl)) return null
            val ck = if (cfg.baseUrl.contains("vllm-sr"))
                "sysone|" + cfg.model + "|" + cfg.baseUrl.hashCode() + "|" +
                    com.frugalshield.sys.VllmSr.redact(text).hashCode()
            else
                "verdict|" + cfg.model + "|" + cfg.baseUrl.hashCode() + "|" +
                    com.frugalshield.sys.VllmSr.redact(text).hashCode()
            if (com.frugalshield.net.ApiClient.peek(context, ck) != null) {
                // cache will serve inside post() — no budget spent
            } else {
                if (!allowOnlineCall()) return null
                noteOnlineCall()
            }
            // QA 3.1: dispatch by provider — vllm-sr decision models do NOT
            // serve /chat/completions; they live on /v1/systemone.
            if (cfg.baseUrl.contains("vllm-sr")) {
                val d = com.frugalshield.sys.VllmSr.decide(cfg, text, senderLabel, context) ?: return null
                // QA round-3 P1-2: a SAFE verdict must wear BENIGN, never a
                // scam family headline
                val scam = d.label != "SAFE" && (d.scamProbability >= 0.6f || d.label == "CRITICAL")
                return OnlineVerdict(
                    isScam = scam,
                    category = if (scam) mapOnlineCategory(d.category) else "BENIGN",
                    confidence = if (d.label == "SAFE") 1f - d.scamProbability else d.scamProbability,
                    explanation = if (d.triggerSpan.isBlank()) "System One · ${d.label}" else "trigger: ${d.triggerSpan}",
                    latencyMs = 0L,
                    model = d.model,
                )
            }
            OnlineScamAi.classify(cfg, text, senderLabel, context)?.let { ov ->
                // QA round-3 P1-2: the OpenAI-compatible branch leaked raw
                // provider tokens (KYC_IMPERSONATION, PARCEL_CUSTOMS_FRAUD…)
                // that no renderer knows — map to the six families here
                ov.copy(
                    category = if (ov.isScam) mapOnlineCategory(ov.category)
                               else if (ov.category == "OTHER") "BENIGN" else ov.category,
                )
            }
        } finally {
            inFlight.remove(key, sentinel)
        }
    }

    fun evaluate(
        context: Context,
        text: String,
        senderLabel: String? = null,   // package name (caller convention)
        senderHeader: String? = null,  // notification title / SMS header
    ): Verdict {
        val t0 = System.currentTimeMillis()

        // Stage 1 — deterministic rules, <2ms, no network ever
        when (val v = rules.classify(text, packageName = senderLabel, senderHeader = senderHeader)) {
            is Stage1Verdict.Malicious -> {
                KeyStoreHelper.bumpCounter(context, "stat_scanned")
                KeyStoreHelper.bumpCounter(context, "stat_blocked")
                return Verdict(
                    isScam = true, probability = 0.99f, category = v.reason,
                    explanation = v.reason, path = Path.RULES,
                    latencyMs = System.currentTimeMillis() - t0, source = "rules",
                )
            }
            is Stage1Verdict.Benign -> {
                KeyStoreHelper.bumpCounter(context, "stat_scanned")
                return Verdict(
                    isScam = false, probability = 0.02f, category = "BENIGN",
                    explanation = "verified transactional pattern", path = Path.RULES,
                    latencyMs = System.currentTimeMillis() - t0, source = "rules",
                )
            }
            else -> { /* NeedsNeural: continue */ }
        }

        val mode = KeyStoreHelper.engineMode(context)
        // perf S1: OFFLINE mode never reads cloud config — building
        // EncryptedSharedPreferences per notification was pure waste
        val onlineCfg = if (mode != EngineMode.OFFLINE) KeyStoreHelper.loadOnlineConfig(context) else null

        // ONLINE-only mode still runs the local model first as an instant floor;
        // if online fails (offline network, bad key) the local verdict stands.
        if (mode == EngineMode.ONLINE && onlineCfg != null) {
            val local = runLocal(context, text, t0)
            val online = onlineCall(context, text, onlineCfg, senderLabel)
            if (online != null) {
                KeyStoreHelper.bumpCounter(context, "stat_online_used")
                return Verdict(
                    isScam = online.isScam,
                    probability = if (online.isScam) online.confidence.coerceAtLeast(0.7f)
                                  else (1f - online.confidence).coerceAtMost(0.3f),
                    category = online.category,
                    explanation = online.explanation,
                    path = Path.NEURAL_ONLINE,
                    latencyMs = System.currentTimeMillis() - t0,
                    source = online.model,
                )
            }
            Log.w(TAG, "online mode: endpoint failed -> local verdict stands")
            return local ?: unavailable(t0)
        }

        // OFFLINE (default) and HYBRID share the local pipeline
        val local = runLocal(context, text, t0) ?: return unavailable(t0)

        if (mode == EngineMode.HYBRID && onlineCfg != null &&
            local.probability in UNCERTAIN_LOW..UNCERTAIN_HIGH
        ) {
            val online = onlineCall(context, text, onlineCfg, senderLabel)
            if (online != null) {
                KeyStoreHelper.bumpCounter(context, "stat_online_used")
                // fail-safe fusion: the more-suspicious reading wins
                val fusedProb = maxOf(local.probability, if (online.isScam) online.confidence else 0f)
                return local.copy(
                    probability = fusedProb,
                    // SPEC-v2.4 §4: the dial, not a constant — BALANCED keeps
                    // the calibrated 0.60 exactly
                    isScam = fusedProb >= com.frugalshield.ml.EngineDial.threshold(
                        KeyStoreHelper.engineDial(context)
                    ),
                    path = Path.HYBRID_BOTH,
                    explanation = if (online.explanation.isNotBlank()) online.explanation else local.explanation,
                    latencyMs = System.currentTimeMillis() - t0,
                )
            }
            // online unavailable in the uncertainty band: local verdict stands
        }
        return local
    }

    private fun runLocal(context: Context, text: String, t0: Long): Verdict? {
        // P0 (QA 2.3): a MISSING engine must never collapse to "not a scam".
        // Without this, every script-based scam (no URL) on a rules-only
        // install was stored as SAFE/UNKNOWN while the UI said "shield works".
        val modelFile = java.io.File(context.filesDir, "models/decision_model_int4.onnx")
        if (!modelFile.exists()) return rulesPriors(context, text, t0)
        return try {
            val r = DecisionOnnxRunner.get(context).score(text)
            KeyStoreHelper.bumpCounter(context, "stat_scanned")
            if (r.isScam) KeyStoreHelper.bumpCounter(context, "stat_blocked")
            Verdict(
                isScam = r.isScam,
                probability = r.scamProbability,
                category = r.scamCategory,
                explanation = "on-device neural · ${r.inferenceMs}ms",
                path = Path.NEURAL_LOCAL,
                latencyMs = System.currentTimeMillis() - t0,
                source = "on-device int4",
            )
        } catch (t: Throwable) {
            Log.e(TAG, "local inference failed -> rules priors", t)
            rulesPriors(context, text, t0)
        }
    }

    /**
     * Deterministic priors when the neural floor is absent (rules-only mode).
     * QA re-audit: SUSPECT = ≥2 of threat/money/URGENCY (hasUrl is
     * informational — a URL alone is not pressure); counters ARE bumped here
     * because this path returns before the neural bump; category maps to a
     * REAL family so every renderer stays truthful.
     */
    private fun rulesPriors(context: Context, text: String, t0: Long): Verdict {
        val pr = Stage1RuleEngine.neuralPriors(text)
        val score = listOf(pr.threat, pr.money, pr.urgency).count { it }
        val suspect = score >= 2
        KeyStoreHelper.bumpCounter(context, "stat_scanned")
        if (suspect) KeyStoreHelper.bumpCounter(context, "stat_blocked")
        return Verdict(
            isScam = suspect,
            probability = if (suspect) 0.72f else 0.15f,
            category = if (suspect) {
                if (pr.threat) "DIGITAL_ARREST_COERCION" else "IMPERSONATION_URGENCY"
            } else "BENIGN",
            explanation = "rules-only priors · threat/money/urgency signals: $score",
            path = Path.RULES,
            latencyMs = System.currentTimeMillis() - t0,
            source = "rules-only",
        )
    }

    private fun mapOnlineCategory(c: String): String = mapProviderCategory(c)

    private fun unavailable(t0: Long) = Verdict(
        isScam = false, probability = 0.5f, category = "UNKNOWN",
        explanation = "engine unavailable", path = Path.RULES,
        latencyMs = System.currentTimeMillis() - t0, source = "none",
    )

}
