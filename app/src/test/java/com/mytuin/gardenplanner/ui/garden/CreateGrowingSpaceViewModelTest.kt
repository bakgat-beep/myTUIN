package com.mytuin.gardenplanner.ui.garden

import androidx.lifecycle.SavedStateHandle
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpaceFields
import com.mytuin.gardenplanner.domain.usecases.garden.CreateGarden
import com.mytuin.gardenplanner.domain.usecases.garden.CreateGrowingSpace
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveAreasInGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGardens
import com.mytuin.gardenplanner.domain.usecases.garden.SetActiveGarden
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.testdoubles.FakeActiveGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeAreaRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeDisplayPreferencesRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import com.mytuin.gardenplanner.ui.navigation.Routes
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
class CreateGrowingSpaceViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private val gardenId = "garden_test_0001"
    private lateinit var repository: FakeGrowingSpaceRepository
    private lateinit var viewModel: CreateGrowingSpaceViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = FakeGrowingSpaceRepository()
        val handle = SavedStateHandle(mapOf(Routes.CREATE_GROWING_SPACE_ARG_GARDEN_ID to gardenId))
        val create =
            CreateGrowingSpace(
                repository = repository,
                idGenerator = FakeIdGenerator(nextGrowingSpaceIdValue = "growingspace_new_0001"),
                clock = FakeClock(nowMillisValue = 1_700_000_000_000L),
            )
        val gardenRepo = FakeGardenRepository()
        val activeGardenRepo = FakeActiveGardenRepository()
        val createGarden =
            CreateGarden(
                repository = gardenRepo,
                idGenerator = FakeIdGenerator(nextGardenIdValue = "garden_new_0001"),
                clock = FakeClock(nowMillisValue = 1_700_000_000_000L),
            )
        viewModel =
            CreateGrowingSpaceViewModel(
                savedStateHandle = handle,
                createGrowingSpace = create,
                createGarden = createGarden,
                observeActiveGarden = ObserveActiveGarden(gardenRepo, activeGardenRepo),
                observeGardens = ObserveGardens(gardenRepo),
                setActiveGarden = SetActiveGarden(activeGardenRepo),
                growingSpaceRepository = repository,
                observeAreasInGarden = ObserveAreasInGarden(FakeAreaRepository()),
                displayPreferencesRepository = FakeDisplayPreferencesRepository(),
            )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun initial_state_has_no_errors_and_no_saved_id() {
        val state = viewModel.uiState.value
        assertEquals(false, state.isSaving)
        assertEquals(false, state.saveError)
        assertNull(state.savedSpaceId)
    }

    @Test
    fun save_persists_and_sets_savedSpaceId() =
        runTest(testDispatcher) {
            viewModel.save(sampleFormData())
            advanceUntilIdle()

            assertEquals(1, repository.snapshot().size)
            assertEquals("growingspace_new_0001", viewModel.uiState.value.savedSpaceId)
            assertEquals(false, viewModel.uiState.value.isSaving)
            assertEquals(false, viewModel.uiState.value.saveError)
        }

    @Test
    fun save_with_geometry_Replace_creates_space_with_polygon() =
        runTest(testDispatcher) {
            viewModel.save(
                sampleFormData().copy(
                    geometryEdit =
                        GeometryEdit.Replace(
                            com.mytuin.gardenplanner.domain.model.garden.Geometry.Polygon(
                                listOf(
                                    com.mytuin.gardenplanner.domain.model.garden
                                        .Coordinate(0.0, 0.0),
                                    com.mytuin.gardenplanner.domain.model.garden
                                        .Coordinate(1.0, 0.0),
                                    com.mytuin.gardenplanner.domain.model.garden
                                        .Coordinate(1.0, 1.0),
                                    com.mytuin.gardenplanner.domain.model.garden
                                        .Coordinate(0.0, 0.0),
                                ),
                            ),
                        ),
                ),
            )
            advanceUntilIdle()

            val space = repository.snapshot().single()
            assertEquals(
                com.mytuin.gardenplanner.domain.model.garden.Geometry.Polygon(
                    listOf(
                        com.mytuin.gardenplanner.domain.model.garden
                            .Coordinate(0.0, 0.0),
                        com.mytuin.gardenplanner.domain.model.garden
                            .Coordinate(1.0, 0.0),
                        com.mytuin.gardenplanner.domain.model.garden
                            .Coordinate(1.0, 1.0),
                        com.mytuin.gardenplanner.domain.model.garden
                            .Coordinate(0.0, 0.0),
                    ),
                ),
                space.geometry,
            )
        }

    @Test
    fun save_with_geometry_Unchanged_creates_space_with_null_geometry() =
        runTest(testDispatcher) {
            viewModel.save(sampleFormData())
            advanceUntilIdle()

            val space = repository.snapshot().single()
            assertNull(space.geometry)
        }

    @Test
    fun onSavedHandled_clears_savedSpaceId() =
        runTest(testDispatcher) {
            viewModel.save(sampleFormData())
            advanceUntilIdle()
            assertEquals("growingspace_new_0001", viewModel.uiState.value.savedSpaceId)

            viewModel.onSavedHandled()
            assertNull(viewModel.uiState.value.savedSpaceId)
        }

    @Test
    fun save_with_active_gardenId_auto_creates_garden_when_empty() =
        runTest(testDispatcher) {
            val localSpaceRepo = FakeGrowingSpaceRepository()
            val localGardenRepo = FakeGardenRepository()
            val localActiveRepo = FakeActiveGardenRepository()
            val clock = FakeClock(nowMillisValue = 1_700_000_000_000L)
            val idGen = FakeIdGenerator(nextGardenIdValue = "garden_auto_1", nextGrowingSpaceIdValue = "space_auto_1")
            val vm =
                CreateGrowingSpaceViewModel(
                    savedStateHandle = SavedStateHandle(mapOf(Routes.CREATE_GROWING_SPACE_ARG_GARDEN_ID to "active")),
                    createGrowingSpace = CreateGrowingSpace(localSpaceRepo, idGen, clock),
                    createGarden = CreateGarden(localGardenRepo, idGen, clock),
                    observeActiveGarden = ObserveActiveGarden(localGardenRepo, localActiveRepo),
                    observeGardens = ObserveGardens(localGardenRepo),
                    setActiveGarden = SetActiveGarden(localActiveRepo),
                    growingSpaceRepository = localSpaceRepo,
                    observeAreasInGarden = ObserveAreasInGarden(FakeAreaRepository()),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                )

            advanceUntilIdle()
            assertEquals(0, localGardenRepo.snapshot().size)

            vm.save(sampleFormData(), defaultGardenName = "My Garden")
            advanceUntilIdle()

            assertEquals("space_auto_1", vm.uiState.value.savedSpaceId)
            assertEquals("garden_auto_1", localSpaceRepo.snapshot().single().gardenId)
            assertEquals(1, localGardenRepo.snapshot().size)
        }

    @Test
    fun save_without_gardenId_resolves_existing_active_garden() =
        runTest(testDispatcher) {
            val localSpaceRepo = FakeGrowingSpaceRepository()
            val localGardenRepo = FakeGardenRepository()
            val localActiveRepo = FakeActiveGardenRepository()
            val clock = FakeClock(nowMillisValue = 1_700_000_000_000L)
            val idGen = FakeIdGenerator(nextGardenIdValue = "garden_existing_1", nextGrowingSpaceIdValue = "space_2")
            val createGarden = CreateGarden(localGardenRepo, idGen, clock)
            createGarden(
                com.mytuin.gardenplanner.domain.model.garden
                    .NewGarden(name = "Existing Garden"),
            )

            val vm =
                CreateGrowingSpaceViewModel(
                    savedStateHandle = SavedStateHandle(),
                    createGrowingSpace = CreateGrowingSpace(localSpaceRepo, idGen, clock),
                    createGarden = createGarden,
                    observeActiveGarden = ObserveActiveGarden(localGardenRepo, localActiveRepo),
                    observeGardens = ObserveGardens(localGardenRepo),
                    setActiveGarden = SetActiveGarden(localActiveRepo),
                    growingSpaceRepository = localSpaceRepo,
                    observeAreasInGarden = ObserveAreasInGarden(FakeAreaRepository()),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                )

            advanceUntilIdle()
            vm.save(sampleFormData())
            advanceUntilIdle()

            assertEquals("space_2", vm.uiState.value.savedSpaceId)
            assertEquals("garden_existing_1", localSpaceRepo.snapshot().single().gardenId)
        }

    @Test
    fun save_with_autoPlaceOnMap_assigns_non_overlapping_polygons() =
        runTest(testDispatcher) {
            viewModel.save(sampleFormData(), autoPlaceOnMap = true)
            advanceUntilIdle()
            viewModel.onSavedHandled()
            viewModel.save(sampleFormData(), autoPlaceOnMap = true)
            advanceUntilIdle()

            val spaces = repository.snapshot()
            assertEquals(2, spaces.size)
            val geom1 = requireNotNull(spaces[0].geometry)
            val geom2 = requireNotNull(spaces[1].geometry)
            val box1 = requireNotNull(MapEditorGeometryOps.boundingBoxOf(geom1))
            val box2 = requireNotNull(MapEditorGeometryOps.boundingBoxOf(geom2))
            val separated =
                box1.maxX <= box2.minX ||
                    box2.maxX <= box1.minX ||
                    box1.maxY <= box2.minY ||
                    box2.maxY <= box1.minY
            assertTrue(separated)
        }

    private fun sampleFormData(): GrowingSpaceFormData =
        GrowingSpaceFormData(
            fields =
                GrowingSpaceFields(
                    name = "Bed 1",
                    spaceType = GrowingSpaceType.RAISED_BED,
                    description = null,
                    lengthMetres = null,
                    widthMetres = null,
                    heightMetres = null,
                    diameterMetres = null,
                    areaSquareMetres = null,
                    volumeCubicMetres = null,
                    notes = null,
                ),
            geometryEdit = GeometryEdit.Unchanged,
        )
}
