// CHAUKAS · Type — the type law (DESIGN_SPEC.md §2.5).
// Machine truth = IBM Plex Mono uppercase wide-tracked;
// human truth = Instrument Serif; body = Inter.
// Devanagari strings: Android's system fallback renders them in
// Noto Sans Devanagari (the kit ships the same family for the web).
package com.frugalshield.ui.theme

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.unit.sp
import com.frugalshield.R

val PlexMono = FontFamily(
    Font(R.font.plexmono_regular, FontWeight.Normal),
    Font(R.font.plexmono_medium, FontWeight.Medium),
    Font(R.font.plexmono_semibold, FontWeight.SemiBold),
)
val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
)
val InstrumentSerif = FontFamily(
    Font(R.font.instrumentserif_regular, FontWeight.Normal),
    Font(R.font.instrumentserif_italic, FontWeight.Normal, androidx.compose.ui.text.font.FontStyle.Italic),
)
// kit ships Noto Sans Devanagari 500/700 — exposed for Devanagari-first copy
val NotoDevanagari = FontFamily(
    Font(R.font.notodevanagari_medium, FontWeight.Medium),
    Font(R.font.notodevanagari_bold, FontWeight.Bold),
)

private val NoTrim = PlatformTextStyle(includeFontPadding = false)

/** Mono micro-label: 8-11sp uppercase, 0.14em tracking (0.18em for tab labels). */
object Mono {
    @Composable fun Label(size: Int = 9, tracking: Float = 0.14f, color: Color = Color.Unspecified) =
        TextStyle(
            fontFamily = PlexMono, fontWeight = FontWeight.Medium,
            fontSize = size.sp, letterSpacing = size.sp * tracking,
            platformStyle = NoTrim, color = color,
        )
}

/** Serif display: Instrument Serif 400, -0.02em. Sizes per DESIGN_SPEC §2.5. */
object Serif {
    @Composable fun Display(size: Int = 26, color: Color = Color.Unspecified) = TextStyle(
        fontFamily = InstrumentSerif, fontWeight = FontWeight.Normal,
        fontSize = size.sp, lineHeight = (size * 1.05f).sp, letterSpacing = (-0.02 * size).sp,
        platformStyle = NoTrim, color = color,
    )
}

/** Body: Inter 11sp/1.6 (never smaller — DESIGN_SPEC §6). */
@Composable
fun BodyStyle(color: Color = Color.Unspecified) = TextStyle(
    fontFamily = Inter, fontWeight = FontWeight.Normal,
    fontSize = 11.sp, lineHeight = 11.sp * 1.6f,
    platformStyle = NoTrim, color = color,
)

/** Convenience mono text composable used across the 18 screens. */
@Composable
fun MonoText(
    text: String,
    size: Int = 9,
    tracking: Float = 0.14f,
    color: Color = Color.Unspecified,
    weight: FontWeight = FontWeight.Medium,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
) {
    Text(
        text, modifier = modifier, maxLines = maxLines,
        style = TextStyle(
            fontFamily = PlexMono, fontWeight = weight,
            fontSize = size.sp, letterSpacing = size.sp * tracking,
            platformStyle = NoTrim, color = color,
        ),
    )
}
