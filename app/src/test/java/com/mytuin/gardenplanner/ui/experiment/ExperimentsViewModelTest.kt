package com.mytuin.gardenplanner.ui.experiment

import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.usecases.experiment.CreateExperiment
import com.mytuin.gardenplanner.domain.usecases.experiment.UpdateExperimentStatus
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentLinkType
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.testdoubles.FakeActiveGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeActivityRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeDisplayPreferencesRepository
import com.mytuin.gardenplanner.testdoubles.FakeExperimentRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import com.mytuin.gardenplanner.testdoubles.FakeMeasurementRepository
import com.mytuin.gardenplanner.testdoubles.FakeObservationRepository
import com.mytuin.gardenplanner.testdoubles.FakePlanRepository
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ExperimentsViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun buildViewModel(
        gardenRepository: FakeGardenRepository = FakeGardenRepository(),
        experimentRepository: FakeExperimentRepository = FakeExperimentRepository(),
        measurementRepository: FakeMeasurementRepository = FakeMeasurementRepository(),
    ): ExperimentsViewModel {
        val clock = FakeClock()
        val idGenerator = FakeIdGenerator()
        return ExperimentsViewModel(
            observeActiveGarden = ObserveActiveGarden(gardenRepository, FakeActiveGardenRepository()),
            displayPreferencesRepository = FakeDisplayPreferencesRepository(),
            experimentRepository = experimentRepository,
            observationRepository = FakeObservationRepository(),
            measurementRepository = measurementRepository,
            activityRepository = FakeActivityRepository(),
            planRepository = FakePlanRepository(),
            createExperiment = CreateExperiment(experimentRepository, idGenerator, clock),
            updateExperimentStatus = UpdateExperimentStatus(experimentRepository, clock),
            clock = clock,
        )
    }

    @Test
    fun create_requires_non_blank_name_and_question() =
        runTest(testDispatcher) {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val expRepo = FakeExperimentRepository()
            val viewModel = buildViewModel(gardenRepo, expRepo)
            advanceUntilIdle()

            var succeeded = false
            viewModel.create(
                name = "Mulch test",
                question = "  ",
                hypothesis = null,
                notes = null,
                startImmediately = true,
                onSuccess = { succeeded = true },
            )
            advanceUntilIdle()

            assertFalse(succeeded)
            assertEquals(com.mytuin.gardenplanner.R.string.experiments_validation_error, viewModel.uiState.value.errorMessageRes)
            assertTrue(expRepo.experimentsSnapshot().isEmpty())
        }

    @Test
    fun create_sets_active_with_startDate_when_startImmediately_true_and_planned_otherwise() =
        runTest(testDispatcher) {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val expRepo = FakeExperimentRepository()
            val viewModel = buildViewModel(gardenRepo, expRepo)
            advanceUntilIdle()

            var activeSaved = false
            viewModel.create(
                name = "  Straw mulch  ",
                question = "  Does straw retain moisture?  ",
                hypothesis = "  20% fewer waterings ",
                notes = null,
                startImmediately = true,
                onSuccess = { activeSaved = true },
            )
            viewModel.create(
                name = "Spring cover crop",
                question = "Does crimson clover improve tilth?",
                hypothesis = null,
                notes = "Sow after frost",
                startImmediately = false,
                onSuccess = {},
            )
            advanceUntilIdle()

            assertTrue(activeSaved)
            assertNull(viewModel.uiState.value.errorMessage)
            assertNull(viewModel.uiState.value.errorMessageRes)
            val saved = expRepo.experimentsSnapshot().associateBy { it.name }
            val active = saved.getValue("Straw mulch")
            assertEquals(ExperimentStatus.ACTIVE, active.status)
            assertNotNull(active.startDate)
            assertEquals("Does straw retain moisture?", active.question)
            assertEquals("20% fewer waterings", active.hypothesis)

            val planned = saved.getValue("Spring cover crop")
            assertEquals(ExperimentStatus.PLANNED, planned.status)
            assertNull(planned.startDate)
        }

    @Test
    fun updateStatus_transitions_experiment_status() =
        runTest(testDispatcher) {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val expRepo = FakeExperimentRepository()
            val viewModel = buildViewModel(gardenRepo, expRepo)
            advanceUntilIdle()

            viewModel.create(
                name = "Companion basil",
                question = "Does basil improve tomato vigour?",
                hypothesis = null,
                notes = null,
                startImmediately = false,
                onSuccess = {},
            )
            advanceUntilIdle()

            val id = expRepo.experimentsSnapshot().single().id
            viewModel.updateStatus(id, ExperimentStatus.ACTIVE)
            advanceUntilIdle()
            assertEquals(ExperimentStatus.ACTIVE, expRepo.experimentsSnapshot().single().status)

            viewModel.updateStatus(id, ExperimentStatus.COMPLETED)
            advanceUntilIdle()
            assertEquals(
                ExperimentStatus.COMPLETED,
                viewModel.uiState.value.experiments
                    .single()
                    .status,
            )
        }

    @Test
    fun saveFindings_and_linkManagement_persist_observed_result_conclusion_and_links() =
        runTest(testDispatcher) {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val expRepo = FakeExperimentRepository()
            val measRepo =
                FakeMeasurementRepository().apply {
                    insert(
                        Measurement(
                            id = "m_1",
                            gardenId = "garden_1",
                            property = MeasurementProperty.MOISTURE,
                            value = 42.0,
                            unit = QuantityUnit.PERCENT,
                            measuredAt = KnownDate(LocalDate.of(2025, 1, 15)),
                            confidence = Confidence.HIGH,
                            createdAt = 100L,
                            areaId = null,
                            growingSpaceId = null,
                            spatialObjectId = null,
                            plantInstanceId = null,
                            sourceId = null,
                            notes = null,
                        ),
                    )
                }
            val viewModel = buildViewModel(gardenRepo, expRepo, measRepo)
            advanceUntilIdle()

            viewModel.create(
                name = "Mulch depth",
                question = "Does 8cm straw hold moisture?",
                hypothesis = "Less drying",
                notes = "East raised bed",
                startImmediately = true,
                onSuccess = {},
            )
            advanceUntilIdle()

            val expId = expRepo.experimentsSnapshot().single().id
            viewModel.selectExperiment(expId)
            advanceUntilIdle()

            viewModel.saveFindings(
                experimentId = expId,
                setupNotes = "East raised bed",
                observedResult = "Stayed moist 4 days longer",
                conclusion = "Use 8cm straw on summer beds in this sunny microclimate",
            )
            advanceUntilIdle()

            val parsed = ExperimentNotesFormat.parse(expRepo.experimentsSnapshot().single().notes)
            assertEquals("East raised bed", parsed.setupNotes)
            assertEquals("Stayed moist 4 days longer", parsed.observedResult)
            assertEquals("Use 8cm straw on summer beds in this sunny microclimate", parsed.conclusion)

            val candidate =
                viewModel.uiState.value.linkCandidates
                    .single()
            viewModel.addLink(expId, candidate)
            advanceUntilIdle()
            assertEquals(1, viewModel.uiState.value.selectedLinks.size)

            viewModel.removeLink(expId, ExperimentLinkType.MEASUREMENT, "m_1")
            advanceUntilIdle()
            assertTrue(
                viewModel.uiState.value.selectedLinks
                    .isEmpty(),
            )
        }

    @Test
    fun create_startImmediately_resolves_startDate_using_garden_timezone() =
        runTest(testDispatcher) {
            val tzClock = FakeClock(Instant.parse("2026-06-15T22:30:00Z").toEpochMilli())
            val gardenRepo =
                FakeGardenRepository().apply {
                    insert(sampleGarden().copy(timezone = "Pacific/Auckland"))
                }
            val expRepo = FakeExperimentRepository()
            val idGenerator = FakeIdGenerator()
            val viewModel =
                ExperimentsViewModel(
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    experimentRepository = expRepo,
                    observationRepository = FakeObservationRepository(),
                    measurementRepository = FakeMeasurementRepository(),
                    activityRepository = FakeActivityRepository(),
                    planRepository = FakePlanRepository(),
                    createExperiment = CreateExperiment(expRepo, idGenerator, tzClock),
                    updateExperimentStatus = UpdateExperimentStatus(expRepo, tzClock),
                    clock = tzClock,
                )
            advanceUntilIdle()

            viewModel.create(
                name = "TZ Trial",
                question = "Does date match Auckland day?",
                hypothesis = null,
                notes = null,
                startImmediately = true,
                onSuccess = {},
            )
            advanceUntilIdle()

            val created = expRepo.experimentsSnapshot().single()
            assertEquals(KnownDate(LocalDate.of(2026, 6, 16)), created.startDate)
        }

    private fun sampleGarden(): Garden =
        Garden(
            id = "garden_1",
            name = "Home Plot",
            description = null,
            countryCode = null,
            region = null,
            locality = null,
            latitude = null,
            longitude = null,
            timezone = null,
            hemisphere = Hemisphere.NORTHERN,
            status = RecordStatus.ACTIVE,
            createdAt = 1_700_000_000_000L,
            updatedAt = 1_700_000_000_000L,
        )
}
