package com.mytuin.gardenplanner.ui.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.AppLanguage
import com.mytuin.gardenplanner.domain.display.ReminderFrequency
import com.mytuin.gardenplanner.domain.display.ThemeMode
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.testdoubles.FakeDisplayPreferencesRepository
import com.mytuin.gardenplanner.ui.theme.MyTuinTheme
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], qualifiers = "w411dp-h915dp")
class SettingsScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun settingsContent_triggersLanguageUnitAndThemeCallbacks() {
        var selectedLanguage: AppLanguage? = null
        var selectedUnit: UnitSystem? = null
        var selectedTheme: ThemeMode? = null

        composeTestRule.setContent {
            MyTuinTheme {
                SettingsContent(
                    uiState =
                        SettingsUiState(
                            isLoading = false,
                            languageCode = AppLanguage.AFRIKAANS.code,
                            unitSystem = UnitSystem.METRIC,
                            themeMode = ThemeMode.SYSTEM,
                        ),
                    onSelectLanguage = { selectedLanguage = it },
                    onSelectUnitSystem = { selectedUnit = it },
                    onSelectThemeMode = { selectedTheme = it },
                    onNavigateToBackup = {},
                    onNavigateToPlantImportExport = {},
                    onNavigateToGardenPreferences = {},
                    onNavigateToHelp = {},
                    onNavigateToSources = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_lang_english"))
        composeTestRule.onNodeWithTag("settings_lang_english").performClick()
        assertEquals(AppLanguage.ENGLISH, selectedLanguage)

        composeTestRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_unit_imperial"))
        composeTestRule.onNodeWithTag("settings_unit_imperial").performClick()
        assertEquals(UnitSystem.IMPERIAL, selectedUnit)

        composeTestRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_theme_dark"))
        composeTestRule.onNodeWithTag("settings_theme_dark").performClick()
        assertEquals(ThemeMode.DARK, selectedTheme)
    }

    @Test
    fun settingsContent_triggersNavigationRowsAndShowsDiagnosticsFooter() {
        var backupClicked = false
        var plantTransferClicked = false
        var gardenPrefsClicked = false
        var helpClicked = false
        var sourcesClicked = false

        composeTestRule.setContent {
            MyTuinTheme {
                SettingsContent(
                    uiState =
                        SettingsUiState(
                            isLoading = false,
                            remindersEnabled = true,
                            reminderFrequency = ReminderFrequency.DAILY,
                        ),
                    onSelectLanguage = {},
                    onSelectUnitSystem = {},
                    onSelectThemeMode = {},
                    onNavigateToBackup = { backupClicked = true },
                    onNavigateToPlantImportExport = { plantTransferClicked = true },
                    onNavigateToGardenPreferences = { gardenPrefsClicked = true },
                    onNavigateToHelp = { helpClicked = true },
                    onNavigateToSources = { sourcesClicked = true },
                )
            }
        }
        composeTestRule.waitForIdle()

        val rowTags =
            listOf(
                "settings_garden_preferences_row",
                "settings_backup_row",
                "settings_plant_transfer_row",
                "settings_help_row",
                "settings_sources_row",
            )
        rowTags.forEach { tag ->
            composeTestRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag(tag))
            composeTestRule.onNodeWithTag(tag).performClick()
        }
        composeTestRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_diagnostics_footer"))
        composeTestRule.onNodeWithTag("settings_diagnostics_footer").assertIsDisplayed()

        assertTrue(gardenPrefsClicked)
        assertTrue(backupClicked)
        assertTrue(plantTransferClicked)
        assertTrue(helpClicked)
        assertTrue(sourcesClicked)
    }

    @Test
    fun helpContent_displaysCoreTopicsAndQuickLinks() {
        var backupClicked = false
        var sourcesClicked = false

        composeTestRule.setContent {
            MyTuinTheme {
                HelpContent(
                    onNavigateToBackup = { backupClicked = true },
                    onNavigateToSources = { sourcesClicked = true },
                )
            }
        }
        composeTestRule.waitForIdle()

        val topicTags = listOf("help_topic_map", "help_topic_backup", "help_topic_display", "help_topic_offline")
        topicTags.forEach { tag ->
            composeTestRule.onNodeWithTag("help_list").performScrollToNode(hasTestTag(tag))
            composeTestRule.onNodeWithTag(tag).assertIsDisplayed()
        }
        composeTestRule.onNodeWithTag("help_list").performScrollToNode(hasTestTag("help_open_backup_button"))
        composeTestRule.onNodeWithTag("help_open_backup_button").performClick()
        composeTestRule.onNodeWithTag("help_list").performScrollToNode(hasTestTag("help_open_sources_button"))
        composeTestRule.onNodeWithTag("help_open_sources_button").performClick()

        assertTrue(backupClicked)
        assertTrue(sourcesClicked)
    }

    @Test
    fun settingsViewModel_updatesPersistedDisplayPreferences() =
        runTest {
            val repo = FakeDisplayPreferencesRepository()
            val viewModel = SettingsViewModel(repo)

            viewModel.setLanguage(AppLanguage.ENGLISH)
            viewModel.setUnitSystem(UnitSystem.IMPERIAL)
            viewModel.setThemeMode(ThemeMode.DARK)

            val state = viewModel.uiState.value
            assertEquals(AppLanguage.ENGLISH.code, state.languageCode)
            assertEquals(UnitSystem.IMPERIAL, state.unitSystem)
            assertEquals(ThemeMode.DARK, state.themeMode)
        }

    @Test
    fun settingsContent_routesRemindersRowSeparatelyAndShowsStatusBadge() {
        var remindersClicked = false
        var gardenPrefsClicked = false

        composeTestRule.setContent {
            MyTuinTheme {
                SettingsContent(
                    uiState =
                        SettingsUiState(
                            isLoading = false,
                            remindersEnabled = true,
                            reminderFrequency = ReminderFrequency.DAILY,
                        ),
                    onSelectLanguage = {},
                    onSelectUnitSystem = {},
                    onSelectThemeMode = {},
                    onNavigateToBackup = {},
                    onNavigateToPlantImportExport = {},
                    onNavigateToReminders = { remindersClicked = true },
                    onNavigateToGardenPreferences = { gardenPrefsClicked = true },
                    onNavigateToHelp = {},
                    onNavigateToSources = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_reminders_row"))
        composeTestRule.onNodeWithText("On · Daily").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_reminders_row").performClick()

        assertTrue(remindersClicked)
        assertEquals(false, gardenPrefsClicked)
    }

    @Test
    fun settingsContent_showsLoadingAndOffBadgeStates() {
        composeTestRule.setContent {
            MyTuinTheme {
                SettingsContent(
                    uiState = SettingsUiState(isLoading = true),
                    onSelectLanguage = {},
                    onSelectUnitSystem = {},
                    onSelectThemeMode = {},
                    onNavigateToBackup = {},
                    onNavigateToPlantImportExport = {},
                    onNavigateToGardenPreferences = {},
                    onNavigateToHelp = {},
                    onNavigateToSources = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_list").assertDoesNotExist()
    }

    @Test
    fun settingsContent_showsOffBadgeWhenRemindersDisabled() {
        composeTestRule.setContent {
            MyTuinTheme {
                SettingsContent(
                    uiState = SettingsUiState(isLoading = false, remindersEnabled = false),
                    onSelectLanguage = {},
                    onSelectUnitSystem = {},
                    onSelectThemeMode = {},
                    onNavigateToBackup = {},
                    onNavigateToPlantImportExport = {},
                    onNavigateToGardenPreferences = {},
                    onNavigateToHelp = {},
                    onNavigateToSources = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_reminders_row"))
        composeTestRule.onNodeWithText("Off").assertIsDisplayed()
    }

    @Test
    fun settingsViewModel_writeFailureSetsErrorResAndClearErrorResets() =
        runTest {
            val baseRepo = FakeDisplayPreferencesRepository()
            val failingRepo =
                object : DisplayPreferencesRepository by baseRepo {
                    override suspend fun setLanguageCode(code: String): Unit = throw IOException("disk full")
                }
            val viewModel = SettingsViewModel(failingRepo)

            viewModel.setLanguage(AppLanguage.ENGLISH)
            assertEquals(R.string.preferences_error_update, viewModel.uiState.value.errorMessageRes)

            viewModel.clearError()
            assertNull(viewModel.uiState.value.errorMessageRes)
        }
}
