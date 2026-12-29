package com.mytuin.gardenplanner.ui.home

import app.cash.turbine.test
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.InboxItem
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.NewGardenLocation
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.SoilRecord
import com.mytuin.gardenplanner.domain.repository.ActiveGardenRepository
import com.mytuin.gardenplanner.domain.repository.SoilRecordRepository
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGardens
import com.mytuin.gardenplanner.domain.usecases.garden.SetActiveGarden
import com.mytuin.gardenplanner.domain.usecases.inbox.CreateInboxItem
import com.mytuin.gardenplanner.domain.usecases.inbox.RefreshInboxItems
import com.mytuin.gardenplanner.domain.usecases.inbox.UpdateInboxItemStatus
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemStatus
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemType
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.testdoubles.FakeActiveGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeActivityRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeDisplayPreferencesRepository
import com.mytuin.gardenplanner.testdoubles.FakeExperimentRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestRepository
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import com.mytuin.gardenplanner.testdoubles.FakeInboxItemRepository
import com.mytuin.gardenplanner.testdoubles.FakeMeasurementRepository
import com.mytuin.gardenplanner.testdoubles.FakeObservationRepository
import com.mytuin.gardenplanner.testdoubles.FakePlanRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceHistoryRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantRepository
import com.mytuin.gardenplanner.testdoubles.FakeProblemRepository
import com.mytuin.gardenplanner.testdoubles.FakeSoilRecordRepository
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Suppress("LongParameterList")
    private fun buildViewModel(
        repository: FakeGardenRepository,
        experimentRepository: FakeExperimentRepository = FakeExperimentRepository(),
        activeGardenRepository: ActiveGardenRepository = FakeActiveGardenRepository(),
        displayPreferencesRepository: FakeDisplayPreferencesRepository = FakeDisplayPreferencesRepository(),
        soilRecordRepository: SoilRecordRepository = FakeSoilRecordRepository(),
        inboxItemRepository: FakeInboxItemRepository = FakeInboxItemRepository(),
        planRepository: FakePlanRepository = FakePlanRepository(),
        activityRepository: FakeActivityRepository = FakeActivityRepository(),
        observationRepository: FakeObservationRepository = FakeObservationRepository(),
        measurementRepository: FakeMeasurementRepository = FakeMeasurementRepository(),
        harvestRepository: FakeHarvestRepository = FakeHarvestRepository(),
        clock: FakeClock = FakeClock(),
    ): HomeViewModel {
        val idGen = FakeIdGenerator()
        val spaceRepo = FakeGrowingSpaceRepository()
        val instanceRepo = FakePlantInstanceRepository()
        val obsRepo = observationRepository
        val measRepo = measurementRepository
        val refreshInboxItems =
            RefreshInboxItems(
                gardenRepository = repository,
                growingSpaceRepository = spaceRepo,
                plantInstanceRepository = instanceRepo,
                plantInstanceHistoryRepository = FakePlantInstanceHistoryRepository(),
                plantRepository = FakePlantRepository(),
                observationRepository = obsRepo,
                measurementRepository = measRepo,
                soilRecordRepository = soilRecordRepository,
                planRepository = planRepository,
                problemRepository = FakeProblemRepository(),
                experimentRepository = experimentRepository,
                inboxItemRepository = inboxItemRepository,
                createInboxItem = CreateInboxItem(inboxItemRepository, idGen, clock),
                updateInboxItemStatus = UpdateInboxItemStatus(inboxItemRepository, clock),
                clock = clock,
            )
        return HomeViewModel(
            observeActiveGarden = ObserveActiveGarden(repository, activeGardenRepository),
            observeGardens = ObserveGardens(repository),
            setActiveGarden = SetActiveGarden(activeGardenRepository),
            displayPreferencesRepository = displayPreferencesRepository,
            growingSpaceRepository = spaceRepo,
            plantInstanceRepository = instanceRepo,
            inboxItemRepository = inboxItemRepository,
            planRepository = planRepository,
            experimentRepository = experimentRepository,
            activityRepository = activityRepository,
            observationRepository = obsRepo,
            measurementRepository = measRepo,
            soilRecordRepository = soilRecordRepository,
            harvestRepository = harvestRepository,
            refreshInboxItems = refreshInboxItems,
            clock = clock,
        ).also { it.computeDispatcher = testDispatcher }
    }

    @Test
    fun uiState_emits_NoGarden_when_repository_is_empty() =
        runTest(testDispatcher) {
            val repository = FakeGardenRepository()
            val viewModel = buildViewModel(repository)

            viewModel.uiState.test {
                assertEquals(HomeUiState.Loading, awaitItem())
                assertEquals(HomeUiState.NoGarden, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun uiState_emits_Ready_with_first_garden_when_repository_has_one() =
        runTest(testDispatcher) {
            val repository = FakeGardenRepository()
            val garden = sampleGarden()
            repository.insert(garden)
            val viewModel = buildViewModel(repository)

            viewModel.uiState.test {
                assertEquals(HomeUiState.Loading, awaitItem())
                val item = awaitItem()
                assertTrue(item is HomeUiState.Ready)
                assertEquals(garden, (item as HomeUiState.Ready).garden)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun uiState_emits_Ready_with_alphabetically_first_garden_when_multiple_exist() =
        runTest(testDispatcher) {
            val repository = FakeGardenRepository()
            val zeta = sampleGarden().copy(id = "garden_z", name = "Zeta")
            val alpha = sampleGarden().copy(id = "garden_a", name = "Alpha")
            repository.insert(zeta)
            repository.insert(alpha)
            val viewModel = buildViewModel(repository)

            viewModel.uiState.test {
                assertEquals(HomeUiState.Loading, awaitItem())
                val item = awaitItem()
                assertTrue(item is HomeUiState.Ready)
                assertEquals(alpha, (item as HomeUiState.Ready).garden)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun selectGarden_switches_active_garden() =
        runTest(testDispatcher) {
            val repository = FakeGardenRepository()
            val alpha = sampleGarden().copy(id = "garden_a", name = "Alpha")
            val zeta = sampleGarden().copy(id = "garden_z", name = "Zeta")
            repository.insert(zeta)
            repository.insert(alpha)
            val activeRepo = FakeActiveGardenRepository()
            val viewModel = buildViewModel(repository, activeGardenRepository = activeRepo)

            viewModel.uiState.test {
                assertEquals(HomeUiState.Loading, awaitItem())
                val first = awaitItem() as HomeUiState.Ready
                assertEquals("garden_a", first.garden.id)
                assertEquals(2, first.allGardens.size)

                viewModel.selectGarden("garden_z")
                val switched = awaitItem() as HomeUiState.Ready
                assertEquals("garden_z", switched.garden.id)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun selectGarden_failure_surfaces_errorMessageRes_and_clearError_resets() =
        runTest(testDispatcher) {
            val repository = FakeGardenRepository()
            repository.insert(sampleGarden())
            val failingActiveRepo =
                object : ActiveGardenRepository by FakeActiveGardenRepository() {
                    override suspend fun setActiveGardenId(gardenId: String?): Unit = throw IOException("disk full")
                }
            val viewModel = buildViewModel(repository, activeGardenRepository = failingActiveRepo)

            viewModel.uiState.test {
                assertEquals(HomeUiState.Loading, awaitItem())
                assertTrue(awaitItem() is HomeUiState.Ready)

                viewModel.selectGarden("garden_2")
                advanceUntilIdle()
                val errored = awaitItem() as HomeUiState.Ready
                assertEquals(R.string.home_error_switch_garden, errored.errorMessageRes)

                viewModel.clearError()
                advanceUntilIdle()
                val cleared = awaitItem() as HomeUiState.Ready
                assertNull(cleared.errorMessageRes)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun retry_recovers_after_upstream_error() =
        runTest(testDispatcher) {
            val repository = FakeGardenRepository()
            val garden = sampleGarden()
            repository.insert(garden)
            var shouldFail = true
            val flakySoilRepo =
                object : SoilRecordRepository by FakeSoilRecordRepository() {
                    override fun observeHasSoilRecordsInGarden(gardenId: String): Flow<Boolean> =
                        flow {
                            if (shouldFail) {
                                error("transient failure")
                            }
                            emit(false)
                        }
                }
            val viewModel = buildViewModel(repository, soilRecordRepository = flakySoilRepo)

            viewModel.uiState.test {
                assertEquals(HomeUiState.Loading, awaitItem())
                assertEquals(HomeUiState.Error, awaitItem())

                shouldFail = false
                viewModel.retry()
                val recovered = awaitItem() as HomeUiState.Ready
                assertEquals(garden.id, recovered.garden.id)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun soilRecord_marks_soil_setup_step_complete() =
        runTest(testDispatcher) {
            val repository = FakeGardenRepository()
            val soilRepo = FakeSoilRecordRepository()
            val garden = sampleGarden()
            repository.insert(garden)
            soilRepo.insert(
                SoilRecord(
                    id = "soil_1",
                    gardenId = garden.id,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1_000L,
                    updatedAt = 1_000L,
                    areaId = null,
                    growingSpaceId = null,
                    name = "Loam profile",
                    notes = null,
                ),
            )
            val viewModel = buildViewModel(repository, soilRecordRepository = soilRepo)

            viewModel.uiState.test {
                assertEquals(HomeUiState.Loading, awaitItem())
                val ready = awaitItem() as HomeUiState.Ready
                val soilStep = ready.setupSteps.first { it.kind == SetupStepKind.SOIL_CONDITION }
                assertTrue(soilStep.isComplete)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun dismissSetupChecklist_persists_per_garden_only() =
        runTest(testDispatcher) {
            val repository = FakeGardenRepository()
            val alpha = sampleGarden().copy(id = "garden_a", name = "Alpha")
            val beta = sampleGarden().copy(id = "garden_b", name = "Beta")
            repository.insert(alpha)
            repository.insert(beta)
            val displayPrefsRepo = FakeDisplayPreferencesRepository()
            val viewModel = buildViewModel(repository, displayPreferencesRepository = displayPrefsRepo)

            viewModel.uiState.test {
                assertEquals(HomeUiState.Loading, awaitItem())
                val initial = awaitItem() as HomeUiState.Ready
                assertTrue(initial.showSetupChecklist)

                viewModel.dismissSetupChecklist()
                advanceUntilIdle()
                val hidden = awaitItem() as HomeUiState.Ready
                assertFalse(hidden.showSetupChecklist)
                assertEquals(setOf("garden_a"), displayPrefsRepo.preferences.first().dismissedSetupGardenIds)

                viewModel.selectGarden("garden_b")
                advanceUntilIdle()
                val other = awaitItem() as HomeUiState.Ready
                assertEquals("garden_b", other.garden.id)
                assertTrue(other.showSetupChecklist)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun priorityInbox_excludes_muted_and_sorts_deterministically() =
        runTest(testDispatcher) {
            val repository = FakeGardenRepository()
            val inboxRepo = FakeInboxItemRepository()
            val garden = sampleGarden()
            repository.insert(garden)
            val clock = FakeClock(nowMillisValue = 10_000L)
            inboxRepo.insert(
                InboxItem(
                    id = "item_muted",
                    gardenId = garden.id,
                    itemType = InboxItemType.WARNING,
                    priority = PlanningPriority.CRITICAL,
                    status = InboxItemStatus.PENDING,
                    createdAt = 1_000L,
                    updatedAt = 9_000L,
                    title = "Muted critical",
                    description = null,
                    relatedEntityType = null,
                    relatedEntityId = null,
                    dueAt = 1_000L,
                    mutedUntil = 20_000L,
                ),
            )
            inboxRepo.insert(
                InboxItem(
                    id = "item_high_late",
                    gardenId = garden.id,
                    itemType = InboxItemType.ACTION,
                    priority = PlanningPriority.HIGH,
                    status = InboxItemStatus.PENDING,
                    createdAt = 1_000L,
                    updatedAt = 5_000L,
                    title = "Later due",
                    description = null,
                    relatedEntityType = null,
                    relatedEntityId = null,
                    dueAt = 90_000L,
                    mutedUntil = null,
                ),
            )
            inboxRepo.insert(
                InboxItem(
                    id = "item_high_soon",
                    gardenId = garden.id,
                    itemType = InboxItemType.ACTION,
                    priority = PlanningPriority.HIGH,
                    status = InboxItemStatus.PENDING,
                    createdAt = 1_000L,
                    updatedAt = 4_000L,
                    title = "Soon due",
                    description = null,
                    relatedEntityType = null,
                    relatedEntityId = null,
                    dueAt = 15_000L,
                    mutedUntil = null,
                ),
            )
            val viewModel = buildViewModel(repository, inboxItemRepository = inboxRepo, clock = clock)

            viewModel.uiState.test {
                assertEquals(HomeUiState.Loading, awaitItem())
                val ready = awaitItem() as HomeUiState.Ready
                val ids = ready.priorityInbox.map { it.id }
                assertTrue("item_muted" !in ids)
                assertEquals(listOf("item_high_soon", "item_high_late"), ids.filter { it.startsWith("item_") })
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun activePlans_filters_active_statuses_newest_first() =
        runTest(testDispatcher) {
            val repository = FakeGardenRepository()
            val planRepo = FakePlanRepository()
            val garden = sampleGarden()
            repository.insert(garden)
            planRepo.insert(samplePlan("plan_done", garden.id, PlanningStatus.COMPLETED, updatedAt = 9_000L))
            planRepo.insert(samplePlan("plan_old", garden.id, PlanningStatus.PLANNED, updatedAt = 2_000L))
            planRepo.insert(samplePlan("plan_new", garden.id, PlanningStatus.SCHEDULED, updatedAt = 6_000L))
            val viewModel = buildViewModel(repository, planRepository = planRepo)

            viewModel.uiState.test {
                assertEquals(HomeUiState.Loading, awaitItem())
                val ready = awaitItem() as HomeUiState.Ready
                assertEquals(listOf("plan_new", "plan_old"), ready.activePlans.map { it.id })
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun uiState_includes_active_and_planned_experiments_sorted_newest_first() =
        runTest(testDispatcher) {
            val repository = FakeGardenRepository()
            val expRepository = FakeExperimentRepository()
            val garden = sampleGarden()
            repository.insert(garden)
            expRepository.insert(
                Experiment(
                    id = "exp_completed",
                    gardenId = garden.id,
                    name = "Finished trial",
                    question = "Done?",
                    hypothesis = null,
                    status = ExperimentStatus.COMPLETED,
                    startDate = null,
                    endDate = null,
                    notes = null,
                    createdAt = 1_000L,
                    updatedAt = 5_000L,
                ),
            )
            expRepository.insert(
                Experiment(
                    id = "exp_planned",
                    gardenId = garden.id,
                    name = "Planned trial",
                    question = "Later?",
                    hypothesis = null,
                    status = ExperimentStatus.PLANNED,
                    startDate = null,
                    endDate = null,
                    notes = null,
                    createdAt = 2_000L,
                    updatedAt = 2_000L,
                ),
            )
            expRepository.insert(
                Experiment(
                    id = "exp_active",
                    gardenId = garden.id,
                    name = "Active trial",
                    question = "Does mulch help?",
                    hypothesis = null,
                    status = ExperimentStatus.ACTIVE,
                    startDate = null,
                    endDate = null,
                    notes = null,
                    createdAt = 3_000L,
                    updatedAt = 4_000L,
                ),
            )

            val viewModel = buildViewModel(repository, experimentRepository = expRepository)

            viewModel.uiState.test {
                assertEquals(HomeUiState.Loading, awaitItem())
                val item = awaitItem() as HomeUiState.Ready
                assertEquals(listOf("exp_active", "exp_planned"), item.activeExperiments.map { it.id })
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun uiState_bounds_recent_feed_and_uses_garden_location_completeness() =
        runTest(testDispatcher) {
            val repository = FakeGardenRepository()
            val activityRepo = FakeActivityRepository()
            val harvestRepo = FakeHarvestRepository()
            val partialCoordGarden =
                sampleGarden().copy(
                    countryCode = "ZA",
                    latitude = -33.92,
                    longitude = null,
                )
            repository.insert(partialCoordGarden)
            val baseTimeMillis = 1_720_000_000_000L // July 2024, after backdated 2024-01-05 harvest
            repeat(12) { idx ->
                activityRepo.insert(
                    Activity(
                        id = "act_$idx",
                        gardenId = partialCoordGarden.id,
                        activityType = ActivityType.WATERING,
                        occurredAt = baseTimeMillis + (idx + 1) * 1_000L,
                        createdAt = baseTimeMillis + (idx + 1) * 1_000L,
                        areaId = null,
                        growingSpaceId = null,
                        spatialObjectId = null,
                        plantInstanceId = null,
                        planId = null,
                        quantity = null,
                        unit = null,
                        detail = ActivityDetail.Plain,
                        dataOrigin = DataOrigin.USER_CREATED,
                        status = RecordStatus.ACTIVE,
                        notes = null,
                    ),
                )
            }
            val backdatedDate = LocalDate.of(2024, 1, 5)
            harvestRepo.insert(
                Harvest(
                    id = "har_backdated",
                    gardenId = partialCoordGarden.id,
                    activityId = "act_0",
                    date = KnownDate(backdatedDate),
                    quantity = 2.0,
                    unit = QuantityUnit.KILOGRAM,
                    createdAt = 99_000L,
                    plantInstanceId = null,
                    growingSpaceId = null,
                    sizeCategory = null,
                    preservationMethod = null,
                    notes = null,
                ),
            )

            val viewModel =
                buildViewModel(
                    repository = repository,
                    activityRepository = activityRepo,
                    harvestRepository = harvestRepo,
                )

            viewModel.uiState.test {
                assertEquals(HomeUiState.Loading, awaitItem())
                val ready = awaitItem() as HomeUiState.Ready
                val locationStep = ready.setupSteps.first { it.kind == SetupStepKind.LOCATION }
                assertEquals(false, locationStep.isComplete)
                assertEquals(5, ready.recentFeed.size)
                assertEquals("act_act_11", ready.recentFeed.first().id)
                assertTrue(ready.recentFeed.none { it.id == "harv_har_backdated" })

                repository.updateLocation(
                    id = partialCoordGarden.id,
                    location =
                        NewGardenLocation(
                            countryCode = "ZA",
                            region = null,
                            locality = null,
                            latitude = -33.92,
                            longitude = 18.42,
                            timezone = null,
                            hemisphere = Hemisphere.SOUTHERN,
                        ),
                    updatedAt = 2_000L,
                )
                val updated = awaitItem() as HomeUiState.Ready
                val updatedLocationStep = updated.setupSteps.first { it.kind == SetupStepKind.LOCATION }
                assertTrue(updatedLocationStep.isComplete)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun nonSoilObservationAndTemperatureMeasurement_doNotCompleteSoilStep() =
        runTest(testDispatcher) {
            val repository = FakeGardenRepository()
            val obsRepo = FakeObservationRepository()
            val measRepo = FakeMeasurementRepository()
            val garden = sampleGarden()
            repository.insert(garden)
            obsRepo.insert(
                Observation(
                    id = "obs_pest",
                    gardenId = garden.id,
                    activityId = "act_obs_pest",
                    observationType = ObservationType.PEST,
                    confidence = Confidence.HIGH,
                    observedAt = 5_000L,
                    createdAt = 5_000L,
                    areaId = null,
                    growingSpaceId = null,
                    spatialObjectId = null,
                    plantInstanceId = null,
                    structuredValues = null,
                    notes = "Aphids spotted",
                ),
            )
            measRepo.insert(
                Measurement(
                    id = "meas_temp",
                    gardenId = garden.id,
                    property = MeasurementProperty.TEMPERATURE,
                    value = 22.0,
                    unit = QuantityUnit.CELSIUS,
                    measuredAt = KnownDate(LocalDate.of(2025, 1, 1)),
                    confidence = Confidence.HIGH,
                    createdAt = 5_000L,
                    areaId = null,
                    growingSpaceId = null,
                    spatialObjectId = null,
                    plantInstanceId = null,
                    sourceId = null,
                    notes = null,
                ),
            )
            val viewModel = buildViewModel(repository, observationRepository = obsRepo, measurementRepository = measRepo)

            viewModel.uiState.test {
                assertEquals(HomeUiState.Loading, awaitItem())
                val initial = awaitItem() as HomeUiState.Ready
                assertFalse(initial.setupSteps.first { it.kind == SetupStepKind.SOIL_CONDITION }.isComplete)

                measRepo.insert(
                    Measurement(
                        id = "meas_ph",
                        gardenId = garden.id,
                        property = MeasurementProperty.PH,
                        value = 6.5,
                        unit = QuantityUnit.PH,
                        measuredAt = KnownDate(LocalDate.of(2025, 1, 2)),
                        confidence = Confidence.HIGH,
                        createdAt = 6_000L,
                        areaId = null,
                        growingSpaceId = null,
                        spatialObjectId = null,
                        plantInstanceId = null,
                        sourceId = null,
                        notes = null,
                    ),
                )
                val updated = awaitItem() as HomeUiState.Ready
                assertTrue(updated.setupSteps.first { it.kind == SetupStepKind.SOIL_CONDITION }.isComplete)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun onScreenResumed_refreshesInboxItems() =
        runTest(testDispatcher) {
            val repository = FakeGardenRepository()
            val planRepo = FakePlanRepository()
            val inboxRepo = FakeInboxItemRepository()
            val clock = FakeClock(nowMillisValue = 1_700_000_000_000L)
            val garden = sampleGarden()
            repository.insert(garden)
            val viewModel =
                buildViewModel(
                    repository = repository,
                    planRepository = planRepo,
                    inboxItemRepository = inboxRepo,
                    clock = clock,
                )

            val overdueRuleId = RefreshInboxItems.planOverdueRuleId("plan_overdue")
            viewModel.uiState.test {
                assertEquals(HomeUiState.Loading, awaitItem())
                val initial = awaitItem() as HomeUiState.Ready
                assertTrue(initial.priorityInbox.none { it.relatedEntityId == overdueRuleId })

                planRepo.insert(
                    samplePlan("plan_overdue", garden.id, PlanningStatus.SCHEDULED, updatedAt = 1_000L).copy(
                        plannedStart = KnownDate(LocalDate.of(2023, 1, 1)),
                        plannedEnd = KnownDate(LocalDate.of(2023, 1, 2)),
                    ),
                )
                viewModel.onScreenResumed()
                advanceUntilIdle()

                var latest = awaitItem() as HomeUiState.Ready
                while (latest.priorityInbox.none { it.relatedEntityId == overdueRuleId }) {
                    latest = awaitItem() as HomeUiState.Ready
                }
                assertTrue(latest.priorityInbox.any { it.relatedEntityId == overdueRuleId })
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun backdatedHarvest_sortsChronologicallyBehindNewerActivities() =
        runTest(testDispatcher) {
            val repository = FakeGardenRepository()
            val activityRepo = FakeActivityRepository()
            val harvestRepo = FakeHarvestRepository()
            val garden = sampleGarden()
            repository.insert(garden)
            activityRepo.insert(
                Activity(
                    id = "act_recent",
                    gardenId = garden.id,
                    activityType = ActivityType.WATERING,
                    occurredAt = 1_700_000_000_000L,
                    createdAt = 1_700_000_000_000L,
                    areaId = null,
                    growingSpaceId = null,
                    spatialObjectId = null,
                    plantInstanceId = null,
                    planId = null,
                    quantity = null,
                    unit = null,
                    detail = ActivityDetail.Plain,
                    dataOrigin = DataOrigin.USER_CREATED,
                    status = RecordStatus.ACTIVE,
                    notes = null,
                ),
            )
            val backdatedDate = LocalDate.of(2023, 1, 5)
            harvestRepo.insert(
                Harvest(
                    id = "har_old",
                    gardenId = garden.id,
                    activityId = "act_recent",
                    date = KnownDate(backdatedDate),
                    quantity = 1.5,
                    unit = QuantityUnit.KILOGRAM,
                    createdAt = 1_700_000_999_000L,
                    plantInstanceId = null,
                    growingSpaceId = null,
                    sizeCategory = null,
                    preservationMethod = null,
                    notes = null,
                ),
            )
            val viewModel = buildViewModel(repository, activityRepository = activityRepo, harvestRepository = harvestRepo)

            viewModel.uiState.test {
                assertEquals(HomeUiState.Loading, awaitItem())
                val ready = awaitItem() as HomeUiState.Ready
                assertEquals(listOf("act_act_recent", "harv_har_old"), ready.recentFeed.map { it.id })
                assertEquals(backdatedDate, (ready.recentFeed.last().label as HomeFeedLabel.Harvest).localDate)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun selectGarden_clearsPreviousTransientError() =
        runTest(testDispatcher) {
            val repository = FakeGardenRepository()
            repository.insert(sampleGarden().copy(id = "garden_1", name = "One"))
            repository.insert(sampleGarden().copy(id = "garden_2", name = "Two"))
            var shouldFail = true
            val toggleActiveRepo =
                object : ActiveGardenRepository by FakeActiveGardenRepository() {
                    override suspend fun setActiveGardenId(gardenId: String?) {
                        if (shouldFail) throw IOException("disk full")
                    }
                }
            val viewModel = buildViewModel(repository, activeGardenRepository = toggleActiveRepo)

            viewModel.uiState.test {
                assertEquals(HomeUiState.Loading, awaitItem())
                assertTrue(awaitItem() is HomeUiState.Ready)

                viewModel.selectGarden("garden_2")
                advanceUntilIdle()
                val errored = awaitItem() as HomeUiState.Ready
                assertEquals(R.string.home_error_switch_garden, errored.errorMessageRes)

                shouldFail = false
                viewModel.selectGarden("garden_2")
                advanceUntilIdle()
                val cleared = awaitItem() as HomeUiState.Ready
                assertNull(cleared.errorMessageRes)
                cancelAndIgnoreRemainingEvents()
            }
        }

    private fun samplePlan(
        id: String,
        gardenId: String,
        status: PlanningStatus,
        updatedAt: Long,
    ): Plan =
        Plan(
            id = id,
            gardenId = gardenId,
            planType = ActivityType.PLANTING,
            status = status,
            recordStatus = RecordStatus.ACTIVE,
            createdAt = 1_000L,
            updatedAt = updatedAt,
            plannedStart = null,
            plannedEnd = null,
            quantity = null,
            unit = null,
            priority = null,
            notes = null,
        )

    private fun sampleGarden(): Garden =
        Garden(
            id = "garden_test_0001",
            name = "Back Garden",
            description = null,
            countryCode = null,
            region = null,
            locality = null,
            latitude = null,
            longitude = null,
            timezone = null,
            hemisphere = Hemisphere.UNKNOWN,
            status = RecordStatus.DRAFT,
            createdAt = 1_700_000_000_000L,
            updatedAt = 1_700_000_000_000L,
        )
}
