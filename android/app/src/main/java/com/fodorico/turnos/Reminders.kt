package com.fodorico.turnos

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import java.time.Instant

/** Reminders of the customer's bookings, from the phone itself: an alarm that shows a
 *  notification two hours before, and opens the booking when tapped. Nothing is sent anywhere. */
object Reminders {
    private const val CHANNEL = "booking_reminders"
    const val EXTRA_TOKEN = "booking_token"
    private const val EXTRA_TITLE = "title"
    private const val EXTRA_TEXT = "text"

    fun schedule(context: Context, token: String, at: Instant, title: String, text: String) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        // Not exact: a few minutes either way is fine for a reminder, and it needs no permission.
        alarms.set(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), pending(context, token, title, text))
    }

    fun cancel(context: Context, token: String) {
        context.getSystemService(AlarmManager::class.java)?.cancel(pending(context, token, "", ""))
    }

    private fun pending(context: Context, token: String, title: String, text: String): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction("com.fodorico.turnos.REMIND.$token")
            .putExtra(EXTRA_TOKEN, token)
            .putExtra(EXTRA_TITLE, title)
            .putExtra(EXTRA_TEXT, text)
        return PendingIntent.getBroadcast(context, token.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    internal fun show(context: Context, token: String, title: String, text: String) {
        if (!canNotify(context)) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val open = PendingIntent.getActivity(
            context,
            token.hashCode(),
            Intent(context, MainActivity::class.java).putExtra(EXTRA_TOKEN, token).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(token.hashCode(), notification)
    }

    class ReminderReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val token = intent.getStringExtra(EXTRA_TOKEN) ?: return
            show(context, token, intent.getStringExtra(EXTRA_TITLE).orEmpty(), intent.getStringExtra(EXTRA_TEXT).orEmpty())
        }
    }
}
