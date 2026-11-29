package app.camuplus.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat
import app.camuplus.R
import app.camuplus.data.CamuJson
import app.camuplus.data.Snapshot
import app.camuplus.ui.components.ButtonKind
import app.camuplus.ui.components.CamuButton
import app.camuplus.ui.components.RootSheet
import app.camuplus.ui.components.pressScale
import app.camuplus.ui.components.rememberHaptics
import app.camuplus.ui.theme.Camu
import app.camuplus.widget.AttendanceWidget
import app.camuplus.widget.TimetableWidget
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

enum class CamuWidget { Attendance, Timetable }

@Composable
fun WidgetAddButton(widget: CamuWidget, onClick: () -> Unit) {
    val p = Camu.colors
    val haptics = rememberHaptics()
    val src = remember { MutableInteractionSource() }
    val label = when (widget) {
        CamuWidget.Attendance -> "Add attendance widget to home screen"
        CamuWidget.Timetable -> "Add timetable widget to home screen"
    }
    Box(
        Modifier
            .padding(start = 6.dp)
            .size(30.dp)
            .pressScale(src)
            .clip(CircleShape)
            .background(p.inkFaint)
            .clickable(src, indication = null, role = Role.Button) { haptics.tick(); onClick() }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Text("+", style = Camu.type.bodyStrong, color = p.ink)
    }
}

