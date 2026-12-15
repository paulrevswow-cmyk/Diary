package app.dadsdiary.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import app.dadsdiary.MainActivity
import app.dadsdiary.R
import app.dadsdiary.settings.AppSettings
import java.time.ZonedDateTime

/**
 * The evening "today's report is due" reminder. An inexact daily alarm (no special permission,
 * kind to the battery: it may be a few minutes late) wakes [ReminderReceiver], which only shows
 * the notification if there's no diary entry for today yet, then sets the next day's alarm.
 */
object Reminders {
    const val ACTION_REMIND = "app.dadsdiary.REMIND"
    const val EXTRA_OPEN_REPORT = "open_report"
    private const val CHANNEL = "daily_reminder"
    private const val NOTIFICATION_ID = 1

    /** Sets (or clears) the next alarm to match the settings. Safe to call any time. */
    fun schedule(context: Context) {
        val settings = AppSettings.get(context)
        val alarms = context.getSystemService(AlarmManager::class.java)
        val pending = alarmIntent(context)
        alarms.cancel(pending)
        if (!settings.reminderOn.value) return
        val at = ReminderTime.next(ZonedDateTime.now(), settings.reminderTime.value)
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toInstant().toEpochMilli(), pending)
    }

    private fun alarmIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, 0,
        Intent(context, ReminderReceiver::class.java).setAction(ACTION_REMIND),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** False on Android 13+ until Dad allows notifications, or if he's turned them off for the app. */
    fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
    }

    fun show(context: Context) {
        if (!canNotify(context)) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Daily reminder", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "A nudge in the evening if today's report hasn't been filed."
            },
        )
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_OPEN_REPORT, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = android.app.Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_report)
            .setContentTitle("Mission Log")
            .setContentText("Today's report is due, Agent. Tap to report in.")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    /** Once today's report is written, a reminder still showing is no longer needed. */
    fun clear(context: Context) = context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
}
