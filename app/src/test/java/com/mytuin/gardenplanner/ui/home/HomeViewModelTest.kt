package com.mytuin.gardenplanner.ui.home

import app.cash.turbine.test
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGardens
import com.mytuin.gardenplanner.domain.usecases.garden.SetActiveGarden
import com.mytuin.gardenplanner.domain.usecases.inbox.CreateInboxItem
import com.mytuin.gardenplanner.domain.usecases.inbox.RefreshInboxItems
import com.mytuin.gardenplanner.domain.usecases.inbox.UpdateInboxItemStatus
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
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

    private fun buildViewModel(
        repository: FakeGardenRepository,
        experimentRepository: FakeExperimentRepository = FakeExperimentRepository(),
        activeGardenRepository: FakeActiveGardenRepository = FakeActiveGardenRepository(),
        displayPreferencesRepository: FakeDisplayPreferencesRepository = FakeDisplayPreferencesRepository(),
    ): HomeViewModel {
        val clock = FakeClock()
        val idGen = FakeIdGenerator()
        val spaceRepo = FakeGrowingSpaceRepository()
        val instanceRepo = FakePlantInstanceRepository()
        val inboxRepo = FakeInboxItemRepository()
        val planRepo = FakePlanRepository()
        val obsRepo = FakeObservationRepository()
        val measRepo = FakeMeasurementRepository()
        val refreshInboxItems =
            RefreshInboxItems(
                gardenRepository = repository,
                growingSpaceRepository = spaceRepo,
                plantInstanceRepository = instanceRepo,
                plantInstanceHistoryRepository = FakePlantInstanceHistoryRepository(),
                plantRepository = FakePlantRepository(),
                observationRepository = obsRepo,
                measurementRepository = measRepo,
                planRepository = planRepo,
                problemRepository = FakeProblemRepository(),
                experimentRepository = experimentRepository,
                inboxItemRepository = inboxRepo,
                createInboxItem = CreateInboxItem(inboxRepo, idGen, clock),
                updateInboxItemStatus = UpdateInboxItemStatus(inboxRepo, clock),
                clock = clock,
            )
        return HomeViewModel(
            observeActiveGarden = ObserveActiveGarden(repository, activeGardenRepository),
            observeGardens = ObserveGardens(repository),
            setActiveGarden = SetActiveGarden(activeGardenRepository),
            displayPreferencesRepository = displayPreferencesRepository,
            growingSpaceRepository = spaceRepo,
            plantInstanceRepository = instanceRepo,
            inboxItemRepository = inboxRepo,
            planRepository = planRepo,
            experimentRepository = experimentRepository,
            activityRepository = FakeActivityRepository(),
            observationRepository = obsRepo,
            measurementRepository = measRepo,
            harvestRepository = FakeHarvestRepository(),
            refreshInboxItems = refreshInboxItems,
            clock = clock,
        )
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

            val viewModel = buildViewModel(repository, expRepository)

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
            repeat(12) { idx ->
                activityRepo.insert(
                    com.mytuin.gardenplanner.domain.model.garden.Activity(
                        id = "act_$idx",
                        gardenId = partialCoordGarden.id,
                        activityType = com.mytuin.gardenplanner.domain.vocabulary.ActivityType.WATERING,
                        occurredAt = (idx + 1) * 1_000L,
                        createdAt = (idx + 1) * 1_000L,
                        areaId = null,
                        growingSpaceId = null,
                        spatialObjectId = null,
                        plantInstanceId = null,
                        planId = null,
                        quantity = null,
                        unit = null,
                        detail = com.mytuin.gardenplanner.domain.model.garden.ActivityDetail.Plain,
                        dataOrigin = com.mytuin.gardenplanner.domain.vocabulary.DataOrigin.USER_CREATED,
                        status = RecordStatus.ACTIVE,
                        notes = null,
                    ),
                )
            }
            harvestRepo.insert(
                com.mytuin.gardenplanner.domain.model.garden.Harvest(
                    id = "har_backdated",
                    gardenId = partialCoordGarden.id,
                    activityId = "act_0",
                    date =
                        com.mytuin.gardenplanner.domain.model.garden
                            .KnownDate(java.time.LocalDate.of(2024, 1, 5)),
                    quantity = 2.0,
                    unit = com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit.KILOGRAM,
                    createdAt = 99_000L,
                    plantInstanceId = null,
                    growingSpaceId = null,
                    sizeCategory = null,
                    preservationMethod = null,
                    notes = null,
                ),
            )

            val clock = FakeClock()
            val inboxRepo = FakeInboxItemRepository()
            val spaceRepo = FakeGrowingSpaceRepository()
            val instanceRepo = FakePlantInstanceRepository()
            val planRepo = FakePlanRepository()
            val obsRepo = FakeObservationRepository()
            val measRepo = FakeMeasurementRepository()
            val expRepo = FakeExperimentRepository()
            val refreshInbox =
                RefreshInboxItems(
                    gardenRepository = repository,
                    growingSpaceRepository = spaceRepo,
                    plantInstanceRepository = instanceRepo,
                    plantInstanceHistoryRepository = FakePlantInstanceHistoryRepository(),
                    plantRepository = FakePlantRepository(),
                    observationRepository = obsRepo,
                    measurementRepository = measRepo,
                    planRepository = planRepo,
                    problemRepository = FakeProblemRepository(),
                    experimentRepository = expRepo,
                    inboxItemRepository = inboxRepo,
                    createInboxItem = CreateInboxItem(inboxRepo, FakeIdGenerator(), clock),
                    updateInboxItemStatus = UpdateInboxItemStatus(inboxRepo, clock),
                    clock = clock,
                )
            val viewModel =
                HomeViewModel(
                    observeActiveGarden = ObserveActiveGarden(repository, FakeActiveGardenRepository()),
                    observeGardens = ObserveGardens(repository),
                    setActiveGarden = SetActiveGarden(FakeActiveGardenRepository()),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    growingSpaceRepository = spaceRepo,
                    plantInstanceRepository = instanceRepo,
                    inboxItemRepository = inboxRepo,
                    planRepository = planRepo,
                    experimentRepository = expRepo,
                    activityRepository = activityRepo,
                    observationRepository = obsRepo,
                    measurementRepository = measRepo,
                    harvestRepository = harvestRepo,
                    refreshInboxItems = refreshInbox,
                    clock = clock,
                )

            viewModel.uiState.test {
                assertEquals(HomeUiState.Loading, awaitItem())
                val ready = awaitItem() as HomeUiState.Ready
                val locationStep = ready.setupSteps.first { it.kind == SetupStepKind.LOCATION }
                assertEquals(false, locationStep.isComplete)
                assertEquals(5, ready.recentFeed.size)
                assertEquals("harv_har_backdated", ready.recentFeed.first().id)

                repository.updateLocation(
                    id = partialCoordGarden.id,
                    location =
                        com.mytuin.gardenplanner.domain.model.garden.NewGardenLocation(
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
