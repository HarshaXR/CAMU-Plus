package app.camuplus.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.camuplus.data.Profile
import app.camuplus.ui.AppViewModel
import app.camuplus.ui.components.ButtonKind
import app.camuplus.ui.components.CamuButton
import app.camuplus.ui.components.Capsule
import app.camuplus.ui.components.RootSheet
import app.camuplus.ui.components.calm
import app.camuplus.ui.components.pressScale
import app.camuplus.ui.components.rememberHaptics
import app.camuplus.ui.theme.Camu

/** Every word of the student's name, in the order Camu lists it (given name first for Woxsen accounts). */
fun nameWords(p: Profile?): List<String> =
    "${p?.lastName.orEmpty()} ${p?.firstName.orEmpty()}"
        .split(Regex("\\s+")).map { it.trim() }.filter { it.isNotEmpty() }
        .map { w -> w.lowercase().replaceFirstChar { it.titlecase() } }
        .distinct()

/** The name the app greets the student by: their pick if it's still one of their name's words, else the default. */
fun displayName(p: Profile?, chosen: String?): String {
    val words = nameWords(p)
    return chosen?.takeIf { it in words }
        ?: p?.lastName?.ifBlank { null }?.trim()?.split(Regex("\\s+"))?.firstOrNull()?.lowercase()?.replaceFirstChar { it.titlecase() }
        ?: words.firstOrNull().orEmpty()
}

/** The "Edit display name" row in Preferences. */
@Composable
fun DisplayNameRow(current: String, onClick: () -> Unit) {
    val p = Camu.colors
    val haptics = rememberHaptics()
    val src = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .pressScale(src, 0.98f)
            .clickable(src, indication = null, role = Role.Button) { haptics.tick(); onClick() }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Edit display name", style = Camu.type.bodyStrong, color = p.ink)
            Text("Camu+ calls you $current", style = Camu.type.caption, color = p.inkSoft)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = p.inkSoft)
    }
}

/** Sheet to pick which word of the student's name the app uses. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DisplayNameSheet(vm: AppViewModel, visible: Boolean, onClose: () -> Unit) {
    RootSheet(visible, onClose) {
        val p = Camu.colors
        val profile by vm.profile.collectAsStateWithLifecycle()
        val prefs by vm.prefs.collectAsStateWithLifecycle()
        val haptics = rememberHaptics()
        val words = nameWords(profile)
        val current = displayName(profile, prefs.displayName)

        Text("Edit display name", style = Camu.type.title, color = p.ink, modifier = Modifier.sheetStagger(0))
        Text(
            "Pick the name Camu+ greets you by.",
            style = Camu.type.body, color = p.inkSoft,
            modifier = Modifier.sheetStagger(1).padding(top = 8.dp),
        )
        FlowRow(
            Modifier.sheetStagger(2).fillMaxWidth().padding(top = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            words.forEach { w ->
                val on = w == current
                val bg by animateColorAsState(if (on) p.ink else Color.Transparent, calm(), label = "nameBg")
                val fg by animateColorAsState(if (on) p.canvas else p.ink, calm(), label = "nameFg")
                val src = remember(w) { MutableInteractionSource() }
                Text(
                    w,
                    style = Camu.type.bodyStrong, color = fg,
                    modifier = Modifier
                        .pressScale(src, 0.94f)
                        .clip(Capsule)
                        .background(bg)
                        .border(1.dp, if (on) Color.Transparent else p.inkFaint, Capsule)
                        .semantics { selected = on }
                        .clickable(src, indication = null, role = Role.RadioButton) {
                            if (!on) { haptics.tick(); vm.updatePrefs { it.copy(displayName = w) } }
                        }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                )
            }
        }
        CamuButton("Done", onClose, Modifier.sheetStagger(3).fillMaxWidth().padding(top = 24.dp), kind = ButtonKind.Glass)
    }
}
