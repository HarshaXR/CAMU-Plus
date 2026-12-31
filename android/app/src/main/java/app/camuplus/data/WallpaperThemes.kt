package app.camuplus.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Remote wallpaper themes, so new wallpapers can be added without an app update.
 *
 * Both the Android app and the PWA read `${Donator.BASE_URL}/wallpapers.json`. A saved theme key
 * resolves to a built-in [AppColor] first (bundled, works offline); any key that isn't built in is
 * looked up here. Images are downloaded once and cached in filesDir, with the manifest cached too so
 * the list survives offline. Nothing here touches the existing built-in themes.
 */
@Serializable
data class WallpaperManifest(val rev: Int = 0, val themes: List<WallpaperTheme> = emptyList())

@Serializable
data class WallpaperTheme(
    val key: String,
    val name: String = key,
    val group: String = "Themes",
    val order: Int = 100,
    val pro: Boolean = true,
    val image: String,                 // root-relative, e.g. /media/x.webp
    val landscape: String? = null,
    val background: String = "",        // CSS gradient, used for the swatch / fallback
    val palette: WallpaperPalette = WallpaperPalette(),
)

/** Hex colours (#RRGGBB) and 0..1 alphas. Mirrors the seeds Theme.appPalette() needs, plus photo scrims. */
@Serializable
data class WallpaperPalette(
    val canvas: String = "#101216",
    val sheet: String = "#1C1C1E",
    val ink: String = "#EAF0F4",
    val inkSoft: String = "#97A6B2",
    val tint: String = "#FFFFFF",
    val good: String? = null,
    val warn: String? = null,
    val bad: String? = null,
    val scrimTop: String? = null,
    val scrimTopAlpha: Float = 0.38f,
    val scrimBottom: String? = null,
    val scrimBottomAlpha: Float = 0.58f,
    val vignette: String? = null,
    val vignetteAlpha: Float = 0.55f,
)

class WallpaperRepository(private val context: Context) {
    private val dir = File(context.filesDir, "wallpapers").apply { mkdirs() }
    private val manifestFile = File(dir, "manifest.json")
    private val client = OkHttpClient.Builder().callTimeout(20, TimeUnit.SECONDS).build()

    private val _themes = MutableStateFlow(readCached())
    val themes: StateFlow<List<WallpaperTheme>> = _themes.asStateFlow()

    fun byKey(key: String?): WallpaperTheme? = key?.let { k -> _themes.value.firstOrNull { it.key == k } }

    private fun readCached(): List<WallpaperTheme> = runCatching {
        if (!manifestFile.exists()) emptyList()
        else CamuJson.decodeFromString(WallpaperManifest.serializer(), manifestFile.readText()).themes
            .sortedBy { it.order }
    }.getOrDefault(emptyList())

    /** Fetches the manifest and pre-downloads any missing images. Keeps the last good list on failure. */
    suspend fun refresh() = withContext(Dispatchers.IO) {
        val body = runCatching {
            client.newCall(Request.Builder().url("${Donator.BASE_URL}/wallpapers.json").build()).execute()
                .use { if (it.isSuccessful) it.body?.string() else null }
        }.getOrNull() ?: return@withContext
        val parsed = runCatching { CamuJson.decodeFromString(WallpaperManifest.serializer(), body) }.getOrNull() ?: return@withContext
        runCatching { manifestFile.writeText(body) }
        _themes.value = parsed.themes.sortedBy { it.order }
        parsed.themes.forEach { ensureImage(it) }
    }

    /** The on-disk image for a theme if already downloaded, else null (caller shows the gradient meanwhile). */
    fun cachedImage(theme: WallpaperTheme): File? = imageFile(theme).takeIf { it.exists() && it.length() > 0 }

    /** Downloads the image if missing and returns it, or null on failure. */
    suspend fun ensureImage(theme: WallpaperTheme): File? = withContext(Dispatchers.IO) {
        val file = imageFile(theme)
        if (file.exists() && file.length() > 0) return@withContext file
        runCatching {
            val url = Donator.BASE_URL + theme.image
            client.newCall(Request.Builder().url(url).build()).execute().use { res ->
                if (!res.isSuccessful) return@withContext null
                val bytes = res.body?.bytes() ?: return@withContext null
                val tmp = File(dir, "${file.name}.part")
                tmp.writeBytes(bytes)
                tmp.renameTo(file)
            }
            file
        }.getOrNull()
    }

    private fun imageFile(theme: WallpaperTheme): File {
        val ext = theme.image.substringAfterLast('.', "img").substringBefore('?').take(5)
        return File(dir, "${theme.key}.$ext")
    }
}
