package com.quicknet.mytodo.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.quicknet.mytodo.data.Prefs
import com.quicknet.mytodo.service.TodoForegroundService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * AlarmManager entries do not survive a reboot (or this app being
 * updated/reinstalled), so every alarm must be re-armed from scratch
 * whenever that happens.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!Prefs.isConfigured(context)) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(15_000) {
                    AlarmScheduler.syncAndScheduleAll(context)
                }
            } finally {
                pendingResult.finish()
            }
        }

        TodoForegroundService.startIfEnabled(context)
    }
}
