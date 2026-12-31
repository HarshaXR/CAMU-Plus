package app.camuplus.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.camuplus.ui.components.AmbientField
import app.camuplus.ui.components.Capsule
import app.camuplus.ui.components.pressScale
import app.camuplus.ui.components.rememberHaptics
import app.camuplus.ui.theme.Camu
import app.camuplus.ui.theme.CamuTheme
import app.camuplus.ui.theme.DisplayHeavy

private const val PLAY_URL = "https://play.google.com/store/apps/details?id=app.campusplus"
private const val LEARN_URL = "https://camuplus.vercel.app"

/**
 * The final Camu+ build (0.9.9). Camu+ has become Campus+ on the Play Store, so this screen replaces
 * the whole app: a wordmark announcing the rename, a Play Store button, and a Learn more link.
 */
@Composable
fun MigrationScreen() {
    CamuTheme {
        val p = Camu.colors
        val uri = LocalUriHandler.current
        Box(Modifier.fillMaxSize()) {
            AmbientField()
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(0.dp).weight(1f))

                Text("CAMU+ is now", style = Camu.type.heading, color = p.inkSoft, textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                Text(
                    "CAMPUS+",
                    style = Camu.type.hero.copy(fontFamily = DisplayHeavy, fontSize = 60.sp, lineHeight = 60.sp, letterSpacing = 0.01.em),
                    color = p.ink, textAlign = TextAlign.Center, maxLines = 1,
                )
                Spacer(Modifier.height(20.dp))
                Text(
                    "Camu+ has a new name and a new home. Everything you know — attendance, timetable, Auto Leave and more — is now Campus+ on the Google Play Store.",
                    style = Camu.type.body, color = p.inkSoft, textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(0.dp).weight(1f))

                PlayButton { uri.openUri(PLAY_URL) }
                Spacer(Modifier.height(14.dp))
                Text(
                    "Learn more",
                    style = Camu.type.bodyStrong, color = p.inkSoft, textAlign = TextAlign.Center,
                    modifier = Modifier
                        .clip(Capsule)
                        .clickable(
                            remember { MutableInteractionSource() }, indication = null, role = Role.Button,
                        ) { uri.openUri(LEARN_URL) }
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                )
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

/** The primary "Get it on Google Play" button: the app's ink pill with a Play triangle and label. */
@Composable
private fun PlayButton(onClick: () -> Unit) {
    val p = Camu.colors
    val haptics = rememberHaptics()
    val src = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .pressScale(src, 0.97f)
            .clip(Capsule)
            .background(p.ink)
            .clickable(src, indication = null, role = Role.Button) { haptics.tick(); onClick() },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayGlyph(p.canvas)
        Spacer(Modifier.size(12.dp))
        Text("Get it on Google Play", style = Camu.type.bodyStrong, color = p.canvas)
    }
}

/** A simple right-pointing Play triangle, drawn so no extra icon dependency is needed. */
@Composable
private fun PlayGlyph(color: Color) {
    Canvas(Modifier.size(18.dp)) {
        val w = size.width; val h = size.height
        val path = Path().apply {
            moveTo(w * 0.12f, h * 0.06f)
            lineTo(w * 0.94f, h * 0.5f)
            lineTo(w * 0.12f, h * 0.94f)
            close()
        }
        drawPath(path, color)
        // A faint seam, echoing the Play badge's split triangle.
        drawLine(color.copy(alpha = 0.35f), Offset(w * 0.12f, h * 0.06f), Offset(w * 0.12f, h * 0.94f), strokeWidth = size.minDimension * 0.06f)
    }
}
