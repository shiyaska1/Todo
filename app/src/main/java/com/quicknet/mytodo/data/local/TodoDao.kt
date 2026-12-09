package com.quicknet.mytodo.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update

@Dao
interface TodoDao {

    // No ORDER BY here on purpose — final ordering (manual-drag order vs.
    // default date/time order, completed-always-last) is decided in
    // TodoRepository, where it's far easier to express correctly than as
    // one SQL ORDER BY clause.
    @Query("SELECT * FROM todos WHERE isTemplate = 0 AND date = :date")
    suspend fun getByDate(date: String): List<TodoEntity>

    @Query("SELECT * FROM todos WHERE isTemplate = 0 AND status = 'pending' AND date < :date")
    suspend fun getOverduePending(date: String): List<TodoEntity>

    @Query("SELECT * FROM todos WHERE isTemplate = 0 AND date BETWEEN :start AND :end")
    suspend fun getHistory(start: String, end: String): List<TodoEntity>

    @Query("SELECT * FROM todos WHERE isTemplate = 1 ORDER BY sortOrder ASC, id ASC")
    suspend fun getTemplates(): List<TodoEntity>

    @Query("SELECT * FROM todos WHERE id = :id LIMIT 1")
    suspend fun getById(id: Int): TodoEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM todos WHERE isTemplate = 0 AND date = :date")
    suspend fun maxSortOrderForDate(date: String): Int

    @Insert
    suspend fun insert(entity: TodoEntity): Long

    @Update
    suspend fun update(entity: TodoEntity)

    @Query("UPDATE todos SET status = :status, completedAt = :completedAt, updatedAt = :now WHERE id = :id")
    suspend fun setStatus(id: Int, status: String, completedAt: Long?, now: Long)

    @Query("UPDATE todos SET sortOrder = :sortOrder, manualSort = 1, updatedAt = :now WHERE id = :id")
    suspend fun setSortOrder(id: Int, sortOrder: Int, now: Long)

    @Query("UPDATE todos SET date = :date, time = :time, comment = :comment, alarmStopped = 0, updatedAt = :now WHERE id = :id")
    suspend fun postpone(id: Int, date: String, time: String?, comment: String?, now: Long)

    @Query("UPDATE todos SET date = :newDate, carriedCount = carriedCount + 1, manualSort = 0, updatedAt = :now WHERE id = :id")
    suspend fun carryForward(id: Int, newDate: String, now: Long)

    @Query("UPDATE todos SET alarmStopped = 1, updatedAt = :now WHERE id = :id")
    suspend fun stopAlarm(id: Int, now: Long)

    @Query("DELETE FROM todos WHERE id = :id")
    suspend fun deleteById(id: Int)

    @Query("DELETE FROM todos WHERE isTemplate = 0 AND date = :date")
    suspend fun deleteByDate(date: String)

    @Query("DELETE FROM todos WHERE isTemplate = 0 AND date BETWEEN :start AND :end")
    suspend fun deleteByDateRange(start: String, end: String)

    @Query("DELETE FROM todos WHERE isTemplate = 0 AND date LIKE :yearMonthPrefix || '%'")
    suspend fun deleteByYearMonth(yearMonthPrefix: String)

    @Query("DELETE FROM todos WHERE isTemplate = 0 AND date LIKE :yearPrefix || '%'")
    suspend fun deleteByYear(yearPrefix: String)

    @Query("DELETE FROM todos")
    suspend fun deleteAll()
}
