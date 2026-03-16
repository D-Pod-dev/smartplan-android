package com.smartplan.app.presentation.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartplan.app.domain.model.FocusSettings
import com.smartplan.app.domain.model.ThemeMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onNavigateToDev: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showFocusSheet by remember { mutableStateOf(false) }
    var authEmailInput by rememberSaveable { mutableStateOf("") }
    var authPasswordInput by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(state.isAuthenticated) {
        if (state.isAuthenticated) {
            authPasswordInput = ""
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Settings") }) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            // ── Notifications ──────────────────────────────────────────
            item { SettingsSectionHeader("Notifications") }
            item {
                SettingsToggleRow(
                    icon = Icons.Outlined.Notifications,
                    title = "Task reminders",
                    subtitle = "Notify when tasks are due",
                    checked = state.notificationsEnabled,
                    onToggle = viewModel::setNotificationsEnabled
                )
            }

            // ── Appearance ─────────────────────────────────────────────
            item { SettingsSectionHeader("Appearance") }
            item {
                SettingsInfoRow(
                    icon = Icons.Outlined.Palette,
                    title = "Theme",
                    subtitle = when (state.themeMode) {
                        ThemeMode.SYSTEM -> "Follow system"
                        ThemeMode.LIGHT -> "Light"
                        ThemeMode.DARK -> "Dark"
                    }
                )
            }
            item {
                ThemeModeOptionRow(
                    title = "System",
                    selected = state.themeMode == ThemeMode.SYSTEM,
                    onClick = { viewModel.setThemeMode(ThemeMode.SYSTEM) }
                )
            }
            item {
                ThemeModeOptionRow(
                    title = "Light",
                    selected = state.themeMode == ThemeMode.LIGHT,
                    onClick = { viewModel.setThemeMode(ThemeMode.LIGHT) }
                )
            }
            item {
                ThemeModeOptionRow(
                    title = "Dark",
                    selected = state.themeMode == ThemeMode.DARK,
                    onClick = { viewModel.setThemeMode(ThemeMode.DARK) }
                )
            }

            // ── Focus ──────────────────────────────────────────────────
            item { SettingsSectionHeader("Focus") }
            item {
                SettingsActionRow(
                    icon = Icons.Outlined.Timer,
                    title = "Focus session defaults",
                    subtitle = "${state.focusSettings.workDurationMinutes}m work · " +
                        if (state.focusSettings.enableBreaks)
                            "${state.focusSettings.breakDurationMinutes}m break"
                        else "no breaks",
                    onClick = { showFocusSheet = true }
                )
            }

            // ── Cloud sync ─────────────────────────────────────────────
            item { SettingsSectionHeader("Cloud Sync") }
            item {
                SettingsInfoRow(
                    icon = Icons.Outlined.Cloud,
                    title = "Supabase sync",
                    subtitle = state.lastSyncResult
                        ?: if (state.isAuthenticated) "Authenticated and ready to sync"
                        else "Sign in to enable sync"
                )
            }
            item {
                if (state.isAuthenticated) {
                    CloudSyncAccountCard(
                        authProviderLabel = state.authProviderLabel,
                        authEmail = state.authEmail,
                        isBusy = state.authInProgress,
                        isSyncing = state.isSyncing,
                        syncStatus = state.lastSyncResult,
                        authError = state.authError,
                        onSyncNow = viewModel::syncNow,
                        onSignOut = viewModel::signOut
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Google Sign-In
                        OutlinedButton(
                            onClick = viewModel::signInWithGoogle,
                            enabled = false,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                Icons.Outlined.AccountCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Sign in with Google (Beta)")
                        }

                        // Divider
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HorizontalDivider(modifier = Modifier.weight(1f))
                            Text(
                                "  or use email  ",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider(modifier = Modifier.weight(1f))
                        }

                        // Email/Password fields
                        OutlinedTextField(
                            value = authEmailInput,
                            onValueChange = {
                                authEmailInput = it
                                if (state.authError != null) viewModel.clearAuthError()
                            },
                            label = { Text("Email") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            enabled = !state.authInProgress,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = authPasswordInput,
                            onValueChange = {
                                authPasswordInput = it
                                if (state.authError != null) viewModel.clearAuthError()
                            },
                            label = { Text("Password") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            enabled = !state.authInProgress,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Sign In / Sign Up buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.signIn(authEmailInput, authPasswordInput) },
                                enabled = !state.authInProgress,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Sign In")
                            }
                            Button(
                                onClick = { viewModel.signUp(authEmailInput, authPasswordInput) },
                                enabled = !state.authInProgress,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Sign Up")
                            }
                        }

                        if (state.authInProgress) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }

                        val authError = state.authError
                        if (authError != null) {
                            Text(
                                text = authError,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            // ── Developer ──────────────────────────────────────────────
            item { SettingsSectionHeader("Developer") }
            item {
                SettingsToggleRow(
                    icon = Icons.Outlined.Code,
                    title = "Dev panel",
                    subtitle = "Date override and database tools",
                    checked = state.devPanelEnabled,
                    onToggle = viewModel::setDevPanelEnabled
                )
            }
            if (state.devPanelEnabled) {
                item {
                    SettingsActionRow(
                        icon = Icons.Outlined.BugReport,
                        title = "Open dev panel",
                        subtitle = state.devDateOverride?.let { "Date: $it" } ?: "No date override",
                        onClick = onNavigateToDev
                    )
                }
            }

            // ── About ──────────────────────────────────────────────────
            item { SettingsSectionHeader("About") }
            item {
                SettingsInfoRow(
                    icon = Icons.Outlined.Info,
                    title = "SmartPlan",
                    subtitle = "Version ${state.appVersion}"
                )
            }
        }
    }

    if (showFocusSheet) {
        @Suppress("AssignedValueIsNeverRead")
        FocusDefaultsSheet(
            settings = state.focusSettings,
            onSave = { settings ->
                viewModel.saveFocusSettings(settings)
                showFocusSheet = false
            },
            onDismiss = { showFocusSheet = false }
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Reusable row types
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 16.dp, top = 24.dp, bottom = 4.dp)
    )
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit
) {
    ListItem(
        leadingContent = {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle, style = MaterialTheme.typography.bodySmall) },
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    uncheckedThumbColor = MaterialTheme.colorScheme.surface,
                    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    uncheckedBorderColor = MaterialTheme.colorScheme.outline
                )
            )
        }
    )
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        leadingContent = {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle, style = MaterialTheme.typography.bodySmall) },
        trailingContent = {
            Icon(
                Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    )
}

