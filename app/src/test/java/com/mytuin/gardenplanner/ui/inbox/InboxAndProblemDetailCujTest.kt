package com.mytuin.gardenplanner.ui.inbox

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
@Config(sdk = [30], qualifiers = "w411dp-h915dp")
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
                status = InboxItemStatus.PENDING,
                createdAt = 1_778_371_200_000L,
                updatedAt = 1_778_371_200_000L,
                title = "Frost warning tonight",
                description = "Protect tender seedlings in North Bed",
                relatedEntityType = InboxItemRelatedEntityType.OBSERVATION,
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
    fun inboxContent_displaysTabCounts_refreshingIndicator_andFilteredEmptyState() {
        composeTestRule.setContent {
            MyTuinTheme {
                InboxContent(
                    uiState =
                        InboxUiState(
                            isLoading = false,
                            garden = sampleGarden(),
                            selectedTab = InboxTab.ACTIVE,
                            activeFilteredByMutesCount = 2,
                            mutedCategoryIds = setOf(InboxItemType.WARNING.id),
                            isRefreshing = true,
                        ),
                    onSelectTab = {},
                    onRefresh = {},
                    onComplete = {},
                    onDismiss = {},
                    onMuteWeek = {},
                    onUnmute = {},
                    onReopen = {},
                    onCreateGarden = {},
                    onActionRoute = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText(context.getString(R.string.inbox_tab_active, 0)).assertIsDisplayed()
        composeTestRule.onNodeWithTag("inbox_refreshing_indicator").assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(R.string.inbox_empty_active_filtered_description, 2)).assertIsDisplayed()
    }

    @Test
    fun inboxContent_showsLoadErrorWithRetryInsteadOfNoGardenEmptyState() {
        var retried = false
        composeTestRule.setContent {
            MyTuinTheme {
                InboxContent(
                    uiState = InboxUiState(isLoading = false, loadFailed = true, garden = null),
                    onSelectTab = {},
                    onRefresh = {},
                    onRetryLoad = { retried = true },
                    onComplete = {},
                    onDismiss = {},
                    onMuteWeek = {},
                    onUnmute = {},
                    onReopen = {},
                    onCreateGarden = {},
                    onActionRoute = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("inbox_load_error_state").assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(R.string.error_retry)).performClick()
        assertTrue(retried)
    }

    @Test
    fun inboxContent_historyTabShowsCompletedBadgeAndLocalizedGeneratedTitle() {
        val completedItem =
            InboxItem(
                id = "item_done",
                gardenId = "garden_1",
                itemType = InboxItemType.INFORMATION_REQUEST,
                priority = PlanningPriority.HIGH,
                status = InboxItemStatus.COMPLETED,
                createdAt = 1_778_371_200_000L,
                updatedAt = 1_778_371_200_000L,
                title = "Legacy English Title",
                description = "Legacy English Desc",
                relatedEntityType = null,
                relatedEntityId = "rule:garden_location",
                dueAt = null,
                mutedUntil = null,
            )
        composeTestRule.setContent {
            MyTuinTheme {
                InboxContent(
                    uiState =
                        InboxUiState(
                            isLoading = false,
                            garden = sampleGarden(),
                            selectedTab = InboxTab.HISTORY,
                            historyItems = listOf(completedItem),
                        ),
                    onSelectTab = {},
                    onRefresh = {},
                    onComplete = {},
                    onDismiss = {},
                    onMuteWeek = {},
                    onUnmute = {},
                    onReopen = {},
                    onCreateGarden = {},
                    onActionRoute = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText(context.getString(R.string.inbox_gen_location_title)).assertIsDisplayed()
        composeTestRule.onNodeWithTag("inbox_history_badge_item_done").assertIsDisplayed()
    }

    @Test
    fun routeInboxItem_deepLinksToPlanProblemExperimentAndSpacePlanner() {
        val routed = mutableListOf<String>()
        fun route(item: InboxItem) =
            routeInboxItem(
                item = item,
                gardenId = "g1",
                spaceId = null,
                onNavigateToGardenDetail = { routed.add("garden:$it") },
                onNavigateToPlanner = { routed.add("planner") },
                onNavigateToPlannerForSpace = { routed.add("planner:$it") },
                onNavigateToPlanDetail = { routed.add("plan:$it") },
                onNavigateToProblemDetail = { routed.add("problem:$it") },
                onNavigateToPlants = { routed.add("plants") },
                onNavigateToSoil = { routed.add("soil:$it") },
                onNavigateToExperiments = { routed.add("exp:$it") },
                onNavigateToSpaceDetail = { routed.add("space:$it") },
            )
        val base =
            InboxItem(
                id = "i1",
                gardenId = "g1",
                itemType = InboxItemType.ACTION,
                priority = PlanningPriority.NORMAL,
                status = InboxItemStatus.PENDING,
                createdAt = 1L,
                updatedAt = 1L,
                title = null,
                description = null,
                relatedEntityType = null,
                relatedEntityId = null,
                dueAt = null,
                mutedUntil = null,
            )

        route(base.copy(relatedEntityType = InboxItemRelatedEntityType.PLAN, relatedEntityId = "rule:plan_overdue:p1"))
        route(base.copy(relatedEntityType = InboxItemRelatedEntityType.PLAN, relatedEntityId = "p2"))
        route(base.copy(relatedEntityType = InboxItemRelatedEntityType.PROBLEM, relatedEntityId = "prob1"))
        route(base.copy(relatedEntityType = InboxItemRelatedEntityType.EXPERIMENT, relatedEntityId = "exp1"))
        route(base.copy(relatedEntityId = "rule:rotation:bed_a:Solanaceae"))

        assertEquals(
            listOf("plan:p1", "plan:p2", "problem:prob1", "exp:exp1", "planner:bed_a"),
            routed,
        )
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
                confidence = Confidence.MODERATE,
                recordStatus = RecordStatus.ACTIVE,
                description = "White patches on zucchini leaves",
                areaId = null,
                growingSpaceId = "space_bed_1",
                plantInstanceId = null,
                notes = null,
                priority = ProblemPriority.MODERATE,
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
                link = ProblemObservation(problem.id, obs.id, ProblemEvidenceDirection.SUPPORTS, null),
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
        var isArchived by mutableStateOf(false)

        composeTestRule.setContent {
            val shownProblem = if (isArchived) problem.copy(recordStatus = RecordStatus.ARCHIVED) else problem
            MyTuinTheme {
                ProblemDetailContent(
                    uiState = activeState.copy(problem = shownProblem),
                    problem = shownProblem,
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

        composeTestRule.onNodeWithText(context.getString(R.string.problems_confirm_action)).performScrollTo().performClick()
        composeTestRule.onNodeWithText(context.getString(R.string.problems_mark_resolved)).performScrollTo().performClick()
        assertEquals(listOf(ProblemStatus.CONFIRMED, ProblemStatus.RESOLVED), statusChanges)

        composeTestRule.onNodeWithContentDescription(context.getString(R.string.problem_detail_unlink_cd)).performScrollTo().performClick()
        assertEquals(obs.id, unlinkedObsId)

        composeTestRule.onNodeWithTag("problem_detail_link_obs_button").performScrollTo().performClick()
        assertTrue(openLinkCalled)

        isArchived = true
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
