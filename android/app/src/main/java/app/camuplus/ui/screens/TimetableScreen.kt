package app.camuplus.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.util.lerp
import kotlin.math.abs
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.camuplus.ui.components.ButtonKind
import app.camuplus.ui.components.CamuButton
import app.camuplus.ui.components.Gap
import app.camuplus.ui.components.RootSheet
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalDensity
import app.camuplus.ui.components.LocalStagger
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.camuplus.ui.AppViewModel
import app.camuplus.ui.TabScreen
import app.camuplus.ui.components.GlassCard
import app.camuplus.ui.components.InnerShape
import app.camuplus.ui.components.ScreenHeader
import app.camuplus.ui.components.calm
import app.camuplus.ui.components.enter
import app.camuplus.ui.components.glass
import app.camuplus.ui.components.pressScale
import app.camuplus.ui.components.rememberHaptics
import app.camuplus.ui.components.rimBrush
import app.camuplus.ui.theme.Camu
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

@Composable
fun TimetableScreen(vm: AppViewModel) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val p = Camu.colors
    val now = rememberNow()
    val today = now.toLocalDate()
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val days = remember(monday) { (0L until 14L).map { monday.plusDays(it) } }
    // Plain remember: the tab is recomposed fresh on every visit, so the selection resets to today.
    var selected by remember { mutableStateOf(today.toString()) }
    val sel = LocalDate.parse(selected)
    val byDay = remember(snap.classes) { snap.classes.groupBy { it.date } }
    var helpOpen by remember { mutableStateOf(false) }
    var widgetFlyoutOpen by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        TabScreen(vm) {
            item("head") {
                ScreenHeader(
                    "Timetable",
                    modifier = Modifier.padding(horizontal = 4.dp).enter(0),
                    trailing = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            WidgetAddButton(CamuWidget.Timetable) { widgetFlyoutOpen = true }
                            HelpButton { helpOpen = true }
                        }
                    },
                )
            }
            item("days") {
                DayStrip(days, sel, today, byDay.keys, Modifier.enter(1)) { selected = it.toString() }
            }
            item("list") {
                var lastDay by remember { mutableStateOf(sel) }
                val forward = sel >= lastDay
                LaunchedEffect(sel) { lastDay = sel }
                AnimatedContent(
                    targetState = sel,
                    transitionSpec = {
                        val dir = if (forward) 1 else -1
                        (slideInHorizontally(calm()) { it / 6 * dir } + fadeIn(tween(220)))
                            .togetherWith(slideOutHorizontally(calm()) { -it / 6 * dir } + fadeOut(tween(120)))
                    },
                    modifier = Modifier.enter(2),
                    label = "day",
                ) { day ->
                    val classes = byDay[day.toString()].orEmpty()
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            if (day == today) "Today" else fmtDayLong(day),
                            style = Camu.type.heading, color = p.ink, modifier = Modifier.padding(start = 4.dp, top = 6.dp),
                        )
                        if (classes.isEmpty()) {
                            GlassCard(Modifier.fillMaxWidth()) {
                                Text(
                                    if (snap.syncedAt == 0L) "Pull down to sync your timetable."
                                    else if (day.dayOfWeek == DayOfWeek.SUNDAY || day.dayOfWeek == DayOfWeek.SATURDAY) "No classes. Enjoy the weekend."
                                    else "You're all caught up.",
                                    style = Camu.type.body, color = p.inkSoft,
                                )
                            }
                        } else classes.forEach { ClassCard(it, now) }
                    }
                }
            }
        }
        AddWidgetSheet(CamuWidget.Timetable, widgetFlyoutOpen) { widgetFlyoutOpen = false }
        RootSheet(visible = helpOpen, onClose = { helpOpen = false }, heightFraction = null) {
            Text("Can't see your Timetable?", style = Camu.type.title, color = p.ink, modifier = Modifier.sheetStagger(0))
            Gap(10)
            Text(
                "Camu+ shows exactly what's published on myCamu. If a day or week is empty, your timetable most likely " +
                    "hasn't been updated on the myCamu site yet. Once the college publishes it, it appears here automatically " +
                    "on the next sync (pull down to refresh).",
                style = Camu.type.body, color = p.inkSoft, modifier = Modifier.sheetStagger(1),
            )
            Gap(20)
            CamuButton("Got it", { helpOpen = false }, Modifier.fillMaxWidth().sheetStagger(2), kind = ButtonKind.Glass)
        }
    }
}

