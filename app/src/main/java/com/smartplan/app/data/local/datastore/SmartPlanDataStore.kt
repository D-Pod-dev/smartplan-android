package com.smartplan.app.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.smartplan.app.domain.model.ThemeMode
import com.smartplan.app.domain.model.FocusSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "smartplan_prefs")

@Singleton
class SmartPlanDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {

    companion object {
        val FOCUS_WORK_DURATION = intPreferencesKey("focus_work_duration")
        val FOCUS_BREAK_DURATION = intPreferencesKey("focus_break_duration")
        val FOCUS_ENABLE_BREAKS = booleanPreferencesKey("focus_enable_breaks")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val SYNC_LOGIN_BANNER_DISMISSED = booleanPreferencesKey("sync_login_banner_dismissed")
        val DEV_PANEL_ENABLED = booleanPreferencesKey("dev_panel_enabled")
        val DEV_DATE_OVERRIDE = stringPreferencesKey("dev_date_override")
        val CURRENT_CONVERSATION_ID = stringPreferencesKey("current_conversation_id")
        val FOCUS_CURRENT_TASK_ID = longPreferencesKey("focus_current_task_id")
        val LAST_AUTH_PROVIDER_LABEL = stringPreferencesKey("last_auth_provider_label")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val focusSettings: Flow<FocusSettings> = context.dataStore.data.map { prefs ->
        FocusSettings(
            workDurationMinutes = prefs[FOCUS_WORK_DURATION] ?: 25,
            breakDurationMinutes = prefs[FOCUS_BREAK_DURATION] ?: 5,
            enableBreaks = prefs[FOCUS_ENABLE_BREAKS] ?: true
        )
    }

    val notificationsEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[NOTIFICATIONS_ENABLED] ?: false
    }

    val devPanelEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[DEV_PANEL_ENABLED] ?: false
    }

    val syncLoginBannerDismissed: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[SYNC_LOGIN_BANNER_DISMISSED] ?: false
    }

    val devDateOverride: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[DEV_DATE_OVERRIDE]?.takeIf { it.isNotBlank() }
    }

    val currentConversationId: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[CURRENT_CONVERSATION_ID]?.takeIf { it.isNotBlank() }
    }

    val lastAuthProviderLabel: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[LAST_AUTH_PROVIDER_LABEL]?.takeIf { it.isNotBlank() }
    }

    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        ThemeMode.fromStorage(prefs[THEME_MODE])
    }

    suspend fun saveFocusSettings(settings: FocusSettings) {
        context.dataStore.edit { prefs ->
            prefs[FOCUS_WORK_DURATION] = settings.workDurationMinutes
            prefs[FOCUS_BREAK_DURATION] = settings.breakDurationMinutes
            prefs[FOCUS_ENABLE_BREAKS] = settings.enableBreaks
        }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setSyncLoginBannerDismissed(dismissed: Boolean) {
        context.dataStore.edit { prefs -> prefs[SYNC_LOGIN_BANNER_DISMISSED] = dismissed }
    }

    suspend fun setDevPanelEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[DEV_PANEL_ENABLED] = enabled }
    }

    suspend fun setDevDateOverride(date: String?) {
        context.dataStore.edit { prefs ->
            if (date.isNullOrBlank()) prefs.remove(DEV_DATE_OVERRIDE)
            else prefs[DEV_DATE_OVERRIDE] = date
        }
    }

    suspend fun setCurrentConversationId(id: String?) {
        context.dataStore.edit { prefs ->
            if (id.isNullOrBlank()) prefs.remove(CURRENT_CONVERSATION_ID)
            else prefs[CURRENT_CONVERSATION_ID] = id
        }
    }

    suspend fun setLastAuthProviderLabel(label: String?) {
        context.dataStore.edit { prefs ->
            if (label.isNullOrBlank()) prefs.remove(LAST_AUTH_PROVIDER_LABEL)
            else prefs[LAST_AUTH_PROVIDER_LABEL] = label
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[THEME_MODE] = mode.storageValue
        }
    }
}
