package com.smartplan.app.domain.model

data class FocusSettings(
    val workDurationMinutes: Int = 25,
    val breakDurationMinutes: Int = 5,
    val enableBreaks: Boolean = true
)

data class Insights(
    val flowScore: Int = 0,
    val streak: Int = 0,
    val focusRatio: Float = 0f,
    val tasksCompletedToday: Int = 0,
    val tasksCompletedThisWeek: Int = 0,
    val timeSavedHours: Float = 0f,
    val timeSavedTaskCount: Int = 0
)
