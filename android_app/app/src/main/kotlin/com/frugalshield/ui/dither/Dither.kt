// CHAUKAS · DITHER ENGINE — Kotlin/Compose port of 03-ENGINE/dither.ts
// The algorithm is the brand: Bayer 8×8 ordered dither, Rec.709 luminance,
// ramps ordered dark→light, nearest-neighbour upscale (FilterQuality.None),
// fps cap, pause offscreen, re-render on polarity change. Never animate a
// ramp transition — snap to the other ramp (PORTING.md §Theme coupling).
package com.frugalshield.ui.dither

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlin.math.*

enum class SceneId { TEMPLE, BLOOM, SPIRAL, ALARM, ORB, FLOW, VOXELS, MOSAIC }

// ---------- ramps (exact hex from dither.ts RAMP) ----------
private fun rgb(hex: Int) = Triple(
    ((hex shr 16) and 0xFF), ((hex shr 8) and 0xFF), (hex and 0xFF))

private val TEMPLE_LIGHT = listOf(0x131A3A, 0x1B2A7A, 0x2B3FFF, 0x5560FF, 0x8E9AF7, 0xB9BFF2, 0xF2F1EC).map { rgb(it) }
private val TEMPLE_DARK  = listOf(0x06070C, 0x10173C, 0x1B2A7A, 0x2B3FFF, 0x6B7BFF, 0xA6B0FA, 0xE9E7DE).map { rgb(it) }
private val BLOOM_LIGHT  = listOf(0x2B3FFF, 0x5560FF, 0x8E9AF7, 0xC7CDFB, 0xE3E6FB, 0xFBFAF7).map { rgb(it) }
private val BLOOM_DARK   = listOf(0x06070C, 0x131A3A, 0x1B2A7A, 0x2B3FFF, 0x6B7BFF, 0xA6B0FA, 0xE9E7DE).map { rgb(it) }
private val SPIRAL_LIGHT = listOf(0x2B3FFF, 0x5560FF, 0x8E9AF7, 0xC7CDFB, 0xE3E6FB, 0xFFFFFF).map { rgb(it) }
private val SPIRAL_DARK  = listOf(0x0C0E16, 0x131A3A, 0x1B2A7A, 0x2B3FFF, 0x6B7BFF, 0xA6B0FA).map { rgb(it) }
private val ALARM_DARK   = listOf(0x160409, 0x4A0A16, 0x8F1027, 0xD6214F, 0xFF5470, 0xFFC2CD).map { rgb(it) }
private val ALARM_LIGHT  = listOf(0x6E0F24, 0xB8163C, 0xD6214F, 0xFF7D97, 0xFFD4DC, 0xFFF4F5).map { rgb(it) }

/** Classic Bayer 8×8 threshold matrix, normalized (v + 0.5)/64 — exact. */
private val BAYER8: FloatArray = run {
    val m = arrayOf(
        intArrayOf(0, 32, 8, 40, 2, 34, 10, 42),
        intArrayOf(48, 16, 56, 24, 50, 18, 58, 26),
        intArrayOf(12, 44, 4, 36, 14, 46, 6, 38),
        intArrayOf(60, 28, 52, 20, 62, 30, 54, 22),
        intArrayOf(3, 35, 11, 43, 1, 33, 9, 41),
        intArrayOf(51, 19, 59, 27, 49, 17, 57, 25),
        intArrayOf(15, 47, 7, 39, 13, 45, 5, 37),
        intArrayOf(63, 31, 55, 23, 61, 29, 53, 21),
    )
    FloatArray(64) { i -> (m[i / 8][i % 8] + 0.5f) / 64f }
}

/** Rec.709 luminance → ramp via Bayer thresholding, in place on an ARGB buffer. */
private fun ditherToRamp(buf: IntArray, w: Int, h: Int, ramp: List<Triple<Int, Int, Int>>) {
    val n = ramp.size - 1
    for (y in 0 until h) {
        val by = (y and 7) * 8
        for (x in 0 until w) {
            val i = y * w + x
            val p = buf[i]
            val r = (p shr 16) and 0xFF; val g = (p shr 8) and 0xFF; val b = p and 0xFF
            val lum = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
            val scaled = (lum * n).coerceIn(0f, n.toFloat())
            val base = scaled.toInt()
            val frac = scaled - base
            val thr = BAYER8[by + (x and 7)]
            val c = ramp[if (frac > thr) base + 1 else base]
            buf[i] = 0xFF shl 24 or (c.first shl 16) or (c.second shl 8) or c.third
        }
    }
}

