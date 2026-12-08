package app.camuplus.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.camuplus.R
import app.camuplus.data.Margin
import app.camuplus.ui.theme.Camu
import app.camuplus.ui.theme.LocalBatterySaver
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

// ---------- Headers ----------

@Composable
fun ScreenHeader(title: String, slogan: String? = null, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Camu.type.title, color = Camu.colors.ink)
            if (slogan != null) {
                Spacer(Modifier.height(4.dp))
                Text(slogan, style = Camu.type.body, color = Camu.colors.inkSoft)
            }
        }
        trailing()
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, detail: String? = null) {
    Row(modifier.fillMaxWidth().padding(top = 18.dp, bottom = 10.dp, start = 4.dp, end = 4.dp), verticalAlignment = Alignment.Bottom) {
        Text(text, style = Camu.type.heading, color = Camu.colors.ink, modifier = Modifier.weight(1f))
        if (detail != null) Text(detail, style = Camu.type.caption, color = Camu.colors.inkSoft)
    }
}

// ---------- Buttons ----------

enum class ButtonKind { Primary, Glass, Danger }

/** Capsule button. [explanation] sits right under it and says what the button will do. */
@Composable
fun CamuButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Primary,
    enabled: Boolean = true,
    loading: Boolean = false,
    explanation: String? = null,
) {
    val p = Camu.colors
    val src = remember { MutableInteractionSource() }
    val haptics = rememberHaptics()
    val alpha by animateFloatAsState(if (enabled) 1f else 0.45f, calm(), label = "btnAlpha")
    Column(modifier) {
        val base = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .graphicsLayer { this.alpha = alpha }
            .pressScale(src, 0.97f)
            .clip(Capsule)
        val styled = when (kind) {
            ButtonKind.Primary -> base.background(p.ink)
            ButtonKind.Danger -> base.background(p.danger)
            ButtonKind.Glass -> base.glass(Capsule)
        }
        Box(
            styled.clickable(src, indication = null, enabled = enabled && !loading, role = Role.Button) {
                haptics.tick(); onClick()
            },
            contentAlignment = Alignment.Center,
        ) {
            val fg = when (kind) { ButtonKind.Primary -> p.canvas; ButtonKind.Danger -> Color.White; ButtonKind.Glass -> p.ink }
            if (loading) CircularProgressIndicator(Modifier.size(22.dp), color = fg, strokeWidth = 2.dp)
            else Text(text, style = Camu.type.bodyStrong, color = fg)
        }
        if (explanation != null) {
            Text(
                explanation, style = Camu.type.caption, color = p.inkSoft,
                modifier = Modifier.padding(top = 8.dp, start = 6.dp, end = 6.dp),
            )
        }
    }
}

// ---------- Toggle ----------

/** A setting with its explanation. The whole row is the touch target. */
@Composable
fun ToggleRow(title: String, explanation: String?, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val src = remember { MutableInteractionSource() }
    val haptics = rememberHaptics()
    Row(
        modifier
            .fillMaxWidth()
            .clip(InnerShape)
            .clickable(src, indication = null, role = Role.Switch) { haptics.toggle(!checked); onChange(!checked) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 16.dp)) {
            Text(title, style = Camu.type.bodyStrong, color = Camu.colors.ink)
            if (explanation != null) {
                Spacer(Modifier.height(3.dp))
                Text(explanation, style = Camu.type.caption, color = Camu.colors.inkSoft)
            }
        }
        GlassSwitch(checked, src)
    }
}

/**
 * Liquid-glass switch: a wide 62x28 track with a capsule knob. The thumb gets a restrained glass
 * glint while pressed or moving, with a small velocity stretch before it settles back.
 */
