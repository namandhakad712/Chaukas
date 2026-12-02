package com.frugalshield.design

/*
 * ─────────────────────────────────────────────────────────────────────────────
 *  SHIELD NOIR — FrugalShield Design System
 * ─────────────────────────────────────────────────────────────────────────────
 *  A dark-first, trust-and-alarm system for a consumer security product.
 *
 *  PRINCIPLES
 *  1. Calm by default, loud when it matters. 90% of the app is a quiet deep-
 *     space surface; only threats get saturated lava-amber and motion.
 *  2. One hero per screen. The scan shield is the brand; everything else
 *     recedes behind it (60-30-10).
 *  3. Physical motion. Springs, not tweens; nothing teleports.
 *  4. Vernacular-first. Every surface is designed for 8 Indian scripts at
 *     12sp minimum; no text is an afterthought.
 *
 *  COLOR
 *  - Base: near-black blues that stay warm under OLED (no pure #000).
 *  - Trust: electric cyan family (system healthy, on-device, benign).
 *  - Alarm: lava amber family (threat, coercion, action).
 *  - Elevation via surface tints + hairlines, never drop shadows.
 */

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// ── Core palette ─────────────────────────────────────────────────────────────

private val Void = Color(0xFF07090F)          // app background — deep space, warm black
private val Surface950 = Color(0xFF0B0E16)    // cards level 0
private val Surface900 = Color(0xFF111522)    // cards level 1
private val Surface800 = Color(0xFF181D2E)    // cards level 2 / inputs
private val Surface700 = Color(0xFF232A40)    // pressed / chips
private val Hairline = Color(0xFF2A3247)      // 1dp outlines

private val Ink100 = Color(0xFFF4F6FB)        // primary text
private val Ink300 = Color(0xFFC6CDDD)        // secondary text
private val Ink500 = Color(0xFF8792AB)        // tertiary text / icons
private val Ink700 = Color(0xFF545E76)        // disabled / dividers

// Trust — electric cyan (system healthy, on-device inference, benign verdicts)
private val Trust300 = Color(0xFF7FE8DC)
private val Trust400 = Color(0xFF3CD6C4)
private val Trust500 = Color(0xFF14B8A6)
private val Trust600 = Color(0xFF0D9488)

// Alarm — lava amber (threat, digital-arrest language, destructive actions)
private val Alarm300 = Color(0xFFFFD166)
private val Alarm400 = Color(0xFFFB923C)
private val Alarm500 = Color(0xFFF97316)
private val Alarm600 = Color(0xFFEA580C)
private val Alarm700 = Color(0xFFC2410C)

// Accent — signal violet (AI / neural features, tertiary brand moments)
private val Ai300 = Color(0xFFC4B5FD)
private val Ai400 = Color(0xFFA78BFA)
private val Ai500 = Color(0xFF8B5CF6)

// Semantic verdict colors — one glance, no reading required
val ScamRed = Color(0xFFEF4444)
val ScamRedDark = Color(0xFFB91C1C)
val SafeGreen = Color(0xFF22C55E)
val WarningAmber = Color(0xFFF59E0B)

// ── Schemes ──────────────────────────────────────────────────────────────────

val ShieldNoirDark = darkColorScheme(
    primary = Trust400,
    onPrimary = Color(0xFF04211D),
    primaryContainer = Trust600,
    onPrimaryContainer = Trust300,
    secondary = Alarm400,
    onSecondary = Color(0xFF2A1305),
    secondaryContainer = Alarm700,
    onSecondaryContainer = Alarm300,
    tertiary = Ai400,
    onTertiary = Color(0xFF1D1240),
    tertiaryContainer = Ai500,
    onTertiaryContainer = Ai300,
    background = Void,
    onBackground = Ink100,
    surface = Surface950,
    onSurface = Ink100,
    surfaceVariant = Surface900,
    onSurfaceVariant = Ink300,
    surfaceTint = Trust400,
    outline = Hairline,
    outlineVariant = Ink700,
    error = ScamRed,
    onError = Color(0xFFFFFFFF),
    errorContainer = ScamRedDark,
    onErrorContainer = Color(0xFFFECACA),
    scrim = Color(0xE6000000),
)

val ShieldNoirLight = lightColorScheme(
    primary = Trust600,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Trust300,
    onPrimaryContainer = Color(0xFF033B35),
    secondary = Alarm600,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Alarm300,
    onSecondaryContainer = Color(0xFF3B1704),
    tertiary = Ai500,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Ai300,
    onTertiaryContainer = Color(0xFF2A1A55),
    background = Color(0xFFF6F7FB),
    onBackground = Color(0xFF141826),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF141826),
    surfaceVariant = Color(0xFFEEF0F7),
    onSurfaceVariant = Color(0xFF454E63),
    outline = Color(0xFFC9CFDE),
    outlineVariant = Color(0xFFE2E6EF),
    error = Color(0xFFB91C1C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFDE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    scrim = Color(0x33000000),
)

// ── Extended palette (beyond M3 ColorScheme) ─────────────────────────────────

data class ShieldExtendedColors(
    val gradientVoid: List<Color>,      // background canvas gradient
    val gradientTrust: List<Color>,     // healthy-state hero gradient
    val gradientAlarm: List<Color>,     // threat-state hero gradient
    val gradientAi: List<Color>,        // AI-feature gradient
    val hairline: Color,
    val inkFaint: Color,
    val scanline: Color,                // hero scan animation tint
    val glowTrust: Color,               // outer glow for trust states
    val glowAlarm: Color,
    val severitySafe: Color,
    val severityCaution: Color,
    val severityHigh: Color,
    val severityCritical: Color,
)

val LocalExtendedColors = staticCompositionLocalOf {
    ShieldExtendedColors(
        gradientVoid = listOf(Void, Surface950),
        gradientTrust = listOf(Trust500, Color(0xFF0B7A6E)),
        gradientAlarm = listOf(Alarm500, Color(0xFF9A3412)),
        gradientAi = listOf(Ai500, Color(0xFF6D28D9)),
        hairline = Hairline,
        inkFaint = Ink500,
        scanline = Trust400,
        glowTrust = Trust500.copy(alpha = 0.45f),
        glowAlarm = Alarm500.copy(alpha = 0.45f),
        severitySafe = SafeGreen,
        severityCaution = WarningAmber,
        severityHigh = Alarm500,
        severityCritical = ScamRed,
    )
}

@Composable
fun shieldExtended(): ShieldExtendedColors = LocalExtendedColors.current

// Re-export for call sites that want a one-liner
val ColorScheme.extended: ShieldExtendedColors
    @Composable get() = LocalExtendedColors.current
