package app.camuplus.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.camuplus.ui.components.AmbientField
import app.camuplus.ui.components.BottomEdgeBlur
import app.camuplus.ui.components.CamuHeader
import app.camuplus.ui.components.GlassNavBar
import app.camuplus.ui.components.HeaderHeight
import app.camuplus.ui.components.LocalSheetHost
import app.camuplus.data.AppColor
import app.camuplus.ui.components.LocalWallpaperHaze
import app.camuplus.ui.components.LocalWallpaperImage
import app.camuplus.ui.components.WallpaperImage
import app.camuplus.ui.theme.wallpaper
import app.camuplus.ui.theme.wallpaperPalette
import app.camuplus.ui.components.SheetHost
import app.camuplus.ui.components.SheetHostOutlet
import app.camuplus.ui.components.LocalHapticsOn
import app.camuplus.ui.components.LocalPull
import app.camuplus.ui.components.NavItem
import app.camuplus.ui.components.NoticeToast
import app.camuplus.ui.components.PullHolder
import app.camuplus.ui.components.SplashOverlay
import app.camuplus.ui.components.StaggerHost
import app.camuplus.ui.components.TopEdgeBlur
import app.camuplus.ui.components.UpdateAvailableDialog
import app.camuplus.ui.components.calm
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import app.camuplus.ui.screens.CoffeeSheet
import app.camuplus.ui.screens.LocalOpenCoffee
import app.camuplus.ui.screens.DonatorThanksSheet
import app.camuplus.ui.screens.LocalOpenPro
import app.camuplus.ui.screens.ProIntroSheet
import app.camuplus.ui.screens.ProSheet
import app.camuplus.ui.theme.LocalBatterySaver
import app.camuplus.ui.screens.AttendanceHelpSheet
import app.camuplus.ui.screens.AttendanceScreen
import app.camuplus.ui.screens.LocalOpenAttendanceHelp
import app.camuplus.ui.screens.AutoApprovePage
import app.camuplus.ui.screens.AutoLeaveHelpSheet
import app.camuplus.ui.screens.LeaveHistoryPage
import app.camuplus.ui.screens.LocalOpenAutoLeaveHelp
import app.camuplus.ui.screens.LocalOpenLeaveHistory
import app.camuplus.ui.screens.HomeScreen
import app.camuplus.ui.screens.LeaveScreen
import app.camuplus.ui.screens.LocalOpenAutoApprove
import app.camuplus.ui.screens.OnboardingFlow
import app.camuplus.ui.screens.SettingsScreen
import app.camuplus.ui.screens.SyncingScreen
import app.camuplus.ui.screens.TimetableScreen
import app.camuplus.ui.theme.CamuTheme
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.delay
import dev.chrisbanes.haze.rememberHazeState

enum class Tab { Home, Attendance, Timetable, Leave, Settings }

/** The cached photo for a remote theme, downloading it in the background if it isn't on disk yet. */
@Composable
private fun rememberRemoteWallpaper(vm: AppViewModel, theme: app.camuplus.data.WallpaperTheme): WallpaperImage? {
    val file by androidx.compose.runtime.produceState<java.io.File?>(vm.repo.wallpapers.cachedImage(theme), theme.key) {
        if (value == null) value = vm.repo.wallpapers.ensureImage(theme)
    }
    return file?.let { WallpaperImage.Local(it) }
}

private val navItems = listOf(
    NavItem("Home", Icons.Rounded.Home),
    NavItem("Attendance", Icons.Rounded.TaskAlt),
    NavItem("Timetable", Icons.Rounded.CalendarMonth),
    NavItem("Leave", Icons.Rounded.Luggage),
    NavItem("Profile", Icons.Rounded.AccountCircle),
)

