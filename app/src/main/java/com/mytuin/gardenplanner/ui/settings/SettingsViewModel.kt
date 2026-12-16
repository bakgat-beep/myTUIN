package com.mytuin.gardenplanner.ui.settings

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.display.AppLanguage
import com.mytuin.gardenplanner.domain.display.DisplayPreferences
import com.mytuin.gardenplanner.domain.display.ReminderFrequency
import com.mytuin.gardenplanner.domain.display.ThemeMode
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val isLoading: Boolean = true,
    val languageCode: String = DisplayPreferences.DEFAULT_LANGUAGE_CODE,
    val unitSystem: UnitSystem = UnitSystem.DEFAULT,
    val themeMode: ThemeMode = ThemeMode.DEFAULT,
    val remindersEnabled: Boolean = false,
    val reminderFrequency: ReminderFrequency = ReminderFrequency.DEFAULT,
    val includeExperimentalRules: Boolean = true,
)

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val displayPreferencesRepository: DisplayPreferencesRepository,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(SettingsUiState())
        val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

        init {
            viewModelScope.launch {
                displayPreferencesRepository.preferences
                    .catch { e ->
                        Log.w(TAG, "Failed to observe display preferences", e)
                        _uiState.update { it.copy(isLoading = false) }
                    }.collect { prefs ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                languageCode = prefs.languageCode,
                                unitSystem = prefs.unitSystem,
                                themeMode = prefs.themeMode,
                                remindersEnabled = prefs.remindersEnabled,
                                reminderFrequency = prefs.reminderFrequency,
                                includeExperimentalRules = prefs.includeExperimentalRules,
                            )
                        }
                    }
            }
        }

        fun setLanguage(language: AppLanguage) {
            viewModelScope.launch {
                displayPreferencesRepository.setLanguageCode(language.code)
            }
        }

        fun setUnitSystem(unitSystem: UnitSystem) {
            viewModelScope.launch {
                displayPreferencesRepository.setUnitSystem(unitSystem)
            }
        }

        fun setThemeMode(themeMode: ThemeMode) {
            viewModelScope.launch {
                displayPreferencesRepository.setThemeMode(themeMode)
            }
        }

        private companion object {
            const val TAG = "SettingsVM"
        }
    }
