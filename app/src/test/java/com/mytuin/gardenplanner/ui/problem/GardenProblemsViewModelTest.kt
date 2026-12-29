package com.mytuin.gardenplanner.ui.problem

import com.mytuin.gardenplanner.domain.usecases.problem.ArchiveProblem
import com.mytuin.gardenplanner.domain.usecases.problem.CreateProblem
import com.mytuin.gardenplanner.domain.usecases.problem.RestoreProblem
import com.mytuin.gardenplanner.domain.usecases.problem.UpdateProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import com.mytuin.gardenplanner.testdoubles.FakeProblemRepository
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
class GardenProblemsViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun buildViewModel(repository: FakeProblemRepository = FakeProblemRepository()): GardenProblemsViewModel {
        val clock = FakeClock()
        val idGenerator = FakeIdGenerator()
        return GardenProblemsViewModel(
            problemRepository = repository,
            createProblem = CreateProblem(repository, idGenerator, clock),
            updateProblemStatus = UpdateProblemStatus(repository, clock),
            archiveProblem = ArchiveProblem(repository, clock),
            restoreProblem = RestoreProblem(repository, clock),
        )
    }

    @Test
    fun reportProblem_requires_non_blank_name() =
        runTest(testDispatcher) {
            val repository = FakeProblemRepository()
            val viewModel = buildViewModel(repository)
            var succeeded = false

            viewModel.reportProblem(
                ReportProblemRequest(
                    gardenId = "garden_1",
                    growingSpaceId = "space_1",
                    plantInstanceId = null,
                    name = "   ",
                    category = ProblemCategory.PEST,
                    severity = ProblemSeverity.MODERATE,
                    status = ProblemStatus.SUSPECTED,
                    notes = null,
                ),
                onSuccess = { succeeded = true },
            )
            advanceUntilIdle()

            assertFalse(succeeded)
            assertEquals(com.mytuin.gardenplanner.R.string.problems_name_error, viewModel.uiState.value.errorMessageRes)
            assertTrue(repository.snapshot().isEmpty())
        }

    @Test
    fun setSpaceScope_observes_only_problems_for_space_and_reportProblem_persists() =
        runTest(testDispatcher) {
            val repository = FakeProblemRepository()
            val viewModel = buildViewModel(repository)
            viewModel.setSpaceScope("space_1")
            advanceUntilIdle()

            var succeeded = false
            viewModel.reportProblem(
                ReportProblemRequest(
                    gardenId = "garden_1",
                    growingSpaceId = "space_1",
                    plantInstanceId = null,
                    name = "  Aphids on young shoots ",
                    category = ProblemCategory.PEST,
                    severity = ProblemSeverity.MINOR,
                    status = ProblemStatus.SUSPECTED,
                    notes = "  Check undersides of leaves  ",
                ),
                onSuccess = { succeeded = true },
            )
            advanceUntilIdle()

            assertTrue(succeeded)
            assertNull(viewModel.uiState.value.errorMessage)
            assertEquals(1, viewModel.uiState.value.problems.size)
            val saved =
                viewModel.uiState.value.problems
                    .first()
            assertEquals("Aphids on young shoots", saved.name)
            assertEquals("Check undersides of leaves", saved.notes)
            assertEquals(ProblemCategory.PEST, saved.problemType)
            assertEquals(ProblemStatus.SUSPECTED, saved.status)
        }

    @Test
    fun setPlantScope_and_lifecycle_actions_update_and_archive_problem() =
        runTest(testDispatcher) {
            val repository = FakeProblemRepository()
            val viewModel = buildViewModel(repository)
            viewModel.setPlantScope("plant_1")
            advanceUntilIdle()

            viewModel.reportProblem(
                ReportProblemRequest(
                    gardenId = "garden_1",
                    growingSpaceId = "space_1",
                    plantInstanceId = "plant_1",
                    name = "Powdery mildew",
                    category = ProblemCategory.DISEASE,
                    severity = ProblemSeverity.MAJOR,
                    status = ProblemStatus.CONFIRMED,
                    notes = null,
                ),
                onSuccess = {},
            )
            advanceUntilIdle()

            val problemId = repository.snapshot().single().id
            viewModel.updateStatus(problemId, ProblemStatus.RESOLVED)
            advanceUntilIdle()
            assertEquals(ProblemStatus.RESOLVED, repository.snapshot().single().status)

            viewModel.archive(problemId)
            advanceUntilIdle()
            assertEquals(RecordStatus.ARCHIVED, repository.snapshot().single().recordStatus)
            assertTrue(
                viewModel.uiState.value.problems
                    .isEmpty(),
            )
        }

    @Test
    fun setAreaScope_observes_and_creates_problems_for_area() =
        runTest(testDispatcher) {
            val repository = FakeProblemRepository()
            val viewModel = buildViewModel(repository)
            viewModel.setAreaScope("garden_1", "area_1")
            advanceUntilIdle()

            var succeeded = false
            viewModel.reportProblem(
                ReportProblemRequest(
                    gardenId = "garden_1",
                    growingSpaceId = null,
                    plantInstanceId = null,
                    name = "Drainage pooling",
                    category = ProblemCategory.WATER_STRESS,
                    severity = ProblemSeverity.MODERATE,
                    status = ProblemStatus.CONFIRMED,
                    notes = "After heavy rain",
                    areaId = "area_1",
                ),
                onSuccess = { succeeded = true },
            )
            advanceUntilIdle()

            assertTrue(succeeded)
            assertEquals(1, viewModel.uiState.value.problems.size)
            assertEquals(
                "area_1",
                viewModel.uiState.value.problems
                    .single()
                    .areaId,
            )
        }
}
