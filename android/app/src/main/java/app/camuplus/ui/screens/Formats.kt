package app.camuplus.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.camuplus.data.ClassPeriod
import app.camuplus.data.Profile
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val time12 = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
private val dayLong = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)
private val dayShort = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)

fun hhmm(s: String): LocalTime? = runCatching { LocalTime.parse(s.take(5)) }.getOrNull()
fun fmtTime(s: String): String = hhmm(s)?.format(time12) ?: s
fun fmtTime(t: LocalTime): String = t.format(time12)
fun fmtDayLong(d: LocalDate): String = d.format(dayLong)
fun fmtDayShort(d: LocalDate): String = d.format(dayShort)
fun date(s: String): LocalDate? = runCatching { LocalDate.parse(s.take(10)) }.getOrNull()

fun ClassPeriod.startAt(): LocalDateTime? = date(date)?.let { d -> hhmm(start)?.let { d.atTime(it) } }
fun ClassPeriod.endAt(): LocalDateTime? = date(date)?.let { d -> hhmm(end)?.let { d.atTime(it) } }

/** Recomposes every 30 s so "now", "next class" and progress bars stay current. */
@Composable
fun rememberNow(): LocalDateTime {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = LocalDateTime.now() } }
    return now
}

fun greeting(t: LocalTime) = when (t.hour) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    else -> "Good evening"
}

/** The words of the full name, in order and without repeats, for the greeting name picker. */
fun nameWords(profile: Profile?): List<String> =
    "${profile?.firstName.orEmpty()} ${profile?.lastName.orEmpty()}".split(Regex("\\s+")).filter { it.isNotBlank() }.distinct()

/**
 * The name the Home greeting uses. Blank [chosen] keeps the default: the last name, because some
 * students' given name is stored in Camu's last-name field.
 */
fun greetingName(profile: Profile?, chosen: String): String =
    chosen.trim().ifBlank { null } ?: profile?.lastName?.ifBlank { null } ?: profile?.firstName ?: ""

fun ago(millis: Long, now: Long = System.currentTimeMillis()): String {
    if (millis == 0L) return "Not synced yet"
    val m = (now - millis) / 60_000
    return when {
        m < 1 -> "Synced just now"
        m < 60 -> "Synced $m min ago"
        m < 24 * 60 -> "Synced ${m / 60} h ago"
        else -> "Synced ${m / (24 * 60)} d ago"
    }
}
