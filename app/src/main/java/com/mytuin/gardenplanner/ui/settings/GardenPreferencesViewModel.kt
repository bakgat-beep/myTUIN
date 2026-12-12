package com.mytuin.gardenplanner.ui.settings

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.AppLanguage
import com.mytuin.gardenplanner.domain.display.ReminderFrequency
import com.mytuin.gardenplanner.domain.display.ThemeMode
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GardenPreference
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.isCatalogVisible
import com.mytuin.gardenplanner.domain.reminders.ReminderNotifier
import com.mytuin.gardenplanner.domain.reminders.ReminderRunOutcome
import com.mytuin.gardenplanner.domain.reminders.ReminderScheduler
import com.mytuin.gardenplanner.domain.reminders.RunReminderCheckUseCase
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.GardenPreferenceRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.vocabulary.GardenPlantPreferenceKind
import com.mytuin.gardenplanner.domain.vocabulary.GardenPreferenceKey
import com.mytuin.gardenplanner.domain.vocabulary.GardenPriority
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("LongParameterList", "TooManyFunctions")
@HiltViewModel
class GardenPreferencesViewModel
    @Inject
    constructor(
        private val observeActiveGarden: ObserveActiveGarden,
        private val plantRepository: PlantRepository,
        private val preferenceRepository: GardenPreferenceRepository,
        private val displayPreferencesRepository: DisplayPreferencesRepository,
        private val reminderScheduler: ReminderScheduler,
        private val reminderNotifier: ReminderNotifier,
        private val runReminderCheck: RunReminderCheckUseCase,
    ) : ViewModel() {
        private val _uiState =
            MutableStateFlow(
                GardenPreferencesUiState(
                    hasNotificationPermission = reminderNotifier.canPostNotifications(),
                ),
            )
        val uiState: StateFlow<GardenPreferencesUiState> = _uiState.asStateFlow()

        init {
            observeAll()
        }

        private fun observeAll() {
            viewModelScope.launch {
                val gardenBundleFlow =
                    observeActiveGarden().flatMapLatest { garden ->
                        if (garden == null) {
                            flowOf(GardenPrefBundle())
                        } else {
                            observeGardenPreferencesBundle(garden)
                        }
                    }
                combine(gardenBundleFlow, displayPreferencesRepository.preferences) { bundle, displayPrefs ->
                    bundle to displayPrefs
                }.catch { e ->
                    Log.w(TAG, "Failed to observe garden preferences", e)
                    _uiState.update { it.copy(isLoading = false) }
                }.collect { (bundle, displayPrefs) ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            garden = bundle.garden,
                            themeMode = displayPrefs.themeMode,
                            unitSystem = displayPrefs.unitSystem,
                            languageCode = displayPrefs.languageCode,
                            includeExperimentalRules = displayPrefs.includeExperimentalRules,
                            remindersEnabled = displayPrefs.remindersEnabled,
                            reminderFrequency = displayPrefs.reminderFrequency,
                            quietHoursEnabled = displayPrefs.quietHoursEnabled,
                            quietHoursStartHour = displayPrefs.quietHoursStartHour,
                            quietHoursEndHour = displayPrefs.quietHoursEndHour,
                            disabledReminderCategories = displayPrefs.disabledReminderCategories,
                            hasNotificationPermission = reminderNotifier.canPostNotifications(),
                            scalarPriorities = bundle.scalarPriorities,
                            plants = bundle.plants,
                            plantPreferences = bundle.plantPreferences,
                        )
                    }
                }
            }
        }

        private fun observeGardenPreferencesBundle(garden: Garden) =
            combine(
                preferenceRepository.observePreferences(garden.id),
                preferenceRepository.observePlantPreferences(garden.id, GardenPlantPreferenceKind.FAVOURITE),
                preferenceRepository.observePlantPreferences(garden.id, GardenPlantPreferenceKind.AVOID),
                plantRepository.observePlants(),
            ) { prefs, favourites, avoids, plants ->
                val scalarMap =
                    GardenPreferenceKey.entries.associateWith { key ->
                        prefs.firstOrNull { it.key == key }?.priority
                    }
                val plantPrefMap = mutableMapOf<String, GardenPlantPreferenceKind>()
                favourites.forEach { plantPrefMap[it.plantId] = GardenPlantPreferenceKind.FAVOURITE }
                avoids.forEach { plantPrefMap[it.plantId] = GardenPlantPreferenceKind.AVOID }
                val visiblePlants =
                    plants
                        .filter { it.status == RecordStatus.ACTIVE && it.isCatalogVisible() }
                        .sortedBy { it.canonicalName }
                GardenPrefBundle(
                    garden = garden,
                    scalarPriorities = scalarMap,
                    plants = visiblePlants,
                    plantPreferences = plantPrefMap,
                )
            }

        fun setThemeMode(themeMode: ThemeMode) {
            viewModelScope.launch {
                displayPreferencesRepository.setThemeMode(themeMode)
            }
        }

        fun setUnitSystem(unitSystem: UnitSystem) {
            viewModelScope.launch {
                displayPreferencesRepository.setUnitSystem(unitSystem)
            }
        }

        fun setLanguage(language: AppLanguage) {
            viewModelScope.launch {
                displayPreferencesRepository.setLanguageCode(language.code)
            }
        }

        fun setIncludeExperimentalRules(enabled: Boolean) {
            viewModelScope.launch {
                displayPreferencesRepository.setIncludeExperimentalRules(enabled)
            }
        }

        fun refreshPermissionState() {
            _uiState.update { it.copy(hasNotificationPermission = reminderNotifier.canPostNotifications()) }
        }

        fun setRemindersEnabled(enabled: Boolean) {
            viewModelScope.launch {
                displayPreferencesRepository.setRemindersEnabled(enabled)
                reminderScheduler.syncSchedule(
                    enabled = enabled,
                    frequency = _uiState.value.reminderFrequency,
                )
                if (!enabled) {
                    reminderNotifier.cancelAll()
                }
                _uiState.update {
                    it.copy(hasNotificationPermission = reminderNotifier.canPostNotifications())
                }
            }
        }

        fun setReminderFrequency(frequency: ReminderFrequency) {
            viewModelScope.launch {
                displayPreferencesRepository.setReminderFrequency(frequency)
                if (_uiState.value.remindersEnabled) {
                    reminderScheduler.syncSchedule(enabled = true, frequency = frequency)
                }
            }
        }

        fun setQuietHours(
            enabled: Boolean,
            startHour: Int,
            endHour: Int,
        ) {
            viewModelScope.launch {
                displayPreferencesRepository.setQuietHours(enabled, startHour, endHour)
            }
        }

        fun toggleReminderCategory(type: InboxItemType) {
            viewModelScope.launch {
                val current = _uiState.value.disabledReminderCategories
                val updated = if (type.id in current) current - type.id else current + type.id
                displayPreferencesRepository.setDisabledReminderCategories(updated)
            }
        }

        fun checkRemindersNow() {
            viewModelScope.launch {
                try {
                    val result = runReminderCheck()
                    val (resId, arg) =
                        when (result.outcome) {
                            ReminderRunOutcome.DELIVERED -> R.string.preferences_reminders_status_sent to result.sentCount
                            ReminderRunOutcome.SKIPPED_QUIET_HOURS -> R.string.preferences_reminders_status_quiet to null
                            ReminderRunOutcome.SKIPPED_COOLDOWN -> R.string.preferences_reminders_status_cooldown to null
                            ReminderRunOutcome.SKIPPED_NO_GARDEN -> R.string.preferences_reminders_status_no_garden to null
                            ReminderRunOutcome.SKIPPED_NO_PERMISSION -> R.string.preferences_reminders_status_no_permission to null
                            ReminderRunOutcome.SKIPPED_DISABLED -> R.string.preferences_reminders_status_no_candidates to null
                            ReminderRunOutcome.SKIPPED_NO_CANDIDATES -> R.string.preferences_reminders_status_no_candidates to null
                            ReminderRunOutcome.FAILED -> R.string.preferences_reminders_status_failed to null
                        }
                    _uiState.update {
                        it.copy(
                            hasNotificationPermission = reminderNotifier.canPostNotifications(),
                            statusMessageRes = resId,
                            statusMessageArg = arg,
                        )
                    }
                } catch (e: DomainError) {
                    _uiState.update { it.copy(errorMessage = e.message) }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to run reminder check", e)
                    _uiState.update { it.copy(errorMessageRes = R.string.preferences_error_check_reminders) }
                }
            }
        }

        fun setPriority(
            key: GardenPreferenceKey,
            priority: GardenPriority?,
        ) {
            val gardenId = _uiState.value.garden?.id ?: return
            viewModelScope.launch {
                try {
                    if (priority == null) {
                        preferenceRepository.clearPreference(gardenId, key)
                    } else {
                        preferenceRepository.setPreference(GardenPreference(gardenId = gardenId, key = key, priority = priority))
                    }
                } catch (e: DomainError) {
                    _uiState.update { it.copy(errorMessage = e.message) }
                } catch (e: IllegalArgumentException) {
                    _uiState.update {
                        it.copy(
                            errorMessage = e.message,
                            errorMessageRes = if (e.message == null) R.string.preferences_error_update else null,
                        )
                    }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to update priority preference", e)
                    _uiState.update { it.copy(errorMessageRes = R.string.preferences_error_update) }
                }
            }
        }

        fun setPlantPreference(
            plantId: String,
            kind: GardenPlantPreferenceKind?,
        ) {
            val gardenId = _uiState.value.garden?.id ?: return
            viewModelScope.launch {
                try {
                    preferenceRepository.setPlantPreference(gardenId, plantId, kind)
                } catch (e: DomainError) {
                    _uiState.update { it.copy(errorMessage = e.message) }
                } catch (e: IllegalArgumentException) {
                    _uiState.update {
                        it.copy(
                            errorMessage = e.message,
                            errorMessageRes = if (e.message == null) R.string.preferences_error_update else null,
                        )
                    }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to update plant preference", e)
                    _uiState.update { it.copy(errorMessageRes = R.string.preferences_error_update) }
                }
            }
        }

        fun clearStatus() {
            _uiState.update { it.copy(statusMessage = null, statusMessageRes = null, statusMessageArg = null) }
        }

        fun clearError() {
            _uiState.update { it.copy(errorMessage = null, errorMessageRes = null) }
        }

        private data class GardenPrefBundle(
            val garden: Garden? = null,
            val scalarPriorities: Map<GardenPreferenceKey, GardenPriority?> = emptyMap(),
            val plants: List<Plant> = emptyList(),
            val plantPreferences: Map<String, GardenPlantPreferenceKind> = emptyMap(),
        )

        private companion object {
            const val TAG = "GardenPreferencesVM"
        }
    }