// ------------------------------------------------------------------
// DITHERED SCENE PAINTERS — exact math from dither.ts
// ------------------------------------------------------------------

private fun paintTemple(buf: IntArray, w: Int, h: Int, t: Float, light: Boolean) {
    val cx = w * 0.5f
    val groundY = h * 0.72f
    val sx = w * 0.24f; val sy = h * 0.26f
    val sr = min(w, h) * 0.17f
    val tw = w * 0.42f
    val tx = cx - tw / 2
    val colW = tw / 9
    val baseH = h * 0.06f
    val colTop = h * 0.34f
    val pedH = h * 0.1f
    for (y in 0 until h) {
        for (x in 0 until w) {
            var lum = 0.9f - (y.toFloat() / h) * 0.42f
            val cy = h * 0.3f
            val cloud = exp(-(((y - cy) / (h * 0.09f)).pow(2))) *
                (0.55f + 0.45f * sin(x.toFloat() / w * 9 + sin(x.toFloat() / w * 23) * 1.7f + t * 0.05f))
            lum += cloud * 0.14f
            val ds = hypot((x - sx).toFloat(), (y - sy).toFloat())
            if (ds < sr) {
                val sph = 0.92f - (ds / sr) * 0.55f
                lum = if (y % 3 < 1.4f) sph * 0.72f else sph
            } else if (ds < sr * 1.06f) {
                lum = 0.72f - (ds - sr) / (sr * 0.06f) * 0.3f
            }
            if (y > groundY) {
                lum = 0.32f - ((y - groundY) / (h - groundY)) * 0.14f
                val fog = exp(-(((y - groundY) / (h * 0.05f)).pow(2)))
                lum += fog * 0.34f
            }
            if (y > colTop && y <= groundY + baseH) {
                val inX = x >= tx && x <= tx + tw
                if (inX) {
                    if (y < colTop + pedH + baseH) {
                        val pedTop = colTop + baseH
                        val relY = y - pedTop
                        val halfW = ((pedH - relY) / pedH) * (tw / 2) + colW * 0.5f
                        if (relY >= 0 && abs(x - cx) <= halfW) lum = 0.1f
                    }
                    val entY = colTop + pedH + baseH
                    if (y >= entY && y < entY + baseH * 0.9f) lum = 0.86f
                    if (y >= entY + baseH * 0.9f && y < groundY) {
                        val ci = ((x - tx) / colW).toInt()
                        val inCol = (x - tx) / colW - ci
                        if (inCol > 0.22f && inCol < 0.78f && ci >= 0 && ci <= 8) {
                            lum = 0.16f + (if (x % 3 == 0) 0.1f else 0f)
                            if (inCol < 0.3f || inCol > 0.7f) lum = 0.3f
                        } else lum = 0.4f
                    }
                    if (y >= groundY && y < groundY + baseH) lum = 0.22f
                }
            }
            val hx = cx + tw * 0.62f
            val hy = groundY + baseH
            val hh = h * 0.045f
            if (x >= hx && x <= hx + hh * 0.3f && y >= hy - hh && y <= hy) {
                val rel = (y - (hy - hh)) / hh
                if (rel < 0.28f || (x - hx) / (hh * 0.3f) > (if (rel < 0.45f) 0.15f else 0.05f)) lum = 0.04f
            }
            val vg = hypot((x - cx) / w * 2, (y - h * 0.55f) / h * 2)
            lum -= max(0f, vg - 0.72f) * 0.9f
            val g = (lum.coerceIn(0f, 1f) * 255f).toInt()
            buf[y * w + x] = 0xFF shl 24 or (g shl 16) or (g shl 8) or g
        }
    }
    ditherToRamp(buf, w, h, if (light) TEMPLE_LIGHT else TEMPLE_DARK)
}

