package com.quicknet.mytodo.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * The on-device table that now holds every to-do, template, and history
 * entry. The app is fully offline — this SQLite database (via Room) is
 * the only source of truth; there is no server and no network call
 * anywhere in the app.
 */
@Entity(tableName = "todos")
data class TodoEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val date: String?, // "yyyy-MM-dd", or null for a template (no fixed date)
    val time: String?, // "HH:mm:ss", or null
    val sortOrder: Int,
    val manualSort: Boolean,
    val status: String, // "pending" | "completed"
    val isTemplate: Boolean,
    val comment: String?,
    val attachmentPath: String?, // absolute path under this app's own files dir
    val attachmentType: String?, // "image" | "video" | "voice"
    val originalDate: String?, // the date it was first created for, before any carry-forward
    val carriedCount: Int,
    val alarmStopped: Boolean,
    val notifyEnabled: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val completedAt: Long?
)
