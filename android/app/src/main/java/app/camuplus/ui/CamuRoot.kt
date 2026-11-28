package app.camuplus.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.camuplus.ui.components.AmbientField
import app.camuplus.ui.components.BottomEdgeBlur
import app.camuplus.ui.components.CamuHeader
import app.camuplus.ui.components.GlassNavBar
import app.camuplus.ui.components.HeaderHeight
import app.camuplus.ui.components.LocalHapticsOn
import app.camuplus.ui.components.LocalPull
import app.camuplus.ui.components.NavItem
import app.camuplus.ui.components.NoticeToast
import app.camuplus.ui.components.PullHolder
import app.camuplus.ui.components.SplashOverlay
import app.camuplus.ui.components.StaggerHost
import app.camuplus.ui.components.TopEdgeBlur
import app.camuplus.ui.components.UpdateAvailableDialog
import app.camuplus.ui.screens.AttendanceScreen
import app.camuplus.ui.screens.AutoApprovePage
import app.camuplus.ui.screens.HomeScreen
import app.camuplus.ui.screens.LeaveScreen
import app.camuplus.ui.screens.LocalOpenAutoApprove
import app.camuplus.ui.screens.OnboardingFlow
import app.camuplus.ui.screens.SettingsScreen
import app.camuplus.ui.screens.SyncingScreen
import app.camuplus.ui.screens.TimetableScreen
import app.camuplus.ui.theme.CamuTheme
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

enum class Tab { Home, Attendance, Timetable, Leave, Settings }

private val navItems = listOf(
    NavItem("Home", Icons.Filled.Home),
    NavItem("Attendance", Icons.Filled.CheckCircle),
    NavItem("Timetable", Icons.Filled.DateRange),
    NavItem("Leave", Icons.AutoMirrored.Filled.ExitToApp),
    NavItem("Settings", Icons.Filled.Settings),
)

@Composable
fun CamuRoot(vm: AppViewModel) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val snapshot by vm.snapshot.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val notice by vm.notice.collectAsStateWithLifecycle()
    val sync by vm.sync.collectAsStateWithLifecycle()
    val update by vm.update.collectAsStateWithLifecycle()

    val dark = when (prefs.theme) {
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
    CamuTheme(dark = dark) {
        val pull = remember { PullHolder() }
        var showAutoApprove by rememberSaveable { mutableStateOf(false) }
        var showUpdateDialog by rememberSaveable { mutableStateOf(false) }
        val uri = LocalUriHandler.current
        LaunchedEffect(update?.version) {
            showUpdateDialog = update?.let { !vm.isUpdateDismissed(it.version) } == true
        }
        CompositionLocalProvider(
            LocalHapticsOn provides prefs.haptics,
            LocalPull provides pull,
            LocalOpenAutoApprove provides { showAutoApprove = true },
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

            BackHandler(enabled = showAutoApprove) { showAutoApprove = false }
            Box(Modifier.fillMaxSize()) {
                // Everything inside this box is what the glass chrome blurs.
                Box(Modifier.fillMaxSize().hazeSource(haze)) {
                    AmbientField()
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
                    }
                }

                if (!showAutoApprove) TopEdgeBlur(haze, Modifier.align(Alignment.TopCenter))
                if (inApp && splash > 0 && !showAutoApprove) {
                    CamuHeader(pull, Modifier.align(Alignment.TopCenter))
                    BottomEdgeBlur(haze, Modifier.align(Alignment.BottomCenter))
                    GlassNavBar(
                        items = navItems,
                        selected = tab.ordinal,
                        onSelect = { tab = Tab.entries[it] },
                        haze = haze,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                    )
                }
                NoticeToast(notice, haze) { vm.consumeNotice() }
                if (showUpdateDialog && update != null) {
                    val available = update!!
                    UpdateAvailableDialog(
                        update = available,
                        onDownload = {
                            vm.dismissUpdate(available.version)
                            showUpdateDialog = false
                            uri.openUri(available.downloadUrl)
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

