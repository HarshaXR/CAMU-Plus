package app.camuplus.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.camuplus.R
import app.camuplus.ui.Notice
import app.camuplus.ui.theme.Camu
import app.camuplus.ui.theme.LocalBatterySaver
import app.camuplus.ui.theme.Palette
import app.camuplus.ui.theme.wallpaper
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.delay
import androidx.compose.animation.core.EaseOut

val CardShape = RoundedCornerShape(28.dp)
val InnerShape = RoundedCornerShape(18.dp)
val Capsule = RoundedCornerShape(percent = 50)

/** The rim of a glass surface: bright where light hits (top-left), fading away (bottom-right). No shadow. */
fun rimBrush(p: Palette) = Brush.linearGradient(
    0f to p.glassEdgeHi, 0.45f to p.glassEdgeLo, 1f to p.glassEdgeTail,
    start = Offset.Zero, end = Offset.Infinite,
)

/** Haze source covering only the wallpaper ([AmbientField]), provided by CamuRoot. Null outside the app root. */
val LocalWallpaperHaze = staticCompositionLocalOf<HazeState?> { null }

/** The active wallpaper photo: a bundled drawable (built-in theme) or a cached file (remote theme). */
sealed interface WallpaperImage {
    data class Res(@androidx.annotation.DrawableRes val res: Int) : WallpaperImage
    data class Local(val file: java.io.File) : WallpaperImage
}

/** The active theme's wallpaper photo, provided by CamuRoot; null when the theme has none. */
val LocalWallpaperImage = staticCompositionLocalOf<WallpaperImage?> { null }

/** Decodes a cached wallpaper file off the main thread, downsampled to about the screen width. */
@Composable
private fun rememberWallpaperFile(file: java.io.File): androidx.compose.ui.graphics.ImageBitmap? {
    val targetPx = with(androidx.compose.ui.platform.LocalConfiguration.current) {
        (screenWidthDp * androidx.compose.ui.platform.LocalDensity.current.density).toInt().coerceIn(720, 1600)
    }
    val bmp by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, file.path, file.length()) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeFile(file.path, bounds)
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= targetPx) sample *= 2
                android.graphics.BitmapFactory.decodeFile(file.path, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample })
                    ?.asImageBitmap()
            }.getOrNull()
        }
    }
    return bmp
}

/** True when the palette draws a wallpaper (Vice sunset or a photo theme) and battery saver is off. */
@Composable
fun hasWallpaper(): Boolean {
    val p = Camu.colors
    if (LocalBatterySaver.current || !p.dark) return false
    return LocalWallpaperImage.current != null ||
        p.sunsetSky.alpha > 0f || p.sunsetHaze.alpha > 0f || p.sunsetSun.alpha > 0f ||
        p.wallTop.alpha > 0f || p.wallUpper.alpha > 0f || p.wallLower.alpha > 0f ||
        p.wallBottom.alpha > 0f || p.wallCloud.alpha > 0f ||
        p.wallScrimTop.alpha > 0f || p.wallScrimBottom.alpha > 0f || p.wallVignette.alpha > 0f
}

/**
 * Frosted glass for content cards. On most palettes these sit over a soft, static color field that is
 * already as smooth as a Gaussian blur would make it, so they are a flat fill with no live blur (and
 * nothing can shimmer while scrolling).
 *
 * Wallpaper themes (Vice, Graduation, Hala, FCB) are the exception: the sky/sunset has real detail, so cards blur
 * [LocalWallpaperHaze] (the wallpaper alone, never other content) and use a slightly stronger fill to keep
 * text readable. Below API 31 Haze can't blur and draws its fallback tint instead.
 */
