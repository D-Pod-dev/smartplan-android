package com.smartplan.app.domain.usecase.task

import com.smartplan.app.domain.model.*
import javax.inject.Inject

/**
 * Applies sorting and filtering to a list of tasks according to the spec:
 *
 * Sort options with secondary sort:
 *   - DEFAULT: insertion order, no secondary
 *   - PRIORITY: High→Medium→Low→None; secondary = due date asc (no due → last)
 *   - DUE_DATE: chronological asc; secondary = priority High first; no due → last
 *   - TIME_ALLOCATED: desc (most first); secondary = due date asc
 *   - TITLE: A→Z; secondary = due date asc
 *
 * When reversed, the entire sorted list is reversed.
 */
class SortTasksUseCase @Inject constructor() {

    operator fun invoke(tasks: List<Task>, sortFilter: SortFilter): List<Task> {
        val filtered = when (sortFilter.filterOption) {
            FilterOption.ALL -> tasks
            FilterOption.INCOMPLETE -> tasks.filter { !it.completed }
            FilterOption.COMPLETE -> tasks.filter { it.completed }
        }

        val sorted = when (sortFilter.sortOption) {
            SortOption.DEFAULT -> filtered

            SortOption.PRIORITY -> filtered.sortedWith(
                compareBy<Task> { it.priority.order }
                    .thenBy { dueDateForSort(it.due.date) }
            )

            SortOption.DUE_DATE -> filtered.sortedWith(
                compareBy<Task> { dueDateForSort(it.due.date) }
                    .thenBy { it.priority.order }
            )

            SortOption.TIME_ALLOCATED -> filtered.sortedWith(
                compareByDescending<Task> { it.timeAllocated ?: -1 }
                    .thenBy { dueDateForSort(it.due.date) }
            )

            SortOption.TITLE -> filtered.sortedWith(
                compareBy<Task> { it.title.lowercase() }
                    .thenBy { dueDateForSort(it.due.date) }
            )
        }

        return if (sortFilter.reversed) sorted.reversed() else sorted
    }

    private fun dueDateForSort(date: String): String =
        if (date.isBlank()) "9999-99-99" else date  // Empty dates sort last
}
