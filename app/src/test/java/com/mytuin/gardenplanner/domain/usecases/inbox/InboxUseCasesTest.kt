package com.mytuin.gardenplanner.domain.usecases.inbox

import com.mytuin.gardenplanner.domain.model.garden.NewInboxItem
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemRelatedEntityType
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemStatus
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import com.mytuin.gardenplanner.testdoubles.FakeInboxItemRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InboxUseCasesTest {
    private val repository = FakeInboxItemRepository()
    private val idGenerator = FakeIdGenerator(nextInboxItemIdValue = "inboxitem_test_0001")
    private val clock = FakeClock(nowMillisValue = 1_700_000_000_000L)

    @Test
    fun createInboxItem_persistsDefaultsAndMetadata() =
        runBlocking {
            val create = CreateInboxItem(repository, idGenerator, clock)
            val id =
                create(
                    NewInboxItem(
                        gardenId = "garden_test_0001",
                        itemType = InboxItemType.ACTION,
                        priority = PlanningPriority.HIGH,
                        title = "Water the tomato bed",
                        description = "Check soil moisture first.",
                        relatedEntityType = InboxItemRelatedEntityType.PLAN,
                        relatedEntityId = "plan_test_0001",
                        dueAt = 1_700_003_600_000L,
                    ),
                )

            assertEquals("inboxitem_test_0001", id)
            val item = repository.snapshot().single()
            assertEquals(InboxItemStatus.PENDING, item.status)
            assertNull(item.mutedUntil)
            assertEquals(InboxItemRelatedEntityType.PLAN, item.relatedEntityType)
            assertEquals("plan_test_0001", item.relatedEntityId)
            assertEquals("Water the tomato bed", item.title)
            assertEquals(1_700_003_600_000L, item.dueAt)
        }

    @Test
    fun muteAndUpdateStatus_preserveOrthogonalFieldsAndStampClock() =
        runBlocking {
            val create = CreateInboxItem(repository, idGenerator, clock)
            val id =
                create(
                    NewInboxItem(
                        gardenId = "garden_test_0001",
                        itemType = InboxItemType.ACTION,
                        priority = PlanningPriority.HIGH,
                    ),
                )
            val laterClock = FakeClock(nowMillisValue = 1_700_000_500_000L)
            val mute = MuteInboxItem(repository, laterClock)
            val updateStatus = UpdateInboxItemStatus(repository, laterClock)

            mute(id, 1_700_007_200_000L)
            assertEquals(1_700_007_200_000L, repository.snapshot().single().mutedUntil)
            assertEquals(InboxItemStatus.PENDING, repository.snapshot().single().status)
            assertEquals(1_700_000_500_000L, repository.snapshot().single().updatedAt)

            mute(id, null)
            assertNull(repository.snapshot().single().mutedUntil)

            updateStatus(id, InboxItemStatus.DISMISSED)
            assertEquals(InboxItemStatus.DISMISSED, repository.snapshot().single().status)
            updateStatus(id, InboxItemStatus.COMPLETED)
            assertEquals(InboxItemStatus.COMPLETED, repository.snapshot().single().status)
        }
}
