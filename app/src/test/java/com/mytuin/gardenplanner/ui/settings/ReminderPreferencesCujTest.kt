package com.mytuin.gardenplanner.ui.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.mytuin.gardenplanner.domain.display.ReminderFrequency
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.ui.inbox.InboxContent
import com.mytuin.gardenplanner.ui.inbox.InboxUiState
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
class ReminderPreferencesCujTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun reminderPreferencesCard_togglesCadenceQuietHoursCategoriesAndPermissionBanner() {
        var state by mutableStateOf(
            GardenPreferencesUiState(
                isLoading = false,
                remindersEnabled = false,
                hasNotificationPermission = false,
            ),
        )
        var openedSettings = false
        var checkedNow = false

        composeTestRule.setContent {
            MyTuinTheme {
                GardenPreferencesContent(
                    uiState = state,
                    onSetPriority = { _, _ -> },
                    onSetPlantPref = { _, _ -> },
                    onToggleReminders = { enabled -> state = state.copy(remindersEnabled = enabled) },
                    onSelectReminderFrequency = { freq -> state = state.copy(reminderFrequency = freq) },
                    onSetQuietHours = { enabled, start, end ->
                        state = state.copy(quietHoursEnabled = enabled, quietHoursStartHour = start, quietHoursEndHour = end)
                    },
                    onToggleReminderCategory = { type ->
                        val updated =
                            if (type.id in state.disabledReminderCategories) {
                                state.disabledReminderCategories - type.id
                            } else {
                                state.disabledReminderCategories + type.id
                            }
                        state = state.copy(disabledReminderCategories = updated)
                    },
                    onOpenNotificationSettings = { openedSettings = true },
                    onCheckRemindersNow = { checkedNow = true },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("pref_reminders_switch").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(state.remindersEnabled)

        composeTestRule.onNodeWithTag("pref_reminders_permission_banner").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("pref_open_notification_settings").performClick()
        assertTrue(openedSettings)

        composeTestRule.onNodeWithTag("pref_reminder_freq_${ReminderFrequency.WEEKLY.id}").performScrollTo().performClick()
        assertEquals(ReminderFrequency.WEEKLY, state.reminderFrequency)

        composeTestRule.onNodeWithTag("pref_edit_quiet_hours_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("quiet_start_hour_22").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("quiet_end_hour_8").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("quiet_hours_save_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(22, state.quietHoursStartHour)
        assertEquals(8, state.quietHoursEndHour)

        composeTestRule.onNodeWithTag("pref_reminder_category_${InboxItemType.WARNING.id}").performScrollTo().performClick()
        assertTrue(InboxItemType.WARNING.id in state.disabledReminderCategories)

        composeTestRule.onNodeWithTag("pref_check_reminders_now_button").performScrollTo().performClick()
        assertTrue(checkedNow)
    }

    @Test
    fun inboxHeader_displaysReminderSettingsShortcut() {
        var navigatedToPreferences = false
        val garden =
            Garden(
                id = "garden-1",
                name = context.applicationInfo.packageName,
                description = null,
                countryCode = "ZA",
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

        composeTestRule.setContent {
            MyTuinTheme {
                InboxContent(
                    uiState = InboxUiState(isLoading = false, garden = garden),
                    onSelectTab = {},
                    onRefresh = {},
                    onComplete = {},
                    onDismiss = {},
                    onMuteWeek = {},
                    onUnmute = {},
                    onReopen = {},
                    onCreateGarden = {},
                    onActionRoute = {},
                    onNavigateToPreferences = { navigatedToPreferences = true },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("inbox_reminder_settings_button").performClick()
        assertTrue(navigatedToPreferences)
    }
}
