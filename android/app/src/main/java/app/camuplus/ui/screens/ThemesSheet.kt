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
import app.camuplus.data.WallpaperTheme
import app.camuplus.ui.AppViewModel
import app.camuplus.ui.components.ProBadge
import app.camuplus.ui.components.RootSheet
import app.camuplus.ui.components.pressScale
import app.camuplus.ui.components.rememberHaptics
import app.camuplus.ui.theme.Camu
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * One app theme. [key] is the saved theme key (null = Off), matching the built-in AppColor keys and the
 * remote manifest keys. A theme's photo is a bundled drawable ([image]) or a remote file ([remote]).
 */
class AppTheme(
    val key: String?,
    val name: String,
    val group: String,
    @DrawableRes val image: Int?,
    val remote: WallpaperTheme?,
    val stops: Array<Pair<Float, Color>>,
    val pro: Boolean,
)

// Every background is linear-gradient(145deg, ...), mirrored from APP_THEMES.
private const val THEME_ANGLE = 145.0

/** The themes shipped in the app (bundled photos, offline). Remote themes from the manifest are added on top. */
val BuiltInThemes = listOf(
    AppTheme(null, "Off", "Classic", null, null, arrayOf(0f to Color(0xFFF2F4F6), 1f to Color(0xFFC9D0D8)), pro = false),
    AppTheme("red", "Red", "Classic", null, null, arrayOf(0f to Color(0xFF8F2630), 1f to Color(0xFF2A0B0E)), pro = true),
    AppTheme("blue", "Blue", "Classic", null, null, arrayOf(0f to Color(0xFF285B9D), 1f to Color(0xFF0A1630)), pro = true),
    AppTheme("green", "Green", "Classic", null, null, arrayOf(0f to Color(0xFF277B54), 1f to Color(0xFF0B2117)), pro = true),
    AppTheme("graduation", "Graduation", "Classic", R.drawable.wp_graduation, null, arrayOf(0f to Color(0xFFA2369E), 1f to Color(0xFF3A1450)), pro = true),
    AppTheme("vice", "Vice City", "Games", null, null, arrayOf(0.15f to Color(0xFF1A0A2E), 0.62f to Color(0xFFE8308C), 1f to Color(0xFFFF8A3C)), pro = true),
    AppTheme("hala", "Hala Madrid", "Football", R.drawable.wp_hala_madrid, null, arrayOf(0f to Color(0xFF1C5553), 1f to Color(0xFF0E3537)), pro = true),
    AppTheme("fcb-classic", "FCB Classic", "Football", R.drawable.wp_fcb_classic, null, arrayOf(0f to Color(0xFFA50044), 1f to Color(0xFF004D98)), pro = true),
    AppTheme("fcb-black", "FCB Black", "Football", R.drawable.wp_fcb_black, null, arrayOf(0f to Color(0xFF434343), 1f to Color(0xFF090909)), pro = true),
    AppTheme("fcb-pink", "FCB Pink", "Football", R.drawable.wp_fcb_pink, null, arrayOf(0f to Color(0xFFF5A2C0), 1f to Color(0xFF8F1D51)), pro = true),
)

private val BaseGroups = listOf("Classic", "Games", "Football")

/** Built-ins plus any manifest theme whose key isn't already built in. */
fun combinedThemes(remotes: List<WallpaperTheme>): List<AppTheme> {
    val builtInKeys = BuiltInThemes.mapNotNull { it.key }.toSet()
    val extra = remotes.filter { it.key !in builtInKeys }.map {
        AppTheme(it.key, it.name, it.group, null, it, parseStops(it.background), it.pro)
    }
    return BuiltInThemes + extra
}

/** Pulls the hex colours out of a CSS `linear-gradient(...)` into evenly-spaced stops. */
private fun parseStops(background: String): Array<Pair<Float, Color>> {
    val colors = Regex("#[0-9A-Fa-f]{6,8}").findAll(background)
        .mapNotNull { runCatching { Color(android.graphics.Color.parseColor(it.value)) }.getOrNull() }.toList()
    return when (colors.size) {
        0 -> arrayOf(0f to Color(0xFF333841), 1f to Color(0xFF14171C))
        1 -> arrayOf(0f to colors[0], 1f to colors[0])
        else -> colors.mapIndexed { i, c -> (i.toFloat() / (colors.size - 1)) to c }.toTypedArray()
    }
}

/** The "App Themes" row in the Appearance card. Opens [ThemesSheet]; disabled under battery saver. */
@Composable
fun AppThemesRow(vm: AppViewModel, selectedKey: String?, enabled: Boolean, onClick: () -> Unit) {
    val p = Camu.colors
    val haptics = rememberHaptics()
    val src = remember { MutableInteractionSource() }
    val remotes by vm.wallpaperThemes.collectAsStateWithLifecycle()
    val theme = combinedThemes(remotes).firstOrNull { it.key == selectedKey } ?: BuiltInThemes[0]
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
        ThemePreview(theme, vm, compact = true)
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
        val remotes by vm.wallpaperThemes.collectAsStateWithLifecycle()
        val haptics = rememberHaptics()
        val all = combinedThemes(remotes)
        val groups = (BaseGroups + all.map { it.group }).distinct()

        Text(
            "Themes", style = Camu.type.title.copy(fontSize = 30.sp, lineHeight = 36.sp), color = p.ink,
            modifier = Modifier.sheetStagger(0),
        )
        groups.forEachIndexed { gi, group ->
            val themes = all.filter { it.group == group }
            if (themes.isEmpty()) return@forEachIndexed
            Column(Modifier.sheetStagger(gi + 1).fillMaxWidth().padding(top = 20.dp)) {
                Text(group, style = Camu.type.bodyStrong, color = p.ink, modifier = Modifier.padding(bottom = 10.dp))
                Column(
                    Modifier.fillMaxWidth().selectableGroup().semantics { contentDescription = "$group themes" },
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    themes.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { theme ->
                                ThemeOption(theme, vm, prefs.themeKey == theme.key, Modifier.weight(1f)) {
                                    haptics.tick()
                                    onClose()
                                    if (theme.pro && !donator) openPro()
                                    else vm.updatePrefs { it.copy(themeKey = theme.key) }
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
private fun ThemeOption(theme: AppTheme, vm: AppViewModel, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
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
            ThemePreview(theme, vm)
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
private fun ThemePreview(theme: AppTheme, vm: AppViewModel, compact: Boolean = false) {
    val p = Camu.colors
    val shape = RoundedCornerShape(if (compact) 12.dp else 14.dp)
    val image = when {
        theme.image != null -> rememberWallpaperThumb(theme.image)
        theme.remote != null -> rememberRemoteThumb(vm, theme.remote)
        else -> null
    }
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
private val remoteThumbCache = HashMap<String, ImageBitmap>()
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

/** Remote theme thumbnail: downloads the image if needed, then a small downsampled copy of the cached file. */
@Composable
private fun rememberRemoteThumb(vm: AppViewModel, theme: WallpaperTheme): ImageBitmap? {
    val thumb by produceState(remoteThumbCache[theme.key], theme.key) {
        if (value == null) {
            val file = vm.repo.wallpapers.cachedImage(theme) ?: vm.repo.wallpapers.ensureImage(theme)
            if (file != null) value = withContext(Dispatchers.IO) { decodeThumbFile(file) }?.also { remoteThumbCache[theme.key] = it }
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

private fun decodeThumbFile(file: File): ImageBitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= THUMB_TARGET_PX) sample *= 2
    BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
}.getOrNull()
