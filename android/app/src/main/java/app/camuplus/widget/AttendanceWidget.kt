package app.camuplus.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.widget.RemoteViews
import androidx.core.content.res.ResourcesCompat
import app.camuplus.MainActivity
import app.camuplus.R
import app.camuplus.data.CamuJson
import app.camuplus.data.Snapshot
import java.io.File
import kotlin.math.roundToInt

/** Home-screen widget: overall attendance as a ring gauge, in the style of Apple's battery widget. */
class AttendanceWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        ids.forEach { render(context, mgr, it) }
    }

    companion object {
        /** Redraw every placed widget — called after a sync writes new data. */
        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context) ?: return
            val ids = mgr.getAppWidgetIds(ComponentName(context, AttendanceWidget::class.java))
            ids.forEach { render(context, mgr, it) }
        }

        private fun render(context: Context, mgr: AppWidgetManager, id: Int) {
            val snap = loadSnapshot(context)
            val a = snap?.attendance
            val views = RemoteViews(context.packageName, R.layout.widget_attendance)
            views.setImageViewBitmap(R.id.widget_image, draw(context, a?.percent, a?.present, a?.total))

            val open = Intent(context, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
            val pi = PendingIntent.getActivity(
                context, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            views.setOnClickPendingIntent(R.id.widget_image, pi)
            mgr.updateAppWidget(id, views)
        }

        private fun loadSnapshot(context: Context): Snapshot? = runCatching {
            val f = File(context.filesDir, "snapshot.json")
            if (!f.exists()) null else CamuJson.decodeFromString(Snapshot.serializer(), f.readText())
        }.getOrNull()

        // Palette, following the app's saved theme (System → device setting).
        private fun isDark(context: Context): Boolean {
            val theme = context.getSharedPreferences("settings", Context.MODE_PRIVATE).getString("theme", "System")
            return when (theme) {
                "Light" -> false
                "Dark" -> true
                else -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            }
        }

        private fun draw(context: Context, percent: Double?, present: Int?, total: Int?): Bitmap {
            val dark = isDark(context)
            val canvasColor = if (dark) 0xFF141C22.toInt() else 0xFFEAEFF2.toInt()
            val ink = if (dark) 0xFFEAF0F4.toInt() else 0xFF15202B.toInt()
            val inkSoft = if (dark) 0xFF97A6B2.toInt() else 0xFF55636F.toInt()
            val track = if (dark) 0x33FFFFFF else 0x2915202B
            val good = if (dark) 0xFF4CC9A6.toInt() else 0xFF17876E.toInt()
            val warn = if (dark) 0xFFE3A948.toInt() else 0xFFB0721A.toInt()
            val bad = if (dark) 0xFFF06A52.toInt() else 0xFFC2412D.toInt()

            val size = 480
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val font = runCatching { ResourcesCompat.getFont(context, R.font.allo) }.getOrNull() ?: Typeface.DEFAULT

            // Rounded background.
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = canvasColor }
            val r = size * 0.19f
            c.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), r, r, bgPaint)

            val pct = (percent ?: 0.0).coerceIn(0.0, 100.0)
            val statusColor = when { pct >= 80 -> good; pct >= 75 -> warn; else -> bad }

            // Ring.
            val stroke = size * 0.11f
            val pad = size * 0.16f
            val ring = RectF(pad, pad, size - pad, size - pad)
            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = stroke; color = track; strokeCap = Paint.Cap.ROUND
            }
            c.drawArc(ring, 0f, 360f, false, trackPaint)
            if (percent != null) {
                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = stroke; color = statusColor; strokeCap = Paint.Cap.ROUND
                }
                c.drawArc(ring, -90f, (pct / 100.0 * 360.0).toFloat(), false, fillPaint)
            }

            // Centre: big percentage.
            val cx = size / 2f
            val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink; typeface = Typeface.create(font, Typeface.BOLD); textAlign = Paint.Align.CENTER
                textSize = size * 0.26f
            }
            val numText = if (percent == null) "--" else "${pct.roundToInt()}%"
            c.drawText(numText, cx, cx + numPaint.textSize * 0.34f, numPaint)

            // Caption under the number.
            val capPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkSoft; typeface = font; textAlign = Paint.Align.CENTER; textSize = size * 0.072f
            }
            val caption = if (percent == null || present == null || total == null) "Attendance" else "$present / $total"
            c.drawText(caption, cx, cx + size * 0.20f, capPaint)

            return bmp
        }
    }
}
