package com.jhouanese.cue

import android.content.Intent
import android.database.sqlite.SQLiteException
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jhouanese.cue.data.local.Priority
import com.jhouanese.cue.data.local.Task
import com.jhouanese.cue.data.repository.TaskRepository
import com.jhouanese.cue.ui.theme.CueTheme
import java.time.Duration
import java.time.ZonedDateTime
import kotlinx.coroutines.launch

class DatabaseCheckActivity : ComponentActivity() {
    private val repository get() = (application as CueApplication).taskRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            CueTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    DatabaseCheckScreen(
                        repository = repository,
                        onOpenHome = {
                            startActivity(
                                Intent(this, MainActivity::class.java).addFlags(
                                    Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,
                                ),
                            )
                            finish()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun DatabaseCheckScreen(repository: TaskRepository, onOpenHome: () -> Unit) {
    val categories by repository.categories.collectAsStateWithLifecycle(initialValue = emptyList())
    val tasks by repository.tasks.collectAsStateWithLifecycle(initialValue = emptyList())
    val sampleCategory = categories.firstOrNull { it.name == "General" } ?: categories.firstOrNull()
    val sampleTitle = stringResource(R.string.database_check_sample_title)
    val reminderTestTitle = stringResource(R.string.database_check_reminder_task)
    val reminderTestTask = tasks.map { it.task }
        .filter { it.title == reminderTestTitle && !it.isDone && it.deadlineMillis != null }
        .maxByOrNull { it.id }
    val coroutineScope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }

    fun saveExamples(action: suspend (Long) -> Unit) {
        val categoryId = sampleCategory?.id ?: return
        if (saving) return
        saving = true
        saveFailed = false
        coroutineScope.launch {
            try {
                action(categoryId)
            } catch (exception: SQLiteException) {
                Log.e("CueDatabaseCheck", "Saving the sample tasks failed", exception)
                saveFailed = true
            } finally {
                saving = false
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().safeDrawingPadding(),
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.database_check_label),
                style = MaterialTheme.typography.headlineSmall,
            )
        }
        item {
            Text(
                text = stringResource(R.string.database_check_categories),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(categories.joinToString { it.name })
        }
        item {
            Button(
                enabled = sampleCategory != null && !saving,
                onClick = {
                    saveExamples { categoryId ->
                        val nowMillis = System.currentTimeMillis()
                        repository.addTask(
                            Task(
                                title = sampleTitle,
                                categoryId = categoryId,
                                deadlineMillis = nowMillis + Duration.ofHours(1).toMillis(),
                                createdAt = nowMillis,
                            ),
                        )
                    }
                },
            ) {
                Text(stringResource(R.string.database_check_add))
            }
        }
        item {
            Button(
                enabled = sampleCategory != null && !saving,
                onClick = {
                    saveExamples { generalId ->
                        val schoolId = categories.firstOrNull { it.name == "School" }?.id ?: generalId
                        val meetingId = categories.firstOrNull { it.name == "Meeting" }?.id ?: generalId
                        repository.addTasks(deadlineExamples(generalId, schoolId, meetingId))
                    }
                },
            ) {
                Text(stringResource(R.string.database_check_add_deadline_examples))
            }
        }
        item {
            OutlinedButton(onClick = onOpenHome, enabled = !saving) {
                Text(stringResource(R.string.database_check_open_home))
            }
        }
        item {
            Button(
                enabled = sampleCategory != null && !saving,
                onClick = {
                    saveExamples { categoryId ->
                        val nowMillis = System.currentTimeMillis()
                        repository.addTask(
                            Task(
                                title = reminderTestTitle,
                                categoryId = categoryId,
                                deadlineMillis = nowMillis + Duration.ofMinutes(2).toMillis(),
                                createdAt = nowMillis,
                            ),
                        )
                    }
                },
            ) {
                Text(stringResource(R.string.database_check_schedule_reminder))
            }
        }
        item {
            OutlinedButton(
                enabled = reminderTestTask != null && !saving,
                onClick = {
                    val task = reminderTestTask ?: return@OutlinedButton
                    val deadline = checkNotNull(task.deadlineMillis)
                    saveExamples {
                        val shiftedDeadline = maxOf(deadline, System.currentTimeMillis()) +
                            Duration.ofMinutes(2).toMillis()
                        repository.updateTask(task.copy(deadlineMillis = shiftedDeadline))
                    }
                },
            ) {
                Text(stringResource(R.string.database_check_move_reminder))
            }
        }
        if (saveFailed) {
            item {
                Text(
                    text = stringResource(R.string.database_check_save_failed),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        item {
            Text(
                text = stringResource(R.string.database_check_tasks),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        if (tasks.isEmpty()) {
            item { Text(stringResource(R.string.database_check_empty)) }
        }
        items(tasks, key = { it.task.id }) { taskWithCategory ->
            Text(
                stringResource(
                    R.string.database_check_task_row,
                    taskWithCategory.task.title,
                    taskWithCategory.category.name,
                ),
            )
        }
    }
}

private fun deadlineExamples(generalId: Long, schoolId: Long, meetingId: Long): List<Task> {
    val now = ZonedDateTime.now()
    val nowMillis = now.toInstant().toEpochMilli()
    val tomorrow = now.toLocalDate().plusDays(1)
    val tomorrowStartMillis = tomorrow.atStartOfDay(now.zone).toInstant().toEpochMilli()
    val todayDeadline = nowMillis + (tomorrowStartMillis - nowMillis) / 2
    val tomorrowDeadline = tomorrow.atTime(9, 0).atZone(now.zone).toInstant().toEpochMilli()

    return listOf(
        Task(
            title = "Review lecture notes",
            categoryId = schoolId,
            deadlineMillis = now.minusHours(1).toInstant().toEpochMilli(),
            priority = Priority.HIGH,
            createdAt = nowMillis,
        ),
        Task(
            title = "Submit worksheet",
            categoryId = schoolId,
            deadlineMillis = todayDeadline,
            createdAt = nowMillis,
        ),
        Task(
            title = "Prepare for the meeting",
            categoryId = meetingId,
            deadlineMillis = tomorrowDeadline,
            createdAt = nowMillis,
        ),
        Task(
            title = "Outline a project",
            categoryId = generalId,
            priority = Priority.LOW,
            createdAt = nowMillis,
        ),
    )
}
