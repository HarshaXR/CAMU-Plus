package app.camuplus.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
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
import app.camuplus.data.AppUpdate
import app.camuplus.data.UpdateDownload
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import app.camuplus.ui.theme.Camu

@Composable
fun UpdateAvailableDialog(
    update: AppUpdate,
    download: UpdateDownload,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    onDismiss: () -> Unit,
) {
    val p = Camu.colors
    RootSheet(visible = true, onClose = onDismiss) {
        Box(
            Modifier
                .sheetStagger(0)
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
        Gap(16)
        Column(Modifier.sheetStagger(1)) {
            Text("Update available", style = Camu.type.label, color = p.inkSoft)
            Text("Camu+ ${update.version}", style = Camu.type.title, color = p.ink)
        }
        Gap(10)
        Text(update.notes, style = Camu.type.body, color = p.inkSoft, modifier = Modifier.sheetStagger(2))
        Gap(26)
        Column(
            Modifier.sheetStagger(3).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (download) {
                is UpdateDownload.Downloading -> {
                    val target = download.progress ?: 0f
                    val shown by animateFloatAsState(target, calm(), label = "updateProgress")
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(p.inkFaint)) {
                            Box(Modifier.fillMaxWidth(if (download.progress == null) 0.08f else shown).height(8.dp).clip(RoundedCornerShape(4.dp)).background(p.good))
                        }
                        Text(
                            download.progress?.let { "Downloading… ${(it * 100).toInt()}%" } ?: "Downloading…",
                            style = Camu.type.caption, color = p.inkSoft,
                        )
                    }
                }
                is UpdateDownload.Ready -> CamuButton("Install", onInstall, Modifier.fillMaxWidth())
                is UpdateDownload.Failed -> {
                    Text(download.why, style = Camu.type.caption, color = p.bad, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    CamuButton("Try again", onDownload, Modifier.fillMaxWidth())
                }
                UpdateDownload.Idle -> CamuButton(
                    if (update.downloadUrl == update.pageUrl) "View release" else "Download",
                    onDownload,
                    Modifier.fillMaxWidth(),
                )
            }
            CamuButton(
                if (download is UpdateDownload.Downloading) "Hide" else "Not now",
                onDismiss,
                Modifier.fillMaxWidth(),
                kind = ButtonKind.Glass,
            )
        }
    }
}
