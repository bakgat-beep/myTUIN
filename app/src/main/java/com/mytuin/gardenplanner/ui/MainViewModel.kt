package com.mytuin.gardenplanner.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.display.ThemeMode
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class MainViewModel
    @Inject
    constructor(
        displayPreferencesRepository: DisplayPreferencesRepository,
    ) : ViewModel() {
        val themeMode: StateFlow<ThemeMode> =
            displayPreferencesRepository.preferences
                .map { it.themeMode }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                    initialValue = ThemeMode.DEFAULT,
                )

        val languageCode: StateFlow<String?> =
            displayPreferencesRepository.preferences
                .map { it.languageCode as String? }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                    initialValue = null,
                )

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
        }
    }
