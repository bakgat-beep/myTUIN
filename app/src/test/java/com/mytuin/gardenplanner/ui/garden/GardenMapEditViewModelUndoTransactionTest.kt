package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.database.TransactionRunner
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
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
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GardenMapEditViewModelUndoTransactionTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun rect(
        x: Double,
        y: Double,
    ) = Geometry.Polygon(
        listOf(
            Coordinate(x, y),
            Coordinate(x + 2.0, y),
            Coordinate(x + 2.0, y + 1.0),
            Coordinate(x, y + 1.0),
            Coordinate(x, y),
        ),
    )

    @Test
    fun failed_transaction_does_not_corrupt_in_memory_undo_stack() =
        runTest(dispatcher) {
            var shouldFailTx = false
            val toggleTx =
                object : TransactionRunner {
                    override suspend fun <T> runInTransaction(block: suspend () -> T): T {
                        if (shouldFailTx) throw IllegalStateException("Simulated rollback")
                        return block()
                    }
                }
            val gsRepo = FakeGrowingSpaceRepository()
            val soRepo = FakeSpatialObjectRepository()
            val piRepo = FakePlantInstanceRepository()
            val areaRepo = FakeAreaRepository()
            val gardenRepo = FakeGardenRepository()
            val gsHistory = FakeGrowingSpaceHistoryRepository()
            val soHistory = FakeSpatialObjectHistoryRepository()
            val idGen = FakeIdGenerator()
            val clock = FakeClock()
            val activeRepo = FakeActiveGardenRepository()
            val space =
                GrowingSpace(
                    id = "gs_1",
                    gardenId = "g_1",
                    name = "Bed 1",
                    spaceType = GrowingSpaceType.RAISED_BED,
                    status = RecordStatus.ACTIVE,
                    geometry = rect(0.0, 0.0),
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
            gsRepo.insert(space)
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
                    undoGrowingSpaceGeometry = UndoGrowingSpaceGeometry(gsRepo, gsHistory, toggleTx, clock),
                    undoSpatialObjectGeometry = UndoSpatialObjectGeometry(soRepo, soHistory, toggleTx, clock),
                    createArea = CreateArea(areaRepo, idGen, clock),
                    updateArea = UpdateArea(areaRepo, clock),
                    archiveArea = ArchiveArea(areaRepo, clock),
                    restoreArea = RestoreArea(areaRepo, clock),
                    growingSpaceRepository = gsRepo,
                    updateGrowingSpaceFields = UpdateGrowingSpaceFields(gsRepo, clock),
                    areaRepository = areaRepo,
                    transactionRunner = toggleTx,
                    plantInstanceRepository = piRepo,
                    spatialObjectRepository = soRepo,
                )

            val shape =
                MapShape(
                    id = "gs_1",
                    geometry = rect(0.0, 0.0),
                    kind = MapShapeKind.GrowingSpace(type = GrowingSpaceType.RAISED_BED, name = "Bed 1"),
                )

            vm.selectShape("gs_1")
            // First commit succeeds and pushes an undo entry.
            vm.saveGeometry(shape, rect(1.0, 0.0), listOf(space), preserveDimensions = true)
            advanceUntilIdle()
            assertFalse(vm.uiState.value.error)

            // Failing save must not corrupt undo or report success.
            shouldFailTx = true
            vm.saveGeometry(shape.copy(geometry = rect(1.0, 0.0)), rect(5.0, 0.0), listOf(space), preserveDimensions = true)
            advanceUntilIdle()
            assertTrue(vm.uiState.value.error)
            assertEquals(rect(1.0, 0.0), gsRepo.getGrowingSpace("gs_1")?.geometry)

            // Undo must still fail cleanly if tx throws, leaving state intact.
            vm.undoLastEdit(shape.copy(geometry = rect(1.0, 0.0)))
            advanceUntilIdle()
            assertTrue(vm.uiState.value.error)
            assertEquals(rect(1.0, 0.0), gsRepo.getGrowingSpace("gs_1")?.geometry)

            // Once tx succeeds again, undo restores original geometry.
            shouldFailTx = false
            vm.undoLastEdit(shape.copy(geometry = rect(1.0, 0.0)))
            advanceUntilIdle()
            assertFalse(vm.uiState.value.error)
        }
}