@Composable
fun AddWidgetSheet(widget: CamuWidget, visible: Boolean, onClose: () -> Unit) {
    val p = Camu.colors
    val ctx = LocalContext.current
    val mgr = remember(ctx) { AppWidgetManager.getInstance(ctx) }
    val canPin = remember(mgr) { mgr.isRequestPinAppWidgetSupported }
    var requestMessage by remember(widget) { mutableStateOf<String?>(null) }
    LaunchedEffect(visible) {
        if (visible) requestMessage = null
    }

    RootSheet(visible, onClose, heightFraction = null) {
        Text(
            when (widget) {
                CamuWidget.Attendance -> "Attendance widget"
                CamuWidget.Timetable -> "Timetable widget"
            },
            style = Camu.type.title,
            color = p.ink,
            modifier = Modifier.padding(horizontal = 24.dp).padding(top = 8.dp).sheetStagger(0),
        )
        androidx.compose.foundation.layout.BoxWithConstraints(
            Modifier.fillMaxWidth().padding(vertical = 24.dp).sheetStagger(1),
            contentAlignment = Alignment.Center,
        ) {
            // Re-read the snapshot on each open so the preview shows the latest sync.
            val snap = remember(visible) { loadSnapshot(ctx) }
            when (widget) {
                CamuWidget.Attendance -> AttendancePreview(
                    snap,
                    Modifier.size(if (maxWidth < 190.dp) maxWidth else 190.dp)
                        .semantics(mergeDescendants = true) {
                            contentDescription = "Preview of the attendance home-screen widget"
                        },
                )
                CamuWidget.Timetable -> TimetablePreview(
                    snap,
                    Modifier.fillMaxWidth().widthIn(max = 300.dp).aspectRatio(250f / 190f)
                        .semantics(mergeDescendants = true) {
                            contentDescription = "Preview of the timetable home-screen widget"
                        },
                )
            }
        }
        Text(
            when (widget) {
                CamuWidget.Attendance -> "See your overall percentage and attended-class count, refreshed on sync."
                CamuWidget.Timetable -> "See the next day with published classes and up to four class times."
            },
            style = Camu.type.body,
            color = p.inkSoft,
            modifier = Modifier.padding(horizontal = 24.dp).sheetStagger(2),
        )
        Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 20.dp, bottom = 12.dp).sheetStagger(3)) {
            CamuButton(
                "Add to home screen",
                onClick = {
                    val provider = when (widget) {
                        CamuWidget.Attendance -> AttendanceWidget::class.java
                        CamuWidget.Timetable -> TimetableWidget::class.java
                    }
                    requestMessage = try {
                        if (mgr.requestPinAppWidget(ComponentName(ctx, provider), null, null)) {
                            "Your launcher opened its confirmation. The widget is added only if you confirm; dismissing the prompt leaves your home screen unchanged."
                        } else {
                            "Your launcher couldn't start the pin request. Try adding Camu+ from your launcher's Widgets menu."
                        }
                    } catch (_: Exception) {
                        "The pin request failed. Try adding Camu+ from your launcher's Widgets menu."
                    }
                },
                kind = ButtonKind.Primary,
                enabled = canPin,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        val message = requestMessage ?: if (!canPin) {
            "This launcher doesn't support in-app widget pinning. Long-press the home screen and look for Camu+ in Widgets."
        } else null
        if (message != null) {
            Text(
                message,
                style = Camu.type.caption,
                color = p.inkSoft,
                modifier = Modifier.padding(horizontal = 24.dp).semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

@Composable
private fun AttendancePreview(snap: Snapshot?, modifier: Modifier) {
    val ctx = LocalContext.current
    val a = snap?.attendance
    val bmp = remember(a) {
        if (a != null) drawAttendance(ctx, a.percent, a.present, a.total)
        else drawAttendance(ctx, null, null, null)
    }
    AndroidView(
        factory = { c -> LayoutInflater.from(c).inflate(R.layout.widget_attendance, null) },
        update = { v -> (v as ImageView).setImageBitmap(bmp) },
        // The bitmap carries its own rounded corners; the clip just matches them.
        modifier = modifier.clip(RoundedCornerShape(30.dp)),
    )
}

@Composable
private fun TimetablePreview(snap: Snapshot?, modifier: Modifier) {
    val ctx = LocalContext.current
    val dark = remember { isWidgetDark(ctx) }
    AndroidView(
        factory = { c -> LayoutInflater.from(c).inflate(R.layout.widget_timetable, null) },
        update = { v -> populateTimetable(v, snap, dark) },
        modifier = modifier.clip(RoundedCornerShape(20.dp)),
    )
}

private fun loadSnapshot(context: Context): Snapshot? = runCatching {
    val f = File(context.filesDir, "snapshot.json")
    if (!f.exists()) null else CamuJson.decodeFromString(Snapshot.serializer(), f.readText())
}.getOrNull()

// Mirrors the widgets' palette choice (saved theme, System → device setting).
private fun isWidgetDark(context: Context): Boolean =
    when (context.getSharedPreferences("settings", Context.MODE_PRIVATE).getString("theme", "System")) {
        "Light" -> false
        "Dark" -> true
        else -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
    }

private val previewTimeFormat = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

private fun previewTime(value: String): String =
    runCatching { LocalTime.parse(value).format(previewTimeFormat) }.getOrDefault(value)

/** Fills the inflated widget_timetable layout the same way TimetableWidget.render does (3 rows). */
private fun populateTimetable(root: View, snap: Snapshot?, dark: Boolean) {
    val ink = if (dark) 0xFFEAF0F4.toInt() else 0xFF15202B.toInt()
    val inkSoft = if (dark) 0xFF97A6B2.toInt() else 0xFF55636F.toInt()
    root.findViewById<View>(R.id.widget_container).setBackgroundResource(
        if (dark) R.drawable.widget_timetable_background_dark else R.drawable.widget_timetable_background,
    )

    val today = LocalDate.now()
    val classes = snap?.classes.orEmpty()
    val nextDate = classes.asSequence()
        .filter { it.date >= today.toString() }
        .mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() }
        .minOrNull()
    val dayClasses = nextDate?.let { d -> classes.filter { it.date == d.toString() }.sortedBy { it.start } }.orEmpty()
    val title = when (nextDate) {
        null -> "Timetable"
        today -> "Today"
        today.plusDays(1) -> "Tomorrow"
        else -> nextDate.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
    }
    root.findViewById<TextView>(R.id.widget_title).apply { text = title; setTextColor(ink) }
    root.findViewById<TextView>(R.id.widget_subtitle).apply {
        text = when {
            snap == null -> "Sync to load your timetable"
            dayClasses.isEmpty() -> "No upcoming classes"
            else -> nextDate?.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault())).orEmpty()
        }
        setTextColor(inkSoft)
    }

    val rows = intArrayOf(R.id.widget_row_1, R.id.widget_row_2, R.id.widget_row_3, R.id.widget_row_4)
    val times = intArrayOf(R.id.widget_time_1, R.id.widget_time_2, R.id.widget_time_3, R.id.widget_time_4)
    val subjects = intArrayOf(R.id.widget_subject_1, R.id.widget_subject_2, R.id.widget_subject_3, R.id.widget_subject_4)
    val details = intArrayOf(R.id.widget_detail_1, R.id.widget_detail_2, R.id.widget_detail_3, R.id.widget_detail_4)
    // 190 dp tall matches the provider's 3-row threshold.
    val rowCount = 3
    rows.indices.forEach { i ->
        val item = dayClasses.getOrNull(i)
        val show = item != null && i < rowCount
        root.findViewById<View>(rows[i]).visibility = if (show) View.VISIBLE else View.GONE
        if (show && item != null) {
            root.findViewById<TextView>(times[i]).apply {
                text = "${previewTime(item.start)}\n${previewTime(item.end)}"; setTextColor(inkSoft)
            }
            root.findViewById<TextView>(subjects[i]).apply { text = item.subject; setTextColor(ink) }
            root.findViewById<TextView>(details[i]).apply {
                text = listOfNotNull(item.room, item.teacher).joinToString(" · ").ifBlank { item.code.orEmpty() }
                setTextColor(inkSoft)
            }
        }
    }
}

/** Same drawing as AttendanceWidget.draw (private there), so the preview matches the placed widget. */
private fun drawAttendance(context: Context, percent: Double?, present: Int?, total: Int?): Bitmap {
    val dark = isWidgetDark(context)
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

    val r = size * 0.19f
    c.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = canvasColor })

    val pct = (percent ?: 0.0).coerceIn(0.0, 100.0)
    val statusColor = when { pct >= 80 -> good; pct >= 75 -> warn; else -> bad }

    val stroke = size * 0.11f
    val pad = size * 0.16f
    val ring = RectF(pad, pad, size - pad, size - pad)
    c.drawArc(ring, 0f, 360f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = stroke; color = track; strokeCap = Paint.Cap.ROUND
    })
    if (percent != null) {
        c.drawArc(ring, -90f, (pct / 100.0 * 360.0).toFloat(), false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = stroke; color = statusColor; strokeCap = Paint.Cap.ROUND
        })
    }

    val cx = size / 2f
    val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink; typeface = Typeface.create(font, Typeface.BOLD); textAlign = Paint.Align.CENTER
        textSize = size * 0.26f
    }
    c.drawText(if (percent == null) "--" else "${pct.roundToInt()}%", cx, cx + numPaint.textSize * 0.34f, numPaint)

    val capPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = inkSoft; typeface = font; textAlign = Paint.Align.CENTER; textSize = size * 0.072f
    }
    val caption = if (percent == null || present == null || total == null) "Attendance" else "$present / $total"
    c.drawText(caption, cx, cx + size * 0.20f, capPaint)
    return bmp
}
