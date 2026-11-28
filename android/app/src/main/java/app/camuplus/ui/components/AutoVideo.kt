package app.camuplus.ui.components

import android.content.Context
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.viewinterop.AndroidView
import app.camuplus.R

/**
 * The Auto Leave / Auto Approve demo clip. It plays muted, fit inside a white rounded box (so the
 * clip's own white background is seamless), and loops with a 2-second pause after each play.
 * The box is always white: invisible on a light background, a clean card on a dark one.
 */
@Composable
fun AutoVideo(modifier: Modifier = Modifier, shape: Shape = CardShape) {
    val holder = remember { VideoHolder() }
    DisposableEffect(Unit) { onDispose { holder.release() } }
    Box(modifier.clip(shape).background(Color.White)) {
        AndroidView(
            factory = { ctx -> TextureView(ctx).also { holder.attach(ctx, it) } },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** Owns the TextureView surface + MediaPlayer, keeps the video fit-centred, and loops it with a gap. */
private class VideoHolder : TextureView.SurfaceTextureListener {
    private var player: MediaPlayer? = null
    private var surface: Surface? = null
    private var activeSurfaceTexture: SurfaceTexture? = null
    private var view: TextureView? = null
    private var context: Context? = null
    private val main = Handler(Looper.getMainLooper())
    private var prepared = false
    private var viewW = 0
    private var viewH = 0
    private var videoW = 0
    private var videoH = 0

    fun attach(ctx: Context, tv: TextureView) {
        release()
        context = ctx
        view = tv
        tv.surfaceTextureListener = this
        tv.isOpaque = false
        if (tv.isAvailable) {
            tv.surfaceTexture?.let { onSurfaceTextureAvailable(it, tv.width, tv.height) }
        }
    }

    override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
        activeSurfaceTexture = st
        viewW = width; viewH = height
        val ctx = context ?: return
        main.removeCallbacksAndMessages(null)
        releasePlayer()
        releaseSurface()
        try {
            val videoSurface = Surface(st)
            surface = videoSurface
            val mp = MediaPlayer()
            player = mp
            ctx.resources.openRawResourceFd(R.raw.auto_leave).use { source ->
                mp.setDataSource(source.fileDescriptor, source.startOffset, source.length)
            }
            mp.setSurface(videoSurface)
            mp.setVolume(0f, 0f)
            mp.setOnVideoSizeChangedListener { _, w, h -> videoW = w; videoH = h; applyTransform() }
            mp.setOnPreparedListener { preparedPlayer ->
                if (player !== preparedPlayer || activeSurfaceTexture !== st) return@setOnPreparedListener
                prepared = true
                try {
                    preparedPlayer.start()
                } catch (e: Exception) {
                    Log.e(TAG, "Unable to start auto video", e)
                    releasePlayer(preparedPlayer)
                }
            }
            mp.setOnCompletionListener { p ->
                main.postDelayed({
                    if (player === p && prepared && activeSurfaceTexture === st) {
                        try {
                            p.seekTo(0)
                            p.start()
                        } catch (e: Exception) {
                            Log.e(TAG, "Unable to replay auto video", e)
                            releasePlayer(p)
                        }
                    }
                }, 2000)
            }
            mp.setOnErrorListener { failedPlayer, what, extra ->
                Log.e(TAG, "Auto video playback failed (what=$what, extra=$extra)")
                releasePlayer(failedPlayer)
                true
            }
            mp.prepareAsync()
        } catch (e: Exception) {
            Log.e(TAG, "Unable to initialize auto video", e)
            releasePlayer()
            releaseSurface()
        }
    }

    /** Fit-centre the video inside the view (letterbox), so nothing is cropped. */
    private fun applyTransform() {
        val tv = view ?: return
        if (viewW == 0 || viewH == 0 || videoW == 0 || videoH == 0) return
        val scale = minOf(viewW.toFloat() / videoW, viewH.toFloat() / videoH)
        val scaledW = videoW * scale
        val scaledH = videoH * scale
        val m = Matrix()
        m.setScale(scaledW / viewW, scaledH / viewH, viewW / 2f, viewH / 2f)
        tv.setTransform(m)
        tv.invalidate()
    }

    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {
        viewW = width; viewH = height; applyTransform()
    }

    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
        if (activeSurfaceTexture === st) {
            releasePlayback()
            activeSurfaceTexture = null
        }
        return true
    }
    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}

    fun release() {
        view?.surfaceTextureListener = null
        releasePlayback()
        activeSurfaceTexture = null
        view = null
        context = null
    }

    private fun releasePlayback() {
        main.removeCallbacksAndMessages(null)
        releasePlayer()
        releaseSurface()
        viewW = 0
        viewH = 0
        videoW = 0
        videoH = 0
    }

    private fun releaseSurface() {
        try {
            surface?.release()
        } catch (e: Exception) {
            Log.e(TAG, "Unable to release auto video surface", e)
        }
        surface = null
    }

    private fun releasePlayer(target: MediaPlayer? = player) {
        if (target == null) return
        if (player === target) {
            player = null
            prepared = false
        }
        try {
            target.release()
        } catch (e: Exception) {
            Log.e(TAG, "Unable to release auto video player", e)
        }
    }

    private companion object {
        const val TAG = "AutoVideo"
    }
}
