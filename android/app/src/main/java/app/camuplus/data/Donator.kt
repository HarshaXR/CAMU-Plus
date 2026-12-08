package app.camuplus.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * Whether the signed-in student is a donator (CAMU+ Pro). The server decides and never reveals the list;
 * callers cache the last answer so donators keep their features offline.
 */
object Donator {
    const val BASE_URL = "https://camuplus-ios.vercel.app"

    data class Answer(val donator: Boolean, val firstDonator: Boolean)

    private val client = OkHttpClient.Builder().callTimeout(8, TimeUnit.SECONDS).build()

    /** POSTs `{email, roll}` to the donator API. Null on any failure, so the last known answer stays. */
    suspend fun check(email: String, roll: String?): Answer? = withContext(Dispatchers.IO) {
        try {
            val body = buildJsonObject {
                put("email", email)
                put("roll", roll ?: "")
            }.toString().toRequestBody("application/json".toMediaType())
            val req = Request.Builder().url("$BASE_URL/api/donator").post(body).build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@withContext null
                val out = CamuJson.parseToJsonElement(res.body?.string() ?: return@withContext null)
                Answer(donator = out["donator"].isTrue(), firstDonator = out["firstDonator"].isTrue())
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    private fun JsonElement?.isTrue() = bool() == true
}
