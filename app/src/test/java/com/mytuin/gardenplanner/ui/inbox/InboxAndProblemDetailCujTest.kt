package com.mytuin.gardenplanner.ui.inbox

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.InboxItem
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.garden.ProblemObservation
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemRelatedEntityType
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemStatus
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemType
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemEvidenceDirection
import com.mytuin.gardenplanner.domain.vocabulary.ProblemPriority
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.ui.problem.LinkedObservationUi
import com.mytuin.gardenplanner.ui.problem.ProblemDetailContent
import com.mytuin.gardenplanner.ui.problem.ProblemDetailUiState
import com.mytuin.gardenplanner.ui.theme.MyTuinTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class InboxAndProblemDetailCujTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun inboxContent_switchesTabsMutesForSevenDaysAndDismissesItem() {
        val activeItem =
            InboxItem(
                id = "item_1",
                gardenId = "garden_1",
                itemType = InboxItemType.WARNING,
                priority = PlanningPriority.HIGH,
                status = InboxItemStatus.OPEN,
                createdAt = 1_778_371_200_000L,
                updatedAt = 1_778_371_200_000L,
                title = "Frost warning tonight",
                description = "Protect tender seedlings in North Bed",
                relatedEntityType = InboxItemRelatedEntityType.GROWING_SPACE,
                relatedEntityId = "space_bed_1",
                dueAt = null,
                mutedUntil = null,
            )
        val uiState =
            InboxUiState(
                isLoading = false,
                garden = sampleGarden(),
                selectedTab = InboxTab.ACTIVE,
                activeItems = listOf(activeItem),
            )

        var selectedTab: InboxTab? = null
        var mutedItemId: String? = null
        var dismissedItemId: String? = null

        composeTestRule.setContent {
            MyTuinTheme {
                InboxContent(
                    uiState = uiState,
                    onSelectTab = { selectedTab = it },
                    onRefresh = {},
                    onComplete = {},
                    onDismiss = { dismissedItemId = it },
                    onMuteWeek = { mutedItemId = it },
                    onUnmute = {},
                    onReopen = {},
                    onCreateGarden = {},
                    onActionRoute = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("inbox_tab_muted").performClick()
        assertEquals(InboxTab.MUTED, selectedTab)

        composeTestRule.onNodeWithTag("inbox_mute_${activeItem.id}").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("inbox_mute_option_7d").performClick()
        composeTestRule.waitForIdle()
        assertEquals(activeItem.id, mutedItemId)

        composeTestRule.onNodeWithText(context.getString(R.string.inbox_dismiss_action)).performClick()
        assertEquals(activeItem.id, dismissedItemId)
    }

    @Test
    fun problemDetailContent_updatesStatusUnlinksObservationAndRestoresArchivedProblem() {
        val problem =
            Problem(
                id = "prob_1",
                gardenId = "garden_1",
                name = "Powdery Mildew",
                problemType = ProblemCategory.DISEASE,
                status = ProblemStatus.SUSPECTED,
                createdAt = 1L,
                updatedAt = 1L,
                severity = ProblemSeverity.MODERATE,
                confidence = Confidence.MEDIUM,
                recordStatus = RecordStatus.ACTIVE,
                description = "White patches on zucchini leaves",
                areaId = null,
                growingSpaceId = "space_bed_1",
                plantInstanceId = null,
                notes = null,
                priority = ProblemPriority.MEDIUM,
            )
        val obs =
            Observation(
                id = "obs_1",
                activityId = "act_1",
                gardenId = "garden_1",
                observedAt = 1_778_371_200_000L,
                observationType = ObservationType.DISEASE,
                confidence = Confidence.HIGH,
                createdAt = 1L,
                areaId = null,
                growingSpaceId = "space_bed_1",
                spatialObjectId = null,
                plantInstanceId = null,
                structuredValues = null,
                notes = "Spotted after damp evening",
            )
        val linkedObs =
            LinkedObservationUi(
                link = ProblemObservation(problem.id, obs.id, ProblemEvidenceDirection.SUPPORTING, null),
                observation = obs,
            )
        val activeState =
            ProblemDetailUiState(
                isLoading = false,
                problem = problem,
                linkedObservations = listOf(linkedObs),
            )

        val statusChanges = mutableListOf<ProblemStatus>()
        var unlinkedObsId: String? = null
        var openLinkCalled = false
        var restoredCalled = false

        composeTestRule.setContent {
            MyTuinTheme {
                ProblemDetailContent(
                    uiState = activeState,
                    problem = problem,
                    onOpenEdit = {},
                    onOpenLinkObs = { openLinkCalled = true },
                    onOpenQuickLog = {},
                    onEditRecord = {},
                    onSpaceClick = {},
                    onPlantInstanceClick = {},
                    onUpdateStatus = { statusChanges.add(it) },
                    onUnlinkObs = { unlinkedObsId = it },
                    onArchive = {},
                    onRestore = { restoredCalled = true },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText(context.getString(R.string.problems_confirm_action)).performClick()
        composeTestRule.onNodeWithText(context.getString(R.string.problems_mark_resolved)).performClick()
        assertEquals(listOf(ProblemStatus.CONFIRMED, ProblemStatus.RESOLVED), statusChanges)

        composeTestRule.onNodeWithContentDescription(context.getString(R.string.problem_detail_unlink_cd)).performClick()
        assertEquals(obs.id, unlinkedObsId)

        composeTestRule.onNodeWithTag("problem_detail_link_obs_button").performClick()
        assertTrue(openLinkCalled)

        val archivedProblem = problem.copy(recordStatus = RecordStatus.ARCHIVED)
        composeTestRule.setContent {
            MyTuinTheme {
                ProblemDetailContent(
                    uiState = activeState.copy(problem = archivedProblem),
                    problem = archivedProblem,
                    onOpenEdit = {},
                    onOpenLinkObs = {},
                    onOpenQuickLog = {},
                    onEditRecord = {},
                    onSpaceClick = {},
                    onPlantInstanceClick = {},
                    onUpdateStatus = {},
                    onUnlinkObs = {},
                    onArchive = {},
                    onRestore = { restoredCalled = true },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText(context.getString(R.string.problem_detail_archived_banner)).assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(R.string.problem_detail_restore_action)).performClick()
        assertTrue(restoredCalled)
    }

    private fun sampleGarden(): Garden =
        Garden(
            id = "garden_1",
            name = "Home Garden",
            description = null,
            countryCode = "NZ",
            region = null,
            locality = null,
            latitude = null,
            longitude = null,
            timezone = "UTC",
            hemisphere = Hemisphere.SOUTHERN,
            status = RecordStatus.ACTIVE,
            createdAt = 1L,
            updatedAt = 1L,
        )
}
