package com.mytuin.gardenplanner.ui.garden

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.ExperimentLink
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.garden.SoilRecord
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.model.garden.evaluateLocationCompleteness
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.recommendations.SoilProfileEstimator
import com.mytuin.gardenplanner.domain.repository.ActivityRepository
import com.mytuin.gardenplanner.domain.repository.ExperimentRepository
import com.mytuin.gardenplanner.domain.repository.MeasurementRepository
import com.mytuin.gardenplanner.domain.repository.ObservationRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.repository.ProblemRepository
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
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.InfrastructureType
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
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
            _filterState.update { it.copy(activeOverlay = overlay) }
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

        private data class BaseMapData(
            val areas: List<Area>,
            val objects: List<SpatialObject>,
            val spaces: List<GrowingSpace>,
            val instances: List<PlantInstance>,
            val plants: List<Plant>,
            val cultivars: List<Cultivar>,
            val temporalFacts: List<PlantTemporalFact>,
        )

        private data class OverlayData(
            val measurements: List<Measurement>,
            val observations: List<Observation>,
            val soilRecords: List<SoilRecord>,
            val activities: List<Activity>,
            val problems: List<Problem>,
            val experiments: List<Experiment>,
            val experimentLinks: List<ExperimentLink>,
        )

        private fun gardenFlow(garden: Garden): Flow<GardenMapUiState> {
            val plantCatalogFlow =
                combine(
                    observePlants(),
                    plantRepository.observeAllCultivars(),
                ) { plants, cultivars ->
                    Triple(plants, cultivars, runCatching { plantRepository.getAllTemporalFacts() }.getOrDefault(emptyList()))
                }
            val baseMapDataFlow =
                combine(
                    observeAreasInGarden(garden.id),
                    observeSpatialObjectsInGarden(garden.id),
                    observeGrowingSpacesInGarden(garden.id),
                    observePlantInstancesInGarden(garden.id),
                    plantCatalogFlow,
                ) { areas, objects, spaces, instances, catalog ->
                    BaseMapData(areas, objects, spaces, instances, catalog.first, catalog.second, catalog.third)
                }

            val experimentsWithLinksFlow =
                combine(
                    experimentRepository.observeExperimentsInGarden(garden.id),
                    experimentRepository.observeLinksInGarden(garden.id),
                ) { experiments, links ->
                    experiments to links
                }

            val overlayDataFlow =
                combine(
                    combine(
                        measurementRepository.observeMeasurementsInGarden(garden.id),
                        observationRepository.observeObservationsInGarden(garden.id),
                        soilRecordRepository.observeSoilRecordsInGarden(garden.id),
                    ) { measurements, observations, soilRecords ->
                        Triple(measurements, observations, soilRecords)
                    },
                    combine(
                        activityRepository.observeActivitiesInGarden(garden.id),
                        problemRepository.observeProblemsInGarden(garden.id),
                        experimentsWithLinksFlow,
                    ) { activities, problems, expPair ->
                        Triple(activities, problems, expPair)
                    },
                ) { soilTriple, eventTriple ->
                    OverlayData(
                        measurements = soilTriple.first,
                        observations = soilTriple.second,
                        soilRecords = soilTriple.third,
                        activities = eventTriple.first,
                        problems = eventTriple.second,
                        experiments = eventTriple.third.first,
                        experimentLinks = eventTriple.third.second,
                    )
                }

            return combine(baseMapDataFlow, overlayDataFlow, gardens, _filterState) { base, overlay, gardenList, filters ->
                buildState(garden, base, overlay, gardenList, filters)
            }
        }

        private fun buildState(
            garden: Garden,
            base: BaseMapData,
            overlay: OverlayData,
            gardenList: List<Garden>,
            filters: MapFilterState,
        ): GardenMapUiState {
            val plantMap = base.plants.associateBy { it.id }
            val cultivarMap = base.cultivars.associateBy { it.id }
            val activeInstances = base.instances.filter { it.status == RecordStatus.ACTIVE }
            val nowMillis = clock.nowMillis()
            val seasonMatchByPlantId = MapFilterMetadataBuilder.computeSeasonMatches(garden, base.temporalFacts, nowMillis)
            val filterOptions = MapFilterMetadataBuilder.buildFilterOptions(activeInstances, plantMap, cultivarMap)
            val effectiveFilters =
                MapFilterMetadataBuilder.sanitizeFilters(
                    filters = filters,
                    validAreaIds = base.areas.mapTo(mutableSetOf()) { it.id },
                    options = filterOptions,
                )
            val (tagsBySpaceId, tagsByAreaId) =
                buildFilterTagMaps(base.spaces, activeInstances, plantMap, seasonMatchByPlantId)
            val overlayContext =
                buildOverlayContext(garden, nowMillis, overlay, activeInstances, plantMap)
            val spaceCountByAreaId =
                base.spaces
                    .mapNotNull { it.areaId }
                    .groupingBy { it }
                    .eachCount()
            val allShapes =
                buildBaseShapes(base.areas, base.objects, spaceCountByAreaId, tagsByAreaId) +
                    buildSpaceShapes(
                        spaces = base.spaces,
                        activeInstances = activeInstances,
                        plantMap = plantMap,
                        activeOverlay = effectiveFilters.activeOverlay,
                        overlayContext = overlayContext,
                        tagsBySpaceId = tagsBySpaceId,
                    ) +
                    buildPlantShapes(base.spaces, activeInstances, plantMap, cultivarMap, seasonMatchByPlantId, effectiveFilters)

            if (allShapes.isEmpty()) return GardenMapUiState.NoGeometries
            val visibleShapes = allShapes.filter { effectiveFilters.isShapeVisible(it) }
            if (visibleShapes.isEmpty()) return GardenMapUiState.AllLayersHidden
            return GardenMapUiState.Ready(
                gardenName = garden.name,
                origin = originOf(garden),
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
            )
        }

        private fun buildFilterTagMaps(
            spaces: List<GrowingSpace>,
            activeInstances: List<PlantInstance>,
            plantMap: Map<String, Plant>,
            seasonMatchByPlantId: Map<String, MapSeasonMatch>,
        ): Pair<Map<String, List<SpacePlantFilterTag>>, Map<String, List<SpacePlantFilterTag>>> {
            val tagsBySpaceId =
                activeInstances
                    .filter { it.growingSpaceId != null }
                    .groupBy { it.growingSpaceId.orEmpty() }
                    .mapValues { (_, list) ->
                        list.map { MapFilterMetadataBuilder.tagForInstance(it, plantMap, seasonMatchByPlantId) }
                    }
            val tagsByAreaId =
                spaces
                    .filter { it.areaId != null }
                    .groupBy { it.areaId.orEmpty() }
                    .mapValues { (_, areaSpaces) -> areaSpaces.flatMap { tagsBySpaceId[it.id].orEmpty() } }
            return tagsBySpaceId to tagsByAreaId
        }

        private fun buildOverlayContext(
            garden: Garden,
            nowMillis: Long,
            overlay: OverlayData,
            activeInstances: List<PlantInstance>,
            plantMap: Map<String, Plant>,
        ): MapOverlayContext =
            MapOverlayContext(
                hemisphere = garden.hemisphere,
                nowMillis = nowMillis,
                measurements = overlay.measurements,
                observations = overlay.observations,
                soilRecords = overlay.soilRecords,
                activities = overlay.activities,
                activeInstances = activeInstances,
                plantMap = plantMap,
                problems = overlay.problems,
                experiments = overlay.experiments,
                experimentLinks = overlay.experimentLinks,
                zoneId = garden.resolvedZoneId(),
            )

        private fun buildBaseShapes(
            areas: List<Area>,
            objects: List<SpatialObject>,
            spaceCountByAreaId: Map<String, Int>,
            tagsByAreaId: Map<String, List<SpacePlantFilterTag>>,
        ): List<MapShape> =
            areas.mapNotNull { area ->
                area.geometry?.let { geom ->
                    MapShape(
                        id = area.id,
                        kind =
                            MapShapeKind.Area(
                                name = area.name,
                                areaType = area.areaType,
                                description = area.description,
                                spaceCount = spaceCountByAreaId[area.id] ?: 0,
                                containedPlantTags = tagsByAreaId[area.id].orEmpty(),
                            ),
                        geometry = geom,
                    )
                }
            } +
                objects.map { obj ->
                    MapShape(
                        id = obj.id,
                        kind = MapShapeKind.SpatialObject(obj.objectType, obj.name.orEmpty(), areaId = obj.areaId),
                        geometry = obj.geometry,
                    )
                }

        @Suppress("LongParameterList")
        private fun buildSpaceShapes(
            spaces: List<GrowingSpace>,
            activeInstances: List<PlantInstance>,
            plantMap: Map<String, Plant>,
            activeOverlay: MapThematicOverlay,
            overlayContext: MapOverlayContext,
            tagsBySpaceId: Map<String, List<SpacePlantFilterTag>>,
        ): List<MapShape> {
            val currentInstances = activeInstances.filter { it.lifecycle !in PAST_LIFECYCLES }
            val instancesBySpaceId = currentInstances.groupBy { it.growingSpaceId }
            return spaces.mapNotNull { space ->
                val geometry = space.geometry ?: return@mapNotNull null
                val crops =
                    instancesBySpaceId[space.id].orEmpty().map { instance ->
                        val name = instance.name ?: plantMap[instance.plantId]?.canonicalName ?: "Plant"
                        val qty = instance.quantity?.let { " ($it)" } ?: ""
                        "$name$qty"
                    }
                val visual =
                    MapThematicOverlayEvaluator.evaluateSpace(
                        overlay = activeOverlay,
                        space = space,
                        context = overlayContext,
                        soilEstimator = soilProfileEstimator,
                    )
                MapShape(
                    id = space.id,
                    kind =
                        MapShapeKind.GrowingSpace(
                            type = space.spaceType,
                            plantNames = crops,
                            name = space.name,
                            thematicStyle = visual?.style,
                            overlayBadge = visual?.badge,
                            areaId = space.areaId,
                            containedPlantTags = tagsBySpaceId[space.id].orEmpty(),
                        ),
                    geometry = geometry,
                )
            }
        }

        @Suppress("LongParameterList")
        private fun buildPlantShapes(
            spaces: List<GrowingSpace>,
            activeInstances: List<PlantInstance>,
            plantMap: Map<String, Plant>,
            cultivarMap: Map<String, Cultivar>,
            seasonMatchByPlantId: Map<String, MapSeasonMatch>,
            filters: MapFilterState,
        ): List<MapShape> {
            val spacesById = spaces.associateBy { it.id }
            val unpositionedBySpace =
                activeInstances
                    .filter { instance ->
                        isLifecycleEnabled(instance.lifecycle, filters) &&
                            instance.geometry == null &&
                            instance.growingSpaceId != null
                    }.groupBy { it.growingSpaceId.orEmpty() }

            return activeInstances.mapNotNull { instance ->
                val geom =
                    instance.geometry ?: computeDistributedPlacement(instance, spaces, unpositionedBySpace)
                        ?: return@mapNotNull null
                val plant = plantMap[instance.plantId]
                val cultivar = instance.cultivarId?.let { cultivarMap[it] }
                MapShape(
                    id = instance.id,
                    kind =
                        MapShapeKind.Plant(
                            plantName = formatPlantLabel(instance, plant),
                            isPlanned = instance.lifecycle == PlantInstanceLifecycle.PLANNED,
                            isHistorical = instance.lifecycle in PAST_LIFECYCLES,
                            growingSpaceId = instance.growingSpaceId,
                            areaId = instance.growingSpaceId?.let { spacesById[it]?.areaId },
                            plantId = instance.plantId,
                            canonicalPlantName = plant?.canonicalName,
                            plantFamily = plant?.family,
                            cultivarId = instance.cultivarId,
                            cultivarName = cultivar?.name,
                            seasonMatch = seasonMatchByPlantId[instance.plantId] ?: MapSeasonMatch.NONE,
                        ),
                    geometry = geom,
                )
            }
        }

        private fun isLifecycleEnabled(
            lifecycle: PlantInstanceLifecycle?,
            filters: MapFilterState,
        ): Boolean =
            when {
                lifecycle in PAST_LIFECYCLES -> filters.showHistoricalPlants
                lifecycle == PlantInstanceLifecycle.PLANNED -> filters.showPlannedPlants
                else -> filters.showActivePlants
            }

        private fun formatPlantLabel(
            instance: PlantInstance,
            plant: Plant?,
        ): String {
            val baseName = instance.name ?: plant?.canonicalName ?: "Plant"
            val qtySuffix = instance.quantity?.takeIf { it > 1 }?.let { " ($it)" } ?: ""
            return "$baseName$qtySuffix"
        }

        private fun computeDistributedPlacement(
            instance: PlantInstance,
            spaces: List<GrowingSpace>,
            unpositionedBySpace: Map<String, List<PlantInstance>>,
        ): Geometry? {
            val spaceId = instance.growingSpaceId ?: return null
            val spaceGeom = spaces.firstOrNull { it.id == spaceId }?.geometry ?: return null
            val peers = unpositionedBySpace[spaceId].orEmpty()
            val index = peers.indexOfFirst { it.id == instance.id }.coerceAtLeast(0)
            val total = peers.size.coerceAtLeast(1)
            return MapEditorGeometryOps.distributedPointInGeometry(spaceGeom, index, total)?.let { Geometry.Point(it) }
        }

        private fun originOf(garden: Garden): Wgs84 {
            val completeness = garden.evaluateLocationCompleteness()
            val lat = garden.latitude
            val lon = garden.longitude
            return if (completeness.hasValidCoordinates && lat != null && lon != null) {
                Wgs84(latitude = lat, longitude = lon)
            } else {
                Wgs84(latitude = FALLBACK_LATITUDE, longitude = FALLBACK_LONGITUDE)
            }
        }

        private companion object {
            const val FALLBACK_LATITUDE = -43.5321
            const val FALLBACK_LONGITUDE = 172.6362
            val PAST_LIFECYCLES =
                setOf(
                    PlantInstanceLifecycle.HARVESTED,
                    PlantInstanceLifecycle.REMOVED,
                    PlantInstanceLifecycle.FAILED,
                    PlantInstanceLifecycle.COMPLETED,
                )
        }
    }
