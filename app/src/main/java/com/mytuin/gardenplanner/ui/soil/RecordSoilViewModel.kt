package com.mytuin.gardenplanner.ui.soil

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.database.TransactionRunner
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.NewMeasurement
import com.mytuin.gardenplanner.domain.model.garden.NewObservation
import com.mytuin.gardenplanner.domain.model.garden.NewSoilRecord
import com.mytuin.gardenplanner.domain.model.garden.NewSource
import com.mytuin.gardenplanner.domain.model.garden.ObservationStructuredValues
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.repository.SoilRecordRepository
import com.mytuin.gardenplanner.domain.repository.SourceRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveAreasInGarden
import com.mytuin.gardenplanner.domain.usecases.measurement.CreateMeasurement
import com.mytuin.gardenplanner.domain.usecases.observation.CreateObservation
import com.mytuin.gardenplanner.domain.usecases.soil.CreateSoilRecord
import com.mytuin.gardenplanner.domain.usecases.source.CreateSource
import com.mytuin.gardenplanner.domain.validation.MeasurementValidator
import com.mytuin.gardenplanner.domain.validation.NumberInputParser
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.ui.components.safeUserErrorMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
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
        private val transactionRunner: TransactionRunner,
        private val observeAreasInGarden: ObserveAreasInGarden,
        private val sourceRepository: SourceRepository,
        private val createSource: CreateSource,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(RecordSoilUiState())
        val uiState: StateFlow<RecordSoilUiState> = _uiState.asStateFlow()

        private var lastInitialSpaceId: String? = null
        private var lastInitialAreaId: String? = null
        private var loadContextJob: Job? = null

        init {
            observeUnitPreferences()
            observeSources()
            loadContext(initialSpaceId = null, initialAreaId = null)
        }

        private fun observeUnitPreferences() {
            viewModelScope.launch {
                displayPreferencesRepository.preferences
                    .catch { e ->
                        if (e is CancellationException) throw e
                        Log.w(TAG, "Failed to observe display preferences", e)
                    }.collect { prefs ->
                        _uiState.update { it.copy(unitSystem = prefs.unitSystem) }
                    }
            }
        }

        private fun observeSources() {
            viewModelScope.launch {
                sourceRepository
                    .observeAllSources()
                    .catch { e ->
                        if (e is CancellationException) throw e
                        Log.w(TAG, "Failed to observe sources", e)
                    }.collect { sources ->
                        _uiState.update { it.copy(availableSources = sources) }
                    }
            }
        }

        fun initialize(
            initialSpaceId: String?,
            initialTab: SoilEntryTab? = null,
            initialAreaId: String? = null,
        ) {
            lastInitialSpaceId = initialSpaceId
            lastInitialAreaId = initialAreaId
            _uiState.update {
                it.copy(
                    activeTab = initialTab ?: SoilEntryTab.MEASUREMENT,
                    selectedMeasurement = SoilMeasurementOption.PH,
                    measurementValue = "",
                    observationType = ObservationType.SOIL,
                    selectedPresets = emptySet(),
                    notes = "",
                    selectedSourceId = null,
                    errorMessage = null,
                    errorMessageRes = null,
                    loadErrorRes = null,
                )
            }
            loadContext(initialSpaceId, initialAreaId, resetTarget = true)
        }

        fun retryLoad() {
            loadContext(lastInitialSpaceId, lastInitialAreaId, resetTarget = false)
        }

        private fun loadContext(
            initialSpaceId: String?,
            initialAreaId: String?,
            resetTarget: Boolean = false,
        ) {
            loadContextJob?.cancel()
            loadContextJob =
                viewModelScope.launch {
                    _uiState.update { it.copy(isLoading = true, loadErrorRes = null) }
                    try {
                        val garden = observeActiveGarden().firstOrNull()
                        if (garden == null) {
                            _uiState.update { it.copy(isLoading = false, garden = null, loadErrorRes = null) }
                            return@launch
                        }
                        val spaces = growingSpaceRepository.observeGrowingSpacesInGarden(garden.id).firstOrNull().orEmpty()
                        val areas = observeAreasInGarden(garden.id).firstOrNull().orEmpty()
                        val chosenArea =
                            when {
                                initialAreaId != null && (areas.isEmpty() || areas.any { it.id == initialAreaId }) -> initialAreaId
                                initialSpaceId != null -> spaces.firstOrNull { it.id == initialSpaceId }?.areaId
                                resetTarget -> null
                                else -> _uiState.value.selectedAreaId
                            }
                        val chosenSpace =
                            when {
                                initialSpaceId != null && spaces.any { it.id == initialSpaceId } -> initialSpaceId
                                initialAreaId != null -> null
                                resetTarget -> spaces.firstOrNull()?.id
                                else -> _uiState.value.selectedSpaceId ?: spaces.firstOrNull()?.id
                            }
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                loadErrorRes = null,
                                garden = garden,
                                growingSpaces = spaces,
                                areas = areas,
                                selectedAreaId = chosenArea,
                                selectedSpaceId = chosenSpace,
                                errorMessage = null,
                                errorMessageRes = null,
                            )
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: IllegalStateException) {
                        Log.w(TAG, "Failed to load soil entry context", e)
                        _uiState.update { it.copy(isLoading = false, loadErrorRes = R.string.soil_overview_error) }
                    } catch (e: DomainError) {
                        Log.w(TAG, "Failed to load soil entry context", e)
                        _uiState.update { it.copy(isLoading = false, loadErrorRes = R.string.soil_overview_error) }
                    }
                }
        }

        fun selectSpace(spaceId: String?) {
            _uiState.update { state ->
                val spaceAreaId =
                    if (spaceId !=
                        null
                    ) {
                        state.growingSpaces.firstOrNull { it.id == spaceId }?.areaId
                    } else {
                        state.selectedAreaId
                    }
                state.copy(selectedSpaceId = spaceId, selectedAreaId = spaceAreaId)
            }
        }

        fun selectArea(areaId: String?) {
            _uiState.update { it.copy(selectedAreaId = areaId, selectedSpaceId = null) }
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

        fun selectSource(sourceId: String?) {
            _uiState.update { it.copy(selectedSourceId = sourceId, errorMessage = null, errorMessageRes = null) }
        }

        fun createAndSelectSource(input: NewSource) {
            viewModelScope.launch {
                try {
                    val createdId = createSource(input)
                    _uiState.update { it.copy(selectedSourceId = createdId, errorMessage = null, errorMessageRes = null) }
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to create source", e)
                    val safe = safeUserErrorMessage(e)
                    _uiState.update {
                        it.copy(
                            errorMessage = safe,
                            errorMessageRes = if (safe == null) R.string.quick_log_error_save_failed else null,
                        )
                    }
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to create source", e)
                    val safe = safeUserErrorMessage(e)
                    _uiState.update {
                        it.copy(
                            errorMessage = safe,
                            errorMessageRes = if (safe == null) R.string.quick_log_error_save_failed else null,
                        )
                    }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to create source", e)
                    _uiState.update { it.copy(errorMessage = null, errorMessageRes = R.string.quick_log_error_save_failed) }
                }
            }
        }

        fun save(onSuccess: () -> Unit) {
            val state = _uiState.value
            if (state.isSaving || state.isLoading || state.loadErrorRes != null) return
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
            val parsed = NumberInputParser.parseFiniteDouble(state.measurementValue)
            if (parsed == null) {
                _uiState.update { it.copy(errorMessageRes = R.string.soil_error_invalid_number, errorMessage = null) }
                return
            }
            val boundsErrorRes = MeasurementValidator.validateValue(state.selectedMeasurement.property, parsed, state.unitSystem)
            if (boundsErrorRes != null) {
                _uiState.update { it.copy(errorMessageRes = boundsErrorRes, errorMessage = null) }
                return
            }
            viewModelScope.launch {
                _uiState.update { it.copy(isSaving = true, errorMessage = null, errorMessageRes = null) }
                try {
                    val measurement = buildNewMeasurement(gardenId, state, parsed)
                    transactionRunner.runInTransaction {
                        ensureSoilRecordExists(gardenId, state.selectedSpaceId, state.selectedAreaId, state.growingSpaces, state.areas)
                        createMeasurement(measurement)
                    }
                    resetAfterSave(onSuccess)
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to save soil measurement", e)
                    applySaveError(safeUserErrorMessage(e))
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to save soil measurement", e)
                    applySaveError(safeUserErrorMessage(e))
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to save soil measurement", e)
                    applySaveError(null)
                }
            }
        }

        private fun buildNewMeasurement(
            gardenId: String,
            state: RecordSoilUiState,
            parsedValue: Double,
        ): NewMeasurement {
            val zoned = Instant.ofEpochMilli(clock.nowMillis()).atZone(state.garden.resolvedZoneId())
            val canonicalValue =
                if (state.selectedMeasurement == SoilMeasurementOption.TEMPERATURE &&
                    state.unitSystem == UnitSystem.IMPERIAL
                ) {
                    UnitConverter.fahrenheitToCelsius(parsedValue)
                } else {
                    parsedValue
                }
            return NewMeasurement(
                gardenId = gardenId,
                property = state.selectedMeasurement.property,
                value = canonicalValue,
                unit = state.selectedMeasurement.unit,
                measuredAt = KnownDate(date = zoned.toLocalDate(), time = zoned.toLocalTime()),
                confidence = Confidence.HIGH,
                areaId = state.selectedAreaId,
                growingSpaceId = state.selectedSpaceId,
                sourceId = state.selectedSourceId,
                notes = state.notes.ifBlank { null },
            )
        }

        private fun applySaveError(message: String?) {
            _uiState.update {
                it.copy(
                    isSaving = false,
                    errorMessage = message,
                    errorMessageRes = if (message == null) R.string.quick_log_error_save_failed else null,
                )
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
                    val derivedType = deriveObservationType(state.selectedPresets, state.observationType)
                    transactionRunner.runInTransaction {
                        ensureSoilRecordExists(gardenId, state.selectedSpaceId, state.selectedAreaId, state.growingSpaces, state.areas)
                        createObservation(
                            NewObservation(
                                gardenId = gardenId,
                                observedAt = clock.nowMillis(),
                                observationType = derivedType,
                                confidence = Confidence.MODERATE,
                                areaId = state.selectedAreaId,
                                growingSpaceId = state.selectedSpaceId,
                                structuredValues = structured.toJsonString(),
                                notes = combinedNotes,
                            ),
                        )
                    }
                    resetAfterSave(onSuccess)
                } catch (e: DomainError) {
                    val safe = safeUserErrorMessage(e)
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = safe,
                            errorMessageRes = if (safe == null) R.string.quick_log_error_save_failed else null,
                        )
                    }
                } catch (e: IllegalArgumentException) {
                    val safe = safeUserErrorMessage(e)
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = safe,
                            errorMessageRes = if (safe == null) R.string.quick_log_error_save_failed else null,
                        )
                    }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to save soil observation", e)
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = null,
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
            areaId: String?,
            spaces: List<GrowingSpace>,
            areas: List<Area>,
        ) {
            val effectiveAreaId = if (spaceId == null) areaId else null
            val existing = soilRecordRepository.observeSoilRecordsInGarden(gardenId).firstOrNull().orEmpty()
            val alreadyPresent = existing.any { it.growingSpaceId == spaceId && it.areaId == effectiveAreaId }
            if (!alreadyPresent) {
                val spaceName = spaces.firstOrNull { it.id == spaceId }?.name
                val areaName = areas.firstOrNull { it.id == effectiveAreaId }?.name
                val name =
                    when {
                        spaceName != null -> "$spaceName soil"
                        areaName != null -> "$areaName soil"
                        else -> "Garden soil"
                    }
                createSoilRecord(
                    NewSoilRecord(
                        gardenId = gardenId,
                        areaId = effectiveAreaId,
                        growingSpaceId = spaceId,
                        name = name,
                    ),
                )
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
                    selectedSourceId = null,
                    errorMessage = null,
                    errorMessageRes = null,
                )
            }
            onSuccess()
        }

        private companion object {
            const val TAG = "RecordSoilVM"
        }
    }
