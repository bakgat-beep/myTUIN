package com.mytuin.gardenplanner.ui.garden

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.PlantInstanceHistory
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.model.garden.evaluateLocationCompleteness
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceHistoryRepository
import com.mytuin.gardenplanner.domain.repository.PlantInstanceHistoryRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.repository.SpatialObjectHistoryRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGrowingSpacesInGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveSpatialObjectsInGarden
import com.mytuin.gardenplanner.domain.usecases.plant.ObservePlantInstancesInGarden
import com.mytuin.gardenplanner.domain.usecases.plant.ObservePlants
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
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

/**
 * Garden history ViewModel (Step 9i + "What was planted here?").
 */
@Suppress("LongParameterList")
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class GardenMapHistoryViewModel
    @Inject
    constructor(
        observeActiveGarden: ObserveActiveGarden,
        private val observeGrowingSpacesInGarden: ObserveGrowingSpacesInGarden,
        private val observeSpatialObjectsInGarden: ObserveSpatialObjectsInGarden,
        private val observePlantInstancesInGarden: ObservePlantInstancesInGarden,
        private val observePlants: ObservePlants,
        private val plantRepository: PlantRepository,
        private val growingSpaceHistoryRepository: GrowingSpaceHistoryRepository,
        private val spatialObjectHistoryRepository: SpatialObjectHistoryRepository,
        private val plantInstanceHistoryRepository: PlantInstanceHistoryRepository,
        private val displayPreferencesRepository: DisplayPreferencesRepository,
        private val clock: Clock,
    ) : ViewModel() {
        private val requestedTime = MutableStateFlow<Long?>(null)
        private val selectedSpaceFilter = MutableStateFlow<String?>(null)
        private val nowRefreshTrigger = MutableStateFlow(0)
        private val retryTrigger = MutableStateFlow(0)

        private val baseState: Flow<GardenMapHistoryUiState> =
            observeActiveGarden()
                .flatMapLatest { garden ->
                    if (garden == null) {
                        flowOf<GardenMapHistoryUiState>(GardenMapHistoryUiState.NoGarden)
                    } else {
                        gardenFlow(garden)
                    }
                }

        val uiState: StateFlow<GardenMapHistoryUiState> =
            retryTrigger
                .flatMapLatest {
                    combine(
                        baseState,
                        requestedTime,
                        selectedSpaceFilter,
                        displayPreferencesRepository.preferences,
                    ) { base, time, spaceFilterId, prefs ->
                        when (base) {
                            is GardenMapHistoryUiState.Ready -> {
                                val t =
                                    (time ?: base.timeline.maxTime)
                                        .coerceIn(base.timeline.minTime, base.timeline.maxTime)
                                val plantings = base.timeline.plantingsAt(t)
                                val filteredPlantings =
                                    if (spaceFilterId == null) {
                                        plantings
                                    } else {
                                        plantings.filter { it.growingSpaceId == spaceFilterId }
                                    }
                                base.copy(
                                    currentTime = t,
                                    shapes = base.timeline.shapesAt(t),
                                    plantingsAtTime = filteredPlantings,
                                    selectedSpaceFilterId = spaceFilterId,
                                    mapBasemap = prefs.mapBasemap,
                                )
                            }
                            else -> base
                        }
                    }.catch { e ->
                        Log.w("GardenMapHistoryVM", "Failed to observe map history", e)
                        emit(GardenMapHistoryUiState.Error)
                    }
                }.stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                    initialValue = GardenMapHistoryUiState.Loading,
                )

        fun retry() {
            retryTrigger.update { it + 1 }
        }

        fun setTime(t: Long) {
            requestedTime.value = t
        }

        fun jumpToNow() {
            nowRefreshTrigger.value += 1
            requestedTime.value = Long.MAX_VALUE
        }

        fun setSpaceFilter(spaceId: String?) {
            selectedSpaceFilter.value = spaceId
        }

        private fun gardenFlow(garden: Garden): Flow<GardenMapHistoryUiState> {
            val catalogFlow =
                combine(
                    observePlants(),
                    plantRepository.observeAllCultivars(),
                ) { plants, cultivars -> plants to cultivars }
            return combine(
                observeGrowingSpacesInGarden(garden.id, includeArchived = true),
                observeSpatialObjectsInGarden(garden.id, includeArchived = true),
                observePlantInstancesInGarden(garden.id, includeArchived = true),
                catalogFlow,
                nowRefreshTrigger,
            ) { spaces, objects, plantInstances, catalog, _ ->
                buildHistoryUiState(garden, spaces, objects, plantInstances, catalog.first, catalog.second)
            }
        }

        private suspend fun buildHistoryUiState(
            garden: Garden,
            spaces: List<GrowingSpace>,
            objects: List<SpatialObject>,
            plantInstances: List<PlantInstance>,
            plants: List<Plant>,
            cultivars: List<Cultivar>,
        ): GardenMapHistoryUiState {
            val plantMap = plants.associateBy { it.id }
            val cultivarMap = cultivars.associateBy { it.id }
            val spaceMap = spaces.associateBy { it.id }
            val spaceHistoryById = growingSpaceHistoryRepository.getHistoryForGarden(garden.id).groupBy { it.growingSpaceId }
            val objectHistoryById = spatialObjectHistoryRepository.getHistoryForGarden(garden.id).groupBy { it.spatialObjectId }
            val plantHistoryById = plantInstanceHistoryRepository.getHistoryForGarden(garden.id).groupBy { it.plantInstanceId }

            val spaceSnapshots = spaces.map { it.toHistorySnapshot(spaceHistoryById[it.id].orEmpty()) }
            val objectSnapshots = objects.map { it.toHistorySnapshot(objectHistoryById[it.id].orEmpty()) }
            val zoneId = garden.resolvedZoneId()
            val plantingSnapshots =
                plantInstances.map { instance ->
                    buildPlantingSnapshot(
                        instance = instance,
                        plantMap = plantMap,
                        cultivarMap = cultivarMap,
                        spaceMap = spaceMap,
                        locationHistory = plantHistoryById[instance.id].orEmpty(),
                        zoneId = zoneId,
                    )
                }

            val timeline = GardenHistoryTimeline.build(clock.nowMillis(), spaceSnapshots, objectSnapshots, plantingSnapshots, zoneId)
            return when {
                timeline == null -> GardenMapHistoryUiState.NoShapes
                !timeline.hasAnyHistory -> GardenMapHistoryUiState.NoHistory
                else ->
                    GardenMapHistoryUiState.Ready(
                        gardenName = garden.name,
                        origin = originOf(garden),
                        timeline = timeline,
                        currentTime = timeline.maxTime,
                        shapes = timeline.shapesAt(timeline.maxTime),
                        viewport = timeline.viewport,
                        plantingsAtTime = timeline.plantingsAt(timeline.maxTime),
                        spaceFilterOptions = spaces.map { it.id to it.name }.sortedBy { it.second },
                        zoneId = zoneId,
                        hasValidCoordinates = garden.evaluateLocationCompleteness().hasValidCoordinates,
                    )
            }
        }

        private fun GrowingSpace.toHistorySnapshot(history: List<com.mytuin.gardenplanner.domain.model.garden.GrowingSpaceHistory>) =
            GrowingSpaceHistorySnapshot(
                id = id,
                type = spaceType,
                createdAt = createdAt,
                currentGeometry = geometry,
                history = history,
                name = name,
                isArchived = status == RecordStatus.ARCHIVED,
                archivedAt = if (status == RecordStatus.ARCHIVED) updatedAt else null,
            )

        private fun SpatialObject.toHistorySnapshot(history: List<com.mytuin.gardenplanner.domain.model.garden.SpatialObjectHistory>) =
            SpatialObjectHistorySnapshot(
                id = id,
                type = objectType,
                createdAt = createdAt,
                currentGeometry = geometry,
                history = history,
                name = name.orEmpty(),
                isArchived = status == RecordStatus.ARCHIVED,
                archivedAt = if (status == RecordStatus.ARCHIVED) updatedAt else null,
            )

        private fun buildPlantingSnapshot(
            instance: PlantInstance,
            plantMap: Map<String, Plant>,
            cultivarMap: Map<String, Cultivar>,
            spaceMap: Map<String, GrowingSpace>,
            locationHistory: List<PlantInstanceHistory>,
            zoneId: ZoneId,
        ): PlantingHistorySnapshot {
            val startMillis = resolvePlantingStartMillis(instance, zoneId)
            val effectiveEnd = resolvePlantingEndMillis(instance, zoneId, startMillis)
            val species = plantMap[instance.plantId]
            val cultivar = instance.cultivarId?.let { cultivarMap[it] }
            return PlantingHistorySnapshot(
                id = instance.id,
                plantName = instance.name ?: species?.canonicalName.orEmpty(),
                cultivarName = cultivar?.name,
                activeFromMillis = startMillis,
                activeUntilMillis = effectiveEnd,
                isPlanned = instance.lifecycle == PlantInstanceLifecycle.PLANNED,
                currentSpaceId = instance.growingSpaceId,
                currentSpaceName = instance.growingSpaceId?.let { spaceMap[it]?.name },
                currentGeometry = instance.geometry,
                locationHistory = locationHistory,
                lifecycle = instance.lifecycle,
                dateSummary = instance.plantedDate?.date?.toString() ?: instance.plannedDate?.date?.toString(),
                plantId = instance.plantId,
                canonicalPlantName = species?.canonicalName,
                plantFamily = species?.family,
                createdAt = instance.createdAt,
            )
        }

        private fun resolvePlantingStartMillis(
            instance: PlantInstance,
            zoneId: ZoneId,
        ): Long {
            val activeDate = instance.plantedDate?.date ?: instance.plannedDate?.date
            val activeFrom = activeDate?.let { localDateToStartOfDayMillis(it, zoneId) } ?: instance.createdAt
            return minOf(activeFrom, instance.createdAt)
        }

        private fun resolvePlantingEndMillis(
            instance: PlantInstance,
            zoneId: ZoneId,
            startMillis: Long,
        ): Long? {
            val isMarkedEnded = instance.status == RecordStatus.ARCHIVED || instance.lifecycle in PAST_LIFECYCLES
            val removedDate = instance.removedDate?.date
            val removedMillis =
                when {
                    removedDate != null -> {
                        val endOfDay = localDateToEndOfDayMillis(removedDate, zoneId)
                        val updatedLocalDate = Instant.ofEpochMilli(instance.updatedAt).atZone(zoneId).toLocalDate()
                        if (isMarkedEnded && removedDate == updatedLocalDate) minOf(endOfDay, instance.updatedAt) else endOfDay
                    }
                    isMarkedEnded -> instance.updatedAt
                    else -> null
                }
            return removedMillis?.let { maxOf(it, startMillis) }
        }

        private fun localDateToStartOfDayMillis(
            date: LocalDate,
            zoneId: ZoneId,
        ): Long =
            date
                .atStartOfDay(zoneId)
                .toInstant()
                .toEpochMilli()

        private fun localDateToEndOfDayMillis(
            date: LocalDate,
            zoneId: ZoneId,
        ): Long =
            date
                .plusDays(1)
                .atStartOfDay(zoneId)
                .toInstant()
                .toEpochMilli() - 1L

        private fun originOf(garden: Garden): Wgs84 {
            val completeness = garden.evaluateLocationCompleteness()
            val lat = garden.latitude
            val lon = garden.longitude
            return if (completeness.hasValidCoordinates && lat != null && lon != null) {
                Wgs84(latitude = lat, longitude = lon)
            } else {
                Wgs84(latitude = MetresToWgs84.FALLBACK_ORIGIN_LAT, longitude = MetresToWgs84.FALLBACK_ORIGIN_LON)
            }
        }

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
            val PAST_LIFECYCLES =
                setOf(
                    PlantInstanceLifecycle.HARVESTED,
                    PlantInstanceLifecycle.REMOVED,
                    PlantInstanceLifecycle.FAILED,
                    PlantInstanceLifecycle.COMPLETED,
                )
        }
    }
