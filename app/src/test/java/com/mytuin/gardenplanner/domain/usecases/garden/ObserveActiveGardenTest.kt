package com.mytuin.gardenplanner.domain.usecases.garden

import app.cash.turbine.test
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.testdoubles.FakeActiveGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ObserveActiveGardenTest {
    private fun garden(
        id: String,
        name: String,
        status: RecordStatus = RecordStatus.ACTIVE,
    ) = Garden(
        id = id,
        name = name,
        description = null,
        countryCode = null,
        region = null,
        locality = null,
        latitude = null,
        longitude = null,
        timezone = null,
        hemisphere = Hemisphere.UNKNOWN,
        status = status,
        createdAt = 1L,
        updatedAt = 1L,
    )

    @Test
    fun `returns persisted active garden or falls back to active then any garden`() =
        runTest {
            val gardenRepo = FakeGardenRepository()
            val activeRepo = FakeActiveGardenRepository()
            val useCase = ObserveActiveGarden(gardenRepo, activeRepo)

            val archived = garden("g_arch", "AAA Archived", RecordStatus.ARCHIVED)
            val draft = garden("g_draft", "Draft Plot", RecordStatus.DRAFT)
            val active1 = garden("g_1", "North Plot", RecordStatus.ACTIVE)
            val active2 = garden("g_2", "South Plot", RecordStatus.ACTIVE)
            gardenRepo.insert(archived)
            gardenRepo.insert(draft)
            gardenRepo.insert(active1)
            gardenRepo.insert(active2)

            useCase().test {
                // With no explicit ID, picks first ACTIVE garden (not DRAFT or ARCHIVED)
                assertEquals("g_1", awaitItem()?.id)

                // Selecting g_2 switches immediately
                activeRepo.setActiveGardenId("g_2")
                assertEquals("g_2", awaitItem()?.id)

                // Pointing to missing ID falls back to remaining ACTIVE garden
                activeRepo.setActiveGardenId("missing_id")
                assertEquals("g_1", awaitItem()?.id)

                // Archiving active gardens step by step falls back to remaining active, then non-archived (DRAFT), never ARCHIVED
                gardenRepo.archive("g_1", 2L)
                assertEquals("g_2", awaitItem()?.id)
                gardenRepo.archive("g_2", 2L)
                assertEquals("g_draft", awaitItem()?.id)

                // Archiving the last non-archived garden emits null
                gardenRepo.archive("g_draft", 3L)
                assertNull(awaitItem())

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `emits null when no gardens exist`() =
        runTest {
            val useCase = ObserveActiveGarden(FakeGardenRepository(), FakeActiveGardenRepository("missing"))
            useCase().test {
                assertNull(awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }
}
