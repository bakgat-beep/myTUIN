package com.mytuin.gardenplanner.ui.planner

import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.NewPlan
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlanTarget
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.recommendation.NewUserDecision
import com.mytuin.gardenplanner.domain.recommendations.PLANT_KNOWLEDGE_VERSION
import com.mytuin.gardenplanner.domain.recommendations.PlantRecommendationEvaluation
import com.mytuin.gardenplanner.domain.recommendations.RECOMMENDATION_RULE_VERSION
import com.mytuin.gardenplanner.domain.repository.PlantInstanceRepository
import com.mytuin.gardenplanner.domain.rules.SeasonResolver
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.usecases.plan.AddPlanTarget
import com.mytuin.gardenplanner.domain.usecases.plan.CompletePlanOccurrence
import com.mytuin.gardenplanner.domain.usecases.plan.CompletePlanTarget
import com.mytuin.gardenplanner.domain.usecases.plan.CreatePlan
import com.mytuin.gardenplanner.domain.usecases.plan.UpdatePlanStatus
import com.mytuin.gardenplanner.domain.usecases.recommendation.CreateUserDecision
import com.mytuin.gardenplanner.domain.usecases.recommendation.PersistRecommendationAssessment
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.UserDecisionType
import com.mytuin.gardenplanner.ui.activity.QuickLogSavedResult
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

internal data class PlanActivityCompletionUndo(
    val planId: String,
    val previousStatus: PlanningStatus,
    val completedTargets: List<PlanTarget>,
    val spawnedNextPlanId: String?,
)

internal object PlannerPlanSupport {
    fun buildPlanItems(
        plansWithTargets: List<Pair<Plan, List<PlanTarget>>>,
        spaces: List<GrowingSpace>,
        plants: List<Plant>,
        nowMillis: Long,
        zoneId: ZoneId = ZoneOffset.UTC,
    ): List<PlanItemUi> {
        val spacesById = spaces.associateBy { it.id }
        val plantsById = plants.associateBy { it.id }
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        return plansWithTargets
            .map { (plan, targets) ->
                val targetUis =
                    targets.map { target ->
                        val label =
                            when (target.targetType) {
                                PlanTargetType.PLANT -> plantsById[target.targetId]?.canonicalName ?: "Plant"
                                PlanTargetType.CULTIVAR -> target.notes?.takeIf { it.isNotBlank() } ?: target.targetId
                                PlanTargetType.GROWING_SPACE -> spacesById[target.targetId]?.name ?: "Space"
                                else -> target.targetId
                            }
                        PlanTargetUi(target = target, label = label)
                    }
                val dueDate = plan.plannedEnd?.date ?: plan.plannedStart?.date
                val isOpenStatus =
                    plan.status in
                        setOf(
                            PlanningStatus.PLANNED,
                            PlanningStatus.SCHEDULED,
                            PlanningStatus.IN_PROGRESS,
                            PlanningStatus.PARTIALLY_COMPLETED,
                        )
                val isOverdue = isOpenStatus && dueDate != null && dueDate < today
                PlanItemUi(plan = plan, targets = targetUis, isOverdue = isOverdue)
            }.sortedWith(
                compareByDescending<PlanItemUi> { it.isOverdue }
                    .thenByDescending { it.plan.updatedAt },
            )
    }

