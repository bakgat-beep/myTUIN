package com.mytuin.gardenplanner.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.display.ThemeMode
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class MainViewModel
    @Inject
    constructor(
        private val displayPreferencesRepository: DisplayPreferencesRepository,
    ) : ViewModel() {
        val themeMode: StateFlow<ThemeMode> =
            displayPreferencesRepository.preferences
                .map { it.themeMode }
                .catch { e ->
                    if (e is CancellationException) throw e
                    Log.w(TAG, "Failed to read theme mode preference", e)
                    emit(ThemeMode.DEFAULT)
                }.stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                    initialValue = ThemeMode.DEFAULT,
                )

        val languageCode: StateFlow<String?> =
            displayPreferencesRepository.preferences
                .map { it.languageCode as String? }
                .catch { e ->
                    if (e is CancellationException) throw e
                    Log.w(TAG, "Failed to read language preference", e)
                    emit(null)
                }.stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                    initialValue = null,
                )

        fun syncLanguageCode(code: String) {
            viewModelScope.launch {
                try {
                    displayPreferencesRepository.setLanguageCode(code)
                } catch (e: IOException) {
                    Log.w(TAG, "Failed to sync system language preference", e)
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to sync system language preference", e)
                }
            }
        }

        private companion object {
            const val TAG = "MainViewModel"
            const val STOP_TIMEOUT_MS = 5_000L
        }
    }