private fun paintBloom(buf: IntArray, w: Int, h: Int, t: Float, light: Boolean) {
    val ox = w * 0.38f
    val oy = h * 0.55f
    val petals = 6
    val breath = 1 + 0.06f * sin(t * 0.9f)
    val sign = if (light) -1f else 1f
    val base = if (light) 0.97f else 0.04f
    // perf: per-petal values are pixel-INVARIANT — hoisted out of the 30-op/px
    // inner loop (~4x on the ₹12k target). Same math, same visuals.
    val petalA = FloatArray(petals); val petalCos = FloatArray(petals)
    val petalSin = FloatArray(petals); val petalLen = FloatArray(petals)
    val petalW = FloatArray(petals); val petalInten = FloatArray(petals)
    val R = max(w, h) * 0.46f * breath
    for (p in 0 until petals) {
        val a = (p.toFloat() / petals) * PI.toFloat() * 2 + t * 0.07f + sin(t * 0.5f + p) * 0.05f
        petalA[p] = a
        petalCos[p] = cos(a); petalSin[p] = sin(a)
        petalLen[p] = R * (0.75f + 0.3f * sin(p * 2.4f + t * 0.4f))
        petalW[p] = petalLen[p] * 0.34f
        petalInten[p] = 0.62f + 0.25f * sin(p * 1.7f + t * 0.6f)
    }
    for (y in 0 until h) {
        for (x in 0 until w) {
            val dx = (x - ox).toFloat()
            val dy = (y - oy).toFloat()
            val r = hypot(dx, dy)
            val theta = atan2(dy, dx)
            var lum = base
            for (p in 0 until petals) {
                val petalLen = petalLen[p]
                var da = theta - petalA[p]
                while (da > PI) da -= (PI * 2).toFloat()
                while (da < -PI) da += (PI * 2).toFloat()
                val along = (dx * petalCos[p] + dy * petalSin[p]) / petalLen
                val across = (-dx * petalSin[p] + dy * petalCos[p]) / petalW[p]
                val e = along * along + across * across
                if (along > -0.15f && e < 1) {
                    lum += sign * (1 - e) * petalInten[p] * 0.34f
                }
            }
            val core = exp(-((r / (R * 0.16f)).pow(2)))
            lum += sign * core * 0.5f
            val edgeNoise = sin(x * 12.9898f + y * 78.233f) * 43758.5453f
            val jitter = (edgeNoise - floor(edgeNoise)) - 0.5f
            lum += jitter * 0.05f * min(1f, r / (R * 0.9f))
            if ((x + y) % 7 == 0 && (x * 3 + y * 5) % 11 < 3) lum += sign * 0.035f
            val g = (lum.coerceIn(0f, 1f) * 255f).toInt()
            buf[y * w + x] = 0xFF shl 24 or (g shl 16) or (g shl 8) or g
        }
    }
    ditherToRamp(buf, w, h, if (light) BLOOM_LIGHT else BLOOM_DARK)
}

private fun paintSpiral(buf: IntArray, w: Int, h: Int, t: Float, light: Boolean) {
    val cx = w * 0.5f
    val cy = h * 0.5f
    val maxR = min(w, h) * 0.48f
    val sign = if (light) -1f else 1f
    val lum0 = if (light) 0.95f else 0.06f
    for (y in 0 until h) {
        for (x in 0 until w) {
            val dx = (x - cx).toFloat()
            val dy = (y - cy).toFloat()
            val r = hypot(dx, dy)
            val th = atan2(dy, dx)
            var lum = lum0
            if (r < maxR) {
                val wave = sin(th * 9 - r * 0.11f + t * 1.6f) * 0.5f + 0.5f
                val falloff = 1 - r / maxR
                lum += sign * wave * falloff * 0.85f
                val core = exp(-((r / (maxR * 0.08f)).pow(2)))
                lum += sign * core * 0.4f
            }
            val g = (lum.coerceIn(0f, 1f) * 255f).toInt()
            buf[y * w + x] = 0xFF shl 24 or (g shl 16) or (g shl 8) or g
        }
    }
    ditherToRamp(buf, w, h, if (light) SPIRAL_LIGHT else SPIRAL_DARK)
}

