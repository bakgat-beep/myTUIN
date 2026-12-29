package com.mytuin.gardenplanner.ui.planner

import androidx.annotation.StringRes
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.recommendations.PLANT_KNOWLEDGE_VERSION
import com.mytuin.gardenplanner.domain.recommendations.PlantRecommendationEvaluation
import com.mytuin.gardenplanner.domain.recommendations.RECOMMENDATION_RULE_VERSION
import com.mytuin.gardenplanner.domain.recommendations.SpaceEvaluationReport
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.usecases.plan.AddPlanTarget
import com.mytuin.gardenplanner.domain.usecases.plan.CreatePlan
import com.mytuin.gardenplanner.domain.usecases.recommendation.CreateUserDecision
import com.mytuin.gardenplanner.domain.usecases.recommendation.PersistRecommendationAssessment
import com.mytuin.gardenplanner.domain.vocabulary.UserDecisionType
import com.mytuin.gardenplanner.ui.components.safeUserErrorMessage

internal object PlannerEvaluationSupport {

    fun withEvaluationReport(
        state: PlannerUiState,
        report: SpaceEvaluationReport?,
    ): PlannerUiState {
        val validIds = report?.evaluations?.mapTo(HashSet()) { it.plant.id }.orEmpty()
        val prunedCompare = state.compareCandidateIds.filter { it in validIds }
        return state.copy(
            isEvaluating = false,
            evaluationReport = report,
            compareCandidateIds = prunedCompare,
            showCompareSheet = state.showCompareSheet && prunedCompare.size >= MIN_COMPARE_CANDIDATES,
        )
    }

    fun evaluationErrorState(
        state: PlannerUiState,
        error: Throwable,
        @StringRes fallbackRes: Int,
        clearEvaluating: Boolean = false,
        clearForwardLoading: Boolean = false,
    ): PlannerUiState {
        val msg = safeUserErrorMessage(error)
        return state.copy(
            isEvaluating = if (clearEvaluating) false else state.isEvaluating,
            isLoadingForwardPlan = if (clearForwardLoading) false else state.isLoadingForwardPlan,
            errorMessage = msg,
            errorMessageRes = if (msg == null) PlannerMessage(fallbackRes) else null,
        )
    }

    fun applyCultivarEvaluationUpdate(
        state: PlannerUiState,
        spaceId: String,
        targetMonth: Int?,
        plantId: String,
        cultivarId: String,
        updated: PlantRecommendationEvaluation,
    ): PlannerUiState {
        if (state.pendingCultivarId != null && state.pendingCultivarId != cultivarId) {
            return state
        }
        val reportMatchesContext =
            state.evaluationReport?.space?.id == spaceId &&
                (targetMonth == null || state.evaluationReport.spaceCondition.evaluatedMonth == targetMonth)
        val updatedReport =
            if (reportMatchesContext) {
                state.evaluationReport?.let { report ->
                    report.copy(evaluations = report.evaluations.map { if (it.plant.id == plantId) updated else it })
                }
            } else {
                state.evaluationReport
            }
        val updatedForecasts =
            if (targetMonth != null) {
                updateForecastEvaluation(state.forwardSpaceForecasts, spaceId, targetMonth, plantId, updated)
            } else {
                state.forwardSpaceForecasts
            }
        val matchesInspection =
            state.selectedEvaluation?.plant?.id == plantId &&
                (state.inspectedSpaceId == null || state.inspectedSpaceId == spaceId) &&
                state.inspectedTargetMonth == targetMonth
        val nextSelected = if (matchesInspection) updated else state.selectedEvaluation
        return state.copy(
            selectedEvaluation = nextSelected,
            evaluationReport = updatedReport,
            forwardSpaceForecasts = updatedForecasts,
            isEvaluatingCultivar = false,
            pendingCultivarId = null,
        )
    }

    fun updateForecastEvaluation(
        forecasts: List<ForwardSpaceForecast>,
        spaceId: String,
        targetMonth: Int,
        plantId: String,
        updated: PlantRecommendationEvaluation,
    ): List<ForwardSpaceForecast> =
        forecasts.map { forecast ->
            if (forecast.space.id != spaceId) {
                forecast
            } else {
                forecast.copy(
                    monthSlices =
                        forecast.monthSlices.map { slice ->
                            if (slice.month != targetMonth) {
                                slice
                            } else {
                                slice.copy(
                                    topEvaluations = slice.topEvaluations.map { if (it.plant.id == plantId) updated else it },
                                )
                            }
                        },
                )
            }
        }

    fun clearCultivarLoadingIfPending(
        state: PlannerUiState,
        cultivarId: String,
    ): PlannerUiState =
        if (state.pendingCultivarId == cultivarId) {
            state.copy(isEvaluatingCultivar = false, pendingCultivarId = null)
        } else {
            state
        }

