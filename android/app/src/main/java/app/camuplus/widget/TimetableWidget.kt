package app.camuplus.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.widget.RemoteViews
import app.camuplus.MainActivity
import app.camuplus.R
import app.camuplus.data.CamuJson
import app.camuplus.data.Snapshot
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class TimetableWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        ids.forEach { render(context, mgr, it) }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        mgr: AppWidgetManager,
        id: Int,
        newOptions: android.os.Bundle,
    ) {
        render(context, mgr, id)
    }

    companion object {
        private val timeFormat = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, TimetableWidget::class.java))
            ids.forEach { render(context, mgr, it) }
        }

        private fun render(context: Context, mgr: AppWidgetManager, id: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_timetable)
            val dark = isDark(context)
            views.setInt(
                R.id.widget_container,
                "setBackgroundResource",
                if (dark) R.drawable.widget_timetable_background_dark else R.drawable.widget_timetable_background,
            )
            val ink = if (dark) 0xFFEAF0F4.toInt() else 0xFF15202B.toInt()
            val inkSoft = if (dark) 0xFF97A6B2.toInt() else 0xFF55636F.toInt()
            views.setTextColor(R.id.widget_title, ink)
            views.setTextColor(R.id.widget_subtitle, inkSoft)
            (0 until MAX_ROWS).forEach { index ->
                views.setTextColor(rowSubjectIds[index], ink)
                views.setTextColor(rowDetailIds[index], inkSoft)
                views.setTextColor(rowTimeIds[index], inkSoft)
            }

            val snapshot = loadSnapshot(context)
            val classes = snapshot?.classes.orEmpty()
            val today = LocalDate.now()
            val nextDate = classes
                .asSequence()
                .filter { it.date >= today.toString() }
                .mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() }
                .minOrNull()
            val dayClasses = nextDate?.let { date ->
                classes.filter { it.date == date.toString() }.sortedBy { it.start }
            }.orEmpty()
            val title = when (nextDate) {
                null -> "Timetable"
                today -> "Today"
                today.plusDays(1) -> "Tomorrow"
                else -> nextDate.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale.getDefault())
            }
            views.setTextViewText(R.id.widget_title, title)
            views.setTextViewText(
                R.id.widget_subtitle,
                when {
                    snapshot == null -> "Sync to load your timetable"
                    dayClasses.isEmpty() -> "No upcoming classes"
                    else -> nextDate?.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault())).orEmpty()
                },
            )

            val options = mgr.getAppWidgetOptions(id)
            val availableHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
            val rowCount = when {
                availableHeight >= 230 -> 4
                availableHeight >= 185 -> 3
                availableHeight >= 140 -> 2
                else -> 1
            }
            (0 until MAX_ROWS).forEach { index ->
                val rowId = rowIds[index]
                val item = dayClasses.getOrNull(index)
                val visible = item != null && index < rowCount
                views.setViewVisibility(rowId, if (visible) android.view.View.VISIBLE else android.view.View.GONE)
                if (visible && item != null) {
                    views.setTextViewText(rowTimeIds[index], "${formatTime(item.start)}\n${formatTime(item.end)}")
                    views.setTextViewText(rowSubjectIds[index], item.subject)
                    views.setTextViewText(
                        rowDetailIds[index],
                        listOfNotNull(item.room, item.teacher).joinToString(" · ").ifBlank { item.code.orEmpty() },
                    )
                }
            }

            val open = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                1,
                open,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            views.setOnClickPendingIntent(R.id.widget_container, pendingIntent)
            mgr.updateAppWidget(id, views)
        }

        private fun formatTime(value: String): String =
            runCatching { LocalTime.parse(value).format(timeFormat) }.getOrDefault(value)

        private fun loadSnapshot(context: Context): Snapshot? = runCatching {
            val file = File(context.filesDir, "snapshot.json")
            if (!file.exists()) null else CamuJson.decodeFromString(Snapshot.serializer(), file.readText())
        }.getOrNull()

        private fun isDark(context: Context): Boolean {
            val theme = context.getSharedPreferences("settings", Context.MODE_PRIVATE).getString("theme", "System")
            return when (theme) {
                "Light" -> false
                "Dark" -> true
                else -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                    Configuration.UI_MODE_NIGHT_YES
            }
        }

        private const val MAX_ROWS = 4
        private val rowIds = intArrayOf(R.id.widget_row_1, R.id.widget_row_2, R.id.widget_row_3, R.id.widget_row_4)
        private val rowTimeIds = intArrayOf(R.id.widget_time_1, R.id.widget_time_2, R.id.widget_time_3, R.id.widget_time_4)
        private val rowSubjectIds = intArrayOf(
            R.id.widget_subject_1, R.id.widget_subject_2, R.id.widget_subject_3, R.id.widget_subject_4,
        )
        private val rowDetailIds = intArrayOf(
            R.id.widget_detail_1, R.id.widget_detail_2, R.id.widget_detail_3, R.id.widget_detail_4,
        )
    }
}
