package com.mytuin.gardenplanner.ui.soil

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.NewMeasurement
import com.mytuin.gardenplanner.domain.model.garden.NewObservation
import com.mytuin.gardenplanner.domain.model.garden.NewSoilRecord
import com.mytuin.gardenplanner.domain.model.garden.ObservationStructuredValues
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.repository.SoilRecordRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.measurement.CreateMeasurement
import com.mytuin.gardenplanner.domain.usecases.observation.CreateObservation
import com.mytuin.gardenplanner.domain.usecases.soil.CreateSoilRecord
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Suppress("LongParameterList", "TooManyFunctions")
@HiltViewModel
class RecordSoilViewModel
    @Inject
    constructor(
        private val observeActiveGarden: ObserveActiveGarden,
        private val growingSpaceRepository: GrowingSpaceRepository,
        private val soilRecordRepository: SoilRecordRepository,
        private val createMeasurement: CreateMeasurement,
        private val createObservation: CreateObservation,
        private val createSoilRecord: CreateSoilRecord,
        private val displayPreferencesRepository: DisplayPreferencesRepository,
        private val clock: Clock,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(RecordSoilUiState())
        val uiState: StateFlow<RecordSoilUiState> = _uiState.asStateFlow()

        init {
            observeUnitPreferences()
            loadContext(initialSpaceId = null)
        }

        private fun observeUnitPreferences() {
            viewModelScope.launch {
                displayPreferencesRepository.preferences.collect { prefs ->
                    _uiState.update { it.copy(unitSystem = prefs.unitSystem) }
                }
            }
        }

        fun initialize(
            initialSpaceId: String?,
            initialTab: SoilEntryTab? = null,
        ) {
            if (initialTab != null) {
                _uiState.update { it.copy(activeTab = initialTab) }
            }
            loadContext(initialSpaceId)
        }

        private fun loadContext(initialSpaceId: String?) {
            viewModelScope.launch {
                val garden = observeActiveGarden().firstOrNull() ?: return@launch
                val spaces = growingSpaceRepository.observeGrowingSpacesInGarden(garden.id).firstOrNull().orEmpty()
                val chosenSpace =
                    when {
                        initialSpaceId != null && spaces.any { it.id == initialSpaceId } -> initialSpaceId
                        else -> _uiState.value.selectedSpaceId ?: spaces.firstOrNull()?.id
                    }
                _uiState.update {
                    it.copy(
                        garden = garden,
                        growingSpaces = spaces,
                        selectedSpaceId = chosenSpace,
                        errorMessage = null,
                        errorMessageRes = null,
                    )
                }
            }
        }

        fun selectSpace(spaceId: String?) {
            _uiState.update { it.copy(selectedSpaceId = spaceId) }
        }

        fun selectTab(tab: SoilEntryTab) {
            _uiState.update { it.copy(activeTab = tab, errorMessage = null, errorMessageRes = null) }
        }

        fun selectMeasurement(option: SoilMeasurementOption) {
            _uiState.update { it.copy(selectedMeasurement = option, errorMessage = null, errorMessageRes = null) }
        }

        fun setMeasurementValue(value: String) {
            _uiState.update { it.copy(measurementValue = value, errorMessage = null, errorMessageRes = null) }
        }

        fun setObservationType(type: ObservationType) {
            _uiState.update { it.copy(observationType = type) }
        }

        fun togglePreset(preset: SoilConditionPreset) {
            _uiState.update { state ->
                val next =
                    if (preset in state.selectedPresets) {
                        state.selectedPresets - preset
                    } else {
                        state.selectedPresets + preset
                    }
                state.copy(selectedPresets = next, errorMessage = null, errorMessageRes = null)
            }
        }

        fun setNotes(notes: String) {
            _uiState.update { it.copy(notes = notes, errorMessage = null, errorMessageRes = null) }
        }

        fun save(onSuccess: () -> Unit) {
            val state = _uiState.value
            val garden =
                state.garden ?: run {
                    _uiState.update { it.copy(errorMessageRes = R.string.soil_error_no_garden, errorMessage = null) }
                    return
                }
            if (state.activeTab == SoilEntryTab.MEASUREMENT) {
                saveMeasurementEntry(garden.id, state, onSuccess)
            } else {
                saveObservationEntry(garden.id, state, onSuccess)
            }
        }

        private fun saveMeasurementEntry(
            gardenId: String,
            state: RecordSoilUiState,
            onSuccess: () -> Unit,
        ) {
            val parsed = state.measurementValue.trim().toDoubleOrNull()
            if (parsed == null) {
                _uiState.update { it.copy(errorMessageRes = R.string.soil_error_invalid_number, errorMessage = null) }
                return
            }
            if (state.selectedMeasurement == SoilMeasurementOption.PH && (parsed < MIN_PH || parsed > MAX_PH)) {
                _uiState.update { it.copy(errorMessageRes = R.string.soil_error_invalid_ph, errorMessage = null) }
                return
            }
            viewModelScope.launch {
                _uiState.update { it.copy(isSaving = true, errorMessage = null, errorMessageRes = null) }
                try {
                    ensureSoilRecordExists(gardenId, state.selectedSpaceId, state.growingSpaces)
                    val nowMillis = clock.nowMillis()
                    val zoned = Instant.ofEpochMilli(nowMillis).atZone(state.garden.resolvedZoneId())
                    val canonicalValue =
                        if (state.selectedMeasurement == SoilMeasurementOption.TEMPERATURE &&
                            state.unitSystem == UnitSystem.IMPERIAL
                        ) {
                            UnitConverter.fahrenheitToCelsius(parsed)
                        } else {
                            parsed
                        }
                    createMeasurement(
                        NewMeasurement(
                            gardenId = gardenId,
                            property = state.selectedMeasurement.property,
                            value = canonicalValue,
                            unit = state.selectedMeasurement.unit,
                            measuredAt = KnownDate(date = zoned.toLocalDate(), time = zoned.toLocalTime()),
                            confidence = Confidence.HIGH,
                            growingSpaceId = state.selectedSpaceId,
                            notes = state.notes.ifBlank { null },
                        ),
                    )
                    resetAfterSave(onSuccess)
                } catch (e: DomainError) {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = e.message,
                            errorMessageRes = R.string.quick_log_error_save_failed,
                        )
                    }
                } catch (e: IllegalArgumentException) {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = e.message,
                            errorMessageRes = R.string.quick_log_error_save_failed,
                        )
                    }
                }
            }
        }

        private fun saveObservationEntry(
            gardenId: String,
            state: RecordSoilUiState,
            onSuccess: () -> Unit,
        ) {
            val combinedNotes =
                (state.selectedPresets.map { it.noteTag } + listOfNotNull(state.notes.trim().takeIf { it.isNotEmpty() }))
                    .joinToString("; ")
            if (combinedNotes.isBlank()) {
                _uiState.update { it.copy(errorMessageRes = R.string.soil_error_empty_observation, errorMessage = null) }
                return
            }
            val structured = buildStructuredValues(state.selectedPresets)
            viewModelScope.launch {
                _uiState.update { it.copy(isSaving = true, errorMessage = null, errorMessageRes = null) }
                try {
                    ensureSoilRecordExists(gardenId, state.selectedSpaceId, state.growingSpaces)
                    val derivedType = deriveObservationType(state.selectedPresets, state.observationType)
                    createObservation(
                        NewObservation(
                            gardenId = gardenId,
                            observedAt = clock.nowMillis(),
                            observationType = derivedType,
                            confidence = Confidence.MODERATE,
                            growingSpaceId = state.selectedSpaceId,
                            structuredValues = structured.toJsonString(),
                            notes = combinedNotes,
                        ),
                    )
                    resetAfterSave(onSuccess)
                } catch (e: DomainError) {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = e.message,
                            errorMessageRes = R.string.quick_log_error_save_failed,
                        )
                    }
                } catch (e: IllegalArgumentException) {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = e.message,
                            errorMessageRes = R.string.quick_log_error_save_failed,
                        )
                    }
                }
            }
        }

        private fun buildStructuredValues(presets: Set<SoilConditionPreset>): ObservationStructuredValues =
            ObservationStructuredValues(
                lightCondition = presets.lastOrNull { it.light != null }?.light,
                soilTexture = presets.lastOrNull { it.texture != null }?.texture,
                soilDrainage = presets.lastOrNull { it.drainage != null }?.drainage,
                frostRisk = if (presets.any { it.frostRisk == true }) true else null,
                findings = presets.map { it.name.lowercase() },
            )

        private suspend fun ensureSoilRecordExists(
            gardenId: String,
            spaceId: String?,
            spaces: List<GrowingSpace>,
        ) {
            val existing = soilRecordRepository.observeSoilRecordsInGarden(gardenId).firstOrNull().orEmpty()
            val alreadyPresent = existing.any { it.growingSpaceId == spaceId && it.areaId == null }
            if (!alreadyPresent) {
                val spaceName = spaces.firstOrNull { it.id == spaceId }?.name
                val name = if (spaceName != null) "$spaceName soil" else "Garden soil"
                createSoilRecord(NewSoilRecord(gardenId = gardenId, growingSpaceId = spaceId, name = name))
            }
        }

        private fun deriveObservationType(
            presets: Set<SoilConditionPreset>,
            fallback: ObservationType,
        ): ObservationType =
            when {
                presets.any { it.light != null } && fallback == ObservationType.SOIL -> ObservationType.ENVIRONMENT
                else -> fallback
            }

        private fun resetAfterSave(onSuccess: () -> Unit) {
            _uiState.update {
                it.copy(
                    isSaving = false,
                    measurementValue = "",
                    selectedPresets = emptySet(),
                    notes = "",
                    errorMessage = null,
                    errorMessageRes = null,
                )
            }
            onSuccess()
        }

        private companion object {
            const val MIN_PH = 0.0
            const val MAX_PH = 14.0
        }
    }