    fun resolveInspectionContext(state: PlannerUiState): EvaluationActionContext? {
        val garden = state.garden ?: return null
        val spaceId = state.inspectedSpaceId ?: state.selectedSpaceId ?: return null
        val targetMonth =
            if (state.inspectedSpaceId != null) {
                state.inspectedTargetMonth
            } else {
                state.selectedTargetMonth
            }
        val report = state.evaluationReport
        return EvaluationActionContext(
            gardenId = garden.id,
            spaceId = spaceId,
            spaces = state.growingSpaces,
            targetMonth = targetMonth,
            zoneId = garden.resolvedZoneId(),
            ruleVersion = state.inspectedRuleVersion ?: report?.ruleVersion ?: RECOMMENDATION_RULE_VERSION,
            knowledgeVersion = state.inspectedKnowledgeVersion ?: report?.knowledgeVersion ?: PLANT_KNOWLEDGE_VERSION,
        )
    }

    @Suppress("LongParameterList")
    suspend fun executeCreatePlanFromEvaluation(
        context: EvaluationActionContext,
        evaluation: PlantRecommendationEvaluation,
        selectedCultivar: Cultivar?,
        decisionType: UserDecisionType,
        reason: String?,
        persistRecommendationAssessment: PersistRecommendationAssessment,
        createPlan: CreatePlan,
        addPlanTarget: AddPlanTarget,
        createUserDecision: CreateUserDecision,
        clock: Clock,
        noteOverride: String? = null,
    ): String =
        PlannerPlanSupport.createPlanFromRecommendation(
            gardenId = context.gardenId,
            spaceId = context.spaceId,
            spaces = context.spaces,
            targetMonth = context.targetMonth,
            evaluation = evaluation,
            selectedCultivar = selectedCultivar,
            decisionType = decisionType,
            reason = reason,
            persistRecommendationAssessment = persistRecommendationAssessment,
            createPlan = createPlan,
            addPlanTarget = addPlanTarget,
            createUserDecision = createUserDecision,
            clock = clock,
            zoneId = context.zoneId,
            ruleVersion = context.ruleVersion,
            knowledgeVersion = context.knowledgeVersion,
            noteOverride = noteOverride,
        )

    fun afterPlanCreatedState(
        state: PlannerUiState,
        cropLabel: String,
        clearOverrideOnSuccess: Boolean,
    ): PlannerUiState =
        state.copy(
            selectedEvaluation = null,
            inspectedSpaceId = null,
            inspectedTargetMonth = null,
            inspectedRuleVersion = null,
            inspectedKnowledgeVersion = null,
            overrideTarget = if (clearOverrideOnSuccess) null else state.overrideTarget,
            overrideCultivar = if (clearOverrideOnSuccess) null else state.overrideCultivar,
            actionMessage = null,
            actionMessageRes = PlannerMessage(R.string.planner_planned_crop_msg, listOf(cropLabel)),
        )

    fun afterDecisionState(
        state: PlannerUiState,
        message: PlannerMessage,
    ): PlannerUiState =
        state.copy(
            selectedEvaluation = null,
            inspectedSpaceId = null,
            inspectedTargetMonth = null,
            inspectedRuleVersion = null,
            inspectedKnowledgeVersion = null,
            actionMessage = null,
            actionMessageRes = message,
        )

    data class EvaluationActionContext(
        val gardenId: String,
        val spaceId: String,
        val spaces: List<com.mytuin.gardenplanner.domain.model.garden.GrowingSpace>,
        val targetMonth: Int?,
        val zoneId: java.time.ZoneId,
        val ruleVersion: String,
        val knowledgeVersion: String,
    )

    @Suppress("LongParameterList")
    suspend fun planForwardCrop(
        garden: com.mytuin.gardenplanner.domain.model.garden.Garden,
        spacesSnapshot: List<com.mytuin.gardenplanner.domain.model.garden.GrowingSpace>,
        forecasts: List<ForwardSpaceForecast>,
        spaceId: String,
        targetMonth: Int,
        evaluation: PlantRecommendationEvaluation,
        persistRecommendationAssessment: PersistRecommendationAssessment,
        createPlan: CreatePlan,
        addPlanTarget: AddPlanTarget,
        createUserDecision: CreateUserDecision,
        clock: Clock,
        noteOverride: String? = null,
    ): String {
        val forecast = forecasts.firstOrNull { it.space.id == spaceId }
        return PlannerPlanSupport.createPlanFromRecommendation(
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
            zoneId = garden.resolvedZoneId(),
            ruleVersion = forecast?.ruleVersion ?: RECOMMENDATION_RULE_VERSION,
            knowledgeVersion = forecast?.knowledgeVersion ?: PLANT_KNOWLEDGE_VERSION,
            noteOverride = noteOverride,
        )
    }

