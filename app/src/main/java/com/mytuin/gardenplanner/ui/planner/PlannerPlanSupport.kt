package com.mytuin.gardenplanner.ui.planner

import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.NewPlan
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlanTarget
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.recommendation.NewUserDecision
import com.mytuin.gardenplanner.domain.recommendations.PLANT_KNOWLEDGE_VERSION
import com.mytuin.gardenplanner.domain.recommendations.PlantRecommendationEvaluation
import com.mytuin.gardenplanner.domain.recommendations.RECOMMENDATION_RULE_VERSION
import com.mytuin.gardenplanner.domain.repository.PlanRepository
import com.mytuin.gardenplanner.domain.repository.PlantInstanceRepository
import com.mytuin.gardenplanner.domain.rules.SeasonResolver
import kotlinx.coroutines.flow.first
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.usecases.plan.AddPlanTarget
import com.mytuin.gardenplanner.domain.usecases.plan.CompletePlanOccurrence
import com.mytuin.gardenplanner.domain.usecases.plan.CompletePlanTarget
import com.mytuin.gardenplanner.domain.usecases.plan.CreatePlan
import com.mytuin.gardenplanner.domain.usecases.plan.UncompletePlanTarget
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
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

internal data class PlanActivityCompletionUndo(
    val planId: String,
    val previousStatus: PlanningStatus,
    val completedTargets: List<PlanTarget>,
    val spawnedNextPlanId: String?,
)

internal object PlannerPlanSupport {
    private val OPEN_OVERDUE_STATUSES =
        setOf(
            PlanningStatus.PLANNED,
            PlanningStatus.SCHEDULED,
            PlanningStatus.IN_PROGRESS,
            PlanningStatus.PARTIALLY_COMPLETED,
        )

    @Suppress("LongParameterList")
    fun buildPlanItems(
        plansWithTargets: List<Pair<Plan, List<PlanTarget>>>,
        spaces: List<GrowingSpace>,
        plants: List<Plant>,
        nowMillis: Long,
        zoneId: ZoneId = ZoneOffset.UTC,
        cultivars: List<Cultivar> = emptyList(),
        plantInstances: List<PlantInstance> = emptyList(),
        areas: List<Area> = emptyList(),
        spatialObjects: List<SpatialObject> = emptyList(),
    ): List<PlanItemUi> {
        val spacesById = spaces.associateBy { it.id }
        val plantsById = plants.associateBy { it.id }
        val cultivarsById = cultivars.associateBy { it.id }
        val instancesById = plantInstances.associateBy { it.id }
        val areasById = areas.associateBy { it.id }
        val spatialObjectsById = spatialObjects.associateBy { it.id }
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        return plansWithTargets
            .map { (plan, targets) ->
                val targetUis =
                    targets.map { target ->
                        resolveTargetUi(
                            target = target,
                            spacesById = spacesById,
                            plantsById = plantsById,
                            cultivarsById = cultivarsById,
                            instancesById = instancesById,
                            areasById = areasById,
                            spatialObjectsById = spatialObjectsById,
                        )
                    }
                val dueDate = plan.plannedEnd?.date ?: plan.plannedStart?.date
                val isOverdue = plan.status in OPEN_OVERDUE_STATUSES && dueDate != null && dueDate < today
                PlanItemUi(plan = plan, targets = targetUis, isOverdue = isOverdue)
            }.sortedWith(
                compareByDescending<PlanItemUi> { it.isOverdue }
                    .thenByDescending { it.plan.updatedAt },
            )
    }

    @Suppress("LongParameterList")
    private fun resolveTargetUi(
        target: PlanTarget,
        spacesById: Map<String, GrowingSpace>,
        plantsById: Map<String, Plant>,
        cultivarsById: Map<String, Cultivar>,
        instancesById: Map<String, PlantInstance>,
        areasById: Map<String, Area>,
        spatialObjectsById: Map<String, SpatialObject>,
    ): PlanTargetUi {
        val resolved =
            resolvedTargetLabel(
                target = target,
                spacesById = spacesById,
                plantsById = plantsById,
                cultivarsById = cultivarsById,
                instancesById = instancesById,
                areasById = areasById,
                spatialObjectsById = spatialObjectsById,
            ) ?: target.notes?.takeIf { it.isNotBlank() }
        return PlanTargetUi(
            target = target,
            label = resolved ?: fallbackTargetLabel(target),
            isFallbackLabel = resolved == null,
        )
    }

