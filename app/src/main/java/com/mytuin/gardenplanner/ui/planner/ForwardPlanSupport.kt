package com.mytuin.gardenplanner.ui.planner

import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.recommendations.PLANT_KNOWLEDGE_VERSION
import com.mytuin.gardenplanner.domain.recommendations.PlantRecommendationEvaluation
import com.mytuin.gardenplanner.domain.recommendations.PreferenceEffectType
import com.mytuin.gardenplanner.domain.recommendations.RECOMMENDATION_RULE_VERSION
import com.mytuin.gardenplanner.domain.usecases.recommendation.EvaluateSpaceRecommendations
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

internal object ForwardPlanSupport {
    private const val MONTHS_IN_YEAR = 12
    private const val MAX_CROPS_PER_MONTH = 3
    private const val MAX_CONCURRENT_SPACE_EVALUATIONS = 3

    private val ACTIVE_LIFECYCLES =
        setOf(
            PlantInstanceLifecycle.PLANTED,
            PlantInstanceLifecycle.ESTABLISHED,
            PlantInstanceLifecycle.DORMANT,
        )

    fun upcomingMonths(
        currentMonth: Int,
        horizonMonths: Int,
    ): List<Int> =
        (1..horizonMonths).map { offset ->
            ((currentMonth - 1 + offset) % MONTHS_IN_YEAR) + 1
        }

    @Suppress("LongParameterList")
    suspend fun buildForecasts(
        gardenId: String,
        spaces: List<GrowingSpace>,
        plantInstances: List<PlantInstance>,
        plans: List<PlanItemUi>,
        currentMonth: Int,
        horizonMonths: Int,
        evaluateSpaceRecommendations: EvaluateSpaceRecommendations,
    ): List<ForwardSpaceForecast> =
        coroutineScope {
            val months = upcomingMonths(currentMonth, horizonMonths)
            val activeInstances = plantInstances.filter { it.status == RecordStatus.ACTIVE }
            val plannedBySpaceId = countOpenPlansBySpace(plans)
            val semaphore = Semaphore(MAX_CONCURRENT_SPACE_EVALUATIONS)
            spaces
                .map { space ->
                    async {
                        semaphore.withPermit {
                            val (activeCount, plannedCount, isUnplanned) =
                                countSpaceOccupancy(space.id, activeInstances, plannedBySpaceId)
                        var capacitySummary: com.mytuin.gardenplanner.domain.garden.BedCapacitySummary? = null
                        var ruleVersion = RECOMMENDATION_RULE_VERSION
                        var knowledgeVersion = PLANT_KNOWLEDGE_VERSION
                        val slices =
                            months.mapIndexed { index, month ->
                                val report = evaluateSpaceRecommendations(gardenId, space.id, month)
                                if (index == 0 && report != null) {
                                    capacitySummary = report.bedCapacitySummary
                                    ruleVersion = report.ruleVersion
                                    knowledgeVersion = report.knowledgeVersion
                                }
                                val top = selectTopEvaluations(report?.evaluations.orEmpty())
                                ForwardMonthSlice(month = month, topEvaluations = top)
                            }
                            ForwardSpaceForecast(
                                space = space,
                                activePlantCount = activeCount,
                                plannedCount = plannedCount,
                                isUnplanned = isUnplanned,
                                monthSlices = slices,
                                bedCapacity = capacitySummary,
                                ruleVersion = ruleVersion,
                                knowledgeVersion = knowledgeVersion,
                            )
                        }
                    }
                }.awaitAll()
                .sortedWith(
                    compareByDescending<ForwardSpaceForecast> { it.isUnplanned }
                        .thenBy { it.space.name.lowercase() },
                )
        }

    fun reconcileCounts(
        forecasts: List<ForwardSpaceForecast>,
        plantInstances: List<PlantInstance>,
        plans: List<PlanItemUi>,
    ): List<ForwardSpaceForecast> {
        if (forecasts.isEmpty()) return forecasts
        val activeInstances = plantInstances.filter { it.status == RecordStatus.ACTIVE }
        val plannedBySpaceId = countOpenPlansBySpace(plans)
        return forecasts
            .map { forecast ->
                val (activeCount, plannedCount, isUnplanned) =
                    countSpaceOccupancy(forecast.space.id, activeInstances, plannedBySpaceId)
                forecast.copy(
                    activePlantCount = activeCount,
                    plannedCount = plannedCount,
                    isUnplanned = isUnplanned,
                )
            }.sortedWith(
                compareByDescending<ForwardSpaceForecast> { it.isUnplanned }
                    .thenBy { it.space.name.lowercase() },
            )
    }

    private fun countSpaceOccupancy(
        spaceId: String,
        activeInstances: List<PlantInstance>,
        plannedBySpaceId: Map<String, Int>,
    ): Triple<Int, Int, Boolean> {
        val activeCount =
            activeInstances.count {
                it.growingSpaceId == spaceId && it.lifecycle in ACTIVE_LIFECYCLES
            }
        val plannedInstanceCount =
            activeInstances.count {
                it.growingSpaceId == spaceId && (it.lifecycle == PlantInstanceLifecycle.PLANNED || it.lifecycle == null)
            }
        val plannedCount = plannedInstanceCount + (plannedBySpaceId[spaceId] ?: 0)
        val isUnplanned = activeCount == 0 && plannedCount == 0
        return Triple(activeCount, plannedCount, isUnplanned)
    }

    private fun countOpenPlansBySpace(plans: List<PlanItemUi>): Map<String, Int> {
        val counts = mutableMapOf<String, Int>()
        plans
            .filter { it.plan.status in OPEN_PLAN_CARD_STATUSES && it.plan.recordStatus == RecordStatus.ACTIVE }
            .forEach { item ->
                item.targets
                    .asSequence()
                    .filter { it.target.targetType == PlanTargetType.GROWING_SPACE }
                    .map { it.target.targetId }
                    .distinct()
                    .forEach { spaceId ->
                        counts[spaceId] = (counts[spaceId] ?: 0) + 1
                    }
            }
        return counts
    }

    private fun selectTopEvaluations(evaluations: List<PlantRecommendationEvaluation>): List<PlantRecommendationEvaluation> {
        val nonAvoid = evaluations.filter { it.preferenceEffect != PreferenceEffectType.SUPPRESSED_AVOID }
        val preferred =
            nonAvoid.filter {
                it.status == RecommendationStatus.RECOMMENDED || it.status == RecommendationStatus.CONDITIONAL
            }
        val pool =
            if (preferred.isNotEmpty()) {
                preferred
            } else {
                nonAvoid.filter { it.status == RecommendationStatus.POSSIBLE }
            }
        return pool.take(MAX_CROPS_PER_MONTH)
    }
}
