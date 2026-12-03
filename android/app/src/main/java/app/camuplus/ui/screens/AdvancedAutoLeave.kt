package app.camuplus.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.camuplus.data.AutoSchedule
import app.camuplus.data.DaySchedule
import app.camuplus.ui.AppViewModel
import app.camuplus.ui.components.GlassCard
import app.camuplus.ui.components.Gap
import app.camuplus.ui.components.RootSheet
import app.camuplus.ui.components.SheetScope
import app.camuplus.ui.components.ToggleRow
import app.camuplus.ui.components.WheelTimePicker
import app.camuplus.ui.components.calm
import app.camuplus.ui.components.pressScale
import app.camuplus.ui.components.rememberHaptics
import app.camuplus.ui.theme.Camu
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// Back stays at least MIN_GAP minutes after Out, within the same day.
private const val MIN_GAP = 30L
private val LATEST_OUT = LocalTime.of(23, 15)
private val EARLIEST_BACK = LocalTime.of(0, 30)

private fun DayOfWeek.fullName() = getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH)

private val SummaryTime = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)

/** One line for the Leave page row: the days and shared times, or just a day count. */
private fun scheduleSummary(schedule: List<DaySchedule>): String {
    val on = schedule.filter { it.enabled }.sortedBy { it.day }
    if (on.isEmpty()) return "Off for every day"
    val first = on.first()
    if (on.all { it.out == first.out && it.back == first.back }) {
        val days = on.joinToString(", ") { it.day.getDisplayName(java.time.format.TextStyle.SHORT, Locale.ENGLISH) }
        return "$days · ${first.out.format(SummaryTime)} – ${first.back.format(SummaryTime)}"
    }
    return if (on.size == 1) "1 day" else "${on.size} days"
}

/** Per-weekday Auto Leave: a row on the Leave page that opens the day and time settings in a sheet. */
@Composable
fun AdvancedAutoLeaveSection(vm: AppViewModel, modifier: Modifier = Modifier) {
    val prefs by vm.prefs.collectAsState()
    val p = Camu.colors
    val haptics = rememberHaptics()
    var open by rememberSaveable { mutableStateOf(false) }
    val src = remember { MutableInteractionSource() }

    GlassCard(
        modifier
            .fillMaxWidth()
            .pressScale(src)
            .clickable(src, indication = null, role = Role.Button) { haptics.tick(); open = true },
        padding = 18.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Advanced auto leave options", style = Camu.type.heading, color = p.ink)
                Text(
                    scheduleSummary(prefs.schedule), style = Camu.type.caption, color = p.inkSoft,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = p.inkSoft)
        }
    }

    // Rendered at the app root: read state from vm here, not from LeaveScreen's locals.
    RootSheet(visible = open, onClose = { open = false }, heightFraction = null) {
        AdvancedAutoLeaveSheet(vm)
    }
}

