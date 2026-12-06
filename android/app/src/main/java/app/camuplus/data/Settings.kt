package app.camuplus.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeChoice { System, Light, Dark }

data class Prefs(
    val backgroundSync: Boolean = true,
    val haptics: Boolean = true,
    val updateChecks: Boolean = true,
    val gatePassReason: String = GatePass.DEFAULT_REASON,
    val theme: ThemeChoice = ThemeChoice.System,
    val autoApply: Boolean = false,
    val autoLeaveIntroSeen: Boolean = false,
    val batterySaver: Boolean = false,
    val autoApprove: Boolean = true,
    val schedule: List<DaySchedule> = AutoSchedule.DEFAULT,
    val homeOrder: List<String> = HOME_SECTIONS,
    val reviewSettingsVisits: Int = 0,
    val reviewPromptDismissed: Boolean = false,
    val reviewPromptLastShownAt: Long = 0L,
    val greetingName: String = "",
)

val HOME_SECTIONS = listOf("update", "attendance", "next", "library", "tips")

/** Drops unknown or repeated ids and appends any missing ones in default order. */
fun normalizeHomeOrder(ids: List<String>): List<String> {
    // The Leave widget was replaced by the Library Pass, so it takes over Leave's place.
    val known = ids.map { it.trim().let { id -> if (id == "leave") "library" else id } }.filter { it in HOME_SECTIONS }.distinct()
    return known + HOME_SECTIONS.filterNot { it in known }
}

class Settings(context: Context) {
    private val sp = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    init {
        sp.edit().remove("keepSignedIn").remove("pureBlack").remove("libraryRoll").apply()
    }

    private val _prefs = MutableStateFlow(read())
    val prefs: StateFlow<Prefs> = _prefs.asStateFlow()

    private fun read() = Prefs(
        backgroundSync = sp.getBoolean("backgroundSync", true),
        haptics = sp.getBoolean("haptics", true),
        updateChecks = sp.getBoolean("updateChecks", true),
        gatePassReason = sp.getString("gatePassReason", null) ?: GatePass.DEFAULT_REASON,
        theme = runCatching { ThemeChoice.valueOf(sp.getString("theme", null) ?: "System") }.getOrDefault(ThemeChoice.System),
        autoApply = sp.getBoolean("autoApply", false),
        autoLeaveIntroSeen = sp.getBoolean("autoLeaveIntroSeen", false),
        batterySaver = sp.getBoolean("batterySaver", false),
        autoApprove = sp.getBoolean("autoApprove", true),
        schedule = AutoSchedule.decode(sp.getString("autoSchedule", null)),
        homeOrder = normalizeHomeOrder(sp.getString("homeOrder", null)?.split(",").orEmpty()),
        reviewSettingsVisits = sp.getInt("reviewSettingsVisits", 0),
        reviewPromptDismissed = sp.getBoolean("reviewPromptDismissed", false),
        reviewPromptLastShownAt = sp.getLong("reviewPromptLastShownAt", 0L),
        greetingName = sp.getString("greetingName", null).orEmpty(),
    )

    fun update(transform: (Prefs) -> Prefs) {
        val p = transform(_prefs.value)
        sp.edit()
            .putBoolean("backgroundSync", p.backgroundSync)
            .putBoolean("haptics", p.haptics)
            .putBoolean("updateChecks", p.updateChecks)
            .putString("gatePassReason", p.gatePassReason)
            .putString("theme", p.theme.name)
            .putBoolean("autoApply", p.autoApply)
            .putBoolean("autoLeaveIntroSeen", p.autoLeaveIntroSeen)
            .putBoolean("batterySaver", p.batterySaver)
            .putBoolean("autoApprove", p.autoApprove)
            .putString("autoSchedule", AutoSchedule.encode(p.schedule))
            .putString("homeOrder", p.homeOrder.joinToString(","))
            .putInt("reviewSettingsVisits", p.reviewSettingsVisits)
            .putBoolean("reviewPromptDismissed", p.reviewPromptDismissed)
            .putLong("reviewPromptLastShownAt", p.reviewPromptLastShownAt)
            .putString("greetingName", p.greetingName)
            .apply()
        _prefs.value = p
    }
}
