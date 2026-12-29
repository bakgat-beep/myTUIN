package com.mytuin.gardenplanner.ui.problem

import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.ui.components.safeUserErrorMessage
import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.garden.ProblemObservation
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.repository.ActivityRepository
import com.mytuin.gardenplanner.domain.repository.GardenRepository
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.repository.ObservationRepository
import com.mytuin.gardenplanner.domain.repository.PlantInstanceRepository
import com.mytuin.gardenplanner.domain.repository.ProblemRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.usecases.appendHistoricalCorrectionNote
import com.mytuin.gardenplanner.domain.usecases.problem.ArchiveProblem
import com.mytuin.gardenplanner.domain.usecases.problem.LinkObservationToProblem
import com.mytuin.gardenplanner.domain.usecases.problem.RestoreProblem
import com.mytuin.gardenplanner.domain.usecases.problem.UnlinkObservationFromProblem
import com.mytuin.gardenplanner.domain.usecases.problem.UpdateProblem
import com.mytuin.gardenplanner.domain.usecases.problem.UpdateProblemInput
import com.mytuin.gardenplanner.domain.usecases.problem.UpdateProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemEvidenceDirection
import com.mytuin.gardenplanner.domain.vocabulary.ProblemPriority
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.ZoneId
import java.time.ZoneOffset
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

