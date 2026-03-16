package com.smartplan.app.presentation.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartplan.app.data.local.datastore.SmartPlanDataStore
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AppBannerUiState(
    val shouldShowSyncBanner: Boolean = false
)

@HiltViewModel
class AppBannerViewModel @Inject constructor(
    private val dataStore: SmartPlanDataStore,
    private val supabase: SupabaseClient
) : ViewModel() {

    private val _state = MutableStateFlow(AppBannerUiState())
    val state: StateFlow<AppBannerUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            dataStore.syncLoginBannerDismissed.collectLatest { dismissed ->
                updateVisibility(dismissed)
            }
        }
    }

    fun refreshVisibility() {
        viewModelScope.launch {
            updateVisibility(dataStore.syncLoginBannerDismissed.first())
        }
    }

    fun dismissSyncBanner() {
        viewModelScope.launch {
            dataStore.setSyncLoginBannerDismissed(true)
            _state.update { it.copy(shouldShowSyncBanner = false) }
        }
    }

    private fun updateVisibility(dismissed: Boolean) {
        val isAuthenticated = supabase.auth.currentUserOrNull() != null
        _state.update {
            it.copy(shouldShowSyncBanner = !dismissed && !isAuthenticated)
        }
    }
}