private fun paintAlarm(buf: IntArray, w: Int, h: Int, t: Float, light: Boolean) {
    val cx = w * 0.5f
    val cy = h * 0.5f
    val maxR = hypot(w.toFloat(), h.toFloat()) * 0.55f
    val pulse = 0.5f + 0.5f * sin(t * 4.2f)
    val sign = if (light) -1f else 1f
    for (y in 0 until h) {
        for (x in 0 until w) {
            val dx = (x - cx).toFloat()
            val dy = (y - cy).toFloat()
            val r = hypot(dx, dy)
            val ring = sin(r * 0.5f - t * 3.4f) * 0.5f + 0.5f
            val falloff = 1 - min(1f, r / maxR)
            var lum = if (light) 0.96f else 0.08f
            lum += sign * ring * falloff * (0.5f + 0.5f * pulse)
            val beat = exp(-(((r - maxR * (0.05f + 0.1f * pulse)) / (maxR * 0.045f)).pow(2)))
            lum += sign * beat * 0.55f
            if ((x + y) % 9 < 2) lum += sign * 0.06f
            val g = (lum.coerceIn(0f, 1f) * 255f).toInt()
            buf[y * w + x] = 0xFF shl 24 or (g shl 16) or (g shl 8) or g
        }
    }
    ditherToRamp(buf, w, h, if (light) ALARM_LIGHT else ALARM_DARK)
}

// ------------------------------------------------------------------
// DIRECT SCENES — particle/rect draws at display resolution
// ------------------------------------------------------------------

private fun paintOrb(canvas: android.graphics.Canvas, w: Int, h: Int, t: Float, light: Boolean) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    canvas.drawColor(if (light) 0xFFFBFAF7.toInt() else 0xFF0C0E16.toInt())  // --card, kit clearRect intent
    val N = 1100
    val R = min(w, h) * 0.36f
    val cx = w / 2f
    val cy = h / 2f
    val ink = if (light) 0xFF131A3A.toInt() else 0xFFA6B0FA.toInt()
    val cobalt = if (light) 0xFF2B3FFF.toInt() else 0xFF5560FF.toInt()
    for (i in 0 until N) {
        val a = (i * 2.39996f) % ((PI * 2).toFloat())
        val b = acos(1 - 2f * ((i % N) / N.toFloat()))
        val rot = t * 0.5f
        var x = sin(b) * cos(a + rot)
        var y = cos(b)
        var z = sin(b) * sin(a + rot)
        val tilt = 0.45f * sin(rot * 0.7f)
        val y2 = y * cos(tilt) - z * sin(tilt)
        val z2 = y * sin(tilt) + z * cos(tilt)
        y = y2; z = z2
        val wave = 0.5f + 0.5f * sin(t * 2.2f + i * 0.37f)
        val px = cx + x * R * (1 + 0.05f * wave)
        val py = cy + y * R * (1 + 0.05f * wave)
        val depth = (z + 1) / 2
        val alpha = 0.12f + depth * 0.5f
        paint.color = if (i % 17 == 0) cobalt else ink
        paint.alpha = (alpha * (0.5f + 0.5f * wave) * 255).toInt().coerceIn(0, 255)
        val s = 1 + depth * 1.6f + (if (i % 23 == 0) 1.4f else 0f)
        canvas.drawRect(px, py, px + s, py + s, paint)
    }
}

private val AMBER = listOf(0xFFD9A441, 0xFFB45309, 0xFFE5C06B, 0xFFC47B2A, 0xFFD9A441)
private val COOL = listOf(0xFF8E9AF7, 0xFF5560FF)

private fun paintFlow(bmp: Bitmap, w: Int, h: Int, t: Float) {
    val canvas = android.graphics.Canvas(bmp)
    val paint = Paint()
    // kit frame-1 seed: solid #0c0e16 ground before the trail fade begins
    if (t < 0.1f) {
        paint.color = 0xFF0C0E16.toInt()
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
    }
    paint.color = 0x0E0C0E16.toInt()  // rgba(12,14,22,0.055) trail fade
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
    val N = 520
    for (i in 0 until N) {
        val seed = i * 12.9898f
        var x = ((abs(sin(seed)) * 43758.5453f) % 1) * w
        var y = ((abs(sin(seed * 1.7f)) * 43758.5453f) % 1) * h
        repeat(4) {
            val fx = sin(y * 0.014f + t * 0.28f) + cos((x + y) * 0.009f - t * 0.19f)
            val fy = cos(x * 0.013f - t * 0.24f) + sin((x - y) * 0.01f + t * 0.15f)
            x += fx * 1.15f
            y += fy * 1.15f
        }
        x = ((x % w) + w) % w
        y = ((y % h) + h) % h
        paint.color = if (i % 13 == 0) COOL[i % 2].toInt() else AMBER[i % AMBER.size].toInt()
        paint.alpha = ((0.4f + 0.4f * sin(t * 1.3f + i)).coerceIn(0f, 1f) * 255).toInt()
        canvas.drawRect(x, y, x + 1.7f, y + 1.7f, paint)
    }
}