    @Suppress("LongParameterList")
    suspend fun loadForwardForecasts(
        gardenId: String,
        spaces: List<com.mytuin.gardenplanner.domain.model.garden.GrowingSpace>,
        plantInstances: List<com.mytuin.gardenplanner.domain.model.garden.PlantInstance>,
        plans: List<PlanItemUi>,
        currentMonth: Int,
        horizonMonths: Int,
        evaluateSpaceRecommendations: com.mytuin.gardenplanner.domain.usecases.recommendation.EvaluateSpaceRecommendations,
    ): List<ForwardSpaceForecast> =
        ForwardPlanSupport.buildForecasts(
            gardenId = gardenId,
            spaces = spaces,
            plantInstances = plantInstances,
            plans = plans,
            currentMonth = currentMonth,
            horizonMonths = horizonMonths,
            evaluateSpaceRecommendations = evaluateSpaceRecommendations,
        )

    fun forwardKeyFor(
        state: PlannerUiState,
        triggerTick: Long,
    ): PlannerForwardKey? {
        val garden = state.garden ?: return null
        return PlannerForwardKey(
            gardenId = garden.id,
            currentMonth = state.currentMonth,
            horizonMonths = state.forwardPlanHorizonMonths,
            spaceIds = state.growingSpaces.map { it.id },
            triggerTick = triggerTick,
        )
    }

    @Suppress("LongParameterList")
    fun applyCustomPlanCreatedState(state: PlannerUiState): PlannerUiState =
        state.copy(
            showCreatePlanDialog = false,
            actionMessage = null,
            actionMessageRes = PlannerMessage(R.string.planner_plan_added_msg),
        )

    fun applyRestOrAmendState(
        state: PlannerUiState,
        spaceName: String,
    ): PlannerUiState =
        state.copy(
            actionMessage = null,
            actionMessageRes = PlannerMessage(R.string.planner_rest_amend_planned_msg, listOf(spaceName)),
        )

    fun buildReconciledReadyState(
        current: PlannerUiState,
        garden: com.mytuin.gardenplanner.domain.model.garden.Garden,
        snapshot: PlannerSnapshot,
        initialSpaceId: String?,
        nowMillis: Long,
    ): PlannerUiState {
        val rawNext = PlannerSnapshotSupport.readyState(current, garden, snapshot, initialSpaceId, nowMillis)
        val reconciledForecasts =
            if (rawNext.forwardSpaceForecasts.isNotEmpty()) {
                ForwardPlanSupport.reconcileCounts(rawNext.forwardSpaceForecasts, snapshot.plantInstances, rawNext.plans)
            } else {
                rawNext.forwardSpaceForecasts
            }
        return rawNext.copy(forwardSpaceForecasts = reconciledForecasts)
    }
}

internal class PlannerRecDeps(
    val persistRecommendationAssessment: PersistRecommendationAssessment,
    val createPlan: CreatePlan,
    val addPlanTarget: AddPlanTarget,
    val createUserDecision: CreateUserDecision,
    val clock: Clock,
) {
    suspend fun recordDecision(
        context: PlannerEvaluationSupport.EvaluationActionContext,
        evaluation: PlantRecommendationEvaluation,
        decisionType: UserDecisionType,
    ) = PlannerPlanSupport.recordStandaloneDecision(
        gardenId = context.gardenId,
        spaceId = context.spaceId,
        evaluation = evaluation,
        decisionType = decisionType,
        persistRecommendationAssessment = persistRecommendationAssessment,
        createUserDecision = createUserDecision,
        clock = clock,
        ruleVersion = context.ruleVersion,
        knowledgeVersion = context.knowledgeVersion,
    )

    suspend fun createPlanFromContext(
        context: PlannerEvaluationSupport.EvaluationActionContext,
        evaluation: PlantRecommendationEvaluation,
        selectedCultivar: Cultivar?,
        decisionType: UserDecisionType,
        reason: String?,
        noteOverride: String? = null,
    ): String =
        PlannerEvaluationSupport.executeCreatePlanFromEvaluation(
            context = context,
            evaluation = evaluation,
            selectedCultivar = selectedCultivar,
            decisionType = decisionType,
            reason = reason,
            persistRecommendationAssessment = persistRecommendationAssessment,
            createPlan = createPlan,
            addPlanTarget = addPlanTarget,
            createUserDecision = createUserDecision,
            clock = clock,
            noteOverride = noteOverride,
        )

    suspend fun createForwardCropPlan(
        state: PlannerUiState,
        spaceId: String,
        targetMonth: Int,
        evaluation: PlantRecommendationEvaluation,
        noteOverride: String? = null,
    ): String? {
        val garden = state.garden ?: return null
        return PlannerEvaluationSupport.planForwardCrop(
            garden = garden,
            spacesSnapshot = state.growingSpaces,
            forecasts = state.forwardSpaceForecasts,
            spaceId = spaceId,
            targetMonth = targetMonth,
            evaluation = evaluation,
            persistRecommendationAssessment = persistRecommendationAssessment,
            createPlan = createPlan,
            addPlanTarget = addPlanTarget,
            createUserDecision = createUserDecision,
            clock = clock,
            noteOverride = noteOverride,
        )
    }

    @Suppress("LongParameterList")
    suspend fun createCustomPlan(
        gardenId: String,
        planType: com.mytuin.gardenplanner.domain.vocabulary.ActivityType,
        notes: String,
        targetSpaceIds: List<String>,
        targetPlantIds: List<String>,
        priority: com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority,
        plannedStart: com.mytuin.gardenplanner.domain.model.garden.KnownDate?,
        recurrence: com.mytuin.gardenplanner.domain.vocabulary.PlanRecurrence?,
        recurrenceIntervalDays: Int? = null,
        recurrenceDaysOfWeek: Int? = null,
    ) = PlannerPlanSupport.createCustomPlan(
        gardenId = gardenId,
        planType = planType,
        notes = notes,
        targetSpaceIds = targetSpaceIds,
        targetPlantIds = targetPlantIds,
        priority = priority,
        plannedStart = plannedStart,
        recurrence = recurrence,
        recurrenceIntervalDays = recurrenceIntervalDays,
        recurrenceDaysOfWeek = recurrenceDaysOfWeek,
        createPlan = createPlan,
        addPlanTarget = addPlanTarget,
    )
}

