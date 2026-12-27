package com.jhouanese.cue.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders WHERE taskId = :taskId ORDER BY triggerMillis, id")
    fun observeForTask(taskId: Long): Flow<List<Reminder>>

    @Query("SELECT * FROM reminders WHERE taskId = :taskId")
    suspend fun getForTask(taskId: Long): List<Reminder>

    @Query("SELECT * FROM reminders WHERE id = :reminderId")
    suspend fun findById(reminderId: Long): Reminder?

    @Query(
        """
        SELECT reminders.* FROM reminders
        INNER JOIN tasks ON tasks.id = reminders.taskId
        WHERE tasks.isDone = 0 AND reminders.triggerMillis > :nowMillis
        ORDER BY reminders.triggerMillis
        """,
    )
    suspend fun getFutureForOpenTasks(nowMillis: Long): List<Reminder>

    @Query("DELETE FROM reminders WHERE taskId = :taskId")
    suspend fun deleteForTask(taskId: Long)

    @Query(
        "SELECT reminders.* FROM reminders JOIN tasks ON tasks.id = reminders.taskId " +
            "WHERE tasks.categoryId = :categoryId",
    )
    suspend fun getForCategory(categoryId: Long): List<Reminder>

    @Insert
    suspend fun insert(reminder: Reminder): Long

    @Delete
    suspend fun delete(reminder: Reminder)
}
