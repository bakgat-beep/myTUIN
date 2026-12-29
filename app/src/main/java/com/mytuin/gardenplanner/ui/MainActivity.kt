package com.mytuin.gardenplanner.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.domain.display.ThemeMode
import com.mytuin.gardenplanner.domain.reminders.ReminderRouteTarget
import com.mytuin.gardenplanner.platform.locale.AppLocaleController
import com.mytuin.gardenplanner.platform.notifications.ReminderNotificationIntents
import com.mytuin.gardenplanner.ui.navigation.MyTuinNavHost
import com.mytuin.gardenplanner.ui.theme.MyTuinTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val mainViewModel: MainViewModel by viewModels()
    private var pendingReminderTarget by mutableStateOf<ReminderRouteTarget?>(null)
    private var lastSyncedLanguageCode by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            pendingReminderTarget = ReminderNotificationIntents.extractRouteTarget(intent)
        } else {
            lastSyncedLanguageCode = savedInstanceState.getString(KEY_LAST_SYNCED_LANGUAGE)
        }
        setContent {
            val themeMode by mainViewModel.themeMode.collectAsStateWithLifecycle()
            val languageCode by mainViewModel.languageCode.collectAsStateWithLifecycle()
            LaunchedEffect(languageCode) {
                val code = languageCode ?: return@LaunchedEffect
                val systemCode = AppLocaleController.readSystemAppLanguageCode(this@MainActivity)
                if (systemCode != null && lastSyncedLanguageCode == null && systemCode != code) {
                    lastSyncedLanguageCode = systemCode
                    mainViewModel.syncLanguageCode(systemCode)
                    return@LaunchedEffect
                }
                lastSyncedLanguageCode = code
                AppLocaleController.applyLocale(
                    context = this@MainActivity,
                    languageCode = code,
                    recreateOnLegacyChange = true,
                )
            }
            val darkTheme =
                when (themeMode) {
                    ThemeMode.SYSTEM -> isSystemInDarkTheme()
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK -> true
                }
            MyTuinTheme(darkTheme = darkTheme) {
                MyTuinNavHost(
                    pendingReminderTarget = pendingReminderTarget,
                    onReminderTargetHandled = { pendingReminderTarget = null },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val systemCode = AppLocaleController.readSystemAppLanguageCode(this) ?: return
        val knownCode = lastSyncedLanguageCode ?: return
        if (systemCode != knownCode) {
            lastSyncedLanguageCode = systemCode
            mainViewModel.syncLanguageCode(systemCode)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_LAST_SYNCED_LANGUAGE, lastSyncedLanguageCode)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        ReminderNotificationIntents.extractRouteTarget(intent)?.let { target ->
            pendingReminderTarget = target
        }
    }

    private companion object {
        const val KEY_LAST_SYNCED_LANGUAGE = "last_synced_language_code"
    }
}
