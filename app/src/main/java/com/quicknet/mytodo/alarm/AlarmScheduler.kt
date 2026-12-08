package com.quicknet.mytodo.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import com.quicknet.mytodo.data.Prefs
import com.quicknet.mytodo.data.TodoDto
import com.quicknet.mytodo.data.TodoRepository
import com.quicknet.mytodo.util.DateTimeUtils

/**
 * Single source of truth for arming/disarming reminder alarms. Called
 * from four places that all need the same result: app boot, the
 * periodic background-safety-net worker, the foreground service's own
 * tick, and every time an alarm itself fires (which re-arms everything
 * else too, as an extra layer of resilience).
 *
 * Uses AlarmManager.setAlarmClock() rather than setExactAndAllowWhileIdle()
 * on purpose: it is the one scheduling API that is NOT subject to the
 * Doze/App-Standby exact-alarm throttling (Android treats the app like a
 * real alarm clock app for this call), which is exactly the reliability
 * this app needs — it also shows the small alarm-clock icon in the status
 * bar as a visible confirmation that a reminder is armed.
 */
object AlarmScheduler {
    private const val TAG = "AlarmScheduler"
    const val ACTION_ALARM_FIRE = "com.quicknet.mytodo.ACTION_ALARM_FIRE"
    const val EXTRA_TODO_ID = "todo_id"
    const val EXTRA_TODO_TITLE = "todo_title"
    const val EXTRA_TODO_TIME = "todo_time"

    /** Re-fetches today's list from the server and arms/disarms alarms to match it exactly. */
    suspend fun syncAndScheduleAll(context: Context) {
        if (!Prefs.isConfigured(context)) return
        val repo = TodoRepository(context)
        val result = repo.today()
        val items = result.getOrNull()?.items ?: run {
            Log.w(TAG, "sync failed: ${result.exceptionOrNull()?.message}")
            return
        }
        applySchedule(context, items)
    }

    fun applySchedule(context: Context, items: List<TodoDto>) {
        val previouslyScheduled = Prefs.getScheduledIds(context)
        val stillWanted = mutableSetOf<Int>()
        val now = System.currentTimeMillis()

        for (item in items) {
            if (!item.isPending || !item.notify_enabled || item.alarm_stopped) continue
            val time = item.time ?: continue
            val exactTime = DateTimeUtils.todayAtTimeMillis(time)
            // Already-due items still get armed — a few seconds out — so
            // opening the app (or a boot) catches up on anything missed.
            val triggerAt = if (exactTime <= now) now + 3_000 else exactTime
            scheduleOne(context, item.id, item.title, time, triggerAt)
            stillWanted.add(item.id)
        }

        // Cancel anything that was armed before but no longer qualifies
        // (completed, deleted, postponed off today, notify turned off, etc).
        for (staleId in previouslyScheduled) {
            if (staleId !in stillWanted) cancelOne(context, staleId)
        }
        Prefs.setScheduledIds(context, stillWanted)
    }

    fun scheduleOne(context: Context, id: Int, title: String, time: String, atMillis: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (!am.canScheduleExactAlarms0()) {
            // Still attempt setAlarmClock — it is allowed even without the
            // SCHEDULE_EXACT_ALARM grant on stock Android; some OEM builds
            // may silently downgrade it, which is outside the app's control.
            Log.w(TAG, "Exact alarm permission not granted; attempting setAlarmClock anyway for id=$id")
        }

        val fireIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_ALARM_FIRE
            putExtra(EXTRA_TODO_ID, id)
            putExtra(EXTRA_TODO_TITLE, title)
            putExtra(EXTRA_TODO_TIME, time)
        }
        val firePendingIntent = PendingIntent.getBroadcast(
            context, id, fireIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val showIntent = Intent(context, com.quicknet.mytodo.ui.MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("todo_id", id)
        }
        val showPendingIntent = PendingIntent.getActivity(
            context, 400_000 + id, showIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        am.setAlarmClock(AlarmManager.AlarmClockInfo(atMillis, showPendingIntent), firePendingIntent)
    }

    fun cancelOne(context: Context, id: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val fireIntent = Intent(context, AlarmReceiver::class.java).apply { action = ACTION_ALARM_FIRE }
        val pi = PendingIntent.getBroadcast(
            context, id, fireIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.cancel(pi)
        pi.cancel()
    }

    private fun AlarmManager.canScheduleExactAlarms0(): Boolean =
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) canScheduleExactAlarms() else true
}
