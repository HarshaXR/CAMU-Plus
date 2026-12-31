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
import app.camuplus.data.AppColor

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
    /** Bottom stop of the glass fill gradient (PWA --glass-fill-lo). */
    val glassFillLo: Color,
    /** Bottom-right end of the rim (PWA --edge-tail). */
    val glassEdgeTail: Color,
    /** Top sheen over floating chrome (PWA --chrome-sheen). */
    val chromeSheen: Color,
    /** Resting nav-bar lens fill, top and bottom (PWA --lens-top / --lens-bottom). */
    val lensTop: Color,
    val lensBottom: Color,
    /** App-color ambient: same-hue glow from the top (red/blue/green). */
    val ambientGlow: Color = Color.Transparent,
    /** Vice City sunset layers: violet sky from the top, magenta haze and orange sun from the bottom. */
    val sunsetSky: Color = Color.Transparent,
    val sunsetHaze: Color = Color.Transparent,
    val sunsetSun: Color = Color.Transparent,
    /** Graduation wallpaper: sky gradient stops top to bottom, plus soft cloud blobs; a canvas scrim keeps text readable. */
    val wallTop: Color = Color.Transparent,
    val wallUpper: Color = Color.Transparent,
    val wallLower: Color = Color.Transparent,
    val wallBottom: Color = Color.Transparent,
    val wallCloud: Color = Color.Transparent,
    /** Photo-wallpaper overlays (PWA `.ambient`): a top-to-bottom scrim over the picture and, for Hala, an edge vignette. */
    val wallScrimTop: Color = Color.Transparent,
    val wallScrimBottom: Color = Color.Transparent,
    val wallVignette: Color = Color.Transparent,
    /** The donator app color in use, or null for the plain light/dark themes. */
    val appColor: AppColor? = null,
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
    glassFillLo = Color(0x8CFFFFFF).let { it.copy(alpha = it.alpha * 0.72f) },
    glassEdgeTail = Color(0xE6FFFFFF).let { it.copy(alpha = it.alpha * 0.35f) },
    chromeSheen = Color.White.copy(alpha = 0.22f),
    lensTop = Color.White.copy(alpha = 0.78f),
    lensBottom = Color.White.copy(alpha = 0.5f),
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
    glassFillLo = Color(0x14FFFFFF).let { it.copy(alpha = it.alpha * 0.72f) },
    glassEdgeTail = Color(0x33FFFFFF).let { it.copy(alpha = it.alpha * 0.35f) },
    chromeSheen = Color.White.copy(alpha = 0.06f),
    lensTop = Color.White.copy(alpha = 0.16f),
    lensBottom = Color.White.copy(alpha = 0.08f),
)

private fun rgba(r: Int, g: Int, b: Int, a: Float) = Color(r / 255f, g / 255f, b / 255f, a)

/**
 * Donator app colors: fixed dark palettes layered on DarkPalette, one-to-one with the PWA's
 * `:root[data-palette=…]` blocks in styles.css. [tint] is the glass/rim/lens hue; chrome tint is the canvas at 45%.
 */
private fun appPalette(
    appColor: AppColor, canvas: Color, sheet: Color, ink: Color, inkSoft: Color, tint: Color,
    good: Color = DarkPalette.good, warn: Color = DarkPalette.warn, bad: Color = DarkPalette.bad,
    glow: Color = Color.Transparent,
) = DarkPalette.copy(
    canvas = canvas,
    sheet = sheet,
    ink = ink,
    inkSoft = inkSoft,
    inkFaint = ink.copy(alpha = 0.18f),
    glassFill = tint.copy(alpha = 0.09f),
    glassFillLo = tint.copy(alpha = 0.06f),
    glassEdgeHi = tint.copy(alpha = 0.24f),
    glassEdgeLo = tint.copy(alpha = 0.05f),
    glassEdgeTail = tint.copy(alpha = 0.09f),
    chromeTint = canvas.copy(alpha = 0.45f),
    chromeSheen = tint.copy(alpha = 0.07f),
    lensTop = tint.copy(alpha = 0.18f),
    lensBottom = tint.copy(alpha = 0.09f),
    good = good,
    warn = warn,
    bad = bad,
    ambientGlow = glow,
    appColor = appColor,
)