@Composable
private fun SettingsInfoRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    ListItem(
        leadingContent = {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle, style = MaterialTheme.typography.bodySmall) }
    )
}

@Composable
private fun ThemeModeOptionRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        headlineContent = { Text(title) },
        trailingContent = {
            RadioButton(
                selected = selected,
                onClick = onClick
            )
        }
    )
}

@Composable
private fun CloudSyncAccountCard(
    authProviderLabel: String?,
    authEmail: String?,
    isBusy: Boolean,
    isSyncing: Boolean,
    syncStatus: String?,
    authError: String?,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit
) {
    var showAuthTypeInfo by remember { mutableStateOf(false) }

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AccountCircle,
                        contentDescription = null,
                        modifier = Modifier.padding(12.dp),
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Signed in",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = authEmail ?: "Connected to Supabase",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Account type",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            IconButton(
                                onClick = { showAuthTypeInfo = true },
                                modifier = Modifier.size(20.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = "Account type info",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Text(
                            text = authProviderLabel ?: "Connected account",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    AssistChip(
                        onClick = {},
                        enabled = false,
                        label = {
                            Text(
                                when {
                                    isSyncing -> "Syncing"
                                    isBusy -> "Working"
                                    else -> "Connected"
                                }
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.CloudDone,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                }
            }

            Text(
                text = syncStatus ?: when {
                    isSyncing -> "Syncing your local data to Supabase."
                    isBusy -> "Updating your session..."
                    else -> "Cloud sync is enabled for this account."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (authError != null) {
                Text(
                    text = authError,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            OutlinedButton(
                onClick = onSyncNow,
                enabled = !isBusy && !isSyncing,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Sync Now")
            }

            FilledTonalButton(
                onClick = onSignOut,
                enabled = !isBusy && !isSyncing,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    when {
                        isSyncing -> "Syncing..."
                        isBusy -> "Signing out..."
                        else -> "Sign Out"
                    }
                )
            }
        }
    }

    if (showAuthTypeInfo) {
        @Suppress("AssignedValueIsNeverRead")
        AlertDialog(
            onDismissRequest = { showAuthTypeInfo = false },
            confirmButton = {
                TextButton(onClick = { showAuthTypeInfo = false }) {
                    Text("OK")
                }
            },
            title = { Text("Account type") },
            text = {
                Text(
                    when {

                        (authProviderLabel ?: "").contains("Google", ignoreCase = true) -> "Google account sign-in. Your data syncs to Supabase under your Google identity."
                        (authProviderLabel ?: "").contains("Email", ignoreCase = true) -> "Email/password sign-in. Your data syncs to Supabase under your email account."
                        else -> "This account is authenticated with Supabase and cloud sync is enabled."
                    }
                )
            }
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Focus defaults sheet
// ─────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FocusDefaultsSheet(
    settings: FocusSettings,
    onSave: (FocusSettings) -> Unit,
    onDismiss: () -> Unit
) {
    var workDuration by remember { mutableIntStateOf(settings.workDurationMinutes) }
    var breakDuration by remember { mutableIntStateOf(settings.breakDurationMinutes) }
    var enableBreaks by remember { mutableStateOf(settings.enableBreaks) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
            Text(
                "Focus Defaults",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(24.dp))

            Text("Work duration: ${workDuration}m", style = MaterialTheme.typography.bodyMedium)
            Slider(
                value = workDuration.toFloat(),
                onValueChange = { workDuration = it.toInt() },
                valueRange = 5f..90f,
                steps = 16
            )
            Spacer(Modifier.height(16.dp))

            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Enable breaks", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = enableBreaks,
                    onCheckedChange = { enableBreaks = it },
                    colors = SwitchDefaults.colors(
                        uncheckedThumbColor = MaterialTheme.colorScheme.surface,
                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        uncheckedBorderColor = MaterialTheme.colorScheme.outline
                    )
                )
            }

            if (enableBreaks) {
                Spacer(Modifier.height(16.dp))
                Text("Break duration: ${breakDuration}m", style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = breakDuration.toFloat(),
                    onValueChange = { breakDuration = it.toInt() },
                    valueRange = 1f..30f,
                    steps = 28
                )
            }

            Spacer(Modifier.height(24.dp))
            Button(
                onClick = { onSave(FocusSettings(workDuration, breakDuration, enableBreaks)) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Save") }
            Spacer(Modifier.height(16.dp))
        }
    }
}
