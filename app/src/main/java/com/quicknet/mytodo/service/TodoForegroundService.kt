package com.quicknet.mytodo.service

import android.app.Service
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.quicknet.mytodo.R
import com.quicknet.mytodo.alarm.AlarmScheduler
import com.quicknet.mytodo.data.Prefs
import com.quicknet.mytodo.ui.MainActivity
import com.quicknet.mytodo.util.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * An always-running, very low priority foreground service whose only
 * purpose is reliability: it keeps this app's process alive so
 * AlarmManager callbacks run promptly, and it re-syncs/re-arms alarms
 * every few minutes as a safety net on top of WorkManager (whose
 * periodic jobs can be delayed tens of minutes by Android, especially
 * on battery-restrictive OEM builds). The notification it shows is
 * intentionally minimal (IMPORTANCE_MIN, no sound) — it is not the
 * reminder notification itself.
 */
class TodoForegroundService : Service() {

    private var job: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = NotificationCompat.Builder(this, NotificationHelper.CHANNEL_SERVICE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.app_name))
            .setContentText("Keeping your reminders running in the background")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .setContentIntent(
                android.app.PendingIntent.getActivity(
                    this, 0, Intent(this, MainActivity::class.java),
                    android.app.PendingIntent.FLAG_IMMUTABLE
                )
            )
            .build()

        ServiceCompat.startForeground(
            this, FOREGROUND_ID, notification,
            android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        )

        if (job == null) {
            job = scope.launch {
                while (true) {
                    try {
                        AlarmScheduler.syncAndScheduleAll(this@TodoForegroundService)
                    } catch (e: Exception) {
                        // Shouldn't happen against a local database — try again next tick regardless.
                    }
                    delay(TICK_MS)
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        job?.cancel()
        job = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?) = null

    companion object {
        private const val FOREGROUND_ID = 999_001
        private const val TICK_MS = 5 * 60 * 1000L // re-sync every 5 minutes

        fun startIfEnabled(context: Context) {
            if (!Prefs.isForegroundServiceEnabled(context)) return
            val intent = Intent(context, TodoForegroundService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, TodoForegroundService::class.java))
        }
    }
}
