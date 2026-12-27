# Cue · Phase 2 — Local database

Room saves the task data in SQLite on the phone. An **entity** describes a table and one row in it. A **DAO** is an interface whose SQL queries tell Room which rows to read or change. The **repository** gives the UI one place to call for tasks and categories. A Kotlin **Flow** emits a new list when data that a query reads changes. [Room training guide](https://developer.android.com/training/data-storage/room)

Open the existing Cue project in Android Studio. Use the **Project** view in the left panel to see the same paths as this guide. If you are applying the phase by hand to your practice project, make the three Gradle edits, then create the source files using the complete code below.

## Files to add or change

| Path | Purpose |
| --- | --- |
| `gradle/libs.versions.toml` | Add the Room Gradle plugin alias using the existing Room version. |
| `build.gradle.kts` | Declare the plugin for the project. |
| `app/build.gradle.kts` | Apply it to the app and choose where Room exports the schema. |
| `app/src/main/java/com/jhouanese/cue/data/local/Category.kt` | Category names, colors, icons, and default times. |
| `app/src/main/java/com/jhouanese/cue/data/local/Task.kt` | Tasks, their priority, and their category reference. |
| `app/src/main/java/com/jhouanese/cue/data/local/Reminder.kt` | Reminder trigger times owned by a task. |
| `app/src/main/java/com/jhouanese/cue/data/local/Subtask.kt` | Checklist items owned by a task. |
| `app/src/main/java/com/jhouanese/cue/data/local/TaskWithCategory.kt` | Pairs a saved task with its category. |
| `app/src/main/java/com/jhouanese/cue/data/local/CategoryDao.kt` | Reads and writes categories. |
| `app/src/main/java/com/jhouanese/cue/data/local/TaskDao.kt` | Reads and writes tasks, with the filters needed for Cue. |
| `app/src/main/java/com/jhouanese/cue/data/local/ReminderDao.kt` | Reads, inserts, and deletes a task’s reminders. |
| `app/src/main/java/com/jhouanese/cue/data/local/SubtaskDao.kt` | Reads and edits a task’s checklist items. |
| `app/src/main/java/com/jhouanese/cue/data/local/AppDatabase.kt` | Opens the database and inserts the starter categories once. |
| `app/src/main/java/com/jhouanese/cue/data/repository/TaskRepository.kt` | Exposes task queries and calculates the start of tomorrow in the device time zone. |
| `app/src/debug/AndroidManifest.xml` | Adds **Cue Database Check** as a launcher entry in debug builds. |
| `app/src/debug/res/values/database_check_strings.xml` | Holds the labels used by the database check. |
| `app/src/debug/java/com/jhouanese/cue/DatabaseCheckActivity.kt` | Lets you save a sample task and see it returned by Room. |
| `app/schemas/com.jhouanese.cue.data.local.AppDatabase/1.json` | Room generates this version-1 schema when you build. Keep it with the project for future migrations. |

## Make the Gradle edits

### `gradle/libs.versions.toml`

In `[plugins]`, add this line directly after the `ksp` entry. It reuses the Room version already listed in `[versions]`.

```toml
room = { id = "androidx.room", version.ref = "room" }
```

### `build.gradle.kts`

Inside the root `plugins` block, add this line directly after the KSP alias.

```kotlin
    alias(libs.plugins.room) apply false
```

### `app/build.gradle.kts`

Inside the app’s `plugins` block, add this line directly after the KSP alias.

```kotlin
    alias(libs.plugins.room)
```

Add this block after the closing brace of `android` and before `dependencies`. The Room plugin records the table definitions in a JSON file so future database upgrades can be tested against version 1. [Export Room schemas](https://developer.android.com/training/data-storage/room/migrating-db-versions#export-schemas)

```kotlin
room {
    schemaDirectory("$projectDir/schemas")
}
```

The exact Room dependency lines from Phase 1 stay in `dependencies`. The runtime opens the database, and KSP runs the Room compiler.

```kotlin
    implementation(libs.androidx.room.runtime)
    ksp(libs.androidx.room.compiler)
```

## How the database behaves

- On first creation, Cue inserts **General** (blue gray, 6:00 PM), **School** (indigo, 11:59 PM), and **Meeting** (teal, 9:00 AM). Meeting starts with no preset weekday. When supplied, a weekday uses Monday = 1 through Sunday = 7.
- A task carries a category ID. A category with tasks can be deleted after its tasks are moved or removed. Deleting a task also deletes its reminder and subtask rows through the database’s foreign keys.
- All stored timestamps are epoch milliseconds. Priority is stored by its enum name. Overdue includes unfinished tasks due before the query’s current time. Today includes unfinished tasks from that time up to local midnight. Upcoming starts at that midnight. Tasks without a deadline are still available through the all-tasks, category, and title queries.
- The deadline queries take a snapshot of the time when the repository creates them. A Flow sees database edits. The Home screen will also need to refresh its time boundaries as the clock advances.
- Category and title results include both open and completed tasks. Title search matches a substring and treats percent signs and underscores as ordinary characters. SQLite’s built-in lowercase matching folds ASCII case.
- The database work needs no Android permissions. The debug check writes to the Cue database on the device where it runs. Each tap adds a sample task.

## Complete source for the new files

### `app/src/main/java/com/jhouanese/cue/data/local/Category.kt`

```kotlin
package com.jhouanese.cue.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorHex: String,
    val iconName: String,
    val meetingDayOfWeek: Int? = null,
    val defaultHour: Int,
    val defaultMinute: Int,
)
```

### `app/src/main/java/com/jhouanese/cue/data/local/Task.kt`

```kotlin
package com.jhouanese.cue.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class Priority {
    LOW,
    MEDIUM,
    HIGH,
}

@Entity(
    tableName = "tasks",
    foreignKeys = [
        ForeignKey(
            entity = Category::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("categoryId"), Index(value = ["isDone", "deadlineMillis"])],
)
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val notes: String = "",
    val deadlineMillis: Long? = null,
    val categoryId: Long,
    val priority: Priority = Priority.MEDIUM,
    val isDone: Boolean = false,
    val createdAt: Long,
    val completedAt: Long? = null,
)
```

### `app/src/main/java/com/jhouanese/cue/data/local/Reminder.kt`

```kotlin
package com.jhouanese.cue.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "reminders",
    foreignKeys = [
        ForeignKey(
            entity = Task::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("taskId")],
)
data class Reminder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val triggerMillis: Long,
)
```

### `app/src/main/java/com/jhouanese/cue/data/local/Subtask.kt`

```kotlin
package com.jhouanese.cue.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "subtasks",
    foreignKeys = [
        ForeignKey(
            entity = Task::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("taskId")],
)
data class Subtask(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val title: String,
    val isDone: Boolean = false,
)
```

### `app/src/main/java/com/jhouanese/cue/data/local/TaskWithCategory.kt`

```kotlin
package com.jhouanese.cue.data.local

import androidx.room.Embedded
import androidx.room.Relation

data class TaskWithCategory(
    @Embedded val task: Task,
    @Relation(parentColumn = "categoryId", entityColumn = "id")
    val category: Category,
)
```

### `app/src/main/java/com/jhouanese/cue/data/local/CategoryDao.kt`

```kotlin
package com.jhouanese.cue.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY id")
    fun observeAll(): Flow<List<Category>>

    @Insert
    suspend fun insert(category: Category): Long

    @Update
    suspend fun update(category: Category)

    @Delete
    suspend fun delete(category: Category)
}
```

### `app/src/main/java/com/jhouanese/cue/data/local/TaskDao.kt`

```kotlin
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

@Dao
interface TaskDao {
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

    @Insert
    suspend fun insert(task: Task): Long

    @Update
    suspend fun update(task: Task)

    @Delete
    suspend fun delete(task: Task)
}
```

### `app/src/main/java/com/jhouanese/cue/data/local/ReminderDao.kt`

```kotlin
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

    @Insert
    suspend fun insert(reminder: Reminder): Long

    @Delete
    suspend fun delete(reminder: Reminder)
}
```

### `app/src/main/java/com/jhouanese/cue/data/local/SubtaskDao.kt`

```kotlin
package com.jhouanese.cue.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SubtaskDao {
    @Query("SELECT * FROM subtasks WHERE taskId = :taskId ORDER BY id")
    fun observeForTask(taskId: Long): Flow<List<Subtask>>

    @Insert
    suspend fun insert(subtask: Subtask): Long

    @Update
    suspend fun update(subtask: Subtask)

    @Delete
    suspend fun delete(subtask: Subtask)
}
```

### `app/src/main/java/com/jhouanese/cue/data/local/AppDatabase.kt`

```kotlin
package com.jhouanese.cue.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Category::class, Task::class, Reminder::class, Subtask::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun taskDao(): TaskDao
    abstract fun reminderDao(): ReminderDao
    abstract fun subtaskDao(): SubtaskDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "cue.db",
                )
                    .addCallback(SeedCategories)
                    .build()
                    .also { instance = it }
            }
        }
    }

    private object SeedCategories : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                INSERT INTO categories
                    (name, colorHex, iconName, defaultHour, defaultMinute)
                VALUES
                    ('General', '#546E7A', 'label', 18, 0),
                    ('School', '#3949AB', 'school', 23, 59),
                    ('Meeting', '#00796B', 'groups', 9, 0)
                """.trimIndent(),
            )
        }
    }
}
```

### `app/src/main/java/com/jhouanese/cue/data/repository/TaskRepository.kt`

```kotlin
package com.jhouanese.cue.data.repository

import com.jhouanese.cue.data.local.AppDatabase
import com.jhouanese.cue.data.local.Category
import com.jhouanese.cue.data.local.Task
import com.jhouanese.cue.data.local.TaskWithCategory
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow

class TaskRepository(database: AppDatabase) {
    private val taskDao = database.taskDao()
    private val categoryDao = database.categoryDao()

    val tasks: Flow<List<TaskWithCategory>> = taskDao.observeAllWithCategory()
    val categories: Flow<List<Category>> = categoryDao.observeAll()

    fun observeOverdue(nowMillis: Long = System.currentTimeMillis()): Flow<List<TaskWithCategory>> {
        return taskDao.observeOverdue(nowMillis)
    }

    fun observeToday(
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Flow<List<TaskWithCategory>> {
        return taskDao.observeToday(nowMillis, tomorrowStartMillis(nowMillis, zoneId))
    }

    fun observeUpcoming(
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Flow<List<TaskWithCategory>> {
        return taskDao.observeUpcoming(tomorrowStartMillis(nowMillis, zoneId))
    }

    fun observeByCategory(categoryId: Long): Flow<List<TaskWithCategory>> {
        return taskDao.observeByCategory(categoryId)
    }

    fun searchByTitle(query: String): Flow<List<TaskWithCategory>> {
        return taskDao.searchByTitle(query.trim())
    }

    fun observeDone(): Flow<List<TaskWithCategory>> = taskDao.observeDone()

    suspend fun addTask(task: Task): Long = taskDao.insert(task)

    suspend fun updateTask(task: Task) = taskDao.update(task)

    suspend fun deleteTask(task: Task) = taskDao.delete(task)

    private fun tomorrowStartMillis(nowMillis: Long, zoneId: ZoneId): Long {
        return Instant.ofEpochMilli(nowMillis)
            .atZone(zoneId)
            .toLocalDate()
            .plusDays(1)
            .atStartOfDay(zoneId)
            .toInstant()
            .toEpochMilli()
    }
}
```

### `app/src/debug/AndroidManifest.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <application>
        <activity
            android:name=".DatabaseCheckActivity"
            android:exported="true"
            android:label="@string/database_check_label">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
```

### `app/src/debug/res/values/database_check_strings.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="database_check_label">Cue Database Check</string>
    <string name="database_check_categories">Categories</string>
    <string name="database_check_add">Add sample task</string>
    <string name="database_check_sample_title">Review Cue database</string>
    <string name="database_check_tasks">Saved tasks</string>
    <string name="database_check_empty">No tasks saved yet.</string>
    <string name="database_check_task_row">%1$s · %2$s</string>
    <string name="database_check_save_failed">The sample task could not be saved. Check Logcat for details.</string>
</resources>
```

### `app/src/debug/java/com/jhouanese/cue/DatabaseCheckActivity.kt`

```kotlin
package com.jhouanese.cue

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
import com.jhouanese.cue.data.local.AppDatabase
import com.jhouanese.cue.data.local.Task
import com.jhouanese.cue.data.repository.TaskRepository
import com.jhouanese.cue.ui.theme.CueTheme
import java.time.Duration
import kotlinx.coroutines.launch

class DatabaseCheckActivity : ComponentActivity() {
    private val repository by lazy { TaskRepository(AppDatabase.getInstance(applicationContext)) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            CueTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    DatabaseCheckScreen(repository)
                }
            }
        }
    }
}

