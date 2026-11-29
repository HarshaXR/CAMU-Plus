package app.camuplus.ui.screens

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.camuplus.ui.components.ButtonKind
import app.camuplus.ui.components.CamuButton
import app.camuplus.ui.components.Gap
import app.camuplus.ui.components.RootSheet
import app.camuplus.ui.theme.Camu
import kotlinx.coroutines.delay

private const val PREFS = "review_prompt"
private const val KEY_OPENS = "opens"
private const val KEY_DONE = "submittedOrNever"
private const val KEY_LAST_SHOWN = "lastShown"
private const val FIRST_ASK = 6
private const val EVERY = 25
private const val MIN_GAP_MS = 7L * 24 * 60 * 60 * 1000
private const val LAUNCH_DELAY_MS = 4_000L

/** Counts app opens and, now and then, asks for a review. Also hosts the [FeedbackSheet] it leads to. */
@Composable
fun ReviewPromptHost() {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    var showPrompt by rememberSaveable { mutableStateOf(false) }
    var showFeedback by rememberSaveable { mutableStateOf(false) }
    // Survives rotation so a config change doesn't count as another open.
    var counted by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (counted) return@LaunchedEffect
        counted = true
        val opens = prefs.getInt(KEY_OPENS, 0) + 1
        prefs.edit().putInt(KEY_OPENS, opens).apply()
        if (prefs.getBoolean(KEY_DONE, false)) return@LaunchedEffect
        val due = opens == FIRST_ASK || (opens > FIRST_ASK && (opens - FIRST_ASK) % EVERY == 0)
        if (!due) return@LaunchedEffect
        if (System.currentTimeMillis() - prefs.getLong(KEY_LAST_SHOWN, 0L) < MIN_GAP_MS) return@LaunchedEffect
        delay(LAUNCH_DELAY_MS)
        prefs.edit().putLong(KEY_LAST_SHOWN, System.currentTimeMillis()).apply()
        showPrompt = true
    }

    val p = Camu.colors
    RootSheet(showPrompt, onClose = { showPrompt = false }) {
        Text(
            "Enjoying Camu+?",
            style = Camu.type.title,
            color = p.ink,
            modifier = Modifier.sheetStagger(0),
        )
        Gap(8)
        Text(
            "A quick review helps me make it better for everyone. It takes a minute.",
            style = Camu.type.body,
            color = p.inkSoft,
            modifier = Modifier.sheetStagger(1),
        )
        Gap(22)
        Column(Modifier.sheetStagger(2), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CamuButton(
                "Leave a review",
                onClick = {
                    prefs.edit().putBoolean(KEY_DONE, true).apply()
                    showPrompt = false
                    showFeedback = true
                },
            )
            CamuButton("Maybe later", onClick = { showPrompt = false }, kind = ButtonKind.Glass)
        }
        Gap(6)
        Box(Modifier.sheetStagger(3).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val src = remember { MutableInteractionSource() }
            Text(
                "Don't ask again",
                style = Camu.type.caption,
                color = p.inkSoft,
                modifier = Modifier
                    .clickable(src, indication = null, role = Role.Button) {
                        prefs.edit().putBoolean(KEY_DONE, true).apply()
                        showPrompt = false
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
    }

    FeedbackSheet(showFeedback, onClose = { showFeedback = false })
}
