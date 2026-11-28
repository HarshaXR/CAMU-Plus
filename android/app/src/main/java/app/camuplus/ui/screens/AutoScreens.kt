package app.camuplus.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.camuplus.ui.AppViewModel
import app.camuplus.ui.components.AutoVideo
import app.camuplus.ui.components.ButtonKind
import app.camuplus.ui.components.CamuButton
import app.camuplus.ui.components.Capsule
import app.camuplus.ui.components.Gap
import app.camuplus.ui.components.GlassField
import app.camuplus.ui.components.GlassCard
import app.camuplus.ui.components.StaggerHost
import app.camuplus.ui.components.StatusChip
import app.camuplus.ui.components.enter
import app.camuplus.ui.components.pressScale
import app.camuplus.ui.theme.Camu
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

/** Opens the full-screen Auto Approve page. Provided by the root. */
val LocalOpenAutoApprove = compositionLocalOf<() -> Unit> { {} }

private val VideoShape = RoundedCornerShape(30.dp)
private const val VideoAspect = 16f / 9f

/** The Apple-style hero for Auto Leave / Auto Approve: the demo clip, a BETA tag, a title and copy. */
@Composable
fun AutoHero(title: String, body: String, modifier: Modifier = Modifier) {
    val p = Camu.colors
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        AutoVideo(Modifier.fillMaxWidth().aspectRatio(VideoAspect), VideoShape)
        Gap(18)
        StatusChip("BETA", p.inkSoft)
        Gap(14)
        Text(
            title,
            style = Camu.type.title.copy(fontSize = 40.sp, lineHeight = 43.sp, letterSpacing = (-0.03).em()),
            color = p.ink, textAlign = TextAlign.Center,
        )
        Gap(14)
        Text(body, style = Camu.type.body, color = p.inkSoft, textAlign = TextAlign.Center)
    }
}

private fun Double.em() = androidx.compose.ui.unit.TextUnit(this.toFloat(), androidx.compose.ui.unit.TextUnitType.Em)

@Composable
private fun AutoApproveHero(title: String, body: String, modifier: Modifier = Modifier) {
    val p = Camu.colors
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        AutoApprovalPreview()
        Gap(18)
        StatusChip("BETA", p.inkSoft)
        Gap(14)
        Text(
            title,
            style = Camu.type.title.copy(fontSize = 40.sp, lineHeight = 43.sp, letterSpacing = (-0.03).em()),
            color = p.ink, textAlign = TextAlign.Center,
        )
        Gap(14)
        Text(body, style = Camu.type.body, color = p.inkSoft, textAlign = TextAlign.Center)
    }
}

@Composable
private fun AutoApprovalPreview() {
    val p = Camu.colors
    var approved by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1800)
            approved = true
            delay(1800)
            approved = false
        }
    }
    GlassCard(Modifier.fillMaxWidth(), padding = 18.dp) {
        Crossfade(targetState = approved, label = "approvalPreview") { isApproved ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isApproved) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = p.good, modifier = Modifier.size(22.dp))
                } else {
                    CircularProgressIndicator(Modifier.size(20.dp), color = p.inkSoft, strokeWidth = 2.dp)
                }
                Text(
                    if (isApproved) "Leave approved" else "Leave applied",
                    style = Camu.type.bodyStrong,
                    color = p.ink,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
        }
    }
}

/** The parent login form — linked state or the email/password fields. Used on the Auto Approve page. */
@Composable
fun ParentForm(vm: AppViewModel, modifier: Modifier = Modifier) {
    val p = Camu.colors
    val parentEmail by vm.parentEmail.collectAsStateWithLifecycle()
    val busy by vm.parentBusy.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(modifier.fillMaxWidth()) {
        if (parentEmail != null) {
            Text("Linked", style = Camu.type.bodyStrong, color = p.good)
            Text(parentEmail!!, style = Camu.type.body, color = p.ink, modifier = Modifier.padding(top = 2.dp))
            Text(
                "Your weekend gate passes are approved the moment you apply them.",
                style = Camu.type.caption, color = p.inkSoft, modifier = Modifier.padding(top = 6.dp),
            )
            CamuButton("Unlink parent account", { vm.unlinkParent() }, Modifier.padding(top = 16.dp), kind = ButtonKind.Danger)
        } else {
            GlassField(email, { email = it; error = null }, "Parent email", keyboard = KeyboardType.Email)
            Gap(12)
            GlassField(password, { password = it; error = null }, "Parent password", password = true)
            AnimatedVisibility(error != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                Text(error.orEmpty(), style = Camu.type.caption, color = p.bad, modifier = Modifier.padding(top = 8.dp, start = 4.dp))
            }
            CamuButton(
                "Link parent account",
                onClick = { scope.launch { error = vm.linkParent(email, password); if (error == null) { email = ""; password = "" } } },
                modifier = Modifier.padding(top = 16.dp),
                enabled = email.isNotBlank() && password.isNotBlank(),
                loading = busy,
            )
        }
    }
}

/** Dedicated page reached from Settings or the Auto Leave setup menu. */
@Composable
fun AutoApprovePage(vm: AppViewModel, onBack: () -> Unit) {
    val p = Camu.colors
    Box(Modifier.fillMaxSize().background(p.canvas)) {
        StaggerHost("auto-approve") {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp),
            ) {
                Box(
                    Modifier.fillMaxWidth().padding(top = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val src = remember { MutableInteractionSource() }
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = p.ink,
                        modifier = Modifier.align(Alignment.CenterStart).size(28.dp).pressScale(src, 0.85f)
                            .clip(Capsule).clickable(src, indication = null, onClick = onBack),
                    )
                    Text(
                        "CAMU+", style = Camu.type.heading.copy(letterSpacing = 0.05.em()), color = p.ink,
                    )
                }
                Gap(10)
                AutoApproveHero(
                    title = "Meet\nAuto Approve",
                    body = "Link your parent's Camu account to have your weekend outings approved automatically when you apply — no waiting, no second device.",
                    modifier = Modifier.enter(0),
                )
                Gap(26)
                ParentForm(vm, Modifier.enter(1))
                Gap(30)
            }
        }
    }
}
