package app.camuplus.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.camuplus.ui.theme.Camu
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SheetShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)

/** Receiver for [CamuSheet] content: a column that also offers the staggered entrance. */
@Stable
interface SheetScope : ColumnScope {
    /** Fades in and rises 12 dp, [index] × 60 ms after the sheet starts opening. */
    @Composable
    fun Modifier.sheetStagger(index: Int): Modifier
}

private class SheetScopeImpl(column: ColumnScope) : SheetScope, ColumnScope by column {
    @Composable
    override fun Modifier.sheetStagger(index: Int): Modifier {
        // AnimatedVisibility drops the content when hidden, so this restarts on every open.
        val v = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            delay(60L * index)
            v.animateTo(1f, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 170f))
        }
        val rise = with(LocalDensity.current) { 12.dp.toPx() }
        return graphicsLayer {
            alpha = v.value
            translationY = (1f - v.value) * rise
        }
    }
}

/**
 * Large iOS-style bottom sheet: scrim, spring slide-up, grabber with drag-to-dismiss and a close
 * button. [content] is the scrollable body. Draw it full-screen at the app root; the caller hides
 * the nav bar and handles system back.
 *
 * [heightFraction] null sizes the sheet to its content (up to 92% of the screen, scrolling beyond
 * that). [dismissible] false removes the scrim tap, drag-to-dismiss, grabber and close button, so
 * the sheet can only be answered with its own buttons.
 */
@Composable
fun CamuSheet(
    visible: Boolean,
    onClose: () -> Unit,
    heightFraction: Float? = 0.92f,
    dismissible: Boolean = true,
    content: @Composable SheetScope.() -> Unit,
) {
    val p = Camu.colors
    val haptics = rememberHaptics()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val drag = remember { Animatable(0f) }
    val dismissPx = with(density) { 120.dp.toPx() }
    val flingPx = with(density) { 1000.dp.toPx() }
    LaunchedEffect(visible) { if (visible) drag.snapTo(0f) }

    val close = {
        haptics.tick()
        onClose()
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val maxSheet = maxHeight * 0.92f
        AnimatedVisibility(visible, enter = fadeIn(tween(280)), exit = fadeOut(tween(240))) {
            val src = remember { MutableInteractionSource() }
            Box(
                Modifier.fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.4f))
                    .then(
                        if (dismissible) Modifier.clickable(src, indication = null, onClick = close)
                        // Still swallow taps so nothing behind the scrim reacts.
                        else Modifier.pointerInput(Unit) { detectTapGestures { } },
                    ),
            )
        }

        AnimatedVisibility(
            visible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(spring(dampingRatio = 0.86f, stiffness = 340f)) { it },
            exit = slideOutVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 420f)) { it },
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .then(if (heightFraction != null) Modifier.fillMaxHeight(heightFraction) else Modifier.heightIn(max = maxSheet))
                    .graphicsLayer { translationY = drag.value }
                    .clip(SheetShape)
                    .background(p.sheet)
                    // Swallow taps so they don't fall through to the scrim.
                    .pointerInput(Unit) { detectTapGestures { } }
                    .navigationBarsPadding(),
            ) {
                if (dismissible) {
                    // Grabber area: drag down to dismiss.
                    Box(
                        Modifier.fillMaxWidth().height(56.dp)
                            .draggable(
                                state = rememberDraggableState { delta ->
                                    scope.launch { drag.snapTo((drag.value + delta).coerceAtLeast(0f)) }
                                },
                                orientation = Orientation.Vertical,
                                onDragStopped = { velocity ->
                                    if (drag.value > dismissPx || velocity > flingPx) close()
                                    else drag.animateTo(0f, calm())
                                },
                            ),
                    ) {
                        Box(
                            Modifier.align(Alignment.TopCenter).padding(top = 8.dp)
                                .size(width = 36.dp, height = 5.dp).clip(Capsule).background(p.inkFaint),
                        )
                        val closeSrc = remember { MutableInteractionSource() }
                        Box(
                            Modifier.align(Alignment.CenterEnd).padding(end = 16.dp, top = 6.dp)
                                .size(32.dp)
                                .pressScale(closeSrc)
                                .clip(CircleShape)
                                .background(p.inkFaint)
                                .clickable(closeSrc, indication = null, role = Role.Button, onClick = close)
                                .semantics { contentDescription = "Close" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = null, tint = p.inkSoft, modifier = Modifier.size(18.dp))
                        }
                    }
                } else {
                    Box(Modifier.height(28.dp))
                }

                Column(
                    Modifier.fillMaxWidth()
                        .weight(1f, fill = heightFraction != null)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 22.dp)
                        .padding(top = 4.dp, bottom = 36.dp),
                ) {
                    val sheetScope = remember(this) { SheetScopeImpl(this) }
                    sheetScope.content()
                }
            }
        }
    }
}