    @Suppress("LongParameterList")
    private fun resolvedTargetLabel(
        target: PlanTarget,
        spacesById: Map<String, GrowingSpace>,
        plantsById: Map<String, Plant>,
        cultivarsById: Map<String, Cultivar>,
        instancesById: Map<String, PlantInstance>,
        areasById: Map<String, Area>,
        spatialObjectsById: Map<String, SpatialObject>,
    ): String? =
        when (target.targetType) {
            PlanTargetType.PLANT -> plantsById[target.targetId]?.canonicalName
            PlanTargetType.CULTIVAR -> cultivarsById[target.targetId]?.name
            PlanTargetType.GROWING_SPACE -> spacesById[target.targetId]?.name
            PlanTargetType.PLANT_INSTANCE -> resolvePlantInstanceLabel(instancesById[target.targetId], plantsById)
            PlanTargetType.AREA -> areasById[target.targetId]?.name
            PlanTargetType.SPATIAL_OBJECT -> spatialObjectsById[target.targetId]?.name
        }

    private fun resolvePlantInstanceLabel(
        instance: PlantInstance?,
        plantsById: Map<String, Plant>,
    ): String? {
        if (instance == null) return null
        val customName = instance.name
        if (!customName.isNullOrBlank()) return customName
        return plantsById[instance.plantId]?.canonicalName
    }

    private fun fallbackTargetLabel(target: PlanTarget): String =
        when (target.targetType) {
            PlanTargetType.PLANT -> "Plant"
            PlanTargetType.CULTIVAR -> target.targetId
            PlanTargetType.GROWING_SPACE -> "Space"
            PlanTargetType.PLANT_INSTANCE -> "Planting"
            PlanTargetType.AREA -> "Area"
            PlanTargetType.SPATIAL_OBJECT -> "Feature"
        }

