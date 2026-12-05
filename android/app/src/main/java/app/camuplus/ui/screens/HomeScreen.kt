package app.camuplus.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import app.camuplus.ui.components.CardShape
import app.camuplus.ui.components.rememberHaptics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.random.Random
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.camuplus.data.Attendance
import app.camuplus.data.ClassPeriod
import app.camuplus.data.DaySchedule
import app.camuplus.data.GatePass
import app.camuplus.data.LeaveRecord
import app.camuplus.ui.AppViewModel
import app.camuplus.ui.SyncState
import app.camuplus.ui.Tab
import app.camuplus.ui.TabScreen
import app.camuplus.ui.components.BlurCounter
import app.camuplus.ui.components.ButtonKind
import app.camuplus.ui.components.CamuButton
import app.camuplus.ui.components.Capsule
import app.camuplus.ui.components.GlassCard
import app.camuplus.ui.components.Meter
import app.camuplus.ui.components.SectionTitle
import app.camuplus.ui.components.StatusChip
import app.camuplus.ui.components.enter
import app.camuplus.ui.components.pressScale
import app.camuplus.ui.components.sentence
import app.camuplus.ui.components.statusColor
import app.camuplus.ui.theme.Camu
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

private data class HomeTip(val title: String, val description: String)

private val homeTips = listOf(
    HomeTip("Automatic Approval", "Link a parent account to enable automatic approval for eligible requests."),
    HomeTip("Automatic Application", "Enable automatic weekend gate-pass applications in Leave to have them submitted for you."),
    HomeTip("Home screen widget", "Add the Camu+ attendance widget to see your attendance at a glance."),
)

@Composable
fun HomeScreen(vm: AppViewModel, go: (Tab) -> Unit) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val sync by vm.sync.collectAsStateWithLifecycle()
    val update by vm.update.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val now = rememberNow()
    val p = Camu.colors
    val uri = LocalUriHandler.current
    val haptics = rememberHaptics()
    // Plain remember: leaving the tab drops edit mode.
    var editing by remember { mutableStateOf(false) }
    var ovalOpen by remember { mutableStateOf(false) }
    val drag = remember { SectionDrag() }
    val order = remember {
        mutableStateListOf(*(prefs.homeOrder.filter { it != "update" || update != null }.toTypedArray()))
    }
    var editStartOrder by remember { mutableStateOf(prefs.homeOrder) }
    LaunchedEffect(prefs.homeOrder, update != null) {
        val visibleOrder = prefs.homeOrder.filter { it != "update" || update != null }
        if (!editing && drag.key == null && order.toList() != visibleOrder) {
            order.clear()
            order.addAll(visibleOrder)
        }
    }

    TabScreen(vm) {
        item("head") {
            Column(Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp).enter(0)) {
                Text(fmtDayLong(now.toLocalDate()), style = Camu.type.label, color = p.inkSoft)
                Text(
                    "${greeting(now.toLocalTime())}, ${profile?.lastName?.ifBlank { null } ?: profile?.firstName ?: ""}",
                    style = Camu.type.title, color = p.ink,
                )
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    val (dot, label) = when (sync) {
                        SyncState.Syncing -> p.warn to "Syncing with Camu…"
                        SyncState.Failed -> p.bad to "Offline. Showing saved data."
                        SyncState.SignedOut -> p.bad to "Signed out of Camu"
                        SyncState.Idle -> p.good to ago(snap.syncedAt)
                    }
                    Box(Modifier.size(7.dp).clip(Capsule).background(dot))
                    Text(label, style = Camu.type.caption, color = p.inkSoft, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }

        items(order, key = { it }) { id ->
            val lifted = drag.key == id
            ReorderableSection(
                id = id,
                editing = editing,
                drag = drag,
                order = order,
                onSwap = { haptics.tick() },
                onDragStart = { haptics.tick() },
                onDrop = {},
                modifier = Modifier
                    .animateItem(placementSpec = if (lifted) null else spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold))
                    .zIndex(if (lifted) 1f else 0f),
            ) {
                when (id) {
                    "update" -> update?.let { u ->
                        GlassCard(Modifier.fillMaxWidth().enter(1)) {
                            Column {
                                Text("Camu+ ${u.version} is ready", style = Camu.type.heading, color = p.ink)
                                if (u.notes.isNotBlank()) Text(u.notes, style = Camu.type.caption, color = p.inkSoft, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                                CamuButton(
                                    if (u.downloadUrl == u.pageUrl) "View release" else "Download update",
                                    { uri.openUri(u.downloadUrl) },
                                    Modifier.padding(top = 14.dp),
                                    explanation = if (u.downloadUrl == u.pageUrl) "Opens the release page on GitHub." else "Opens the new APK on GitHub. Install it over this one; your sign-in stays.",
                                )
                            }
                        }
                    }
                    "attendance" -> AttendanceHero(snap.attendance, Modifier.enter(2)) { go(Tab.Attendance) }
                    "next" -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        UpNextTile(nextClasses(snap.classes, now), now, snap.syncedAt != 0L, Modifier.weight(1f).aspectRatio(1f).enter(3))
                        OvalTile(Modifier.weight(1f).aspectRatio(1f).enter(4)) { haptics.tick(); ovalOpen = true }
                    }
                    "library" -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SectionTitle("Library Pass", Modifier.enter(6))
                        LibraryPass(vm, Modifier.enter(7))
                    }
                    "tips" -> TipsCard()
                }
            }
        }

        item("edit-layout") {
            Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.Center) {
                EditLayoutButton(
                    editing = editing,
                    onEdit = { haptics.tick(); editStartOrder = order.toList(); editing = true },
                    onDone = {
                        haptics.tick()
                        val visibleOrder = order.toList()
                        vm.updatePrefs { current ->
                            current.copy(homeOrder = visibleOrder + current.homeOrder.filterNot { it in visibleOrder })
                        }
                        editing = false
                    },
                    onCancel = {
                        haptics.tick()
                        order.clear()
                        order.addAll(editStartOrder)
                        editing = false
                    },
                )
            }
        }
    }
    OvalSheet(vm, visible = ovalOpen, onClose = { ovalOpen = false })
}

