package app.camuplus.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.window.Dialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.camuplus.data.GatePass
import app.camuplus.data.LeaveRecord
import app.camuplus.ui.AppViewModel
import app.camuplus.ui.TabScreen
import app.camuplus.ui.components.ButtonKind
import app.camuplus.ui.components.CamuButton
import app.camuplus.ui.components.Capsule
import app.camuplus.ui.components.GlassCard
import app.camuplus.ui.components.InnerShape
import app.camuplus.ui.components.RowGap
import app.camuplus.ui.components.ScreenHeader
import app.camuplus.ui.components.StatusChip
import app.camuplus.ui.components.ToggleRow
import app.camuplus.ui.components.calm
import app.camuplus.ui.components.camuBlur
import app.camuplus.ui.components.enter
import app.camuplus.ui.components.pressScale
import app.camuplus.ui.components.rememberHaptics
import app.camuplus.ui.theme.Camu
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun LeaveScreen(vm: AppViewModel) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val parentEmail by vm.parentEmail.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val p = Camu.colors
    var onboardingPage by rememberSaveable { mutableStateOf(if (prefs.autoLeaveIntroSeen) "controls" else "intro") }
    val openAutoApprove = LocalOpenAutoApprove.current
    val openHelp = LocalOpenAutoLeaveHelp.current
    val openHistory = LocalOpenLeaveHistory.current

    var askingParent by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        val backdropBlur by animateDpAsState(if (onboardingPage == "approval" || askingParent) 24.dp else 0.dp, calm(), label = "leaveBlur")
        Box(Modifier.fillMaxSize().camuBlur(backdropBlur)) {
            TabScreen(vm) {
                item("head") {
                    ScreenHeader("Leave", modifier = Modifier.padding(horizontal = 4.dp).enter(0), trailing = { HelpButton(openHelp) })
                }
                when (onboardingPage) {
                    "intro" -> {
                        item("hero") {
                            AutoHero(
                                title = "Meet\nAuto Leave",
                                body = "Camu+ applies your gate passes for the week in a single tap — or automatically once outing opens. Link a parent account to approve them too.",
                                modifier = Modifier.padding(top = 4.dp).enter(0),
                            )
                        }
                        item("continue") {
                            CamuButton(
                                "Continue",
                                {
                                    vm.updatePrefs { it.copy(autoLeaveIntroSeen = true) }
                                    onboardingPage = if (parentEmail != null) "controls" else "approval"
                                },
                                Modifier.fillMaxWidth().enter(1),
                            )
                        }
                    }
                    else -> {
                        item("gate") { GatePassCard(vm, Modifier.padding(top = 20.dp).enter(1)) }
                        item("auto") { AutoApplyRow(vm, Modifier.enter(2)) { askingParent = it } }

                        item("advanced") { AdvancedAutoLeaveSection(vm, Modifier.enter(3)) }
                        item("history") { HistoryRow(snap.leaves.size, openHistory, Modifier.enter(4)) }
                    }
                }
            }
        }
        if (onboardingPage == "approval") {
            Dialog(onDismissRequest = {}) {
                GlassCard(Modifier.fillMaxWidth().padding(24.dp), padding = 22.dp) {
                    Column {
                        Text("Set up parent approval?", style = Camu.type.heading, color = p.ink)
                        Text(
                            "Would you like to set up parent approval so outings can be automatically approved too?",
                            style = Camu.type.body, color = p.inkSoft, modifier = Modifier.padding(top = 10.dp),
                        )
                        Text(
                            "You can also turn on parent approval later in Profile.",
                            style = Camu.type.caption, color = p.inkSoft, modifier = Modifier.padding(top = 8.dp),
                        )
                        CamuButton(
                            "Set up parent approval",
                            { onboardingPage = "controls"; openAutoApprove() },
                            Modifier.fillMaxWidth().padding(top = 18.dp),
                        )
                        CamuButton(
                            "Not now",
                            { onboardingPage = "controls" },
                            Modifier.fillMaxWidth().padding(top = 10.dp),
                            kind = ButtonKind.Danger,
                        )
                    }
                }
            }
        }
    }
}

/**
 * One tap: a 2-second fill you can stop by tapping again, then one Week End Gate Pass goes out
 * for each remaining Auto Leave day this week, at the times set in the user's schedule.
 * The pause only catches accidental taps.
 */
