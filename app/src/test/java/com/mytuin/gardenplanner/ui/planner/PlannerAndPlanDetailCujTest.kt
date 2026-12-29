package com.mytuin.gardenplanner.ui.planner

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlanTarget
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.recommendation.Recommendation
import com.mytuin.gardenplanner.domain.model.recommendation.RecommendationEvidence
import com.mytuin.gardenplanner.domain.model.recommendation.RecommendationFactor
import com.mytuin.gardenplanner.domain.model.recommendation.UserDecision
import com.mytuin.gardenplanner.domain.recommendations.EvaluatedFactor
import com.mytuin.gardenplanner.domain.recommendations.PersonalHistoryEffectType
import com.mytuin.gardenplanner.domain.recommendations.PlantRecommendationEvaluation
import com.mytuin.gardenplanner.domain.recommendations.PreferenceEffectType
import com.mytuin.gardenplanner.domain.recommendations.RuleStatus
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.recommendation.ObserveGardenFindings
import com.mytuin.gardenplanner.domain.usecases.recommendation.ObserveRecommendationHistory
import com.mytuin.gardenplanner.domain.usecases.recommendation.RecommendationSnapshot
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.GrowthStage
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceRole
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationReasonType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationSubjectType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension
import com.mytuin.gardenplanner.domain.vocabulary.UserDecisionType
import com.mytuin.gardenplanner.testdoubles.FakeActiveGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeDisplayPreferencesRepository
import com.mytuin.gardenplanner.testdoubles.FakeExperimentRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestLossRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestRepository
import com.mytuin.gardenplanner.testdoubles.FakeMeasurementRepository
import com.mytuin.gardenplanner.testdoubles.FakePlanRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantRepository
import com.mytuin.gardenplanner.testdoubles.FakeProblemRepository
import com.mytuin.gardenplanner.testdoubles.FakeRecommendationRepository
import com.mytuin.gardenplanner.testdoubles.FakeSourceRepository
import com.mytuin.gardenplanner.testdoubles.FakeUserDecisionRepository
import com.mytuin.gardenplanner.ui.theme.MyTuinTheme
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], qualifiers = "w411dp-h915dp")
class PlannerAndPlanDetailCujTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun recommendationDetailSheet_showsExperimentalGrowthStageAndConflicts_andPlansCultivar() {
        val tomato = samplePlant("plant_tomato", "Tomato")
        val cultivar = sampleCultivar("cult_sungold", tomato.id, "Sungold")
        val eval =
            sampleEvaluation(
                plant = tomato,
                cultivar = cultivar,
                status = RecommendationStatus.RECOMMENDED,
                ruleStatus = RuleStatus.EXPERIMENTAL,
                growthStage = GrowthStage.ESTABLISHMENT,
                conflictNotes = listOf("Measured pH 5.0 conflicts with compost log"),
            )

