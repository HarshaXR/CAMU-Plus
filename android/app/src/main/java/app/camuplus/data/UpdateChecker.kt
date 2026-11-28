package app.camuplus.data

import app.camuplus.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class AppUpdate(val version: String, val notes: String, val downloadUrl: String, val pageUrl: String)

/**
 * Checks the GitHub repo's latest release. Tag it like `v0.2.0` and attach the APK.
 * Set GITHUB_REPO in app/build.gradle.kts (e.g. "harsha/camu-plus"). Blank = checks are off.
 */
object UpdateChecker {
    val repo: String get() = BuildConfig.GITHUB_REPO
    val enabled: Boolean get() = repo.isNotBlank()

    private val client = OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS).build()

    suspend fun check(): AppUpdate? = withContext(Dispatchers.IO) {
        if (!enabled) return@withContext null
        runCatching {
            val req = Request.Builder()
                .url("https://api.github.com/repos/$repo/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .build()
            client.newCall(req).execute().use { r ->
                if (!r.isSuccessful) return@use null
                val j = CamuJson.parseToJsonElement(r.body!!.string())
                val tag = j["tag_name"].str() ?: return@use null
                if (!isNewer(tag, BuildConfig.VERSION_NAME)) return@use null
                val apk = j["assets"].arr()?.firstOrNull { it["name"].str()?.endsWith(".apk") == true }
                AppUpdate(
                    version = tag.removePrefix("v"),
                    notes = j["body"].str().orEmpty().take(400),
                    downloadUrl = apk["browser_download_url"].str() ?: j["html_url"].str().orEmpty(),
                    pageUrl = j["html_url"].str().orEmpty(),
                )
            }
        }.getOrNull()
    }

    fun isNewer(remote: String, local: String): Boolean {
        fun parts(v: String) = v.removePrefix("v").split('.', '-').map { it.toIntOrNull() ?: 0 }
        val a = parts(remote); val b = parts(local)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}
