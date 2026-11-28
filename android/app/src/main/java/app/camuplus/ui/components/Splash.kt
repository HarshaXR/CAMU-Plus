package app.camuplus.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.camuplus.ui.theme.Camu
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val WORD = "CAMU+"
private const val LETTER_GAP_MS = 110L

/**
 * The launch moment: "CAMU+" resolves letter by letter from a blur, a glint of light
 * sweeps across the finished word, then the whole thing dissolves into the app.
 * [onExitStart] fires as the dissolve begins (the app starts its own entrance underneath);
 * [onDone] fires when the overlay is fully gone.
 */
@Composable
fun SplashOverlay(onExitStart: () -> Unit, onDone: () -> Unit) {
    val p = Camu.colors
    val context = LocalContext.current
    val reduceMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val letters = remember { WORD.map { Animatable(0f) } }
    val glint = remember { Animatable(-0.6f) }
    val exit = remember { Animatable(0f) }
    val maxBlur = with(LocalDensity.current) { 18.dp.toPx() }
    val rise = with(LocalDensity.current) { 14.dp.toPx() }

    LaunchedEffect(Unit) {
        if (reduceMotion) {
            letters.forEach { it.snapTo(1f) }
            delay(350); onExitStart(); exit.animateTo(1f, tween(200)); onDone(); return@LaunchedEffect
        }
        delay(120) // let the first frame settle so the system splash hands off cleanly
        coroutineScope {
            letters.forEachIndexed { i, a ->
                launch {
                    delay(i * LETTER_GAP_MS)
                    a.animateTo(1f, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 90f))
                }
            }
            // The glint starts as the last letter is nearly sharp.
            launch {
                delay((WORD.length - 1) * LETTER_GAP_MS + 380)
                glint.animateTo(1.6f, tween(820, easing = CubicBezierEasing(0.45f, 0f, 0.2f, 1f)))
            }
        }
        delay(120)
        onExitStart()
        exit.animateTo(1f, tween(480, easing = CubicBezierEasing(0.3f, 0f, 0.2f, 1f)))
        onDone()
    }

    val density = LocalDensity.current
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = 1f - exit.value }
            .background(p.canvas),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy((-1).dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .graphicsLayer {
                    val s = 1f + 0.06f * exit.value
                    scaleX = s; scaleY = s
                    // Offscreen so the glint only lights the letters, not the background.
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithContent {
                    drawContent()
                    val g = glint.value
                    if (g > -0.6f && g < 1.6f) {
                        val w = size.width; val h = size.height
                        val cx = w * g
                        val band = w * 0.22f
                        drawRect(
                            brush = Brush.linearGradient(
                                0f to Color.Transparent,
                                0.5f to Color.White.copy(alpha = if (p.dark) 0.75f else 0.9f),
                                1f to Color.Transparent,
                                // Tilted ~20°, like light catching a polished edge.
                                start = Offset(cx - band, h * 0.15f),
                                end = Offset(cx + band, h * 0.85f - band * 0.35f),
                            ),
                            blendMode = BlendMode.SrcAtop,
                        )
                    }
                },
        ) {
            WORD.forEachIndexed { i, ch ->
                val a = letters[i]
                Text(
                    ch.toString(),
                    style = Camu.type.hero.copy(fontSize = 78.sp, lineHeight = 84.sp, letterSpacing = 0.sp),
                    color = p.ink,
                    modifier = Modifier
                        .graphicsLayer {
                            val v = a.value
                            alpha = v.coerceIn(0f, 1f)
                            translationY = (1f - v) * rise
                        }
                        .blur(with(density) { ((1f - a.value) * maxBlur).coerceAtLeast(0f).toDp() }, BlurredEdgeTreatment.Unbounded),
                )
            }
        }
    }
}

