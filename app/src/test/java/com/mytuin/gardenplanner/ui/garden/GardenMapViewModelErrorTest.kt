package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.MapBasemap
import com.mytuin.gardenplanner.domain.recommendations.RecommendationEngine
import com.mytuin.gardenplanner.domain.recommendations.SoilProfileEstimator
import com.mytuin.gardenplanner.domain.repository.ActiveGardenRepository
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveAreasInGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGardens
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGrowingSpacesInGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveSpatialObjectsInGarden
import com.mytuin.gardenplanner.domain.usecases.garden.SetActiveGarden
import com.mytuin.gardenplanner.domain.usecases.plant.ObservePlantInstancesInGarden
import com.mytuin.gardenplanner.domain.usecases.plant.ObservePlants
import com.mytuin.gardenplanner.domain.usecases.recommendation.EvaluateSpaceRecommendations
import com.mytuin.gardenplanner.testdoubles.FakeActiveGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeActivityRepository
import com.mytuin.gardenplanner.testdoubles.FakeAreaRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeDisplayPreferencesRepository
import com.mytuin.gardenplanner.testdoubles.FakeExperimentRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenPreferenceRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestLossRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestRepository
import com.mytuin.gardenplanner.testdoubles.FakeMeasurementRepository
import com.mytuin.gardenplanner.testdoubles.FakeObservationRepository
import com.mytuin.gardenplanner.testdoubles.FakePlanRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceHistoryRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantRepository
import com.mytuin.gardenplanner.testdoubles.FakeProblemRepository
import com.mytuin.gardenplanner.testdoubles.FakeRecommendationRepository
import com.mytuin.gardenplanner.testdoubles.FakeRotationGroupRepository
import com.mytuin.gardenplanner.testdoubles.FakeSoilRecordRepository
import com.mytuin.gardenplanner.testdoubles.FakeSpatialObjectRepository
import com.mytuin.gardenplanner.testdoubles.FakeUserDecisionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GardenMapViewModelErrorTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun setMapBasemap_and_switchGarden_failures_publish_transientErrorRes_and_clear() =
        runTest(dispatcher) {
            val failingPrefs: DisplayPreferencesRepository =
                object : DisplayPreferencesRepository by FakeDisplayPreferencesRepository() {
                    override suspend fun setMapBasemap(basemap: MapBasemap) {
                        throw IllegalStateException("prefs unavailable")
                    }
                }
            val failingActiveGarden: ActiveGardenRepository =
                object : ActiveGardenRepository by FakeActiveGardenRepository() {
                    override suspend fun setActiveGardenId(gardenId: String?) {
                        throw IllegalStateException("active garden write failed")
                    }
                }
            val gardenRepo = FakeGardenRepository()
            val areaRepo = FakeAreaRepository()
            val spaceRepo = FakeGrowingSpaceRepository()
            val objectRepo = FakeSpatialObjectRepository()
            val plantRepo = FakePlantRepository()
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val plantInstanceRepo = FakePlantInstanceRepository()
            val plantInstanceHistoryRepo = FakePlantInstanceHistoryRepository()
            val measurementRepo = FakeMeasurementRepository()
            val observationRepo = FakeObservationRepository()
            val soilRecordRepo = FakeSoilRecordRepository()
            val activityRepo = FakeActivityRepository()
            val problemRepo = FakeProblemRepository()
            val experimentRepo = FakeExperimentRepository()
            val rotationGroupRepo = FakeRotationGroupRepository()
            val planRepo = FakePlanRepository()
            val recommendationRepo = FakeRecommendationRepository()
            val clock = FakeClock(1_000_000L)
            val estimator = SoilProfileEstimator()

            val vm =
                GardenMapViewModel(
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, failingActiveGarden),
                    observeGardens = ObserveGardens(gardenRepo),
                    setActiveGarden = SetActiveGarden(failingActiveGarden),
                    observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(spaceRepo),
                    observeSpatialObjectsInGarden = ObserveSpatialObjectsInGarden(objectRepo),
                    observeAreasInGarden = ObserveAreasInGarden(areaRepo),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(plantInstanceRepo),
                    observePlants = ObservePlants(plantRepo),
                    plantRepository = plantRepo,
                    measurementRepository = measurementRepo,
                    observationRepository = observationRepo,
                    soilRecordRepository = soilRecordRepo,
                    activityRepository = activityRepo,
                    problemRepository = problemRepo,
                    experimentRepository = experimentRepo,
                    plantKnowledgeWriteRepository = writeRepo,
                    plantInstanceHistoryRepository = plantInstanceHistoryRepo,
                    rotationGroupRepository = rotationGroupRepo,
                    planRepository = planRepo,
                    recommendationRepository = recommendationRepo,
                    evaluateSpaceRecommendations =
                        EvaluateSpaceRecommendations(
                            gardenRepository = gardenRepo,
                            areaRepository = areaRepo,
                            growingSpaceRepository = spaceRepo,
                            plantRepository = plantRepo,
                            plantKnowledgeWriteRepository = writeRepo,
                            plantInstanceRepository = plantInstanceRepo,
                            plantInstanceHistoryRepository = plantInstanceHistoryRepo,
                            measurementRepository = measurementRepo,
                            observationRepository = observationRepo,
                            soilRecordRepository = soilRecordRepo,
                            harvestRepository = FakeHarvestRepository(),
                            harvestLossRepository = FakeHarvestLossRepository(),
                            problemRepository = problemRepo,
                            spatialObjectRepository = objectRepo,
                            gardenPreferenceRepository = FakeGardenPreferenceRepository(),
                            rotationGroupRepository = rotationGroupRepo,
                            activityRepository = activityRepo,
                            experimentRepository = experimentRepo,
                            recommendationRepository = recommendationRepo,
                            userDecisionRepository = FakeUserDecisionRepository(),
                            displayPreferencesRepository = failingPrefs,
                            engine = RecommendationEngine(soilProfileEstimator = estimator),
                            clock = clock,
                            computeDispatcher = dispatcher,
                        ),
                    soilProfileEstimator = estimator,
                    displayPreferencesRepository = failingPrefs,
                    clock = clock,
                    computeDispatcher = dispatcher,
                )

            assertNull(vm.transientErrorRes.value)

            vm.setMapBasemap(MapBasemap.SATELLITE)
            advanceUntilIdle()
            assertEquals(R.string.map_error_update_basemap, vm.transientErrorRes.value)

            vm.clearTransientError()
            assertNull(vm.transientErrorRes.value)

            vm.switchGarden("g_2")
            advanceUntilIdle()
            assertEquals(R.string.map_error_switch_garden, vm.transientErrorRes.value)

            vm.clearTransientError()
            assertNull(vm.transientErrorRes.value)
        }
}
