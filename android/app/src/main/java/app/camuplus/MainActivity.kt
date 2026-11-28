package app.camuplus

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import app.camuplus.data.AppUpdate
import app.camuplus.ui.AppViewModel
import app.camuplus.ui.CamuRoot

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels {
        viewModelFactory { initializer { AppViewModel((application as CamuApp).repo) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // The system splash is a blank canvas in the app's own color; the animated
        // "Camu+" wordmark (SplashOverlay) is drawn by the app on the very first frame.
        installSplashScreen().setOnExitAnimationListener { it.remove() }

        // Edge to edge, with the status and navigation bars kept visible over our content.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        if (android.os.Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        super.onCreate(savedInstanceState)
        setContent { CamuRoot(vm) }
        showDemoUpdate(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        showDemoUpdate(intent)
    }

    /** Debug builds only: `adb shell am start -n app.camuplus/.MainActivity --ez demoUpdate true` shows the update dialog. */
    private fun showDemoUpdate(intent: Intent?) {
        if (!BuildConfig.DEBUG || intent?.getBooleanExtra("demoUpdate", false) != true) return
        intent.removeExtra("demoUpdate")
        val page = "https://github.com/${BuildConfig.GITHUB_REPO}/releases"
        vm.setUpdate(AppUpdate("0.9.0-demo.${System.currentTimeMillis() / 1000 % 100000}", "This is a demo of the update prompt. It downloads the latest release APK.", "$page/latest/download/CamuPlus.apk", page))
    }

    override fun onStart() {
        super.onStart()
        vm.onAppOpened()   // live-ish sync: refresh whenever the app comes to the foreground
    }
}
