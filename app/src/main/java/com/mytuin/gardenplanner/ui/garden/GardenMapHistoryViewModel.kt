package com.mytuin.gardenplanner.ui.garden

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceHistoryRepository
import com.mytuin.gardenplanner.domain.repository.PlantInstanceHistoryRepository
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
        private val growingSpaceHistoryRepository: GrowingSpaceHistoryRepository,
        private val spatialObjectHistoryRepository: SpatialObjectHistoryRepository,
        private val plantInstanceHistoryRepository: PlantInstanceHistoryRepository,
        private val clock: Clock,
    ) : ViewModel() {
        private val requestedTime = MutableStateFlow<Long?>(null)
        private val selectedSpaceFilter = MutableStateFlow<String?>(null)
        private val nowRefreshTrigger = MutableStateFlow(0)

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
            combine(baseState, requestedTime, selectedSpaceFilter) { base, time, spaceFilterId ->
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
                        )
                    }
                    else -> base
                }
            }.catch { emit(GardenMapHistoryUiState.Error) }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                    initialValue = GardenMapHistoryUiState.Loading,
                )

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

        private fun gardenFlow(garden: Garden): Flow<GardenMapHistoryUiState> =
            combine(
                observeGrowingSpacesInGarden(garden.id, includeArchived = true),
                observeSpatialObjectsInGarden(garden.id, includeArchived = true),
                observePlantInstancesInGarden(garden.id, includeArchived = true),
                observePlants(),
                nowRefreshTrigger,
            ) { spaces, objects, plantInstances, plants, _ ->
                val plantMap = plants.associateBy { it.id }
                val spaceMap = spaces.associateBy { it.id }

                val spaceSnapshots =
                    spaces.map { space ->
                        GrowingSpaceHistorySnapshot(
                            id = space.id,
                            type = space.spaceType,
                            createdAt = space.createdAt,
                            currentGeometry = space.geometry,
                            history = growingSpaceHistoryRepository.getHistoryForSpace(space.id),
                            name = space.name,
                        )
                    }
                val objectSnapshots =
                    objects.map { obj ->
                        SpatialObjectHistorySnapshot(
                            id = obj.id,
                            type = obj.objectType,
                            createdAt = obj.createdAt,
                            currentGeometry = obj.geometry,
                            history = spatialObjectHistoryRepository.getHistoryForObject(obj.id),
                            name = obj.name ?: obj.objectType.id,
                        )
                    }
                val zoneId = garden.resolvedZoneId()
                val plantingSnapshots =
                    plantInstances.map { instance ->
                        buildPlantingSnapshot(instance, plantMap, spaceMap, zoneId)
                    }

                val now = clock.nowMillis()
                val timeline = GardenHistoryTimeline.build(now, spaceSnapshots, objectSnapshots, plantingSnapshots, zoneId)
                when {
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
                        )
                }
            }

        private suspend fun buildPlantingSnapshot(
            instance: PlantInstance,
            plantMap: Map<String, Plant>,
            spaceMap: Map<String, GrowingSpace>,
            zoneId: ZoneId,
        ): PlantingHistorySnapshot {
            val startMillis = resolvePlantingStartMillis(instance, zoneId)
            val effectiveEnd = resolvePlantingEndMillis(instance, zoneId, startMillis)
            val species = plantMap[instance.plantId]
            return PlantingHistorySnapshot(
                id = instance.id,
                plantName = instance.name ?: species?.canonicalName ?: "Plant",
                cultivarName = null,
                activeFromMillis = startMillis,
                activeUntilMillis = effectiveEnd,
                isPlanned = instance.lifecycle == PlantInstanceLifecycle.PLANNED,
                currentSpaceId = instance.growingSpaceId,
                currentSpaceName = instance.growingSpaceId?.let { spaceMap[it]?.name },
                currentGeometry = instance.geometry,
                locationHistory = plantInstanceHistoryRepository.getHistoryFor(instance.id),
                lifecycle = instance.lifecycle,
                dateSummary = instance.plantedDate?.date?.toString() ?: instance.plannedDate?.date?.toString(),
                plantId = instance.plantId,
                canonicalPlantName = species?.canonicalName,
                plantFamily = species?.family,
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

        private fun originOf(garden: Garden): Wgs84 =
            Wgs84(
                latitude = garden.latitude ?: FALLBACK_LATITUDE,
                longitude = garden.longitude ?: FALLBACK_LONGITUDE,
            )

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
            const val FALLBACK_LATITUDE = -43.5321
            const val FALLBACK_LONGITUDE = 172.6362
            val PAST_LIFECYCLES =
                setOf(
                    PlantInstanceLifecycle.REMOVED,
                    PlantInstanceLifecycle.FAILED,
                    PlantInstanceLifecycle.COMPLETED,
                )
        }
    }
