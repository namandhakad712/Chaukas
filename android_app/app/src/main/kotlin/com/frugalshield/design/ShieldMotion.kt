package com.frugalshield.design

/*
 * ─────────────────────────────────────────────────────────────────────────────
 *  SHIELD NOIR — Motion
 * ─────────────────────────────────────────────────────────────────────────────
 *  Physical motion: springs for anything the user initiates, tweened decays for
 *  ambient loops. Nothing teleports; nothing bounces more than once.
 *
 *  TOKENS
 *    springSnappy   — chips, toggles, small controls        (stiff, no bounce)
 *    springSmooth   — cards, sheets, screen content         (soft settle)
 *    springProud    — hero state changes (verdict flips)    (one overshoot)
 *    decaySlow      — ambient loops (scanline, breathing glow)
 *
 *  DURATION CAPS (a11y): reduced-motion users get instant states; the app
 *  respects Settings.Global.ANIMATOR_DURATION_SCALE == 0 automatically because
 *  every duration here is expressed via animate*AsState / Animatable.
 */

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring

object Motion {

    /** Small controls: toggle, chip select, icon morph. Fast, zero bounce. */
    val springSnappy: SpringSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )

    /** Content: cards, list reorders, sheet settle. */
    val springSmooth: SpringSpec<Float> = spring(
        dampingRatio = 0.9f,
        stiffness = 380f,
    )

    /** Hero: verdict flips, shield state changes. One proud overshoot. */
    val springProud: SpringSpec<Float> = spring(
        dampingRatio = 0.62f,
        stiffness = 240f,
    )

    /** Ambient decay for infinite loops (glow breathing, scanline drift). */
    fun <T> decaySlow(): TweenSpec<T> = TweenSpec(
        durationMillis = 2400,
        easing = CubicBezierEasing(0.4f, 0.0f, 0.6f, 1.0f),
    )

    /** Standard easing for finite non-spring transitions. */
    val easeOutExpo = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    val easeInExpo = CubicBezierEasing(0.7f, 0f, 0.84f, 0f)

    // ── Named durations (ms) — keep the vocabulary small ────────────────────
    const val DUR_QUICK = 150
    const val DUR_STANDARD = 300
    const val DUR_SLOW = 450
    const val DUR_HERO = 650

    // ── Hero scanline ────────────────────────────────────────────────────────
    /** Full vertical sweep of the shield scanline, ms. */
    const val SCANLINE_PERIOD_MS = 3200
    /** Scanline rest at top/bottom before reversing (breathing feel). */
    const val SCANLINE_PAUSE_MS = 400
}

/*
 * staggeredEnter(i) — entrance choreography helper.
 * Each item enters 40ms after the previous; total stays under 500ms even for
 * long lists by clamping the delay.
 */
fun staggeredEnter(index: Int): Int = minOf(index * 40, 400)
