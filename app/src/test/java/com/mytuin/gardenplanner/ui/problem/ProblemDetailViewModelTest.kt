package com.mytuin.gardenplanner.ui.problem

import androidx.lifecycle.SavedStateHandle
import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.usecases.problem.ArchiveProblem
import com.mytuin.gardenplanner.domain.usecases.problem.LinkObservationToProblem
import com.mytuin.gardenplanner.domain.usecases.problem.RestoreProblem
import com.mytuin.gardenplanner.domain.usecases.problem.UnlinkObservationFromProblem
import com.mytuin.gardenplanner.domain.usecases.problem.UpdateProblem
import com.mytuin.gardenplanner.domain.usecases.problem.UpdateProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemEvidenceDirection
import com.mytuin.gardenplanner.domain.vocabulary.ProblemPriority
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.testdoubles.FakeActivityRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeObservationRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository
import com.mytuin.gardenplanner.testdoubles.FakeProblemRepository
import com.mytuin.gardenplanner.ui.navigation.Routes
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProblemDetailViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val nowMillis = Instant.parse("2026-04-10T10:00:00Z").toEpochMilli()
    private val clock = FakeClock(nowMillis)

    private lateinit var problemRepo: FakeProblemRepository
    private lateinit var observationRepo: FakeObservationRepository
    private lateinit var activityRepo: FakeActivityRepository
    private lateinit var spaceRepo: FakeGrowingSpaceRepository
    private lateinit var plantInstanceRepo: FakePlantInstanceRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        problemRepo = FakeProblemRepository()
        observationRepo = FakeObservationRepository()
        activityRepo = FakeActivityRepository()
        spaceRepo = FakeGrowingSpaceRepository()
        plantInstanceRepo = FakePlantInstanceRepository()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun buildVm(problemId: String) =
        ProblemDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf(Routes.PROBLEM_DETAIL_ARG_ID to problemId)),
            problemRepository = problemRepo,
            observationRepository = observationRepo,
            activityRepository = activityRepo,
            growingSpaceRepository = spaceRepo,
            plantInstanceRepository = plantInstanceRepo,
            gardenRepository = FakeGardenRepository(),
            updateProblem = UpdateProblem(problemRepo, clock),
            updateProblemStatus = UpdateProblemStatus(problemRepo, clock),
            archiveProblem = ArchiveProblem(problemRepo, clock),
            restoreProblem = RestoreProblem(problemRepo, clock),
            linkObservationToProblem = LinkObservationToProblem(problemRepo),
            unlinkObservationFromProblem = UnlinkObservationFromProblem(problemRepo),
            clock = clock,
        )

    @Test
    fun missing_problem_sets_notFound() =
        runTest(dispatcher) {
            val vm = buildVm("missing_problem")
            advanceUntilIdle()
            assertTrue(vm.uiState.value.notFound)
        }

    @Test
    fun observes_problem_context_links_and_unlinks_evidence_edits_and_archives() =
        runTest(dispatcher) {
            spaceRepo.insert(
                GrowingSpace(
                    "s_1",
                    "g_1",
                    "Herb Bed",
                    GrowingSpaceType.RAISED_BED,
                    RecordStatus.ACTIVE,
                    null,
                    2.0,
                    1.0,
                    null,
                    null,
                    2.0,
                    null,
                    null,
                    null,
                    null,
                    1L,
                    1L,
                ),
            )
            plantInstanceRepo.insert(
                PlantInstance(
                    "pi_1",
                    "g_1",
                    "p_basil",
                    RecordStatus.ACTIVE,
                    null,
                    "s_1",
                    null,
                    "Sweet Basil",
                    2,
                    null,
                    null,
                    null,
                    null,
                    null,
                    PlantInstanceLifecycle.PLANTED,
                    null,
                    null,
                    1L,
                    1L,
                ),
            )
            problemRepo.insert(
                Problem(
                    id = "prob_1",
                    gardenId = "g_1",
                    name = "Downy mildew",
                    problemType = ProblemCategory.DISEASE,
                    status = ProblemStatus.SUSPECTED,
                    createdAt = 1_000L,
                    updatedAt = 1_000L,
                    severity = ProblemSeverity.MINOR,
                    confidence = Confidence.LOW,
                    recordStatus = RecordStatus.ACTIVE,
                    description = "Yellow patches",
                    areaId = null,
                    growingSpaceId = "s_1",
                    plantInstanceId = "pi_1",
                    notes = null,
                    priority = ProblemPriority.MODERATE,
                ),
            )
            observationRepo.insert(
                Observation(
                    "obs_match",
                    "act_1",
                    "g_1",
                    nowMillis - 2_000L,
                    ObservationType.DISEASE,
                    Confidence.HIGH,
                    1_000L,
                    null,
                    "s_1",
                    null,
                    "pi_1",
                    null,
                    "Grey fuzz underneath",
                ),
            )
            observationRepo.insert(
                Observation(
                    "obs_other",
                    "act_2",
                    "g_1",
                    nowMillis - 1_000L,
                    ObservationType.WEATHER,
                    Confidence.MODERATE,
                    1_000L,
                    null,
                    null,
                    null,
                    null,
                    null,
                    "Humid morning",
                ),
            )
            activityRepo.insert(
                Activity(
                    "act_int",
                    "g_1",
                    ActivityType.INTERVENTION,
                    nowMillis,
                    1_000L,
                    null,
                    "s_1",
                    null,
                    "pi_1",
                    null,
                    null,
                    null,
                    ActivityDetail.Plain,
                    DataOrigin.USER_CREATED,
                    RecordStatus.ACTIVE,
                    "Removed lower leaves",
                ),
            )

            val vm = buildVm("prob_1")
            advanceUntilIdle()

            val state = vm.uiState.value
            assertEquals("Herb Bed", state.space?.name)
            assertEquals("Sweet Basil", state.plantInstance?.name)
            assertEquals(2, state.availableObservations.size)
            assertEquals("obs_match", state.availableObservations.first().id)
            assertEquals(1, state.relatedActivities.size)

            vm.linkObservation("obs_match", ProblemEvidenceDirection.SUPPORTS, "Matches spore pattern")
            advanceUntilIdle()
            assertEquals(1, vm.uiState.value.linkedObservations.size)
            assertEquals(1, vm.uiState.value.availableObservations.size)

            vm.unlinkObservation("obs_match")
            advanceUntilIdle()
            assertTrue(
                vm.uiState.value.linkedObservations
                    .isEmpty(),
            )

            vm.saveProblemEdits(
                name = "Basil downy mildew",
                category = ProblemCategory.DISEASE,
                status = ProblemStatus.CONFIRMED,
                severity = ProblemSeverity.MODERATE,
                priority = ProblemPriority.HIGH,
                confidence = Confidence.HIGH,
                description = "Confirmed under leaves",
                notes = "Confirmed with hand lens",
                correctionReason = "Checked undersides",
            )
            advanceUntilIdle()
            val saved = problemRepo.getProblem("prob_1")!!
            assertEquals("Basil downy mildew", saved.name)
            assertEquals(ProblemStatus.CONFIRMED, saved.status)
            assertTrue(saved.notes!!.contains("[Corrected 2026-04-10:"))

            vm.updateStatus(ProblemStatus.RESOLVED)
            advanceUntilIdle()
            assertEquals(ProblemStatus.RESOLVED, problemRepo.getProblem("prob_1")?.status)

            vm.archive()
            advanceUntilIdle()
            assertEquals(RecordStatus.ARCHIVED, problemRepo.getProblem("prob_1")?.recordStatus)

            vm.restore()
            advanceUntilIdle()
            assertEquals(RecordStatus.ACTIVE, problemRepo.getProblem("prob_1")?.recordStatus)
        }
}
