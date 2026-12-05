// ============================================================
// CHAUKAS · HAPTICS — the professional-tactile layer (v2.7.0)
// ============================================================
// Owner brief: "notification, haptics — professional app experience."
// Three one-shot idioms only, all mapped to the platform's PREDEFINED
// effects so OEM haptic actuators render them at their tuned strength:
//   tick()    — 12 ms EFFECT_TICK        (filter chips, expand toggles)
//   confirm() — 28 ms EFFECT_CLICK       (scroll-to-bottom FAB, primary taps)
//   alarm()   — double-tap 90-70-90 EFFECT_DOUBLE_CLICK (SCAM bubbles ONLY)
//
// Design laws:
//   · API 29+: createPredefined(EFFECT_*) exists from API 30; on API 29 the
//     SAME gesture is emulated with createWaveform — tick 12 ms, confirm
//     28 ms, alarm 90-70-90 ms (the double-click shape). minSdk is 29, so
//     every device is covered by one of the two branches.
//   · fail-safe: ANY throw is swallowed — a haptic must never crash a screen
//     (same law as every real-Android action in this codebase).
//   · respects the system switch: HAPTIC_FEEDBACK_ENABLED == 0 → silent.
//     Framework default is ON when the key is absent.
//   · no wake, no repeat: one-shot effects only (repeat = -1 never used).
package com.frugalshield.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings

object Haptics {

    /** 12 ms micro-tick — filter chips, expand/collapse, light acknowledgements. */
    fun tick(context: Context) = fire(context, Effect.TICK)

    /** 28 ms positive click — scroll-to-bottom FAB, confirmed actions. */
    fun confirm(context: Context) = fire(context, Effect.CLICK)

    /**
     * Double-tap 90-70-90 — ALARM-tier feedback. Reserved for SCAM bubbles:
     * expanding (or re-tapping) a red verdict feels physically different
     * from everything else in the ledger.
     */
    fun alarm(context: Context) = fire(context, Effect.DOUBLE_CLICK)

    private enum class Effect(
        val predefinedId: Int,   // VibrationEffect.EFFECT_* (API 29 constants)
        val waveTimings: LongArray, // API-29 fallback shape (same gesture)
    ) {
        TICK(VibrationEffect.EFFECT_TICK, longArrayOf(0, 12)),
        CLICK(VibrationEffect.EFFECT_CLICK, longArrayOf(0, 28)),
        // 90 ms tap · 70 ms gap · 90 ms tap — the platform double-click shape
        DOUBLE_CLICK(VibrationEffect.EFFECT_DOUBLE_CLICK, longArrayOf(0, 90, 70, 90)),
    }

    @Suppress("DEPRECATION") // VIBRATOR_SERVICE below API 31 only
    private fun fire(context: Context, effect: Effect) {
        try {
            if (Build.VERSION.SDK_INT < 29) return  // belt-and-braces (minSdk is 29)
            // Respect the system haptic-feedback switch (framework default: ON
            // when the key was never written).
            val sysHapticsOn = Settings.System.getInt(
                context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1,
            ) != 0
            if (!sysHapticsOn) return

            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)
                    ?.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator == null || !vibrator.hasVibrator()) return

            val authored: VibrationEffect =
                if (Build.VERSION.SDK_INT >= 30) {
                    // R+ : the platform's predefined, actuator-tuned effect
                    VibrationEffect.createPredefined(effect.predefinedId)
                } else {
                    // API 29 : same gesture emulated as a one-shot waveform
                    VibrationEffect.createWaveform(effect.waveTimings, -1)
                }
            vibrator.vibrate(authored)
        } catch (_: Throwable) {
            // fail-safe: haptics may never take a screen down
        }
    }
}
