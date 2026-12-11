package com.mytuin.gardenplanner.domain.usecases.plan

import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakePlanRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlanTargetAndStatusUseCasesTest {
    private val repository = FakePlanRepository()
    private val clock = FakeClock(nowMillisValue = 1_700_000_500_000L)
    private val planId = "plan_test_0001"

    @Test
    fun addAndRemoveTarget_replacesAndIgnoresMissing() =
        runBlocking {
            val addTarget = AddPlanTarget(repository)
            val removeTarget = RemovePlanTarget(repository)

            addTarget(planId, PlanTargetType.GROWING_SPACE, "space_1", "North end")
            assertEquals(1, repository.targetsSnapshot().size)
            assertEquals("North end", repository.targetsSnapshot().single().notes)

            addTarget(planId, PlanTargetType.GROWING_SPACE, "space_1", "Updated")
            assertEquals(1, repository.targetsSnapshot().size)
            assertEquals("Updated", repository.targetsSnapshot().single().notes)

            removeTarget(planId, PlanTargetType.GROWING_SPACE, "space_1")
            removeTarget(planId, PlanTargetType.GROWING_SPACE, "missing_space")
            assertEquals(0, repository.targetsSnapshot().size)
        }

    @Test
    fun completeTarget_supportsPartialCompletionAcrossTargets() =
        runBlocking {
            val completeTarget = CompletePlanTarget(repository, clock)
            listOf("space_1", "space_2", "space_3", "space_4").forEach { id ->
                repository.addTarget(planId, PlanTargetType.GROWING_SPACE, id, null)
            }
            completeTarget(planId, PlanTargetType.GROWING_SPACE, "space_1")
            completeTarget(planId, PlanTargetType.GROWING_SPACE, "space_2")
            completeTarget(planId, PlanTargetType.GROWING_SPACE, "space_3")

            assertEquals(3, repository.targetsSnapshot().count { it.completedAt == 1_700_000_500_000L })
            assertNull(repository.targetsSnapshot().first { it.targetId == "space_4" }.completedAt)
        }

    @Test
    fun updatePlanStatus_updatesStatusAndTimestampWithoutAlteringRecordStatus() =
        runBlocking {
            repository.insert(
                Plan(
                    id = planId,
                    gardenId = "garden_test_0001",
                    planType = ActivityType.WATERING,
                    status = PlanningStatus.PLANNED,
                    recordStatus = RecordStatus.ACTIVE,
                    createdAt = 1_700_000_000_000L,
                    updatedAt = 1_700_000_000_000L,
                    plannedStart = null,
                    plannedEnd = null,
                    quantity = null,
                    unit = null,
                    priority = null,
                    notes = null,
                ),
            )
            val updateStatus = UpdatePlanStatus(repository, clock)
            updateStatus(planId, PlanningStatus.SCHEDULED)

            val updated = repository.snapshot().single()
            assertEquals(PlanningStatus.SCHEDULED, updated.status)
            assertEquals(1_700_000_500_000L, updated.updatedAt)
            assertEquals(RecordStatus.ACTIVE, updated.recordStatus)
        }
}
