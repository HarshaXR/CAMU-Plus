package app.camuplus.ui.screens

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.camuplus.ui.components.ButtonKind
import app.camuplus.ui.components.CamuButton
import app.camuplus.ui.components.CamuSheet
import app.camuplus.ui.components.Gap
import app.camuplus.ui.components.ProBadge
import app.camuplus.ui.components.SheetScope
import app.camuplus.ui.theme.Body
import app.camuplus.ui.theme.Camu
import app.camuplus.ui.theme.DisplayLarge

/** "Introducing CAMU+ Pro": shown once to signed-in non-donators. Drawn full-screen at the app root. */
@Composable
fun ProIntroSheet(visible: Boolean, onGetPro: () -> Unit, onClose: () -> Unit) {
    WhatsNewSheet(
        visible = visible,
        onClose = onClose,
        title = "Introducing CAMU+ Pro",
        paragraphs = listOf(
            "App colors lock Camu+ to a rich Red, Blue, Green, Graduation, or the Vice City sunset.",
            "Plus a Pro badge at the top of the app. Camu+ itself stays free.",
        ),
        primary = "Get Pro",
        onPrimary = onGetPro,
        secondary = "No thanks",
    )
}

/** Once per donator the server confirms: thanks, you have Pro, go try App colors. First donators get their own line. */
@Composable
fun DonatorThanksSheet(visible: Boolean, isFirstDonator: Boolean, onTryColors: () -> Unit, onClose: () -> Unit) {
    WhatsNewSheet(
        visible = visible,
        onClose = onClose,
        title = "Thank you for donating ❤️",
        paragraphs = listOf(
            if (isFirstDonator) "You supported Camu+ before Pro even existed, so it's yours. CAMU+ Pro is unlocked on your account."
            else "Your support keeps Camu+ going. CAMU+ Pro is now unlocked on your account.",
            "Try App colors: lock Camu+ to Red, Blue, Green, Graduation, or the Vice City sunset.",
        ),
        primary = "Try App colors",
        onPrimary = onTryColors,
        secondary = "Later",
    )
}

@Composable
private fun WhatsNewSheet(
    visible: Boolean,
    onClose: () -> Unit,
    title: String,
    paragraphs: List<String>,
    primary: String,
    onPrimary: () -> Unit,
    secondary: String,
) {
    val p = Camu.colors
    CamuSheet(visible, onClose, heightFraction = null) {
        Centered(0) { PhonePreview() }
        Gap(20)
        Centered(1) { ProBadge(Modifier) }
        Gap(10)
        Text(
            title,
            style = Camu.type.title.copy(fontSize = 30.sp, lineHeight = 36.sp),
            color = p.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.sheetStagger(2).fillMaxWidth(),
        )
        Gap(12)
        Column(Modifier.sheetStagger(3).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            paragraphs.forEach {
                Text(it, style = Camu.type.body, color = p.inkSoft, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }
        Gap(22)
        Column(Modifier.sheetStagger(4).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CamuButton(primary, onPrimary, Modifier.fillMaxWidth())
            CamuButton(secondary, onClose, Modifier.fillMaxWidth(), kind = ButtonKind.Glass)
        }
    }
}

@Composable
private fun SheetScope.Centered(index: Int, content: @Composable () -> Unit) {
    Box(Modifier.sheetStagger(index).fillMaxWidth(), contentAlignment = Alignment.Center) { content() }
}

// proPaletteBg / proPaletteCard keyframes (styles.css): stops at 0, 20, 40, 60, 80 and back at 100%.
private val PaletteBg = listOf(Color(0xFF2A0B0E), Color(0xFF0A1630), Color(0xFF0B2117), Color(0xFF1C0F33), Color(0xFF3A0F4E))
private val PaletteCard = listOf(Color(0xFF5A1A22), Color(0xFF1E3A70), Color(0xFF1E5A3E), Color(0xFF4A2C80), Color(0xFFC2367E))
private const val PALETTE_LOOP_MS = 12_000
// CSS `ease-in-out`, applied per keyframe segment.
private val CssEaseInOut = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)
private val FrameShape = RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp)
private val ScreenShape = RoundedCornerShape(topStart = 33.dp, topEnd = 33.dp)

/** Linear sRGB mix, as CSS animates colours (Compose's lerp works in Oklab). */
private fun mix(a: Color, b: Color, t: Float) = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
    alpha = 1f,
)

