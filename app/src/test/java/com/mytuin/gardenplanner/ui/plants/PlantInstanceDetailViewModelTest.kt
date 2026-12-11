package com.mytuin.gardenplanner.ui.plants

import androidx.lifecycle.SavedStateHandle
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGrowingSpacesInGarden
import com.mytuin.gardenplanner.domain.usecases.plant.ArchivePlantInstance
import com.mytuin.gardenplanner.domain.usecases.plant.ObservePlantInstance
import com.mytuin.gardenplanner.domain.usecases.plant.UpdatePlantInstanceDetails
import com.mytuin.gardenplanner.domain.usecases.plant.UpdatePlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.usecases.plant.UpdatePlantInstanceLocation
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantingStockType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.testdoubles.FakeActivityRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeDisplayPreferencesRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestLossRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestRepository
import com.mytuin.gardenplanner.testdoubles.FakeObservationRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceHistoryRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantRepository
import com.mytuin.gardenplanner.testdoubles.FakeTransactionRunner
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlantInstanceDetailViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private val instanceId = "pi_1"
    private val gardenId = "garden_1"

    private lateinit var piRepo: FakePlantInstanceRepository
    private lateinit var plantRepo: FakePlantRepository
    private lateinit var spaceRepo: FakeGrowingSpaceRepository
    private lateinit var viewModel: PlantInstanceDetailViewModel

    @Before
    fun setUp() =
        runTest(testDispatcher) {
            Dispatchers.setMain(testDispatcher)
            val clock = FakeClock(1_700_000_000_000L)
            piRepo = FakePlantInstanceRepository()
            plantRepo =
                FakePlantRepository(
                    initialPlants = listOf(samplePlant()),
                    initialCultivars =
                        listOf(
                            Cultivar("cult_roma", "plant_tom", "Roma", null, null, RecordStatus.ACTIVE, 1L, 1L),
                            Cultivar("cult_sungold", "plant_tom", "Sungold", null, null, RecordStatus.ACTIVE, 1L, 1L),
                        ),
                )
            spaceRepo =
                FakeGrowingSpaceRepository().apply {
                    insert(sampleSpace("space_a", "North Bed"))
                    insert(sampleSpace("space_b", "South Bed"))
                }
            piRepo.insert(
                PlantInstance(
                    id = instanceId,
                    gardenId = gardenId,
                    plantId = "plant_tom",
                    status = RecordStatus.ACTIVE,
                    cultivarId = "cult_roma",
                    growingSpaceId = "space_a",
                    spatialObjectId = null,
                    name = "Patio Tomatoes",
                    quantity = 2,
                    plannedDate = KnownDate(LocalDate.of(2026, 3, 1)),
                    plantedDate = null,
                    expectedEndDate = null,
                    removedDate = null,
                    plantingStock = PlantingStockType.SEED,
                    lifecycle = PlantInstanceLifecycle.PLANNED,
                    geometry = Geometry.Point(Coordinate(0.8, 0.4)),
                    notes = "Initial note",
                    createdAt = 1L,
                    updatedAt = 1L,
                ),
            )
            viewModel =
                PlantInstanceDetailViewModel(
                    savedStateHandle = SavedStateHandle(mapOf(Routes.PLANT_INSTANCE_DETAIL_ARG_ID to instanceId)),
                    observePlantInstance = ObservePlantInstance(piRepo),
                    plantRepository = plantRepo,
                    gardenRepository = FakeGardenRepository(),
                    observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(spaceRepo),
                    archivePlantInstance = ArchivePlantInstance(piRepo, clock),
                    updatePlantInstanceLocation = UpdatePlantInstanceLocation(piRepo, clock),
                    updatePlantInstanceLifecycle = UpdatePlantInstanceLifecycle(piRepo, clock),
                    updatePlantInstanceDetails = UpdatePlantInstanceDetails(piRepo, clock),
                    historyRepository = FakePlantInstanceHistoryRepository(),
                    activityRepository = FakeActivityRepository(),
                    observationRepository = FakeObservationRepository(),
                    harvestRepository = FakeHarvestRepository(),
                    harvestLossRepository = FakeHarvestLossRepository(),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    transactionRunner = FakeTransactionRunner(),
                    clock = clock,
                )
            advanceUntilIdle()
        }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun saveDetails_updates_fields_and_transitions_planned_to_planted_lifecycle() =
        runTest(testDispatcher) {
            var succeeded = false
            val targetDate = LocalDate.of(2026, 4, 20)
            viewModel.saveDetails(
                name = "Sun Gold Bed",
                quantityText = "5",
                cultivarId = "cult_sungold",
                isPlanted = true,
                date = targetDate,
                stock = PlantingStockType.PLUG,
                notes = "Hardened off first",
                onSuccess = { succeeded = true },
            )
            advanceUntilIdle()

            assertTrue(succeeded)
            val updated = piRepo.snapshot().single()
            assertEquals("Sun Gold Bed", updated.name)
            assertEquals(5, updated.quantity)
            assertEquals("cult_sungold", updated.cultivarId)
            assertNull(updated.plannedDate)
            assertEquals(KnownDate(targetDate), updated.plantedDate)
            assertEquals(PlantingStockType.PLUG, updated.plantingStock)
            assertEquals("Hardened off first", updated.notes)
            assertEquals(PlantInstanceLifecycle.PLANTED, updated.lifecycle)
        }

    @Test
    fun saveDetails_rejects_invalid_quantity_without_saving() =
        runTest(testDispatcher) {
            var succeeded = false
            viewModel.saveDetails(
                name = "Invalid",
                quantityText = "0",
                cultivarId = null,
                isPlanted = false,
                date = LocalDate.of(2026, 4, 1),
                stock = null,
                notes = "",
                onSuccess = { succeeded = true },
            )
            advanceUntilIdle()

            assertEquals(false, succeeded)
            assertNotNull(viewModel.uiState.value.detailError)
            assertEquals(2, piRepo.snapshot().single().quantity)
        }

    @Test
    fun saveDetails_ignores_duplicate_calls_while_already_saving() =
        runTest(testDispatcher) {
            var firstSuccessCount = 0
            var secondSuccessCount = 0
            viewModel.saveDetails(
                name = "First Save",
                quantityText = "3",
                cultivarId = null,
                isPlanted = true,
                date = LocalDate.of(2026, 4, 21),
                stock = PlantingStockType.SEED,
                notes = "First",
                onSuccess = { firstSuccessCount++ },
            )
            // Invoke again immediately while first save coroutine has not completed yet.
            viewModel.saveDetails(
                name = "Second Save",
                quantityText = "9",
                cultivarId = null,
                isPlanted = true,
                date = LocalDate.of(2026, 4, 22),
                stock = PlantingStockType.SEED,
                notes = "Second",
                onSuccess = { secondSuccessCount++ },
            )
            advanceUntilIdle()

            assertEquals(1, firstSuccessCount)
            assertEquals(0, secondSuccessCount)
            assertEquals("First Save", piRepo.snapshot().single().name)
        }

    @Test
    fun updateLocation_preserves_same_space_pin_unless_cleared_or_moving_spaces() =
        runTest(testDispatcher) {
            viewModel.updateLocation("space_a", clearCoordinates = false)
            advanceUntilIdle()
            assertEquals(Geometry.Point(Coordinate(0.8, 0.4)), piRepo.snapshot().single().geometry)

            viewModel.updateLocation("space_a", clearCoordinates = true)
            advanceUntilIdle()
            assertNull(piRepo.snapshot().single().geometry)

            viewModel.updateLocation("space_b", clearCoordinates = false)
            advanceUntilIdle()
            assertEquals("space_b", piRepo.snapshot().single().growingSpaceId)
            assertNull(piRepo.snapshot().single().geometry)
        }

    private fun samplePlant() =
        Plant(
            id = "plant_tom",
            canonicalName = "Tomato",
            scientificName = null,
            genus = null,
            species = null,
            family = null,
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

    private fun sampleSpace(
        id: String,
        name: String,
    ) = GrowingSpace(
        id = id,
        gardenId = gardenId,
        name = name,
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
}
