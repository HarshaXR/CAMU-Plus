package app.camuplus.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.camuplus.ui.theme.Camu
import app.camuplus.ui.theme.LocalBatterySaver
import app.camuplus.ui.theme.Palette
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

data class NavItem(val label: String, val icon: ImageVector)

private val BarHeight = 66.dp
private val Inset = 6.dp
private val LensGap = 2.dp
/** Lens corner and side padding when it widens to hold the long "Attendance" label. */
private val WideLensCorner = 14.dp
private val WideLensPad = 10.dp

/** Lens travel between tabs: a slight overshoot, so it lands like a drop rather than a slide. */
private fun <T> lensSpring() = spring<T>(dampingRatio = 0.7f, stiffness = 420f)
/** While dragging: follows the finger tightly, filtered just enough to feel fluid. */
private fun <T> followSpring() = spring<T>(dampingRatio = 0.85f, stiffness = 1500f)

private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

@Composable
fun GlassNavBar(
    items: List<NavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    haze: HazeState,
    modifier: Modifier = Modifier,
) {
    val p = Camu.colors
    val saver = LocalBatterySaver.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val currentSelected by rememberUpdatedState(selected)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val count = items.size.coerceAtLeast(1)
    val labelStyle = Camu.type.caption.copy(fontSize = 11.sp, lineHeight = 13.sp)
    val wideIdx = items.indexOfFirst { it.label == "Attendance" }
    val measurer = rememberTextMeasurer()
    val wideLabelPx = if (wideIdx < 0) 0f else remember(items[wideIdx].label, labelStyle) {
        measurer.measure(items[wideIdx].label, labelStyle, maxLines = 1).size.width.toFloat()
    }

    BoxWithConstraints(modifier.fillMaxWidth().height(BarHeight)) {
        val slot = (maxWidth - Inset * 2) / count
        val slotPx = with(density) { slot.toPx() }.coerceAtLeast(1f)
        val insetPx = with(density) { Inset.toPx() }
        val maxX = slotPx * (count - 1)
        val barPx = with(density) { maxWidth.toPx() }
        val gapPx = with(density) { LensGap.toPx() }
        val baseLensW = slotPx - gapPx * 2
        val wideLensW = maxOf(baseLensW, wideLabelPx + with(density) { WideLensPad.toPx() } * 2)
            .coerceAtMost(barPx - insetPx * 2)
        // 1 when the lens is centred on the Attendance slot, 0 once it is a full slot away.
        fun wideness(x: Float): Float =
            if (wideIdx < 0) 0f else (1f - abs(x + slotPx / 2f - (wideIdx + 0.5f) * slotPx) / slotPx).coerceIn(0f, 1f)
        fun lensWidth(x: Float) = mix(baseLensW, wideLensW, wideness(x))
        fun lensLeft(x: Float): Float {
            val w = lensWidth(x)
            return (insetPx + x + slotPx / 2f - w / 2f).coerceIn(insetPx, (barPx - insetPx - w).coerceAtLeast(insetPx))
        }

        // Lens left edge, in px from the start of the first tab slot.
        val lensX = remember { Animatable(selected * slotPx) }
        var pressed by remember { mutableStateOf(false) }
        var dragging by remember { mutableStateOf(false) }
        val laidOutSlot = remember { FloatArray(1) { slotPx } }

        LaunchedEffect(selected, slotPx) {
            val target = selected * slotPx
            if (laidOutSlot[0] != slotPx) {
                laidOutSlot[0] = slotPx
                lensX.snapTo(target)
            } else if (!dragging) {
                lensX.animateTo(target, lensSpring())
            }
        }

        val lift by animateFloatAsState(
            if (pressed || dragging) 1f else 0f,
            spring(dampingRatio = 0.5f, stiffness = 520f),
            label = "lensLift",
        )

        // Runs after the tabs' own click handling (Main pass bubbles up), so taps still select;
        // once horizontal slop is crossed the drag consumes the moves and the tab's click cancels.
        val drag = Modifier.pointerInput(slotPx, insetPx, count) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val startLeft = lensX.value
                val onLens = (down.position.x - insetPx) in startLeft..(startLeft + slotPx)
                if (onLens) pressed = true
                try {
                    val start = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                        ?: return@awaitEachGesture
                    dragging = true
                    // Grabbing the lens keeps it under the same point of the finger; grabbing elsewhere centres it.
                    val grab = if (onLens) down.position.x - insetPx - startLeft else slotPx / 2f
                    var hovered = (startLeft / slotPx).roundToInt()
                    val tracker = VelocityTracker()
                    fun follow(x: Float) {
                        val target = (x - insetPx - grab).coerceIn(0f, maxX)
                        val now = (target / slotPx).roundToInt()
                        if (now != hovered) { hovered = now; haptics.tick() }
                        scope.launch { lensX.animateTo(target, followSpring()) }
                    }
                    tracker.addPosition(start.uptimeMillis, start.position)
                    follow(start.position.x)
                    horizontalDrag(start.id) { change ->
                        tracker.addPosition(change.uptimeMillis, change.position)
                        follow(change.position.x)
                        change.consume()
                    }
                    val v = tracker.calculateVelocity().x.coerceIn(-slotPx * 12f, slotPx * 12f)
                    // Carry a flick a little further so a quick swipe lands on the next tab.
                    val projected = (lensX.targetValue + v * 0.08f).coerceIn(0f, maxX)
                    val snap = (projected / slotPx).roundToInt().coerceIn(0, count - 1)
                    dragging = false
                    haptics.tick()
                    scope.launch { lensX.animateTo(snap * slotPx, lensSpring(), initialVelocity = v) }
                    if (snap != currentSelected) currentOnSelect(snap)
                } finally {
                    pressed = false
                    dragging = false
                }
            }
        }

        Box(Modifier.matchParentSize().liquidGlass(haze, lightFillScale = 0.66f))

        // The lens sits outside the bar's clip so it can swell past the edges while held.
        Box(
            Modifier
                .offset { IntOffset(lensLeft(lensX.value).roundToInt(), 0) }
                .layout { measurable, c ->
                    val w = lensWidth(lensX.value).roundToInt().coerceAtLeast(0)
                    val placeable = measurable.measure(Constraints.fixed(w, c.maxHeight))
                    layout(w, c.maxHeight) { placeable.place(0, 0) }
                }
                .padding(vertical = Inset)
                .graphicsLayer {
                    lensX.value // subscribe: velocity itself is not observable state
                    val speed = (abs(lensX.velocity) / 2400.dp.toPx()).coerceAtMost(1f)
                    val stretch = speed * 0.3f * (0.45f + 0.55f * lift)
                    scaleX = mix(1f, 1.15f, lift) * (1f + stretch)
                    scaleY = mix(1f, 1.25f, lift) * (1f - stretch * 0.35f)
                }
                .drawBehind { drawLens(p, saver, lift, wideness(lensX.value)) }
        )

        val lensCentre = lensX.value + slotPx / 2f
        Row(Modifier.fillMaxSize().then(drag).padding(horizontal = Inset), horizontalArrangement = Arrangement.Start) {
            items.forEachIndexed { i, item ->
                val src = remember { MutableInteractionSource() }
                val near = (1f - abs(lensCentre - (i + 0.5f) * slotPx) / slotPx).coerceIn(0f, 1f)
                val tint = lerp(p.inkSoft, p.ink, near)
                val iconScale = 1f + near * (0.04f + 0.08f * lift)
                Column(
                    Modifier
                        .width(slot)
                        .fillMaxHeight()
                        .pressScale(src, 0.9f)
                        .selectable(
                            selected = i == selected,
                            interactionSource = src,
                            indication = null,
                            role = Role.Tab,
                        ) {
                            if (i != selected) { haptics.tick(); onSelect(i) }
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        item.icon, contentDescription = null, tint = tint,
                        modifier = Modifier.size(23.dp).graphicsLayer { scaleX = iconScale; scaleY = iconScale },
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        item.label, color = tint, textAlign = TextAlign.Center, maxLines = 1,
                        style = labelStyle,
                    )
                }
            }
        }
    }
}

