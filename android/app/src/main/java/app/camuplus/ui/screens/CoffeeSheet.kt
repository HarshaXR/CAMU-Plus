package app.camuplus.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.camuplus.R
import app.camuplus.ui.components.CamuSheet
import app.camuplus.ui.components.Gap
import app.camuplus.ui.theme.Camu

private val QrCardShape = RoundedCornerShape(20.dp)

/** "Buy me a coffee" sheet with the UPI QR. Drawn full-screen at the app root, like [AutoLeaveHelpSheet]. */
@Composable
fun CoffeeSheet(visible: Boolean, onClose: () -> Unit) {
    val p = Camu.colors
    CamuSheet(visible, onClose, heightFraction = 0.85f) {
        Text(
            "Buy me a coffee ☕",
            style = Camu.type.title,
            color = p.ink,
            modifier = Modifier.sheetStagger(0),
        )
        Gap(14)
        // White card in both themes so the code keeps its contrast and scans reliably.
        Box(Modifier.sheetStagger(1).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(Modifier.clip(QrCardShape).background(Color.White).padding(12.dp)) {
                Image(
                    painterResource(R.drawable.upi_qr),
                    contentDescription = "UPI QR code",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(150.dp),
                )
            }
        }
        Gap(10)
        Column(
            Modifier.sheetStagger(2).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text("Pay via UPI", style = Camu.type.bodyStrong, color = p.ink, textAlign = TextAlign.Center)
            Text("Scan with any UPI app", style = Camu.type.caption, color = p.inkSoft, textAlign = TextAlign.Center)
        }
        Gap(18)
        Column(Modifier.sheetStagger(3), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Camu+ is built and looked after by one student, in spare time, to make campus life a little easier. Attendance at a glance, your timetable, outings applied and approved in one tap.",
                style = Camu.type.body,
                color = p.inkSoft,
            )
            Text(
                "It's free, and it always will be. If it's saved you some time or a missed outing, a coffee keeps the late nights going and the updates coming.",
                style = Camu.type.body,
                color = p.inkSoft,
            )
        }
        Gap(16)
        Text(
            "Thank you for using Camu+ ❤️",
            style = Camu.type.bodyStrong,
            color = p.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.sheetStagger(4).fillMaxWidth(),
        )
    }
}
