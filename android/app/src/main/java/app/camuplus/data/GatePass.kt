package app.camuplus.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

/**
 * The Auto Leave routine: one Week End Gate Pass per enabled day of the week, at that day's out/back times.
 * Woxsen's weekend pass is a per-day pass, matching how you've always applied it.
 */
object GatePass {
    const val TYPE_CODE = "WEEK_END_PASS"
    const val TYPE_NAME = "Week End Gate Pass"
    const val DEFAULT_REASON = "Outing"
    val OUT: LocalTime = LocalTime.of(6, 0)
    val BACK: LocalTime = LocalTime.of(21, 0)
    /** Outing opens at 10 AM Thursday, so a 6 AM Thursday pass would be in the past; Thursday's default is just after. */
    val THURSDAY_OUT: LocalTime = LocalTime.of(10, 15)

    /** When Camu starts taking outing passes for the week containing [day]: Thursday 10 AM. */
    fun opensAt(day: java.time.LocalDate): java.time.LocalDateTime =
        day.with(java.time.DayOfWeek.MONDAY).plusDays(3).atTime(10, 0)

    /** The next opening at or after [now]. */
    fun nextOpening(now: java.time.LocalDateTime = java.time.LocalDateTime.now()): java.time.LocalDateTime =
        opensAt(now.toLocalDate()).let { if (it.isBefore(now)) it.plusWeeks(1) else it }

    /** [leave] is the Camu record covering this day when [state] is [State.AlreadyApplied]. */
    data class Day(val date: LocalDate, val out: LocalTime, val back: LocalTime, val state: State, val leave: LeaveRecord? = null)

    enum class State { ToSend, AlreadyApplied, Over }

    sealed interface Outcome {
        data object Sent : Outcome
        data object AlreadyHad : Outcome
        data class Failed(val why: String) : Outcome
    }

    data class DayResult(val date: LocalDate, val outcome: Outcome, val approved: Boolean = false)

    /**
     * This week's (Monday to Sunday) Auto Leave days, in order. Once every one of them is over
     * (a past date, or today after its back time), next week's days instead. Empty if no day is enabled.
     */
    fun week(schedule: List<DaySchedule>, now: LocalDateTime = LocalDateTime.now()): List<LocalDate> {
        val enabled = schedule.filter { it.enabled }.sortedBy { it.day }
        if (enabled.isEmpty()) return emptyList()
        val today = now.toLocalDate()
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val thisWeek = enabled.map { monday.plusDays(it.day.value - 1L) to it }
        val allOver = thisWeek.all { (d, s) -> d < today || (d == today && now.toLocalTime() >= s.back) }
        return if (allOver) thisWeek.map { it.first.plusWeeks(1) } else thisWeek.map { it.first }
    }

    /**
     * Each of this week's Auto Leave days and what one tap will do with it.
     * Days already covered by a live weekend pass are left alone, and days that are over are skipped.
     * For today, a start time that has passed moves to the next quarter hour (Camu rejects past start times).
     */
    fun plan(leaves: List<LeaveRecord>, schedule: List<DaySchedule>, now: LocalDateTime = LocalDateTime.now()): List<Day> =
        week(schedule, now).map { d ->
            val s = schedule.firstOrNull { it.day == d.dayOfWeek }
            val dayOut = s?.out ?: OUT
            val dayBack = s?.back ?: BACK
            val covered = leaves.firstOrNull {
                it.isGatePass && it.passCode == TYPE_CODE && it.from == d.toString() &&
                    it.status !in setOf("Cancelled", "Rejected")
            }
            val today = d == now.toLocalDate()
            val out = if (today && now.toLocalTime() >= dayOut) nextQuarter(now.toLocalTime()) else dayOut
            when {
                covered != null -> Day(
                    d,
                    covered.fromTime?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: dayOut,
                    covered.toTime?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: dayBack,
                    State.AlreadyApplied,
                    covered,
                )
                d < now.toLocalDate() || (today && out >= dayBack.minusMinutes(30)) -> Day(d, dayOut, dayBack, State.Over)
                else -> Day(d, out, dayBack, State.ToSend)
            }
        }

    private fun nextQuarter(t: LocalTime): LocalTime {
        val m = ((t.hour * 60 + t.minute) / 15 + 1) * 15
        return if (m >= 24 * 60) LocalTime.MAX.withSecond(0).withNano(0) else LocalTime.of(m / 60, m % 60)
    }

    /** Camu stores the campus wall-clock time labelled as UTC: "2026-12-03T06:00:00Z" means 6 AM on campus. */
    /** Camu refuses a pass that starts in the past: for today, start no earlier than the next quarter hour, 10+ minutes away. */
    fun earliestOut(date: LocalDate, out: LocalTime, now: java.time.LocalDateTime = java.time.LocalDateTime.now()): LocalTime {
        if (date != now.toLocalDate()) return out
        val soon = now.toLocalTime().plusMinutes(10)
        if (out >= soon || soon < now.toLocalTime()) return out   // second check: past 23:50, leave it to Camu
        val q = soon.withSecond(0).withNano(0).let { t -> t.plusMinutes(((15 - t.minute % 15) % 15).toLong()) }
        return if (q < soon.withSecond(0)) out else q
    }

    fun stamp(date: LocalDate, time: LocalTime) = "${date}T%02d:%02d:00Z".format(time.hour, time.minute)

    /** Camu's reply codes, in plain words. */
    fun outcome(code: String?, message: String?): Outcome = when (code) {
        "ONLY_GATEPASS_CRTD" -> Outcome.Sent
        "DUP_GATEPASS_EXISTS" -> Outcome.AlreadyHad
        "DAY_IS_HOLIDAY" -> Outcome.Failed("Camu says it's a holiday")
        "SUSPEND_STUDENT" -> Outcome.Failed("Camu has your account on suspension")
        "STUD_HLD_IN_CLR" -> Outcome.Failed("You're on hold in the clearance system")
        "WRONG_TIME_RANGE" -> Outcome.Failed("Camu rejected the time range")
        "NOT_WITHIN_TIME" -> Outcome.Failed("The time doesn't match Camu's allowed hours")
        "LV_NEEDED" -> Outcome.Failed("Camu wants a regular leave for this day too")
        "LEAVE_MISSING_ON_WORKING_DAY" -> Outcome.Failed("It's a working day, so Camu wants a leave first")
        "CONFIG_DAYS_CROSSED" -> Outcome.Failed("Too far ahead for Camu's limits")
        "PASSTY_NOT_FOUND" -> Outcome.Failed("Camu didn't recognise the Week End Gate Pass type")
        null -> if (message.isNullOrBlank()) Outcome.Failed("No answer from Camu") else Outcome.Failed(message)
        else -> Outcome.Failed(message ?: code)
    }
}