val RedPalette = appPalette(
    AppColor.Red, Color(0xFF2A0B0E), Color(0xFF3C151A), Color(0xFFFCEEEF), Color(0xFFD9A9AD), Color(0xFFFFC4C8),
    bad = Color(0xFFFF8A73), glow = rgba(196, 48, 60, 0.22f),
)
val BluePalette = appPalette(
    AppColor.Blue, Color(0xFF0A1630), Color(0xFF15264A), Color(0xFFEEF4FF), Color(0xFFA6B8D9), Color(0xFFBED4FF),
    glow = rgba(52, 104, 214, 0.22f),
)
val GreenPalette = appPalette(
    AppColor.Green, Color(0xFF0B2117), Color(0xFF163526), Color(0xFFEDF8F2), Color(0xFFA2C7B3), Color(0xFFBEF0D6),
    good = Color(0xFF5FE0B8), glow = rgba(40, 150, 100, 0.2f),
)
val GraduationPalette = appPalette(
    AppColor.Graduation, Color(0xFF3A1450), Color(0xFF4A1C5E), Color(0xFFFFF3F8), Color(0xFFE3B9D6), rgba(255, 190, 220, 1f),
    good = Color(0xFF5FE0B8),
).copy(
    glassFill = rgba(255, 190, 220, 0.12f),
    glassFillLo = rgba(255, 190, 220, 0.08f),
    glassEdgeHi = rgba(255, 190, 220, 0.28f),
    glassEdgeLo = rgba(255, 190, 220, 0.06f),
    glassEdgeTail = rgba(255, 190, 220, 0.1f),
    chromeSheen = rgba(255, 190, 220, 0.08f),
    lensTop = rgba(255, 190, 220, 0.2f),
    lensBottom = rgba(255, 190, 220, 0.1f),
    // Procedural sky stays underneath the photo (CSS keeps it as the bottom layer).
    wallTop = Color(0xFF5B1E86),
    wallUpper = Color(0xFFA2369E),
    wallLower = Color(0xFFD9577F),
    wallBottom = Color(0xFFF08A5D),
    wallCloud = Color(0xFFF7B7D6).copy(alpha = 0.18f),
    wallScrimTop = rgba(58, 20, 80, 0.35f),
    wallScrimBottom = rgba(58, 20, 80, 0.55f),
)
val HalaPalette = appPalette(
    AppColor.Hala, Color(0xFF0E3537), Color(0xFF134347), Color(0xFFF4ECDD), Color(0xFFB9CFC8), rgba(244, 236, 221, 1f),
    good = Color(0xFF6FE3C0), warn = Color(0xFFF2C56B),
).copy(
    glassFill = rgba(200, 236, 228, 0.1f),
    glassFillLo = rgba(200, 236, 228, 0.07f),
    glassEdgeHi = rgba(244, 236, 221, 0.26f),
    glassEdgeTail = rgba(244, 236, 221, 0.1f),
    chromeTint = rgba(14, 53, 55, 0.5f),
    wallScrimTop = rgba(18, 64, 63, 0.30f),
    wallScrimBottom = rgba(10, 43, 45, 0.48f),
    wallVignette = rgba(4, 24, 26, 0.55f),
)
val FcbClassicPalette = appPalette(
    AppColor.FcbClassic, Color(0xFF120F21), Color(0xFF211A31), Color(0xFFF7F1EC), Color(0xFFC6B9D2), rgba(197, 190, 235, 1f),
).copy(
    glassFill = rgba(197, 190, 235, 0.1f),
    glassFillLo = rgba(197, 190, 235, 0.065f),
    glassEdgeHi = rgba(230, 217, 193, 0.26f),
    glassEdgeTail = rgba(197, 190, 235, 0.1f),
    chromeTint = rgba(18, 15, 33, 0.5f),
    wallScrimTop = rgba(14, 14, 34, 0.42f),
    wallScrimBottom = rgba(13, 12, 31, 0.62f),
)
val FcbBlackPalette = appPalette(
    AppColor.FcbBlack, Color(0xFF09080D), Color(0xFF19161F), Color(0xFFF4F1F7), Color(0xFFB5ADBF), rgba(198, 174, 231, 1f),
).copy(
    glassEdgeHi = rgba(230, 210, 255, 0.23f),
    chromeTint = rgba(9, 8, 13, 0.55f),
    chromeSheen = rgba(198, 174, 231, 0.06f),
    lensTop = rgba(198, 174, 231, 0.16f),
    lensBottom = rgba(198, 174, 231, 0.08f),
    wallScrimTop = rgba(8, 7, 13, 0.38f),
    wallScrimBottom = rgba(8, 7, 13, 0.58f),
)
val FcbPinkPalette = appPalette(
    AppColor.FcbPink, Color(0xFF39162F), Color(0xFF4A1D40), Color(0xFFFFF1F8), Color(0xFFE6B9D4), rgba(255, 195, 229, 1f),
    bad = Color(0xFFFF9BC7),
).copy(
    glassFill = rgba(255, 195, 229, 0.1f),
    glassFillLo = rgba(255, 195, 229, 0.065f),
    glassEdgeHi = rgba(255, 222, 243, 0.27f),
    glassEdgeTail = rgba(255, 195, 229, 0.1f),
    chromeTint = rgba(57, 22, 47, 0.55f),
    wallScrimTop = rgba(48, 16, 43, 0.58f),
    wallScrimBottom = rgba(47, 17, 43, 0.7f),
)
val VicePalette = appPalette(
    AppColor.Vice, Color(0xFF1A0A2E), Color(0xFF2C1246), Color(0xFFFFF0F7), Color(0xFFD8ABD2), Color(0xFFFFAAD7),
    good = Color(0xFF3EDBCB), warn = Color(0xFFFFB25C), bad = Color(0xFFFF6B7D),
).copy(
    sunsetSky = Color(0xFF2A0F4A),
    sunsetHaze = rgba(232, 48, 140, 0.34f),
    sunsetSun = rgba(255, 138, 60, 0.38f),
)

