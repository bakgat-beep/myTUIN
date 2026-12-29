package com.mytuin.gardenplanner.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.mytuin.gardenplanner.BuildConfig
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.data.database.GARDEN_DATABASE_VERSION
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.NewGardenLocation
import com.mytuin.gardenplanner.domain.model.location.Country
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.ui.components.EmptyState
import com.mytuin.gardenplanner.ui.components.ErrorState
import com.mytuin.gardenplanner.ui.garden.CreateGardenContent
import com.mytuin.gardenplanner.ui.garden.CreateGardenUiState
import com.mytuin.gardenplanner.ui.garden.EditGardenLocationContent
import com.mytuin.gardenplanner.ui.garden.GardenDetailContent
import com.mytuin.gardenplanner.ui.garden.GardenDetailUiState
import com.mytuin.gardenplanner.ui.settings.DiagnosticsFooter
import com.mytuin.gardenplanner.ui.home.HomeContent
import com.mytuin.gardenplanner.ui.home.HomeUiState
import com.mytuin.gardenplanner.ui.home.SetupStepItem
import com.mytuin.gardenplanner.ui.home.SetupStepKind
import com.mytuin.gardenplanner.ui.navigation.Destination
import com.mytuin.gardenplanner.ui.navigation.MyTuinNavHost
import com.mytuin.gardenplanner.ui.navigation.Routes
import com.mytuin.gardenplanner.ui.navigation.ShellBottomBar
import com.mytuin.gardenplanner.ui.theme.MyTuinTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], qualifiers = "w411dp-h915dp")
class CoreShellAndGardenUiCujTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()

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
        composeRule.onNodeWithText(BuildConfig.VERSION_NAME, substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("schema ${GARDEN_DATABASE_VERSION}", substring = true).assertDoesNotExist()
    }

    @Test
    fun shellBottomBarSwitchesTabsAndSystemBackPopsSecondaryDestination() {
        composeRule.setContent {
            val navController = rememberNavController()
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val isTopLevel =
                Destination.all.any { dest ->
                    navBackStackEntry?.destination?.hierarchy?.any { it.route == dest.route } == true
                }
            MyTuinTheme {
                Scaffold(
                    bottomBar = { if (isTopLevel) ShellBottomBar(navController, navBackStackEntry) },
                ) { padding ->
                    Box(modifier = Modifier.padding(padding)) {
                        NavHost(navController = navController, startDestination = Destination.Home.route) {
                            composable(Destination.Home.route) { Text("Screen Home") }
                            composable(Destination.Garden.route) {
                                Button(
                                    onClick = { navController.navigate(Routes.CREATE_GARDEN) },
                                    modifier = Modifier.testTag("open_secondary_route"),
                                ) {
                                    Text("Open Secondary")
                                }
                            }
                            composable(Destination.Plants.route) { Text("Screen Plants") }
                            composable(Destination.Planner.route) { Text("Screen Planner") }
                            composable(Destination.Inbox.route) { Text("Screen Inbox") }
                            composable(Routes.CREATE_GARDEN) { Text("Secondary Create Garden") }
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Screen Home").assertIsDisplayed()
        composeRule.onNodeWithText("Plants").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Screen Plants").assertIsDisplayed()

        composeRule.onNodeWithText("Garden").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("open_secondary_route").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Secondary Create Garden").assertIsDisplayed()
        composeRule.onNodeWithText("Home").assertDoesNotExist()

        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("open_secondary_route").assertIsDisplayed()
        composeRule.onNodeWithText("Home").assertIsDisplayed()
    }

    @Test
    fun diagnosticsFooterFormatsExplicitVersionAndSchema() {
        composeRule.setContent {
            MyTuinTheme {
                DiagnosticsFooter(appVersion = "1.2.3-test", schemaVersion = 17)
            }
        }
        composeRule.waitForIdle()
        composeRule
            .onNodeWithText(context.getString(R.string.diagnostics_format, "1.2.3-test", 17))
            .assertIsDisplayed()
    }

    @Test
    fun homeReadySwitcherChecklistEmptyAndErrorStatesInvokeCallbacks() {
        val primaryGarden = sampleGarden(id = "g1", name = "Back Garden", description = "Main vegetable plot")
        val secondGarden = sampleGarden(id = "g2", name = "Courtyard Herb Patch", description = "Sunny pots")
        var switchedId: String? = null
        var detailClickedId: String? = null
        var createClicks = 0
        var dismissedSetup = false
        var retries = 0
        var stage by mutableStateOf(0)

        composeRule.setContent {
            MyTuinTheme {
                when (stage) {
                    0 ->
                        HomeContent(
                            uiState =
                                HomeUiState.Ready(
                                    garden = primaryGarden,
                                    allGardens = listOf(primaryGarden, secondGarden),
                                    activeSpacesCount = 3,
                                    activePlantsCount = 8,
                                    setupSteps = listOf(SetupStepItem(SetupStepKind.LOCATION, isComplete = false)),
                                    showSetupChecklist = true,
                                ),
                            onNavigateToCreateGarden = { createClicks++ },
                            onGardenClick = { detailClickedId = it },
                            onSelectGarden = { switchedId = it },
                            onDismissSetup = { dismissedSetup = true },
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
        composeRule.onNodeWithTag("home_setup_checklist").assertIsDisplayed()

        composeRule
            .onNodeWithTag("home_garden_switcher_button")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription))
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_garden_switch_g2").performClick()
        composeRule.waitForIdle()
        assertEquals("g2", switchedId)

        composeRule.onNodeWithTag("home_garden_summary_card").performClick()
        assertEquals("g1", detailClickedId)

        composeRule.onNodeWithText(context.getString(R.string.home_setup_hide)).performClick()
        assertEquals(true, dismissedSetup)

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

    @Test
    fun gardenDetailContentDisplaysLocationMetadataAndTriggersLifecycleActions() {
        val garden =
            sampleGarden(id = "g1", name = "Cape Herb Garden", description = "Terraced north slope")
                .copy(
                    countryCode = "ZA",
                    region = "Western Cape",
                    locality = "Cape Town",
                    latitude = -33.9249,
                    longitude = 18.4241,
                    timezone = "Africa/Johannesburg",
                )
        val area =
            Area(
                id = "area_1",
                gardenId = "g1",
                name = "Top Terrace",
                areaType = AreaType.ZONE,
                description = null,
                geometry = null,
                status = RecordStatus.ACTIVE,
                createdAt = 1L,
                updatedAt = 1L,
            )
        var editLocationClicks = 0
        var growingSpacesClicks = 0
        var spatialObjectsClicks = 0
        var archiveRequested = 0

        composeRule.setContent {
            MyTuinTheme {
                GardenDetailContent(
                    uiState =
                        GardenDetailUiState(
                            isLoading = false,
                            garden = garden,
                            areas = listOf(area),
                            countries = listOf(Country("ZA", "South Africa")),
                            isActiveGarden = true,
                        ),
                    onEditLocation = { editLocationClicks++ },
                    onNavigateToGrowingSpaces = { growingSpacesClicks++ },
                    onNavigateToSpatialObjects = { spatialObjectsClicks++ },
                    onRequestArchive = { archiveRequested++ },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("garden_detail_active_badge").assertIsDisplayed()
        composeRule.onNodeWithText("South Africa (ZA)").assertIsDisplayed()
        composeRule.onNodeWithText("Western Cape").assertIsDisplayed()
        composeRule.onNodeWithText("Cape Town").assertIsDisplayed()
        composeRule.onNodeWithText("Africa/Johannesburg").assertIsDisplayed()

        composeRule
            .onNodeWithText(context.getString(R.string.garden_detail_edit_location_action))
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertEquals(1, editLocationClicks)

        composeRule
            .onNodeWithText(context.getString(R.string.garden_detail_view_growing_spaces_action))
            .performScrollTo()
            .performClick()
        assertEquals(1, growingSpacesClicks)

        composeRule
            .onNodeWithText(context.getString(R.string.garden_detail_view_spatial_objects_action))
            .performScrollTo()
            .performClick()
        assertEquals(1, spatialObjectsClicks)

        composeRule.onNodeWithTag("garden_detail_archive_button").performScrollTo().performClick()
        assertEquals(1, archiveRequested)
    }

    @Test
    fun editGardenLocationContentValidatesCoordinatesAndDispatchesSave() {
        var savedLocation: NewGardenLocation? = null
        var canceled = false

        composeRule.setContent {
            MyTuinTheme {
                EditGardenLocationContent(
                    initialLocation =
                        NewGardenLocation(
                            countryCode = "ZA",
                            region = "Western Cape",
                            locality = "Cape Town",
                            latitude = -33.9,
                            longitude = 18.4,
                            timezone = "Africa/Johannesburg",
                            hemisphere = Hemisphere.SOUTHERN,
                        ),
                    countries = listOf(Country("ZA", "South Africa"), Country("NL", "Netherlands")),
                    isSaving = false,
                    saveError = false,
                    onSave = { savedLocation = it },
                    onCancel = { canceled = true },
                )
            }
        }
        composeRule.waitForIdle()

        val latLabel = context.getString(R.string.garden_detail_latitude_label)
        composeRule.onNodeWithText(latLabel).performScrollTo().performTextClearance()
        composeRule.onNodeWithText(latLabel).performTextInput("95.0")
        composeRule.onNodeWithText(context.getString(R.string.edit_location_save)).performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(context.getString(R.string.edit_location_latitude_error)).assertIsDisplayed()
        assertEquals(null, savedLocation)

        composeRule.onNodeWithText(latLabel).performTextClearance()
        composeRule.onNodeWithText(latLabel).performTextInput("-34.0")
        composeRule.onNodeWithText(context.getString(R.string.edit_location_save)).performScrollTo().performClick()
        composeRule.waitForIdle()
        assertNotNull(savedLocation)
        assertEquals(-34.0, savedLocation?.latitude ?: 0.0, 0.001)
        assertEquals("ZA", savedLocation?.countryCode)

        composeRule.onNodeWithText(context.getString(R.string.edit_location_cancel)).performScrollTo().performClick()
        assertEquals(true, canceled)
    }

    private fun sampleGarden(
        id: String,
        name: String,
        description: String?,
    ): Garden =
        Garden(
            id = id,
            name = name,
            description = description,
            countryCode = null,
            region = null,
            locality = null,
            latitude = null,
            longitude = null,
            timezone = null,
            hemisphere = Hemisphere.SOUTHERN,
            status = RecordStatus.ACTIVE,
            createdAt = 1L,
            updatedAt = 1L,
        )
}
