package app.camuplus.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.camuplus.BuildConfig
import app.camuplus.data.ThemeChoice
import app.camuplus.data.UpdateChecker
import app.camuplus.ui.AppViewModel
import app.camuplus.ui.TabScreen
import app.camuplus.ui.components.ButtonKind
import app.camuplus.ui.components.CamuButton
import app.camuplus.ui.components.Capsule
import app.camuplus.ui.components.GlassCard
import app.camuplus.ui.components.ScreenHeader
import app.camuplus.ui.components.SectionTitle
import app.camuplus.ui.components.ToggleRow
import app.camuplus.ui.components.calm
import app.camuplus.ui.components.enter
import app.camuplus.ui.components.pressScale
import app.camuplus.ui.components.rememberHaptics
import app.camuplus.ui.theme.Camu
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val p = Camu.colors
    val profile by vm.profile.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val update by vm.update.collectAsStateWithLifecycle()
    val parentEmail by vm.parentEmail.collectAsStateWithLifecycle()
    val openAutoApprove = LocalOpenAutoApprove.current
    val uri = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var checkResult by remember { mutableStateOf<String?>(null) }

    TabScreen(vm) {
        item("head") { ScreenHeader("Settings", "Make Camu+ work your way.", Modifier.padding(horizontal = 4.dp).enter(0)) }

        item("profile") {
            GlassCard(Modifier.fillMaxWidth().enter(1)) {
                Column {
                    Text("${profile?.lastName.orEmpty()} ${profile?.firstName.orEmpty()}".trim(), style = Camu.type.heading, color = p.ink)
                    Text(listOfNotNull(profile?.courseCode, profile?.semester).joinToString(", "), style = Camu.type.body, color = p.inkSoft)
                    Text(profile?.email.orEmpty(), style = Camu.type.caption, color = p.inkSoft, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }

        item("prefs-title") { SectionTitle("Preferences", Modifier.enter(2)) }
        item("prefs") {
            GlassCard(Modifier.fillMaxWidth().enter(3), padding = 16.dp) {
                Column {
                    ToggleRow("Keep me signed in", null,
                        prefs.keepSignedIn, { v -> vm.updatePrefs { it.copy(keepSignedIn = v) } })
                    Divider()
                    ToggleRow("Background refresh", null,
                        prefs.backgroundSync, { v -> vm.updatePrefs { it.copy(backgroundSync = v) } })
                    Divider()
                    ToggleRow("Haptic feedback", null,
                        prefs.haptics, { v -> vm.updatePrefs { it.copy(haptics = v) } })
                    Divider()
                    ToggleRow("Automatically check for updates", null,
                        prefs.updateChecks, { v -> vm.updatePrefs { it.copy(updateChecks = v) } })
                }
            }
        }

        item("theme-title") { SectionTitle("Appearance", Modifier.enter(4)) }
        item("theme") {
            GlassCard(Modifier.fillMaxWidth().enter(4), padding = 10.dp) {
                ThemePicker(prefs.theme) { v -> vm.updatePrefs { it.copy(theme = v) } }
            }
        }

        item("parent-title") { SectionTitle("Parent approval", Modifier.enter(4)) }
        item("parent") {
            GlassCard(Modifier.fillMaxWidth().enter(4)) {
                Column {
                    CamuButton(
                        if (parentEmail != null) "Manage Automatic Approvals" else "Set Up Automatic Approvals",
                        openAutoApprove,
                        kind = ButtonKind.Primary,
                    )
                    Text(
                        if (parentEmail != null) "Linked · $parentEmail" else "Approve your weekend leaves automatically with a parent account.",
                        style = Camu.type.caption, color = if (parentEmail != null) p.good else p.inkSoft,
                        modifier = Modifier.padding(top = 10.dp, start = 4.dp),
                    )
                }
            }
        }

        item("update-title") { SectionTitle("Updates", Modifier.enter(5), detail = "Version ${BuildConfig.VERSION_NAME}") }
        item("update") {
            GlassCard(Modifier.fillMaxWidth().enter(5)) {
                Column {
                    val u = update
                    when {
                        !UpdateChecker.enabled -> Text("Update checks switch on once Camu+ has a GitHub home.", style = Camu.type.body, color = p.inkSoft)
                        u != null -> {
                            Text("Version ${u.version} is available", style = Camu.type.bodyStrong, color = p.ink)
                            CamuButton(
                                if (u.downloadUrl == u.pageUrl) "View release" else "Download update",
                                { uri.openUri(u.downloadUrl) },
                                Modifier.padding(top = 12.dp),
                                explanation = if (u.downloadUrl == u.pageUrl) "Opens the release page on GitHub." else "Opens the APK on GitHub. Installing it keeps your sign-in and settings.",
                            )
                        }
                        else -> {
                            Text(checkResult ?: "You're on the latest version we know of.", style = Camu.type.body, color = p.inkSoft)
                            CamuButton("Check now", {
                                checking = true
                                scope.launch {
                                    val r = UpdateChecker.check()
                                    checkResult = if (r == null) "You're up to date." else null
                                    if (r != null) vm.setUpdate(r)
                                    checking = false
                                }
                            }, Modifier.padding(top = 12.dp), kind = ButtonKind.Glass, loading = checking)
                        }
                    }
                }
            }
        }

        item("account-title") { SectionTitle("Account", Modifier.enter(6)) }
        item("account") {
            GlassCard(Modifier.fillMaxWidth().enter(7)) {
                SlideToSignOut { vm.signOut() }
            }
        }

        item("about") { About(Modifier.enter(8)) }
    }
}

@Composable
private fun SlideToSignOut(onSignOut: () -> Unit) {
    val p = Camu.colors
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val thumbSize = 48.dp
    val inset = 4.dp
    val thumbOffset = remember { Animatable(0f) }
    var completed by remember { mutableStateOf(false) }

    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(Capsule)
            .background(p.bad.copy(alpha = 0.12f))
            .border(1.dp, p.bad.copy(alpha = 0.35f), Capsule),
        contentAlignment = Alignment.CenterStart,
    ) {
        val maxTravel = with(density) {
            (constraints.maxWidth.toFloat() - thumbSize.toPx() - inset.toPx() * 2).coerceAtLeast(0f)
        }
        val progress = if (maxTravel == 0f) 0f else (thumbOffset.value / maxTravel).coerceIn(0f, 1f)
        Box(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .semantics {
                    contentDescription = "Slide to sign out"
                    stateDescription = "Swipe the thumb fully right to sign out"
                    progressBarRangeInfo = androidx.compose.ui.semantics.ProgressBarRangeInfo(progress, 0f..1f)
                    setProgress { value ->
                        scope.launch {
                            val target = value.coerceIn(0f, 1f) * maxTravel
                            thumbOffset.animateTo(target, spring())
                            if (value >= 1f && !completed) {
                                completed = true
                                onSignOut()
                            }
                        }
                        true
                    }
                }
                .pointerInput(maxTravel) {
                    detectDragGestures(
                        onDragEnd = {
                            scope.launch {
                                if (thumbOffset.value >= maxTravel * 0.95f && !completed) {
                                    thumbOffset.animateTo(maxTravel, spring())
                                    completed = true
                                    onSignOut()
                                } else {
                                    thumbOffset.animateTo(0f, spring())
                                }
                            }
                        },
                        onDragCancel = {
                            scope.launch { thumbOffset.animateTo(0f, spring()) }
                        },
                    ) { change, dragAmount ->
                        change.consume()
                        scope.launch {
                            thumbOffset.snapTo((thumbOffset.value + dragAmount.x).coerceIn(0f, maxTravel))
                        }
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Text("Slide to sign out", style = Camu.type.bodyStrong, color = p.bad, modifier = Modifier.align(Alignment.Center))
            Box(
                Modifier
                    .offset { IntOffset((inset.toPx() + thumbOffset.value).toInt(), 0) }
                    .size(thumbSize)
                    .clip(Capsule)
                    .background(p.bad),
                contentAlignment = Alignment.Center,
            ) {
                Text("→", style = Camu.type.bodyStrong, color = p.canvas)
            }
        }
    }
}

@Composable
private fun ThemePicker(selected: ThemeChoice, onPick: (ThemeChoice) -> Unit) {
    val p = Camu.colors
    val haptics = rememberHaptics()
    Row(Modifier.fillMaxWidth()) {
        ThemeChoice.entries.forEach { choice ->
            val active = choice == selected
            val src = remember { MutableInteractionSource() }
            val bg by animateColorAsState(if (active) p.ink else Color.Transparent, calm(), label = "themeBg")
            val fg by animateColorAsState(if (active) p.canvas else p.inkSoft, calm(), label = "themeFg")
            Box(
                Modifier
                    .weight(1f)
                    .padding(4.dp)
                    .pressScale(src, 0.95f)
                    .clip(Capsule)
                    .background(bg)
                    .clickable(src, indication = null) { if (!active) { haptics.tick(); onPick(choice) } }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    when (choice) { ThemeChoice.System -> "System"; ThemeChoice.Light -> "Light"; ThemeChoice.Dark -> "Dark" },
                    style = Camu.type.bodyStrong, color = fg,
                )
            }
        }
    }
}

@Composable
private fun Divider() = Box(Modifier.fillMaxWidth().height(1.dp).background(Camu.colors.inkFaint))

@Composable
private fun About(modifier: Modifier) {
    val p = Camu.colors
    // The heart beats slowly — the only idle motion in the whole app.
    val beat = rememberInfiniteTransition(label = "heart")
    val s by beat.animateFloat(1f, 1.12f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "beat")
    Column(modifier.fillMaxWidth().padding(top = 36.dp, bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Made with", style = Camu.type.title.copy(fontSize = 30.sp), color = p.ink)
        Text("❤️", fontSize = 64.sp, modifier = Modifier.padding(vertical = 6.dp).graphicsLayer { scaleX = s; scaleY = s })
        Text(
            buildAnnotatedString {
                append("Developed by Harsha.\nView more of my work at ")
                withLink(
                    LinkAnnotation.Url(
                        "https://harshach.vercel.app",
                        TextLinkStyles(SpanStyle(color = p.ink, textDecoration = TextDecoration.Underline)),
                    )
                ) {
                    append("HA.CH")
                }
            },
            style = Camu.type.caption, color = p.inkSoft, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 18.dp, start = 24.dp, end = 24.dp),
        )
        Text(
            "Camu+ ${BuildConfig.VERSION_NAME}. Not affiliated with Camu or Woxsen University. It reads your own data using your own sign-in.",
            style = Camu.type.caption, color = p.inkSoft, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 12.dp, start = 24.dp, end = 24.dp),
        )
    }
}
