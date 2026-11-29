package app.camuplus.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.camuplus.ui.components.CamuSheet
import app.camuplus.ui.components.Gap
import app.camuplus.ui.theme.Camu

/**
 * Explains the 75% attendance rule in an iOS-style sheet. Drawn full-screen at the app root; the
 * caller hides the nav bar and handles system back.
 */
@Composable
fun AttendanceHelpSheet(visible: Boolean, onClose: () -> Unit) {
    val p = Camu.colors
    CamuSheet(visible, onClose, heightFraction = 0.8f) {
        Text(
            "Why 75% matters",
            style = Camu.type.title,
            color = p.ink,
            modifier = Modifier.sheetStagger(0),
        )
        Gap(18)
        Column(Modifier.sheetStagger(1)) {
            Text("75%", style = Camu.type.hero, color = p.ink)
            Text("in every subject", style = Camu.type.label, color = p.inkSoft)
        }
        Gap(22)
        Column(Modifier.sheetStagger(2), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Body("Woxsen University asks for at least 75% attendance in each subject. Not on average, but in every one of them.")
            Body("If a subject falls below it, you can't sit its end-semester examination. You're marked as detained, or not eligible, for that subject. So it's worth keeping an eye on early, while there's still time to catch up.")
        }
        Gap(26)
        Column(
            Modifier.sheetStagger(3).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("How Camu+ helps", style = Camu.type.bodyStrong, color = p.ink)
            Body("Each subject shows its percentage with a coloured bar, so you can see at a glance where you stand.")
            Body("It tells you how many classes you can safely miss, or how many you need to attend to get back to 75%.")
            Body("Your Home screen and the widget keep it in view, so nothing slips by.")
        }
        Gap(30)
        Text(
            "A few classes at a time is all it takes. You've got this.",
            style = Camu.type.bodyStrong,
            color = p.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.sheetStagger(4).fillMaxWidth(),
        )
    }
}

@Composable
private fun Body(text: String) {
    Text(text, style = Camu.type.body, color = Camu.colors.inkSoft)
}
