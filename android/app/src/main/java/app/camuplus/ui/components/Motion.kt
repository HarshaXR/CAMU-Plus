package app.camuplus.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Apple-style default: critically damped (no overshoot), ~0.35 s response. */
fun <T> calm() = spring<T>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 380f)
/** Snappier, for presses. */
fun <T> snappy() = spring<T>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow * 2.5f)

// ---------- Stagger ----------

/** One per screen visit. Items composed during the entrance window animate in; later ones (scrolled into view) just appear. */
class StaggerState { var settled by mutableStateOf(false) }

val LocalStagger = compositionLocalOf<StaggerState?> { null }

@Composable
fun StaggerHost(key: Any?, content: @Composable () -> Unit) {
    val state = remember(key) { StaggerState() }
    LaunchedEffect(state) { delay(700); state.settled = true }
    CompositionLocalProvider(LocalStagger provides state, content = content)
}

/** Rises 18 dp and fades in, [index] × 45 ms after the screen appears. */
@Composable
fun Modifier.enter(index: Int): Modifier {
    val stagger = LocalStagger.current
    val skip = stagger == null || stagger.settled
    val p = remember { Animatable(if (skip) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (p.value < 1f) {
            delay(40L + index.coerceAtMost(10) * 45L)
            p.animateTo(1f, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 170f))
        }
    }
    val rise = with(LocalDensity.current) { 18.dp.toPx() }
    return graphicsLayer {
        val v = p.value
        alpha = v
        translationY = (1f - v) * rise
        val s = 0.97f + 0.03f * v
        scaleX = s; scaleY = s
    }
}

// ---------- Press ----------

/** Shrinks a touch on press-down (instantly), springs back on release. */
@Composable
fun Modifier.pressScale(source: MutableInteractionSource, pressed: Float = 0.965f): Modifier {
    val isPressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (isPressed) pressed else 1f, snappy(), label = "press")
    return graphicsLayer { scaleX = s; scaleY = s }
}

// ---------- Haptics ----------

val LocalHapticsOn = staticCompositionLocalOf { true }

class Haptics(private val on: Boolean, private val fb: androidx.compose.ui.hapticfeedback.HapticFeedback) {
    fun tick() { if (on) fb.performHapticFeedback(HapticFeedbackType.SegmentTick) }
    fun toggle(onState: Boolean) { if (on) fb.performHapticFeedback(if (onState) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff) }
    fun confirm() { if (on) fb.performHapticFeedback(HapticFeedbackType.Confirm) }
    fun reject() { if (on) fb.performHapticFeedback(HapticFeedbackType.Reject) }
}

@Composable
fun rememberHaptics(): Haptics {
    val fb = LocalHapticFeedback.current
    val on = LocalHapticsOn.current
    return remember(fb, on) { Haptics(on, fb) }
}

// ---------- Numbers ----------

/** Counts up to [target] the first time it's shown, then follows changes smoothly. */
@Composable
fun countUp(target: Float): Float {
    val a = remember { Animatable(0f) }
    LaunchedEffect(target) { a.animateTo(target, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 60f)) }
    return a.value
}
