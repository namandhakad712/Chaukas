package com.frugalshield.design

/*
 * ─────────────────────────────────────────────────────────────────────────────
 *  SHIELD NOIR — Component library
 * ─────────────────────────────────────────────────────────────────────────────
 *  The small set of primitives every screen is built from. If a screen needs a
 *  visual that isn't here, the design is drifting — extend the system, don't
 *  inline one-offs.
 */

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// ── Severity model ───────────────────────────────────────────────────────────

enum class Severity { SAFE, CAUTION, HIGH, CRITICAL }

@Composable
fun Severity.color(): Color = when (this) {
    Severity.SAFE -> shieldExtended().severitySafe
    Severity.CAUTION -> shieldExtended().severityCaution
    Severity.HIGH -> shieldExtended().severityHigh
    Severity.CRITICAL -> shieldExtended().severityCritical
}

// ── Surfaces ─────────────────────────────────────────────────────────────────

/** Alias keeping the param list honest (Column scope inside the card). */
typealias ColumnScopeContent = @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit

/** Level-1 card: surface tint + hairline. The workhorse surface. */
@Composable
fun ShieldCard(
    modifier: Modifier = Modifier,
    corner: Dp = 20.dp,
    content: ColumnScopeContent,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(corner))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, shieldExtended().hairline, RoundedCornerShape(corner))
            .padding(20.dp),
    ) { content() }
}

/**
 * Hero card: the one big gradient element allowed per screen. Used for the
 * shield status hero, the verdict hero, and the AI-mode hero.
 */
@Composable
fun HeroCard(
    gradient: List<Color>,
    modifier: Modifier = Modifier,
    corner: Dp = 28.dp,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
) {
    val glow = gradient.first().copy(alpha = 0.20f)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(corner))
            .drawBehind {
                drawRect(Brush.linearGradient(gradient))
                // inner hairline for definition against the dark canvas
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.08f),
                    cornerRadius = CornerRadius(corner.toPx(), corner.toPx()),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
            .padding(24.dp),
    ) {
        // ambient glow blooming below the card
        Box(
            Modifier
                .matchParentSize()
                .drawBehind { drawRect(glow) },
        )
        content()
    }
}

// ── Hero shield with scanline ────────────────────────────────────────────────

/**
 * The brand hero: a breathing shield outline with a scanline sweeping it.
 * State-driven: [scanning] runs the sweep (model busy), otherwise it rests.
 */
@Composable
fun ScanShield(
    size: Dp = 96.dp,
    scanning: Boolean,
    tint: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "scan")
    val sweep by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(Motion.SCANLINE_PERIOD_MS, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "sweep",
    )
    val breath by infinite.animateFloat(
        initialValue = 0.85f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breath",
    )
    val sweepAlpha by animateFloatAsState(
        targetValue = if (scanning) 1f else 0f,
        animationSpec = Motion.springSmooth,
        label = "sweepAlpha",
    )

    Box(
        modifier
            .size(size)
            .drawBehind {
                val w = this.size.width
                val h = this.size.height
                val stroke = 3.dp.toPx()
                // shield silhouette: simple heraldic shape from a rounded path
                val path = Path().apply {
                    moveTo(w * 0.5f, h * 0.06f)
                    cubicTo(w * 0.72f, h * 0.14f, w * 0.88f, h * 0.16f, w * 0.9f, h * 0.18f)
                    cubicTo(w * 0.9f, h * 0.55f, w * 0.78f, h * 0.82f, w * 0.5f, h * 0.95f)
                    cubicTo(w * 0.22f, h * 0.82f, w * 0.1f, h * 0.55f, w * 0.1f, h * 0.18f)
                    cubicTo(w * 0.12f, h * 0.16f, w * 0.28f, h * 0.14f, w * 0.5f, h * 0.06f)
                    close()
                }
                // breathing outline
                drawPath(
                    path,
                    color = tint.copy(alpha = 0.9f * breath),
                    style = Stroke(stroke),
                )
                // fill wash
                drawPath(path, color = tint.copy(alpha = 0.08f))
                // scanline: horizontal beam at sweep position with gradient falloff
                if (sweepAlpha > 0.01f) {
                    val y = h * (0.08f + 0.84f * sweep)
                    drawLine(
                        color = tint.copy(alpha = 0.9f * sweepAlpha),
                        start = Offset(w * 0.14f, y),
                        end = Offset(w * 0.86f, y),
                        strokeWidth = 2.dp.toPx(),
                    )
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(tint.copy(alpha = 0.22f * sweepAlpha), Color.Transparent),
                            startY = y,
                            endY = y + 14.dp.toPx(),
                        ),
                        topLeft = Offset(w * 0.1f, y),
                        size = androidx.compose.ui.geometry.Size(w * 0.8f, 14.dp.toPx()),
                    )
                }
            },
    )
}