val AppColor.palette: Palette
    get() = when (this) {
        AppColor.Red -> RedPalette
        AppColor.Blue -> BluePalette
        AppColor.Green -> GreenPalette
        AppColor.Graduation -> GraduationPalette
        AppColor.Vice -> VicePalette
        AppColor.Hala -> HalaPalette
        AppColor.FcbClassic -> FcbClassicPalette
        AppColor.FcbBlack -> FcbBlackPalette
        AppColor.FcbPink -> FcbPinkPalette
    }

/** Photo wallpaper (drawable-nodpi JPEG) for an app color, or null for color-only palettes. */
val AppColor.wallpaper: Int?
    get() = when (this) {
        AppColor.Graduation -> R.drawable.wp_graduation
        AppColor.Hala -> R.drawable.wp_hala_madrid
        AppColor.FcbClassic -> R.drawable.wp_fcb_classic
        AppColor.FcbBlack -> R.drawable.wp_fcb_black
        AppColor.FcbPink -> R.drawable.wp_fcb_pink
        else -> null
    }

/** System bar colour for an app color (PWA PALETTE_CANVAS / theme-color). */
fun AppColor.statusBarColor(): Color = palette.canvas

private fun hexColor(s: String?): Color? =
    s?.let { runCatching { Color(android.graphics.Color.parseColor(it.trim())) }.getOrNull() }

/**
 * Builds a [Palette] for a remote (manifest) wallpaper theme, with the same tint-derived glass as the
 * built-in [appPalette], plus the photo scrims. New wallpapers need no app update — just a manifest entry.
 */