@Composable
fun GlassSwitch(checked: Boolean, src: MutableInteractionSource) {
    val p = Camu.colors
    val saver = LocalBatterySaver.current
    val trackWidth = 62.dp
    val trackHeight = 28.dp
    val thumbWidth = 38.dp
    val thumbHeight = 24.dp
    val inset = 2.dp
    val pressed by src.collectIsPressedAsState()
    val track by animateColorAsState(if (checked) p.good else p.inkFaint, calm(), label = "track")
    // 0 = off, 1 = on. An Animatable rather than animate*AsState so the velocity can drive the stretch.
    val pos = remember { Animatable(if (checked) 1f else 0f) }
    LaunchedEffect(checked) {
        pos.animateTo(if (checked) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow))
    }
    // Low damping so the lens overshoots slightly as it settles back into the solid knob.
    val lens by animateFloatAsState(
        when {
            pressed -> 1f
            pos.isRunning -> 0.45f
            else -> 0f
        },
        spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium),
        label = "knobLens",
    )
    val glass = if (saver) 0f else lens.coerceIn(0f, 1f)
    // Keep the thumb just slightly proud of the track while pressed.
    Box(
        Modifier
            .width(trackWidth)
            .height(trackHeight)
            .background(track, Capsule)
            .border(1.dp, rimBrush(p), Capsule),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset { IntOffset((inset.toPx() + pos.value * (trackWidth - thumbWidth - inset * 2).toPx()).roundToInt(), 0) }
                .width(thumbWidth)
                .height(thumbHeight)
                // Squash & stretch: wider and flatter the faster it moves, pivoting on the trailing
                // side so the stretch leads in the direction of travel.
                .graphicsLayer {
                    val v = pos.velocity
                    val s = (abs(v) / 7f).coerceIn(0f, 1f) * (1f - 0.5f * lens.coerceIn(0f, 1f))
                    scaleX = 1f + 0.16f * s
                    scaleY = 1f - 0.05f * s
                    transformOrigin = TransformOrigin(0.5f - 0.5f * sign(v) * s, 0.5f)
                }
                .graphicsLayer {
                    scaleX = 1f + 0.12f * lens
                    scaleY = 1f + 0.16f * lens
                    // The shadow would darken through a clear lens, so it fades with the glass.
                    shadowElevation = (2.5f * (1f - glass)).dp.toPx()
                    shape = Capsule
                    clip = true
                }
                .background(Color.White.copy(alpha = 1f - 0.35f * glass))
                .drawBehind {
                    if (glass > 0f) {
                        // Inner specular highlight, up and to the left like light from above.
                        drawRect(
                            Brush.radialGradient(
                                listOf(Color.White.copy(alpha = 0.28f * glass), Color.Transparent),
                                center = Offset(size.width * 0.32f, size.height * 0.22f),
                                radius = size.width * 0.42f,
                            )
                        )
                    }
                }
                .border(
                    1.dp,
                    Brush.linearGradient(
                        0f to Color.White.copy(alpha = 0.7f * glass),
                        0.55f to Color.Transparent,
                        1f to Color.White.copy(alpha = 0.22f * glass),
                    ),
                    Capsule,
                )
        )
    }
}

// ---------- Meter ----------

/** A bar from 0–100% with a tick on the 75% line. The fill takes the status color. */
@Composable
fun Meter(percent: Double, modifier: Modifier = Modifier, height: androidx.compose.ui.unit.Dp = 10.dp) {
    val p = Camu.colors
    val fraction by animateFloatAsState((percent / 100.0).toFloat().coerceIn(0f, 1f), calm(), label = "meter")
    val color = statusColor(percent)
    Canvas(modifier.fillMaxWidth().height(height + 8.dp)) {
        val h = height.toPx()
        val top = (size.height - h) / 2
        val r = CornerRadius(h / 2)
        drawRoundRect(p.inkFaint, Offset(0f, top), Size(size.width, h), r)
        drawRoundRect(color, Offset(0f, top), Size((size.width * fraction).coerceAtLeast(h), h), r)
        val tx = size.width * 0.75f
        drawLine(p.ink.copy(alpha = 0.75f), Offset(tx, 0f), Offset(tx, size.height), strokeWidth = 2.dp.toPx())
    }
}

@Composable
fun statusColor(percent: Double): Color {
    val p = Camu.colors
    return when {
        percent >= 80 -> p.good
        percent >= 75 -> p.warn
        else -> p.bad
    }
}

/** "Attend 4 more" / "Can miss 2" in plain words. */
fun Margin.short(): String = when (this) {
    is Margin.Need -> "Attend ${classes} more"
    is Margin.CanMiss -> if (classes == 0) "Can't miss any" else "Can miss $classes"
}

