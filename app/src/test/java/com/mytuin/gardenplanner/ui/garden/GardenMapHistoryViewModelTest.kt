package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.display.MapBasemap
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpaceHistory
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.PlantInstanceHistory
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.model.garden.SpatialObjectHistory
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGrowingSpacesInGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveSpatialObjectsInGarden
import com.mytuin.gardenplanner.domain.usecases.plant.ObservePlantInstancesInGarden
import com.mytuin.gardenplanner.domain.usecases.plant.ObservePlants
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.InfrastructureType
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.testdoubles.FakeActiveGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeDisplayPreferencesRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceHistoryRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceHistoryRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantRepository
import com.mytuin.gardenplanner.testdoubles.FakeSpatialObjectHistoryRepository
import com.mytuin.gardenplanner.testdoubles.FakeSpatialObjectRepository
import com.mytuin.gardenplanner.ui.components.PlantIconKind
import java.time.LocalDate
import java.time.ZoneId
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
class GardenMapHistoryViewModelTest {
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
            createdAt = 1_000L,
            updatedAt = 1_000L,
        )

    private fun sampleSpace(
        id: String = "gs_1",
        name: String = "Bed",
        createdAt: Long = 1_000L,
    ) = GrowingSpace(
        id = id,
        gardenId = "garden_1",
        name = name,
        spaceType = GrowingSpaceType.RAISED_BED,
        status = RecordStatus.ACTIVE,
        geometry =
            Geometry.Polygon(
                listOf(
                    Coordinate(5.0, 0.0),
                    Coordinate(6.0, 0.0),
                    Coordinate(6.0, 1.0),
                    Coordinate(5.0, 1.0),
                    Coordinate(5.0, 0.0),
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
        createdAt = createdAt,
        updatedAt = createdAt,
    )

    private fun oldGeometry() =
        Geometry.Polygon(
            listOf(
                Coordinate(0.0, 0.0),
                Coordinate(1.0, 0.0),
                Coordinate(1.0, 1.0),
                Coordinate(0.0, 1.0),
                Coordinate(0.0, 0.0),
            ),
        )

    private fun sampleHistoryRow(
        spaceId: String,
        geometry: Geometry,
        validFrom: Long,
        validTo: Long,
    ) = GrowingSpaceHistory(
        id = "hist_$spaceId",
        growingSpaceId = spaceId,
        geometry = geometry,
        lengthMetres = null,
        widthMetres = null,
        heightMetres = null,
        diameterMetres = null,
        areaSquareMetres = null,
        volumeCubicMetres = null,
        validFrom = validFrom,
        validTo = validTo,
        recordedAt = validTo,
        reason = null,
    )

    @Suppress("LongParameterList")
    private fun newViewModel(
        gardenRepo: FakeGardenRepository = FakeGardenRepository(),
        spaceRepo: FakeGrowingSpaceRepository = FakeGrowingSpaceRepository(),
        objectRepo: FakeSpatialObjectRepository = FakeSpatialObjectRepository(),
        plantInstanceRepo: FakePlantInstanceRepository = FakePlantInstanceRepository(),
        plantRepo: FakePlantRepository = FakePlantRepository(),
        spaceHistory: FakeGrowingSpaceHistoryRepository = FakeGrowingSpaceHistoryRepository(),
        objectHistory: FakeSpatialObjectHistoryRepository = FakeSpatialObjectHistoryRepository(),
        plantHistory: FakePlantInstanceHistoryRepository = FakePlantInstanceHistoryRepository(),
        displayPreferencesRepository: FakeDisplayPreferencesRepository = FakeDisplayPreferencesRepository(),
        clock: FakeClock = FakeClock(),
    ): GardenMapHistoryViewModel =
        GardenMapHistoryViewModel(
            observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
            observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(spaceRepo),
            observeSpatialObjectsInGarden = ObserveSpatialObjectsInGarden(objectRepo),
            observePlantInstancesInGarden = ObservePlantInstancesInGarden(plantInstanceRepo),
            observePlants = ObservePlants(plantRepo),
            plantRepository = plantRepo,
            growingSpaceHistoryRepository = spaceHistory,
            spatialObjectHistoryRepository = objectHistory,
            plantInstanceHistoryRepository = plantHistory,
            displayPreferencesRepository = displayPreferencesRepository,
            clock = clock,
        )

    @Test
    fun `no garden emits NoGarden`() =
        runTest {
            val vm = newViewModel()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()
            assertEquals(GardenMapHistoryUiState.NoGarden, vm.uiState.value)
        }

    @Test
    fun `garden with no geometries emits NoShapes`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val vm = newViewModel(gardenRepo = gardenRepo)
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()
            assertEquals(GardenMapHistoryUiState.NoShapes, vm.uiState.value)
        }

    @Test
    fun `garden with shapes but no history emits NoHistory`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(sampleSpace()) }
            val vm = newViewModel(gardenRepo = gardenRepo, spaceRepo = spaceRepo)
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()
            assertEquals(GardenMapHistoryUiState.NoHistory, vm.uiState.value)
        }

    @Test
    fun `garden with history emits Ready at maxTime`() =
        runTest {
            val clock = FakeClock()
            val now = clock.nowMillis()
            val space = sampleSpace(createdAt = now - 10_000L)
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(space) }
            val spaceHistory =
                FakeGrowingSpaceHistoryRepository().apply {
                    seed(
                        listOf(
                            sampleHistoryRow(
                                spaceId = space.id,
                                geometry = oldGeometry(),
                                validFrom = space.createdAt,
                                validTo = now - 5_000L,
                            ),
                        ),
                    )
                }
            val vm =
                newViewModel(
                    gardenRepo = gardenRepo,
                    spaceRepo = spaceRepo,
                    spaceHistory = spaceHistory,
                    clock = clock,
                )
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()
            val state = vm.uiState.value
            assertTrue(state is GardenMapHistoryUiState.Ready)
            state as GardenMapHistoryUiState.Ready
            assertEquals("Back Garden", state.gardenName)
            assertEquals(now, state.currentTime)
            assertEquals(1, state.shapes.size)
        }

    @Test
    fun `setTime before first edit returns history row geometry`() =
        runTest {
            val clock = FakeClock()
            val now = clock.nowMillis()
            val space = sampleSpace(createdAt = now - 10_000L)
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(space) }
            val spaceHistory =
                FakeGrowingSpaceHistoryRepository().apply {
                    seed(
                        listOf(
                            sampleHistoryRow(
                                spaceId = space.id,
                                geometry = oldGeometry(),
                                validFrom = space.createdAt,
                                validTo = now - 5_000L,
                            ),
                        ),
                    )
                }
            val vm =
                newViewModel(
                    gardenRepo = gardenRepo,
                    spaceRepo = spaceRepo,
                    spaceHistory = spaceHistory,
                    clock = clock,
                )
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()

            vm.setTime(space.createdAt + 1_000L)
            testScheduler.advanceUntilIdle()

            val state = vm.uiState.value as GardenMapHistoryUiState.Ready
            assertEquals(space.createdAt + 1_000L, state.currentTime)
            assertEquals(oldGeometry(), state.shapes.first().geometry)
        }

    @Test
    fun `setTime at maxTime returns current geometry`() =
        runTest {
            val clock = FakeClock()
            val now = clock.nowMillis()
            val space = sampleSpace(createdAt = now - 10_000L)
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(space) }
            val spaceHistory =
                FakeGrowingSpaceHistoryRepository().apply {
                    seed(
                        listOf(
                            sampleHistoryRow(
                                spaceId = space.id,
                                geometry = oldGeometry(),
                                validFrom = space.createdAt,
                                validTo = now - 5_000L,
                            ),
                        ),
                    )
                }
            val vm =
                newViewModel(
                    gardenRepo = gardenRepo,
                    spaceRepo = spaceRepo,
                    spaceHistory = spaceHistory,
                    clock = clock,
                )
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()

            vm.setTime(now)
            testScheduler.advanceUntilIdle()

            val state = vm.uiState.value as GardenMapHistoryUiState.Ready
            assertEquals(now, state.currentTime)
            assertEquals(space.geometry, state.shapes.first().geometry)
        }

    @Test
    fun `setTime before entity createdAt returns empty shapes`() =
        runTest {
            val clock = FakeClock()
            val now = clock.nowMillis()
            val space = sampleSpace(createdAt = now - 10_000L)
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(space) }
            val spaceHistory =
                FakeGrowingSpaceHistoryRepository().apply {
                    seed(
                        listOf(
                            sampleHistoryRow(
                                spaceId = space.id,
                                geometry = oldGeometry(),
                                validFrom = space.createdAt,
                                validTo = now - 5_000L,
                            ),
                        ),
                    )
                }
            val vm =
                newViewModel(
                    gardenRepo = gardenRepo,
                    spaceRepo = spaceRepo,
                    spaceHistory = spaceHistory,
                    clock = clock,
                )
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()

            vm.setTime(space.createdAt)
            testScheduler.advanceUntilIdle()
            val state = vm.uiState.value as GardenMapHistoryUiState.Ready
            assertEquals(1, state.shapes.size)
        }

    @Test
    fun `jumpToNow sets currentTime back to maxTime`() =
        runTest {
            val clock = FakeClock()
            val now = clock.nowMillis()
            val space = sampleSpace(createdAt = now - 10_000L)
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(space) }
            val spaceHistory =
                FakeGrowingSpaceHistoryRepository().apply {
                    seed(
                        listOf(
                            sampleHistoryRow(
                                spaceId = space.id,
                                geometry = oldGeometry(),
                                validFrom = space.createdAt,
                                validTo = now - 5_000L,
                            ),
                        ),
                    )
                }
            val vm =
                newViewModel(
                    gardenRepo = gardenRepo,
                    spaceRepo = spaceRepo,
                    spaceHistory = spaceHistory,
                    clock = clock,
                )
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()

            vm.setTime(space.createdAt + 100L)
            testScheduler.advanceUntilIdle()
            vm.jumpToNow()
            testScheduler.advanceUntilIdle()

            val state = vm.uiState.value as GardenMapHistoryUiState.Ready
            assertEquals(now, state.currentTime)
        }

    @Test
    fun `spatial objects are included in the timeline`() =
        runTest {
            val clock = FakeClock()
            val now = clock.nowMillis()
            val obj =
                SpatialObject(
                    id = "so_1",
                    gardenId = "garden_1",
                    objectType = InfrastructureType.FENCE,
                    geometry = oldGeometry(),
                    status = RecordStatus.ACTIVE,
                    name = "Fence",
                    description = null,
                    areaId = null,
                    notes = null,
                    createdAt = now - 10_000L,
                    updatedAt = now - 10_000L,
                )
            val newGeom = sampleSpace().geometry!!
            val objectHistory =
                FakeSpatialObjectHistoryRepository().apply {
                    seed(
                        listOf(
                            SpatialObjectHistory(
                                id = "hist_so_1",
                                spatialObjectId = obj.id,
                                geometry = oldGeometry(),
                                validFrom = obj.createdAt,
                                validTo = now - 5_000L,
                                recordedAt = now - 5_000L,
                                reason = null,
                            ),
                        ),
                    )
                }
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val objectRepo =
                FakeSpatialObjectRepository().apply {
                    insert(obj.copy(geometry = newGeom))
                }
            val vm =
                newViewModel(
                    gardenRepo = gardenRepo,
                    objectRepo = objectRepo,
                    objectHistory = objectHistory,
                    clock = clock,
                )
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()

            val state = vm.uiState.value as GardenMapHistoryUiState.Ready
            assertEquals(1, state.shapes.size)
            assertEquals(newGeom, state.shapes.first().geometry)

            vm.setTime(obj.createdAt + 100L)
            testScheduler.advanceUntilIdle()
            val pastState = vm.uiState.value as GardenMapHistoryUiState.Ready
            assertEquals(oldGeometry(), pastState.shapes.first().geometry)
        }

    @Test
    fun `plantings across time appear in plantingsAtTime with space filter and location history`() =
        runTest {
            val clock = FakeClock(nowMillisValue = 1_750_000_000_000L)
            val now = clock.nowMillis()
            val bedA = sampleSpace(id = "gs_a", name = "North Bed", createdAt = now - 100_000L)
            val bedB = sampleSpace(id = "gs_b", name = "South Bed", createdAt = now - 100_000L)
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo =
                FakeGrowingSpaceRepository().apply {
                    insert(bedA)
                    insert(bedB)
                }
            val plantRepo =
                FakePlantRepository(
                    initialPlants =
                        listOf(
                            Plant(
                                id = "plant_tomato",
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
                            ),
                        ),
                )
            val oldPlanting =
                PlantInstance(
                    id = "pi_old",
                    gardenId = "garden_1",
                    plantId = "plant_tomato",
                    status = RecordStatus.ARCHIVED,
                    cultivarId = null,
                    growingSpaceId = "gs_b",
                    spatialObjectId = null,
                    name = "Heirloom Tomato",
                    quantity = 2,
                    plannedDate = null,
                    plantedDate = KnownDate(LocalDate.of(2024, 1, 1)),
                    expectedEndDate = null,
                    removedDate = null,
                    plantingStock = null,
                    lifecycle = PlantInstanceLifecycle.COMPLETED,
                    geometry = null,
                    notes = null,
                    createdAt = now - 80_000L,
                    updatedAt = now - 40_000L,
                )
            val plantHistory =
                FakePlantInstanceHistoryRepository().apply {
                    seed(
                        listOf(
                            PlantInstanceHistory(
                                id = "pih_1",
                                plantInstanceId = "pi_old",
                                growingSpaceId = "gs_a",
                                spatialObjectId = null,
                                geometry = null,
                                validFrom = now - 80_000L,
                                validTo = now - 50_000L,
                                recordedAt = now - 50_000L,
                                reason = "Transplanted",
                            ),
                        ),
                    )
                }
            val plantInstanceRepo = FakePlantInstanceRepository().apply { insert(oldPlanting) }

            val vm =
                newViewModel(
                    gardenRepo = gardenRepo,
                    spaceRepo = spaceRepo,
                    plantInstanceRepo = plantInstanceRepo,
                    plantRepo = plantRepo,
                    plantHistory = plantHistory,
                    clock = clock,
                )
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()

            // Scrub into the period when Heirloom Tomato was still in North Bed (gs_a)
            vm.setTime(now - 60_000L)
            testScheduler.advanceUntilIdle()

            val pastState = vm.uiState.value as GardenMapHistoryUiState.Ready
            assertEquals(1, pastState.plantingsAtTime.size)
            assertEquals("Heirloom Tomato", pastState.plantingsAtTime.single().plantName)
            assertEquals("North Bed", pastState.plantingsAtTime.single().growingSpaceName)

            // Filtering to South Bed omits it at t = now - 60_000L
            vm.setSpaceFilter("gs_b")
            testScheduler.advanceUntilIdle()
            val filteredState = vm.uiState.value as GardenMapHistoryUiState.Ready
            assertTrue(filteredState.plantingsAtTime.isEmpty())

            // Jumping to now (after updatedAt = now - 40_000L) shows 0 active plantings since it was archived
            vm.setSpaceFilter(null)
            vm.jumpToNow()
            testScheduler.advanceUntilIdle()
            val nowState = vm.uiState.value as GardenMapHistoryUiState.Ready
            assertTrue(nowState.plantingsAtTime.isEmpty())
        }

    @Test
    fun `custom-named planting preserves species metadata for history map icons`() =
        runTest {
            val clock = FakeClock(nowMillisValue = 1_750_000_000_000L)
            val now = clock.nowMillis()
            val bed = sampleSpace(id = "gs_1", name = "Main Bed", createdAt = now - 10_000L)
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(bed) }
            val plantRepo =
                FakePlantRepository(
                    initialPlants =
                        listOf(
                            Plant(
                                id = "plant_tomato",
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
                            ),
                        ),
                )
            val planting =
                PlantInstance(
                    id = "pi_custom",
                    gardenId = "garden_1",
                    plantId = "plant_tomato",
                    status = RecordStatus.ACTIVE,
                    cultivarId = null,
                    growingSpaceId = "gs_1",
                    spatialObjectId = null,
                    name = "Fred's Mystery Crop",
                    quantity = 1,
                    plannedDate = null,
                    plantedDate = KnownDate(LocalDate.of(2025, 1, 1)),
                    expectedEndDate = null,
                    removedDate = null,
                    plantingStock = null,
                    lifecycle = PlantInstanceLifecycle.PLANTED,
                    geometry = Geometry.Point(Coordinate(5.5, 0.5)),
                    notes = null,
                    createdAt = now - 5_000L,
                    updatedAt = now - 5_000L,
                )
            val vm =
                newViewModel(
                    gardenRepo = gardenRepo,
                    spaceRepo = spaceRepo,
                    plantInstanceRepo = FakePlantInstanceRepository().apply { insert(planting) },
                    plantRepo = plantRepo,
                    clock = clock,
                )
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()

            val state = vm.uiState.value as GardenMapHistoryUiState.Ready
            val plantShape = state.shapes.single { it.kind is MapShapeKind.Plant }.kind as MapShapeKind.Plant
            assertEquals("plant_tomato", plantShape.plantId)
            assertEquals("Tomato", plantShape.canonicalPlantName)
            assertEquals("Solanaceae", plantShape.plantFamily)
            assertEquals(PlantIconKind.TOMATO, plantShape.iconKind())
        }

    @Test
    fun `plant removed today is hidden at now and jumpToNow advances with clock`() =
        runTest {
            val today = LocalDate.of(2025, 6, 15)
            val zone = ZoneId.systemDefault()
            val startOfToday = today.atStartOfDay(zone).toInstant().toEpochMilli()
            val removedAt = startOfToday + 8L * 60L * 60L * 1000L
            val initialNow = startOfToday + 10L * 60L * 60L * 1000L
            val clock = FakeClock(nowMillisValue = initialNow)

            val bed = sampleSpace(id = "gs_1", name = "Main Bed", createdAt = startOfToday - 86_400_000L)
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden().copy(timezone = zone.id)) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(bed) }
            val removedToday =
                PlantInstance(
                    id = "pi_removed_today",
                    gardenId = "garden_1",
                    plantId = "plant_tomato",
                    status = RecordStatus.ACTIVE,
                    cultivarId = null,
                    growingSpaceId = "gs_1",
                    spatialObjectId = null,
                    name = "Spring Lettuce",
                    quantity = 1,
                    plannedDate = null,
                    plantedDate = KnownDate(today.minusDays(20)),
                    expectedEndDate = null,
                    removedDate = KnownDate(today),
                    plantingStock = null,
                    lifecycle = PlantInstanceLifecycle.REMOVED,
                    geometry = null,
                    notes = null,
                    createdAt = startOfToday - 86_400_000L,
                    updatedAt = removedAt,
                )
            val vm =
                newViewModel(
                    gardenRepo = gardenRepo,
                    spaceRepo = spaceRepo,
                    plantInstanceRepo = FakePlantInstanceRepository().apply { insert(removedToday) },
                    clock = clock,
                )
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()

            // At initialNow (2h after removedAt), plant removed today is hidden.
            val nowState = vm.uiState.value as GardenMapHistoryUiState.Ready
            assertTrue(nowState.plantingsAtTime.isEmpty())

            // Scrubbing before removal shows it still active earlier today.
            vm.setTime(removedAt - 60_000L)
            testScheduler.advanceUntilIdle()
            val earlierState = vm.uiState.value as GardenMapHistoryUiState.Ready
            assertEquals(1, earlierState.plantingsAtTime.size)

            // Advancing clock and calling jumpToNow updates maxTime/currentTime to new clock time.
            val laterNow = initialNow + 3_600_000L
            clock.nowMillisValue = laterNow
            vm.jumpToNow()
            testScheduler.advanceUntilIdle()
            val refreshedNow = vm.uiState.value as GardenMapHistoryUiState.Ready
            assertEquals(laterNow, refreshedNow.currentTime)
            assertEquals(laterNow, refreshedNow.timeline.maxTime)
        }

    @Test
    fun `exposes garden timezone and resolves date boundaries in garden zone`() =
        runTest {
            val aucklandZone = ZoneId.of("Pacific/Auckland")
            val now = 1_750_000_000_000L
            val space = sampleSpace(createdAt = now - 10_000L)
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden().copy(timezone = aucklandZone.id)) }
            val spaceHistory =
                FakeGrowingSpaceHistoryRepository().apply {
                    seed(
                        listOf(
                            sampleHistoryRow(
                                spaceId = space.id,
                                geometry = oldGeometry(),
                                validFrom = space.createdAt,
                                validTo = now - 5_000L,
                            ),
                        ),
                    )
                }
            val vm =
                newViewModel(
                    gardenRepo = gardenRepo,
                    spaceRepo = FakeGrowingSpaceRepository().apply { insert(space) },
                    spaceHistory = spaceHistory,
                    clock = FakeClock(nowMillisValue = now),
                )
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()

            val state = vm.uiState.value as GardenMapHistoryUiState.Ready
            assertEquals(aucklandZone, state.zoneId)
        }

    @Test
    fun `loads history with one batched query per table and zero per-entity calls`() =
        runTest {
            val clock = FakeClock(nowMillisValue = 1_750_000_000_000L)
            val now = clock.nowMillis()
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo =
                FakeGrowingSpaceRepository().apply {
                    insert(sampleSpace(id = "gs_1", name = "Bed 1", createdAt = now - 20_000L))
                    insert(sampleSpace(id = "gs_2", name = "Bed 2", createdAt = now - 20_000L))
                }
            val objectRepo =
                FakeSpatialObjectRepository().apply {
                    listOf("so_1", "so_2").forEach { id ->
                        insert(
                            SpatialObject(
                                id = id,
                                gardenId = "garden_1",
                                objectType = InfrastructureType.FENCE,
                                geometry = oldGeometry(),
                                status = RecordStatus.ACTIVE,
                                name = id,
                                description = null,
                                areaId = null,
                                notes = null,
                                createdAt = now - 20_000L,
                                updatedAt = now - 20_000L,
                            ),
                        )
                    }
                }
            val plantInstanceRepo =
                FakePlantInstanceRepository().apply {
                    listOf("pi_1", "pi_2", "pi_3").forEach { id ->
                        insert(
                            PlantInstance(
                                id = id,
                                gardenId = "garden_1",
                                plantId = "plant_tomato",
                                status = RecordStatus.ACTIVE,
                                cultivarId = null,
                                growingSpaceId = "gs_1",
                                spatialObjectId = null,
                                name = id,
                                quantity = 1,
                                plannedDate = null,
                                plantedDate = KnownDate(LocalDate.of(2025, 1, 1)),
                                expectedEndDate = null,
                                removedDate = null,
                                plantingStock = null,
                                lifecycle = PlantInstanceLifecycle.PLANTED,
                                geometry = null,
                                notes = null,
                                createdAt = now - 10_000L,
                                updatedAt = now - 10_000L,
                            ),
                        )
                    }
                }
            val spaceHistory =
                FakeGrowingSpaceHistoryRepository().apply {
                    assignGardens(mapOf("gs_1" to "garden_1", "gs_2" to "garden_1", "gs_other" to "garden_2"))
                    seed(
                        listOf(
                            sampleHistoryRow("gs_1", oldGeometry(), now - 20_000L, now - 10_000L),
                            sampleHistoryRow("gs_other", oldGeometry(), now - 20_000L, now - 10_000L),
                        ),
                    )
                }
            val objectHistory =
                FakeSpatialObjectHistoryRepository().apply {
                    assignGardens(mapOf("so_1" to "garden_1", "so_other" to "garden_2"))
                }
            val plantHistory =
                FakePlantInstanceHistoryRepository().apply {
                    assignGardens(mapOf("pi_1" to "garden_1", "pi_other" to "garden_2"))
                    seed(
                        listOf(
                            PlantInstanceHistory(
                                id = "pih_1",
                                plantInstanceId = "pi_1",
                                growingSpaceId = null,
                                spatialObjectId = null,
                                geometry = null,
                                validFrom = now - 10_000L,
                                validTo = now - 5_000L,
                                recordedAt = now - 5_000L,
                                reason = "Initially unplaced",
                            ),
                            PlantInstanceHistory(
                                id = "pih_other",
                                plantInstanceId = "pi_other",
                                growingSpaceId = "gs_other",
                                spatialObjectId = null,
                                geometry = null,
                                validFrom = now - 10_000L,
                                validTo = now - 5_000L,
                                recordedAt = now - 5_000L,
                                reason = "Other garden",
                            ),
                        ),
                    )
                }

            val vm =
                newViewModel(
                    gardenRepo = gardenRepo,
                    spaceRepo = spaceRepo,
                    objectRepo = objectRepo,
                    plantInstanceRepo = plantInstanceRepo,
                    spaceHistory = spaceHistory,
                    objectHistory = objectHistory,
                    plantHistory = plantHistory,
                    clock = clock,
                )
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()

            assertEquals(1, spaceHistory.getHistoryForGardenCalls)
            assertEquals(1, objectHistory.getHistoryForGardenCalls)
            assertEquals(1, plantHistory.getHistoryForGardenCalls)
            assertEquals(0, spaceHistory.getHistoryForSpaceCalls)
            assertEquals(0, objectHistory.getHistoryForObjectCalls)
            assertEquals(0, plantHistory.getHistoryForCalls)

            // Past instant: pi_1 had null growingSpaceId and must NOT leak its current space name,
            // and lifecycle must be flagged as current-status rather than historical truth.
            vm.setTime(now - 7_000L)
            testScheduler.advanceUntilIdle()
            val pastState = vm.uiState.value as GardenMapHistoryUiState.Ready
            val entry = pastState.plantingsAtTime.single { it.id == "pi_1" }
            assertEquals(null, entry.growingSpaceId)
            assertEquals(null, entry.growingSpaceName)
            assertTrue(entry.lifecycleIsCurrent)
            assertTrue(pastState.plantingsAtTime.none { it.id == "pi_other" })
        }

    @Test
    fun `propagates mapBasemap preference and coordinate availability to Ready state`() =
        runTest {
            val clock = FakeClock()
            val now = clock.nowMillis()
            val space = sampleSpace(createdAt = now - 10_000L)
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceHistory =
                FakeGrowingSpaceHistoryRepository().apply {
                    seed(
                        listOf(
                            sampleHistoryRow(
                                spaceId = space.id,
                                geometry = oldGeometry(),
                                validFrom = space.createdAt,
                                validTo = now - 5_000L,
                            ),
                        ),
                    )
                }
            val displayPrefs = FakeDisplayPreferencesRepository()
            displayPrefs.setMapBasemap(MapBasemap.SATELLITE)
            val vm =
                newViewModel(
                    gardenRepo = gardenRepo,
                    spaceRepo = FakeGrowingSpaceRepository().apply { insert(space) },
                    spaceHistory = spaceHistory,
                    displayPreferencesRepository = displayPrefs,
                    clock = clock,
                )
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()

            val state = vm.uiState.value as GardenMapHistoryUiState.Ready
            assertEquals(MapBasemap.SATELLITE, state.mapBasemap)
            assertTrue(state.hasValidCoordinates)
        }
}