private fun paletteAt(stops: List<Color>, progress: Float): Color {
    val pos = progress.coerceIn(0f, 1f) * stops.size
    val i = pos.toInt().coerceAtMost(stops.size - 1)
    val t = CssEaseInOut.transform(pos - i)
    return mix(stops[i], stops[(i + 1) % stops.size], t)
}

/** The top half of a phone showing a tiny Camu+ Home whose colors drift through the Pro palettes. */
@Composable
private fun PhonePreview() {
    val context = LocalContext.current
    val reduceMotion = remember {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f) == 0f
    }
    val bg: Color
    val card: Color
    if (reduceMotion) {
        // The PWA's reduced-motion rule pins the Vice frame, not the first one.
        bg = PaletteBg.last()
        card = PaletteCard.last()
    } else {
        val loop = rememberInfiniteTransition(label = "proPalette")
        val progress by loop.animateFloat(
            0f, 1f, infiniteRepeatable(tween(PALETTE_LOOP_MS, easing = LinearEasing), RepeatMode.Restart), label = "proPaletteProgress",
        )
        bg = paletteAt(PaletteBg, progress)
        card = paletteAt(PaletteCard, progress)
    }

    Box(
        Modifier
            .clearAndSetSemantics { }
            .size(width = 210.dp, height = 190.dp)
            // Fades the bottom 30% out (mask-image: linear-gradient(#000 70%, transparent)).
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(Brush.verticalGradient(0.7f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
            }
            .clip(FrameShape)
            .background(Brush.verticalGradient(listOf(Color(0xFF2B2F36), Color(0xFF15181C))))
            .padding(start = 7.dp, top = 7.dp, end = 7.dp),
    ) {
        Box(Modifier.fillMaxSize().clip(ScreenShape).background(bg)) {
            Box(
                Modifier.align(Alignment.TopCenter).offset(y = 9.dp)
                    .size(width = 62.dp, height = 18.dp)
                    .clip(RoundedCornerShape(10.dp)).background(Color.Black),
            )
            Column(Modifier.fillMaxSize().padding(start = 14.dp, top = 34.dp, end = 14.dp)) {
                Box(Modifier.fillMaxWidth().height(20.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "CAMU+",
                        style = TextStyle(fontFamily = Body, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.06.em),
                        color = Color.White,
                    )
                    MiniProBadge(Modifier.align(Alignment.CenterEnd).padding(end = 12.dp))
                }
                Gap(10)
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(card)
                        .padding(start = 12.dp, top = 10.dp, end = 12.dp, bottom = 8.dp),
                ) {
                    Text(
                        "86%",
                        style = TextStyle(fontFamily = DisplayLarge, fontSize = 30.sp, lineHeight = 32.sp, letterSpacing = (-0.04).em),
                        color = Color.White,
                    )
                    Sparkline(Modifier.fillMaxWidth().height(34.dp))
                }
                Gap(8)
                Box(Modifier.fillMaxWidth().height(22.dp).clip(RoundedCornerShape(10.dp)).background(card))
                Gap(8)
                Box(Modifier.fillMaxWidth(0.72f).height(22.dp).clip(RoundedCornerShape(10.dp)).background(card))
            }
        }
    }
}

/** The preview's PRO badge: white on any palette, scaled to the tiny header. */
@Composable
private fun MiniProBadge(modifier: Modifier = Modifier) {
    Box(
        modifier.height(13.dp).clip(RoundedCornerShape(4.dp)).background(Color.White).padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "PRO",
            style = TextStyle(fontFamily = Body, fontSize = 8.sp, lineHeight = 8.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.06.em),
            color = Color(0xFF111111),
        )
    }
}

/** SVG path "M0 26 C20 24 25 18 40 19 S65 10 80 12 S105 5 120 4" in a 120×34 box, stretched to fit. */
@Composable
private fun Sparkline(modifier: Modifier) {
    Canvas(modifier) {
        val sx = size.width / 120f
        val sy = size.height / 34f
        val path = Path().apply {
            moveTo(0f, 26f * sy)
            cubicTo(20f * sx, 24f * sy, 25f * sx, 18f * sy, 40f * sx, 19f * sy)
            cubicTo(55f * sx, 20f * sy, 65f * sx, 10f * sy, 80f * sx, 12f * sy)
            cubicTo(95f * sx, 14f * sy, 105f * sx, 5f * sy, 120f * sx, 4f * sy)
        }
        drawPath(path, Color.White.copy(alpha = 0.9f), style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
    }
}
