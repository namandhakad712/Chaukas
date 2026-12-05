// ============================================================
// CHAUKAS · DITHER TOKENS — Jetpack Compose port (design/CHAUKAS-DESIGN-KIT)
// Exact port of 01-SPEC/tokens.compose.kt v2.0 ("showcase-faithful");
// package adapted to com.frugalshield.
//
// v2.0 laws honoured here:
//   · Two grounds only — Monumental night #06070C (default) / Editorial
//     paper #F2F1EC. NO separate panic ground: threat styling (S07/S12)
//     arrives through the engine's alarm ramp + signal-red styling on
//     these same grounds (DESIGN_SPEC §2.3).
//   · Hairlines are alpha-ink: dark rgba(233,231,222,.12) /
//     light rgba(16,16,24,.14).
//   · One verdict colour per screen — signal-green / amber-signal /
//     signal-red resolve per ground (ink-weighted on paper).
// Hard rules preserved: 0 blur, 0 shadow, one verdict colour per screen.
// ============================================================
package com.frugalshield.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// ---------- Editorial paper (light) ----------
private val PaperBg   = Color(0xFFF2F1EC)
private val PaperInk  = Color(0xFF101018)
private val PaperCard = Color(0xFFFBFAF7)
private val PaperSec  = Color(0xFFE8E6DF)
private val PaperMut  = Color(0xFF5C5F70)
private val PaperLine = Color(0x24101018) // 14% ink
private val PaperRing = Color(0xFF2B3FFF)

// ---------- Monumental night (dark) ----------
private val NightBg   = Color(0xFF06070C)
private val NightInk  = Color(0xFFE9E7DE)
private val NightCard = Color(0xFF0C0E16)
private val NightSec  = Color(0xFF14161F)
private val NightMut  = Color(0xFF8B8FA3)
private val NightLine = Color(0x1FE9E7DE) // 12% ink
private val NightRing = Color(0xFF6B7BFF)

// ---------- Brand world (art + kickers + dots; never chrome bg) ----------
object BrandGround {
    val cobaltDark = Color(0xFF3A4EFF);  val cobaltLight = Color(0xFF2B3FFF)
    val cobaltBrightDark = Color(0xFF6B7BFF); val cobaltBrightLight = Color(0xFF5560FF)
    val periwinkleDark = Color(0xFFA6B0FA); val periwinkleLight = Color(0xFF8E9AF7)
    val indigoDeepDark = Color(0xFF10173C); val indigoDeepLight = Color(0xFF131A3A)
    // showcase signal set (globals.css) — used by terminal caret, focus ring, tab dots
    val amberDark = Color(0xFFD9A441);  val amberLight = Color(0xFFB97E1F)
    val greenDark = Color(0xFF4ADE80);  val greenLight = Color(0xFF0E9F5D)
    val redDark = Color(0xFFFF5470);    val redLight = Color(0xFFD6214F)
}

// ---------- Signal semantic set ----------
// Verdict colours resolve per ground. Badge tinting follows the showcase
// utilities (border-signal-*/40 over bg-signal-*/10) — derived by alpha,
// never re-picked hues.
data class SignalColors(
    val safe: Color, val safeBg: Color, val safeLine: Color,
    val warn: Color, val warnBg: Color, val warnLine: Color,
    val dan: Color,  val danBg: Color,  val danLine: Color,
    val cobalt: Color, val ring: Color,
)

val LocalSignals = staticCompositionLocalOf<SignalColors> { error("SignalColors not provided") }
val Signals: SignalColors @Composable get() = LocalSignals.current

/** Current polarity — PORTING.md §Theme coupling: expose via CompositionLocal. */
val LocalPolarity = staticCompositionLocalOf { true }   // true = Monumental night
/** True when the current ground is Monumental night (dark). */
@Composable fun isDarkPolarity(): Boolean = LocalPolarity.current