@Composable
private fun DatabaseCheckScreen(repository: TaskRepository) {
    val categories by repository.categories.collectAsStateWithLifecycle(initialValue = emptyList())
    val tasks by repository.tasks.collectAsStateWithLifecycle(initialValue = emptyList())
    val sampleCategory = categories.firstOrNull { it.name == "General" } ?: categories.firstOrNull()
    val sampleTitle = stringResource(R.string.database_check_sample_title)
    val coroutineScope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }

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
                    val category = sampleCategory ?: return@Button
                    saving = true
                    saveFailed = false
                    coroutineScope.launch {
                        try {
                            val nowMillis = System.currentTimeMillis()
                            repository.addTask(
                                Task(
                                    title = sampleTitle,
                                    categoryId = category.id,
                                    deadlineMillis = nowMillis + Duration.ofHours(1).toMillis(),
                                    createdAt = nowMillis,
                                ),
                            )
                        } catch (exception: SQLiteException) {
                            Log.e("CueDatabaseCheck", "Saving the sample task failed", exception)
                            saveFailed = true
                        } finally {
                            saving = false
                        }
                    }
                },
            ) {
                Text(stringResource(R.string.database_check_add))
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
```

## Run the Phase 2 check

1. Select **File → Sync Project with Gradle Files** and run the **app** debug configuration from Android Studio.
2. Open the app drawer on your device or emulator and tap **Cue Database Check**. It is a second launcher entry installed by the debug build.
3. Tap **Add sample task** once. The screen saves the task with a deadline one hour away and shows its category when the data comes back from Room.
4. Close the app from Recents or force-stop Cue, then open **Cue Database Check** again.

- [ ] **General**, **School**, and **Meeting** appear.
- [ ] **Review Cue database · General** appears under **Saved tasks** after the tap.
- [ ] The task still appears after reopening the check, and the three categories appear once each.
- [ ] `app/schemas/com.jhouanese.cue.data.local.AppDatabase/1.json` exists after the build.

Reply **done** after the checks pass, or paste the first error from Android Studio’s **Build** window or **Logcat**.
