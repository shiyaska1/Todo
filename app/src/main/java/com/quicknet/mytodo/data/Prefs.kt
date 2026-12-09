package com.quicknet.mytodo.data

import android.content.Context
import android.content.SharedPreferences

/**
 * All local app settings in one place. The app works entirely offline —
 * every to-do lives in the on-device SQLite database
 * ([com.quicknet.mytodo.data.local.AppDatabase]); this is just small
 * bookkeeping flags (onboarding done, which alarms are armed, whether
 * the background keep-alive service is wanted).
 */
object Prefs {
    private const val FILE = "mytodo_prefs"
    private const val KEY_ONBOARDED = "onboarded"
    private const val KEY_SCHEDULED_IDS = "scheduled_alarm_ids"
    private const val KEY_FOREGROUND_SERVICE_ENABLED = "foreground_service_enabled"

    private fun sp(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun isOnboarded(context: Context): Boolean = sp(context).getBoolean(KEY_ONBOARDED, false)
    fun setOnboarded(context: Context, value: Boolean) {
        sp(context).edit().putBoolean(KEY_ONBOARDED, value).apply()
    }

    /** Which to-do IDs currently have a scheduled alarm, so stale ones can be cancelled on the next sync. */
    fun getScheduledIds(context: Context): Set<Int> =
        (sp(context).getStringSet(KEY_SCHEDULED_IDS, emptySet()) ?: emptySet())
            .mapNotNull { it.toIntOrNull() }
            .toSet()

    fun setScheduledIds(context: Context, ids: Set<Int>) {
        sp(context).edit().putStringSet(KEY_SCHEDULED_IDS, ids.map { it.toString() }.toSet()).apply()
    }

    /** Default ON: a persistent low-priority "reminders active" notification keeps the process warm on aggressive OEM battery managers. */
    fun isForegroundServiceEnabled(context: Context): Boolean =
        sp(context).getBoolean(KEY_FOREGROUND_SERVICE_ENABLED, true)

    fun setForegroundServiceEnabled(context: Context, enabled: Boolean) {
        sp(context).edit().putBoolean(KEY_FOREGROUND_SERVICE_ENABLED, enabled).apply()
    }
}
