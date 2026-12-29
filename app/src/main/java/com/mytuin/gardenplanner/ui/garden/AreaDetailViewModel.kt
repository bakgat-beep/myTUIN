package com.mytuin.gardenplanner.ui.garden

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.repository.ActivityRepository
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.GardenRepository
import com.mytuin.gardenplanner.domain.repository.MeasurementRepository
import com.mytuin.gardenplanner.domain.repository.ObservationRepository
import com.mytuin.gardenplanner.domain.usecases.garden.ArchiveArea
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveArea
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGrowingSpacesInGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveSpatialObjectsInGarden
import com.mytuin.gardenplanner.domain.usecases.garden.RestoreArea
import com.mytuin.gardenplanner.domain.usecases.garden.UpdateArea
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import com.mytuin.gardenplanner.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.ZoneId
import java.time.ZoneOffset
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("LongParameterList")
@HiltViewModel
class AreaDetailViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        observeArea: ObserveArea,
        observeGrowingSpacesInGarden: ObserveGrowingSpacesInGarden,
        observeSpatialObjectsInGarden: ObserveSpatialObjectsInGarden,
        private val gardenRepository: GardenRepository,
        activityRepository: ActivityRepository,
        observationRepository: ObservationRepository,
        measurementRepository: MeasurementRepository,
        displayPreferencesRepository: DisplayPreferencesRepository,
        private val updateArea: UpdateArea,
        private val archiveArea: ArchiveArea,
        private val restoreArea: RestoreArea,
    ) : ViewModel() {
        private val areaId: String =
            checkNotNull(savedStateHandle[Routes.AREA_DETAIL_ARG_AREA_ID]) {
                "AreaDetailViewModel requires areaId nav argument"
            }

        private val observeArea: ObserveArea = observeArea
        private val observeGrowingSpacesInGarden: ObserveGrowingSpacesInGarden = observeGrowingSpacesInGarden
        private val observeSpatialObjectsInGarden: ObserveSpatialObjectsInGarden = observeSpatialObjectsInGarden
        private val activityRepository: ActivityRepository = activityRepository
        private val observationRepository: ObservationRepository = observationRepository
        private val measurementRepository: MeasurementRepository = measurementRepository
        private val displayPreferencesRepository: DisplayPreferencesRepository = displayPreferencesRepository

        private val _uiState = MutableStateFlow(AreaDetailUiState())
        val uiState: StateFlow<AreaDetailUiState> = _uiState.asStateFlow()
        private var observeJob: Job? = null
        internal var computeDispatcher: CoroutineDispatcher = Dispatchers.Default

        init {
            observeAreaData()
        }

        fun retry() {
            _uiState.update { it.copy(isLoading = true, loadError = false) }
            observeAreaData()
        }

        private fun observeAreaData() {
            observeJob?.cancel()
            observeJob =
                viewModelScope.launch {
                    observeArea(areaId)
                        .flatMapLatest(::observeAreaInputs)
                        .catch { e ->
                            Log.w(TAG, "Failed to observe area $areaId", e)
                            _uiState.update { it.copy(isLoading = false, loadError = true) }
                        }.collect(::applyAreaInputs)
                }
        }

        private fun observeAreaInputs(area: Area?) =
            if (area == null) {
                flowOf(AreaDetailInputs(area = null))
            } else {
                val childrenFlow =
                    combine(
                        gardenRepository.observeGarden(area.gardenId),
                        observeGrowingSpacesInGarden(area.gardenId),
                        observeSpatialObjectsInGarden(area.gardenId),
                        displayPreferencesRepository.preferences,
                    ) { garden, spaces, spatialObjects, prefs ->
                        AreaChildrenBundle(
                            zoneId = garden.resolvedZoneId(),
                            spaces = spaces.filter { it.areaId == area.id },
                            spatialObjects = spatialObjects.filter { it.areaId == area.id },
                            unitSystem = prefs.unitSystem,
                        )
                    }
                val recordsFlow =
                    combine(
                        activityRepository.observeActivitiesInGarden(area.gardenId),
                        observationRepository.observeObservationsInGarden(area.gardenId),
                        measurementRepository.observeMeasurementsInGarden(area.gardenId),
                    ) { activities, observations, measurements ->
                        Triple(
                            activities.filter { it.areaId == area.id && it.activityType != ActivityType.OBSERVATION },
                            observations.filter { it.areaId == area.id },
                            measurements.filter { it.areaId == area.id },
                        )
                    }
                combine(childrenFlow, recordsFlow) { children, records ->
                    AreaDetailInputs(
                        area = area,
                        zoneId = children.zoneId,
                        spaces = children.spaces,
                        spatialObjects = children.spatialObjects,
                        unitSystem = children.unitSystem,
                        activities = records.first,
                        observations = records.second,
                        measurements = records.third,
                    )
                }.flowOn(computeDispatcher)
            }

        private fun applyAreaInputs(inputs: AreaDetailInputs) {
            val area = inputs.area
            if (area == null) {
                _uiState.update { it.copy(area = null, isLoading = false, loadError = true) }
                return
            }
            val computed = area.geometry?.let(MapEditorGeometryOps::dimensionsOf)
            val box = area.geometry?.let(MapEditorGeometryOps::boundingBoxOf)
            val timeline =
                buildTimelineEntries(
                    activities = inputs.activities,
                    observations = inputs.observations,
                    measurements = inputs.measurements,
                    unitSystem = inputs.unitSystem,
                    zoneId = inputs.zoneId,
                )
            _uiState.update { state ->
                state.copy(
                    area = area,
                    growingSpaces = inputs.spaces,
                    spatialObjects = inputs.spatialObjects,
                    timelineEntries = timeline,
                    unitSystem = inputs.unitSystem,
                    zoneId = inputs.zoneId,
                    boundingWidthMetres = computed?.widthMetres ?: box?.width,
                    boundingLengthMetres = computed?.lengthMetres ?: box?.height,
                    areaSquareMetres = computed?.areaSquareMetres,
                    isLoading = false,
                    loadError = false,
                )
            }
        }

        fun openEditDialog() {
            _uiState.update { it.copy(showEditDialog = true, editError = null) }
        }

        fun closeEditDialog() {
            _uiState.update { it.copy(showEditDialog = false, editError = null) }
        }

        fun saveEdit(
            name: String,
            areaType: AreaType,
            description: String?,
        ) {
            val trimmed = name.trim()
            if (trimmed.isEmpty()) {
                _uiState.update { it.copy(editError = AreaDetailError.NAME_EMPTY) }
                return
            }
            viewModelScope.launch {
                try {
                    updateArea.updateFields(
                        areaId = areaId,
                        name = trimmed,
                        areaType = areaType,
                        description = description,
                    )
                    _uiState.update { it.copy(showEditDialog = false, editError = null) }
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to update area $areaId", e)
                    _uiState.update { it.copy(editError = AreaDetailError.UPDATE_FAILED) }
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to update area $areaId", e)
                    _uiState.update { it.copy(editError = AreaDetailError.UPDATE_FAILED) }
                }
            }
        }

        fun archive() {
            viewModelScope.launch {
                try {
                    archiveArea(areaId)
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to archive area $areaId", e)
                    _uiState.update { it.copy(actionError = AreaDetailError.ARCHIVE_FAILED) }
                }
            }
        }

        fun restore() {
            viewModelScope.launch {
                try {
                    restoreArea(areaId)
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to restore area $areaId", e)
                    _uiState.update { it.copy(actionError = AreaDetailError.RESTORE_FAILED) }
                }
            }
        }

        fun clearActionError() {
            _uiState.update { it.copy(actionError = null) }
        }

        private fun buildTimelineEntries(
            activities: List<Activity>,
            observations: List<Observation>,
            measurements: List<Measurement>,
            unitSystem: UnitSystem,
            zoneId: ZoneId,
        ): List<AreaTimelineEntry> {
            val activityEntries =
                activities.map { activity ->
                    AreaTimelineEntry(
                        id = "act_${activity.id}",
                        kind = AreaTimelineKind.ActivityEntry(activity.activityType, activity.detail),
                        timestampMillis = activity.occurredAt,
                        summary = activity.notes.orEmpty(),
                    )
                }
            val observationEntries =
                observations.map { obs ->
                    AreaTimelineEntry(
                        id = "obs_${obs.id}",
                        kind = AreaTimelineKind.ObservationEntry(obs.observationType),
                        timestampMillis = obs.observedAt,
                        summary = obs.notes.orEmpty(),
                    )
                }
            val measurementEntries =
                measurements.map { meas ->
                    val millis = meas.measuredAt.toEpochMillis(zoneId)
                    val formatted = UnitConverter.formatMeasurement(meas.value, meas.unit, unitSystem)
                    AreaTimelineEntry(
                        id = "meas_${meas.id}",
                        kind = AreaTimelineKind.MeasurementEntry(meas.property, formatted),
                        timestampMillis = millis,
                        summary = meas.notes.orEmpty(),
                    )
                }
            return (activityEntries + observationEntries + measurementEntries)
                .sortedByDescending { it.timestampMillis }
                .take(MAX_TIMELINE_ITEMS)
        }

        private fun com.mytuin.gardenplanner.domain.model.garden.KnownDate.toEpochMillis(zoneId: ZoneId = ZoneOffset.UTC): Long =
            date
                .atStartOfDay(zoneId)
                .toInstant()
                .toEpochMilli()

        private data class AreaChildrenBundle(
            val zoneId: ZoneId,
            val spaces: List<GrowingSpace>,
            val spatialObjects: List<SpatialObject>,
            val unitSystem: UnitSystem,
        )

        private data class AreaDetailInputs(
            val area: Area?,
            val zoneId: ZoneId = ZoneOffset.UTC,
            val spaces: List<GrowingSpace> = emptyList(),
            val spatialObjects: List<SpatialObject> = emptyList(),
            val unitSystem: UnitSystem = UnitSystem.DEFAULT,
            val activities: List<Activity> = emptyList(),
            val observations: List<Observation> = emptyList(),
            val measurements: List<Measurement> = emptyList(),
        )

        private companion object {
            const val TAG = "AreaDetailViewModel"
            const val MAX_TIMELINE_ITEMS = 15
        }
    }
