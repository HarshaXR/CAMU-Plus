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
import androidx.compose.ui.draw.blur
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
import app.camuplus.ui.components.SectionTitle
import app.camuplus.ui.components.StatusChip
import app.camuplus.ui.components.ToggleRow
import app.camuplus.ui.components.calm
import app.camuplus.ui.components.enter
import app.camuplus.ui.components.pressScale
import app.camuplus.ui.components.rememberHaptics
import app.camuplus.ui.theme.Camu
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private val Done = setOf("Cancelled", "Rejected", "Expired", "Completed")

@Composable
fun LeaveScreen(vm: AppViewModel) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val parentEmail by vm.parentEmail.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val p = Camu.colors
    val today = LocalDate.now()
    val upcoming = snap.leaves.filter { it.status !in Done && (date(it.to) ?: today.minusDays(1)) >= today }
        .sortedWith(compareBy({ it.from }, { it.fromTime }))
    val past = snap.leaves.filter { it !in upcoming }
    var showAll by rememberSaveable { mutableStateOf(false) }
    var onboardingPage by rememberSaveable { mutableStateOf(if (prefs.autoLeaveIntroSeen) "controls" else "intro") }
    val openAutoApprove = LocalOpenAutoApprove.current

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().blur(if (onboardingPage == "approval") 24.dp else 0.dp)) {
            TabScreen(vm) {
                item("head") { ScreenHeader("Leave", modifier = Modifier.padding(horizontal = 4.dp).enter(0)) }
                when (onboardingPage) {
                    "intro" -> {
                        item("hero") {
                            AutoHero(
                                title = "Meet\nAuto Leave",
                                body = "Camu+ applies your weekend gate passes, Thursday to Sunday, in a single tap — or automatically once outing opens. Link a parent account to approve them too.",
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
                        item("auto") { AutoApplyRow(vm, Modifier.enter(2)) }

                        item("up-title") { SectionTitle("Coming up", Modifier.enter(3), detail = if (upcoming.isEmpty()) null else "${upcoming.size}") }
                        if (upcoming.isEmpty()) item("up-empty") {
                            GlassCard(Modifier.fillMaxWidth().enter(3)) { Text("Nothing planned. Your next weekend is free to claim.", style = Camu.type.body, color = p.inkSoft) }
                        } else upcoming.forEachIndexed { i, l ->
                            item("up-${l.id}") { LeaveCard(l, Modifier.enter(3 + i).animateItem(), onCancel = { vm.cancelLeave(l) }) }
                        }

                        if (past.isNotEmpty()) {
                            item("past-title") { SectionTitle("History", Modifier.enter(6), detail = "${past.size} requests") }
                            val shown = if (showAll) past else past.take(6)
                            shown.forEachIndexed { i, l -> item("past-${l.id}") { LeaveCard(l, Modifier.enter(7 + i).animateItem(), onCancel = null) } }
                            if (past.size > 6) item("more") {
                                CamuButton(if (showAll) "Show less" else "Show all ${past.size}", { showAll = !showAll }, Modifier.enter(12), kind = ButtonKind.Glass)
                            }
                        }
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
                            "You can also turn on parent approval later in Settings.",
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
 * for each remaining day, Thursday to Sunday, 6 AM to 9 PM. The pause only catches accidental taps.
 */
@Composable
private fun GatePassCard(vm: AppViewModel, modifier: Modifier) {
    val p = Camu.colors
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val results by vm.gateResults.collectAsStateWithLifecycle()
    val sending by vm.gateSending.collectAsStateWithLifecycle()
    val now = rememberNow()
    val plan = remember(snap.leaves, now) { GatePass.plan(snap.leaves, now) }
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
            Text("This weekend", style = Camu.type.heading, color = p.ink)

            Column(Modifier.padding(top = 16.dp).clip(InnerShape).background(p.inkFaint.copy(alpha = p.inkFaint.alpha * 0.5f))) {
                plan.forEachIndexed { i, d ->
                    DayRow(d, results[d.date])
                    if (i < plan.lastIndex) Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(1.dp).background(p.inkFaint))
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
                        toSend == 0 -> "This weekend is covered"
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
private fun AutoApplyRow(vm: AppViewModel, modifier: Modifier) {
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    GlassCard(modifier.fillMaxWidth(), padding = 16.dp) {
        ToggleRow(
            "Automatic application",
            "Sends the weekend's gate passes on their own once outing opens, so you never miss the window.",
            prefs.autoApply,
            { v -> vm.updatePrefs { it.copy(autoApply = v) } },
        )
    }
}

@Composable
private fun DayRow(d: GatePass.Day, result: GatePass.Outcome?) {
    val p = Camu.colors
    val (label, color) = when {
        result is GatePass.Outcome.Sent -> "Sent" to p.good
        result is GatePass.Outcome.AlreadyHad -> "Already on Camu" to p.good
        result is GatePass.Outcome.Failed -> result.why to p.bad
        d.state == GatePass.State.AlreadyApplied -> "Applied" to p.good
        d.state == GatePass.State.Over -> "Over" to p.inkSoft
        else -> "Will send" to p.ink
    }
    val tint by animateColorAsState(color, calm(), label = "dayState")
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                "${d.date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${d.date.dayOfMonth} ${d.date.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)}",
                style = Camu.type.bodyStrong, color = if (d.state == GatePass.State.Over) p.inkSoft else p.ink,
            )
            Text("${fmtTime(d.out)} to ${fmtTime(d.back)}", style = Camu.type.caption, color = p.inkSoft)
        }
        RowGap(10)
        StatusChip(label, tint)
    }
}

@Composable
private fun LeaveCard(l: LeaveRecord, modifier: Modifier, onCancel: (() -> Unit)?) {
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

