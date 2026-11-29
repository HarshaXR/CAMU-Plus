package app.camuplus.ui.components

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

private const val MaxBlurDp = 6f
private const val StepMs = 150          // time per digit step, so every passing digit is visible
private const val MinRollMs = 380
private const val MaxRollMs = 1400
private const val StaggerMs = 70        // ones digit leads, higher digits follow

/**
 * A number that rolls like an odometer when it changes, similar to iOS's numeric text transition.
 * Each digit slot rolls on its own from its old digit to its new one, passing through the digits in
 * between in order (0 → 8 shows 1…7 go by), paced so no step is skipped. Rolling direction follows
 * the change: up when the number grows, down when it shrinks. On first composition it counts up from
 * 0 (pass [countFromZero] = false to start at [value], e.g. when a list item is recomposed).
 */
@Composable
fun BlurCounter(
    value: Int,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    suffix: String = "",
    countFromZero: Boolean = true,
) {
    // Tabular figures and an untrimmed, padding-free line keep every slot the same size and the baseline fixed.
    val digitStyle = remember(style) {
        style.merge(
            TextStyle(
                fontFeatureSettings = "tnum",
                lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            )
        )
    }
    val measurer = rememberTextMeasurer()
    val glyphs = remember(digitStyle, measurer) { List(10) { measurer.measure(it.toString(), digitStyle) } }
    val slotW = remember(glyphs) { glyphs.maxOf { it.size.width } }
    val slotH = remember(glyphs) { glyphs.maxOf { it.size.height } }

    val magnitude = abs(value)
    val slots = digitCount(magnitude)
    val start = if (countFromZero) 0 else magnitude
    // previous value seen, to pick the roll direction per change
    val previous = remember { intArrayOf(start) }
    val growing = magnitude >= previous[0]
    LaunchedEffect(magnitude) { previous[0] = magnitude }

    Row(
        modifier.clearAndSetSemantics { contentDescription = "$value$suffix" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (value < 0) Text("-", style = digitStyle, color = color)
        // Slots are keyed by place value so the ones digit stays the same slot as the number grows.
        for (place in slots - 1 downTo 0) {
            key(place) {
                val target = (magnitude / pow10(place)) % 10
                val initial = (start / pow10(place)) % 10
                DigitSlot(target, initial, growing, place, leading = place == slots - 1 && place > 0, glyphs, slotW, slotH, color)
            }
        }
        if (suffix.isNotEmpty()) Text(suffix, style = digitStyle, color = color)
    }
}

@Composable
private fun DigitSlot(
    target: Int,
    initial: Int,
    growing: Boolean,
    place: Int,
    leading: Boolean,
    glyphs: List<TextLayoutResult>,
    slotW: Int,
    slotH: Int,
    color: Color,
) {
    // Position in "digit space": 7.4 means 7 rolling 40% of the way to 8. Unbounded so wraps keep their direction.
    val pos = remember { Animatable(initial.toFloat()) }
    LaunchedEffect(target) {
        val cur = pos.value.roundToInt()
        val curDigit = ((cur % 10) + 10) % 10
        if (curDigit == target && !pos.isRunning) return@LaunchedEffect
        val steps = if (growing) (target - curDigit + 10) % 10 else -((curDigit - target + 10) % 10)
        val dest = (cur + steps).toFloat()
        val ms = (abs(steps) * StepMs).coerceIn(MinRollMs, MaxRollMs)
        delay((place * StaggerMs).toLong())
        pos.animateTo(dest, tween(ms, easing = FastOutSlowInEasing))
    }

    Spacer(
        Modifier
            .layout { measurable, _ ->
                val placeable = measurable.measure(Constraints.fixed(slotW, slotH))
                layout(slotW, slotH) { placeable.place(0, 0) }
            }
            .graphicsLayer {
                clip = true
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    // Blur follows how fast this digit is rolling: none at rest, strongest mid-roll.
                    val speed = (abs(pos.velocity) / 10f).coerceIn(0f, 1f)
                    val r = MaxBlurDp.dp.toPx() * speed
                    renderEffect = if (r > 0.5f) BlurEffect(r * 0.3f, r, TileMode.Decal) else null
                }
            }
            .drawBehind {
                val p = pos.value
                val base = floor(p).toInt()
                val frac = p - base
                val off = frac * size.height
                fun glyph(d: Int, y: Float, alpha: Float) {
                    // A leading zero (e.g. the tens while counting 0 to 9) stays invisible.
                    val a = if (leading && d == 0) 0f else alpha
                    if (a <= 0f) return
                    val g = glyphs[d]
                    drawText(
                        g, color = color, alpha = a,
                        topLeft = Offset((size.width - g.size.width) / 2f, y + (size.height - g.size.height) / 2f),
                    )
                }
                val d = ((base % 10) + 10) % 10
                glyph(d, -off, 1f - 0.6f * frac)
                if (frac > 0.001f) glyph((d + 1) % 10, size.height - off, 0.4f + 0.6f * frac)
            },
    )
}

private fun pow10(n: Int): Int { var r = 1; repeat(n) { r *= 10 }; return r }

private fun digitCount(n: Int): Int {
    var x = abs(n); var c = 1
    while (x >= 10) { x /= 10; c++ }
    return c
}
