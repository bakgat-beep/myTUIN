package com.mytuin.gardenplanner.ui.settings

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.ReminderFrequency
import com.mytuin.gardenplanner.domain.display.ReminderTimeSlot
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
import com.mytuin.gardenplanner.domain.repository.WeatherCacheRepository
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.vocabulary.GardenPlantPreferenceKind
import com.mytuin.gardenplanner.domain.vocabulary.GardenPreferenceKey
import com.mytuin.gardenplanner.domain.vocabulary.GardenPriority
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemType
import com.mytuin.gardenplanner.domain.error.runSuspendCatching
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.ui.components.safeUserErrorMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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
        private val weatherCacheRepository: WeatherCacheRepository,
    ) : ViewModel() {
        private val categoryWriteMutex = Mutex()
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
                    if (e is CancellationException) throw e
                    Log.w(TAG, "Failed to observe garden preferences", e)
                    _uiState.update { it.copy(isLoading = false, errorMessageRes = R.string.preferences_error_load) }
                }.collect { (bundle, displayPrefs) ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            garden = bundle.garden,
                            includeExperimentalRules = displayPrefs.includeExperimentalRules,
                            weatherEnabled = displayPrefs.weatherEnabled,
                            remindersEnabled = displayPrefs.remindersEnabled,
                            reminderFrequency = displayPrefs.reminderFrequency,
                            reminderTimeSlot = displayPrefs.reminderTimeSlot,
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

        fun setIncludeExperimentalRules(enabled: Boolean) {
            runDisplayPrefWrite("Failed to update experimental rules setting") {
                displayPreferencesRepository.setIncludeExperimentalRules(enabled)
            }
        }

        fun setWeatherEnabled(enabled: Boolean) {
            runDisplayPrefWrite("Failed to update weather setting") {
                displayPreferencesRepository.setWeatherEnabled(enabled)
                if (!enabled) {
                    weatherCacheRepository.clearAll()
                }
            }
        }

        fun setReminderTimeSlot(slot: ReminderTimeSlot) {
            val previousSlot = _uiState.value.reminderTimeSlot
            val enabled = _uiState.value.remindersEnabled
            val frequency = _uiState.value.reminderFrequency
            runDisplayPrefWrite("Failed to update reminder time slot") {
                displayPreferencesRepository.setReminderTimeSlot(slot)
                if (enabled) {
                    try {
                        reminderScheduler.syncSchedule(enabled = true, frequency = frequency, timeSlot = slot)
                    } catch (e: IOException) {
                        rollbackReminderTimeSlot(previousSlot)
                        throw e
                    } catch (e: SecurityException) {
                        rollbackReminderTimeSlot(previousSlot)
                        throw e
                    } catch (e: IllegalStateException) {
                        rollbackReminderTimeSlot(previousSlot)
                        throw e
                    }
                }
            }
        }

        private suspend fun rollbackReminderTimeSlot(previousSlot: ReminderTimeSlot) {
            runSuspendCatching { displayPreferencesRepository.setReminderTimeSlot(previousSlot) }
                .onFailure { Log.w(TAG, "Failed to roll back reminder time slot setting", it) }
        }

        fun refreshPermissionState() {
            _uiState.update { it.copy(hasNotificationPermission = reminderNotifier.canPostNotifications()) }
        }

        fun setRemindersEnabled(enabled: Boolean) {
            val previousEnabled = _uiState.value.remindersEnabled
            val frequency = _uiState.value.reminderFrequency
            val timeSlot = _uiState.value.reminderTimeSlot
            runDisplayPrefWrite("Failed to update reminders enabled setting") {
                displayPreferencesRepository.setRemindersEnabled(enabled)
                try {
                    reminderScheduler.syncSchedule(enabled = enabled, frequency = frequency, timeSlot = timeSlot)
                    if (!enabled) {
                        reminderNotifier.cancelAll()
                    }
                } catch (e: IOException) {
                    rollbackReminderEnabled(previousEnabled)
                    throw e
                } catch (e: SecurityException) {
                    rollbackReminderEnabled(previousEnabled)
                    throw e
                } catch (e: IllegalStateException) {
                    rollbackReminderEnabled(previousEnabled)
                    throw e
                }
                _uiState.update { it.copy(hasNotificationPermission = reminderNotifier.canPostNotifications()) }
            }
        }

        private suspend fun rollbackReminderEnabled(previousEnabled: Boolean) {
            runSuspendCatching { displayPreferencesRepository.setRemindersEnabled(previousEnabled) }
                .onFailure { Log.w(TAG, "Failed to roll back reminders enabled setting", it) }
        }

        fun setReminderFrequency(frequency: ReminderFrequency) {
            val previousFrequency = _uiState.value.reminderFrequency
            val enabled = _uiState.value.remindersEnabled
            val timeSlot = _uiState.value.reminderTimeSlot
            runDisplayPrefWrite("Failed to update reminder frequency") {
                displayPreferencesRepository.setReminderFrequency(frequency)
                if (enabled) {
                    try {
                        reminderScheduler.syncSchedule(enabled = true, frequency = frequency, timeSlot = timeSlot)
                    } catch (e: IOException) {
                        rollbackReminderFrequency(previousFrequency)
                        throw e
                    } catch (e: SecurityException) {
                        rollbackReminderFrequency(previousFrequency)
                        throw e
                    } catch (e: IllegalStateException) {
                        rollbackReminderFrequency(previousFrequency)
                        throw e
                    }
                }
            }
        }

        private suspend fun rollbackReminderFrequency(previousFrequency: ReminderFrequency) {
            runSuspendCatching { displayPreferencesRepository.setReminderFrequency(previousFrequency) }
                .onFailure { Log.w(TAG, "Failed to roll back reminder frequency", it) }
        }

        fun setQuietHours(
            enabled: Boolean,
            startHour: Int,
            endHour: Int,
        ) {
            runDisplayPrefWrite("Failed to update quiet hours") {
                displayPreferencesRepository.setQuietHours(enabled, startHour, endHour)
            }
        }

        fun toggleReminderCategory(type: InboxItemType) {
            runDisplayPrefWrite("Failed to update reminder category") {
                categoryWriteMutex.withLock {
                    val current = displayPreferencesRepository.preferences.first().disabledReminderCategories
                    val updated = if (type.id in current) current - type.id else current + type.id
                    displayPreferencesRepository.setDisabledReminderCategories(updated)
                }
            }
        }

        fun checkRemindersNow() {
            if (_uiState.value.isCheckingReminders) return
            _uiState.update { it.copy(isCheckingReminders = true) }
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
                            ReminderRunOutcome.SKIPPED_DISABLED -> R.string.preferences_reminders_status_disabled to null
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
                    val msg = safeUserErrorMessage(e)
                    _uiState.update {
                        it.copy(
                            errorMessage = msg,
                            errorMessageRes = if (msg == null) R.string.preferences_error_check_reminders else null,
                        )
                    }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to run reminder check", e)
                    _uiState.update { it.copy(errorMessageRes = R.string.preferences_error_check_reminders) }
                } finally {
                    _uiState.update { it.copy(isCheckingReminders = false) }
                }
            }
        }

        fun setPriority(
            key: GardenPreferenceKey,
            priority: GardenPriority?,
        ) {
            val gardenId = _uiState.value.garden?.id ?: return
            runGardenPrefWrite("Failed to update priority preference") {
                if (priority == null) {
                    preferenceRepository.clearPreference(gardenId, key)
                } else {
                    preferenceRepository.setPreference(GardenPreference(gardenId = gardenId, key = key, priority = priority))
                }
            }
        }

        fun setPlantPreference(
            plantId: String,
            kind: GardenPlantPreferenceKind?,
        ) {
            val gardenId = _uiState.value.garden?.id ?: return
            runGardenPrefWrite("Failed to update plant preference") {
                preferenceRepository.setPlantPreference(gardenId, plantId, kind)
            }
        }

        private fun runDisplayPrefWrite(
            logMessage: String,
            block: suspend () -> Unit,
        ) {
            viewModelScope.launch {
                try {
                    block()
                } catch (e: IOException) {
                    Log.w(TAG, logMessage, e)
                    _uiState.update { it.copy(errorMessageRes = R.string.preferences_error_update) }
                } catch (e: SecurityException) {
                    Log.w(TAG, logMessage, e)
                    _uiState.update { it.copy(errorMessageRes = R.string.preferences_error_update) }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, logMessage, e)
                    _uiState.update { it.copy(errorMessageRes = R.string.preferences_error_update) }
                }
            }
        }

        private fun runGardenPrefWrite(
            logMessage: String,
            block: suspend () -> Unit,
        ) {
            viewModelScope.launch {
                try {
                    block()
                } catch (e: DomainError) {
                    val msg = safeUserErrorMessage(e)
                    _uiState.update {
                        it.copy(
                            errorMessage = msg,
                            errorMessageRes = if (msg == null) R.string.preferences_error_update else null,
                        )
                    }
                } catch (e: IllegalArgumentException) {
                    val msg = safeUserErrorMessage(e)
                    _uiState.update {
                        it.copy(
                            errorMessage = msg,
                            errorMessageRes = if (msg == null) R.string.preferences_error_update else null,
                        )
                    }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, logMessage, e)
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