@Composable
private fun GatePassCard(vm: AppViewModel, modifier: Modifier) {
    val p = Camu.colors
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val results by vm.gateResults.collectAsStateWithLifecycle()
    val sending by vm.gateSending.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val now = rememberNow()
    val plan = remember(snap.leaves, prefs.schedule, now) { GatePass.plan(snap.leaves, prefs.schedule, now) }
    val toSend = plan.count { it.state == GatePass.State.ToSend }

    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val fill = remember { Animatable(0f) }
    var job by remember { mutableStateOf<Job?>(null) }
    var armed by remember { mutableStateOf(false) }
    val src = remember { MutableInteractionSource() }
    val enabled = toSend > 0 && !sending

    GlassCard(modifier.fillMaxWidth(), padding = 22.dp) {
        Column {
            Text("This week", style = Camu.type.heading, color = p.ink)

            if (plan.isEmpty()) {
                Text(
                    "No Auto Leave days selected. Pick days in Advanced auto leave options.",
                    style = Camu.type.caption, color = p.inkSoft, modifier = Modifier.padding(top = 10.dp),
                )
            } else {
                Column(Modifier.padding(top = 16.dp).clip(InnerShape).background(p.inkFaint.copy(alpha = p.inkFaint.alpha * 0.5f))) {
                    plan.forEachIndexed { i, d ->
                        DayRow(d, results[d.date])
                        if (i < plan.lastIndex) Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(1.dp).background(p.inkFaint))
                    }
                }
            }

            Box(
                Modifier
                    .padding(top = 18.dp)
                    .fillMaxWidth()
                    .height(56.dp)
                    .pressScale(src, 0.97f)
                    .clip(Capsule)
                    .background(p.ink.copy(alpha = if (enabled || armed) 1f else 0.35f))
                    .clickable(src, indication = null, enabled = enabled, role = Role.Button) {
                        if (armed) {
                            job?.cancel(); armed = false; haptics.reject()
                            scope.launch { fill.animateTo(0f, tween(250)) }
                        } else {
                            haptics.tick(); armed = true
                            job = scope.launch {
                                try {
                                    fill.snapTo(0f)
                                    fill.animateTo(1f, tween(2000, easing = LinearEasing))
                                    armed = false
                                    vm.applyGatePass()
                                    fill.animateTo(0f, tween(400))
                                } finally { armed = false }
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(fill.value).align(Alignment.CenterStart).background(p.good))
                if (sending) CircularProgressIndicator(Modifier.padding(4.dp).width(22.dp).height(22.dp), color = p.canvas, strokeWidth = 2.dp)
                else Text(
                    when {
                        armed -> "Sending in a moment… tap to stop"
                        toSend == 0 -> "Leaves Applied"
                        toSend == 1 -> "Apply 1 gate pass"
                        else -> "Apply $toSend gate passes"
                    },
                    style = Camu.type.bodyStrong, color = p.canvas,
                )
            }
        }
    }
}

@Composable
private fun AutoApplyRow(vm: AppViewModel, modifier: Modifier, onAskingChange: (Boolean) -> Unit) {
    val p = Camu.colors
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val parentEmail by vm.parentEmail.collectAsStateWithLifecycle()
    val openAutoApprove = LocalOpenAutoApprove.current
    var askParent by remember { mutableStateOf(false) }
    // The dialog has its own window, so LeaveScreen blurs the page behind it.
    LaunchedEffect(askParent) { onAskingChange(askParent) }
    GlassCard(modifier.fillMaxWidth(), padding = 16.dp) {
        Column {
            ToggleRow(
                "Automatic application",
                "Sends this week's gate passes on their own once outing opens, so you never miss the window.",
                prefs.autoApply,
                { v -> vm.updatePrefs { it.copy(autoApply = v) } },
            )
            Box(Modifier.padding(vertical = 12.dp).fillMaxWidth().height(1.dp).background(p.inkFaint))
            ToggleRow(
                "Automatic approval",
                "Approves each pass from your linked parent account the moment it's sent.",
                prefs.autoApprove && parentEmail != null,
                { v ->
                    when {
                        !v -> vm.updatePrefs { it.copy(autoApprove = false) }
                        vm.parentEmail.value == null -> askParent = true
                        else -> vm.updatePrefs { it.copy(autoApprove = true) }
                    }
                },
            )
        }
    }
    if (askParent) {
        Dialog(onDismissRequest = { askParent = false }) {
            GlassCard(Modifier.fillMaxWidth().padding(24.dp), padding = 22.dp) {
                Column {
                    Text("Parent login needed", style = Camu.type.heading, color = p.ink)
                    Text(
                        "Auto approval works through your parent's Camu account. Add a parent login in Profile to turn it on.",
                        style = Camu.type.body, color = p.inkSoft, modifier = Modifier.padding(top = 10.dp),
                    )
                    CamuButton(
                        "Add parent login",
                        {
                            askParent = false
                            vm.updatePrefs { it.copy(autoApprove = true) }
                            openAutoApprove()
                        },
                        Modifier.fillMaxWidth().padding(top = 18.dp),
                    )
                    CamuButton(
                        "Not now",
                        { askParent = false },
                        Modifier.fillMaxWidth().padding(top = 10.dp),
                        kind = ButtonKind.Glass,
                    )
                }
            }
        }
    }
}

@Composable
private fun HelpButton(onClick: () -> Unit) {
    val p = Camu.colors
    val src = remember { MutableInteractionSource() }
    Box(
        Modifier
            .size(30.dp)
            .pressScale(src)
            .clip(CircleShape)
            .background(p.inkFaint)
            .clickable(src, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "What is Auto Leave" },
        contentAlignment = Alignment.Center,
    ) {
        Text("?", style = Camu.type.bodyStrong, color = p.ink)
    }
}

@Composable
private fun HistoryRow(count: Int, onOpen: () -> Unit, modifier: Modifier) {
    val p = Camu.colors
    val src = remember { MutableInteractionSource() }
    GlassCard(
        modifier
            .fillMaxWidth()
            .pressScale(src)
            .clickable(src, indication = null, role = Role.Button, onClick = onOpen),
        padding = 18.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("History", style = Camu.type.heading, color = p.ink)
                Text("$count requests", style = Camu.type.caption, color = p.inkSoft)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = p.inkSoft)
        }
    }
}