internal class PlannerTargetDeps(
    val completePlanTarget: com.mytuin.gardenplanner.domain.usecases.plan.CompletePlanTarget,
    val uncompletePlanTarget: com.mytuin.gardenplanner.domain.usecases.plan.UncompletePlanTarget,
    val completePlanOccurrence: com.mytuin.gardenplanner.domain.usecases.plan.CompletePlanOccurrence,
    val updatePlanStatus: com.mytuin.gardenplanner.domain.usecases.plan.UpdatePlanStatus,
    val archivePlan: com.mytuin.gardenplanner.domain.usecases.plan.ArchivePlan,
    val plantInstanceRepository: com.mytuin.gardenplanner.domain.repository.PlantInstanceRepository,
    val planRepository: com.mytuin.gardenplanner.domain.repository.PlanRepository,
) {
    suspend fun completeSingleTarget(
        planItem: PlanItemUi,
        target: com.mytuin.gardenplanner.domain.model.garden.PlanTarget,
        zoneId: java.time.ZoneId,
    ) = PlannerPlanSupport.completeSingleTarget(
        planItem = planItem,
        target = target,
        completePlanTarget = completePlanTarget,
        completePlanOccurrence = completePlanOccurrence,
        updatePlanStatus = updatePlanStatus,
        planRepository = planRepository,
        zoneId = zoneId,
    )

    suspend fun toggleTargetCompletion(
        planItem: PlanItemUi,
        target: com.mytuin.gardenplanner.domain.model.garden.PlanTarget,
        zoneId: java.time.ZoneId,
    ) = PlannerPlanSupport.toggleTargetCompletion(
        plan = planItem.plan,
        allTargets = planItem.targets.map { it.target },
        target = target,
        completePlanTarget = completePlanTarget,
        uncompletePlanTarget = uncompletePlanTarget,
        completePlanOccurrence = completePlanOccurrence,
        updatePlanStatus = updatePlanStatus,
        planRepository = planRepository,
        zoneId = zoneId,
    )

    suspend fun applyActivityCompletion(
        planItem: PlanItemUi,
        result: com.mytuin.gardenplanner.ui.activity.QuickLogSavedResult,
        zoneId: java.time.ZoneId,
    ): PlanActivityCompletionUndo? =
        PlannerPlanSupport.applyPlanActivityCompletion(
            planItem = planItem,
            result = result,
            plantInstanceRepository = plantInstanceRepository,
            completePlanTarget = completePlanTarget,
            completePlanOccurrence = completePlanOccurrence,
            updatePlanStatus = updatePlanStatus,
            planRepository = planRepository,
            zoneId = zoneId,
        )

    suspend fun undoActivityCompletion(undoData: PlanActivityCompletionUndo) =
        PlannerPlanSupport.undoPlanCompletion(
            undoData = undoData,
            uncompletePlanTarget = uncompletePlanTarget,
            updatePlanStatus = updatePlanStatus,
            archivePlan = archivePlan,
        )
}
