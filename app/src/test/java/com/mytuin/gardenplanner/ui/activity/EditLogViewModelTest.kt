package com.mytuin.gardenplanner.ui.activity

import com.mytuin.gardenplanner.domain.display.DisplayPreferences
import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.usecases.activity.UpdateActivity
import com.mytuin.gardenplanner.domain.usecases.harvest.UpdateHarvest
import com.mytuin.gardenplanner.domain.usecases.harvest.UpdateHarvestLoss
import com.mytuin.gardenplanner.domain.usecases.measurement.UpdateMeasurement
import com.mytuin.gardenplanner.domain.usecases.observation.UpdateObservation
import com.mytuin.gardenplanner.domain.usecases.source.CreateSource
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.HarvestSizeCategory
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.InterventionType
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.PreservationMethod
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceType
import com.mytuin.gardenplanner.testdoubles.FakeActivityRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeDisplayPreferencesRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestLossRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestRepository
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import com.mytuin.gardenplanner.testdoubles.FakeMeasurementRepository
import com.mytuin.gardenplanner.testdoubles.FakeObservationRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantRepository
import com.mytuin.gardenplanner.testdoubles.FakeSourceRepository
import java.time.Instant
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EditLogViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private val clock = FakeClock(Instant.parse("2026-06-15T10:00:00Z").toEpochMilli())

    private val gardenRepo = FakeGardenRepository()
    private val spaceRepo = FakeGrowingSpaceRepository()
    private val plantInstanceRepo = FakePlantInstanceRepository()
    private val plantRepo = FakePlantRepository()
    private val activityRepo = FakeActivityRepository()
    private val observationRepo = FakeObservationRepository()
    private val harvestRepo = FakeHarvestRepository()
    private val harvestLossRepo = FakeHarvestLossRepository()
    private val measurementRepo = FakeMeasurementRepository()
    private val sourceRepo = FakeSourceRepository()

    @Before
    fun setUp() =
        runTest(testDispatcher) {
            Dispatchers.setMain(testDispatcher)
            gardenRepo.insert(
                Garden(
                    id = "garden-1",
                    name = "Backyard",
                    description = null,
                    countryCode = "NL",
                    region = null,
                    locality = null,
                    latitude = null,
                    longitude = null,
                    timezone = "Europe/Amsterdam",
                    hemisphere = Hemisphere.NORTHERN,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1000L,
                    updatedAt = 1000L,
                ),
            )
            spaceRepo.insert(
                GrowingSpace(
                    id = "space-1",
                    gardenId = "garden-1",
                    name = "Raised Bed A",
                    spaceType = GrowingSpaceType.RAISED_BED,
                    status = RecordStatus.ACTIVE,
                    geometry = null,
                    lengthMetres = 2.0,
                    widthMetres = 1.0,
                    heightMetres = null,
                    diameterMetres = null,
                    areaSquareMetres = 2.0,
                    volumeCubicMetres = null,
                    description = null,
                    areaId = null,
                    notes = null,
                    createdAt = 1000L,
                    updatedAt = 1000L,
                ),
            )
        }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): EditLogViewModel =
        EditLogViewModel(
            updateActivity = UpdateActivity(activityRepo, clock),
            updateObservation = UpdateObservation(observationRepo, clock),
            updateHarvest = UpdateHarvest(harvestRepo, clock),
            updateHarvestLoss = UpdateHarvestLoss(harvestLossRepo, clock),
            updateMeasurement = UpdateMeasurement(measurementRepo, clock),
            growingSpaceRepository = spaceRepo,
            plantInstanceRepository = plantInstanceRepo,
            plantRepository = plantRepo,
            gardenRepository = gardenRepo,
            displayPreferencesRepository = FakeDisplayPreferencesRepository(DisplayPreferences.DEFAULTS),
            sourceRepository = sourceRepo,
            createSource = CreateSource(sourceRepo, FakeIdGenerator(), clock),
        )

    @Test
    fun editing_intervention_activity_tracks_material_change_and_persists_updated_type() =
        runTest(testDispatcher) {
            val initialActivity =
                Activity(
                    id = "act-1",
                    gardenId = "garden-1",
                    activityType = ActivityType.INTERVENTION,
                    occurredAt = Instant.parse("2026-06-10T10:00:00Z").toEpochMilli(),
                    createdAt = 1000L,
                    areaId = null,
                    growingSpaceId = "space-1",
                    spatialObjectId = null,
                    plantInstanceId = null,
                    planId = null,
                    quantity = null,
                    unit = null,
                    detail = ActivityDetail.Intervention(InterventionType.WEED_CONTROL),
                    dataOrigin = null,
                    status = RecordStatus.ACTIVE,
                    notes = "Hand weeded",
                )
            activityRepo.insert(initialActivity)

            val vm = createViewModel()
            vm.initialize(EditableLogRecord.ActivityRecord(initialActivity))
            advanceUntilIdle()

            assertEquals(InterventionType.WEED_CONTROL, vm.uiState.value.interventionType)
            assertFalse(vm.uiState.value.hasMaterialChange)

            vm.setInterventionType(InterventionType.PHYSICAL_PROTECTION)
            assertTrue(vm.uiState.value.hasMaterialChange)
            vm.setCorrectionReason("Added insect mesh")

            var saved = false
            vm.save { saved = true }
            advanceUntilIdle()

            assertTrue(saved)
            val persisted = activityRepo.getActivity("act-1")!!
            assertEquals(
                ActivityDetail.Intervention(InterventionType.PHYSICAL_PROTECTION),
                persisted.detail,
            )
            assertTrue(persisted.notes.orEmpty().contains("Added insect mesh"))
        }

    @Test
    fun editing_harvest_preservation_method_tracks_material_change_and_persists() =
        runTest(testDispatcher) {
            val initialHarvest =
                Harvest(
                    id = "har-1",
                    activityId = "act-har-1",
                    gardenId = "garden-1",
                    date = KnownDate(LocalDate.of(2026, 6, 12)),
                    quantity = 2.0,
                    unit = QuantityUnit.KILOGRAM,
                    createdAt = 1000L,
                    sizeCategory = HarvestSizeCategory.REGULAR,
                    preservationMethod = PreservationMethod.STORING,
                    plantInstanceId = null,
                    growingSpaceId = "space-1",
                    notes = "Picked ripe",
                )
            harvestRepo.insert(initialHarvest)

            val vm = createViewModel()
            vm.initialize(EditableLogRecord.HarvestRecord(initialHarvest))
            advanceUntilIdle()

            assertEquals(PreservationMethod.STORING, vm.uiState.value.preservationMethod)
            assertFalse(vm.uiState.value.hasMaterialChange)

            vm.setPreservationMethod(PreservationMethod.DRYING)
            assertTrue(vm.uiState.value.hasMaterialChange)
            vm.setCorrectionReason("Dried excess")

            var saved = false
            vm.save { saved = true }
            advanceUntilIdle()

            assertTrue(saved)
            val persisted = harvestRepo.getHarvest("har-1")!!
            assertEquals(PreservationMethod.DRYING, persisted.preservationMethod)
            assertTrue(persisted.notes.orEmpty().contains("Dried excess"))
        }

    @Test
    fun editing_measurement_preserves_updates_and_clears_source_citation() =
        runTest(testDispatcher) {
            sourceRepo.insert(
                Source(
                    id = "src_initial",
                    sourceType = SourceType.INSTITUTION,
                    status = SourceStatus.VERIFIED,
                    createdAt = 1000L,
                    title = "Initial Lab",
                    authorOrOrganisation = null,
                    publicationDate = null,
                    accessDate = null,
                    url = null,
                    geographicScope = null,
                    hemisphere = null,
                    context = null,
                    notes = null,
                ),
            )
            sourceRepo.insert(
                Source(
                    id = "src_new",
                    sourceType = SourceType.USER,
                    status = SourceStatus.UNVERIFIED,
                    createdAt = 2000L,
                    title = "Calibrated Meter",
                    authorOrOrganisation = null,
                    publicationDate = null,
                    accessDate = null,
                    url = null,
                    geographicScope = null,
                    hemisphere = null,
                    context = null,
                    notes = null,
                ),
            )
            val initialMeas =
                Measurement(
                    id = "meas-1",
                    gardenId = "garden-1",
                    property = MeasurementProperty.PH,
                    value = 6.3,
                    unit = QuantityUnit.PH,
                    measuredAt = KnownDate(LocalDate.of(2026, 6, 12)),
                    confidence = Confidence.HIGH,
                    createdAt = 1000L,
                    areaId = null,
                    growingSpaceId = "space-1",
                    spatialObjectId = null,
                    plantInstanceId = null,
                    sourceId = "src_initial",
                    notes = "Initial sample",
                )
            measurementRepo.insert(initialMeas)

            val vm = createViewModel()
            vm.initialize(EditableLogRecord.MeasurementRecord(initialMeas))
            advanceUntilIdle()

            // Editing notes alone preserves initial sourceId
            assertEquals("src_initial", vm.uiState.value.selectedSourceId)
            assertFalse(vm.uiState.value.hasMaterialChange)
            vm.setNotes("Updated note")
            var ok = false
            vm.save { ok = true }
            advanceUntilIdle()
            assertTrue(ok)
            assertEquals("src_initial", measurementRepo.getMeasurement("meas-1")!!.sourceId)

            // Updating source triggers hasMaterialChange and persists new sourceId
            val updatedMeas = measurementRepo.getMeasurement("meas-1")!!
            vm.initialize(EditableLogRecord.MeasurementRecord(updatedMeas))
            advanceUntilIdle()
            vm.selectMeasurementSource("src_new")
            assertTrue(vm.uiState.value.hasMaterialChange)
            ok = false
            vm.save { ok = true }
            advanceUntilIdle()
            assertTrue(ok)
            assertEquals("src_new", measurementRepo.getMeasurement("meas-1")!!.sourceId)

            // Clearing source triggers hasMaterialChange and clears sourceId
            val measWithNewSource = measurementRepo.getMeasurement("meas-1")!!
            vm.initialize(EditableLogRecord.MeasurementRecord(measWithNewSource))
            advanceUntilIdle()
            vm.selectMeasurementSource(null)
            assertTrue(vm.uiState.value.hasMaterialChange)
            ok = false
            vm.save { ok = true }
            advanceUntilIdle()
            assertTrue(ok)
            assertNull(measurementRepo.getMeasurement("meas-1")!!.sourceId)
        }
}
