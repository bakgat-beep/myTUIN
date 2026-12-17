package com.mytuin.gardenplanner.ui.garden

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.isCatalogVisible
import com.mytuin.gardenplanner.domain.recommendations.SoilProfileEstimator
import com.mytuin.gardenplanner.domain.repository.ActivityRepository
import com.mytuin.gardenplanner.domain.repository.ExperimentRepository
import com.mytuin.gardenplanner.domain.repository.MeasurementRepository
import com.mytuin.gardenplanner.domain.repository.ObservationRepository
import com.mytuin.gardenplanner.domain.repository.PlanRepository
import com.mytuin.gardenplanner.domain.repository.PlantInstanceHistoryRepository
import com.mytuin.gardenplanner.domain.repository.PlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.repository.ProblemRepository
import com.mytuin.gardenplanner.domain.repository.RecommendationRepository
import com.mytuin.gardenplanner.domain.repository.RotationGroupRepository
import com.mytuin.gardenplanner.domain.repository.SoilRecordRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveAreasInGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGardens
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGrowingSpacesInGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveSpatialObjectsInGarden
import com.mytuin.gardenplanner.domain.usecases.garden.SetActiveGarden
import com.mytuin.gardenplanner.domain.usecases.plant.ObservePlantInstancesInGarden
import com.mytuin.gardenplanner.domain.usecases.plant.ObservePlants
import com.mytuin.gardenplanner.domain.usecases.recommendation.EvaluateSpaceRecommendations
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.InfrastructureType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Garden map ViewModel.
 *
 * Observes one garden, builds MapShapes from its areas, growing
 * spaces, spatial objects, and plant instances, evaluates thematic
 * overlays and lifecycle filters, and supports switching between gardens.
 */
