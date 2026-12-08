package app.camuplus.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.camuplus.ui.theme.Camu
import app.camuplus.ui.theme.DisplayHeavy

val HeaderHeight: Dp = 50.dp
private const val WORDMARK = "CAMU+"

/**
 * Shared pull-to-refresh state so the persistent header (which lives above the swapping tabs) can
 * drive its wordmark from whichever tab the user is pulling. The scrolling tab writes [fraction] and
 * [refreshing]; the header reads them.
 */
@OptIn(ExperimentalMaterial3Api::class)
class PullHolder {
    var state by mutableStateOf<PullToRefreshState?>(null)   // the active tab's pull gesture
    var refreshing by mutableStateOf(false)
}

val LocalPull = compositionLocalOf { PullHolder() }

/**
 * Where the header's wordmark sits, in root coordinates, so the splash can fly its own wordmark
 * onto it. [handoff] is set by the splash while its copy is in flight (the header hides its own).
 */
class WordmarkAnchor {
    var bounds by mutableStateOf<Rect?>(null)
    var handoff by mutableStateOf(false)
}

/** The wordmark's type. The splash uses the same style at a larger size so the handoff matches. */
@Composable
internal fun wordmarkStyle(size: TextUnit = 25.sp): TextStyle =
    Camu.type.heading.copy(fontFamily = DisplayHeavy, fontSize = size, letterSpacing = 0.05.em, lineHeight = size * 1.08f)

/**
 * The persistent CAMU+ wordmark. At rest it's fully inked. Pulling down drains the ink stroke by
 * stroke (right to left); while syncing it pulses; when the sync finishes it refills.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CamuHeader(
    pull: PullHolder,
    modifier: Modifier = Modifier,
    anchor: WordmarkAnchor? = null,
    hideWordmark: Boolean = false,
    showPro: Boolean = false,
) {
    val p = Camu.colors
    DisposableEffect(anchor) { onDispose { anchor?.bounds = null } }
    val frac = pull.state?.distanceFraction ?: 0f
    val refreshing = pull.refreshing
    val dragging = !refreshing && frac > 0.001f
    val past = frac >= 1f

    // Pulse while syncing.
    val pulse = rememberInfiniteTransition(label = "pulse")
    val pulseFill by pulse.animateFloat(
        0.12f, 0.6f, infiniteRepeatable(tween(680, easing = LinearEasing), RepeatMode.Reverse), label = "pulseFill",
    )
    // Settle/refill target when not dragging.
    val settle = remember { Animatable(1f) }
    LaunchedEffect(refreshing, dragging) {
        if (!refreshing && !dragging) settle.animateTo(1f, calm())
    }

    val fill = when {
        refreshing -> pulseFill
        dragging -> (1f - frac.coerceIn(0f, 1f))
        else -> settle.value
    }
    // Keep the settle animatable in step so a sub-threshold release refills from the drained point.
    LaunchedEffect(fill, dragging) { if (dragging) settle.snapTo(fill) }

    Box(modifier.fillMaxWidth().statusBarsPadding().height(HeaderHeight)) {
        // Wordmark centred across every page.
        Box(Modifier.fillMaxWidth().height(HeaderHeight), contentAlignment = Alignment.Center) {
            Wordmark(
                fill, ink = p.ink, drained = p.inkFaint,
                modifier = Modifier
                    .onGloballyPositioned { anchor?.bounds = it.boundsInRoot() }
                    .graphicsLayer { alpha = if (hideWordmark) 0f else 1f },
            )
        }
        // Pull hint sits to the right so the centred wordmark never shifts.
        AnimatedVisibility(
            dragging || refreshing,
            enter = fadeIn(), exit = fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 20.dp),
        ) {
            Text(
                when {
                    refreshing -> "Syncing…"
                    past -> "Release to refresh"
                    else -> "Pull to refresh"
                },
                style = Camu.type.caption, color = p.inkSoft, textAlign = TextAlign.End,
            )
        }
        // Donators keep a PRO badge in the caption's spot; it gives way while the caption shows.
        if (showPro) {
            val proAlpha by animateFloatAsState(if (dragging || refreshing) 0f else 1f, tween(220), label = "proBadge")
            ProBadge(Modifier.align(Alignment.CenterEnd).padding(end = 20.dp).graphicsLayer { alpha = proAlpha })
        }
    }
}

/** Two stacked wordmarks: a drained base, and an inked copy clipped to [fill] of the width. */
@Composable
private fun Wordmark(
    fill: Float,
    ink: androidx.compose.ui.graphics.Color,
    drained: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    val style = wordmarkStyle()
    Box(modifier) {
        Text(WORDMARK, style = style, color = drained)
        Text(
            WORDMARK, style = style, color = ink,
            modifier = Modifier.drawWithContent {
                clipRect(right = size.width * fill.coerceIn(0f, 1f)) { this@drawWithContent.drawContent() }
            },
        )
    }
}
