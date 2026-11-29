package com.mytuin.gardenplanner.ui.planner

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlanTarget
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.model.plant.isCatalogVisible
import com.mytuin.gardenplanner.domain.repository.ActivityRepository
import com.mytuin.gardenplanner.domain.repository.GardenRepository
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.repository.PlanRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.usecases.appendHistoricalCorrectionNote
import com.mytuin.gardenplanner.domain.usecases.plan.AddPlanTarget
import com.mytuin.gardenplanner.domain.usecases.plan.ArchivePlan
import com.mytuin.gardenplanner.domain.usecases.plan.CompletePlanOccurrence
import com.mytuin.gardenplanner.domain.usecases.plan.CompletePlanTarget
import com.mytuin.gardenplanner.domain.usecases.plan.RemovePlanTarget
import com.mytuin.gardenplanner.domain.usecases.plan.RestorePlan
import com.mytuin.gardenplanner.domain.usecases.plan.UncompletePlanTarget
import com.mytuin.gardenplanner.domain.usecases.plan.UpdatePlan
import com.mytuin.gardenplanner.domain.usecases.plan.UpdatePlanInput
import com.mytuin.gardenplanner.domain.usecases.plan.UpdatePlanStatus
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.PlanRecurrence
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.ui.navigation.Routes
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Suppress("TooManyFunctions", "LongParameterList")
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PlanDetailViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val planRepository: PlanRepository,
        private val activityRepository: ActivityRepository,
        private val growingSpaceRepository: GrowingSpaceRepository,
        private val plantRepository: PlantRepository,
        private val gardenRepository: GardenRepository,
        private val updatePlan: UpdatePlan,
        private val updatePlanStatus: UpdatePlanStatus,
        private val archivePlan: ArchivePlan,
        private val restorePlan: RestorePlan,
        private val completePlanOccurrence: CompletePlanOccurrence,
        private val completePlanTarget: CompletePlanTarget,
        private val uncompletePlanTarget: UncompletePlanTarget,
        private val addPlanTarget: AddPlanTarget,
        private val removePlanTarget: RemovePlanTarget,
        private val clock: Clock,
    ) : ViewModel() {
        private val planId: String = savedStateHandle.get<String>(Routes.PLAN_DETAIL_ARG_ID).orEmpty()
        private val _uiState = MutableStateFlow(PlanDetailUiState())
        val uiState: StateFlow<PlanDetailUiState> = _uiState.asStateFlow()

        init {
            observePlanDetail()
        }

        private fun observePlanDetail() {
            if (planId.isBlank()) {
                _uiState.update { it.copy(isLoading = false, notFound = true) }
                return
            }
            viewModelScope.launch {
                val plantsFlow =
                    plantRepository.observePlants().map { list ->
                        list.filter { it.status == RecordStatus.ACTIVE && it.isCatalogVisible() }
                    }
                planRepository
                    .observePlan(planId)
                    .flatMapLatest { plan ->
                        if (plan == null) {
                            flowOf(PlanDetailUiState(isLoading = false, notFound = true))
                        } else {
                            combine(
                                planRepository.observeTargetsForPlan(plan.id),
                                activityRepository.observeActivitiesForPlan(plan.id),
                                growingSpaceRepository.observeGrowingSpacesInGarden(plan.gardenId),
                                plantsFlow,
                                gardenRepository.observeGarden(plan.gardenId),
                            ) { targets, activities, spaces, plants, garden ->
                                val activeSpaces = spaces.filter { it.status == RecordStatus.ACTIVE }
                                val zoneId = garden?.resolvedZoneId() ?: java.time.ZoneOffset.UTC
                                val itemUi =
                                    PlannerPlanSupport
                                        .buildPlanItems(
                                            plansWithTargets = listOf(plan to targets),
                                            spaces = activeSpaces,
                                            plants = plants,
                                            nowMillis = clock.nowMillis(),
                                            zoneId = zoneId,
                                        ).single()
                                PlanDetailUiState(
                                    isLoading = false,
                                    notFound = false,
                                    plan = itemUi.plan,
                                    targets = itemUi.targets,
                                    linkedActivities = activities.sortedByDescending { it.occurredAt },
                                    spaces = activeSpaces,
                                    plants = plants,
                                    isOverdue = itemUi.isOverdue,
                                    isSaving = _uiState.value.isSaving,
                                    actionMessage = _uiState.value.actionMessage,
                                    errorMessage = _uiState.value.errorMessage,
                                )
                            }
                        }
                    }.catch { e ->
                        Log.w(TAG, "Failed to load plan detail $planId", e)
                        _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Failed to load plan") }
                    }.collect { state ->
                        _uiState.value = state
                    }
            }
        }

        fun savePlanEdits(
            planType: ActivityType,
            status: PlanningStatus,
            priority: PlanningPriority,
            recurrence: PlanRecurrence?,
            plannedStart: KnownDate?,
            plannedEnd: KnownDate?,
            notes: String?,
            correctionReason: String?,
        ) {
            val current = _uiState.value.plan ?: return
            viewModelScope.launch {
                _uiState.update { it.copy(isSaving = true, errorMessage = null) }
                try {
                    val now = clock.nowMillis()
                    val finalNotes =
                        appendHistoricalCorrectionNote(
                            baseNotes = notes,
                            correctedAtMillis = now,
                            priorSummary = buildPriorPlanSummary(current, status, plannedStart, plannedEnd),
                            reason = correctionReason,
                        )
                    updatePlan(
                        UpdatePlanInput(
                            id = current.id,
                            planType = planType,
                            status = status,
                            plannedStart = plannedStart,
                            plannedEnd = plannedEnd,
                            quantity = current.quantity,
                            unit = current.unit,
                            priority = priority,
                            recurrence = recurrence,
                            notes = finalNotes,
                        ),
                    )
                    _uiState.update { it.copy(isSaving = false, actionMessage = "Plan updated") }
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to save plan edits", e)
                    _uiState.update { it.copy(isSaving = false, errorMessage = e.message ?: "Failed to save plan") }
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to save plan edits", e)
                    _uiState.update { it.copy(isSaving = false, errorMessage = e.message ?: "Failed to save plan") }
                }
            }
        }

        fun setStatus(status: PlanningStatus) {
            val current = _uiState.value.plan ?: return
            runPlanAction("Status updated") {
                if (status == PlanningStatus.COMPLETED) {
                    completePlanOccurrence(current.id)
                } else {
                    updatePlanStatus(current.id, status)
                }
            }
        }

        fun toggleTargetCompletion(target: PlanTarget) {
            val current = _uiState.value.plan ?: return
            runPlanAction(null) {
                if (target.completedAt == null) {
                    completePlanTarget(current.id, target.targetType, target.targetId)
                } else {
                    uncompletePlanTarget(current.id, target.targetType, target.targetId)
                }
            }
        }

        fun addTarget(
            targetType: PlanTargetType,
            targetId: String,
            notes: String?,
        ) {
            val current = _uiState.value.plan ?: return
            runPlanAction("Target added") {
                addPlanTarget(current.id, targetType, targetId, notes)
            }
        }

        fun removeTarget(target: PlanTarget) {
            val current = _uiState.value.plan ?: return
            runPlanAction(null) {
                removePlanTarget(current.id, target.targetType, target.targetId)
            }
        }

        fun archive() {
            val current = _uiState.value.plan ?: return
            runPlanAction("Plan archived") { archivePlan(current.id) }
        }

        fun restore() {
            val current = _uiState.value.plan ?: return
            runPlanAction("Plan restored") { restorePlan(current.id) }
        }

        fun clearMessages() {
            _uiState.update { it.copy(actionMessage = null, errorMessage = null) }
        }

        private fun runPlanAction(
            successMessage: String?,
            block: suspend () -> Unit,
        ) {
            viewModelScope.launch {
                try {
                    block()
                    if (successMessage != null) {
                        _uiState.update { it.copy(actionMessage = successMessage) }
                    }
                } catch (e: DomainError) {
                    Log.w(TAG, "Plan action failed", e)
                    _uiState.update { it.copy(errorMessage = e.message ?: "Action failed") }
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Plan action failed", e)
                    _uiState.update { it.copy(errorMessage = e.message ?: "Action failed") }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Plan action failed", e)
                    _uiState.update { it.copy(errorMessage = e.message ?: "Action failed") }
                }
            }
        }

        private fun buildPriorPlanSummary(
            previous: Plan,
            newStatus: PlanningStatus,
            newStart: KnownDate?,
            newEnd: KnownDate?,
        ): String? {
            val changes =
                buildList {
                    if (previous.status != newStatus) add("status was ${previous.status.id}")
                    if (previous.plannedStart?.date != newStart?.date) {
                        add("start was ${previous.plannedStart?.date ?: "unset"}")
                    }
                    if (previous.plannedEnd?.date != newEnd?.date) {
                        add("due was ${previous.plannedEnd?.date ?: "unset"}")
                    }
                }
            return changes.takeIf { it.isNotEmpty() }?.joinToString("; ")
        }

        private companion object {
            const val TAG = "PlanDetailViewModel"
        }
    }
