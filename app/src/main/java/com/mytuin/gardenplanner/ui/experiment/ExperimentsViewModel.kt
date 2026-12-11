package com.mytuin.gardenplanner.ui.experiment

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.ExperimentLink
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.NewExperiment
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.repository.ActivityRepository
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.ExperimentRepository
import com.mytuin.gardenplanner.domain.repository.MeasurementRepository
import com.mytuin.gardenplanner.domain.repository.ObservationRepository
import com.mytuin.gardenplanner.domain.repository.PlanRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.usecases.experiment.CreateExperiment
import com.mytuin.gardenplanner.domain.usecases.experiment.UpdateExperimentStatus
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentLinkType
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface ExperimentCandidateKind {
    data class Observation(
        val type: ObservationType,
    ) : ExperimentCandidateKind

    data class Measurement(
        val property: MeasurementProperty,
        val valueText: String,
    ) : ExperimentCandidateKind

    data class Activity(
        val type: ActivityType,
    ) : ExperimentCandidateKind

    data class Plan(
        val type: ActivityType,
    ) : ExperimentCandidateKind
}

data class ExperimentLinkCandidate(
    val linkedType: ExperimentLinkType,
    val linkedId: String,
    val title: String,
    val subtitle: String,
    val kind: ExperimentCandidateKind? = null,
)

data class ExperimentsUiState(
    val isLoading: Boolean = true,
    val gardenId: String? = null,
    val gardenName: String? = null,
    val experiments: List<Experiment> = emptyList(),
    val selectedExperimentId: String? = null,
    val selectedLinks: List<ExperimentLink> = emptyList(),
    val linkCandidates: List<ExperimentLinkCandidate> = emptyList(),
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
)