    @Suppress("LongParameterList")
    suspend fun createPlanFromRecommendation(
        gardenId: String,
        spaceId: String,
        spaces: List<GrowingSpace>,
        targetMonth: Int?,
        evaluation: PlantRecommendationEvaluation,
        selectedCultivar: Cultivar?,
        decisionType: UserDecisionType,
        reason: String?,
        persistRecommendationAssessment: PersistRecommendationAssessment,
        createPlan: CreatePlan,
        addPlanTarget: AddPlanTarget,
        createUserDecision: CreateUserDecision,
        clock: Clock,
        ruleVersion: String = RECOMMENDATION_RULE_VERSION,
        knowledgeVersion: String = PLANT_KNOWLEDGE_VERSION,
    ): String {
        val recId = persistRecommendationAssessment(gardenId, spaceId, evaluation, ruleVersion, knowledgeVersion)
        val spaceName = spaces.firstOrNull { it.id == spaceId }?.name.orEmpty()
        val cropLabel =
            if (selectedCultivar != null) {
                "${evaluation.plant.canonicalName} (${selectedCultivar.name})"
            } else {
                evaluation.plant.canonicalName
            }
        val timingPrefix = targetMonth?.let { " for ${SeasonResolver.monthName(it)}" }.orEmpty()
        val noteText =
            if (reason != null) {
                "Grow $cropLabel in $spaceName$timingPrefix (override: $reason)"
            } else {
                "Grow $cropLabel in $spaceName$timingPrefix"
            }
        val planId =
            createPlan(
                NewPlan(
                    gardenId = gardenId,
                    planType = ActivityType.PLANTING,
                    status = PlanningStatus.PLANNED,
                    priority = PlanningPriority.NORMAL,
                    notes = noteText,
                ),
            )
        addPlanTarget(planId, PlanTargetType.PLANT, evaluation.plant.id, evaluation.plant.canonicalName)
        if (selectedCultivar != null) {
            addPlanTarget(planId, PlanTargetType.CULTIVAR, selectedCultivar.id, selectedCultivar.name)
        }
        addPlanTarget(planId, PlanTargetType.GROWING_SPACE, spaceId, spaceName)
        createUserDecision(
            NewUserDecision(
                gardenId = gardenId,
                decisionType = decisionType,
                decidedAt = clock.nowMillis(),
                recommendationId = recId,
                planId = planId,
                reason = reason,
            ),
        )
        return cropLabel
    }

    @Suppress("LongParameterList")
    suspend fun applyPlanActivityCompletion(
        planItem: PlanItemUi,
        result: QuickLogSavedResult,
        plantInstanceRepository: PlantInstanceRepository,
        completePlanTarget: CompletePlanTarget,
        completePlanOccurrence: CompletePlanOccurrence,
        updatePlanStatus: UpdatePlanStatus,
        zoneId: ZoneId = ZoneOffset.UTC,
    ): PlanActivityCompletionUndo? {
        val targets = planItem.targets.map { it.target }
        val loggedPlantId = result.plantInstanceId?.let { plantInstanceRepository.getPlantInstance(it)?.plantId }
        val matched = targets.filter { isTargetMatchedByActivity(it, result, loggedPlantId) }
        matched.forEach { target ->
            completePlanTarget(planItem.plan.id, target.targetType, target.targetId)
        }
        val remaining = targets.count { it !in matched && it.completedAt == null }
        val spawnedNextPlanId =
            when {
                targets.isEmpty() || remaining == 0 -> completePlanOccurrence(planItem.plan.id, targets, zoneId = zoneId)
                matched.isNotEmpty() -> {
                    updatePlanStatus(planItem.plan.id, PlanningStatus.PARTIALLY_COMPLETED)
                    null
                }
                else -> null
            }
        return if (matched.isNotEmpty() || targets.isEmpty()) {
            PlanActivityCompletionUndo(
                planId = planItem.plan.id,
                previousStatus = planItem.plan.status,
                completedTargets = matched,
                spawnedNextPlanId = spawnedNextPlanId,
            )
        } else {
            null
        }
    }

    private const val MAX_AMENDMENT_HINTS = 3

    @Suppress("LongParameterList")
    suspend fun recordStandaloneDecision(
        gardenId: String,
        spaceId: String,
        evaluation: PlantRecommendationEvaluation,
        decisionType: UserDecisionType,
        persistRecommendationAssessment: PersistRecommendationAssessment,
        createUserDecision: CreateUserDecision,
        clock: Clock,
        ruleVersion: String?,
        knowledgeVersion: String?,
    ) {
        val recId =
            if (ruleVersion != null && knowledgeVersion != null) {
                persistRecommendationAssessment(gardenId, spaceId, evaluation, ruleVersion, knowledgeVersion)
            } else {
                persistRecommendationAssessment(gardenId, spaceId, evaluation)
            }
        createUserDecision(
            NewUserDecision(
                gardenId = gardenId,
                decisionType = decisionType,
                decidedAt = clock.nowMillis(),
                recommendationId = recId,
                planId = null,
                reason = null,
            ),
        )
    }

