package com.mytuin.gardenplanner.ui.garden

import androidx.lifecycle.SavedStateHandle
import com.mytuin.gardenplanner.domain.garden.OccupancyStatus
import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpaceFields
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.recommendations.RecommendationEngine
import com.mytuin.gardenplanner.domain.recommendations.SoilProfileEstimator
import com.mytuin.gardenplanner.domain.usecases.garden.ArchiveGrowingSpace
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveArea
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGrowingSpace
import com.mytuin.gardenplanner.domain.usecases.garden.RestoreGrowingSpace
import com.mytuin.gardenplanner.domain.usecases.plant.ObservePlantInstancesInGrowingSpace
import com.mytuin.gardenplanner.domain.usecases.recommendation.EvaluateSpaceRecommendations
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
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
import com.mytuin.gardenplanner.ui.navigation.Routes
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GrowingSpaceDetailViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private val spaceId = "growingspace_test_0001"
    private val gardenId = "garden_test_0001"
    private lateinit var repository: FakeGrowingSpaceRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = FakeGrowingSpaceRepository()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun buildViewModel(
        plantInstanceRepo: FakePlantInstanceRepository = FakePlantInstanceRepository(),
        plantRepo: FakePlantRepository = FakePlantRepository(),
        gardenRepo: FakeGardenRepository = FakeGardenRepository(),
        measurementRepo: FakeMeasurementRepository = FakeMeasurementRepository(),
        observationRepo: FakeObservationRepository = FakeObservationRepository(),
        activityRepo: FakeActivityRepository = FakeActivityRepository(),
    ): GrowingSpaceDetailViewModel {
        val clock = FakeClock(nowMillisValue = 1_700_000_500_000L)
        val soilRecordRepo = FakeSoilRecordRepository()
        val harvestRepo = FakeHarvestRepository()
        val harvestLossRepo = FakeHarvestLossRepository()
        val soilProfileEstimator = SoilProfileEstimator()
        val evaluator =
            EvaluateSpaceRecommendations(
                gardenRepository = gardenRepo,
                areaRepository =
                    com.mytuin.gardenplanner.testdoubles
                        .FakeAreaRepository(),
                growingSpaceRepository = repository,
                plantRepository = plantRepo,
                plantKnowledgeWriteRepository = FakePlantKnowledgeWriteRepository(plantRepo),
                plantInstanceRepository = plantInstanceRepo,
                plantInstanceHistoryRepository = FakePlantInstanceHistoryRepository(),
                measurementRepository = measurementRepo,
                observationRepository = observationRepo,
                soilRecordRepository = soilRecordRepo,
                harvestRepository = harvestRepo,
                harvestLossRepository = harvestLossRepo,
                problemRepository = FakeProblemRepository(),
                spatialObjectRepository = FakeSpatialObjectRepository(),
                gardenPreferenceRepository = FakeGardenPreferenceRepository(),
                rotationGroupRepository = FakeRotationGroupRepository(),
                activityRepository = activityRepo,
                experimentRepository = FakeExperimentRepository(),
                recommendationRepository = FakeRecommendationRepository(),
                userDecisionRepository = FakeUserDecisionRepository(),
                displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                engine = RecommendationEngine(soilProfileEstimator),
                clock = clock,
                computeDispatcher = testDispatcher,
            )
        val handle = SavedStateHandle(mapOf(Routes.GROWING_SPACE_DETAIL_ARG_ID to spaceId))
        return GrowingSpaceDetailViewModel(
            savedStateHandle = handle,
            observeGrowingSpace = ObserveGrowingSpace(repository),
            observeArea = ObserveArea(FakeAreaRepository()),
            archiveGrowingSpace = ArchiveGrowingSpace(repository, clock),
            restoreGrowingSpace = RestoreGrowingSpace(repository, clock),
            observePlantInstancesInGrowingSpace = ObservePlantInstancesInGrowingSpace(plantInstanceRepo),
            plantRepository = plantRepo,
            gardenRepository = gardenRepo,
            measurementRepository = measurementRepo,
            observationRepository = observationRepo,
            soilRecordRepository = soilRecordRepo,
            activityRepository = activityRepo,
            harvestRepository = harvestRepo,
            harvestLossRepository = harvestLossRepo,
            soilProfileEstimator = soilProfileEstimator,
            evaluateSpaceRecommendations = evaluator,
            displayPreferencesRepository = FakeDisplayPreferencesRepository(),
            clock = clock,
        ).also { it.computeDispatcher = testDispatcher }
    }

    @Test
    fun loads_space_and_emits_ready_state() =
        runTest(testDispatcher) {
            repository.insert(sampleSpace())
            val vm = buildViewModel()
            advanceUntilIdle()

            val state = vm.uiState.value
            assertEquals(false, state.isLoading)
            assertEquals(false, state.loadError)
            assertEquals("Bed 2", state.space?.name)
        }

    @Test
    fun null_space_sets_load_error() =
        runTest(testDispatcher) {
            val vm = buildViewModel()
            advanceUntilIdle()

            assertEquals(false, vm.uiState.value.isLoading)
            assertTrue(vm.uiState.value.loadError)
            assertNull(vm.uiState.value.space)
        }

    @Test
    fun archive_updates_status_and_emits_finished_event() =
        runTest(testDispatcher) {
            repository.insert(sampleSpace())
            val vm = buildViewModel()
            advanceUntilIdle()

            vm.archive()
            advanceUntilIdle()

            assertEquals(
                GrowingSpaceDetailUiState.FinishedEvent.ARCHIVED,
                vm.uiState.value.finishedEvent,
            )
            assertEquals(RecordStatus.ARCHIVED, repository.snapshot().single().status)
        }

    @Test
    fun restore_updates_status_and_emits_finished_event() =
        runTest(testDispatcher) {
            repository.insert(sampleSpace().copy(status = RecordStatus.ARCHIVED))
            val vm = buildViewModel()
            advanceUntilIdle()

            vm.restore()
            advanceUntilIdle()

            assertEquals(
                GrowingSpaceDetailUiState.FinishedEvent.RESTORED,
                vm.uiState.value.finishedEvent,
            )
            assertEquals(RecordStatus.ACTIVE, repository.snapshot().single().status)
        }

    @Test
    fun onFinishedHandled_clears_finishedEvent() =
        runTest(testDispatcher) {
            repository.insert(sampleSpace())
            val vm = buildViewModel()
            advanceUntilIdle()

            vm.archive()
            advanceUntilIdle()
            assertTrue(vm.uiState.value.finishedEvent != null)

            vm.onFinishedHandled()
            assertNull(vm.uiState.value.finishedEvent)
        }

    @Test
    fun soil_summary_includes_source_evidence_for_ph_measurement() =
        runTest(testDispatcher) {
            repository.insert(sampleSpace())
            val measurementRepo = FakeMeasurementRepository()
            measurementRepo.insert(
                Measurement(
                    id = "meas_ph_1",
                    gardenId = gardenId,
                    property = MeasurementProperty.PH,
                    value = PH_NEUTRAL,
                    unit = QuantityUnit.PH,
                    measuredAt = KnownDate(LocalDate.of(2025, 4, 10)),
                    confidence = Confidence.HIGH,
                    createdAt = 1_700_000_100_000L,
                    areaId = null,
                    growingSpaceId = spaceId,
                    spatialObjectId = null,
                    plantInstanceId = null,
                    sourceId = null,
                    notes = null,
                ),
            )
            val vm = buildViewModel(measurementRepo = measurementRepo)
            advanceUntilIdle()

            val ph =
                requireNotNull(
                    vm.uiState.value.conditionSummary
                        ?.ph,
                )
            assertEquals(PH_NEUTRAL, ph.value)
            assertTrue(ph.sourceEvidence.isNotEmpty())
        }

    @Test
    fun timeline_filters_entries_by_category_and_paginates_past_limit() =
        runTest(testDispatcher) {
            repository.insert(sampleSpace())
            val activityRepo = FakeActivityRepository()
            val observationRepo = FakeObservationRepository()
            val measurementRepo = FakeMeasurementRepository()

            repeat(BULK_ACTIVITY_COUNT) { idx ->
                activityRepo.insert(
                    Activity(
                        id = "act_$idx",
                        gardenId = gardenId,
                        activityType = ActivityType.WATERING,
                        occurredAt = 1_700_000_000_000L + idx,
                        createdAt = 1_700_000_000_000L + idx,
                        areaId = null,
                        growingSpaceId = spaceId,
                        spatialObjectId = null,
                        plantInstanceId = null,
                        planId = null,
                        quantity = null,
                        unit = null,
                        detail = ActivityDetail.Watering(method = null),
                        dataOrigin = null,
                        status = RecordStatus.ACTIVE,
                        notes = "Watered $idx",
                    ),
                )
            }
            observationRepo.insert(
                Observation(
                    id = "obs_1",
                    activityId = "act_0",
                    gardenId = gardenId,
                    observedAt = 1_700_000_050_000L,
                    observationType = ObservationType.SOIL,
                    confidence = Confidence.MODERATE,
                    createdAt = 1_700_000_050_000L,
                    areaId = null,
                    growingSpaceId = spaceId,
                    spatialObjectId = null,
                    plantInstanceId = null,
                    structuredValues = null,
                    notes = "Loamy crumb",
                ),
            )
            measurementRepo.insert(
                Measurement(
                    id = "meas_1",
                    gardenId = gardenId,
                    property = MeasurementProperty.PH,
                    value = PH_NEUTRAL,
                    unit = QuantityUnit.PH,
                    measuredAt = KnownDate(LocalDate.of(2025, 4, 10)),
                    confidence = Confidence.HIGH,
                    createdAt = 1_700_000_060_000L,
                    areaId = null,
                    growingSpaceId = spaceId,
                    spatialObjectId = null,
                    plantInstanceId = null,
                    sourceId = null,
                    notes = null,
                ),
            )

            val vm =
                buildViewModel(
                    measurementRepo = measurementRepo,
                    observationRepo = observationRepo,
                    activityRepo = activityRepo,
                )
            advanceUntilIdle()

            assertEquals(TOTAL_BULK_EVENTS, vm.uiState.value.totalTimelineEventsCount)
            assertEquals(DEFAULT_PAGE_SIZE, vm.uiState.value.timelineEvents.size)
            assertTrue(vm.uiState.value.hasMoreTimelineEvents)

            vm.showMoreTimelineEvents()
            advanceUntilIdle()
            assertEquals(TOTAL_BULK_EVENTS, vm.uiState.value.timelineEvents.size)
            assertEquals(false, vm.uiState.value.hasMoreTimelineEvents)

            vm.selectTimelineFilter(SpaceTimelineFilter.SOIL)
            advanceUntilIdle()
            assertEquals(1, vm.uiState.value.timelineEvents.size)
            assertEquals(
                SpaceTimelineFilter.SOIL,
                vm.uiState.value.timelineEvents
                    .single()
                    .category,
            )

            vm.selectTimelineFilter(SpaceTimelineFilter.OBSERVATIONS)
            advanceUntilIdle()
            assertEquals(1, vm.uiState.value.timelineEvents.size)
            assertEquals(
                SpaceTimelineFilter.OBSERVATIONS,
                vm.uiState.value.timelineEvents
                    .single()
                    .category,
            )

            vm.selectTimelineFilter(SpaceTimelineFilter.ALL)
            advanceUntilIdle()
            assertEquals(TOTAL_BULK_EVENTS, vm.uiState.value.timelineEvents.size)
        }

    @Test
    fun topMatches_populates_viable_crops_for_measured_space() =
        runTest(testDispatcher) {
            repository.insert(sampleSpace())
            val gardenRepo =
                FakeGardenRepository().apply {
                    insert(
                        Garden(
                            id = gardenId,
                            name = "Home Plot",
                            description = null,
                            countryCode = "NL",
                            region = null,
                            locality = null,
                            latitude = null,
                            longitude = null,
                            timezone = null,
                            hemisphere = Hemisphere.NORTHERN,
                            status = RecordStatus.ACTIVE,
                            createdAt = 1L,
                            updatedAt = 1L,
                        ),
                    )
                }
            val plantRepo =
                FakePlantRepository(
                    initialPlants =
                        listOf(
                            Plant(
                                id = "p_lettuce",
                                canonicalName = "Lettuce",
                                scientificName = null,
                                genus = null,
                                species = null,
                                family = "Asteraceae",
                                lifecycle = null,
                                description = null,
                                status = RecordStatus.ACTIVE,
                                createdAt = 1L,
                                updatedAt = 1L,
                                growthRate = null,
                                supportRequirement = null,
                                lightRequirement = LightRequirement.FULL_SUN,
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
                            ),
                        ),
                )
            val measurementRepo = FakeMeasurementRepository()
            measurementRepo.insert(
                Measurement(
                    id = "meas_sun",
                    gardenId = gardenId,
                    property = MeasurementProperty.SUNLIGHT_HOURS,
                    value = 7.0,
                    unit = QuantityUnit.HOUR,
                    measuredAt = KnownDate(LocalDate.of(2023, 11, 10)),
                    confidence = Confidence.HIGH,
                    createdAt = 1_700_000_100_000L,
                    areaId = null,
                    growingSpaceId = spaceId,
                    spatialObjectId = null,
                    plantInstanceId = null,
                    sourceId = null,
                    notes = null,
                ),
            )

            val vm = buildViewModel(plantRepo = plantRepo, gardenRepo = gardenRepo, measurementRepo = measurementRepo)
            advanceUntilIdle()

            assertEquals(1, vm.uiState.value.topMatches.size)
            assertEquals(
                "Lettuce",
                vm.uiState.value.topMatches
                    .single()
                    .plant.canonicalName,
            )
        }

    @Test
    fun space_updates_reactively_refresh_condition_summary() =
        runTest(testDispatcher) {
            repository.insert(sampleSpace().copy(spaceType = GrowingSpaceType.IN_GROUND_BED))
            val vm = buildViewModel()
            advanceUntilIdle()
            assertNull(
                vm.uiState.value.conditionSummary
                    ?.drainage
                    ?.value,
            )

            repository.updateFields(
                id = spaceId,
                fields =
                    GrowingSpaceFields(
                        name = "Updated Raised Bed",
                        spaceType = GrowingSpaceType.RAISED_BED,
                        description = null,
                        lengthMetres = 2.0,
                        widthMetres = 1.0,
                        heightMetres = null,
                        diameterMetres = null,
                        areaSquareMetres = 2.0,
                        volumeCubicMetres = null,
                        notes = null,
                    ),
                updatedAt = 2L,
            )
            advanceUntilIdle()

            assertEquals(
                "Updated Raised Bed",
                vm.uiState.value.conditionSummary
                    ?.space
                    ?.name,
            )
            assertTrue(
                vm.uiState.value.conditionSummary
                    ?.drainage
                    ?.value != null,
            )
        }

    @Test
    fun `bedCapacity tracks active and planned plantings using spacing facts`() =
        runTest {
            repository.insert(sampleSpace()) // 3.0m x 1.2m = 3.6 m²
            val tomato =
                Plant(
                    id = "p_tomato",
                    canonicalName = "Tomato",
                    scientificName = null,
                    genus = null,
                    species = null,
                    family = null,
                    lifecycle = PlantLifecycle.ANNUAL,
                    description = null,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                    growthRate = null,
                    supportRequirement = null,
                    lightRequirement = LightRequirement.FULL_SUN,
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
                    dataOrigin = com.mytuin.gardenplanner.domain.vocabulary.DataOrigin.BUILT_IN,
                )
            val plantRepo =
                FakePlantRepository(
                    initialPlants = listOf(tomato),
                    initialNumericFacts =
                        listOf(
                            PlantNumericFact(
                                plantId = "p_tomato",
                                factKind = PlantNumericFactKind.SPACING,
                                minValue = 50.0,
                                maxValue = 70.0,
                                typicalValue = 60.0, // 0.36 m² each
                                unit = QuantityUnit.CENTIMETRE,
                                notes = null,
                            ),
                        ),
                )
            val piRepo =
                FakePlantInstanceRepository().apply {
                    insert(
                        PlantInstance(
                            id = "pi_1",
                            gardenId = gardenId,
                            plantId = "p_tomato",
                            status = RecordStatus.ACTIVE,
                            cultivarId = null,
                            growingSpaceId = spaceId,
                            spatialObjectId = null,
                            name = null,
                            quantity = 4, // 1.44 m² active (40%)
                            plannedDate = null,
                            plantedDate = KnownDate(LocalDate.of(2026, 3, 1)),
                            expectedEndDate = null,
                            removedDate = null,
                            plantingStock = null,
                            lifecycle = PlantInstanceLifecycle.PLANTED,
                            geometry = null,
                            notes = null,
                            createdAt = 1L,
                            updatedAt = 1L,
                        ),
                    )
                    insert(
                        PlantInstance(
                            id = "pi_2",
                            gardenId = gardenId,
                            plantId = "p_tomato",
                            status = RecordStatus.ACTIVE,
                            cultivarId = null,
                            growingSpaceId = spaceId,
                            spatialObjectId = null,
                            name = null,
                            quantity = 1, // 0.36 m² planned (10%)
                            plannedDate = KnownDate(LocalDate.of(2026, 4, 1)),
                            plantedDate = null,
                            expectedEndDate = null,
                            removedDate = null,
                            plantingStock = null,
                            lifecycle = PlantInstanceLifecycle.PLANNED,
                            geometry = null,
                            notes = null,
                            createdAt = 1L,
                            updatedAt = 1L,
                        ),
                    )
                }
            val vm = buildViewModel(plantInstanceRepo = piRepo, plantRepo = plantRepo)
            advanceUntilIdle()

            val capacity = vm.uiState.value.bedCapacity!!
            assertEquals(3.6, capacity.dimensions.areaSquareMetres ?: 0.0, 1e-4)
            assertEquals(1.44, capacity.activeOccupiedSqM, 1e-4)
            assertEquals(0.36, capacity.plannedOccupiedSqM, 1e-4)
            assertEquals(50.0, capacity.utilizationPercent ?: 0.0, 1e-2)
            assertEquals(OccupancyStatus.PLENTY_OF_ROOM, capacity.status)
        }

    private fun sampleSpace(): GrowingSpace =
        GrowingSpace(
            id = spaceId,
            gardenId = gardenId,
            name = "Bed 2",
            spaceType = GrowingSpaceType.RAISED_BED,
            status = RecordStatus.ACTIVE,
            geometry = null,
            lengthMetres = 3.0,
            widthMetres = 1.2,
            heightMetres = null,
            diameterMetres = null,
            areaSquareMetres = null,
            volumeCubicMetres = null,
            description = null,
            areaId = null,
            notes = null,
            createdAt = 1_700_000_000_000L,
            updatedAt = 1_700_000_000_000L,
        )

    private companion object {
        const val PH_NEUTRAL = 6.5
        const val BULK_ACTIVITY_COUNT = 26
        const val TOTAL_BULK_EVENTS = 28
        const val DEFAULT_PAGE_SIZE = 25
    }
}
