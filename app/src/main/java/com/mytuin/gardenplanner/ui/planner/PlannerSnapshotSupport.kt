package com.mytuin.gardenplanner.ui.planner

import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlanTarget
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.isCatalogVisible
import com.mytuin.gardenplanner.domain.recommendations.PersonalFinding
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.repository.PlanRepository
import com.mytuin.gardenplanner.domain.repository.PlantInstanceRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.rules.SeasonResolver
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.recommendation.DecisionHistoryEntry
import com.mytuin.gardenplanner.domain.usecases.recommendation.EvaluateSpaceRecommendations
import com.mytuin.gardenplanner.domain.usecases.recommendation.ObserveGardenFindings
import com.mytuin.gardenplanner.domain.usecases.recommendation.ObserveRecommendationHistory
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

internal data class PlannerEvaluationKey(
    val gardenId: String,
    val spaceId: String,
    val targetMonth: Int?,
    val triggerTick: Long,
)

internal data class PlannerForwardKey(
    val gardenId: String,
    val currentMonth: Int,
    val horizonMonths: Int,
    val spaceIds: List<String>,
    val triggerTick: Long,
)

internal data class PlannerSnapshot(
    val garden: Garden?,
    val plants: List<Plant>,
    val spaces: List<GrowingSpace>,
    val plantInstances: List<PlantInstance>,
    val plansWithTargets: List<Pair<Plan, List<PlanTarget>>>,
    val evaluationTriggerTick: Long = 0L,
    val findings: List<PersonalFinding> = emptyList(),
    val pastDecisions: List<DecisionHistoryEntry> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
internal object PlannerSnapshotSupport {
    @Suppress("LongParameterList")
    fun observePlannerSnapshots(
        observeActiveGarden: ObserveActiveGarden,
        plantRepository: PlantRepository,
        growingSpaceRepository: GrowingSpaceRepository,
        plantInstanceRepository: PlantInstanceRepository,
        planRepository: PlanRepository,
        evaluateSpaceRecommendations: EvaluateSpaceRecommendations,
        observeGardenFindings: ObserveGardenFindings,
        observeRecommendationHistory: ObserveRecommendationHistory,
    ): Flow<PlannerSnapshot> {
        val plantsFlow =
            plantRepository.observePlants().map { list ->
                list.filter { it.status == RecordStatus.ACTIVE && it.isCatalogVisible() }
            }
        return combine(plantsFlow, observeActiveGarden()) { plants, garden -> plants to garden }
            .flatMapLatest { (plants, garden) ->
                if (garden == null) {
                    flowOf(PlannerSnapshot(null, plants, emptyList(), emptyList(), emptyList(), 0L))
                } else {
                    val coreFlow =
                        combine(
                            growingSpaceRepository.observeGrowingSpacesInGarden(garden.id),
                            plantInstanceRepository.observePlantInstancesInGarden(garden.id),
                            observePlansWithTargets(planRepository, garden.id),
                            evaluateSpaceRecommendations.observeSpaceEvaluationTriggers(garden.id),
                        ) { spaces, instances, plansWithTargets, triggerTick ->
                            PlannerSnapshot(garden, plants, spaces, instances, plansWithTargets, triggerTick)
                        }
                    combine(
                        coreFlow,
                        observeGardenFindings.observeFindingsInGarden(garden.id),
                        observeRecommendationHistory.observeDecisionsInGarden(garden.id),
                    ) { core, findings, decisions ->
                        core.copy(findings = findings, pastDecisions = decisions)
                    }
                }
            }
    }

    fun clearedState(
        current: PlannerUiState,
        plants: List<Plant>,
        nowMillis: Long,
    ): PlannerUiState {
        val utcToday = Instant.ofEpochMilli(nowMillis).atZone(ZoneOffset.UTC).toLocalDate()
        return current.copy(
            isLoading = false,
            garden = null,
            gardenToday = utcToday,
            availablePlants = plants,
            growingSpaces = emptyList(),
            selectedSpaceId = null,
            plans = emptyList(),
            evaluationReport = null,
            forwardSpaceForecasts = emptyList(),
            gardenFindings = emptyList(),
            pastDecisions = emptyList(),
            inspectedSnapshot = null,
        )
    }

    fun readyState(
        current: PlannerUiState,
        garden: Garden,
        snapshot: PlannerSnapshot,
        initialSpaceId: String?,
        nowMillis: Long,
    ): PlannerUiState {
        val activeSpaces = snapshot.spaces.filter { it.status == RecordStatus.ACTIVE }
        val spaceChangedGarden = current.garden?.id != garden.id
        val chosenSpaceId =
            resolveSelectedSpaceId(
                currentId = if (spaceChangedGarden) null else current.selectedSpaceId,
                initialId = initialSpaceId,
                activeSpaces = activeSpaces,
            )
        val zoneId = garden.resolvedZoneId()
        val planItems =
            PlannerPlanSupport.buildPlanItems(
                plansWithTargets = snapshot.plansWithTargets,
                spaces = activeSpaces,
                plants = snapshot.plants,
                nowMillis = nowMillis,
                zoneId = zoneId,
            )
        return current.copy(
            isLoading = false,
            garden = garden,
            currentMonth = SeasonResolver.currentMonth(nowMillis, zoneId),
            gardenToday = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate(),
            availablePlants = snapshot.plants,
            growingSpaces = activeSpaces,
            selectedSpaceId = chosenSpaceId,
            plans = planItems,
            gardenFindings = snapshot.findings,
            pastDecisions = snapshot.pastDecisions,
            compareCandidateIds = if (spaceChangedGarden) emptyList() else current.compareCandidateIds,
            showCompareSheet = if (spaceChangedGarden) false else current.showCompareSheet,
        )
    }

    private fun resolveSelectedSpaceId(
        currentId: String?,
        initialId: String?,
        activeSpaces: List<GrowingSpace>,
    ): String? =
        when {
            currentId != null && activeSpaces.any { it.id == currentId } -> currentId
            initialId != null && activeSpaces.any { it.id == initialId } -> initialId
            else -> activeSpaces.firstOrNull()?.id
        }

    private fun observePlansWithTargets(
        planRepository: PlanRepository,
        gardenId: String,
    ): Flow<List<Pair<Plan, List<PlanTarget>>>> =
        planRepository.observePlansInGarden(gardenId).flatMapLatest { plans ->
            if (plans.isEmpty()) {
                flowOf(emptyList())
            } else {
                combine(
                    plans.map { plan ->
                        planRepository.observeTargetsForPlan(plan.id).map { targets -> plan to targets }
                    },
                ) { pairs -> pairs.toList() }
            }
        }
}
