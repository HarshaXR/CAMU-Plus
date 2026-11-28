package app.camuplus.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

sealed interface UpdateDownload {
    data object Idle : UpdateDownload
    data class Downloading(val progress: Float?) : UpdateDownload   // null while the size is unknown
    data class Ready(val file: File) : UpdateDownload
    data class Failed(val why: String) : UpdateDownload
}

/** Downloads a release APK into the app cache and hands it to Android's installer. */
object UpdateInstaller {
    private val client = OkHttpClient.Builder().readTimeout(30, TimeUnit.SECONDS).build()

    suspend fun download(context: Context, url: String, onProgress: (Float?) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, "camu-plus.apk")
        val part = File(dir, "camu-plus.apk.part")
        client.newCall(Request.Builder().url(url).build()).execute().use { r ->
            if (!r.isSuccessful) throw CamuError("GitHub answered ${r.code}")
            val body = r.body ?: throw CamuError("The download was empty")
            val total = body.contentLength().takeIf { it > 0 }
            body.byteStream().use { input ->
                part.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    var lastReported = -1
                    while (true) {
                        coroutineContext.ensureActive()
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        val pct = total?.let { (done * 100 / it).toInt() }
                        if (pct == null || pct != lastReported) {
                            lastReported = pct ?: -1
                            onProgress(total?.let { done.toFloat() / it })
                        }
                    }
                }
            }
        }
        if (part.length() == 0L) throw CamuError("The download was empty")
        if (!part.renameTo(target)) throw CamuError("Couldn't save the update")
        target
    }

    /** Android 8+ needs the one-time "install unknown apps" permission for Camu+. */
    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()

    fun openInstallPermission(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    /** Opens the system install prompt; the user confirms with one tap. */
    fun install(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
