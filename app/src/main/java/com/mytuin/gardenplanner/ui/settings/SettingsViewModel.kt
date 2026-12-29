package com.mytuin.gardenplanner.ui.settings

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.AppLanguage
import com.mytuin.gardenplanner.domain.display.DisplayPreferences
import com.mytuin.gardenplanner.domain.display.ReminderFrequency
import com.mytuin.gardenplanner.domain.display.ThemeMode
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val languageCode: String = DisplayPreferences.DEFAULT_LANGUAGE_CODE,
    val unitSystem: UnitSystem = UnitSystem.DEFAULT,
    val themeMode: ThemeMode = ThemeMode.DEFAULT,
    val remindersEnabled: Boolean = false,
    val reminderFrequency: ReminderFrequency = ReminderFrequency.DEFAULT,
    val errorMessageRes: Int? = null,
)

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val displayPreferencesRepository: DisplayPreferencesRepository,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(SettingsUiState())
        val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()
        private var observeJob: Job? = null

        init {
            startObserving()
        }

        fun retryLoad() {
            startObserving()
        }

        private fun startObserving() {
            observeJob?.cancel()
            _uiState.update { it.copy(isLoading = true, loadFailed = false, errorMessageRes = null) }
            observeJob =
                viewModelScope.launch {
                    displayPreferencesRepository.preferences
                        .catch { e ->
                            if (e is CancellationException) throw e
                            Log.w(TAG, "Failed to observe display preferences", e)
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    loadFailed = true,
                                    errorMessageRes = R.string.settings_error_load,
                                )
                            }
                        }.collect { prefs ->
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    loadFailed = false,
                                    languageCode = prefs.languageCode,
                                    unitSystem = prefs.unitSystem,
                                    themeMode = prefs.themeMode,
                                    remindersEnabled = prefs.remindersEnabled,
                                    reminderFrequency = prefs.reminderFrequency,
                                )
                            }
                        }
                }
        }

        fun setLanguage(language: AppLanguage) {
            updatePreference("Failed to update language preference") {
                displayPreferencesRepository.setLanguageCode(language.code)
            }
        }

        fun setUnitSystem(unitSystem: UnitSystem) {
            updatePreference("Failed to update unit system preference") {
                displayPreferencesRepository.setUnitSystem(unitSystem)
            }
        }

        fun setThemeMode(themeMode: ThemeMode) {
            updatePreference("Failed to update theme preference") {
                displayPreferencesRepository.setThemeMode(themeMode)
            }
        }

        fun clearError() {
            _uiState.update { it.copy(errorMessageRes = null) }
        }

        private fun updatePreference(
            logMessage: String,
            block: suspend () -> Unit,
        ) {
            if (_uiState.value.loadFailed) return
            viewModelScope.launch {
                try {
                    block()
                } catch (e: IOException) {
                    Log.w(TAG, logMessage, e)
                    _uiState.update { it.copy(errorMessageRes = R.string.preferences_error_update) }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, logMessage, e)
                    _uiState.update { it.copy(errorMessageRes = R.string.preferences_error_update) }
                }
            }
        }

        private companion object {
            const val TAG = "SettingsVM"
        }
    }
