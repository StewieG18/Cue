package com.jhouanese.cue.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Category::class, Task::class, Reminder::class, Subtask::class],
    version = 3,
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
                    .addMigrations(ReminderKindMigration, TaskImageMigration)
                    .build()
                    .also { instance = it }
            }
        }
    }

    private object ReminderKindMigration : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE reminders ADD COLUMN isSnooze INTEGER NOT NULL DEFAULT 0")
            db.execSQL(
                """
                UPDATE reminders SET isSnooze = 1
                WHERE NOT EXISTS (
                    SELECT 1 FROM tasks
                    WHERE tasks.id = reminders.taskId
                        AND tasks.deadlineMillis - reminders.triggerMillis IN (86400000, 10800000, 0)
                )
                """.trimIndent(),
            )
        }
    }

    private object TaskImageMigration : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE tasks ADD COLUMN imageName TEXT")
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