// extra chrome colours the M3 scheme cannot express directly
// (v2 ground names mapped: srf=card, srf2=secondary, ink2=muted,
//  ink3=muted tertiary, line=border, line2=stronger border)
data class DitherChrome(
    val srf: Color, val srf2: Color,
    val ink2: Color, val ink3: Color,
    val line: Color, val line2: Color,
)
val LocalChrome = staticCompositionLocalOf<DitherChrome> { error("DitherChrome not provided") }
val Chrome: DitherChrome @Composable get() = LocalChrome.current

private fun darkSignals() = SignalColors(
    safe = BrandGround.greenDark, safeBg = BrandGround.greenDark.copy(alpha = 0.10f), safeLine = BrandGround.greenDark.copy(alpha = 0.40f),
    warn = BrandGround.amberDark, warnBg = BrandGround.amberDark.copy(alpha = 0.10f), warnLine = BrandGround.amberDark.copy(alpha = 0.40f),
    dan  = BrandGround.redDark,   danBg  = BrandGround.redDark.copy(alpha = 0.10f),   danLine  = BrandGround.redDark.copy(alpha = 0.40f),
    // VISUAL-REVIEW-v2.4 fix#3: cobaltDark measured 3.56:1 on the dark
    // ground — the spec's own cobaltBrightDark (5.66:1) replaces it for
    // every dark-polarity kicker/voice span. Brand-shift zero: the hue is
    // already a §2.4 token.
    cobalt = BrandGround.cobaltBrightDark, ring = NightRing,
)

private fun lightSignals() = SignalColors(
    safe = BrandGround.greenLight, safeBg = BrandGround.greenLight.copy(alpha = 0.10f), safeLine = BrandGround.greenLight.copy(alpha = 0.40f),
    warn = BrandGround.amberLight, warnBg = BrandGround.amberLight.copy(alpha = 0.10f), warnLine = BrandGround.amberLight.copy(alpha = 0.40f),
    dan  = BrandGround.redLight,   danBg  = BrandGround.redLight.copy(alpha = 0.10f),   danLine  = BrandGround.redLight.copy(alpha = 0.40f),
    cobalt = BrandGround.cobaltLight, ring = PaperRing,
)

// v2.7 perf: the two grounds + their signal/chrome sets are immutable —
// built ONCE (lazy) instead of re-allocated on every theme composition.
private val DarkScheme by lazy {
    darkColorScheme(
        primary = NightInk, onPrimary = NightBg,
        background = NightBg, onBackground = NightInk,
        surface = NightCard, onSurface = NightInk,
        surfaceVariant = NightSec, onSurfaceVariant = NightMut,
        outline = NightLine,
    )
}
private val LightScheme by lazy {
    lightColorScheme(
        primary = PaperInk, onPrimary = PaperCard,
        background = PaperBg, onBackground = PaperInk,
        surface = PaperCard, onSurface = PaperInk,
        surfaceVariant = PaperSec, onSurfaceVariant = PaperMut,
        outline = PaperLine,
    )
}
private val DarkSignals by lazy { darkSignals() }
private val LightSignals by lazy { lightSignals() }
private val DarkChrome by lazy {
    DitherChrome(
        srf = NightCard, srf2 = NightSec,
        ink2 = NightMut, ink3 = NightMut.copy(alpha = 0.62f),
        line = NightLine, line2 = NightInk.copy(alpha = 0.24f),
    )
}
private val LightChrome by lazy {
    DitherChrome(
        srf = PaperCard, srf2 = PaperSec,
        ink2 = PaperMut, ink3 = PaperMut.copy(alpha = 0.62f),
        line = PaperLine, line2 = PaperInk.copy(alpha = 0.28f),
    )
}

/** Root theme wrapper. Two grounds, no panic ground (v2.0 §2.3). */
@Composable
fun DitherTheme(
    dark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val scheme: ColorScheme = if (dark) DarkScheme else LightScheme
    val signals = if (dark) DarkSignals else LightSignals
    val chrome = if (dark) DarkChrome else LightChrome

    androidx.compose.runtime.CompositionLocalProvider(
        LocalSignals provides signals,
        LocalChrome provides chrome,
        LocalPolarity provides dark,
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
