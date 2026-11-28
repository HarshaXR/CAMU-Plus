package app.camuplus.data

import app.camuplus.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class AppUpdate(val version: String, val notes: String, val downloadUrl: String, val pageUrl: String)

/**
 * Checks the GitHub repo's latest stable release. Tag it like `v0.2.0` and attach the APK.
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
                if (j["draft"].bool() == true || j["prerelease"].bool() == true) return@use null
                if (!isNewer(tag, BuildConfig.VERSION_NAME)) return@use null
                val apk = j["assets"].arr()?.firstOrNull {
                    it["name"].str()?.endsWith(".apk", ignoreCase = true) == true
                }
                val pageUrl = j["html_url"].str().orEmpty()
                AppUpdate(
                    version = tag.removePrefix("v"),
                    notes = publicNotes(j["body"].str()),
                    downloadUrl = apk?.get("browser_download_url")?.str()?.takeIf(String::isNotBlank) ?: pageUrl,
                    pageUrl = pageUrl,
                )
            }
        }.getOrNull()
    }

    fun isNewer(remote: String, local: String): Boolean {
        val a = stableParts(remote) ?: return false
        val b = stableParts(local) ?: return false
        return compareValuesBy(a, b, { it[0] }, { it[1] }, { it[2] }) > 0
    }

    private fun stableParts(version: String): List<Long>? {
        val value = version.removePrefix("v").substringBefore('+')
        if (!value.matches(Regex("""(?:0|[1-9]\d*)\.(?:0|[1-9]\d*)\.(?:0|[1-9]\d*)"""))) return null
        return value.split('.').map { it.toLongOrNull() ?: return null }
    }

    private fun publicNotes(body: String?): String {
        val featureOrFix = Regex(
            """\b(feature|added|add|new|improv\w*|fix\w*|bug|performance|support|enhancement|update|polish|refin\w*|stabil\w*|crash|issue)\w*\b""",
            RegexOption.IGNORE_CASE,
        )
        val concise = body.orEmpty()
            .replace(Regex("""\[(.*?)\]\([^)]*\)"""), "$1")
            .replace(Regex("""<[^>]*>"""), " ")
            .lines()
            .filterNot { it.trimStart().startsWith("#") }
            .map { line ->
                line.replace(Regex("""^\s*[-+•]\s*"""), "")
                    .replace(Regex("""[`*_>]"""), " ")
                    .replace(Regex("""\s+"""), " ")
                    .trim()
            }
            .filter { it.isNotBlank() && featureOrFix.containsMatchIn(it) }
            .take(2)
            .joinToString(" ")
            .take(180)
            .trim()
        return concise.ifBlank { "Bug fixes and improvements." }
    }
}
