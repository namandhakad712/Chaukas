// CHAUKAS · ATOMS — Compose port of 04-COMPONENTS/atoms.tsx + quant-matrix.tsx
// The 9 primitives every screen is built from + the amber quant grid.
// Laws: 0 blur / 0 shadow / hairline strokes / one verdict colour per screen.
package com.frugalshield.ui.kit

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.frugalshield.ui.theme.BodyStyle
import com.frugalshield.ui.theme.BrandGround
import com.frugalshield.ui.theme.Chrome
import com.frugalshield.ui.theme.InstrumentSerif
import com.frugalshield.ui.theme.MonoText
import com.frugalshield.ui.theme.PlexMono
import com.frugalshield.ui.theme.Serif
import com.frugalshield.ui.theme.Signals
import com.frugalshield.ui.theme.isDarkPolarity
import kotlin.math.abs
import kotlin.math.sin

// ---------- phone chrome ----------

/** Status bar: time left, pulse dot + SHIELD/THREAT centre, carrier right. 9px mono.
 *  Edge-to-edge: the status-bar inset is applied HERE so every screen is safe. */
@Composable
fun StatusBar(threat: Boolean = false) {
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 1f, targetValue = 0.45f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulse",
    )
    Row(
        Modifier.fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // QA-2 re-audit: the fabricated "09:41 · JIO 4G · 87%" chrome is gone —
        // mono = machine truth, so the clock is the REAL clock and the right
        // label states only what the app actually knows
        MonoText(
            java.text.SimpleDateFormat("HH:mm", java.util.Locale.US)
                .format(java.util.Date()),
            size = 9, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f),
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(Modifier.size(6.dp).graphicsLayer { alpha = pulse }.clip(CircleShape)
                .background(if (threat) Signals.dan else Signals.safe))
            MonoText(
                (if (threat) "THREAT DETECTED" else "SHIELD · ON-DEVICE"),
                size = 8, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

enum class Tab(val label: String) { SHIELD("SHIELD"), FEED("FEED"), FAMILY("FAMILY"), MORE("MORE") }

/** Bottom tab bar — 48dp rows, 8px mono 0.18em, active dot cobalt.
 *  Kit law: border-t ONLY (no side/bottom hairlines) + nav-bar inset built in. */
@Composable
fun TabBar(active: Tab, go: (Tab) -> Unit) {
    val cobalt = if (isDarkPolarity()) BrandGround.cobaltDark else BrandGround.cobaltLight
    Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
        Box(
            Modifier.fillMaxWidth().height(1.dp)
                .background(Chrome.line),
        )
        Row(
            Modifier.fillMaxWidth()
                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.95f))
                .heightIn(min = 48.dp),
        ) {
            Tab.entries.forEach { t ->
                val on = t == active
                Column(
                    Modifier.weight(1f).height(48.dp).clickable { go(t) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(Modifier.size(4.dp).clip(CircleShape)
                        .background(if (on) cobalt else Chrome.line))
                    Spacer(Modifier.height(4.dp))
                    MonoText(t.label, size = 8, tracking = 0.18f,
                        color = if (on) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** Section head: mono kicker cobalt + serif 26px/1.05 headline + optional sub. */
@Composable
fun ScreenHead(kicker: String, title: String, sub: String? = null) {
    Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp, top = 16.dp)) {
        MonoText(kicker, size = 9,
            color = if (isDarkPolarity()) BrandGround.cobaltDark else BrandGround.cobaltLight)
        Spacer(Modifier.height(8.dp))
        Text(title, style = Serif.Display(26))
        if (sub != null) {
            Spacer(Modifier.height(8.dp))
            Text(sub, style = BodyStyle(MaterialTheme.colorScheme.onSurfaceVariant))
        }
    }
}

// ---------- verdict badge ----------

enum class RiskLevel(val label: String) { CRITICAL("CRITICAL"), SUSPECT("SUSPECT"), SAFE("SAFE") }

/** Verdict badge — tinted pill + dot, 8px mono uppercase. One glance, one colour. */
@Composable
fun RiskBadge(level: RiskLevel) {
    val s = Signals
    val (fg, bg, line) = when (level) {
        RiskLevel.CRITICAL -> Triple(s.dan, s.danBg, s.danLine)
        RiskLevel.SUSPECT -> Triple(s.warn, s.warnBg, s.warnLine)
        RiskLevel.SAFE -> Triple(s.safe, s.safeBg, s.safeLine)
    }
    Row(
        Modifier.clip(RoundedCornerShape(999.dp))
            .background(bg).border(1.dp, line, RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(4.dp).clip(CircleShape).background(fg))
        MonoText(level.label, size = 8, color = fg)
    }
}

// ---------- pill buttons ----------

enum class PillTone { PRIMARY, GHOST, DANGER, SUCCESS, OUTLINE_DANGER }
enum class PillSize { MD, SM }

/** Pill — h-44 primary / h-32 small; mono uppercase 0.16em. Primary = inverted chip. */
@Composable
fun Pill(
    text: String,
    modifier: Modifier = Modifier,
    tone: PillTone = PillTone.PRIMARY,
    size: PillSize = PillSize.MD,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val bg: Color; val fg: Color; val border: Color?
    when (tone) {
        PillTone.PRIMARY -> {
            bg = MaterialTheme.colorScheme.primary; fg = MaterialTheme.colorScheme.onPrimary; border = null
        }
        PillTone.GHOST -> {
            bg = MaterialTheme.colorScheme.surface; fg = MaterialTheme.colorScheme.onBackground; border = Chrome.line
        }
        // VISUAL-REVIEW-v2.4 fix#1: Signals.dan fails dark-polarity contrast
        // (2.91:1) under the most safety-critical actions in the product —
        // the deep alarm red passes on BOTH grounds (4.69:1), same hue family
        PillTone.DANGER -> { bg = Color(0xFFD6214F); fg = Color(0xFFFFF5F7); border = null }
        PillTone.SUCCESS -> { bg = Signals.safe; fg = Color(0xFF04120A); border = null }
        PillTone.OUTLINE_DANGER -> { bg = Color.Transparent; fg = Signals.dan; border = Signals.dan.copy(alpha = 0.5f) }
    }
    val fs = if (size == PillSize.MD) 10 else 9
    Box(
        modifier
            .heightIn(min = if (size == PillSize.MD) 44.dp else 32.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (enabled) bg else bg.copy(alpha = 0.5f))
            .then(if (border != null) Modifier.border(1.dp, border, RoundedCornerShape(999.dp)) else Modifier)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = if (size == PillSize.MD) 20.dp else 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        MonoText(text, size = fs, tracking = 0.16f, color = fg, weight = FontWeight.Medium)
    }
}

// ---------- switch ----------

/** Signal-green switch — 20×36 track, 14dp hard thumb; ON thumb flips dark. */
@Composable
fun KitSwitch(on: Boolean, onChange: (Boolean) -> Unit, label: String = "") {
    Box(
        Modifier.width(36.dp).height(20.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (on) Signals.safe else MaterialTheme.colorScheme.surfaceVariant)
            .then(if (!on) Modifier.border(1.dp, Chrome.line, RoundedCornerShape(999.dp)) else Modifier)
            .clickable { onChange(!on) },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier.padding(start = if (on) 19.dp else 3.dp)
                .size(14.dp).clip(CircleShape)
                .background(if (on) Color(0xFF04120A) else MaterialTheme.colorScheme.onSurfaceVariant),
        )
    }
}

// ---------- segmented control ----------

/** Seg — radiogroup pills on srf2; active segment inverted. 8px mono 0.14em. */
@Composable
fun Seg(options: List<String>, value: String, onChange: (String) -> Unit, label: String = "") {
    Row(
        Modifier.clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, Chrome.line, RoundedCornerShape(999.dp))
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEach { o ->
            val on = o == value
            Box(
                Modifier.height(28.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (on) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .clickable { onChange(o) }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                MonoText(o, size = 8,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// ---------- hairline card + terminal ----------

/** Hairline card — rounded 12dp, 1px line, srf fill, p-12. The ONLY card. */
@Composable
fun HairRow(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, Chrome.line, RoundedCornerShape(12.dp))
            .padding(12.dp),
        content = content,
    )
}

/** Terminal block — mono 9.5px/1.8, cobalt blinking caret. System truth lives here. */
@Composable
fun Term(
    lines: List<String>,
    modifier: Modifier = Modifier,
    highlight: Map<Int, Color> = emptyMap(),
    footer: String? = null,
) {
    val caret by rememberInfiniteTransition(label = "caret").animateFloat(
        initialValue = 1f, targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(500, easing = LinearEasing), RepeatMode.Reverse),
        label = "caret",
    )
    Column(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, Chrome.line, RoundedCornerShape(8.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        lines.forEachIndexed { i, ln ->
            Text(
                ln,
                style = TextStyle(
                    fontFamily = PlexMono, fontSize = 9.5.sp, lineHeight = 9.5.sp * 1.8f,
                    color = highlight[i] ?: MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
        // kit verdict panel footer: hairline + smaller dim model line (screens.tsx:740)
        if (footer != null) {
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Chrome.line))
            Spacer(Modifier.height(6.dp))
            Text(
                footer,
                style = TextStyle(
                    fontFamily = PlexMono, fontSize = 8.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                ),
            )
        }
        Spacer(Modifier.height(2.dp))
        Box(Modifier.size(width = 6.dp, height = 10.dp).graphicsLayer { alpha = if (caret > 0.5f) 1f else 0f }
            .background(if (isDarkPolarity()) BrandGround.cobaltDark else BrandGround.cobaltLight))
    }
}

// ---------- quant matrix (T4 DNA) ----------

private val AMBER_CELLS = listOf(0xFFD9A441.toInt(), 0xFFB45309.toInt(), 0xFFE5C06B.toInt(), 0xFF8A6A2F.toInt(), 0xFFC48F36.toInt())
private val GREEN_CELLS = listOf(0xFF16A34A.toInt(), 0xFF15803D.toInt(), 0xFF22C55E.toInt())

/** Amber numbered quantization matrix — text-as-texture, cells re-roll live. */
@Composable
fun QuantMatrix(compact: Boolean = false, modifier: Modifier = Modifier) {
    val cols = if (compact) 7 else 10
    val rows = if (compact) 7 else 8
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) { kotlinx.coroutines.delay(1400); tick++ }
    }
    val cells = remember(tick, cols, rows) {
        List(cols * rows) { i ->
            val s = abs(sin(i * 12.9898f + tick * 4.7f) * 43758.5453f) % 1
            val active = s > 0.42f
            Triple(
                (s * 99).toInt(),
                if (active) AMBER_CELLS[(s * 40).toInt() % 5] else GREEN_CELLS[(s * 30).toInt() % 3],
                !active,
            )
        }
    }
    // kit quant-matrix.tsx: p-1 (4dp) frame + the 2dp ink spine on the left
    // edge (border-[#e9e7de]/70) — the editorial signature
    Box(modifier.background(Color(0xFF0C1512)).padding(4.dp)) {
        Column(Modifier.fillMaxSize()) {
            repeat(rows) { r ->
                Row(Modifier.weight(1f)) {
                    repeat(cols) { c ->
                        val (v, bg, dim) = cells[r * cols + c]
                        Box(Modifier.weight(1f).fillMaxHeight().padding(0.5.dp).background(
                            if (dim) Color(0x2916A34A.toInt()) else Color(bg))) {
                            Text(
                                "%02d".format(v),
                                style = TextStyle(fontFamily = PlexMono, fontSize = 8.sp, fontWeight = FontWeight.Medium),
                                color = if (dim) Color(0xAA4ADE80) else Color(0xFF0C1512),
                                modifier = Modifier.align(Alignment.Center),
                            )
                        }
                    }
                }
            }
        }
        // 2dp ink spine, 70% ink — left edge, inside the frame
        Box(
            Modifier.align(Alignment.CenterStart)
                .fillMaxHeight().width(2.dp)
                .background(Color(0xB3E9E7DE)),
        )
    }
}
