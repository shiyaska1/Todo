package com.quicknet.mytodo.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.quicknet.mytodo.R
import com.quicknet.mytodo.alarm.NotificationActionReceiver
import com.quicknet.mytodo.ui.MainActivity

object NotificationHelper {
    const val CHANNEL_ALARM = "todo_alarm_channel"
    const val CHANNEL_SERVICE = "todo_service_channel"

    const val EXTRA_TODO_ID = "todo_id"
    const val EXTRA_TODO_TITLE = "todo_title"
    const val ACTION_SNOOZE = "com.quicknet.mytodo.action.SNOOZE"
    const val ACTION_OPEN = "com.quicknet.mytodo.action.OPEN"

    fun createChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val alarmChannel = NotificationChannel(
            CHANNEL_ALARM,
            context.getString(R.string.channel_alarm_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_alarm_desc)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 400, 200, 400, 200, 400)
            setBypassDnd(false)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(alarmChannel)

        val serviceChannel = NotificationChannel(
            CHANNEL_SERVICE,
            context.getString(R.string.channel_service_name),
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = context.getString(R.string.channel_service_desc)
        }
        nm.createNotificationChannel(serviceChannel)
    }

    /**
     * Builds the alarm-style reminder notification for one to-do. Uses a
     * unique notification id per to-do (its own id) so several overdue
     * to-dos each show as their own entry, never merged into one line —
     * Android/the launcher may still group several notifications from the
     * same app under one expandable summary, which is OS behavior outside
     * this app's control, but expanding it still shows each one separately
     * with its own buttons.
     */
    fun buildReminderNotification(context: Context, todoId: Int, title: String, timeShort: String?): android.app.Notification {
        val body = if (!timeShort.isNullOrEmpty()) "$title — $timeShort" else title

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TODO_ID, todoId)
        }
        val openPendingIntent = PendingIntent.getActivity(
            context, 100_000 + todoId, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_SNOOZE
            putExtra(EXTRA_TODO_ID, todoId)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context, 200_000 + todoId, snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val openActionIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_OPEN
            putExtra(EXTRA_TODO_ID, todoId)
        }
        val openActionPendingIntent = PendingIntent.getBroadcast(
            context, 300_000 + todoId, openActionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_ALARM)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.alarm_reminder))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(false)
            .setOngoing(false)
            .setOnlyAlertOnce(false)
            .setVibrate(longArrayOf(0, 400, 200, 400, 200, 400))
            .setContentIntent(openPendingIntent)
            .addAction(0, context.getString(R.string.alarm_snooze), snoozePendingIntent)
            .addAction(0, context.getString(R.string.alarm_postpone), openActionPendingIntent)
            .build()
    }

    fun notificationId(todoId: Int): Int = todoId
}
