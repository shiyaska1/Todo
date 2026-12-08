package com.quicknet.mytodo.data

/**
 * Mirrors exactly what api/functions.php's todo_row_to_array() returns.
 * Kept as the single source of truth for the to-do shape on the Android
 * side — the PHP backend is untouched, so this must track it.
 */
data class TodoDto(
    val id: Int,
    val title: String,
    val date: String?,
    val time: String?, // "HH:MM:SS" or null
    val sort_order: Int,
    val manual_sort: Boolean,
    val status: String, // "pending" | "completed"
    val is_template: Boolean,
    val comment: String?,
    val attachment_path: String?, // relative to the server's /api/ folder
    val attachment_type: String?, // "image" | "video" | "voice" | "file"
    val original_date: String?,
    val carried_count: Int,
    val alarm_stopped: Boolean,
    val notify_enabled: Boolean,
    val created_at: String?,
    val updated_at: String?,
    val completed_at: String?
) : java.io.Serializable {
    val isPending: Boolean get() = status == "pending"
    val isCompleted: Boolean get() = status == "completed"

    /** "HH:MM" for display, or null. */
    fun timeShort(): String? = time?.let { if (it.length >= 5) it.substring(0, 5) else it }
}

data class TodayData(val date: String, val items: List<TodoDto>)
data class CreateResult(val id: Int)
data class CopyResult(val created: Int, val dates: List<String>)

data class ApiEnvelope<T>(
    val ok: Boolean,
    val data: T? = null,
    val error: String? = null,
    val message: String? = null
) {
    fun messageOrError(): String = message ?: error ?: "Unknown server error"
}

// ---- Request bodies for the two JSON-body actions ----
data class ReorderBody(val ids: List<String>)

data class CopyTemplatesBody(
    val ids: List<Int>,
    val scope: String, // "day" | "week" | "month" | "year" | "dates"
    val date: String? = null,
    val month: Int? = null,
    val year: Int? = null,
    val dates: List<String>? = null
)
