package com.mytuin.gardenplanner.ui.planner

import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.database.TransactionRunner
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.PlanTarget
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.recommendations.PlantRecommendationEvaluation
import com.mytuin.gardenplanner.domain.recommendations.SpaceEvaluationReport
import com.mytuin.gardenplanner.domain.repository.AreaRepository
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.repository.PlanRepository
import com.mytuin.gardenplanner.domain.repository.PlantInstanceRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.repository.SpatialObjectRepository
import com.mytuin.gardenplanner.domain.rules.SeasonResolver
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.plan.AddPlanTarget
import com.mytuin.gardenplanner.domain.usecases.plan.ArchivePlan
import com.mytuin.gardenplanner.domain.usecases.plan.CompletePlanOccurrence
import com.mytuin.gardenplanner.domain.usecases.plan.CompletePlanTarget
import com.mytuin.gardenplanner.domain.usecases.plan.CreatePlan
import com.mytuin.gardenplanner.domain.usecases.plan.RemovePlanTarget
import com.mytuin.gardenplanner.domain.usecases.plan.UncompletePlanTarget
import com.mytuin.gardenplanner.domain.usecases.plan.UpdatePlanStatus
import com.mytuin.gardenplanner.domain.usecases.recommendation.CreateUserDecision
import com.mytuin.gardenplanner.domain.usecases.recommendation.EvaluateSpaceRecommendations
import com.mytuin.gardenplanner.domain.usecases.recommendation.ObserveGardenFindings
import com.mytuin.gardenplanner.domain.usecases.recommendation.ObserveRecommendationHistory
import com.mytuin.gardenplanner.domain.usecases.recommendation.PersistRecommendationAssessment
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.PlanRecurrence
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.UserDecisionType
import com.mytuin.gardenplanner.ui.activity.QuickLogSavedResult
import com.mytuin.gardenplanner.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneOffset
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Suppress("TooManyFunctions", "LongParameterList")
@HiltViewModel
class PlannerViewModel
    @Inject
    constructor(
        private val savedStateHandle: SavedStateHandle,
        private val observeActiveGarden: ObserveActiveGarden,
        private val growingSpaceRepository: GrowingSpaceRepository,
        private val plantRepository: PlantRepository,
        private val plantInstanceRepository: PlantInstanceRepository,
        private val planRepository: PlanRepository,
        private val areaRepository: AreaRepository,
        private val spatialObjectRepository: SpatialObjectRepository,
        private val evaluateSpaceRecommendations: EvaluateSpaceRecommendations,
        private val persistRecommendationAssessment: PersistRecommendationAssessment,
        private val createUserDecision: CreateUserDecision,
        private val observeGardenFindings: ObserveGardenFindings,
        private val observeRecommendationHistory: ObserveRecommendationHistory,
        private val createPlan: CreatePlan,
        private val addPlanTarget: AddPlanTarget,
        private val completePlanTarget: CompletePlanTarget,
        private val uncompletePlanTarget: UncompletePlanTarget,
        private val completePlanOccurrence: CompletePlanOccurrence,
        private val removePlanTarget: RemovePlanTarget,
        private val updatePlanStatus: UpdatePlanStatus,
        private val archivePlan: ArchivePlan,
        private val displayPreferencesRepository: DisplayPreferencesRepository,
        private val clock: Clock,
        private val transactionRunner: TransactionRunner,
    ) : ViewModel() {
        private val initialSpaceId: String? = savedStateHandle[Routes.PLANNER_ARG_SPACE_ID]
        private val _uiState = MutableStateFlow(restoreInitialState(savedStateHandle, initialSpaceId))
        val uiState: StateFlow<PlannerUiState> = _uiState.asStateFlow()
        private var plannerDataJob: Job? = null
        private var inspectedSnapshotJob: Job? = null
        private var cultivarEvaluationJob: Job? = null

        private var evaluationJob: Job? = null
        private var lastEvaluatedKey: PlannerEvaluationKey? = null
        private var forwardPlanJob: Job? = null
        private var lastForwardKey: PlannerForwardKey? = null
        private var latestPlantInstances: List<PlantInstance> = emptyList()
        private var latestTriggerTick: Long = 0L
        private val planCompletionJobs = mutableMapOf<String, Job>()
        private val planCompletionUndos = mutableMapOf<String, PlanActivityCompletionUndo>()
        private val activeMutations = mutableSetOf<String>()
        private val recDeps =
            PlannerRecDeps(persistRecommendationAssessment, createPlan, addPlanTarget, createUserDecision, clock)
        private val targetDeps =
            PlannerTargetDeps(
                completePlanTarget,
                uncompletePlanTarget,
                completePlanOccurrence,
                updatePlanStatus,
                archivePlan,
                plantInstanceRepository,
                planRepository,
            )

        init {
            val nowMillis = clock.nowMillis()
            _uiState.update {
                it.copy(
                    currentMonth = SeasonResolver.currentMonth(nowMillis),
                    gardenToday = Instant.ofEpochMilli(nowMillis).atZone(ZoneOffset.UTC).toLocalDate(),
                )
            }
            observeUnitPreferences()
            observePlannerData()
        }

        private fun observeUnitPreferences() {
            viewModelScope.launch {
                displayPreferencesRepository.preferences
                    .catch { e ->
                        Log.w(TAG, "Failed to observe display preferences", e)
                    }.collect { prefs ->
                        _uiState.update { it.copy(unitSystem = prefs.unitSystem) }
                    }
            }
        }

        fun retryLoad() {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    loadFailed = false,
                    errorMessage = null,
                    errorMessageRes = null,
                )
            }
            observePlannerData()
        }

        private fun observePlannerData() {
            plannerDataJob?.cancel()
            plannerDataJob =
                viewModelScope.launch {
                    PlannerSnapshotSupport
                        .observePlannerSnapshots(
                            observeActiveGarden,
                            plantRepository,
                            growingSpaceRepository,
                            plantInstanceRepository,
                            planRepository,
                            areaRepository,
                            spatialObjectRepository,
                            evaluateSpaceRecommendations,
                            observeGardenFindings,
                            observeRecommendationHistory,
                        ).catch { e ->
                            Log.w(TAG, "Failed to observe planner data", e)
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    loadFailed = true,
                                    errorMessage = null,
                                    errorMessageRes = PlannerMessage(R.string.planner_error_load),
                                )
                            }
                        }.collect(::handleGardenSnapshot)
                }
        }

        private fun handleGardenSnapshot(snapshot: PlannerSnapshot) {
            val garden = snapshot.garden
            latestPlantInstances = snapshot.plantInstances
            latestTriggerTick = snapshot.evaluationTriggerTick
            if (garden == null) {
                lastEvaluatedKey = null
                lastForwardKey = null
                evaluationJob?.cancel()
                forwardPlanJob?.cancel()
                inspectedSnapshotJob?.cancel()
                cultivarEvaluationJob?.cancel()
                savedStateHandle.remove<String>(KEY_SELECTED_SPACE_ID)
                savedStateHandle.remove<Int>(KEY_SELECTED_TARGET_MONTH)
                _uiState.update {
                    PlannerSnapshotSupport
                        .clearedState(it, snapshot.availablePlants, clock.nowMillis())
                        .copy(isEvaluating = false, isLoadingForwardPlan = false, loadFailed = false)
                }
                return
            }
            val switchedGarden = _uiState.value.garden?.let { it.id != garden.id } == true
            if (switchedGarden) {
                cultivarEvaluationJob?.cancel()
                savedStateHandle.remove<String>(KEY_SELECTED_SPACE_ID)
                savedStateHandle.remove<Int>(KEY_SELECTED_TARGET_MONTH)
            }
            var nextState: PlannerUiState? = null
            _uiState.update { current ->
                PlannerEvaluationSupport
                    .buildReconciledReadyState(current, garden, snapshot, initialSpaceId, clock.nowMillis())
                    .copy(loadFailed = false)
                    .also { nextState = it }
            }
            val resolved = nextState ?: return
            persistSelectedSpaceAndMonth(resolved.selectedSpaceId, resolved.selectedTargetMonth)
            maybeRunEvaluation(garden.id, resolved.selectedSpaceId, snapshot.evaluationTriggerTick)
            if (resolved.activeSection == PlannerSection.FORWARD_PLAN) maybeBuildForwardForecasts()
        }

        private fun maybeRunEvaluation(
            gardenId: String,
            chosenSpaceId: String?,
            evaluationTriggerTick: Long,
        ) {
            if (chosenSpaceId != null) {
                val targetMonth = _uiState.value.selectedTargetMonth
                val key = PlannerEvaluationKey(gardenId, chosenSpaceId, targetMonth, evaluationTriggerTick)
                if (lastEvaluatedKey != key) {
                    runEvaluation(gardenId, chosenSpaceId, targetMonth, evaluationTriggerTick)
                }
            } else {
                lastEvaluatedKey = null
                evaluationJob?.cancel()
                _uiState.update {
                    it.copy(
                        isEvaluating = false,
                        evaluationReport = null,
                        compareCandidateIds = emptyList(),
                        showCompareSheet = false,
                    )
                }
            }
        }

        private fun runEvaluation(
            gardenId: String,
            spaceId: String,
            targetMonth: Int?,
            triggerTick: Long = latestTriggerTick,
        ) {
            val prevKey = lastEvaluatedKey
            val contextChanged =
                prevKey == null ||
                    prevKey.gardenId != gardenId ||
                    prevKey.spaceId != spaceId ||
                    prevKey.targetMonth != targetMonth
            lastEvaluatedKey = PlannerEvaluationKey(gardenId, spaceId, targetMonth, triggerTick)
            evaluationJob?.cancel()
            evaluationJob =
                viewModelScope.launch {
                    _uiState.update {
                        it.copy(
                            isEvaluating = true,
                            evaluationReport = if (contextChanged) null else it.evaluationReport,
                        )
                    }
                    try {
                        val report = evaluateSpaceRecommendations(gardenId, spaceId, targetMonth)
                        _uiState.update { PlannerEvaluationSupport.withEvaluationReport(it, report) }
                    } catch (e: DomainError) {
                        handleEvalFailure(spaceId, e)
                    } catch (e: IllegalStateException) {
                        handleEvalFailure(spaceId, e)
                    }
                }
        }

        private fun handleEvalFailure(
            spaceId: String,
            error: Throwable,
        ) {
            Log.w(TAG, "Evaluation failed for space $spaceId", error)
            _uiState.update {
                PlannerEvaluationSupport.evaluationErrorState(it, error, R.string.planner_error_evaluate, clearEvaluating = true)
            }
        }

        fun selectSection(section: PlannerSection) {
            savedStateHandle[KEY_ACTIVE_SECTION] = section.name
            _uiState.update { it.copy(activeSection = section) }
            if (section == PlannerSection.FORWARD_PLAN) {
                maybeBuildForwardForecasts()
            }
        }

        fun setForwardHorizon(months: Int) {
            savedStateHandle[KEY_FORWARD_HORIZON] = months
            _uiState.update { it.copy(forwardPlanHorizonMonths = months) }
            if (_uiState.value.activeSection == PlannerSection.FORWARD_PLAN) {
                maybeBuildForwardForecasts(forceRefresh = true)
            }
        }

        fun setForwardGroupBy(groupBy: ForwardPlanGroupBy) {
            savedStateHandle[KEY_FORWARD_GROUP_BY] = groupBy.name
            _uiState.update { it.copy(forwardPlanGroupBy = groupBy) }
        }

        fun toggleForwardUnplannedOnly() {
            val next = !_uiState.value.forwardUnplannedOnly
            savedStateHandle[KEY_FORWARD_UNPLANNED_ONLY] = next
            _uiState.update { it.copy(forwardUnplannedOnly = next) }
        }

        fun openGrowHereFor(
            spaceId: String,
            targetMonth: Int?,
        ) {
            val gardenId = _uiState.value.garden?.id ?: return
            savedStateHandle[KEY_ACTIVE_SECTION] = PlannerSection.GROW_HERE.name
            persistSelectedSpaceAndMonth(spaceId, targetMonth)
            cultivarEvaluationJob?.cancel()
            _uiState.update {
                it.copy(
                    activeSection = PlannerSection.GROW_HERE,
                    selectedSpaceId = spaceId,
                    selectedTargetMonth = targetMonth,
                    compareCandidateIds = emptyList(),
                    showCompareSheet = false,
                    selectedEvaluation = null,
                    inspectedSpaceId = null,
                    inspectedTargetMonth = null,
                    inspectedRuleVersion = null,
                    inspectedKnowledgeVersion = null,
                    isEvaluatingCultivar = false,
                    pendingCultivarId = null,
                )
            }
            runEvaluation(gardenId, spaceId, targetMonth, triggerTick = latestTriggerTick)
        }

        fun planForwardCrop(
            spaceId: String,
            targetMonth: Int,
            evaluation: PlantRecommendationEvaluation,
            noteOverride: String? = null,
        ) {
            val state = _uiState.value
            if (state.garden == null) return
            val mutationKey = "forward_plan_${spaceId}_${targetMonth}_${evaluation.plant.id}"
            launchSingleMutation(mutationKey, R.string.planner_error_save_plan) {
                val label =
                    transactionRunner.runInTransaction {
                        recDeps.createForwardCropPlan(state, spaceId, targetMonth, evaluation, noteOverride)
                    } ?: return@launchSingleMutation
                _uiState.update {
                    it.copy(
                        actionMessage = null,
                        actionMessageRes = PlannerMessage(R.string.planner_planned_crop_msg, listOf(label)),
                    )
                }
            }
        }

        private fun maybeBuildForwardForecasts(forceRefresh: Boolean = false) {
            val state = _uiState.value
            val garden = state.garden ?: return
            if (state.growingSpaces.isEmpty()) {
                _uiState.update { it.copy(forwardSpaceForecasts = emptyList(), isLoadingForwardPlan = false) }
                return
            }
            val key = PlannerEvaluationSupport.forwardKeyFor(state, latestTriggerTick) ?: return
            if (!forceRefresh && lastForwardKey == key) return
            lastForwardKey = key
            forwardPlanJob?.cancel()
            forwardPlanJob =
                viewModelScope.launch {
                    _uiState.update { it.copy(isLoadingForwardPlan = true) }
                    try {
                        val forecasts =
                            PlannerEvaluationSupport.loadForwardForecasts(
                                garden.id,
                                state.growingSpaces,
                                latestPlantInstances,
                                state.plans,
                                state.currentMonth,
                                state.forwardPlanHorizonMonths,
                                evaluateSpaceRecommendations,
                            )
                        _uiState.update { it.copy(isLoadingForwardPlan = false, forwardSpaceForecasts = forecasts) }
                    } catch (e: DomainError) {
                        handleForwardFailure(e)
                    } catch (e: IllegalStateException) {
                        handleForwardFailure(e)
                    }
                }
        }

        private fun handleForwardFailure(error: Throwable) {
            Log.w(TAG, "Forward plan failed", error)
            _uiState.update {
                PlannerEvaluationSupport.evaluationErrorState(
                    state = it,
                    error = error,
                    fallbackRes = R.string.planner_error_forward_plan,
                    clearForwardLoading = true,
                )
            }
        }

        fun selectSpace(spaceId: String) {
            val gardenId = _uiState.value.garden?.id ?: return
            val targetMonth = _uiState.value.selectedTargetMonth
            persistSelectedSpaceAndMonth(spaceId, targetMonth)
            cultivarEvaluationJob?.cancel()
            _uiState.update {
                it.copy(
                    selectedSpaceId = spaceId,
                    compareCandidateIds = emptyList(),
                    showCompareSheet = false,
                    selectedEvaluation = null,
                    inspectedSpaceId = null,
                    inspectedTargetMonth = null,
                    inspectedRuleVersion = null,
                    inspectedKnowledgeVersion = null,
                    isEvaluatingCultivar = false,
                    pendingCultivarId = null,
                )
            }
            runEvaluation(gardenId, spaceId, targetMonth, triggerTick = latestTriggerTick)
        }

        fun selectTargetMonth(targetMonth: Int?) {
            val current = _uiState.value
            val gardenId = current.garden?.id
            val spaceId = current.selectedSpaceId
            val changed = current.selectedTargetMonth != targetMonth
            persistSelectedSpaceAndMonth(spaceId, targetMonth)
            if (changed) {
                cultivarEvaluationJob?.cancel()
            }
            _uiState.update {
                it.copy(
                    selectedTargetMonth = targetMonth,
                    compareCandidateIds = if (changed) emptyList() else it.compareCandidateIds,
                    showCompareSheet = if (changed) false else it.showCompareSheet,
                    selectedEvaluation = if (changed) null else it.selectedEvaluation,
                    inspectedSpaceId = if (changed) null else it.inspectedSpaceId,
                    inspectedTargetMonth = if (changed) null else it.inspectedTargetMonth,
                    inspectedRuleVersion = if (changed) null else it.inspectedRuleVersion,
                    inspectedKnowledgeVersion = if (changed) null else it.inspectedKnowledgeVersion,
                    isEvaluatingCultivar = if (changed) false else it.isEvaluatingCultivar,
                    pendingCultivarId = if (changed) null else it.pendingCultivarId,
                )
            }
            if (gardenId != null && spaceId != null) {
                runEvaluation(gardenId, spaceId, targetMonth, triggerTick = latestTriggerTick)
            }
        }

        fun selectFilter(filter: SuitabilityFilter) {
            savedStateHandle[KEY_SUITABILITY_FILTER] = filter.name
            _uiState.update { it.copy(suitabilityFilter = filter) }
        }

        fun selectCultivarForEvaluation(
            plantId: String,
            cultivarId: String,
        ) {
            val context = PlannerEvaluationSupport.resolveInspectionContext(_uiState.value) ?: return
            cultivarEvaluationJob?.cancel()
            _uiState.update { it.copy(isEvaluatingCultivar = true, pendingCultivarId = cultivarId) }
            cultivarEvaluationJob =
                launchPlanAction(R.string.planner_error_evaluate_cultivar, reportError = true) {
                    try {
                        val updated =
                            evaluateSpaceRecommendations.evaluatePlantCultivarInSpace(
                                gardenId = context.gardenId,
                                growingSpaceId = context.spaceId,
                                plantId = plantId,
                                cultivarId = cultivarId,
                                targetMonth = context.targetMonth,
                            )
                        if (updated != null) {
                            _uiState.update { state ->
                                PlannerEvaluationSupport.applyCultivarEvaluationUpdate(
                                    state,
                                    context.spaceId,
                                    context.targetMonth,
                                    plantId,
                                    cultivarId,
                                    updated,
                                )
                            }
                        }
                    } finally {
                        _uiState.update { PlannerEvaluationSupport.clearCultivarLoadingIfPending(it, cultivarId) }
                    }
                }
        }

        fun toggleCompareCandidate(plantId: String) {
            _uiState.update { state ->
                val current = state.compareCandidateIds
                val next =
                    when {
                        plantId in current -> current - plantId
                        current.size < MAX_COMPARE_CANDIDATES -> current + plantId
                        else -> current
                    }
                state.copy(compareCandidateIds = next)
            }
        }

        fun openCompareSheet() {
            if (_uiState.value.compareCandidateIds.size >= MIN_COMPARE_CANDIDATES) {
                _uiState.update { it.copy(showCompareSheet = true) }
            }
        }

        fun dismissCompareSheet() = _uiState.update { it.copy(showCompareSheet = false) }

        fun clearCompareSelection() = _uiState.update { it.copy(compareCandidateIds = emptyList(), showCompareSheet = false) }

        fun openDetailSheet(
            evaluation: PlantRecommendationEvaluation,
            spaceId: String? = _uiState.value.selectedSpaceId,
            targetMonth: Int? = _uiState.value.selectedTargetMonth,
            ruleVersion: String? = _uiState.value.evaluationReport?.ruleVersion,
            knowledgeVersion: String? = _uiState.value.evaluationReport?.knowledgeVersion,
        ) {
            cultivarEvaluationJob?.cancel()
            _uiState.update {
                it.copy(
                    selectedEvaluation = evaluation,
                    inspectedSpaceId = spaceId ?: it.selectedSpaceId,
                    inspectedTargetMonth = targetMonth,
                    inspectedRuleVersion = ruleVersion ?: it.evaluationReport?.ruleVersion,
                    inspectedKnowledgeVersion = knowledgeVersion ?: it.evaluationReport?.knowledgeVersion,
                    isEvaluatingCultivar = false,
                    pendingCultivarId = null,
                )
            }
        }

        fun dismissDetailSheet() {
            cultivarEvaluationJob?.cancel()
            _uiState.update {
                it.copy(
                    selectedEvaluation = null,
                    inspectedSpaceId = null,
                    inspectedTargetMonth = null,
                    inspectedRuleVersion = null,
                    inspectedKnowledgeVersion = null,
                    isEvaluatingCultivar = false,
                    pendingCultivarId = null,
                )
            }
        }

        fun inspectRecommendationSnapshot(recommendationId: String) {
            inspectedSnapshotJob?.cancel()
            _uiState.update { it.copy(snapshotNowMillis = clock.nowMillis()) }
            inspectedSnapshotJob =
                viewModelScope.launch {
                    observeRecommendationHistory
                        .observeRecommendationSnapshot(recommendationId)
                        .catch { e ->
                            Log.w(TAG, "Failed to observe recommendation snapshot $recommendationId", e)
                        }.collect { snapshot ->
                            _uiState.update { it.copy(inspectedSnapshot = snapshot, snapshotNowMillis = clock.nowMillis()) }
                        }
                }
        }

        fun dismissInspectedSnapshot() {
            inspectedSnapshotJob?.cancel()
            _uiState.update { it.copy(inspectedSnapshot = null) }
        }

        fun nowMillis(): Long = clock.nowMillis()

        fun requestOverride(
            evaluation: PlantRecommendationEvaluation,
            selectedCultivar: Cultivar? = evaluation.matchedCultivar,
        ) = _uiState.update { it.copy(overrideTarget = evaluation, overrideCultivar = selectedCultivar) }

        fun dismissOverrideDialog() = _uiState.update { it.copy(overrideTarget = null, overrideCultivar = null) }

        fun acceptAndCreatePlan(
            evaluation: PlantRecommendationEvaluation,
            selectedCultivar: Cultivar? = evaluation.matchedCultivar,
            noteOverride: String? = null,
        ) = createPlanFromEvaluation(evaluation, selectedCultivar, UserDecisionType.ACCEPTED, reason = null, noteOverride = noteOverride)

        fun confirmOverrideAndCreatePlan(
            evaluation: PlantRecommendationEvaluation,
            reason: String,
            selectedCultivar: Cultivar? = _uiState.value.overrideCultivar ?: evaluation.matchedCultivar,
            noteOverride: String? = null,
        ) {
            createPlanFromEvaluation(
                evaluation = evaluation,
                selectedCultivar = selectedCultivar,
                decisionType = UserDecisionType.OVERRIDDEN,
                reason = reason.trim().ifBlank { null },
                clearOverrideOnSuccess = true,
                noteOverride = noteOverride,
            )
        }

        fun deferRecommendation(evaluation: PlantRecommendationEvaluation) =
            recordStandaloneDecision(
                evaluation = evaluation,
                decisionType = UserDecisionType.DEFERRED,
                message = PlannerMessage(R.string.planner_decision_deferred_msg, listOf(evaluation.plant.canonicalName)),
            )

        fun rejectRecommendation(evaluation: PlantRecommendationEvaluation) =
            recordStandaloneDecision(
                evaluation = evaluation,
                decisionType = UserDecisionType.REJECTED,
                message = PlannerMessage(R.string.planner_decision_rejected_msg, listOf(evaluation.plant.canonicalName)),
            )

        private fun recordStandaloneDecision(
            evaluation: PlantRecommendationEvaluation,
            decisionType: UserDecisionType,
            message: PlannerMessage,
        ) {
            val context = PlannerEvaluationSupport.resolveInspectionContext(_uiState.value) ?: return
            val mutationKey = "decision_${decisionType.id}_${context.spaceId}_${evaluation.plant.id}"
            launchSingleMutation(mutationKey, R.string.planner_error_decision) {
                transactionRunner.runInTransaction { recDeps.recordDecision(context, evaluation, decisionType) }
                _uiState.update { PlannerEvaluationSupport.afterDecisionState(it, message) }
            }
        }

        private fun createPlanFromEvaluation(
            evaluation: PlantRecommendationEvaluation,
            selectedCultivar: Cultivar?,
            decisionType: UserDecisionType,
            reason: String?,
            clearOverrideOnSuccess: Boolean = false,
            noteOverride: String? = null,
        ) {
            val context = PlannerEvaluationSupport.resolveInspectionContext(_uiState.value) ?: return
            val mutationKey = "plan_eval_${decisionType.id}_${context.spaceId}_${context.targetMonth}_${evaluation.plant.id}"
            launchSingleMutation(mutationKey, R.string.planner_error_save_plan) {
                val cropLabel =
                    transactionRunner.runInTransaction {
                        recDeps.createPlanFromContext(context, evaluation, selectedCultivar, decisionType, reason, noteOverride)
                    }
                _uiState.update { PlannerEvaluationSupport.afterPlanCreatedState(it, cropLabel, clearOverrideOnSuccess) }
            }
        }

        fun createRestOrAmendPlan(
            report: SpaceEvaluationReport,
            noteOverride: String? = null,
        ) {
            val garden = _uiState.value.garden ?: return
            val mutationKey = "rest_amend_${report.space.id}"
            launchSingleMutation(mutationKey, R.string.planner_error_rest_amend) {
                transactionRunner.runInTransaction {
                    PlannerPlanSupport.createRestOrAmendPlan(garden.id, report, createPlan, addPlanTarget, noteOverride)
                }
                _uiState.update { PlannerEvaluationSupport.applyRestOrAmendState(it, report.space.name) }
            }
        }

        fun setCreatePlanDialogOpen(open: Boolean) = _uiState.update { it.copy(showCreatePlanDialog = open) }

        fun createCustomPlan(
            planType: ActivityType,
            notes: String,
            targetSpaceIds: List<String>,
            targetPlantIds: List<String>,
            priority: PlanningPriority,
            plannedStart: KnownDate? = null,
            recurrence: PlanRecurrence? = null,
            recurrenceIntervalDays: Int? = null,
            recurrenceDaysOfWeek: Int? = null,
        ) {
            val garden = _uiState.value.garden ?: return
            launchSingleMutation("create_custom_plan", R.string.planner_error_create_plan) {
                transactionRunner.runInTransaction {
                    recDeps.createCustomPlan(
                        gardenId = garden.id,
                        planType = planType,
                        notes = notes,
                        targetSpaceIds = targetSpaceIds,
                        targetPlantIds = targetPlantIds,
                        priority = priority,
                        plannedStart = plannedStart,
                        recurrence = recurrence,
                        recurrenceIntervalDays = recurrenceIntervalDays,
                        recurrenceDaysOfWeek = recurrenceDaysOfWeek,
                    )
                }
                _uiState.update { PlannerEvaluationSupport.applyCustomPlanCreatedState(it) }
            }
        }

        fun markTargetComplete(
            planItem: PlanItemUi,
            target: PlanTarget,
        ) {
            val zoneId = _uiState.value.garden?.resolvedZoneId() ?: return
            launchPlanAction(R.string.planner_error_complete_target) {
                transactionRunner.runInTransaction { targetDeps.completeSingleTarget(planItem, target, zoneId) }
            }
        }

        fun toggleTargetCompletion(
            planItem: PlanItemUi,
            target: PlanTarget,
        ) {
            val zoneId = _uiState.value.garden?.resolvedZoneId() ?: return
            launchPlanAction(R.string.planner_error_complete_target) {
                transactionRunner.runInTransaction { targetDeps.toggleTargetCompletion(planItem, target, zoneId) }
            }
        }

        fun completePlanFromActivity(
            planItem: PlanItemUi,
            result: QuickLogSavedResult,
        ) {
            val zoneId = _uiState.value.garden?.resolvedZoneId() ?: return
            val key = result.recordId ?: planItem.plan.id
            val previousJob = planCompletionJobs[key]
            val job =
                launchPlanAction(R.string.planner_error_complete_target, reportError = true) {
                    previousJob?.join()
                    val undo =
                        transactionRunner.runInTransaction {
                            targetDeps.applyActivityCompletion(planItem, result, zoneId)
                        }
                    if (undo != null) {
                        recordPlanCompletionUndo(key, undo)
                    }
                }
            planCompletionJobs[key] = job
            job.invokeOnCompletion {
                if (planCompletionJobs[key] === job) {
                    planCompletionJobs.remove(key)
                }
            }
        }

        private fun recordPlanCompletionUndo(
            key: String,
            undo: PlanActivityCompletionUndo,
        ) {
            planCompletionUndos[key] = undo
            while (planCompletionUndos.size > MAX_COMPLETION_UNDO_ENTRIES) {
                val oldestKey = planCompletionUndos.keys.firstOrNull() ?: break
                planCompletionUndos.remove(oldestKey)
            }
        }

        fun undoPlanCompletionForRecord(recordId: String?) {
            val key = recordId ?: return
            launchPlanAction(R.string.planner_error_complete_target, reportError = true) {
                planCompletionJobs.remove(key)?.join()
                val undoData = planCompletionUndos.remove(key) ?: return@launchPlanAction
                transactionRunner.runInTransaction { targetDeps.undoActivityCompletion(undoData) }
            }
        }

        fun removeTarget(
            planItem: PlanItemUi,
            target: PlanTarget,
        ) {
            if (_uiState.value.garden == null) return
            launchPlanAction(R.string.planner_error_remove_target) {
                removePlanTarget(planItem.plan.id, target.targetType, target.targetId)
            }
        }

        fun setPlanStatus(
            planId: String,
            status: PlanningStatus,
        ) {
            val garden = _uiState.value.garden ?: return
            val zoneId = garden.resolvedZoneId()
            launchPlanAction(R.string.planner_error_update_status) {
                if (status == PlanningStatus.COMPLETED) {
                    completePlanOccurrence(planId, zoneId = zoneId)
                } else {
                    updatePlanStatus(planId, status)
                }
            }
        }

        fun removePlan(planId: String) {
            if (_uiState.value.garden == null) return
            launchPlanAction(R.string.planner_error_remove_plan) { archivePlan(planId) }
        }

        fun clearMessages() =
            _uiState.update {
                it.copy(
                    actionMessage = null,
                    actionMessageRes = null,
                    errorMessage = null,
                    errorMessageRes = null,
                )
            }

        private fun persistSelectedSpaceAndMonth(
            spaceId: String?,
            targetMonth: Int?,
        ) {
            if (spaceId != null) {
                savedStateHandle[KEY_SELECTED_SPACE_ID] = spaceId
            } else {
                savedStateHandle.remove<String>(KEY_SELECTED_SPACE_ID)
            }
            if (targetMonth != null) {
                savedStateHandle[KEY_SELECTED_TARGET_MONTH] = targetMonth
            } else {
                savedStateHandle.remove<Int>(KEY_SELECTED_TARGET_MONTH)
            }
        }

        private fun launchSingleMutation(
            key: String,
            @StringRes fallbackErrorRes: Int,
            block: suspend () -> Unit,
        ) {
            if (!activeMutations.add(key)) return
            _uiState.update { it.copy(isSavingAction = true) }
            viewModelScope.launch {
                try {
                    block()
                } catch (e: DomainError) {
                    handleActionError(e, fallbackErrorRes, reportError = true)
                } catch (e: IllegalArgumentException) {
                    handleActionError(e, fallbackErrorRes, reportError = true)
                } catch (e: IllegalStateException) {
                    handleActionError(e, fallbackErrorRes, reportError = true)
                } finally {
                    activeMutations.remove(key)
                    _uiState.update { it.copy(isSavingAction = activeMutations.isNotEmpty()) }
                }
            }
        }

        private fun launchPlanAction(
            @StringRes fallbackErrorRes: Int,
            reportError: Boolean = true,
            block: suspend () -> Unit,
        ): Job =
            viewModelScope.launch {
                try {
                    block()
                } catch (e: DomainError) {
                    handleActionError(e, fallbackErrorRes, reportError)
                } catch (e: IllegalArgumentException) {
                    handleActionError(e, fallbackErrorRes, reportError)
                } catch (e: IllegalStateException) {
                    handleActionError(e, fallbackErrorRes, reportError)
                }
            }

        private fun handleActionError(
            error: Throwable,
            @StringRes fallbackErrorRes: Int,
            reportError: Boolean,
        ) {
            Log.w(TAG, "Plan action failed", error)
            if (reportError) {
                _uiState.update { PlannerEvaluationSupport.evaluationErrorState(it, error, fallbackErrorRes) }
            }
        }

        private companion object {
            const val TAG = "PlannerViewModel"
            const val MAX_COMPLETION_UNDO_ENTRIES = 20
            const val KEY_ACTIVE_SECTION = "planner_active_section"
            const val KEY_SELECTED_SPACE_ID = "planner_selected_space_id"
            const val KEY_SELECTED_TARGET_MONTH = "planner_selected_target_month"
            const val KEY_SUITABILITY_FILTER = "planner_suitability_filter"
            const val KEY_FORWARD_HORIZON = "planner_forward_horizon_months"
            const val KEY_FORWARD_GROUP_BY = "planner_forward_group_by"
            const val KEY_FORWARD_UNPLANNED_ONLY = "planner_forward_unplanned_only"
            const val DEFAULT_FORWARD_HORIZON = 3
            val VALID_HORIZONS = setOf(3, 6)

            fun restoreInitialState(
                handle: SavedStateHandle,
                initialSpaceId: String?,
            ): PlannerUiState {
                val activeSection =
                    handle.get<String>(KEY_ACTIVE_SECTION)?.let { name ->
                        PlannerSection.entries.firstOrNull { it.name == name }
                    } ?: PlannerSection.GROW_HERE
                val suitabilityFilter =
                    handle.get<String>(KEY_SUITABILITY_FILTER)?.let { name ->
                        SuitabilityFilter.entries.firstOrNull { it.name == name }
                    } ?: SuitabilityFilter.READY_NOW
                val groupBy =
                    handle.get<String>(KEY_FORWARD_GROUP_BY)?.let { name ->
                        ForwardPlanGroupBy.entries.firstOrNull { it.name == name }
                    } ?: ForwardPlanGroupBy.BY_SPACE
                val horizon =
                    handle.get<Int>(KEY_FORWARD_HORIZON)?.takeIf { it in VALID_HORIZONS }
                        ?: DEFAULT_FORWARD_HORIZON
                val persistedSpaceId = handle.get<String>(KEY_SELECTED_SPACE_ID)
                val targetMonth = handle.get<Int>(KEY_SELECTED_TARGET_MONTH)?.takeIf { it in 1..12 }
                return PlannerUiState(
                    selectedSpaceId = initialSpaceId ?: persistedSpaceId,
                    selectedTargetMonth = targetMonth,
                    activeSection = activeSection,
                    suitabilityFilter = suitabilityFilter,
                    forwardPlanHorizonMonths = horizon,
                    forwardPlanGroupBy = groupBy,
                    forwardUnplannedOnly = handle.get<Boolean>(KEY_FORWARD_UNPLANNED_ONLY) == true,
                )
            }
        }
    }