/** Drag state shared by the Home sections while reordering. */
private class SectionDrag {
    var key by mutableStateOf<String?>(null)
    var active by mutableStateOf(false)
    var offset by mutableFloatStateOf(0f)
    var settle: Job? = null
    /** Layout top (in root) and height of each composed section, before the drag translation. */
    val bounds = mutableMapOf<String, Pair<Float, Int>>()
}

@Composable
private fun ReorderableSection(
    id: String,
    editing: Boolean,
    drag: SectionDrag,
    order: SnapshotStateList<String>,
    onSwap: () -> Unit,
    onDragStart: () -> Unit,
    onDrop: () -> Unit,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val p = Camu.colors
    val scope = rememberCoroutineScope()
    val lifted = drag.key == id
    val scale by animateFloatAsState(if (lifted && drag.active) 1.03f else 1f, spring(stiffness = Spring.StiffnessMedium), label = "lift")
    val wobble = if (editing && !(lifted && drag.active)) rememberJiggle() else null
    val shadow = with(LocalDensity.current) { 14.dp.toPx() }
    val title = sectionTitle(id)

    DisposableEffect(id) { onDispose { drag.bounds.remove(id) } }

    Box(
        modifier
            .fillMaxWidth()
            // Measured outside the graphicsLayer so the drag translation is not included.
            .onGloballyPositioned { c ->
                val top = c.positionInRoot().y
                val before = drag.bounds[id]?.first
                // The dragged section jumps in layout after a swap; cancel that jump so it stays under the finger.
                if (drag.key == id && before != null && before != top) drag.offset -= top - before
                drag.bounds[id] = top to c.size.height
            }
            .graphicsLayer {
                translationY = if (drag.key == id) drag.offset else 0f
                rotationZ = wobble?.value ?: 0f
                scaleX = scale; scaleY = scale
                shadowElevation = if (lifted) shadow * ((scale - 1f) / 0.03f).coerceIn(0f, 1f) else 0f
                shape = CardShape
                clip = false
            },
    ) {
        content()
        if (editing) {
            // Covers the section so taps, swipes and buttons inside it don't fire while editing.
            Box(
                Modifier
                    .matchParentSize()
                    .clearAndSetSemantics {
                        contentDescription = "$title. Reorder home card."
                        role = Role.Button
                        customActions = buildList {
                            val index = order.indexOf(id)
                            if (index > 0) add(CustomAccessibilityAction("Move $title earlier") {
                                order.add(index - 1, order.removeAt(index))
                                onSwap()
                                true
                            })
                            if (index in 0 until order.lastIndex) add(CustomAccessibilityAction("Move $title later") {
                                order.add(index + 1, order.removeAt(index))
                                onSwap()
                                true
                            })
                        }
                    }
                    .pointerInput(id) {
                        detectDragGestures(
                            onDragStart = {
                                drag.settle?.cancel()
                                drag.key = id; drag.active = true; drag.offset = 0f
                                onDragStart()
                            },
                            onDrag = move@{ change, amount ->
                                change.consume()
                                drag.offset += amount.y
                                val b = drag.bounds[id] ?: return@move
                                val centre = b.first + drag.offset + b.second / 2f
                                val i = order.indexOf(id)
                                val next = order.getOrNull(i + 1)?.let { drag.bounds[it] }
                                val prev = order.getOrNull(i - 1)?.let { drag.bounds[it] }
                                when {
                                    next != null && centre > next.first + next.second / 2f -> { order.add(i + 1, order.removeAt(i)); onSwap() }
                                    prev != null && centre < prev.first + prev.second / 2f -> { order.add(i - 1, order.removeAt(i)); onSwap() }
                                }
                            },
                            onDragEnd = { drop(drag, scope, onDrop) },
                            onDragCancel = { drop(drag, scope, onDrop) },
                        )
                    },
            )
            Icon(
                Icons.Rounded.DragHandle, contentDescription = "Drag to reorder",
                tint = p.inkSoft,
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 10.dp).size(18.dp),
            )
        }
    }
}

