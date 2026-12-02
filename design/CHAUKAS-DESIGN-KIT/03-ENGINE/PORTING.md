# Porting the Dither Engine — Android / React Native / Web

The engine ships as TypeScript (`03-ENGINE/dither.ts` + `DitherCanvas.tsx`).
The **algorithm is the brand** — port it exactly; a differently-shaded
dither is a different brand.

---

## 1. What must survive every port

1. **Bayer 8×8 ordered matrix**, normalized `(v + 0.5) / 64` — not noise,
   not blue-noise, not Floyd–Steinberg. Ordered 8×8 is the look.
2. **Rec.709 luminance** `0.2126R + 0.7152G + 0.0722B`.
3. **Ramp mapping**: `scaled = lum * (ramp.length − 1)`, `base = floor`,
   `frac > threshold ? base+1 : base`. Ramps ordered **dark→light**.
4. **Small-render + nearest-neighbour upscale**: paint offscreen ≤300px,
   upscale with smoothing OFF. Crisp pixels are the brand.
5. **fps cap 24**, DPR cap 2, pause when offscreen.
6. Theme re-render on polarity change (ramps are per-mode).

---

## 2. Jetpack Compose / Android View (recommended for the real app)

### Option A — Compose `Canvas` (pure Kotlin, no deps)

```kotlin
// bayer.kt — exact matrix from 03-ENGINE/dither.ts (classic Bayer 8×8)
val BAYER8 = arrayOf(
    intArrayOf( 0, 32,  8, 40,  2, 34, 10, 42),
    intArrayOf(48, 16, 56, 24, 50, 18, 58, 26),
    intArrayOf(12, 44,  4, 36, 14, 46,  6, 38),
    intArrayOf(60, 28, 52, 20, 62, 30, 54, 22),
    intArrayOf( 3, 35, 11, 43,  1, 33,  9, 41),
    intArrayOf(51, 19, 59, 27, 49, 17, 57, 25),
    intArrayOf(15, 47,  7, 39, 13, 45,  5, 37),
    intArrayOf(63, 31, 55, 23, 61, 29, 53, 21),
).flatMap { it.toList() }.map { (it + 0.5f) / 64f }
```

```kotlin
@Composable
fun DitherScene(scene: SceneId, modifier: Modifier = Modifier, fps: Int = 24) {
    var t by remember { mutableFloatStateOf(0f) }
    val mode = LocalPolarity.current          // dark/light from DitherTheme
    LaunchedEffect(scene, mode) {
        val start = withFrameNanos { it }
        while (true) {
            withFrameNanos { now -> t = (now - start) / 1_000_000_000f }
            kotlinx.coroutines.delay(1000 / fps)   // fps cap
        }
    }
    Canvas(modifier) {
        // paint scene into a small Bitmap (offW = 300, offH per aspect),
        // then drawImageRect with FilterQuality.None onto full size
    }
}
```

- Dithered scenes (temple/bloom/spiral/alarm): render into a
  `Bitmap(300, h, ARGB_8888)` via `setPixel`/pixel loop, then
  `drawImage` with `FilterQuality.None` (nearest-neighbour).
- Direct scenes (orb/flow/voxels/mosaic): draw vector shapes straight
  into the full-size `Canvas` — they are dot/line based, not dithered.
- Performance: the pixel loop over 300×~650px at 24fps is ~4.7M
  px/s — fine on a 4GB device. If tight, drop to `RGB_565` bitmap +
  `offscreenWidth = 220`.

### Option B — pre-rendered APNG/WebP sequences (zero runtime cost)

For splash/boot art only: render 48–96 frames offline from this engine
into animated WebP, ship in Play Asset Delivery, play with
`ImageDecoder`. Use when the screen must not spend battery on art.
Keep interactive scenes (orb on Home) live.

### Theme coupling

Expose polarity via `CompositionLocal` (see `tokens.compose.kt`) and
restart the scene effect on change. Never animate a ramp transition —
snap to the other ramp.

---

## 3. React Native (if the app ships RN/Expo)

- `dither.ts` is portable as-is (pure TS; replace `ImageData` with a
  `Uint8ClampedArray` + `react-native-canvas` or
  `@shopify/react-native-skia`).
- Skia path: `Skia.Canvas` → `makeImageSnapshot` → draw with
  `FilterMode.Nearest`. This is the fastest RN route.
- Keep `IntersectionObserver` semantics via `useIsFocused` /
  `AppState` — pause art on background.

---

## 4. Web / PWA

Use `03-ENGINE/DitherCanvas.tsx` verbatim (it already handles DPR,
offscreen, fps, theme). Remove the `next-themes` import if you use
another theme store — it only reads `resolvedTheme`.

---

## 5. Image assets from the engine

`05-SCREENS-PNG/` already contains the 18 app screens in both
polarities. For standalone art (marketing, store listing), render any
scene at any size with:

```ts
renderSceneToPng("temple", "dark", 1200, 1600)
```

…by mounting the painter on an offscreen canvas of that size and
exporting via `canvas.toBlob()`. Ramps and painters are theme-aware, so
pass the mode explicitly.

---

## 6. Checklist before shipping a port

- [ ] Bayer matrix matches `dither.ts` exactly (8 rows, 64 values)
- [ ] Luminance weights are Rec.709
- [ ] All ramps dark→light ordered
- [ ] Upscale uses nearest-neighbour (FilterQuality.None / smoothing off)
- [ ] fps ≤ 24 and the loop pauses offscreen/background
- [ ] Panic ground uses the alarm ramp, never cobalt
- [ ] `prefers-reduced-motion` / battery-saver freezes the scene
- [ ] Both polarities verified on-device
