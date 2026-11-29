package app.camuplus.ui.screens

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.view.MotionEvent
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.camuplus.BuildConfig
import app.camuplus.ui.components.ButtonKind
import app.camuplus.ui.components.CamuButton
import app.camuplus.ui.components.Gap
import app.camuplus.ui.components.RootSheet
import app.camuplus.ui.theme.Camu

private const val TALLY_HOST = "tally.so"

private fun feedbackUrl(): String =
    "https://tally.so/embed/BE7gE4?alignLeft=1&hideTitle=1&transparentBackground=1&dynamicHeight=1" +
        "&app=camuplus&version=${Uri.encode(BuildConfig.VERSION_NAME)}&android=${Uri.encode(Build.VERSION.RELEASE)}"

private fun isTally(uri: Uri): Boolean {
    val host = uri.host ?: return false
    return host == TALLY_HOST || host.endsWith(".$TALLY_HOST")
}

/** Feedback form (Tally embed) in a tall sheet. The WebView only lives while the sheet is open. */
@Composable
fun FeedbackSheet(visible: Boolean, onClose: () -> Unit) {
    val p = Camu.colors
    RootSheet(visible, onClose, heightFraction = 0.9f) {
        Text(
            "Send feedback 👋",
            style = Camu.type.title,
            color = p.ink,
            modifier = Modifier.sheetStagger(0),
        )
        Gap(12)
        // The sheet body is a vertical scroll column, so weight() can't fill it; size the form to
        // what's left of the 0.9 sheet after the grabber, title and paddings.
        val screen = LocalConfiguration.current.screenHeightDp.dp
        val bars = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() +
            WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val formHeight = ((screen + bars) * 0.9f - bars - 160.dp).coerceIn(360.dp, 760.dp)
        Box(Modifier.sheetStagger(1).fillMaxWidth().height(formHeight)) {
            FeedbackForm()
        }
    }
}

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
private fun FeedbackForm() {
    val p = Camu.colors
    val isDark = p.canvas.luminance() < 0.5f
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            webView?.apply {
                stopLoading()
                webViewClient = WebViewClient()
                destroy()
            }
            webView = null
        }
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    setBackgroundColor(0)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        settings.isAlgorithmicDarkeningAllowed = isDark
                    }
                    // Claim the gesture on touch down so vertical drags scroll the form, not the sheet.
                    setOnTouchListener { v, e ->
                        if (e.actionMasked == MotionEvent.ACTION_DOWN) v.parent?.requestDisallowInterceptTouchEvent(true)
                        false
                    }
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            val uri = request.url
                            if (isTally(uri)) return false
                            try {
                                view.context.startActivity(
                                    Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            } catch (_: ActivityNotFoundException) {
                            }
                            return true
                        }

                        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                            loading = true
                        }

                        override fun onPageFinished(view: WebView, url: String?) {
                            loading = false
                        }

                        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                            if (request.isForMainFrame) failed = true
                        }
                    }
                    loadUrl(feedbackUrl())
                    webView = this
                }
            },
            update = { wv ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    wv.settings.isAlgorithmicDarkeningAllowed = isDark
                }
            },
            modifier = Modifier.fillMaxSize().alpha(if (failed || loading) 0f else 1f),
        )

        if (failed) {
            Column(
                Modifier.align(Alignment.Center).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    "Couldn't load the form. Check your connection.",
                    style = Camu.type.body,
                    color = p.inkSoft,
                    textAlign = TextAlign.Center,
                )
                CamuButton(
                    "Try again",
                    onClick = {
                        failed = false
                        loading = true
                        webView?.loadUrl(feedbackUrl())
                    },
                    kind = ButtonKind.Glass,
                )
            }
        } else if (loading) {
            CircularProgressIndicator(
                color = p.inkSoft,
                strokeWidth = 2.dp,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 48.dp).size(24.dp),
            )
        }
    }
}
