package com.jhouanese.cue.domain.model

import com.jhouanese.cue.data.local.Priority
import java.io.Serializable

internal data class TaskDetailsDraft(
    val title: String,
    val notes: String,
    val imageName: String?,
    val categoryId: Long,
    val priority: Priority,
    val deadlineMillis: Long?,
    val isDone: Boolean,
    val reminderMinutes: List<Long>,
    val subtasks: List<DraftSubtask>,
) : Serializable

internal data class DraftSubtask(
    val id: Long,
    val title: String,
    val isDone: Boolean,
) : Serializable
