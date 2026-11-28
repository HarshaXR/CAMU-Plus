package app.camuplus.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

/**
 * The fixed weekend routine: one Week End Gate Pass per day, Thursday to Sunday, 6:00 AM to 9:00 PM.
 * Woxsen's weekend pass is a per-day pass, matching how you've always applied it.
 */
object GatePass {
    const val TYPE_CODE = "WEEK_END_PASS"
    const val TYPE_NAME = "Week End Gate Pass"
    const val DEFAULT_REASON = "Outing"
    val OUT: LocalTime = LocalTime.of(6, 0)
    val BACK: LocalTime = LocalTime.of(21, 0)

    data class Day(val date: LocalDate, val out: LocalTime, val back: LocalTime, val state: State)

    enum class State { ToSend, AlreadyApplied, Over }

    sealed interface Outcome {
        data object Sent : Outcome
        data object AlreadyHad : Outcome
        data class Failed(val why: String) : Outcome
    }

    data class DayResult(val date: LocalDate, val outcome: Outcome, val approved: Boolean = false)

    /** Thu–Sun of this weekend while it lasts (from Thursday through Sunday 9 PM), otherwise the coming one. */
    fun weekend(now: LocalDateTime = LocalDateTime.now()): List<LocalDate> {
        val today = now.toLocalDate()
        val inWeekend = today.dayOfWeek >= DayOfWeek.THURSDAY && !(today.dayOfWeek == DayOfWeek.SUNDAY && now.toLocalTime() >= BACK)
        val thu = if (inWeekend) today.with(TemporalAdjusters.previousOrSame(DayOfWeek.THURSDAY))
        else today.with(TemporalAdjusters.next(DayOfWeek.THURSDAY))
        return (0L..3L).map { thu.plusDays(it) }
    }

    /**
     * Each day of the weekend and what one tap will do with it.
     * Days already covered by a live weekend pass are left alone, and days that are over are skipped.
     * For today, a start time that has passed moves to the next quarter hour (Camu rejects past start times).
     */
    fun plan(leaves: List<LeaveRecord>, now: LocalDateTime = LocalDateTime.now()): List<Day> = weekend(now).map { d ->
        val covered = leaves.firstOrNull {
            it.isGatePass && it.passCode == TYPE_CODE && it.from == d.toString() &&
                it.status !in setOf("Cancelled", "Rejected")
        }
        val today = d == now.toLocalDate()
        val out = if (today && now.toLocalTime() >= OUT) nextQuarter(now.toLocalTime()) else OUT
        when {
            covered != null -> Day(
                d,
                covered.fromTime?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: OUT,
                covered.toTime?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: BACK,
                State.AlreadyApplied,
            )
            d < now.toLocalDate() || (today && out >= BACK.minusMinutes(30)) -> Day(d, OUT, BACK, State.Over)
            else -> Day(d, out, BACK, State.ToSend)
        }
    }

    private fun nextQuarter(t: LocalTime): LocalTime {
        val m = ((t.hour * 60 + t.minute) / 15 + 1) * 15
        return if (m >= 24 * 60) LocalTime.MAX.withSecond(0).withNano(0) else LocalTime.of(m / 60, m % 60)
    }

    /** Camu stores the campus wall-clock time labelled as UTC: "2026-12-03T06:00:00Z" means 6 AM on campus. */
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
        null -> if (message.isNullOrBlank()) Outcome.Failed("No answer from Camu") else Outcome.Failed(message)
        else -> Outcome.Failed(message ?: code)
    }
}
