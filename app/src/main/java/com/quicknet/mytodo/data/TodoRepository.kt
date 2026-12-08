package com.quicknet.mytodo.data

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File

/**
 * Thin wrapper around [TodoApi] that centralizes error handling (every
 * call returns a [Result]) and multipart/attachment plumbing, so UI code
 * never touches Retrofit/OkHttp types directly.
 */
class TodoRepository(private val context: Context) {

    private fun api(): TodoApi =
        ApiClient.get(context) ?: throw IllegalStateException("Server address not configured yet.")

    private fun text(value: String): RequestBody = value.toRequestBody("text/plain".toMediaTypeOrNull())

    @Suppress("UNCHECKED_CAST")
    private suspend fun <T> call(block: suspend (TodoApi) -> ApiEnvelope<T>): Result<T> = withContext(Dispatchers.IO) {
        try {
            val resp = block(api())
            if (resp.ok) {
                // Some actions (complete/delete/stop_alarm/...) return no "data"
                // at all — fine for Result<Unit> callers that only check success.
                Result.success(resp.data as T)
            } else {
                Result.failure(Exception(resp.messageOrError()))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun today(): Result<TodayData> = call { it.today() }
    suspend fun day(date: String): Result<TodayData> = call { it.day(date = date) }
    suspend fun history(start: String, end: String): Result<List<TodoDto>> = call { it.history(start = start, end = end) }
    suspend fun templates(): Result<List<TodoDto>> = call { it.templates() }

    suspend fun create(
        title: String,
        date: String?,
        time: String?,
        isTemplate: Boolean,
        notifyEnabled: Boolean,
        attachment: AttachmentFile?
    ): Result<CreateResult> = call {
        it.create(
            title = text(title),
            date = date?.let { d -> text(d) },
            time = time?.let { t -> text(t) },
            isTemplate = text(if (isTemplate) "1" else "0"),
            notifyEnabled = text(if (notifyEnabled) "1" else "0"),
            attachment = attachment?.toMultipart()
        )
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
        it.update(
            id = text(id.toString()),
            title = title?.let { v -> text(v) },
            date = date?.let { v -> text(v) },
            time = time?.let { v -> text(v) },
            comment = comment?.let { v -> text(v) },
            notifyEnabled = notifyEnabled?.let { v -> text(if (v) "1" else "0") },
            attachment = attachment?.toMultipart()
        )
    }

    suspend fun complete(id: Int): Result<Unit> = call { it.complete(id) }
    suspend fun uncomplete(id: Int): Result<Unit> = call { it.uncomplete(id) }
    suspend fun reorder(ids: List<String>): Result<Unit> = call { it.reorder(ReorderBody(ids)) }

    suspend fun postpone(id: Int, date: String, time: String, comment: String): Result<Unit> =
        call { it.postpone(id, date, time, comment) }

    suspend fun stopAlarm(id: Int): Result<Unit> = call { it.stopAlarm(id) }

    suspend fun deleteSingle(id: Int): Result<Unit> = call { it.delete(mapOf("scope" to "single", "id" to id.toString())) }
    suspend fun deleteTemplate(id: Int): Result<Unit> = call { it.delete(mapOf("scope" to "template", "id" to id.toString())) }
    suspend fun deleteDay(date: String): Result<Unit> = call { it.delete(mapOf("scope" to "day", "date" to date)) }
    suspend fun deleteWeek(date: String): Result<Unit> = call { it.delete(mapOf("scope" to "week", "date" to date)) }
    suspend fun deleteMonth(year: Int, month: Int): Result<Unit> =
        call { it.delete(mapOf("scope" to "month", "year" to year.toString(), "month" to month.toString())) }
    suspend fun deleteYear(year: Int): Result<Unit> = call { it.delete(mapOf("scope" to "year", "year" to year.toString())) }
    suspend fun deleteAll(): Result<Unit> = call { it.delete(mapOf("scope" to "all", "confirm" to "1")) }

    suspend fun copyTemplates(ids: List<Int>, body: CopyTemplatesBody): Result<CopyResult> =
        call { it.copyTemplates(body.copy(ids = ids)) }

    /** Builds the absolute URL for an attachment path the server returned (e.g. "uploads/2026/12/x.jpg"). */
    fun attachmentUrl(relativePath: String): String = Prefs.getApiBaseUrl(context) + relativePath

    /** A file ready to upload, already copied to app-local storage so a content:// Uri permission expiring mid-upload can't break it. */
    class AttachmentFile(private val file: File, private val mimeType: String) {
        fun toMultipart(): MultipartBody.Part {
            val body = file.asRequestBody(mimeType.toMediaTypeOrNull())
            return MultipartBody.Part.createFormData("attachment", file.name, body)
        }

        companion object {
            fun fromUri(context: Context, uri: Uri, suggestedExtension: String): AttachmentFile? {
                return try {
                    val resolver = context.contentResolver
                    val mime = resolver.getType(uri)
                        ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(suggestedExtension)
                        ?: "application/octet-stream"
                    val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: suggestedExtension
                    val outFile = File(context.cacheDir, "upload_${System.currentTimeMillis()}.$ext")
                    resolver.openInputStream(uri)?.use { input ->
                        outFile.outputStream().use { output -> input.copyTo(output) }
                    }
                    if (!outFile.exists() || outFile.length() == 0L) return null
                    AttachmentFile(outFile, mime)
                } catch (e: Exception) {
                    null
                }
            }
        }
    }
}