@Composable
private fun SheetScope.AdvancedAutoLeaveSheet(vm: AppViewModel) {
    val prefs by vm.prefs.collectAsState()
    val schedule = prefs.schedule
    val p = Camu.colors
    val haptics = rememberHaptics()
    var selected by remember { mutableStateOf(LocalDate.now().dayOfWeek) }
    val entry = schedule.firstOrNull { it.day == selected } ?: AutoSchedule.DEFAULT.first { it.day == selected }

    fun save(d: DaySchedule) = vm.updatePrefs { pr ->
        pr.copy(schedule = pr.schedule.map { if (it.day == d.day) d else it })
    }

    Text("Advanced auto leave options", style = Camu.type.title, color = p.ink, modifier = Modifier.sheetStagger(0))
    Gap(8)
    Text(
        "Choose which days Auto Leave covers and when you head out and come back.",
        style = Camu.type.caption, color = p.inkSoft, modifier = Modifier.sheetStagger(1),
    )
    Gap(20)
    Row(Modifier.sheetStagger(2).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        DayOfWeek.entries.forEach { day ->
            val on = schedule.firstOrNull { it.day == day }?.enabled ?: false
            DayChip(day, on, day == selected) {
                if (day != selected) { haptics.tick(); selected = day }
            }
        }
    }

    Column(Modifier.sheetStagger(3).fillMaxWidth()) {
        ToggleRow(
            "Auto Leave on ${selected.fullName()}",
            "Camu+ sends a gate pass for this day.",
            entry.enabled,
            { save(entry.copy(enabled = it)) },
            Modifier.padding(top = 14.dp),
        )

        AnimatedVisibility(
            entry.enabled,
            enter = fadeIn(calm()) + expandVertically(calm()),
            exit = fadeOut(calm()) + shrinkVertically(calm()),
        ) {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LabelledPicker("Out", entry.out, Modifier.weight(1f)) { t ->
                    val o = minOf(t, LATEST_OUT)
                    val b = if (entry.back < o.plusMinutes(MIN_GAP)) o.plusMinutes(MIN_GAP) else entry.back
                    save(entry.copy(out = o, back = b))
                }
                LabelledPicker("Back", entry.back, Modifier.weight(1f)) { t ->
                    val b = maxOf(t, EARLIEST_BACK)
                    val o = if (entry.out > b.minusMinutes(MIN_GAP)) b.minusMinutes(MIN_GAP) else entry.out
                    save(entry.copy(out = o, back = b))
                }
            }
        }
    }

    AnimatedVisibility(
        schedule != AutoSchedule.DEFAULT,
        modifier = Modifier.sheetStagger(4),
        enter = fadeIn(calm()) + expandVertically(calm()),
        exit = fadeOut(calm()) + shrinkVertically(calm()),
    ) {
        val src = remember { MutableInteractionSource() }
        Box(Modifier.fillMaxWidth().padding(top = 12.dp), contentAlignment = Alignment.Center) {
            Text(
                "Reset to default",
                style = Camu.type.label,
                color = p.inkSoft,
                modifier = Modifier
                    .pressScale(src)
                    .clip(CircleShape)
                    .clickable(src, indication = null, role = Role.Button) {
                        haptics.tick()
                        vm.updatePrefs { it.copy(schedule = AutoSchedule.DEFAULT) }
                    }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .semantics { contentDescription = "Reset to default, Thursday to Sunday, 6 AM to 9 PM, Thursday from 10:15 AM" },
            )
        }
    }
}

@Composable
private fun DayChip(day: DayOfWeek, enabled: Boolean, selected: Boolean, onClick: () -> Unit) {
    val p = Camu.colors
    val src = remember { MutableInteractionSource() }
    val fill by animateColorAsState(if (enabled) p.ink else p.canvas.copy(alpha = 0f), calm(), label = "dayFill")
    val text by animateColorAsState(if (enabled) p.canvas else p.inkSoft, calm(), label = "dayText")
    val edge by animateColorAsState(if (enabled) p.ink else p.inkFaint, calm(), label = "dayEdge")
    val ring by animateFloatAsState(if (selected) 1f else 0f, calm(), label = "dayRing")
    Box(
        Modifier
            .size(38.dp)
            .pressScale(src)
            .clip(CircleShape)
            .border(2.dp, p.ink.copy(alpha = ring), CircleShape)
            .clickable(src, indication = null, role = Role.Tab, onClick = onClick)
            .semantics {
                this.selected = selected
                contentDescription = "${day.fullName()}, Auto Leave ${if (enabled) "on" else "off"}"
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(30.dp)
                .graphicsLayer { val s = 0.94f + 0.06f * ring; scaleX = s; scaleY = s }
                .clip(CircleShape)
                .background(fill)
                .border(1.dp, edge, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(day.fullName().take(1), style = Camu.type.label, color = text)
        }
    }
}

@Composable
private fun LabelledPicker(label: String, time: LocalTime, modifier: Modifier, onChange: (LocalTime) -> Unit) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = Camu.type.caption, color = Camu.colors.inkSoft, modifier = Modifier.padding(bottom = 6.dp))
        WheelTimePicker(time, onChange, Modifier.fillMaxWidth())
    }
}
