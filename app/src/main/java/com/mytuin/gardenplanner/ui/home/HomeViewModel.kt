package com.mytuin.gardenplanner.ui.home

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.InboxItem
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.Plan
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
import com.mytuin.gardenplanner.domain.rules.SeasonResolver
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGardens
import com.mytuin.gardenplanner.domain.usecases.garden.SetActiveGarden
import com.mytuin.gardenplanner.domain.usecases.inbox.RefreshInboxItems
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemStatus
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import dagger.hilt.android.lifecycle.HiltViewModel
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
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Suppress("LongParameterList")
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel
    @Inject
    constructor(
        observeActiveGarden: ObserveActiveGarden,
        observeGardens: ObserveGardens,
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
        private val harvestRepository: HarvestRepository,
        private val refreshInboxItems: RefreshInboxItems,
        private val clock: Clock,
    ) : ViewModel() {
        private val setupDismissed = MutableStateFlow(false)

        val uiState: StateFlow<HomeUiState> =
            combine(
                observeActiveGarden(),
                observeGardens(),
            ) { activeGarden, allGardens ->
                activeGarden to allGardens
            }.flatMapLatest { (garden, allGardens) ->
                if (garden == null) {
                    flowOf(HomeUiState.NoGarden)
                } else {
                    observeGardenDashboard(garden, allGardens)
                }
            }.catch { emit(HomeUiState.Error) }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                    initialValue = HomeUiState.Loading,
                )

        fun selectGarden(gardenId: String) {
            viewModelScope.launch {
                try {
                    setActiveGarden(gardenId)
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to select garden $gardenId", e)
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to select garden $gardenId", e)
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to select garden $gardenId", e)
                }
            }
        }

        fun dismissSetupChecklist() {
            setupDismissed.value = true
        }

        private fun observeGardenDashboard(
            garden: Garden,
            allGardens: List<Garden>,
        ): Flow<HomeUiState> {
            val baseSignals =
                combine(
                    growingSpaceRepository.observeGrowingSpacesInGarden(garden.id),
                    plantInstanceRepository.observePlantInstancesInGarden(garden.id),
                    inboxItemRepository.observeInboxItemsInGarden(garden.id),
                    planRepository.observePlansInGarden(garden.id),
                    experimentRepository.observeExperimentsInGarden(garden.id),
                ) { spaces, plants, inbox, plans, experiments ->
                    DashboardBase(spaces, plants, inbox, plans, experiments)
                }

            val historySignals =
                combine(
                    activityRepository.observeRecentActivitiesInGarden(garden.id, FEED_LIMIT),
                    observationRepository.observeRecentObservationsInGarden(garden.id, FEED_LIMIT),
                    measurementRepository.observeRecentMeasurementsInGarden(garden.id, SOIL_CHECK_LIMIT),
                    harvestRepository.observeRecentHarvestsInGarden(garden.id, FEED_LIMIT),
                ) { activities, observations, measurements, harvests ->
                    DashboardHistory(activities, observations, measurements, harvests)
                }

            return combine(
                baseSignals,
                historySignals,
                setupDismissed,
                displayPreferencesRepository.preferences,
            ) { base, history, dismissed, displayPrefs ->
                buildReadyState(garden, allGardens, base, history, dismissed, displayPrefs.unitSystem)
            }.onStart {
                try {
                    refreshInboxItems(garden.id)
                } catch (e: DomainError) {
                    Log.w(TAG, "Unable to refresh inbox on Home load", e)
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Unable to refresh inbox on Home load", e)
                }
            }
        }

        private fun buildReadyState(
            garden: Garden,
            allGardens: List<Garden>,
            base: DashboardBase,
            history: DashboardHistory,
            dismissed: Boolean,
            unitSystem: UnitSystem,
        ): HomeUiState.Ready {
            val now = clock.nowMillis()
            val activeSpaces = base.spaces.filter { it.status == RecordStatus.ACTIVE }
            val activePlants = base.plants.filter { it.status == RecordStatus.ACTIVE }
            val hasSoilOrSiteData = history.observations.isNotEmpty() || history.measurements.isNotEmpty()
            val hasLocation = garden.evaluateLocationCompleteness().isSetupComplete
            val setupSteps = buildSetupSteps(hasLocation, activeSpaces.isNotEmpty(), hasSoilOrSiteData, activePlants.isNotEmpty())

            val priorityInbox =
                base.inbox
                    .filter { it.status == InboxItemStatus.PENDING && (it.mutedUntil == null || it.mutedUntil <= now) }
                    .sortedByDescending { priorityWeight(it.priority) }
                    .take(PREVIEW_LIMIT)

            val activePlans =
                base.plans
                    .filter { it.status in ACTIVE_PLAN_STATUSES }
                    .sortedByDescending { it.updatedAt }
                    .take(PREVIEW_LIMIT)

            val activeExperiments =
                base.experiments
                    .filter { it.status == ExperimentStatus.ACTIVE || it.status == ExperimentStatus.PLANNED }
                    .sortedByDescending { it.updatedAt }
                    .take(PREVIEW_LIMIT)

            val feed = buildFeed(history.activities, history.observations, history.harvests, unitSystem)
            val currentSeason = SeasonResolver.resolveSeason(SeasonResolver.currentMonth(now, garden.resolvedZoneId()), garden.hemisphere)

            return HomeUiState.Ready(
                garden = garden,
                allGardens = allGardens,
                activeSpacesCount = activeSpaces.size,
                activePlantsCount = activePlants.size,
                currentSeason = currentSeason,
                setupSteps = setupSteps,
                showSetupChecklist = !dismissed && setupSteps.any { !it.isComplete },
                priorityInbox = priorityInbox,
                activePlans = activePlans,
                activeExperiments = activeExperiments,
                recentFeed = feed,
            )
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
        ): List<HomeFeedItem> {
            val activityItems =
                activities.map {
                    HomeFeedItem(
                        id = it.id,
                        title = it.activityType.id,
                        subtitle = it.notes.orEmpty(),
                        timestampMillis = it.occurredAt,
                        spaceId = it.growingSpaceId,
                        plantInstanceId = it.plantInstanceId,
                        label = HomeFeedLabel.Activity(it.activityType),
                        hasCustomSubtitle = !it.notes.isNullOrBlank(),
                    )
                }
            val obsItems =
                observations.map {
                    HomeFeedItem(
                        id = "obs_${it.id}",
                        title = it.observationType.id,
                        subtitle = it.notes.orEmpty(),
                        timestampMillis = it.observedAt,
                        spaceId = it.growingSpaceId,
                        plantInstanceId = it.plantInstanceId,
                        label = HomeFeedLabel.Observation(it.observationType),
                        hasCustomSubtitle = !it.notes.isNullOrBlank(),
                    )
                }
            val harvestItems =
                harvests.map {
                    val qtyText = UnitConverter.formatMeasurement(it.quantity, it.unit, unitSystem)
                    HomeFeedItem(
                        id = "harv_${it.id}",
                        title = qtyText,
                        subtitle = it.notes ?: it.date.date.toString(),
                        timestampMillis = it.createdAt,
                        spaceId = it.growingSpaceId,
                        plantInstanceId = it.plantInstanceId,
                        label = HomeFeedLabel.Harvest(qtyText),
                        hasCustomSubtitle = true,
                    )
                }
            return (activityItems + obsItems + harvestItems)
                .distinctBy { it.id }
                .sortedWith(compareByDescending<HomeFeedItem> { it.timestampMillis }.thenBy { it.id })
                .take(FEED_LIMIT)
        }

        private fun priorityWeight(priority: PlanningPriority): Int =
            when (priority) {
                PlanningPriority.CRITICAL -> WEIGHT_CRITICAL
                PlanningPriority.HIGH -> WEIGHT_HIGH
                PlanningPriority.NORMAL -> WEIGHT_NORMAL
                PlanningPriority.LOW -> WEIGHT_LOW
            }

        private data class DashboardBase(
            val spaces: List<com.mytuin.gardenplanner.domain.model.garden.GrowingSpace>,
            val plants: List<com.mytuin.gardenplanner.domain.model.garden.PlantInstance>,
            val inbox: List<InboxItem>,
            val plans: List<Plan>,
            val experiments: List<Experiment>,
        )

        private data class DashboardHistory(
            val activities: List<Activity>,
            val observations: List<Observation>,
            val measurements: List<Measurement>,
            val harvests: List<Harvest>,
        )

        private companion object {
            const val TAG = "HomeViewModel"
            const val STOP_TIMEOUT_MS = 5_000L
            const val PREVIEW_LIMIT = 3
            const val SOIL_CHECK_LIMIT = 1
            const val FEED_LIMIT = 5
            const val WEIGHT_CRITICAL = 4
            const val WEIGHT_HIGH = 3
            const val WEIGHT_NORMAL = 2
            const val WEIGHT_LOW = 1
            val ACTIVE_PLAN_STATUSES =
                setOf(
                    PlanningStatus.IDEA,
                    PlanningStatus.PLANNED,
                    PlanningStatus.SCHEDULED,
                    PlanningStatus.IN_PROGRESS,
                    PlanningStatus.PARTIALLY_COMPLETED,
                )
        }
    }
