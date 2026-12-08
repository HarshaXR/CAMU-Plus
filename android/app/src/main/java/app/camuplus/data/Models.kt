package app.camuplus.data

import kotlinx.serialization.Serializable
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

const val TARGET = 0.75

/** Only the ids and display fields the app needs. The rest of Camu's login response is dropped. */
@Serializable
data class Profile(
    val loginId: String,
    val firstName: String,
    val lastName: String,
    val email: String,
    val inId: String,
    val prId: String?,
    val crId: String?,
    val deptId: String?,
    val semId: String?,
    val acYr: String?,
    val stuId: String,
    val progId: String?,
    val course: String?,
    val courseCode: String?,
    val semester: String?,
    val photoId: String?,
    val photoPath: String? = null,
    val tzOffset: Int = 330,         // minutes; Camu sends it with each gate pass
    val stats: List<ProfileStat> = emptyList(),
    val rollNo: String? = null,       // e.g. 23WU0123456; older saved profiles lack it
)

@Serializable
data class ProfileStat(val label: String, val value: String)

sealed interface ProfilePhotoState {
    data object Idle : ProfilePhotoState
    data object Loading : ProfilePhotoState
    data class Ready(val path: String) : ProfilePhotoState
    data object Unavailable : ProfilePhotoState
    data object Failed : ProfilePhotoState
}

@Serializable
data class SubjectAttendance(
    val name: String,
    val code: String,
    val id: String,          // Camu SubjId, for the per-class log
    val present: Int,
    val total: Int,
    val absent: Int = 0,
    val leave: Int = 0,
    val onDuty: Int = 0,
) {
    val percent: Double get() = if (total == 0) 100.0 else present * 100.0 / total
    val margin: Margin get() = Margin.of(present, total)
}

/** One class in a subject's attendance log. */
@Serializable
data class AttendanceClass(
    val date: String,        // yyyy-MM-dd
    val start: String,       // HH:mm
    val end: String,
    val present: Boolean,
)

@Serializable
data class Attendance(
    val present: Int,
    val total: Int,
    val subjects: List<SubjectAttendance>,
) {
    val percent: Double get() = if (total == 0) 100.0 else present * 100.0 / total
    val margin: Margin get() = Margin.of(present, total)
}

/**
 * How far you are from the 75% line.
 * need: classes you must attend in a row to reach 75%.   (P+x)/(T+x) ≥ .75  →  x ≥ 3T − 4P
 * canMiss: classes you can skip and still be at 75%.     P/(T+y) ≥ .75      →  y ≤ (4P − 3T)/3
 */
sealed interface Margin {
    data class Need(val classes: Int) : Margin
    data class CanMiss(val classes: Int) : Margin

    companion object {
        fun of(present: Int, total: Int): Margin {
            val need = ceil((TARGET * total - present) / (1 - TARGET) - 1e-9).toInt()
            return if (need > 0) Need(need)
            else CanMiss(max(0, floor((present - TARGET * total) / TARGET + 1e-9).toInt()))
        }
    }
}

@Serializable
data class ClassPeriod(
    val date: String,        // yyyy-MM-dd
    val start: String,       // HH:mm, campus local time
    val end: String,         // HH:mm
    val subject: String,
    val code: String?,
    val teacher: String?,
    val room: String?,
)

@Serializable
data class LeaveRecord(
    val id: String,
    val refId: String?,
    val type: String,
    val reason: String,
    val from: String,        // yyyy-MM-dd
    val to: String,
    val status: String,      // Submitted / Approved / Cancelled / Rejected / Completed / Expired
    val periods: String?,
    val isGatePass: Boolean = false,
    val passCode: String? = null,   // e.g. WEEK_END_PASS
    val passTypeId: String? = null, // Camu's id for the gate pass type
    val fromTime: String? = null,   // HH:mm (gate passes)
    val toTime: String? = null,
    val parentStatus: String? = null, // gate passes: Submitted / Approved / Rejected / ...
    val wardenStatus: String? = null,
    val appliedAt: Long? = null,    // epoch millis
    val approvedAt: Long? = null,
    val updatedAt: Long? = null,
    val checkedOut: Boolean = false, // gate passes: the gate has logged it, so Camu won't cancel it    // Camu's last-change time; a rough stand-in for approvedAt
)

@Serializable
data class Snapshot(
    val attendance: Attendance? = null,
    val classes: List<ClassPeriod> = emptyList(),
    val leaves: List<LeaveRecord> = emptyList(),
    val syncedAt: Long = 0,
)