private fun drop(drag: SectionDrag, scope: CoroutineScope, onDrop: () -> Unit) {
    drag.active = false
    onDrop()
    drag.settle = scope.launch {
        animate(drag.offset, 0f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { v, _ -> drag.offset = v }
        drag.key = null
    }
}

/** iOS-style edit wobble: ±1.2° roughly every 160 ms, starting at a random phase. */
@Composable
private fun rememberJiggle(): State<Float> {
    val phase = remember { Random.nextInt(0, 130) }
    return rememberInfiniteTransition(label = "jiggle").animateFloat(
        initialValue = -1.2f, targetValue = 1.2f,
        animationSpec = infiniteRepeatable(tween(80, easing = LinearEasing), RepeatMode.Reverse, StartOffset(phase)),
        label = "jiggle-angle",
    )
}

@Composable
private fun EditLayoutButton(
    editing: Boolean,
    onEdit: () -> Unit,
    onDone: () -> Unit,
    onCancel: () -> Unit,
) {
    val p = Camu.colors
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (!editing) {
            LayoutAction("Edit home layout", Icons.Rounded.Tune, p.inkFaint, p.inkSoft, onEdit)
        } else {
            LayoutAction("Cancel", null, p.inkFaint, p.inkSoft, onCancel)
            LayoutAction("Done", Icons.Rounded.Check, p.ink, p.canvas, onDone)
        }
    }
}

@Composable
private fun LayoutAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    background: Color,
    foreground: Color,
    onClick: () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    Row(
        Modifier
            .height(32.dp)
            .pressScale(src, 0.96f)
            .clip(Capsule)
            .background(background)
            .clickable(src, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = foreground, modifier = Modifier.size(15.dp))
        Text(label, style = Camu.type.caption, color = foreground, modifier = Modifier.padding(start = if (icon == null) 0.dp else 6.dp))
    }
}

private fun sectionTitle(id: String): String = when (id) {
    "update" -> "Update available"
    "attendance" -> "Attendance"
    "next" -> "Up next"
    "library" -> "Library Pass"
    "tips" -> "Tips"
    else -> id
}