    suspend fun createRestOrAmendPlan(
        gardenId: String,
        report: com.mytuin.gardenplanner.domain.recommendations.SpaceEvaluationReport,
        createPlan: CreatePlan,
        addPlanTarget: AddPlanTarget,
    ) {
        val suggestions =
            report.evaluations
                .flatMap { it.conditionsRequired }
                .map { it.title }
                .distinct()
                .take(MAX_AMENDMENT_HINTS)
        val blockers = report.topBlockingReasons.take(MAX_AMENDMENT_HINTS)
        val summaryParts =
            buildList {
                add("Rest / amend ${report.space.name}")
                if (blockers.isNotEmpty()) add("Address: ${blockers.joinToString("; ")}")
                if (suggestions.isNotEmpty()) {
                    add("Actions: ${suggestions.joinToString(", ")}")
                } else {
                    add("Top-dress organic compost, check drainage, or rest bed under mulch/cover crop.")
                }
            }
        val planId =
            createPlan(
                NewPlan(
                    gardenId = gardenId,
                    planType = ActivityType.SOIL_WORK,
                    status = PlanningStatus.PLANNED,
                    priority = PlanningPriority.NORMAL,
                    notes = summaryParts.joinToString(". "),
                ),
            )
        addPlanTarget(planId, PlanTargetType.GROWING_SPACE, report.space.id, report.space.name)
    }

    @Suppress("LongParameterList")
    suspend fun createCustomPlan(
        gardenId: String,
        planType: ActivityType,
        notes: String,
        targetSpaceIds: List<String>,
        targetPlantIds: List<String>,
        priority: PlanningPriority,
        plannedStart: com.mytuin.gardenplanner.domain.model.garden.KnownDate?,
        recurrence: com.mytuin.gardenplanner.domain.vocabulary.PlanRecurrence?,
        createPlan: CreatePlan,
        addPlanTarget: AddPlanTarget,
    ) {
        val cleanNotes = notes.trim().ifEmpty { null }
        val planId =
            createPlan(
                NewPlan(
                    gardenId = gardenId,
                    planType = planType,
                    status = PlanningStatus.PLANNED,
                    plannedStart = plannedStart,
                    priority = priority,
                    notes = cleanNotes,
                    recurrence = recurrence,
                ),
            )
        targetSpaceIds.distinct().forEach { spaceId ->
            addPlanTarget(planId, PlanTargetType.GROWING_SPACE, spaceId, null)
        }
        targetPlantIds.distinct().forEach { plantId ->
            addPlanTarget(planId, PlanTargetType.PLANT, plantId, null)
        }
    }

    @Suppress("LongParameterList")
    suspend fun completeSingleTarget(
        planItem: PlanItemUi,
        target: PlanTarget,
        completePlanTarget: CompletePlanTarget,
        completePlanOccurrence: CompletePlanOccurrence,
        updatePlanStatus: UpdatePlanStatus,
        zoneId: ZoneId = ZoneOffset.UTC,
    ) {
        completePlanTarget(planItem.plan.id, target.targetType, target.targetId)
        val remaining = planItem.targets.count { it.target != target && it.target.completedAt == null }
        if (remaining == 0) {
            completePlanOccurrence(planItem.plan.id, planItem.targets.map { it.target }, zoneId = zoneId)
        } else {
            updatePlanStatus(planItem.plan.id, PlanningStatus.PARTIALLY_COMPLETED)
        }
    }

    private fun isTargetMatchedByActivity(
        target: PlanTarget,
        result: QuickLogSavedResult,
        loggedPlantId: String?,
    ): Boolean {
        if (target.completedAt != null) return false
        return when (target.targetType) {
            PlanTargetType.GROWING_SPACE -> result.spaceId != null && target.targetId == result.spaceId
            PlanTargetType.PLANT_INSTANCE -> result.plantInstanceId != null && target.targetId == result.plantInstanceId
            PlanTargetType.PLANT -> loggedPlantId != null && target.targetId == loggedPlantId
            else -> false
        }
    }

    suspend fun undoPlanCompletion(
        undoData: PlanActivityCompletionUndo,
        uncompletePlanTarget: com.mytuin.gardenplanner.domain.usecases.plan.UncompletePlanTarget,
        updatePlanStatus: UpdatePlanStatus,
        archivePlan: com.mytuin.gardenplanner.domain.usecases.plan.ArchivePlan,
    ) {
        undoData.completedTargets.forEach { target ->
            uncompletePlanTarget(undoData.planId, target.targetType, target.targetId)
        }
        updatePlanStatus(undoData.planId, undoData.previousStatus)
        undoData.spawnedNextPlanId?.let { archivePlan(it) }
    }
}
