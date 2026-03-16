package com.smartplan.app.domain.model

enum class SortOption {
    DEFAULT, PRIORITY, DUE_DATE, TIME_ALLOCATED, TITLE
}

enum class FilterOption {
    ALL, INCOMPLETE, COMPLETE
}

data class SortFilter(
    val sortOption: SortOption = SortOption.DEFAULT,
    val reversed: Boolean = false,
    val filterOption: FilterOption = FilterOption.ALL
)
