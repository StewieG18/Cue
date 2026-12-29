package com.jhouanese.cue.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

private const val TASK_ORDER =
    "ORDER BY deadlineMillis IS NULL, deadlineMillis, createdAt DESC, id DESC"
private const val LIST_ITEMS =
    "SELECT id, title, deadlineMillis, priority, isDone, categoryId FROM tasks"

@Dao
interface TaskDao {
    @Query("SELECT imageName FROM tasks WHERE imageName IS NOT NULL AND categoryId = :categoryId")
    suspend fun imageNamesForCategory(categoryId: Long): List<String>

    @Query("SELECT imageName FROM tasks WHERE imageName IS NOT NULL")
    suspend fun allImageNames(): List<String>

    @Query(
        """
        SELECT COUNT(CASE WHEN deadlineMillis < :now THEN 1 END) AS overdue,
               COUNT(CASE WHEN deadlineMillis >= :start THEN 1 END) AS dueToday,
               COUNT(*) AS total
        FROM tasks
        WHERE isDone = 0 AND deadlineMillis < :end
        """,
    )
    suspend fun todayCounts(start: Long, now: Long, end: Long): TodayCounts

    @Query(
        """
        SELECT t.id, substr(t.title, 1, 160) AS title, t.deadlineMillis, c.colorHex
        FROM tasks AS t JOIN categories AS c ON c.id = t.categoryId
        WHERE t.isDone = 0 AND t.deadlineMillis >= :start AND t.deadlineMillis < :end
        ORDER BY t.deadlineMillis ASC,
                 CASE t.priority WHEN 'HIGH' THEN 0 WHEN 'MEDIUM' THEN 1 ELSE 2 END, t.id
        LIMIT :limit
        """,
    )
    suspend fun openDueBetween(start: Long, end: Long, limit: Int): List<TodayTask>

    @Query(
        """
        SELECT COUNT(*) AS total,
               MIN(CASE WHEN deadlineMillis >= :now THEN deadlineMillis END) AS nextDeadline
        FROM tasks WHERE isDone = 0
        """,
    )
    suspend fun openWidgetSummary(now: Long): OpenWidgetSummary

    @Query(
        """
        SELECT t.id, substr(t.title, 1, 160) AS title, t.deadlineMillis, c.colorHex
        FROM tasks AS t JOIN categories AS c ON c.id = t.categoryId
        WHERE t.isDone = 0
        ORDER BY t.deadlineMillis IS NULL, t.deadlineMillis,
                 CASE t.priority WHEN 'HIGH' THEN 0 WHEN 'MEDIUM' THEN 1 ELSE 2 END, t.id
        LIMIT :limit OFFSET :offset
        """,
    )
    suspend fun openWidgetTasks(limit: Int, offset: Int): List<OpenWidgetTask>

    @Transaction
    @Query("$LIST_ITEMS WHERE isDone = 0 $TASK_ORDER")
    fun observeOpenItems(): Flow<List<TaskListItem>>

    @Transaction
    @Query("$LIST_ITEMS $TASK_ORDER")
    fun observeSearchItems(): Flow<List<TaskListItem>>

    @Transaction
    @Query(
        "$LIST_ITEMS WHERE deadlineMillis >= :start AND deadlineMillis < :end " +
            "ORDER BY deadlineMillis, createdAt DESC, id DESC",
    )
    fun observeMonth(start: Long, end: Long): Flow<List<TaskListItem>>

    @Query("SELECT categoryId, COUNT(*) AS taskCount FROM tasks GROUP BY categoryId")
    fun observeCategoryCounts(): Flow<List<CategoryTaskCount>>

    @Transaction
    @Query("SELECT * FROM tasks $TASK_ORDER")
    fun observeAllWithCategory(): Flow<List<TaskWithCategory>>

    @Transaction
    @Query("SELECT * FROM tasks WHERE isDone = 0 AND deadlineMillis < :nowMillis $TASK_ORDER")
    fun observeOverdue(nowMillis: Long): Flow<List<TaskWithCategory>>

    @Transaction
    @Query(
        """
        SELECT * FROM tasks
        WHERE isDone = 0 AND deadlineMillis >= :nowMillis AND deadlineMillis < :tomorrowStartMillis
        $TASK_ORDER
        """,
    )
    fun observeToday(nowMillis: Long, tomorrowStartMillis: Long): Flow<List<TaskWithCategory>>

    @Transaction
    @Query(
        "SELECT * FROM tasks WHERE isDone = 0 AND deadlineMillis >= :tomorrowStartMillis $TASK_ORDER",
    )
    fun observeUpcoming(tomorrowStartMillis: Long): Flow<List<TaskWithCategory>>

    @Transaction
    @Query("SELECT * FROM tasks WHERE categoryId = :categoryId $TASK_ORDER")
    fun observeByCategory(categoryId: Long): Flow<List<TaskWithCategory>>

    @Transaction
    @Query("SELECT * FROM tasks WHERE instr(lower(title), lower(:titleFragment)) > 0 $TASK_ORDER")
    fun searchByTitle(titleFragment: String): Flow<List<TaskWithCategory>>

    @Transaction
    @Query("SELECT * FROM tasks WHERE isDone = 1 ORDER BY completedAt DESC, id DESC")
    fun observeDone(): Flow<List<TaskWithCategory>>

    @Transaction
    @Query("SELECT * FROM tasks WHERE id = :taskId")
    fun observeById(taskId: Long): Flow<TaskWithCategory?>

    @Query("SELECT * FROM tasks WHERE id = :taskId")
    suspend fun findById(taskId: Long): Task?

    @Transaction
    @Query("SELECT * FROM tasks WHERE id = :taskId")
    suspend fun findSnapshot(taskId: Long): TaskSnapshot?

    @Query("UPDATE tasks SET isDone = 1, completedAt = :completedAt WHERE id = :taskId AND isDone = 0")
    suspend fun markDone(taskId: Long, completedAt: Long): Int

    @Query(
        """
        UPDATE tasks SET isDone = 0, completedAt = NULL
        WHERE id = :taskId AND isDone = 1 AND completedAt = :completedAt
        """,
    )
    suspend fun undoCompletion(taskId: Long, completedAt: Long): Int

    @Query("UPDATE tasks SET isDone = 0, completedAt = NULL WHERE id = :taskId AND isDone = 1")
    suspend fun reopen(taskId: Long): Int

    @Query("SELECT id FROM tasks WHERE categoryId = :categoryId")
    suspend fun getIdsForCategory(categoryId: Long): List<Long>

    @Query("UPDATE tasks SET categoryId = :destinationId WHERE categoryId = :sourceId")
    suspend fun moveToCategory(sourceId: Long, destinationId: Long)

    @Query("DELETE FROM tasks WHERE categoryId = :categoryId")
    suspend fun deleteForCategory(categoryId: Long)

    @Insert
    suspend fun insert(task: Task): Long

    @Update
    suspend fun update(task: Task)

    @Delete
    suspend fun delete(task: Task)
}
