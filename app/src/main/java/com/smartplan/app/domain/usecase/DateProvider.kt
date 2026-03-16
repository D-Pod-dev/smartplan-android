package com.smartplan.app.domain.usecase

import com.smartplan.app.data.local.datastore.SmartPlanDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DateProvider @Inject constructor(
    private val dataStore: SmartPlanDataStore
) {
    companion object {
        val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE  // YYYY-MM-DD
    }

    /** Emits today's date string, respecting any dev override */
    val todayFlow: Flow<String> = dataStore.devDateOverride.map { override ->
        override ?: LocalDate.now().format(DATE_FORMAT)
    }

    /** Returns today's date synchronously — use only where Flow isn't practical */
    var overrideDate: String? = null

    fun today(): String = overrideDate ?: LocalDate.now().format(DATE_FORMAT)

    fun todayLocalDate(): LocalDate =
        overrideDate?.let { LocalDate.parse(it, DATE_FORMAT) } ?: LocalDate.now()
}