private val MOSAIC_GREENS = listOf(0xFF16A34A.toInt(), 0xFF15803D.toInt(), 0xFF22C55E.toInt(), 0xFF0E7490.toInt(), 0xFF14532D.toInt())
private val MOSAIC_ACCENTS = listOf(0xFFEA580C.toInt(), 0xFFEC4899.toInt(), 0xFFD9A441.toInt())

private data class Quadruple(val a: Float, val b: Float, val c: Float, val d: Int)

private val VOXEL_BLOBS = listOf(
    Quadruple(0.3f, 0.4f, 0.3f, 0xFF16A34A.toInt()),
    Quadruple(0.62f, 0.62f, 0.26f, 0xFFEA580C.toInt()),
    Quadruple(0.72f, 0.28f, 0.2f, 0xFFEC4899.toInt()),
    Quadruple(0.18f, 0.75f, 0.18f, 0xFF15803D.toInt()),
)

private fun paintVoxels(canvas: android.graphics.Canvas, w: Int, h: Int, t: Float, light: Boolean) {
    canvas.drawColor(if (light) 0xFFFBFAF7.toInt() else 0xFF0C0E16.toInt())
    val paint = Paint()
    val cell = max(6f, min(w, h) / 34f)
    val cols = ceil(w / cell).toInt()
    val rows = ceil(h / cell).toInt()
    for (gy in 0 until rows) {
        for (gx in 0 until cols) {
            val px = gx * cell
            val py = gy * cell
            var best = 0f
            var color = 0
            for (bxr in VOXEL_BLOBS) {
                val bx = (bxr.a + 0.08f * sin(t * 0.4f + bxr.a * 9)) * w
                val by = (bxr.b + 0.08f * cos(t * 0.35f + bxr.b * 7)) * h
                val d = hypot(px - bx, py - by) / (bxr.c * min(w, h))
                val v = max(0f, 1 - d)
                val noise = sin(gx * 5.3f + gy * 2.7f + floor(t * 1.2f) * 3.1f) * 0.5f + 0.5f
                val score = v * (0.55f + 0.45f * noise)
                if (score > best && score > 0.32f) { best = score; color = bxr.d }
            }
            if (best > 0f) {
                paint.color = color
                paint.alpha = (min(0.92f, best * 1.15f) * 255).toInt()
                val big = (gx + gy) % 7 == 0
                val pad = if (big) 0f else 1f
                canvas.drawRect(px + pad, py + pad, px + cell - pad, py + cell - pad, paint)
                if (big && best > 0.6f) {
                    paint.color = 0xFFFFFFFF.toInt()
                    paint.alpha = 64
                    canvas.drawRect(px + cell * 0.55f, py + cell * 0.18f, px + cell * 0.85f, py + cell * 0.48f, paint)
                }
            }
        }
    }
}

