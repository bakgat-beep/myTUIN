package com.mytuin.gardenplanner.ui.home

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.InboxItem
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlanTarget
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.evaluateLocationCompleteness
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.repository.ActivityRepository
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.ExperimentRepository
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.repository.HarvestRepository
import com.mytuin.gardenplanner.domain.repository.InboxItemRepository
import com.mytuin.gardenplanner.domain.repository.MeasurementRepository
import com.mytuin.gardenplanner.domain.repository.ObservationRepository
import com.mytuin.gardenplanner.domain.repository.PlanRepository
import com.mytuin.gardenplanner.domain.repository.PlantInstanceRepository
import com.mytuin.gardenplanner.domain.repository.SoilRecordRepository
import com.mytuin.gardenplanner.domain.rules.SeasonResolver
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGardens
import com.mytuin.gardenplanner.domain.usecases.garden.SetActiveGarden
import com.mytuin.gardenplanner.domain.usecases.inbox.RefreshInboxItems
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Suppress("LongParameterList")
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel
    @Inject
    constructor(
        private val observeActiveGarden: ObserveActiveGarden,
        private val observeGardens: ObserveGardens,
        private val setActiveGarden: SetActiveGarden,
        private val displayPreferencesRepository: DisplayPreferencesRepository,
        private val growingSpaceRepository: GrowingSpaceRepository,
        private val plantInstanceRepository: PlantInstanceRepository,
        private val inboxItemRepository: InboxItemRepository,
        private val planRepository: PlanRepository,
        private val experimentRepository: ExperimentRepository,
        private val activityRepository: ActivityRepository,
        private val observationRepository: ObservationRepository,
        private val measurementRepository: MeasurementRepository,
        private val soilRecordRepository: SoilRecordRepository,
        private val harvestRepository: HarvestRepository,
        private val refreshInboxItems: RefreshInboxItems,
        private val clock: Clock,
    ) : ViewModel() {
        private val retryTrigger = MutableStateFlow(0)
        private val refreshTick = MutableStateFlow(0)
        private val transientErrorRes = MutableStateFlow<Int?>(null)
        internal var computeDispatcher: CoroutineDispatcher = Dispatchers.Default
        private val dismissMutex = Mutex()
        private var currentGardenId: String? = null
        private var refreshInboxJob: Job? = null

        val uiState: StateFlow<HomeUiState> =
            retryTrigger
                .flatMapLatest {
                    observeActiveGarden()
                        .map { it?.id }
                        .distinctUntilChanged()
                        .onEach { gardenId ->
                            currentGardenId = gardenId
                            if (gardenId == null) {
                                transientErrorRes.value = null
                                refreshInboxJob?.cancel()
                            } else {
                                launchInboxRefresh(gardenId)
                            }
                        }.flatMapLatest { gardenId ->
                            if (gardenId == null) {
                                flowOf(HomeUiState.NoGarden)
                            } else {
                                observeGardenDashboard(gardenId)
                            }
                        }.catch { e ->
                            Log.w(TAG, "Failed to load Home dashboard", e)
                            transientErrorRes.value = null
                            emit(HomeUiState.Error)
                        }
                }.stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                    initialValue = HomeUiState.Loading,
                )

        fun retry() {
            retryTrigger.update { it + 1 }
        }

        fun onScreenResumed() {
            refreshTick.update { it + 1 }
            val gardenId = currentGardenId ?: return
            launchInboxRefresh(gardenId)
        }

        fun clearError() {
            transientErrorRes.value = null
        }

        fun selectGarden(gardenId: String) {
            transientErrorRes.value = null
            viewModelScope.launch {
                try {
                    setActiveGarden(gardenId)
                } catch (e: DomainError) {
                    handleTransientFailure("Failed to select garden $gardenId", e, R.string.home_error_switch_garden)
                } catch (e: IllegalArgumentException) {
                    handleTransientFailure("Failed to select garden $gardenId", e, R.string.home_error_switch_garden)
                } catch (e: IllegalStateException) {
                    handleTransientFailure("Failed to select garden $gardenId", e, R.string.home_error_switch_garden)
                } catch (e: IOException) {
                    handleTransientFailure("Failed to select garden $gardenId", e, R.string.home_error_switch_garden)
                }
            }
        }

        fun dismissSetupChecklist() {
            val gardenId = (uiState.value as? HomeUiState.Ready)?.garden?.id ?: return
            viewModelScope.launch {
                try {
                    dismissMutex.withLock {
                        val current = displayPreferencesRepository.preferences.first().dismissedSetupGardenIds
                        if (gardenId !in current) {
                            displayPreferencesRepository.setDismissedSetupGardenIds(current + gardenId)
                        }
                    }
                } catch (e: IOException) {
                    handleTransientFailure("Failed to dismiss setup checklist", e, R.string.home_error_update_checklist)
                } catch (e: IllegalStateException) {
                    handleTransientFailure("Failed to dismiss setup checklist", e, R.string.home_error_update_checklist)
                } catch (e: IllegalArgumentException) {
                    handleTransientFailure("Failed to dismiss setup checklist", e, R.string.home_error_update_checklist)
                }
            }
        }

        private fun launchInboxRefresh(gardenId: String) {
            refreshInboxJob?.cancel()
            refreshInboxJob =
                viewModelScope.launch {
                    refreshInboxSafe(gardenId)
                }
        }

        private suspend fun refreshInboxSafe(gardenId: String) {
            try {
                refreshInboxItems(gardenId)
            } catch (e: DomainError) {
                handleTransientFailure("Unable to refresh inbox for garden $gardenId", e, R.string.home_error_refresh_inbox)
            } catch (e: IllegalArgumentException) {
                handleTransientFailure("Unable to refresh inbox for garden $gardenId", e, R.string.home_error_refresh_inbox)
            } catch (e: IllegalStateException) {
                handleTransientFailure("Unable to refresh inbox for garden $gardenId", e, R.string.home_error_refresh_inbox)
            }
        }

        private fun handleTransientFailure(
            logMessage: String,
            error: Throwable,
            errorResId: Int,
        ) {
            Log.w(TAG, logMessage, error)
            transientErrorRes.value = errorResId
        }

        private fun observeGardenDashboard(gardenId: String): Flow<HomeUiState> {
            val gardenSelection =
                observeGardens().map { allGardens ->
                    GardenSelection(
                        active = allGardens.firstOrNull { it.id == gardenId },
                        allGardens = allGardens,
                    )
                }
            val metaSignals =
                combine(
                    gardenSelection,
                    displayPreferencesRepository.preferences,
                    transientErrorRes,
                    refreshTick,
                ) { selection, displayPrefs, errorRes, tick ->
                    DashboardMeta(
                        activeGarden = selection.active,
                        allGardens = selection.allGardens,
                        dismissedSetupGardenIds = displayPrefs.dismissedSetupGardenIds,
                        unitSystem = displayPrefs.unitSystem,
                        errorMessageRes = errorRes,
                        refreshTick = tick,
                    )
                }

            val inboxSignals =
                refreshTick
                    .map { clock.nowMillis() }
                    .flatMapLatest { now ->
                        inboxItemRepository.observeTopPriorityPendingInGarden(gardenId, now, PREVIEW_LIMIT)
                    }

            val planSignals =
                combine(
                    planRepository.observeRecentPlansWithStatusesInGarden(gardenId, ACTIVE_PLAN_STATUSES, PREVIEW_LIMIT),
                    planRepository.observeTargetsInGarden(gardenId),
                ) { plans, targets ->
                    plans to targets
                }

            val baseSignals =
                combine(
                    growingSpaceRepository.observeGrowingSpacesInGarden(gardenId),
                    plantInstanceRepository.observePlantInstancesInGarden(gardenId),
                    inboxSignals,
                    planSignals,
                    experimentRepository.observeRecentExperimentsWithStatusesInGarden(
                        gardenId,
                        ACTIVE_EXPERIMENT_STATUSES,
                        PREVIEW_LIMIT,
                    ),
                ) { spaces, plants, inbox, (plans, planTargets), experiments ->
                    DashboardBase(spaces, plants, inbox, plans, planTargets, experiments)
                }

            val soilCheckSignal =
                combine(
                    soilRecordRepository.observeHasSoilRecordsInGarden(gardenId),
                    observationRepository.observeHasObservationsOfTypesInGarden(gardenId, SOIL_OR_SITE_OBSERVATION_TYPES),
                    measurementRepository.observeHasMeasurementsOfPropertiesInGarden(gardenId, SOIL_OR_SITE_MEASUREMENT_PROPERTIES),
                ) { hasSoilRecords, hasSiteObs, hasSiteMeasurement ->
                    hasSoilRecords || hasSiteObs || hasSiteMeasurement
                }

            val historySignals =
                combine(
                    activityRepository.observeRecentActivitiesInGarden(gardenId, FEED_LIMIT),
                    observationRepository.observeRecentObservationsInGarden(gardenId, FEED_LIMIT),
                    soilCheckSignal,
                    harvestRepository.observeRecentHarvestsInGarden(gardenId, FEED_LIMIT),
                ) { activities, observations, hasSoilOrSiteData, harvests ->
                    DashboardHistory(activities, observations, hasSoilOrSiteData, harvests)
                }

            return combine(metaSignals, baseSignals, historySignals) { meta, base, history ->
                val activeGarden = meta.activeGarden
                when {
                    activeGarden != null -> buildReadyState(activeGarden, meta, base, history)
                    meta.allGardens.isEmpty() -> HomeUiState.NoGarden
                    else -> HomeUiState.Loading
                }
            }.flowOn(computeDispatcher)
        }

        private fun buildReadyState(
            garden: Garden,
            meta: DashboardMeta,
            base: DashboardBase,
            history: DashboardHistory,
        ): HomeUiState.Ready {
            val now = clock.nowMillis()
            val zoneId = garden.resolvedZoneId()
            val activeSpaces = base.spaces.filter { it.status == RecordStatus.ACTIVE }
            val activePlants = base.plants.filter { it.status == RecordStatus.ACTIVE }
            val spaceNames = base.spaces.associate { it.id to it.name }
            val plantNames = base.plants.mapNotNull { p -> p.name?.takeIf { it.isNotBlank() }?.let { p.id to it } }.toMap()

            val hasLocation = garden.evaluateLocationCompleteness().isSetupComplete
            val setupSteps = buildSetupSteps(hasLocation, activeSpaces.isNotEmpty(), history.hasSoilOrSiteData, activePlants.isNotEmpty())
            val isDismissed = garden.id in meta.dismissedSetupGardenIds
            val planTargetSummaries = buildPlanTargetSummaries(base.plans, base.planTargets, spaceNames, plantNames)
            val feed = buildFeed(history.activities, history.observations, history.harvests, meta.unitSystem, zoneId, spaceNames, plantNames)
            val currentSeason = SeasonResolver.resolveSeason(SeasonResolver.currentMonth(now, zoneId), garden.hemisphere)

            return HomeUiState.Ready(
                garden = garden,
                allGardens = meta.allGardens,
                activeSpacesCount = activeSpaces.size,
                activePlantsCount = activePlants.size,
                currentSeason = currentSeason,
                setupSteps = setupSteps,
                showSetupChecklist = !isDismissed && setupSteps.any { !it.isComplete },
                priorityInbox = base.inbox,
                activePlans = base.plans,
                planTargetSummaries = planTargetSummaries,
                activeExperiments = base.experiments,
                recentFeed = feed,
                errorMessageRes = meta.errorMessageRes,
            )
        }

        private fun buildPlanTargetSummaries(
            plans: List<Plan>,
            allTargets: List<PlanTarget>,
            spaceNames: Map<String, String>,
            plantNames: Map<String, String>,
        ): Map<String, String> {
            val targetsByPlan = allTargets.groupBy { it.planId }
            return plans.mapNotNull { plan ->
                val names =
                    targetsByPlan[plan.id]
                        .orEmpty()
                        .mapNotNull { target ->
                            when (target.targetType) {
                                PlanTargetType.GROWING_SPACE -> spaceNames[target.targetId]
                                PlanTargetType.PLANT_INSTANCE -> plantNames[target.targetId]
                                else -> null
                            }
                        }.distinct()
                if (names.isEmpty()) null else plan.id to names.take(MAX_PLAN_TARGET_NAMES).joinToString(", ")
            }.toMap()
        }

        private fun buildSetupSteps(
            hasLocation: Boolean,
            hasSpaces: Boolean,
            hasSoilOrSiteData: Boolean,
            hasPlants: Boolean,
        ): List<SetupStepItem> =
            listOf(
                SetupStepItem(kind = SetupStepKind.LOCATION, isComplete = hasLocation),
                SetupStepItem(kind = SetupStepKind.GROWING_SPACE, isComplete = hasSpaces),
                SetupStepItem(kind = SetupStepKind.SOIL_CONDITION, isComplete = hasSoilOrSiteData),
                SetupStepItem(kind = SetupStepKind.ADD_PLANT, isComplete = hasPlants),
            )

        private fun buildFeed(
            activities: List<Activity>,
            observations: List<Observation>,
            harvests: List<Harvest>,
            unitSystem: UnitSystem,
            zoneId: ZoneId,
            spaceNames: Map<String, String>,
            plantNames: Map<String, String>,
        ): List<HomeFeedItem> {
            val activityItems =
                activities.map {
                    val qty =
                        if (it.quantity != null && it.unit != null) {
                            UnitConverter.formatMeasurement(it.quantity, it.unit, unitSystem)
                        } else {
                            null
                        }
                    HomeFeedItem(
                        id = "act_${it.id}",
                        subtitle = it.notes.orEmpty(),
                        timestampMillis = it.occurredAt,
                        spaceId = it.growingSpaceId,
                        plantInstanceId = it.plantInstanceId,
                        label = HomeFeedLabel.Activity(it.activityType),
                        hasCustomSubtitle = !it.notes.isNullOrBlank(),
                        quantityText = qty,
                        targetLabel = resolveTargetLabel(it.plantInstanceId, it.growingSpaceId, spaceNames, plantNames),
                    )
                }
            val obsItems =
                observations.map {
                    HomeFeedItem(
                        id = "obs_${it.id}",
                        subtitle = it.notes.orEmpty(),
                        timestampMillis = it.observedAt,
                        spaceId = it.growingSpaceId,
                        plantInstanceId = it.plantInstanceId,
                        label = HomeFeedLabel.Observation(it.observationType),
                        hasCustomSubtitle = !it.notes.isNullOrBlank(),
                        targetLabel = resolveTargetLabel(it.plantInstanceId, it.growingSpaceId, spaceNames, plantNames),
                    )
                }
            val harvestItems =
                harvests.map {
                    val qtyText = UnitConverter.formatMeasurement(it.quantity, it.unit, unitSystem)
                    HomeFeedItem(
                        id = "harv_${it.id}",
                        subtitle = it.notes.orEmpty(),
                        timestampMillis = harvestSortMillis(it, zoneId),
                        spaceId = it.growingSpaceId,
                        plantInstanceId = it.plantInstanceId,
                        label = HomeFeedLabel.Harvest(quantityText = qtyText, localDate = it.date.date),
                        hasCustomSubtitle = !it.notes.isNullOrBlank(),
                        targetLabel = resolveTargetLabel(it.plantInstanceId, it.growingSpaceId, spaceNames, plantNames),
                    )
                }
            return (activityItems + obsItems + harvestItems)
                .distinctBy { it.id }
                .sortedWith(compareByDescending<HomeFeedItem> { it.timestampMillis }.thenBy { it.id })
                .take(FEED_LIMIT)
        }

        private fun resolveTargetLabel(
            plantInstanceId: String?,
            growingSpaceId: String?,
            spaceNames: Map<String, String>,
            plantNames: Map<String, String>,
        ): String? = plantInstanceId?.let { plantNames[it] } ?: growingSpaceId?.let { spaceNames[it] }

        private fun harvestSortMillis(
            harvest: Harvest,
            zoneId: ZoneId,
        ): Long {
            val time = harvest.date.time
            if (time != null) {
                return harvest.date.date
                    .atTime(time)
                    .atZone(zoneId)
                    .toInstant()
                    .toEpochMilli()
            }
            val createdLocalDate = Instant.ofEpochMilli(harvest.createdAt).atZone(zoneId).toLocalDate()
            return if (harvest.date.date == createdLocalDate) {
                harvest.createdAt
            } else {
                harvest.date.date
                    .atStartOfDay(zoneId)
                    .toInstant()
                    .toEpochMilli()
            }
        }

        private data class GardenSelection(
            val active: Garden?,
            val allGardens: List<Garden>,
        )

        private data class DashboardMeta(
            val activeGarden: Garden?,
            val allGardens: List<Garden>,
            val dismissedSetupGardenIds: Set<String>,
            val unitSystem: UnitSystem,
            val errorMessageRes: Int?,
            val refreshTick: Int,
        )

        private data class DashboardBase(
            val spaces: List<GrowingSpace>,
            val plants: List<PlantInstance>,
            val inbox: List<InboxItem>,
            val plans: List<Plan>,
            val planTargets: List<PlanTarget>,
            val experiments: List<Experiment>,
        )

        private data class DashboardHistory(
            val activities: List<Activity>,
            val observations: List<Observation>,
            val hasSoilOrSiteData: Boolean,
            val harvests: List<Harvest>,
        )

        private companion object {
            const val TAG = "HomeViewModel"
            const val STOP_TIMEOUT_MS = 5_000L
            const val PREVIEW_LIMIT = 3
            const val FEED_LIMIT = 5
            const val MAX_PLAN_TARGET_NAMES = 2
            val ACTIVE_PLAN_STATUSES =
                setOf(
                    PlanningStatus.IDEA,
                    PlanningStatus.PLANNED,
                    PlanningStatus.SCHEDULED,
                    PlanningStatus.IN_PROGRESS,
                    PlanningStatus.PARTIALLY_COMPLETED,
                )
            val ACTIVE_EXPERIMENT_STATUSES = setOf(ExperimentStatus.ACTIVE, ExperimentStatus.PLANNED)
            val SOIL_OR_SITE_OBSERVATION_TYPES =
                setOf(
                    ObservationType.SOIL,
                    ObservationType.WATER,
                    ObservationType.ENVIRONMENT,
                )
            val SOIL_OR_SITE_MEASUREMENT_PROPERTIES =
                setOf(
                    MeasurementProperty.PH,
                    MeasurementProperty.MOISTURE,
                    MeasurementProperty.LIGHT_INTENSITY,
                    MeasurementProperty.SUNLIGHT_HOURS,
                    MeasurementProperty.DRAINAGE_TIME,
                    MeasurementProperty.ELECTRICAL_CONDUCTIVITY,
                    MeasurementProperty.ORGANIC_MATTER,
                    MeasurementProperty.NITROGEN,
                    MeasurementProperty.PHOSPHORUS,
                    MeasurementProperty.POTASSIUM,
                    MeasurementProperty.CALCIUM,
                    MeasurementProperty.MAGNESIUM,
                    MeasurementProperty.SULFUR,
                )
        }
    }
