package app.camuplus.ui.screens

import android.content.res.Resources
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.camuplus.R
import app.camuplus.data.AppColor
import app.camuplus.ui.AppViewModel
import app.camuplus.ui.components.ProBadge
import app.camuplus.ui.components.RootSheet
import app.camuplus.ui.components.pressScale
import app.camuplus.ui.components.rememberHaptics
import app.camuplus.ui.theme.Camu
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** One entry of the PWA's APP_THEMES (pwa/src/screens/Profile.jsx). [color] null is "Off". */
class AppTheme(
    val color: AppColor?,
    val name: String,
    val group: String,
    @DrawableRes val image: Int?,
    val stops: Array<Pair<Float, Color>>,
)

// Every background is linear-gradient(145deg, ...), mirrored from APP_THEMES.
private const val THEME_ANGLE = 145.0

val AppThemes = listOf(
    AppTheme(null, "Off", "Classic", null, arrayOf(0f to Color(0xFFF2F4F6), 1f to Color(0xFFC9D0D8))),
    AppTheme(AppColor.Red, "Red", "Classic", null, arrayOf(0f to Color(0xFF8F2630), 1f to Color(0xFF2A0B0E))),
    AppTheme(AppColor.Blue, "Blue", "Classic", null, arrayOf(0f to Color(0xFF285B9D), 1f to Color(0xFF0A1630))),
    AppTheme(AppColor.Green, "Green", "Classic", null, arrayOf(0f to Color(0xFF277B54), 1f to Color(0xFF0B2117))),
    AppTheme(AppColor.Graduation, "Graduation", "Classic", R.drawable.wp_graduation, arrayOf(0f to Color(0xFFA2369E), 1f to Color(0xFF3A1450))),
    AppTheme(
        AppColor.Vice, "Vice City", "Games", null,
        arrayOf(0.15f to Color(0xFF1A0A2E), 0.62f to Color(0xFFE8308C), 1f to Color(0xFFFF8A3C)),
    ),
    AppTheme(AppColor.Hala, "Hala Madrid", "Football", R.drawable.wp_hala_madrid, arrayOf(0f to Color(0xFF1C5553), 1f to Color(0xFF0E3537))),
    AppTheme(AppColor.FcbClassic, "FCB Classic", "Football", R.drawable.wp_fcb_classic, arrayOf(0f to Color(0xFFA50044), 1f to Color(0xFF004D98))),
    AppTheme(AppColor.FcbBlack, "FCB Black", "Football", R.drawable.wp_fcb_black, arrayOf(0f to Color(0xFF434343), 1f to Color(0xFF090909))),
    AppTheme(AppColor.FcbPink, "FCB Pink", "Football", R.drawable.wp_fcb_pink, arrayOf(0f to Color(0xFFF5A2C0), 1f to Color(0xFF8F1D51))),
)

private val ThemeGroups = listOf("Classic", "Games", "Football")

fun appThemeFor(color: AppColor?): AppTheme = AppThemes.firstOrNull { it.color == color } ?: AppThemes[0]

/** The "App Themes" row in the Appearance card. Opens [ThemesSheet]; disabled under battery saver. */
@Composable
fun AppThemesRow(selected: AppColor?, enabled: Boolean, onClick: () -> Unit) {
    val p = Camu.colors
    val haptics = rememberHaptics()
    val src = remember { MutableInteractionSource() }
    val theme = appThemeFor(selected)
    Row(
        Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.4f)
            .then(if (enabled) Modifier.pressScale(src, 0.985f) else Modifier)
            .clickable(src, indication = null, enabled = enabled, role = Role.Button) { haptics.tick(); onClick() }
            .clearAndSetSemantics {
                contentDescription = "App Themes, currently ${theme.name}"
                role = Role.Button
            }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("App Themes", style = Camu.type.bodyStrong, color = p.ink)
                ProBadge()
            }
            Text("Choose a look for Camu+", style = Camu.type.caption, color = p.inkSoft)
        }
        ThemePreview(theme, compact = true)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = p.inkSoft)
    }
}

