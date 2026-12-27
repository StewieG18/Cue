package com.jhouanese.cue.data.local

import androidx.room.Embedded
import androidx.room.Relation

data class TaskSnapshot(
    @Embedded val task: Task,
    @Relation(parentColumn = "id", entityColumn = "taskId")
    val reminders: List<Reminder>,
    @Relation(parentColumn = "id", entityColumn = "taskId")
    val subtasks: List<Subtask>,
)
