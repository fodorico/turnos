package com.fodorico.turnos

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.fodorico.turnos.domain.TodaySummary
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** A home screen widget with the day: how many bookings, and who comes next. It shows what the
 *  agenda read last; when that isn't today's, it asks to open the app. A tap opens the agenda. */
class TodayWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { manager.updateAppWidget(it, views(context)) }
    }

    companion object {
        private const val PREFS = "turnos.widget"

        /** Keeps the day the agenda just read and redraws the widgets on the home screen. */
        fun save(context: Context, business: String, zone: ZoneId, summary: TodaySummary) {
            val next = summary.next
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("day", LocalDate.now(zone).toString())
                .putString("zone", zone.id)
                .putString("business", business)
                .putInt("count", summary.count)
                .putString("next_time", next?.let { DateTimeFormatter.ofPattern("HH:mm").format(it.startsAt.atZone(zone)) })
                .putString("next_name", next?.customer?.fullName)
                .putLong("next_ends", next?.endsAt?.toEpochMilli() ?: 0L)
                .apply()
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TodayWidget::class.java))
            if (ids.isNotEmpty()) ids.forEach { manager.updateAppWidget(it, views(context)) }
        }

        private fun views(context: Context): RemoteViews {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val zone = runCatching { ZoneId.of(prefs.getString("zone", null)) }.getOrDefault(ZoneId.systemDefault())
            val fresh = prefs.getString("day", null) == LocalDate.now(zone).toString()
            val views = RemoteViews(context.packageName, R.layout.widget_today)
            views.setTextViewText(R.id.widget_business, prefs.getString("business", null) ?: context.getString(R.string.app_name))
            if (fresh) {
                val count = prefs.getInt("count", 0)
                views.setTextViewText(R.id.widget_count, context.resources.getQuantityString(R.plurals.widget_count, count, count))
                val time = prefs.getString("next_time", null)
                val still = prefs.getLong("next_ends", 0L) > Instant.now().toEpochMilli()
                views.setTextViewText(
                    R.id.widget_next,
                    if (time != null && still) context.getString(R.string.widget_next, time, prefs.getString("next_name", "")) else context.getString(R.string.widget_none),
                )
            } else {
                views.setTextViewText(R.id.widget_count, context.getString(R.string.widget_open))
                views.setTextViewText(R.id.widget_next, context.getString(R.string.widget_open_hint))
            }
            val open = Intent(context, MainActivity::class.java)
                .setAction(Intent.ACTION_VIEW)
                .putExtra("open", "panel")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            views.setOnClickPendingIntent(
                R.id.widget_root,
                PendingIntent.getActivity(context, 7, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
            )
            return views
        }
    }
}
