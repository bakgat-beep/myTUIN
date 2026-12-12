package com.mytuin.gardenplanner.ui.garden

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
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
class GardenMapSpacePickerUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun growingSpaceChoicePickerDialog_listsCandidatesAndSelectsChosenSpace() {
        var selectedId: String? = null
        var dismissed = false
        val candidates =
            listOf(
                GrowingSpaceCandidateOption("gs_north", "North Bed", GrowingSpaceType.RAISED_BED),
                GrowingSpaceCandidateOption("gs_south", "Herb Planter", GrowingSpaceType.POT),
            )

        composeRule.setContent {
            MyTuinTheme {
                GrowingSpaceChoicePickerDialog(
                    candidates = candidates,
                    onSelectSpace = { selectedId = it },
                    onDismiss = { dismissed = true },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("North Bed").assertIsDisplayed()
        composeRule.onNodeWithText("Herb Planter").assertIsDisplayed()
        composeRule.onNodeWithTag("plant_space_choice_gs_south").performClick()
        composeRule.waitForIdle()

        assertEquals("gs_south", selectedId)
        assertTrue(!dismissed)
    }

    @Test
    fun growingSpaceChoicePickerDialog_cancelDismissesWithoutSelecting() {
        var selectedId: String? = null
        var dismissed = false
        val candidates =
            listOf(
                GrowingSpaceCandidateOption("gs_a", "Bed A", GrowingSpaceType.GARDEN_BED),
                GrowingSpaceCandidateOption("gs_b", "Bed B", GrowingSpaceType.RAISED_BED),
            )

        composeRule.setContent {
            MyTuinTheme {
                GrowingSpaceChoicePickerDialog(
                    candidates = candidates,
                    onSelectSpace = { selectedId = it },
                    onDismiss = { dismissed = true },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("plant_space_choice_cancel").performClick()
        composeRule.waitForIdle()

        assertEquals(null, selectedId)
        assertTrue(dismissed)
    }
}
