package com.mytuin.gardenplanner.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.mytuin.gardenplanner.BuildConfig
import com.mytuin.gardenplanner.data.database.GARDEN_DATABASE_VERSION
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.ui.components.EmptyState
import com.mytuin.gardenplanner.ui.components.ErrorState
import com.mytuin.gardenplanner.ui.garden.CreateGardenContent
import com.mytuin.gardenplanner.ui.garden.CreateGardenUiState
import com.mytuin.gardenplanner.ui.home.HomeContent
import com.mytuin.gardenplanner.ui.home.HomeUiState
import com.mytuin.gardenplanner.ui.navigation.MyTuinNavHost
import com.mytuin.gardenplanner.ui.theme.MyTuinTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], qualifiers = "w411dp-h915dp")
class CoreShellAndGardenUiCujTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun shellNavigationFabTouchTargetsAndDiagnosticsRender() {
        composeRule.setContent {
            MyTuinTheme {
                MyTuinNavHost(
                    homeScreenContent = { _, _ ->
                        HomeContent(
                            uiState = HomeUiState.NoGarden,
                            onNavigateToCreateGarden = {},
                            onGardenClick = {},
                        )
                    },
                )
            }
        }
        composeRule.waitForIdle()

        listOf("Home", "Garden", "Plants", "Planner", "Inbox").forEach { label ->
            composeRule
                .onAllNodesWithText(label)
                .onFirst()
                .assertIsDisplayed()
                .assertHeightIsAtLeast(48.dp)
                .assertWidthIsAtLeast(48.dp)
        }
        composeRule
            .onNodeWithContentDescription("Add")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()

        listOf("Plant", "Water", "Harvest", "Observe", "Feed", "Prune", "Intervention").forEach { option ->
            composeRule.onAllNodesWithText(option).onFirst().assertIsDisplayed()
        }
        composeRule.onNodeWithText(BuildConfig.VERSION_NAME, substring = true).assertIsDisplayed()
        composeRule.onNodeWithText(GARDEN_DATABASE_VERSION.toString(), substring = true).assertIsDisplayed()
    }

    @Test
    fun homeEmptyAndErrorStatesInvokeCallbacks() {
        var createClicks = 0
        var retries = 0
        var stage by mutableStateOf(0)
        composeRule.setContent {
            MyTuinTheme {
                when (stage) {
                    0 ->
                        HomeContent(
                            uiState =
                                HomeUiState.Ready(
                                    Garden(
                                        id = "g1",
                                        name = "Back Garden",
                                        description = "Main vegetable plot",
                                        countryCode = null,
                                        region = null,
                                        locality = null,
                                        latitude = null,
                                        longitude = null,
                                        timezone = null,
                                        hemisphere = Hemisphere.SOUTHERN,
                                        status = RecordStatus.DRAFT,
                                        createdAt = 1L,
                                        updatedAt = 1L,
                                    ),
                                ),
                            onNavigateToCreateGarden = { createClicks++ },
                            onGardenClick = {},
                        )
                    1 ->
                        EmptyState(
                            title = "Nothing yet",
                            description = "Add items",
                            actionLabel = "Add",
                            onAction = { createClicks++ },
                        )
                    else ->
                        ErrorState(message = "Load failed", onRetry = { retries++ })
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Back Garden").assertIsDisplayed()
        composeRule.onNodeWithText("Main vegetable plot").assertIsDisplayed()

        composeRule.runOnIdle { stage = 1 }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Add").performClick()
        assertEquals(1, createClicks)

        composeRule.runOnIdle { stage = 2 }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Load failed").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").performClick()
        assertEquals(1, retries)
    }

    @Test
    fun createGardenContentValidatesAndDispatchesInput() {
        var typedName = ""
        var saveClicks = 0
        var isSaving by mutableStateOf(false)
        composeRule.setContent {
            MyTuinTheme {
                CreateGardenContent(
                    uiState = CreateGardenUiState(isSaving = isSaving),
                    onNameChange = { typedName = it },
                    onDescriptionChange = {},
                    onSave = { saveClicks++ },
                    onCancel = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Garden name").performTextInput("Sunny Patch")
        assertEquals("Sunny Patch", typedName)
        composeRule.onNodeWithText("Save").performClick()
        assertEquals(1, saveClicks)

        composeRule.runOnIdle { isSaving = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Cancel").assertIsNotEnabled()
    }
}
