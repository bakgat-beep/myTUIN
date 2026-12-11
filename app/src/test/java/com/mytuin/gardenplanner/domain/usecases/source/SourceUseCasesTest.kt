package com.mytuin.gardenplanner.domain.usecases.source

import com.mytuin.gardenplanner.domain.error.NotFoundError
import com.mytuin.gardenplanner.domain.error.ValidationError
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.NewSource
import com.mytuin.gardenplanner.domain.model.garden.SourceExperimentCitation
import com.mytuin.gardenplanner.domain.model.garden.SourceMeasurementCitation
import com.mytuin.gardenplanner.domain.model.garden.SourcePlantCitation
import com.mytuin.gardenplanner.domain.model.garden.SourceUsageSummary
import com.mytuin.gardenplanner.domain.repository.SourceUsageRepository
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.GeographicScope
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.SourceRelationship
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceType
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import com.mytuin.gardenplanner.testdoubles.FakeSourceRepository
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test

class SourceUseCasesTest {
    private val repository = FakeSourceRepository()
    private val idGenerator = FakeIdGenerator(nextSourceIdValue = "source_test_0001")
    private val clock = FakeClock(nowMillisValue = 1_700_000_000_000L)
    private val createSource = CreateSource(repository, idGenerator, clock)
    private val updateSource = UpdateSource(repository)
    private val updateSourceStatus = UpdateSourceStatus(repository)

    @Test
    fun createSource_persistsDefaultsMetadataAndAllVocabularyValues() =
        runBlocking {
            val id =
                createSource(
                    NewSource(
                        sourceType = SourceType.GOVERNMENT,
                        title = "Companion Planting Handbook",
                        authorOrOrganisation = "Ministry of Agriculture",
                        publicationDate = KnownDate(LocalDate.of(2024, 6, 1)),
                        accessDate = KnownDate(LocalDate.of(2026, 9, 15), LocalTime.of(10, 30)),
                        url = "https://example.org/handbook",
                        geographicScope = GeographicScope.COUNTRY,
                        hemisphere = Hemisphere.SOUTHERN,
                        context = "New Zealand temperate climate",
                        notes = "Chapter 4",
                    ),
                )
            assertEquals("source_test_0001", id)
            val created = repository.snapshot().single()
            assertEquals(SourceStatus.UNVERIFIED, created.status)
            assertEquals(LocalDate.of(2024, 6, 1), created.publicationDate?.date)
            assertEquals(LocalTime.of(10, 30), created.accessDate?.time)

            SourceType.entries.forEach { createSource(NewSource(sourceType = it)) }
            SourceStatus.entries.forEach { createSource(NewSource(sourceType = SourceType.EXPERT, status = it)) }
            assertEquals(1 + SourceType.entries.size + SourceStatus.entries.size, repository.snapshot().size)
        }

    @Test
    fun updateSource_trimsClearsBlanksAndValidatesTitleOrAuthor() =
        runBlocking {
            val id = createSource(NewSource(sourceType = SourceType.COMMUNITY, title = "Old Title"))
            val updated =
                updateSource(
                    UpdateSourceInput(
                        id = id,
                        sourceType = SourceType.RESEARCH,
                        status = SourceStatus.VERIFIED,
                        title = "  Soil Biology Study  ",
                        authorOrOrganisation = "  Wageningen University  ",
                        url = "  ",
                        context = "",
                        notes = "\t",
                    ),
                )
            assertEquals("Soil Biology Study", updated.title)
            assertEquals("Wageningen University", updated.authorOrOrganisation)
            assertNull(updated.url)
            assertNull(updated.context)
            assertNull(updated.notes)

            try {
                updateSource(
                    UpdateSourceInput(
                        id = id,
                        sourceType = SourceType.USER,
                        status = SourceStatus.UNVERIFIED,
                        title = "  ",
                        authorOrOrganisation = "",
                    ),
                )
                fail("Expected ValidationError")
            } catch (expected: ValidationError) {
                assertEquals("title", expected.field)
            }

            try {
                updateSource(
                    UpdateSourceInput(
                        id = "missing_source",
                        sourceType = SourceType.EXPERT,
                        status = SourceStatus.VERIFIED,
                        title = "Any Title",
                        authorOrOrganisation = null,
                    ),
                )
                fail("Expected NotFoundError")
            } catch (expected: NotFoundError) {
                assertEquals("Source", expected.entityType)
            }
        }

    @Test
    fun updateSourceStatus_updatesStatusWithoutChangingOtherFields() =
        runBlocking {
            val id = createSource(NewSource(sourceType = SourceType.GOVERNMENT, title = "Handbook"))
            updateSourceStatus(id, SourceStatus.VERIFIED)
            val stored = repository.snapshot().single()
            assertEquals(SourceStatus.VERIFIED, stored.status)
            assertEquals("Handbook", stored.title)
            assertEquals(SourceStatus.VERIFIED, repository.statusCalls().single().status)
        }

    @Test
    fun observeSourceUsages_delegatesToRepositoryAndComputesTotalCount() =
        runBlocking {
            val expected =
                SourceUsageSummary(
                    sourceId = "src_99",
                    plantCitations =
                        listOf(
                            SourcePlantCitation("plant_1", "Tomato", SourceRelationship.DIRECT, null),
                        ),
                    measurementCitations =
                        listOf(
                            SourceMeasurementCitation(
                                "meas_1",
                                "g_1",
                                "Home",
                                "s_1",
                                "Bed 1",
                                MeasurementProperty.PH,
                                6.5,
                                QuantityUnit.PH,
                                KnownDate(LocalDate.of(2026, 4, 2)),
                            ),
                        ),
                    experimentCitations =
                        listOf(
                            SourceExperimentCitation("exp_1", "g_1", "Compost Trial", ExperimentStatus.ACTIVE),
                        ),
                )
            val repo =
                object : SourceUsageRepository {
                    override suspend fun getSourceUsages(sourceId: String): SourceUsageSummary =
                        if (sourceId == "src_99") expected else SourceUsageSummary(sourceId = sourceId)
                }
            val useCase = ObserveSourceUsages(repo)
            assertEquals(3, useCase("src_99").totalCount)
            assertEquals(0, useCase("src_other").totalCount)
        }
}
