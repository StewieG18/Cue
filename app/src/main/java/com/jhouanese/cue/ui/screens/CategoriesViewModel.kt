package com.jhouanese.cue.ui.screens

import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhouanese.cue.data.local.Category
import com.jhouanese.cue.data.repository.CategoryRemoval
import com.jhouanese.cue.data.repository.TaskRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal data class CategoriesState(
    val categories: List<Category>,
    val taskCounts: Map<Long, Int>,
)

internal enum class CategoryWriteResult {
    SAVED,
    DELETED,
    CATEGORY_CHANGED,
    FAILED,
}

internal class CategoriesViewModel(private val repository: TaskRepository) : ViewModel() {
    val state = combine(repository.categories, repository.categoryCounts, ::CategoriesState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    private val mutableBusy = MutableStateFlow(false)
    val busy = mutableBusy.asStateFlow()

    private val mutableResult = MutableStateFlow<CategoryWriteResult?>(null)
    val result = mutableResult.asStateFlow()

    fun save(category: Category) = write {
        if (repository.saveCategory(category.copy(name = category.name.trim()))) {
            CategoryWriteResult.SAVED
        } else {
            CategoryWriteResult.CATEGORY_CHANGED
        }
    }

    fun delete(category: Category, removal: CategoryRemoval) = write {
        if (repository.deleteCategory(category, removal)) {
            CategoryWriteResult.DELETED
        } else {
            CategoryWriteResult.CATEGORY_CHANGED
        }
    }

    fun clearResult() {
        mutableResult.value = null
    }

    private fun write(action: suspend () -> CategoryWriteResult) {
        if (mutableBusy.value) return
        mutableBusy.value = true
        viewModelScope.launch {
            try {
                mutableResult.value = action()
            } catch (exception: SQLiteException) {
                Log.e("CueCategories", "Could not save the category change", exception)
                mutableResult.value = CategoryWriteResult.FAILED
            } finally {
                mutableBusy.value = false
            }
        }
    }
}
