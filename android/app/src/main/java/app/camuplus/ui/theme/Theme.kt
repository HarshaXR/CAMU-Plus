package app.camuplus.ui.theme

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.camuplus.R

/**
 * Palette: a cool campus-morning field (sky, sandstone, sage — Woxsen's Kamkole landscape)
 * under clear glass. Status colors carry meaning only: above, near, or below the 75% line.
 */
@Immutable
data class Palette(
    val dark: Boolean,
    val canvas: Color,
    val ink: Color,
    val inkSoft: Color,
    val inkFaint: Color,
    val glassFill: Color,
    val glassEdgeHi: Color,
    val glassEdgeLo: Color,
    val chromeTint: Color,
    val good: Color,
    val warn: Color,
    val bad: Color,
    /** Solid destructive fill (iOS system red). */
    val danger: Color,
    val sky: Color,
    val sand: Color,
    val sage: Color,
    /** Opaque surface for bottom sheets and drawers; in dark it lifts just off the black canvas. */
    val sheet: Color,
)

val LightPalette = Palette(
    dark = false,
    canvas = Color(0xFFE9EEF1),
    ink = Color(0xFF15202B),
    inkSoft = Color(0xFF55636F),
    inkFaint = Color(0x2915202B),
    glassFill = Color(0x8CFFFFFF),
    glassEdgeHi = Color(0xE6FFFFFF),
    glassEdgeLo = Color(0x33FFFFFF),
    chromeTint = Color(0x66F4F7F9),
    good = Color(0xFF17876E),
    warn = Color(0xFFB0721A),
    bad = Color(0xFFC2412D),
    danger = Color(0xFFFF3B30),
    sky = Color(0xFFA9CBEA),
    sand = Color(0xFFEBD3AE),
    sage = Color(0xFFB5DCC9),
    sheet = Color(0xFFE9EEF1),
)

/** Dark is true OLED black: neutral near-black glass, so off pixels stay off. */
val DarkPalette = Palette(
    dark = true,
    canvas = Color.Black,
    ink = Color(0xFFEAF0F4),
    inkSoft = Color(0xFF97A6B2),
    inkFaint = Color(0x2EEAF0F4),
    glassFill = Color(0x14FFFFFF),
    glassEdgeHi = Color(0x33FFFFFF),
    glassEdgeLo = Color(0x0AFFFFFF),
    chromeTint = Color(0x66000000),
    good = Color(0xFF4CC9A6),
    warn = Color(0xFFE3A948),
    bad = Color(0xFFF06A52),
    danger = Color(0xFFFF453A),
    sky = Color(0xFF111111),
    sand = Color(0xFF141414),
    sage = Color(0xFF101010),
    sheet = Color(0xFF1C1C1E),
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

/** Battery saver: glass surfaces draw solid instead of live-blurring what is behind them. */
val LocalBatterySaver = staticCompositionLocalOf { false }

/**
 * Allo (Josh Puckett, OFL): one variable family for everything. Three axes do the work:
 * weight, optical size (tighter shapes when big) and roundness. Roundness is kept low so the
 * letters read crisp and a little technical, not bubbly — ROND 0 is sharp, 100 is fully round.
 */
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun allo(weight: Int, opsz: Float, rond: Float = 24f) = Font(
    R.font.allo,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight),
        FontVariation.Setting("opsz", opsz),
        FontVariation.Setting("ROND", rond),
    ),
)

/** Display sizes: heavy, large optical size, extra-sharp corners. */
val DisplayLarge = FontFamily(allo(760, 32f, 16f))
val DisplayMid = FontFamily(allo(660, 28f, 18f))
val DisplaySmall = FontFamily(allo(600, 14f, 22f))
/** Heaviest cut, for the CAMU+ wordmark. */
val DisplayHeavy = FontFamily(allo(900, 28f, 18f))
/** Text sizes: each weight the UI uses, at text optical size. */
val Body = FontFamily(
    allo(400, 14f), allo(500, 14f), allo(600, 14f), allo(700, 14f),
)

@Immutable
data class Type(
    val hero: TextStyle = TextStyle(fontFamily = DisplayLarge, fontSize = 92.sp, lineHeight = 90.sp, letterSpacing = (-0.045).em),
    val title: TextStyle = TextStyle(fontFamily = DisplayMid, fontSize = 33.sp, lineHeight = 38.sp, letterSpacing = (-0.025).em),
    val heading: TextStyle = TextStyle(fontFamily = DisplayMid, fontSize = 21.sp, lineHeight = 26.sp, letterSpacing = (-0.01).em),
    val number: TextStyle = TextStyle(fontFamily = DisplayMid, fontSize = 26.sp, lineHeight = 28.sp, letterSpacing = (-0.02).em),
    val body: TextStyle = TextStyle(fontFamily = Body, fontSize = 16.sp, lineHeight = 23.sp, fontWeight = FontWeight.Normal, letterSpacing = (-0.005).em),
    val bodyStrong: TextStyle = TextStyle(fontFamily = Body, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.005).em),
    val label: TextStyle = TextStyle(fontFamily = DisplaySmall, fontSize = 14.sp, lineHeight = 18.sp, letterSpacing = 0.01.em),
    val caption: TextStyle = TextStyle(fontFamily = Body, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.01.em),
)

val LocalType = staticCompositionLocalOf { Type() }

object Camu {
    val colors: Palette @Composable get() = LocalPalette.current
    val type: Type @Composable get() = LocalType.current
}

@Composable
fun CamuTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val p = animatedPalette(if (dark) DarkPalette else LightPalette)
    val scheme = if (p.dark) darkColorScheme(primary = p.ink, onPrimary = p.canvas, surface = p.canvas, background = p.canvas, onSurface = p.ink)
    else lightColorScheme(primary = p.ink, onPrimary = p.canvas, surface = p.canvas, background = p.canvas, onSurface = p.ink)
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalPalette provides p, LocalType provides Type(), content = content)
    }
}

/**
 * Light/dark switch: every colour eases to the new palette, staggered by role so the canvas
 * turns first and text last. First composition starts at the target, so nothing animates on launch.
 */
@Composable
private fun animatedPalette(target: Palette): Palette {
    val context = LocalContext.current
    val reduceMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }

    @Composable
    fun anim(color: Color, delay: Int, label: String): Color {
        val spec: AnimationSpec<Color> = if (reduceMotion) snap() else tween(durationMillis = 450, delayMillis = delay, easing = FastOutSlowInEasing)
        val c by animateColorAsState(color, spec, label = label)
        return c
    }

    return target.copy(
        canvas = anim(target.canvas, 0, "canvas"),
        sky = anim(target.sky, 0, "sky"),
        sand = anim(target.sand, 0, "sand"),
        sage = anim(target.sage, 0, "sage"),
        sheet = anim(target.sheet, 70, "sheet"),
        glassFill = anim(target.glassFill, 70, "glassFill"),
        chromeTint = anim(target.chromeTint, 70, "chromeTint"),
        inkFaint = anim(target.inkFaint, 140, "inkFaint"),
        glassEdgeHi = anim(target.glassEdgeHi, 140, "glassEdgeHi"),
        glassEdgeLo = anim(target.glassEdgeLo, 140, "glassEdgeLo"),
        good = anim(target.good, 210, "good"),
        warn = anim(target.warn, 210, "warn"),
        bad = anim(target.bad, 210, "bad"),
        danger = anim(target.danger, 210, "danger"),
        ink = anim(target.ink, 280, "ink"),
        inkSoft = anim(target.inkSoft, 280, "inkSoft"),
    )
}
