package com.mytuin.gardenplanner.ui.plants

import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantAlias
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.recommendations.RecommendationEngine
import com.mytuin.gardenplanner.domain.recommendations.SoilProfileEstimator
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGrowingSpacesInGarden
import com.mytuin.gardenplanner.domain.usecases.plant.CultivarDraft
import com.mytuin.gardenplanner.domain.usecases.plant.ObservePlantInstancesInGarden
import com.mytuin.gardenplanner.domain.usecases.plant.ObservePlants
import com.mytuin.gardenplanner.domain.usecases.plant.SaveCustomCultivar
import com.mytuin.gardenplanner.domain.usecases.recommendation.EvaluateSpaceRecommendations
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.PlantAliasType
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantRole
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.testdoubles.FakeActiveGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeActivityRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeDisplayPreferencesRepository
import com.mytuin.gardenplanner.testdoubles.FakeExperimentRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenPreferenceRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestLossRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestRepository
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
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
import com.mytuin.gardenplanner.testdoubles.FakeTransactionRunner
import com.mytuin.gardenplanner.testdoubles.FakeUserDecisionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlantsViewModelTest {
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
            name = "Home Plot",
            description = null,
            countryCode = null,
            region = null,
            locality = null,
            latitude = null,
            longitude = null,
            timezone = null,
            hemisphere = Hemisphere.NORTHERN,
            status = RecordStatus.ACTIVE,
            createdAt = 1L,
            updatedAt = 1L,
        )

    private fun sampleSpace() =
        GrowingSpace(
            id = "space_north",
            gardenId = "garden_1",
            name = "North Bed",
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

    private fun samplePlant(
        id: String,
        name: String,
        light: LightRequirement? = null,
        frost: FrostSensitivity? = null,
        lifecycle: PlantLifecycle? = null,
        containerSuitable: Boolean? = null,
        origin: DataOrigin = DataOrigin.BUILT_IN,
    ) = Plant(
        id = id,
        canonicalName = name,
        scientificName = null,
        genus = null,
        species = null,
        family = null,
        lifecycle = lifecycle,
        description = null,
        status = RecordStatus.ACTIVE,
        createdAt = 1L,
        updatedAt = 1L,
        growthRate = null,
        supportRequirement = null,
        lightRequirement = light,
        shadeTolerance = null,
        temperatureClass = null,
        frostSensitivity = frost,
        heatTolerance = null,
        droughtTolerance = null,
        salinityTolerance = null,
        waterloggingTolerance = null,
        maturity = null,
        maintenanceDemand = null,
        pollinationRequirement = null,
        containerSuitable = containerSuitable,
        fertilityRequirement = null,
        toxicity = null,
        dataOrigin = origin,
    )

    private fun buildEvaluator(
        gardenRepo: FakeGardenRepository = FakeGardenRepository(),
        spaceRepo: FakeGrowingSpaceRepository = FakeGrowingSpaceRepository(),
        plantRepo: com.mytuin.gardenplanner.domain.repository.PlantRepository = FakePlantRepository(),
        piRepo: FakePlantInstanceRepository = FakePlantInstanceRepository(),
        rotationRepo: FakeRotationGroupRepository = FakeRotationGroupRepository(),
        measurementRepo: FakeMeasurementRepository = FakeMeasurementRepository(),
    ) = EvaluateSpaceRecommendations(
        gardenRepository = gardenRepo,
        areaRepository =
            com.mytuin.gardenplanner.testdoubles
                .FakeAreaRepository(),
        growingSpaceRepository = spaceRepo,
        plantRepository = plantRepo,
        plantKnowledgeWriteRepository = FakePlantKnowledgeWriteRepository(plantRepo as? FakePlantRepository ?: FakePlantRepository()),
        plantInstanceRepository = piRepo,
        plantInstanceHistoryRepository = FakePlantInstanceHistoryRepository(),
        measurementRepository = measurementRepo,
        observationRepository = FakeObservationRepository(),
        soilRecordRepository = FakeSoilRecordRepository(),
        harvestRepository = FakeHarvestRepository(),
        harvestLossRepository = FakeHarvestLossRepository(),
        problemRepository = FakeProblemRepository(),
        spatialObjectRepository = FakeSpatialObjectRepository(),
        gardenPreferenceRepository = FakeGardenPreferenceRepository(),
        rotationGroupRepository = rotationRepo,
        activityRepository = FakeActivityRepository(),
        experimentRepository = FakeExperimentRepository(),
        recommendationRepository = FakeRecommendationRepository(),
        userDecisionRepository = FakeUserDecisionRepository(),
        displayPreferencesRepository = FakeDisplayPreferencesRepository(),
        engine = RecommendationEngine(SoilProfileEstimator()),
        clock = FakeClock(1_000L),
        computeDispatcher = dispatcher,
    )

    private fun sampleInstance(
        id: String,
        plantId: String,
        lifecycle: PlantInstanceLifecycle,
        spaceId: String? = null,
        cultivarId: String? = null,
    ) = PlantInstance(
        id = id,
        gardenId = "garden_1",
        plantId = plantId,
        status = RecordStatus.ACTIVE,
        cultivarId = cultivarId,
        growingSpaceId = spaceId,
        spatialObjectId = null,
        name = null,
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
    fun `myPlants search and lifecycle filter narrow results cleanly`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(sampleSpace()) }
            val plantRepo =
                FakePlantRepository(
                    initialPlants =
                        listOf(
                            samplePlant("p_tom", "Tomato"),
                            samplePlant("p_basil", "Basil"),
                        ),
                    initialCultivars =
                        listOf(
                            Cultivar("c_roma", "p_tom", "Roma", null, null, RecordStatus.ACTIVE, 1L, 1L),
                        ),
                )
            val piRepo =
                FakePlantInstanceRepository().apply {
                    insert(sampleInstance("pi_1", "p_tom", PlantInstanceLifecycle.PLANTED, "space_north", "c_roma"))
                    insert(sampleInstance("pi_2", "p_basil", PlantInstanceLifecycle.PLANNED))
                    insert(sampleInstance("pi_3", "p_tom", PlantInstanceLifecycle.HARVESTED))
                }

            val vm =
                PlantsViewModel(
                    observePlants = ObservePlants(plantRepo),
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(piRepo),
                    observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(spaceRepo),
                    plantRepository = plantRepo,
                    plantKnowledgeWriteRepository = FakePlantKnowledgeWriteRepository(plantRepo),
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    evaluateSpaceRecommendations = buildEvaluator(gardenRepo, spaceRepo, plantRepo, piRepo),
                    saveCustomCultivar =
                        SaveCustomCultivar(
                            plantRepo,
                            FakePlantKnowledgeWriteRepository(plantRepo),
                            FakeIdGenerator(),
                            FakeClock(1_000L),
                            FakeTransactionRunner(),
                        ),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                ).also { it.computeDispatcher = dispatcher }
            testScheduler.advanceUntilIdle()

            assertEquals(3, vm.uiState.value.filteredMyPlants.size)

            vm.onMyPlantsFilterSelected(MyPlantsFilter.GROWING)
            assertEquals(
                listOf("pi_1"),
                vm.uiState.value.filteredMyPlants
                    .map { it.instance.id },
            )

            vm.onMyPlantsFilterSelected(MyPlantsFilter.PLANNED)
            assertEquals(
                listOf("pi_2"),
                vm.uiState.value.filteredMyPlants
                    .map { it.instance.id },
            )

            vm.onMyPlantsFilterSelected(MyPlantsFilter.PAST)
            assertEquals(
                listOf("pi_3"),
                vm.uiState.value.filteredMyPlants
                    .map { it.instance.id },
            )

            vm.onMyPlantsFilterSelected(MyPlantsFilter.ALL)
            vm.onMyPlantsQueryChange("North Bed")
            assertEquals(
                listOf("pi_1"),
                vm.uiState.value.filteredMyPlants
                    .map { it.instance.id },
            )

            vm.onMyPlantsQueryChange("Roma")
            assertEquals(
                listOf("pi_1"),
                vm.uiState.value.filteredMyPlants
                    .map { it.instance.id },
            )
        }

    @Test
    fun `catalog excludes plant_example_ placeholder plants`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val plantRepo =
                FakePlantRepository(
                    initialPlants =
                        listOf(
                            samplePlant("plant_example_a", "Example Plant A"),
                            samplePlant("plant_example_b", "Example Plant B"),
                            samplePlant("plant_tomato", "Tomato"),
                        ),
                )
            val vm =
                PlantsViewModel(
                    observePlants = ObservePlants(plantRepo),
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(FakePlantInstanceRepository()),
                    observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(FakeGrowingSpaceRepository()),
                    plantRepository = plantRepo,
                    plantKnowledgeWriteRepository = FakePlantKnowledgeWriteRepository(plantRepo),
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    evaluateSpaceRecommendations = buildEvaluator(gardenRepo = gardenRepo, plantRepo = plantRepo),
                    saveCustomCultivar =
                        SaveCustomCultivar(
                            plantRepo,
                            FakePlantKnowledgeWriteRepository(plantRepo),
                            FakeIdGenerator(),
                            FakeClock(1_000L),
                            FakeTransactionRunner(),
                        ),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                ).also { it.computeDispatcher = dispatcher }
            testScheduler.advanceUntilIdle()

            assertEquals(
                listOf("plant_tomato"),
                vm.uiState.value.allPlants
                    .map { it.id },
            )
            assertEquals(
                listOf("plant_tomato"),
                vm.uiState.value.filteredPlants
                    .map { it.id },
            )
        }

    @Test
    fun `search matches aliases and cultivars and vegetables category excludes herbs and fruit`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val plantRepo =
                FakePlantRepository(
                    initialPlants =
                        listOf(
                            samplePlant("plant_aubergine", "Eggplant"),
                            samplePlant("plant_basil", "Basil"),
                            samplePlant("plant_strawberry", "Strawberry"),
                        ),
                    initialAliases =
                        listOf(
                            PlantAlias("al_1", "plant_aubergine", "Aubergine", PlantAliasType.COMMON_NAME, "en"),
                        ),
                    initialCultivars =
                        listOf(
                            Cultivar("cv_1", "plant_strawberry", "Albion", null, null, RecordStatus.ACTIVE, 1L, 1L),
                        ),
                )
            val vm =
                PlantsViewModel(
                    observePlants = ObservePlants(plantRepo),
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(FakePlantInstanceRepository()),
                    observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(FakeGrowingSpaceRepository()),
                    plantRepository = plantRepo,
                    plantKnowledgeWriteRepository = FakePlantKnowledgeWriteRepository(plantRepo),
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    evaluateSpaceRecommendations = buildEvaluator(gardenRepo = gardenRepo, plantRepo = plantRepo),
                    saveCustomCultivar =
                        SaveCustomCultivar(
                            plantRepo,
                            FakePlantKnowledgeWriteRepository(plantRepo),
                            FakeIdGenerator(),
                            FakeClock(1_000L),
                            FakeTransactionRunner(),
                        ),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                ).also { it.computeDispatcher = dispatcher }
            testScheduler.advanceUntilIdle()

            vm.onSearchQueryChange("Aubergine")
            assertEquals(
                listOf("plant_aubergine"),
                vm.uiState.value.filteredPlants
                    .map { it.id },
            )
            assertEquals("Aubergine", vm.uiState.value.matchedHintsByPlantId["plant_aubergine"])

            vm.onSearchQueryChange("Albion")
            assertEquals(
                listOf("plant_strawberry"),
                vm.uiState.value.filteredPlants
                    .map { it.id },
            )
            assertEquals("Albion", vm.uiState.value.matchedHintsByPlantId["plant_strawberry"])

            vm.onSearchQueryChange("")
            vm.onCategorySelected(PlantCategory.VEGETABLES)
            assertEquals(
                listOf("plant_aubergine"),
                vm.uiState.value.filteredPlants
                    .map { it.id },
            )
        }

    @Test
    fun `observePlants failure sets hasError without throwing`() =
        runTest {
            val delegate = FakePlantRepository()
            val failingRepo =
                object : com.mytuin.gardenplanner.domain.repository.PlantRepository by delegate {
                    override fun observePlants(): kotlinx.coroutines.flow.Flow<List<Plant>> =
                        kotlinx.coroutines.flow.flow {
                            error("Simulated enum converter failure")
                        }
                }
            val vm =
                PlantsViewModel(
                    observePlants = ObservePlants(failingRepo),
                    observeActiveGarden =
                        ObserveActiveGarden(
                            FakeGardenRepository(),
                            FakeActiveGardenRepository(),
                        ),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(FakePlantInstanceRepository()),
                    observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(FakeGrowingSpaceRepository()),
                    plantRepository = failingRepo,
                    plantKnowledgeWriteRepository = FakePlantKnowledgeWriteRepository(delegate),
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    evaluateSpaceRecommendations = buildEvaluator(plantRepo = failingRepo),
                    saveCustomCultivar =
                        SaveCustomCultivar(
                            failingRepo,
                            FakePlantKnowledgeWriteRepository(delegate),
                            FakeIdGenerator(),
                            FakeClock(1_000L),
                            FakeTransactionRunner(),
                        ),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                ).also { it.computeDispatcher = dispatcher }
            testScheduler.advanceUntilIdle()

            assertEquals(false, vm.uiState.value.isLoading)
            assertEquals(true, vm.uiState.value.hasError)
            assertEquals(emptyList<Plant>(), vm.uiState.value.allPlants)
        }

    @Test
    fun `faceted filters and grouped search separate plants cultivars and my plants`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(sampleSpace()) }
            val plantRepo =
                FakePlantRepository(
                    initialPlants =
                        listOf(
                            samplePlant(
                                id = "p_tom",
                                name = "Tomato",
                                light = LightRequirement.FULL_SUN,
                                frost = FrostSensitivity.SENSITIVE,
                                lifecycle = PlantLifecycle.ANNUAL,
                                containerSuitable = true,
                                origin = DataOrigin.BUILT_IN,
                            ),
                            samplePlant(
                                id = "p_kale",
                                name = "Kale",
                                light = LightRequirement.PARTIAL_SHADE,
                                frost = FrostSensitivity.TOLERANT,
                                lifecycle = PlantLifecycle.BIENNIAL,
                                containerSuitable = false,
                                origin = DataOrigin.USER_CREATED,
                            ),
                        ),
                    initialCultivars =
                        listOf(
                            Cultivar("c_sun_tom", "p_tom", "Sun Gold", null, null, RecordStatus.ACTIVE, 1L, 1L),
                        ),
                    initialMultiValues =
                        listOf(
                            PlantMultiValue.Rotation("p_kale", "rot_brassica", notes = null),
                        ),
                )
            val piRepo =
                FakePlantInstanceRepository().apply {
                    insert(sampleInstance("pi_sun", "p_tom", PlantInstanceLifecycle.PLANTED, "space_north", "c_sun_tom"))
                }

            val vm =
                PlantsViewModel(
                    observePlants = ObservePlants(plantRepo),
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(piRepo),
                    observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(spaceRepo),
                    plantRepository = plantRepo,
                    plantKnowledgeWriteRepository = FakePlantKnowledgeWriteRepository(plantRepo),
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    evaluateSpaceRecommendations = buildEvaluator(gardenRepo, spaceRepo, plantRepo, piRepo),
                    saveCustomCultivar =
                        SaveCustomCultivar(
                            plantRepo,
                            FakePlantKnowledgeWriteRepository(plantRepo),
                            FakeIdGenerator(),
                            FakeClock(1_000L),
                            FakeTransactionRunner(),
                        ),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                ).also { it.computeDispatcher = dispatcher }
            testScheduler.advanceUntilIdle()

            vm.onFilterOriginSelected(PlantOriginFilter.CUSTOM_ONLY)
            assertEquals(
                listOf("p_kale"),
                vm.uiState.value.filteredPlants
                    .map { it.id },
            )

            vm.onResetFilters()
            vm.onFilterFrostSelected(FrostSensitivity.SENSITIVE)
            vm.onToggleContainerOnly()
            assertEquals(
                listOf("p_tom"),
                vm.uiState.value.filteredPlants
                    .map { it.id },
            )

            vm.onResetFilters()
            vm.onFilterRotationSelected("rot_brassica")
            assertEquals(
                listOf("p_kale"),
                vm.uiState.value.filteredPlants
                    .map { it.id },
            )

            vm.onResetFilters()
            vm.onSearchQueryChange("Sun")
            val grouped = vm.uiState.value.groupedSearchResults
            assertEquals(listOf("c_sun_tom"), grouped?.cultivars?.map { it.cultivar.id })
            assertEquals(listOf("pi_sun"), grouped?.myPlants?.map { it.instance.id })
        }

    @Test
    fun `role multi-values classify herbs and fruit crops accurately`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val plantRepo =
                FakePlantRepository(
                    initialPlants =
                        listOf(
                            samplePlant("p_tom", "Tomato"),
                            samplePlant("p_cilantro", "Coriander"),
                            samplePlant("p_fig", "Fig"),
                        ),
                    initialMultiValues =
                        listOf(
                            PlantMultiValue.Role("p_tom", PlantRole.FOOD_CROP, notes = null),
                            PlantMultiValue.Role("p_cilantro", PlantRole.HERB, notes = null),
                            PlantMultiValue.Role("p_fig", PlantRole.FRUIT_CROP, notes = null),
                        ),
                )

            val vm =
                PlantsViewModel(
                    observePlants = ObservePlants(plantRepo),
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(FakePlantInstanceRepository()),
                    observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(FakeGrowingSpaceRepository()),
                    plantRepository = plantRepo,
                    plantKnowledgeWriteRepository = FakePlantKnowledgeWriteRepository(plantRepo),
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    evaluateSpaceRecommendations = buildEvaluator(gardenRepo = gardenRepo, plantRepo = plantRepo),
                    saveCustomCultivar =
                        SaveCustomCultivar(
                            plantRepo,
                            FakePlantKnowledgeWriteRepository(plantRepo),
                            FakeIdGenerator(),
                            FakeClock(1_000L),
                            FakeTransactionRunner(),
                        ),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                ).also { it.computeDispatcher = dispatcher }
            testScheduler.advanceUntilIdle()

            vm.onCategorySelected(PlantCategory.HERBS)
            assertEquals(
                listOf("p_cilantro"),
                vm.uiState.value.filteredPlants
                    .map { it.id },
            )

            vm.onCategorySelected(PlantCategory.FRUIT)
            assertEquals(
                listOf("p_fig"),
                vm.uiState.value.filteredPlants
                    .map { it.id },
            )

            vm.onCategorySelected(PlantCategory.VEGETABLES)
            assertEquals(
                listOf("p_tom"),
                vm.uiState.value.filteredPlants
                    .map { it.id },
            )
        }

    @Test
    fun `suitableNowOnly reacts to measurement updates without re-toggling`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(sampleSpace()) }
            val plantRepo =
                FakePlantRepository(
                    initialPlants =
                        listOf(
                            samplePlant("p_sun", "Sun Tomato", light = LightRequirement.FULL_SUN),
                            samplePlant("p_shade", "Shade Ferns", light = LightRequirement.FULL_SHADE),
                        ),
                )
            val measRepo =
                FakeMeasurementRepository().apply {
                    insert(
                        Measurement(
                            id = "m_shade",
                            gardenId = "garden_1",
                            areaId = null,
                            growingSpaceId = "space_north",
                            spatialObjectId = null,
                            plantInstanceId = null,
                            property = MeasurementProperty.SUNLIGHT_HOURS,
                            value = 1.0,
                            unit = QuantityUnit.HOUR,
                            measuredAt = KnownDate(java.time.LocalDate.of(2025, 6, 1)),
                            confidence = Confidence.HIGH,
                            sourceId = null,
                            notes = null,
                            createdAt = 1L,
                        ),
                    )
                }

            val vm =
                PlantsViewModel(
                    observePlants = ObservePlants(plantRepo),
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(FakePlantInstanceRepository()),
                    observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(spaceRepo),
                    plantRepository = plantRepo,
                    plantKnowledgeWriteRepository = FakePlantKnowledgeWriteRepository(plantRepo),
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    evaluateSpaceRecommendations =
                        buildEvaluator(
                            gardenRepo = gardenRepo,
                            spaceRepo = spaceRepo,
                            plantRepo = plantRepo,
                            measurementRepo = measRepo,
                        ),
                    saveCustomCultivar =
                        SaveCustomCultivar(
                            plantRepo,
                            FakePlantKnowledgeWriteRepository(plantRepo),
                            FakeIdGenerator(),
                            FakeClock(1_000L),
                            FakeTransactionRunner(),
                        ),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                ).also { it.computeDispatcher = dispatcher }
            testScheduler.advanceUntilIdle()

            vm.onToggleSuitableNowOnly()
            testScheduler.advanceUntilIdle()
            assertEquals(
                listOf("p_shade"),
                vm.uiState.value.filteredPlants
                    .map { it.id },
            )

            measRepo.insert(
                Measurement(
                    id = "m_sunny",
                    gardenId = "garden_1",
                    areaId = null,
                    growingSpaceId = "space_north",
                    spatialObjectId = null,
                    plantInstanceId = null,
                    property = MeasurementProperty.SUNLIGHT_HOURS,
                    value = 8.0,
                    unit = QuantityUnit.HOUR,
                    measuredAt = KnownDate(java.time.LocalDate.of(2025, 6, 2)),
                    confidence = Confidence.HIGH,
                    sourceId = null,
                    notes = null,
                    createdAt = 2L,
                ),
            )
            testScheduler.advanceUntilIdle()
            assertEquals(
                listOf("p_sun"),
                vm.uiState.value.filteredPlants
                    .map { it.id },
            )
        }

    @Test
    fun `archived plants and cultivars are hidden from library while my plants retains names and saveCultivar adds variety`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(sampleSpace()) }
            val plantRepo =
                FakePlantRepository(
                    initialPlants =
                        listOf(
                            samplePlant("p_active", "Basil"),
                            samplePlant("p_archived", "Old Lettuce").copy(status = RecordStatus.ARCHIVED),
                        ),
                    initialCultivars =
                        listOf(
                            Cultivar("c_active", "p_active", "Genovese", null, null, RecordStatus.ACTIVE, 1L, 0L),
                            Cultivar("c_archived", "p_active", "Retired Leaf", null, null, RecordStatus.ARCHIVED, 1L, 5L),
                        ),
                )
            val piRepo =
                FakePlantInstanceRepository().apply {
                    insert(sampleInstance("pi_arch", "p_archived", PlantInstanceLifecycle.PLANTED, "space_north"))
                    insert(sampleInstance("pi_cv", "p_active", PlantInstanceLifecycle.PLANTED, "space_north", "c_archived"))
                }
            val vm =
                PlantsViewModel(
                    observePlants = ObservePlants(plantRepo),
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(piRepo),
                    observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(spaceRepo),
                    plantRepository = plantRepo,
                    plantKnowledgeWriteRepository = FakePlantKnowledgeWriteRepository(plantRepo),
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    evaluateSpaceRecommendations = buildEvaluator(gardenRepo, spaceRepo, plantRepo, piRepo),
                    saveCustomCultivar =
                        SaveCustomCultivar(
                            plantRepo,
                            FakePlantKnowledgeWriteRepository(plantRepo),
                            FakeIdGenerator(),
                            FakeClock(1_000L),
                            FakeTransactionRunner(),
                        ),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                ).also { it.computeDispatcher = dispatcher }
            testScheduler.advanceUntilIdle()

            assertEquals(
                listOf("p_active"),
                vm.uiState.value.allPlants
                    .map { it.id },
            )
            vm.onSearchQueryChange("Retired")
            assertEquals(
                emptyList<String>(),
                vm.uiState.value.groupedSearchResults
                    ?.cultivars
                    ?.map { it.cultivar.id },
            )
            vm.onSearchQueryChange("")

            val myPlantsById =
                vm.uiState.value.myPlants
                    .associateBy { it.instance.id }
            assertEquals("Old Lettuce", myPlantsById["pi_arch"]?.plantName)
            assertEquals("Retired Leaf", myPlantsById["pi_cv"]?.cultivarName)

            var createdCultivar: Cultivar? = null
            vm.saveCultivar(CultivarDraft(plantId = "p_active", name = "Thai Basil")) { createdCultivar = it }
            testScheduler.advanceUntilIdle()
            assertEquals("Thai Basil", createdCultivar?.name)
            vm.onSearchQueryChange("Thai")
            assertEquals(
                listOf("Thai Basil"),
                vm.uiState.value.groupedSearchResults
                    ?.cultivars
                    ?.map { it.cultivar.name },
            )
        }

    @Test
    fun `grouped cultivar search honors trait overrides reactively and suitableNowOnly hides un-evaluated plants`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(sampleSpace()) }
            val plantRepo =
                FakePlantRepository(
                    initialPlants =
                        listOf(
                            samplePlant(
                                id = "p_tom",
                                name = "Tomato",
                                light = LightRequirement.FULL_SUN,
                                frost = FrostSensitivity.SENSITIVE,
                                containerSuitable = false,
                            ),
                        ),
                    initialCultivars =
                        listOf(
                            Cultivar("c_patio", "p_tom", "Patio", null, null, RecordStatus.ACTIVE, 1L, 1L),
                        ),
                )
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val vm =
                PlantsViewModel(
                    observePlants = ObservePlants(plantRepo),
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(FakePlantInstanceRepository()),
                    observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(spaceRepo),
                    plantRepository = plantRepo,
                    plantKnowledgeWriteRepository = writeRepo,
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    evaluateSpaceRecommendations = buildEvaluator(gardenRepo, spaceRepo, plantRepo),
                    saveCustomCultivar =
                        SaveCustomCultivar(
                            plantRepo,
                            writeRepo,
                            FakeIdGenerator(),
                            FakeClock(1_000L),
                            FakeTransactionRunner(),
                        ),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                ).also { it.computeDispatcher = dispatcher }
            testScheduler.advanceUntilIdle()

            // Before evaluation settles after toggling suitableNowOnly, do not flash unevaluated plants.
            vm.onToggleSuitableNowOnly()
            assertTrue(
                vm.uiState.value.filteredPlants
                    .isEmpty(),
            )
            vm.onToggleSuitableNowOnly()

            vm.onSearchQueryChange("Patio")
            vm.onToggleContainerOnly()
            assertEquals(
                emptyList<String>(),
                vm.uiState.value.groupedSearchResults
                    ?.cultivars
                    ?.map { it.cultivar.id },
            )

            // Reactive cultivar override + rotation group update should reflect immediately.
            writeRepo.upsertCultivarOverride(CultivarTraitOverride("c_patio", containerSuitable = true))
            writeRepo.replaceMultiValuesForPlant(
                "p_tom",
                listOf(PlantMultiValue.Rotation("p_tom", "rot_solanaceae", notes = null)),
            )
            testScheduler.advanceUntilIdle()

            assertEquals(
                listOf("c_patio"),
                vm.uiState.value.groupedSearchResults
                    ?.cultivars
                    ?.map { it.cultivar.id },
            )
            vm.onToggleContainerOnly()
            vm.onSearchQueryChange("")
            vm.onFilterRotationSelected("rot_solanaceae")
            assertEquals(
                listOf("p_tom"),
                vm.uiState.value.filteredPlants
                    .map { it.id },
            )
        }
}