@Composable
fun Modifier.glass(shape: Shape = CardShape, fill: Color = Camu.colors.glassFill): Modifier {
    val p = Camu.colors
    val wallpaperHaze = LocalWallpaperHaze.current
    if (wallpaperHaze != null && hasWallpaper()) {
        // ~1.5x the fill, capped at 0.3 (never lowering a fill that is already stronger).
        fun boost(c: Color) = c.copy(alpha = maxOf(c.alpha, minOf(c.alpha * 1.5f, 0.3f)))
        val lo = if (fill == p.glassFill) p.glassFillLo else fill.copy(alpha = fill.alpha * 0.72f)
        return this
            .clip(shape)
            .hazeEffect(
                state = wallpaperHaze,
                style = HazeStyle(
                    backgroundColor = p.canvas,
                    tints = listOf(HazeTint(p.canvas.copy(alpha = 0.28f))),
                    blurRadius = 24.dp,
                    noiseFactor = 0.03f,
                    fallbackTint = HazeTint(p.canvas.copy(alpha = 0.6f)),
                ),
            )
            .background(Brush.verticalGradient(listOf(boost(fill), boost(lo))))
            .border(1.dp, rimBrush(p), shape)
    }
    // Battery saver: nothing behind is blurred, so the fill goes opaque to keep overlays readable.
    val fillBrush = if (LocalBatterySaver.current) SolidColor(fill.compositeOver(if (p.dark) p.sheet else p.canvas))
    else Brush.verticalGradient(listOf(fill, if (fill == p.glassFill) p.glassFillLo else fill.copy(alpha = fill.alpha * 0.72f)))
    return this
        .clip(shape)
        .background(fillBrush)
        .border(1.dp, rimBrush(p), shape)
}

/** `blur` that switches off under battery saver. */
@Composable
fun Modifier.camuBlur(radius: Dp): Modifier = if (LocalBatterySaver.current) this else this.blur(radius)

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = CardShape,
    padding: Dp = 20.dp,
    content: @Composable BoxScope.() -> Unit,
) = Box(modifier.glass(shape).padding(padding), content = content)

/** Live backdrop blur for floating chrome (nav bar, toast): content really blurs as it passes under. */
@Composable
fun Modifier.liquidGlass(state: HazeState, shape: Shape = Capsule, lightFillScale: Float = 1f): Modifier {
    val p = Camu.colors
    if (LocalBatterySaver.current) return this.clip(shape).background(p.sheet).border(1.dp, rimBrush(p), shape)
    // Thins the frosted fill on light palettes only (the nav bar uses this so its lens reads clearly).
    val fillScale = if (p.canvas.luminance() > 0.5f) lightFillScale else 1f
    return this
        .clip(shape)
        .hazeEffect(
            state = state,
            style = HazeStyle(
                backgroundColor = p.canvas,
                tints = listOf(HazeTint(p.chromeTint.copy(alpha = p.chromeTint.alpha * fillScale))),
                blurRadius = 26.dp,
                noiseFactor = 0.04f,
                fallbackTint = HazeTint(p.canvas.copy(alpha = 0.92f)),
            ),
        )
        .background(Brush.verticalGradient(listOf(p.chromeSheen.copy(alpha = p.chromeSheen.alpha * fillScale), Color.Transparent)))
        .border(1.dp, rimBrush(p), shape)
}

/**
 * The background: a flat, calm canvas with a single soft highlight lifting the top, like even light
 * from above. No coloured gradient and nothing that shifts — the glass surfaces carry the depth.
 */
