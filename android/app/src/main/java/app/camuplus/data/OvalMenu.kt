package app.camuplus.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

@Serializable enum class Diet { Veg, Egg, NonVeg }
@Serializable data class OvalItem(val dish: String, val diets: List<Diet>, val jain: Boolean)
@Serializable data class OvalGroup(val title: String, val items: List<OvalItem>)
@Serializable data class OvalMeal(val label: String, val time: String, val groups: List<OvalGroup>)
@Serializable data class OvalMenu(val date: String, val fetchedAt: Long, val breakfast: OvalMeal, val lunch: OvalMeal, val dinner: OvalMeal)
enum class OvalStatus { Idle, Loading, Failed }

/** True only for the menu dated today in India; older saved or published menus never count. */
fun OvalMenu.isToday(): Boolean = date == LocalDate.now(OvalSource.IST).toString()

/** Today's Oval mess menu, scraped from the student council's Next.js page (RSC payload in self.__next_f.push chunks). */
object OvalSource {
    private const val BASE = "https://www.woxsenstudentcouncil.in/oval"
    private const val CACHE_FILE = "oval.json"
    internal val IST: ZoneId = ZoneId.of("Asia/Kolkata")
    private val GROUPS = listOf("Main course", "Sides and Sweets", "Beverages")

    private val client = OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS).build()
    private val json = Json { ignoreUnknownKeys = true }

    private class RawItem(val category: String, val dish: String, val diets: List<String>)

    suspend fun fetch(): OvalMenu = withContext(Dispatchers.IO) {
        val today = LocalDate.now(IST).toString()
        val html = try { get("$BASE/$today") } catch (e: Exception) { get(BASE) }
        val (date, meals) = parse(html)
        OvalMenu(
            date = date ?: today,
            fetchedAt = System.currentTimeMillis(),
            breakfast = buildMeal("Breakfast", "7:00–9:45 AM", meals["breakfast"].orEmpty(), emptyList()),
            lunch = buildMeal("Lunch", "12:00–2:45 PM", meals["lunch"].orEmpty(), meals["jain_lunch"].orEmpty()),
            dinner = buildMeal("Dinner", "7:00–9:45 PM", meals["dinner"].orEmpty(), meals["jain_dinner"].orEmpty()),
        )
    }

    fun load(context: Context): OvalMenu? = runCatching {
        json.decodeFromString(OvalMenu.serializer(), File(context.filesDir, CACHE_FILE).readText())
    }.getOrNull()

    fun save(context: Context, menu: OvalMenu) {
        runCatching { File(context.filesDir, CACHE_FILE).writeText(json.encodeToString(OvalMenu.serializer(), menu)) }
    }

    private fun get(url: String): String {
        val req = Request.Builder().url(url)
            .header("User-Agent", "CamuPlus/1.0")
            .header("Accept", "text/html")
            .build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) throw IOException("Oval page returned ${res.code}")
            return res.body?.string() ?: throw IOException("Oval page was empty")
        }
    }

    /** Index just past the object that opens at [start], honouring strings and escapes; -1 if unbalanced. */
    private fun objectEnd(text: String, start: Int): Int {
        var depth = 0
        var inStr = false
        var i = start
        while (i < text.length) {
            val c = text[i]
            if (inStr) {
                if (c == '\\') i++
                else if (c == '"') inStr = false
            } else if (c == '"') inStr = true
            else if (c == '{') depth++
            else if (c == '}' && --depth == 0) return i + 1
            i++
        }
        return -1
    }

    /** Joins every `self.__next_f.push([1,"…"])` string literal. Scanned by hand: a regex over megabyte-long literals can overflow the stack. */
    private fun rscPayload(html: String): String {
        val open = "self.__next_f.push([1,\""
        val sb = StringBuilder()
        var at = html.indexOf(open)
        while (at != -1) {
            val q = at + open.length - 1
            var i = q + 1
            while (i < html.length && html[i] != '"') i += if (html[i] == '\\') 2 else 1
            if (i < html.length && html.startsWith("])", i + 1)) {
                runCatching { json.parseToJsonElement(html.substring(q, i + 1)).jsonPrimitive.content }
                    .onSuccess { sb.append(it) }   // skip malformed chunks
            }
            at = html.indexOf(open, (i + 1).coerceAtMost(html.length))
        }
        return sb.toString()
    }

    private fun parse(html: String): Pair<String?, Map<String, List<RawItem>>> {
        val payload = rscPayload(html)
        val marker = "{\"serviceDate\":"
        var at = payload.indexOf(marker)
        while (at != -1) {
            val end = objectEnd(payload, at)
            if (end == -1) break
            val raw = payload.substring(at, end)
            if (raw.contains("\"meals\":{\"breakfast\":[")) {
                val obj = runCatching { json.parseToJsonElement(raw) }.getOrNull()
                val src = obj["day"]["meals"].obj()
                if (src != null) {
                    val meals = listOf("breakfast", "lunch", "dinner", "jain_lunch", "jain_dinner").associateWith { k -> items(src[k]) }
                    return (obj["serviceDate"].str() ?: obj["day"]["menuDate"].str()) to meals
                }
            }
            at = payload.indexOf(marker, at + 1)
        }
        throw IOException("Oval menu not found in page")
    }

    private fun items(el: JsonElement?): List<RawItem> = el.arr().orEmpty().map {
        RawItem(
            category = it["category"].str().orEmpty(),
            dish = it["dish"].str().orEmpty(),
            diets = it["diets"].arr().orEmpty().mapNotNull { d -> d.str() },
        )
    }.filter { it.dish.isNotEmpty() }

    private val BEV = Regex("bev|beverage|water|tea|coffee|lassi|juice|milk|drink|shake")
    private val PLAIN_SIDE = Regex("^bread$|cereal|sprout")
    private val MAIN = Regex("indian bread|veg|lentil|dal|rice|b / item|item|egg|non|chicken|mutton|fish|paneer|main|curry|biryani|pulao")
    private val SIDE = Regex("salad|accomp|sweet|dessert|side|fruit|curd|raita|pickle|chutney|papad|bread")
    private val TRAILING = Regex("[\\s/,|-]+$")
    private val SPACES = Regex("\\s+")

    // Order matters: "Hot Bev / Fruit" is a beverage, "Indian Bread" is main, plain "Bread" and "Cereals & Sprouts" are sides.
    private fun groupOf(category: String): String {
        val c = category.lowercase().trim()
        return when {
            BEV.containsMatchIn(c) -> "Beverages"
            PLAIN_SIDE.containsMatchIn(c) -> "Sides and Sweets"
            MAIN.containsMatchIn(c) -> "Main course"
            SIDE.containsMatchIn(c) -> "Sides and Sweets"
            else -> "Main course"
        }
    }

    private fun norm(s: String) = s.lowercase().replace(SPACES, " ").trim()

    private fun diet(s: String): Diet? = when (s.lowercase().filter { it.isLetter() }) {
        "veg" -> Diet.Veg
        "egg" -> Diet.Egg
        "nonveg" -> Diet.NonVeg
        else -> null
    }

    private class Entry(val category: String, val dish: String, val diets: List<String>, var jain: Boolean)

    private fun buildMeal(label: String, time: String, main: List<RawItem>, jain: List<RawItem>): OvalMeal {
        val items = main.map { Entry(it.category, it.dish, it.diets, false) }.toMutableList()
        val byName = HashMap<String, Entry>()
        items.forEach { byName[norm(it.dish)] = it }   // later duplicates win, as in the PWA's Map
        for (it in jain) {
            val hit = byName[norm(it.dish)]
            if (hit != null) hit.jain = true
            else Entry(it.category, it.dish, it.diets, true).also { e -> items += e; byName[norm(it.dish)] = e }
        }
        val groups = GROUPS.map { title ->
            OvalGroup(title, items.filter { groupOf(it.category) == title }.map {
                OvalItem(it.dish.replace(TRAILING, ""), it.diets.mapNotNull(::diet), it.jain)
            })
        }.filter { it.items.isNotEmpty() }
        return OvalMeal(label, time, groups)
    }
}