@Composable
private fun DayRow(d: GatePass.Day, result: GatePass.Outcome?) {
    val p = Camu.colors
    val (label, color) = when {
        result is GatePass.Outcome.Sent -> "Sent" to p.good
        result is GatePass.Outcome.AlreadyHad -> "Already on Camu" to p.good
        result is GatePass.Outcome.Failed -> result.why to p.bad
        d.state == GatePass.State.AlreadyApplied -> approvalLabel(d.leave)
        d.state == GatePass.State.Over -> "Over" to p.inkSoft
        else -> "Will send" to p.ink
    }
    val tint by animateColorAsState(color, calm(), label = "dayState")
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${d.date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${d.date.dayOfMonth} ${d.date.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)}",
                    style = Camu.type.bodyStrong, color = if (d.state == GatePass.State.Over) p.inkSoft else p.ink,
                )
                if (d.date == LocalDate.now()) {
                    Text(
                        "Today", style = Camu.type.caption, color = p.canvas,
                        modifier = Modifier.padding(start = 8.dp).clip(Capsule).background(p.ink).padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Text("${fmtTime(d.out)} to ${fmtTime(d.back)}", style = Camu.type.caption, color = p.inkSoft)
        }
        RowGap(10)
        StatusChip(label, tint)
    }
}

/** Server-side approval state of a pass already on Camu; parent approval counts as approved. */
@Composable
private fun approvalLabel(leave: LeaveRecord?): Pair<String, Color> {
    val p = Camu.colors
    val statuses = listOfNotNull(leave?.status, leave?.parentStatus)
    return when {
        // Camu's overall status moves on to Completed/Expired after the day, even if a parent approved it.
        leave?.status == "Completed" -> "Completed" to p.inkSoft
        leave?.status == "Expired" -> "Expired" to p.inkSoft
        "Rejected" in statuses -> "Rejected" to p.bad
        "Approved" in statuses -> "Approved" to p.good
        else -> "Awaiting approval" to p.warn
    }
}

@Composable
internal fun LeaveCard(l: LeaveRecord, modifier: Modifier, onCancel: (() -> Unit)?) {
    val p = Camu.colors
    var confirm by remember { mutableStateOf(false) }
    val from = date(l.from); val to = date(l.to)
    val src = remember { MutableInteractionSource() }
    GlassCard(modifier.fillMaxWidth(), padding = 18.dp) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (from == null) l.from else if (to == null || to == from) fmtDayShort(from) else "${fmtDayShort(from)} to ${fmtDayShort(to)}",
                        style = Camu.type.bodyStrong, color = p.ink,
                    )
                    val time = if (l.isGatePass && l.fromTime != null && l.toTime != null) "${fmtTime(l.fromTime)} to ${fmtTime(l.toTime)}" else null
                    Text(
                        listOfNotNull(l.type, time, l.reason.ifBlank { null }, l.periods).joinToString(", "),
                        style = Camu.type.caption, color = p.inkSoft,
                    )
                }
                LeaveStatusChip(l.status)
            }
            if (onCancel != null && !l.isGatePass && l.status == "Submitted") {
                AnimatedVisibility(!confirm, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                    Text(
                        "Cancel this leave", style = Camu.type.label, color = p.bad,
                        modifier = Modifier.padding(top = 12.dp).pressScale(src).clickable(src, null) { confirm = true },
                    )
                }
                AnimatedVisibility(confirm, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                    Column(Modifier.padding(top = 12.dp)) {
                        Text("Camu will mark it cancelled. You'd have to apply again.", style = Camu.type.caption, color = p.inkSoft)
                        Row(Modifier.padding(top = 10.dp)) {
                            CamuButton("Keep it", { confirm = false }, Modifier.weight(1f), kind = ButtonKind.Glass)
                            RowGap(10)
                            CamuButton("Cancel leave", { confirm = false; onCancel() }, Modifier.weight(1f), kind = ButtonKind.Danger)
                        }
                    }
                }
            }
        }
    }
}

