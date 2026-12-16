package com.mytuin.gardenplanner.ui.garden

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.display.DisplayPreferences
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.garden.BedCapacityCalculator
import com.mytuin.gardenplanner.domain.garden.BedCapacitySummary
import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.HarvestLoss
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.recommendations.PlantRecommendationEvaluation
import com.mytuin.gardenplanner.domain.recommendations.PreferenceEffectType
import com.mytuin.gardenplanner.domain.recommendations.SoilProfileEstimator
import com.mytuin.gardenplanner.domain.repository.ActivityRepository
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.GardenRepository
import com.mytuin.gardenplanner.domain.repository.HarvestLossRepository
import com.mytuin.gardenplanner.domain.repository.HarvestRepository
import com.mytuin.gardenplanner.domain.repository.MeasurementRepository
import com.mytuin.gardenplanner.domain.repository.ObservationRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.repository.SoilRecordRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.usecases.garden.ArchiveGrowingSpace
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveArea
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGrowingSpace
import com.mytuin.gardenplanner.domain.usecases.garden.RestoreGrowingSpace
import com.mytuin.gardenplanner.domain.usecases.plant.ObservePlantInstancesInGrowingSpace
import com.mytuin.gardenplanner.domain.usecases.recommendation.EvaluateSpaceRecommendations
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.ui.activity.EditableLogRecord
import com.mytuin.gardenplanner.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("LongParameterList")
@HiltViewModel
class GrowingSpaceDetailViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val observeGrowingSpace: ObserveGrowingSpace,
        private val observeArea: ObserveArea,
        private val archiveGrowingSpace: ArchiveGrowingSpace,
        private val restoreGrowingSpace: RestoreGrowingSpace,
        private val observePlantInstancesInGrowingSpace: ObservePlantInstancesInGrowingSpace,
        private val plantRepository: PlantRepository,
        private val gardenRepository: GardenRepository,
        private val measurementRepository: MeasurementRepository,
        private val observationRepository: ObservationRepository,
        private val soilRecordRepository: SoilRecordRepository,
        private val activityRepository: ActivityRepository,
        private val harvestRepository: HarvestRepository,
        private val harvestLossRepository: HarvestLossRepository,
        private val soilProfileEstimator: SoilProfileEstimator,
        private val evaluateSpaceRecommendations: EvaluateSpaceRecommendations,
        private val displayPreferencesRepository: DisplayPreferencesRepository,
        private val clock: Clock,
    ) : ViewModel() {
        private val growingSpaceId: String =
            checkNotNull(savedStateHandle[Routes.GROWING_SPACE_DETAIL_ARG_ID]) {
                "GrowingSpaceDetailViewModel requires growingSpaceId nav argument"
            }

        private val _uiState = MutableStateFlow(GrowingSpaceDetailUiState())
        val uiState: StateFlow<GrowingSpaceDetailUiState> = _uiState.asStateFlow()

        private val selectedTimelineFilter = MutableStateFlow(SpaceTimelineFilter.ALL)
        private val timelineLimit = MutableStateFlow(MAX_TIMELINE_ITEMS)

        init {
            observeSpaceHeader()
            observePlants()
            observeConditionsAndHistory()
        }

        fun selectTimelineFilter(filter: SpaceTimelineFilter) {
            selectedTimelineFilter.value = filter
        }

        fun showMoreTimelineEvents() {
            timelineLimit.value = Int.MAX_VALUE
        }

        private fun observeSpaceHeader() {
            viewModelScope.launch {
                val spaceFlow = observeGrowingSpace(growingSpaceId)
                val areaFlow =
                    spaceFlow.flatMapLatest { space ->
                        val areaId = space?.areaId
                        if (areaId == null) flowOf(null) else observeArea(areaId)
                    }
                combine(spaceFlow, areaFlow) { space, area -> space to area }
                    .catch { e ->
                        Log.w(TAG, "Failed to observe growing space $growingSpaceId", e)
                        _uiState.update { it.copy(isLoading = false, loadError = true) }
                    }.collect { (space, area) ->
                        _uiState.update {
                            it.copy(space = space, area = area, isLoading = false, loadError = space == null)
                        }
                    }
            }
        }

        private fun observePlants() {
            viewModelScope.launch {
                combine(
                    observePlantInstancesInGrowingSpace(growingSpaceId),
                    plantRepository.observePlants(),
                    plantRepository.observeAllCultivars(),
                ) { instances, allPlants, allCultivars ->
                    val active = instances.filter { it.status == RecordStatus.ACTIVE }
                    val plantsById = allPlants.associateBy { it.id }
                    val cultivarsById = allCultivars.associateBy { it.id }
                    active.map { instance ->
                        val plant = plantsById[instance.plantId]
                        val cultivar = instance.cultivarId?.let { cultivarsById[it] }
                        GrowingSpacePlantItem(
                            instance = instance,
                            plantName = instance.name ?: plant?.canonicalName ?: "Plant",
                            cultivarName = cultivar?.name,
                        )
                    }
                }.catch { e -> Log.w(TAG, "Failed to observe plants in $growingSpaceId", e) }
                    .collect { items -> _uiState.update { it.copy(plants = items) } }
            }
        }

        @OptIn(ExperimentalCoroutinesApi::class)
        private fun observeConditionsAndHistory() {
            viewModelScope.launch {
                val baseSnapshotFlow =
                    observeGrowingSpace(growingSpaceId)
                        .filterNotNull()
                        .flatMapLatest { space -> combineSpaceStreams(space) }
                combine(
                    baseSnapshotFlow,
                    selectedTimelineFilter,
                    timelineLimit,
                ) { snap, filter, limit ->
                    val filtered =
                        if (filter == SpaceTimelineFilter.ALL) {
                            snap.allEvents
                        } else {
                            snap.allEvents.filter { it.category == filter }
                        }
                    Triple(snap, filter, filtered.take(limit) to (filtered.size > limit))
                }.catch { e -> Log.w(TAG, "Failed to observe space conditions for $growingSpaceId", e) }
                    .collect { (snap, filter, page) ->
                        _uiState.update {
                            it.copy(
                                unitSystem = snap.unitSystem,
                                conditionSummary = snap.summary,
                                bedCapacity = snap.bedCapacity,
                                topMatches = snap.topMatches,
                                timelineEvents = page.first,
                                selectedTimelineFilter = filter,
                                totalTimelineEventsCount = snap.allEvents.size,
                                hasMoreTimelineEvents = page.second,
                            )
                        }
                    }
            }
        }

        private fun combineSpaceStreams(space: GrowingSpace): Flow<SpaceConditionSnapshot> =
            combine(
                measurementRepository.observeMeasurementsInGrowingSpace(space.id),
                observationRepository.observeObservationsInGrowingSpace(space.id),
                soilRecordRepository.observeSoilRecordsInGarden(space.gardenId),
                activityRepository.observeActivitiesInGrowingSpace(space.id),
                harvestRepository.observeHarvestsInGrowingSpace(space.id),
                harvestLossRepository.observeHarvestLossesInGrowingSpace(space.id),
                displayPreferencesRepository.preferences,
                observePlantInstancesInGrowingSpace(space.id),
            ) { array ->
                buildSpaceConditionSnapshot(space, array)
            }

        private suspend fun buildSpaceConditionSnapshot(
            space: GrowingSpace,
            array: Array<*>,
        ): SpaceConditionSnapshot {
            @Suppress("UNCHECKED_CAST")
            val measurements = array[IDX_MEASUREMENTS] as List<Measurement>

            @Suppress("UNCHECKED_CAST")
            val observations = array[IDX_OBSERVATIONS] as List<Observation>

            @Suppress("UNCHECKED_CAST")
            val soilRecords = array[IDX_SOIL_RECORDS] as List<com.mytuin.gardenplanner.domain.model.garden.SoilRecord>

            @Suppress("UNCHECKED_CAST")
            val activities = array[IDX_ACTIVITIES] as List<Activity>

            @Suppress("UNCHECKED_CAST")
            val harvests = array[IDX_HARVESTS] as List<Harvest>

            @Suppress("UNCHECKED_CAST")
            val losses = array[IDX_LOSSES] as List<HarvestLoss>

            val prefs = array[IDX_PREFS] as DisplayPreferences

            @Suppress("UNCHECKED_CAST")
            val instances = array[IDX_PLANT_INSTANCES] as List<PlantInstance>

            val garden = gardenRepository.getGarden(space.gardenId)
            val zoneId = garden.resolvedZoneId()
            val summary =
                soilProfileEstimator.summarize(
                    space = space,
                    measurements = measurements,
                    observations = observations,
                    soilRecords = soilRecords,
                    hemisphere = garden?.hemisphere ?: Hemisphere.UNKNOWN,
                    nowMillis = clock.nowMillis(),
                    zoneId = zoneId,
                )
            val report = loadSpaceEvaluationReport(space)
            val topMatches = filterTopMatches(report)
            val bedCapacity = report?.bedCapacitySummary ?: computeFallbackCapacity(space, instances)
            val allEvents = buildTimeline(activities, observations, measurements, harvests, losses, prefs.unitSystem, zoneId)
            return SpaceConditionSnapshot(
                unitSystem = prefs.unitSystem,
                summary = summary,
                bedCapacity = bedCapacity,
                topMatches = topMatches,
                allEvents = allEvents,
            )
        }

        private suspend fun loadSpaceEvaluationReport(space: GrowingSpace) =
            try {
                evaluateSpaceRecommendations(space.gardenId, space.id)
            } catch (e: DomainError) {
                Log.w(TAG, "Failed to evaluate top matches for space ${space.id}", e)
                null
            } catch (e: IllegalStateException) {
                Log.w(TAG, "Failed to evaluate top matches for space ${space.id}", e)
                null
            }

        private fun filterTopMatches(
            report: com.mytuin.gardenplanner.domain.recommendations.SpaceEvaluationReport?,
        ): List<PlantRecommendationEvaluation> =
            report
                ?.evaluations
                ?.filter {
                    it.status in VIABLE_MATCH_STATUSES &&
                        it.preferenceEffect != PreferenceEffectType.SUPPRESSED_AVOID
                }?.take(TOP_MATCHES_LIMIT)
                .orEmpty()

        private suspend fun computeFallbackCapacity(
            space: GrowingSpace,
            instances: List<PlantInstance>,
        ): BedCapacitySummary {
            val plantsById =
                instances
                    .map { it.plantId }
                    .distinct()
                    .associateWith { plantRepository.getPlant(it) }
                    .filterValuesNotNull()
            val factsByPlant = plantRepository.getAllNumericFacts().groupBy { it.plantId }
            val cultivarsById = plantRepository.getAllCultivars().associateBy { it.id }
            return BedCapacityCalculator.summarizeBedCapacity(
                space = space,
                instances = instances,
                plantsById = plantsById,
                numericFactsByPlantId = factsByPlant,
                cultivarsById = cultivarsById,
            )
        }

        private fun <K, V> Map<K, V?>.filterValuesNotNull(): Map<K, V> =
            buildMap {
                for ((k, v) in this@filterValuesNotNull) {
                    if (v != null) put(k, v)
                }
            }

        @Suppress("LongParameterList")
        private fun buildTimeline(
            activities: List<Activity>,
            observations: List<Observation>,
            measurements: List<Measurement>,
            harvests: List<Harvest>,
            losses: List<HarvestLoss>,
            unitSystem: UnitSystem,
            zoneId: ZoneId,
        ): List<SpaceTimelineEvent> {
            val out = mutableListOf<SpaceTimelineEvent>()
            appendFieldLogEvents(out, activities, observations, zoneId)
            appendMeasureAndYieldEvents(out, measurements, harvests, losses, unitSystem, zoneId)
            return out.sortedByDescending { it.timestampMillis }
        }

        private fun appendFieldLogEvents(
            out: MutableList<SpaceTimelineEvent>,
            activities: List<Activity>,
            observations: List<Observation>,
            zoneId: ZoneId,
        ) {
            activities.forEach { act ->
                val sub = listOfNotNull(formatDate(act.occurredAt, zoneId), act.notes).joinToString(" · ")
                out +=
                    SpaceTimelineEvent(
                        id = "act_${act.id}",
                        title = act.activityType.id,
                        subtitle = sub,
                        timestampMillis = act.occurredAt,
                        category = SpaceTimelineFilter.ACTIVITIES,
                        kind = SpaceTimelineEventKind.ActivityEvent(act.activityType, act.detail),
                        editableRecord = EditableLogRecord.ActivityRecord(act),
                    )
            }
            observations.forEach { obs ->
                val sub = listOfNotNull(formatDate(obs.observedAt, zoneId), obs.notes).joinToString(" · ")
                out +=
                    SpaceTimelineEvent(
                        id = "obs_${obs.id}",
                        title = obs.observationType.id,
                        subtitle = sub,
                        timestampMillis = obs.observedAt,
                        category = SpaceTimelineFilter.OBSERVATIONS,
                        kind = SpaceTimelineEventKind.ObservationEvent(obs.observationType),
                        editableRecord = EditableLogRecord.ObservationRecord(obs),
                    )
            }
        }

        @Suppress("LongParameterList")
        private fun appendMeasureAndYieldEvents(
            out: MutableList<SpaceTimelineEvent>,
            measurements: List<Measurement>,
            harvests: List<Harvest>,
            losses: List<HarvestLoss>,
            unitSystem: UnitSystem,
            zoneId: ZoneId,
        ) {
            measurements.forEach { meas ->
                val formatted = UnitConverter.formatMeasurement(meas.value, meas.unit, unitSystem)
                val sub = listOfNotNull(meas.measuredAt.date.toString(), meas.notes).joinToString(" · ")
                out +=
                    SpaceTimelineEvent(
                        id = "meas_${meas.id}",
                        title = formatted,
                        subtitle = sub,
                        timestampMillis =
                            meas.measuredAt.date
                                ?.atStartOfDay(zoneId)
                                ?.toInstant()
                                ?.toEpochMilli() ?: meas.createdAt,
                        category = SpaceTimelineFilter.SOIL,
                        kind = SpaceTimelineEventKind.MeasurementEvent(meas.property, formatted),
                        editableRecord = EditableLogRecord.MeasurementRecord(meas),
                    )
            }
            harvests.forEach { har ->
                val formatted = UnitConverter.formatMeasurement(har.quantity, har.unit, unitSystem)
                val sub = listOfNotNull(har.date.date.toString(), har.notes).joinToString(" · ")
                out +=
                    SpaceTimelineEvent(
                        id = "har_${har.id}",
                        title = formatted,
                        subtitle = sub,
                        timestampMillis =
                            har.date.date
                                ?.atStartOfDay(zoneId)
                                ?.toInstant()
                                ?.toEpochMilli() ?: har.createdAt,
                        category = SpaceTimelineFilter.HARVESTS,
                        kind = SpaceTimelineEventKind.HarvestEvent(formatted, har.sizeCategory, har.preservationMethod),
                        editableRecord = EditableLogRecord.HarvestRecord(har),
                    )
            }
            losses.forEach { loss ->
                val formatted = UnitConverter.formatMeasurement(loss.quantity, loss.unit, unitSystem)
                val sub = listOfNotNull(loss.date.date.toString(), loss.notes).joinToString(" · ")
                out +=
                    SpaceTimelineEvent(
                        id = "loss_${loss.id}",
                        title = formatted,
                        subtitle = sub,
                        timestampMillis =
                            loss.date.date
                                ?.atStartOfDay(zoneId)
                                ?.toInstant()
                                ?.toEpochMilli() ?: loss.createdAt,
                        category = SpaceTimelineFilter.HARVESTS,
                        kind = SpaceTimelineEventKind.HarvestLossEvent(loss.cause, formatted),
                        editableRecord = EditableLogRecord.HarvestLossRecord(loss),
                    )
            }
        }

        private fun formatDate(
            millis: Long,
            zoneId: ZoneId,
        ): String =
            Instant
                .ofEpochMilli(millis)
                .atZone(zoneId)
                .toLocalDate()
                .toString()

        fun archive() {
            viewModelScope.launch {
                try {
                    archiveGrowingSpace(growingSpaceId)
                    _uiState.update { it.copy(finishedEvent = GrowingSpaceDetailUiState.FinishedEvent.ARCHIVED) }
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to archive growing space", e)
                    _uiState.update { it.copy(actionError = GrowingSpaceDetailUiState.ActionError.ARCHIVE_FAILED) }
                }
            }
        }

        fun restore() {
            viewModelScope.launch {
                try {
                    restoreGrowingSpace(growingSpaceId)
                    _uiState.update { it.copy(finishedEvent = GrowingSpaceDetailUiState.FinishedEvent.RESTORED) }
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to restore growing space", e)
                    _uiState.update { it.copy(actionError = GrowingSpaceDetailUiState.ActionError.RESTORE_FAILED) }
                }
            }
        }

        fun onActionErrorHandled() {
            _uiState.update { it.copy(actionError = null) }
        }

        fun onFinishedHandled() {
            _uiState.update { it.copy(finishedEvent = null) }
        }

        private data class SpaceConditionSnapshot(
            val unitSystem: UnitSystem,
            val summary: com.mytuin.gardenplanner.domain.recommendations.SpaceConditionSummary,
            val bedCapacity: BedCapacitySummary?,
            val topMatches: List<PlantRecommendationEvaluation>,
            val allEvents: List<SpaceTimelineEvent>,
        )

        private companion object {
            const val TAG = "GrowingSpaceDetailVM"
            const val MAX_TIMELINE_ITEMS = 25
            const val TOP_MATCHES_LIMIT = 3
            val VIABLE_MATCH_STATUSES =
                setOf(
                    RecommendationStatus.RECOMMENDED,
                    RecommendationStatus.CONDITIONAL,
                    RecommendationStatus.POSSIBLE,
                )
            const val IDX_MEASUREMENTS = 0
            const val IDX_OBSERVATIONS = 1
            const val IDX_SOIL_RECORDS = 2
            const val IDX_ACTIVITIES = 3
            const val IDX_HARVESTS = 4
            const val IDX_LOSSES = 5
            const val IDX_PREFS = 6
            const val IDX_PLANT_INSTANCES = 7
        }
    }
