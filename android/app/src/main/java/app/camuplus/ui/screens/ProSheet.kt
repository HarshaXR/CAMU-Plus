package app.camuplus.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.camuplus.ui.AppViewModel
import app.camuplus.ui.components.CamuButton
import app.camuplus.ui.components.Capsule
import app.camuplus.ui.components.Gap
import app.camuplus.ui.components.ProBadge
import app.camuplus.ui.components.RootSheet
import app.camuplus.ui.components.pressScale
import app.camuplus.ui.components.rememberHaptics
import app.camuplus.ui.theme.Camu

private val WhatsAppGreen = Color(0xFF25D366)

/** What CAMU+ Pro unlocks and how to get it. Hosted by CamuRoot. */
@Composable
fun ProSheet(vm: AppViewModel, visible: Boolean, onClose: () -> Unit) {
    val p = Camu.colors
    val pro by vm.isDonator.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val openCoffee = LocalOpenCoffee.current
    val email = profile?.email.orEmpty()
    RootSheet(visible = visible, onClose = onClose, heightFraction = 0.85f) {
        ProBadge(Modifier.sheetStagger(0))
        Gap(8)
        Text("Introducing CAMU+ Pro", style = Camu.type.title, color = p.ink, modifier = Modifier.sheetStagger(1))
        Gap(14)
        Column(Modifier.sheetStagger(2), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "CAMU+ Pro unlocks App colors: lock Camu+ to a rich Red, Blue, Green, Purple, or the Vice City sunset theme, and a Pro badge at the top of the app.",
                style = Camu.type.body, color = p.inkSoft,
            )
            Text(
                "Camu+ stays free. Pro is a thank-you for helping keep it going.",
                style = Camu.type.body, color = p.inkSoft,
            )
        }
        Gap(18)
        if (pro) {
            Text(
                "You have CAMU+ Pro. Thank you ❤️",
                style = Camu.type.bodyStrong, color = p.ink, textAlign = TextAlign.Center,
                modifier = Modifier.sheetStagger(3).fillMaxWidth(),
            )
        } else {
            Column(Modifier.sheetStagger(3), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("How to get it", style = Camu.type.bodyStrong, color = p.ink)
                Text("1. Donate any amount above ₹49 using the button below.", style = Camu.type.body, color = p.inkSoft)
                Text("2. Send a screenshot of the payment on WhatsApp, with your Woxsen email.", style = Camu.type.body, color = p.inkSoft)
                Text("3. Pro unlocks on your account within a day.", style = Camu.type.body, color = p.inkSoft)
            }
            Gap(18)
            Column(Modifier.sheetStagger(4).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CamuButton("Donate", { onClose(); openCoffee() }, Modifier.fillMaxWidth())
                WhatsAppButton(email)
            }
        }
        Gap(16)
        Text(
            "Thank you for supporting Camu+ ❤️",
            style = Camu.type.caption, color = p.inkSoft, textAlign = TextAlign.Center,
            modifier = Modifier.sheetStagger(5).fillMaxWidth(),
        )
    }
}

@Composable
private fun WhatsAppButton(email: String) {
    val uri = LocalUriHandler.current
    val haptics = rememberHaptics()
    val src = remember { MutableInteractionSource() }
    Box(
        Modifier
            .fillMaxWidth()
            .height(54.dp)
            .pressScale(src, 0.97f)
            .clip(Capsule)
            .background(WhatsAppGreen)
            .clickable(src, indication = null, role = Role.Button) {
                haptics.tick()
                val text = "Hi! I donated for CAMU+ Pro. My Woxsen email: $email"
                uri.openUri("https://wa.me/919642774286?text=${Uri.encode(text)}")
            },
        contentAlignment = Alignment.Center,
    ) {
        Text("Send screenshot on WhatsApp", style = Camu.type.bodyStrong, color = Color.White)
    }
}
