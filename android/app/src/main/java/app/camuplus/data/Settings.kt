package app.camuplus.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeChoice { System, Light, Dark }

/** A fixed app palette, a CAMU+ Pro (donator) feature. */
enum class AppColor(val key: String) {
    Red("red"), Blue("blue"), Green("green"), Graduation("graduation"), Vice("vice"),
    Hala("hala"), FcbClassic("fcb-classic"), FcbBlack("fcb-black"), FcbPink("fcb-pink");

    companion object {
        // "purple" is the saved key of the palette Graduation replaced; keep those users on a palette.
        fun fromKey(k: String?): AppColor? = if (k == "purple") Graduation else entries.firstOrNull { it.key == k }
    }
}

data class Prefs(
    val backgroundSync: Boolean = true,
    val haptics: Boolean = true,
    val updateChecks: Boolean = true,
    val gatePassReason: String = GatePass.DEFAULT_REASON,
    val displayName: String? = null,   // one word of the student's name, chosen in Profile; null = default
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
    val themeKey: String? = null,            // saved app-theme key: a built-in AppColor key or a remote wallpaper key
    val donator: Boolean = false,            // last answer from the donator server
    val proIntroSeen: Boolean = false,       // device-wide, like the PWA's localStorage flags
    val donatorThanksSeen: Boolean = false,   // legacy: only ever set by first donators
    val donatorThanksSeenFor: String = "",     // comma-separated lowercase emails that have seen the thanks sheet
) {
    /** The built-in palette for [themeKey], or null for Off or a remote (manifest) wallpaper theme. */
    val appColor: AppColor? get() = AppColor.fromKey(themeKey)
}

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
        displayName = sp.getString("displayName", null),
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
        themeKey = sp.getString("appColor", null),
        donator = sp.getBoolean("donator", false),
        proIntroSeen = sp.getBoolean("proIntroSeen", false),
        donatorThanksSeen = sp.getBoolean("donatorThanksSeen", false),
        donatorThanksSeenFor = sp.getString("donatorThanksSeenFor", "") ?: "",
    )

    fun update(transform: (Prefs) -> Prefs) {
        val p = transform(_prefs.value)
        sp.edit()
            .putBoolean("backgroundSync", p.backgroundSync)
            .putBoolean("haptics", p.haptics)
            .putBoolean("updateChecks", p.updateChecks)
            .putString("gatePassReason", p.gatePassReason)
            .putString("displayName", p.displayName)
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
            .putString("appColor", p.themeKey)
            .putBoolean("donator", p.donator)
            .putBoolean("proIntroSeen", p.proIntroSeen)
            .putBoolean("donatorThanksSeen", p.donatorThanksSeen)
            .putString("donatorThanksSeenFor", p.donatorThanksSeenFor)
            .apply()
        _prefs.value = p
    }
}
