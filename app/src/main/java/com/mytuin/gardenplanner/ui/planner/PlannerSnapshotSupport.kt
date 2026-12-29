package com.mytuin.gardenplanner.ui.planner

import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlanTarget
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.isCatalogVisible
import com.mytuin.gardenplanner.domain.recommendations.PersonalFinding
import com.mytuin.gardenplanner.domain.repository.AreaRepository
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.repository.PlanRepository
import com.mytuin.gardenplanner.domain.repository.PlantInstanceRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.repository.SpatialObjectRepository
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
    val availablePlants: List<Plant>,
    val allPlants: List<Plant>,
    val cultivars: List<Cultivar>,
    val spaces: List<GrowingSpace>,
    val plantInstances: List<PlantInstance>,
    val areas: List<Area>,
    val spatialObjects: List<SpatialObject>,
    val plansWithTargets: List<Pair<Plan, List<PlanTarget>>>,
    val evaluationTriggerTick: Long = 0L,
    val findings: List<PersonalFinding> = emptyList(),
    val pastDecisions: List<DecisionHistoryEntry> = emptyList(),
)

private data class PlannerBaseCatalog(
    val availablePlants: List<Plant>,
    val allPlants: List<Plant>,
    val cultivars: List<Cultivar>,
    val garden: Garden?,
)

