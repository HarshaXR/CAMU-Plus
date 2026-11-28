package app.camuplus.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.camuplus.data.AttendanceClass
import app.camuplus.data.Margin
import app.camuplus.data.SubjectAttendance
import app.camuplus.ui.AppViewModel
import app.camuplus.ui.TabScreen
import app.camuplus.ui.components.Capsule
import app.camuplus.ui.components.GlassCard
import app.camuplus.ui.components.InnerShape
import app.camuplus.ui.components.Meter
import app.camuplus.ui.components.RowGap
import app.camuplus.ui.components.ScreenHeader
import app.camuplus.ui.components.SectionTitle
import app.camuplus.ui.components.StatusChip
import app.camuplus.ui.components.ToggleRow
import app.camuplus.ui.components.calm
import app.camuplus.ui.components.enter
import app.camuplus.ui.components.pressScale
import app.camuplus.ui.components.sentence
import app.camuplus.ui.components.short
import app.camuplus.ui.components.statusColor
import app.camuplus.ui.theme.Camu
import kotlin.math.roundToInt

@Composable
fun AttendanceScreen(vm: AppViewModel) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val logs by vm.logs.collectAsStateWithLifecycle()
    val logLoading by vm.logLoading.collectAsStateWithLifecycle()
    val p = Camu.colors
    var lowestFirst by rememberSaveable { mutableStateOf(true) }
    val a = snap.attendance

    TabScreen(vm) {
        item("head") { ScreenHeader("Attendance", modifier = Modifier.padding(horizontal = 4.dp).enter(0)) }

        if (a == null) {
            item("empty") { GlassCard(Modifier.fillMaxWidth().enter(1)) { Text("Pull down to sync your attendance from Camu.", style = Camu.type.body, color = p.inkSoft) } }
            return@TabScreen
        }

        item("overall") {
            GlassCard(Modifier.fillMaxWidth().enter(1)) {
                Column {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("${a.percent.roundToInt()}%", style = Camu.type.title.copy(fontSize = Camu.type.title.fontSize * 1.4f), color = p.ink)
                        Text("overall", style = Camu.type.body, color = p.inkSoft, modifier = Modifier.padding(start = 10.dp, bottom = 6.dp).weight(1f))
                        Text("${a.present}/${a.total}", style = Camu.type.label, color = p.inkSoft, modifier = Modifier.padding(bottom = 8.dp))
                    }
                    Meter(a.percent, Modifier.padding(top = 8.dp))
                    Text(a.margin.sentence(), style = Camu.type.bodyStrong, color = p.ink, modifier = Modifier.padding(top = 10.dp))
                }
            }
        }

        item("subjects-title") {
            SectionTitle("By subject", Modifier.enter(2), detail = "${a.subjects.count { it.percent < 75 }} below 75%")
        }
        item("sort") {
            GlassCard(Modifier.fillMaxWidth().enter(3), padding = 14.dp) {
                ToggleRow("Lowest first", null, lowestFirst, { lowestFirst = it })
            }
        }
        val list = if (lowestFirst) a.subjects.sortedBy { it.percent } else a.subjects.sortedBy { it.name }
        list.forEachIndexed { i, s ->
            item("s-${s.id}-${s.code}") {
                SubjectCard(
                    s,
                    log = logs[s.id],
                    loading = s.id in logLoading,
                    onExpand = { vm.loadSubjectLog(s.id) },
                    modifier = Modifier.enter(4 + i).animateItem(),
                )
            }
        }
    }
}

@Composable
private fun SubjectCard(
    s: SubjectAttendance,
    log: List<AttendanceClass>?,
    loading: Boolean,
    onExpand: () -> Unit,
    modifier: Modifier,
) {
    val p = Camu.colors
    val m = s.margin
    var expanded by rememberSaveable(s.id) { mutableStateOf(false) }
    val src = remember { MutableInteractionSource() }
    val chevron by animateFloatAsState(if (expanded) 180f else 0f, calm(), label = "chevron")

    GlassCard(modifier.fillMaxWidth().animateContentSize(calm()), padding = 18.dp) {
        Column {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(InnerShape)
                    .pressScale(src, 0.99f)
                    .clickable(src, indication = null) {
                        expanded = !expanded
                        if (expanded) onExpand()
                    },
            ) {
                Text(
                    s.name, style = Camu.type.bodyStrong, color = p.ink,
                    modifier = Modifier.fillMaxWidth(), softWrap = true,
                )
                Text(
                    "${s.code}, ${s.present} of ${s.total} attended",
                    style = Camu.type.caption, color = p.inkSoft,
                    modifier = Modifier.fillMaxWidth(), softWrap = true,
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${s.percent.roundToInt()}%", style = Camu.type.number, color = statusColor(s.percent))
                    Icon(
                        Icons.Filled.KeyboardArrowDown, contentDescription = if (expanded) "Collapse" else "Expand",
                        tint = p.inkSoft, modifier = Modifier.padding(start = 6.dp, top = 4.dp).size(22.dp).rotate(chevron),
                    )
                }
            }
            Meter(s.percent, Modifier.padding(top = 10.dp), height = 7.dp)
            Text(
                m.short(), style = Camu.type.label,
                color = when (m) { is Margin.Need -> p.bad; is Margin.CanMiss -> if (m.classes == 0) p.warn else p.good },
                modifier = Modifier.padding(top = 8.dp),
            )

            AnimatedVisibility(expanded, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                Column(Modifier.padding(top = 14.dp)) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(p.inkFaint))
                    Row(Modifier.padding(top = 12.dp)) {
                        StatusChip("${s.present} present", p.good)
                        RowGap(8)
                        StatusChip("${s.absent} absent", p.bad)
                        if (s.leave > 0) { RowGap(8); StatusChip("${s.leave} leave", p.inkSoft) }
                        if (s.onDuty > 0) { RowGap(8); StatusChip("${s.onDuty} OD", p.inkSoft) }
                    }
                    when {
                        loading && log == null -> Row(
                            Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(Modifier.size(16.dp), color = p.inkSoft, strokeWidth = 2.dp)
                            Text("Loading classes…", style = Camu.type.caption, color = p.inkSoft, modifier = Modifier.padding(start = 10.dp))
                        }
                        log != null && log.isEmpty() -> Text(
                            "No individual classes recorded yet.", style = Camu.type.caption, color = p.inkSoft,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                        log != null -> Column(Modifier.padding(top = 6.dp)) {
                            log.forEach { c -> ClassLogRow(c) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassLogRow(c: AttendanceClass) {
    val p = Camu.colors
    val d = date(c.date)
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(d?.let(::fmtDayShort) ?: c.date, style = Camu.type.bodyStrong, color = p.ink)
            if (c.start.isNotBlank()) Text(
                "${fmtTime(c.start)}${if (c.end.isNotBlank()) " to ${fmtTime(c.end)}" else ""}",
                style = Camu.type.caption, color = p.inkSoft,
            )
        }
        StatusChip(if (c.present) "Present" else "Absent", if (c.present) p.good else p.bad)
    }
}