@Suppress("TooManyFunctions", "LongParameterList")
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProblemDetailViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val problemRepository: ProblemRepository,
        private val observationRepository: ObservationRepository,
        private val activityRepository: ActivityRepository,
        private val growingSpaceRepository: GrowingSpaceRepository,
        private val plantInstanceRepository: PlantInstanceRepository,
        private val gardenRepository: GardenRepository,
        private val updateProblem: UpdateProblem,
        private val updateProblemStatus: UpdateProblemStatus,
        private val archiveProblem: ArchiveProblem,
        private val restoreProblem: RestoreProblem,
        private val linkObservationToProblem: LinkObservationToProblem,
        private val unlinkObservationFromProblem: UnlinkObservationFromProblem,
        private val clock: Clock,
    ) : ViewModel() {
        private val problemId: String = savedStateHandle.get<String>(Routes.PROBLEM_DETAIL_ARG_ID).orEmpty()
        private val reloadTrigger = MutableStateFlow(0)
        private val inFlightActionKeys = mutableSetOf<String>()
        private val _uiState = MutableStateFlow(ProblemDetailUiState())
        val uiState: StateFlow<ProblemDetailUiState> = _uiState.asStateFlow()

        init {
            observeProblemDetail()
        }

        fun retryLoad() {
            _uiState.update { it.copy(isLoading = true, loadFailed = false, notFound = false, errorMessage = null, errorMessageRes = null) }
            reloadTrigger.update { it + 1 }
        }

        private data class RawProblemContext(
            val links: List<ProblemObservation>,
            val observations: List<Observation>,
            val activities: List<Activity>,
            val space: GrowingSpace?,
            val instance: PlantInstance?,
        )

        private data class ProblemDetailSnapshot(
            val notFound: Boolean,
            val problem: Problem? = null,
            val space: GrowingSpace? = null,
            val plantInstance: PlantInstance? = null,
            val linkedObservations: List<LinkedObservationUi> = emptyList(),
            val availableObservations: List<Observation> = emptyList(),
            val relatedActivities: List<Activity> = emptyList(),
            val gardenZoneId: ZoneId = ZoneOffset.UTC,
        )

        private fun observeProblemDetail() {
            if (problemId.isBlank()) {
                _uiState.update { it.copy(isLoading = false, notFound = true) }
                return
            }
            viewModelScope.launch {
                reloadTrigger
                    .flatMapLatest {
                        problemRepository
                            .observeProblem(problemId)
                            .flatMapLatest { problem ->
                                if (problem == null) {
                                    flowOf(ProblemDetailSnapshot(notFound = true))
                                } else {
                                    observeContextForProblem(problem)
                                }
                            }.catch { e ->
                                Log.w(TAG, "Failed to load problem detail $problemId", e)
                                _uiState.update {
                                    it.copy(
                                        isLoading = false,
                                        loadFailed = true,
                                        errorMessage = null,
                                        errorMessageRes = R.string.problem_detail_error_load,
                                    )
                                }
                            }
                    }.collect { snapshot ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                loadFailed = false,
                                notFound = snapshot.notFound,
                                problem = snapshot.problem,
                                space = snapshot.space,
                                plantInstance = snapshot.plantInstance,
                                linkedObservations = snapshot.linkedObservations,
                                availableObservations = snapshot.availableObservations,
                                relatedActivities = snapshot.relatedActivities,
                                gardenZoneId = snapshot.gardenZoneId,
                            )
                        }
                    }
            }
        }

        private fun observeContextForProblem(problem: Problem) =
            combine(
                combine(
                    problemRepository.observeLinkedObservations(problem.id),
                    observationRepository.observeObservationsInGarden(problem.gardenId),
                    activityRepository.observeActivitiesInGarden(problem.gardenId),
                    problem.growingSpaceId?.let { growingSpaceRepository.observeGrowingSpace(it) } ?: flowOf(null),
                    problem.plantInstanceId?.let { plantInstanceRepository.observePlantInstance(it) } ?: flowOf(null),
                ) { links, observations, activities, space, instance ->
                    RawProblemContext(links, observations, activities, space, instance)
                },
                gardenRepository.observeGarden(problem.gardenId),
            ) { raw, garden ->
                buildReadySnapshot(
                    problem = problem,
                    links = raw.links,
                    observations = raw.observations,
                    activities = raw.activities,
                    space = raw.space,
                    instance = raw.instance,
                    gardenZoneId = garden?.resolvedZoneId() ?: ZoneOffset.UTC,
                )
            }

        @Suppress("LongParameterList")
        private fun buildReadySnapshot(
            problem: Problem,
            links: List<ProblemObservation>,
            observations: List<Observation>,
            activities: List<Activity>,
            space: GrowingSpace?,
            instance: PlantInstance?,
            gardenZoneId: ZoneId,
        ): ProblemDetailSnapshot {
            val obsById = observations.associateBy { it.id }
            val linked =
                links
                    .mapNotNull { link -> obsById[link.observationId]?.let { obs -> LinkedObservationUi(link, obs) } }
                    .sortedByDescending { it.observation.observedAt }
            val linkedIds = linked.map { it.observation.id }.toSet()
            val available =
                observations
                    .filter { it.id !in linkedIds }
                    .sortedWith(
                        compareByDescending<Observation> {
                            it.plantInstanceId != null && it.plantInstanceId == problem.plantInstanceId
                        }.thenByDescending {
                            it.growingSpaceId != null && it.growingSpaceId == problem.growingSpaceId
                        }.thenByDescending { it.observedAt },
                    )
            val relatedActivities =
                activities
                    .filter { activity ->
                        (problem.plantInstanceId != null && activity.plantInstanceId == problem.plantInstanceId) ||
                            (problem.growingSpaceId != null && activity.growingSpaceId == problem.growingSpaceId)
                    }.sortedByDescending { it.occurredAt }
                    .take(MAX_RELATED_ACTIVITIES)
            return ProblemDetailSnapshot(
                notFound = false,
                problem = problem,
                space = space,
                plantInstance = instance,
                linkedObservations = linked,
                availableObservations = available,
                relatedActivities = relatedActivities,
                gardenZoneId = gardenZoneId,
            )
        }

        @Suppress("LongParameterList")
        fun saveProblemEdits(
            name: String,
            category: ProblemCategory,
            status: ProblemStatus,
            severity: ProblemSeverity?,
            priority: ProblemPriority?,
            confidence: Confidence?,
            description: String?,
            notes: String?,
            correctionReason: String?,
            onSuccess: () -> Unit = {},
        ) {
            if (_uiState.value.isSaving) return
            val current = _uiState.value.problem ?: return
            viewModelScope.launch {
                _uiState.update { it.copy(isSaving = true, errorMessage = null, errorMessageRes = null) }
                try {
                    val now = clock.nowMillis()
                    val finalNotes =
                        appendHistoricalCorrectionNote(
                            baseNotes = notes,
                            correctedAtMillis = now,
                            priorSummary = buildPriorSummary(current, category, status, severity),
                            reason = correctionReason,
                        )
                    updateProblem(
                        UpdateProblemInput(
                            id = current.id,
                            name = name,
                            problemType = category,
                            status = status,
                            severity = severity,
                            confidence = confidence,
                            priority = priority,
                            description = description,
                            growingSpaceId = current.growingSpaceId,
                            plantInstanceId = current.plantInstanceId,
                            notes = finalNotes,
                        ),
                    )
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            actionMessage = null,
                            actionMessageRes = R.string.problem_detail_updated_feedback,
                        )
                    }
                    onSuccess()
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to update problem", e)
                    val safe = safeUserErrorMessage(e)
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = safe,
                            errorMessageRes = if (safe == null) R.string.problem_detail_error_update else null,
                        )
                    }
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to update problem", e)
                    val safe = safeUserErrorMessage(e)
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = safe,
                            errorMessageRes = if (safe == null) R.string.problem_detail_error_update else null,
                        )
                    }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to update problem", e)
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = null,
                            errorMessageRes = R.string.problem_detail_error_update,
                        )
                    }
                }
            }
        }

        fun updateStatus(status: ProblemStatus) {
            val current = _uiState.value.problem ?: return
            runAction(actionKey = "status_${current.id}", successMessageRes = R.string.problem_detail_status_updated_feedback) {
                updateProblemStatus(current.id, status)
            }
        }

        fun archive(onSuccess: () -> Unit = {}) {
            val current = _uiState.value.problem ?: return
            runAction(
                actionKey = "archive_${current.id}",
                successMessageRes = R.string.problem_detail_archived_feedback,
                onSuccess = onSuccess,
            ) {
                archiveProblem(current.id)
            }
        }

        fun restore() {
            val current = _uiState.value.problem ?: return
            runAction(actionKey = "restore_${current.id}", successMessageRes = R.string.problem_detail_restored_feedback) {
                restoreProblem(current.id)
            }
        }

        fun linkObservation(
            observationId: String,
            direction: ProblemEvidenceDirection?,
            notes: String?,
            onSuccess: () -> Unit = {},
        ) {
            if (_uiState.value.isSaving) return
            val current = _uiState.value.problem ?: return
            viewModelScope.launch {
                _uiState.update { it.copy(isSaving = true, errorMessage = null, errorMessageRes = null) }
                try {
                    linkObservationToProblem(
                        problemId = current.id,
                        observationId = observationId,
                        evidenceDirection = direction,
                        notes = notes?.trim()?.ifBlank { null },
                    )
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            actionMessage = null,
                            actionMessageRes = R.string.problem_detail_obs_linked_feedback,
                        )
                    }
                    onSuccess()
                } catch (e: DomainError) {
                    Log.w(TAG, "Problem action failed", e)
                    val safe = safeUserErrorMessage(e)
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = safe,
                            errorMessageRes = if (safe == null) R.string.problem_detail_error_action else null,
                        )
                    }
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Problem action failed", e)
                    val safe = safeUserErrorMessage(e)
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = safe,
                            errorMessageRes = if (safe == null) R.string.problem_detail_error_action else null,
                        )
                    }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Problem action failed", e)
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = null,
                            errorMessageRes = R.string.problem_detail_error_action,
                        )
                    }
                }
            }
        }

        fun unlinkObservation(
            observationId: String,
            onUnlinked: (ProblemObservation) -> Unit = {},
        ) {
            val current = _uiState.value.problem ?: return
            val existingLink = _uiState.value.linkedObservations.firstOrNull { it.observation.id == observationId }?.link
            runAction(
                actionKey = "unlink_$observationId",
                successMessageRes = R.string.problem_detail_obs_unlinked_feedback,
                onSuccess = { if (existingLink != null) onUnlinked(existingLink) },
            ) {
                unlinkObservationFromProblem(current.id, observationId)
            }
        }

        fun relinkObservation(link: ProblemObservation) {
            runAction(
                actionKey = "relink_${link.observationId}",
                successMessageRes = R.string.problem_detail_obs_linked_feedback,
            ) {
                linkObservationToProblem(
                    problemId = link.problemId,
                    observationId = link.observationId,
                    evidenceDirection = link.evidenceDirection,
                    notes = link.notes,
                )
            }
        }

        fun clearMessages() {
            _uiState.update {
                it.copy(
                    actionMessage = null,
                    actionMessageRes = null,
                    errorMessage = null,
                    errorMessageRes = null,
                )
            }
        }

        private fun runAction(
            actionKey: String,
            @StringRes successMessageRes: Int,
            onSuccess: () -> Unit = {},
            block: suspend () -> Unit,
        ) {
            if (!inFlightActionKeys.add(actionKey)) return
            viewModelScope.launch {
                try {
                    block()
                    _uiState.update { it.copy(actionMessage = null, actionMessageRes = successMessageRes) }
                    onSuccess()
                } catch (e: DomainError) {
                    Log.w(TAG, "Problem action failed", e)
                    val safe = safeUserErrorMessage(e)
                    _uiState.update {
                        it.copy(
                            errorMessage = safe,
                            errorMessageRes = if (safe == null) R.string.problem_detail_error_action else null,
                        )
                    }
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Problem action failed", e)
                    val safe = safeUserErrorMessage(e)
                    _uiState.update {
                        it.copy(
                            errorMessage = safe,
                            errorMessageRes = if (safe == null) R.string.problem_detail_error_action else null,
                        )
                    }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Problem action failed", e)
                    _uiState.update {
                        it.copy(
                            errorMessage = null,
                            errorMessageRes = R.string.problem_detail_error_action,
                        )
                    }
                } finally {
                    inFlightActionKeys.remove(actionKey)
                }
            }
        }

        private fun buildPriorSummary(
            previous: Problem,
            newCategory: ProblemCategory,
            newStatus: ProblemStatus,
            newSeverity: ProblemSeverity?,
        ): String? {
            val changes =
                buildList {
                    if (previous.problemType != newCategory) add("category was ${previous.problemType.id}")
                    if (previous.status != newStatus) add("status was ${previous.status.id}")
                    if (previous.severity != newSeverity) add("severity was ${previous.severity?.id ?: "unset"}")
                }
            return changes.takeIf { it.isNotEmpty() }?.joinToString("; ")
        }

        private companion object {
            const val TAG = "ProblemDetailViewModel"
            const val MAX_RELATED_ACTIVITIES = 15
        }
    }
