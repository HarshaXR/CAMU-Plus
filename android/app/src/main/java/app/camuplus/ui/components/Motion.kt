package app.camuplus.ui.components

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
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
import androidx.compose.ui.platform.LocalContext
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

class Haptics(
    private val on: Boolean,
    private val fb: androidx.compose.ui.hapticfeedback.HapticFeedback,
    private val vibrator: Vibrator?,
) {
    private var slideStep = 0

    private fun pulse(duration: Long, amplitude: Int) {
        if (!on) return
        val device = vibrator?.takeIf { it.hasVibrator() }
        if (device != null) {
            device.vibrate(VibrationEffect.createOneShot(duration, amplitude.coerceIn(1, 255)))
        } else {
            fb.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    fun tick() { pulse(24, 180) }
    fun toggle(onState: Boolean) { pulse(if (onState) 32 else 26, if (onState) 220 else 190) }
    fun confirm() {
        if (on && vibrator?.hasVibrator() == true) {
            vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 28, 30, 42), intArrayOf(0, 200, 0, 235), -1))
        } else if (on) {
            fb.performHapticFeedback(HapticFeedbackType.Confirm)
        }
    }
    fun reject() { pulse(48, 225) }

    /** Emits one stronger pulse at each drag milestone; call with 0 after a reset. */
    fun slideProgress(progress: Float) {
        if (progress <= 0.01f) {
            slideStep = 0
            return
        }
        val step = (progress.coerceIn(0f, 1f) * 5).toInt().coerceAtMost(5)
        if (step > slideStep) {
            slideStep = step
            pulse(12L + step * 4L, 90 + step * 32)
        }
    }
}

@Composable
fun rememberHaptics(): Haptics {
    val fb = LocalHapticFeedback.current
    val on = LocalHapticsOn.current
    val context = LocalContext.current
    val vibrator = remember(context) { context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator }
    val systemEnabled = remember(context) {
        Settings.System.getInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) != 0
    }
    return remember(fb, on, vibrator, systemEnabled) { Haptics(on && systemEnabled, fb, vibrator) }
}

// ---------- Numbers ----------

/** Counts up to [target] the first time it's shown, then follows changes smoothly. */
@Composable
fun countUp(target: Float): Float {
    val a = remember { Animatable(0f) }
    LaunchedEffect(target) { a.animateTo(target, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 60f)) }
    return a.value
}