/** Sheet listing every app theme by group. Non-donators picking a paid theme get the Pro sheet instead. */
@Composable
fun ThemesSheet(vm: AppViewModel, visible: Boolean, onClose: () -> Unit) {
    val openPro = LocalOpenPro.current
    RootSheet(visible, onClose) {
        val p = Camu.colors
        val prefs by vm.prefs.collectAsStateWithLifecycle()
        val donator by vm.isDonator.collectAsStateWithLifecycle()
        val haptics = rememberHaptics()

        Text(
            "Themes", style = Camu.type.title.copy(fontSize = 30.sp, lineHeight = 36.sp), color = p.ink,
            modifier = Modifier.sheetStagger(0),
        )
        ThemeGroups.forEachIndexed { gi, group ->
            Column(Modifier.sheetStagger(gi + 1).fillMaxWidth().padding(top = 20.dp)) {
                Text(group, style = Camu.type.bodyStrong, color = p.ink, modifier = Modifier.padding(bottom = 10.dp))
                val themes = AppThemes.filter { it.group == group }
                Column(
                    Modifier.fillMaxWidth().selectableGroup().semantics { contentDescription = "$group themes" },
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    themes.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { theme ->
                                ThemeOption(theme, prefs.appColor == theme.color, Modifier.weight(1f)) {
                                    haptics.tick()
                                    onClose()
                                    if (theme.color != null && !donator) openPro()
                                    else vm.updatePrefs { it.copy(appColor = theme.color) }
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

private val OptionShape = RoundedCornerShape(15.dp)

@Composable
private fun ThemeOption(theme: AppTheme, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val p = Camu.colors
    val src = remember { MutableInteractionSource() }
    Box(
        modifier
            .pressScale(src, 0.97f)
            .clip(OptionShape)
            .background(if (selected) p.inkFaint else Color.Transparent)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) p.ink else p.inkFaint, OptionShape)
            .selectable(selected, interactionSource = src, indication = null, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = theme.name },
    ) {
        Column(Modifier.fillMaxWidth().padding(5.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ThemePreview(theme)
            Text(
                theme.name, style = Camu.type.caption, color = p.ink, textAlign = TextAlign.Center,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth(),
            )
        }
        if (selected) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp, end = 8.dp)
                    .size(19.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(p.ink),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = p.canvas, modifier = Modifier.size(12.dp))
            }
        }
    }
}

/** A theme swatch: the wallpaper cropped to fill, over its gradient. Compact is the row's mini preview. */
@Composable
private fun ThemePreview(theme: AppTheme, compact: Boolean = false) {
    val p = Camu.colors
    val shape = RoundedCornerShape(if (compact) 12.dp else 14.dp)
    val image = theme.image?.let { rememberWallpaperThumb(it) }
    Box(
        (if (compact) Modifier.size(width = 58.dp, height = 42.dp) else Modifier.fillMaxWidth().height(62.dp))
            .clip(shape)
            .background(p.canvas)
            .drawBehind { drawRect(cssLinearGradient(THEME_ANGLE, theme.stops, size.width, size.height)) }
            .border(1.dp, Color.White.copy(alpha = 0.12f), shape),
    ) {
        if (image != null) {
            Image(image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        if (!compact) {
            val barShape = RoundedCornerShape(5.dp)
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 7.dp, end = 7.dp, bottom = 7.dp)
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(barShape)
                    .background(Color.Black.copy(alpha = 0.28f))
                    .border(1.dp, Color.White.copy(alpha = 0.18f), barShape),
            )
        }
    }
}

/** CSS linear-gradient(angle): 0deg points up, clockwise; the line spans the box's projection on it. */
private fun cssLinearGradient(angleDeg: Double, stops: Array<Pair<Float, Color>>, w: Float, h: Float): Brush {
    val rad = Math.toRadians(angleDeg)
    val dx = sin(rad).toFloat()
    val dy = -cos(rad).toFloat()
    val half = (abs(w * dx) + abs(h * dy)) / 2f
    val c = Offset(w / 2f, h / 2f)
    return Brush.linearGradient(*stops, start = c - Offset(dx * half, dy * half), end = c + Offset(dx * half, dy * half))
}

// The wallpapers are full-screen photos; previews only need a small, downsampled copy.
private val thumbCache = HashMap<Int, ImageBitmap>()
private const val THUMB_TARGET_PX = 360

@Composable
private fun rememberWallpaperThumb(@DrawableRes res: Int): ImageBitmap? {
    val resources = LocalContext.current.resources
    val thumb by produceState(thumbCache[res], res) {
        if (value == null) {
            value = withContext(Dispatchers.IO) { decodeThumb(resources, res) }?.also { thumbCache[res] = it }
        }
    }
    return thumb
}

private fun decodeThumb(resources: Resources, res: Int): ImageBitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeResource(resources, res, bounds)
    var sample = 1
    while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= THUMB_TARGET_PX) sample *= 2
    BitmapFactory.decodeResource(resources, res, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
}.getOrNull()
