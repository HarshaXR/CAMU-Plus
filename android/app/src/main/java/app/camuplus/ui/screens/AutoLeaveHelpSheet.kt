package app.camuplus.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.camuplus.ui.components.AutoVideo
import app.camuplus.ui.components.Gap
import app.camuplus.ui.components.RootSheet
import app.camuplus.ui.components.RowGap
import app.camuplus.ui.components.StatusChip
import app.camuplus.ui.theme.Camu

// Same values as the private VideoShape / VideoAspect in AutoScreens.kt.
private val HelpVideoShape = RoundedCornerShape(30.dp)
private const val HelpVideoAspect = 16f / 9f

/**
 * Explains Auto Leave in a large iOS-style sheet. Drawn full-screen at the app root; the caller
 * hides the nav bar and handles system back.
 */
@Composable
fun AutoLeaveHelpSheet(visible: Boolean, onClose: () -> Unit) {
    val p = Camu.colors
    RootSheet(visible, onClose) {
        Text(
            "What is Auto Leave?",
            style = Camu.type.title,
            color = p.ink,
            modifier = Modifier.sheetStagger(0),
        )
        Gap(20)
        AutoVideo(
            Modifier.sheetStagger(1).fillMaxWidth().aspectRatio(HelpVideoAspect),
            HelpVideoShape,
        )
        Gap(22)
        Row(Modifier.sheetStagger(2), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Your outings, handled.",
                style = Camu.type.heading.copy(fontSize = 24.sp, lineHeight = 29.sp),
                color = p.ink,
                modifier = Modifier.weight(1f, fill = false),
            )
            RowGap(10)
            StatusChip("Beta", p.inkSoft)
        }
        Gap(12)
        Column(Modifier.sheetStagger(3), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Body("Auto Leave applies your outing gate passes for the week, so you don't have to. One tap sends them all. Or let it run on its own the moment outing opens.")
            Body("It's in beta, so a few things may change as it gets better. Camu is still the source of truth, and what it shows is what counts.")
        }
        Gap(26)
        Section(
            "Auto approval",
            listOf(
                "With a parent account linked, each pass is approved the moment it's sent. Nothing to wait on, and no second phone to borrow.",
                "Turn on Automatic approval, then add a parent login in Profile.",
            ),
            Modifier.sheetStagger(4),
        )
        Gap(26)
        Section(
            "Your days. Your times.",
            listOf(
                "Advanced auto leave options let you choose which days Auto Leave covers. For each one, set when you head out and when you're back with a simple dial.",
            ),
            Modifier.sheetStagger(5),
        )
        Gap(30)
        Text(
            "Applying, approving, every day of your week. All with a single button.",
            style = Camu.type.bodyStrong,
            color = p.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.sheetStagger(6).fillMaxWidth(),
        )
    }
}

@Composable
private fun Body(text: String) {
    Text(text, style = Camu.type.body, color = Camu.colors.inkSoft)
}

@Composable
private fun Section(title: String, paragraphs: List<String>, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = Camu.type.bodyStrong, color = Camu.colors.ink)
        paragraphs.forEach { Body(it) }
    }
}
