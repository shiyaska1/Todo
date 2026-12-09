package com.quicknet.mytodo.data

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import com.quicknet.mytodo.data.local.AppDatabase
import com.quicknet.mytodo.data.local.TodoEntity
import com.quicknet.mytodo.util.DateTimeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID

/**
 * Everything the app knows lives in this on-device SQLite database
 * (via Room) — there is no server, and this class never makes a network
 * call. It is the single source of truth, and the single place that
 * maps between the DB row shape ([TodoEntity]) and the shape the UI
 * works with ([TodoDto]), and that decides display ordering (manual
 * drag order vs. default date/time order, completed always last).
 */
class TodoRepository(private val context: Context) {

    private val dao = AppDatabase.get(context).todoDao()
    private val isoDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val isoDateTimeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

    private suspend fun <T> call(block: suspend () -> T): Result<T> = withContext(Dispatchers.IO) {
        try {
            Result.success(block())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---- Reads ----

    /** Today's list — also runs the daily housekeeping: unfinished items from earlier dates automatically carry forward to today. */
    suspend fun today(): Result<TodayData> = call {
        val todayIso = DateTimeUtils.todayIso()
        carryForwardOverdue(todayIso)
        TodayData(todayIso, loadAndSort(todayIso))
    }

    suspend fun history(start: String, end: String): Result<List<TodoDto>> = call {
        dao.getHistory(start, end)
            .map { it.toDto() }
            .sortedWith(compareByDescending<TodoDto> { it.date }.thenBy { it.sort_order })
    }

    suspend fun templates(): Result<List<TodoDto>> = call {
        dao.getTemplates().map { it.toDto() }
    }

    // ---- Writes ----

    suspend fun create(
        title: String,
        date: String?,
        time: String?,
        isTemplate: Boolean,
        notifyEnabled: Boolean,
        attachment: AttachmentFile?
    ): Result<CreateResult> = call {
        val now = System.currentTimeMillis()
        val targetDate = if (isTemplate) null else date
        val nextSort = if (targetDate != null) dao.maxSortOrderForDate(targetDate) + 1 else 0
        val entity = TodoEntity(
            title = title,
            date = targetDate,
            time = time,
            sortOrder = nextSort,
            manualSort = false,
            status = "pending",
            isTemplate = isTemplate,
            comment = null,
            attachmentPath = attachment?.path,
            attachmentType = attachment?.type,
            originalDate = targetDate,
            carriedCount = 0,
            alarmStopped = false,
            notifyEnabled = notifyEnabled,
            createdAt = now,
            updatedAt = now,
            completedAt = null
        )
        val id = dao.insert(entity)
        CreateResult(id.toInt())
    }

    suspend fun update(
        id: Int,
        title: String? = null,
        date: String? = null,
        time: String? = null,
        comment: String? = null,
        notifyEnabled: Boolean? = null,
        attachment: AttachmentFile? = null
    ): Result<Unit> = call {
        val existing = dao.getById(id) ?: throw IllegalStateException("To-do not found.")
        val updated = existing.copy(
            title = title ?: existing.title,
            date = if (existing.isTemplate) existing.date else (date ?: existing.date),
            time = time ?: existing.time,
            comment = comment ?: existing.comment,
            notifyEnabled = notifyEnabled ?: existing.notifyEnabled,
            attachmentPath = attachment?.path ?: existing.attachmentPath,
            attachmentType = attachment?.type ?: existing.attachmentType,
            updatedAt = System.currentTimeMillis()
        )
        dao.update(updated)
    }

    suspend fun complete(id: Int): Result<Unit> = call {
        dao.setStatus(id, "completed", System.currentTimeMillis(), System.currentTimeMillis())
    }

    suspend fun uncomplete(id: Int): Result<Unit> = call {
        dao.setStatus(id, "pending", null, System.currentTimeMillis())
    }

    /** Manual drag-reorder: locks in this exact order for the given (pending) ids from now on. */
    suspend fun reorder(ids: List<String>): Result<Unit> = call {
        val now = System.currentTimeMillis()
        ids.forEachIndexed { index, idString ->
            idString.toIntOrNull()?.let { dao.setSortOrder(it, index, now) }
        }
    }

    suspend fun postpone(id: Int, date: String, time: String, comment: String): Result<Unit> = call {
        dao.postpone(id, date, time.ifEmpty { null }, comment.ifEmpty { null }, System.currentTimeMillis())
    }

    suspend fun stopAlarm(id: Int): Result<Unit> = call {
        dao.stopAlarm(id, System.currentTimeMillis())
    }

    suspend fun deleteSingle(id: Int): Result<Unit> = call { dao.deleteById(id) }
    suspend fun deleteTemplate(id: Int): Result<Unit> = call { dao.deleteById(id) }
    suspend fun deleteDay(date: String): Result<Unit> = call { dao.deleteByDate(date) }

    suspend fun deleteWeek(date: String): Result<Unit> = call {
        val (start, end) = weekRange(date)
        dao.deleteByDateRange(start, end)
    }

    suspend fun deleteMonth(year: Int, month: Int): Result<Unit> = call {
        dao.deleteByYearMonth(String.format(Locale.US, "%04d-%02d", year, month))
    }

    suspend fun deleteYear(year: Int): Result<Unit> = call {
        dao.deleteByYear(String.format(Locale.US, "%04d", year))
    }

    suspend fun deleteAll(): Result<Unit> = call { dao.deleteAll() }

    /** Copies the chosen templates onto every date the picked scope covers. */
    suspend fun copyTemplates(ids: List<Int>, body: CopyTemplatesBody): Result<CopyResult> = call {
        val templates = ids.mapNotNull { dao.getById(it) }.filter { it.isTemplate }
        val targetDates = datesForScope(body)
        val now = System.currentTimeMillis()
        var created = 0
        for (targetDate in targetDates) {
            var nextSort = dao.maxSortOrderForDate(targetDate)
            for (template in templates) {
                nextSort += 1
                dao.insert(
                    TodoEntity(
                        title = template.title,
                        date = targetDate,
                        time = template.time,
                        sortOrder = nextSort,
                        manualSort = false,
                        status = "pending",
                        isTemplate = false,
                        comment = null,
                        attachmentPath = template.attachmentPath,
                        attachmentType = template.attachmentType,
                        originalDate = targetDate,
                        carriedCount = 0,
                        alarmStopped = false,
                        notifyEnabled = template.notifyEnabled,
                        createdAt = now,
                        updatedAt = now,
                        completedAt = null
                    )
                )
                created++
            }
        }
        CopyResult(created, targetDates)
    }

    // ---- Internal helpers ----

    private suspend fun loadAndSort(date: String): List<TodoDto> {
        val rows = dao.getByDate(date).map { it.toDto() }
        val pending = rows.filter { it.isPending }
        val completed = rows.filter { it.isCompleted }

        val manualModeOn = pending.any { it.manual_sort }
        val sortedPending = if (manualModeOn) {
            pending.sortedBy { it.sort_order }
        } else {
            pending.sortedWith(
                compareBy<TodoDto> { it.time == null } // items with a time come first
                    .thenBy { it.time }
                    .thenBy { it.sort_order }
            )
        }
        val sortedCompleted = completed.sortedBy { it.completed_at ?: "" }
        return sortedPending + sortedCompleted
    }

    /** "I forget to complete, automatically carry forward to next day." */
    private suspend fun carryForwardOverdue(todayIso: String) {
        val overdue = dao.getOverduePending(todayIso)
        val now = System.currentTimeMillis()
        for (item in overdue) {
            dao.carryForward(item.id, todayIso, now)
        }
    }

    private fun weekRange(dateIso: String): Pair<String, String> {
        val cal = Calendar.getInstance()
        cal.time = isoDateFormat.parse(dateIso) ?: cal.time
        cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
        val start = isoDateFormat.format(cal.time)
        cal.add(Calendar.DAY_OF_MONTH, 6)
        val end = isoDateFormat.format(cal.time)
        return start to end
    }

    private fun datesForScope(body: CopyTemplatesBody): List<String> {
        return when (body.scope) {
            "day" -> listOfNotNull(body.date)
            "week" -> {
                val (start, _) = weekRange(body.date ?: DateTimeUtils.todayIso())
                val cal = Calendar.getInstance()
                cal.time = isoDateFormat.parse(start) ?: cal.time
                (0..6).map {
                    val d = isoDateFormat.format(cal.time)
                    cal.add(Calendar.DAY_OF_MONTH, 1)
                    d
                }
            }
            "month" -> {
                val year = body.year ?: Calendar.getInstance().get(Calendar.YEAR)
                val month = body.month ?: 1
                val cal = Calendar.getInstance()
                cal.set(year, month - 1, 1)
                val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                (1..daysInMonth).map { day -> String.format(Locale.US, "%04d-%02d-%02d", year, month, day) }
            }
            "year" -> {
                val year = body.year ?: Calendar.getInstance().get(Calendar.YEAR)
                val cal = Calendar.getInstance()
                cal.set(year, Calendar.JANUARY, 1)
                val daysInYear = cal.getActualMaximum(Calendar.DAY_OF_YEAR)
                (0 until daysInYear).map {
                    val d = isoDateFormat.format(cal.time)
                    cal.add(Calendar.DAY_OF_MONTH, 1)
                    d
                }
            }
            "dates" -> body.dates.orEmpty()
            else -> listOfNotNull(body.date)
        }
    }

    private fun TodoEntity.toDto(): TodoDto = TodoDto(
        id = id,
        title = title,
        date = date,
        time = time,
        sort_order = sortOrder,
        manual_sort = manualSort,
        status = status,
        is_template = isTemplate,
        comment = comment,
        attachment_path = attachmentPath,
        attachment_type = attachmentType,
        original_date = originalDate,
        carried_count = carriedCount,
        alarm_stopped = alarmStopped,
        notify_enabled = notifyEnabled,
        created_at = isoDateTimeFormat.format(createdAt),
        updated_at = isoDateTimeFormat.format(updatedAt),
        completed_at = completedAt?.let { isoDateTimeFormat.format(it) }
    )

    /** A file already copied into this app's own permanent storage — there is nothing to "upload" any more. */
    class AttachmentFile(val path: String, val type: String) {
        companion object {
            fun fromUri(context: Context, uri: Uri, suggestedExtension: String): AttachmentFile? {
                return try {
                    val resolver = context.contentResolver
                    val mime = resolver.getType(uri)
                        ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(suggestedExtension)
                        ?: "application/octet-stream"
                    val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: suggestedExtension
                    val type = when {
                        mime.startsWith("image/") -> "image"
                        mime.startsWith("video/") -> "video"
                        mime.startsWith("audio/") -> "voice"
                        else -> "file"
                    }
                    val attachmentsDir = File(context.filesDir, "attachments").apply { mkdirs() }
                    val outFile = File(attachmentsDir, "${UUID.randomUUID()}.$ext")
                    resolver.openInputStream(uri)?.use { input ->
                        outFile.outputStream().use { output -> input.copyTo(output) }
                    }
                    if (!outFile.exists() || outFile.length() == 0L) return null
                    AttachmentFile(outFile.absolutePath, type)
                } catch (e: Exception) {
                    null
                }
            }
        }
    }
}
