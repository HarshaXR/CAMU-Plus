package app.camuplus

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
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
    }

    override fun onStart() {
        super.onStart()
        vm.onAppOpened()   // live-ish sync: refresh whenever the app comes to the foreground
    }
}