private fun paintMosaic(canvas: android.graphics.Canvas, w: Int, h: Int, t: Float, light: Boolean) {
    canvas.drawColor(if (light) 0xFFFBFAF7.toInt() else 0xFF0C0E16.toInt())
    val paint = Paint()
    val gap = 2
    val unit = max(10f, min(w, h) / 18f)
    val cols = ceil(w / unit).toInt()
    val rows = ceil(h / unit).toInt()
    for (gy in 0 until rows) {
        for (gx in 0 until cols) {
            val seed = abs(sin(gx * 12.9898f + gy * 78.233f) * 43758.5453f) % 1
            val merge = gx % 3 == 0 && gy % 3 == 0 && seed > 0.4f
            val cw = if (merge) unit * 2 - gap else unit - gap
            val ch = if (merge) unit * 2 - gap else unit - gap
            if (merge && (gx >= cols - 1 || gy >= rows - 1)) continue
            val shimmer = 0.55f + 0.45f * sin(t * (0.8f + seed) + gx * 1.3f + gy * 0.7f)
            val isAccent = seed > 0.86f
            paint.alpha = ((0.35f + 0.6f * shimmer) * (if (isAccent) 0.9f else 0.85f) * 255).toInt().coerceIn(0, 255)
            paint.color = if (isAccent) MOSAIC_ACCENTS[(seed * 30).toInt() % 3] else MOSAIC_GREENS[(seed * 50).toInt() % 5]
            canvas.drawRect(gx * unit + 1, gy * unit + 1, gx * unit + 1 + cw, gy * unit + 1 + ch, paint)
            if (seed > 0.7f && seed < 0.8f) {
                paint.color = 0xFFE7F5EC.toInt()
                paint.alpha = (0.3f * shimmer * 255).toInt()
                canvas.drawRect(gx * unit + 1, gy * unit + 1, gx * unit + 1 + cw * 0.4f, gy * unit + 1 + ch * 0.4f, paint)
            }
        }
    }
}

// ------------------------------------------------------------------
// DitherScene composable — the port of DitherCanvas.tsx
// ------------------------------------------------------------------

/**
 * Renders a scene. Dithered scenes (temple/bloom/spiral/alarm) go through the
 * Bayer pipeline at [offscreenWidth] then upscale with FilterQuality.None.
 * Direct scenes (orb/flow/voxels/mosaic) draw at display resolution, DPR ≤ 2.
 * fps-capped; pauses when the lifecycle drops below RESUMED.
 */
/** perf: hoisted — the old setOf(...) allocated a Set per composition. */
private val DITHERED_SCENES = setOf(SceneId.TEMPLE, SceneId.BLOOM, SceneId.SPIRAL, SceneId.ALARM)

