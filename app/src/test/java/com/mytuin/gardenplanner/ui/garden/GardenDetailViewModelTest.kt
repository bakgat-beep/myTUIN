package com.mytuin.gardenplanner.ui.garden

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.usecases.garden.ActivateGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ArchiveArea
import com.mytuin.gardenplanner.domain.usecases.garden.ArchiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.CreateArea
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveAreasInGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGrowingSpacesInGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveSpatialObjectsInGarden
import com.mytuin.gardenplanner.domain.usecases.garden.RestoreArea
import com.mytuin.gardenplanner.domain.usecases.garden.SetActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.UpdateArea
import com.mytuin.gardenplanner.domain.usecases.garden.UpdateGardenDetails
import com.mytuin.gardenplanner.domain.usecases.garden.UpdateGardenLocation
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.testdoubles.FakeActiveGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeAreaRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeCountryRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import com.mytuin.gardenplanner.testdoubles.FakeSpatialObjectRepository
import com.mytuin.gardenplanner.ui.navigation.Routes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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
class GardenDetailViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private val gardenId = "garden_test_0001"
    private lateinit var repository: FakeGardenRepository
    private lateinit var areaRepo: FakeAreaRepository

    private lateinit var spaceRepo: FakeGrowingSpaceRepository
    private lateinit var objectRepo: FakeSpatialObjectRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = FakeGardenRepository()
        areaRepo = FakeAreaRepository()
        spaceRepo = FakeGrowingSpaceRepository()
        objectRepo = FakeSpatialObjectRepository()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private var activeRepo = FakeActiveGardenRepository()

    private fun buildViewModel(activeGardenRepo: FakeActiveGardenRepository = activeRepo): GardenDetailViewModel {
        val handle = SavedStateHandle(mapOf(Routes.GARDEN_DETAIL_ARG_GARDEN_ID to gardenId))
        val clock = FakeClock(nowMillisValue = 1_700_000_500_000L)
        val update = UpdateGardenLocation(repository, clock)
        return GardenDetailViewModel(
            savedStateHandle = handle,
            observeGarden = ObserveGarden(repository),
            observeActiveGarden = ObserveActiveGarden(repository, activeGardenRepo),
            observeAreasInGarden = ObserveAreasInGarden(areaRepo),
            observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(spaceRepo),
            observeSpatialObjectsInGarden = ObserveSpatialObjectsInGarden(objectRepo),
            setActiveGarden = SetActiveGarden(activeGardenRepo),
            archiveGarden = ArchiveGarden(repository, clock),
            updateGardenLocation = update,
            updateGardenDetails = UpdateGardenDetails(repository, clock),
            activateGardenUseCase = ActivateGarden(repository, clock),
            createAreaUseCase = CreateArea(areaRepo, FakeIdGenerator(), clock),
            updateAreaUseCase = UpdateArea(areaRepo, clock),
            archiveAreaUseCase = ArchiveArea(areaRepo, clock),
            restoreAreaUseCase = RestoreArea(areaRepo, clock),
            countryRepository = FakeCountryRepository(),
        )
    }

    @Test
    fun loads_garden_and_emits_ready_state() =
        runTest(testDispatcher) {
            repository.insert(sampleGarden())
            val vm = buildViewModel()
            advanceUntilIdle()

            val state = vm.uiState.value
            assertEquals(false, state.isLoading)
            assertEquals(false, state.loadError)
            assertEquals("Back Garden", state.garden?.name)
        }

    @Test
    fun null_garden_sets_load_error() =
        runTest(testDispatcher) {
            val vm = buildViewModel()
            advanceUntilIdle()

            assertEquals(false, vm.uiState.value.isLoading)
            assertTrue(vm.uiState.value.loadError)
            assertNull(vm.uiState.value.garden)
        }

    @Test
    fun open_edit_sheet_toggles_state() =
        runTest(testDispatcher) {
            repository.insert(sampleGarden())
            val vm = buildViewModel()
            advanceUntilIdle()

            vm.openEditSheet()
            assertTrue(vm.uiState.value.isEditSheetOpen)

            vm.closeEditSheet()
            assertEquals(false, vm.uiState.value.isEditSheetOpen)
        }

    @Test
    fun save_location_updates_garden_and_emits_saved_event() =
        runTest(testDispatcher) {
            repository.insert(sampleGarden())
            val vm = buildViewModel()
            advanceUntilIdle()

            vm.openEditSheet()
            vm.saveLocation(
                com.mytuin.gardenplanner.domain.model.garden.NewGardenLocation(
                    countryCode = "AU",
                    hemisphere = Hemisphere.SOUTHERN,
                ),
            )
            advanceUntilIdle()

            assertEquals(false, vm.uiState.value.isEditSheetOpen)
            assertEquals(false, vm.uiState.value.isEditSaving)
            assertNotNull(vm.uiState.value.savedEvent)
            // Garden's persisted location updated
            assertEquals("AU", repository.snapshot().single().countryCode)
        }

    @Test
    fun onSavedEventHandled_clears_saved_event() =
        runTest(testDispatcher) {
            repository.insert(sampleGarden())
            val vm = buildViewModel()
            advanceUntilIdle()

            vm.openEditSheet()
            vm.saveLocation(
                com.mytuin.gardenplanner.domain.model.garden
                    .NewGardenLocation(countryCode = "AU"),
            )
            advanceUntilIdle()
            assertNotNull(vm.uiState.value.savedEvent)

            vm.onSavedEventHandled()
            assertNull(vm.uiState.value.savedEvent)
        }

    @Test
    fun undo_restores_prior_location() =
        runTest(testDispatcher) {
            repository.insert(
                sampleGarden().copy(countryCode = "NZ", hemisphere = Hemisphere.SOUTHERN),
            )
            val vm = buildViewModel()
            advanceUntilIdle()

            vm.openEditSheet()
            vm.saveLocation(
                com.mytuin.gardenplanner.domain.model.garden.NewGardenLocation(
                    countryCode = "AU",
                    hemisphere = Hemisphere.SOUTHERN,
                ),
            )
            advanceUntilIdle()
            assertEquals("AU", repository.snapshot().single().countryCode)

            vm.undoLocation()
            advanceUntilIdle()

            assertEquals("NZ", repository.snapshot().single().countryCode)
        }

    @Test
    fun undo_with_explicit_prior_restores_location_after_saved_event_cleared() =
        runTest(testDispatcher) {
            repository.insert(
                sampleGarden().copy(countryCode = "NZ", hemisphere = Hemisphere.SOUTHERN),
            )
            val vm = buildViewModel()
            advanceUntilIdle()

            vm.openEditSheet()
            vm.saveLocation(
                com.mytuin.gardenplanner.domain.model.garden.NewGardenLocation(
                    countryCode = "AU",
                    hemisphere = Hemisphere.SOUTHERN,
                ),
            )
            advanceUntilIdle()
            val prior = requireNotNull(vm.uiState.value.savedEvent).priorLocation
            vm.onSavedEventHandled()
            assertNull(vm.uiState.value.savedEvent)

            vm.undoLocation(prior)
            advanceUntilIdle()

            assertEquals("NZ", repository.snapshot().single().countryCode)
        }

    @Test
    fun failing_area_archive_and_restore_surface_actionError() =
        runTest(testDispatcher) {
            repository.insert(sampleGarden().copy(status = RecordStatus.ACTIVE))
            val vm = buildViewModel()
            advanceUntilIdle()

            vm.archiveArea("missing_area")
            advanceUntilIdle()
            assertEquals(GardenDetailError.AREA_ARCHIVE_FAILED, vm.uiState.value.actionError)

            vm.clearActionError()
            assertNull(vm.uiState.value.actionError)

            vm.restoreArea("missing_area")
            advanceUntilIdle()
            assertEquals(GardenDetailError.AREA_RESTORE_FAILED, vm.uiState.value.actionError)
        }

    @Test
    fun uiState_emits_loading_then_ready_with_turbine() =
        runTest(testDispatcher) {
            repository.insert(sampleGarden())
            val vm = buildViewModel()

            vm.uiState.test {
                val first = awaitItem()
                assertTrue("First state should have isLoading true", first.isLoading)

                advanceUntilIdle()
                val second = awaitItem()
                assertEquals(false, second.isLoading)
                assertEquals("Back Garden", second.garden?.name)

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun setAsActive_updates_activeGarden_and_isActive_flag() =
        runTest(testDispatcher) {
            val otherGarden = sampleGarden().copy(id = "garden_other", name = "Other", status = RecordStatus.ACTIVE)
            repository.insert(otherGarden)
            repository.insert(sampleGarden().copy(status = RecordStatus.ACTIVE))
            val localActiveRepo = FakeActiveGardenRepository("garden_other")
            val vm = buildViewModel(localActiveRepo)
            advanceUntilIdle()

            assertEquals(false, vm.uiState.value.isActiveGarden)
            vm.setAsActive()
            advanceUntilIdle()

            assertEquals(true, vm.uiState.value.isActiveGarden)
            assertEquals(gardenId, localActiveRepo.activeGardenId.first())
        }

    @Test
    fun archive_archives_garden_and_clears_activeGarden_when_it_was_active() =
        runTest(testDispatcher) {
            repository.insert(sampleGarden().copy(status = RecordStatus.ACTIVE))
            val localActiveRepo = FakeActiveGardenRepository(gardenId)
            val vm = buildViewModel(localActiveRepo)
            advanceUntilIdle()

            vm.archive()
            advanceUntilIdle()

            assertEquals(RecordStatus.ARCHIVED, repository.snapshot().single().status)
            assertTrue(vm.uiState.value.isArchived)
            assertNull(localActiveRepo.activeGardenId.first())
        }

    @Test
    fun saveGardenDetails_validates_blank_name_and_updates_garden() =
        runTest(testDispatcher) {
            repository.insert(sampleGarden())
            val vm = buildViewModel()
            advanceUntilIdle()

            vm.openEditDetailsDialog()
            assertTrue(vm.uiState.value.showEditDetailsDialog)

            vm.saveGardenDetails("   ", "ignored")
            advanceUntilIdle()
            assertNotNull(vm.uiState.value.editDetailsError)
            assertTrue(vm.uiState.value.showEditDetailsDialog)

            vm.saveGardenDetails("Updated Yard", "Sunny slope")
            advanceUntilIdle()
            assertEquals(false, vm.uiState.value.showEditDetailsDialog)
            assertNull(vm.uiState.value.editDetailsError)
            assertEquals("Updated Yard", repository.snapshot().single().name)
            assertEquals("Sunny slope", repository.snapshot().single().description)
        }

    @Test
    fun activateGarden_transitions_draft_garden_to_active() =
        runTest(testDispatcher) {
            repository.insert(sampleGarden())
            val vm = buildViewModel()
            advanceUntilIdle()
            assertEquals(
                RecordStatus.DRAFT,
                vm.uiState.value.garden
                    ?.status,
            )

            vm.activateGarden()
            advanceUntilIdle()
            assertEquals(RecordStatus.ACTIVE, repository.snapshot().single().status)
        }

    @Test
    fun create_archive_and_restore_area_updates_areas_list() =
        runTest(testDispatcher) {
            repository.insert(sampleGarden().copy(status = RecordStatus.ACTIVE))
            val vm = buildViewModel()
            advanceUntilIdle()

            vm.openAddAreaDialog()
            assertTrue(vm.uiState.value.showAddAreaDialog)

            vm.createArea("North Zone", AreaType.ZONE, "Herb beds")
            advanceUntilIdle()
            assertEquals(false, vm.uiState.value.showAddAreaDialog)
            assertEquals(1, vm.uiState.value.areas.size)
            val areaId =
                vm.uiState.value.areas
                    .single()
                    .id

            vm.archiveArea(areaId)
            advanceUntilIdle()
            assertTrue(
                vm.uiState.value.areas
                    .isEmpty(),
            )

            vm.restoreArea(areaId)
            advanceUntilIdle()
            assertEquals(1, vm.uiState.value.areas.size)
        }

    @Test
    fun edit_area_updates_fields_and_showArchivedAreas_toggle_surfaces_archived() =
        runTest(testDispatcher) {
            repository.insert(sampleGarden().copy(status = RecordStatus.ACTIVE))
            val vm = buildViewModel()
            advanceUntilIdle()

            vm.createArea("Patio", AreaType.ZONE, "Sunny stone patio")
            advanceUntilIdle()
            val area =
                vm.uiState.value.areas
                    .single()
            spaceRepo.insert(
                GrowingSpace(
                    id = "gs_patio_1",
                    gardenId = gardenId,
                    name = "Herb Pot",
                    spaceType = GrowingSpaceType.POT,
                    status = RecordStatus.ACTIVE,
                    geometry = null,
                    lengthMetres = null,
                    widthMetres = null,
                    heightMetres = null,
                    diameterMetres = null,
                    areaSquareMetres = null,
                    volumeCubicMetres = null,
                    description = null,
                    areaId = area.id,
                    notes = null,
                    createdAt = 1L,
                    updatedAt = 1L,
                ),
            )
            advanceUntilIdle()
            assertEquals(
                1,
                vm.uiState.value.areaChildCounts[area.id]
                    ?.spaceCount,
            )

            vm.openEditAreaDialog(area)
            vm.saveEditedArea(area.id, "Upper Terrace", AreaType.SECTION, "Updated desc")
            advanceUntilIdle()
            assertEquals(
                "Upper Terrace",
                vm.uiState.value.areas
                    .single()
                    .name,
            )
            assertEquals(
                AreaType.SECTION,
                vm.uiState.value.areas
                    .single()
                    .areaType,
            )

            vm.archiveArea(area.id)
            advanceUntilIdle()
            assertTrue(
                vm.uiState.value.areas
                    .isEmpty(),
            )
            assertTrue(vm.uiState.value.hasArchivedAreas)

            vm.toggleShowArchivedAreas()
            advanceUntilIdle()
            assertEquals(1, vm.uiState.value.areas.size)
            assertEquals(
                RecordStatus.ARCHIVED,
                vm.uiState.value.areas
                    .single()
                    .status,
            )
        }

    private fun sampleGarden(): Garden =
        Garden(
            id = gardenId,
            name = "Back Garden",
            description = null,
            countryCode = null,
            region = null,
            locality = null,
            latitude = null,
            longitude = null,
            timezone = null,
            hemisphere = Hemisphere.UNKNOWN,
            status = RecordStatus.DRAFT,
            createdAt = 1_700_000_000_000L,
            updatedAt = 1_700_000_000_000L,
        )
}
