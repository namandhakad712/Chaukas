// ============================================================
// MONUMENT/DITHER · Jetpack Compose port (secondary option)
// Exact values from the showcase globals.css. Primary path for
// the Chaukas app is React Native (see tokens.react-native.ts);
// this file exists if any surface ships native Compose.
// ============================================================
package app.chaukas.ui.theme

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

// ---------- Brand signals (per polarity) ----------
data class SignalColors(
    val cobalt: Color, val cobaltBright: Color, val periwinkle: Color, val indigoDeep: Color,
    val amber: Color, val green: Color, val red: Color,
)

val LocalSignals = staticCompositionLocalOf<SignalColors> { error("SignalColors not provided") }
val Signals: SignalColors @Composable get() = LocalSignals.current

private fun lightSignals() = SignalColors(
    cobalt = Color(0xFF2B3FFF), cobaltBright = Color(0xFF5560FF),
    periwinkle = Color(0xFF8E9AF7), indigoDeep = Color(0xFF131A3A),
    amber = Color(0xFFB97E1F), green = Color(0xFF0E9F5D), red = Color(0xFFD6214F),
)

private fun darkSignals() = SignalColors(
    cobalt = Color(0xFF3A4EFF), cobaltBright = Color(0xFF6B7BFF),
    periwinkle = Color(0xFFA6B0FA), indigoDeep = Color(0xFF10173C),
    amber = Color(0xFFD9A441), green = Color(0xFF4ADE80), red = Color(0xFFFF5470),
)

private fun lightScheme() = lightColorScheme(
    primary = PaperInk, onPrimary = PaperCard,
    background = PaperBg, onBackground = PaperInk,
    surface = PaperCard, onSurface = PaperInk,
    surfaceVariant = PaperSec, onSurfaceVariant = PaperMut,
    outline = PaperLine,
)

private fun darkScheme() = darkColorScheme(
    primary = NightInk, onPrimary = NightBg,
    background = NightBg, onBackground = NightInk,
    surface = NightCard, onSurface = NightInk,
    surfaceVariant = NightSec, onSurfaceVariant = NightMut,
    outline = NightLine,
)

/** Root theme wrapper. defaultTheme = dark, as in the showcase. */
@Composable
fun DitherTheme(
    dark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    androidx.compose.runtime.CompositionLocalProvider(
        LocalSignals provides if (dark) darkSignals() else lightSignals(),
    ) {
        MaterialTheme(colorScheme = if (dark) darkScheme() else lightScheme(), content = content)
    }
}
