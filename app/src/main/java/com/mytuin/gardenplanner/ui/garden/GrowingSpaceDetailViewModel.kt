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
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.ui.activity.EditableLogRecord
import com.mytuin.gardenplanner.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.shareIn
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
        private val retryTrigger = MutableStateFlow(0)
        internal var computeDispatcher: CoroutineDispatcher = Dispatchers.Default

        private val sharedSpaceFlow: Flow<GrowingSpace?> =
            retryTrigger
                .flatMapLatest { observeGrowingSpace(growingSpaceId) }
                .shareIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), replay = 1)

        private val sharedInstancesFlow: Flow<List<PlantInstance>> =
            retryTrigger
                .flatMapLatest { observePlantInstancesInGrowingSpace(growingSpaceId) }
                .shareIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), replay = 1)

        init {
            observeSpaceHeader()
            observePlants()
            observeConditionsAndHistory()
        }

        fun retry() {
            _uiState.update { it.copy(isLoading = true, loadError = false) }
            retryTrigger.update { it + 1 }
        }

        fun selectTimelineFilter(filter: SpaceTimelineFilter) {
            selectedTimelineFilter.value = filter
        }

        fun showMoreTimelineEvents() {
            timelineLimit.value = Int.MAX_VALUE
        }

        private fun observeSpaceHeader() {
            viewModelScope.launch {
                val areaFlow =
                    sharedSpaceFlow.flatMapLatest { space ->
                        val areaId = space?.areaId
                        if (areaId == null) flowOf(null) else observeArea(areaId)
                    }
                combine(sharedSpaceFlow, areaFlow) { space, area -> space to area }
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
                    sharedInstancesFlow,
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
                            plantName = instance.name ?: plant?.canonicalName.orEmpty(),
                            cultivarName = cultivar?.name,
                        )
                    }
                }.flowOn(computeDispatcher).catch { e ->
                    Log.w(TAG, "Failed to observe plants in $growingSpaceId", e)
                    _uiState.update { it.copy(loadError = it.loadError || it.space == null) }
                }.collect { items -> _uiState.update { it.copy(plants = items) } }
            }
        }

        @OptIn(ExperimentalCoroutinesApi::class)
        private fun observeConditionsAndHistory() {
            viewModelScope.launch {
                val baseSnapshotFlow =
                    sharedSpaceFlow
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
                }.flowOn(computeDispatcher).catch { e ->
                    Log.w(TAG, "Failed to observe space conditions for $growingSpaceId", e)
                    _uiState.update { it.copy(loadError = it.loadError || it.space == null) }
                }.collect { (snap, filter, page) ->
                        _uiState.update {
                            it.copy(
                                unitSystem = snap.unitSystem,
                                zoneId = snap.zoneId,
                                conditionSummary = snap.summary,
                                bedCapacity = snap.bedCapacity,
                                topMatches = snap.topMatches,
                                timelineEvents = page.first,
                                selectedTimelineFilter = filter,
                                totalTimelineEventsCount = snap.allEvents.size,
                                hasMoreTimelineEvents = page.second,
                                lastWateredMillis = snap.lastWateredMillis,
                            )
                        }
                    }
            }
        }

        private data class EvalInputs(
            val measurements: List<Measurement>,
            val observations: List<Observation>,
            val soilRecords: List<com.mytuin.gardenplanner.domain.model.garden.SoilRecord>,
            val instances: List<PlantInstance>,
        )

        private data class EvalOutcome(
            val inputs: EvalInputs,
            val topMatches: List<PlantRecommendationEvaluation>,
            val bedCapacity: BedCapacitySummary?,
        )

        private data class LogStreams(
            val activities: List<Activity>,
            val harvests: List<Harvest>,
            val losses: List<HarvestLoss>,
            val prefs: DisplayPreferences,
        )

        private fun combineSpaceStreams(space: GrowingSpace): Flow<SpaceConditionSnapshot> {
            val evalFlow =
                combine(
                    measurementRepository.observeMeasurementsInGrowingSpace(space.id),
                    observationRepository.observeObservationsInGrowingSpace(space.id),
                    soilRecordRepository.observeSoilRecordsInGarden(space.gardenId),
                    sharedInstancesFlow,
                ) { measurements, observations, soilRecords, instances ->
                    EvalInputs(measurements, observations, soilRecords, instances)
                }.distinctUntilChanged()
                    .mapLatest { inputs ->
                        val report = loadSpaceEvaluationReport(space)
                        EvalOutcome(
                            inputs = inputs,
                            topMatches = filterTopMatches(report),
                            bedCapacity = report?.bedCapacitySummary ?: computeFallbackCapacity(space, inputs.instances),
                        )
                    }
            val logFlow =
                combine(
                    activityRepository.observeActivitiesInGrowingSpace(space.id),
                    harvestRepository.observeHarvestsInGrowingSpace(space.id),
                    harvestLossRepository.observeHarvestLossesInGrowingSpace(space.id),
                    displayPreferencesRepository.preferences,
                ) { activities, harvests, losses, prefs ->
                    LogStreams(activities, harvests, losses, prefs)
                }
            return combine(gardenRepository.observeGarden(space.gardenId), evalFlow, logFlow) { garden, eval, logs ->
                val zoneId = garden.resolvedZoneId()
                val summary =
                    soilProfileEstimator.summarize(
                        space = space,
                        measurements = eval.inputs.measurements,
                        observations = eval.inputs.observations,
                        soilRecords = eval.inputs.soilRecords,
                        hemisphere = garden?.hemisphere ?: Hemisphere.UNKNOWN,
                        nowMillis = clock.nowMillis(),
                        zoneId = zoneId,
                    )
                val allEvents =
                    buildTimeline(
                        activities = logs.activities,
                        observations = eval.inputs.observations,
                        measurements = eval.inputs.measurements,
                        harvests = logs.harvests,
                        losses = logs.losses,
                        unitSystem = logs.prefs.unitSystem,
                        zoneId = zoneId,
                    )
                val lastWateredMillis =
                    logs.activities
                        .filter { it.activityType == ActivityType.WATERING }
                        .maxOfOrNull { it.occurredAt }
                SpaceConditionSnapshot(
                    unitSystem = logs.prefs.unitSystem,
                    zoneId = zoneId,
                    summary = summary,
                    bedCapacity = eval.bedCapacity,
                    topMatches = eval.topMatches,
                    allEvents = allEvents,
                    lastWateredMillis = lastWateredMillis,
                )
            }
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
            val plantIds = instances.map { it.plantId }.distinct()
            if (plantIds.isEmpty()) {
                return BedCapacityCalculator.summarizeBedCapacity(
                    space = space,
                    instances = instances,
                    plantsById = emptyMap(),
                    numericFactsByPlantId = emptyMap(),
                    cultivarsById = emptyMap(),
                )
            }
            val fetched =
                coroutineScope {
                    plantIds
                        .map { plantId ->
                            async {
                                Triple(
                                    plantRepository.getPlant(plantId),
                                    plantRepository.observeNumericFactsForPlant(plantId).first(),
                                    plantRepository.observeCultivarsForPlant(plantId).first(),
                                )
                            }
                        }.awaitAll()
                }
            val plantsById = buildMap { fetched.forEach { (plant, _, _) -> if (plant != null) put(plant.id, plant) } }
            val factsByPlant = plantIds.zip(fetched).associate { (id, triple) -> id to triple.second }
            val cultivarsById =
                buildMap {
                    fetched.forEach { (_, _, cultivars) ->
                        cultivars.forEach { put(it.id, it) }
                    }
                }
            return BedCapacityCalculator.summarizeBedCapacity(
                space = space,
                instances = instances,
                plantsById = plantsById,
                numericFactsByPlantId = factsByPlant,
                cultivarsById = cultivarsById,
            )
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
            appendFieldLogEvents(out, activities, observations)
            appendMeasureAndYieldEvents(out, measurements, harvests, losses, unitSystem, zoneId)
            return out.sortedByDescending { it.timestampMillis }
        }

        private fun appendFieldLogEvents(
            out: MutableList<SpaceTimelineEvent>,
            activities: List<Activity>,
            observations: List<Observation>,
        ) {
            activities
                .filter { it.activityType != ActivityType.OBSERVATION }
                .forEach { act ->
                    out +=
                        SpaceTimelineEvent(
                            id = "act_${act.id}",
                            title = act.activityType.id,
                            subtitle = act.notes.orEmpty(),
                            timestampMillis = act.occurredAt,
                            category = SpaceTimelineFilter.ACTIVITIES,
                            kind = SpaceTimelineEventKind.ActivityEvent(act.activityType, act.detail),
                            editableRecord = EditableLogRecord.ActivityRecord(act),
                        )
                }
            observations.forEach { obs ->
                out +=
                    SpaceTimelineEvent(
                        id = "obs_${obs.id}",
                        title = obs.observationType.id,
                        subtitle = obs.notes.orEmpty(),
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
                out +=
                    SpaceTimelineEvent(
                        id = "meas_${meas.id}",
                        title = formatted,
                        subtitle = meas.notes.orEmpty(),
                        timestampMillis = meas.measuredAt.toEpochMillis(zoneId),
                        category = SpaceTimelineFilter.SOIL,
                        kind = SpaceTimelineEventKind.MeasurementEvent(meas.property, formatted),
                        editableRecord = EditableLogRecord.MeasurementRecord(meas),
                    )
            }
            harvests.forEach { har ->
                val formatted = UnitConverter.formatMeasurement(har.quantity, har.unit, unitSystem)
                out +=
                    SpaceTimelineEvent(
                        id = "har_${har.id}",
                        title = formatted,
                        subtitle = har.notes.orEmpty(),
                        timestampMillis = har.date.toEpochMillis(zoneId),
                        category = SpaceTimelineFilter.HARVESTS,
                        kind = SpaceTimelineEventKind.HarvestEvent(formatted, har.sizeCategory, har.preservationMethod),
                        editableRecord = EditableLogRecord.HarvestRecord(har),
                    )
            }
            losses.forEach { loss ->
                val formatted = UnitConverter.formatMeasurement(loss.quantity, loss.unit, unitSystem)
                out +=
                    SpaceTimelineEvent(
                        id = "loss_${loss.id}",
                        title = formatted,
                        subtitle = loss.notes.orEmpty(),
                        timestampMillis = loss.date.toEpochMillis(zoneId),
                        category = SpaceTimelineFilter.HARVESTS,
                        kind = SpaceTimelineEventKind.HarvestLossEvent(loss.cause, formatted),
                        editableRecord = EditableLogRecord.HarvestLossRecord(loss),
                    )
            }
        }

        private fun com.mytuin.gardenplanner.domain.model.garden.KnownDate.toEpochMillis(zoneId: ZoneId): Long =
            date
                .atStartOfDay(zoneId)
                .toInstant()
                .toEpochMilli()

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
            val zoneId: ZoneId,
            val summary: com.mytuin.gardenplanner.domain.recommendations.SpaceConditionSummary,
            val bedCapacity: BedCapacitySummary?,
            val topMatches: List<PlantRecommendationEvaluation>,
            val allEvents: List<SpaceTimelineEvent>,
            val lastWateredMillis: Long?,
        )

        private companion object {
            const val TAG = "GrowingSpaceDetailVM"
            const val STOP_TIMEOUT_MS = 5_000L
            const val MAX_TIMELINE_ITEMS = 25
            const val TOP_MATCHES_LIMIT = 3
            val VIABLE_MATCH_STATUSES =
                setOf(
                    RecommendationStatus.RECOMMENDED,
                    RecommendationStatus.CONDITIONAL,
                    RecommendationStatus.POSSIBLE,
                )
        }
    }