@Suppress("LongParameterList")
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ExperimentsViewModel
    @Inject
    constructor(
        observeActiveGarden: ObserveActiveGarden,
        private val displayPreferencesRepository: DisplayPreferencesRepository,
        private val experimentRepository: ExperimentRepository,
        private val observationRepository: ObservationRepository,
        private val measurementRepository: MeasurementRepository,
        private val activityRepository: ActivityRepository,
        private val planRepository: PlanRepository,
        private val createExperiment: CreateExperiment,
        private val updateExperimentStatus: UpdateExperimentStatus,
        private val clock: Clock,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(ExperimentsUiState())
        val uiState: StateFlow<ExperimentsUiState> = _uiState.asStateFlow()

        private val selectedExperimentIdFlow = MutableStateFlow<String?>(null)
        private var activeGarden: Garden? = null

        init {
            observeExperimentsAndCandidates(observeActiveGarden)
            observeSelectedExperimentLinks()
        }

        private fun observeExperimentsAndCandidates(observeActiveGarden: ObserveActiveGarden) {
            viewModelScope.launch {
                observeActiveGarden()
                    .flatMapLatest { garden ->
                        if (garden == null) {
                            flowOf(ExperimentsBundle(null, emptyList(), emptyList()))
                        } else {
                            combine(
                                experimentRepository.observeExperimentsInGarden(garden.id),
                                observationRepository.observeObservationsInGarden(garden.id),
                                measurementRepository.observeMeasurementsInGarden(garden.id),
                                activityRepository.observeActivitiesInGarden(garden.id),
                                planRepository.observePlansInGarden(garden.id),
                                displayPreferencesRepository.preferences,
                            ) { array ->
                                @Suppress("UNCHECKED_CAST")
                                val experiments = array[IDX_EXPERIMENTS] as List<Experiment>

                                @Suppress("UNCHECKED_CAST")
                                val obs = array[IDX_OBSERVATIONS] as List<com.mytuin.gardenplanner.domain.model.garden.Observation>

                                @Suppress("UNCHECKED_CAST")
                                val measurements = array[IDX_MEASUREMENTS] as List<com.mytuin.gardenplanner.domain.model.garden.Measurement>

                                @Suppress("UNCHECKED_CAST")
                                val activities = array[IDX_ACTIVITIES] as List<com.mytuin.gardenplanner.domain.model.garden.Activity>

                                @Suppress("UNCHECKED_CAST")
                                val plans = array[IDX_PLANS] as List<com.mytuin.gardenplanner.domain.model.garden.Plan>
                                val unitSystem =
                                    (array[IDX_DISPLAY_PREFS] as com.mytuin.gardenplanner.domain.display.DisplayPreferences).unitSystem
                                val candidates =
                                    buildLinkCandidates(
                                        observations = obs,
                                        measurements = measurements,
                                        activities = activities,
                                        plans = plans,
                                        unitSystem = unitSystem,
                                    )
                                ExperimentsBundle(garden, experiments, candidates)
                            }
                        }
                    }.catch { e ->
                        Log.w(TAG, "Failed to observe experiments", e)
                        _uiState.update { it.copy(isLoading = false) }
                    }.collect { bundle ->
                        activeGarden = bundle.garden
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                gardenId = bundle.garden?.id,
                                gardenName = bundle.garden?.name,
                                experiments = bundle.experiments.sortedByDescending { exp -> exp.updatedAt },
                                linkCandidates = bundle.candidates,
                            )
                        }
                    }
            }
        }

        private fun observeSelectedExperimentLinks() {
            viewModelScope.launch {
                selectedExperimentIdFlow
                    .flatMapLatest { expId ->
                        if (expId == null) {
                            flowOf(emptyList())
                        } else {
                            experimentRepository.observeLinksForExperiment(expId)
                        }
                    }.catch { e ->
                        Log.w(TAG, "Failed to observe links", e)
                    }.collect { links ->
                        _uiState.update { it.copy(selectedLinks = links) }
                    }
            }
        }

        fun selectExperiment(experimentId: String?) {
            selectedExperimentIdFlow.value = experimentId
            _uiState.update { it.copy(selectedExperimentId = experimentId, errorMessage = null) }
        }

        fun create(
            name: String,
            question: String,
            hypothesis: String?,
            notes: String?,
            startImmediately: Boolean,
            onSuccess: () -> Unit,
        ) {
            if (_uiState.value.isSaving) return
            val gardenId = _uiState.value.gardenId ?: return
            val trimmedName = name.trim()
            val trimmedQuestion = question.trim()
            if (trimmedName.isEmpty() || trimmedQuestion.isEmpty()) {
                _uiState.update { it.copy(errorMessage = "Enter a title and question") }
                return
            }
            val nowMillis = clock.nowMillis()
            val today =
                Instant
                    .ofEpochMilli(nowMillis)
                    .atZone(activeGarden.resolvedZoneId())
                    .toLocalDate()
            viewModelScope.launch {
                _uiState.update { it.copy(isSaving = true, errorMessage = null) }
                try {
                    createExperiment(
                        NewExperiment(
                            gardenId = gardenId,
                            name = trimmedName,
                            question = trimmedQuestion,
                            status = if (startImmediately) ExperimentStatus.ACTIVE else ExperimentStatus.PLANNED,
                            hypothesis = hypothesis?.trim()?.ifEmpty { null },
                            startDate = if (startImmediately) KnownDate(date = today) else null,
                            notes = notes?.trim()?.ifEmpty { null },
                        ),
                    )
                    _uiState.update { it.copy(isSaving = false) }
                    onSuccess()
                } catch (e: DomainError) {
                    _uiState.update { it.copy(isSaving = false, errorMessage = e.message ?: "Failed to save experiment.") }
                } catch (e: IllegalArgumentException) {
                    _uiState.update { it.copy(isSaving = false, errorMessage = e.message ?: "Failed to save experiment.") }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to create experiment", e)
                    _uiState.update { it.copy(isSaving = false, errorMessage = "Failed to save experiment.") }
                }
            }
        }

        fun saveFindings(
            experimentId: String,
            setupNotes: String,
            observedResult: String,
            conclusion: String,
            onSuccess: () -> Unit = {},
        ) {
            if (_uiState.value.isSaving) return
            viewModelScope.launch {
                _uiState.update { it.copy(isSaving = true, errorMessage = null) }
                try {
                    val formatted = ExperimentNotesFormat.format(setupNotes, observedResult, conclusion)
                    experimentRepository.updateNotes(
                        id = experimentId,
                        notes = formatted,
                        updatedAt = clock.nowMillis(),
                    )
                    _uiState.update { it.copy(isSaving = false) }
                    onSuccess()
                } catch (e: DomainError) {
                    _uiState.update { it.copy(isSaving = false, errorMessage = e.message ?: "Failed to update notes.") }
                } catch (e: IllegalArgumentException) {
                    _uiState.update { it.copy(isSaving = false, errorMessage = e.message ?: "Failed to update notes.") }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to update notes", e)
                    _uiState.update { it.copy(isSaving = false, errorMessage = "Failed to update notes.") }
                }
            }
        }

        fun addLink(
            experimentId: String,
            candidate: ExperimentLinkCandidate,
        ) {
            viewModelScope.launch {
                try {
                    experimentRepository.addLink(
                        ExperimentLink(
                            experimentId = experimentId,
                            linkedType = candidate.linkedType,
                            linkedId = candidate.linkedId,
                            notes = candidate.title,
                        ),
                    )
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to link record", e)
                    _uiState.update { it.copy(errorMessage = e.message ?: "Failed to link record.") }
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to link record", e)
                    _uiState.update { it.copy(errorMessage = e.message ?: "Failed to link record.") }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to link record", e)
                    _uiState.update { it.copy(errorMessage = "Failed to link record.") }
                }
            }
        }

        fun removeLink(
            experimentId: String,
            linkedType: ExperimentLinkType,
            linkedId: String,
        ) {
            viewModelScope.launch {
                try {
                    experimentRepository.removeLink(experimentId, linkedType, linkedId)
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to remove link", e)
                    _uiState.update { it.copy(errorMessage = e.message ?: "Failed to remove link.") }
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to remove link", e)
                    _uiState.update { it.copy(errorMessage = e.message ?: "Failed to remove link.") }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to remove link", e)
                    _uiState.update { it.copy(errorMessage = "Failed to remove link.") }
                }
            }
        }

        fun updateStatus(
            experimentId: String,
            status: ExperimentStatus,
        ) {
            viewModelScope.launch {
                try {
                    updateExperimentStatus(experimentId, status)
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to update experiment status", e)
                    _uiState.update { it.copy(errorMessage = e.message ?: "Failed to update experiment status.") }
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to update experiment status", e)
                    _uiState.update { it.copy(errorMessage = e.message ?: "Failed to update experiment status.") }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to update experiment status", e)
                    _uiState.update { it.copy(errorMessage = "Failed to update experiment status.") }
                }
            }
        }

        fun clearError() {
            _uiState.update { it.copy(errorMessage = null) }
        }

        private fun buildLinkCandidates(
            observations: List<com.mytuin.gardenplanner.domain.model.garden.Observation>,
            measurements: List<com.mytuin.gardenplanner.domain.model.garden.Measurement>,
            activities: List<com.mytuin.gardenplanner.domain.model.garden.Activity>,
            plans: List<com.mytuin.gardenplanner.domain.model.garden.Plan>,
            unitSystem: UnitSystem,
        ): List<ExperimentLinkCandidate> {
            val obsItems =
                observations.map {
                    ExperimentLinkCandidate(
                        linkedType = ExperimentLinkType.OBSERVATION,
                        linkedId = it.id,
                        title = it.observationType.id,
                        subtitle = it.notes.orEmpty(),
                        kind = ExperimentCandidateKind.Observation(it.observationType),
                    )
                }
            val measItems =
                measurements.map {
                    val valueText = UnitConverter.formatMeasurement(it.value, it.unit, unitSystem)
                    ExperimentLinkCandidate(
                        linkedType = ExperimentLinkType.MEASUREMENT,
                        linkedId = it.id,
                        title = valueText,
                        subtitle = it.measuredAt.date.toString(),
                        kind = ExperimentCandidateKind.Measurement(it.property, valueText),
                    )
                }
            val actItems =
                activities.map {
                    ExperimentLinkCandidate(
                        linkedType = ExperimentLinkType.ACTIVITY,
                        linkedId = it.id,
                        title = it.activityType.id,
                        subtitle = it.notes.orEmpty(),
                        kind = ExperimentCandidateKind.Activity(it.activityType),
                    )
                }
            val planItems =
                plans.map {
                    ExperimentLinkCandidate(
                        linkedType = ExperimentLinkType.PLAN,
                        linkedId = it.id,
                        title = it.planType.id,
                        subtitle = it.notes.orEmpty(),
                        kind = ExperimentCandidateKind.Plan(it.planType),
                    )
                }
            return obsItems + measItems + actItems + planItems
        }

        private data class ExperimentsBundle(
            val garden: Garden?,
            val experiments: List<Experiment>,
            val candidates: List<ExperimentLinkCandidate>,
        )

        private companion object {
            const val TAG = "ExperimentsVM"
            const val IDX_EXPERIMENTS = 0
            const val IDX_OBSERVATIONS = 1
            const val IDX_MEASUREMENTS = 2
            const val IDX_ACTIVITIES = 3
            const val IDX_PLANS = 4
            const val IDX_DISPLAY_PREFS = 5
        }
    }
