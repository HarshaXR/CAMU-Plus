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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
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
import app.camuplus.ui.components.Gap
import app.camuplus.ui.components.GlassCard
import app.camuplus.ui.components.InnerShape
import app.camuplus.ui.components.RootSheet
import app.camuplus.ui.components.RowGap
import app.camuplus.ui.components.ScreenHeader
import app.camuplus.ui.components.StatusChip
import app.camuplus.ui.components.ToggleRow
import app.camuplus.ui.components.calm
import app.camuplus.ui.components.enter
import app.camuplus.ui.components.pressScale
import app.camuplus.ui.components.rememberHaptics
import app.camuplus.ui.theme.Camu
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import app.camuplus.ui.components.SheetScope
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.key
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDateTime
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

    Box(Modifier.fillMaxSize()) {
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
                    item("auto") { AutoApplyRow(vm, Modifier.enter(2)) }

                    item("advanced") { AdvancedAutoLeaveSection(vm, Modifier.enter(3)) }
                    item("history") { HistoryRow(snap.leaves.size, openHistory, Modifier.enter(4)) }
                }
            }
        }
        // An onboarding question: it has to be answered, so the sheet can't be swiped away.
        RootSheet(visible = onboardingPage == "approval", onClose = {}, dismissible = false) {
            Text("Set up parent approval?", style = Camu.type.title, color = p.ink, modifier = Modifier.sheetStagger(0))
            Gap(10)
            Column(Modifier.sheetStagger(1), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Would you like to set up parent approval so outings can be automatically approved too?",
                    style = Camu.type.body, color = p.inkSoft,
                )
                Text("You can also turn on parent approval later in Profile.", style = Camu.type.caption, color = p.inkSoft)
            }
            Gap(26)
            Column(Modifier.sheetStagger(2).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CamuButton(
                    "Set up parent approval",
                    { onboardingPage = "controls"; openAutoApprove() },
                    Modifier.fillMaxWidth(),
                )
                CamuButton("Not now", { onboardingPage = "controls" }, Modifier.fillMaxWidth(), kind = ButtonKind.Glass)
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
    val opensAt = remember(plan) { plan.firstOrNull()?.date?.let(GatePass::opensAt) }
    val clock = rememberClockUntil(opensAt)
    val closed = opensAt != null && clock.isBefore(opensAt)
    val left = if (closed) Duration.between(clock, opensAt) else Duration.ZERO
    val counting = closed && left <= Duration.ofHours(12)

    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val fill = remember { Animatable(0f) }
    var job by remember { mutableStateOf<Job?>(null) }
    var armed by remember { mutableStateOf(false) }
    val src = remember { MutableInteractionSource() }
    val enabled = toSend > 0 && !sending && !closed
    var openDate by remember { mutableStateOf<LocalDate?>(null) }
    // Keeps the last day on screen while the sheet slides away.
    var shownDate by remember { mutableStateOf<LocalDate?>(null) }
    val shownDay = plan.firstOrNull { it.date == shownDate }

    GlassCard(modifier.fillMaxWidth(), padding = 22.dp) {
        Column {
            Text("This week", style = Camu.type.heading, color = p.ink)

            if (plan.isEmpty()) {
                Text(
                    "No Auto Leave days selected. Pick days in Advanced auto leave options.",
                    style = Camu.type.caption, color = p.inkSoft, modifier = Modifier.padding(top = 10.dp),
                )
            } else {
                Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    plan.forEach { d -> DayRow(d, results[d.date], showStatus = !closed) { openDate = d.date; shownDate = d.date } }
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
                if (closed) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (counting) "Leave opens in " else "Leave opens on Thursday", style = Camu.type.bodyStrong, color = p.canvas)
                    if (counting) Countdown(left, p.canvas)
                }
                else if (sending) CircularProgressIndicator(Modifier.padding(4.dp).width(22.dp).height(22.dp), color = p.canvas, strokeWidth = 2.dp)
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
    RootSheet(visible = openDate != null && shownDay != null, onClose = { openDate = null }, heightFraction = 0.9f) {
        if (shownDay != null) GatePassDetails(shownDay, sending, closed, onCancel = { vm.cancelGatePass(it) }) { vm.applyGatePass(shownDay.date) }
    }
}

@Composable
private fun AutoApplyRow(vm: AppViewModel, modifier: Modifier) {
    val p = Camu.colors
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val parentEmail by vm.parentEmail.collectAsStateWithLifecycle()
    val openAutoApprove = LocalOpenAutoApprove.current
    var askParent by remember { mutableStateOf(false) }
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
    RootSheet(visible = askParent, onClose = { askParent = false }) {
        Text("Parent login needed", style = Camu.type.title, color = p.ink, modifier = Modifier.sheetStagger(0))
        Gap(10)
        Text(
            "Auto approval works through your parent's Camu account. Add a parent login in Profile to turn it on.",
            style = Camu.type.body, color = p.inkSoft, modifier = Modifier.sheetStagger(1),
        )
        Gap(26)
        Column(Modifier.sheetStagger(2).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CamuButton(
                "Add parent login",
                {
                    askParent = false
                    vm.updatePrefs { it.copy(autoApprove = true) }
                    openAutoApprove()
                },
                Modifier.fillMaxWidth(),
            )
            CamuButton("Not now", { askParent = false }, Modifier.fillMaxWidth(), kind = ButtonKind.Glass)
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
private fun DayRow(d: GatePass.Day, result: GatePass.Outcome?, showStatus: Boolean, onOpen: () -> Unit) {
    val p = Camu.colors
    val (label, color) = when {
        result is GatePass.Outcome.Failed -> result.why to p.bad
        // Camu's record wins over the send result, so an auto-approved pass reads Approved, not Applied.
        d.state == GatePass.State.AlreadyApplied -> approvalLabel(d.leave)
        result is GatePass.Outcome.Sent || result is GatePass.Outcome.AlreadyHad -> "Applied" to p.warn
        d.state == GatePass.State.Over -> "Over" to p.inkSoft
        else -> "Will send" to p.ink
    }
    val tint by animateColorAsState(color, calm(), label = "dayState")
    val src = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .pressScale(src, 0.98f)
            .clip(InnerShape)
            .background(p.inkFaint.copy(alpha = p.inkFaint.alpha * 0.5f))
            .clickable(src, indication = null, role = Role.Button, onClick = onOpen)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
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
        if (showStatus) {
            RowGap(10)
            StatusChip(label, tint)
        }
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
        else -> "Applied" to p.warn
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

private val stampFmt = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH)
private fun fmtStamp(millis: Long) = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(stampFmt)

/** The "About this Gatepass" sheet: times, then applied → approved progress, or a button to apply. */
@Composable
private fun SheetScope.GatePassDetails(
    d: GatePass.Day, sending: Boolean, closed: Boolean, onCancel: (LeaveRecord) -> Unit, onApply: () -> Unit,
) {
    val p = Camu.colors
    val leave = d.leave
    val day = "${d.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)} ${fmtDayShort(d.date)}"
    Text("About this Gatepass", style = Camu.type.title, color = p.ink, modifier = Modifier.sheetStagger(0))
    Gap(18)
    Column(Modifier.sheetStagger(1).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(
            "From:" to "$day, ${leave?.fromTime?.let(::fmtTime) ?: fmtTime(d.out)}",
            "To:" to "$day, ${leave?.toTime?.let(::fmtTime) ?: fmtTime(d.back)}",
        ).forEach { (k, v) ->
            Row {
                Text(k, style = Camu.type.body, color = p.inkSoft, modifier = Modifier.width(56.dp))
                Text(v, style = Camu.type.bodyStrong, color = p.ink)
            }
        }
    }
    Gap(28)
    Box(Modifier.sheetStagger(2).fillMaxWidth()) {
        if (leave == null) {
            if (d.state == GatePass.State.Over) {
                Text("This day is over, so it can't be applied any more.", style = Camu.type.caption, color = p.inkSoft)
            } else {
                CamuButton(
                    when { closed -> "Leave opens on Thursday"; sending -> "Applying…"; else -> "Apply outing for this day" },
                    { if (!sending) onApply() }, Modifier.fillMaxWidth(), enabled = !closed,
                )
            }
        } else {
            val statuses = listOfNotNull(leave.status, leave.parentStatus)
            val approved = "Approved" in statuses || leave.status == "Completed"
            val rejected = !approved && "Rejected" in statuses
            ApprovalTimeline(
                appliedAt = leave.appliedAt,
                approved = approved,
                approvedAt = leave.approvedAt,
                pendingLabel = if (rejected) "Rejected" else "Approval pending",
                pendingColor = if (rejected) p.bad else p.inkSoft,
            )
        }
    }
    if (leave != null && leave.canCancelGatePass()) {
        var confirm by remember(leave.id) { mutableStateOf(false) }
        Gap(28)
        Column(Modifier.sheetStagger(3).fillMaxWidth()) {
            AnimatedVisibility(!confirm, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                CamuButton("Cancel this gate pass", { confirm = true }, Modifier.fillMaxWidth(), kind = ButtonKind.Glass)
            }
            AnimatedVisibility(confirm, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                Column {
                    Text("Camu will mark it cancelled. You can apply for this day again afterwards.", style = Camu.type.caption, color = p.inkSoft)
                    Row(Modifier.padding(top = 10.dp)) {
                        CamuButton("Keep it", { confirm = false }, Modifier.weight(1f), kind = ButtonKind.Glass)
                        RowGap(10)
                        CamuButton("Cancel pass", { confirm = false; onCancel(leave) }, Modifier.weight(1f), kind = ButtonKind.Danger)
                    }
                }
            }
        }
    }
}

/** Same rule as Camu's own Cancel button: still live, and the gate hasn't logged it yet. */
internal fun LeaveRecord.canCancelGatePass() =
    isGatePass && !checkedOut && status !in setOf("Cancelled", "Expired", "Rejected", "Completed")

@Composable
private fun ApprovalTimeline(appliedAt: Long?, approved: Boolean, approvedAt: Long?, pendingLabel: String, pendingColor: Color) {
    val p = Camu.colors
    val first = remember { Animatable(0f) }
    val line = remember { Animatable(0f) }
    val second = remember { Animatable(0f) }
    LaunchedEffect(approved) {
        first.animateTo(1f, tween(450))
        if (approved) {
            line.animateTo(1f, tween(500, easing = LinearEasing))
            second.animateTo(1f, tween(450))
        }
    }
    val green = p.good
    val grey = p.inkFaint
    val white = p.canvas
    Column(Modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(32.dp)) {
            val r = size.height / 2
            val cy = r
            val leftX = r
            val rightX = size.width - r
            if (approved) {
                val start = leftX + r
                val end = rightX - r
                drawLine(green, Offset(start, cy), Offset(start + (end - start) * line.value, cy), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                drawCheck(Offset(rightX, cy), r, second.value, green, white)
            } else {
                drawCircle(grey, r - 1.5.dp.toPx(), Offset(rightX, cy), style = Stroke(2.dp.toPx()))
            }
            drawCheck(Offset(leftX, cy), r, first.value, green, white)
        }
        Gap(10)
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text("Applied on", style = Camu.type.bodyStrong, color = p.ink)
                Text(appliedAt?.let(::fmtStamp) ?: "Date not available", style = Camu.type.caption, color = p.inkSoft)
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                if (approved) {
                    Text("Approved on", style = Camu.type.bodyStrong, color = p.ink)
                    Text(approvedAt?.let(::fmtStamp) ?: "Date not available", style = Camu.type.caption, color = p.inkSoft)
                } else {
                    Text(pendingLabel, style = Camu.type.caption, color = pendingColor)
                }
            }
        }
    }
}

/** A filled circle that grows in over the first half of [t], then a checkmark drawn stroke by stroke. */
private fun DrawScope.drawCheck(c: Offset, r: Float, t: Float, fill: Color, mark: Color) {
    if (t <= 0f) return
    drawCircle(fill, r * (t * 2f).coerceAtMost(1f), c)
    val k = ((t - 0.5f) * 2f).coerceIn(0f, 1f)
    if (k <= 0f) return
    val a = Offset(c.x - r * 0.42f, c.y + r * 0.02f)
    val b = Offset(c.x - r * 0.1f, c.y + r * 0.34f)
    val e = Offset(c.x + r * 0.45f, c.y - r * 0.3f)
    val l1 = (b - a).getDistance(); val l2 = (e - b).getDistance()
    val drawn = (l1 + l2) * k
    val stroke = r * 0.2f
    if (drawn <= l1) {
        drawLine(mark, a, a + (b - a) * (drawn / l1), stroke, StrokeCap.Round)
    } else {
        drawLine(mark, a, b, stroke, StrokeCap.Round)
        drawLine(mark, b, b + (e - b) * ((drawn - l1) / l2), stroke, StrokeCap.Round)
    }
}

/** The current time, ticking every second in the last 12 hours before [until] and every 30 s before that; stops once it passes. */
@Composable
private fun rememberClockUntil(until: LocalDateTime?): LocalDateTime {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(until) {
        while (true) {
            now = LocalDateTime.now()
            if (until == null || !now.isBefore(until)) break
            val left = Duration.between(now, until)
            delay(if (left <= Duration.ofHours(12).plusSeconds(30)) 1000L - System.currentTimeMillis() % 1000 else 30_000L)
        }
    }
    return now
}

/** HH:MM:SS where each digit rolls up as it changes. */
@Composable
private fun Countdown(left: Duration, color: Color) {
    val secs = (left.seconds + if (left.nano > 0) 1 else 0).coerceAtLeast(0)
    val text = "%02d:%02d:%02d".format(secs / 3600, secs % 3600 / 60, secs % 60)
    val style = Camu.type.bodyStrong.copy(fontFeatureSettings = "tnum")
    Row {
        text.forEachIndexed { i, ch ->
            key(i) {
                AnimatedContent(
                    targetState = ch,
                    transitionSpec = {
                        (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut()) using SizeTransform(clip = true)
                    },
                    label = "countdownDigit",
                ) { c -> Text(c.toString(), style = style, color = color) }
            }
        }
    }
}
