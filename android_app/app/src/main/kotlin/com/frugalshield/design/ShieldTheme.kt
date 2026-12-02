package com.frugalshield.design

/*
 * ─────────────────────────────────────────────────────────────────────────────
 *  SHIELD NOIR — Theme entry point
 * ─────────────────────────────────────────────────────────────────────────────
 *  Single source of truth for the app's look. Dark-first: the dark scheme is
 *  the canonical brand; light is the accessibility concession.
 */

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Corner radius family — soft-but-serious; consistent across every surface. */
val ShieldShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private val DarkExtended = ShieldExtendedColors(
    gradientVoid = listOf(Color(0xFF07090F), Color(0xFF0B0E16)),
    gradientTrust = listOf(Color(0xFF14B8A6), Color(0xFF0B7A6E)),
    gradientAlarm = listOf(Color(0xFFF97316), Color(0xFF9A3412)),
    gradientAi = listOf(Color(0xFF8B5CF6), Color(0xFF6D28D9)),
    hairline = Color(0xFF2A3247),
    inkFaint = Color(0xFF8792AB),
    scanline = Color(0xFF3CD6C4),
    glowTrust = Color(0xFF14B8A6).copy(alpha = 0.45f),
    glowAlarm = Color(0xFFF97316).copy(alpha = 0.45f),
    severitySafe = Color(0xFF22C55E),
    severityCaution = Color(0xFFF59E0B),
    severityHigh = Color(0xFFF97316),
    severityCritical = Color(0xFFEF4444),
)

private val LightExtended = ShieldExtendedColors(
    gradientVoid = listOf(Color(0xFFF6F7FB), Color(0xFFEEF0F7)),
    gradientTrust = listOf(Color(0xFF0D9488), Color(0xFF14B8A6)),
    gradientAlarm = listOf(Color(0xFFEA580C), Color(0xFFF97316)),
    gradientAi = listOf(Color(0xFF7C3AED), Color(0xFF8B5CF6)),
    hairline = Color(0xFFC9CFDE),
    inkFaint = Color(0xFF545E76),
    scanline = Color(0xFF0D9488),
    glowTrust = Color(0xFF14B8A6).copy(alpha = 0.30f),
    glowAlarm = Color(0xFFF97316).copy(alpha = 0.30f),
    severitySafe = Color(0xFF15803D),
    severityCaution = Color(0xFFB45309),
    severityHigh = Color(0xFFC2410C),
    severityCritical = Color(0xFFB91C1C),
)

@Composable
fun FrugalShieldTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val extended = if (darkTheme) DarkExtended else LightExtended
    CompositionLocalProvider(LocalExtendedColors provides extended) {
        MaterialTheme(
            colorScheme = if (darkTheme) ShieldNoirDark else ShieldNoirLight,
            typography = ShieldTypography,
            shapes = ShieldShapes,
            content = content,
        )
    }
}
