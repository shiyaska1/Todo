package com.quicknet.mytodo.data

import android.content.Context
import android.content.SharedPreferences

/**
 * All local app settings in one place: the server address (pointing at
 * the same PHP backend the web PWA uses) and a couple of onboarding/
 * bookkeeping flags. Deliberately simple SharedPreferences — there is
 * no local database; the server is always the source of truth, exactly
 * like the web app.
 */
object Prefs {
    private const val FILE = "mytodo_prefs"
    private const val KEY_SERVER_URL = "server_root_url"
    private const val KEY_ONBOARDED = "onboarded"
    private const val KEY_SCHEDULED_IDS = "scheduled_alarm_ids"
    private const val KEY_FOREGROUND_SERVICE_ENABLED = "foreground_service_enabled"

    private fun sp(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** e.g. "https://yourdomain.com/todo/todo-app/" — always ends with "/". */
    fun getServerRootUrl(context: Context): String = sp(context).getString(KEY_SERVER_URL, "") ?: ""

    fun setServerRootUrl(context: Context, url: String) {
        var u = url.trim()
        if (u.isNotEmpty() && !u.endsWith("/")) u += "/"
        sp(context).edit().putString(KEY_SERVER_URL, u).apply()
    }

    /** What Retrofit's baseUrl should be — the server root plus "api/". */
    fun getApiBaseUrl(context: Context): String {
        val root = getServerRootUrl(context)
        return if (root.isEmpty()) "" else root + "api/"
    }

    fun isConfigured(context: Context): Boolean = getServerRootUrl(context).isNotEmpty()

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
