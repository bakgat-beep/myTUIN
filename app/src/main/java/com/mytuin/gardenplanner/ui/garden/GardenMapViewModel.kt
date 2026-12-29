package com.mytuin.gardenplanner.ui.garden

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.MapBasemap
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.ui.components.launchHandlingErrors
import com.mytuin.gardenplanner.ui.components.stateInWhileSubscribed
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.evaluateLocationCompleteness
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.isCatalogVisible
import com.mytuin.gardenplanner.domain.recommendations.SoilProfileEstimator
import com.mytuin.gardenplanner.domain.repository.ActivityRepository
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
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
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
class GardenMapViewModel(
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
    private val displayPreferencesRepository: DisplayPreferencesRepository,
    private val clock: Clock,
    private val computeDispatcher: CoroutineDispatcher,
) : ViewModel() {
    @Inject
    constructor(
        observeActiveGarden: ObserveActiveGarden,
        observeGardens: ObserveGardens,
        setActiveGarden: SetActiveGarden,
        observeGrowingSpacesInGarden: ObserveGrowingSpacesInGarden,
        observeSpatialObjectsInGarden: ObserveSpatialObjectsInGarden,
        observeAreasInGarden: ObserveAreasInGarden,
        observePlantInstancesInGarden: ObservePlantInstancesInGarden,
        observePlants: ObservePlants,
        plantRepository: PlantRepository,
        measurementRepository: MeasurementRepository,
        observationRepository: ObservationRepository,
        soilRecordRepository: SoilRecordRepository,
        activityRepository: ActivityRepository,
        problemRepository: ProblemRepository,
        experimentRepository: ExperimentRepository,
        plantKnowledgeWriteRepository: PlantKnowledgeWriteRepository,
        plantInstanceHistoryRepository: PlantInstanceHistoryRepository,
        rotationGroupRepository: RotationGroupRepository,
        planRepository: PlanRepository,
        recommendationRepository: RecommendationRepository,
        evaluateSpaceRecommendations: EvaluateSpaceRecommendations,
        soilProfileEstimator: SoilProfileEstimator,
        displayPreferencesRepository: DisplayPreferencesRepository,
        clock: Clock,
    ) : this(
        observeActiveGarden = observeActiveGarden,
        observeGardens = observeGardens,
        setActiveGarden = setActiveGarden,
        observeGrowingSpacesInGarden = observeGrowingSpacesInGarden,
        observeSpatialObjectsInGarden = observeSpatialObjectsInGarden,
        observeAreasInGarden = observeAreasInGarden,
        observePlantInstancesInGarden = observePlantInstancesInGarden,
        observePlants = observePlants,
        plantRepository = plantRepository,
        measurementRepository = measurementRepository,
        observationRepository = observationRepository,
        soilRecordRepository = soilRecordRepository,
        activityRepository = activityRepository,
        problemRepository = problemRepository,
        experimentRepository = experimentRepository,
        plantKnowledgeWriteRepository = plantKnowledgeWriteRepository,
        plantInstanceHistoryRepository = plantInstanceHistoryRepository,
        rotationGroupRepository = rotationGroupRepository,
        planRepository = planRepository,
        recommendationRepository = recommendationRepository,
        evaluateSpaceRecommendations = evaluateSpaceRecommendations,
        soilProfileEstimator = soilProfileEstimator,
        displayPreferencesRepository = displayPreferencesRepository,
        clock = clock,
        computeDispatcher = Dispatchers.Default,
    )

    private val _filterState = MutableStateFlow(MapFilterState())
    val filterState: StateFlow<MapFilterState> = _filterState.asStateFlow()

    private val activeGardenFlow: Flow<Garden?> = observeActiveGarden()
    private val activeGardenIdFlow: Flow<String?> = activeGardenFlow.map { it?.id }.distinctUntilChanged()

    val gardens: StateFlow<List<Garden>> =
        observeGardens().stateInWhileSubscribed(
            scope = viewModelScope,
            initialValue = emptyList(),
            logTag = TAG,
            logMessage = "Failed to observe gardens",
        )

    val activeGardenId: StateFlow<String?> =
        activeGardenIdFlow.stateInWhileSubscribed(
            scope = viewModelScope,
            initialValue = null,
            logTag = TAG,
            logMessage = "Failed to observe active garden id",
        )

    val unplacedSpaces: StateFlow<List<GrowingSpace>> =
        activeGardenIdFlow
            .flatMapLatest { gardenId ->
                if (gardenId == null) {
                    flowOf(emptyList())
                } else {
                    observeGrowingSpacesInGarden(gardenId).map { spaces ->
                        spaces.filter { it.geometry == null }
                    }
                }
            }.stateInWhileSubscribed(
                scope = viewModelScope,
                initialValue = emptyList(),
                logTag = TAG,
                logMessage = "Failed to observe unplaced spaces",
            )

    val unplacedAreas: StateFlow<List<Area>> =
        activeGardenIdFlow
            .flatMapLatest { gardenId ->
                if (gardenId == null) {
                    flowOf(emptyList())
                } else {
                    observeAreasInGarden(gardenId).map { areas ->
                        areas.filter { it.geometry == null }
                    }
                }
            }.stateInWhileSubscribed(
                scope = viewModelScope,
                initialValue = emptyList(),
                logTag = TAG,
                logMessage = "Failed to observe unplaced areas",
            )

    private val retryTrigger = MutableStateFlow(0)

    private val baseFlow: Flow<GardenMapUiState> =
        retryTrigger
            .flatMapLatest {
                activeGardenIdFlow
                    .flatMapLatest { gardenId ->
                        if (gardenId == null) {
                            flowOf<GardenMapUiState>(GardenMapUiState.NoGarden)
                        } else {
                            gardenFlow(gardenId)
                        }
                    }.flowOn(computeDispatcher)
            }

    val uiState: StateFlow<GardenMapUiState> =
        baseFlow.stateInWhileSubscribed(
            scope = viewModelScope,
            initialValue = GardenMapUiState.Loading,
            fallbackValue = GardenMapUiState.Error,
            logTag = TAG,
            logMessage = "Failed to load garden map state",
        )

    val mapBasemap: StateFlow<MapBasemap> =
        displayPreferencesRepository.preferences
            .map { it.mapBasemap }
            .distinctUntilChanged()
            .stateInWhileSubscribed(
                scope = viewModelScope,
                initialValue = MapBasemap.DEFAULT,
                logTag = TAG,
                logMessage = "Failed to observe map basemap preference",
            )

    val unitSystem: StateFlow<UnitSystem> =
        displayPreferencesRepository.preferences
            .map { it.unitSystem }
            .distinctUntilChanged()
            .stateInWhileSubscribed(
                scope = viewModelScope,
                initialValue = UnitSystem.DEFAULT,
                logTag = TAG,
                logMessage = "Failed to observe unit system preference",
            )

    private val _transientErrorRes = MutableStateFlow<Int?>(null)
    val transientErrorRes: StateFlow<Int?> = _transientErrorRes.asStateFlow()

    fun clearTransientError() {
        _transientErrorRes.value = null
    }

    fun retry() {
        retryTrigger.update { it + 1 }
    }

    fun setMapBasemap(basemap: MapBasemap) {
        launchHandlingErrors(
            tag = TAG,
            logMessage = "Failed to persist map basemap preference $basemap",
            onError = { _transientErrorRes.value = R.string.map_error_update_basemap },
        ) {
            displayPreferencesRepository.setMapBasemap(basemap)
        }
    }

    fun switchGarden(gardenId: String) {
        launchHandlingErrors(
            tag = TAG,
            logMessage = "Failed to switch active garden to $gardenId",
            onError = { _transientErrorRes.value = R.string.map_error_switch_garden },
        ) {
            setActiveGarden(gardenId)
            _filterState.value = MapFilterState()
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

    private data class PreparedBaseData(
        val garden: Garden,
        val base: MapBaseData,
        val plantMap: Map<String, Plant>,
        val cultivarMap: Map<String, Cultivar>,
        val activeInstances: List<PlantInstance>,
        val nowMillis: Long,
        val seasonMatchByPlantId: Map<String, MapSeasonMatch>,
        val suitabilityPlantOptions: List<MapFilterOption>,
        val validAreaIds: Set<String>,
        val validSuitabilityPlantIds: Set<String>,
        val instancesHistoryKey: Int,
    )

    private fun buildPreparedBaseFlow(gardenId: String): Flow<PreparedBaseData> {
        val baseMapDataFlow =
            combine(
                observeAreasInGarden(gardenId),
                observeSpatialObjectsInGarden(gardenId),
                observeGrowingSpacesInGarden(gardenId),
                observePlantInstancesInGarden(gardenId, includeArchived = true),
                buildPlantCatalogFlow(gardenId),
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
        val currentGardenFlow =
            activeGardenFlow
                .filterNotNull()
                .filter { it.id == gardenId }
        return combine(currentGardenFlow, baseMapDataFlow) { garden, base ->
            prepareBaseData(garden, base)
        }
    }

    private fun gardenFlow(gardenId: String): Flow<GardenMapUiState> {
        val preparedBaseFlow = buildPreparedBaseFlow(gardenId)
        val cachedHistory =
            java.util.concurrent.atomic.AtomicReference<
                Pair<Int, Map<String, List<com.mytuin.gardenplanner.domain.model.garden.PlantInstanceHistory>>>?
            >(null)
        val overlayDataFlow =
            _filterState
                .map { it.activeOverlay in OVERLAYS_REQUIRING_DETAIL_DATA }
                .distinctUntilChanged()
                .flatMapLatest { needsOverlayData ->
                    if (needsOverlayData) {
                        buildOverlayDataFlow(gardenId)
                    } else {
                        flowOf(emptyOverlayData())
                    }
                }

        return combine(
            preparedBaseFlow,
            overlayDataFlow,
            buildSuitabilityFlow(gardenId),
            gardens,
            _filterState,
        ) { prepared, overlay, suitabilityState, gardenList, filters ->
            val historyBySpace =
                if (filters.activeOverlay == MapThematicOverlay.ROTATION) {
                    val cached = cachedHistory.get()
                    if (cached == null || cached.first != prepared.instancesHistoryKey) {
                        val loaded =
                            withContext(Dispatchers.IO) {
                                plantInstanceHistoryRepository
                                    .getHistoryForGarden(gardenId)
                                    .mapNotNull { hist -> hist.growingSpaceId?.let { it to hist } }
                                    .groupBy({ it.first }, { it.second })
                            }
                        cachedHistory.set(prepared.instancesHistoryKey to loaded)
                        loaded
                    } else {
                        cached.second
                    }
                } else {
                    cachedHistory.set(null)
                    emptyMap()
                }
            buildState(
                prepared = prepared,
                overlay =
                    overlay.copy(
                        plantHistoryBySpaceId = historyBySpace,
                        suitabilityBySpaceId = suitabilityState.bySpaceId,
                    ),
                suitabilityEvaluationFailed = suitabilityState.failed,
                gardenList = gardenList,
                filters = filters,
            )
        }
    }

    private fun prepareBaseData(
        garden: Garden,
        base: MapBaseData,
    ): PreparedBaseData {
        val plantMap = base.plants.associateBy { it.id }
        val cultivarMap = base.cultivars.associateBy { it.id }
        val activeInstances = base.instances.filter { it.status == RecordStatus.ACTIVE }
        val nowMillis = clock.nowMillis()
        val seasonMatchByPlantId = MapFilterMetadataBuilder.computeSeasonMatches(garden, base.temporalFacts, nowMillis)
        val suitabilityPlantOptions =
            base.plants
                .filter { it.status == RecordStatus.ACTIVE && it.isCatalogVisible() }
                .sortedBy { it.canonicalName.lowercase() }
                .map { MapFilterOption(id = it.id, label = it.canonicalName) }
        val instancesHistoryKey =
            base.instances.fold(base.instances.size) { acc, inst ->
                var hash = acc
                hash = 31 * hash + inst.id.hashCode()
                hash = 31 * hash + (inst.growingSpaceId?.hashCode() ?: 0)
                hash = 31 * hash + (inst.spatialObjectId?.hashCode() ?: 0)
                hash = 31 * hash + (inst.lifecycle?.hashCode() ?: 0)
                hash = 31 * hash + inst.updatedAt.hashCode()
                hash
            }
        return PreparedBaseData(
            garden = garden,
            base = base,
            plantMap = plantMap,
            cultivarMap = cultivarMap,
            activeInstances = activeInstances,
            nowMillis = nowMillis,
            seasonMatchByPlantId = seasonMatchByPlantId,
            suitabilityPlantOptions = suitabilityPlantOptions,
            validAreaIds = base.areas.mapTo(mutableSetOf()) { it.id },
            validSuitabilityPlantIds = suitabilityPlantOptions.mapTo(mutableSetOf()) { it.id },
            instancesHistoryKey = instancesHistoryKey,
        )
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
                        }.catch { e ->
                            Log.w(TAG, "Failed to evaluate suitability overlay for plant $plantId", e)
                            emit(SuitabilityEvaluationState(bySpaceId = emptyMap(), failed = true))
                        }
                }
            }.flowOn(computeDispatcher)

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
        ) { soilTriple, eventTriple, planTargetsAndRecs ->
            MapOverlayData(
                measurements = soilTriple.first,
                observations = soilTriple.second,
                soilRecords = soilTriple.third,
                activities = eventTriple.first,
                problems = eventTriple.second,
                experiments = eventTriple.third.first,
                experimentLinks = eventTriple.third.second,
                plantHistoryBySpaceId = emptyMap(),
                planTargets = planTargetsAndRecs.first,
                recommendations = planTargetsAndRecs.second,
            )
        }
    }

    private fun buildState(
        prepared: PreparedBaseData,
        overlay: MapOverlayData,
        suitabilityEvaluationFailed: Boolean,
        gardenList: List<Garden>,
        filters: MapFilterState,
    ): GardenMapUiState {
        val excludedLifecycles = computeExcludedLifecycles(prepared.activeInstances, filters)
        val filterOptions =
            MapFilterMetadataBuilder.buildFilterOptions(
                activeInstances = prepared.activeInstances,
                plantMap = prepared.plantMap,
                cultivarMap = prepared.cultivarMap,
                excludedLifecycles = excludedLifecycles,
            )
        val effectiveFilters =
            MapFilterMetadataBuilder.sanitizeFilters(
                filters = filters,
                validAreaIds = prepared.validAreaIds,
                options = filterOptions,
                validSuitabilityPlantIds = prepared.validSuitabilityPlantIds,
            )
        val allShapes =
            buildAllShapesForState(
                garden = prepared.garden,
                base = prepared.base,
                overlay = overlay,
                nowMillis = prepared.nowMillis,
                activeInstances = prepared.activeInstances,
                plantMap = prepared.plantMap,
                cultivarMap = prepared.cultivarMap,
                seasonMatchByPlantId = prepared.seasonMatchByPlantId,
                effectiveFilters = effectiveFilters,
            )
        if (allShapes.isEmpty()) return GardenMapUiState.NoGeometries
        val visibleShapes = allShapes.filter { effectiveFilters.isShapeVisible(it) }
        if (visibleShapes.isEmpty()) return GardenMapUiState.AllLayersHidden
        return buildReadyState(
            garden = prepared.garden,
            base = prepared.base,
            activeInstances = prepared.activeInstances,
            visibleShapes = visibleShapes,
            effectiveFilters = effectiveFilters,
            gardenList = gardenList,
            filterOptions = filterOptions,
            suitabilityPlantOptions = prepared.suitabilityPlantOptions,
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
                spaces = base.spaces,
                activeInstances = MapShapeBuilder.tagInstancesFor(activeInstances, effectiveFilters),
                plantMap = plantMap,
                seasonMatchByPlantId = seasonMatchByPlantId,
                spatialObjects = base.objects,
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
        activeInstances: List<PlantInstance>,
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
            spatialObjects = base.objects,
            plantInstances = activeInstances,
            hasValidCoordinates = garden.evaluateLocationCompleteness().hasValidCoordinates,
        )

    private fun computeExcludedLifecycles(
        activeInstances: List<PlantInstance>,
        filters: MapFilterState,
    ): Set<PlantInstanceLifecycle> =
        activeInstances
            .mapNotNull { it.lifecycle }
            .filterTo(mutableSetOf()) { !MapShapeBuilder.isLifecycleEnabled(it, filters) }
            .apply {
                if (!filters.showHistoricalPlants) addAll(MapShapeBuilder.PAST_LIFECYCLES)
                if (!filters.showPlannedPlants) add(PlantInstanceLifecycle.PLANNED)
            }

    private fun emptyOverlayData(): MapOverlayData =
        MapOverlayData(
            measurements = emptyList(),
            observations = emptyList(),
            soilRecords = emptyList(),
            activities = emptyList(),
            problems = emptyList(),
            experiments = emptyList(),
            experimentLinks = emptyList(),
            plantHistoryBySpaceId = emptyMap(),
            planTargets = emptyList(),
            recommendations = emptyList(),
        )

    private companion object {
        const val TAG = "GardenMapViewModel"
        val OVERLAYS_REQUIRING_DETAIL_DATA =
            setOf(
                MapThematicOverlay.SOIL,
                MapThematicOverlay.LIGHT,
                MapThematicOverlay.WATER,
                MapThematicOverlay.PROBLEMS,
                MapThematicOverlay.EXPERIMENTS,
                MapThematicOverlay.CAPACITY,
            )
    }
}