@Composable
private fun HelpButton(onClick: () -> Unit) {
    val p = Camu.colors
    val haptics = rememberHaptics()
    val src = remember { MutableInteractionSource() }
    Box(
        Modifier
            .size(30.dp)
            .pressScale(src)
            .clip(CircleShape)
            .background(p.inkFaint)
            .clickable(src, indication = null, role = Role.Button) { haptics.tick(); onClick() }
            .semantics { contentDescription = "Can't see your timetable?" },
        contentAlignment = Alignment.Center,
    ) {
        Text("?", style = Camu.type.bodyStrong, color = p.ink)
    }
}

@Composable
private fun DayStrip(
    days: List<LocalDate>,
    selected: LocalDate,
    today: LocalDate,
    withClasses: Set<String>,
    modifier: Modifier,
    onPick: (LocalDate) -> Unit,
) {
    val p = Camu.colors
    val haptics = rememberHaptics()
    val todayIndex = days.indexOf(today).coerceAtLeast(0)
    val startIndex = (todayIndex - 2).coerceAtLeast(0)
    // Not saveable on purpose: each visit starts from today rather than the last scroll position.
    val list = remember { LazyListState(firstVisibleItemIndex = startIndex) }
    LaunchedEffect(Unit) {
        snapshotFlow { list.layoutInfo.viewportSize.width }.first { it > 0 }
        list.scrollToItem(todayIndex)
        val info = list.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == todayIndex } ?: return@LaunchedEffect
        val vpCenter = (info.viewportStartOffset + info.viewportEndOffset) / 2f
        list.scrollBy(item.offset + item.size / 2f - vpCenter)
    }
    val stagger = LocalStagger.current
    val rise = with(LocalDensity.current) { 10.dp.toPx() }
    LazyRow(
        state = list,
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 18.dp),
    ) {
        itemsIndexed(days, key = { _, d -> d.toString() }) { i, d ->
            val active = d == selected
            // Staggered entrance per visit; capsules scrolled into view after the entrance just appear.
            val appear = remember { Animatable(if (stagger == null || stagger.settled) 1f else 0f) }
            LaunchedEffect(Unit) {
                if (appear.value < 1f) {
                    delay(120L + (i - startIndex).coerceIn(0, 8) * 35L)
                    appear.animateTo(1f, calm())
                }
            }
            val src = remember { MutableInteractionSource() }
            val fg by animateColorAsState(if (active) p.canvas else p.ink, calm(), label = "dayFg")
            val bg by animateColorAsState(if (active) p.ink else Color.Transparent, calm(), label = "dayBg")
            // How far this capsule's centre is from the row centre (0 = centre, 1 = edge).
            val edge = remember(i) {
                derivedStateOf {
                    val info = list.layoutInfo
                    val item = info.visibleItemsInfo.firstOrNull { it.index == i } ?: return@derivedStateOf 1f
                    val vpCenter = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                    val itemCenter = item.offset + item.size / 2f
                    val half = ((info.viewportEndOffset - info.viewportStartOffset) / 2f).coerceAtLeast(1f)
                    (abs(itemCenter - vpCenter) / half).coerceIn(0f, 1f)
                }
            }
            Box(
                Modifier
                    .width(54.dp)
                    .height(74.dp)
                    .graphicsLayer {
                        val t = edge.value
                        val a = appear.value
                        val s = lerp(1f, 0.72f, t) * lerp(0.92f, 1f, a)
                        scaleX = s; scaleY = s
                        alpha = lerp(1f, 0.45f, t) * a
                        translationY = (1f - a) * rise
                    }
                    .pressScale(src, 0.92f)
                    .glass(InnerShape)
                    .background(bg, InnerShape)
                    .then(if (d == today && !active) Modifier.border(1.5.dp, p.ink.copy(alpha = 0.5f), InnerShape) else Modifier.border(1.dp, rimBrush(p), InnerShape))
                    .clickable(src, indication = null) { if (!active) { haptics.tick(); onPick(d) } },
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH), style = Camu.type.caption, color = fg.copy(alpha = 0.75f))
                    Text("${d.dayOfMonth}", style = Camu.type.number.copy(fontSize = Camu.type.number.fontSize * 0.85f), color = fg)
                    Box(
                        Modifier.padding(top = 3.dp).width(5.dp).height(5.dp).clip(InnerShape)
                            .background(if (d.toString() in withClasses) fg.copy(alpha = 0.6f) else Color.Transparent)
                    )
                }
            }
        }
    }
}
