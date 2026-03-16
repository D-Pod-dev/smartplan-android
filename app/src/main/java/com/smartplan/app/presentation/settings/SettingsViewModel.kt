package com.smartplan.app.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartplan.app.data.local.datastore.SmartPlanDataStore
import com.smartplan.app.domain.model.FocusSettings
import com.smartplan.app.domain.model.ThemeMode
import com.smartplan.app.domain.repository.SyncRepository
import com.smartplan.app.domain.repository.SyncResult
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.Email
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val notificationsEnabled: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val focusSettings: FocusSettings = FocusSettings(),
    val devPanelEnabled: Boolean = false,
    val devDateOverride: String? = null,
    val appVersion: String = "1.0",
    val isSyncing: Boolean = false,
    val lastSyncResult: String? = null,   // e.g. "Synced just now" or error
    val isAuthenticated: Boolean = false,
    val authProviderLabel: String? = null,
    val authEmail: String? = null,
    val authInProgress: Boolean = false,
    val authError: String? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val dataStore: SmartPlanDataStore,
    private val supabase: SupabaseClient,
    private val syncRepository: SyncRepository
) : ViewModel() {

    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            refreshAuthState()
        }

        viewModelScope.launch {
            combine(
                dataStore.notificationsEnabled,
                dataStore.themeMode,
                dataStore.focusSettings,
                dataStore.devPanelEnabled,
                dataStore.devDateOverride
            ) { notifications, themeMode, focus, devPanel, devDate ->
                _state.value.copy(
                    notificationsEnabled = notifications,
                    themeMode = themeMode,
                    focusSettings = focus,
                    devPanelEnabled = devPanel,
                    devDateOverride = devDate
                )
            }.collect { newState ->
                _state.value = newState
            }
        }
    }

    private suspend fun refreshAuthState(authProviderOverride: String? = null) {
        val user = supabase.auth.currentUserOrNull()
        val inferredProvider = inferAuthProviderLabel(user)
        val persistedProvider = dataStore.lastAuthProviderLabel.first()
        val provider = authProviderOverride
            ?: inferredProvider
            ?: if (user != null) persistedProvider else null

        if (user != null && provider != null) {
            dataStore.setLastAuthProviderLabel(provider)
        }

        _state.update {
            it.copy(
                isAuthenticated = user != null,
                authProviderLabel = if (user != null) provider else null,
                authEmail = user?.email,
                authError = null
            )
        }
    }

    private fun inferAuthProviderLabel(user: io.github.jan.supabase.auth.user.UserInfo?): String? {
        if (user == null) return null

        val provider = user.appMetadata
            ?.get("provider")
            ?.toString()
            ?.trim('"')
            ?.lowercase()

        val providersRaw = user.appMetadata
            ?.get("providers")
            ?.toString()
            ?.lowercase()
            .orEmpty()

        if (provider == "google" || "google" in providersRaw) return "Google"
        if (provider == "email" || "email" in providersRaw) return "Email/password"

        return when (provider) {
            "google" -> "Google"
            "email" -> "Email/password"
            else -> null
        }
    }

    private suspend fun handlePostSignIn(providerLabel: String, fallbackMessage: String) {
        refreshAuthState(providerLabel)

        if (!_state.value.isAuthenticated) {
            _state.update {
                it.copy(
                    authInProgress = false,
                    isSyncing = false,
                    lastSyncResult = fallbackMessage
                )
            }
            return
        }

        _state.update {
            it.copy(
                authInProgress = false,
                isSyncing = true,
                lastSyncResult = "Syncing data..."
            )
        }

        val syncResult = syncRepository.syncAll()
        _state.update {
            it.copy(
                isSyncing = false,
                lastSyncResult = formatSyncResult(providerLabel, syncResult)
            )
        }
    }

    private fun formatSyncResult(providerLabel: String, result: SyncResult): String {
        if (!result.success) {
            return "Signed in with $providerLabel, but sync failed: ${result.errorMessage ?: "Unknown error"}"
        }

        val syncedItems = result.pushedTasks + result.pulledTasks + result.pushedProjects +
            result.pulledProjects + result.pushedConversations + result.pulledConversations

        return if (syncedItems == 0) {
            "Signed in with $providerLabel. Data is already in sync."
        } else {
            "Signed in with $providerLabel. Synced $syncedItems changes."
        }
    }

    fun signInWithGoogle() {
        viewModelScope.launch {
            _state.update { it.copy(authInProgress = true, authError = null) }
            val result = runCatching { supabase.auth.signInWith(Google, redirectUrl = "com.smartplan.app://auth-callback") }
            if (result.isSuccess) {
                handlePostSignIn(
                    providerLabel = "Google",
                    fallbackMessage = "Google sign-in started. Finish authentication to start sync."
                )
            } else {
                _state.update {
                    it.copy(
                        authInProgress = false,
                        authError = result.exceptionOrNull()?.message ?: "Google sign in failed"
                    )
                }
            }
        }
    }

    fun signUp(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _state.update { it.copy(authError = "Email and password are required.") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(authInProgress = true, authError = null) }
            val result = runCatching {
                supabase.auth.signUpWith(Email, redirectUrl = "com.smartplan.app://auth-callback") {
                    this.email = email.trim()
                    this.password = password
                }
            }
            if (result.isSuccess) {
                handlePostSignIn(
                    providerLabel = "Email/password",
                    fallbackMessage = "Account created. Check your email to confirm, then sign in to start sync."
                )
            } else {
                _state.update {
                    it.copy(
                        authInProgress = false,
                        authError = result.exceptionOrNull()?.message ?: "Sign up failed"
                    )
                }
            }
        }
    }

    fun signIn(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _state.update { it.copy(authError = "Email and password are required.") }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(authInProgress = true, authError = null) }
            val result = runCatching {
                supabase.auth.signInWith(Email, redirectUrl = "com.smartplan.app://auth-callback") {
                    this.email = email.trim()
                    this.password = password
                }
            }

            if (result.isSuccess) {
                handlePostSignIn(
                    providerLabel = "Email/password",
                    fallbackMessage = "Signed in. Cloud sync will start once this session is active."
                )
            } else {
                _state.update {
                    it.copy(
                        authInProgress = false,
                        authError = result.exceptionOrNull()?.message ?: "Sign in failed"
                    )
                }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            _state.update { it.copy(authInProgress = true, authError = null) }
            val result = runCatching { supabase.auth.signOut() }

            if (result.isSuccess) {
                dataStore.setLastAuthProviderLabel(null)
                refreshAuthState()
                _state.update {
                    it.copy(
                        authInProgress = false,
                        isSyncing = false,
                        lastSyncResult = "Signed out. Cloud sync disabled."
                    )
                }
            } else {
                _state.update {
                    it.copy(
                        authInProgress = false,
                        authError = result.exceptionOrNull()?.message ?: "Sign out failed"
                    )
                }
            }
        }
    }

    fun syncNow() {
        if (_state.value.isSyncing || _state.value.authInProgress) return

        viewModelScope.launch {
            if (supabase.auth.currentUserOrNull() == null) {
                _state.update { it.copy(lastSyncResult = "Sign in to sync your data.") }
                return@launch
            }

            _state.update { it.copy(isSyncing = true, authError = null, lastSyncResult = "Syncing data...") }
            val result = runCatching { syncRepository.syncAll() }
            _state.update {
                it.copy(
                    isSyncing = false,
                    lastSyncResult = result.fold(
                        onSuccess = { syncResult ->
                            formatSyncResult(
                                providerLabel = _state.value.authProviderLabel ?: "your account",
                                result = syncResult
                            )
                        },
                        onFailure = { "Sync failed: ${it.message ?: "Unknown error"}" }
                    )
                )
            }
        }
    }

    fun clearAuthError() {
        _state.update { it.copy(authError = null) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { dataStore.setNotificationsEnabled(enabled) }
    }

    fun saveFocusSettings(settings: FocusSettings) {
        viewModelScope.launch { dataStore.saveFocusSettings(settings) }
    }

    fun setThemeMode(themeMode: ThemeMode) {
        viewModelScope.launch { dataStore.setThemeMode(themeMode) }
    }

    fun setDevPanelEnabled(enabled: Boolean) {
        viewModelScope.launch { dataStore.setDevPanelEnabled(enabled) }
    }

    fun setDevDateOverride(date: String?) {
        viewModelScope.launch { dataStore.setDevDateOverride(date) }
    }

    fun clearLastSyncResult() {
        _state.update { it.copy(lastSyncResult = null) }
    }
}
