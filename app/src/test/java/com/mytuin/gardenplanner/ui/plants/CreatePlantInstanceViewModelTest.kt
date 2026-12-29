package com.mytuin.gardenplanner.ui.plants

import androidx.lifecycle.SavedStateHandle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.NewPlan
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGardens
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGrowingSpacesInGarden
import com.mytuin.gardenplanner.domain.usecases.plan.AddPlanTarget
import com.mytuin.gardenplanner.domain.usecases.plan.CompletePlanOccurrence
import com.mytuin.gardenplanner.domain.usecases.plan.CompletePlanTarget
import com.mytuin.gardenplanner.domain.usecases.plan.CreatePlan
import com.mytuin.gardenplanner.domain.usecases.plan.UpdatePlanStatus
import com.mytuin.gardenplanner.domain.usecases.plant.CreatePlantInstance
import com.mytuin.gardenplanner.domain.usecases.plant.ObserveCultivarsForPlant
import com.mytuin.gardenplanner.domain.usecases.plant.ObservePlantInstancesInGarden
import com.mytuin.gardenplanner.domain.usecases.plant.ObservePlants
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.testdoubles.FakeActiveGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeDisplayPreferencesRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import com.mytuin.gardenplanner.testdoubles.FakePlanRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantRepository
import com.mytuin.gardenplanner.testdoubles.FakeTransactionRunner
import com.mytuin.gardenplanner.ui.navigation.Routes
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CreatePlantInstanceViewModelTest {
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
            name = "Home Garden",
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
            lengthMetres = 1.0,
            widthMetres = 2.0,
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

    private fun samplePlant() =
        Plant(
            id = "plant_1",
            canonicalName = "Tomato",
            scientificName = "Solanum lycopersicum",
            genus = "Solanum",
            species = "lycopersicum",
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
            containerSuitable = null,
            fertilityRequirement = null,
            toxicity = null,
        )

    @Test
    fun `prefilled growingSpaceId and coordinates are saved as Geometry Point`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(sampleSpace("bed_1")) }
            val plantRepo = FakePlantRepository(initialPlants = listOf(samplePlant()))
            val piRepo = FakePlantInstanceRepository()
            val handle =
                SavedStateHandle(
                    mapOf(
                        Routes.CREATE_PLANT_INSTANCE_ARG_SPACE_ID to "bed_1",
                        Routes.CREATE_PLANT_INSTANCE_ARG_COORD_X to "1.25",
                        Routes.CREATE_PLANT_INSTANCE_ARG_COORD_Y to "0.75",
                    ),
                )
            val planRepo = FakePlanRepository()
            val clock = FakeClock()
            val idGen = FakeIdGenerator()
            val vm =
                CreatePlantInstanceViewModel(
                    savedStateHandle = handle,
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    observeGardens = ObserveGardens(gardenRepo),
                    observePlants = ObservePlants(plantRepo),
                    observeCultivarsForPlant = ObserveCultivarsForPlant(plantRepo),
                    observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(spaceRepo),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(piRepo),
                    createPlantInstance = CreatePlantInstance(piRepo, idGen, clock),
                    plantRepository = plantRepo,
                    plantKnowledgeWriteRepository = FakePlantKnowledgeWriteRepository(plantRepo),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    planRepository = planRepo,
                    completePlanTarget = CompletePlanTarget(planRepo, clock),
                    updatePlanStatus = UpdatePlanStatus(planRepo, clock),
                    completePlanOccurrence = CompletePlanOccurrence(planRepo, FakeTransactionRunner(), idGen, clock),
                    transactionRunner = FakeTransactionRunner(),
                    clock = clock,
                )
            testScheduler.advanceUntilIdle()

            assertEquals("bed_1", vm.uiState.value.selectedGrowingSpaceId)
            assertEquals(1.25, vm.uiState.value.coordX!!, 1e-6)
            assertEquals(0.75, vm.uiState.value.coordY!!, 1e-6)

            vm.savePlantInstance()
            testScheduler.advanceUntilIdle()

            assertTrue(vm.uiState.value.saveSuccess)
            val saved = piRepo.snapshot().single()
            assertEquals("bed_1", saved.growingSpaceId)
            assertEquals(Geometry.Point(Coordinate(1.25, 0.75)), saved.geometry)
        }

    @Test
    fun `changing growing space clears previous coordinates and onCoordinateSelected updates them`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo =
                FakeGrowingSpaceRepository().apply {
                    insert(sampleSpace("bed_1"))
                    insert(sampleSpace("bed_2"))
                }
            val plantRepo = FakePlantRepository(initialPlants = listOf(samplePlant()))
            val piRepo = FakePlantInstanceRepository()
            val handle =
                SavedStateHandle(
                    mapOf(
                        Routes.CREATE_PLANT_INSTANCE_ARG_SPACE_ID to "bed_1",
                        Routes.CREATE_PLANT_INSTANCE_ARG_COORD_X to "1.0",
                        Routes.CREATE_PLANT_INSTANCE_ARG_COORD_Y to "0.5",
                    ),
                )
            val planRepo = FakePlanRepository()
            val clock = FakeClock()
            val idGen = FakeIdGenerator()
            val vm =
                CreatePlantInstanceViewModel(
                    savedStateHandle = handle,
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    observeGardens = ObserveGardens(gardenRepo),
                    observePlants = ObservePlants(plantRepo),
                    observeCultivarsForPlant = ObserveCultivarsForPlant(plantRepo),
                    observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(spaceRepo),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(piRepo),
                    createPlantInstance = CreatePlantInstance(piRepo, idGen, clock),
                    plantRepository = plantRepo,
                    plantKnowledgeWriteRepository = FakePlantKnowledgeWriteRepository(plantRepo),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    planRepository = planRepo,
                    completePlanTarget = CompletePlanTarget(planRepo, clock),
                    updatePlanStatus = UpdatePlanStatus(planRepo, clock),
                    completePlanOccurrence = CompletePlanOccurrence(planRepo, FakeTransactionRunner(), idGen, clock),
                    transactionRunner = FakeTransactionRunner(),
                    clock = clock,
                )
            testScheduler.advanceUntilIdle()

            vm.onGrowingSpaceSelected("bed_2")
            assertEquals("bed_2", vm.uiState.value.selectedGrowingSpaceId)
            assertNull(vm.uiState.value.coordX)
            assertNull(vm.uiState.value.coordY)

            vm.onCoordinateSelected(0.4, 0.8)
            assertEquals(0.4, vm.uiState.value.coordX!!, 1e-6)
            assertEquals(0.8, vm.uiState.value.coordY!!, 1e-6)
        }

    @Test
    fun `prefilled cultivarId selects matching cultivar and saves it`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(sampleSpace("bed_1")) }
            val cultivar =
                Cultivar(
                    id = "cult_sungold",
                    plantId = "plant_1",
                    name = "Sungold",
                    description = "Sweet golden cherry",
                    notes = null,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                )
            val plantRepo =
                FakePlantRepository(
                    initialPlants = listOf(samplePlant()),
                    initialCultivars = listOf(cultivar),
                )
            val piRepo = FakePlantInstanceRepository()
            val handle =
                SavedStateHandle(
                    mapOf(
                        Routes.CREATE_PLANT_INSTANCE_ARG_PLANT_ID to "plant_1",
                        Routes.CREATE_PLANT_INSTANCE_ARG_CULTIVAR_ID to "cult_sungold",
                    ),
                )
            val planRepo = FakePlanRepository()
            val clock = FakeClock()
            val idGen = FakeIdGenerator()
            val vm =
                CreatePlantInstanceViewModel(
                    savedStateHandle = handle,
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    observeGardens = ObserveGardens(gardenRepo),
                    observePlants = ObservePlants(plantRepo),
                    observeCultivarsForPlant = ObserveCultivarsForPlant(plantRepo),
                    observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(spaceRepo),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(piRepo),
                    createPlantInstance = CreatePlantInstance(piRepo, idGen, clock),
                    plantRepository = plantRepo,
                    plantKnowledgeWriteRepository = FakePlantKnowledgeWriteRepository(plantRepo),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    planRepository = planRepo,
                    completePlanTarget = CompletePlanTarget(planRepo, clock),
                    updatePlanStatus = UpdatePlanStatus(planRepo, clock),
                    completePlanOccurrence = CompletePlanOccurrence(planRepo, FakeTransactionRunner(), idGen, clock),
                    transactionRunner = FakeTransactionRunner(),
                    clock = clock,
                )
            testScheduler.advanceUntilIdle()

            assertEquals("cult_sungold", vm.uiState.value.selectedCultivarId)
            vm.savePlantInstance()
            testScheduler.advanceUntilIdle()
            assertEquals("cult_sungold", piRepo.snapshot().single().cultivarId)
        }

    @Test
    fun `excludes example plants and persists chosen date`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(sampleSpace("bed_1")) }
            val plantRepo =
                FakePlantRepository(
                    initialPlants =
                        listOf(
                            samplePlant().copy(id = "plant_example_a", canonicalName = "Example Plant A"),
                            samplePlant(),
                        ),
                )
            val piRepo = FakePlantInstanceRepository()
            val planRepo = FakePlanRepository()
            val clock = FakeClock()
            val idGen = FakeIdGenerator()
            val vm =
                CreatePlantInstanceViewModel(
                    savedStateHandle = SavedStateHandle(),
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    observeGardens = ObserveGardens(gardenRepo),
                    observePlants = ObservePlants(plantRepo),
                    observeCultivarsForPlant = ObserveCultivarsForPlant(plantRepo),
                    observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(spaceRepo),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(piRepo),
                    createPlantInstance = CreatePlantInstance(piRepo, idGen, clock),
                    plantRepository = plantRepo,
                    plantKnowledgeWriteRepository = FakePlantKnowledgeWriteRepository(plantRepo),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    planRepository = planRepo,
                    completePlanTarget = CompletePlanTarget(planRepo, clock),
                    updatePlanStatus = UpdatePlanStatus(planRepo, clock),
                    completePlanOccurrence = CompletePlanOccurrence(planRepo, FakeTransactionRunner(), idGen, clock),
                    transactionRunner = FakeTransactionRunner(),
                    clock = clock,
                )
            testScheduler.advanceUntilIdle()

            assertEquals(
                listOf("plant_1"),
                vm.uiState.value.plants
                    .map { it.id },
            )
            val targetDate = LocalDate.of(2026, 4, 15)
            vm.onDateChanged(targetDate)
            vm.savePlantInstance()
            testScheduler.advanceUntilIdle()

            val saved = piRepo.snapshot().single()
            assertEquals(targetDate, (saved.plantedDate as? com.mytuin.gardenplanner.domain.model.garden.KnownDate)?.date)
        }

    @Test
    fun `planting with planId completes matching plan targets and status`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(sampleSpace("bed_1")) }
            val plantRepo = FakePlantRepository(initialPlants = listOf(samplePlant()))
            val piRepo = FakePlantInstanceRepository()
            val planRepo = FakePlanRepository()
            val clock = FakeClock()
            val idGen = FakeIdGenerator()
            val planId =
                CreatePlan(planRepo, idGen, clock)(
                    NewPlan(
                        gardenId = "garden_1",
                        planType = ActivityType.PLANTING,
                        status = PlanningStatus.PLANNED,
                        priority = PlanningPriority.NORMAL,
                    ),
                )
            AddPlanTarget(planRepo)(planId, PlanTargetType.PLANT, "plant_1", null)
            AddPlanTarget(planRepo)(planId, PlanTargetType.GROWING_SPACE, "bed_1", null)

            val handle =
                SavedStateHandle(
                    mapOf(
                        Routes.CREATE_PLANT_INSTANCE_ARG_PLANT_ID to "plant_1",
                        Routes.CREATE_PLANT_INSTANCE_ARG_SPACE_ID to "bed_1",
                        Routes.CREATE_PLANT_INSTANCE_ARG_PLAN_ID to planId,
                    ),
                )
            val vm =
                CreatePlantInstanceViewModel(
                    savedStateHandle = handle,
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    observeGardens = ObserveGardens(gardenRepo),
                    observePlants = ObservePlants(plantRepo),
                    observeCultivarsForPlant = ObserveCultivarsForPlant(plantRepo),
                    observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(spaceRepo),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(piRepo),
                    createPlantInstance = CreatePlantInstance(piRepo, idGen, clock),
                    plantRepository = plantRepo,
                    plantKnowledgeWriteRepository = FakePlantKnowledgeWriteRepository(plantRepo),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    planRepository = planRepo,
                    completePlanTarget = CompletePlanTarget(planRepo, clock),
                    updatePlanStatus = UpdatePlanStatus(planRepo, clock),
                    completePlanOccurrence = CompletePlanOccurrence(planRepo, FakeTransactionRunner(), idGen, clock),
                    transactionRunner = FakeTransactionRunner(),
                    clock = clock,
                )
            testScheduler.advanceUntilIdle()

            vm.savePlantInstance()
            testScheduler.advanceUntilIdle()

            assertTrue(vm.uiState.value.saveSuccess)
            assertEquals(PlanningStatus.COMPLETED, planRepo.getPlan(planId)?.status)
            assertTrue(planRepo.targetsSnapshot().filter { it.planId == planId }.all { it.completedAt != null })
        }

    @Test
    fun `savePlantInstance executes plant creation and linked plan completion inside transactionRunner`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(sampleSpace("bed_1")) }
            val plantRepo = FakePlantRepository(initialPlants = listOf(samplePlant()))
            val piRepo = FakePlantInstanceRepository()
            val planRepo = FakePlanRepository()
            val clock = FakeClock()
            val idGen = FakeIdGenerator()
            val planId =
                CreatePlan(planRepo, idGen, clock)(
                    NewPlan(
                        gardenId = "garden_1",
                        planType = ActivityType.PLANTING,
                        status = PlanningStatus.PLANNED,
                        priority = PlanningPriority.NORMAL,
                    ),
                )
            AddPlanTarget(planRepo)(planId, PlanTargetType.PLANT, "plant_1", null)
            var transactionCalls = 0
            val countingRunner =
                object : com.mytuin.gardenplanner.domain.database.TransactionRunner {
                    override suspend fun <T> runInTransaction(block: suspend () -> T): T {
                        transactionCalls++
                        return block()
                    }
                }
            val vm =
                CreatePlantInstanceViewModel(
                    savedStateHandle =
                        SavedStateHandle(
                            mapOf(
                                Routes.CREATE_PLANT_INSTANCE_ARG_PLANT_ID to "plant_1",
                                Routes.CREATE_PLANT_INSTANCE_ARG_SPACE_ID to "bed_1",
                                Routes.CREATE_PLANT_INSTANCE_ARG_PLAN_ID to planId,
                            ),
                        ),
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    observeGardens = ObserveGardens(gardenRepo),
                    observePlants = ObservePlants(plantRepo),
                    observeCultivarsForPlant = ObserveCultivarsForPlant(plantRepo),
                    observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(spaceRepo),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(piRepo),
                    createPlantInstance = CreatePlantInstance(piRepo, idGen, clock),
                    plantRepository = plantRepo,
                    plantKnowledgeWriteRepository = FakePlantKnowledgeWriteRepository(plantRepo),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    planRepository = planRepo,
                    completePlanTarget = CompletePlanTarget(planRepo, clock),
                    updatePlanStatus = UpdatePlanStatus(planRepo, clock),
                    completePlanOccurrence = CompletePlanOccurrence(planRepo, countingRunner, idGen, clock),
                    transactionRunner = countingRunner,
                    clock = clock,
                )
            testScheduler.advanceUntilIdle()

            vm.savePlantInstance()
            testScheduler.advanceUntilIdle()

            assertTrue(vm.uiState.value.saveSuccess)
            assertEquals(2, transactionCalls)
            assertEquals(1, piRepo.snapshot().size)
            assertEquals(PlanningStatus.COMPLETED, planRepo.getPlan(planId)?.status)
        }

    @Test
    fun `live spacing and bed capacity update with cultivar override and quantity`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(sampleSpace("bed_1")) }
            val dwarf =
                Cultivar(
                    id = "cult_dwarf",
                    plantId = "plant_1",
                    name = "Micro Tom",
                    description = null,
                    notes = null,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                )
            val plantRepo =
                FakePlantRepository(
                    initialPlants = listOf(samplePlant()),
                    initialCultivars = listOf(dwarf),
                    initialNumericFacts =
                        listOf(
                            PlantNumericFact(
                                plantId = "plant_1",
                                factKind = PlantNumericFactKind.SPACING,
                                minValue = 40.0,
                                maxValue = 60.0,
                                typicalValue = 50.0,
                                unit = QuantityUnit.CENTIMETRE,
                                notes = null,
                            ),
                        ),
                )
            val writeRepo =
                FakePlantKnowledgeWriteRepository(
                    plantRepository = plantRepo,
                    initialOverrides =
                        listOf(
                            CultivarTraitOverride(cultivarId = "cult_dwarf", spacingCm = 25.0),
                        ),
                )
            val piRepo = FakePlantInstanceRepository()
            val planRepo = FakePlanRepository()
            val clock = FakeClock()
            val idGen = FakeIdGenerator()
            val vm =
                CreatePlantInstanceViewModel(
                    savedStateHandle =
                        SavedStateHandle(
                            mapOf(
                                Routes.CREATE_PLANT_INSTANCE_ARG_PLANT_ID to "plant_1",
                                Routes.CREATE_PLANT_INSTANCE_ARG_SPACE_ID to "bed_1",
                            ),
                        ),
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    observeGardens = ObserveGardens(gardenRepo),
                    observePlants = ObservePlants(plantRepo),
                    observeCultivarsForPlant = ObserveCultivarsForPlant(plantRepo),
                    observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(spaceRepo),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(piRepo),
                    createPlantInstance = CreatePlantInstance(piRepo, idGen, clock),
                    plantRepository = plantRepo,
                    plantKnowledgeWriteRepository = writeRepo,
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    planRepository = planRepo,
                    completePlanTarget = CompletePlanTarget(planRepo, clock),
                    updatePlanStatus = UpdatePlanStatus(planRepo, clock),
                    completePlanOccurrence = CompletePlanOccurrence(planRepo, FakeTransactionRunner(), idGen, clock),
                    transactionRunner = FakeTransactionRunner(),
                    clock = clock,
                )
            testScheduler.advanceUntilIdle()

            // Bed is 2.0m x 1.0m, base Tomato 50cm spacing -> 4 x 2 = 8 plants
            assertEquals(
                50.0,
                vm.uiState.value.selectedPlantSpacingSpec
                    ?.spacingCm ?: 0.0,
                1e-6,
            )
            assertEquals(
                8,
                vm.uiState.value.selectedCropFit
                    ?.maxInEmptyBed,
            )
            assertEquals(
                true,
                vm.uiState.value.selectedCropFit
                    ?.selectedQuantityFits,
            )

            // Over-capacity check
            vm.onQuantityChanged("10")
            assertEquals(
                false,
                vm.uiState.value.selectedCropFit
                    ?.selectedQuantityFits,
            )

            // Switching to dwarf cultivar (25cm spacing) -> 8 x 4 = 32 plants fit!
            vm.onCultivarSelected("cult_dwarf")
            assertEquals(
                25.0,
                vm.uiState.value.selectedPlantSpacingSpec
                    ?.spacingCm ?: 0.0,
                1e-6,
            )
            assertEquals(
                32,
                vm.uiState.value.selectedCropFit
                    ?.maxInEmptyBed,
            )
            assertEquals(
                true,
                vm.uiState.value.selectedCropFit
                    ?.selectedQuantityFits,
            )

            vm.onUseRecommendedQuantity(32)
            assertEquals("32", vm.uiState.value.quantity)
        }

    @Test
    fun `invalid initial ids report explicit errors instead of falling back and onGardenSelected switches spaces`() =
        runTest {
            val g1 = sampleGarden()
            val g2 = g1.copy(id = "garden_2", name = "Paddock Plot")
            val gardenRepo =
                FakeGardenRepository().apply {
                    insert(g1)
                    insert(g2)
                }
            val spaceRepo =
                FakeGrowingSpaceRepository().apply {
                    insert(sampleSpace("bed_1"))
                    insert(sampleSpace("bed_g2").copy(gardenId = "garden_2"))
                }
            val plantRepo =
                FakePlantRepository(
                    initialPlants =
                        listOf(
                            samplePlant(),
                            samplePlant().copy(id = "plant_archived", canonicalName = "Archived Tomato", status = RecordStatus.ARCHIVED),
                        ),
                )
            val piRepo = FakePlantInstanceRepository()
            val planRepo = FakePlanRepository()
            val clock = FakeClock()
            val idGen = FakeIdGenerator()

            val badPlantVm =
                CreatePlantInstanceViewModel(
                    savedStateHandle = SavedStateHandle(mapOf(Routes.CREATE_PLANT_INSTANCE_ARG_PLANT_ID to "plant_archived")),
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    observeGardens = ObserveGardens(gardenRepo),
                    observePlants = ObservePlants(plantRepo),
                    observeCultivarsForPlant = ObserveCultivarsForPlant(plantRepo),
                    observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(spaceRepo),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(piRepo),
                    createPlantInstance = CreatePlantInstance(piRepo, idGen, clock),
                    plantRepository = plantRepo,
                    plantKnowledgeWriteRepository = FakePlantKnowledgeWriteRepository(plantRepo),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    planRepository = planRepo,
                    completePlanTarget = CompletePlanTarget(planRepo, clock),
                    updatePlanStatus = UpdatePlanStatus(planRepo, clock),
                    completePlanOccurrence = CompletePlanOccurrence(planRepo, FakeTransactionRunner(), idGen, clock),
                    transactionRunner = FakeTransactionRunner(),
                    clock = clock,
                )
            testScheduler.advanceUntilIdle()
            assertNull(badPlantVm.uiState.value.selectedPlantId)
            assertEquals(R.string.create_plant_error_invalid_plant, badPlantVm.uiState.value.errorRes)

            val badSpaceVm =
                CreatePlantInstanceViewModel(
                    savedStateHandle =
                        SavedStateHandle(
                            mapOf(
                                Routes.CREATE_PLANT_INSTANCE_ARG_PLANT_ID to "plant_1",
                                Routes.CREATE_PLANT_INSTANCE_ARG_SPACE_ID to "missing_space",
                                Routes.CREATE_PLANT_INSTANCE_ARG_COORD_X to "0.5",
                                Routes.CREATE_PLANT_INSTANCE_ARG_COORD_Y to "0.5",
                            ),
                        ),
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    observeGardens = ObserveGardens(gardenRepo),
                    observePlants = ObservePlants(plantRepo),
                    observeCultivarsForPlant = ObserveCultivarsForPlant(plantRepo),
                    observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(spaceRepo),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(piRepo),
                    createPlantInstance = CreatePlantInstance(piRepo, idGen, clock),
                    plantRepository = plantRepo,
                    plantKnowledgeWriteRepository = FakePlantKnowledgeWriteRepository(plantRepo),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    planRepository = planRepo,
                    completePlanTarget = CompletePlanTarget(planRepo, clock),
                    updatePlanStatus = UpdatePlanStatus(planRepo, clock),
                    completePlanOccurrence = CompletePlanOccurrence(planRepo, FakeTransactionRunner(), idGen, clock),
                    transactionRunner = FakeTransactionRunner(),
                    clock = clock,
                )
            testScheduler.advanceUntilIdle()
            assertEquals("plant_1", badSpaceVm.uiState.value.selectedPlantId)
            assertNull(badSpaceVm.uiState.value.selectedGrowingSpaceId)
            assertNull(badSpaceVm.uiState.value.coordX)
            assertEquals(R.string.create_plant_error_invalid_space, badSpaceVm.uiState.value.errorRes)

            badSpaceVm.onGrowingSpaceSelected("bed_1")
            badSpaceVm.onCoordinateSelected(0.2, 0.3)
            badSpaceVm.onGardenSelected("garden_2")
            testScheduler.advanceUntilIdle()
            assertEquals("garden_2", badSpaceVm.uiState.value.selectedGardenId)
            assertNull(badSpaceVm.uiState.value.selectedGrowingSpaceId)
            assertNull(badSpaceVm.uiState.value.coordX)
            assertEquals(
                listOf("bed_g2"),
                badSpaceVm.uiState.value.growingSpaces
                    .map { it.id },
            )
        }

    @Test
    fun `saving as not planted with planId does not complete linked plan or target`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(sampleSpace("bed_1")) }
            val plantRepo = FakePlantRepository(initialPlants = listOf(samplePlant()))
            val piRepo = FakePlantInstanceRepository()
            val planRepo = FakePlanRepository()
            val clock = FakeClock()
            val idGen = FakeIdGenerator()
            val planId =
                CreatePlan(planRepo, idGen, clock)(
                    NewPlan(
                        gardenId = "garden_1",
                        planType = ActivityType.PLANTING,
                        status = PlanningStatus.PLANNED,
                        priority = PlanningPriority.NORMAL,
                    ),
                )
            AddPlanTarget(planRepo)(planId, PlanTargetType.PLANT, "plant_1", null)

            val vm =
                CreatePlantInstanceViewModel(
                    savedStateHandle =
                        SavedStateHandle(
                            mapOf(
                                Routes.CREATE_PLANT_INSTANCE_ARG_PLANT_ID to "plant_1",
                                Routes.CREATE_PLANT_INSTANCE_ARG_SPACE_ID to "bed_1",
                                Routes.CREATE_PLANT_INSTANCE_ARG_PLAN_ID to planId,
                            ),
                        ),
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    observeGardens = ObserveGardens(gardenRepo),
                    observePlants = ObservePlants(plantRepo),
                    observeCultivarsForPlant = ObserveCultivarsForPlant(plantRepo),
                    observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(spaceRepo),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(piRepo),
                    createPlantInstance = CreatePlantInstance(piRepo, idGen, clock),
                    plantRepository = plantRepo,
                    plantKnowledgeWriteRepository = FakePlantKnowledgeWriteRepository(plantRepo),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    planRepository = planRepo,
                    completePlanTarget = CompletePlanTarget(planRepo, clock),
                    updatePlanStatus = UpdatePlanStatus(planRepo, clock),
                    completePlanOccurrence = CompletePlanOccurrence(planRepo, FakeTransactionRunner(), idGen, clock),
                    transactionRunner = FakeTransactionRunner(),
                    clock = clock,
                )
            testScheduler.advanceUntilIdle()

            vm.onIsPlantedChanged(false)
            vm.savePlantInstance()
            testScheduler.advanceUntilIdle()

            assertTrue(vm.uiState.value.saveSuccess)
            assertEquals(PlanningStatus.PLANNED, planRepo.getPlan(planId)?.status)
            assertNull(planRepo.targetsSnapshot().single { it.planId == planId }.completedAt)
        }

    @Test
    fun `preserves initial coordinates when passed without a matching placed growing space`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(sampleSpace("bed_unplaced")) }
            val plantRepo = FakePlantRepository(initialPlants = listOf(samplePlant()))
            val piRepo = FakePlantInstanceRepository()
            val planRepo = FakePlanRepository()
            val clock = FakeClock()
            val idGen = FakeIdGenerator()
            val vm =
                CreatePlantInstanceViewModel(
                    savedStateHandle =
                        SavedStateHandle(
                            mapOf(
                                Routes.CREATE_PLANT_INSTANCE_ARG_PLANT_ID to "plant_1",
                                Routes.CREATE_PLANT_INSTANCE_ARG_COORD_X to "3.25",
                                Routes.CREATE_PLANT_INSTANCE_ARG_COORD_Y to "4.5",
                            ),
                        ),
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    observeGardens = ObserveGardens(gardenRepo),
                    observePlants = ObservePlants(plantRepo),
                    observeCultivarsForPlant = ObserveCultivarsForPlant(plantRepo),
                    observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(spaceRepo),
                    observePlantInstancesInGarden = ObservePlantInstancesInGarden(piRepo),
                    createPlantInstance = CreatePlantInstance(piRepo, idGen, clock),
                    plantRepository = plantRepo,
                    plantKnowledgeWriteRepository = FakePlantKnowledgeWriteRepository(plantRepo),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    planRepository = planRepo,
                    completePlanTarget = CompletePlanTarget(planRepo, clock),
                    updatePlanStatus = UpdatePlanStatus(planRepo, clock),
                    completePlanOccurrence = CompletePlanOccurrence(planRepo, FakeTransactionRunner(), idGen, clock),
                    transactionRunner = FakeTransactionRunner(),
                    clock = clock,
                )
            testScheduler.advanceUntilIdle()

            assertNull(vm.uiState.value.selectedGrowingSpaceId)
            assertEquals(3.25, vm.uiState.value.coordX!!, 1e-6)
            assertEquals(4.5, vm.uiState.value.coordY!!, 1e-6)
        }
}
