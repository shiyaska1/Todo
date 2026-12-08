package com.quicknet.mytodo.service

import android.content.Context
import androidx.work.*
import com.quicknet.mytodo.alarm.AlarmScheduler
import com.quicknet.mytodo.data.Prefs
import java.util.concurrent.TimeUnit

/**
 * A second, independent safety net alongside [TodoForegroundService]:
 * WorkManager's periodic jobs survive even if the foreground service
 * itself gets killed by an aggressive OEM battery manager. 15 minutes
 * is the shortest interval Android allows for PeriodicWorkRequest.
 */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (!Prefs.isConfigured(applicationContext)) return Result.success()
        return try {
            AlarmScheduler.syncAndScheduleAll(applicationContext)
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val UNIQUE_NAME = "todo_periodic_sync"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.LINEAR, 1, TimeUnit.MINUTES)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
