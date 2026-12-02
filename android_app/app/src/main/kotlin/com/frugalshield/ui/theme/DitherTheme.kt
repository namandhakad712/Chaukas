// ============================================================
// CHAUKAS · DITHER TOKENS — Jetpack Compose port (design/CHAUKAS-DESIGN-KIT)
// Exact port of 01-SPEC/tokens.compose.kt; package adapted to com.frugalshield.
// Hard rules preserved: 0 blur, 0 shadow, hairline strokes,
// one verdict colour per screen.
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

// ---------- Obsidian (dark) ----------
private val ObsidianBg    = Color(0xFF0A0C11)
private val ObsidianSrf   = Color(0xFF10131A)
private val ObsidianSrf2  = Color(0xFF151923)
private val ObsidianInk   = Color(0xFFF2EFE6)
private val ObsidianInk2  = Color(0xFFA7ACB8)
private val ObsidianInk3  = Color(0xFF626877)
private val ObsidianLine  = Color(0xFF252B37)
private val ObsidianLine2 = Color(0xFF39404E)
private val DarkSafe      = Color(0xFF3ECF8E)
private val DarkWarn      = Color(0xFFF0B24A)
private val DarkDan       = Color(0xFFFF5D5D)

// ---------- Alabaster (light) ----------
private val AlabasterBg    = Color(0xFFF6F4EF)
private val AlabasterSrf   = Color(0xFFFFFFFF)
private val AlabasterSrf2  = Color(0xFFFBFAF6)
private val AlabasterInk   = Color(0xFF111318)
private val AlabasterInk2  = Color(0xFF5A6068)
private val AlabasterInk3  = Color(0xFF9BA0AA)
private val AlabasterLine  = Color(0xFFE4E1D8)
private val AlabasterLine2 = Color(0xFFCBC7BB)
private val LightSafe      = Color(0xFF0B6E4F)
private val LightWarn      = Color(0xFF8F5400)
private val LightDan       = Color(0xFF951818)

// ---------- Panic ground (live threat) ----------
private val PanicBg   = Color(0xFF120608)
private val PanicSrf  = Color(0xFF1A0A0D)
private val PanicSrf2 = Color(0xFF220D11)
private val PanicInk  = Color(0xFFFFF3EE)
private val PanicInk2 = Color(0xFFF1B9AF)
private val PanicInk3 = Color(0xFFA96F6B)
private val PanicRed  = Color(0xFFFF5D5D)

// ---------- Brand ground (dither art ramps; never chrome) ----------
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
data class SignalColors(
    val safe: Color, val safeBg: Color, val safeLine: Color,
    val warn: Color, val warnBg: Color, val warnLine: Color,
    val dan: Color,  val danBg: Color,  val danLine: Color,
)

val LocalSignals = staticCompositionLocalOf<SignalColors> { error("SignalColors not provided") }
val Signals: SignalColors @Composable get() = LocalSignals.current

/** Current polarity — PORTING.md §Theme coupling: expose via CompositionLocal. */
val LocalPolarity = staticCompositionLocalOf { true }   // true = dark-side ground (Obsidian/panic)
/** True when the current ground is a dark-side ground (Obsidian or panic). */
@Composable fun isDarkPolarity(): Boolean = LocalPolarity.current

// extra chrome colours the M3 scheme cannot express directly
data class DitherChrome(
    val srf: Color, val srf2: Color,
    val ink2: Color, val ink3: Color,
    val line: Color, val line2: Color,
)
val LocalChrome = staticCompositionLocalOf<DitherChrome> { error("DitherChrome not provided") }
val Chrome: DitherChrome @Composable get() = LocalChrome.current

private fun darkSignals() = SignalColors(
    safe = DarkSafe, safeBg = Color(0x173ECF8E), safeLine = Color(0x613ECF8E),
    warn = DarkWarn, warnBg = Color(0x17F0B24A), warnLine = Color(0x61F0B24A),
    dan  = DarkDan,  danBg  = Color(0x1AFF5D5D), danLine  = Color(0x6BFF5D5D),
)

private fun lightSignals() = SignalColors(
    safe = LightSafe, safeBg = Color(0x120B6E4F), safeLine = Color(0x5C0B6E4F),
    warn = LightWarn, warnBg = Color(0x128F5400), warnLine = Color(0x5C8F5400),
    dan  = LightDan,  danBg  = Color(0x0F951818), danLine  = Color(0x5C951818),
)

private fun darkScheme() = darkColorScheme(
    primary = ObsidianInk, onPrimary = ObsidianBg,
    background = ObsidianBg, onBackground = ObsidianInk,
    surface = ObsidianSrf, onSurface = ObsidianInk,
    surfaceVariant = ObsidianSrf2, onSurfaceVariant = ObsidianInk2,
    outline = ObsidianLine,
)

private fun lightScheme() = lightColorScheme(
    primary = AlabasterInk, onPrimary = AlabasterBg,
    background = AlabasterBg, onBackground = AlabasterInk,
    surface = AlabasterSrf, onSurface = AlabasterInk,
    surfaceVariant = AlabasterSrf2, onSurfaceVariant = AlabasterInk2,
    outline = AlabasterLine,
)

private fun panicScheme() = darkColorScheme(
    primary = PanicInk, onPrimary = PanicBg,
    background = PanicBg, onBackground = PanicInk,
    surface = PanicSrf, onSurface = PanicInk,
    surfaceVariant = PanicSrf2, onSurfaceVariant = PanicInk2,
    outline = PanicRed.copy(alpha = 0.34f),
)

/** Root theme wrapper. `panic` overrides dark/light — the live-threat ground. */
@Composable
fun DitherTheme(
    dark: Boolean = isSystemInDarkTheme(),
    panic: Boolean = false,
    content: @Composable () -> Unit,
) {
    val scheme: ColorScheme = when {
        panic -> panicScheme()
        dark  -> darkScheme()
        else  -> lightScheme()
    }
    val signals = when {
        panic -> SignalColors(PanicRed, Color(0x1FFF5D5D), Color(0x6BFF5D5D),
                              PanicRed, Color(0x1FFF5D5D), Color(0x6BFF5D5D),
                              PanicRed, Color(0x1FFF5D5D), Color(0x6BFF5D5D))
        dark  -> darkSignals()
        else  -> lightSignals()
    }
    val chrome = if (panic) {
        DitherChrome(PanicSrf, PanicSrf2, PanicInk2, PanicInk3,
                     PanicRed.copy(alpha = 0.34f), PanicRed.copy(alpha = 0.5f))
    } else if (dark) {
        DitherChrome(ObsidianSrf, ObsidianSrf2, ObsidianInk2, ObsidianInk3, ObsidianLine, ObsidianLine2)
    } else {
        DitherChrome(AlabasterSrf, AlabasterSrf2, AlabasterInk2, AlabasterInk3, AlabasterLine, AlabasterLine2)
    }

    androidx.compose.runtime.CompositionLocalProvider(
        LocalSignals provides signals,
        LocalChrome provides chrome,
        LocalPolarity provides (panic || dark),
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
