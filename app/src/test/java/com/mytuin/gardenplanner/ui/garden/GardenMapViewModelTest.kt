package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveAreasInGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGrowingSpacesInGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveSpatialObjectsInGarden
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.InfrastructureType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.testdoubles.FakeActiveGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeAreaRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeSpatialObjectRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GardenMapViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun sampleGarden() =
        Garden(
            id = "garden_1",
            name = "Back Garden",
            description = null,
            countryCode = "NZ",
            region = null,
            locality = null,
            latitude = -43.5321,
            longitude = 172.6362,
            timezone = null,
            hemisphere = Hemisphere.SOUTHERN,
            status = RecordStatus.ACTIVE,
            createdAt = 1L,
            updatedAt = 1L,
        )

    private fun sampleSpace(id: String) =
        GrowingSpace(
            id = id,
            gardenId = "garden_1",
            name = "Bed $id",
            spaceType = GrowingSpaceType.RAISED_BED,
            status = RecordStatus.ACTIVE,
            geometry =
                Geometry.Polygon(
                    listOf(
                        Coordinate(0.0, 0.0),
                        Coordinate(2.0, 0.0),
                        Coordinate(2.0, 1.0),
                        Coordinate(0.0, 1.0),
                        Coordinate(0.0, 0.0),
                    ),
                ),
            lengthMetres = null,
            widthMetres = null,
            heightMetres = null,
            diameterMetres = null,
            areaSquareMetres = null,
            volumeCubicMetres = null,
            description = null,
            areaId = null,
            notes = null,
            createdAt = 1L,
            updatedAt = 1L,
        )

    private fun sampleObject(id: String) =
        SpatialObject(
            id = id,
            gardenId = "garden_1",
            objectType = InfrastructureType.FENCE,
            geometry = Geometry.LineString(listOf(Coordinate(0.0, 0.0), Coordinate(5.0, 0.0))),
            status = RecordStatus.ACTIVE,
            name = "Fence",
            description = null,
            areaId = null,
            notes = null,
            createdAt = 1L,
            updatedAt = 1L,
        )

    private fun createViewModel(
        gardenRepo: FakeGardenRepository = FakeGardenRepository(),
        activeGardenRepo: FakeActiveGardenRepository = FakeActiveGardenRepository(),
        spaceRepo: FakeGrowingSpaceRepository = FakeGrowingSpaceRepository(),
        objectRepo: FakeSpatialObjectRepository = FakeSpatialObjectRepository(),
        areaRepo: FakeAreaRepository = FakeAreaRepository(),
        plantInstanceRepo: com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository =
            com.mytuin.gardenplanner.testdoubles
                .FakePlantInstanceRepository(),
        plantRepo: com.mytuin.gardenplanner.domain.repository.PlantRepository =
            com.mytuin.gardenplanner.testdoubles
                .FakePlantRepository(),
        measurementRepo: com.mytuin.gardenplanner.testdoubles.FakeMeasurementRepository =
            com.mytuin.gardenplanner.testdoubles
                .FakeMeasurementRepository(),
        observationRepo: com.mytuin.gardenplanner.testdoubles.FakeObservationRepository =
            com.mytuin.gardenplanner.testdoubles
                .FakeObservationRepository(),
        soilRecordRepo: com.mytuin.gardenplanner.testdoubles.FakeSoilRecordRepository =
            com.mytuin.gardenplanner.testdoubles
                .FakeSoilRecordRepository(),
        activityRepo: com.mytuin.gardenplanner.testdoubles.FakeActivityRepository =
            com.mytuin.gardenplanner.testdoubles
                .FakeActivityRepository(),
        problemRepo: com.mytuin.gardenplanner.testdoubles.FakeProblemRepository =
            com.mytuin.gardenplanner.testdoubles
                .FakeProblemRepository(),
        experimentRepo: com.mytuin.gardenplanner.domain.repository.ExperimentRepository =
            com.mytuin.gardenplanner.testdoubles
                .FakeExperimentRepository(),
        plantKnowledgeWriteRepo: com.mytuin.gardenplanner.domain.repository.PlantKnowledgeWriteRepository =
            com.mytuin.gardenplanner.testdoubles
                .FakePlantKnowledgeWriteRepository(
                    plantRepo as? com.mytuin.gardenplanner.testdoubles.FakePlantRepository
                        ?: com.mytuin.gardenplanner.testdoubles
                            .FakePlantRepository(),
                ),
        plantInstanceHistoryRepo: com.mytuin.gardenplanner.domain.repository.PlantInstanceHistoryRepository =
            com.mytuin.gardenplanner.testdoubles
                .FakePlantInstanceHistoryRepository(),
        rotationGroupRepo: com.mytuin.gardenplanner.domain.repository.RotationGroupRepository =
            com.mytuin.gardenplanner.testdoubles
                .FakeRotationGroupRepository(),
        planRepo: com.mytuin.gardenplanner.domain.repository.PlanRepository =
            com.mytuin.gardenplanner.testdoubles
                .FakePlanRepository(),
        recommendationRepo: com.mytuin.gardenplanner.domain.repository.RecommendationRepository =
            com.mytuin.gardenplanner.testdoubles
                .FakeRecommendationRepository(),
        displayPreferencesRepo: com.mytuin.gardenplanner.testdoubles.FakeDisplayPreferencesRepository =
            com.mytuin.gardenplanner.testdoubles
                .FakeDisplayPreferencesRepository(),
    ): GardenMapViewModel =
        GardenMapViewModel(
            observeActiveGarden = ObserveActiveGarden(gardenRepo, activeGardenRepo),
            observeGardens =
                com.mytuin.gardenplanner.domain.usecases.garden
                    .ObserveGardens(gardenRepo),
            setActiveGarden =
                com.mytuin.gardenplanner.domain.usecases.garden
                    .SetActiveGarden(activeGardenRepo),
            observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(spaceRepo),
            observeSpatialObjectsInGarden = ObserveSpatialObjectsInGarden(objectRepo),
            observeAreasInGarden = ObserveAreasInGarden(areaRepo),
            observePlantInstancesInGarden =
                com.mytuin.gardenplanner.domain.usecases.plant
                    .ObservePlantInstancesInGarden(plantInstanceRepo),
            observePlants =
                com.mytuin.gardenplanner.domain.usecases.plant
                    .ObservePlants(plantRepo),
            plantRepository = plantRepo,
            measurementRepository = measurementRepo,
            observationRepository = observationRepo,
            soilRecordRepository = soilRecordRepo,
            activityRepository = activityRepo,
            problemRepository = problemRepo,
            experimentRepository = experimentRepo,
            plantKnowledgeWriteRepository = plantKnowledgeWriteRepo,
            plantInstanceHistoryRepository = plantInstanceHistoryRepo,
            rotationGroupRepository = rotationGroupRepo,
            planRepository = planRepo,
            recommendationRepository = recommendationRepo,
            evaluateSpaceRecommendations =
                com.mytuin.gardenplanner.domain.usecases.recommendation.EvaluateSpaceRecommendations(
                    gardenRepository = gardenRepo,
                    areaRepository = areaRepo,
                    growingSpaceRepository = spaceRepo,
                    plantRepository = plantRepo,
                    plantKnowledgeWriteRepository = plantKnowledgeWriteRepo,
                    plantInstanceRepository = plantInstanceRepo,
                    plantInstanceHistoryRepository = plantInstanceHistoryRepo,
                    measurementRepository = measurementRepo,
                    observationRepository = observationRepo,
                    soilRecordRepository = soilRecordRepo,
                    harvestRepository =
                        com.mytuin.gardenplanner.testdoubles
                            .FakeHarvestRepository(),
                    harvestLossRepository =
                        com.mytuin.gardenplanner.testdoubles
                            .FakeHarvestLossRepository(),
                    problemRepository = problemRepo,
                    spatialObjectRepository = objectRepo,
                    gardenPreferenceRepository =
                        com.mytuin.gardenplanner.testdoubles
                            .FakeGardenPreferenceRepository(),
                    rotationGroupRepository = rotationGroupRepo,
                    activityRepository = activityRepo,
                    experimentRepository = experimentRepo,
                    recommendationRepository = recommendationRepo,
                    userDecisionRepository =
                        com.mytuin.gardenplanner.testdoubles
                            .FakeUserDecisionRepository(),
                    displayPreferencesRepository =
                        com.mytuin.gardenplanner.testdoubles
                            .FakeDisplayPreferencesRepository(),
                    engine =
                        com.mytuin.gardenplanner.domain.recommendations
                            .RecommendationEngine(
                                soilProfileEstimator =
                                    com.mytuin.gardenplanner.domain.recommendations
                                        .SoilProfileEstimator(),
                            ),
                    clock =
                        com.mytuin.gardenplanner.testdoubles
                            .FakeClock(1_000_000L),
                    computeDispatcher = dispatcher,
                ),
            soilProfileEstimator =
                com.mytuin.gardenplanner.domain.recommendations
                    .SoilProfileEstimator(),
            displayPreferencesRepository = displayPreferencesRepo,
            clock =
                com.mytuin.gardenplanner.testdoubles
                    .FakeClock(1_000_000L),
            computeDispatcher = dispatcher,
        )

    @Test
    fun `no garden emits NoGarden`() =
        runTest {
            val gardenRepo = FakeGardenRepository()
            val vm = createViewModel(gardenRepo = gardenRepo)
            val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()
            assertEquals(GardenMapUiState.NoGarden, vm.uiState.value)
            job.cancel()
        }

    @Test
    fun `garden without geometry emits NoGeometries`() =
        runTest {
            val gardenRepo = FakeGardenRepository()
            gardenRepo.insert(sampleGarden())
            val vm = createViewModel(gardenRepo = gardenRepo)
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()
            assertEquals(GardenMapUiState.NoGeometries, vm.uiState.value)
        }

    @Test
    fun `garden with shapes emits Ready with viewport and origin`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(sampleSpace("space_1")) }
            val objectRepo = FakeSpatialObjectRepository().apply { insert(sampleObject("object_1")) }
            val vm = createViewModel(gardenRepo = gardenRepo, spaceRepo = spaceRepo, objectRepo = objectRepo)
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()
            val state = vm.uiState.value
            assertTrue(state is GardenMapUiState.Ready)
            state as GardenMapUiState.Ready
            assertEquals("Back Garden", state.gardenName)
            assertEquals(-43.5321, state.origin.latitude, 1e-9)
            assertEquals(172.6362, state.origin.longitude, 1e-9)
            assertEquals(2, state.shapes.size)
            val ids = state.shapes.map { it.id }.toSet()
            assertEquals(setOf("space_1", "object_1"), ids)
        }

    @Test
    fun `hiding growing spaces kind excludes them from Ready shapes`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(sampleSpace("space_1")) }
            val objectRepo = FakeSpatialObjectRepository().apply { insert(sampleObject("object_1")) }
            val vm = createViewModel(gardenRepo = gardenRepo, spaceRepo = spaceRepo, objectRepo = objectRepo)
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()

            vm.setShowGrowingSpaces(false)
            testScheduler.advanceUntilIdle()

            val state = vm.uiState.value
            assertTrue(state is GardenMapUiState.Ready)
            state as GardenMapUiState.Ready
            assertEquals(1, state.shapes.size)
            assertEquals("object_1", state.shapes.first().id)
        }

    @Test
    fun `hiding every kind emits AllLayersHidden`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(sampleSpace("space_1")) }
            val objectRepo = FakeSpatialObjectRepository().apply { insert(sampleObject("object_1")) }
            val vm = createViewModel(gardenRepo = gardenRepo, spaceRepo = spaceRepo, objectRepo = objectRepo)
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()

            vm.setShowGrowingSpaces(false)
            vm.setShowSpatialObjects(false)
            testScheduler.advanceUntilIdle()

            assertEquals(GardenMapUiState.AllLayersHidden, vm.uiState.value)
        }

    @Test
    fun `resetFilters restores default and re-emits Ready`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(sampleSpace("space_1")) }
            val objectRepo = FakeSpatialObjectRepository().apply { insert(sampleObject("object_1")) }
            val vm = createViewModel(gardenRepo = gardenRepo, spaceRepo = spaceRepo, objectRepo = objectRepo)
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()

            vm.setShowGrowingSpaces(false)
            vm.setShowSpatialObjects(false)
            testScheduler.advanceUntilIdle()
            assertEquals(GardenMapUiState.AllLayersHidden, vm.uiState.value)

            vm.resetFilters()
            testScheduler.advanceUntilIdle()

            val state = vm.uiState.value
            assertTrue(state is GardenMapUiState.Ready)
            state as GardenMapUiState.Ready
            assertEquals(2, state.shapes.size)
            assertEquals(MapFilterState(), vm.filterState.value)
        }

    @Test
    fun `space name, distributed plant positions, and unplacedSpaces are surfaced in Ready`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val mappedSpace = sampleSpace("space_1")
            val unmappedSpace =
                GrowingSpace(
                    id = "space_unplaced",
                    gardenId = "garden_1",
                    name = "Herb Box",
                    spaceType = GrowingSpaceType.RAISED_BED,
                    status = RecordStatus.ACTIVE,
                    geometry = null,
                    lengthMetres = null,
                    widthMetres = null,
                    heightMetres = null,
                    diameterMetres = null,
                    areaSquareMetres = null,
                    volumeCubicMetres = null,
                    description = null,
                    areaId = null,
                    notes = null,
                    createdAt = 1L,
                    updatedAt = 1L,
                )
            val spaceRepo =
                FakeGrowingSpaceRepository().apply {
                    insert(mappedSpace)
                    insert(unmappedSpace)
                }
            val piRepo =
                com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository().apply {
                    insert(
                        com.mytuin.gardenplanner.domain.model.garden.PlantInstance(
                            id = "pi_1",
                            gardenId = "garden_1",
                            plantId = "p_1",
                            status = RecordStatus.ACTIVE,
                            cultivarId = null,
                            growingSpaceId = "space_1",
                            spatialObjectId = null,
                            name = "Basil",
                            quantity = 1,
                            plannedDate = null,
                            plantedDate = null,
                            expectedEndDate = null,
                            removedDate = null,
                            plantingStock = null,
                            lifecycle = com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle.PLANTED,
                            geometry = null,
                            notes = null,
                            createdAt = 1L,
                            updatedAt = 1L,
                        ),
                    )
                    insert(
                        com.mytuin.gardenplanner.domain.model.garden.PlantInstance(
                            id = "pi_2",
                            gardenId = "garden_1",
                            plantId = "p_1",
                            status = RecordStatus.ACTIVE,
                            cultivarId = null,
                            growingSpaceId = "space_1",
                            spatialObjectId = null,
                            name = "Parsley",
                            quantity = 1,
                            plannedDate = null,
                            plantedDate = null,
                            expectedEndDate = null,
                            removedDate = null,
                            plantingStock = null,
                            lifecycle = com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle.PLANTED,
                            geometry = null,
                            notes = null,
                            createdAt = 1L,
                            updatedAt = 1L,
                        ),
                    )
                }
            val vm = createViewModel(gardenRepo = gardenRepo, spaceRepo = spaceRepo, plantInstanceRepo = piRepo)
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.unplacedSpaces.collect {} }
            testScheduler.advanceUntilIdle()

            val state = vm.uiState.value as GardenMapUiState.Ready
            val spaceShape = state.shapes.first { it.id == "space_1" }
            assertEquals("Bed space_1", (spaceShape.kind as MapShapeKind.GrowingSpace).name)

            val plantPoints =
                state.shapes
                    .filter { it.kind is MapShapeKind.Plant }
                    .map { (it.geometry as Geometry.Point).at }
            assertEquals(2, plantPoints.size)
            assertTrue(plantPoints[0] != plantPoints[1])

            assertEquals(listOf("space_unplaced"), state.unplacedSpaces.map { it.id })
            assertEquals(listOf("space_unplaced"), vm.unplacedSpaces.value.map { it.id })
        }

    @Test
    fun `downstream flow failure emits Error instead of crashing`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val failingPlantRepo =
                object : com.mytuin.gardenplanner.domain.repository.PlantRepository by
                com.mytuin.gardenplanner.testdoubles
                    .FakePlantRepository() {
                    override fun observePlants(): kotlinx.coroutines.flow.Flow<
                        List<com.mytuin.gardenplanner.domain.model.plant.Plant>,
                    > =
                        kotlinx.coroutines.flow.flow {
                            error("Corrupt vocabulary value")
                        }
                }
            val vm = createViewModel(gardenRepo = gardenRepo, plantRepo = failingPlantRepo)
            val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()

            assertEquals(GardenMapUiState.Error, vm.uiState.value)
            job.cancel()
        }

    @Test
    fun `thematic overlays populate non-color badges and legends for all six modes`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(sampleSpace("space_1")) }
            val measRepo =
                com.mytuin.gardenplanner.testdoubles.FakeMeasurementRepository().apply {
                    insert(
                        com.mytuin.gardenplanner.domain.model.garden.Measurement(
                            id = "m_ph",
                            gardenId = "garden_1",
                            property = com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty.PH,
                            value = 6.4,
                            unit = com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit.PH,
                            measuredAt =
                                com.mytuin.gardenplanner.domain.model.garden
                                    .KnownDate(java.time.LocalDate.of(2026, 4, 1)),
                            confidence = com.mytuin.gardenplanner.domain.vocabulary.Confidence.HIGH,
                            createdAt = 1L,
                            areaId = null,
                            growingSpaceId = "space_1",
                            spatialObjectId = null,
                            plantInstanceId = null,
                            sourceId = null,
                            notes = null,
                        ),
                    )
                    insert(
                        com.mytuin.gardenplanner.domain.model.garden.Measurement(
                            id = "m_sun",
                            gardenId = "garden_1",
                            property = com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty.SUNLIGHT_HOURS,
                            value = 7.0,
                            unit = com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit.HOUR,
                            measuredAt =
                                com.mytuin.gardenplanner.domain.model.garden
                                    .KnownDate(java.time.LocalDate.of(2026, 4, 1)),
                            confidence = com.mytuin.gardenplanner.domain.vocabulary.Confidence.HIGH,
                            createdAt = 1L,
                            areaId = null,
                            growingSpaceId = "space_1",
                            spatialObjectId = null,
                            plantInstanceId = null,
                            sourceId = null,
                            notes = null,
                        ),
                    )
                }
            val actRepo =
                com.mytuin.gardenplanner.testdoubles.FakeActivityRepository().apply {
                    insert(
                        com.mytuin.gardenplanner.domain.model.garden.Activity(
                            id = "act_water",
                            gardenId = "garden_1",
                            activityType = com.mytuin.gardenplanner.domain.vocabulary.ActivityType.WATERING,
                            occurredAt = 999_000L,
                            createdAt = 1L,
                            areaId = null,
                            growingSpaceId = "space_1",
                            spatialObjectId = null,
                            plantInstanceId = null,
                            planId = null,
                            quantity = null,
                            unit = null,
                            detail =
                                com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
                                    .Watering(null),
                            dataOrigin = com.mytuin.gardenplanner.domain.vocabulary.DataOrigin.USER_CREATED,
                            status = RecordStatus.ACTIVE,
                            notes = null,
                        ),
                    )
                }
            val plantRepo =
                com.mytuin.gardenplanner.testdoubles.FakePlantRepository(
                    initialPlants =
                        listOf(
                            com.mytuin.gardenplanner.domain.model.plant.Plant(
                                id = "p_tom",
                                canonicalName = "Tomato",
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
                            ),
                        ),
                )
            val piRepo =
                com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository().apply {
                    insert(
                        sampleInstance("pi_now", "p_tom", com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle.PLANTED),
                    )
                    insert(
                        sampleInstance("pi_past", "p_tom", com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle.HARVESTED),
                    )
                }
            val problemRepo =
                com.mytuin.gardenplanner.testdoubles.FakeProblemRepository().apply {
                    insert(
                        com.mytuin.gardenplanner.domain.model.garden.Problem(
                            id = "prob_1",
                            gardenId = "garden_1",
                            name = "Blossom end rot",
                            problemType = com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory.NUTRIENT_ISSUE,
                            status = com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus.CONFIRMED,
                            createdAt = 1L,
                            updatedAt = 1L,
                            severity = com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity.MAJOR,
                            confidence = com.mytuin.gardenplanner.domain.vocabulary.Confidence.HIGH,
                            recordStatus = RecordStatus.ACTIVE,
                            description = null,
                            areaId = null,
                            growingSpaceId = "space_1",
                            plantInstanceId = null,
                            notes = null,
                            priority = com.mytuin.gardenplanner.domain.vocabulary.ProblemPriority.HIGH,
                        ),
                    )
                }
            val expRepo =
                com.mytuin.gardenplanner.testdoubles.FakeExperimentRepository().apply {
                    insert(
                        com.mytuin.gardenplanner.domain.model.garden.Experiment(
                            id = "exp_1",
                            gardenId = "garden_1",
                            name = "Mulch trial",
                            question = "Retains moisture?",
                            status = com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus.ACTIVE,
                            createdAt = 1L,
                            updatedAt = 1L,
                            hypothesis = null,
                            startDate = null,
                            endDate = null,
                            notes = null,
                        ),
                    )
                    addLink(
                        com.mytuin.gardenplanner.domain.model.garden.ExperimentLink(
                            experimentId = "exp_1",
                            linkedType = com.mytuin.gardenplanner.domain.vocabulary.ExperimentLinkType.ACTIVITY,
                            linkedId = "act_water",
                            notes = null,
                        ),
                    )
                }
            val vm =
                createViewModel(
                    gardenRepo = gardenRepo,
                    spaceRepo = spaceRepo,
                    plantInstanceRepo = piRepo,
                    plantRepo = plantRepo,
                    measurementRepo = measRepo,
                    activityRepo = actRepo,
                    problemRepo = problemRepo,
                    experimentRepo = expRepo,
                )
            val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

            val expectedBadges =
                mapOf(
                    MapThematicOverlay.SOIL to "pH 6.4",
                    MapThematicOverlay.LIGHT to "7.0h",
                    MapThematicOverlay.WATER to "Watered",
                    MapThematicOverlay.ROTATION to "Repeat: Solanaceae",
                    MapThematicOverlay.PROBLEMS to "1 issue",
                    MapThematicOverlay.EXPERIMENTS to "1 exp",
                )
            expectedBadges.forEach { (overlay, expectedBadge) ->
                vm.setThematicOverlay(overlay)
                testScheduler.advanceUntilIdle()
                val ready = vm.uiState.value as GardenMapUiState.Ready
                val spaceKind = ready.shapes.first { it.id == "space_1" }.kind as MapShapeKind.GrowingSpace
                assertEquals(expectedBadge, spaceKind.overlayBadge)
                assertTrue(ready.overlayLegend.isNotEmpty())
            }
            job.cancel()
        }

    @Test
    fun `plant lifecycle filters and switchGarden update map state`() =
        runTest {
            val garden1 = sampleGarden()
            val garden2 = garden1.copy(id = "garden_2", name = "Front Verge")
            val gardenRepo =
                FakeGardenRepository().apply {
                    insert(garden1)
                    insert(garden2)
                }
            val activeRepo = FakeActiveGardenRepository(garden1.id)
            val spaceRepo =
                FakeGrowingSpaceRepository().apply {
                    insert(sampleSpace("space_1"))
                    insert(sampleSpace("space_2").copy(gardenId = "garden_2"))
                }
            val piRepo =
                com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository().apply {
                    insert(sampleInstance("pi_plan", "p_1", com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle.PLANNED))
                    insert(sampleInstance("pi_act", "p_1", com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle.PLANTED))
                    insert(sampleInstance("pi_old", "p_1", com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle.HARVESTED))
                }
            val vm =
                createViewModel(
                    gardenRepo = gardenRepo,
                    activeGardenRepo = activeRepo,
                    spaceRepo = spaceRepo,
                    plantInstanceRepo = piRepo,
                )
            val job1 = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            val job2 = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.gardens.collect {} }
            testScheduler.advanceUntilIdle()

            val initial = vm.uiState.value as GardenMapUiState.Ready
            assertEquals(
                setOf("pi_plan", "pi_act"),
                initial.shapes
                    .filter { it.kind is MapShapeKind.Plant }
                    .map { it.id }
                    .toSet(),
            )

            vm.setShowPlannedPlants(false)
            vm.setShowHistoricalPlants(true)
            testScheduler.advanceUntilIdle()
            val toggled = vm.uiState.value as GardenMapUiState.Ready
            assertEquals(
                setOf("pi_act", "pi_old"),
                toggled.shapes
                    .filter { it.kind is MapShapeKind.Plant }
                    .map { it.id }
                    .toSet(),
            )

            vm.switchGarden("garden_2")
            testScheduler.advanceUntilIdle()
            val switched = vm.uiState.value as GardenMapUiState.Ready
            assertEquals("garden_2", switched.gardenId)
            assertEquals("Front Verge", switched.gardenName)
            assertEquals(2, switched.gardens.size)
            job1.cancel()
            job2.cancel()
        }

    private fun sampleInstance(
        id: String,
        plantId: String,
        lifecycle: com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle,
    ) = com.mytuin.gardenplanner.domain.model.garden.PlantInstance(
        id = id,
        gardenId = "garden_1",
        plantId = plantId,
        status = RecordStatus.ACTIVE,
        cultivarId = null,
        growingSpaceId = "space_1",
        spatialObjectId = null,
        name = id,
        quantity = 1,
        plannedDate = null,
        plantedDate = null,
        expectedEndDate = null,
        removedDate = null,
        plantingStock = null,
        lifecycle = lifecycle,
        geometry = null,
        notes = null,
        createdAt = 1L,
        updatedAt = 1L,
    )

    @Test
    fun `areas populate MapShapeKind Area, unplacedAreas, and selectAreaFilter`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val area1 =
                com.mytuin.gardenplanner.domain.model.garden.Area(
                    id = "area_1",
                    gardenId = "garden_1",
                    name = "Patio",
                    areaType = com.mytuin.gardenplanner.domain.vocabulary.AreaType.ZONE,
                    description = "Sunny corner",
                    geometry = MapEditorGeometryOps.rectangle(0.0, 0.0, 5.0, 5.0),
                    status = RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                )
            val areaUnplaced =
                area1.copy(
                    id = "area_2",
                    name = "Back Hedge",
                    geometry = null,
                )
            val areaRepo =
                FakeAreaRepository().apply {
                    insert(area1)
                    insert(areaUnplaced)
                }
            val spaceRepo =
                FakeGrowingSpaceRepository().apply {
                    insert(sampleSpace("space_in").copy(areaId = "area_1"))
                    insert(sampleSpace("space_out").copy(areaId = "area_2"))
                }
            val vm = createViewModel(gardenRepo = gardenRepo, spaceRepo = spaceRepo, areaRepo = areaRepo)
            val job1 = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            val job2 = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.unplacedAreas.collect {} }
            testScheduler.advanceUntilIdle()

            val ready = vm.uiState.value as GardenMapUiState.Ready
            assertEquals(listOf("area_2"), vm.unplacedAreas.value.map { it.id })
            val areaShape = ready.shapes.first { it.id == "area_1" }.kind as MapShapeKind.Area
            assertEquals("Patio", areaShape.name)
            assertEquals(1, areaShape.spaceCount)

            vm.selectAreaFilter("area_1")
            testScheduler.advanceUntilIdle()
            val filtered = vm.uiState.value as GardenMapUiState.Ready
            assertEquals(setOf("area_1", "space_in"), filtered.shapes.map { it.id }.toSet())

            vm.selectAreaFilter(null)
            testScheduler.advanceUntilIdle()
            val unfiltered = vm.uiState.value as GardenMapUiState.Ready
            assertEquals(setOf("area_1", "space_in", "space_out"), unfiltered.shapes.map { it.id }.toSet())

            job1.cancel()
            job2.cancel()
        }

    @Test
    fun `experiment overlay uses single garden link subscription without N+1 per-experiment queries`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(sampleSpace("space_1")) }
            val actRepo =
                com.mytuin.gardenplanner.testdoubles.FakeActivityRepository().apply {
                    listOf("act_1", "act_2").forEachIndexed { idx, actId ->
                        insert(
                            com.mytuin.gardenplanner.domain.model.garden.Activity(
                                id = actId,
                                gardenId = "garden_1",
                                activityType = com.mytuin.gardenplanner.domain.vocabulary.ActivityType.WATERING,
                                occurredAt = 1_000L + idx,
                                createdAt = 1_000L + idx,
                                areaId = null,
                                growingSpaceId = "space_1",
                                spatialObjectId = null,
                                plantInstanceId = null,
                                planId = null,
                                quantity = null,
                                unit = null,
                                detail =
                                    com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
                                        .Watering(null),
                                dataOrigin = com.mytuin.gardenplanner.domain.vocabulary.DataOrigin.USER_CREATED,
                                status = RecordStatus.ACTIVE,
                                notes = null,
                            ),
                        )
                    }
                }
            val backing =
                com.mytuin.gardenplanner.testdoubles.FakeExperimentRepository().apply {
                    repeat(3) { idx ->
                        insert(
                            com.mytuin.gardenplanner.domain.model.garden.Experiment(
                                id = "exp_$idx",
                                gardenId = "garden_1",
                                name = "Exp $idx",
                                question = "Q$idx?",
                                status = com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus.ACTIVE,
                                createdAt = 1L + idx,
                                updatedAt = 1L + idx,
                                hypothesis = null,
                                startDate = null,
                                endDate = null,
                                notes = null,
                            ),
                        )
                    }
                    addLink(
                        com.mytuin.gardenplanner.domain.model.garden.ExperimentLink(
                            experimentId = "exp_0",
                            linkedType = com.mytuin.gardenplanner.domain.vocabulary.ExperimentLinkType.ACTIVITY,
                            linkedId = "act_1",
                            notes = null,
                        ),
                    )
                }
            var perExperimentCalls = 0
            var gardenLinkCalls = 0
            val countingExpRepo =
                object : com.mytuin.gardenplanner.domain.repository.ExperimentRepository by backing {
                    override fun observeLinksForExperiment(experimentId: String) =
                        backing.observeLinksForExperiment(experimentId).also { perExperimentCalls += 1 }

                    override fun observeLinksInGarden(gardenId: String) =
                        backing.observeLinksInGarden(gardenId).also { gardenLinkCalls += 1 }
                }

            val vm =
                createViewModel(
                    gardenRepo = gardenRepo,
                    spaceRepo = spaceRepo,
                    activityRepo = actRepo,
                    experimentRepo = countingExpRepo,
                )
            val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            vm.setThematicOverlay(MapThematicOverlay.EXPERIMENTS)
            testScheduler.advanceUntilIdle()

            val initial = vm.uiState.value as GardenMapUiState.Ready
            assertEquals("1 exp", (initial.shapes.first { it.id == "space_1" }.kind as MapShapeKind.GrowingSpace).overlayBadge)
            assertEquals(0, perExperimentCalls)
            assertEquals(1, gardenLinkCalls)

            backing.addLink(
                com.mytuin.gardenplanner.domain.model.garden.ExperimentLink(
                    experimentId = "exp_1",
                    linkedType = com.mytuin.gardenplanner.domain.vocabulary.ExperimentLinkType.ACTIVITY,
                    linkedId = "act_2",
                    notes = null,
                ),
            )
            testScheduler.advanceUntilIdle()
            val updated = vm.uiState.value as GardenMapUiState.Ready
            assertEquals("2 exp", (updated.shapes.first { it.id == "space_1" }.kind as MapShapeKind.GrowingSpace).overlayBadge)
            assertEquals(0, perExperimentCalls)
            assertEquals(1, gardenLinkCalls)
            job.cancel()
        }

    @Test
    fun `partial or non-finite garden coordinates fall back to neutral origin without mixing partial coordinate`() =
        runTest {
            val partialGarden = sampleGarden().copy(latitude = -33.92, longitude = null)
            val gardenRepo = FakeGardenRepository().apply { insert(partialGarden) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(sampleSpace("space_1")) }
            val vm = createViewModel(gardenRepo = gardenRepo, spaceRepo = spaceRepo)
            val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()

            val partialState = vm.uiState.value as GardenMapUiState.Ready
            assertEquals(-43.5321, partialState.origin.latitude, 1e-4)
            assertEquals(172.6362, partialState.origin.longitude, 1e-4)

            gardenRepo.updateLocation(
                id = partialGarden.id,
                location =
                    com.mytuin.gardenplanner.domain.model.garden.NewGardenLocation(
                        countryCode = "ZA",
                        region = null,
                        locality = null,
                        latitude = Double.NaN,
                        longitude = 18.42,
                        timezone = null,
                        hemisphere = Hemisphere.SOUTHERN,
                    ),
                updatedAt = 2L,
            )
            testScheduler.advanceUntilIdle()
            val nanState = vm.uiState.value as GardenMapUiState.Ready
            assertTrue(nanState.origin.latitude.isFinite() && nanState.origin.longitude.isFinite())
            assertEquals(-43.5321, nanState.origin.latitude, 1e-4)
            assertEquals(172.6362, nanState.origin.longitude, 1e-4)
            job.cancel()
        }

    @Test
    fun `composable plant, family, cultivar, and season filters intersect without mutating repositories`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo =
                FakeGrowingSpaceRepository().apply {
                    insert(sampleSpace("space_1"))
                    insert(sampleSpace("space_2"))
                }
            val tomato =
                sampleCatalogPlant("plant_tomato", "Tomato", "Solanaceae")
            val basil =
                sampleCatalogPlant("plant_basil", "Basil", "Lamiaceae")
            val plantRepo =
                com.mytuin.gardenplanner.testdoubles.FakePlantRepository(
                    initialPlants = listOf(tomato, basil),
                    initialCultivars =
                        listOf(
                            com.mytuin.gardenplanner.domain.model.plant.Cultivar(
                                id = "cv_roma",
                                plantId = "plant_tomato",
                                name = "Roma",
                                description = null,
                                notes = null,
                                status = RecordStatus.ACTIVE,
                                createdAt = 1L,
                                updatedAt = 1L,
                            ),
                        ),
                    initialTemporalFacts =
                        listOf(
                            // FakeClock(1_000_000L) is January 1970 (month 1) in UTC/NZST
                            com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact(
                                plantId = "plant_tomato",
                                factKind = com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind.SOWING_PERIOD,
                                startMonth = 1,
                                startDay = null,
                                endMonth = 2,
                                endDay = null,
                                season = null,
                                hemisphere = Hemisphere.SOUTHERN,
                                geographicScope = null,
                                notes = null,
                            ),
                            com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact(
                                plantId = "plant_basil",
                                factKind = com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind.SOWING_PERIOD,
                                startMonth = 2,
                                startDay = null,
                                endMonth = 3,
                                endDay = null,
                                season = null,
                                hemisphere = Hemisphere.SOUTHERN,
                                geographicScope = null,
                                notes = null,
                            ),
                        ),
                )
            val piRepo =
                com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository().apply {
                    insert(
                        sampleInstance(
                            "pi_tom_roma",
                            "plant_tomato",
                            com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle.PLANTED,
                        ).copy(growingSpaceId = "space_1", cultivarId = "cv_roma"),
                    )
                    insert(
                        sampleInstance(
                            "pi_basil",
                            "plant_basil",
                            com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle.PLANTED,
                        ).copy(growingSpaceId = "space_2", cultivarId = null),
                    )
                }
            val vm =
                createViewModel(
                    gardenRepo = gardenRepo,
                    spaceRepo = spaceRepo,
                    plantInstanceRepo = piRepo,
                    plantRepo = plantRepo,
                )
            val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()

            val initial = vm.uiState.value as GardenMapUiState.Ready
            assertEquals(listOf("plant_basil", "plant_tomato"), initial.filterOptions.plants.map { it.id })
            assertEquals(listOf("Lamiaceae", "Solanaceae"), initial.filterOptions.families)
            assertEquals(listOf("cv_roma"), initial.filterOptions.cultivars.map { it.id })

            vm.selectPlantFilter("plant_tomato")
            testScheduler.advanceUntilIdle()
            val byPlant = vm.uiState.value as GardenMapUiState.Ready
            assertEquals(setOf("space_1", "pi_tom_roma"), byPlant.shapes.map { it.id }.toSet())

            // Conflicting family filter yields AllLayersHidden without deleting records
            vm.selectPlantFamilyFilter("Lamiaceae")
            testScheduler.advanceUntilIdle()
            assertEquals(GardenMapUiState.AllLayersHidden, vm.uiState.value)

            vm.selectPlantFamilyFilter(null)
            vm.selectCultivarFilter("cv_roma")
            vm.selectSeasonFilter(MapSeasonFilter.ACTIVE_THIS_MONTH)
            testScheduler.advanceUntilIdle()
            val intersected = vm.uiState.value as GardenMapUiState.Ready
            assertEquals(setOf("space_1", "pi_tom_roma"), intersected.shapes.map { it.id }.toSet())

            vm.selectSeasonFilter(MapSeasonFilter.UPCOMING)
            testScheduler.advanceUntilIdle()
            assertEquals(GardenMapUiState.AllLayersHidden, vm.uiState.value)

            vm.resetFilters()
            testScheduler.advanceUntilIdle()
            val restored = vm.uiState.value as GardenMapUiState.Ready
            assertEquals(setOf("space_1", "space_2", "pi_tom_roma", "pi_basil"), restored.shapes.map { it.id }.toSet())
            job.cancel()
        }

    @Test
    fun `switchGarden clears stale plant, family, and cultivar filters`() =
        runTest {
            val garden1 = sampleGarden()
            val garden2 = garden1.copy(id = "garden_2", name = "Front Verge")
            val gardenRepo =
                FakeGardenRepository().apply {
                    insert(garden1)
                    insert(garden2)
                }
            val activeRepo = FakeActiveGardenRepository(garden1.id)
            val spaceRepo =
                FakeGrowingSpaceRepository().apply {
                    insert(sampleSpace("space_1"))
                    insert(sampleSpace("space_2").copy(gardenId = "garden_2"))
                }
            val plantRepo =
                com.mytuin.gardenplanner.testdoubles.FakePlantRepository(
                    initialPlants = listOf(sampleCatalogPlant("plant_tomato", "Tomato", "Solanaceae")),
                )
            val piRepo =
                com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository().apply {
                    insert(
                        sampleInstance(
                            "pi_1",
                            "plant_tomato",
                            com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle.PLANTED,
                        ),
                    )
                }
            val vm =
                createViewModel(
                    gardenRepo = gardenRepo,
                    activeGardenRepo = activeRepo,
                    spaceRepo = spaceRepo,
                    plantInstanceRepo = piRepo,
                    plantRepo = plantRepo,
                )
            val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()

            vm.selectPlantFilter("plant_tomato")
            vm.selectPlantFamilyFilter("Solanaceae")
            vm.selectCultivarFilter("cv_roma")
            testScheduler.advanceUntilIdle()

            vm.switchGarden("garden_2")
            testScheduler.advanceUntilIdle()

            assertEquals(null, vm.filterState.value.selectedPlantId)
            assertEquals(null, vm.filterState.value.selectedPlantFamily)
            assertEquals(null, vm.filterState.value.selectedCultivarId)
            val switched = vm.uiState.value as GardenMapUiState.Ready
            assertEquals("garden_2", switched.gardenId)
            assertEquals(setOf("space_2"), switched.shapes.map { it.id }.toSet())
            job.cancel()
        }

    private fun sampleCatalogPlant(
        id: String,
        name: String,
        family: String,
    ) = com.mytuin.gardenplanner.domain.model.plant.Plant(
        id = id,
        canonicalName = name,
        scientificName = null,
        genus = null,
        species = null,
        family = family,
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

    @Test
    fun `suitability failure sets suitabilityEvaluationFailed and recovers when cleared`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(sampleSpace("space_1")) }
            val backingPlantRepo =
                com.mytuin.gardenplanner.testdoubles.FakePlantRepository(
                    initialPlants = listOf(sampleCatalogPlant("p_tom", "Tomato", "Solanaceae")),
                )
            var shouldFailSuitability = false
            val throwingPlantRepo =
                object : com.mytuin.gardenplanner.domain.repository.PlantRepository by backingPlantRepo {
                    override suspend fun getAllRelationships() =
                        if (shouldFailSuitability) {
                            error("Suitability read failed")
                        } else {
                            backingPlantRepo.getAllRelationships()
                        }
                }
            val vm =
                createViewModel(
                    gardenRepo = gardenRepo,
                    spaceRepo = spaceRepo,
                    plantRepo = throwingPlantRepo,
                )
            val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()

            shouldFailSuitability = true
            vm.selectSuitabilityPlant("p_tom")
            testScheduler.advanceUntilIdle()
            val failedState = vm.uiState.value as GardenMapUiState.Ready
            assertTrue(failedState.suitabilityEvaluationFailed)

            vm.setThematicOverlay(MapThematicOverlay.NONE)
            testScheduler.advanceUntilIdle()
            val recoveredState = vm.uiState.value as GardenMapUiState.Ready
            assertTrue(!recoveredState.suitabilityEvaluationFailed)
            job.cancel()
        }

    @Test
    fun `experiments overlay updates when PLAN target or RECOMMENDATION is linked`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(sampleSpace("space_1")) }
            val planRepo =
                com.mytuin.gardenplanner.testdoubles.FakePlanRepository().apply {
                    insert(
                        com.mytuin.gardenplanner.domain.model.garden.Plan(
                            id = "plan_1",
                            gardenId = "garden_1",
                            planType = com.mytuin.gardenplanner.domain.vocabulary.ActivityType.PLANTING,
                            status = com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus.PLANNED,
                            createdAt = 1L,
                            updatedAt = 1L,
                            recordStatus = RecordStatus.ACTIVE,
                            plannedStart = null,
                            plannedEnd = null,
                            quantity = null,
                            unit = null,
                            priority = null,
                            notes = null,
                            recurrence = null,
                        ),
                    )
                    addTarget(
                        planId = "plan_1",
                        targetType = com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType.GROWING_SPACE,
                        targetId = "space_1",
                        notes = null,
                    )
                }
            val expRepo =
                com.mytuin.gardenplanner.testdoubles.FakeExperimentRepository().apply {
                    insert(
                        com.mytuin.gardenplanner.domain.model.garden.Experiment(
                            id = "exp_plan",
                            gardenId = "garden_1",
                            name = "Plan Trial",
                            question = "Works?",
                            status = com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus.ACTIVE,
                            createdAt = 1L,
                            updatedAt = 1L,
                            hypothesis = null,
                            startDate = null,
                            endDate = null,
                            notes = null,
                        ),
                    )
                    addLink(
                        com.mytuin.gardenplanner.domain.model.garden.ExperimentLink(
                            experimentId = "exp_plan",
                            linkedType = com.mytuin.gardenplanner.domain.vocabulary.ExperimentLinkType.PLAN,
                            linkedId = "plan_1",
                            notes = null,
                        ),
                    )
                }
            val vm =
                createViewModel(
                    gardenRepo = gardenRepo,
                    spaceRepo = spaceRepo,
                    experimentRepo = expRepo,
                    planRepo = planRepo,
                )
            val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            vm.setThematicOverlay(MapThematicOverlay.EXPERIMENTS)
            testScheduler.advanceUntilIdle()

            val ready = vm.uiState.value as GardenMapUiState.Ready
            val spaceKind = ready.shapes.first { it.id == "space_1" }.kind as MapShapeKind.GrowingSpace
            assertEquals("1 exp", spaceKind.overlayBadge)
            job.cancel()
        }

    @Test
    fun `switchGarden resets lifecycle toggles overlays and layer visibility`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val vm = createViewModel(gardenRepo = gardenRepo)
            vm.setShowAreas(false)
            vm.setShowPlants(false)
            vm.setShowPlannedPlants(false)
            vm.setShowHistoricalPlants(true)
            vm.setThematicOverlay(MapThematicOverlay.SOIL)
            vm.switchGarden("garden_2")
            testScheduler.advanceUntilIdle()
            assertEquals(MapFilterState(), vm.filterState.value)
        }

    @Test
    fun `setMapBasemap persists selection and updates StateFlow`() =
        runTest {
            val prefsRepo =
                com.mytuin.gardenplanner.testdoubles
                    .FakeDisplayPreferencesRepository()
            val vm = createViewModel(displayPreferencesRepo = prefsRepo)
            val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.mapBasemap.collect {} }
            testScheduler.advanceUntilIdle()
            assertEquals(com.mytuin.gardenplanner.domain.display.MapBasemap.DEFAULT, vm.mapBasemap.value)

            vm.setMapBasemap(com.mytuin.gardenplanner.domain.display.MapBasemap.STREET)
            testScheduler.advanceUntilIdle()
            assertEquals(com.mytuin.gardenplanner.domain.display.MapBasemap.STREET, vm.mapBasemap.value)

            vm.setMapBasemap(com.mytuin.gardenplanner.domain.display.MapBasemap.NONE)
            testScheduler.advanceUntilIdle()
            assertEquals(com.mytuin.gardenplanner.domain.display.MapBasemap.NONE, vm.mapBasemap.value)
            job.cancel()
        }

    @Test
    fun `ready state exposes hasValidCoordinates from active garden`() =
        runTest {
            val gardenRepo =
                FakeGardenRepository().apply {
                    insert(sampleGarden())
                }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(sampleSpace("s1")) }
            val vm = createViewModel(gardenRepo = gardenRepo, spaceRepo = spaceRepo)
            val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()

            val withCoords = vm.uiState.value as GardenMapUiState.Ready
            assertTrue(withCoords.hasValidCoordinates)

            gardenRepo.updateLocation(
                id = "garden_1",
                location =
                    com.mytuin.gardenplanner.domain.model.garden.NewGardenLocation(
                        countryCode = "NZ",
                        region = null,
                        locality = null,
                        latitude = null,
                        longitude = null,
                        timezone = null,
                        hemisphere = Hemisphere.SOUTHERN,
                    ),
                updatedAt = 2L,
            )
            testScheduler.advanceUntilIdle()
            val withoutCoords = vm.uiState.value as GardenMapUiState.Ready
            assertEquals(false, withoutCoords.hasValidCoordinates)
            job.cancel()
        }
}