fun wallpaperPalette(wp: app.camuplus.data.WallpaperTheme): Palette {
    val pl = wp.palette
    val canvas = hexColor(pl.canvas) ?: DarkPalette.canvas
    val sheet = hexColor(pl.sheet) ?: DarkPalette.sheet
    val ink = hexColor(pl.ink) ?: DarkPalette.ink
    val inkSoft = hexColor(pl.inkSoft) ?: DarkPalette.inkSoft
    val tint = hexColor(pl.tint) ?: Color.White
    return DarkPalette.copy(
        canvas = canvas, sheet = sheet, ink = ink, inkSoft = inkSoft,
        inkFaint = ink.copy(alpha = 0.18f),
        glassFill = tint.copy(alpha = 0.10f),
        glassFillLo = tint.copy(alpha = 0.065f),
        glassEdgeHi = tint.copy(alpha = 0.26f),
        glassEdgeLo = tint.copy(alpha = 0.05f),
        glassEdgeTail = tint.copy(alpha = 0.10f),
        chromeTint = canvas.copy(alpha = 0.5f),
        chromeSheen = tint.copy(alpha = 0.07f),
        lensTop = tint.copy(alpha = 0.18f),
        lensBottom = tint.copy(alpha = 0.09f),
        good = hexColor(pl.good) ?: DarkPalette.good,
        warn = hexColor(pl.warn) ?: DarkPalette.warn,
        bad = hexColor(pl.bad) ?: DarkPalette.bad,
        wallScrimTop = (hexColor(pl.scrimTop) ?: canvas).copy(alpha = pl.scrimTopAlpha),
        wallScrimBottom = (hexColor(pl.scrimBottom) ?: canvas).copy(alpha = pl.scrimBottomAlpha),
        wallVignette = hexColor(pl.vignette)?.copy(alpha = pl.vignetteAlpha) ?: Color.Transparent,
        appColor = null,
    )
}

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
fun CamuTheme(
    dark: Boolean = isSystemInDarkTheme(),
    appColor: AppColor? = null,
    override: Palette? = null,   // a remote (manifest) wallpaper theme's palette, when one is active
    content: @Composable () -> Unit,
) {
    val p = animatedPalette(override ?: appColor?.palette ?: if (dark) DarkPalette else LightPalette)
    val scheme = if (p.dark) darkColorScheme(primary = p.ink, onPrimary = p.canvas, surface = p.canvas, background = p.canvas, onSurface = p.ink)
    else lightColorScheme(primary = p.ink, onPrimary = p.canvas, surface = p.canvas, background = p.canvas, onSurface = p.ink)
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalPalette provides p, LocalType provides Type(), content = content)
    }
}

/**
 * Light/dark/app-color switch: every colour eases to the new palette, staggered by role so the canvas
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
        ambientGlow = anim(target.ambientGlow, 0, "ambientGlow"),
        sunsetSky = anim(target.sunsetSky, 0, "sunsetSky"),
        sunsetHaze = anim(target.sunsetHaze, 0, "sunsetHaze"),
        sunsetSun = anim(target.sunsetSun, 0, "sunsetSun"),
        wallTop = anim(target.wallTop, 0, "wallTop"),
        wallUpper = anim(target.wallUpper, 0, "wallUpper"),
        wallLower = anim(target.wallLower, 0, "wallLower"),
        wallBottom = anim(target.wallBottom, 0, "wallBottom"),
        wallCloud = anim(target.wallCloud, 0, "wallCloud"),
        wallScrimTop = anim(target.wallScrimTop, 0, "wallScrimTop"),
        wallScrimBottom = anim(target.wallScrimBottom, 0, "wallScrimBottom"),
        wallVignette = anim(target.wallVignette, 0, "wallVignette"),
        sheet = anim(target.sheet, 70, "sheet"),
        glassFill = anim(target.glassFill, 70, "glassFill"),
        glassFillLo = anim(target.glassFillLo, 70, "glassFillLo"),
        chromeTint = anim(target.chromeTint, 70, "chromeTint"),
        chromeSheen = anim(target.chromeSheen, 70, "chromeSheen"),
        inkFaint = anim(target.inkFaint, 140, "inkFaint"),
        glassEdgeHi = anim(target.glassEdgeHi, 140, "glassEdgeHi"),
        glassEdgeLo = anim(target.glassEdgeLo, 140, "glassEdgeLo"),
        glassEdgeTail = anim(target.glassEdgeTail, 140, "glassEdgeTail"),
        lensTop = anim(target.lensTop, 140, "lensTop"),
        lensBottom = anim(target.lensBottom, 140, "lensBottom"),
        good = anim(target.good, 210, "good"),
        warn = anim(target.warn, 210, "warn"),
        bad = anim(target.bad, 210, "bad"),
        danger = anim(target.danger, 210, "danger"),
        ink = anim(target.ink, 280, "ink"),
        inkSoft = anim(target.inkSoft, 280, "inkSoft"),
    )
}
