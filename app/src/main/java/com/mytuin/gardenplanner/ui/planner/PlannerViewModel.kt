package com.mytuin.gardenplanner.ui.planner

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.database.TransactionRunner
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.PlanTarget
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.recommendations.PLANT_KNOWLEDGE_VERSION
import com.mytuin.gardenplanner.domain.recommendations.PlantRecommendationEvaluation
import com.mytuin.gardenplanner.domain.recommendations.RECOMMENDATION_RULE_VERSION
import com.mytuin.gardenplanner.domain.recommendations.SpaceEvaluationReport
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.repository.PlanRepository
import com.mytuin.gardenplanner.domain.repository.PlantInstanceRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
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
        savedStateHandle: SavedStateHandle,
        private val observeActiveGarden: ObserveActiveGarden,
        private val growingSpaceRepository: GrowingSpaceRepository,
        private val plantRepository: PlantRepository,
        private val plantInstanceRepository: PlantInstanceRepository,
        private val planRepository: PlanRepository,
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
        private val _uiState = MutableStateFlow(PlannerUiState())
        val uiState: StateFlow<PlannerUiState> = _uiState.asStateFlow()
        private var inspectedSnapshotJob: Job? = null

        private var evaluationJob: Job? = null
        private var lastEvaluatedKey: PlannerEvaluationKey? = null
        private var forwardPlanJob: Job? = null
        private var lastForwardKey: PlannerForwardKey? = null
        private var latestPlantInstances: List<PlantInstance> = emptyList()
        private var latestTriggerTick: Long = 0L
        private val planCompletionJobs = mutableMapOf<String, Job>()
        private val planCompletionUndos = mutableMapOf<String, PlanActivityCompletionUndo>()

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
                displayPreferencesRepository.preferences.collect { prefs ->
                    _uiState.update { it.copy(unitSystem = prefs.unitSystem) }
                }
            }
        }

        private fun observePlannerData() {
            viewModelScope.launch {
                PlannerSnapshotSupport
                    .observePlannerSnapshots(
                        observeActiveGarden = observeActiveGarden,
                        plantRepository = plantRepository,
                        growingSpaceRepository = growingSpaceRepository,
                        plantInstanceRepository = plantInstanceRepository,
                        planRepository = planRepository,
                        evaluateSpaceRecommendations = evaluateSpaceRecommendations,
                        observeGardenFindings = observeGardenFindings,
                        observeRecommendationHistory = observeRecommendationHistory,
                    ).catch { e ->
                        Log.w(TAG, "Failed to observe planner data", e)
                        _uiState.update { it.copy(isLoading = false, errorMessage = "Failed to load planner") }
                    }.collect { snapshot ->
                        handleGardenSnapshot(snapshot)
                    }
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
                _uiState.update { PlannerSnapshotSupport.clearedState(it, snapshot.plants, clock.nowMillis()) }
                return
            }
            val nextState =
                PlannerSnapshotSupport.readyState(_uiState.value, garden, snapshot, initialSpaceId, clock.nowMillis())
            _uiState.value = nextState
            maybeRunEvaluation(garden.id, nextState.selectedSpaceId, snapshot.evaluationTriggerTick)
            if (nextState.activeSection == PlannerSection.FORWARD_PLAN) maybeBuildForwardForecasts()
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
                _uiState.update { it.copy(evaluationReport = null) }
            }
        }

        private fun runEvaluation(
            gardenId: String,
            spaceId: String,
            targetMonth: Int?,
            triggerTick: Long = lastEvaluatedKey?.triggerTick ?: 0L,
        ) {
            lastEvaluatedKey = PlannerEvaluationKey(gardenId, spaceId, targetMonth, triggerTick)
            evaluationJob?.cancel()
            evaluationJob =
                viewModelScope.launch {
                    _uiState.update { it.copy(isEvaluating = true) }
                    try {
                        val report = evaluateSpaceRecommendations(gardenId, spaceId, targetMonth)
                        _uiState.update { it.copy(isEvaluating = false, evaluationReport = report) }
                    } catch (e: DomainError) {
                        Log.w(TAG, "Evaluation failed for space $spaceId", e)
                        _uiState.update { it.copy(isEvaluating = false, errorMessage = e.message) }
                    } catch (e: IllegalStateException) {
                        Log.w(TAG, "Evaluation failed for space $spaceId", e)
                        _uiState.update { it.copy(isEvaluating = false, errorMessage = "Failed to evaluate space") }
                    }
                }
        }

        fun selectSection(section: PlannerSection) {
            _uiState.update { it.copy(activeSection = section) }
            if (section == PlannerSection.FORWARD_PLAN) {
                maybeBuildForwardForecasts()
            }
        }

        fun setForwardHorizon(months: Int) {
            _uiState.update { it.copy(forwardPlanHorizonMonths = months) }
            if (_uiState.value.activeSection == PlannerSection.FORWARD_PLAN) {
                maybeBuildForwardForecasts(forceRefresh = true)
            }
        }

        fun setForwardGroupBy(groupBy: ForwardPlanGroupBy) {
            _uiState.update { it.copy(forwardPlanGroupBy = groupBy) }
        }

        fun toggleForwardUnplannedOnly() {
            _uiState.update { it.copy(forwardUnplannedOnly = !it.forwardUnplannedOnly) }
        }

        fun openGrowHereFor(
            spaceId: String,
            targetMonth: Int?,
        ) {
            val gardenId = _uiState.value.garden?.id ?: return
            _uiState.update {
                it.copy(
                    activeSection = PlannerSection.GROW_HERE,
                    selectedSpaceId = spaceId,
                    selectedTargetMonth = targetMonth,
                    compareCandidateIds = emptyList(),
                    showCompareSheet = false,
                )
            }
            runEvaluation(gardenId, spaceId, targetMonth)
        }

        fun planForwardCrop(
            spaceId: String,
            targetMonth: Int,
            evaluation: PlantRecommendationEvaluation,
        ) {
            val garden = _uiState.value.garden ?: return
            val spacesSnapshot = _uiState.value.growingSpaces
            launchPlanAction("Failed to save plan") {
                val cropLabel =
                    transactionRunner.runInTransaction {
                        PlannerPlanSupport.createPlanFromRecommendation(
                            gardenId = garden.id,
                            spaceId = spaceId,
                            spaces = spacesSnapshot,
                            targetMonth = targetMonth,
                            evaluation = evaluation,
                            selectedCultivar = evaluation.matchedCultivar,
                            decisionType = UserDecisionType.ACCEPTED,
                            reason = null,
                            persistRecommendationAssessment = persistRecommendationAssessment,
                            createPlan = createPlan,
                            addPlanTarget = addPlanTarget,
                            createUserDecision = createUserDecision,
                            clock = clock,
                        )
                    }
                _uiState.update { it.copy(actionMessage = "Planned $cropLabel") }
            }
        }

        private fun maybeBuildForwardForecasts(forceRefresh: Boolean = false) {
            val state = _uiState.value
            val garden = state.garden ?: return
            val spaces = state.growingSpaces
            if (spaces.isEmpty()) {
                _uiState.update { it.copy(forwardSpaceForecasts = emptyList(), isLoadingForwardPlan = false) }
                return
            }
            val key =
                PlannerForwardKey(
                    gardenId = garden.id,
                    currentMonth = state.currentMonth,
                    horizonMonths = state.forwardPlanHorizonMonths,
                    spaceIds = spaces.map { it.id },
                    triggerTick = latestTriggerTick,
                )
            if (!forceRefresh && lastForwardKey == key) return
            lastForwardKey = key
            forwardPlanJob?.cancel()
            forwardPlanJob =
                viewModelScope.launch {
                    _uiState.update { it.copy(isLoadingForwardPlan = true) }
                    try {
                        val forecasts =
                            ForwardPlanSupport.buildForecasts(
                                gardenId = garden.id,
                                spaces = spaces,
                                plantInstances = latestPlantInstances,
                                plans = state.plans,
                                currentMonth = state.currentMonth,
                                horizonMonths = state.forwardPlanHorizonMonths,
                                evaluateSpaceRecommendations = evaluateSpaceRecommendations,
                            )
                        _uiState.update { it.copy(isLoadingForwardPlan = false, forwardSpaceForecasts = forecasts) }
                    } catch (e: DomainError) {
                        Log.w(TAG, "Forward plan failed", e)
                        _uiState.update { it.copy(isLoadingForwardPlan = false, errorMessage = e.message) }
                    } catch (e: IllegalStateException) {
                        Log.w(TAG, "Forward plan failed", e)
                        _uiState.update { it.copy(isLoadingForwardPlan = false, errorMessage = "Failed to build forward plan") }
                    }
                }
        }

        fun selectSpace(spaceId: String) {
            val gardenId = _uiState.value.garden?.id ?: return
            _uiState.update { it.copy(selectedSpaceId = spaceId, compareCandidateIds = emptyList(), showCompareSheet = false) }
            runEvaluation(gardenId, spaceId, _uiState.value.selectedTargetMonth)
        }

        fun selectTargetMonth(targetMonth: Int?) {
            val gardenId = _uiState.value.garden?.id
            val spaceId = _uiState.value.selectedSpaceId
            _uiState.update { it.copy(selectedTargetMonth = targetMonth) }
            if (gardenId != null && spaceId != null) runEvaluation(gardenId, spaceId, targetMonth)
        }

        fun selectFilter(filter: SuitabilityFilter) {
            _uiState.update { it.copy(suitabilityFilter = filter) }
        }

        fun selectCultivarForEvaluation(
            plantId: String,
            cultivarId: String,
        ) {
            val gardenId = _uiState.value.garden?.id ?: return
            val spaceId = _uiState.value.selectedSpaceId ?: return
            launchPlanAction("Failed to evaluate cultivar", reportError = false) {
                val updated =
                    evaluateSpaceRecommendations.evaluatePlantCultivarInSpace(
                        gardenId = gardenId,
                        growingSpaceId = spaceId,
                        plantId = plantId,
                        cultivarId = cultivarId,
                        targetMonth = _uiState.value.selectedTargetMonth,
                    ) ?: return@launchPlanAction
                _uiState.update { state ->
                    val updatedReport =
                        state.evaluationReport?.let { report ->
                            report.copy(evaluations = report.evaluations.map { if (it.plant.id == plantId) updated else it })
                        }
                    val nextSelected = if (state.selectedEvaluation?.plant?.id == plantId) updated else state.selectedEvaluation
                    state.copy(selectedEvaluation = nextSelected, evaluationReport = updatedReport)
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

        fun openDetailSheet(evaluation: PlantRecommendationEvaluation) = _uiState.update { it.copy(selectedEvaluation = evaluation) }

        fun dismissDetailSheet() = _uiState.update { it.copy(selectedEvaluation = null) }

        fun inspectRecommendationSnapshot(recommendationId: String) {
            inspectedSnapshotJob?.cancel()
            inspectedSnapshotJob =
                viewModelScope.launch {
                    observeRecommendationHistory.observeRecommendationSnapshot(recommendationId).collect { snapshot ->
                        _uiState.update { it.copy(inspectedSnapshot = snapshot) }
                    }
                }
        }

        fun dismissInspectedSnapshot() {
            inspectedSnapshotJob?.cancel()
            _uiState.update { it.copy(inspectedSnapshot = null) }
        }

        fun requestOverride(
            evaluation: PlantRecommendationEvaluation,
            selectedCultivar: Cultivar? = evaluation.matchedCultivar,
        ) = _uiState.update { it.copy(overrideTarget = evaluation, overrideCultivar = selectedCultivar) }

        fun dismissOverrideDialog() = _uiState.update { it.copy(overrideTarget = null, overrideCultivar = null) }

        fun acceptAndCreatePlan(
            evaluation: PlantRecommendationEvaluation,
            selectedCultivar: Cultivar? = evaluation.matchedCultivar,
        ) = createPlanFromEvaluation(evaluation, selectedCultivar, UserDecisionType.ACCEPTED, reason = null)

        fun confirmOverrideAndCreatePlan(
            evaluation: PlantRecommendationEvaluation,
            reason: String,
            selectedCultivar: Cultivar? = _uiState.value.overrideCultivar ?: evaluation.matchedCultivar,
        ) {
            createPlanFromEvaluation(
                evaluation = evaluation,
                selectedCultivar = selectedCultivar,
                decisionType = UserDecisionType.OVERRIDDEN,
                reason = reason.ifBlank { "Gardener chose to override warning" },
                clearOverrideOnSuccess = true,
            )
        }

        fun deferRecommendation(evaluation: PlantRecommendationEvaluation) =
            recordStandaloneDecision(evaluation, UserDecisionType.DEFERRED, "Saved ${evaluation.plant.canonicalName} for later")

        fun rejectRecommendation(evaluation: PlantRecommendationEvaluation) =
            recordStandaloneDecision(
                evaluation,
                UserDecisionType.REJECTED,
                "Marked ${evaluation.plant.canonicalName} as not interested",
            )

        private fun recordStandaloneDecision(
            evaluation: PlantRecommendationEvaluation,
            decisionType: UserDecisionType,
            message: String,
        ) {
            val garden = _uiState.value.garden ?: return
            val spaceId = _uiState.value.selectedSpaceId ?: return
            val report = _uiState.value.evaluationReport
            launchPlanAction("Failed to record decision") {
                transactionRunner.runInTransaction {
                    PlannerPlanSupport.recordStandaloneDecision(
                        gardenId = garden.id,
                        spaceId = spaceId,
                        evaluation = evaluation,
                        decisionType = decisionType,
                        persistRecommendationAssessment = persistRecommendationAssessment,
                        createUserDecision = createUserDecision,
                        clock = clock,
                        ruleVersion = report?.ruleVersion,
                        knowledgeVersion = report?.knowledgeVersion,
                    )
                }
                _uiState.update { it.copy(selectedEvaluation = null, actionMessage = message) }
            }
        }

        private fun createPlanFromEvaluation(
            evaluation: PlantRecommendationEvaluation,
            selectedCultivar: Cultivar?,
            decisionType: UserDecisionType,
            reason: String?,
            clearOverrideOnSuccess: Boolean = false,
        ) {
            val garden = _uiState.value.garden ?: return
            val spaceId = _uiState.value.selectedSpaceId ?: return
            val report = _uiState.value.evaluationReport
            val spacesSnapshot = _uiState.value.growingSpaces
            val targetMonth = _uiState.value.selectedTargetMonth
            launchPlanAction("Failed to save plan") {
                val cropLabel =
                    transactionRunner.runInTransaction {
                        PlannerPlanSupport.createPlanFromRecommendation(
                            gardenId = garden.id,
                            spaceId = spaceId,
                            spaces = spacesSnapshot,
                            targetMonth = targetMonth,
                            evaluation = evaluation,
                            selectedCultivar = selectedCultivar,
                            decisionType = decisionType,
                            reason = reason,
                            persistRecommendationAssessment = persistRecommendationAssessment,
                            createPlan = createPlan,
                            addPlanTarget = addPlanTarget,
                            createUserDecision = createUserDecision,
                            clock = clock,
                            ruleVersion = report?.ruleVersion ?: RECOMMENDATION_RULE_VERSION,
                            knowledgeVersion = report?.knowledgeVersion ?: PLANT_KNOWLEDGE_VERSION,
                        )
                    }
                _uiState.update {
                    it.copy(
                        selectedEvaluation = null,
                        overrideTarget = if (clearOverrideOnSuccess) null else it.overrideTarget,
                        overrideCultivar = if (clearOverrideOnSuccess) null else it.overrideCultivar,
                        actionMessage = "Planned $cropLabel",
                    )
                }
            }
        }

        fun createRestOrAmendPlan(report: SpaceEvaluationReport) {
            val garden = _uiState.value.garden ?: return
            launchPlanAction("Failed to create soil rest plan") {
                transactionRunner.runInTransaction {
                    PlannerPlanSupport.createRestOrAmendPlan(garden.id, report, createPlan, addPlanTarget)
                }
                _uiState.update { it.copy(actionMessage = "Planned bed rest & amendment for ${report.space.name}") }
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
        ) {
            val garden = _uiState.value.garden ?: return
            launchPlanAction("Could not create plan") {
                transactionRunner.runInTransaction {
                    PlannerPlanSupport.createCustomPlan(
                        gardenId = garden.id,
                        planType = planType,
                        notes = notes,
                        targetSpaceIds = targetSpaceIds,
                        targetPlantIds = targetPlantIds,
                        priority = priority,
                        plannedStart = plannedStart,
                        recurrence = recurrence,
                        createPlan = createPlan,
                        addPlanTarget = addPlanTarget,
                    )
                }
                _uiState.update { it.copy(showCreatePlanDialog = false, actionMessage = "Plan added") }
            }
        }

        fun markTargetComplete(
            planItem: PlanItemUi,
            target: PlanTarget,
        ) {
            val garden = _uiState.value.garden ?: return
            val zoneId = garden.resolvedZoneId()
            launchPlanAction("Failed to complete target") {
                transactionRunner.runInTransaction {
                    PlannerPlanSupport.completeSingleTarget(
                        planItem,
                        target,
                        completePlanTarget,
                        completePlanOccurrence,
                        updatePlanStatus,
                        zoneId = zoneId,
                    )
                }
            }
        }

        fun completePlanFromActivity(
            planItem: PlanItemUi,
            result: QuickLogSavedResult,
        ) {
            val garden = _uiState.value.garden ?: return
            val zoneId = garden.resolvedZoneId()
            val key = result.recordId ?: planItem.plan.id
            planCompletionJobs[key] =
                launchPlanAction("Failed to apply plan completion", reportError = false) {
                    transactionRunner.runInTransaction {
                        PlannerPlanSupport
                            .applyPlanActivityCompletion(
                                planItem,
                                result,
                                plantInstanceRepository,
                                completePlanTarget,
                                completePlanOccurrence,
                                updatePlanStatus,
                                zoneId = zoneId,
                            )?.let { planCompletionUndos[key] = it }
                    }
                }
        }

        fun undoPlanCompletionForRecord(recordId: String?) {
            val key = recordId ?: return
            launchPlanAction("Failed to undo plan completion", reportError = false) {
                planCompletionJobs.remove(key)?.join()
                val undoData = planCompletionUndos.remove(key) ?: return@launchPlanAction
                transactionRunner.runInTransaction {
                    PlannerPlanSupport.undoPlanCompletion(undoData, uncompletePlanTarget, updatePlanStatus, archivePlan)
                }
            }
        }

        fun removeTarget(
            planItem: PlanItemUi,
            target: PlanTarget,
        ) {
            if (_uiState.value.garden == null) return
            launchPlanAction("Failed to remove target") {
                removePlanTarget(planItem.plan.id, target.targetType, target.targetId)
            }
        }

        fun setPlanStatus(
            planId: String,
            status: PlanningStatus,
        ) {
            val garden = _uiState.value.garden ?: return
            val zoneId = garden.resolvedZoneId()
            launchPlanAction("Failed to update plan status") {
                if (status == PlanningStatus.COMPLETED) {
                    completePlanOccurrence(planId, zoneId = zoneId)
                } else {
                    updatePlanStatus(planId, status)
                }
            }
        }

        fun removePlan(planId: String) {
            if (_uiState.value.garden == null) return
            launchPlanAction("Failed to remove plan") { archivePlan(planId) }
        }

        fun clearMessages() = _uiState.update { it.copy(actionMessage = null, errorMessage = null) }

        private fun launchPlanAction(
            fallbackError: String,
            reportError: Boolean = true,
            block: suspend () -> Unit,
        ): Job =
            viewModelScope.launch {
                try {
                    block()
                } catch (e: DomainError) {
                    Log.w(TAG, fallbackError, e)
                    if (reportError) _uiState.update { it.copy(errorMessage = e.message ?: fallbackError) }
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, fallbackError, e)
                    if (reportError) _uiState.update { it.copy(errorMessage = e.message ?: fallbackError) }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, fallbackError, e)
                    if (reportError) _uiState.update { it.copy(errorMessage = fallbackError) }
                }
            }

        private companion object {
            const val TAG = "PlannerViewModel"
            const val MIN_COMPARE_CANDIDATES = 2
            const val MAX_COMPARE_CANDIDATES = 3
        }
    }
