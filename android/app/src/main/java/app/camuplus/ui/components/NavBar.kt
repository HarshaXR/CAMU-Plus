package app.camuplus.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.camuplus.ui.theme.Camu
import dev.chrisbanes.haze.HazeState

data class NavItem(val label: String, val icon: ImageVector)

private val BarHeight = 66.dp
private val Inset = 6.dp

@Composable
fun GlassNavBar(
    items: List<NavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    haze: HazeState,
    modifier: Modifier = Modifier,
) {
    val p = Camu.colors
    val haptics = rememberHaptics()
    // Remember which way we're travelling so the leading edge can move first.
    // (Plain holder, not state: it must not trigger recomposition.)
    val last = remember { IntArray(2) { selected } } // [previous, direction]
    if (selected != last[0]) { last[1] = if (selected > last[0]) 1 else -1; last[0] = selected }
    val movingRight = last[1] >= 0

    BoxWithConstraints(modifier.fillMaxWidth().height(BarHeight).liquidGlass(haze)) {
        val slot = (maxWidth - Inset * 2) / items.size
        val lead = spring<androidx.compose.ui.unit.Dp>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 900f)
        val trail = spring<androidx.compose.ui.unit.Dp>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 320f)
        val targetL = Inset + slot * selected
        val targetR = targetL + slot
        val left by animateDpAsState(targetL, if (movingRight) trail else lead, label = "navL")
        val right by animateDpAsState(targetR, if (movingRight) lead else trail, label = "navR")

        // The lens: a brighter pocket of glass under the selected tab.
        Box(
            Modifier
                .offset(x = left)
                .padding(vertical = Inset)
                .width((right - left).coerceAtLeast(slot * 0.6f))
                .fillMaxHeight()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            if (p.dark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.78f),
                            if (p.dark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.5f),
                        )
                    ),
                    Capsule,
                )
                .border(1.dp, rimBrush(p), Capsule)
        )

        Row(Modifier.fillMaxSize().padding(horizontal = Inset), horizontalArrangement = Arrangement.Start) {
            items.forEachIndexed { i, item ->
                val src = remember { MutableInteractionSource() }
                val active = i == selected
                val tint by animateColorAsState(if (active) p.ink else p.inkSoft, calm(), label = "tint")
                Column(
                    Modifier
                        .width(slot)
                        .fillMaxHeight()
                        .pressScale(src, 0.9f)
                        .clickable(src, indication = null, role = Role.Tab) {
                            if (i != selected) { haptics.tick(); onSelect(i) }
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(item.icon, contentDescription = null, tint = tint, modifier = Modifier.size(23.dp))
                    Spacer(Modifier.height(3.dp))
                    Text(
                        item.label, color = tint, textAlign = TextAlign.Center, maxLines = 1,
                        style = Camu.type.caption.copy(fontSize = 11.sp, lineHeight = 13.sp),
                    )
                }
            }
        }
    }
}