fun Margin.sentence(): String = when (this) {
    is Margin.Need -> "Attend the next ${classes} ${if (classes == 1) "class" else "classes"} in a row to reach 75%."
    is Margin.CanMiss -> if (classes == 0) "You're right on the line. Missing the next class drops you below 75%."
    else "You can miss $classes ${if (classes == 1) "class" else "classes"} and still stay at 75% or above."
}

// ---------- Chip ----------

@Composable
fun StatusChip(text: String, color: Color, modifier: Modifier = Modifier) {
    Box(modifier.clip(Capsule).background(color.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
        Text(text, style = Camu.type.caption, color = color)
    }
}

// ---------- Pro badge ----------

// Body only ships up to 700; the badge uses the 800 cut.
@OptIn(ExperimentalTextApi::class)
private val ProBadgeFont = FontFamily(
    Font(
        R.font.allo,
        weight = FontWeight(800),
        variationSettings = FontVariation.Settings(
            FontVariation.weight(800),
            FontVariation.Setting("opsz", 14f),
            FontVariation.Setting("ROND", 24f),
        ),
    ),
)

private val ProBadgeShape = RoundedCornerShape(5.dp)

/** Small inverted "PRO" tag for CAMU+ Pro features. */
@Composable
fun ProBadge(modifier: Modifier = Modifier) {
    val p = Camu.colors
    Box(
        modifier
            .height(18.dp)
            .clip(ProBadgeShape)
            .background(p.ink)
            .padding(horizontal = 6.dp)
            .clearAndSetSemantics { contentDescription = "Pro" },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "PRO",
            style = TextStyle(
                fontFamily = ProBadgeFont,
                fontWeight = FontWeight(800),
                fontSize = 11.sp,
                lineHeight = 11.sp,
                letterSpacing = 0.06.em,
            ),
            color = p.canvas,
        )
    }
}

// ---------- Field ----------

@Composable
fun GlassField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    password: Boolean = false,
    keyboard: KeyboardType = KeyboardType.Text,
    placeholder: String? = null,
    capitalize: Boolean = false,
) {
    val p = Camu.colors
    Column(modifier) {
        Text(label, style = Camu.type.caption, color = p.inkSoft, modifier = Modifier.padding(start = 6.dp, bottom = 6.dp))
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true,
            textStyle = Camu.type.body.copy(color = p.ink),
            cursorBrush = SolidColor(p.ink),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(
                keyboardType = if (password) KeyboardType.Password else keyboard,
                capitalization = if (capitalize) androidx.compose.ui.text.input.KeyboardCapitalization.Characters else androidx.compose.ui.text.input.KeyboardCapitalization.None,
                autoCorrectEnabled = !capitalize,
            ),
            modifier = Modifier.fillMaxWidth().glass(InnerShape).padding(horizontal = 16.dp, vertical = 15.dp),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty() && placeholder != null) Text(placeholder, style = Camu.type.body, color = p.inkSoft)
                    inner()
                }
            },
        )
    }
}

// ---------- Pull to refresh ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassPullIndicator(state: PullToRefreshState, refreshing: Boolean, modifier: Modifier = Modifier) {
    val p = Camu.colors
    val f = if (refreshing) 1f else state.distanceFraction.coerceIn(0f, 1.2f)
    Box(
        modifier
            .graphicsLayer {
                alpha = (f * 1.4f).coerceIn(0f, 1f)
                val s = 0.6f + 0.4f * f.coerceAtMost(1f)
                scaleX = s; scaleY = s
                translationY = (f * 56.dp.toPx()) - 20.dp.toPx()
            }
            .size(40.dp)
            .glass(Capsule),
        contentAlignment = Alignment.Center,
    ) {
        if (refreshing) CircularProgressIndicator(Modifier.size(20.dp), color = p.ink, strokeWidth = 2.dp)
        else CircularProgressIndicator(
            progress = { f.coerceAtMost(1f) }, modifier = Modifier.size(20.dp), color = p.ink,
            strokeWidth = 2.dp, trackColor = Color.Transparent,
        )
    }
}

@Composable
fun Gap(h: Int) = Spacer(Modifier.height(h.dp))

@Composable
fun RowGap(w: Int) = Spacer(Modifier.width(w.dp))

