package app.camuplus.ui.screens

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.camuplus.data.AttendanceClass
import app.camuplus.data.Margin
import app.camuplus.data.SubjectAttendance
import app.camuplus.ui.AppViewModel
import app.camuplus.ui.TabScreen
import app.camuplus.ui.components.BlurCounter
import app.camuplus.ui.components.GlassCard
import app.camuplus.ui.components.LocalStagger
import app.camuplus.ui.components.Meter
import app.camuplus.ui.components.RowGap
import app.camuplus.ui.components.ScreenHeader
import app.camuplus.ui.components.SectionTitle
import app.camuplus.ui.components.StatusChip
import app.camuplus.ui.components.SubjectIcon
import app.camuplus.ui.components.ToggleRow
import app.camuplus.ui.components.calm
import app.camuplus.ui.components.enter
import app.camuplus.ui.components.pressScale
import app.camuplus.ui.components.rememberHaptics
import app.camuplus.ui.components.sentence
import app.camuplus.ui.components.short
import app.camuplus.ui.theme.Camu
import app.camuplus.ui.theme.Palette
import kotlinx.coroutines.delay
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Remembers which subject bars have been on screen this visit, and how long each should wait so cards
 * that appear together fill one after another. Lives at screen level because list items are disposed
 * when scrolled away, and a bar shouldn't replay just because it came back into view.
 */
private class BarReveal {
    val delays = mutableStateMapOf<String, Long>()
    private var lastAt = 0L
    private var batch = 0

    fun reveal(key: String) {
        if (key in delays) return
        val now = SystemClock.uptimeMillis()
        if (now - lastAt > 250) batch = 0
        delays[key] = batch.coerceAtMost(6) * 70L
        batch++
        lastAt = now
    }
}

@Composable
fun AttendanceScreen(vm: AppViewModel) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val logs by vm.logs.collectAsStateWithLifecycle()
    val logLoading by vm.logLoading.collectAsStateWithLifecycle()
    val p = Camu.colors
    var lowestFirst by rememberSaveable { mutableStateOf(true) }
    var widgetFlyoutOpen by remember { mutableStateOf(false) }
    val a = snap.attendance
    val openHelp = LocalOpenAttendanceHelp.current
    // Keyed to the visit, so bars fill again each time the page is entered.
    val reveal = remember(LocalStagger.current) { BarReveal() }

    Box(Modifier.fillMaxSize()) {
    TabScreen(vm) {
        item("head") {
            ScreenHeader(
                "Attendance", modifier = Modifier.padding(horizontal = 4.dp).enter(0),
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        WidgetAddButton(CamuWidget.Attendance) { widgetFlyoutOpen = true }
                        RowGap(8)
                        HelpButton(openHelp)
                    }
                },
            )
        }

        if (a == null) {
            item("empty") {
                GlassCard(Modifier.fillMaxWidth().enter(1)) { Text("Pull down to sync your attendance from Camu.", style = Camu.type.body, color = p.inkSoft) }
            }
            return@TabScreen
        }

        item("overall") {
            // The display face's glyphs run past a line box shorter than the font size; give them room
            // so the tops and side bearings of the digits aren't cut.
            val base = Camu.type.title
            val big = base.copy(
                fontSize = base.fontSize * 1.4f,
                lineHeight = base.fontSize * 1.4f * 1.18f,
                letterSpacing = 0.sp,
                lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
            )
            GlassCard(Modifier.fillMaxWidth().enter(1)) {
                Column {
                    Row(verticalAlignment = Alignment.Bottom) {
                        BlurCounter(a.percent.roundToInt(), style = big, color = p.ink, suffix = "%")
                        Text("overall", style = Camu.type.body, color = p.inkSoft, modifier = Modifier.padding(start = 10.dp, bottom = 10.dp).weight(1f))
                        Text("${a.present}/${a.total}", style = Camu.type.label, color = p.inkSoft, modifier = Modifier.padding(bottom = 12.dp))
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
            GlassCard(Modifier.fillMaxWidth().enter(3), padding = 0.dp) {
                Box(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    ToggleRow("Lowest first", null, lowestFirst, { lowestFirst = it })
                }
            }
        }
        val list = if (lowestFirst) a.subjects.sortedBy { it.percent } else a.subjects.sortedBy { it.name }
        list.forEachIndexed { i, s ->
            val key = "s-${s.id}-${s.code}"
            item(key) {
                SubjectCard(
                    s,
                    log = logs[s.id],
                    loading = s.id in logLoading,
                    onExpand = { vm.loadSubjectLog(s.id) },
                    revealDelay = reveal.delays[key],
                    onVisible = { reveal.reveal(key) },
                    modifier = Modifier.enter(4 + i).animateItem(),
                )
            }
        }
    }
    AddWidgetSheet(CamuWidget.Attendance, widgetFlyoutOpen) { widgetFlyoutOpen = false }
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
            .semantics { contentDescription = "Why 75% matters" },
        contentAlignment = Alignment.Center,
    ) {
        Text("?", style = Camu.type.bodyStrong, color = p.ink)
    }
}

private val BarAmber = Color(0xFFE6A532)

/** One hue per band: red below 75%, amber to 85%, green from 85%. */
private fun barHue(x: Float, p: Palette): Color = when {
    x < 75f -> p.bad
    x < 85f -> BarAmber
    else -> p.good
}

