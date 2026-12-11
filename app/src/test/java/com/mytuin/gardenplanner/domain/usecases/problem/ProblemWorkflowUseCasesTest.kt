package com.mytuin.gardenplanner.domain.usecases.problem

import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemEvidenceDirection
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeProblemRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class ProblemWorkflowUseCasesTest {
    private val repository = FakeProblemRepository()
    private val clock = FakeClock(nowMillisValue = 1_700_000_500_000L)
    private val problemId = "problem_test_0001"
    private val observationId = "observation_test_0001"

    @Test
    fun linkAndUnlinkObservation_replacesDuplicatesAndIgnoresMissing() =
        runBlocking {
            val link = LinkObservationToProblem(repository)
            val unlink = UnlinkObservationFromProblem(repository)

            link(problemId, observationId, ProblemEvidenceDirection.WEAKLY_SUPPORTS, null)
            link(problemId, observationId, ProblemEvidenceDirection.SUPPORTS, "Confirmed")

            val stored = repository.linksSnapshot().single()
            assertEquals(ProblemEvidenceDirection.SUPPORTS, stored.evidenceDirection)
            assertEquals("Confirmed", stored.notes)

            unlink(problemId, observationId)
            unlink(problemId, "missing_obs")
            assertEquals(0, repository.linksSnapshot().size)
        }

    @Test
    fun updateProblemStatus_updatesStatusAndTimestampWithoutChangingRecordStatus() =
        runBlocking {
            repository.insert(
                Problem(
                    id = problemId,
                    gardenId = "garden_test_0001",
                    name = "Aphids on tomatoes",
                    problemType = ProblemCategory.PEST,
                    status = ProblemStatus.SUSPECTED,
                    createdAt = 1_700_000_000_000L,
                    updatedAt = 1_700_000_000_000L,
                    severity = null,
                    confidence = null,
                    recordStatus = RecordStatus.ACTIVE,
                    description = null,
                    areaId = null,
                    growingSpaceId = null,
                    plantInstanceId = null,
                    notes = null,
                    priority = null,
                ),
            )

            UpdateProblemStatus(repository, clock)(problemId, ProblemStatus.CONFIRMED)

            val problem = repository.snapshot().single()
            assertEquals(ProblemStatus.CONFIRMED, problem.status)
            assertEquals(1_700_000_500_000L, problem.updatedAt)
            assertEquals(RecordStatus.ACTIVE, problem.recordStatus)
            assertEquals(ProblemStatus.CONFIRMED, repository.statusCalls().single().status)
        }
}
