package com.jhouanese.cue.data.local

import androidx.room.Embedded
import androidx.room.Relation

data class TaskWithCategory(
    @Embedded val task: Task,
    @Relation(parentColumn = "categoryId", entityColumn = "id")
    val category: Category,
)

// List screens never need the full notes or the task history.
data class TaskListItem(
    val id: Long,
    val title: String,
    val deadlineMillis: Long?,
    val priority: Priority,
    val isDone: Boolean,
    val categoryId: Long,
    @Relation(parentColumn = "categoryId", entityColumn = "id")
    val category: Category,
)

data class CategoryTaskCount(val categoryId: Long, val taskCount: Int)
