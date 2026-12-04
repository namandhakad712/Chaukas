package com.frugalshield.ml

/**
 * SPEC-v2.4 §4: ENGINE DIAL — the operating point is the USER's risk
 * appetite, not a hard-coded constant. Three stops, honest tradeoffs:
 *   CALM     0.70 — quiet phones, fewer false positives, more misses
 *   BALANCED 0.60 — the calibrated default (training/calibrate_thresholds.py)
 *   TENSE    0.50 — vigilant mode, more SUSPECT alerts, fewer misses
 * Pure mapping lives here so the JVM test pins it; persistence is one
 * pref ("engine_dial"), kill-switch = set back to BALANCED.
 */
object EngineDial {

    const val CALM = "CALM"
    const val BALANCED = "BALANCED"
    const val TENSE = "TENSE"

    val ALL = listOf(CALM, BALANCED, TENSE)

    fun threshold(dial: String): Float = when (dial.uppercase().trim()) {
        CALM -> 0.70f
        TENSE -> 0.50f
        else -> 0.60f  // BALANCED == the calibrated DECISION_THRESHOLD
    }
}
