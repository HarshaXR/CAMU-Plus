package app.camuplus.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.camuplus.ui.AppViewModel
import app.camuplus.ui.components.ButtonKind
import app.camuplus.ui.components.CamuButton
import app.camuplus.ui.components.Capsule
import app.camuplus.ui.components.Gap
import app.camuplus.ui.components.GlassCard
import app.camuplus.ui.components.GlassField
import app.camuplus.ui.components.ToggleRow
import app.camuplus.ui.components.calm
import app.camuplus.ui.components.enter
import app.camuplus.ui.components.pressScale
import app.camuplus.ui.components.rememberHaptics
import app.camuplus.ui.theme.Camu
import kotlinx.coroutines.launch

private enum class Step { Welcome, SignIn }

/** First-run flow: a welcome, then sign-in, then (handled by the root) a syncing screen. */
@Composable
fun OnboardingFlow(vm: AppViewModel) {
    var step by rememberSaveable { mutableStateOf(Step.Welcome) }
    var showPrivacy by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = step,
            modifier = Modifier.blur(if (showPrivacy) 14.dp else 0.dp),
            transitionSpec = {
                val forward = targetState == Step.SignIn
                val dir = if (forward) 1 else -1
                (slideInHorizontally(calm()) { it / 3 * dir } + fadeIn(calm()))
                    .togetherWith(slideOutHorizontally(calm()) { -it / 3 * dir } + fadeOut(calm()))
            },
            label = "onboard",
        ) { s ->
            when (s) {
                Step.Welcome -> Welcome { step = Step.SignIn }
                Step.SignIn -> SignIn(vm, onPrivacy = { showPrivacy = true })
            }
        }

        // Privacy sheet.
        AnimatedVisibility(showPrivacy, enter = fadeIn(calm()), exit = fadeOut(calm())) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))
                    .clickable(remember { MutableInteractionSource() }, indication = null) { showPrivacy = false },
                contentAlignment = Alignment.Center,
            ) {}
        }
        AnimatedVisibility(
            showPrivacy,
            enter = fadeIn(calm()) + scaleIn(calm(), 0.92f) + slideInHorizontally { 0 },
            exit = fadeOut(calm()) + scaleOut(calm(), 0.92f),
            modifier = Modifier.align(Alignment.Center),
        ) {
            PrivacySheet { showPrivacy = false }
        }
    }
}

@Composable
private fun Welcome(onStart: () -> Unit) {
    val p = Camu.colors
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 26.dp),
    ) {
        Gap(96)
        Text("CAMU+", style = Camu.type.heading.copy(fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = 0.05.em), color = p.ink, modifier = Modifier.enter(0))
        Spacer(Modifier.weight(0.5f))
        Text(
            "A new way to experience Camu",
            style = Camu.type.title.copy(fontSize = 46.sp, lineHeight = 50.sp, letterSpacing = (-0.03).em),
            color = p.ink, modifier = Modifier.enter(1),
        )
        Gap(14)
        Text(
            "Your attendance, timetable and leave — clean, quick, and built around the one number that matters.",
            style = Camu.type.body, color = p.inkSoft, modifier = Modifier.enter(2),
        )
        Spacer(Modifier.weight(1f))
        CamuButton("Get Started", onStart, Modifier.enter(3))
        Gap(20)
    }
}

@Composable
private fun SignIn(vm: AppViewModel, onPrivacy: () -> Unit) {
    val p = Camu.colors
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .statusBarsPadding().navigationBarsPadding().imePadding().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Gap(96)
        Text("CAMU+", style = Camu.type.heading.copy(fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = 0.05.em), color = p.ink, modifier = Modifier.enter(0))
        Spacer(Modifier.weight(1f))
        Text("Sign in", style = Camu.type.title, color = p.ink, modifier = Modifier.enter(1))
        Gap(4)
        Text("With your Camu account", style = Camu.type.body, color = p.inkSoft, modifier = Modifier.enter(2))
        Gap(22)

        GlassCard(Modifier.fillMaxWidth().enter(3)) {
            Column {
                GlassField(email, { email = it; error = null }, "Camu email", keyboard = KeyboardType.Email)
                Gap(14)
                GlassField(password, { password = it; error = null }, "Password", password = true)
                Gap(8)
                ToggleRow(
                    "Keep me signed in", null, prefs.keepSignedIn,
                    { v -> vm.updatePrefs { it.copy(keepSignedIn = v) } },
                )
                AnimatedVisibility(error != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                    Text(error.orEmpty(), style = Camu.type.caption, color = p.bad, modifier = Modifier.padding(top = 8.dp, start = 4.dp))
                }
            }
        }
        Gap(12)
        CamuButton("Privacy Notice", onPrivacy, Modifier.fillMaxWidth().enter(4), kind = ButtonKind.Glass)
        Gap(10)
        CamuButton(
            "Sign in",
            onClick = {
                busy = true
                scope.launch { error = vm.login(email, password); if (error != null) haptics.reject(); busy = false }
            },
            modifier = Modifier.fillMaxWidth().enter(5),
            enabled = email.isNotBlank() && password.isNotBlank(),
            loading = busy,
        )
        Spacer(Modifier.weight(1.4f))
        Gap(16)
    }
}

@Composable
private fun PrivacySheet(onDone: () -> Unit) {
    val p = Camu.colors
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 28.dp)
            .clip(RoundedCornerShape(30.dp)).background(p.canvas).padding(28.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(p.ink),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Lock, contentDescription = "Privacy", tint = p.canvas, modifier = Modifier.size(26.dp))
            }
            Gap(16)
            Text("Privacy", style = Camu.type.title.copy(fontSize = 30.sp), color = p.ink)
            Gap(18)
            listOf(
                "Camu+ is an open-source app.",
                "The source code is available to view on GitHub.",
                "All data is fetched directly from Camu's API.",
                "No one, not even the developer, can access your data.",
            ).forEach {
                Text(it, style = Camu.type.body, color = p.inkSoft, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 6.dp))
            }
            Gap(22)
            CamuButton("Done", onDone, Modifier.fillMaxWidth())
        }
    }
}

/** Shown after sign-in while the first sync runs. */
@Composable
fun SyncingScreen() {
    val p = Camu.colors
    val pulse = rememberInfiniteTransition(label = "sync")
    val a by pulse.animateFloat(0.5f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "a")
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 26.dp),
    ) {
        Gap(96)
        Text("CAMU+", style = Camu.type.heading.copy(fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = 0.05.em), color = p.ink)
        Spacer(Modifier.weight(1f))
        Text("Syncing data", style = Camu.type.title.copy(fontSize = 40.sp, lineHeight = 44.sp), color = p.ink, modifier = Modifier.graphicsLayer { alpha = a })
        Gap(10)
        Text("This will only take a minute.", style = Camu.type.body, color = p.inkSoft)
        Gap(22)
        CircularProgressIndicator(Modifier.size(26.dp), color = p.ink, strokeWidth = 2.5.dp)
        Spacer(Modifier.weight(1.3f))
    }
}