private data class PlannerGardenCore(
    val spaces: List<GrowingSpace>,
    val instances: List<PlantInstance>,
    val areas: List<Area>,
    val spatialObjects: List<SpatialObject>,
    val plansWithTargets: List<Pair<Plan, List<PlanTarget>>>,
    val triggerTick: Long,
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
        areaRepository: AreaRepository,
        spatialObjectRepository: SpatialObjectRepository,
        evaluateSpaceRecommendations: EvaluateSpaceRecommendations,
        observeGardenFindings: ObserveGardenFindings,
        observeRecommendationHistory: ObserveRecommendationHistory,
    ): Flow<PlannerSnapshot> {
        val baseFlow =
            combine(
                plantRepository.observePlants(),
                plantRepository.observeAllCultivars(),
                observeActiveGarden(),
            ) { allPlants, cultivars, garden ->
                val availablePlants = allPlants.filter { it.status == RecordStatus.ACTIVE && it.isCatalogVisible() }
                PlannerBaseCatalog(availablePlants, allPlants, cultivars, garden)
            }
        return baseFlow.flatMapLatest { base ->
            val garden = base.garden
            if (garden == null) {
                flowOf(emptySnapshot(base))
            } else {
                val coreFlow =
                    observeGardenCore(
                        gardenId = garden.id,
                        growingSpaceRepository = growingSpaceRepository,
                        plantInstanceRepository = plantInstanceRepository,
                        areaRepository = areaRepository,
                        spatialObjectRepository = spatialObjectRepository,
                        planRepository = planRepository,
                        evaluateSpaceRecommendations = evaluateSpaceRecommendations,
                    )
                combine(
                    coreFlow,
                    observeGardenFindings.observeFindingsInGarden(garden.id),
                    observeRecommendationHistory.observeDecisionsInGarden(garden.id),
                ) { core, findings, decisions ->
                    PlannerSnapshot(
                        garden = garden,
                        availablePlants = base.availablePlants,
                        allPlants = base.allPlants,
                        cultivars = base.cultivars,
                        spaces = core.spaces,
                        plantInstances = core.instances,
                        areas = core.areas,
                        spatialObjects = core.spatialObjects,
                        plansWithTargets = core.plansWithTargets,
                        evaluationTriggerTick = core.triggerTick,
                        findings = findings,
                        pastDecisions = decisions,
                    )
                }
            }
        }
    }

    private fun emptySnapshot(base: PlannerBaseCatalog): PlannerSnapshot =
        PlannerSnapshot(
            garden = null,
            availablePlants = base.availablePlants,
            allPlants = base.allPlants,
            cultivars = base.cultivars,
            spaces = emptyList(),
            plantInstances = emptyList(),
            areas = emptyList(),
            spatialObjects = emptyList(),
            plansWithTargets = emptyList(),
            evaluationTriggerTick = 0L,
        )

    @Suppress("LongParameterList")
    private fun observeGardenCore(
        gardenId: String,
        growingSpaceRepository: GrowingSpaceRepository,
        plantInstanceRepository: PlantInstanceRepository,
        areaRepository: AreaRepository,
        spatialObjectRepository: SpatialObjectRepository,
        planRepository: PlanRepository,
        evaluateSpaceRecommendations: EvaluateSpaceRecommendations,
    ): Flow<PlannerGardenCore> {
        val entitiesFlow =
            combine(
                growingSpaceRepository.observeGrowingSpacesInGarden(gardenId, includeArchived = true),
                plantInstanceRepository.observePlantInstancesInGarden(gardenId, includeArchived = true),
                areaRepository.observeAreasInGarden(gardenId, includeArchived = true),
                spatialObjectRepository.observeSpatialObjectsInGarden(gardenId, includeArchived = true),
            ) { spaces, instances, areas, spatialObjects ->
                GardenEntities(spaces, instances, areas, spatialObjects)
            }
        return combine(
            entitiesFlow,
            observePlansWithTargets(planRepository, gardenId),
            evaluateSpaceRecommendations.observeSpaceEvaluationTriggers(gardenId),
        ) { entities, plansWithTargets, triggerTick ->
            PlannerGardenCore(
                spaces = entities.spaces,
                instances = entities.instances,
                areas = entities.areas,
                spatialObjects = entities.spatialObjects,
                plansWithTargets = plansWithTargets,
                triggerTick = triggerTick,
            )
        }
    }

    private data class GardenEntities(
        val spaces: List<GrowingSpace>,
        val instances: List<PlantInstance>,
        val areas: List<Area>,
        val spatialObjects: List<SpatialObject>,
    )

    fun clearedState(
        current: PlannerUiState,
        availablePlants: List<Plant>,
        nowMillis: Long,
    ): PlannerUiState {
        val utcToday = Instant.ofEpochMilli(nowMillis).atZone(ZoneOffset.UTC).toLocalDate()
        return current.copy(
            isLoading = false,
            garden = null,
            gardenToday = utcToday,
            availablePlants = availablePlants,
            growingSpaces = emptyList(),
            selectedSpaceId = null,
            selectedTargetMonth = null,
            plans = emptyList(),
            evaluationReport = null,
            isEvaluating = false,
            forwardSpaceForecasts = emptyList(),
            isLoadingForwardPlan = false,
            selectedEvaluation = null,
            inspectedSpaceId = null,
            inspectedTargetMonth = null,
            inspectedRuleVersion = null,
            inspectedKnowledgeVersion = null,
            isEvaluatingCultivar = false,
            pendingCultivarId = null,
            overrideTarget = null,
            overrideCultivar = null,
            showCreatePlanDialog = false,
            compareCandidateIds = emptyList(),
            showCompareSheet = false,
            gardenFindings = emptyList(),
            pastDecisions = emptyList(),
            inspectedSnapshot = null,
            snapshotNowMillis = nowMillis,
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
        val base = if (current.garden != null && current.garden.id != garden.id) resetGardenTransientState(current) else current
        val chosenSpaceId = resolveSelectedSpaceId(base.selectedSpaceId, initialSpaceId, activeSpaces)
        val zoneId = garden.resolvedZoneId()
        val planItems =
            PlannerPlanSupport.buildPlanItems(
                plansWithTargets = snapshot.plansWithTargets,
                spaces = snapshot.spaces,
                plants = snapshot.allPlants,
                nowMillis = nowMillis,
                zoneId = zoneId,
                cultivars = snapshot.cultivars,
                plantInstances = snapshot.plantInstances,
                areas = snapshot.areas,
                spatialObjects = snapshot.spatialObjects,
            )
        return base.copy(
            isLoading = false,
            garden = garden,
            currentMonth = SeasonResolver.currentMonth(nowMillis, zoneId),
            gardenToday = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate(),
            availablePlants = snapshot.availablePlants,
            growingSpaces = activeSpaces,
            selectedSpaceId = chosenSpaceId,
            plans = planItems,
            gardenFindings = snapshot.findings,
            pastDecisions = snapshot.pastDecisions,
            snapshotNowMillis = nowMillis,
        )
    }

    private fun resetGardenTransientState(current: PlannerUiState): PlannerUiState =
        current.copy(
            selectedSpaceId = null,
            selectedTargetMonth = null,
            evaluationReport = null,
            forwardSpaceForecasts = emptyList(),
            selectedEvaluation = null,
            inspectedSpaceId = null,
            inspectedTargetMonth = null,
            inspectedRuleVersion = null,
            inspectedKnowledgeVersion = null,
            isEvaluatingCultivar = false,
            pendingCultivarId = null,
            overrideTarget = null,
            overrideCultivar = null,
            showCreatePlanDialog = false,
            compareCandidateIds = emptyList(),
            showCompareSheet = false,
            inspectedSnapshot = null,
        )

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
        combine(
            planRepository.observePlansInGarden(gardenId),
            planRepository.observeTargetsInGarden(gardenId),
        ) { plans, targets ->
            val targetsByPlanId = targets.groupBy { it.planId }
            plans.map { plan -> plan to targetsByPlanId[plan.id].orEmpty() }
        }
}