@Composable
fun AmbientField(modifier: Modifier = Modifier) {
    val p = Camu.colors
    if (p.dark) {
        // App colors (PWA .ambient per data-palette): a same-hue glow from the top, the Vice City sunset,
        // or a photo wallpaper (Graduation, Hala, FCB) under its scrim.
        // Drawn whenever a layer is visible so palette switches fade the layers rather than pop them.
        val wallpaper = if (LocalBatterySaver.current) null else LocalWallpaperImage.current
        val hasGlow = p.ambientGlow.alpha > 0f
        val hasSunset = p.sunsetSky.alpha > 0f || p.sunsetHaze.alpha > 0f || p.sunsetSun.alpha > 0f
        val hasWall = p.wallTop.alpha > 0f || p.wallBottom.alpha > 0f
        val hasScrim = p.wallScrimTop.alpha > 0f || p.wallScrimBottom.alpha > 0f || p.wallVignette.alpha > 0f
        // Plain dark is OLED black: no highlight, so pixels stay off.
        if (!hasGlow && !hasSunset && !hasWall && !hasScrim && wallpaper == null) { Box(modifier.fillMaxSize().background(p.canvas)); return }
        Box(modifier.fillMaxSize().background(p.canvas)) {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width; val h = size.height
                // CSS paints the first background layer on top, so these go bottom-up.
                if (p.sunsetSky.alpha > 0f) {
                    drawRect(Brush.verticalGradient(0f to p.sunsetSky, 0.45f to p.sunsetSky.copy(alpha = 0f)))
                }
                if (p.sunsetHaze.alpha > 0f) cssRadial(p.sunsetHaze, 0.5f * w, 1.15f * h, 1.5f * w, 0.7f * h, 0.72f)
                if (p.sunsetSun.alpha > 0f) cssRadial(p.sunsetSun, 0.5f * w, 1.08f * h, 0.9f * w, 0.4f * h, 0.7f)
                if (hasGlow) cssRadial(p.ambientGlow, 0.5f * w, -0.1f * h, 1.2f * w, 0.9f * h, 0.7f)
                if (hasWall) {
                    // Graduation's procedural sky: the bottom layer under its photo, seen only while the photo fades in.
                    drawRect(
                        Brush.verticalGradient(
                            0f to p.wallTop, 0.38f to p.wallUpper, 0.68f to p.wallLower, 1f to p.wallBottom,
                        ),
                    )
                    if (p.wallCloud.alpha > 0f) {
                        cssRadial(p.wallCloud, 0.18f * w, 0.31f * h, 0.85f * w, 0.11f * h, 1f)
                        cssRadial(p.wallCloud, 0.84f * w, 0.43f * h, 0.8f * w, 0.1f * h, 1f)
                        cssRadial(p.wallCloud, 0.3f * w, 0.55f * h, 0.7f * w, 0.08f * h, 1f)
                    }
                }
            }
            // `background: url() <x> <y> / cover`; Graduation sits at center 35%, the rest centered.
            Crossfade(wallpaper, Modifier.fillMaxSize(), animationSpec = tween(450), label = "wallpaper") { img ->
                when (img) {
                    is WallpaperImage.Res -> Image(
                        painterResource(img.res), contentDescription = null, modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        alignment = if (img.res == R.drawable.wp_graduation) BiasAlignment(0f, -0.3f) else Alignment.Center,
                    )
                    is WallpaperImage.Local -> rememberWallpaperFile(img.file)?.let {
                        Image(it, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                    null -> {}
                }
            }
            if (hasScrim) {
                Canvas(Modifier.fillMaxSize()) {
                    drawRect(Brush.verticalGradient(listOf(p.wallScrimTop, p.wallScrimBottom)))
                    // Hala: radial-gradient(130% 90% at 50% 40%, transparent 55%, vignette 100%).
                    if (p.wallVignette.alpha > 0f) {
                        val w = size.width; val h = size.height
                        cssRadialStops(0.5f * w, 0.4f * h, 1.3f * w, 0.9f * h, 0.55f to p.wallVignette.copy(alpha = 0f), 1f to p.wallVignette)
                    }
                }
            }
        }
        return
    }
    val highlight = Color.White.copy(alpha = 0.55f)
    val settle = p.ink.copy(alpha = 0.035f)
    Canvas(modifier.fillMaxSize().background(p.canvas)) {
        val w = size.width; val h = size.height
        drawRect(
            Brush.radialGradient(
                listOf(highlight, Color.Transparent),
                center = Offset(w * 0.5f, h * -0.08f), radius = w * 1.15f,
            ),
        )
        drawRect(Brush.verticalGradient(0.78f to Color.Transparent, 1f to settle))
    }
}

/**
 * CSS `radial-gradient(rx ry at cx cy, color, transparent stop)`: an elliptical gradient, drawn as a circle of
 * radius [ry] stretched horizontally by rx/ry. Fades to the same hue at zero alpha, as CSS interpolates premultiplied.
 */
private fun DrawScope.cssRadial(color: Color, cx: Float, cy: Float, rx: Float, ry: Float, stop: Float) =
    cssRadialStops(cx, cy, rx, ry, 0f to color, stop to color.copy(alpha = 0f))

/** [cssRadial] with explicit color stops; the last stop extends past the ellipse, as in CSS. */
private fun DrawScope.cssRadialStops(cx: Float, cy: Float, rx: Float, ry: Float, vararg stops: Pair<Float, Color>) {
    val w = size.width; val h = size.height
    val sx = rx / ry
    scale(scaleX = sx, scaleY = 1f, pivot = Offset(cx, cy)) {
        drawRect(
            Brush.radialGradient(*stops, center = Offset(cx, cy), radius = ry),
            topLeft = Offset(cx - cx / sx, 0f),
            size = Size(w / sx, h),
        )
    }
}

/** Progressive blur where content meets the status bar: full blur at the very top, fading to none. */
@Composable
fun TopEdgeBlur(state: HazeState, modifier: Modifier = Modifier) {
    val p = Camu.colors
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    // Reaches under the persistent CAMU+ wordmark, then fades into the content below it.
    if (LocalBatterySaver.current) {
        Box(modifier.fillMaxWidth().height(top + 92.dp).background(Brush.verticalGradient(listOf(p.canvas, Color.Transparent))))
        return
    }
    Box(
        modifier.fillMaxWidth().height(top + 92.dp).hazeEffect(
            state = state,
            style = HazeStyle(backgroundColor = p.canvas, tints = listOf(HazeTint(p.canvas.copy(alpha = 0.35f))), blurRadius = 18.dp, noiseFactor = 0f),
        ) {
            progressive = HazeProgressive.verticalGradient(easing = EaseOut, startIntensity = 1f, endIntensity = 0f)
            fallbackTint = HazeTint(p.canvas.copy(alpha = 0.7f))
            mask = null
        }
    )
}

/** Progressive blur behind the nav bar, rising from the bottom edge. */
@Composable
fun BottomEdgeBlur(state: HazeState, modifier: Modifier = Modifier) {
    val p = Camu.colors
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    if (LocalBatterySaver.current) {
        Box(modifier.fillMaxWidth().height(bottom + 118.dp).background(Brush.verticalGradient(listOf(Color.Transparent, p.canvas))))
        return
    }
    Box(
        modifier.fillMaxWidth().height(bottom + 118.dp).hazeEffect(
            state = state,
            style = HazeStyle(backgroundColor = p.canvas, tints = listOf(HazeTint(p.canvas.copy(alpha = 0.3f))), blurRadius = 22.dp, noiseFactor = 0f),
        ) {
            progressive = HazeProgressive.verticalGradient(easing = androidx.compose.animation.core.EaseIn, startIntensity = 0f, endIntensity = 1f)
            fallbackTint = HazeTint(p.canvas.copy(alpha = 0.7f))
        }
    )
}

/** Glass toast that drops from the top and leaves the way it came. */
@Composable
fun BoxScope.NoticeToast(notice: Notice?, state: HazeState, onDone: () -> Unit) {
    var shown by remember { mutableStateOf<Notice?>(null) }
    var visible by remember { mutableStateOf(false) }
    val haptics = rememberHaptics()
    LaunchedEffect(notice?.id) {
        if (notice != null) {
            shown = notice; visible = true
            if (notice.positive) haptics.confirm() else haptics.reject()
            delay(3200); visible = false; delay(400); onDone()
        }
    }
    AnimatedVisibility(
        visible = visible && shown != null,
        modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp, start = 20.dp, end = 20.dp),
        enter = slideInVertically(calm()) { -it } + fadeIn(calm()) + scaleIn(calm(), 0.9f, TransformOrigin(0.5f, 0f)),
        exit = slideOutVertically(calm()) { -it } + fadeOut(calm()) + scaleOut(calm(), 0.9f, TransformOrigin(0.5f, 0f)),
    ) {
        val p = Camu.colors
        val n = shown ?: return@AnimatedVisibility
        Box(Modifier.liquidGlass(state, RoundedCornerShape(22.dp)).padding(horizontal = 18.dp, vertical = 13.dp)) {
            Text(n.text, style = Camu.type.bodyStrong, color = if (n.positive) p.ink else p.bad)
        }
    }
}
