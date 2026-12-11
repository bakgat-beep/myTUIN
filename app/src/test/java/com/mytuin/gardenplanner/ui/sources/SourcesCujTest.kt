package com.mytuin.gardenplanner.ui.sources

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.model.garden.SourceExperimentCitation
import com.mytuin.gardenplanner.domain.model.garden.SourceMeasurementCitation
import com.mytuin.gardenplanner.domain.model.garden.SourcePlantCitation
import com.mytuin.gardenplanner.domain.model.garden.SourceRecommendationCitation
import com.mytuin.gardenplanner.domain.model.garden.SourceUsageSummary
import com.mytuin.gardenplanner.domain.model.recommendation.Recommendation
import com.mytuin.gardenplanner.domain.model.recommendation.RecommendationEvidence
import com.mytuin.gardenplanner.domain.repository.SourceUsageRepository
import com.mytuin.gardenplanner.domain.usecases.recommendation.RecommendationSnapshot
import com.mytuin.gardenplanner.domain.usecases.recommendation.ResolvedRecommendationEvidence
import com.mytuin.gardenplanner.domain.usecases.source.CreateSource
import com.mytuin.gardenplanner.domain.usecases.source.ObserveSourceUsages
import com.mytuin.gardenplanner.domain.usecases.source.UpdateSource
import com.mytuin.gardenplanner.domain.usecases.source.UpdateSourceStatus
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceRole
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationSubjectType
import com.mytuin.gardenplanner.domain.vocabulary.SourceRelationship
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceType
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import com.mytuin.gardenplanner.testdoubles.FakeSourceRepository
import com.mytuin.gardenplanner.ui.planner.RecommendationSnapshotDialog
import com.mytuin.gardenplanner.ui.theme.MyTuinTheme
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], qualifiers = "w411dp-h915dp")
class SourcesCujTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun sourcesScreen_filters_creates_and_opens_detail_with_clickable_usages() {
        val sourceRepo = FakeSourceRepository()
        runBlocking {
            sourceRepo.insert(
                Source(
                    id = "src_1",
                    sourceType = SourceType.EXPERT,
                    status = SourceStatus.VERIFIED,
                    createdAt = 1_700_000_000_000L,
                    title = "No-Dig Organic Bed Guide",
                    authorOrOrganisation = "Charles Dowding",
                    publicationDate = KnownDate(LocalDate.of(2020, 3, 1)),
                    accessDate = null,
                    url = "https://example.org/nodig",
                    geographicScope = null,
                    hemisphere = null,
                    context = null,
                    notes = "Compost mulch depth notes",
                ),
            )
            sourceRepo.insert(
                Source(
                    id = "src_2",
                    sourceType = SourceType.GOVERNMENT,
                    status = SourceStatus.UNVERIFIED,
                    createdAt = 1_700_000_001_000L,
                    title = "Regional Frost Almanac",
                    authorOrOrganisation = "Weather Bureau",
                    publicationDate = null,
                    accessDate = null,
                    url = null,
                    geographicScope = null,
                    hemisphere = null,
                    context = null,
                    notes = null,
                ),
            )
        }
        val usageRepo =
            object : SourceUsageRepository {
                override suspend fun getSourceUsages(sourceId: String): SourceUsageSummary =
                    if (sourceId == "src_1") {
                        SourceUsageSummary(
                            sourceId = "src_1",
                            plantCitations =
                                listOf(
                                    SourcePlantCitation(
                                        plantId = "p_kale",
                                        plantName = "Kale",
                                        relationship = SourceRelationship.DIRECT,
                                        notes = null,
                                    ),
                                ),
                            measurementCitations =
                                listOf(
                                    SourceMeasurementCitation(
                                        measurementId = "m_1",
                                        gardenId = "g_1",
                                        gardenName = "Home",
                                        spaceId = "space_bed_1",
                                        spaceName = "Bed 1",
                                        property = MeasurementProperty.PH,
                                        value = 6.5,
                                        unit = QuantityUnit.PH,
                                        measuredAt = KnownDate(LocalDate.of(2026, 3, 12)),
                                    ),
                                ),
                            recommendationCitations =
                                listOf(
                                    SourceRecommendationCitation(
                                        recommendationId = "rec_1",
                                        gardenId = "g_1",
                                        subjectType = RecommendationSubjectType.PLANT,
                                        subjectId = "p_kale",
                                        subjectLabel = "Kale",
                                        overallResult = "Good match",
                                        role = RecommendationEvidenceRole.SUPPORTS,
                                    ),
                                ),
                            experimentCitations =
                                listOf(
                                    SourceExperimentCitation(
                                        experimentId = "exp_1",
                                        gardenId = "g_1",
                                        name = "Mulch Depth Trial",
                                        status = ExperimentStatus.ACTIVE,
                                    ),
                                ),
                        )
                    } else {
                        SourceUsageSummary(sourceId = sourceId)
                    }
            }
        val clock = FakeClock(1_700_000_002_000L)
        val vm =
            SourcesViewModel(
                savedStateHandle = SavedStateHandle(),
                sourceRepository = sourceRepo,
                createSource = CreateSource(sourceRepo, FakeIdGenerator(), clock),
                updateSource = UpdateSource(sourceRepo),
                updateSourceStatus = UpdateSourceStatus(sourceRepo),
                observeSourceUsages = ObserveSourceUsages(usageRepo),
            )

