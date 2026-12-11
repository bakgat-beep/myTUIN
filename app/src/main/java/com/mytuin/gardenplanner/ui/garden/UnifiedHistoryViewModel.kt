package com.mytuin.gardenplanner.ui.garden

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.HarvestLoss
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.recommendations.PersonalFinding
import com.mytuin.gardenplanner.domain.repository.ActivityRepository
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.ExperimentRepository
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.repository.HarvestLossRepository
import com.mytuin.gardenplanner.domain.repository.HarvestRepository
import com.mytuin.gardenplanner.domain.repository.MeasurementRepository
import com.mytuin.gardenplanner.domain.repository.ObservationRepository
import com.mytuin.gardenplanner.domain.repository.PlanRepository
import com.mytuin.gardenplanner.domain.repository.PlantInstanceRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.repository.SourceRepository
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.recommendation.DecisionHistoryEntry
import com.mytuin.gardenplanner.domain.usecases.recommendation.ObserveGardenFindings
import com.mytuin.gardenplanner.domain.usecases.recommendation.ObserveRecommendationHistory
import com.mytuin.gardenplanner.domain.usecases.recommendation.RecommendationHistoryEntry
import com.mytuin.gardenplanner.domain.usecases.recommendation.RecommendationSnapshot
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

@Suppress("LongParameterList")
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class UnifiedHistoryViewModel
    @Inject
    constructor(
        observeActiveGarden: ObserveActiveGarden,
        private val growingSpaceRepository: GrowingSpaceRepository,
        private val plantInstanceRepository: PlantInstanceRepository,
        private val plantRepository: PlantRepository,
        private val activityRepository: ActivityRepository,
        private val observationRepository: ObservationRepository,
        private val harvestRepository: HarvestRepository,
        private val harvestLossRepository: HarvestLossRepository,
        private val measurementRepository: MeasurementRepository,
        private val planRepository: PlanRepository,
        private val experimentRepository: ExperimentRepository,
        private val observeGardenFindings: ObserveGardenFindings,
        private val observeRecommendationHistory: ObserveRecommendationHistory,
        private val displayPreferencesRepository: DisplayPreferencesRepository,
        private val sourceRepository: SourceRepository,
    ) : ViewModel() {
        private val filterState = MutableStateFlow(FilterParams())
        private val inspectedRecommendationId = MutableStateFlow<String?>(null)

        val uiState: StateFlow<UnifiedHistoryUiState> =
            observeActiveGarden()
                .flatMapLatest { garden ->
                    if (garden == null) {
                        flowOf(UnifiedHistoryUiState.NoGarden)
                    } else {
                        observeGardenHistory(garden)
                    }
                }.catch { emit(UnifiedHistoryUiState.Error) }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                    initialValue = UnifiedHistoryUiState.Loading,
                )

        fun selectCategory(category: UnifiedHistoryCategory) = filterState.update { it.copy(category = category) }

        fun selectYear(year: Int?) = filterState.update { it.copy(year = year) }

        fun selectSpace(spaceId: String?) = filterState.update { it.copy(spaceId = spaceId) }

        fun selectPlant(plantId: String?) = filterState.update { it.copy(plantId = plantId) }

        fun setSearchQuery(query: String) = filterState.update { it.copy(searchQuery = query) }

        fun setIncludeArchived(include: Boolean) = filterState.update { it.copy(includeArchived = include) }

        fun inspectRecommendation(recommendationId: String) {
            inspectedRecommendationId.value = recommendationId
        }

        fun dismissRecommendationSnapshot() {
            inspectedRecommendationId.value = null
        }

        private fun observeGardenHistory(garden: Garden): Flow<UnifiedHistoryUiState> {
            val inspectedSnapshotFlow =
                inspectedRecommendationId.flatMapLatest { recId ->
                    if (recId == null) flowOf(null) else observeRecommendationHistory.observeRecommendationSnapshot(recId)
                }
            val decisionBundleFlow =
                combine(
                    observeRecommendationHistory.observeDecisionsInGarden(garden.id),
                    observeRecommendationHistory.observeRecommendationsInGarden(garden.id),
                    experimentRepository.observeExperimentsInGarden(garden.id),
                    observeGardenFindings.observeFindingsInGarden(garden.id),
                    sourceRepository.observeAllSources(),
                ) { decisions, recommendations, experiments, findings, sources ->
                    DecisionAndExperimentBundle(decisions, recommendations, experiments, findings, sources)
                }

            return filterState.flatMapLatest { filters ->
                val includeArchived = filters.includeArchived
                val gardenRecordsFlow =
                    combine(
                        growingSpaceRepository.observeGrowingSpacesInGarden(garden.id, includeArchived),
                        plantInstanceRepository.observePlantInstancesInGarden(garden.id, includeArchived),
                        plantRepository.observePlants(),
                        planRepository.observePlansInGarden(garden.id, includeArchived),
                    ) { spaces, instances, plants, plans ->
                        StructureBundle(spaces, instances, plants, plans)
                    }
                val logRecordsFlow =
                    combine(
                        activityRepository.observeActivitiesInGarden(garden.id, includeArchived),
                        observationRepository.observeObservationsInGarden(garden.id, includeArchived),
                        harvestRepository.observeHarvestsInGarden(garden.id, includeArchived),
                        harvestLossRepository.observeHarvestLossesInGarden(garden.id),
                        measurementRepository.observeMeasurementsInGarden(garden.id),
                    ) { activities, observations, harvests, losses, measurements ->
                        LogBundle(activities, observations, harvests, losses, measurements)
                    }
                combine(
                    gardenRecordsFlow,
                    logRecordsFlow,
                    decisionBundleFlow,
                    displayPreferencesRepository.preferences,
                    inspectedSnapshotFlow,
                ) { structure, logs, decisions, prefs, snapshot ->
                    buildReadyState(garden, structure, logs, decisions, prefs.unitSystem, filters, snapshot)
                }
            }
        }

        @Suppress("LongParameterList")
        private fun buildReadyState(
            garden: Garden,
            structure: StructureBundle,
            logs: LogBundle,
            decisions: DecisionAndExperimentBundle,
            unitSystem: UnitSystem,
            filters: FilterParams,
            inspectedSnapshot: RecommendationSnapshot?,
        ): UnifiedHistoryUiState.Ready {
            val zoneId = garden.resolvedZoneId()
            val spaceMap = structure.spaces.associateBy { it.id }
            val plantMap = structure.plants.associateBy { it.id }
            val instanceMap = structure.instances.associateBy { it.id }

            val allItems = buildAllItems(structure, logs, decisions, spaceMap, plantMap, instanceMap, unitSystem, zoneId)
            val availableYears = allItems.map { it.year }.distinct().sortedDescending()
            val plantOptions =
                (structure.instances.map { it.plantId } + decisions.decisions.mapNotNull { it.plantId })
                    .distinct()
                    .mapNotNull { plantId ->
                        plantMap[plantId]?.let { plant ->
                            UnifiedHistoryPlantFilterOption(plantId = plantId, displayName = plant.canonicalName)
                        }
                    }.sortedBy { it.displayName }

            val filtered = applyFilters(allItems, filters)
            val yearGroups =
                filtered
                    .groupBy { it.year }
                    .entries
                    .sortedByDescending { it.key }
                    .map { (year, items) ->
                        UnifiedHistoryYearGroup(
                            year = year,
                            items = items.sortedByDescending { it.timestampMillis },
                        )
                    }

            return UnifiedHistoryUiState.Ready(
                garden = garden,
                spaces = structure.spaces.sortedBy { it.name },
                plantFilterOptions = plantOptions,
                availableYears = availableYears,
                selectedCategory = filters.category,
                selectedYear = filters.year,
                selectedSpaceId = filters.spaceId,
                selectedPlantId = filters.plantId,
                searchQuery = filters.searchQuery,
                includeArchived = filters.includeArchived,
                totalCount = filtered.size,
                yearGroups = yearGroups,
                zoneId = zoneId,
                findings = decisions.findings,
                inspectedSnapshot = inspectedSnapshot,
            )
        }

        @Suppress("LongParameterList")
        private fun buildAllItems(
            structure: StructureBundle,
            logs: LogBundle,
            decisions: DecisionAndExperimentBundle,
            spaceMap: Map<String, GrowingSpace>,
            plantMap: Map<String, Plant>,
            instanceMap: Map<String, PlantInstance>,
            unitSystem: UnitSystem,
            zoneId: ZoneId,
        ): List<UnifiedHistoryItem> {
            val sourceMap = decisions.sources.associateBy { it.id }
            val ctx = UnifiedHistoryMapper.Context(spaceMap, plantMap, instanceMap, unitSystem, zoneId, sourceMap)
            val linkedActivityIds = (logs.observations.map { it.activityId } + logs.harvests.mapNotNull { it.activityId }).toHashSet()
            val decisionedRecIds = decisions.decisions.mapNotNull { it.decision.recommendationId }.toHashSet()

            val plantingItems = structure.instances.map { UnifiedHistoryMapper.mapPlanting(it, ctx) }
            val activityItems = logs.activities.filter { it.id !in linkedActivityIds }.map { UnifiedHistoryMapper.mapActivity(it, ctx) }
            val observationItems = logs.observations.map { UnifiedHistoryMapper.mapObservation(it, ctx) }
            val harvestItems = logs.harvests.map { UnifiedHistoryMapper.mapHarvest(it, ctx) }
            val lossItems = logs.losses.map { UnifiedHistoryMapper.mapHarvestLoss(it, ctx) }
            val measurementItems = logs.measurements.map { UnifiedHistoryMapper.mapMeasurement(it, ctx) }
            val planItems = structure.plans.map { UnifiedHistoryMapper.mapPlan(it, ctx) }
            val decisionItems = decisions.decisions.map { UnifiedHistoryMapper.mapDecision(it, zoneId) }
            val recItems =
                decisions.recommendations
                    .filter { it.recommendation.id !in decisionedRecIds }
                    .map { UnifiedHistoryMapper.mapRecommendation(it, zoneId) }
            val experimentItems = decisions.experiments.map { UnifiedHistoryMapper.mapExperiment(it, zoneId) }

            return plantingItems + activityItems + observationItems + harvestItems + lossItems +
                measurementItems + planItems + decisionItems + recItems + experimentItems
        }

        private fun applyFilters(
            items: List<UnifiedHistoryItem>,
            filters: FilterParams,
        ): List<UnifiedHistoryItem> {
            val trimmedQuery = filters.searchQuery.trim().lowercase()
            return items.filter { item ->
                matchesCategory(item, filters.category) &&
                    (filters.year == null || item.year == filters.year) &&
                    (filters.spaceId == null || item.spaceId == filters.spaceId) &&
                    (filters.plantId == null || item.plantId == filters.plantId) &&
                    matchesSearchQuery(item, trimmedQuery)
            }
        }

        private fun matchesCategory(
            item: UnifiedHistoryItem,
            category: UnifiedHistoryCategory,
        ): Boolean =
            when (category) {
                UnifiedHistoryCategory.ALL -> true
                UnifiedHistoryCategory.SOIL -> item.primaryCategory == UnifiedHistoryCategory.SOIL || item.isSoilRelated
                else -> item.primaryCategory == category
            }

        private fun matchesSearchQuery(
            item: UnifiedHistoryItem,
            trimmedQuery: String,
        ): Boolean {
            if (trimmedQuery.isEmpty()) return true
            val kindText =
                when (val k = item.kind) {
                    is UnifiedHistoryKind.ExperimentEntry -> "${k.name} ${k.question}"
                    is UnifiedHistoryKind.DecisionEntry -> "${k.subjectLabel.orEmpty()} ${k.reason.orEmpty()}"
                    is UnifiedHistoryKind.RecommendationEntry -> "${k.subjectLabel.orEmpty()} ${k.summary.orEmpty()}"
                    is UnifiedHistoryKind.MeasurementEntry -> k.sourceTitle.orEmpty()
                    else -> ""
                }
            return item.notes
                .orEmpty()
                .lowercase()
                .contains(trimmedQuery) ||
                item.spaceName
                    .orEmpty()
                    .lowercase()
                    .contains(trimmedQuery) ||
                item.plantLabel
                    .orEmpty()
                    .lowercase()
                    .contains(trimmedQuery) ||
                kindText.lowercase().contains(trimmedQuery)
        }

        private data class FilterParams(
            val category: UnifiedHistoryCategory = UnifiedHistoryCategory.ALL,
            val year: Int? = null,
            val spaceId: String? = null,
            val plantId: String? = null,
            val searchQuery: String = "",
            val includeArchived: Boolean = false,
        )

        private data class StructureBundle(
            val spaces: List<GrowingSpace>,
            val instances: List<PlantInstance>,
            val plants: List<Plant>,
            val plans: List<Plan>,
        )

        private data class LogBundle(
            val activities: List<Activity>,
            val observations: List<Observation>,
            val harvests: List<Harvest>,
            val losses: List<HarvestLoss>,
            val measurements: List<Measurement>,
        )

        private data class DecisionAndExperimentBundle(
            val decisions: List<DecisionHistoryEntry>,
            val recommendations: List<RecommendationHistoryEntry>,
            val experiments: List<Experiment>,
            val findings: List<PersonalFinding>,
            val sources: List<Source>,
        )

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
        }
    }
