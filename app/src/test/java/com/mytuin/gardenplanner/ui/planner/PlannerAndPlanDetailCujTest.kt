package com.mytuin.gardenplanner.ui.planner

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlanTarget
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.recommendations.EvaluatedFactor
import com.mytuin.gardenplanner.domain.recommendations.PersonalHistoryEffectType
import com.mytuin.gardenplanner.domain.recommendations.PlantRecommendationEvaluation
import com.mytuin.gardenplanner.domain.recommendations.PreferenceEffectType
import com.mytuin.gardenplanner.domain.recommendations.RuleStatus
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.GrowthStage
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.PlanRecurrence
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationReasonType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension
import com.mytuin.gardenplanner.ui.theme.MyTuinTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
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
                growthStage = GrowthStage.ESTABLISHED,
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

        composeTestRule.onNodeWithTag("recommendation_growth_stage_note").assertIsDisplayed()
        composeTestRule.onNodeWithTag("experimental_factor_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("recommendation_conflicts_section").assertIsDisplayed()
        composeTestRule.onNodeWithTag("planner_create_plan_button").performClick()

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

        composeTestRule.onNodeWithTag("planner_override_button").performClick()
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

        composeTestRule.setContent {
            MyTuinTheme {
                ForwardPlanTab(
                    uiState = uiState,
                    onSelectHorizon = { selectedHorizon = it },
                    onSelectGroupBy = {},
                    onToggleUnplannedOnly = { toggledUnplanned = true },
                    onExploreSpaceMonth = { _, _ -> },
                    onPlanCropInSpaceMonth = { _, _, _ -> },
                    onInspectEvaluation = {},
                    onCreateGrowingSpace = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("forward_horizon_6m").performClick()
        composeTestRule.onNodeWithTag("forward_unplanned_filter").performClick()
        assertEquals(6, selectedHorizon)
        assertTrue(toggledUnplanned)

        composeTestRule.setContent {
            MyTuinTheme {
                ForwardPlanTab(
                    uiState = uiState.copy(forwardUnplannedOnly = true),
                    onSelectHorizon = {},
                    onSelectGroupBy = {},
                    onToggleUnplannedOnly = {},
                    onExploreSpaceMonth = { _, _ -> },
                    onPlanCropInSpaceMonth = { _, _, _ -> },
                    onInspectEvaluation = {},
                    onCreateGrowingSpace = {},
                )
            }
        }
        composeTestRule.waitForIdle()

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
                plannedStart = KnownDate.Exact(2026, 5, 10),
                plannedEnd = null,
                quantity = null,
                unit = null,
                priority = PlanningPriority.MEDIUM,
                notes = "Sow early greens",
                recurrence = PlanRecurrence.ONCE,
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
            confidence = Confidence.MEDIUM,
            summaryLine = "${plant.canonicalName} matches light and bed depth",
            factors =
                listOf(
                    EvaluatedFactor(
                        dimension = SuitabilityDimension.SOIL_PH,
                        result = RecommendationFactorResult.PASS,
                        confidence = Confidence.MEDIUM,
                        weight = 1.0,
                        reasonType = RecommendationReasonType.SOIL_PH_MATCH,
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