/** One [RootSheet] call site, as seen by its [SheetHost]. */
@Stable
internal class SheetEntry {
    var visible by mutableStateOf(false)
    var onClose by mutableStateOf<() -> Unit>({})
    var heightFraction by mutableStateOf<Float?>(null)
    var dismissible by mutableStateOf(true)
    var content by mutableStateOf<@Composable SheetScope.() -> Unit>({})
    /** Set when the call site leaves composition; the outlet drops it after the exit animation. */
    var disposed by mutableStateOf(false)
    /** Open order: the most recently opened sheet draws on top and gets system back. */
    var order by mutableStateOf(0L)
}

/** Hosts [RootSheet]s; CamuRoot creates one and provides it via [LocalSheetHost]. */
@Stable
class SheetHost {
    internal val entries = mutableStateListOf<SheetEntry>()
    private var seq = 0L

    /** True while any hosted sheet is showing. Snapshot-state backed. */
    val anyOpen: Boolean get() = entries.any { it.visible }

    internal fun update(
        entry: SheetEntry,
        visible: Boolean,
        onClose: () -> Unit,
        heightFraction: Float?,
        dismissible: Boolean,
        content: @Composable SheetScope.() -> Unit,
    ) {
        if (visible && !entry.visible) entry.order = ++seq
        entry.visible = visible
        entry.onClose = onClose
        entry.heightFraction = heightFraction
        entry.dismissible = dismissible
        entry.content = content
    }

    /**
     * System back: closes the top open sheet if it is dismissible. Returns true when a sheet was
     * open, including a non-dismissible one, so back never reaches the screen behind it.
     */
    fun closeTop(): Boolean {
        val top = entries.filter { it.visible }.maxByOrNull { it.order } ?: return false
        if (top.dismissible) top.onClose()
        return true
    }
}

val LocalSheetHost = staticCompositionLocalOf<SheetHost?> { null }

/**
 * A bottom sheet rendered by the app root (covers the nav bar, triggers the depth effect).
 * Declarative: shown while [visible] is true. Without a [LocalSheetHost] it draws inline.
 */
@Composable
fun RootSheet(
    visible: Boolean,
    onClose: () -> Unit,
    heightFraction: Float? = null,
    dismissible: Boolean = true,
    content: @Composable SheetScope.() -> Unit,
) {
    val host = LocalSheetHost.current
    if (host == null) {
        CamuSheet(visible, onClose, heightFraction, dismissible, content)
        return
    }
    val entry = remember(host) { SheetEntry() }
    DisposableEffect(host, entry) {
        host.entries.add(entry)
        onDispose {
            entry.visible = false
            entry.disposed = true
        }
    }
    SideEffect { host.update(entry, visible, onClose, heightFraction, dismissible, content) }
}

/** Draws the sheets registered with [host]. CamuRoot places it above the app layer. */
@Composable
fun SheetHostOutlet(host: SheetHost) {
    Box(Modifier.fillMaxSize()) {
        host.entries.sortedBy { it.order }.forEach { e ->
            key(e) {
                CamuSheet(e.visible, { e.onClose() }, e.heightFraction, e.dismissible, e.content)
                if (e.disposed) {
                    LaunchedEffect(Unit) {
                        delay(600)
                        host.entries.remove(e)
                    }
                }
            }
        }
    }
}
