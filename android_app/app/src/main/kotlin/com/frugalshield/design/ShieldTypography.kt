package com.frugalshield.design

/*
 * ─────────────────────────────────────────────────────────────────────────────
 *  SHIELD NOIR — Typography
 * ─────────────────────────────────────────────────────────────────────────────
 *  A modular type scale on an 8dp grid. Sizes are in sp (scale with the user's
 *  font-size preference — non-negotiable for a mass-market security app used
 *  by grandparents).
 *
 *  SCALE (major-third-ish, tuned to 8pt grid)
 *    Display / Hero numbers .... 57/64sp  — verdict probabilities, hero states
 *    H1 ......................... 32/38sp  — screen titles
 *    H2 ......................... 24/30sp  — section headers
 *    H3 ......................... 19/26sp  — card titles
 *    Body Large ................. 16/24sp  — primary reading
 *    Body ....................... 14/21sp  — default
 *    Label ...................... 12/16sp  — chips, meta (absolute minimum
 *                                            for ANY text; never smaller)
 *
 *  INDIC COMPENSATION — Devanagari/Bengali/Tamil etc. need more vertical space
 *  than Latin. We never hardcode line-heights below the scale; composables use
 *  these styles only. `fontFeatureSettings` enables tabular numbers for
 *  probabilities so digits don't dance as they animate.
 */

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private const val TFN = "tnum"   // tabular numerals (no digit dance while animating)

/** The Shield Noir type scale. Named singleton — members resolve everywhere. */
object Type {

    val display = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 57.sp,
        lineHeight = 64.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = TFN,
    )

    val h1 = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.25).sp,
    )

    val h2 = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = 0.sp,
    )

    val h3 = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.1.sp,
    )

    val bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.1.sp,
    )

    val body = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.15.sp,
    )

    val label = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp,
    )

    /** Numerals inside verdict meters (tabular, no jitter while counting up). */
    val metric = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 44.sp,
        lineHeight = 48.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = TFN,
    )
}

/** Material 3 typography wired to the Shield scale. */
val ShieldTypography = Typography(
    displayLarge = Type.display,
    displayMedium = Type.metric,
    displaySmall = Type.h1,
    headlineLarge = Type.h1,
    headlineMedium = Type.h2,
    headlineSmall = Type.h3,
    titleLarge = Type.h3,
    titleMedium = Type.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
    titleSmall = Type.body.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = Type.bodyLarge,
    bodyMedium = Type.body,
    bodySmall = Type.label,
    labelLarge = Type.body.copy(fontWeight = FontWeight.Medium),
    labelMedium = Type.label,
    labelSmall = Type.label.copy(fontSize = 11.sp, lineHeight = 14.sp),
)
