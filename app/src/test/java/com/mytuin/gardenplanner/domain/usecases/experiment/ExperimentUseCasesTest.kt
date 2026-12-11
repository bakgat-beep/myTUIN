package com.mytuin.gardenplanner.domain.usecases.experiment

import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.NewExperiment
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeExperimentRepository
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExperimentUseCasesTest {
    private val repository = FakeExperimentRepository()
    private val idGenerator = FakeIdGenerator(nextExperimentIdValue = "experiment_test_0001")
    private val clock = FakeClock(nowMillisValue = 1_700_000_000_000L)

    @Test
    fun createExperiment_persistsDefaultsAndOptionalDetails() =
        runBlocking {
            val create = CreateExperiment(repository, idGenerator, clock)
            val id =
                create(
                    NewExperiment(
                        gardenId = "garden_test_0001",
                        name = "Mulch experiment",
                        question = "Does mulch reduce watering?",
                    ),
                )
            assertEquals("experiment_test_0001", id)
            val minimal = repository.experimentsSnapshot().single()
            assertEquals(ExperimentStatus.DRAFT, minimal.status)
            assertNull(minimal.hypothesis)
            assertNull(minimal.startDate)
            assertNull(minimal.endDate)

            create(
                NewExperiment(
                    gardenId = "garden_test_0001",
                    name = "Detailed",
                    question = "Yield difference?",
                    hypothesis = "Mulch saves water.",
                    startDate = KnownDate(LocalDate.of(2026, 10, 1)),
                    endDate = KnownDate(LocalDate.of(2026, 12, 31)),
                    notes = "Compare beds",
                ),
            )
            val detailed = repository.experimentsSnapshot().last()
            assertEquals("Mulch saves water.", detailed.hypothesis)
            assertEquals(LocalDate.of(2026, 10, 1), detailed.startDate?.date)
            assertEquals("Compare beds", detailed.notes)
        }

    @Test
    fun updateExperimentStatus_updatesStatusAndTimestampWithoutChangingCreatedAt() =
        runBlocking {
            val id =
                CreateExperiment(repository, idGenerator, clock)(
                    NewExperiment(
                        gardenId = "garden_test_0001",
                        name = "Mulch experiment",
                        question = "Does mulch reduce watering?",
                    ),
                )
            val laterClock = FakeClock(nowMillisValue = 1_700_000_500_000L)
            UpdateExperimentStatus(repository, laterClock)(id, ExperimentStatus.ACTIVE)

            val updated = repository.experimentsSnapshot().single()
            assertEquals(ExperimentStatus.ACTIVE, updated.status)
            assertEquals(1_700_000_500_000L, updated.updatedAt)
            assertEquals(1_700_000_000_000L, updated.createdAt)
        }
}