@Composable
fun CamuRoot(vm: AppViewModel) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val snapshot by vm.snapshot.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val notice by vm.notice.collectAsStateWithLifecycle()
    val sync by vm.sync.collectAsStateWithLifecycle()
    val update by vm.update.collectAsStateWithLifecycle()
    val isDonator by vm.isDonator.collectAsStateWithLifecycle()
    val isFirstDonator by vm.isFirstDonator.collectAsStateWithLifecycle()
    val donatorConfirmed by vm.donatorConfirmed.collectAsStateWithLifecycle()

    val wallpaperThemes by vm.wallpaperThemes.collectAsStateWithLifecycle()
    // App themes are a donator feature; battery saver overrides them.
    val themeKey = if (!prefs.batterySaver && isDonator) prefs.themeKey else null
    val appColor = AppColor.fromKey(themeKey)                            // a built-in theme, if any
    val remoteTheme = if (appColor == null) wallpaperThemes.firstOrNull { it.key == themeKey } else null
    val remotePalette = remoteTheme?.let { wallpaperPalette(it) }
    val wallpaperImage: WallpaperImage? = when {
        prefs.batterySaver -> null
        appColor?.wallpaper != null -> WallpaperImage.Res(appColor.wallpaper!!)
        remoteTheme != null -> rememberRemoteWallpaper(vm, remoteTheme)
        else -> null
    }
    // Battery saver forces the OLED-black dark theme; app themes are dark palettes.
    val dark = prefs.batterySaver || themeKey != null || when (prefs.theme) {
        app.camuplus.data.ThemeChoice.Light -> false
        app.camuplus.data.ThemeChoice.Dark -> true
        app.camuplus.data.ThemeChoice.System -> androidx.compose.foundation.isSystemInDarkTheme()
    }
    // Keep the status/nav bar icons readable against the chosen theme.
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.LaunchedEffect(dark) {
        (view.context as? android.app.Activity)?.window?.let { w ->
            androidx.core.view.WindowCompat.getInsetsController(w, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    CamuTheme(dark = dark, appColor = appColor, override = remotePalette) {
        val pull = remember { PullHolder() }
        var showAutoApprove by rememberSaveable { mutableStateOf(false) }
        var showUpdateDialog by rememberSaveable { mutableStateOf(false) }
        val download by vm.download.collectAsStateWithLifecycle()
        var showLeaveHelp by rememberSaveable { mutableStateOf(false) }
        var showHistory by rememberSaveable { mutableStateOf(false) }
        var showCoffee by rememberSaveable { mutableStateOf(false) }
        var showAttendanceHelp by rememberSaveable { mutableStateOf(false) }
        var showPro by rememberSaveable { mutableStateOf(false) }
        var showProIntro by rememberSaveable { mutableStateOf(false) }
        var showDonatorThanks by rememberSaveable { mutableStateOf(false) }
        val sheetHost = remember { SheetHost() }
        // Wallpaper only (no content), so cards on wallpaper themes can frost it without sampling themselves.
        val wallpaperHaze = rememberHazeState()
        val uri = LocalUriHandler.current
        LaunchedEffect(update?.version) {
            showUpdateDialog = update?.let { !vm.isUpdateDismissed(it.version) } == true
        }
        CompositionLocalProvider(
            LocalHapticsOn provides prefs.haptics,
            LocalBatterySaver provides prefs.batterySaver,
            LocalPull provides pull,
            LocalOpenAutoApprove provides { showAutoApprove = true },
            LocalOpenAutoLeaveHelp provides { showLeaveHelp = true },
            LocalOpenLeaveHistory provides { showHistory = true },
            LocalOpenCoffee provides { showCoffee = true },
            LocalOpenAttendanceHelp provides { showAttendanceHelp = true },
            LocalOpenPro provides { showPro = true },
            LocalSheetHost provides sheetHost,
            LocalWallpaperHaze provides wallpaperHaze,
            LocalWallpaperImage provides wallpaperImage,
        ) {
            val haze = rememberHazeState()
            var tab by rememberSaveable { mutableStateOf(Tab.Home) }
            val holder = rememberSaveableStateHolder()
            // 0 = wordmark showing, 1 = dissolving (app enters underneath), 2 = gone. Once per launch.
            var splash by rememberSaveable { mutableIntStateOf(0) }
            // After sign-in, hold on the syncing screen until the first sync lands (or fails/offline).
            val firstSync = profile != null && snapshot.syncedAt == 0L &&
                sync != SyncState.Failed && sync != SyncState.SignedOut
            val inApp = profile != null && !firstSync

            LaunchedEffect(tab) { if (tab != Tab.Leave) showHistory = false }

            // What's-new sheets, once the splash is gone and the user is in the app. Each shows once
            // (any close marks it seen) and never alongside the other.
            val whatsNewReady = splash == 2 && inApp
            LaunchedEffect(whatsNewReady, isDonator, prefs.proIntroSeen, showDonatorThanks) {
                if (!whatsNewReady || isDonator || prefs.proIntroSeen || showDonatorThanks) return@LaunchedEffect
                delay(400)
                if (!showDonatorThanks) showProIntro = true
            }
            // Once per student (by email) the server confirms as a donator. donatorConfirmed is only true
            // after a successful server check, so this never shows offline. First donators who saw it under
            // the old device-wide flag (donatorThanksSeen) don't see it again.
            val thanksEmail = profile?.email?.trim()?.lowercase().orEmpty()
            val thanksSeen = thanksEmail.isEmpty() ||
                thanksEmail in prefs.donatorThanksSeenFor.split(',') ||
                (prefs.donatorThanksSeen && isFirstDonator)
            LaunchedEffect(whatsNewReady, donatorConfirmed, thanksSeen, showProIntro) {
                if (!whatsNewReady || !donatorConfirmed || thanksSeen || showProIntro) return@LaunchedEffect
                delay(400)
                if (!showProIntro) showDonatorThanks = true
            }
            val closeProIntro = {
                vm.updatePrefs { it.copy(proIntroSeen = true) }
                showProIntro = false
            }
            val closeDonatorThanks = {
                if (thanksEmail.isNotEmpty()) vm.updatePrefs {
                    val seen = it.donatorThanksSeenFor.split(',').filter(String::isNotEmpty)
                    if (thanksEmail in seen) it else it.copy(donatorThanksSeenFor = (seen + thanksEmail).joinToString(","))
                }
                showDonatorThanks = false
            }

            val sheetOpen = showLeaveHelp || showCoffee || showAttendanceHelp || showPro || showProIntro ||
                showDonatorThanks || sheetHost.anyOpen
            val navShift by animateFloatAsState(if (sheetOpen) 1f else 0f, calm(), label = "navShift")
            // iOS-style depth: the app recedes behind an open sheet. At 0 the layer is untouched.
            val depth by animateFloatAsState(
                if (sheetOpen) 1f else 0f,
                spring(dampingRatio = 0.9f, stiffness = 300f),
                label = "depth",
            )
            val depthLayer = Modifier.graphicsLayer {
                val s = 1f - 0.08f * depth
                scaleX = s
                scaleY = s
                translationY = 12.dp.toPx() * depth
                alpha = 1f - 0.15f * depth
                shape = RoundedCornerShape(24.dp * depth)
                clip = depth > 0f
            }
            val navSlide = Modifier.graphicsLayer { translationY = navShift * (size.height + 40.dp.toPx()) }

            BackHandler(enabled = showAutoApprove) { showAutoApprove = false }
            BackHandler(enabled = showHistory) { showHistory = false }
            // Registered last so it wins over the history page while the sheet is open.
            BackHandler(enabled = showLeaveHelp) { showLeaveHelp = false }
            BackHandler(enabled = showCoffee) { showCoffee = false }
            BackHandler(enabled = showAttendanceHelp) { showAttendanceHelp = false }
            BackHandler(enabled = showProIntro) { closeProIntro() }
            BackHandler(enabled = showDonatorThanks) { closeDonatorThanks() }
            // After the intro so "Get Pro" hands back to the Pro sheet.
            BackHandler(enabled = showPro) { showPro = false }
            // Black shows around the receding app layer while a sheet is open.
            Box(Modifier.fillMaxSize().background(if (depth > 0f) Color.Black else Color.Transparent)) {
              Box(Modifier.fillMaxSize().then(depthLayer)) {
                // Everything inside this box is what the glass chrome blurs.
                // Dialogs open in their own window, so the app behind them is blurred here.
                Box(Modifier.fillMaxSize().hazeSource(haze)) {
                    AmbientField(Modifier.hazeSource(wallpaperHaze))
                    if (splash == 0) {
                        // Nothing yet: the app composes as the wordmark dissolves, so its entrance is seen.
                    } else if (profile == null) {
                        StaggerHost("onboard") { OnboardingFlow(vm) }
                    } else if (firstSync) {
                        StaggerHost("syncing") { SyncingScreen() }
                    } else if (showAutoApprove) {
                        AutoApprovePage(vm) { showAutoApprove = false }
                    } else {
                        AnimatedContent(
                            targetState = tab,
                            transitionSpec = {
                                (fadeIn(tween(240, delayMillis = 40)) + scaleIn(tween(320), initialScale = 0.985f))
                                    .togetherWith(fadeOut(tween(120)))
                            },
                            label = "tabs",
                        ) { t ->
                            holder.SaveableStateProvider(t.name) {
                                StaggerHost(t) {
                                    when (t) {
                                        Tab.Home -> HomeScreen(vm) { tab = it }
                                        Tab.Attendance -> AttendanceScreen(vm)
                                        Tab.Timetable -> TimetableScreen(vm)
                                        Tab.Leave -> LeaveScreen(vm)
                                        Tab.Settings -> SettingsScreen(vm)
                                    }
                                }
                            }
                        }
                        AnimatedVisibility(
                            showHistory,
                            enter = slideInHorizontally { it } + fadeIn(),
                            exit = slideOutHorizontally { it } + fadeOut(),
                        ) {
                            Box(Modifier.fillMaxSize()) {
                                AmbientField()
                                LeaveHistoryPage(vm) { showHistory = false }
                            }
                        }
                    }
                }

                if (!showAutoApprove) TopEdgeBlur(haze, Modifier.align(Alignment.TopCenter))
                if (inApp && splash > 0 && !showAutoApprove) {
                    CamuHeader(pull, Modifier.align(Alignment.TopCenter), showPro = isDonator)
                    BottomEdgeBlur(haze, Modifier.align(Alignment.BottomCenter).then(navSlide))
                    GlassNavBar(
                        items = navItems,
                        selected = tab.ordinal,
                        onSelect = { tab = Tab.entries[it] },
                        haze = haze,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                            .then(navSlide),
                    )
                }
              }
                NoticeToast(notice, haze) { vm.consumeNotice() }
                AutoLeaveHelpSheet(visible = showLeaveHelp, onClose = { showLeaveHelp = false })
                CoffeeSheet(showCoffee) { showCoffee = false }
                AttendanceHelpSheet(showAttendanceHelp) { showAttendanceHelp = false }
                ProIntroSheet(
                    visible = showProIntro,
                    onGetPro = { closeProIntro(); showPro = true },
                    onClose = closeProIntro,
                )
                DonatorThanksSheet(
                    visible = showDonatorThanks,
                    isFirstDonator = isFirstDonator,
                    onTryColors = { closeDonatorThanks(); tab = Tab.Settings },
                    onClose = closeDonatorThanks,
                )
                ProSheet(vm, showPro) { showPro = false }
                SheetHostOutlet(sheetHost)
                // Last in composition, and re-registered on each open, so it outranks every
                // screen's BackHandler while a hosted sheet is showing.
                key(sheetHost.anyOpen) {
                    BackHandler(enabled = sheetHost.anyOpen) { sheetHost.closeTop() }
                }
                if (showUpdateDialog && update != null) {
                    val available = update!!
                    UpdateAvailableDialog(
                        update = available,
                        download = download,
                        onDownload = {
                            if (available.downloadUrl == available.pageUrl) {
                                vm.dismissUpdate(available.version)
                                showUpdateDialog = false
                                uri.openUri(available.pageUrl)
                            } else vm.downloadUpdate(available)
                        },
                        onInstall = {
                            if (vm.installUpdate()) showUpdateDialog = false
                        },
                        onDismiss = {
                            vm.dismissUpdate(available.version)
                            showUpdateDialog = false
                        },
                    )
                }
                if (splash < 2) SplashOverlay(onExitStart = { splash = 1 }, onDone = { splash = 2 })
            }
        }
    }
}

/**
 * Scrollable tab body. Clears the persistent CAMU+ header on top and the floating nav bar at the
 * bottom. The pull gesture drives the header wordmark (via [LocalPull]) instead of a loader.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabScreen(vm: AppViewModel, content: LazyListScope.() -> Unit) {
    val sync by vm.sync.collectAsStateWithLifecycle()
    val pull = LocalPull.current
    var pulled by remember { mutableStateOf(false) }
    LaunchedEffect(sync) { if (sync != SyncState.Syncing) pulled = false }
    val listState = remember { LazyListState() }
    val state = rememberPullToRefreshState()
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val refreshing = pulled && sync == SyncState.Syncing

    // Hand this tab's gesture to the persistent header.
    LaunchedEffect(state) { pull.state = state }
    LaunchedEffect(refreshing) { pull.refreshing = refreshing }
    DisposableEffect(state) { onDispose { if (pull.state === state) { pull.state = null; pull.refreshing = false } } }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .pullToRefresh(isRefreshing = refreshing, state = state, onRefresh = { pulled = true; vm.refresh() }),
        contentPadding = PaddingValues(
            start = 18.dp, end = 18.dp,
            top = top + HeaderHeight + 8.dp,
            bottom = bottom + 66.dp + 36.dp,
        ),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
        content = content,
    )
}

