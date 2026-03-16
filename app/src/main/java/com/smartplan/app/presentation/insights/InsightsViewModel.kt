package com.smartplan.app.presentation.insights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartplan.app.domain.model.Task
import com.smartplan.app.domain.repository.TaskRepository
import com.smartplan.app.domain.usecase.DateProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject

data class DailyCount(val date: String, val count: Int)

data class InsightsUiState(
    val isLoading: Boolean = true,
    val today: String = "",

    // --- Today stats ---
    val completedToday: Int = 0,
    val totalToday: Int = 0,
    val completionRatioToday: Float = 0f,

    // --- Week stats ---
    val completedThisWeek: Int = 0,
    val dailyCounts: List<DailyCount> = emptyList(),   // Last 7 days

    // --- Streak ---
    val streak: Int = 0,    // Consecutive days with at least 1 task completed

    // --- Time focus ---
    val focusTimeAllocatedToday: Int = 0,  // Minutes of allocated time in today's tasks
    val focusTimeCompletedToday: Int = 0,  // Minutes of completed tasks today

    // --- Flow score (0–100) ---
    val flowScore: Int = 0,

    // --- Recent completions ---
    val recentTasks: List<Task> = emptyList()
)

@HiltViewModel
class InsightsViewModel @Inject constructor(
    private val taskRepository: TaskRepository,
    private val dateProvider: DateProvider
) : ViewModel() {

    private val _state = MutableStateFlow(InsightsUiState())
    val state: StateFlow<InsightsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            dateProvider.todayFlow.collect { today ->
                _state.update { it.copy(today = today) }
                loadInsights(today)
            }
        }
    }

    private fun loadInsights(today: String) {
        viewModelScope.launch {
            taskRepository.getAllTasks().collect { allTasks ->
                val todayTasks = allTasks.filter { it.inToday || it.due.date == today }
                val completedTodayTasks = allTasks.filter { it.completedDate == today }

                // Weekly range
                val todayDate = LocalDate.parse(today)
                val weekDays = (6 downTo 0).map { todayDate.minusDays(it.toLong()) }
                val weekStart = weekDays.first().format(DateTimeFormatter.ISO_LOCAL_DATE)
                val weekEnd = today

                val completedInRange = taskRepository.getTasksCompletedInRange(weekStart, weekEnd)

                val dailyCounts = weekDays.map { date ->
                    val dateStr = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
                    DailyCount(
                        date = dateStr,
                        count = completedInRange.count { it.completedDate == dateStr }
                    )
                }

                val completedThisWeek = completedInRange.size

                // Streak — count backward from today
                val completedDates = taskRepository.getCompletedDates().toSet()
                val streak = calculateStreak(today, completedDates)

                // Time focus
                val focusAllocated = todayTasks
                    .filter { !it.completed }
                    .sumOf { it.timeAllocated ?: 0 }
                val focusCompleted = completedTodayTasks
                    .sumOf { it.timeAllocated ?: 0 }

                // Flow score: weighted composite (0–100)
                val completionRatio = if (todayTasks.isNotEmpty())
                    completedTodayTasks.size.toFloat() / todayTasks.size.toFloat()
                else 0f

                val streakScore = minOf(streak * 5, 40)    // Up to 40 points for streaks
                val completionScore = (completionRatio * 40).toInt()  // Up to 40 points
                val weekScore = minOf(completedThisWeek * 2, 20)   // Up to 20 points
                val flowScore = (streakScore + completionScore + weekScore).coerceIn(0, 100)

                val recentTasks = allTasks
                    .filter { it.completed && it.completedDate != null }
                    .sortedByDescending { it.completedDate }
                    .take(10)

                _state.update {
                    it.copy(
                        isLoading = false,
                        completedToday = completedTodayTasks.size,
                        totalToday = todayTasks.size,
                        completionRatioToday = completionRatio,
                        completedThisWeek = completedThisWeek,
                        dailyCounts = dailyCounts,
                        streak = streak,
                        focusTimeAllocatedToday = focusAllocated,
                        focusTimeCompletedToday = focusCompleted,
                        flowScore = flowScore,
                        recentTasks = recentTasks
                    )
                }
            }
        }
    }

    private fun calculateStreak(today: String, completedDates: Set<String>): Int {
        var streak = 0
        var current = LocalDate.parse(today)
        while (true) {
            val dateStr = current.format(DateTimeFormatter.ISO_LOCAL_DATE)
            if (completedDates.contains(dateStr)) {
                streak++
                current = current.minusDays(1)
            } else {
                break
            }
        }
        return streak
    }
}
