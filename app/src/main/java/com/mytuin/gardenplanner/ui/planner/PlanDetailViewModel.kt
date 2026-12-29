package com.mytuin.gardenplanner.ui.planner

import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.database.TransactionRunner
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlanTarget
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.isCatalogVisible
import com.mytuin.gardenplanner.domain.model.recommendation.UserDecision
import com.mytuin.gardenplanner.domain.repository.ActivityRepository
import com.mytuin.gardenplanner.domain.repository.AreaRepository
import com.mytuin.gardenplanner.domain.repository.GardenRepository
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.repository.PlanRepository
import com.mytuin.gardenplanner.domain.repository.PlantInstanceRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.repository.SpatialObjectRepository
import com.mytuin.gardenplanner.domain.repository.UserDecisionRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.usecases.appendHistoricalCorrectionNote
import com.mytuin.gardenplanner.domain.usecases.plan.AddPlanTarget
import com.mytuin.gardenplanner.domain.usecases.plan.ArchivePlan
import com.mytuin.gardenplanner.domain.usecases.plan.CompletePlanOccurrence
import com.mytuin.gardenplanner.domain.usecases.plan.CompletePlanTarget
import com.mytuin.gardenplanner.domain.usecases.plan.RemovePlanTarget
import com.mytuin.gardenplanner.domain.usecases.plan.RestorePlan
import com.mytuin.gardenplanner.domain.usecases.plan.SkipPlanOccurrence
import com.mytuin.gardenplanner.domain.usecases.plan.UncompletePlanTarget
import com.mytuin.gardenplanner.domain.usecases.plan.UpdatePlan
import com.mytuin.gardenplanner.domain.usecases.plan.UpdatePlanInput
import com.mytuin.gardenplanner.domain.usecases.plan.UpdatePlanStatus
import com.mytuin.gardenplanner.domain.usecases.recommendation.ObserveRecommendationHistory
import com.mytuin.gardenplanner.domain.usecases.recommendation.RecommendationSnapshot
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.PlanRecurrence
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.ui.activity.QuickLogSavedResult
import com.mytuin.gardenplanner.ui.components.safeUserErrorMessage
import com.mytuin.gardenplanner.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.ZoneId
import java.time.ZoneOffset
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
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
        private val plantInstanceRepository: PlantInstanceRepository,
        private val areaRepository: AreaRepository,
        private val spatialObjectRepository: SpatialObjectRepository,
        private val gardenRepository: GardenRepository,
        private val userDecisionRepository: UserDecisionRepository,
        private val observeRecommendationHistory: ObserveRecommendationHistory,
        private val updatePlan: UpdatePlan,
        private val updatePlanStatus: UpdatePlanStatus,
        private val archivePlan: ArchivePlan,
        private val restorePlan: RestorePlan,
        private val completePlanOccurrence: CompletePlanOccurrence,
        private val skipPlanOccurrence: SkipPlanOccurrence,
        private val completePlanTarget: CompletePlanTarget,
        private val uncompletePlanTarget: UncompletePlanTarget,
        private val addPlanTarget: AddPlanTarget,
        private val removePlanTarget: RemovePlanTarget,
        private val clock: Clock,
        private val transactionRunner: TransactionRunner,
    ) : ViewModel() {
        private val planId: String = savedStateHandle.get<String>(Routes.PLAN_DETAIL_ARG_ID).orEmpty()
        private val _uiState = MutableStateFlow(PlanDetailUiState())
        val uiState: StateFlow<PlanDetailUiState> = _uiState.asStateFlow()
        private val planCompletionJobs = mutableMapOf<String, Job>()
        private val planCompletionUndos = mutableMapOf<String, PlanActivityCompletionUndo>()
        private val inFlightActionKeys = mutableSetOf<String>()
        private val reloadTrigger = MutableStateFlow(0)

        init {
            observePlanDetail()
        }

        fun retryLoad() {
            _uiState.update { it.copy(isLoading = true, loadFailed = false, errorMessage = null, errorMessageRes = null) }
            reloadTrigger.value += 1
        }

        private data class PlanDetailSnapshot(
            val notFound: Boolean,
            val plan: Plan? = null,
            val targets: List<PlanTargetUi> = emptyList(),
            val linkedActivities: List<Activity> = emptyList(),
            val linkedDecisions: List<UserDecision> = emptyList(),
            val originRecommendation: RecommendationSnapshot? = null,
            val spaces: List<GrowingSpace> = emptyList(),
            val plants: List<Plant> = emptyList(),
            val plantInstances: List<PlantInstance> = emptyList(),
            val areas: List<Area> = emptyList(),
            val spatialObjects: List<SpatialObject> = emptyList(),
            val isOverdue: Boolean = false,
            val gardenZoneId: ZoneId = ZoneOffset.UTC,
            val nowMillis: Long = 0L,
        )

        private data class PlantCatalogData(
            val allPlants: List<Plant>,
            val availablePlants: List<Plant>,
            val cultivars: List<Cultivar>,
        )

        private data class GardenEntitiesData(
            val allSpaces: List<GrowingSpace>,
            val activeSpaces: List<GrowingSpace>,
            val plantInstances: List<PlantInstance>,
            val areas: List<Area>,
            val spatialObjects: List<SpatialObject>,
            val catalog: PlantCatalogData,
        )

        private data class PlanActivityGardenData(
            val targets: List<PlanTarget>,
            val activities: List<Activity>,
            val zoneId: ZoneId,
        )

        private fun observePlanDetail() {
            if (planId.isBlank()) {
                _uiState.update { it.copy(isLoading = false, notFound = true) }
                return
            }
            viewModelScope.launch {
                val catalogFlow =
                    combine(
                        plantRepository.observePlants(),
                        plantRepository.observeAllCultivars(),
                    ) { allPlants, cultivars ->
                        PlantCatalogData(
                            allPlants = allPlants,
                            availablePlants = allPlants.filter { it.status == RecordStatus.ACTIVE && it.isCatalogVisible() },
                            cultivars = cultivars,
                        )
                    }
                reloadTrigger
                    .flatMapLatest {
                        planRepository
                            .observePlan(planId)
                            .flatMapLatest { plan ->
                                if (plan == null) {
                                    flowOf(PlanDetailSnapshot(notFound = true))
                                } else {
                                    observeResolvedPlanDetail(plan, catalogFlow)
                                }
                            }.catch { e ->
                                if (e is CancellationException) throw e
                                Log.w(TAG, "Failed to load plan detail $planId", e)
                                _uiState.update {
                                    it.copy(
                                        isLoading = false,
                                        loadFailed = true,
                                        errorMessage = null,
                                        errorMessageRes = PlannerMessage(R.string.plan_detail_error_load),
                                    )
                                }
                            }
                    }.collect { snapshot ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                loadFailed = false,
                                notFound = snapshot.notFound,
                                plan = snapshot.plan,
                                targets = snapshot.targets,
                                linkedActivities = snapshot.linkedActivities,
                                linkedDecisions = snapshot.linkedDecisions,
                                originRecommendation = snapshot.originRecommendation,
                                spaces = snapshot.spaces,
                                plants = snapshot.plants,
                                plantInstances = snapshot.plantInstances,
                                areas = snapshot.areas,
                                spatialObjects = snapshot.spatialObjects,
                                isOverdue = snapshot.isOverdue,
                                gardenZoneId = snapshot.gardenZoneId,
                                nowMillis = snapshot.nowMillis,
                            )
                        }
                    }
            }
        }

        private fun observeResolvedPlanDetail(
            plan: Plan,
            catalogFlow: Flow<PlantCatalogData>,
        ): Flow<PlanDetailSnapshot> {
            val entitiesFlow = observeGardenEntities(plan.gardenId, catalogFlow)
            val planCoreFlow =
                combine(
                    planRepository.observeTargetsForPlan(plan.id),
                    activityRepository.observeActivitiesForPlan(plan.id),
                    gardenRepository.observeGarden(plan.gardenId),
                ) { targets, activities, garden ->
                    PlanActivityGardenData(targets = targets, activities = activities, zoneId = garden?.resolvedZoneId() ?: ZoneOffset.UTC)
                }
            val provenanceFlow =
                userDecisionRepository.observeUserDecisionsForPlan(plan.id).flatMapLatest { decisions ->
                    val sortedDecisions = decisions.sortedByDescending { it.decidedAt }
                    val recId = sortedDecisions.firstNotNullOfOrNull { it.recommendationId }
                    if (recId == null) {
                        flowOf(sortedDecisions to null)
                    } else {
                        observeRecommendationHistory.observeRecommendationSnapshot(recId).map { sortedDecisions to it }
                    }
                }
            return combine(entitiesFlow, planCoreFlow, provenanceFlow) { entities, core, (decisions, recSnapshot) ->
                val now = clock.nowMillis()
                val itemUi =
                    PlannerPlanSupport
                        .buildPlanItems(
                            plansWithTargets = listOf(plan to core.targets),
                            spaces = entities.allSpaces,
                            plants = entities.catalog.allPlants,
                            nowMillis = now,
                            zoneId = core.zoneId,
                            cultivars = entities.catalog.cultivars,
                            plantInstances = entities.plantInstances,
                            areas = entities.areas,
                            spatialObjects = entities.spatialObjects,
                        ).single()
                PlanDetailSnapshot(
                    notFound = false,
                    plan = itemUi.plan,
                    targets = itemUi.targets,
                    linkedActivities = core.activities.sortedByDescending { it.occurredAt },
                    linkedDecisions = decisions,
                    originRecommendation = recSnapshot,
                    spaces = entities.activeSpaces,
                    plants = entities.catalog.availablePlants,
                    plantInstances = entities.plantInstances.filter { it.status == RecordStatus.ACTIVE },
                    areas = entities.areas.filter { it.status == RecordStatus.ACTIVE },
                    spatialObjects = entities.spatialObjects.filter { it.status == RecordStatus.ACTIVE },
                    isOverdue = itemUi.isOverdue,
                    gardenZoneId = core.zoneId,
                    nowMillis = now,
                )
            }
        }

        private fun observeGardenEntities(
            gardenId: String,
            catalogFlow: Flow<PlantCatalogData>,
        ): Flow<GardenEntitiesData> =
            combine(
                growingSpaceRepository.observeGrowingSpacesInGarden(gardenId, includeArchived = true),
                plantInstanceRepository.observePlantInstancesInGarden(gardenId, includeArchived = true),
                areaRepository.observeAreasInGarden(gardenId, includeArchived = true),
                spatialObjectRepository.observeSpatialObjectsInGarden(gardenId, includeArchived = true),
                catalogFlow,
            ) { spaces, instances, areas, spatialObjects, catalog ->
                GardenEntitiesData(
                    allSpaces = spaces,
                    activeSpaces = spaces.filter { it.status == RecordStatus.ACTIVE },
                    plantInstances = instances,
                    areas = areas,
                    spatialObjects = spatialObjects,
                    catalog = catalog,
                )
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
            recurrenceIntervalDays: Int? = null,
            recurrenceDaysOfWeek: Int? = null,
            onSuccess: () -> Unit = {},
        ) {
            if (_uiState.value.isSaving) return
            val current = _uiState.value.plan ?: return
            val targetList = _uiState.value.targets.map { it.target }
            val zoneId = _uiState.value.gardenZoneId
            viewModelScope.launch {
                _uiState.update { it.copy(isSaving = true, errorMessage = null, errorMessageRes = null) }
                try {
                    val now = clock.nowMillis()
                    val finalNotes =
                        appendHistoricalCorrectionNote(
                            baseNotes = notes,
                            correctedAtMillis = now,
                            priorSummary = buildPriorPlanSummary(current, status, plannedStart, plannedEnd),
                            reason = correctionReason,
                        )
                    val completingNow = current.status != PlanningStatus.COMPLETED && status == PlanningStatus.COMPLETED
                    transactionRunner.runInTransaction {
                        updatePlan(
                            UpdatePlanInput(
                                id = current.id,
                                planType = planType,
                                status = if (completingNow) current.status else status,
                                plannedStart = plannedStart,
                                plannedEnd = plannedEnd,
                                quantity = current.quantity,
                                unit = current.unit,
                                priority = priority,
                                recurrence = recurrence,
                                recurrenceIntervalDays = recurrenceIntervalDays,
                                recurrenceDaysOfWeek = recurrenceDaysOfWeek,
                                notes = finalNotes,
                            ),
                        )
                        if (completingNow) {
                            completePlanOccurrence(current.id, targetList, zoneId = zoneId)
                        }
                    }
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            actionMessage = null,
                            actionMessageRes = PlannerMessage(R.string.plan_detail_updated_feedback),
                        )
                    }
                    onSuccess()
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to save plan edits", e)
                    reportSavingFailure(safeUserErrorMessage(e), R.string.plan_detail_error_save)
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to save plan edits", e)
                    reportSavingFailure(safeUserErrorMessage(e), R.string.plan_detail_error_save)
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to save plan edits", e)
                    reportSavingFailure(null, R.string.plan_detail_error_save)
                }
            }
        }

        fun setStatus(
            status: PlanningStatus,
            showSuccessMessage: Boolean = true,
            onSuccess: (PlanningStatus) -> Unit = {},
        ) {
            val current = _uiState.value.plan ?: return
            val previousStatus = current.status
            val targetList = _uiState.value.targets.map { it.target }
            val zoneId = _uiState.value.gardenZoneId
            runPlanAction(
                actionKey = "status_${current.id}",
                successMessageRes = if (showSuccessMessage) R.string.plan_detail_status_updated_msg else null,
                onSuccess = { onSuccess(previousStatus) },
            ) {
                if (status == PlanningStatus.COMPLETED) {
                    completePlanOccurrence(current.id, targetList, zoneId = zoneId)
                } else {
                    updatePlanStatus(current.id, status)
                }
            }
        }

        fun skipOccurrence() {
            val current = _uiState.value.plan ?: return
            if (current.recurrence == null) return
            val zoneId = _uiState.value.gardenZoneId
            runPlanAction(
                actionKey = "skip_once_${current.id}",
                successMessageRes = R.string.plan_skipped_feedback,
            ) {
                skipPlanOccurrence(current.id, zoneId = zoneId)
            }
        }

        fun toggleTargetCompletion(target: PlanTarget) {
            val current = _uiState.value.plan ?: return
            val allTargets = _uiState.value.targets.map { it.target }
            val zoneId = _uiState.value.gardenZoneId
            runPlanAction(actionKey = "toggle_${target.targetType.name}_${target.targetId}") {
                transactionRunner.runInTransaction {
                    PlannerPlanSupport.toggleTargetCompletion(
                        plan = current,
                        allTargets = allTargets,
                        target = target,
                        completePlanTarget = completePlanTarget,
                        uncompletePlanTarget = uncompletePlanTarget,
                        completePlanOccurrence = completePlanOccurrence,
                        updatePlanStatus = updatePlanStatus,
                        zoneId = zoneId,
                    )
                }
            }
        }

        fun onQuickLogSaved(result: QuickLogSavedResult) {
            val current = _uiState.value.plan ?: return
            val targets = _uiState.value.targets
            val zoneId = _uiState.value.gardenZoneId
            val planItem = PlanItemUi(plan = current, targets = targets, isOverdue = _uiState.value.isOverdue)
            val key = result.recordId ?: current.id
            planCompletionJobs[key] =
                viewModelScope.launch {
                    try {
                        transactionRunner.runInTransaction {
                            PlannerPlanSupport
                                .applyPlanActivityCompletion(
                                    planItem = planItem,
                                    result = result,
                                    plantInstanceRepository = plantInstanceRepository,
                                    completePlanTarget = completePlanTarget,
                                    completePlanOccurrence = completePlanOccurrence,
                                    updatePlanStatus = updatePlanStatus,
                                    zoneId = zoneId,
                                )?.let { planCompletionUndos[key] = it }
                        }
                    } catch (e: DomainError) {
                        Log.w(TAG, "Failed to apply plan activity completion", e)
                        _uiState.update { it.copy(errorMessage = null, errorMessageRes = PlannerMessage(R.string.plan_detail_error_completion_sync)) }
                    } catch (e: IllegalStateException) {
                        Log.w(TAG, "Failed to apply plan activity completion", e)
                        _uiState.update { it.copy(errorMessage = null, errorMessageRes = PlannerMessage(R.string.plan_detail_error_completion_sync)) }
                    }
                }
        }

        fun undoPlanCompletionForRecord(recordId: String?) {
            val key = recordId ?: return
            viewModelScope.launch {
                try {
                    planCompletionJobs.remove(key)?.join()
                    val undoData = planCompletionUndos.remove(key) ?: return@launch
                    transactionRunner.runInTransaction {
                        PlannerPlanSupport.undoPlanCompletion(undoData, uncompletePlanTarget, updatePlanStatus, archivePlan)
                    }
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to undo plan completion", e)
                    _uiState.update { it.copy(errorMessage = null, errorMessageRes = PlannerMessage(R.string.plan_detail_error_completion_sync)) }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to undo plan completion", e)
                    _uiState.update { it.copy(errorMessage = null, errorMessageRes = PlannerMessage(R.string.plan_detail_error_completion_sync)) }
                }
            }
        }

        fun addTarget(
            targetType: PlanTargetType,
            targetId: String,
            notes: String?,
            onSuccess: () -> Unit = {},
        ) {
            if (_uiState.value.isSaving) return
            val current = _uiState.value.plan ?: return
            viewModelScope.launch {
                _uiState.update { it.copy(isSaving = true, errorMessage = null, errorMessageRes = null) }
                try {
                    addPlanTarget(current.id, targetType, targetId, notes)
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            actionMessage = null,
                            actionMessageRes = PlannerMessage(R.string.plan_detail_target_added_msg),
                        )
                    }
                    onSuccess()
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to add target", e)
                    reportSavingFailure(safeUserErrorMessage(e), R.string.plan_detail_error_add_target)
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to add target", e)
                    reportSavingFailure(safeUserErrorMessage(e), R.string.plan_detail_error_add_target)
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to add target", e)
                    reportSavingFailure(null, R.string.plan_detail_error_add_target)
                }
            }
        }

        fun removeTarget(
            target: PlanTarget,
            onRemoved: (PlanTarget) -> Unit = {},
        ) {
            val current = _uiState.value.plan ?: return
            runPlanAction(
                actionKey = "remove_${target.targetType.name}_${target.targetId}",
                onSuccess = { onRemoved(target) },
            ) {
                removePlanTarget(current.id, target.targetType, target.targetId)
            }
        }

        fun reAddTarget(target: PlanTarget) {
            val current = _uiState.value.plan ?: return
            runPlanAction(actionKey = "readd_${target.targetType.name}_${target.targetId}") {
                addPlanTarget(current.id, target.targetType, target.targetId, target.notes)
            }
        }

        fun archive(
            showSuccessMessage: Boolean = true,
            onArchived: () -> Unit = {},
        ) {
            val current = _uiState.value.plan ?: return
            runPlanAction(
                actionKey = "archive_${current.id}",
                successMessageRes = if (showSuccessMessage) R.string.plan_detail_archived_msg else null,
                onSuccess = onArchived,
            ) { archivePlan(current.id) }
        }

        fun restore(showSuccessMessage: Boolean = true) {
            val current = _uiState.value.plan ?: return
            runPlanAction(
                actionKey = "restore_${current.id}",
                successMessageRes = if (showSuccessMessage) R.string.plan_detail_restored_msg else null,
            ) { restorePlan(current.id) }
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

        private fun reportSavingFailure(
            message: String?,
            @StringRes fallbackRes: Int,
        ) {
            _uiState.update {
                it.copy(
                    isSaving = false,
                    errorMessage = message,
                    errorMessageRes = if (message == null) PlannerMessage(fallbackRes) else null,
                )
            }
        }

        private fun runPlanAction(
            actionKey: String? = null,
            @StringRes successMessageRes: Int? = null,
            @StringRes fallbackErrorRes: Int = R.string.plan_detail_error_action,
            onSuccess: () -> Unit = {},
            block: suspend () -> Unit,
        ) {
            if (actionKey != null && !inFlightActionKeys.add(actionKey)) return
            viewModelScope.launch {
                try {
                    block()
                    if (successMessageRes != null) {
                        _uiState.update {
                            it.copy(
                                actionMessage = null,
                                actionMessageRes = PlannerMessage(successMessageRes),
                            )
                        }
                    }
                    onSuccess()
                } catch (e: DomainError) {
                    Log.w(TAG, "Plan action failed", e)
                    val safe = safeUserErrorMessage(e)
                    _uiState.update {
                        it.copy(
                            errorMessage = safe,
                            errorMessageRes = if (safe == null) PlannerMessage(fallbackErrorRes) else null,
                        )
                    }
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Plan action failed", e)
                    val safe = safeUserErrorMessage(e)
                    _uiState.update {
                        it.copy(
                            errorMessage = safe,
                            errorMessageRes = if (safe == null) PlannerMessage(fallbackErrorRes) else null,
                        )
                    }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Plan action failed", e)
                    _uiState.update {
                        it.copy(
                            errorMessage = null,
                            errorMessageRes = PlannerMessage(fallbackErrorRes),
                        )
                    }
                } finally {
                    if (actionKey != null) inFlightActionKeys.remove(actionKey)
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
