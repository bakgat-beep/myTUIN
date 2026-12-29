package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpaceHistory
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.model.garden.SpatialObjectHistory
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.usecases.garden.ArchiveArea
import com.mytuin.gardenplanner.domain.usecases.garden.ArchiveGrowingSpace
import com.mytuin.gardenplanner.domain.usecases.garden.ArchiveSpatialObject
import com.mytuin.gardenplanner.domain.usecases.garden.CreateArea
import com.mytuin.gardenplanner.domain.usecases.garden.CreateGarden
import com.mytuin.gardenplanner.domain.usecases.garden.CreateGrowingSpace
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.RestoreArea
import com.mytuin.gardenplanner.domain.usecases.garden.RestoreGrowingSpace
import com.mytuin.gardenplanner.domain.usecases.garden.RestoreSpatialObject
import com.mytuin.gardenplanner.domain.usecases.garden.SetActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.UndoGrowingSpaceGeometry
import com.mytuin.gardenplanner.domain.usecases.garden.UndoSpatialObjectGeometry
import com.mytuin.gardenplanner.domain.usecases.garden.UpdateArea
import com.mytuin.gardenplanner.domain.usecases.garden.UpdateGrowingSpaceFields
import com.mytuin.gardenplanner.domain.usecases.garden.UpdateGrowingSpaceGeometry
import com.mytuin.gardenplanner.domain.usecases.garden.UpdateSpatialObjectGeometry
import com.mytuin.gardenplanner.domain.usecases.plant.ArchivePlantInstance
import com.mytuin.gardenplanner.domain.usecases.plant.RestorePlantInstance
import com.mytuin.gardenplanner.domain.usecases.plant.UpdatePlantInstanceLocation
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.InfrastructureType
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.testdoubles.FakeActiveGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeAreaRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceHistoryRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository
import com.mytuin.gardenplanner.testdoubles.FakeSpatialObjectHistoryRepository
import com.mytuin.gardenplanner.testdoubles.FakeSpatialObjectRepository
import com.mytuin.gardenplanner.testdoubles.FakeTransactionRunner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GardenMapEditViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun newViewModel(
        gsRepo: FakeGrowingSpaceRepository = FakeGrowingSpaceRepository(),
        soRepo: FakeSpatialObjectRepository = FakeSpatialObjectRepository(),
        piRepo: FakePlantInstanceRepository = FakePlantInstanceRepository(),
        areaRepo: FakeAreaRepository = FakeAreaRepository(),
        gardenRepo: FakeGardenRepository = FakeGardenRepository(),
        gsHistory: FakeGrowingSpaceHistoryRepository = FakeGrowingSpaceHistoryRepository(),
        soHistory: FakeSpatialObjectHistoryRepository = FakeSpatialObjectHistoryRepository(),
        idGen: FakeIdGenerator = FakeIdGenerator(),
        tx: com.mytuin.gardenplanner.domain.database.TransactionRunner = FakeTransactionRunner(),
    ): Triple<GardenMapEditViewModel, FakeGrowingSpaceRepository, FakeSpatialObjectRepository> {
        val clock = FakeClock()
        val activeRepo = FakeActiveGardenRepository()
        val vm =
            GardenMapEditViewModel(
                updateGrowingSpaceGeometry = UpdateGrowingSpaceGeometry(gsRepo, clock),
                updateSpatialObjectGeometry = UpdateSpatialObjectGeometry(soRepo, clock),
                updatePlantInstanceLocation = UpdatePlantInstanceLocation(piRepo, clock),
                createGrowingSpace = CreateGrowingSpace(gsRepo, idGen, clock),
                createGarden = CreateGarden(gardenRepo, idGen, clock),
                observeActiveGarden = ObserveActiveGarden(gardenRepo, activeRepo),
                setActiveGarden = SetActiveGarden(activeRepo),
                archiveGrowingSpace = ArchiveGrowingSpace(gsRepo, clock),
                archiveSpatialObject = ArchiveSpatialObject(soRepo, clock),
                archivePlantInstance = ArchivePlantInstance(piRepo, clock),
                restoreGrowingSpace = RestoreGrowingSpace(gsRepo, clock),
                restoreSpatialObject = RestoreSpatialObject(soRepo, clock),
                restorePlantInstance = RestorePlantInstance(piRepo, clock),
                undoGrowingSpaceGeometry = UndoGrowingSpaceGeometry(gsRepo, gsHistory, tx, clock),
                undoSpatialObjectGeometry = UndoSpatialObjectGeometry(soRepo, soHistory, tx, clock),
                createArea = CreateArea(areaRepo, idGen, clock),
                updateArea = UpdateArea(areaRepo, clock),
                archiveArea = ArchiveArea(areaRepo, clock),
                restoreArea = RestoreArea(areaRepo, clock),
                growingSpaceRepository = gsRepo,
                updateGrowingSpaceFields = UpdateGrowingSpaceFields(gsRepo, clock),
                areaRepository = areaRepo,
                transactionRunner = tx,
                plantInstanceRepository = piRepo,
                spatialObjectRepository = soRepo,
            )
        return Triple(vm, gsRepo, soRepo)
    }

    private fun shapeFromArea(area: Area) =
        MapShape(area.id, MapShapeKind.Area(name = area.name, areaType = area.areaType), area.geometry!!)

    private fun sampleArea(
        id: String = "area_1",
        name: String = "North Courtyard",
        geometry: Geometry? = MapEditorGeometryOps.rectangle(0.0, 0.0, 4.0, 4.0),
    ) = Area(
        id = id,
        gardenId = "g_1",
        name = name,
        areaType = AreaType.ZONE,
        description = null,
        geometry = geometry,
        status = RecordStatus.ACTIVE,
        createdAt = 1L,
        updatedAt = 1L,
    )

    private fun shapeFromGrowingSpace(space: GrowingSpace) =
        MapShape(space.id, MapShapeKind.GrowingSpace(space.spaceType, name = space.name), space.geometry!!)

    private fun shapeFromSpatialObject(obj: SpatialObject) =
        MapShape(obj.id, MapShapeKind.SpatialObject(obj.objectType, obj.name.orEmpty()), obj.geometry)

    private fun sampleGarden() =
        Garden(
            id = "g_1",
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

    private fun sampleSpace(
        id: String = "gs_1",
        name: String = "Bed",
        geometry: Geometry? =
            Geometry.Polygon(
                listOf(
                    Coordinate(0.0, 0.0),
                    Coordinate(1.0, 0.0),
                    Coordinate(1.0, 1.0),
                    Coordinate(0.0, 1.0),
                    Coordinate(0.0, 0.0),
                ),
            ),
    ) = GrowingSpace(
        id = id,
        gardenId = "g_1",
        name = name,
        spaceType = GrowingSpaceType.RAISED_BED,
        status = RecordStatus.ACTIVE,
        geometry = geometry,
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

    private fun sampleObject() =
        SpatialObject(
            id = "so_1",
            gardenId = "g_1",
            objectType = InfrastructureType.FENCE,
            geometry =
                Geometry.Polygon(
                    listOf(
                        Coordinate(0.0, 0.0),
                        Coordinate(5.0, 0.0),
                        Coordinate(5.0, 1.0),
                        Coordinate(0.0, 1.0),
                        Coordinate(0.0, 0.0),
                    ),
                ),
            status = RecordStatus.ACTIVE,
            name = "Fence",
            description = null,
            areaId = null,
            notes = null,
            createdAt = 1L,
            updatedAt = 1L,
        )

    private fun samplePlantInstance(
        id: String = "pi_1",
        growingSpaceId: String? = "gs_1",
        geometry: Geometry? = Geometry.Point(Coordinate(0.5, 0.5)),
    ) = PlantInstance(
        id = id,
        gardenId = "g_1",
        plantId = "plant_1",
        status = RecordStatus.ACTIVE,
        cultivarId = null,
        growingSpaceId = growingSpaceId,
        spatialObjectId = null,
        name = "Tomato",
        quantity = 1,
        plannedDate = null,
        plantedDate = null,
        expectedEndDate = null,
        removedDate = null,
        plantingStock = null,
        lifecycle = PlantInstanceLifecycle.PLANTED,
        geometry = geometry,
        notes = null,
        createdAt = 1L,
        updatedAt = 1L,
    )

    @Test
    fun `selectShape updates selectedShapeId`() =
        runTest {
            val (vm, _, _) = newViewModel()
            vm.selectShape("gs_1")
            assertEquals("gs_1", vm.uiState.value.selectedShapeId)
        }

    @Test
    fun `clearSelection clears selectedShapeId`() =
        runTest {
            val (vm, _, _) = newViewModel()
            vm.selectShape("gs_1")
            vm.clearSelection()
            assertNull(vm.uiState.value.selectedShapeId)
        }

    @Test
    fun `saveGeometry on growing space delegates to UpdateGrowingSpaceGeometry`() =
        runTest {
            val space = sampleSpace()
            val (vm, gsRepo, _) = newViewModel()
            gsRepo.insert(space)
            val newGeom =
                Geometry.Polygon(
                    listOf(
                        Coordinate(0.0, 0.0),
                        Coordinate(2.0, 0.0),
                        Coordinate(2.0, 1.0),
                        Coordinate(0.0, 1.0),
                        Coordinate(0.0, 0.0),
                    ),
                )
            vm.saveGeometry(shapeFromGrowingSpace(space), newGeom)
            testScheduler.advanceUntilIdle()
            assertEquals(newGeom, gsRepo.snapshot().first().geometry)
            assertFalse(vm.uiState.value.isSaving)
        }

    @Test
    fun `saveGeometry on plant updates PlantInstance location and resolves new growingSpaceId`() =
        runTest {
            val piRepo = FakePlantInstanceRepository()
            val bed1 = sampleSpace(id = "gs_1", name = "Bed 1")
            val bed2 =
                sampleSpace(
                    id = "gs_2",
                    name = "Bed 2",
                    geometry = MapEditorGeometryOps.rectangle(5.0, 0.0, 7.0, 2.0),
                )
            val instance = samplePlantInstance(id = "pi_1", growingSpaceId = "gs_1")
            piRepo.insert(instance)
            val (vm, _, _) = newViewModel(piRepo = piRepo)

            val movedGeom = Geometry.Point(Coordinate(6.0, 1.0))
            val shape =
                MapShape(
                    id = instance.id,
                    kind = MapShapeKind.Plant("Tomato", isPlanned = false, growingSpaceId = "gs_1"),
                    geometry = instance.geometry!!,
                )
            vm.saveGeometry(shape, movedGeom, growingSpaces = listOf(bed1, bed2))
            testScheduler.advanceUntilIdle()

            val updated = piRepo.snapshot().first()
            assertEquals("gs_2", updated.growingSpaceId)
            assertEquals(movedGeom, updated.geometry)
            assertFalse(vm.uiState.value.isSaving)
        }

    @Test
    fun `saveGeometry clears growingSpaceId when moving plant outside all growing spaces`() =
        runTest {
            val piRepo = FakePlantInstanceRepository()
            val bed1 = sampleSpace(id = "gs_1", name = "Bed 1", geometry = MapEditorGeometryOps.rectangle(0.0, 0.0, 2.0, 2.0))
            val instance =
                samplePlantInstance(
                    id = "pi_1",
                    growingSpaceId = "gs_1",
                    geometry = Geometry.Point(Coordinate(1.0, 1.0)),
                )
            piRepo.insert(instance)
            val (vm, _, _) = newViewModel(piRepo = piRepo)

            val movedOutside = Geometry.Point(Coordinate(12.0, 15.0))
            val shape =
                MapShape(
                    id = instance.id,
                    kind = MapShapeKind.Plant("Tomato", isPlanned = false, growingSpaceId = "gs_1"),
                    geometry = instance.geometry!!,
                )
            vm.saveGeometry(shape, movedOutside, growingSpaces = listOf(bed1))
            testScheduler.advanceUntilIdle()

            val updated = piRepo.snapshot().first()
            assertNull(updated.growingSpaceId)
            assertEquals(movedOutside, updated.geometry)
            assertNull(vm.uiState.value.pendingPlantSpaceChoice)
        }

    @Test
    fun `saveGeometry keeps growingSpaceId null when moving unlinked plant outside spaces and retains id inside same space`() =
        runTest {
            val piRepo = FakePlantInstanceRepository()
            val bed1 = sampleSpace(id = "gs_1", name = "Bed 1", geometry = MapEditorGeometryOps.rectangle(0.0, 0.0, 2.0, 2.0))
            val unlinked = samplePlantInstance(id = "pi_free", growingSpaceId = null, geometry = Geometry.Point(Coordinate(10.0, 10.0)))
            val linked = samplePlantInstance(id = "pi_in", growingSpaceId = "gs_1", geometry = Geometry.Point(Coordinate(0.5, 0.5)))
            piRepo.insert(unlinked)
            piRepo.insert(linked)
            val (vm, _, _) = newViewModel(piRepo = piRepo)

            val freeMoved = Geometry.Point(Coordinate(20.0, 20.0))
            vm.saveGeometry(
                MapShape("pi_free", MapShapeKind.Plant("Rosemary", isPlanned = false, growingSpaceId = null), unlinked.geometry!!),
                freeMoved,
                growingSpaces = listOf(bed1),
            )
            testScheduler.advanceUntilIdle()

            val linkedMoved = Geometry.Point(Coordinate(1.5, 1.5))
            vm.saveGeometry(
                MapShape("pi_in", MapShapeKind.Plant("Basil", isPlanned = false, growingSpaceId = "gs_1"), linked.geometry!!),
                linkedMoved,
                growingSpaces = listOf(bed1),
            )
            testScheduler.advanceUntilIdle()

            val savedFree = piRepo.snapshot().first { it.id == "pi_free" }
            val savedLinked = piRepo.snapshot().first { it.id == "pi_in" }
            assertNull(savedFree.growingSpaceId)
            assertEquals(freeMoved, savedFree.geometry)
            assertEquals("gs_1", savedLinked.growingSpaceId)
            assertEquals(linkedMoved, savedLinked.geometry)
        }

    @Test
    fun `saveGeometry preserves existing growingSpaceId when moving plant within overlapping region`() =
        runTest {
            val piRepo = FakePlantInstanceRepository()
            val bed1 = sampleSpace(id = "gs_1", name = "Bed 1", geometry = MapEditorGeometryOps.rectangle(0.0, 0.0, 4.0, 4.0))
            val bed2 = sampleSpace(id = "gs_2", name = "Bed 2", geometry = MapEditorGeometryOps.rectangle(2.0, 0.0, 6.0, 4.0))
            val instance =
                samplePlantInstance(
                    id = "pi_1",
                    growingSpaceId = "gs_2",
                    geometry = Geometry.Point(Coordinate(5.0, 2.0)),
                )
            piRepo.insert(instance)
            val (vm, _, _) = newViewModel(piRepo = piRepo)

            val movedIntoOverlap = Geometry.Point(Coordinate(3.0, 2.0))
            val shape =
                MapShape(
                    id = instance.id,
                    kind = MapShapeKind.Plant("Tomato", isPlanned = false, growingSpaceId = "gs_2"),
                    geometry = instance.geometry!!,
                )
            vm.saveGeometry(shape, movedIntoOverlap, growingSpaces = listOf(bed1, bed2))
            testScheduler.advanceUntilIdle()

            val updated = piRepo.snapshot().first()
            assertEquals("gs_2", updated.growingSpaceId)
            assertEquals(movedIntoOverlap, updated.geometry)
            assertNull(vm.uiState.value.pendingPlantSpaceChoice)
        }

    @Test
    fun `saveGeometry prompts and applies explicit choice when moving plant into new overlapping spaces`() =
        runTest {
            val piRepo = FakePlantInstanceRepository()
            val bed1 = sampleSpace(id = "gs_1", name = "Bed 1", geometry = MapEditorGeometryOps.rectangle(0.0, 0.0, 2.0, 2.0))
            val bed2 = sampleSpace(id = "gs_2", name = "Bed 2", geometry = MapEditorGeometryOps.rectangle(5.0, 0.0, 9.0, 4.0))
            val bed3 = sampleSpace(id = "gs_3", name = "Bed 3", geometry = MapEditorGeometryOps.rectangle(7.0, 0.0, 11.0, 4.0))
            val instance =
                samplePlantInstance(
                    id = "pi_1",
                    growingSpaceId = "gs_1",
                    geometry = Geometry.Point(Coordinate(1.0, 1.0)),
                )
            piRepo.insert(instance)
            val (vm, _, _) = newViewModel(piRepo = piRepo)

            val movedIntoNewOverlap = Geometry.Point(Coordinate(8.0, 2.0))
            val shape =
                MapShape(
                    id = instance.id,
                    kind = MapShapeKind.Plant("Tomato", isPlanned = false, growingSpaceId = "gs_1"),
                    geometry = instance.geometry!!,
                )
            vm.saveGeometry(shape, movedIntoNewOverlap, growingSpaces = listOf(bed1, bed2, bed3))
            testScheduler.advanceUntilIdle()

            val pending = vm.uiState.value.pendingPlantSpaceChoice
            assertNotNull(pending)
            assertEquals(setOf("gs_2", "gs_3"), pending!!.candidates.map { it.id }.toSet())
            assertEquals("gs_1", piRepo.snapshot().first().growingSpaceId)

            vm.confirmPlantMoveSpace("gs_3")
            testScheduler.advanceUntilIdle()

            val updated = piRepo.snapshot().first()
            assertEquals("gs_3", updated.growingSpaceId)
            assertEquals(movedIntoNewOverlap, updated.geometry)
            assertNull(vm.uiState.value.pendingPlantSpaceChoice)
        }

    @Test
    fun `dismissPlantMoveSpaceChoice cancels ambiguous move without persisting`() =
        runTest {
            val piRepo = FakePlantInstanceRepository()
            val bed1 = sampleSpace(id = "gs_1", name = "Bed 1", geometry = MapEditorGeometryOps.rectangle(0.0, 0.0, 4.0, 4.0))
            val bed2 = sampleSpace(id = "gs_2", name = "Bed 2", geometry = MapEditorGeometryOps.rectangle(2.0, 0.0, 6.0, 4.0))
            val initialGeom = Geometry.Point(Coordinate(10.0, 10.0))
            val instance = samplePlantInstance(id = "pi_1", growingSpaceId = null, geometry = initialGeom)
            piRepo.insert(instance)
            val (vm, _, _) = newViewModel(piRepo = piRepo)

            val shape =
                MapShape(
                    id = instance.id,
                    kind = MapShapeKind.Plant("Tomato", isPlanned = false, growingSpaceId = null),
                    geometry = initialGeom,
                )
            vm.saveGeometry(shape, Geometry.Point(Coordinate(3.0, 2.0)), growingSpaces = listOf(bed1, bed2))
            testScheduler.advanceUntilIdle()
            assertNotNull(vm.uiState.value.pendingPlantSpaceChoice)

            vm.dismissPlantMoveSpaceChoice()
            testScheduler.advanceUntilIdle()
            assertNull(vm.uiState.value.pendingPlantSpaceChoice)
            assertEquals(initialGeom, piRepo.snapshot().first().geometry)
            assertNull(piRepo.snapshot().first().growingSpaceId)
        }

    @Test
    fun `placeExistingSpace sets geometry and selects space`() =
        runTest {
            val space = sampleSpace(id = "gs_unplaced", geometry = null)
            val (vm, gsRepo, _) = newViewModel()
            gsRepo.insert(space)

            val geom = MapEditorGeometryOps.centeredRectangle(2.0, 3.0, width = 2.0, length = 1.0)
            vm.placeExistingSpace(space.id, geom)
            testScheduler.advanceUntilIdle()

            assertEquals(geom, gsRepo.snapshot().first().geometry)
            assertEquals(space.id, vm.uiState.value.selectedShapeId)
            assertFalse(vm.uiState.value.isSaving)
        }

    @Test
    fun `createSpaceOnMap creates growing space with geometry and selects it`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val (vm, gsRepo, _) = newViewModel(gardenRepo = gardenRepo)

            val geom = MapEditorGeometryOps.centeredRectangle(1.0, 1.0, width = 2.0, length = 1.2)
            vm.createSpaceOnMap(
                gardenId = "g_1",
                name = "Herb Spiral",
                spaceType = GrowingSpaceType.RAISED_BED,
                geometry = geom,
                widthMetres = 2.0,
                lengthMetres = 1.2,
            )
            testScheduler.advanceUntilIdle()

            val created = gsRepo.snapshot().single()
            assertEquals("Herb Spiral", created.name)
            assertEquals(geom, created.geometry)
            assertEquals(2.0, created.widthMetres)
            assertEquals(1.2, created.lengthMetres)
            assertEquals(created.id, vm.uiState.value.selectedShapeId)
        }

    @Test
    fun `autoPlaceUnplacedSpaces assigns non-overlapping geometries`() =
        runTest {
            val placed = sampleSpace(id = "gs_placed", geometry = MapEditorGeometryOps.rectangle(0.0, 0.0, 1.5, 2.0))
            val unplaced1 = sampleSpace(id = "gs_u1", name = "Bed A", geometry = null)
            val unplaced2 = sampleSpace(id = "gs_u2", name = "Bed B", geometry = null)
            val (vm, gsRepo, _) = newViewModel()
            gsRepo.insert(placed)
            gsRepo.insert(unplaced1)
            gsRepo.insert(unplaced2)

            vm.autoPlaceUnplacedSpaces(
                unplacedSpaces = listOf(unplaced1, unplaced2),
                existingShapes = listOf(shapeFromGrowingSpace(placed)),
            )
            testScheduler.advanceUntilIdle()

            val all = gsRepo.snapshot()
            val geom1 = all.first { it.id == "gs_u1" }.geometry
            val geom2 = all.first { it.id == "gs_u2" }.geometry
            assertNotNull(geom1)
            assertNotNull(geom2)
            val boxPlaced = MapEditorGeometryOps.boundingBoxOf(placed.geometry!!)!!
            val box1 = MapEditorGeometryOps.boundingBoxOf(geom1!!)!!
            val box2 = MapEditorGeometryOps.boundingBoxOf(geom2!!)!!
            assertFalse(boxesOverlap(boxPlaced, box1))
            assertFalse(boxesOverlap(boxPlaced, box2))
            assertFalse(boxesOverlap(box1, box2))
        }

    private fun boxesOverlap(
        a: BoundingBox,
        b: BoundingBox,
    ): Boolean = a.minX < b.maxX && a.maxX > b.minX && a.minY < b.maxY && a.maxY > b.minY

    @Test
    fun `saveGeometry on spatial object delegates to UpdateSpatialObjectGeometry`() =
        runTest {
            val obj = sampleObject()
            val (vm, _, soRepo) = newViewModel()
            soRepo.insert(obj)
            val newGeom =
                Geometry.Polygon(
                    listOf(
                        Coordinate(0.0, 0.0),
                        Coordinate(6.0, 0.0),
                        Coordinate(6.0, 1.0),
                        Coordinate(0.0, 1.0),
                        Coordinate(0.0, 0.0),
                    ),
                )
            vm.saveGeometry(shapeFromSpatialObject(obj), newGeom)
            testScheduler.advanceUntilIdle()
            assertEquals(newGeom, soRepo.snapshot().first().geometry)
        }

    @Test
    fun `saveGeometry on area delegates to UpdateArea`() =
        runTest {
            val areaRepo = FakeAreaRepository()
            val area = sampleArea()
            areaRepo.insert(area)
            val (vm, _, _) = newViewModel(areaRepo = areaRepo)
            val newGeom = MapEditorGeometryOps.rectangle(1.0, 1.0, 5.0, 5.0)
            vm.saveGeometry(shapeFromArea(area), newGeom)
            testScheduler.advanceUntilIdle()
            assertEquals(newGeom, areaRepo.snapshot().first().geometry)
            assertFalse(vm.uiState.value.isSaving)
        }

    @Test
    fun `placeExistingArea sets geometry and selects area`() =
        runTest {
            val areaRepo = FakeAreaRepository()
            val area = sampleArea(id = "area_unplaced", geometry = null)
            areaRepo.insert(area)
            val (vm, _, _) = newViewModel(areaRepo = areaRepo)

            val geom = MapEditorGeometryOps.rectangle(0.0, 0.0, 4.0, 3.0)
            vm.placeExistingArea(area.id, geom)
            testScheduler.advanceUntilIdle()

            assertEquals(geom, areaRepo.snapshot().first().geometry)
            assertEquals(area.id, vm.uiState.value.selectedShapeId)
        }

    @Test
    fun `createAreaOnMap creates area with geometry and selects it`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val areaRepo = FakeAreaRepository()
            val (vm, _, _) = newViewModel(areaRepo = areaRepo, gardenRepo = gardenRepo)

            val geom = MapEditorGeometryOps.rectangle(0.0, 0.0, 6.0, 4.0)
            vm.createAreaOnMap(
                gardenId = "g_1",
                name = "South Orchard",
                areaType = AreaType.SECTION,
                description = "Fruit trees",
                geometry = geom,
            )
            testScheduler.advanceUntilIdle()

            val created = areaRepo.snapshot().single()
            assertEquals("South Orchard", created.name)
            assertEquals(AreaType.SECTION, created.areaType)
            assertEquals(geom, created.geometry)
            assertEquals(created.id, vm.uiState.value.selectedShapeId)
        }

    @Test
    fun `archiveSelected archives the spatial object and clears selection`() =
        runTest {
            val obj = sampleObject()
            val (vm, _, soRepo) = newViewModel()
            soRepo.insert(obj)
            vm.selectShape(obj.id)
            vm.archiveSelected(shapeFromSpatialObject(obj))
            testScheduler.advanceUntilIdle()
            assertEquals(RecordStatus.ARCHIVED, soRepo.snapshot().first().status)
            assertNull(vm.uiState.value.selectedShapeId)
            assertEquals(
                obj.id,
                vm.uiState.value.lastArchived
                    ?.shapeId,
            )
        }

    @Test
    fun `archiveSelected and undoArchive restores growing space`() =
        runTest {
            val space = sampleSpace(id = "gs_arch", name = "Herb Bed")
            val (vm, gsRepo, _) = newViewModel()
            gsRepo.insert(space)
            vm.selectShape(space.id)

            vm.archiveSelected(shapeFromGrowingSpace(space))
            testScheduler.advanceUntilIdle()
            assertEquals(RecordStatus.ARCHIVED, gsRepo.snapshot().first().status)
            assertNull(vm.uiState.value.selectedShapeId)
            val notice = vm.uiState.value.lastArchived
            assertNotNull(notice)
            assertEquals("Herb Bed", notice?.shapeName)

            vm.undoArchive(notice!!)
            testScheduler.advanceUntilIdle()
            assertEquals(RecordStatus.ACTIVE, gsRepo.snapshot().first().status)
            assertEquals(space.id, vm.uiState.value.selectedShapeId)
            assertNull(vm.uiState.value.lastArchived)
        }

    @Test
    fun `archiveSelected and undoArchive restores spatial object`() =
        runTest {
            val obj = sampleObject()
            val (vm, _, soRepo) = newViewModel()
            soRepo.insert(obj)

            vm.archiveSelected(shapeFromSpatialObject(obj))
            testScheduler.advanceUntilIdle()
            assertEquals(RecordStatus.ARCHIVED, soRepo.snapshot().first().status)
            val notice = vm.uiState.value.lastArchived
            assertNotNull(notice)

            vm.undoArchive(notice!!)
            testScheduler.advanceUntilIdle()
            assertEquals(RecordStatus.ACTIVE, soRepo.snapshot().first().status)
            assertEquals(obj.id, vm.uiState.value.selectedShapeId)
            assertNull(vm.uiState.value.lastArchived)
        }

    @Test
    fun `archiveSelected and undoArchive restores plant instance`() =
        runTest {
            val piRepo = FakePlantInstanceRepository()
            val instance = samplePlantInstance(id = "pi_arch")
            piRepo.insert(instance)
            val (vm, _, _) = newViewModel(piRepo = piRepo)
            val shape =
                MapShape(
                    id = instance.id,
                    kind = MapShapeKind.Plant("Tomato", isPlanned = false, growingSpaceId = "gs_1"),
                    geometry = instance.geometry!!,
                )

            vm.archiveSelected(shape)
            testScheduler.advanceUntilIdle()
            assertEquals(RecordStatus.ARCHIVED, piRepo.snapshot().first().status)
            val notice = vm.uiState.value.lastArchived
            assertNotNull(notice)
            assertEquals("Tomato", notice?.shapeName)

            vm.undoArchive(notice!!)
            testScheduler.advanceUntilIdle()
            assertEquals(RecordStatus.ACTIVE, piRepo.snapshot().first().status)
            assertEquals(instance.id, vm.uiState.value.selectedShapeId)
            assertNull(vm.uiState.value.lastArchived)
        }

    @Test
    fun `archiveSelected and undoArchive restores area and dismissArchiveUndo clears notice`() =
        runTest {
            val areaRepo = FakeAreaRepository()
            val area = sampleArea()
            areaRepo.insert(area)
            val (vm, _, _) = newViewModel(areaRepo = areaRepo)
            vm.selectShape(area.id)

            vm.archiveSelected(shapeFromArea(area))
            testScheduler.advanceUntilIdle()
            assertEquals(RecordStatus.ARCHIVED, areaRepo.snapshot().first().status)
            assertNull(vm.uiState.value.selectedShapeId)
            val notice = vm.uiState.value.lastArchived
            assertNotNull(notice)
            assertEquals("North Courtyard", notice?.shapeName)

            vm.undoArchive(notice!!)
            testScheduler.advanceUntilIdle()
            assertEquals(RecordStatus.ACTIVE, areaRepo.snapshot().first().status)
            assertEquals(area.id, vm.uiState.value.selectedShapeId)
            assertNull(vm.uiState.value.lastArchived)

            vm.archiveSelected(shapeFromArea(area))
            testScheduler.advanceUntilIdle()
            assertNotNull(vm.uiState.value.lastArchived)
            vm.dismissArchiveUndo()
            assertNull(vm.uiState.value.lastArchived)
        }

    @Test
    fun `undoLastEdit reads latest spatial object history and applies it`() =
        runTest {
            val obj = sampleObject()
            val priorGeom = Geometry.Point(Coordinate(3.0, 3.0))
            val soHistory =
                FakeSpatialObjectHistoryRepository().apply {
                    seed(
                        listOf(
                            SpatialObjectHistory(
                                id = "hist_1",
                                spatialObjectId = obj.id,
                                geometry = priorGeom,
                                validFrom = 0L,
                                validTo = 100L,
                                recordedAt = 100L,
                                reason = "Original",
                            ),
                        ),
                    )
                }
            val (vm, _, soRepo) = newViewModel(soHistory = soHistory)
            soRepo.insert(obj)
            vm.undoLastEdit(shapeFromSpatialObject(obj))
            testScheduler.advanceUntilIdle()
            assertEquals(priorGeom, soRepo.snapshot().first().geometry)
            assertTrue(soHistory.snapshot().isEmpty())
        }

    @Test
    fun `undoLastEdit steps backwards through multiple growing space edits without toggling`() =
        runTest {
            val geom0 = MapEditorGeometryOps.rectangle(0.0, 0.0, 1.0, 1.0)
            val geom1 = MapEditorGeometryOps.rectangle(1.0, 1.0, 2.0, 2.0)
            val geom2 = MapEditorGeometryOps.rectangle(2.0, 2.0, 3.0, 3.0)
            val space = sampleSpace(geometry = geom2)
            val gsHistory =
                FakeGrowingSpaceHistoryRepository().apply {
                    seed(
                        listOf(
                            GrowingSpaceHistory("h1", space.id, geom0, null, null, null, null, null, null, 0L, 100L, 100L, "Edit 1"),
                            GrowingSpaceHistory("h2", space.id, geom1, null, null, null, null, null, null, 100L, 200L, 200L, "Edit 2"),
                        ),
                    )
                }
            val (vm, gsRepo, _) = newViewModel(gsHistory = gsHistory)
            gsRepo.insert(space)

            vm.undoLastEdit(shapeFromGrowingSpace(space))
            testScheduler.advanceUntilIdle()
            assertEquals(geom1, gsRepo.snapshot().first().geometry)
            assertEquals(listOf("h1"), gsHistory.snapshot().map { it.id })

            vm.undoLastEdit(shapeFromGrowingSpace(space.copy(geometry = geom1)))
            testScheduler.advanceUntilIdle()
            assertEquals(geom0, gsRepo.snapshot().first().geometry)
            assertTrue(gsHistory.snapshot().isEmpty())
        }

    @Test
    fun `undoLastEdit is a no-op when no history exists`() =
        runTest {
            val obj = sampleObject()
            val (vm, _, soRepo) = newViewModel()
            soRepo.insert(obj)
            vm.undoLastEdit(shapeFromSpatialObject(obj))
            testScheduler.advanceUntilIdle()
            assertEquals(obj.geometry, soRepo.snapshot().first().geometry)
        }

    @Test
    fun `onErrorHandled clears error flag`() =
        runTest {
            val (vm, _, _) = newViewModel()
            vm.saveGeometry(
                MapShape("missing", MapShapeKind.SpatialObject(InfrastructureType.PATH), Geometry.Point(Coordinate(0.0, 0.0))),
                Geometry.Point(Coordinate(1.0, 1.0)),
            )
            testScheduler.advanceUntilIdle()
            assertTrue(vm.uiState.value.error)
            vm.onErrorHandled()
            assertFalse(vm.uiState.value.error)
        }

    @Test
    fun `saveGeometry and placeExistingSpace handle IllegalArgumentException and IllegalStateException`() =
        runTest {
            val space = sampleSpace()
            val delegate = FakeGrowingSpaceRepository().apply { insert(space) }
            var exceptionToThrow: RuntimeException = IllegalArgumentException("Invalid geometry bounds")
            val throwingSpaceRepo =
                object : GrowingSpaceRepository by delegate {
                    override suspend fun updateGeometry(
                        id: String,
                        newGeometry: Geometry?,
                        effectiveAt: Long,
                        reason: String?,
                        preserveDimensions: Boolean,
                    ): Unit = throw exceptionToThrow
                }
            val clock = FakeClock()
            val idGen = FakeIdGenerator()
            val gardenRepo = FakeGardenRepository()
            val activeRepo = FakeActiveGardenRepository()
            val tx = FakeTransactionRunner()
            val soRepo = FakeSpatialObjectRepository()
            val piRepo = FakePlantInstanceRepository()
            val areaRepo = FakeAreaRepository()
            val vm =
                GardenMapEditViewModel(
                    updateGrowingSpaceGeometry = UpdateGrowingSpaceGeometry(throwingSpaceRepo, clock),
                    updateSpatialObjectGeometry = UpdateSpatialObjectGeometry(soRepo, clock),
                    updatePlantInstanceLocation = UpdatePlantInstanceLocation(piRepo, clock),
                    createGrowingSpace = CreateGrowingSpace(throwingSpaceRepo, idGen, clock),
                    createGarden = CreateGarden(gardenRepo, idGen, clock),
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, activeRepo),
                    setActiveGarden = SetActiveGarden(activeRepo),
                    archiveGrowingSpace = ArchiveGrowingSpace(throwingSpaceRepo, clock),
                    archiveSpatialObject = ArchiveSpatialObject(soRepo, clock),
                    archivePlantInstance = ArchivePlantInstance(piRepo, clock),
                    restoreGrowingSpace = RestoreGrowingSpace(throwingSpaceRepo, clock),
                    restoreSpatialObject = RestoreSpatialObject(soRepo, clock),
                    restorePlantInstance = RestorePlantInstance(piRepo, clock),
                    undoGrowingSpaceGeometry =
                        UndoGrowingSpaceGeometry(throwingSpaceRepo, FakeGrowingSpaceHistoryRepository(), tx, clock),
                    undoSpatialObjectGeometry =
                        UndoSpatialObjectGeometry(soRepo, FakeSpatialObjectHistoryRepository(), tx, clock),
                    createArea = CreateArea(areaRepo, idGen, clock),
                    updateArea = UpdateArea(areaRepo, clock),
                    archiveArea = ArchiveArea(areaRepo, clock),
                    restoreArea = RestoreArea(areaRepo, clock),
                    growingSpaceRepository = throwingSpaceRepo,
                    updateGrowingSpaceFields = UpdateGrowingSpaceFields(throwingSpaceRepo, clock),
                    areaRepository = areaRepo,
                    transactionRunner = tx,
                    plantInstanceRepository = piRepo,
                    spatialObjectRepository = soRepo,
                )

            val newGeom = MapEditorGeometryOps.rectangle(0.0, 0.0, 2.0, 2.0)
            vm.saveGeometry(shapeFromGrowingSpace(space), newGeom)
            testScheduler.advanceUntilIdle()
            assertTrue(vm.uiState.value.error)
            assertFalse(vm.uiState.value.isSaving)

            vm.onErrorHandled()
            exceptionToThrow = IllegalStateException("Space state corrupted")
            vm.placeExistingSpace(space.id, newGeom)
            testScheduler.advanceUntilIdle()
            assertTrue(vm.uiState.value.error)
            assertFalse(vm.uiState.value.isSaving)
        }

    @Test
    fun `saveGeometry on plant preserves spatialObjectId during move and overlap disambiguation`() =
        runTest {
            val piRepo = FakePlantInstanceRepository()
            val bed1 = sampleSpace(id = "gs_1", name = "Bed 1", geometry = MapEditorGeometryOps.rectangle(0.0, 0.0, 4.0, 4.0))
            val bed2 = sampleSpace(id = "gs_2", name = "Bed 2", geometry = MapEditorGeometryOps.rectangle(2.0, 0.0, 6.0, 4.0))
            val initialGeom = Geometry.Point(Coordinate(10.0, 10.0))
            val instance =
                samplePlantInstance(id = "pi_trellis", growingSpaceId = null, geometry = initialGeom)
                    .copy(spatialObjectId = "so_trellis")
            piRepo.insert(instance)
            val (vm, _, _) = newViewModel(piRepo = piRepo)

            val overlapGeom = Geometry.Point(Coordinate(3.0, 2.0))
            val shape =
                MapShape(
                    id = instance.id,
                    kind =
                        MapShapeKind.Plant(
                            plantName = "Tomato",
                            isPlanned = false,
                            growingSpaceId = null,
                            spatialObjectId = "so_trellis",
                        ),
                    geometry = initialGeom,
                )
            val trellis =
                sampleObject().copy(
                    id = "so_trellis",
                    objectType = InfrastructureType.TRELLIS,
                    geometry = Geometry.Point(Coordinate(3.0, 2.0)),
                    name = "Trellis",
                )
            vm.saveGeometry(shape, overlapGeom, growingSpaces = listOf(bed1, bed2), spatialObjects = listOf(trellis))
            testScheduler.advanceUntilIdle()
            assertEquals(
                "so_trellis",
                vm.uiState.value.pendingPlantSpaceChoice
                    ?.spatialObjectId,
            )

            vm.confirmPlantMoveSpace("gs_2")
            testScheduler.advanceUntilIdle()
            val moved = piRepo.snapshot().single()
            assertEquals("gs_2", moved.growingSpaceId)
            assertEquals("so_trellis", moved.spatialObjectId)
        }

    @Test
    fun `createSpaceOnMap persists explicit width times length as areaSquareMetres`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val (vm, gsRepo, _) = newViewModel(gardenRepo = gardenRepo)
            val geom = MapEditorGeometryOps.rectangle(0.0, 0.0, 1.0, 1.0)

            vm.createSpaceOnMap(
                gardenId = "g_1",
                name = "Long Bed",
                spaceType = GrowingSpaceType.RAISED_BED,
                geometry = geom,
                widthMetres = 2.5,
                lengthMetres = 4.0,
            )
            testScheduler.advanceUntilIdle()

            val created = gsRepo.snapshot().single()
            assertEquals(10.0, created.areaSquareMetres ?: 0.0, 1e-9)
        }

    @Test
    fun `autoPlaceUnplacedSpaces uses circlePolygon for diameter-only spaces and ignores area shapes`() =
        runTest {
            val area = sampleArea(id = "area_zone", geometry = MapEditorGeometryOps.rectangle(0.0, 0.0, 20.0, 20.0))
            val roundPot =
                sampleSpace(id = "gs_pot", name = "Barrel", geometry = null)
                    .copy(diameterMetres = 1.2)
            val (vm, gsRepo, _) = newViewModel()
            gsRepo.insert(roundPot)

            vm.autoPlaceUnplacedSpaces(
                unplacedSpaces = listOf(roundPot),
                existingShapes = listOf(shapeFromArea(area)),
            )
            testScheduler.advanceUntilIdle()

            val placedGeom = gsRepo.snapshot().single().geometry as Geometry.Polygon
            assertTrue(placedGeom.ring.size > 5)
            val box = MapEditorGeometryOps.boundingBoxOf(placedGeom)!!
            // Area shape should be ignored, so the pot starts near origin inside the area
            assertEquals(0.0, box.minX, 0.05)
            assertEquals(0.0, box.minY, 0.05)
            assertEquals(1.2, box.width, 0.05)
            assertEquals(1.2, box.height, 0.05)
        }

    @Test
    fun `createSpaceOnMap sets pendingEnterMoveSpaceId and consumePendingMoveMode clears it`() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val (vm, gsRepo, _) = newViewModel(gardenRepo = gardenRepo)
            val geom = MapEditorGeometryOps.rectangle(0.0, 0.0, 2.0, 1.0)

            vm.createSpaceOnMap(
                gardenId = "g_1",
                name = "New Bed",
                spaceType = GrowingSpaceType.RAISED_BED,
                geometry = geom,
                widthMetres = 2.0,
                lengthMetres = 1.0,
            )
            testScheduler.advanceUntilIdle()

            val createdId = gsRepo.snapshot().single().id
            assertEquals(createdId, vm.uiState.value.selectedShapeId)
            assertEquals(createdId, vm.uiState.value.pendingEnterMoveSpaceId)

            vm.consumePendingMoveMode()
            assertNull(vm.uiState.value.pendingEnterMoveSpaceId)
        }

    @Test
    fun `focusCreatedSpaceInMoveMode selects space and marks pending Move mode`() =
        runTest {
            val (vm, _, _) = newViewModel()
            vm.focusCreatedSpaceInMoveMode("gs_created_99")
            assertEquals("gs_created_99", vm.uiState.value.selectedShapeId)
            assertEquals("gs_created_99", vm.uiState.value.pendingEnterMoveSpaceId)
        }

    @Test
    fun `saveGeometry with preserveDimensions true preserves stored dimensions when rotating bed`() =
        runTest {
            val rect = MapEditorGeometryOps.rectangle(0.0, 0.0, 2.0, 1.0)
            val space =
                sampleSpace(id = "gs_rot", name = "Rot Bed", geometry = rect).copy(
                    widthMetres = 2.0,
                    lengthMetres = 1.0,
                    heightMetres = 0.5,
                    areaSquareMetres = 2.0,
                    volumeCubicMetres = 1.0,
                )
            val (vm, gsRepo, _) = newViewModel()
            gsRepo.insert(space)

            val rotated = MapEditorGeometryOps.rotateByDegrees(rect, 45.0)
            vm.saveGeometry(shapeFromGrowingSpace(space), rotated, preserveDimensions = true)
            testScheduler.advanceUntilIdle()

            val updated = gsRepo.snapshot().single()
            assertEquals(rotated, updated.geometry)
            assertEquals(2.0, updated.widthMetres ?: 0.0, 1e-9)
            assertEquals(1.0, updated.lengthMetres ?: 0.0, 1e-9)
            assertEquals(2.0, updated.areaSquareMetres ?: 0.0, 1e-9)
            assertEquals(1.0, updated.volumeCubicMetres ?: 0.0, 1e-9)
        }

    @Test
    fun `saveGeometry, placeExistingSpace, and autoPlaceUnplacedGeometries use transactionRunner for geometry and area sync`() =
        runTest {
            val countingTx =
                object : com.mytuin.gardenplanner.domain.database.TransactionRunner {
                    var txCount = 0

                    override suspend fun <T> runInTransaction(block: suspend () -> T): T {
                        txCount++
                        return block()
                    }
                }
            val space1 = sampleSpace(id = "gs_1", name = "Bed 1", geometry = MapEditorGeometryOps.rectangle(0.0, 0.0, 1.0, 1.0))
            val space2 = sampleSpace(id = "gs_2", name = "Bed 2", geometry = null)
            val space3 = sampleSpace(id = "gs_3", name = "Bed 3", geometry = null)
            val (vm, gsRepo, _) = newViewModel(tx = countingTx)
            gsRepo.insert(space1)
            gsRepo.insert(space2)
            gsRepo.insert(space3)

            vm.saveGeometry(shapeFromGrowingSpace(space1), MapEditorGeometryOps.rectangle(1.0, 1.0, 2.0, 2.0))
            testScheduler.advanceUntilIdle()
            assertEquals(1, countingTx.txCount)

            vm.placeExistingSpace(space2.id, MapEditorGeometryOps.rectangle(3.0, 0.0, 4.0, 1.0))
            testScheduler.advanceUntilIdle()
            assertEquals(2, countingTx.txCount)

            vm.autoPlaceUnplacedGeometries(listOf(space3), emptyList())
            testScheduler.advanceUntilIdle()
            assertEquals(3, countingTx.txCount)
        }

    @Test
    fun `undoLastEdit on detached plant clears lastDetachedPlant notice`() =
        runTest {
            val bed = sampleSpace(id = "gs_1", geometry = MapEditorGeometryOps.rectangle(0.0, 0.0, 2.0, 2.0))
            val initialGeom = Geometry.Point(Coordinate(1.0, 1.0))
            val movedOutside = Geometry.Point(Coordinate(10.0, 10.0))
            val piRepo =
                FakePlantInstanceRepository().apply {
                    insert(samplePlantInstance(id = "pi_1", growingSpaceId = bed.id, geometry = initialGeom))
                }
            val (vm, _, _) = newViewModel(piRepo = piRepo)

            val shape =
                MapShape(
                    id = "pi_1",
                    kind = MapShapeKind.Plant("Basil", isPlanned = false, growingSpaceId = bed.id),
                    geometry = initialGeom,
                )
            vm.saveGeometry(shape, movedOutside, growingSpaces = listOf(bed))
            testScheduler.advanceUntilIdle()
            assertNotNull(vm.uiState.value.lastDetachedPlant)

            val detachedShape =
                MapShape(
                    id = "pi_1",
                    kind = MapShapeKind.Plant("Basil", isPlanned = false, growingSpaceId = null),
                    geometry = movedOutside,
                )
            vm.undoLastEdit(detachedShape)
            testScheduler.advanceUntilIdle()
            assertNull(vm.uiState.value.lastDetachedPlant)
            assertEquals(bed.id, piRepo.snapshot().single().growingSpaceId)
        }

    @Test
    fun `archiveSelected, undoArchive, and undoLastEdit recover from runtime exceptions`() =
        runTest {
            val obj = sampleObject().copy(id = "so_1")
            val delegate = FakeSpatialObjectRepository().apply { insert(obj) }
            val throwingObjRepo =
                object : com.mytuin.gardenplanner.domain.repository.SpatialObjectRepository by delegate {
                    override suspend fun archive(
                        id: String,
                        archivedAt: Long,
                    ) = throw IllegalArgumentException("bad archive")

                    override suspend fun restore(
                        id: String,
                        restoredAt: Long,
                    ) = error("bad restore")
                }
            val soHistory =
                FakeSpatialObjectHistoryRepository().apply {
                    seed(
                        listOf(
                            SpatialObjectHistory(
                                id = "h1",
                                spatialObjectId = obj.id,
                                geometry = obj.geometry,
                                validFrom = 0L,
                                validTo = 10L,
                                recordedAt = 10L,
                                reason = "init",
                            ),
                        ),
                    )
                }
            val brokenSoHistory =
                object : com.mytuin.gardenplanner.domain.repository.SpatialObjectHistoryRepository by soHistory {
                    override suspend fun deleteById(id: String) = error("delete failed")
                }
            val clock = FakeClock()
            val tx = FakeTransactionRunner()
            val idGen = FakeIdGenerator()
            val gsRepo = FakeGrowingSpaceRepository()
            val piRepo = FakePlantInstanceRepository()
            val areaRepo = FakeAreaRepository()
            val gardenRepo = FakeGardenRepository()
            val vm =
                GardenMapEditViewModel(
                    updateGrowingSpaceGeometry = UpdateGrowingSpaceGeometry(gsRepo, clock),
                    updateSpatialObjectGeometry = UpdateSpatialObjectGeometry(throwingObjRepo, clock),
                    updatePlantInstanceLocation = UpdatePlantInstanceLocation(piRepo, clock),
                    createGrowingSpace = CreateGrowingSpace(gsRepo, idGen, clock),
                    createGarden = CreateGarden(gardenRepo, idGen, clock),
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    setActiveGarden = SetActiveGarden(FakeActiveGardenRepository()),
                    archiveGrowingSpace = ArchiveGrowingSpace(gsRepo, clock),
                    archiveSpatialObject = ArchiveSpatialObject(throwingObjRepo, clock),
                    archivePlantInstance = ArchivePlantInstance(piRepo, clock),
                    restoreGrowingSpace = RestoreGrowingSpace(gsRepo, clock),
                    restoreSpatialObject = RestoreSpatialObject(throwingObjRepo, clock),
                    restorePlantInstance = RestorePlantInstance(piRepo, clock),
                    undoGrowingSpaceGeometry = UndoGrowingSpaceGeometry(gsRepo, FakeGrowingSpaceHistoryRepository(), tx, clock),
                    undoSpatialObjectGeometry = UndoSpatialObjectGeometry(throwingObjRepo, brokenSoHistory, tx, clock),
                    createArea = CreateArea(areaRepo, idGen, clock),
                    updateArea = UpdateArea(areaRepo, clock),
                    archiveArea = ArchiveArea(areaRepo, clock),
                    restoreArea = RestoreArea(areaRepo, clock),
                    growingSpaceRepository = gsRepo,
                    updateGrowingSpaceFields = UpdateGrowingSpaceFields(gsRepo, clock),
                    areaRepository = areaRepo,
                    transactionRunner = tx,
                    plantInstanceRepository = piRepo,
                    spatialObjectRepository = throwingObjRepo,
                )

            val shape = shapeFromSpatialObject(obj)
            vm.archiveSelected(shape)
            testScheduler.advanceUntilIdle()
            assertTrue(vm.uiState.value.error)
            assertFalse(vm.uiState.value.isSaving)

            vm.onErrorHandled()
            vm.undoArchive(ArchivedMapShapeNotice(obj.id, "Path", shape.kind, 1L))
            testScheduler.advanceUntilIdle()
            assertTrue(vm.uiState.value.error)
            assertFalse(vm.uiState.value.isSaving)

            vm.onErrorHandled()
            vm.undoLastEdit(shape)
            testScheduler.advanceUntilIdle()
            assertTrue(vm.uiState.value.error)
            assertFalse(vm.uiState.value.isSaving)
        }

    @Test
    fun `area undo history is bounded to 20 entries and createSpaceOnMap uses defaultGardenName`() =
        runTest {
            val areaRepo = FakeAreaRepository()
            val gardenRepo = FakeGardenRepository()
            val area = sampleArea(id = "a_1")
            areaRepo.insert(area)
            val (vm, _, _) = newViewModel(areaRepo = areaRepo, gardenRepo = gardenRepo)

            repeat(25) { idx ->
                val curr = areaRepo.snapshot().single().geometry!!
                val next = MapEditorGeometryOps.rectangle(idx.toDouble(), 0.0, idx + 2.0, 2.0)
                vm.saveGeometry(shapeFromArea(area.copy(geometry = curr)), next)
                testScheduler.advanceUntilIdle()
            }

            var undoSteps = 0
            while (true) {
                val before = areaRepo.snapshot().single().geometry
                vm.undoLastEdit(shapeFromArea(area.copy(geometry = before)))
                testScheduler.advanceUntilIdle()
                val after = areaRepo.snapshot().single().geometry
                if (after == before) break
                undoSteps++
            }
            assertEquals(20, undoSteps)

            vm.createSpaceOnMap(
                gardenId = null,
                name = "Bed A",
                spaceType = GrowingSpaceType.RAISED_BED,
                geometry = MapEditorGeometryOps.rectangle(0.0, 0.0, 2.0, 1.0),
                defaultGardenName = "My Tuin",
            )
            testScheduler.advanceUntilIdle()
            assertEquals("My Tuin", gardenRepo.snapshot().single().name)
        }

    @Test
    fun `rigid bed move translates linked plants and undo restores them`() =
        runTest {
            val gsRepo = FakeGrowingSpaceRepository()
            val piRepo = FakePlantInstanceRepository()
            val oldBedGeom = MapEditorGeometryOps.rectangle(0.0, 0.0, 2.0, 2.0)
            val bed = sampleGrowingSpace("gs_move", oldBedGeom)
            val gsHistory =
                FakeGrowingSpaceHistoryRepository().apply {
                    seed(
                        listOf(
                            GrowingSpaceHistory(
                                id = "h_move_1",
                                growingSpaceId = bed.id,
                                geometry = oldBedGeom,
                                lengthMetres = bed.lengthMetres,
                                widthMetres = bed.widthMetres,
                                heightMetres = bed.heightMetres,
                                diameterMetres = bed.diameterMetres,
                                areaSquareMetres = bed.areaSquareMetres,
                                volumeCubicMetres = bed.volumeCubicMetres,
                                validFrom = 0L,
                                validTo = 100L,
                                recordedAt = 100L,
                                reason = "move",
                            ),
                        ),
                    )
                }
            val (vm, _, _) = newViewModel(gsRepo = gsRepo, piRepo = piRepo, gsHistory = gsHistory)
            gsRepo.insert(bed)
            piRepo.insert(samplePlantInstance("pi_1", growingSpaceId = "gs_move", geometry = Geometry.Point(Coordinate(1.0, 1.0))))

            val movedBedGeom = MapEditorGeometryOps.rectangle(5.0, 3.0, 7.0, 5.0)
            vm.saveGeometry(shapeFromGrowingSpace(bed), movedBedGeom, preserveDimensions = true)
            testScheduler.advanceUntilIdle()

            val movedPlant = piRepo.getPlantInstance("pi_1")?.geometry as Geometry.Point
            assertEquals(6.0, movedPlant.at.x, 1e-6)
            assertEquals(4.0, movedPlant.at.y, 1e-6)

            vm.undoLastEdit(shapeFromGrowingSpace(bed.copy(geometry = movedBedGeom)))
            testScheduler.advanceUntilIdle()
            val restoredPlant = piRepo.getPlantInstance("pi_1")?.geometry as Geometry.Point
            assertEquals(1.0, restoredPlant.at.x, 1e-6)
            assertEquals(1.0, restoredPlant.at.y, 1e-6)
        }

    @Test
    fun `resizing bed emits plantsOutsideSpaceNotice when linked plant falls outside`() =
        runTest {
            val gsRepo = FakeGrowingSpaceRepository()
            val piRepo = FakePlantInstanceRepository()
            val (vm, _, _) = newViewModel(gsRepo = gsRepo, piRepo = piRepo)
            val oldBedGeom = MapEditorGeometryOps.rectangle(0.0, 0.0, 4.0, 4.0)
            val bed = sampleGrowingSpace("gs_resize", oldBedGeom)
            gsRepo.insert(bed)
            piRepo.insert(samplePlantInstance("pi_out", growingSpaceId = "gs_resize", geometry = Geometry.Point(Coordinate(3.5, 3.5))))

            val smallerGeom = MapEditorGeometryOps.rectangle(0.0, 0.0, 1.0, 1.0)
            vm.saveGeometry(shapeFromGrowingSpace(bed), smallerGeom, preserveDimensions = false)
            testScheduler.advanceUntilIdle()

            val notice = vm.uiState.value.plantsOutsideSpaceNotice
            assertEquals("gs_resize", notice?.spaceId)
            assertEquals(1, notice?.outsideCount)
        }

    @Test
    fun `dragging plant far from spatial object clears spatialObjectId while nearby drag preserves it`() =
        runTest {
            val soRepo = FakeSpatialObjectRepository()
            val piRepo = FakePlantInstanceRepository()
            val (vm, _, _) = newViewModel(soRepo = soRepo, piRepo = piRepo)
            val trellis = sampleSpatialObject("so_trellis", Geometry.Point(Coordinate(1.0, 1.0)))
            soRepo.insert(trellis)
            val plant =
                samplePlantInstance(
                    id = "pi_climb",
                    growingSpaceId = null,
                    geometry = Geometry.Point(Coordinate(1.1, 1.0)),
                ).copy(spatialObjectId = "so_trellis")
            piRepo.insert(plant)
            val shape =
                MapShape(
                    id = "pi_climb",
                    kind = MapShapeKind.Plant(plantName = "Pea", isPlanned = false, spatialObjectId = "so_trellis"),
                    geometry = plant.geometry!!,
                )

            vm.saveGeometry(shape, Geometry.Point(Coordinate(1.4, 1.0)), spatialObjects = listOf(trellis))
            testScheduler.advanceUntilIdle()
            assertEquals("so_trellis", piRepo.getPlantInstance("pi_climb")?.spatialObjectId)

            vm.saveGeometry(shape, Geometry.Point(Coordinate(5.0, 5.0)), spatialObjects = listOf(trellis))
            testScheduler.advanceUntilIdle()
            assertNull(piRepo.getPlantInstance("pi_climb")?.spatialObjectId)
        }

    @Test
    fun `onGardenChanged clears selection notices and undo availability`() =
        runTest {
            val areaRepo = FakeAreaRepository()
            val (vm, _, _) = newViewModel(areaRepo = areaRepo)
            val area = sampleArea(id = "area_1", geometry = MapEditorGeometryOps.rectangle(0.0, 0.0, 2.0, 2.0))
            areaRepo.insert(area)
            vm.onGardenChanged("g_1")
            vm.selectShape("area_1", MapShapeKind.Area(name = area.name, areaType = area.areaType))
            vm.saveGeometry(shapeFromArea(area), MapEditorGeometryOps.rectangle(1.0, 0.0, 3.0, 2.0))
            testScheduler.advanceUntilIdle()
            assertTrue(vm.uiState.value.canUndoSelected)

            vm.onGardenChanged("g_2")
            testScheduler.advanceUntilIdle()
            assertNull(vm.uiState.value.selectedShapeId)
            assertFalse(vm.uiState.value.canUndoSelected)
        }

    private fun sampleGrowingSpace(
        id: String,
        geometry: Geometry,
    ) = GrowingSpace(
        id = id,
        gardenId = "g_1",
        name = "Bed",
        spaceType = GrowingSpaceType.RAISED_BED,
        status = RecordStatus.ACTIVE,
        geometry = geometry,
        areaId = null,
        description = null,
        lengthMetres = null,
        widthMetres = null,
        heightMetres = null,
        diameterMetres = null,
        areaSquareMetres = null,
        volumeCubicMetres = null,
        notes = null,
        createdAt = 1L,
        updatedAt = 1L,
    )

    private fun sampleSpatialObject(
        id: String,
        geometry: Geometry,
    ) = SpatialObject(
        id = id,
        gardenId = "g_1",
        objectType = InfrastructureType.TRELLIS,
        geometry = geometry,
        status = RecordStatus.ACTIVE,
        name = "Trellis",
        description = null,
        areaId = null,
        notes = null,
        createdAt = 1L,
        updatedAt = 1L,
    )
}
