package app.camuplus.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.camuplus.ui.AppViewModel
import app.camuplus.ui.components.Gap
import app.camuplus.ui.components.GlassCard
import app.camuplus.ui.components.RootSheet
import app.camuplus.ui.components.pressScale
import app.camuplus.ui.theme.Camu
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter

private val QrShape = RoundedCornerShape(24.dp)

/** The Woxsen roll number Camu sends at sign-in (its AplnNum field, shown as "Roll no." on Profile). */
fun rollNumber(profile: app.camuplus.data.Profile?): String? =
    profile?.stats?.firstOrNull { it.label == "Roll no." }?.value?.trim()?.uppercase()?.ifBlank { null }

/** Home's Library Pass: the roll number from Camu as a QR code on a white card; tap it for the full card. */
@Composable
fun LibraryPass(vm: AppViewModel, modifier: Modifier) {
    val p = Camu.colors
    val profile by vm.profile.collectAsStateWithLifecycle()
    val roll = rollNumber(profile)
    var viewing by remember { mutableStateOf(false) }

    if (roll == null) {
        GlassCard(modifier.fillMaxWidth(), padding = 18.dp) {
            Text(
                "Your library card appears here once Camu+ has your roll number. Pull down to sync.",
                style = Camu.type.caption, color = p.inkSoft,
            )
        }
        return
    }

    val src = remember { MutableInteractionSource() }
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .pressScale(src, 0.98f)
            .clip(QrShape)
            .background(Color.White)
            .clickable(src, indication = null, role = Role.Button) { viewing = true }
            .padding(28.dp)
            .semantics { contentDescription = "Library card QR code. Opens the card." },
        contentAlignment = Alignment.Center,
    ) {
        QrCode(roll, Modifier.fillMaxWidth().aspectRatio(1f))
    }

    RootSheet(visible = viewing, onClose = { viewing = false }, heightFraction = 0.9f) {
        Text("Library Card", style = Camu.type.title, color = p.ink, modifier = Modifier.sheetStagger(0))
        Gap(22)
        Column(Modifier.sheetStagger(1).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth(0.82f).aspectRatio(1f).clip(QrShape).background(Color.White).padding(22.dp)) {
                QrCode(roll, Modifier.fillMaxWidth().aspectRatio(1f))
            }
            Gap(18)
            val name = profile?.let { "${it.firstName} ${it.lastName}".trim() }.orEmpty()
            if (name.isNotBlank()) Text(name, style = Camu.type.heading, color = p.ink, textAlign = TextAlign.Center)
            Text(roll, style = Camu.type.body, color = p.inkSoft, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

/** A QR code whose content is exactly [text], drawn black on the surrounding (white) background. */
@Composable
fun QrCode(text: String, modifier: Modifier) {
    val matrix: BitMatrix = remember(text) {
        QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 0))
    }
    Canvas(modifier) {
        val n = matrix.width
        val cell = size.minDimension / n
        for (y in 0 until n) for (x in 0 until n) {
            if (matrix[x, y]) drawRect(Color.Black, Offset(x * cell, y * cell), Size(cell + 0.5f, cell + 0.5f))
        }
    }
}
