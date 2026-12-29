package com.mytuin.gardenplanner.ui.garden

import androidx.lifecycle.SavedStateHandle
import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.usecases.garden.ArchiveArea
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveArea
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGrowingSpacesInGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveSpatialObjectsInGarden
import com.mytuin.gardenplanner.domain.usecases.garden.RestoreArea
import com.mytuin.gardenplanner.domain.usecases.garden.UpdateArea
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.InfrastructureType
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.testdoubles.FakeActivityRepository
import com.mytuin.gardenplanner.testdoubles.FakeAreaRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeDisplayPreferencesRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeMeasurementRepository
import com.mytuin.gardenplanner.testdoubles.FakeObservationRepository
import com.mytuin.gardenplanner.testdoubles.FakeSpatialObjectRepository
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
class AreaDetailViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private val areaId = "area_1"
    private val gardenId = "garden_1"

    private lateinit var areaRepo: FakeAreaRepository
    private lateinit var spaceRepo: FakeGrowingSpaceRepository
    private lateinit var objectRepo: FakeSpatialObjectRepository
    private lateinit var activityRepo: FakeActivityRepository
    private lateinit var observationRepo: FakeObservationRepository
    private lateinit var measurementRepo: FakeMeasurementRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        areaRepo = FakeAreaRepository()
        spaceRepo = FakeGrowingSpaceRepository()
        objectRepo = FakeSpatialObjectRepository()
        activityRepo = FakeActivityRepository()
        observationRepo = FakeObservationRepository()
        measurementRepo = FakeMeasurementRepository()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun buildViewModel(targetAreaId: String = areaId): AreaDetailViewModel {
        val clock = FakeClock(1_700_000_500_000L)
        return AreaDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf(Routes.AREA_DETAIL_ARG_AREA_ID to targetAreaId)),
            observeArea = ObserveArea(areaRepo),
            observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(spaceRepo),
            observeSpatialObjectsInGarden = ObserveSpatialObjectsInGarden(objectRepo),
            activityRepository = activityRepo,
            observationRepository = observationRepo,
            measurementRepository = measurementRepo,
            displayPreferencesRepository = FakeDisplayPreferencesRepository(),
            gardenRepository = FakeGardenRepository(),
            updateArea = UpdateArea(areaRepo, clock),
            archiveArea = ArchiveArea(areaRepo, clock),
            restoreArea = RestoreArea(areaRepo, clock),
        ).also { it.computeDispatcher = testDispatcher }
    }

    @Test
    fun loads_area_children_dimensions_and_scoped_history() =
        runTest(testDispatcher) {
            areaRepo.insert(
                Area(
                    id = areaId,
                    gardenId = gardenId,
                    name = "Herb Courtyard",
                    areaType = AreaType.ZONE,
                    description = "Sheltered brick corner",
                    geometry = MapEditorGeometryOps.rectangle(0.0, 0.0, 4.0, 3.0),
                    status = RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                ),
            )
            spaceRepo.insert(sampleSpace("gs_in", "Thyme Bed", areaId = areaId))
            spaceRepo.insert(sampleSpace("gs_other", "Orchard Bed", areaId = "other_area"))
            objectRepo.insert(sampleObject("so_in", "Rain Barrel", areaId = areaId))
            objectRepo.insert(sampleObject("so_other", "Gate", areaId = null))
            activityRepo.insert(
                Activity(
                    id = "act_1",
                    gardenId = gardenId,
                    activityType = ActivityType.WATERING,
                    occurredAt = 1_700_000_100_000L,
                    createdAt = 1_700_000_100_000L,
                    areaId = areaId,
                    growingSpaceId = null,
                    spatialObjectId = null,
                    plantInstanceId = null,
                    planId = null,
                    quantity = null,
                    unit = null,
                    detail = ActivityDetail.Watering(method = null),
                    dataOrigin = null,
                    status = RecordStatus.ACTIVE,
                    notes = "Hosed courtyard pots",
                ),
            )
            observationRepo.insert(
                Observation(
                    id = "obs_1",
                    activityId = "act_obs_1",
                    gardenId = gardenId,
                    observedAt = 1_700_000_200_000L,
                    observationType = ObservationType.GENERAL,
                    confidence = Confidence.HIGH,
                    createdAt = 1_700_000_200_000L,
                    areaId = areaId,
                    growingSpaceId = null,
                    spatialObjectId = null,
                    plantInstanceId = null,
                    structuredValues = null,
                    notes = "Warm midday sun",
                ),
            )
            measurementRepo.insert(
                Measurement(
                    id = "meas_1",
                    gardenId = gardenId,
                    property = MeasurementProperty.PH,
                    value = 6.5,
                    unit = QuantityUnit.PH,
                    measuredAt = KnownDate(LocalDate.of(2025, 5, 1)),
                    confidence = Confidence.HIGH,
                    createdAt = 1_700_000_300_000L,
                    areaId = areaId,
                    growingSpaceId = null,
                    spatialObjectId = null,
                    plantInstanceId = null,
                    sourceId = null,
                    notes = null,
                ),
            )

            val vm = buildViewModel()
            advanceUntilIdle()

            val state = vm.uiState.value
            assertEquals(false, state.isLoading)
            assertEquals(false, state.loadError)
            assertEquals("Herb Courtyard", state.area?.name)
            assertEquals(listOf("gs_in"), state.growingSpaces.map { it.id })
            assertEquals(listOf("so_in"), state.spatialObjects.map { it.id })
            assertEquals(3, state.timelineEntries.size)
            assertEquals(4.0, state.boundingWidthMetres ?: 0.0, 0.01)
            assertEquals(3.0, state.boundingLengthMetres ?: 0.0, 0.01)
            assertEquals(12.0, state.areaSquareMetres ?: 0.0, 0.01)
        }

    @Test
    fun missing_area_sets_loadError() =
        runTest(testDispatcher) {
            val vm = buildViewModel("missing_area")
            advanceUntilIdle()
            assertEquals(false, vm.uiState.value.isLoading)
            assertTrue(vm.uiState.value.loadError)
            assertNull(vm.uiState.value.area)
        }

    @Test
    fun saveEdit_validates_blank_name_and_updates_area() =
        runTest(testDispatcher) {
            areaRepo.insert(
                Area(
                    id = areaId,
                    gardenId = gardenId,
                    name = "Patio",
                    areaType = AreaType.ZONE,
                    description = null,
                    geometry = null,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                ),
            )
            val vm = buildViewModel()
            advanceUntilIdle()

            vm.openEditDialog()
            assertTrue(vm.uiState.value.showEditDialog)

            vm.saveEdit("   ", AreaType.SECTION, null)
            advanceUntilIdle()
            assertNotNull(vm.uiState.value.editError)
            assertTrue(vm.uiState.value.showEditDialog)

            vm.saveEdit("Upper Terrace", AreaType.SECTION, "Morning light")
            advanceUntilIdle()
            assertEquals(false, vm.uiState.value.showEditDialog)
            assertNull(vm.uiState.value.editError)
            assertEquals("Upper Terrace", areaRepo.snapshot().single().name)
            assertEquals(AreaType.SECTION, areaRepo.snapshot().single().areaType)
            assertEquals("Morning light", areaRepo.snapshot().single().description)
        }

    @Test
    fun archive_and_restore_toggle_area_status() =
        runTest(testDispatcher) {
            areaRepo.insert(
                Area(
                    id = areaId,
                    gardenId = gardenId,
                    name = "Patio",
                    areaType = AreaType.ZONE,
                    description = null,
                    geometry = null,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                ),
            )
            val vm = buildViewModel()
            advanceUntilIdle()

            vm.archive()
            advanceUntilIdle()
            assertEquals(
                RecordStatus.ARCHIVED,
                vm.uiState.value.area
                    ?.status,
            )

            vm.restore()
            advanceUntilIdle()
            assertEquals(
                RecordStatus.ACTIVE,
                vm.uiState.value.area
                    ?.status,
            )
        }

    private fun sampleSpace(
        id: String,
        name: String,
        areaId: String?,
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
        areaId = areaId,
        notes = null,
        createdAt = 1L,
        updatedAt = 1L,
    )

    private fun sampleObject(
        id: String,
        name: String,
        areaId: String?,
    ) = SpatialObject(
        id = id,
        gardenId = gardenId,
        objectType = InfrastructureType.WATER_SOURCE,
        geometry = Geometry.Point(Coordinate(1.0, 1.0)),
        status = RecordStatus.ACTIVE,
        name = name,
        description = null,
        areaId = areaId,
        notes = null,
        createdAt = 1L,
        updatedAt = 1L,
    )
}
