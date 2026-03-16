package com.smartplan.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.work.WorkManager
import com.smartplan.app.data.local.datastore.SmartPlanDataStore
import com.smartplan.app.domain.model.ThemeMode
import com.smartplan.app.notification.NotificationScheduler
import com.smartplan.app.presentation.navigation.SmartPlanNavGraph
import com.smartplan.app.presentation.theme.SmartPlanTheme
import com.smartplan.app.worker.SyncWorker
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var dataStore: SmartPlanDataStore

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            // Permission result — nothing extra needed; the toggle in Settings
            // drives whether we actually schedule alarms.
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Create the notification channel (safe to call multiple times)
        NotificationScheduler.createNotificationChannel(this)

        // Request POST_NOTIFICATIONS on Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this, Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        // Start periodic background sync
        SyncWorker.enqueue(WorkManager.getInstance(this))

        setContent {
            val themeMode = dataStore.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM).value
            val systemInDarkTheme = isSystemInDarkTheme()

            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> systemInDarkTheme
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            SmartPlanTheme(
                darkTheme = darkTheme,
                dynamicColor = themeMode == ThemeMode.SYSTEM
            ) {
                SmartPlanNavGraph()
            }
        }
    }
}
