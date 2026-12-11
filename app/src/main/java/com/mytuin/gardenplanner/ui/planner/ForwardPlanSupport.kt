package com.mytuin.gardenplanner.ui.planner

import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.recommendations.PlantRecommendationEvaluation
import com.mytuin.gardenplanner.domain.recommendations.PreferenceEffectType
import com.mytuin.gardenplanner.domain.usecases.recommendation.EvaluateSpaceRecommendations
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

internal object ForwardPlanSupport {
    private const val MONTHS_IN_YEAR = 12
    private const val MAX_CROPS_PER_MONTH = 3

    private val ACTIVE_LIFECYCLES =
        setOf(
            PlantInstanceLifecycle.PLANTED,
            PlantInstanceLifecycle.ESTABLISHED,
            PlantInstanceLifecycle.DORMANT,
        )

    private val OPEN_PLAN_STATUSES =
        setOf(
            PlanningStatus.IDEA,
            PlanningStatus.PLANNED,
            PlanningStatus.SCHEDULED,
            PlanningStatus.IN_PROGRESS,
            PlanningStatus.PARTIALLY_COMPLETED,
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
            val plannedBySpaceId = countOpenPlansBySpace(plans)
            spaces
                .map { space ->
                    async {
                        val activeCount =
                            plantInstances.count {
                                it.growingSpaceId == space.id && it.lifecycle in ACTIVE_LIFECYCLES
                            }
                        val plannedInstanceCount =
                            plantInstances.count {
                                it.growingSpaceId == space.id && it.lifecycle == PlantInstanceLifecycle.PLANNED
                            }
                        val plannedCount = plannedInstanceCount + (plannedBySpaceId[space.id] ?: 0)
                        var capacitySummary: com.mytuin.gardenplanner.domain.garden.BedCapacitySummary? = null
                        val slices =
                            months.mapIndexed { index, month ->
                                val report = evaluateSpaceRecommendations(gardenId, space.id, month)
                                if (index == 0) {
                                    capacitySummary = report?.bedCapacitySummary
                                }
                                val top = selectTopEvaluations(report?.evaluations.orEmpty())
                                ForwardMonthSlice(month = month, topEvaluations = top)
                            }
                        ForwardSpaceForecast(
                            space = space,
                            activePlantCount = activeCount,
                            plannedCount = plannedCount,
                            isUnplanned = activeCount == 0 && plannedCount == 0,
                            monthSlices = slices,
                            bedCapacity = capacitySummary,
                        )
                    }
                }.awaitAll()
                .sortedWith(
                    compareByDescending<ForwardSpaceForecast> { it.isUnplanned }
                        .thenBy { it.space.name.lowercase() },
                )
        }

    private fun countOpenPlansBySpace(plans: List<PlanItemUi>): Map<String, Int> {
        val counts = mutableMapOf<String, Int>()
        plans
            .filter { it.plan.status in OPEN_PLAN_STATUSES }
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