@Composable
fun DitherScene(
    scene: SceneId,
    modifier: Modifier = Modifier,
    fps: Int = 24,
    offscreenWidth: Int = 300,
    dark: Boolean,
) {
    // DESIGN_SPEC v2 §6: on devices < 4GB RAM drop offscreenWidth to 220
    // and fps to 12 — the 35-70ms inference budget is never touched by art.
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // perf#2: memoryClass is a HEAP limit, not device RAM — on 4GB phones it
    // is 128-256MB and the old gate NEVER fired on the exact device DESIGN_SPEC
    // §6 was written for. Gate on real totalMem now.
    val lowRam = remember(ctx) {
        runCatching {
            val am = ctx.getSystemService(android.content.Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
            if (am?.isLowRamDevice == true) return@runCatching true
            val mi = android.app.ActivityManager.MemoryInfo()
            am?.getMemoryInfo(mi)
            mi.totalMem in 1 until 4L * 1024 * 1024 * 1024
        }.getOrDefault(false)
    }
    val effFps = if (lowRam) minOf(fps, 12) else fps
    val effWidth = if (lowRam) minOf(offscreenWidth, 220) else offscreenWidth
    // direct scenes draw at display resolution, DPR ≤ 2 (DESIGN_SPEC §3)
    val dpr = min(2f, androidx.compose.ui.platform.LocalDensity.current.density)
    var size by remember { mutableStateOf(IntSize.Zero) }
    var visible by remember { mutableStateOf(true) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            visible = e == Lifecycle.Event.ON_RESUME
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }

    val dithered = scene in DITHERED_SCENES
    // offscreen bitmaps (recreated on size/mode change — snap, never animate ramps)
    val small = if (dithered) {
        remember(scene, size, dark) {
            val ow = effWidth.coerceAtLeast(24)
            val oh = if (size.height > 0 && size.width > 0)
                (ow * size.height.toFloat() / size.width).toInt().coerceAtLeast(24) else ow * 2
            Bitmap.createBitmap(ow, oh, Bitmap.Config.ARGB_8888)
        }
    } else null
    val flowBmp = if (scene == SceneId.FLOW) {
        remember(size) {
            val dpr = 2f
            Bitmap.createBitmap((size.width * dpr).toInt().coerceAtLeast(8), (size.height * dpr).toInt().coerceAtLeast(8), Bitmap.Config.ARGB_8888)
        }
    } else null

    var t by remember { mutableFloatStateOf(0f) }
    // perf#1: ONE pre-allocated pixel buffer for the scene's lifetime — the
    // old loop allocated IntArray(w*h) EVERY painted frame (up to 8.5 MB/s of
    // young-gen garbage on Splash/Panic on the ₹12k target).
    val px = remember(small) { small?.let { IntArray(it.width * it.height) } }
    // perf#3: the clock stops when the scene is scrolled offscreen too —
    // Column+verticalScroll keeps children COMPOSED, so lifecycle alone kept
    // Family/Onboarding/Home dithers painting forever at 20-26fps.
    val win = androidx.compose.ui.platform.LocalView.current
    var onScreen by remember { mutableStateOf(true) }
    val onScreenMod = Modifier.onGloballyPositioned { c ->
        val b = c.boundsInRoot()
        onScreen = c.size != IntSize.Zero && b.bottom > 0f && b.top < win.height.toFloat()
    }
    // perf#4: frame-time feedback — if a paint blows the budget, drop a tier
    var paintMs by remember { mutableFloatStateOf(0f) }
    val frameCap = when { paintMs > 20f -> 10; paintMs > 12f -> 15; else -> effFps }
    val capNow by androidx.compose.runtime.rememberUpdatedState(frameCap)
    // QA round-3 P2: frameCap must NOT be an effect key — a tier flap
    // restarted the effect and snapped t back to 0 mid-animation
    LaunchedEffect(scene, dark, size) {
        val start = withFrameNanos { it }
        while (true) {
            if (!visible || !onScreen) { delay(200); continue }  // clock parked: no writes, no redraw churn
            val t0 = android.os.SystemClock.elapsedRealtime()
            withFrameNanos { now -> t = (now - start) / 1_000_000_000f }
            small?.let { bmp ->
                val w = bmp.width; val h = bmp.height
                val buf = px ?: return@let
                when (scene) {
                    SceneId.TEMPLE -> paintTemple(buf, w, h, t, !dark)
                    SceneId.BLOOM -> paintBloom(buf, w, h, t, !dark)
                    SceneId.SPIRAL -> paintSpiral(buf, w, h, t, !dark)
                    SceneId.ALARM -> paintAlarm(buf, w, h, t, !dark)
                    else -> {}
                }
                bmp.setPixels(buf, 0, w, 0, 0, w, h)
            }
            flowBmp?.let { paintFlow(it, it.width, it.height, t) }
            paintMs = (android.os.SystemClock.elapsedRealtime() - t0).toFloat()
            delay(1000L / capNow)
        }
    }

    // QA round-3 P1-3: the offscreen gate existed as dead code — WIRE it
    Canvas(modifier.onGloballyPositioned { c ->
        val b = c.boundsInRoot()
        onScreen = c.size != IntSize.Zero && b.bottom > 0f && b.top < win.height.toFloat()
    }.onSizeChanged { size = it }) {
        if (size == IntSize.Zero) return@Canvas
        val img = small?.asImageBitmap() ?: flowBmp?.asImageBitmap()
        if (img != null) {
            drawImage(
                img, srcOffset = androidx.compose.ui.unit.IntOffset.Zero,
                srcSize = IntSize(img.width, img.height),
                dstSize = IntSize(size.width, size.height),
                filterQuality = FilterQuality.None,   // nearest-neighbour — crisp pixels are the brand
            )
        } else {
            // orb / voxels / mosaic draw at display resolution via native canvas
            drawIntoCanvas { c ->
                val ncv = c.nativeCanvas
                val dpr = min(2f, density) // DPR-capped at 2 per spec
                ncv.save()
                ncv.scale(dpr, dpr)
                when (scene) {
                    SceneId.ORB -> paintOrb(ncv, (size.width / dpr).toInt().coerceAtLeast(2), (size.height / dpr).toInt().coerceAtLeast(2), t, !dark)
                    SceneId.VOXELS -> paintVoxels(ncv, (size.width / dpr).toInt().coerceAtLeast(2), (size.height / dpr).toInt().coerceAtLeast(2), t, !dark)
                    SceneId.MOSAIC -> paintMosaic(ncv, (size.width / dpr).toInt().coerceAtLeast(2), (size.height / dpr).toInt().coerceAtLeast(2), t, !dark)
                    else -> {}
                }
                ncv.restore()
            }
        }
    }
}
