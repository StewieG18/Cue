package com.jhouanese.cue.ui.screens

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhouanese.cue.data.local.TaskListItem
import com.jhouanese.cue.data.repository.TaskRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

internal fun List<TaskListItem>.matchingTitles(query: String): List<TaskListItem> {
    val fragment = query.trim()
    if (fragment.isEmpty()) return emptyList()
    return filter { it.title.contains(fragment, ignoreCase = true) }
}

@OptIn(ExperimentalCoroutinesApi::class)
internal class SearchViewModel(
    repository: TaskRepository,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    val query = savedState.getStateFlow(QUERY, "")

    // Keep one Room subscription while typing. Kotlin's case folding also
    // matches non-ASCII titles, unlike SQLite's built-in lower().
    val results = query.map { it.isNotBlank() }.distinctUntilChanged()
        .flatMapLatest { active ->
            if (!active) flowOf(null)
            else repository.searchItems.combine(query) { items, text -> items.matchingTitles(text) }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun search(text: String) {
        savedState[QUERY] = text
    }

    private companion object {
        const val QUERY = "task_search_query"
    }
}