@Suppress("LongParameterList", "TooManyFunctions")
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class GardenMapViewModel
    @Inject
    constructor(
        observeActiveGarden: ObserveActiveGarden,
        observeGardens: ObserveGardens,
        private val setActiveGarden: SetActiveGarden,
        private val observeGrowingSpacesInGarden: ObserveGrowingSpacesInGarden,
        private val observeSpatialObjectsInGarden: ObserveSpatialObjectsInGarden,
        private val observeAreasInGarden: ObserveAreasInGarden,
        private val observePlantInstancesInGarden: ObservePlantInstancesInGarden,
        private val observePlants: ObservePlants,
        private val plantRepository: PlantRepository,
        private val measurementRepository: MeasurementRepository,
        private val observationRepository: ObservationRepository,
        private val soilRecordRepository: SoilRecordRepository,
        private val activityRepository: ActivityRepository,
        private val problemRepository: ProblemRepository,
        private val experimentRepository: ExperimentRepository,
        private val plantKnowledgeWriteRepository: PlantKnowledgeWriteRepository,
        private val plantInstanceHistoryRepository: PlantInstanceHistoryRepository,
        private val rotationGroupRepository: RotationGroupRepository,
        private val planRepository: PlanRepository,
        private val recommendationRepository: RecommendationRepository,
        private val evaluateSpaceRecommendations: EvaluateSpaceRecommendations,
        private val soilProfileEstimator: SoilProfileEstimator,
        private val clock: Clock,
    ) : ViewModel() {
        private val _filterState = MutableStateFlow(MapFilterState())
        val filterState: StateFlow<MapFilterState> = _filterState.asStateFlow()

        private val activeGardenFlow: Flow<Garden?> = observeActiveGarden()

        val gardens: StateFlow<List<Garden>> =
            observeGardens()
                .catch { emit(emptyList()) }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(5_000),
                    initialValue = emptyList(),
                )

        val activeGardenId: StateFlow<String?> =
            activeGardenFlow
                .map { it?.id }
                .catch { emit(null) }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(5_000),
                    initialValue = null,
                )

        val unplacedSpaces: StateFlow<List<GrowingSpace>> =
            activeGardenFlow
                .flatMapLatest { garden ->
                    if (garden == null) {
                        flowOf(emptyList())
                    } else {
                        observeGrowingSpacesInGarden(garden.id).map { spaces ->
                            spaces.filter { it.geometry == null }
                        }
                    }
                }.catch { emit(emptyList()) }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(5_000),
                    initialValue = emptyList(),
                )

        val unplacedAreas: StateFlow<List<Area>> =
            activeGardenFlow
                .flatMapLatest { garden ->
                    if (garden == null) {
                        flowOf(emptyList())
                    } else {
                        observeAreasInGarden(garden.id).map { areas ->
                            areas.filter { it.geometry == null }
                        }
                    }
                }.catch { emit(emptyList()) }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(5_000),
                    initialValue = emptyList(),
                )

        private val baseFlow: Flow<GardenMapUiState> =
            activeGardenFlow
                .flatMapLatest { garden ->
                    if (garden == null) {
                        flowOf<GardenMapUiState>(GardenMapUiState.NoGarden)
                    } else {
                        gardenFlow(garden)
                    }
                }

        val uiState: StateFlow<GardenMapUiState> =
            baseFlow
                .catch { emit(GardenMapUiState.Error) }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(5_000),
                    initialValue = GardenMapUiState.Loading,
                )

        fun switchGarden(gardenId: String) {
            _filterState.update {
                it.copy(
                    selectedAreaId = null,
                    selectedPlantId = null,
                    selectedPlantFamily = null,
                    selectedCultivarId = null,
                    selectedSuitabilityPlantId = null,
                )
            }
            viewModelScope.launch {
                setActiveGarden(gardenId)
            }
        }

        fun selectAreaFilter(areaId: String?) {
            _filterState.update { it.copy(selectedAreaId = areaId) }
        }

        fun selectPlantFilter(plantId: String?) {
            _filterState.update { it.copy(selectedPlantId = plantId) }
        }

        fun selectPlantFamilyFilter(family: String?) {
            _filterState.update { it.copy(selectedPlantFamily = family) }
        }

        fun selectCultivarFilter(cultivarId: String?) {
            _filterState.update { it.copy(selectedCultivarId = cultivarId) }
        }

        fun selectSeasonFilter(seasonFilter: MapSeasonFilter) {
            _filterState.update { it.copy(seasonFilter = seasonFilter) }
        }

        fun setShowAreas(show: Boolean) {
            _filterState.update { it.copy(showAreas = show) }
        }

        fun setShowGrowingSpaces(show: Boolean) {
            _filterState.update { it.copy(showGrowingSpaces = show) }
        }

        fun setShowSpatialObjects(show: Boolean) {
            _filterState.update { it.copy(showSpatialObjects = show) }
        }

        fun setShowPlants(show: Boolean) {
            _filterState.update { it.copy(showPlants = show) }
        }

        fun setShowPlannedPlants(show: Boolean) {
            _filterState.update { it.copy(showPlannedPlants = show) }
        }

        fun setShowActivePlants(show: Boolean) {
            _filterState.update { it.copy(showActivePlants = show) }
        }

        fun setShowHistoricalPlants(show: Boolean) {
            _filterState.update { it.copy(showHistoricalPlants = show) }
        }

        fun setThematicOverlay(overlay: MapThematicOverlay) {
            _filterState.update {
                it.copy(
                    activeOverlay = overlay,
                    selectedSuitabilityPlantId =
                        if (overlay == MapThematicOverlay.SUITABILITY) it.selectedSuitabilityPlantId else null,
                )
            }
        }

        fun selectSuitabilityPlant(plantId: String?) {
            _filterState.update {
                it.copy(
                    activeOverlay = if (plantId != null) MapThematicOverlay.SUITABILITY else it.activeOverlay,
                    selectedSuitabilityPlantId = plantId,
                )
            }
        }

        fun toggleHiddenGrowingSpaceType(type: GrowingSpaceType) {
            _filterState.update {
                it.copy(
                    hiddenGrowingSpaceTypes =
                        if (type in it.hiddenGrowingSpaceTypes) {
                            it.hiddenGrowingSpaceTypes - type
                        } else {
                            it.hiddenGrowingSpaceTypes + type
                        },
                )
            }
        }

        fun toggleHiddenInfrastructureType(type: InfrastructureType) {
            _filterState.update {
                it.copy(
                    hiddenInfrastructureTypes =
                        if (type in it.hiddenInfrastructureTypes) {
                            it.hiddenInfrastructureTypes - type
                        } else {
                            it.hiddenInfrastructureTypes + type
                        },
                )
            }
        }

        fun resetFilters() {
            _filterState.value = MapFilterState()
        }

        private fun buildPlantCatalogFlow(gardenId: String): Flow<MapPlantCatalogData> {
            val plantMetaFlow =
                combine(
                    plantKnowledgeWriteRepository.observeAllCultivarOverrides(),
                    rotationGroupRepository.observeAvailableGroupsForGarden(gardenId),
                ) { overrides, groups ->
                    overrides to groups
                }
            return combine(
                combine(
                    observePlants(),
                    plantRepository.observeAllCultivars(),
                    plantRepository.observeAllTemporalFacts(),
                ) { plants, cultivars, temporalFacts ->
                    Triple(plants, cultivars, temporalFacts)
                },
                combine(
                    plantRepository.observeAllMultiValues(),
                    plantRepository.observeAllNumericFacts(),
                    plantMetaFlow,
                ) { multiValues, numericFacts, metaPair ->
                    Triple(multiValues, numericFacts, metaPair)
                },
            ) { baseTriple, extraTriple ->
                MapPlantCatalogData(
                    plants = baseTriple.first,
                    cultivars = baseTriple.second,
                    temporalFacts = baseTriple.third,
                    multiValues = extraTriple.first,
                    numericFacts = extraTriple.second,
                    cultivarOverrides = extraTriple.third.first,
                    rotationGroups = extraTriple.third.second,
                )
            }
        }

        private fun gardenFlow(garden: Garden): Flow<GardenMapUiState> {
            val baseMapDataFlow =
                combine(
                    observeAreasInGarden(garden.id),
                    observeSpatialObjectsInGarden(garden.id),
                    observeGrowingSpacesInGarden(garden.id),
                    observePlantInstancesInGarden(garden.id, includeArchived = true),
                    buildPlantCatalogFlow(garden.id),
                ) { areas, objects, spaces, instances, catalog ->
                    MapBaseData(
                        areas = areas,
                        objects = objects,
                        spaces = spaces,
                        instances = instances,
                        plants = catalog.plants,
                        cultivars = catalog.cultivars,
                        temporalFacts = catalog.temporalFacts,
                        multiValues = catalog.multiValues,
                        numericFacts = catalog.numericFacts,
                        cultivarOverrides = catalog.cultivarOverrides,
                        rotationGroups = catalog.rotationGroups,
                    )
                }

            return combine(
                baseMapDataFlow,
                buildOverlayDataFlow(garden.id),
                buildSuitabilityFlow(garden.id),
                gardens,
                _filterState,
            ) { base, overlay, suitabilityState, gardenList, filters ->
                buildState(
                    garden = garden,
                    base = base,
                    overlay = overlay.copy(suitabilityBySpaceId = suitabilityState.bySpaceId),
                    suitabilityEvaluationFailed = suitabilityState.failed,
                    gardenList = gardenList,
                    filters = filters,
                )
            }
        }

        private data class SuitabilityEvaluationState(
            val bySpaceId: Map<String, RecommendationStatus> = emptyMap(),
            val failed: Boolean = false,
        )

        private fun buildSuitabilityFlow(gardenId: String): Flow<SuitabilityEvaluationState> =
            _filterState
                .map { state ->
                    if (state.activeOverlay == MapThematicOverlay.SUITABILITY) state.selectedSuitabilityPlantId else null
                }.distinctUntilChanged()
                .flatMapLatest { plantId ->
                    if (plantId == null) {
                        flowOf(SuitabilityEvaluationState())
                    } else {
                        evaluateSpaceRecommendations
                            .observeSpaceEvaluationTriggers(gardenId)
                            .map {
                                val results =
                                    evaluateSpaceRecommendations
                                        .evaluatePlantAcrossSpaces(gardenId, plantId)
                                        .associate { eval -> eval.space.id to eval.evaluation.status }
                                SuitabilityEvaluationState(bySpaceId = results, failed = false)
                            }.catch {
                                emit(SuitabilityEvaluationState(bySpaceId = emptyMap(), failed = true))
                            }
                    }
                }

        private fun buildOverlayDataFlow(gardenId: String): Flow<MapOverlayData> {
            val experimentsWithLinksFlow =
                combine(
                    experimentRepository.observeExperimentsInGarden(gardenId),
                    experimentRepository.observeLinksInGarden(gardenId),
                ) { experiments, links ->
                    experiments to links
                }
            val planTargetsAndRecsFlow =
                combine(
                    planRepository.observeTargetsInGarden(gardenId),
                    recommendationRepository.observeRecommendationsInGarden(gardenId),
                ) { planTargets, recommendations ->
                    planTargets to recommendations
                }
            val historyTriggerFlow =
                observePlantInstancesInGarden(gardenId, includeArchived = true).map {
                    plantInstanceHistoryRepository
                        .getHistoryForGarden(gardenId)
                        .mapNotNull { hist -> hist.growingSpaceId?.let { it to hist } }
                        .groupBy({ it.first }, { it.second })
                }
            return combine(
                combine(
                    measurementRepository.observeMeasurementsInGarden(gardenId),
                    observationRepository.observeObservationsInGarden(gardenId),
                    soilRecordRepository.observeSoilRecordsInGarden(gardenId),
                ) { measurements, observations, soilRecords ->
                    Triple(measurements, observations, soilRecords)
                },
                combine(
                    activityRepository.observeActivitiesInGarden(gardenId),
                    problemRepository.observeProblemsInGarden(gardenId),
                    experimentsWithLinksFlow,
                ) { activities, problems, expPair ->
                    Triple(activities, problems, expPair)
                },
                planTargetsAndRecsFlow,
                historyTriggerFlow,
            ) { soilTriple, eventTriple, planTargetsAndRecs, historyBySpace ->
                MapOverlayData(
                    measurements = soilTriple.first,
                    observations = soilTriple.second,
                    soilRecords = soilTriple.third,
                    activities = eventTriple.first,
                    problems = eventTriple.second,
                    experiments = eventTriple.third.first,
                    experimentLinks = eventTriple.third.second,
                    plantHistoryBySpaceId = historyBySpace,
                    planTargets = planTargetsAndRecs.first,
                    recommendations = planTargetsAndRecs.second,
                )
            }
        }

        private fun buildState(
            garden: Garden,
            base: MapBaseData,
            overlay: MapOverlayData,
            suitabilityEvaluationFailed: Boolean,
            gardenList: List<Garden>,
            filters: MapFilterState,
        ): GardenMapUiState {
            val plantMap = base.plants.associateBy { it.id }
            val cultivarMap = base.cultivars.associateBy { it.id }
            val activeInstances = base.instances.filter { it.status == RecordStatus.ACTIVE }
            val nowMillis = clock.nowMillis()
            val seasonMatchByPlantId = MapFilterMetadataBuilder.computeSeasonMatches(garden, base.temporalFacts, nowMillis)
            val filterOptions =
                MapFilterMetadataBuilder.buildFilterOptions(
                    activeInstances = activeInstances,
                    plantMap = plantMap,
                    cultivarMap = cultivarMap,
                    excludedLifecycles = if (filters.showHistoricalPlants) emptySet() else MapShapeBuilder.PAST_LIFECYCLES,
                )
            val suitabilityPlantOptions =
                base.plants
                    .filter { it.status == RecordStatus.ACTIVE && it.isCatalogVisible() }
                    .sortedBy { it.canonicalName.lowercase() }
                    .map { MapFilterOption(id = it.id, label = it.canonicalName) }
            val effectiveFilters =
                MapFilterMetadataBuilder.sanitizeFilters(
                    filters = filters,
                    validAreaIds = base.areas.mapTo(mutableSetOf()) { it.id },
                    options = filterOptions,
                    validSuitabilityPlantIds = suitabilityPlantOptions.mapTo(mutableSetOf()) { it.id },
                )
            val allShapes =
                buildAllShapesForState(
                    garden = garden,
                    base = base,
                    overlay = overlay,
                    nowMillis = nowMillis,
                    activeInstances = activeInstances,
                    plantMap = plantMap,
                    cultivarMap = cultivarMap,
                    seasonMatchByPlantId = seasonMatchByPlantId,
                    effectiveFilters = effectiveFilters,
                )
            if (allShapes.isEmpty()) return GardenMapUiState.NoGeometries
            val visibleShapes = allShapes.filter { effectiveFilters.isShapeVisible(it) }
            if (visibleShapes.isEmpty()) return GardenMapUiState.AllLayersHidden
            return buildReadyState(
                garden = garden,
                base = base,
                visibleShapes = visibleShapes,
                effectiveFilters = effectiveFilters,
                gardenList = gardenList,
                filterOptions = filterOptions,
                suitabilityPlantOptions = suitabilityPlantOptions,
                suitabilityEvaluationFailed = suitabilityEvaluationFailed,
            )
        }

        @Suppress("LongParameterList")
        private fun buildAllShapesForState(
            garden: Garden,
            base: MapBaseData,
            overlay: MapOverlayData,
            nowMillis: Long,
            activeInstances: List<PlantInstance>,
            plantMap: Map<String, Plant>,
            cultivarMap: Map<String, Cultivar>,
            seasonMatchByPlantId: Map<String, MapSeasonMatch>,
            effectiveFilters: MapFilterState,
        ): List<MapShape> {
            val (tagsBySpaceId, tagsByAreaId) =
                MapShapeBuilder.buildFilterTagMaps(
                    base.spaces,
                    MapShapeBuilder.tagInstancesFor(activeInstances, effectiveFilters),
                    plantMap,
                    seasonMatchByPlantId,
                )
            val overlayContext = MapShapeBuilder.buildOverlayContext(garden, nowMillis, overlay, base, activeInstances, plantMap)
            return MapShapeBuilder.buildCombinedShapes(
                base = base,
                activeInstances = activeInstances,
                plantMap = plantMap,
                cultivarMap = cultivarMap,
                seasonMatchByPlantId = seasonMatchByPlantId,
                effectiveFilters = effectiveFilters,
                overlayContext = overlayContext,
                tagsBySpaceId = tagsBySpaceId,
                tagsByAreaId = tagsByAreaId,
                soilProfileEstimator = soilProfileEstimator,
            )
        }

        @Suppress("LongParameterList")
        private fun buildReadyState(
            garden: Garden,
            base: MapBaseData,
            visibleShapes: List<MapShape>,
            effectiveFilters: MapFilterState,
            gardenList: List<Garden>,
            filterOptions: MapFilterOptions,
            suitabilityPlantOptions: List<MapFilterOption>,
            suitabilityEvaluationFailed: Boolean,
        ): GardenMapUiState.Ready =
            GardenMapUiState.Ready(
                gardenName = garden.name,
                origin = MapShapeBuilder.originOf(garden),
                shapes = visibleShapes,
                viewport = MapViewport.union(visibleShapes),
                gardenId = garden.id,
                growingSpaces = base.spaces,
                unplacedSpaces = base.spaces.filter { it.geometry == null },
                areas = base.areas,
                unplacedAreas = base.areas.filter { it.geometry == null },
                overlayLegend = MapThematicOverlayEvaluator.legendFor(effectiveFilters.activeOverlay),
                gardens = gardenList,
                filterOptions = filterOptions,
                suitabilityPlantOptions = suitabilityPlantOptions,
                suitabilityEvaluationFailed = suitabilityEvaluationFailed,
                occupiedGeometries = base.spaces.mapNotNull { it.geometry } + base.objects.map { it.geometry },
            )
    }
