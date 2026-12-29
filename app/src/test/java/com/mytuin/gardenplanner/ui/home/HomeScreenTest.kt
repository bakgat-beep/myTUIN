package com.mytuin.gardenplanner.ui.home

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.InboxItem
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemRelatedEntityType
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemStatus
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.Season
import com.mytuin.gardenplanner.ui.theme.MyTuinTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], qualifiers = "w411dp-h915dp")
class HomeScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun homeContent_showsLoadingNoGardenAndErrorRetryStates() {
        var retried = false
        var createClicked = false
        var settingsClicked = false
        var currentState by mutableStateOf<HomeUiState>(HomeUiState.Loading)

        composeRule.setContent {
            MyTuinTheme {
                HomeContent(
                    uiState = currentState,
                    onNavigateToCreateGarden = { createClicked = true },
                    onGardenClick = {},
                    onNavigateToSettings = { settingsClicked = true },
                    onRetry = { retried = true },
                )
            }
        }
        composeRule.onNodeWithTag("home_loading_indicator").assertIsDisplayed()

        composeRule.runOnIdle { currentState = HomeUiState.NoGarden }
        composeRule.onNodeWithTag("home_no_garden_state").assertIsDisplayed()
        composeRule.onNodeWithTag("home_empty_settings_button").performClick()
        assertTrue(settingsClicked)
        composeRule.onNodeWithText(context.getString(R.string.home_no_garden_action)).performClick()
        assertTrue(createClicked)

