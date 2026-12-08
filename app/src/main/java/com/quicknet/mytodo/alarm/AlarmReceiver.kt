package com.quicknet.mytodo.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import com.quicknet.mytodo.data.Prefs
import com.quicknet.mytodo.data.TodoRepository
import com.quicknet.mytodo.util.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Fires every time a to-do's AlarmManager.setAlarmClock() trigger goes
 * off. Shows the notification immediately (no network dependency, so it
 * is never late), then re-checks the server so it can decide whether to
 * arm the next repeat (every 2 minutes) — this means Snoozing or
 * postponing from the web app / another device also stops the Android
 * repeats within one cycle.
 */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val todoId = intent.getIntExtra(AlarmScheduler.EXTRA_TODO_ID, -1)
        if (todoId == -1) return
        val title = intent.getStringExtra(AlarmScheduler.EXTRA_TODO_TITLE) ?: ""
        val time = intent.getStringExtra(AlarmScheduler.EXTRA_TODO_TIME)

        // Show right away — this must never wait on the network.
        showNotification(context, todoId, title, time)

        // Then double-check with the server before arming the next
        // repeat, in case it was snoozed/completed/postponed elsewhere.
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(9_000) {
                    val repo = TodoRepository(context)
                    val result = repo.today()
                    val items = result.getOrNull()?.items
                    if (items == null) {
                        // Network hiccup — keep repeating on the existing
                        // schedule rather than silently going quiet.
                        rescheduleRepeat(context, todoId, title, time)
                        return@withTimeoutOrNull
                    }
                    val current = items.find { it.id == todoId }
                    val stillDue = current != null &&
                        current.isPending &&
                        current.notify_enabled &&
                        !current.alarm_stopped

                    if (stillDue) {
                        rescheduleRepeat(context, todoId, current!!.title, current.time)
                    } else {
                        AlarmScheduler.cancelOne(context, todoId)
                        val scheduled = Prefs.getScheduledIds(context).toMutableSet()
                        scheduled.remove(todoId)
                        Prefs.setScheduledIds(context, scheduled)
                    }
                    // Piggyback a full re-sync too, so anything else due
                    // around the same time is caught/corrected as well.
                    AlarmScheduler.applySchedule(context, items)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun rescheduleRepeat(context: Context, id: Int, title: String, time: String?) {
        val next = System.currentTimeMillis() + REPEAT_MS
        AlarmScheduler.scheduleOne(context, id, title, time ?: "", next)
    }

    private fun showNotification(context: Context, todoId: Int, title: String, time: String?) {
        NotificationHelper.createChannels(context)
        val notification = NotificationHelper.buildReminderNotification(
            context, todoId, title, com.quicknet.mytodo.util.DateTimeUtils.formatTime12(time)
        )
        NotificationManagerCompat.from(context).notify(NotificationHelper.notificationId(todoId), notification)
        playAlarmSound(context)
    }

    /** Plays the device's normal notification/alarm sound once, on top of whatever the notification channel already does. */
    private fun playAlarmSound(context: Context) {
        try {
            val uri = RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_NOTIFICATION)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val ringtone = RingtoneManager.getRingtone(context, uri)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                ringtone.audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            }
            ringtone.play()
        } catch (e: Exception) {
            // Non-fatal — the notification's own channel sound still plays.
        }
    }

    companion object {
        const val REPEAT_MS = 2 * 60 * 1000L // 2 minutes
    }
}
