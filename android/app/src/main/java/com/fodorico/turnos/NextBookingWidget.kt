package com.fodorico.turnos

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.fodorico.turnos.domain.MyBooking
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** A home screen widget for customers with their next booking: the day and time, the service and
 *  the business. It keeps the soonest active booking the app read; a tap opens it. */
class NextBookingWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { manager.updateAppWidget(it, views(context)) }
    }

    companion object {
        private const val PREFS = "turnos.next_widget"

        /** Called each time the app reads one of the customer's bookings. */
        fun seen(context: Context, token: String, booking: MyBooking) {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val now = Instant.now().toEpochMilli()
            val keptToken = prefs.getString("token", null)
            val keptStarts = prefs.getLong("starts", 0L)
            val upcoming = booking.status.active && booking.endsAt.toEpochMilli() > now
            when {
                upcoming && (keptToken == null || keptToken == token || keptStarts < now || booking.startsAt.toEpochMilli() < keptStarts) -> {
                    val zone = booking.timezone ?: ZoneId.systemDefault()
                    prefs.edit()
                        .putString("token", token)
                        .putLong("starts", booking.startsAt.toEpochMilli())
                        .putLong("ends", booking.endsAt.toEpochMilli())
                        .putString("when", DateTimeFormatter.ofPattern("EEE d/M · HH:mm").format(booking.startsAt.atZone(zone)))
                        .putString("what", "${booking.serviceName} · ${booking.businessName}")
                        .apply()
                }
                !upcoming && keptToken == token -> prefs.edit().clear().apply()
                else -> return
            }
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, NextBookingWidget::class.java))
            if (ids.isNotEmpty()) ids.forEach { manager.updateAppWidget(it, views(context)) }
        }

        private fun views(context: Context): RemoteViews {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val views = RemoteViews(context.packageName, R.layout.widget_next)
            val token = prefs.getString("token", null)
            val still = prefs.getLong("ends", 0L) > Instant.now().toEpochMilli()
            if (token != null && still) {
                views.setTextViewText(R.id.next_when, prefs.getString("when", ""))
                views.setTextViewText(R.id.next_what, prefs.getString("what", ""))
            } else {
                views.setTextViewText(R.id.next_when, context.getString(R.string.next_widget_none))
                views.setTextViewText(R.id.next_what, context.getString(R.string.next_widget_hint))
            }
            val open = Intent(context, MainActivity::class.java)
                .setAction(Intent.ACTION_VIEW)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .apply { if (token != null && still) putExtra(Reminders.EXTRA_TOKEN, token) else putExtra("open", "my_bookings") }
            views.setOnClickPendingIntent(
                R.id.next_root,
                PendingIntent.getActivity(context, 8, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
            )
            return views
        }
    }
}