        composeRule.runOnIdle { currentState = HomeUiState.Error }
        composeRule.onNodeWithTag("home_error_state").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.error_retry)).performClick()
        assertTrue(retried)
    }

    @Test
    fun homeContent_usesPluralsShowsSetupProgressAndRoutesCardRows() {
        var clickedInboxId: String? = null
        var clickedPlanId: String? = null
        var clickedExperimentId: String? = null
        var clickedFeedId: String? = null
        var dismissedSetup = false
        var openedInboxAll = false
        var openedPlansAll = false
        var openedExperimentsAll = false
        val inboxItem =
            InboxItem(
                id = "ibx_1",
                gardenId = "g1",
                itemType = InboxItemType.ACTION,
                priority = PlanningPriority.HIGH,
                status = InboxItemStatus.PENDING,
                createdAt = 1_000L,
                updatedAt = 2_000L,
                title = "Water seedlings",
                description = "Top tray looks dry",
                relatedEntityType = InboxItemRelatedEntityType.PLAN,
                relatedEntityId = "p1",
                dueAt = null,
                mutedUntil = null,
            )
        val plan =
            Plan(
                id = "p1",
                gardenId = "g1",
                planType = ActivityType.PLANTING,
                status = PlanningStatus.PLANNED,
                recordStatus = RecordStatus.ACTIVE,
                createdAt = 1_000L,
                updatedAt = 2_000L,
                plannedStart = null,
                plannedEnd = null,
                quantity = null,
                unit = null,
                priority = PlanningPriority.HIGH,
                notes = "North bed",
            )
        val experiment =
            Experiment(
                id = "e1",
                gardenId = "g1",
                name = "Mulch trial",
                question = "Retains moisture?",
                hypothesis = null,
                status = ExperimentStatus.ACTIVE,
                startDate = null,
                endDate = null,
                notes = null,
                createdAt = 1_000L,
                updatedAt = 2_000L,
            )
        val harvestFeed =
            HomeFeedItem(
                id = "harv_1",
                title = "2 kg",
                subtitle = "",
                timestampMillis = 1_700_000_000_000L,
                spaceId = "s1",
                plantInstanceId = "pi1",
                label = HomeFeedLabel.Harvest(quantityText = "2 kg", localDate = LocalDate.of(2024, 1, 5)),
                hasCustomSubtitle = false,
                targetLabel = "North Bed",
            )

        composeRule.setContent {
            MyTuinTheme {
                HomeContent(
                    uiState =
                        HomeUiState.Ready(
                            garden = sampleGarden(),
                            activeSpacesCount = 1,
                            activePlantsCount = 1,
                            currentSeason = Season.SUMMER,
                            setupSteps =
                                listOf(
                                    SetupStepItem(SetupStepKind.LOCATION, isComplete = true),
                                    SetupStepItem(SetupStepKind.GROWING_SPACE, isComplete = false),
                                ),
                            showSetupChecklist = true,
                            priorityInbox = listOf(inboxItem),
                            activePlans = listOf(plan),
                            planTargetSummaries = mapOf("p1" to "North Bed"),
                            activeExperiments = listOf(experiment),
                            recentFeed = listOf(harvestFeed),
                        ),
                    onNavigateToCreateGarden = {},
                    onGardenClick = {},
                    onNavigateToInbox = { openedInboxAll = true },
                    onNavigateToPlanner = { openedPlansAll = true },
                    onNavigateToExperiments = { openedExperimentsAll = true },
                    onInboxItemClick = { clickedInboxId = it.id },
                    onPlanClick = { clickedPlanId = it },
                    onExperimentClick = { clickedExperimentId = it },
                    onFeedItemClick = { clickedFeedId = it.id },
                    onDismissSetup = { dismissedSetup = true },
                )
            }
        }

        composeRule.onNodeWithText("1 space · 1 plant · Season: Summer").assertIsDisplayed()
        composeRule.onNodeWithText("1 of 2 done").assertIsDisplayed()
        composeRule.onNodeWithContentDescription(context.getString(R.string.home_setup_step_done_cd)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(context.getString(R.string.home_setup_step_todo_cd)).assertIsDisplayed()
        composeRule.onNodeWithTag("home_setup_hide_button").performClick()
        assertTrue(dismissedSetup)

        composeRule.onNodeWithTag("home_dashboard").performScrollToNode(hasTestTag("home_inbox_view_all_button"))
        composeRule.onNodeWithTag("home_inbox_view_all_button").performClick()
        assertTrue(openedInboxAll)
        composeRule.onNodeWithTag("home_dashboard").performScrollToNode(hasTestTag("home_inbox_row_ibx_1"))
        composeRule.onNodeWithTag("home_inbox_row_ibx_1").performClick()
        assertEquals("ibx_1", clickedInboxId)

        composeRule.onNodeWithTag("home_dashboard").performScrollToNode(hasTestTag("home_plans_view_all_button"))
        composeRule.onNodeWithTag("home_plans_view_all_button").performClick()
        assertTrue(openedPlansAll)
        composeRule.onNodeWithTag("home_dashboard").performScrollToNode(hasTestTag("home_plan_row_p1"))
        composeRule.onNodeWithTag("home_plan_row_p1").performClick()
        assertEquals("p1", clickedPlanId)

        composeRule.onNodeWithTag("home_dashboard").performScrollToNode(hasTestTag("home_experiments_view_all_button"))
        composeRule.onNodeWithTag("home_experiments_view_all_button").performClick()
        assertTrue(openedExperimentsAll)
        composeRule.onNodeWithTag("home_dashboard").performScrollToNode(hasTestTag("home_experiment_row_e1"))
        composeRule.onNodeWithTag("home_experiment_row_e1").performClick()
        assertEquals("e1", clickedExperimentId)

        composeRule.onNodeWithTag("home_dashboard").performScrollToNode(hasTestTag("home_feed_row_harv_1"))
        composeRule.onNodeWithTag("home_feed_row_harv_1").performClick()
        assertEquals("harv_1", clickedFeedId)
    }

    private fun sampleGarden(): Garden =
        Garden(
            id = "g1",
            name = "Courtyard",
            description = null,
            countryCode = "ZA",
            region = null,
            locality = null,
            latitude = -33.92,
            longitude = 18.42,
            timezone = "UTC",
            hemisphere = Hemisphere.SOUTHERN,
            status = RecordStatus.ACTIVE,
            createdAt = 1_000L,
            updatedAt = 1_000L,
        )
}
