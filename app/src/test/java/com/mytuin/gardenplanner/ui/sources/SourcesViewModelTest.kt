package com.mytuin.gardenplanner.ui.sources

import androidx.lifecycle.SavedStateHandle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.model.garden.SourceMeasurementCitation
import com.mytuin.gardenplanner.domain.model.garden.SourcePlantCitation
import com.mytuin.gardenplanner.domain.model.garden.SourceUsageSummary
import com.mytuin.gardenplanner.domain.repository.SourceUsageRepository
import com.mytuin.gardenplanner.domain.usecases.source.CreateSource
import com.mytuin.gardenplanner.domain.usecases.source.ObserveSourceUsages
import com.mytuin.gardenplanner.domain.usecases.source.UpdateSource
import com.mytuin.gardenplanner.domain.usecases.source.UpdateSourceStatus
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
import com.mytuin.gardenplanner.ui.navigation.Routes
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
class SourcesViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val clock = FakeClock(1_700_000_000_000L)
    private val idGen = FakeIdGenerator()
    private lateinit var sourceRepo: FakeSourceRepository
    private val usageMap = mutableMapOf<String, SourceUsageSummary>()
    private val usageRepo =
        object : SourceUsageRepository {
            override suspend fun getSourceUsages(sourceId: String): SourceUsageSummary =
                usageMap[sourceId] ?: SourceUsageSummary(sourceId = sourceId)
        }

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        sourceRepo = FakeSourceRepository()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun buildVm(initialSourceId: String? = null): SourcesViewModel {
        val handle =
            if (initialSourceId != null) {
                SavedStateHandle(mapOf(Routes.SOURCES_ARG_SOURCE_ID to initialSourceId))
            } else {
                SavedStateHandle()
            }
        return SourcesViewModel(
            savedStateHandle = handle,
            sourceRepository = sourceRepo,
            createSource = CreateSource(sourceRepo, idGen, clock),
            updateSource = UpdateSource(sourceRepo),
            updateSourceStatus = UpdateSourceStatus(sourceRepo),
            observeSourceUsages = ObserveSourceUsages(usageRepo),
        )
    }

    @Test
    fun filters_by_search_type_and_status_and_clears_filters() =
        runTest(dispatcher) {
            sourceRepo.insert(sampleSource("s1", "RHS Pruning Manual", SourceType.EXPERT, SourceStatus.VERIFIED, author = "RHS"))
            sourceRepo.insert(
                sampleSource("s2", "Soil Probe Calibration", SourceType.GOVERNMENT, SourceStatus.UNVERIFIED, notes = "Lab kit"),
            )
            usageMap["s1"] =
                SourceUsageSummary(
                    sourceId = "s1",
                    plantCitations =
                        listOf(
                            SourcePlantCitation("p_1", "Apple", SourceRelationship.DIRECT, null),
                        ),
                )

            val vm = buildVm()
            advanceUntilIdle()

            assertFalse(vm.uiState.value.isLoading)
            assertEquals(2, vm.uiState.value.filteredSources.size)
            assertEquals(1, vm.uiState.value.usageCounts["s1"])

            vm.onSearchQueryChanged("lab kit")
            assertEquals(
                listOf("s2"),
                vm.uiState.value.filteredSources
                    .map { it.id },
            )

            vm.onSearchQueryChanged("")
            vm.onTypeFilterSelected(SourceType.EXPERT)
            assertEquals(
                listOf("s1"),
                vm.uiState.value.filteredSources
                    .map { it.id },
            )

            // Selecting same type again toggles it off
            vm.onTypeFilterSelected(SourceType.EXPERT)
            assertEquals(2, vm.uiState.value.filteredSources.size)

            vm.onStatusFilterSelected(SourceStatus.UNVERIFIED)
            assertEquals(
                listOf("s2"),
                vm.uiState.value.filteredSources
                    .map { it.id },
            )

            vm.clearFilters()
            assertEquals(2, vm.uiState.value.filteredSources.size)
            assertEquals("", vm.uiState.value.searchQuery)
            assertNull(vm.uiState.value.selectedTypeFilter)
            assertNull(vm.uiState.value.selectedStatusFilter)
        }

    @Test
    fun validates_blank_create_saves_new_and_updates_existing_source_and_status() =
        runTest(dispatcher) {
            val vm = buildVm()
            advanceUntilIdle()

            vm.openCreateEditor()
            assertTrue(vm.uiState.value.isEditorOpen)

            vm.saveSource(
                existingId = null,
                title = "  ",
                authorOrOrganisation = "",
                sourceType = SourceType.USER,
                status = SourceStatus.UNVERIFIED,
                publicationDate = null,
                accessDate = null,
                url = "",
                geographicScope = null,
                hemisphere = null,
                context = "",
                notes = "",
            )
            assertEquals(R.string.source_editor_error_title_or_author, vm.uiState.value.errorMessageRes)
            assertTrue(vm.uiState.value.isEditorOpen)

            vm.saveSource(
                existingId = null,
                title = "Compost Extension Bulletin",
                authorOrOrganisation = "Agri Dept",
                sourceType = SourceType.EXTENSION_SERVICE,
                status = SourceStatus.PARTIALLY_VERIFIED,
                publicationDate = KnownDate(LocalDate.of(2025, 4, 1)),
                accessDate = null,
                url = "https://ext.example.org/compost",
                geographicScope = GeographicScope.REGION,
                hemisphere = Hemisphere.SOUTHERN,
                context = "Western Cape",
                notes = "Section 3",
            )
            advanceUntilIdle()

            assertFalse(vm.uiState.value.isEditorOpen)
            val created = sourceRepo.snapshot().single()
            assertEquals("Compost Extension Bulletin", created.title)
            assertEquals(SourceStatus.PARTIALLY_VERIFIED, created.status)

            vm.openDetail(created)
            advanceUntilIdle()
            assertEquals(
                created.id,
                vm.uiState.value.detail
                    ?.source
                    ?.id,
            )

            vm.openEditEditor(created)
            vm.saveSource(
                existingId = created.id,
                title = "Updated Compost Bulletin",
                authorOrOrganisation = "Agri Dept",
                sourceType = SourceType.GOVERNMENT,
                status = SourceStatus.VERIFIED,
                publicationDate = created.publicationDate,
                accessDate = KnownDate(LocalDate.of(2026, 2, 1)),
                url = created.url.orEmpty(),
                geographicScope = GeographicScope.COUNTRY,
                hemisphere = Hemisphere.SOUTHERN,
                context = "National",
                notes = "Verified edition",
            )
            advanceUntilIdle()

            val updated = sourceRepo.snapshot().single()
            assertEquals("Updated Compost Bulletin", updated.title)
            assertEquals(SourceType.GOVERNMENT, updated.sourceType)
            assertEquals(SourceStatus.VERIFIED, updated.status)

            vm.changeSourceStatus(updated.id, SourceStatus.OUTDATED)
            advanceUntilIdle()
            assertEquals(SourceStatus.OUTDATED, sourceRepo.snapshot().single().status)
            assertEquals(
                SourceStatus.OUTDATED,
                vm.uiState.value.detail
                    ?.source
                    ?.status,
            )
        }

    @Test
    fun savedStateHandle_initialSourceId_auto_opens_detail_with_usages() =
        runTest(dispatcher) {
            sourceRepo.insert(sampleSource("src_focus", "Seed Catalog", SourceType.COMMUNITY, SourceStatus.VERIFIED))
            usageMap["src_focus"] =
                SourceUsageSummary(
                    sourceId = "src_focus",
                    measurementCitations =
                        listOf(
                            SourceMeasurementCitation(
                                measurementId = "m_1",
                                gardenId = "g_1",
                                gardenName = "Home",
                                spaceId = "s_1",
                                spaceName = "Bed A",
                                property = MeasurementProperty.PH,
                                value = 6.2,
                                unit = QuantityUnit.PH,
                                measuredAt = KnownDate(LocalDate.of(2026, 1, 5)),
                            ),
                        ),
                )

            val vm = buildVm(initialSourceId = "src_focus")
            advanceUntilIdle()

            val detail = vm.uiState.value.detail
            assertNotNull(detail)
            assertEquals("src_focus", detail?.source?.id)
            assertFalse(detail!!.isLoadingUsages)
            assertEquals(1, detail.usages.totalCount)

            vm.dismissDetail()
            assertNull(vm.uiState.value.detail)
        }

    private fun sampleSource(
        id: String,
        title: String,
        type: SourceType,
        status: SourceStatus,
        author: String? = null,
        notes: String? = null,
    ) = Source(
        id = id,
        sourceType = type,
        status = status,
        createdAt = 1_700_000_000_000L,
        title = title,
        authorOrOrganisation = author,
        publicationDate = null,
        accessDate = null,
        url = null,
        geographicScope = null,
        hemisphere = null,
        context = null,
        notes = notes,
    )
}