// ── Badges & chips ───────────────────────────────────────────────────────────

/** Severity pill with a status dot — used on verdict cards and history rows. */
@Composable
fun SeverityBadge(severity: Severity, label: String, modifier: Modifier = Modifier) {
    val c = severity.color()
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(c.copy(alpha = 0.14f))
            .border(1.dp, c.copy(alpha = 0.55f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(c))
        Text(label, style = MaterialTheme.typography.labelMedium, color = c)
    }
}

/** Language selector chip (native script name + Latin name). */
@Composable
fun LanguageChip(
    nativeName: String,
    latinName: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer
    else MaterialTheme.colorScheme.surface
    val border = if (selected) MaterialTheme.colorScheme.primary
    else shieldExtended().hairline
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            nativeName,
            style = MaterialTheme.typography.titleMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface,
        )
        Text(
            latinName,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ── Buttons ──────────────────────────────────────────────────────────────────

/** Primary CTA: full-width gradient, proud press spring. */
@Composable
fun GradientButton(
    text: String,
    gradient: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val alpha = if (enabled) 1f else 0.4f
    Box(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .drawBehind {
                drawRect(Brush.linearGradient(gradient.map { it.copy(alpha = alpha) }))
            }
            .border(
                1.dp,
                Color.White.copy(alpha = 0.14f * alpha),
                RoundedCornerShape(16.dp),
            )
            .padding(horizontal = 24.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.titleMedium,
            color = Color(0xFF06110F).copy(alpha = alpha),
            textAlign = TextAlign.Center,
        )
    }
}

// ── Meters ───────────────────────────────────────────────────────────────────

/** Animated horizontal severity meter (0..1) with a tick at the threshold. */
@Composable
fun SeverityMeter(
    fraction: Float,
    threshold: Float,
    modifier: Modifier = Modifier,
) {
    val animated by animateFloatAsState(fraction, animationSpec = Motion.springProud, label = "meter")
    val color = when {
        fraction >= 0.85f -> shieldExtended().severityCritical
        fraction >= 0.6f -> shieldExtended().severityHigh
        fraction >= 0.35f -> shieldExtended().severityCaution
        else -> shieldExtended().severitySafe
    }
    Column(modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .drawBehind {
                    val w = size.width * animated
                    drawRect(
                        brush = Brush.horizontalGradient(
                            listOf(color.copy(alpha = 0.65f), color)
                        ),
                        size = androidx.compose.ui.geometry.Size(w, size.height),
                    )
                },
        )
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            Text(
                "${(fraction * 100).toInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = color,
            )
            Spacer(Modifier.weight(1f))
            Text(
                "θ ${(threshold * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Thin hairline divider — the only divider in the system. */
@Composable
fun HairlineDivider(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(shieldExtended().hairline),
    )
}

/** Small caption with a leading icon slot for list metadata. */
@Composable
fun MetaRow(icon: @Composable () -> Unit, text: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        icon()
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
