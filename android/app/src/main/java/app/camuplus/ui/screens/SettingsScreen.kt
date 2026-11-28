package app.camuplus.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.camuplus.ui.components.camuBlur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.camuplus.BuildConfig
import app.camuplus.data.ProfilePhotoState
import app.camuplus.data.ProfileStat
import app.camuplus.data.ThemeChoice
import app.camuplus.data.UpdateChecker
import app.camuplus.ui.AppViewModel
import app.camuplus.ui.TabScreen
import app.camuplus.ui.components.ButtonKind
import app.camuplus.ui.components.CamuButton
import app.camuplus.ui.components.Capsule
import app.camuplus.ui.components.Gap
import app.camuplus.ui.components.GlassCard
import app.camuplus.ui.components.InnerShape
import app.camuplus.ui.components.ScreenHeader
import app.camuplus.ui.components.SectionTitle
import app.camuplus.ui.components.ToggleRow
import app.camuplus.ui.components.calm
import app.camuplus.ui.components.enter
import app.camuplus.ui.components.pressScale
import app.camuplus.ui.components.rememberHaptics
import app.camuplus.ui.theme.Camu
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val p = Camu.colors
    val profile by vm.profile.collectAsStateWithLifecycle()
    val profilePhoto by vm.repo.profilePhoto.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val update by vm.update.collectAsStateWithLifecycle()
    val parentEmail by vm.parentEmail.collectAsStateWithLifecycle()
    val openAutoApprove = LocalOpenAutoApprove.current
    val uri = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var checkResult by remember { mutableStateOf<String?>(null) }
    var showPrivacy by remember { mutableStateOf(false) }
    var confirmingSignOut by remember { mutableStateOf(false) }
    val backdropBlur by animateDpAsState(if (showPrivacy || confirmingSignOut) 14.dp else 0.dp, calm(), label = "backdropBlur")
    var aboutOpen by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
      Box(Modifier.fillMaxSize().camuBlur(backdropBlur)) {
       TabScreen(vm) {
        item("head") { ScreenHeader("Profile", modifier = Modifier.padding(horizontal = 4.dp).enter(0)) }

        item("profile") {
            // Old cached profiles still carry the admission year; it isn't shown any more.
            val stats = profile?.stats.orEmpty().filterNot { it.label.equals("Admission year", ignoreCase = true) }
            GlassCard(Modifier.fillMaxWidth().enter(1)) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProfilePhoto(
                            path = profile?.photoPath ?: (profilePhoto as? ProfilePhotoState.Ready)?.path,
                            firstName = profile?.firstName.orEmpty(),
                            lastName = profile?.lastName.orEmpty(),
                            modifier = Modifier.width(60.dp).aspectRatio(3f / 4f),
                        )
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Text("${profile?.lastName.orEmpty()} ${profile?.firstName.orEmpty()}".trim(), style = Camu.type.heading, color = p.ink)
                            Text(listOfNotNull(profile?.courseCode, profile?.semester).joinToString(", "), style = Camu.type.body, color = p.inkSoft)
                            Text(profile?.email.orEmpty(), style = Camu.type.caption, color = p.inkSoft, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                    if (stats.isNotEmpty()) {
                        Divider(Modifier.padding(top = 16.dp))
                        AboutYou(stats, aboutOpen, { aboutOpen = !aboutOpen })
                    }
                }
            }
        }

        item("prefs-title") { SectionTitle("Preferences", Modifier.enter(2)) }
        item("prefs") {
            GlassCard(Modifier.fillMaxWidth().enter(3), padding = 16.dp) {
                Column {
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
            GlassCard(Modifier.fillMaxWidth().enter(4), padding = 16.dp) {
                Column {
                    // Battery saver forces dark, so the picker is shown but can't be used.
                    val pickerAlpha by animateFloatAsState(if (prefs.batterySaver) 0.4f else 1f, calm(), label = "pickerAlpha")
                    ThemePicker(prefs.theme, enabled = !prefs.batterySaver, modifier = Modifier.alpha(pickerAlpha)) { v ->
                        vm.updatePrefs { it.copy(theme = v) }
                    }
                    Divider(Modifier.padding(top = 14.dp, bottom = 4.dp))
                    ToggleRow(
                        "Battery saver",
                        "Locks Camu+ to dark mode and turns off blur effects to save power.",
                        prefs.batterySaver, { v -> vm.updatePrefs { it.copy(batterySaver = v) } },
                    )
                }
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
                            Text(checkResult ?: "You're on the latest version.", style = Camu.type.body, color = p.inkSoft)
                            CamuButton("Check for updates", {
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
                SlideToSignOut(onConfirmingChange = { confirmingSignOut = it }) { vm.signOut() }
            }
        }

        item("coffee") { CoffeeRow(Modifier.enter(8)) }
        item("about") { About(Modifier.enter(8)) { showPrivacy = true } }
       }
      }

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
private fun ProfilePhoto(path: String?, firstName: String, lastName: String, modifier: Modifier = Modifier) {
    val p = Camu.colors
    val bitmap by produceState<ImageBitmap?>(initialValue = null, path) {
        value = withContext(Dispatchers.IO) {
            if (path.isNullOrBlank()) null
            else runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
        }
    }
    val initials = buildString {
        firstName.firstOrNull()?.let { append(it.uppercaseChar()) }
        lastName.firstOrNull()?.let { append(it.uppercaseChar()) }
    }.ifBlank { "?" }
    val shape = RoundedCornerShape(14.dp)

    Box(
        modifier.clip(shape).background(p.inkFaint).border(1.dp, p.inkFaint, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!,
                contentDescription = "$firstName $lastName profile photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(initials, style = Camu.type.bodyStrong, color = p.inkSoft)
        }
    }
}

@Composable
private fun SlideToSignOut(onConfirmingChange: (Boolean) -> Unit, onSignOut: () -> Unit) {
    val p = Camu.colors
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val thumbSize = 48.dp
    val inset = 4.dp
    val thumbOffset = remember { Animatable(0f) }
    val haptics = rememberHaptics()
    var completed by remember { mutableStateOf(false) }
    var showConfirmation by remember { mutableStateOf(false) }
    // The dialog lives in its own window, so the screen behind it is blurred by the caller.
    LaunchedEffect(showConfirmation) { onConfirmingChange(showConfirmation) }
    val requestConfirmation = {
        if (!completed) {
            completed = true
            showConfirmation = true
            haptics.slideProgress(1f)
        }
    }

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
                            thumbOffset.animateTo(target, spring()) {
                                haptics.slideProgress(if (maxTravel == 0f) 0f else this.value / maxTravel)
                            }
                            if (value >= 1f && !completed) {
                                requestConfirmation()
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
                                    requestConfirmation()
                                } else {
                                    thumbOffset.animateTo(0f, spring())
                                    haptics.slideProgress(0f)
                                }
                            }
                        },
                        onDragCancel = {
                            scope.launch {
                                thumbOffset.animateTo(0f, spring())
                                haptics.slideProgress(0f)
                            }
                        },
                    ) { change, dragAmount ->
                        change.consume()
                        scope.launch {
                            val target = (thumbOffset.value + dragAmount.x).coerceIn(0f, maxTravel)
                            thumbOffset.snapTo(target)
                            haptics.slideProgress(if (maxTravel == 0f) 0f else target / maxTravel)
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

    if (showConfirmation) {
        Dialog(onDismissRequest = {
            showConfirmation = false
            completed = false
            haptics.slideProgress(0f)
            scope.launch { thumbOffset.animateTo(0f, spring()) }
        }) {
            GlassCard(Modifier.fillMaxWidth().padding(24.dp), padding = 22.dp) {
                Column {
                    Text("Sign out?", style = Camu.type.heading, color = p.ink)
                    Text(
                        "Are you sure you want to sign out of Camu+?",
                        style = Camu.type.body, color = p.inkSoft, modifier = Modifier.padding(top = 10.dp),
                    )
                    CamuButton(
                        "Sign out",
                        onSignOut,
                        Modifier.fillMaxWidth().padding(top = 18.dp),
                        kind = ButtonKind.Danger,
                    )
                    CamuButton(
                        "Cancel",
                        {
                            showConfirmation = false
                            completed = false
                            haptics.slideProgress(0f)
                            scope.launch { thumbOffset.animateTo(0f, spring()) }
                        },
                        Modifier.fillMaxWidth().padding(top = 10.dp),
                        kind = ButtonKind.Glass,
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemePicker(
    selected: ThemeChoice,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onPick: (ThemeChoice) -> Unit,
) {
    val p = Camu.colors
    val haptics = rememberHaptics()
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        ThemeChoice.entries.forEach { choice ->
            val active = choice == selected
            val src = remember { MutableInteractionSource() }
            val label = when (choice) { ThemeChoice.System -> "Auto"; ThemeChoice.Light -> "Light"; ThemeChoice.Dark -> "Dark" }
            val ring by animateColorAsState(if (active) p.ink else p.inkFaint, calm(), label = "themeRing")
            val ringWidth by animateDpAsState(if (active) 2.dp else 1.dp, calm(), label = "themeRingWidth")
            val dot by animateFloatAsState(if (active) 1f else 0f, calm(), label = "themeDot")
            Column(
                Modifier
                    .pressScale(src, 0.95f)
                    .clip(InnerShape)
                    .clickable(src, indication = null, enabled = enabled, role = Role.RadioButton) { if (!active) { haptics.tick(); onPick(choice) } }
                    .semantics { stateDescription = if (active) "Selected" else "Not selected" }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val tileShape = RoundedCornerShape(14.dp)
                Box(
                    Modifier
                        .size(width = 64.dp, height = 96.dp)
                        .border(ringWidth, ring, RoundedCornerShape(16.dp))
                        .padding(3.dp)
                        .clip(tileShape),
                ) {
                    when (choice) {
                        ThemeChoice.Light -> AppearanceMock(light = true, Modifier.fillMaxSize())
                        ThemeChoice.Dark -> AppearanceMock(light = false, Modifier.fillMaxSize())
                        ThemeChoice.System -> Row(Modifier.fillMaxSize()) {
                            AppearanceMock(light = true, Modifier.weight(1f).fillMaxHeight(), half = HalfSide.Left)
                            AppearanceMock(light = false, Modifier.weight(1f).fillMaxHeight(), half = HalfSide.Right)
                        }
                    }
                }
                Text(label, style = Camu.type.bodyStrong, color = p.ink, modifier = Modifier.padding(top = 8.dp))
                Box(
                    Modifier
                        .padding(top = 6.dp)
                        .size(22.dp)
                        .clip(Capsule)
                        .border(1.5.dp, if (active) Color.Transparent else p.inkSoft.copy(alpha = 0.6f), Capsule),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = dot; scaleX = 0.6f + 0.4f * dot; scaleY = 0.6f + 0.4f * dot }
                            .clip(Capsule)
                            .background(p.ink),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, tint = p.canvas, modifier = Modifier.size(15.dp))
                    }
                }
            }
        }
    }
}

private enum class HalfSide { Whole, Left, Right }

/** A tiny phone screen in the given appearance: a header bar and a few content rows. */
@Composable
private fun AppearanceMock(light: Boolean, modifier: Modifier, half: HalfSide = HalfSide.Whole) {
    val bg = if (light) Color(0xFFF2F4F6) else Color(0xFF15191D)
    val bar = if (light) Color(0xFFCBD1D7) else Color(0xFF3A4148)
    val card = if (light) Color.White else Color(0xFF22282E)
    // In the split tile each half shows its own side of the same layout, so the rows line up across the seam.
    val start = if (half == HalfSide.Right) 0.dp else 7.dp
    val end = if (half == HalfSide.Left) 0.dp else 7.dp
    fun side(r: Int) = when (half) {
        HalfSide.Whole -> RoundedCornerShape(r.dp)
        HalfSide.Left -> RoundedCornerShape(topStart = r.dp, bottomStart = r.dp)
        HalfSide.Right -> RoundedCornerShape(topEnd = r.dp, bottomEnd = r.dp)
    }
    fun frac(whole: Float, right: Float) = when (half) { HalfSide.Whole -> whole; HalfSide.Left -> 1f; HalfSide.Right -> right }
    Column(modifier.background(bg).padding(start = start, end = end, top = 10.dp)) {
        Box(Modifier.fillMaxWidth(frac(0.7f, 0.4f)).height(6.dp).clip(side(3)).background(bar))
        Gap(8)
        Box(Modifier.fillMaxWidth().height(22.dp).clip(side(5)).background(card))
        Gap(6)
        Box(Modifier.fillMaxWidth().height(5.dp).clip(side(3)).background(bar))
        Gap(4)
        Box(Modifier.fillMaxWidth(frac(0.8f, 0.6f)).height(5.dp).clip(side(3)).background(bar))
        Gap(6)
        Box(Modifier.fillMaxWidth().height(22.dp).clip(side(5)).background(card))
    }
}

@Composable
private fun Divider(modifier: Modifier = Modifier) = Box(modifier.fillMaxWidth().height(1.dp).background(Camu.colors.inkFaint))

@Composable
private fun About(modifier: Modifier, onPrivacy: () -> Unit) {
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
        CamuButton("Privacy Notice", onPrivacy, Modifier.fillMaxWidth().padding(top = 18.dp), kind = ButtonKind.Glass)
    }
}

@Composable
private fun CoffeeRow(modifier: Modifier = Modifier) {
    val p = Camu.colors
    val openCoffee = LocalOpenCoffee.current
    val haptics = rememberHaptics()
    val src = remember { MutableInteractionSource() }
    GlassCard(
        modifier
            .fillMaxWidth()
            .pressScale(src)
            .clip(InnerShape)
            .clickable(src, indication = null, role = Role.Button) { haptics.tick(); openCoffee() },
        shape = InnerShape,
        padding = 16.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(p.inkFaint),
                contentAlignment = Alignment.Center,
            ) {
                Text("☕", fontSize = 22.sp)
            }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text("Buy me a coffee", style = Camu.type.bodyStrong, color = p.ink)
                Text("Support Camu+ ❤️", style = Camu.type.caption, color = p.inkSoft, modifier = Modifier.padding(top = 2.dp))
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null,
                tint = p.inkSoft, modifier = Modifier.size(24.dp),
            )
        }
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

/** Stats with values longer than this get a full-width row; programme and institution names usually do. */
private const val ShortStatMax = 22

/** Pairs short stats two per row; long ones sit alone. */
private fun statRows(stats: List<ProfileStat>): List<List<ProfileStat>> {
    val rows = mutableListOf<List<ProfileStat>>()
    var pending: ProfileStat? = null
    for (s in stats) {
        if (s.value.length > ShortStatMax) {
            pending?.let { rows += listOf(it); pending = null }
            rows += listOf(s)
        } else if (pending == null) {
            pending = s
        } else {
            rows += listOf(pending!!, s); pending = null
        }
    }
    pending?.let { rows += listOf(it) }
    return rows
}

@Composable
private fun AboutYou(stats: List<ProfileStat>, open: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val p = Camu.colors
    val haptics = rememberHaptics()
    val src = remember { MutableInteractionSource() }
    val chevron by animateFloatAsState(if (open) 180f else 0f, calm(), label = "about-chevron")
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .pressScale(src, 0.99f)
                .clip(InnerShape)
                .clickable(src, indication = null, role = Role.Button) { haptics.toggle(!open); onToggle() }
                .semantics { stateDescription = if (open) "Expanded" else "Collapsed" }
                .padding(top = 14.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("About you", style = Camu.type.heading, color = p.ink, modifier = Modifier.weight(1f))
            Icon(
                Icons.Filled.KeyboardArrowDown, contentDescription = null,
                tint = p.inkSoft, modifier = Modifier.size(24.dp).rotate(chevron),
            )
        }
        AnimatedVisibility(
            visible = open,
            enter = expandVertically(calm()) + fadeIn(calm()),
            exit = shrinkVertically(calm()) + fadeOut(calm()),
        ) {
            Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                var index = 0
                statRows(stats).forEach { row ->
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { stat -> StatCard(stat, index++, Modifier.weight(1f).fillMaxHeight()) }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(stat: ProfileStat, index: Int, modifier: Modifier = Modifier) {
    val p = Camu.colors
    val v = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index.coerceAtMost(8) * 35L)
        v.animateTo(1f, calm())
    }
    val rise = with(LocalDensity.current) { 8.dp.toPx() }
    GlassCard(
        modifier.graphicsLayer { alpha = v.value; translationY = (1f - v.value) * rise },
        shape = InnerShape,
        padding = 14.dp,
    ) {
        // Two reserved value lines keep every tile in the grid the same height.
        Column(Modifier.fillMaxHeight()) {
            Text(stat.label, style = Camu.type.caption, color = p.inkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                stat.value, style = Camu.type.bodyStrong, color = p.ink,
                minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}