        var clickedPlantId: String? = null
        var clickedSpaceId: String? = null
        var openedDecisionHistory = false
        var openedExperiments = false

        composeTestRule.setContent {
            MyTuinTheme {
                SourcesScreen(
                    onNavigateBack = {},
                    onPlantClick = { clickedPlantId = it },
                    onSpaceClick = { clickedSpaceId = it },
                    onOpenDecisionHistory = { openedDecisionHistory = true },
                    onOpenExperiments = { openedExperiments = true },
                    viewModel = vm,
                )
            }
        }
        composeTestRule.waitForIdle()

        // Both cards visible initially
        composeTestRule.onNodeWithTag("source_card_src_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("source_card_src_2").assertIsDisplayed()

        // Create a new source via FAB + Editor Dialog
        composeTestRule.onNodeWithTag("sources_add_fab").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("source_editor_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("source_editor_title_input").performTextInput("Extension Tomato Circular")
        composeTestRule.onNodeWithTag("source_editor_author_input").performTextInput("State University")
        composeTestRule.onNodeWithTag("source_editor_save_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Extension Tomato Circular").assertIsDisplayed()

        // Filter by Verified status chip
        composeTestRule.onNodeWithTag("sources_filter_status_verified").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("source_card_src_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("source_card_src_2").assertDoesNotExist()

        // Open detail sheet and inspect usages
        composeTestRule.onNodeWithTag("source_card_src_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("source_detail_dialog").assertIsDisplayed()

        composeTestRule.onNodeWithTag("source_usage_exp_exp_1").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(openedExperiments)

        // Re-open detail and click plant backlink
        composeTestRule.onNodeWithTag("source_card_src_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("source_usage_plant_p_kale").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals("p_kale", clickedPlantId)

        // Re-open detail and click measurement space backlink
        composeTestRule.onNodeWithTag("source_card_src_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("source_usage_meas_m_1").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals("space_bed_1", clickedSpaceId)

        // Re-open detail and click recommendation backlink
        composeTestRule.onNodeWithTag("source_card_src_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("source_usage_rec_rec_1").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(openedDecisionHistory)
    }

    @Test
    fun recommendationSnapshotDialog_displays_resolved_source_evidence_and_navigates_on_click() {
        val rec =
            Recommendation(
                id = "rec_ev_1",
                gardenId = "g_1",
                createdAt = 1_700_000_000_000L,
                subjectType = RecommendationSubjectType.PLANT,
                subjectId = "p_tomato",
                recommendationType = ActivityType.PLANTING,
                status = RecommendationStatus.RECOMMENDED,
                confidence = Confidence.HIGH,
                overallResult = "Optimal warm-season planting",
                expiresAt = null,
                context = "growing_space:s_1",
                notes = null,
            )
        val evidenceItem =
            RecommendationEvidence(
                id = "ev_1",
                recommendationId = rec.id,
                sourceType = RecommendationEvidenceSourceType.SOURCE,
                sourceId = "src_hort_42",
                role = RecommendationEvidenceRole.SUPPORTS,
                notes = "Confirmed 60 cm tomato spacing",
            )
        val snapshot =
            RecommendationSnapshot(
                recommendation = rec,
                subjectLabel = "Tomato",
                spaceId = "s_1",
                spaceName = "South Bed",
                factors = emptyList(),
                evidence = listOf(evidenceItem),
                decisions = emptyList(),
                resolvedEvidence =
                    listOf(
                        ResolvedRecommendationEvidence(
                            evidence = evidenceItem,
                            title = "University Vegetable Spacing Guide",
                            sourceStatus = SourceStatus.VERIFIED,
                            targetSourceId = "src_hort_42",
                        ),
                    ),
            )

        var openedSourceId: String? = null
        composeTestRule.setContent {
            MyTuinTheme {
                RecommendationSnapshotDialog(
                    snapshot = snapshot,
                    zoneId = ZoneOffset.UTC,
                    nowMillis = 1_700_000_000_000L,
                    onDismiss = {},
                    onOpenSource = { openedSourceId = it },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("rec_snapshot_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("University Vegetable Spacing Guide").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Confirmed 60 cm tomato spacing").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("rec_evidence_source_src_hort_42").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals("src_hort_42", openedSourceId)
    }
}