@Composable
private fun AttendanceBar(percent: Double, fill: Float, started: Boolean, countFromZero: Boolean) {
    val p = Camu.colors
    val pct = percent.toFloat().coerceIn(0f, 100f)
    // Shades of the band's single hue only: lighter on the left, full on the right.
    val end = barHue(pct, p)
    val start = lerp(end, Color.White, 0.3f)
    val onFill = if (end.luminance() > 0.5f) Color(0xFF16181C) else Color.White
    val labelOnFill = fill > 0.88f
    Box(Modifier.padding(top = 12.dp).fillMaxWidth().height(34.dp)) {
        Canvas(Modifier.fillMaxWidth().height(34.dp)) {
            val r = 12.dp.toPx()
            drawRoundRect(p.inkFaint, cornerRadius = CornerRadius(r))
            val w = size.width * fill
            if (w > 0.5f) {
                val rr = min(r, w / 2f)
                drawRoundRect(
                    Brush.horizontalGradient(listOf(start, end), startX = 0f, endX = w),
                    size = Size(w, size.height),
                    cornerRadius = CornerRadius(rr),
                )
            }
            val tx = size.width * 0.75f
            val inset = 8.dp.toPx()
            drawLine(
                if (fill >= 0.75f) Color.White.copy(alpha = 0.6f) else p.ink.copy(alpha = 0.35f),
                Offset(tx, inset), Offset(tx, size.height - inset),
                strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round,
            )
        }
        BlurCounter(
            if (started) pct.roundToInt() else 0,
            style = Camu.type.bodyStrong,
            color = if (labelOnFill) onFill else p.ink,
            suffix = "%",
            countFromZero = countFromZero,
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 12.dp),
        )
    }
}

@Composable
private fun SubjectCard(
    s: SubjectAttendance,
    log: List<AttendanceClass>?,
    loading: Boolean,
    onExpand: () -> Unit,
    revealDelay: Long?,
    onVisible: () -> Unit,
    modifier: Modifier,
) {
    val p = Camu.colors
    val m = s.margin
    var expanded by rememberSaveable(s.id) { mutableStateOf(false) }
    val haptics = rememberHaptics()
    val src = remember { MutableInteractionSource() }
    val chevron by animateFloatAsState(if (expanded) 180f else 0f, calm(), label = "chevron")

    // Bars start empty and fill the first time the card is on screen; a card recomposed after being
    // scrolled away starts full.
    val fraction = (s.percent / 100.0).toFloat().coerceIn(0f, 1f)
    val seenBefore = remember { revealDelay != null }
    val fill = remember { Animatable(if (seenBefore) fraction else 0f) }
    var started by remember { mutableStateOf(seenBefore) }
    LaunchedEffect(revealDelay != null, fraction) {
        val wait = revealDelay ?: return@LaunchedEffect
        if (!started) { delay(wait); started = true }
        fill.animateTo(fraction, tween(700, easing = FastOutSlowInEasing))
    }

    GlassCard(
        modifier
            .fillMaxWidth()
            .animateContentSize(calm())
            .onGloballyPositioned { c ->
                if (revealDelay == null) {
                    val b = c.boundsInWindow()
                    if (b.height > c.size.height * 0.3f) onVisible()
                }
            },
        padding = 18.dp,
    ) {
        Column {
            // No clip here: the inner shape's corners used to shave the first letters of the name.
            Row(
                Modifier
                    .fillMaxWidth()
                    .pressScale(src, 0.99f)
                    .clickable(src, indication = null) {
                        haptics.toggle(!expanded)
                        expanded = !expanded
                        if (expanded) onExpand()
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SubjectIcon(s.name, s.code)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(
                        s.name, style = Camu.type.bodyStrong, color = p.ink,
                        modifier = Modifier.fillMaxWidth(), softWrap = true,
                    )
                    Text(
                        "${s.code}, ${s.present} of ${s.total} attended",
                        style = Camu.type.caption, color = p.inkSoft,
                        modifier = Modifier.fillMaxWidth(), softWrap = true,
                    )
                }
                Icon(
                    Icons.Filled.KeyboardArrowDown, contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = p.inkSoft, modifier = Modifier.padding(start = 6.dp).size(22.dp).rotate(chevron),
                )
            }
            AttendanceBar(s.percent, fill.value, started, countFromZero = !seenBefore)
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
                            log.forEachIndexed { i, c -> ClassLogRow(c, Modifier.rowEnter(i, expanded)) }
                        }
                    }
                }
            }
        }
    }
}

/** Fades in and rises 8 dp, [index] × 30 ms after the subject expands. */
@Composable
private fun Modifier.rowEnter(index: Int, expanded: Boolean): Modifier {
    val v = remember(expanded) { Animatable(0f) }
    LaunchedEffect(expanded) {
        if (!expanded) return@LaunchedEffect
        delay(index.coerceAtMost(10) * 30L)
        v.animateTo(1f, calm())
    }
    val rise = with(LocalDensity.current) { 8.dp.toPx() }
    return graphicsLayer {
        alpha = v.value
        translationY = (1f - v.value) * rise
    }
}

@Composable
private fun ClassLogRow(c: AttendanceClass, modifier: Modifier = Modifier) {
    val p = Camu.colors
    val d = date(c.date)
    Row(modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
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
