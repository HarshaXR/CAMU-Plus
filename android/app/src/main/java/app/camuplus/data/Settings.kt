package app.camuplus.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeChoice { System, Light, Dark }

data class Prefs(
    val keepSignedIn: Boolean = true,
    val backgroundSync: Boolean = true,
    val haptics: Boolean = true,
    val updateChecks: Boolean = true,
    val gatePassReason: String = GatePass.DEFAULT_REASON,
    val theme: ThemeChoice = ThemeChoice.System,
    val autoApply: Boolean = false,
    val autoLeaveIntroSeen: Boolean = false,
)

class Settings(context: Context) {
    private val sp = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _prefs = MutableStateFlow(read())
    val prefs: StateFlow<Prefs> = _prefs.asStateFlow()

    private fun read() = Prefs(
        keepSignedIn = sp.getBoolean("keepSignedIn", true),
        backgroundSync = sp.getBoolean("backgroundSync", true),
        haptics = sp.getBoolean("haptics", true),
        updateChecks = sp.getBoolean("updateChecks", true),
        gatePassReason = sp.getString("gatePassReason", null) ?: GatePass.DEFAULT_REASON,
        theme = runCatching { ThemeChoice.valueOf(sp.getString("theme", null) ?: "System") }.getOrDefault(ThemeChoice.System),
        autoApply = sp.getBoolean("autoApply", false),
        autoLeaveIntroSeen = sp.getBoolean("autoLeaveIntroSeen", false),
    )

    fun update(transform: (Prefs) -> Prefs) {
        val p = transform(_prefs.value)
        sp.edit()
            .putBoolean("keepSignedIn", p.keepSignedIn)
            .putBoolean("backgroundSync", p.backgroundSync)
            .putBoolean("haptics", p.haptics)
            .putBoolean("updateChecks", p.updateChecks)
            .putString("gatePassReason", p.gatePassReason)
            .putString("theme", p.theme.name)
            .putBoolean("autoApply", p.autoApply)
            .putBoolean("autoLeaveIntroSeen", p.autoLeaveIntroSeen)
            .apply()
        _prefs.value = p
    }
}
