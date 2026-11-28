package app.camuplus.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class SessionExpired : IOException("Camu session expired")
class CamuError(message: String, val body: String? = null) : IOException(message)

/** Keeps Camu's session cookie across app restarts (app-private storage). */
private class PersistentCookieJar(context: Context, store: String) : CookieJar {
    private val prefs = context.getSharedPreferences(store, Context.MODE_PRIVATE)
    private val cookies = mutableMapOf<String, Cookie>()

    init {
        val url = HttpUrl.Builder().scheme("https").host(CamuApi.HOST).build()
        prefs.all.values.mapNotNull { (it as? String)?.let { s -> Cookie.parse(url, s) } }
            .filter { it.expiresAt > System.currentTimeMillis() }
            .forEach { cookies[it.name] = it }
    }

    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val e = prefs.edit()
        cookies.forEach { this.cookies[it.name] = it; e.putString(it.name, it.toString()) }
        e.apply()
    }

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> =
        cookies.values.filter { it.matches(url) && it.expiresAt > System.currentTimeMillis() }

    @Synchronized
    fun clear() { cookies.clear(); prefs.edit().clear().apply() }
}

/** Thin client for student.camu.in's JSON endpoints (all mapped in CAMU_API_NOTES.md). */
class CamuApi(context: Context, cookieStore: String = "cookies") {
    companion object {
        const val HOST = "student.camu.in"
        const val BASE = "https://$HOST"
    }

    private val jar = PersistentCookieJar(context, cookieStore)
    private val json = "application/json;charset=UTF-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .cookieJar(jar)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(false)
        .build()

    fun clearSession() = jar.clear()

    suspend fun post(path: String, body: JsonElement): JsonElement = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(BASE + path)
            .post(body.toString().toRequestBody(json))
            .headers()
            .build()
        execute(req)
    }

    suspend fun get(path: String): JsonElement = withContext(Dispatchers.IO) {
        execute(Request.Builder().url(BASE + path).get().headers().build())
    }

    suspend fun getBytes(path: String): ByteArray = withContext(Dispatchers.IO) {
        client.newCall(Request.Builder().url(BASE + path).get().headers().build()).execute().use { r ->
            if (r.code == 401 || r.isRedirect) throw SessionExpired()
            val body = r.body
            if (!r.isSuccessful) throw CamuError("Camu answered ${r.code}", body?.string())
            body?.bytes() ?: throw CamuError("Camu returned an empty response")
        }
    }

    private fun Request.Builder.headers() = this
        .header("Accept", "application/json, text/plain, */*")
        .header("Origin", BASE)
        .header("Referer", "$BASE/")
        .header("User-Agent", "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36")

    private fun execute(req: Request): JsonElement = client.newCall(req).execute().use { r ->
        if (r.code == 401 || r.isRedirect) throw SessionExpired()
        val text = r.body?.string().orEmpty()
        if (!r.isSuccessful) throw CamuError("Camu answered ${r.code}", text)
        // When the session is gone Camu sometimes serves its HTML login page instead of JSON.
        if (text.trimStart().startsWith("<")) throw SessionExpired()
        CamuJson.parseToJsonElement(text.ifBlank { "{}" })
    }

    // ---- Endpoints ----

    suspend fun login(email: String, password: String) = post("/login/validate", buildJsonObject {
        put("Email", email); put("pwd", password); put("dtype", "w")
    })

    suspend fun sessionValid(): Boolean = runCatching { get("/api/sessionvalidate"); true }.getOrDefault(false)

    fun progressionBody(p: Profile, extra: JsonObjectBuilder.() -> Unit = {}): JsonObject = buildJsonObject {
        put("InId", p.inId); put("PrID", p.prId); put("CrID", p.crId); put("DeptID", p.deptId)
        put("SemID", p.semId); put("AcYr", p.acYr); put("StuID", p.stuId); put("CmProgID", p.progId)
        extra()
    }
}
