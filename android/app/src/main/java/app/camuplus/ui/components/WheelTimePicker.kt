package app.camuplus.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.camuplus.ui.screens.fmtTime
import app.camuplus.ui.theme.Camu
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import java.time.LocalTime
import kotlin.math.abs

private val RowHeight = 36.dp
private const val VisibleRows = 5
private const val LoopTurns = 10_000

/**
 * iOS-style drum picker: hour, minute and AM/PM wheels. [onChange] fires only once scrolling settles,
 * and only when the picked time differs from [time]; outside changes to [time] scroll the wheels silently.
 */
@Composable
fun WheelTimePicker(
    time: LocalTime,
    onChange: (LocalTime) -> Unit,
    modifier: Modifier = Modifier,
    minuteStep: Int = 15,
) {
    val p = Camu.colors
    val haptics = rememberHaptics()
    val step = minuteStep.coerceIn(1, 60)
    val minuteCount = (59 / step) + 1
    val rowPx = with(LocalDensity.current) { RowHeight.toPx() }

    fun hourIndex(t: LocalTime) = t.hour % 12
    fun minuteIndex(t: LocalTime) = (t.minute / step).coerceAtMost(minuteCount - 1)
    fun halfIndex(t: LocalTime) = if (t.hour < 12) 0 else 1

    val hours = rememberLazyListState(12 * LoopTurns / 2 + hourIndex(time))
    val minutes = rememberLazyListState(minuteCount * LoopTurns / 2 + minuteIndex(time))
    val halves = rememberLazyListState(halfIndex(time))
    val states = remember(hours, minutes, halves) { listOf(hours, minutes, halves) }

    fun read(): LocalTime = LocalTime.of(
        hours.centre(rowPx).mod(12) + 12 * halves.centre(rowPx).coerceIn(0, 1),
        minutes.centre(rowPx).mod(minuteCount) * step,
    )

    // Plain holder, not state: guards the settle collector while the wheels are moved one by one.
    val syncing = remember { booleanArrayOf(false) }
    suspend fun syncTo(t: LocalTime) {
        if (states.any { it.isScrollInProgress } || read() == t) return
        syncing[0] = true
        try {
            hours.scrollToValue(hourIndex(t), 12, true, rowPx)
            minutes.scrollToValue(minuteIndex(t), minuteCount, true, rowPx)
            halves.scrollToValue(halfIndex(t), 2, false, rowPx)
        } finally {
            syncing[0] = false
        }
    }

    val latestTime by rememberUpdatedState(time)
    val latestOnChange by rememberUpdatedState(onChange)

    LaunchedEffect(time) { syncTo(time) }

    LaunchedEffect(states) {
        snapshotFlow { states.any { it.isScrollInProgress } }
            .drop(1)
            .filter { !it }
            .collect {
                if (syncing[0]) return@collect
                val picked = read()
                if (picked != latestTime) {
                    latestOnChange(picked)
                    // The caller may clamp the value or keep the old one; snap back to whatever it settled on.
                    launch {
                        delay(450)
                        syncTo(latestTime)
                    }
                }
            }
    }

    Box(
        modifier
            .height(RowHeight * VisibleRows)
            .semantics { contentDescription = fmtTime(time) },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(RowHeight)
                .background(p.inkFaint, RoundedCornerShape(10.dp)),
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Wheel(hours, 12 * LoopTurns, 12, rowPx, haptics, Modifier.weight(1f)) { if (it == 0) "12" else "$it" }
            Wheel(minutes, minuteCount * LoopTurns, minuteCount, rowPx, haptics, Modifier.weight(1f)) {
                "%02d".format(it * step)
            }
            Wheel(halves, 2, 2, rowPx, haptics, Modifier.weight(1f)) { if (it == 0) "AM" else "PM" }
        }
    }
}

/** Index of the row sitting in the selection band; the top content padding keeps it at firstVisibleItemIndex. */
private fun LazyListState.centre(rowPx: Float): Int =
    firstVisibleItemIndex + if (firstVisibleItemScrollOffset > rowPx / 2) 1 else 0

private suspend fun LazyListState.scrollToValue(value: Int, count: Int, looping: Boolean, rowPx: Float) {
    val c = centre(rowPx)
    val current = c.mod(count)
    if (current == value && firstVisibleItemScrollOffset == 0) return
    val target = if (looping) {
        var delta = value - current
        if (delta > count / 2) delta -= count
        if (delta < -count / 2) delta += count
        c + delta
    } else value
    scrollToItem(target)
}

@Composable
private fun Wheel(
    state: LazyListState,
    itemCount: Int,
    valueCount: Int,
    rowPx: Float,
    haptics: Haptics,
    modifier: Modifier,
    label: (Int) -> String,
) {
    val p = Camu.colors
    val centre by remember(state) { derivedStateOf { state.centre(rowPx) } }

    LaunchedEffect(state) {
        snapshotFlow { state.centre(rowPx).mod(valueCount) }
            .drop(1)
            .collect { if (state.isScrollInProgress) haptics.tick() }
    }

    LazyColumn(
        state = state,
        modifier = modifier.height(RowHeight * VisibleRows),
        contentPadding = PaddingValues(vertical = RowHeight * (VisibleRows / 2)),
        flingBehavior = rememberSnapFlingBehavior(state),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        items(itemCount) { index ->
            val value = index.mod(valueCount)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(RowHeight)
                    .graphicsLayer {
                        val offset = (index - state.firstVisibleItemIndex) * rowPx - state.firstVisibleItemScrollOffset
                        val fraction = (offset / (rowPx * (VisibleRows / 2 + 0.5f))).coerceIn(-1f, 1f)
                        transformOrigin = TransformOrigin.Center
                        cameraDistance = 8 * density
                        rotationX = -fraction * 70f
                        alpha = 1f - abs(fraction) * 0.7f
                        val s = 1f - abs(fraction) * 0.12f
                        scaleX = s
                        scaleY = s
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(value),
                    style = Camu.type.bodyStrong,
                    color = if (index == centre) p.ink else p.inkSoft,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
    }
}