/** Lens outline stroke kept inside the bounds; [radius] is the outer corner radius in px. */
private fun DrawScope.lensStroke(brush: Brush, width: Float, radius: Float) {
    val h = width / 2f
    val inner = Size(size.width - width, size.height - width)
    val outline = RoundedCornerShape((radius - h).coerceAtLeast(0f)).createOutline(inner, layoutDirection, this)
    translate(h, h) { drawOutline(outline, brush, style = Stroke(width)) }
}

/**
 * Idle: the calm, bright pocket of glass. Held ([lift] → 1): thinner, clearer glass with a hard white
 * rim and a soft caustic, as if light bends through it. Battery saver: solid, no translucency.
 * [wide] morphs the capsule into a softly rounded rectangle over the Attendance tab.
 */
private fun DrawScope.drawLens(p: Palette, saver: Boolean, lift: Float, wide: Float) {
    val radius = mix(size.height / 2f, WideLensCorner.toPx().coerceAtMost(size.height / 2f), wide)
    val fill = RoundedCornerShape(radius).createOutline(size, layoutDirection, this)
    if (saver) {
        drawOutline(fill, p.ink.copy(alpha = if (p.dark) 0.16f else 0.08f).compositeOver(p.sheet))
        lensStroke(rimBrush(p), 1.dp.toPx(), radius)
        return
    }
    val topA = mix(if (p.dark) 0.16f else 0.78f, if (p.dark) 0.10f else 0.34f, lift)
    val botA = mix(if (p.dark) 0.08f else 0.5f, if (p.dark) 0.04f else 0.16f, lift)
    // With an app color on, the resting lens takes the palette's --lens-top/--lens-bottom (as the PWA does).
    val lensTop = if (p.appColor != null) lerp(p.lensTop, Color.White.copy(alpha = topA), lift) else Color.White.copy(alpha = topA)
    val lensBottom = if (p.appColor != null) lerp(p.lensBottom, Color.White.copy(alpha = botA), lift) else Color.White.copy(alpha = botA)
    drawOutline(fill, Brush.verticalGradient(listOf(lensTop, lensBottom)))
    val l = lift.coerceIn(0f, 1f)
    if (l > 0.01f) {
        drawOutline(
            fill,
            Brush.radialGradient(
                listOf(Color.White.copy(alpha = 0.42f * l), Color.Transparent),
                center = Offset(size.width * 0.3f, size.height * 0.12f),
                radius = size.width * 0.55f,
            ),
        )
        drawOutline(fill, Brush.verticalGradient(0.65f to Color.Transparent, 1f to Color.White.copy(alpha = 0.2f * l)))
    }
    val stroke = mix(1f, 1.5f, l).dp.toPx()
    lensStroke(rimBrush(p), stroke, radius)
    if (l > 0.01f) {
        lensStroke(
            Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.95f * l), Color.White.copy(alpha = 0.25f * l), Color.White.copy(alpha = 0.7f * l)),
            ),
            stroke,
            radius,
        )
    }
}
