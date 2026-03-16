package com.smartplan.app.domain.usecase.habit

import com.smartplan.app.domain.model.*
import com.smartplan.app.domain.usecase.DateProvider
import java.time.LocalDate
import javax.inject.Inject

/**
 * Calculates the next occurrence date for a recurring (habit) task,
 * following the spec's recurrence engine rules.
 *
 * Returns null if the task is not recurring or has no valid due date.
 */
class CalculateNextOccurrenceUseCase @Inject constructor() {

    operator fun invoke(task: Task): String? {
        if (!task.isHabit) return null
        val currentDate = task.due.date.takeIf { it.isNotBlank() } ?: return null

        return try {
            val current = LocalDate.parse(currentDate)
            val next = calculateNext(current, task.recurrence)
            next?.format(DateProvider.DATE_FORMAT)
        } catch (e: Exception) {
            null
        }
    }

    private fun calculateNext(current: LocalDate, recurrence: Recurrence): LocalDate? {
        return when (recurrence.type) {
            RecurrenceType.NONE -> null

            RecurrenceType.DAILY -> current.plusDays(1)

            RecurrenceType.WEEKLY -> nextWeeklyOccurrence(current, recurrence.daysOfWeek, 1)

            RecurrenceType.MONTHLY -> current.plusMonths(1)

            RecurrenceType.CUSTOM -> when (recurrence.unit) {
                RecurrenceUnit.DAY -> {
                    val interval = recurrence.interval ?: 1
                    current.plusDays(interval.toLong())
                }
                RecurrenceUnit.WEEK -> {
                    val interval = recurrence.interval ?: 1
                    if (recurrence.daysOfWeek.isNotEmpty()) {
                        nextWeeklyOccurrence(current, recurrence.daysOfWeek, interval)
                    } else {
                        current.plusWeeks(interval.toLong())
                    }
                }
                RecurrenceUnit.MONTH -> {
                    val interval = recurrence.interval ?: 1
                    current.plusMonths(interval.toLong())
                }
                null -> current.plusDays(1)
            }
        }
    }

    /**
     * For weekly recurrence: finds the next matching day of the week within the current week
     * (after [current]). If none remain in the current cycle, jumps to the first matching day
     * in the next [weekInterval] weeks.
     */
    private fun nextWeeklyOccurrence(
        current: LocalDate,
        daysOfWeek: List<DayOfWeek>,
        weekInterval: Int
    ): LocalDate? {
        if (daysOfWeek.isEmpty()) return current.plusWeeks(weekInterval.toLong())

        val javaDays = daysOfWeek.map { DayOfWeek.toJavaLocalDate(it) }.sorted()

        // Find the next matching day strictly after current within the same week cycle
        var candidate = current.plusDays(1)
        val endOfCycle = current.plusWeeks(weekInterval.toLong())

        while (candidate < endOfCycle) {
            if (javaDays.contains(candidate.dayOfWeek)) return candidate
            candidate = candidate.plusDays(1)
        }

        // No match in this cycle — jump to the start of the next cycle and find first match
        val nextCycleStart = endOfCycle
        // Find first matching day at or after nextCycleStart
        val sortedDays = javaDays.sortedBy { it.value }
        for (day in sortedDays) {
            var date = nextCycleStart
            repeat(7) {
                if (date.dayOfWeek == day) return date
                date = date.plusDays(1)
            }
        }

        return nextCycleStart
    }
}

/**
 * Calculates the first occurrence date for a new recurring task.
 * If the calculated first date is in the past, clamps to today.
 * For weekly habits, finds the next matching weekday at or after the due date.
 */
class CalculateFirstOccurrenceUseCase @Inject constructor(
    private val dateProvider: DateProvider
) {
    operator fun invoke(proposedDate: String, recurrence: Recurrence): String {
        val today = dateProvider.todayLocalDate()

        if (recurrence.type == RecurrenceType.NONE) return proposedDate

        val proposed = try {
            LocalDate.parse(proposedDate)
        } catch (e: Exception) {
            today
        }

        val firstOccurrence = when (recurrence.type) {
            RecurrenceType.WEEKLY -> {
                if (recurrence.daysOfWeek.isNotEmpty()) {
                    findNextMatchingDay(proposed, recurrence.daysOfWeek)
                } else proposed
            }
            RecurrenceType.CUSTOM -> {
                if (recurrence.unit == RecurrenceUnit.WEEK && recurrence.daysOfWeek.isNotEmpty()) {
                    findNextMatchingDay(proposed, recurrence.daysOfWeek)
                } else proposed
            }
            else -> proposed
        }

        // Clamp to today if in the past
        return if (firstOccurrence < today) {
            today.format(DateProvider.DATE_FORMAT)
        } else {
            firstOccurrence.format(DateProvider.DATE_FORMAT)
        }
    }

    private fun findNextMatchingDay(from: LocalDate, daysOfWeek: List<DayOfWeek>): LocalDate {
        val javaDays = daysOfWeek.map { DayOfWeek.toJavaLocalDate(it) }
        var candidate = from
        repeat(7) {
            if (javaDays.contains(candidate.dayOfWeek)) return candidate
            candidate = candidate.plusDays(1)
        }
        return from
    }
}
