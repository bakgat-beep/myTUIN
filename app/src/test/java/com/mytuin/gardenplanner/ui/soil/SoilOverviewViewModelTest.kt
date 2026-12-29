package com.mytuin.gardenplanner.ui.soil

import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.SoilRecord
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.recommendations.SoilProfileEstimator
import com.mytuin.gardenplanner.domain.recommendations.ValueProvenance
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceType
import com.mytuin.gardenplanner.testdoubles.FakeActiveGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeActivityRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeDisplayPreferencesRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeMeasurementRepository
import com.mytuin.gardenplanner.testdoubles.FakeObservationRepository
import com.mytuin.gardenplanner.testdoubles.FakeSoilRecordRepository
import com.mytuin.gardenplanner.testdoubles.FakeSourceRepository
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SoilOverviewViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val clock = FakeClock(1_700_000_000_000L)

    private lateinit var gardenRepo: FakeGardenRepository
    private lateinit var spaceRepo: FakeGrowingSpaceRepository
    private lateinit var measurementRepo: FakeMeasurementRepository
    private lateinit var observationRepo: FakeObservationRepository
    private lateinit var soilRecordRepo: FakeSoilRecordRepository
    private lateinit var prefsRepo: FakeDisplayPreferencesRepository
    private lateinit var sourceRepo: FakeSourceRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        gardenRepo = FakeGardenRepository()
        spaceRepo = FakeGrowingSpaceRepository()
        measurementRepo = FakeMeasurementRepository()
        observationRepo = FakeObservationRepository()
        soilRecordRepo = FakeSoilRecordRepository()
        prefsRepo = FakeDisplayPreferencesRepository()
        sourceRepo = FakeSourceRepository()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun buildVm() =
        SoilOverviewViewModel(
            observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
            growingSpaceRepository = spaceRepo,
            measurementRepository = measurementRepo,
            observationRepository = observationRepo,
            activityRepository = FakeActivityRepository(),
            soilRecordRepository = soilRecordRepo,
            displayPreferencesRepository = prefsRepo,
            soilProfileEstimator = SoilProfileEstimator(),
            clock = clock,
            sourceRepository = sourceRepo,
        ).also { it.computeDispatcher = dispatcher }

    private fun garden() =
        Garden(
            id = "g_1",
            name = "Home Plot",
            description = null,
            countryCode = "ZA",
            region = null,
            locality = null,
            latitude = null,
            longitude = null,
            timezone = null,
            hemisphere = Hemisphere.SOUTHERN,
            status = RecordStatus.ACTIVE,
            createdAt = 1L,
            updatedAt = 1L,
        )

    private fun space(
        id: String,
        name: String,
    ) = GrowingSpace(
        id = id,
        gardenId = "g_1",
        name = name,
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
        createdAt = 1L,
        updatedAt = 1L,
    )

    @Test
    fun emits_NoGarden_when_no_active_garden_exists() =
        runTest(dispatcher) {
            val vm = buildVm()
            val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()
            assertEquals(SoilOverviewUiState.NoGarden, vm.uiState.value)
            job.cancel()
        }

    @Test
    fun aggregates_space_profiles_filters_by_space_and_entry_type_and_dismisses_prompt() =
        runTest(dispatcher) {
            gardenRepo.insert(garden())
            spaceRepo.insert(space("s_1", "North Bed"))
            spaceRepo.insert(space("s_2", "South Bed"))
            measurementRepo.insert(
                Measurement(
                    id = "m_1",
                    gardenId = "g_1",
                    property = MeasurementProperty.PH,
                    value = 6.7,
                    unit = QuantityUnit.PH,
                    measuredAt = KnownDate(LocalDate.of(2026, 2, 10)),
                    confidence = Confidence.HIGH,
                    createdAt = 100L,
                    areaId = null,
                    growingSpaceId = "s_1",
                    spatialObjectId = null,
                    plantInstanceId = null,
                    sourceId = null,
                    notes = "Lab probe",
                ),
            )
            observationRepo.insert(
                Observation(
                    id = "o_1",
                    activityId = "act_o1",
                    gardenId = "g_1",
                    observedAt = 200_000L,
                    observationType = ObservationType.SOIL,
                    confidence = Confidence.MODERATE,
                    createdAt = 200L,
                    areaId = null,
                    growingSpaceId = "s_2",
                    spatialObjectId = null,
                    plantInstanceId = null,
                    structuredValues = null,
                    notes = "Sandy topsoil",
                ),
            )
            soilRecordRepo.insert(
                SoilRecord(
                    id = "sr_1",
                    gardenId = "g_1",
                    status = RecordStatus.ACTIVE,
                    createdAt = 100L,
                    updatedAt = 100L,
                    areaId = null,
                    growingSpaceId = null,
                    name = "Garden Base Loam",
                    notes = null,
                ),
            )

            val vm = buildVm()
            val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()

            val ready = vm.uiState.value as SoilOverviewUiState.Ready
            assertEquals(2, ready.spaceProfiles.size)
            assertEquals(1, ready.gardenWideSoilRecordCount)
            assertEquals(3, ready.entries.size)
            assertEquals(
                ValueProvenance.MEASURED,
                ready.spaceProfiles
                    .first { it.space.id == "s_1" }
                    .summary.ph.provenance,
            )
            assertTrue(ready.showTestingPrompt)

            vm.selectSpaceFilter("s_1")
            vm.selectEntryFilter(SoilOverviewEntryFilter.MEASUREMENTS)
            testScheduler.advanceUntilIdle()
            val filtered = vm.uiState.value as SoilOverviewUiState.Ready
            assertEquals(1, filtered.spaceProfiles.size)
            assertEquals(1, filtered.entries.size)
            assertTrue(filtered.entries.single() is SoilOverviewLogEntry.MeasurementItem)

            vm.selectEntryFilter(SoilOverviewEntryFilter.OBSERVATIONS)
            vm.selectSpaceFilter("s_2")
            testScheduler.advanceUntilIdle()
            val obsOnly = vm.uiState.value as SoilOverviewUiState.Ready
            assertEquals(1, obsOnly.entries.size)
            assertTrue(obsOnly.entries.single() is SoilOverviewLogEntry.ObservationItem)

            vm.dismissTestingPrompt()
            testScheduler.advanceUntilIdle()
            val dismissed = vm.uiState.value as SoilOverviewUiState.Ready
            assertFalse(dismissed.showTestingPrompt)
            assertTrue(dismissed.testingPromptDismissed)

            vm.restoreTestingPrompt()
            testScheduler.advanceUntilIdle()
            assertTrue((vm.uiState.value as SoilOverviewUiState.Ready).showTestingPrompt)
            job.cancel()
        }

    @Test
    fun resolves_measurement_source_title_and_status_when_sourceId_is_linked() =
        runTest(dispatcher) {
            gardenRepo.insert(garden())
            spaceRepo.insert(space("s_1", "North Bed"))
            sourceRepo.insert(
                Source(
                    id = "src_soil_lab",
                    sourceType = SourceType.INSTITUTION,
                    status = SourceStatus.VERIFIED,
                    createdAt = 10L,
                    title = "Regional Soil Lab Report",
                    authorOrOrganisation = "AgriLab",
                    publicationDate = null,
                    accessDate = null,
                    url = null,
                    geographicScope = null,
                    hemisphere = null,
                    context = null,
                    notes = null,
                ),
            )
            measurementRepo.insert(
                Measurement(
                    id = "m_cited",
                    gardenId = "g_1",
                    property = MeasurementProperty.PH,
                    value = 6.5,
                    unit = QuantityUnit.PH,
                    measuredAt = KnownDate(LocalDate.of(2026, 2, 10)),
                    confidence = Confidence.HIGH,
                    createdAt = 100L,
                    areaId = null,
                    growingSpaceId = "s_1",
                    spatialObjectId = null,
                    plantInstanceId = null,
                    sourceId = "src_soil_lab",
                    notes = "Composite test",
                ),
            )

            val vm = buildVm()
            val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()

            val ready = vm.uiState.value as SoilOverviewUiState.Ready
            val entry = ready.entries.filterIsInstance<SoilOverviewLogEntry.MeasurementItem>().single()
            assertEquals("Regional Soil Lab Report", entry.sourceTitle)
            assertEquals(SourceStatus.VERIFIED, entry.sourceStatus)
            job.cancel()
        }
}
