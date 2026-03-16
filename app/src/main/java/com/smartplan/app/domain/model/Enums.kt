package com.smartplan.app.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class Priority(val order: Int) {
    HIGH(0),
    MEDIUM(1),
    LOW(2),
    NONE(3);

    companion object {
        fun fromString(value: String?): Priority = when (value?.uppercase()) {
            "HIGH" -> HIGH
            "MEDIUM" -> MEDIUM
            "LOW" -> LOW
            else -> NONE
        }
    }
}

@Serializable
enum class RecurrenceType {
    NONE, DAILY, WEEKLY, MONTHLY, CUSTOM
}

@Serializable
enum class RecurrenceUnit {
    DAY, WEEK, MONTH
}

@Serializable
enum class DayOfWeek(val shortName: String, val fullName: String) {
    MONDAY("Mon", "Monday"),
    TUESDAY("Tue", "Tuesday"),
    WEDNESDAY("Wed", "Wednesday"),
    THURSDAY("Thu", "Thursday"),
    FRIDAY("Fri", "Friday"),
    SATURDAY("Sat", "Saturday"),
    SUNDAY("Sun", "Sunday");

    companion object {
        val WEEKDAYS = listOf(MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY)
        val WEEKENDS = listOf(SATURDAY, SUNDAY)

        fun fromJavaLocalDate(dayOfWeek: java.time.DayOfWeek): DayOfWeek = when (dayOfWeek) {
            java.time.DayOfWeek.MONDAY -> MONDAY
            java.time.DayOfWeek.TUESDAY -> TUESDAY
            java.time.DayOfWeek.WEDNESDAY -> WEDNESDAY
            java.time.DayOfWeek.THURSDAY -> THURSDAY
            java.time.DayOfWeek.FRIDAY -> FRIDAY
            java.time.DayOfWeek.SATURDAY -> SATURDAY
            java.time.DayOfWeek.SUNDAY -> SUNDAY
        }

        fun toJavaLocalDate(day: DayOfWeek): java.time.DayOfWeek = when (day) {
            MONDAY -> java.time.DayOfWeek.MONDAY
            TUESDAY -> java.time.DayOfWeek.TUESDAY
            WEDNESDAY -> java.time.DayOfWeek.WEDNESDAY
            THURSDAY -> java.time.DayOfWeek.THURSDAY
            FRIDAY -> java.time.DayOfWeek.FRIDAY
            SATURDAY -> java.time.DayOfWeek.SATURDAY
            SUNDAY -> java.time.DayOfWeek.SUNDAY
        }
    }
}

enum class ThemeMode(val storageValue: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromStorage(value: String?): ThemeMode = entries.firstOrNull { it.storageValue == value } ?: SYSTEM
    }
}
