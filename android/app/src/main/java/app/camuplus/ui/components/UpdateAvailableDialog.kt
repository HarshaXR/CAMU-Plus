package app.camuplus.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import app.camuplus.data.AppUpdate
import app.camuplus.ui.theme.Camu

@Composable
fun UpdateAvailableDialog(
    update: AppUpdate,
    onDownload: () -> Unit,
    onDismiss: () -> Unit,
) {
    val p = Camu.colors
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth(0.9f)
                .widthIn(max = 420.dp)
                .glass(CardShape, fill = p.glassFill)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier
                    .size(68.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF5475E8), Color(0xFF48BFA7))))
                    .semantics { contentDescription = "Update download" },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.size(32.dp)) {
                    val strokeWidth = size.minDimension * 0.09f
                    val centerX = size.width / 2f
                    drawLine(Color.White, Offset(centerX, size.height * 0.1f), Offset(centerX, size.height * 0.58f), strokeWidth, cap = StrokeCap.Round)
                    drawLine(Color.White, Offset(centerX, size.height * 0.58f), Offset(size.width * 0.28f, size.height * 0.4f), strokeWidth, cap = StrokeCap.Round)
                    drawLine(Color.White, Offset(centerX, size.height * 0.58f), Offset(size.width * 0.72f, size.height * 0.4f), strokeWidth, cap = StrokeCap.Round)
                    drawLine(Color.White, Offset(size.width * 0.22f, size.height * 0.83f), Offset(size.width * 0.78f, size.height * 0.83f), strokeWidth, cap = StrokeCap.Round)
                    drawLine(Color.White, Offset(size.width * 0.22f, size.height * 0.83f), Offset(size.width * 0.22f, size.height * 0.68f), strokeWidth, cap = StrokeCap.Round)
                    drawLine(Color.White, Offset(size.width * 0.78f, size.height * 0.83f), Offset(size.width * 0.78f, size.height * 0.68f), strokeWidth, cap = StrokeCap.Round)
                }
            }
            Text("Update available", style = Camu.type.label, color = p.inkSoft)
            Text("Camu+ ${update.version}", style = Camu.type.heading, color = p.ink, textAlign = TextAlign.Center)
            Text(update.notes, style = Camu.type.body, color = p.inkSoft, textAlign = TextAlign.Center)
            CamuButton(
                if (update.downloadUrl == update.pageUrl) "View release" else "Download",
                onDownload,
            )
            TextButton(onClick = onDismiss) {
                Text("Not now", style = Camu.type.bodyStrong, color = p.inkSoft)
            }
        }
    }
}
