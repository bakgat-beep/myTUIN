package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.HarvestLoss
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossCause
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossSeverity
import com.mytuin.gardenplanner.domain.vocabulary.HarvestSizeCategory
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.testdoubles.FakeActiveGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeActivityRepository
import com.mytuin.gardenplanner.testdoubles.FakeDisplayPreferencesRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestLossRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestRepository
import com.mytuin.gardenplanner.testdoubles.FakeMeasurementRepository
import com.mytuin.gardenplanner.testdoubles.FakeObservationRepository
import com.mytuin.gardenplanner.testdoubles.FakePlanRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantRepository
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UnifiedHistoryViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    private lateinit var gardenRepo: FakeGardenRepository
    private lateinit var spaceRepo: FakeGrowingSpaceRepository
    private lateinit var plantInstanceRepo: FakePlantInstanceRepository
    private lateinit var plantRepo: FakePlantRepository
    private lateinit var activityRepo: FakeActivityRepository
    private lateinit var observationRepo: FakeObservationRepository
    private lateinit var harvestRepo: FakeHarvestRepository
    private lateinit var harvestLossRepo: FakeHarvestLossRepository
    private lateinit var measurementRepo: FakeMeasurementRepository
    private lateinit var planRepo: FakePlanRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        gardenRepo = FakeGardenRepository()
        spaceRepo = FakeGrowingSpaceRepository()
        plantInstanceRepo = FakePlantInstanceRepository()
        plantRepo = FakePlantRepository(initialPlants = listOf(samplePlant("p_tomato", "Tomato")))
        activityRepo = FakeActivityRepository()
        observationRepo = FakeObservationRepository()
        harvestRepo = FakeHarvestRepository()
        harvestLossRepo = FakeHarvestLossRepository()
        measurementRepo = FakeMeasurementRepository()
        planRepo = FakePlanRepository()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun buildVm() =
        UnifiedHistoryViewModel(
            observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
            growingSpaceRepository = spaceRepo,
            plantInstanceRepository = plantInstanceRepo,
            plantRepository = plantRepo,
            activityRepository = activityRepo,
            observationRepository = observationRepo,
            harvestRepository = harvestRepo,
            harvestLossRepository = harvestLossRepo,
            measurementRepository = measurementRepo,
            planRepository = planRepo,
            displayPreferencesRepository = FakeDisplayPreferencesRepository(),
        )

    @Test
    fun emits_NoGarden_without_active_garden() =
        runTest(dispatcher) {
            val vm = buildVm()
            val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()
            assertEquals(UnifiedHistoryUiState.NoGarden, vm.uiState.value)
            job.cancel()
        }

    @Test
    fun merges_all_record_types_and_filters_by_category_year_space_plant_search_and_archived() =
        runTest(dispatcher) {
            seedHistoryRecords()
            val vm = buildVm()
            val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()

            val initial = vm.uiState.value as UnifiedHistoryUiState.Ready
            assertEquals(7, initial.totalCount)
            assertEquals(listOf(2026, 2025), initial.availableYears)

            vm.selectCategory(UnifiedHistoryCategory.SOIL)
            testScheduler.advanceUntilIdle()
            assertEquals(2, (vm.uiState.value as UnifiedHistoryUiState.Ready).totalCount)

            vm.selectCategory(UnifiedHistoryCategory.ALL)
            vm.selectYear(2025)
            testScheduler.advanceUntilIdle()
            assertEquals(1, (vm.uiState.value as UnifiedHistoryUiState.Ready).totalCount)

            vm.selectYear(null)
            vm.selectSpace("s_1")
            vm.selectPlant("p_tomato")
            vm.setSearchQuery("ripe")
            testScheduler.advanceUntilIdle()
            val searched = vm.uiState.value as UnifiedHistoryUiState.Ready
            assertEquals(1, searched.totalCount)
            assertTrue(
                searched.yearGroups
                    .single()
                    .items
                    .single()
                    .kind is UnifiedHistoryKind.HarvestEntry,
            )

            vm.selectSpace(null)
            vm.selectPlant(null)
            vm.setSearchQuery("")
            vm.setIncludeArchived(true)
            testScheduler.advanceUntilIdle()
            assertEquals(8, (vm.uiState.value as UnifiedHistoryUiState.Ready).totalCount)
            job.cancel()
        }

    private suspend fun seedHistoryRecords() {
        gardenRepo.insert(
            Garden("g_1", "Plot", null, "ZA", null, null, null, null, "UTC", Hemisphere.SOUTHERN, RecordStatus.ACTIVE, 1L, 1L),
        )
        spaceRepo.insert(
            GrowingSpace(
                "s_1",
                "g_1",
                "Bed A",
                GrowingSpaceType.RAISED_BED,
                RecordStatus.ACTIVE,
                null,
                2.0,
                1.0,
                null,
                null,
                2.0,
                null,
                null,
                null,
                null,
                1L,
                1L,
            ),
        )
        plantInstanceRepo.insert(
            PlantInstance(
                "pi_1",
                "g_1",
                "p_tomato",
                RecordStatus.ACTIVE,
                null,
                "s_1",
                null,
                "Roma",
                4,
                null,
                KnownDate(LocalDate.of(2026, 1, 15)),
                null,
                null,
                null,
                PlantInstanceLifecycle.PLANTED,
                null,
                "Spring bed",
                1L,
                1L,
            ),
        )
        activityRepo.insert(
            Activity(
                "act_soil",
                "g_1",
                ActivityType.SOIL_WORK,
                Instant.parse("2025-11-10T09:00:00Z").toEpochMilli(),
                1L,
                null,
                "s_1",
                null,
                null,
                null,
                null,
                null,
                ActivityDetail.SoilWork(null),
                DataOrigin.USER_CREATED,
                RecordStatus.ACTIVE,
                "Forked compost",
            ),
        )
        activityRepo.insert(
            Activity(
                "act_arch",
                "g_1",
                ActivityType.WATERING,
                Instant.parse("2026-02-01T09:00:00Z").toEpochMilli(),
                1L,
                null,
                "s_1",
                null,
                null,
                null,
                null,
                null,
                ActivityDetail.Watering(null),
                DataOrigin.USER_CREATED,
                RecordStatus.ARCHIVED,
                "Archived soak",
            ),
        )
        observationRepo.insert(
            Observation(
                "obs_1",
                "act_obs_linked",
                "g_1",
                Instant.parse("2026-02-05T10:00:00Z").toEpochMilli(),
                ObservationType.PLANT,
                Confidence.HIGH,
                1L,
                null,
                "s_1",
                null,
                "pi_1",
                null,
                "Strong stems",
            ),
        )
        harvestRepo.insert(
            Harvest(
                "har_1",
                "act_har_linked",
                "g_1",
                KnownDate(LocalDate.of(2026, 3, 1)),
                3.2,
                QuantityUnit.KILOGRAM,
                1L,
                HarvestSizeCategory.LARGE,
                "pi_1",
                "s_1",
                "First ripe picking",
            ),
        )
        harvestLossRepo.insert(
            HarvestLoss(
                "loss_1",
                "g_1",
                KnownDate(LocalDate.of(2026, 3, 2)),
                0.4,
                QuantityUnit.KILOGRAM,
                1L,
                null,
                HarvestLossCause.PEST,
                HarvestLossSeverity.MINOR,
                "pi_1",
                "s_1",
                "Bird pecked",
            ),
        )
        measurementRepo.insert(
            Measurement(
                "meas_1",
                "g_1",
                MeasurementProperty.PH,
                6.4,
                QuantityUnit.PH,
                KnownDate(LocalDate.of(2026, 1, 5)),
                Confidence.HIGH,
                1L,
                null,
                "s_1",
                null,
                null,
                null,
                "pH probe",
            ),
        )
        planRepo.insert(
            Plan(
                "plan_1",
                "g_1",
                ActivityType.PRUNING,
                PlanningStatus.PLANNED,
                RecordStatus.ACTIVE,
                1L,
                1L,
                KnownDate(LocalDate.of(2026, 4, 1)),
                null,
                null,
                null,
                PlanningPriority.NORMAL,
                "Pinch suckers",
                null,
            ),
        )
    }

    private fun samplePlant(
        id: String,
        name: String,
    ) = Plant(
        id = id,
        canonicalName = name,
        scientificName = null,
        genus = null,
        species = null,
        family = "Solanaceae",
        lifecycle = null,
        description = null,
        status = RecordStatus.ACTIVE,
        createdAt = 1L,
        updatedAt = 1L,
        growthRate = null,
        supportRequirement = null,
        lightRequirement = null,
        shadeTolerance = null,
        temperatureClass = null,
        frostSensitivity = null,
        heatTolerance = null,
        droughtTolerance = null,
        salinityTolerance = null,
        waterloggingTolerance = null,
        maturity = null,
        maintenanceDemand = null,
        pollinationRequirement = null,
        containerSuitable = true,
        fertilityRequirement = null,
        toxicity = null,
    )
}
