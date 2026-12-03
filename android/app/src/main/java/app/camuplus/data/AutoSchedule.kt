package app.camuplus.data

import java.time.DayOfWeek
import java.time.LocalTime

/** One weekday's Auto Leave setting: whether a gate pass goes out that day, and its out/back times. */
data class DaySchedule(val day: DayOfWeek, val enabled: Boolean, val out: LocalTime, val back: LocalTime)

object AutoSchedule {
    /** Thursday to Sunday, 6 AM to 9 PM (Thursday from 10:15 AM, after outing opens). */
    val DEFAULT: List<DaySchedule> = DayOfWeek.entries.map {
        DaySchedule(it, it >= DayOfWeek.THURSDAY, if (it == DayOfWeek.THURSDAY) GatePass.THURSDAY_OUT else GatePass.OUT, GatePass.BACK)
    }

    /** "1:1:360:1260;2:0:360:1260;…" (day:enabled:outMinutes:backMinutes). Unknown or bad input falls back to DEFAULT. */
    fun encode(s: List<DaySchedule>): String = s.joinToString(";") {
        "${it.day.value}:${if (it.enabled) 1 else 0}:${it.out.toSecondOfDay() / 60}:${it.back.toSecondOfDay() / 60}"
    }

    fun decode(raw: String?): List<DaySchedule> {
        if (raw.isNullOrBlank()) return DEFAULT
        val parsed = runCatching {
            raw.split(";").associate { part ->
                val (d, e, o, b) = part.split(":").map { it.toInt() }
                DayOfWeek.of(d) to DaySchedule(DayOfWeek.of(d), e == 1, LocalTime.of(o / 60, o % 60), LocalTime.of(b / 60, b % 60))
            }
        }.getOrNull() ?: return DEFAULT
        return DEFAULT.map { d ->
            val s = parsed[d.day] ?: d
            // Saved under an earlier Thursday default (6 AM, then 12:30 PM): move it to the current one.
            if (s.day == DayOfWeek.THURSDAY && (s.out == GatePass.OUT || s.out == java.time.LocalTime.of(12, 30))) s.copy(out = GatePass.THURSDAY_OUT) else s
        }
    }
}
