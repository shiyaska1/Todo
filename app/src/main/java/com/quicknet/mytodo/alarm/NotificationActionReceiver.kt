package com.quicknet.mytodo.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.quicknet.mytodo.data.Prefs
import com.quicknet.mytodo.data.TodoRepository
import com.quicknet.mytodo.ui.MainActivity
import com.quicknet.mytodo.util.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Handles the Snooze / Open & Postpone buttons on a reminder notification. */
class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val todoId = intent.getIntExtra(NotificationHelper.EXTRA_TODO_ID, -1)
        if (todoId == -1) return

        NotificationManagerCompat.from(context).cancel(NotificationHelper.notificationId(todoId))
        // Stop repeating locally right away — don't wait for the network
        // round trip, so there's no chance of one more buzz slipping in.
        AlarmScheduler.cancelOne(context, todoId)
        val scheduled = Prefs.getScheduledIds(context).toMutableSet()
        scheduled.remove(todoId)
        Prefs.setScheduledIds(context, scheduled)

        when (intent.action) {
            NotificationHelper.ACTION_SNOOZE -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        withTimeoutOrNull(9_000) {
                            TodoRepository(context).stopAlarm(todoId)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            NotificationHelper.ACTION_OPEN -> {
                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("todo_id", todoId)
                    putExtra("open_postpone", true)
                }
                context.startActivity(openIntent)
            }
        }
    }
}
