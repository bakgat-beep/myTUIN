package com.mytuin.gardenplanner.ui.plants

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.files.FileAccess
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.recommendations.RecommendationEngine
import com.mytuin.gardenplanner.domain.recommendations.SoilProfileEstimator
import com.mytuin.gardenplanner.domain.transfer.BackupSection
import com.mytuin.gardenplanner.domain.transfer.ConflictPolicy
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveGrowingSpacesInGarden
import com.mytuin.gardenplanner.domain.usecases.plant.ObservePlantInstancesInGarden
import com.mytuin.gardenplanner.domain.usecases.plant.ObservePlants
import com.mytuin.gardenplanner.domain.usecases.plant.SaveCustomCultivar
import com.mytuin.gardenplanner.domain.usecases.recommendation.EvaluateSpaceRecommendations
import com.mytuin.gardenplanner.domain.usecases.transfer.ExportPlantKnowledge
import com.mytuin.gardenplanner.domain.usecases.transfer.ImportPlantKnowledge
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.PlantRole
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.testdoubles.FakeActiveGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeActivityRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeDisplayPreferencesRepository
import com.mytuin.gardenplanner.testdoubles.FakeExperimentRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenPreferenceRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestLossRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestRepository
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import com.mytuin.gardenplanner.testdoubles.FakeMeasurementRepository
import com.mytuin.gardenplanner.testdoubles.FakeObservationRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceHistoryRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantRepository
import com.mytuin.gardenplanner.testdoubles.FakeProblemRepository
import com.mytuin.gardenplanner.testdoubles.FakeRecommendationRepository
import com.mytuin.gardenplanner.testdoubles.FakeRotationGroupRepository
import com.mytuin.gardenplanner.testdoubles.FakeSoilRecordRepository
import com.mytuin.gardenplanner.testdoubles.FakeSourceRepository
import com.mytuin.gardenplanner.testdoubles.FakeSpatialObjectRepository
import com.mytuin.gardenplanner.testdoubles.FakeTransactionRunner
import com.mytuin.gardenplanner.testdoubles.FakeUserDecisionRepository
import com.mytuin.gardenplanner.ui.settings.GardenPreferencesContent
import com.mytuin.gardenplanner.ui.settings.GardenPreferencesUiState
import com.mytuin.gardenplanner.ui.settings.ImportExportContent
import com.mytuin.gardenplanner.ui.settings.ImportExportUiState
import com.mytuin.gardenplanner.ui.theme.MyTuinTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], qualifiers = "w411dp-h915dp")
class PlantsPreferencesAndTransferCujTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val testDispatcher = UnconfinedTestDispatcher()
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun plantLibraryContent_filtersByCategoryAndSearchQuery() {
        val tomato = samplePlant("plant_tomato", "Tomato")
        val basil = samplePlant("plant_basil", "Basil")
        val plantRepo =
            FakePlantRepository(
                initialPlants = listOf(tomato, basil),
                initialMultiValues =
                    listOf(
                        PlantMultiValue.Role(tomato.id, PlantRole.FOOD_CROP, notes = null),
                        PlantMultiValue.Role(basil.id, PlantRole.HERB, notes = null),
                    ),
            )
        val gardenRepo = FakeGardenRepository()
        val activeGardenRepo = FakeActiveGardenRepository(null)
        val spaceRepo = FakeGrowingSpaceRepository()
        val instanceRepo = FakePlantInstanceRepository()
        val rotationRepo = FakeRotationGroupRepository()
        val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
        val displayPrefs = FakeDisplayPreferencesRepository()
        val clock = FakeClock(1_778_371_200_000L)
        val evaluator =
            EvaluateSpaceRecommendations(
                gardenRepository = gardenRepo,
                areaRepository =
                    com.mytuin.gardenplanner.testdoubles
                        .FakeAreaRepository(),
                growingSpaceRepository = spaceRepo,
                plantRepository = plantRepo,
                plantKnowledgeWriteRepository = writeRepo,
                plantInstanceRepository = instanceRepo,
                plantInstanceHistoryRepository = FakePlantInstanceHistoryRepository(),
                measurementRepository = FakeMeasurementRepository(),
                observationRepository = FakeObservationRepository(),
                soilRecordRepository = FakeSoilRecordRepository(),
                harvestRepository = FakeHarvestRepository(),
                harvestLossRepository = FakeHarvestLossRepository(),
                problemRepository = FakeProblemRepository(),
                spatialObjectRepository = FakeSpatialObjectRepository(),
                gardenPreferenceRepository = FakeGardenPreferenceRepository(),
                rotationGroupRepository = rotationRepo,
                activityRepository = FakeActivityRepository(),
                experimentRepository = FakeExperimentRepository(),
                recommendationRepository = FakeRecommendationRepository(),
                userDecisionRepository = FakeUserDecisionRepository(),
                displayPreferencesRepository = displayPrefs,
                engine = RecommendationEngine(SoilProfileEstimator()),
                clock = clock,
                computeDispatcher = testDispatcher,
            )
        val viewModel =
            PlantsViewModel(
                observePlants = ObservePlants(plantRepo),
                observeActiveGarden = ObserveActiveGarden(gardenRepo, activeGardenRepo),
                observePlantInstancesInGarden = ObservePlantInstancesInGarden(instanceRepo),
                observeGrowingSpacesInGarden = ObserveGrowingSpacesInGarden(spaceRepo),
                plantRepository = plantRepo,
                plantKnowledgeWriteRepository = writeRepo,
                rotationGroupRepository = rotationRepo,
                evaluateSpaceRecommendations = evaluator,
                saveCustomCultivar =
                    SaveCustomCultivar(
                        plantRepo,
                        writeRepo,
                        FakeIdGenerator(),
                        clock,
                        FakeTransactionRunner(),
                    ),
                displayPreferencesRepository = displayPrefs,
            )
        var addPlantClicked = false
        var addCultivarClicked = false

        composeTestRule.setContent {
            val state = viewModel.uiState.collectAsStateWithLifecycle().value
            MyTuinTheme {
                PlantLibraryContent(
                    uiState = state,
                    viewModel = viewModel,
                    onPlantClick = {},
                    onCultivarClick = { _, _ -> },
                    onPlantInstanceClick = {},
                    onCreateCustomPlantClick = { addPlantClicked = true },
                    onAddCultivarClick = { addCultivarClicked = true },
                    onOpenAllFilters = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("library_add_plant_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("library_add_cultivar_button").assertIsDisplayed().performClick()
        assertEquals(true, addPlantClicked)
        assertEquals(true, addCultivarClicked)

        composeTestRule.onNodeWithTag("filter_chip_vegetables").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("plant_card_${tomato.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("plant_card_${basil.id}").assertDoesNotExist()

        composeTestRule.onNodeWithTag("filter_chip_all").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("plants_search_field").performTextInput("Basil")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("plant_card_${basil.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("plant_card_${tomato.id}").assertDoesNotExist()
    }

    @Test
    fun plantDetailContent_displaysSpaceSuitabilityAndTriggersPlantInSpace() {
        val tomato = samplePlant("plant_tomato", "Tomato")
        val uiState =
            PlantDetailUiState(
                isLoading = false,
                plant = tomato,
                spaceSuitabilities =
                    listOf(
                        SpaceSuitabilityUi(
                            spaceId = "space_bed_1",
                            spaceName = "North Bed",
                            spaceTypeLabel = "Raised Bed",
                            status = RecommendationStatus.RECOMMENDED,
                            summaryLine = "Matches full sun and compost depth",
                        ),
                    ),
            )
        var plantedSpaceId: String? = null

        composeTestRule.setContent {
            MyTuinTheme {
                PlantDetailContent(
                    plant = tomato,
                    uiState = uiState,
                    onCultivarClick = {},
                    onAddCultivarClick = {},
                    onInstanceClick = {},
                    onPlantInSpace = { plantedSpaceId = it },
                    onInspectSpace = {},
                    onRelatedPlantClick = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("plant_detail_plant_space_space_bed_1").performClick()
        assertEquals("space_bed_1", plantedSpaceId)
    }

    @Test
    fun gardenPreferencesContent_togglesExperimentalRulesSwitch() {
        var latestValue: Boolean? = null
        composeTestRule.setContent {
            MyTuinTheme {
                GardenPreferencesContent(
                    uiState = GardenPreferencesUiState(isLoading = false, includeExperimentalRules = true),
                    onSetPriority = { _, _ -> },
                    onSetPlantPref = { _, _ -> },
                    onSetIncludeExperimentalRules = { latestValue = it },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("pref_experimental_rules_switch").performClick()
        assertEquals(false, latestValue)
    }

    @Test
    fun importExportContent_showsSelectiveWarningAndTogglesSection() {
        val garden = sampleGarden()
        var toggledSection: BackupSection? = null
        composeTestRule.setContent {
            MyTuinTheme {
                ImportExportContent(
                    uiState =
                        ImportExportUiState(
                            isLoading = false,
                            garden = garden,
                            selectedSections = BackupSection.entries.toSet() - BackupSection.PREFERENCES,
                            conflictPolicy = ConflictPolicy.SKIP_EXISTING,
                        ),
                    onToggleSection = { toggledSection = it },
                    onSelectComplete = {},
                    onRequestExport = {},
                    onRequestImportPick = {},
                    onSetPolicy = {},
                    onConfirmImport = {},
                    onCancelPreview = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText(context.getString(R.string.backup_selective_warning)).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("export_section_preferences").performScrollTo().performClick()
        assertEquals(BackupSection.PREFERENCES, toggledSection)
    }

    @Test
    fun plantImportExportBody_confirmsPreviewAndPersistsImportedPlant() {
        val plantRepo = FakePlantRepository()
        val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
        val clock = FakeClock(1_778_371_200_000L)
        val fileAccess =
            object : FileAccess {
                override suspend fun readText(uri: String): String =
                    """
                    {
                      "format": "mytuin_plant_pack",
                      "version": 1,
                      "packName": "Spring Pack",
                      "plants": [
                        {
                          "plant": {
                            "id": "plant_kale_pack",
                            "canonicalName": "Lacinato Kale",
                            "status": "active",
                            "createdAt": 1,
                            "updatedAt": 1
                          }
                        }
                      ]
                    }
                    """.trimIndent()

                override suspend fun writeText(
                    uri: String,
                    content: String,
                ) = Unit
            }
        val rotationGroupRepo = FakeRotationGroupRepository()
        val sourceRepo = FakeSourceRepository()
        val problemRepo = FakeProblemRepository()
        val transferViewModel =
            PlantImportExportViewModel(
                importPlantKnowledge =
                    ImportPlantKnowledge(
                        plantRepository = plantRepo,
                        writeRepository = writeRepo,
                        idGenerator = FakeIdGenerator(),
                        clock = clock,
                        transactionRunner = FakeTransactionRunner(),
                        rotationGroupRepository = rotationGroupRepo,
                        sourceRepository = sourceRepo,
                        problemRepository = problemRepo,
                    ),
                exportPlantKnowledge = ExportPlantKnowledge(plantRepo, writeRepo, sourceRepo),
                rotationGroupRepository = rotationGroupRepo,
                fileAccess = fileAccess,
                clock = clock,
                ioDispatcher = kotlinx.coroutines.Dispatchers.Unconfined,
            )
        transferViewModel.inspectUri("content://pack/spring.json")
        assertFalse(transferViewModel.uiState.value.isBusy)

        val launchers =
            TransferLaunchers(
                onPickFile = {},
                onExportJson = {},
                onExportCsv = {},
                onTemplateJson = {},
                onTemplateCsv = {},
                onSaveSchemaGuide = {},
            )

        composeTestRule.setContent {
            val state = transferViewModel.uiState.collectAsStateWithLifecycle().value
            MyTuinTheme {
                PlantImportExportBody(
                    uiState = state,
                    viewModel = transferViewModel,
                    launchers = launchers,
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("plant_import_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("plant_import_preview_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("plant_import_confirm_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("plant_import_report_card").performScrollTo().assertIsDisplayed()
        var imported: Plant? = null
        runTest { imported = plantRepo.getPlant("plant_kale_pack") }
        assertNotNull(imported)
    }

    private fun sampleGarden(): Garden =
        Garden(
            id = "garden_1",
            name = "Home Patch",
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

    private fun samplePlant(
        id: String,
        name: String,
    ): Plant =
        Plant(
            id = id,
            canonicalName = name,
            scientificName = null,
            genus = null,
            species = null,
            family = null,
            lifecycle = null,
            description = null,
            status = RecordStatus.ACTIVE,
            createdAt = 1L,
            updatedAt = 1L,
            growthRate = null,
            supportRequirement = null,
            lightRequirement = null,
            shadeTolerance = null,
            temperatureClass = null,
            frostSensitivity = null,
            heatTolerance = null,
            droughtTolerance = null,
            salinityTolerance = null,
            waterloggingTolerance = null,
            maturity = null,
            maintenanceDemand = null,
            pollinationRequirement = null,
            containerSuitable = null,
            fertilityRequirement = null,
            toxicity = null,
            dataOrigin = DataOrigin.BUILT_IN,
        )
}
