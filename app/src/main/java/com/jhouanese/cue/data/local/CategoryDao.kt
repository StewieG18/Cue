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

    @Query("SELECT * FROM categories WHERE id = :categoryId")
    suspend fun findById(categoryId: Long): Category?

    @Insert
    suspend fun insert(category: Category): Long

    @Update
    suspend fun update(category: Category): Int

    @Query("UPDATE categories SET defaultHour = :hour, defaultMinute = :minute WHERE id = :categoryId")
    suspend fun updateDefaultTime(categoryId: Long, hour: Int, minute: Int): Int

    @Delete
    suspend fun delete(category: Category)
}
