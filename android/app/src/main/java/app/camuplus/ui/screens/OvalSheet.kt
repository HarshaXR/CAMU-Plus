package app.camuplus.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.camuplus.data.Diet
import app.camuplus.data.OvalMenu
import app.camuplus.data.OvalStatus
import app.camuplus.data.isToday
import app.camuplus.ui.AppViewModel
import app.camuplus.ui.components.Capsule
import app.camuplus.ui.components.Gap
import app.camuplus.ui.components.RootSheet
import app.camuplus.ui.components.rememberHaptics
import app.camuplus.ui.theme.Camu
import java.time.ZoneId
import java.time.ZonedDateTime

private enum class Meal(val label: String) { Breakfast("Breakfast"), Lunch("Lunch"), Dinner("Dinner") }

/** The meal on now or next, by the clock in India. */
private fun currentMeal(): Meal {
    val t = ZonedDateTime.now(ZoneId.of("Asia/Kolkata"))
    val m = t.hour * 60 + t.minute
    return when {
        m < 9 * 60 + 45 -> Meal.Breakfast
        m < 14 * 60 + 45 -> Meal.Lunch
        else -> Meal.Dinner
    }
}

private fun OvalMenu.meal(m: Meal) = when (m) {
    Meal.Breakfast -> breakfast
    Meal.Lunch -> lunch
    Meal.Dinner -> dinner
}

/** Today's Oval (mess) menu, opened from the Home tile. */
@Composable
fun OvalSheet(vm: AppViewModel, visible: Boolean, onClose: () -> Unit) {
    val menu by vm.oval.collectAsStateWithLifecycle()
    val status by vm.ovalStatus.collectAsStateWithLifecycle()
    val haptics = rememberHaptics()
    var meal by remember { mutableStateOf(currentMeal()) }
    LaunchedEffect(visible) { if (visible) meal = currentMeal() }

    RootSheet(visible = visible, onClose = onClose, heightFraction = 0.9f) {
        val p = Camu.colors
        // Only today's menu is shown; an older saved or published one never stands in for it.
        val m = menu?.takeIf { it.isToday() }
        val sub = m?.let { date(it.date)?.let(::fmtDayLong) } ?: ""

        Text("Today's Oval Menu", style = Camu.type.title, color = p.ink, modifier = Modifier.sheetStagger(0))
        if (sub.isNotEmpty()) {
            Text(sub, style = Camu.type.caption, color = p.inkSoft, modifier = Modifier.sheetStagger(0).padding(top = 4.dp))
        }
        Gap(18)

        if (m == null) {
            if (status != OvalStatus.Loading) {
                Text(
                    "Menu has not been updated, yet.",
                    style = Camu.type.body, color = p.inkSoft,
                    modifier = Modifier.sheetStagger(1).fillMaxWidth().padding(vertical = 48.dp),
                    textAlign = TextAlign.Center,
                )
            } else {
                Column(
                    Modifier.sheetStagger(1).fillMaxWidth().padding(vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(Modifier.size(26.dp), color = p.inkSoft, strokeWidth = 2.dp)
                    Text("Fetching today's menu…", style = Camu.type.caption, color = p.inkSoft)
                }
            }
        } else {
            MealPicker(meal, Modifier.sheetStagger(1)) { if (it != meal) { haptics.tick(); meal = it } }
            val current = m.meal(meal)
            if (current.time.isNotBlank()) {
                Row(
                    Modifier.sheetStagger(2).fillMaxWidth().padding(top = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, tint = p.inkSoft, modifier = Modifier.size(14.dp))
                    Text(current.time, style = Camu.type.label, color = p.inkSoft, modifier = Modifier.padding(start = 6.dp))
                }
            }
            key(meal) {
                Column(Modifier.sheetStagger(3)) {
                    if (current.groups.isEmpty()) {
                        Text(
                            "The menu for this meal isn't up yet.",
                            style = Camu.type.body, color = p.inkSoft, modifier = Modifier.padding(top = 24.dp),
                        )
                    } else current.groups.forEach { g ->
                        Text(g.title, style = Camu.type.heading, color = p.ink, modifier = Modifier.padding(top = 22.dp, bottom = 8.dp))
                        g.items.forEachIndexed { i, item ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (item.diets.isNotEmpty()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        item.diets.distinct().forEach { DietMark(it) }
                                    }
                                }
                                Text(item.dish, style = Camu.type.body, color = p.ink, modifier = Modifier.weight(1f))
                                if (item.jain) JainPill()
                            }
                            if (i < g.items.lastIndex) Box(Modifier.fillMaxWidth().height(0.5.dp).background(p.inkFaint))
                        }
                    }
                }
            }
        }

        Gap(24)
        Text(
            "The Oval can change dishes at any time.",
            style = Camu.type.caption, color = p.inkSoft, modifier = Modifier.sheetStagger(4),
        )
    }
}

