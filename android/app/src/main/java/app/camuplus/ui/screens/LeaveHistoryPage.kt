package app.camuplus.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import app.camuplus.ui.components.HeaderHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.camuplus.data.LeaveRecord
import app.camuplus.ui.AppViewModel
import app.camuplus.ui.components.AmbientField
import app.camuplus.ui.components.GlassCard
import app.camuplus.ui.components.RowGap
import app.camuplus.ui.components.SectionTitle
import app.camuplus.ui.components.StaggerHost
import app.camuplus.ui.components.enter
import app.camuplus.ui.components.pressScale
import app.camuplus.ui.components.rememberHaptics
import app.camuplus.ui.theme.Camu
import java.time.format.TextStyle
import java.util.Locale

private class HistoryGroup(val key: String, val title: String, val leaves: List<Pair<String, LeaveRecord>>)

/** Full-screen list of every leave and gate pass, newest first, grouped by month. System back is handled by the caller. */
@Composable
fun LeaveHistoryPage(vm: AppViewModel, onBack: () -> Unit) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val p = Camu.colors
    val leaves = snap.leaves
    val groups = remember(leaves) { groupByMonth(leaves) }
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(Modifier.fillMaxSize()) {
        // Opaque, so the Leave tab underneath doesn't show through.
        AmbientField()
        StaggerHost("leave-history") {
            Column(Modifier.fillMaxSize().statusBarsPadding().padding(top = HeaderHeight + 8.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BackButton(onBack)
                    RowGap(14)
                    Column {
                        Text("History", style = Camu.type.title, color = p.ink)
                        Text(
                            if (leaves.size == 1) "1 request" else "${leaves.size} requests",
                            style = Camu.type.caption, color = p.inkSoft,
                        )
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    // The floating nav bar stays visible over this page.
                    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = bottom + 110.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (leaves.isEmpty()) {
                        item("empty") {
                            GlassCard(Modifier.fillMaxWidth().padding(top = 14.dp).enter(0), padding = 20.dp) {
                                Text(
                                    "No outings yet. Your applied passes and leaves will show up here.",
                                    style = Camu.type.body, color = p.inkSoft,
                                )
                            }
                        }
                    }
                    var index = 0
                    groups.forEach { g ->
                        val headerIndex = index++
                        item("month-${g.key}") {
                            SectionTitle(g.title, Modifier.animateItem().enter(headerIndex))
                        }
                        val start = index
                        itemsIndexed(g.leaves, key = { _, it -> it.first }) { i, (_, l) ->
                            LeaveCard(
                                l,
                                Modifier.animateItem().enter(start + i),
                                onCancel = when {
                                    l.isGatePass && l.canCancelGatePass() -> ({ vm.cancelGatePass(l) })
                                    !l.isGatePass && l.status == "Submitted" -> ({ vm.cancelLeave(l) })
                                    else -> null
                                },
                            )
                        }
                        index += g.leaves.size
                    }
                }
            }
        }
    }
}

@Composable
private fun BackButton(onBack: () -> Unit) {
    val p = Camu.colors
    val haptics = rememberHaptics()
    val src = remember { MutableInteractionSource() }
    Box(
        Modifier
            .size(40.dp)
            .pressScale(src, 0.88f)
            .clip(CircleShape)
            .background(p.inkFaint)
            .clickable(src, indication = null, role = Role.Button) { haptics.tick(); onBack() }
            .semantics { contentDescription = "Back" },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, tint = p.ink, modifier = Modifier.size(26.dp))
    }
}

/** Keeps the incoming (newest-first) order; records with an unreadable date go under "Earlier". Keys are made unique for LazyColumn. */
private fun groupByMonth(leaves: List<LeaveRecord>): List<HistoryGroup> {
    val seen = HashMap<String, Int>()
    val byMonth = LinkedHashMap<String, Pair<String, MutableList<Pair<String, LeaveRecord>>>>()
    for (l in leaves) {
        val d = date(l.from)
        val key = if (d == null) "earlier" else "${d.year}-${d.monthValue}"
        val title = if (d == null) "Earlier" else "${d.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${d.year}"
        val base = "leave-${l.id}-${l.isGatePass}-${l.from}"
        val n = seen.merge(base, 1, Int::plus)!!
        val itemKey = if (n == 1) base else "$base#$n"
        byMonth.getOrPut(key) { title to mutableListOf() }.second += itemKey to l
    }
    return byMonth.map { (k, v) -> HistoryGroup(k, v.first, v.second) }
}
