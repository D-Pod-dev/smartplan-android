package com.smartplan.app.presentation.dev

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartplan.app.data.local.datastore.SmartPlanDataStore
import com.smartplan.app.data.local.db.dao.ConversationDao
import com.smartplan.app.data.local.db.dao.ProjectDao
import com.smartplan.app.data.local.db.dao.TaskDao
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DevPanelUiState(
    val dateOverrideInput: String = "",
    val snackbarMessage: String? = null
)

@HiltViewModel
class DevPanelViewModel @Inject constructor(
    private val dataStore: SmartPlanDataStore,
    private val taskDao: TaskDao,
    private val projectDao: ProjectDao,
    private val conversationDao: ConversationDao
) : ViewModel() {

    val devDateOverride: StateFlow<String?> = dataStore.devDateOverride
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _uiState = MutableStateFlow(DevPanelUiState())
    val uiState: StateFlow<DevPanelUiState> = _uiState

    fun onDateInputChange(value: String) {
        _uiState.value = _uiState.value.copy(dateOverrideInput = value)
    }

    fun applyDateOverride() {
        val input = _uiState.value.dateOverrideInput.trim()
        // Validate YYYY-MM-DD format
        val regex = Regex("""\d{4}-\d{2}-\d{2}""")
        if (input.isNotBlank() && !regex.matches(input)) {
            _uiState.value = _uiState.value.copy(snackbarMessage = "Invalid format — use YYYY-MM-DD")
            return
        }
        viewModelScope.launch {
            dataStore.setDevDateOverride(input.ifBlank { null })
            _uiState.value = _uiState.value.copy(
                snackbarMessage = if (input.isBlank()) "Date override cleared" else "Date override set to $input"
            )
        }
    }

    fun clearDateOverride() {
        viewModelScope.launch {
            dataStore.setDevDateOverride(null)
            _uiState.value = _uiState.value.copy(
                dateOverrideInput = "",
                snackbarMessage = "Date override cleared"
            )
        }
    }

    fun resetSyncBanner() {
        viewModelScope.launch {
            dataStore.setSyncLoginBannerDismissed(false)
            _uiState.value = _uiState.value.copy(snackbarMessage = "Sync banner reset")
        }
    }

    fun resetDatabase() {
        viewModelScope.launch {
            taskDao.deleteAllTasks()
            projectDao.deleteAllProjects()
            conversationDao.deleteAllConversations()
            dataStore.setDevDateOverride(null)
            dataStore.setCurrentConversationId(null)
            _uiState.value = _uiState.value.copy(
                dateOverrideInput = "",
                snackbarMessage = "Database reset — all data wiped"
            )
        }
    }

    fun snackbarShown() {
        _uiState.value = _uiState.value.copy(snackbarMessage = null)
    }
}