/** iOS-style three-way segmented control with a sliding thumb. */
@Composable
private fun MealPicker(current: Meal, modifier: Modifier, onSelect: (Meal) -> Unit) {
    val p = Camu.colors
    BoxWithConstraints(
        modifier.fillMaxWidth().clip(Capsule).background(p.inkFaint.copy(alpha = p.inkFaint.alpha * 0.5f)).padding(3.dp),
    ) {
        val segment = maxWidth / Meal.entries.size
        val x by animateDpAsState(segment * current.ordinal, spring(stiffness = Spring.StiffnessMediumLow), label = "seg-thumb")
        Box(
            Modifier.offset(x = x).width(segment).height(34.dp)
                .shadow(2.dp, Capsule)
                .background(if (p.dark) Color.White.copy(alpha = 0.16f) else Color.White, Capsule),
        )
        Row(Modifier.fillMaxWidth()) {
            Meal.entries.forEach { m ->
                val src = remember { MutableInteractionSource() }
                Box(
                    Modifier.weight(1f).height(34.dp).clip(Capsule)
                        .clickable(src, indication = null, role = Role.Tab) { onSelect(m) }
                        .semantics { selected = m == current },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        m.label, style = Camu.type.label, textAlign = TextAlign.Center,
                        color = if (m == current) p.ink else p.inkSoft,
                    )
                }
            }
        }
    }
}

private val VegGreen = Color(0xFF1A9B3C)
private val EggAmber = Color(0xFFE0A100)
private val NonVegRed = Color(0xFFA3361B)

/** FSSAI food mark: outlined square with a dot (veg, egg) or an upward triangle (non-veg). */
@Composable
private fun DietMark(diet: Diet) {
    val (color, label) = when (diet) {
        Diet.Veg -> VegGreen to "Vegetarian"
        Diet.Egg -> EggAmber to "Contains egg"
        Diet.NonVeg -> NonVegRed to "Non-vegetarian"
    }
    Canvas(Modifier.size(14.dp).semantics { contentDescription = label }) {
        val u = size.minDimension / 14f
        drawRoundRect(
            color, topLeft = Offset(0.75f * u, 0.75f * u), size = Size(12.5f * u, 12.5f * u),
            cornerRadius = CornerRadius(2f * u), style = Stroke(width = 1.5f * u),
        )
        if (diet == Diet.NonVeg) {
            drawPath(
                Path().apply { moveTo(7f * u, 3.6f * u); lineTo(10.2f * u, 9.6f * u); lineTo(3.8f * u, 9.6f * u); close() },
                color,
            )
        } else drawCircle(color, radius = 3f * u, center = Offset(7f * u, 7f * u))
    }
}

@Composable
private fun JainPill() {
    val p = Camu.colors
    Box(Modifier.clip(Capsule).background(p.good.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 2.dp)) {
        Text("Jain", color = p.good, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}