@Composable
private fun TipsCard() {
    val p = Camu.colors
    var activeTip by remember { mutableStateOf(0) }
    val pressSource = remember { MutableInteractionSource() }
    val swipeThreshold = with(LocalDensity.current) { 48.dp.toPx() }
    LaunchedEffect(activeTip) {
        delay(6_000)
        activeTip = (activeTip + 1) % homeTips.size
    }

    val tipCardModifier = Modifier
        .fillMaxWidth()
        .pressScale(pressSource, 0.99f)
        .pointerInput(pressSource) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val press = PressInteraction.Press(down.position)
                pressSource.tryEmit(press)
                val released = waitForUpOrCancellation()
                pressSource.tryEmit(
                    if (released == null) PressInteraction.Cancel(press)
                    else PressInteraction.Release(press),
                )
            }
        }
        .pointerInput(activeTip, swipeThreshold) {
            var dragDistance = 0f
            detectHorizontalDragGestures(
                onHorizontalDrag = { _, delta -> dragDistance += delta },
                onDragEnd = {
                    if (dragDistance <= -swipeThreshold) {
                        activeTip = (activeTip + 1) % homeTips.size
                    } else if (dragDistance >= swipeThreshold) {
                        activeTip = (activeTip - 1 + homeTips.size) % homeTips.size
                    }
                    dragDistance = 0f
                },
                onDragCancel = { dragDistance = 0f },
            )
        }

    GlassCard(tipCardModifier, padding = 16.dp) {
        Column {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Tips", style = Camu.type.heading, color = p.ink, modifier = Modifier.weight(1f))
                Row(
                    Modifier.semantics { contentDescription = "Tip ${activeTip + 1} of ${homeTips.size}" },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    homeTips.indices.forEach { index ->
                        Box(
                            Modifier
                                .padding(start = if (index == 0) 0.dp else 5.dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (index == activeTip) p.ink else p.inkFaint),
                        )
                    }
                }
            }
            AnimatedContent(
                targetState = activeTip,
                transitionSpec = {
                    (fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 10 }) togetherWith
                        (fadeOut(tween(220)) + slideOutVertically(tween(220)) { -it / 10 })
                },
                label = "home-tip",
            ) { tipIndex ->
                val tip = homeTips[tipIndex]
                Column(Modifier.padding(top = 8.dp)) {
                    Text(tip.title, style = Camu.type.bodyStrong, color = p.ink)
                    Text(
                        tip.description,
                        style = Camu.type.caption,
                        color = p.inkSoft,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
            }
        }
    }
}

fun nextClasses(all: List<ClassPeriod>, now: LocalDateTime): List<ClassPeriod> =
    all.filter { (it.endAt() ?: return@filter false) > now }.take(2)

