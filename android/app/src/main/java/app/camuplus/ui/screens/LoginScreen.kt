package app.camuplus.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.camuplus.R
import app.camuplus.ui.AppViewModel
import app.camuplus.ui.components.ButtonKind
import app.camuplus.ui.components.CamuButton
import app.camuplus.ui.components.Capsule
import app.camuplus.ui.components.Gap
import app.camuplus.ui.components.GlassCard
import app.camuplus.ui.components.GlassField
import app.camuplus.ui.components.ToggleRow
import app.camuplus.ui.components.enter
import app.camuplus.ui.components.rememberHaptics
import app.camuplus.ui.theme.Camu
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(vm: AppViewModel) {
    val p = Camu.colors
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Gap(48)
        // Same mark as the app icon: the 75% ring on an ink disc.
        Image(
            painterResource(R.drawable.ic_mark), contentDescription = null,
            modifier = Modifier.size(84.dp).clip(Capsule).background(if (p.dark) p.glassFill else p.ink).enter(0),
        )
        Gap(18)
        Text("Camu+", style = Camu.type.hero.copy(fontSize = 64.sp, lineHeight = 64.sp), color = p.ink, modifier = Modifier.enter(1))
        Gap(6)
        Text("Camu, minus the clutter.", style = Camu.type.heading, color = p.inkSoft, modifier = Modifier.enter(2))
        Gap(28)

        GlassCard(Modifier.fillMaxWidth().enter(3)) {
            Column {
                GlassField(email, { email = it; error = null }, "Camu email", keyboard = KeyboardType.Email)
                Gap(14)
                GlassField(password, { password = it; error = null }, "Password", password = true)
                Gap(8)
                ToggleRow(
                    "Keep me signed in",
                    "Saves your password encrypted on this phone so Camu+ can sign back in when Camu's session ends.",
                    prefs.keepSignedIn,
                    { v -> vm.updatePrefs { it.copy(keepSignedIn = v) } },
                )
                AnimatedVisibility(error != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                    Text(error.orEmpty(), style = Camu.type.caption, color = p.bad, modifier = Modifier.padding(top = 8.dp, start = 4.dp))
                }
                Gap(14)
                CamuButton(
                    "Sign in",
                    onClick = {
                        busy = true
                        scope.launch {
                            error = vm.login(email, password)
                            if (error != null) haptics.reject()
                            busy = false
                        }
                    },
                    kind = ButtonKind.Primary,
                    enabled = email.isNotBlank() && password.isNotBlank(),
                    loading = busy,
                    explanation = "Signs in with your Camu account. Your password goes only to student.camu.in.",
                )
            }
        }
        Gap(48)
    }
}