        var plannedCultivarId: String? = null
        composeTestRule.setContent {
            MyTuinTheme {
                RecommendationDetailSheet(
                    evaluation = eval,
                    onDismiss = {},
                    onPlanCrop = { selected -> plannedCultivarId = selected?.id },
                    onPlantNow = {},
                    onRequestOverride = {},
                    onRecordSoilConditions = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("recommendation_growth_stage_note").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("experimental_factor_badge").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("recommendation_conflicts_section").performScrollTo().assertIsDisplayed()
        composeTestRule
            .onNodeWithTag("planner_create_plan_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeTestRule.waitForIdle()

        assertEquals(cultivar.id, plannedCultivarId)
    }

    @Test
    fun recommendationDetailSheet_showsOverrideActionWhenNotRecommended() {
        val pepper = samplePlant("plant_pepper", "Pepper")
        val eval =
            sampleEvaluation(
                plant = pepper,
                cultivar = null,
                status = RecommendationStatus.NOT_RECOMMENDED,
                ruleStatus = RuleStatus.ACTIVE,
                growthStage = null,
                conflictNotes = emptyList(),
            )
        var overrideRequested = false

        composeTestRule.setContent {
            MyTuinTheme {
                RecommendationDetailSheet(
                    evaluation = eval,
                    onDismiss = {},
                    onPlanCrop = {},
                    onPlantNow = {},
                    onRequestOverride = { overrideRequested = true },
                    onRecordSoilConditions = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        val node = composeTestRule.onNodeWithTag("planner_override_button")
        node.performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        composeTestRule.waitForIdle()
        assertTrue(overrideRequested)
    }

    @Test
    fun forwardPlanTab_switchesHorizonAndFiltersUnplannedSpaces() {
        val plannedSpace = sampleSpace("space_planned", "Herb Spiral")
        val unplannedSpace = sampleSpace("space_unplanned", "South Bed")
        val tomatoEval =
            sampleEvaluation(
                plant = samplePlant("plant_tomato", "Tomato"),
                cultivar = null,
                status = RecommendationStatus.RECOMMENDED,
                ruleStatus = RuleStatus.ACTIVE,
                growthStage = null,
                conflictNotes = emptyList(),
            )
        val forecasts =
            listOf(
                ForwardSpaceForecast(
                    space = plannedSpace,
                    activePlantCount = 2,
                    plannedCount = 1,
                    isUnplanned = false,
                    monthSlices = listOf(ForwardMonthSlice(month = 5, topEvaluations = listOf(tomatoEval))),
                ),
                ForwardSpaceForecast(
                    space = unplannedSpace,
                    activePlantCount = 0,
                    plannedCount = 0,
                    isUnplanned = true,
                    monthSlices = listOf(ForwardMonthSlice(month = 5, topEvaluations = listOf(tomatoEval))),
                ),
            )
        val uiState =
            PlannerUiState(
                isLoading = false,
                garden = sampleGarden(),
                growingSpaces = listOf(plannedSpace, unplannedSpace),
                currentMonth = 5,
                forwardPlanHorizonMonths = 3,
                forwardPlanGroupBy = ForwardPlanGroupBy.BY_SPACE,
                forwardUnplannedOnly = false,
                forwardSpaceForecasts = forecasts,
            )

        var selectedHorizon = 0
        var toggledUnplanned = false
        var showUnplannedOnly by mutableStateOf(false)

        composeTestRule.setContent {
            MyTuinTheme {
                ForwardPlanTab(
                    uiState = uiState.copy(forwardUnplannedOnly = showUnplannedOnly),
                    onSelectHorizon = { selectedHorizon = it },
                    onSelectGroupBy = {},
                    onToggleUnplannedOnly = {
                        toggledUnplanned = true
                        showUnplannedOnly = !showUnplannedOnly
                    },
                    onExploreSpaceMonth = { _, _ -> },
                    onPlanCropInSpaceMonth = { _, _, _ -> },
                    onInspectEvaluation = { _, _, _ -> },
                    onCreateGrowingSpace = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("forward_horizon_6m").performClick()
        composeTestRule.onNodeWithTag("forward_unplanned_filter").performClick()
        composeTestRule.waitForIdle()
        assertEquals(6, selectedHorizon)
        assertTrue(toggledUnplanned)

        composeTestRule.onNodeWithTag("forward_space_card_${unplannedSpace.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("forward_space_card_${plannedSpace.id}").assertDoesNotExist()
    }

    @Test
    fun planDetailContent_togglesTargetAndCompletesPlan() {
        val plan =
            Plan(
                id = "plan_1",
                gardenId = "garden_1",
                planType = ActivityType.PLANTING,
                status = PlanningStatus.PLANNED,
                recordStatus = RecordStatus.ACTIVE,
                createdAt = 1L,
                updatedAt = 1L,
                plannedStart = KnownDate(LocalDate.of(2026, 5, 10)),
                plannedEnd = null,
                quantity = null,
                unit = null,
                priority = PlanningPriority.NORMAL,
                notes = "Sow early greens",
                recurrence = null,
            )
        val target =
            PlanTarget(
                planId = plan.id,
                targetType = PlanTargetType.GROWING_SPACE,
                targetId = "space_bed_1",
                completedAt = null,
                notes = null,
            )
        val uiState =
            PlanDetailUiState(
                isLoading = false,
                plan = plan,
                targets = listOf(PlanTargetUi(target = target, label = "North Bed")),
            )

        var toggledTarget: PlanTarget? = null
        var updatedStatus: PlanningStatus? = null

        composeTestRule.setContent {
            MyTuinTheme {
                PlanDetailContent(
                    uiState = uiState,
                    plan = plan,
                    onOpenEdit = {},
                    onOpenAddTarget = {},
                    onOpenQuickLog = {},
                    onEditActivity = {},
                    onSpaceClick = {},
                    onPlantClick = {},
                    onPlantFromPlan = { _, _, _, _ -> },
                    onUpdateStatus = { updatedStatus = it },
                    onToggleTarget = { toggledTarget = it },
                    onRemoveTarget = {},
                    onArchive = {},
                    onRestore = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("North Bed").assertIsDisplayed()
        composeTestRule.onNode(isToggleable()).performClick()
        composeTestRule.onNodeWithTag("plan_detail_complete_button").performClick()

        assertEquals(target, toggledTarget)
        assertEquals(PlanningStatus.COMPLETED, updatedStatus)
    }

    @Test
    fun planDecisionProvenanceCard_and_recommendationSnapshotDialog_display_override_and_factors() {
        val rec =
            Recommendation(
                id = "rec_snap_1",
                gardenId = "garden_1",
                createdAt = 1_700_000_000_000L,
                subjectType = RecommendationSubjectType.PLANT,
                subjectId = "plant_tomato",
                recommendationType = ActivityType.PLANTING,
                status = RecommendationStatus.NOT_RECOMMENDED,
                confidence = Confidence.HIGH,
                overallResult = "Soil pH is lower than ideal",
                expiresAt = 1_700_100_000_000L,
                context = "growing_space:space_1",
                notes = null,
            )
        val decision =
            UserDecision(
                id = "dec_override_1",
                gardenId = "garden_1",
                decisionType = UserDecisionType.OVERRIDDEN,
                decidedAt = 1_700_050_000_000L,
                createdAt = 1_700_050_000_000L,
                recommendationId = rec.id,
                planId = "plan_1",
                reason = "Top-dressed wood ash before planting",
                notes = null,
            )
        val snapshot =
            RecommendationSnapshot(
                recommendation = rec,
                subjectLabel = "Tomato",
                spaceId = "space_1",
                spaceName = "South Bed",
                factors =
                    listOf(
                        RecommendationFactor(
                            id = "rf_1",
                            recommendationId = rec.id,
                            dimension = SuitabilityDimension.PH,
                            result = RecommendationFactorResult.POOR,
                            confidence = Confidence.HIGH,
                            weight = 1.0,
                            reasonType = RecommendationReasonType.PH_MATCH,
                            notes = "pH 5.2 below preferred 6.0",
                        ),
                    ),
                evidence =
                    listOf(
                        RecommendationEvidence(
                            id = "re_1",
                            recommendationId = rec.id,
                            sourceType = RecommendationEvidenceSourceType.MEASUREMENT,
                            sourceId = "meas_ph",
                            role = RecommendationEvidenceRole.CONTRADICTS,
                            notes = "Measured pH 5.2",
                        ),
                    ),
                decisions = listOf(decision),
            )
        var showDialog by mutableStateOf(false)
        var openedSpaceId: String? = null

        composeTestRule.setContent {
            MyTuinTheme {
                PlanDecisionProvenanceCard(
                    decisions = listOf(decision),
                    originRecommendation = snapshot,
                    zoneId = ZoneOffset.UTC,
                    onInspectRecommendation = { showDialog = true },
                )
                if (showDialog) {
                    RecommendationSnapshotDialog(
                        snapshot = snapshot,
                        zoneId = ZoneOffset.UTC,
                        nowMillis = 1_700_050_000_000L,
                        onDismiss = { showDialog = false },
                        onOpenSpace = { openedSpaceId = it },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("plan_decision_provenance_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("plan_provenance_reason_dec_override_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("plan_detail_inspect_recommendation_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("rec_snapshot_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("pH 5.2 below preferred 6.0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("rec_snapshot_open_space_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals("space_1", openedSpaceId)
    }

    @Test
    fun decisionHistoryScreen_switches_findings_decisions_filters_and_assessments() {
        val gardenRepo = FakeGardenRepository()
        val spaceRepo = FakeGrowingSpaceRepository()
        val plantRepo = FakePlantRepository(initialPlants = listOf(samplePlant("plant_tomato", "Tomato")))
        val experimentRepo = FakeExperimentRepository()
        val recRepo = FakeRecommendationRepository()
        val decisionRepo = FakeUserDecisionRepository()
        val planRepo = FakePlanRepository()
        val clock = FakeClock(1_700_100_000_000L)

        runBlocking {
            gardenRepo.insert(sampleGarden())
            spaceRepo.insert(sampleSpace("space_1", "North Bed"))
            recRepo.insertRecommendation(
                Recommendation(
                    id = "rec_hist_1",
                    gardenId = "garden_1",
                    createdAt = 1_700_000_000_000L,
                    subjectType = RecommendationSubjectType.PLANT,
                    subjectId = "plant_tomato",
                    recommendationType = ActivityType.PLANTING,
                    status = RecommendationStatus.MARGINAL,
                    confidence = Confidence.MODERATE,
                    overallResult = "Cool night risk",
                    expiresAt = null,
                    context = "growing_space:space_1",
                    notes = null,
                ),
            )
            decisionRepo.insert(
                UserDecision(
                    id = "dec_hist_1",
                    gardenId = "garden_1",
                    decisionType = UserDecisionType.OVERRIDDEN,
                    decidedAt = 1_700_020_000_000L,
                    createdAt = 1_700_020_000_000L,
                    recommendationId = "rec_hist_1",
                    planId = null,
                    reason = "Fleece cloche ready",
                    notes = null,
                ),
            )
            experimentRepo.insert(
                Experiment(
                    id = "exp_hist_1",
                    gardenId = "garden_1",
                    name = "Row cover test",
                    question = "Does fleece add warmth?",
                    status = ExperimentStatus.COMPLETED,
                    createdAt = 1_700_000_000_000L,
                    updatedAt = 1_700_030_000_000L,
                    hypothesis = null,
                    startDate = null,
                    endDate = null,
                    notes = "Garden conclusion: Added 2C protection.",
                ),
            )
        }

        val vm =
            DecisionHistoryViewModel(
                observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                observeGardenFindings =
                    ObserveGardenFindings(
                        gardenRepository = gardenRepo,
                        growingSpaceRepository = spaceRepo,
                        plantRepository = plantRepo,
                        plantInstanceRepository = FakePlantInstanceRepository(),
                        harvestRepository = FakeHarvestRepository(),
                        harvestLossRepository = FakeHarvestLossRepository(),
                        measurementRepository = FakeMeasurementRepository(),
                        problemRepository = FakeProblemRepository(),
                        experimentRepository = experimentRepo,
                        recommendationRepository = recRepo,
                        userDecisionRepository = decisionRepo,
                        planRepository = planRepo,
                        displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                        clock = clock,
                    ),
                observeRecommendationHistory =
                    ObserveRecommendationHistory(
                        recommendationRepository = recRepo,
                        userDecisionRepository = decisionRepo,
                        planRepository = planRepo,
                        growingSpaceRepository = spaceRepo,
                        plantRepository = plantRepo,
                        sourceRepository = FakeSourceRepository(),
                        problemRepository = FakeProblemRepository(),
                        experimentRepository = experimentRepo,
                        clock = clock,
                    ),
                clock = clock,
            )

        composeTestRule.setContent {
            MyTuinTheme {
                DecisionHistoryScreen(
                    onNavigateBack = {},
                    viewModel = vm,
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("finding_card_finding_exp_exp_hist_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("decision_history_tab_decisions").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("decision_filter_overridden").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("decision_card_dec_hist_1").assertIsDisplayed()

        composeTestRule
            .onNodeWithTag("decision_history_tab_assessments")
            .performSemanticsAction(SemanticsActions.OnClick)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("assessment_card_rec_hist_1").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("rec_snapshot_dialog").assertIsDisplayed()
    }

    @Test
    fun recommendationDetailSheet_showsCultivarSpinnerAndDisablesActionsWhileEvaluating() {
        val tomato = samplePlant("plant_tomato", "Tomato")
        val cultivar = sampleCultivar("cult_sungold", tomato.id, "Sungold")
        val eval =
            sampleEvaluation(
                plant = tomato,
                cultivar = cultivar,
                status = RecommendationStatus.RECOMMENDED,
                ruleStatus = RuleStatus.ACTIVE,
                growthStage = null,
                conflictNotes = emptyList(),
            )

        composeTestRule.setContent {
            MyTuinTheme {
                RecommendationDetailSheet(
                    evaluation = eval,
                    onDismiss = {},
                    onPlanCrop = {},
                    onPlantNow = {},
                    onRequestOverride = {},
                    onRecordSoilConditions = {},
                    isEvaluatingCultivar = true,
                    pendingCultivarId = cultivar.id,
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("cultivar_evaluating_indicator").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("planner_create_plan_button").performScrollTo().assertIsNotEnabled()
        composeTestRule.onNodeWithTag("planner_plant_now_button").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun createPlanDialog_showsInlineAndPinnedValidationErrorOnSaveWhenEmpty() {
        var confirmed = false
        composeTestRule.setContent {
            MyTuinTheme {
                CreatePlanDialog(
                    spaces = listOf(sampleSpace("space_1", "North Bed")),
                    plants = listOf(samplePlant("plant_tomato", "Tomato")),
                    initialSpaceId = null,
                    onDismiss = {},
                    onConfirm = { _, _, _, _, _, _, _, _, _ -> confirmed = true },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("create_plan_validation_error", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("create_plan_pinned_error").assertDoesNotExist()
        composeTestRule.onNodeWithTag("save_plan_button").performClick()
        composeTestRule.waitForIdle()

        assertFalse(confirmed)
        composeTestRule.onNodeWithTag("create_plan_validation_error", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("create_plan_pinned_error").assertIsDisplayed()
    }

    @Test
    fun editPlanDialog_disablesSaveWhenEndDatePrecedesStartDate() {
        val invalidPlan =
            Plan(
                id = "plan_invalid_dates",
                gardenId = "garden_1",
                planType = ActivityType.PLANTING,
                status = PlanningStatus.PLANNED,
                recordStatus = RecordStatus.ACTIVE,
                createdAt = 1L,
                updatedAt = 1L,
                plannedStart = KnownDate(LocalDate.of(2026, 6, 20)),
                plannedEnd = KnownDate(LocalDate.of(2026, 6, 10)),
                quantity = null,
                unit = null,
                priority = PlanningPriority.NORMAL,
                recurrence = null,
                notes = "Bad dates",
            )

        composeTestRule.setContent {
            MyTuinTheme {
                EditPlanDialog(
                    plan = invalidPlan,
                    onDismiss = {},
                    onSave = { _, _, _, _, _, _, _, _, _, _ -> },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("edit_plan_date_error").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("edit_plan_save_button").assertIsNotEnabled()
    }

    @Test
    fun planDetailContent_archivedPlanHidesMutationsAndSingleTargetCannotBeRemoved() {
        val archivedPlan =
            Plan(
                id = "plan_archived",
                gardenId = "garden_1",
                planType = ActivityType.WATERING,
                status = PlanningStatus.PLANNED,
                recordStatus = RecordStatus.ARCHIVED,
                createdAt = 1L,
                updatedAt = 1L,
                plannedStart = KnownDate(LocalDate.of(2026, 5, 10)),
                plannedEnd = null,
                quantity = null,
                unit = null,
                priority = PlanningPriority.NORMAL,
                notes = "Archived bed water",
                recurrence = null,
            )
        val target = PlanTarget("plan_archived", PlanTargetType.GROWING_SPACE, "space_1", null, null)
        val uiState =
            PlanDetailUiState(
                isLoading = false,
                plan = archivedPlan,
                targets = listOf(PlanTargetUi(target = target, label = "North Bed")),
            )

        composeTestRule.setContent {
            MyTuinTheme {
                PlanDetailContent(
                    uiState = uiState,
                    plan = archivedPlan,
                    onOpenEdit = {},
                    onOpenAddTarget = {},
                    onOpenQuickLog = {},
                    onEditActivity = {},
                    onSpaceClick = {},
                    onPlantClick = {},
                    onPlantFromPlan = { _, _, _, _ -> },
                    onUpdateStatus = {},
                    onToggleTarget = {},
                    onRemoveTarget = {},
                    onArchive = {},
                    onRestore = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("archived_plan_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("plan_detail_add_target_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("plan_detail_complete_button").assertDoesNotExist()
        composeTestRule.onNode(isToggleable()).assertIsNotEnabled()
    }

    private fun sampleGarden(): Garden =
        Garden(
            id = "garden_1",
            name = "Home Plot",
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

    private fun sampleSpace(
        id: String,
        name: String,
    ): GrowingSpace =
        GrowingSpace(
            id = id,
            gardenId = "garden_1",
            name = name,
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
            family = "Solanaceae",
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

    private fun sampleCultivar(
        id: String,
        plantId: String,
        name: String,
    ): Cultivar =
        Cultivar(
            id = id,
            plantId = plantId,
            name = name,
            description = null,
            notes = null,
            status = RecordStatus.ACTIVE,
            createdAt = 1L,
            updatedAt = 1L,
        )

    private fun sampleEvaluation(
        plant: Plant,
        cultivar: Cultivar?,
        status: RecommendationStatus,
        ruleStatus: RuleStatus,
        growthStage: GrowthStage?,
        conflictNotes: List<String>,
    ): PlantRecommendationEvaluation =
        PlantRecommendationEvaluation(
            plant = plant,
            matchedCultivar = cultivar,
            availableCultivars = listOfNotNull(cultivar),
            status = status,
            confidence = Confidence.MODERATE,
            summaryLine = "${plant.canonicalName} matches light and bed depth",
            factors =
                listOf(
                    EvaluatedFactor(
                        dimension = SuitabilityDimension.PH,
                        result = RecommendationFactorResult.GOOD,
                        confidence = Confidence.MODERATE,
                        weight = 1.0,
                        reasonType = RecommendationReasonType.PH_MATCH,
                        shortSummary = "Soil pH looks suitable",
                        detailExplanation = "Bed pH is within target range",
                        ruleId = "rule_ph_check",
                        ruleStatus = ruleStatus,
                    ),
                ),
            conditionsRequired = emptyList(),
            missingInformation = emptyList(),
            preferenceEffect = PreferenceEffectType.NEUTRAL,
            preferenceNotes = null,
            personalHistoryEffect = PersonalHistoryEffectType.NONE,
            personalHistoryNotes = null,
            rotationGroupNames = emptyList(),
            companionNotes = emptyList(),
            avoidConflictNotes = emptyList(),
            seasonalWindowNote = null,
            evidenceRefs = emptyList(),
            evaluatedGrowthStage = growthStage,
            conflictNotes = conflictNotes,
        )
}