/** Home square: the next two classes, clipped to fit. */
@Composable
private fun UpNextTile(next: List<ClassPeriod>, now: LocalDateTime, synced: Boolean, modifier: Modifier) {
    val p = Camu.colors
    GlassCard(modifier, padding = 16.dp) {
        Column(Modifier.fillMaxSize().clipToBounds()) {
            Text("Up next", style = Camu.type.bodyStrong, color = p.ink)
            if (next.isEmpty()) {
                Text(
                    if (synced) "You're all caught up." else "Your timetable shows up after the first sync.",
                    style = Camu.type.caption, color = p.inkSoft, modifier = Modifier.padding(top = 6.dp),
                )
            } else Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                next.forEach { c ->
                    val start = c.startAt(); val end = c.endAt()
                    val live = start != null && end != null && now >= start && now < end
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(fmtTime(c.start), style = Camu.type.caption, color = p.inkSoft)
                            if (live) StatusChip("Now", p.good)
                        }
                        Text(c.subject, style = Camu.type.bodyStrong, color = p.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/** Home square that opens today's Oval menu. */
@Composable
private fun OvalTile(modifier: Modifier, open: () -> Unit) {
    val p = Camu.colors
    val src = remember { MutableInteractionSource() }
    GlassCard(
        modifier
            .pressScale(src, 0.985f)
            .clickable(src, indication = null, role = Role.Button, onClickLabel = "View today's menu", onClick = open)
            .semantics(mergeDescendants = true) { contentDescription = "Oval menu" },
        padding = 16.dp,
    ) {
        Column(Modifier.fillMaxSize()) {
            Text("Oval", style = Camu.type.bodyStrong, color = p.ink)
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                PlateArt(p.inkSoft, Modifier.size(68.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("View Menu", style = Camu.type.label, color = p.ink, modifier = Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = p.ink, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** Plate with fork and spoon, line-drawn on a 72-unit grid like the PWA's SVG. */
@Composable
private fun PlateArt(color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val u = size.minDimension / 72f
        fun pt(x: Float, y: Float) = Offset(x * u, y * u)
        val stroke = Stroke(width = 2.2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawCircle(color, radius = 18f * u, center = pt(36f, 36f), style = stroke)
        drawCircle(color.copy(alpha = color.alpha * 0.55f), radius = 12f * u, center = pt(36f, 36f), style = stroke)
        val fork = Path().apply {
            moveTo(8f * u, 16f * u); lineTo(8f * u, 26f * u)
            quadraticTo(8f * u, 30f * u, 12f * u, 30f * u)
            quadraticTo(16f * u, 30f * u, 16f * u, 26f * u); lineTo(16f * u, 16f * u)
            moveTo(12f * u, 16f * u); lineTo(12f * u, 26f * u)
            moveTo(12f * u, 30f * u); lineTo(12f * u, 58f * u)
        }
        drawPath(fork, color, style = stroke)
        drawOval(color, topLeft = pt(55.5f, 16f), size = Size(9f * u, 14f * u), style = stroke)
        drawLine(color, pt(60f, 30f), pt(60f, 58f), strokeWidth = stroke.width, cap = StrokeCap.Round)
    }
}

@Composable
private fun AttendanceHero(a: Attendance?, modifier: Modifier, open: () -> Unit) {
    val p = Camu.colors
    val src = remember { MutableInteractionSource() }
    GlassCard(
        modifier.fillMaxWidth().pressScale(src, 0.985f).clickable(src, indication = null, onClick = open),
        padding = 22.dp,
    ) {
        if (a == null) {
            Text("Attendance appears after the first sync.", style = Camu.type.body, color = p.inkSoft)
            return@GlassCard
        }
        Column {
            Row(verticalAlignment = Alignment.Bottom) {
                BlurCounter(a.percent.roundToInt(), style = Camu.type.hero, color = p.ink)
                Text("%", style = Camu.type.number, color = p.inkSoft, modifier = Modifier.padding(bottom = 12.dp, start = 2.dp))
                Column(Modifier.weight(1f).padding(bottom = 10.dp), horizontalAlignment = Alignment.End) {
                    StatusChip(if (a.percent >= 75) "Above 75%" else "Below 75%", statusColor(a.percent))
                    Text("${a.present} of ${a.total} classes", style = Camu.type.caption, color = p.inkSoft, modifier = Modifier.padding(top = 6.dp))
                }
            }
            Meter(a.percent, Modifier.padding(top = 10.dp))
            Text(a.margin.sentence(), style = Camu.type.bodyStrong, color = p.ink, modifier = Modifier.padding(top = 12.dp))
            Text("Overall attendance. Tap for each subject.", style = Camu.type.caption, color = p.inkSoft, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
fun ClassCard(c: ClassPeriod, now: LocalDateTime, modifier: Modifier = Modifier) {
    val p = Camu.colors
    val start = c.startAt(); val end = c.endAt()
    val live = start != null && end != null && now >= start && now < end
    GlassCard(modifier.fillMaxWidth().animateContentSize(), padding = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(78.dp)) {
                Text(fmtTime(c.start), style = Camu.type.label, color = p.ink)
                Text(fmtTime(c.end), style = Camu.type.caption, color = p.inkSoft)
            }
            Box(Modifier.width(1.dp).height(40.dp).background(p.inkFaint))
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(c.subject, style = Camu.type.bodyStrong, color = p.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val where = listOfNotNull(c.room, c.teacher).joinToString(", ")
                if (where.isNotBlank()) Text(where, style = Camu.type.caption, color = p.inkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val day = date(c.date)
                if (!live && day != null && day != now.toLocalDate()) {
                    Text(if (day == now.toLocalDate().plusDays(1)) "Tomorrow" else fmtDayShort(day), style = Camu.type.caption, color = p.inkSoft)
                }
                if (live) {
                    val total = Duration.between(start, end).toMinutes().coerceAtLeast(1)
                    val gone = Duration.between(start, now).toMinutes()
                    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        StatusChip("Now", p.good)
                        LinearProgressIndicator(
                            progress = { gone.toFloat() / total },
                            modifier = Modifier.weight(1f).padding(start = 10.dp).height(4.dp).clip(Capsule),
                            color = p.good, trackColor = p.inkFaint, strokeCap = StrokeCap.Round, gapSize = 0.dp,
                            drawStopIndicator = {},
                        )
                        Text("${total - gone} min left", style = Camu.type.caption, color = p.inkSoft, modifier = Modifier.padding(start = 10.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun LeaveStatusChip(status: String) {
    val p = Camu.colors
    val c: Color = when (status) {
        "Approved" -> p.good
        "Cancelled", "Rejected" -> p.inkSoft
        else -> p.warn
    }
    StatusChip(status, c)
}

