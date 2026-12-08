package com.quicknet.mytodo.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object DateTimeUtils {
    private val isoDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun todayIso(): String = isoDateFormat.format(Calendar.getInstance().time)

    fun isoDate(year: Int, month: Int, day: Int): String =
        String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

    fun plusDaysIso(baseIso: String, days: Int): String {
        val cal = Calendar.getInstance()
        cal.time = isoDateFormat.parse(baseIso) ?: cal.time
        cal.add(Calendar.DAY_OF_MONTH, days)
        return isoDateFormat.format(cal.time)
    }

    /** "HH:MM:SS" or "HH:MM" -> today's epoch millis at that time (seconds zeroed if absent). */
    fun todayAtTimeMillis(hms: String): Long {
        val parts = hms.split(":").mapNotNull { it.toIntOrNull() }
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, parts.getOrElse(0) { 0 })
        cal.set(Calendar.MINUTE, parts.getOrElse(1) { 0 })
        cal.set(Calendar.SECOND, parts.getOrElse(2) { 0 })
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    /** "HH:MM:SS" -> "h:MM AM/PM" for display. */
    fun formatTime12(hms: String?): String {
        if (hms.isNullOrEmpty()) return ""
        val parts = hms.split(":").mapNotNull { it.toIntOrNull() }
        val h = parts.getOrElse(0) { 0 }
        val m = parts.getOrElse(1) { 0 }
        val ampm = if (h >= 12) "PM" else "AM"
        val h12 = if (h % 12 == 0) 12 else h % 12
        return String.format(Locale.US, "%d:%02d %s", h12, m, ampm)
    }
}