    fun resolvePlannedStartForMonth(
        targetMonth: Int?,
        nowMillis: Long,
        zoneId: ZoneId,
    ): KnownDate? {
        if (targetMonth == null) return null
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val year = if (targetMonth < today.monthValue) today.year + 1 else today.year
        val targetDate =
            if (targetMonth == today.monthValue) {
                today
            } else {
                LocalDate.of(year, targetMonth, 1)
            }
        return KnownDate(date = targetDate)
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
        zoneId: ZoneId = ZoneOffset.UTC,
        ruleVersion: String = RECOMMENDATION_RULE_VERSION,
        knowledgeVersion: String = PLANT_KNOWLEDGE_VERSION,
        noteOverride: String? = null,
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
            noteOverride?.takeIf { it.isNotBlank() }
                ?: if (reason != null) {
                    "Grow $cropLabel in $spaceName$timingPrefix (override: $reason)"
                } else {
                    "Grow $cropLabel in $spaceName$timingPrefix"
                }
        val plannedStart = resolvePlannedStartForMonth(targetMonth, clock.nowMillis(), zoneId)
        val planId =
            createPlan(
                NewPlan(
                    gardenId = gardenId,
                    planType = ActivityType.PLANTING,
                    status = PlanningStatus.PLANNED,
                    plannedStart = plannedStart,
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
        planRepository: PlanRepository? = null,
        zoneId: ZoneId = ZoneOffset.UTC,
    ): PlanActivityCompletionUndo? {
        val freshPlan = planRepository?.getPlan(planItem.plan.id) ?: planItem.plan
        val targets = planRepository?.observeTargetsForPlan(planItem.plan.id)?.first() ?: planItem.targets.map { it.target }
        val loggedPlantId = result.plantInstanceId?.let { plantInstanceRepository.getPlantInstance(it)?.plantId }
        val matched = targets.filter { isTargetMatchedByActivity(it, result, loggedPlantId) }
        matched.forEach { target ->
            completePlanTarget(freshPlan.id, target.targetType, target.targetId)
        }
        val remaining = targets.count { it !in matched && it.completedAt == null }
        val spawnedNextPlanId =
            when {
                targets.isEmpty() || remaining == 0 -> completePlanOccurrence(freshPlan.id, targets, zoneId = zoneId)
                matched.isNotEmpty() -> {
                    updatePlanStatus(freshPlan.id, PlanningStatus.PARTIALLY_COMPLETED)
                    null
                }
                else -> null
            }
        return if (matched.isNotEmpty() || targets.isEmpty()) {
            PlanActivityCompletionUndo(
                planId = freshPlan.id,
                previousStatus = freshPlan.status,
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
        noteOverride: String? = null,
    ) {
        val noteText =
            noteOverride?.takeIf { it.isNotBlank() } ?: run {
                val suggestions =
                    report.evaluations
                        .flatMap { it.conditionsRequired }
                        .map { it.title }
                        .distinct()
                        .take(MAX_AMENDMENT_HINTS)
                val blockers = report.topBlockingReasons.take(MAX_AMENDMENT_HINTS)
                buildList {
                    add("Rest / amend ${report.space.name}")
                    if (blockers.isNotEmpty()) add("Address: ${blockers.joinToString("; ")}")
                    if (suggestions.isNotEmpty()) {
                        add("Actions: ${suggestions.joinToString(", ")}")
                    } else {
                        add("Top-dress organic compost, check drainage, or rest bed under mulch/cover crop.")
                    }
                }.joinToString(". ")
            }
        val planId =
            createPlan(
                NewPlan(
                    gardenId = gardenId,
                    planType = ActivityType.SOIL_WORK,
                    status = PlanningStatus.PLANNED,
                    priority = PlanningPriority.NORMAL,
                    notes = noteText,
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
        recurrenceIntervalDays: Int? = null,
        recurrenceDaysOfWeek: Int? = null,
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
                    recurrenceIntervalDays = recurrenceIntervalDays,
                    recurrenceDaysOfWeek = recurrenceDaysOfWeek,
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
        planRepository: PlanRepository? = null,
        zoneId: ZoneId = ZoneOffset.UTC,
    ) {
        val freshTargets = planRepository?.observeTargetsForPlan(planItem.plan.id)?.first() ?: planItem.targets.map { it.target }
        completePlanTarget(planItem.plan.id, target.targetType, target.targetId)
        val remaining =
            freshTargets.count {
                !(it.targetType == target.targetType && it.targetId == target.targetId) && it.completedAt == null
            }
        if (remaining == 0) {
            completePlanOccurrence(planItem.plan.id, freshTargets, zoneId = zoneId)
        } else {
            updatePlanStatus(planItem.plan.id, PlanningStatus.PARTIALLY_COMPLETED)
        }
    }

    @Suppress("LongParameterList")
    suspend fun toggleTargetCompletion(
        plan: Plan,
        allTargets: List<PlanTarget>,
        target: PlanTarget,
        completePlanTarget: CompletePlanTarget,
        uncompletePlanTarget: UncompletePlanTarget,
        completePlanOccurrence: CompletePlanOccurrence,
        updatePlanStatus: UpdatePlanStatus,
        planRepository: PlanRepository? = null,
        zoneId: ZoneId = ZoneOffset.UTC,
    ) {
        val freshPlan = planRepository?.getPlan(plan.id) ?: plan
        val freshTargets = planRepository?.observeTargetsForPlan(plan.id)?.first() ?: allTargets
        val freshTarget =
            freshTargets.firstOrNull {
                it.targetType == target.targetType && it.targetId == target.targetId
            } ?: target
        val matchesTarget = { item: PlanTarget ->
            item.targetType == target.targetType && item.targetId == target.targetId
        }
        if (freshTarget.completedAt == null) {
            completePlanTarget(freshPlan.id, target.targetType, target.targetId)
            val remaining = freshTargets.count { !matchesTarget(it) && it.completedAt == null }
            if (remaining == 0) {
                completePlanOccurrence(freshPlan.id, freshTargets, zoneId = zoneId)
            } else if (freshPlan.status != PlanningStatus.PARTIALLY_COMPLETED) {
                updatePlanStatus(freshPlan.id, PlanningStatus.PARTIALLY_COMPLETED)
            }
        } else {
            uncompletePlanTarget(freshPlan.id, target.targetType, target.targetId)
            val otherCompletedCount = freshTargets.count { !matchesTarget(it) && it.completedAt != null }
            val nextStatus =
                if (otherCompletedCount > 0) {
                    PlanningStatus.PARTIALLY_COMPLETED
                } else {
                    PlanningStatus.PLANNED
                }
            if (freshPlan.status == PlanningStatus.COMPLETED || freshPlan.status == PlanningStatus.PARTIALLY_COMPLETED) {
                updatePlanStatus(freshPlan.id, nextStatus)
            }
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
