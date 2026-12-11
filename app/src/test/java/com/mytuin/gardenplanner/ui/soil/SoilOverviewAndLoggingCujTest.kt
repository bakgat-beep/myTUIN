package com.mytuin.gardenplanner.ui.soil

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.DisplayPreferences
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.NewHarvest
import com.mytuin.gardenplanner.domain.recommendations.AssessedValue
import com.mytuin.gardenplanner.domain.recommendations.EvidenceRef
import com.mytuin.gardenplanner.domain.recommendations.SpaceConditionSummary
import com.mytuin.gardenplanner.domain.recommendations.ValueProvenance
import com.mytuin.gardenplanner.domain.usecases.activity.ArchiveActivity
import com.mytuin.gardenplanner.domain.usecases.activity.CreateActivity
import com.mytuin.gardenplanner.domain.usecases.activity.UpdateActivity
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.harvest.ArchiveHarvest
import com.mytuin.gardenplanner.domain.usecases.harvest.CreateHarvest
import com.mytuin.gardenplanner.domain.usecases.harvest.CreateHarvestLoss
import com.mytuin.gardenplanner.domain.usecases.harvest.DeleteHarvestLoss
import com.mytuin.gardenplanner.domain.usecases.harvest.UpdateHarvest
import com.mytuin.gardenplanner.domain.usecases.harvest.UpdateHarvestLoss
import com.mytuin.gardenplanner.domain.usecases.measurement.UpdateMeasurement
import com.mytuin.gardenplanner.domain.usecases.observation.ArchiveObservation
import com.mytuin.gardenplanner.domain.usecases.observation.CreateObservation
import com.mytuin.gardenplanner.domain.usecases.observation.UpdateObservation
import com.mytuin.gardenplanner.domain.usecases.source.CreateSource
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.FertilityRequirement
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceRole
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.Season
import com.mytuin.gardenplanner.domain.vocabulary.SoilDrainage
import com.mytuin.gardenplanner.domain.vocabulary.SoilTexture
import com.mytuin.gardenplanner.testdoubles.FakeActiveGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeActivityRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeDisplayPreferencesRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestLossRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestRepository
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import com.mytuin.gardenplanner.testdoubles.FakeMeasurementRepository
import com.mytuin.gardenplanner.testdoubles.FakeObservationRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantRepository
import com.mytuin.gardenplanner.testdoubles.FakeSourceRepository
import com.mytuin.gardenplanner.ui.activity.EditLogDialog
import com.mytuin.gardenplanner.ui.activity.EditLogViewModel
import com.mytuin.gardenplanner.ui.activity.EditableLogRecord
import com.mytuin.gardenplanner.ui.activity.QuickLogDialog
import com.mytuin.gardenplanner.ui.activity.QuickLogMode
import com.mytuin.gardenplanner.ui.activity.QuickLogViewModel
import com.mytuin.gardenplanner.ui.theme.MyTuinTheme
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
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
class SoilOverviewAndLoggingCujTest {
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
    fun quickLogDialog_showsValidationErrorOnBlankQuantity_thenSavesValidHarvest() {
        val garden = sampleGarden()
        val gardenRepo = FakeGardenRepository().apply { runTest { insert(garden) } }
        val activeGardenRepo = FakeActiveGardenRepository(garden.id)
        val spaceRepo = FakeGrowingSpaceRepository().apply { runTest { insert(sampleSpace(garden.id)) } }
        val activityRepo = FakeActivityRepository()
        val harvestRepo = FakeHarvestRepository()
        val lossRepo = FakeHarvestLossRepository()
        val obsRepo = FakeObservationRepository()
        val idGenerator = FakeIdGenerator()
        val clock = FakeClock(1_778_371_200_000L)

        val viewModel =
            QuickLogViewModel(
                observeActiveGarden = ObserveActiveGarden(gardenRepo, activeGardenRepo),
                growingSpaceRepository = spaceRepo,
                plantInstanceRepository = FakePlantInstanceRepository(),
                plantRepository = FakePlantRepository(),
                createActivity = CreateActivity(activityRepo, idGenerator, clock),
                createHarvest = CreateHarvest(harvestRepo, idGenerator, clock),
                createHarvestLoss = CreateHarvestLoss(lossRepo, idGenerator, clock),
                createObservation = CreateObservation(obsRepo, idGenerator, clock),
                archiveActivity = ArchiveActivity(activityRepo, clock),
                archiveObservation = ArchiveObservation(obsRepo, clock),
                archiveHarvest = ArchiveHarvest(harvestRepo, clock),
                deleteHarvestLoss = DeleteHarvestLoss(lossRepo),
                displayPreferencesRepository = FakeDisplayPreferencesRepository(DisplayPreferences.DEFAULTS),
                clock = clock,
            )

        var savedCalled = false
        var dismissed = false
        composeTestRule.setContent {
            MyTuinTheme {
                QuickLogDialog(
                    mode = QuickLogMode.Harvest,
                    onDismiss = { dismissed = true },
                    initialSpaceId = "space_bed_1",
                    onSaved = { savedCalled = true },
                    viewModel = viewModel,
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("quick_log_save_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule
            .onNodeWithText(context.getString(R.string.quick_log_error_quantity_required))
            .performScrollTo()
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag("quick_log_quantity_input").performScrollTo().performTextInput("2.5")
        composeTestRule.onNodeWithTag("quick_log_notes_input").performScrollTo().performTextInput("Sun-ripened")
        composeTestRule.onNodeWithTag("quick_log_save_button").performClick()
        composeTestRule.waitForIdle()

        assertTrue(savedCalled)
        assertTrue(dismissed)
        var allHarvests = emptyList<Harvest>()
        runTest {
            allHarvests = harvestRepo.observeHarvestsInGarden(garden.id).first()
        }
        assertEquals(1, allHarvests.size)
        assertEquals(2.5, allHarvests.first().quantity, 0.001)
        assertEquals("Sun-ripened", allHarvests.first().notes)
    }

    @Test
    fun editLogDialog_detectsMaterialEdit_andPreservesOriginalCreatedAtWithCorrectionNote() {
        val garden = sampleGarden()
        val spaceRepo = FakeGrowingSpaceRepository()
        val activityRepo = FakeActivityRepository()
        val harvestRepo = FakeHarvestRepository()
        val lossRepo = FakeHarvestLossRepository()
        val obsRepo = FakeObservationRepository()
        val measRepo = FakeMeasurementRepository()
        val originalCreatedAt = 1_778_000_000_000L
        val initialClock = FakeClock(originalCreatedAt)
        val idGenerator = FakeIdGenerator()
        var createdId = ""
        runTest {
            spaceRepo.insert(sampleSpace(garden.id))
            createdId =
                CreateHarvest(harvestRepo, idGenerator, initialClock)(
                    NewHarvest(
                        gardenId = garden.id,
                        date = KnownDate(LocalDate.of(2026, 5, 1)),
                        quantity = 1.0,
                        unit = QuantityUnit.KILOGRAM,
                        sizeCategory = null,
                        plantInstanceId = null,
                        growingSpaceId = "space_bed_1",
                        notes = "Morning pick",
                    ),
                )
        }
        val initialHarvest = requireNotNull(runTestForHarvest(harvestRepo, createdId))
        val updateClock = FakeClock(1_778_457_600_000L) // 2026-05-11T00:00:00Z

        val editViewModel =
            EditLogViewModel(
                updateActivity = UpdateActivity(activityRepo, updateClock),
                updateObservation = UpdateObservation(obsRepo, updateClock),
                updateHarvest = UpdateHarvest(harvestRepo, updateClock),
                updateHarvestLoss = UpdateHarvestLoss(lossRepo, updateClock),
                updateMeasurement = UpdateMeasurement(measRepo, updateClock),
                growingSpaceRepository = spaceRepo,
                plantInstanceRepository = FakePlantInstanceRepository(),
                plantRepository = FakePlantRepository(),
                gardenRepository = FakeGardenRepository(),
                displayPreferencesRepository = FakeDisplayPreferencesRepository(DisplayPreferences.DEFAULTS),
                sourceRepository = FakeSourceRepository(),
                createSource = CreateSource(FakeSourceRepository(), idGenerator, updateClock),
            )

        var savedCalled = false
        composeTestRule.setContent {
            MyTuinTheme {
                EditLogDialog(
                    record = EditableLogRecord.HarvestRecord(initialHarvest),
                    onDismiss = {},
                    onSaved = { savedCalled = true },
                    viewModel = editViewModel,
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("edit_log_quantity_input").performScrollTo().performTextReplacement("3.2")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("edit_log_correction_reason_input").performScrollTo()
        composeTestRule
            .onNodeWithText(context.getString(R.string.edit_log_material_change_hint))
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag("edit_log_correction_reason_input").performTextInput("Reweighed")
        composeTestRule.onNodeWithTag("edit_log_save_button").performClick()
        composeTestRule.waitForIdle()

        assertTrue(savedCalled)
        val updated = requireNotNull(runTestForHarvest(harvestRepo, createdId))
        assertEquals(originalCreatedAt, updated.createdAt)
        assertEquals(3.2, updated.quantity, 0.001)
        assertTrue(updated.notes.orEmpty().contains("[Corrected 2026-05-11: 1.0 kilogram on 2026-05-01 — Reweighed]"))
    }

    private fun runTestForHarvest(
        harvestRepo: FakeHarvestRepository,
        id: String,
    ): Harvest? {
        var result: Harvest? = null
        runTest { result = harvestRepo.getHarvest(id) }
        return result
    }

    @Test
    fun soilOverviewContent_promptDismissRestore_andWhyExpandsEstimateDisclaimer() {
        val garden = sampleGarden()
        val space = sampleSpace(garden.id)
        val estimatedSummary =
            SpaceConditionSummary(
                space = space,
                evaluatedMonth = 5,
                currentSeason = Season.SPRING,
                soilRecordPresent = false,
                ph = AssessedValue(6.5, ValueProvenance.ESTIMATED, Confidence.LOW, "Near neutral (~6.5)"),
                moisturePercent = AssessedValue(null, ValueProvenance.UNKNOWN, Confidence.NOT_ASSESSED, null),
                sunlightHours = AssessedValue(6.5, ValueProvenance.ESTIMATED, Confidence.LOW, "Full sun (~6.5h)"),
                lightCondition =
                    AssessedValue(
                        LightRequirement.FULL_SUN,
                        ValueProvenance.ESTIMATED,
                        Confidence.LOW,
                        "Full sun",
                        sourceEvidence =
                            listOf(
                                EvidenceRef(
                                    sourceType = RecommendationEvidenceSourceType.GROWING_SPACE,
                                    sourceId = space.id,
                                    role = RecommendationEvidenceRole.SUPPORTS,
                                    summary = "Raised bed default estimate",
                                ),
                            ),
                    ),
                temperatureC = AssessedValue(null, ValueProvenance.UNKNOWN, Confidence.NOT_ASSESSED, null),
                drainage = AssessedValue(SoilDrainage.MODERATE, ValueProvenance.ESTIMATED, Confidence.LOW, "Moderate drainage"),
                soilTexture = AssessedValue(SoilTexture.LOAM, ValueProvenance.ESTIMATED, Confidence.LOW, "Loam"),
                soilFertility = AssessedValue(FertilityRequirement.MODERATE, ValueProvenance.ESTIMATED, Confidence.LOW, "Moderate"),
                frostRiskActive = false,
                hasConflict = false,
                conflictNote = null,
            )
        val readyState =
            SoilOverviewUiState.Ready(
                garden = garden,
                spaces = listOf(space),
                selectedSpaceId = null,
                entryFilter = SoilOverviewEntryFilter.ALL,
                unitSystem = UnitSystem.METRIC,
                showTestingPrompt = true,
                testingPromptDismissed = false,
                spaceProfiles =
                    listOf(
                        SoilSpaceProfileItem(
                            space = space,
                            summary = estimatedSummary,
                            measurementCount = 0,
                            observationCount = 0,
                            soilRecordNames = emptyList(),
                        ),
                    ),
                entries = emptyList(),
                gardenWideSoilRecordCount = 0,
            )

        var dismissedPrompt = false
        var restoredPrompt = false
        var promptDismissedState by mutableStateOf(false)

        composeTestRule.setContent {
            MyTuinTheme {
                SoilOverviewContent(
                    uiState =
                        readyState.copy(
                            showTestingPrompt = !promptDismissedState,
                            testingPromptDismissed = promptDismissedState,
                        ),
                    onSelectSpace = {},
                    onSelectEntryFilter = {},
                    onOpenRecordSoil = { _, _ -> },
                    onDismissTestingPrompt = {
                        dismissedPrompt = true
                        promptDismissedState = true
                    },
                    onRestoreTestingPrompt = {
                        restoredPrompt = true
                        promptDismissedState = false
                    },
                    onNavigateToSpaceDetail = {},
                    onEditLogRecord = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("soil_testing_prompt_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("soil_profile_why_${space.id}").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule
            .onNodeWithText(context.getString(R.string.soil_estimate_disclaimer))
            .performScrollTo()
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag("soil_testing_continue_without_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(dismissedPrompt)

        composeTestRule.onNodeWithTag("soil_restore_prompt_button").performScrollTo().performClick()
        assertTrue(restoredPrompt)
    }

    private fun sampleGarden(): Garden =
        Garden(
            id = "garden_1",
            name = "Sunny Patch",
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

    private fun sampleSpace(gardenId: String): GrowingSpace =
        GrowingSpace(
            id = "space_bed_1",
            gardenId = gardenId,
            name = "North Raised Bed",
            spaceType = GrowingSpaceType.RAISED_BED,
            status = RecordStatus.ACTIVE,
            geometry = null,
            lengthMetres = 2.0,
            widthMetres = 1.0,
            heightMetres = 0.4,
            diameterMetres = null,
            areaSquareMetres = 2.0,
            volumeCubicMetres = 0.8,
            description = null,
            areaId = null,
            notes = null,
            createdAt = 1L,
            updatedAt = 1L,
        )
}
