package com.mytuin.gardenplanner.domain.recommendations

import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GeometryDimensionsCalculator
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.PlantInstanceHistory
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.rules.SeasonResolver
import com.mytuin.gardenplanner.domain.usecases.recommendation.EvaluateSpaceRecommendations
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.DroughtTolerance
import com.mytuin.gardenplanner.domain.vocabulary.FertilityRequirement
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.GrowthRate
import com.mytuin.gardenplanner.domain.vocabulary.HeatTolerance
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.MaintenanceDemand
import com.mytuin.gardenplanner.domain.vocabulary.MaturityClassification
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PollinationRequirement
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemPriority
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationReasonType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.SalinityTolerance
import com.mytuin.gardenplanner.domain.vocabulary.Season
import com.mytuin.gardenplanner.domain.vocabulary.ShadeTolerance
import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension
import com.mytuin.gardenplanner.domain.vocabulary.SupportRequirement
import com.mytuin.gardenplanner.domain.vocabulary.TemperatureClass
import com.mytuin.gardenplanner.domain.vocabulary.Toxicity
import com.mytuin.gardenplanner.domain.vocabulary.WaterRequirement
import com.mytuin.gardenplanner.domain.vocabulary.WaterloggingTolerance
import com.mytuin.gardenplanner.testdoubles.FakeActivityRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeDisplayPreferencesRepository
import com.mytuin.gardenplanner.testdoubles.FakeExperimentRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenPreferenceRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestLossRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestRepository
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
import com.mytuin.gardenplanner.testdoubles.FakeSpatialObjectRepository
import com.mytuin.gardenplanner.testdoubles.FakeUserDecisionRepository
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendationStabilisationTest {
    private val estimator = SoilProfileEstimator()
    private val engine = RecommendationEngine(estimator)
    private val shSummerMillis = epochMillis(2026, 1, 15)
    private val shLateSummerMillis = epochMillis(2026, 3, 15)

    @Test
    fun future_target_month_suppresses_ephemeral_weather_measurements() {
        val context =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.SOUTHERN),
                space = sampleSpace("s1", "Bed 1"),
                nowMillis = shSummerMillis,
                targetMonth = 7,
                measurements =
                    listOf(
                        sampleMeasurement("m_temp", MeasurementProperty.TEMPERATURE, 31.0, QuantityUnit.CELSIUS, LocalDate.of(2026, 1, 14)),
                        sampleMeasurement("m_hum", MeasurementProperty.HUMIDITY, 88.0, QuantityUnit.PERCENT, LocalDate.of(2026, 1, 14)),
                        sampleMeasurement("m_moist", MeasurementProperty.MOISTURE, 15.0, QuantityUnit.PERCENT, LocalDate.of(2026, 1, 14)),
                        sampleMeasurement("m_ph", MeasurementProperty.PH, 6.4, QuantityUnit.PH, LocalDate.of(2026, 1, 14)),
                    ),
            )

        val summary =
            estimator.summarize(
                space = context.space,
                measurements = context.measurements,
                observations = context.observations,
                soilRecords = context.soilRecords,
                hemisphere = context.garden.hemisphere,
                nowMillis = context.nowMillis,
                targetMonth = context.targetMonth,
                activities = context.activities,
                zoneId = ZoneOffset.UTC,
            )
        assertNull(summary.temperatureC.value)
        assertNull(summary.humidityPercent.value)
        assertNull(summary.moisturePercent.value)
        assertEquals(6.4, summary.ph.value ?: 0.0, 0.01)
    }

    @Test
    fun pollination_does_not_count_single_plant_as_partner_and_prefers_same_space() {
        val apple =
            samplePlant("p_apple", "Apple").copy(
                pollinationRequirement = PollinationRequirement.CROSS_POLLINATION_REQUIRED,
            )
        val sameSpaceSingle = sampleInstance("i1", "p_apple", "s1", PlantInstanceLifecycle.PLANTED).copy(quantity = 1)
        val singleContext =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.SOUTHERN),
                space = sampleSpace("s1", "Orchard 1"),
                nowMillis = shSummerMillis,
                plantInstances = listOf(sameSpaceSingle),
                allPlantsById = mapOf("p_apple" to apple),
            )
        val singleEval = engine.evaluateSpace(singleContext, listOf(PlantKnowledgeBundle(apple))).evaluations.single()
        val singlePoll = singleEval.factors.first { it.ruleId == RecommendationRuleRegistry.RULE_POLLINATION_PARTNER }
        assertEquals(RecommendationFactorResult.MARGINAL, singlePoll.result)

        val sameSpacePair = sampleInstance("i2", "p_apple", "s1", PlantInstanceLifecycle.PLANTED).copy(quantity = 2)
        val pairContext = singleContext.copy(plantInstances = listOf(sameSpacePair))
        val pairEval = engine.evaluateSpace(pairContext, listOf(PlantKnowledgeBundle(apple))).evaluations.single()
        val pairPoll = pairEval.factors.first { it.ruleId == RecommendationRuleRegistry.RULE_POLLINATION_PARTNER }
        assertEquals(RecommendationFactorResult.GOOD, pairPoll.result)
        assertTrue(pairPoll.detailExplanation.contains("active in this space", ignoreCase = true))
    }

    @Test
    fun disease_scoping_ignores_other_bed_plant_instance_and_avoids_false_substring_match() {
        val tomato = samplePlant("p_tomato", "Tomato", family = "Solanaceae")
        val bedBInstance = sampleInstance("i_bed_b", "p_tomato", "s2", PlantInstanceLifecycle.PLANTED)
        val bedBProblem =
            sampleProblem("prob_b", "White rot", ProblemCategory.DISEASE, ProblemStatus.ACTIVE, growingSpaceId = null)
                .copy(plantInstanceId = "i_bed_b")
        val context =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.SOUTHERN),
                space = sampleSpace("s1", "Bed A"),
                nowMillis = shSummerMillis,
                plantInstances = listOf(bedBInstance),
                problems = listOf(bedBProblem),
                allPlantsById = mapOf("p_tomato" to tomato),
            )

        val eval = engine.evaluateSpace(context, listOf(PlantKnowledgeBundle(tomato))).evaluations.single()
        assertFalse(eval.factors.any { it.evidenceRefs.any { ref -> ref.sourceId == "prob_b" } })

        // Verify "White rot" linked to an unrelated plant in Bed A does not falsely match "Cabbage White Caterpillars" on kale
        val kale = samplePlant("plant_kale", "Kale", family = "Brassicaceae")
        val carrot = samplePlant("plant_carrot", "Carrot", family = "Apiaceae")
        val carrotInBedA = sampleInstance("i_carrot_a", "plant_carrot", "s1", PlantInstanceLifecycle.PLANTED)
        val whiteRotOnCarrot =
            sampleProblem("prob_wr", "White rot", ProblemCategory.PEST, ProblemStatus.ACTIVE, growingSpaceId = "s1")
                .copy(plantInstanceId = "i_carrot_a")
        val wrContext =
            context.copy(
                plantInstances = listOf(carrotInBedA),
                problems = listOf(whiteRotOnCarrot),
                allPlantsById = mapOf("plant_kale" to kale, "plant_carrot" to carrot),
            )
        val wrEval = engine.evaluateSpace(wrContext, listOf(PlantKnowledgeBundle(kale))).evaluations.single()
        assertFalse(wrEval.factors.any { it.evidenceRefs.any { ref -> ref.sourceId == "prob_wr" } })
    }

    @Test
    fun per_factor_mitigation_prevents_minor_timing_condition_from_mitigating_poor_blocker() {
        val poorMaturity =
            EvaluatedFactor(
                dimension = SuitabilityDimension.TIMING,
                result = RecommendationFactorResult.POOR,
                confidence = Confidence.HIGH,
                weight = 1.5,
                reasonType = RecommendationReasonType.ENVIRONMENTAL_CONSTRAINT,
                shortSummary = "Too late in season",
                detailExplanation = "Insufficient season left.",
                ruleId = RecommendationRuleRegistry.RULE_MATURITY_WINDOW,
            )
        val unrelatedTimingCondition =
            ConditionRequirement(
                title = "Succession timing",
                detail = "Use succession sowing next month",
                mitigatesDimension = SuitabilityDimension.TIMING,
                mitigatesRuleId = RecommendationRuleRegistry.RULE_SEASONAL_TIMING,
            )
        val dummyConditionSummary =
            estimator.summarize(
                space = sampleSpace("s1", "Bed 1"),
                measurements = emptyList(),
                observations = emptyList(),
                soilRecords = emptyList(),
                hemisphere = Hemisphere.SOUTHERN,
                nowMillis = shSummerMillis,
                zoneId = ZoneOffset.UTC,
            )
        val outcome =
            RecommendationSynthesis.synthesizeStatusAndConfidence(
                factors = listOf(poorMaturity),
                conditions = listOf(unrelatedTimingCondition),
                condition = dummyConditionSummary,
            )
        assertNotNull(outcome)
        assertTrue(
            outcome.status == RecommendationStatus.NOT_RECOMMENDED ||
                outcome.status == RecommendationStatus.UNSUITABLE,
        )
    }

    @Test
    fun active_edited_instance_in_same_space_history_is_not_treated_as_past_cleared_crop() {
        val tomato = samplePlant("p_tomato", "Tomato", family = "Solanaceae")
        val activeStillInBedA = sampleInstance("i1", "p_tomato", "s1", PlantInstanceLifecycle.PLANTED)
        val editedHistoryInBedA =
            PlantInstanceHistory(
                id = "h1",
                plantInstanceId = "i1",
                growingSpaceId = "s1",
                spatialObjectId = null,
                geometry = null,
                validFrom = epochMillis(2025, 11, 1),
                validTo = epochMillis(2026, 1, 1),
                recordedAt = epochMillis(2026, 1, 1),
                reason = "Adjusted marker position",
            )
        val context =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.SOUTHERN),
                space = sampleSpace("s1", "Bed A"),
                nowMillis = shSummerMillis,
                plantInstances = listOf(activeStillInBedA),
                plantHistoryInSpace = listOf(editedHistoryInBedA),
                allPlantsById = mapOf("p_tomato" to tomato),
            )
        val fastSpinach = samplePlant("p_spinach", "Spinach", family = "Amaranthaceae")
        val spinachBundle =
            PlantKnowledgeBundle(
                plant = fastSpinach,
                numericFacts =
                    listOf(
                        PlantNumericFact("p_spinach", PlantNumericFactKind.DAYS_TO_MATURITY, 30.0, 40.0, 35.0, QuantityUnit.DAY, null),
                    ),
            )
        val eval = engine.evaluateSpace(context, listOf(spinachBundle)).evaluations.single()
        assertFalse(
            eval.factors.any {
                it.ruleId == RecommendationRuleRegistry.RULE_SUCCESSION_FIT &&
                    it.shortSummary.contains("cleared bed", ignoreCase = true)
            },
        )
    }

    @Test
    fun light_and_water_extremes_report_expected_severity() {
        val shadePlant = samplePlant("p_fern", "Shade Fern", light = LightRequirement.FULL_SHADE)
        val sunnyCtx =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.SOUTHERN),
                space = sampleSpace("s1", "Sunny Bed"),
                nowMillis = shSummerMillis,
                measurements =
                    listOf(
                        sampleMeasurement("m_sun", MeasurementProperty.SUNLIGHT_HOURS, 8.0, QuantityUnit.HOUR, LocalDate.of(2026, 1, 10)),
                    ),
            )
        val shadeEval = engine.evaluateSpace(sunnyCtx, listOf(PlantKnowledgeBundle(shadePlant))).evaluations.single()
        assertEquals(
            RecommendationFactorResult.POOR,
            shadeEval.factors.first { it.ruleId == RecommendationRuleRegistry.RULE_LIGHT_MATCH }.result,
        )

        val thirstyPlant = samplePlant("p_taro", "Taro")
        val thirstyBundle =
            PlantKnowledgeBundle(
                plant = thirstyPlant,
                multiValues = listOf(PlantMultiValue.WaterRequirementLevel("p_taro", WaterRequirement.VERY_HIGH, null)),
            )
        val dryCtx =
            sunnyCtx.copy(
                measurements =
                    listOf(
                        sampleMeasurement("m_dry", MeasurementProperty.MOISTURE, 15.0, QuantityUnit.PERCENT, LocalDate.of(2026, 1, 10)),
                    ),
            )
        val dryEval = engine.evaluateSpace(dryCtx, listOf(thirstyBundle)).evaluations.single()
        assertEquals(
            RecommendationFactorResult.MARGINAL,
            dryEval.factors.first { it.ruleId == RecommendationRuleRegistry.RULE_WATER_DEMAND }.result,
        )

        val cactus = samplePlant("p_cactus", "Desert Cactus")
        val cactusBundle =
            PlantKnowledgeBundle(
                plant = cactus,
                multiValues = listOf(PlantMultiValue.WaterRequirementLevel("p_cactus", WaterRequirement.VERY_LOW, null)),
            )
        val wetCtx =
            sunnyCtx.copy(
                measurements =
                    listOf(
                        sampleMeasurement("m_wet", MeasurementProperty.MOISTURE, 90.0, QuantityUnit.PERCENT, LocalDate.of(2026, 1, 10)),
                    ),
            )
        val wetEval = engine.evaluateSpace(wetCtx, listOf(cactusBundle)).evaluations.single()
        assertEquals(
            RecommendationFactorResult.POOR,
            wetEval.factors.first { it.ruleId == RecommendationRuleRegistry.RULE_WATER_DEMAND }.result,
        )
    }

    @Test
    fun cool_season_heat_sensitive_plant_emits_single_heat_tolerance_factor() {
        val lettuce =
            samplePlant("p_lettuce", "Lettuce").copy(
                temperatureClass = TemperatureClass.COOL_SEASON,
                heatTolerance = HeatTolerance.SENSITIVE,
            )
        val hotCtx =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.SOUTHERN),
                space = sampleSpace("s1", "Bed 1"),
                nowMillis = shSummerMillis,
                measurements =
                    listOf(
                        sampleMeasurement("m_hot", MeasurementProperty.TEMPERATURE, 33.0, QuantityUnit.CELSIUS, LocalDate.of(2026, 1, 14)),
                    ),
            )
        val eval = engine.evaluateSpace(hotCtx, listOf(PlantKnowledgeBundle(lettuce))).evaluations.single()
        val heatFactors = eval.factors.filter { it.ruleId == RecommendationRuleRegistry.RULE_HEAT_TOLERANCE }
        assertEquals(1, heatFactors.size)
    }

    @Test
    fun unmeasured_moisture_one_sided_ph_and_unknown_hemisphere_preserve_unknowns() {
        assertEquals(Season.UNKNOWN, SeasonResolver.resolveSeason(1, Hemisphere.UNKNOWN))
        assertEquals(Season.UNKNOWN, SeasonResolver.resolveSeason(7, Hemisphere.GLOBAL))

        val crop = samplePlant("p_crop", "Test Crop")
        val planted = sampleInstance("i1", "p_crop", "s1", PlantInstanceLifecycle.PLANTED)
        val bundle =
            PlantKnowledgeBundle(
                plant = crop,
                numericFacts =
                    listOf(
                        PlantNumericFact("p_crop", PlantNumericFactKind.PREFERRED_PH, 6.0, null, null, QuantityUnit.PH, null),
                    ),
            )
        val ctx =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.SOUTHERN),
                space = sampleSpace("s1", "Bed 1"),
                nowMillis = shSummerMillis,
                plantInstances = listOf(planted),
                measurements =
                    listOf(
                        sampleMeasurement("m_ph", MeasurementProperty.PH, 7.8, QuantityUnit.PH, LocalDate.of(2026, 1, 10)),
                    ),
            )
        val eval = engine.evaluateSpace(ctx, listOf(bundle)).evaluations.single()
        // One-sided min pH (6.0) with no max bound must not fabricate a max pH failure at 7.8
        assertEquals(
            RecommendationFactorResult.EXCELLENT,
            eval.factors.first { it.ruleId == RecommendationRuleRegistry.RULE_SOIL_PH }.result,
        )
        // Unmeasured moisture must not trigger a dry-soil warning
        assertFalse(
            eval.factors.any { it.shortSummary.contains("dry soil", ignoreCase = true) },
        )
    }

    @Test
    fun pre_harvest_window_not_cleared_and_runway_uses_exact_calendar_days() {
        val exactDays =
            RecommendationSuccessionAndTimingEvaluator.remainingSafeSeasonDays(
                startDate = LocalDate.of(2026, 3, 15),
                hemisphere = Hemisphere.SOUTHERN,
                isWarm = true,
            )
        // Southern Hemisphere warm season ends May 31: 16 days left in Mar + 30 Apr + 31 May = 77 days
        assertEquals(77, exactDays)

        val tomato = samplePlant("p_tomato", "Tomato", family = "Solanaceae")
        val planted =
            sampleInstance("i1", "p_tomato", "s1", PlantInstanceLifecycle.PLANTED)
                .copy(plantedDate = KnownDate(LocalDate.of(2025, 11, 1)))
        val ctx =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.SOUTHERN),
                space = sampleSpace("s1", "Bed 1"),
                nowMillis = shSummerMillis,
                targetMonth = 3,
                plantInstances = listOf(planted),
                allPlantsById = mapOf("p_tomato" to tomato),
                temporalFactsByPlantId =
                    mapOf(
                        "p_tomato" to
                            listOf(
                                PlantTemporalFact(
                                    plantId = "p_tomato",
                                    factKind = PlantTemporalFactKind.HARVEST_PERIOD,
                                    startMonth = 1,
                                    startDay = null,
                                    endMonth = 3,
                                    endDay = null,
                                    season = Season.SUMMER,
                                    hemisphere = Hemisphere.SOUTHERN,
                                    geographicScope = null,
                                    notes = null,
                                ),
                            ),
                    ),
            )
        val effective =
            RecommendationSuccessionAndTimingEvaluator.effectiveInstancesForOccupancy(
                context = ctx,
                numericFactsByPlantId = emptyMap(),
                temporalFactsByPlantId = ctx.temporalFactsByPlantId,
                cultivarOverridesById = emptyMap(),
            )
        assertEquals(1, effective.size)
    }

    @Test
    fun fast_cultivar_is_boosted_on_tight_runway_inside_planting_window() {
        val bean = samplePlant("p_bean", "Bush Bean")
        val slow = Cultivar("c_slow", "p_bean", "Late Pod", null, null, RecordStatus.ACTIVE, 1L, 1L)
        val fast = Cultivar("c_fast", "p_bean", "Early Sprint", null, null, RecordStatus.ACTIVE, 1L, 1L)
        val bundle =
            PlantKnowledgeBundle(
                plant = bean,
                cultivars = listOf(slow, fast),
                cultivarOverrides =
                    mapOf(
                        "c_slow" to CultivarTraitOverride(cultivarId = "c_slow", daysToMaturityTypical = 95),
                        "c_fast" to CultivarTraitOverride(cultivarId = "c_fast", daysToMaturityTypical = 45),
                    ),
                temporalFacts =
                    listOf(
                        PlantTemporalFact(
                            plantId = "p_bean",
                            factKind = PlantTemporalFactKind.PLANTING_PERIOD,
                            startMonth = 10,
                            startDay = null,
                            endMonth = 3,
                            endDay = null,
                            season = Season.SUMMER,
                            hemisphere = Hemisphere.SOUTHERN,
                            geographicScope = null,
                            notes = null,
                        ),
                    ),
            )
        val ctx =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.SOUTHERN),
                space = sampleSpace("s1", "Bed 1"),
                nowMillis = shLateSummerMillis,
            )
        val fastEval = engine.evaluateForCultivar(ctx, bundle, "c_fast")
        val slowEval = engine.evaluateForCultivar(ctx, bundle, "c_slow")
        assertTrue(fastEval.rankingScore > slowEval.rankingScore)
    }

    @Test
    fun negation_and_word_boundary_checks_block_false_positive_phrases() {
        assertFalse(SoilProfileInference.matchesAffirmativePhrase("no frost seen overnight", "frost"))
        assertTrue(SoilProfileInference.matchesAffirmativePhrase("light frost on the leaves", "frost"))
        assertFalse(SoilProfileInference.matchesAffirmativePhrase("crop rotation plan complete", "rot"))
        assertFalse(SoilProfileInference.matchesAffirmativePhrase("peach tree pruning", "pea"))
    }

    @Test
    fun soil_estimator_converts_fahrenheit_overrides_very_stale_space_ph_and_skips_activity_conflicts() {
        val freshAreaPh =
            sampleMeasurement("m_area_ph", MeasurementProperty.PH, 6.8, QuantityUnit.PH, LocalDate.of(2026, 1, 10))
                .copy(growingSpaceId = null, areaId = "area-1")
        val veryStaleSpacePh =
            sampleMeasurement("m_stale_ph", MeasurementProperty.PH, 5.1, QuantityUnit.PH, LocalDate.of(2024, 1, 1))
                .copy(growingSpaceId = "s1", areaId = "area-1")
        val tempF =
            sampleMeasurement("m_temp_f", MeasurementProperty.TEMPERATURE, 77.0, QuantityUnit.FAHRENHEIT, LocalDate.of(2026, 1, 12))
                .copy(growingSpaceId = "s1")
        val recentPhLow =
            sampleMeasurement("m_ph_low", MeasurementProperty.PH, 5.5, QuantityUnit.PH, LocalDate.of(2026, 1, 1))
                .copy(growingSpaceId = "s1")
        val recentPhHigh =
            sampleMeasurement("m_ph_high", MeasurementProperty.PH, 7.0, QuantityUnit.PH, LocalDate.of(2026, 1, 12))
                .copy(growingSpaceId = "s1")
        val liming =
            Activity(
                id = "act_lime",
                gardenId = "garden-1",
                activityType = ActivityType.SOIL_WORK,
                occurredAt = epochMillis(2026, 1, 5),
                createdAt = epochMillis(2026, 1, 5),
                areaId = "area-1",
                growingSpaceId = "s1",
                spatialObjectId = null,
                plantInstanceId = null,
                planId = null,
                quantity = null,
                unit = null,
                detail = ActivityDetail.SoilWork(method = null),
                dataOrigin = null,
                status = RecordStatus.ACTIVE,
                notes = "Applied dolomitic lime",
            )
        val ctx =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.SOUTHERN),
                space = sampleSpace("s1", "Bed 1").copy(areaId = "area-1"),
                nowMillis = shSummerMillis,
                measurements = listOf(veryStaleSpacePh, freshAreaPh, tempF),
            )
        val summary =
            estimator.summarize(
                space = ctx.space,
                measurements = ctx.measurements,
                observations = ctx.observations,
                soilRecords = ctx.soilRecords,
                hemisphere = ctx.garden.hemisphere,
                nowMillis = ctx.nowMillis,
                activities = ctx.activities,
                zoneId = ZoneOffset.UTC,
            )
        assertEquals(6.8, summary.ph.value ?: 0.0, 0.01)
        assertEquals(25.0, summary.temperatureC.value ?: 0.0, 0.1)
        assertTrue(
            summary.temperatureC.summary
                .orEmpty()
                .contains("°C"),
        )

        val limedSummary =
            estimator.summarize(
                space = ctx.space,
                measurements = listOf(recentPhLow, recentPhHigh),
                observations = emptyList(),
                soilRecords = emptyList(),
                hemisphere = ctx.garden.hemisphere,
                nowMillis = ctx.nowMillis,
                activities = listOf(liming),
                zoneId = ZoneOffset.UTC,
            )
        assertFalse(limedSummary.conflictNotes.any { it.contains("pH", ignoreCase = true) })
    }

    @Test
    fun synthesis_summary_prioritizes_poor_then_weight_and_downgrades_low_confidence() {
        val minorMarginal =
            EvaluatedFactor(
                dimension = SuitabilityDimension.SPACE,
                result = RecommendationFactorResult.MARGINAL,
                confidence = Confidence.HIGH,
                weight = 2.0,
                reasonType = RecommendationReasonType.SPACE_CONSTRAINT,
                shortSummary = "Slightly snug spacing",
                detailExplanation = "Snug",
            )
        val blockerPoor =
            EvaluatedFactor(
                dimension = SuitabilityDimension.LIGHT,
                result = RecommendationFactorResult.POOR,
                confidence = Confidence.LOW,
                weight = 1.0,
                reasonType = RecommendationReasonType.ENVIRONMENTAL_CONSTRAINT,
                shortSummary = "Deep shade mismatch",
                detailExplanation = "Shade",
            )
        val summary =
            RecommendationSynthesis.buildSummaryLine(
                status = RecommendationStatus.NOT_RECOMMENDED,
                prefOutcome = RecommendationSynthesis.PreferenceOutcome(PreferenceEffectType.NEUTRAL, null),
                factors = listOf(minorMarginal, blockerPoor),
                plant = samplePlant("p1", "Tomato"),
            )
        assertEquals("Deep shade mismatch", summary)

        val dummyConditionSummary =
            estimator.summarize(
                space = sampleSpace("s1", "Bed 1"),
                measurements = emptyList(),
                observations = emptyList(),
                soilRecords = emptyList(),
                hemisphere = Hemisphere.SOUTHERN,
                nowMillis = shSummerMillis,
                zoneId = ZoneOffset.UTC,
            )
        val baselineGoodHigh =
            listOf(
                SuitabilityDimension.WATER,
                SuitabilityDimension.SOIL,
                SuitabilityDimension.PH,
                SuitabilityDimension.TEMPERATURE,
                SuitabilityDimension.TIMING,
            ).map { dim ->
                blockerPoor.copy(
                    dimension = dim,
                    result = RecommendationFactorResult.GOOD,
                    confidence = Confidence.HIGH,
                )
            }
        val conf =
            RecommendationSynthesis.synthesizeStatusAndConfidence(
                factors =
                    listOf(
                        blockerPoor.copy(result = RecommendationFactorResult.GOOD, confidence = Confidence.LOW),
                        minorMarginal.copy(result = RecommendationFactorResult.GOOD, confidence = Confidence.LOW),
                    ) + baselineGoodHigh,
                conditions = emptyList(),
                condition = dummyConditionSummary,
            )
        assertEquals(Confidence.MODERATE, conf.confidence)
        val threeCoreLow =
            RecommendationSynthesis.synthesizeStatusAndConfidence(
                factors =
                    listOf(
                        blockerPoor.copy(
                            dimension = SuitabilityDimension.LIGHT,
                            result = RecommendationFactorResult.GOOD,
                            confidence = Confidence.LOW,
                        ),
                        blockerPoor.copy(
                            dimension = SuitabilityDimension.WATER,
                            result = RecommendationFactorResult.GOOD,
                            confidence = Confidence.LOW,
                        ),
                        blockerPoor.copy(
                            dimension = SuitabilityDimension.SOIL,
                            result = RecommendationFactorResult.GOOD,
                            confidence = Confidence.LOW,
                        ),
                    ),
                conditions = emptyList(),
                condition = dummyConditionSummary,
            )
        assertEquals(Confidence.LOW, threeCoreLow.confidence)
    }

    @Test
    fun spatial_adjacency_detects_parallel_beds_and_computes_area_weighted_centroid() {
        val bedA = rectGeometry(0.0, 0.0, 10.0, 1.0)
        val bedB = rectGeometry(0.0, 2.0, 10.0, 3.0)
        assertEquals(1.0, SpatialAdjacencyCalculator.minDistanceMetres(bedA, bedB), 1e-6)

        val lShape =
            Geometry.Polygon(
                ring =
                    listOf(
                        Coordinate(0.0, 0.0),
                        Coordinate(4.0, 0.0),
                        Coordinate(4.0, 1.0),
                        Coordinate(1.0, 1.0),
                        Coordinate(1.0, 4.0),
                        Coordinate(0.0, 4.0),
                        Coordinate(0.0, 0.0),
                    ),
            )
        // Exact shoelace area-weighted centroid of L-shape (area = 7):
        // Rect [0..4]x[0..1]: area 4, center (2.0, 0.5)
        // Rect [0..1]x[1..4]: area 3, center (0.5, 2.5)
        // Centroid = ((8 + 1.5)/7, (2 + 7.5)/7) = (1.3571, 1.3571)
        val centroid = GeometryDimensionsCalculator.centroidOf(lShape)!!
        assertEquals(9.5 / 7.0, centroid.x, 1e-3)
        assertEquals(9.5 / 7.0, centroid.y, 1e-3)
        assertEquals(centroid.x, SpatialAdjacencyCalculator.centroid(lShape).x, 1e-6)
    }

    @Test
    fun personal_findings_ph_trend_uses_365_day_window_around_latest_reading() {
        val oldOutlier =
            sampleMeasurement("m_old", MeasurementProperty.PH, 4.5, QuantityUnit.PH, LocalDate.of(2022, 1, 1))
                .copy(growingSpaceId = "s1")
        val recent1 =
            sampleMeasurement("m_r1", MeasurementProperty.PH, 6.4, QuantityUnit.PH, LocalDate.of(2025, 10, 1))
                .copy(growingSpaceId = "s1")
        val recent2 =
            sampleMeasurement("m_r2", MeasurementProperty.PH, 6.6, QuantityUnit.PH, LocalDate.of(2026, 1, 1))
                .copy(growingSpaceId = "s1")
        val findings =
            PersonalFindingsEngine.derive(
                PersonalFindingsInput(
                    gardenId = "garden-1",
                    gardenName = "Home",
                    zoneId = ZoneOffset.UTC,
                    spaces = listOf(sampleSpace("s1", "Bed 1")),
                    measurements = listOf(oldOutlier, recent1, recent2),
                    nowMillis = shSummerMillis,
                ),
            )
        val soilFinding = findings.firstOrNull { it.statement.contains("pH", ignoreCase = true) }
        assertNotNull(soilFinding)
        // Average of 6.4 and 6.6 = 6.5 (balanced), not dragged below 6.0 by 2022 outlier 4.5
        assertFalse(soilFinding!!.statement.contains("acidic", ignoreCase = true))
        assertTrue(soilFinding.statement.contains("6.5") || soilFinding.detailSummary.orEmpty().contains("6.5"))
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test
    fun observe_space_evaluation_triggers_emits_on_plant_fact_and_space_updates() =
        runTest {
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden(Hemisphere.SOUTHERN)) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(sampleSpace("s1", "Bed 1")) }
            val plantRepo = FakePlantRepository(initialPlants = listOf(samplePlant("p1", "Tomato")))
            val writeRepo = FakePlantKnowledgeWriteRepository()
            val evaluator =
                EvaluateSpaceRecommendations(
                    gardenRepository = gardenRepo,
                    areaRepository =
                        com.mytuin.gardenplanner.testdoubles
                            .FakeAreaRepository(),
                    growingSpaceRepository = spaceRepo,
                    plantRepository = plantRepo,
                    plantKnowledgeWriteRepository = writeRepo,
                    plantInstanceRepository = FakePlantInstanceRepository(),
                    plantInstanceHistoryRepository = FakePlantInstanceHistoryRepository(),
                    measurementRepository = FakeMeasurementRepository(),
                    observationRepository = FakeObservationRepository(),
                    soilRecordRepository = FakeSoilRecordRepository(),
                    harvestRepository = FakeHarvestRepository(),
                    harvestLossRepository = FakeHarvestLossRepository(),
                    problemRepository = FakeProblemRepository(),
                    spatialObjectRepository = FakeSpatialObjectRepository(),
                    gardenPreferenceRepository = FakeGardenPreferenceRepository(),
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    activityRepository = FakeActivityRepository(),
                    experimentRepository = FakeExperimentRepository(),
                    recommendationRepository = FakeRecommendationRepository(),
                    userDecisionRepository = FakeUserDecisionRepository(),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    engine = engine,
                    clock = FakeClock(shSummerMillis),
                )

            val emissions = mutableListOf<Long>()
            val job =
                launch(UnconfinedTestDispatcher(testScheduler)) {
                    evaluator.observeSpaceEvaluationTriggers("garden-1").take(3).toList(emissions)
                }
            assertEquals(1, emissions.size)

            writeRepo.upsertCultivarOverride(CultivarTraitOverride(cultivarId = "c1", daysToMaturityTypical = 60))
            assertEquals(1, emissions.size)
            advanceTimeBy(150L)
            runCurrent()
            assertEquals(2, emissions.size)

            spaceRepo.insert(sampleSpace("s2", "Bed 2"))
            advanceTimeBy(150L)
            runCurrent()
            assertEquals(3, emissions.size)
            job.cancel()
        }

    private fun epochMillis(
        year: Int,
        month: Int,
        day: Int,
    ): Long =
        LocalDate
            .of(year, month, day)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

    private fun rectGeometry(
        x1: Double,
        y1: Double,
        x2: Double,
        y2: Double,
    ): Geometry =
        Geometry.Polygon(
            ring =
                listOf(
                    Coordinate(x1, y1),
                    Coordinate(x2, y1),
                    Coordinate(x2, y2),
                    Coordinate(x1, y2),
                    Coordinate(x1, y1),
                ),
        )

    private fun sampleGarden(hemisphere: Hemisphere): Garden =
        Garden(
            id = "garden-1",
            name = "Home Garden",
            description = null,
            countryCode = "ZA",
            region = null,
            locality = null,
            latitude = null,
            longitude = null,
            timezone = "UTC",
            hemisphere = hemisphere,
            status = RecordStatus.ACTIVE,
            createdAt = 1000L,
            updatedAt = 1000L,
        )

    private fun sampleSpace(
        id: String,
        name: String,
    ): GrowingSpace =
        GrowingSpace(
            id = id,
            gardenId = "garden-1",
            name = name,
            spaceType = GrowingSpaceType.RAISED_BED,
            status = RecordStatus.ACTIVE,
            geometry = null,
            lengthMetres = 2.0,
            widthMetres = 1.0,
            heightMetres = null,
            diameterMetres = null,
            areaSquareMetres = 2.0,
            volumeCubicMetres = null,
            description = null,
            areaId = null,
            notes = null,
            createdAt = 1000L,
            updatedAt = 1000L,
        )

    private fun sampleMeasurement(
        id: String,
        property: MeasurementProperty,
        value: Double,
        unit: QuantityUnit,
        date: LocalDate,
    ): Measurement =
        Measurement(
            id = id,
            gardenId = "garden-1",
            property = property,
            value = value,
            unit = unit,
            measuredAt = KnownDate(date),
            confidence = Confidence.HIGH,
            createdAt = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            areaId = null,
            growingSpaceId = "s1",
            spatialObjectId = null,
            plantInstanceId = null,
            sourceId = null,
            notes = null,
        )

    private fun sampleInstance(
        id: String,
        plantId: String,
        spaceId: String,
        lifecycle: PlantInstanceLifecycle,
    ): PlantInstance =
        PlantInstance(
            id = id,
            gardenId = "garden-1",
            plantId = plantId,
            status = RecordStatus.ACTIVE,
            cultivarId = null,
            growingSpaceId = spaceId,
            spatialObjectId = null,
            name = null,
            quantity = 1,
            plannedDate = null,
            plantedDate = KnownDate(LocalDate.of(2025, 11, 1)),
            expectedEndDate = null,
            removedDate = null,
            plantingStock = null,
            lifecycle = lifecycle,
            geometry = null,
            notes = null,
            createdAt = 1000L,
            updatedAt = 1000L,
        )

    private fun sampleProblem(
        id: String,
        name: String,
        category: ProblemCategory,
        status: ProblemStatus,
        growingSpaceId: String?,
    ): Problem =
        Problem(
            id = id,
            gardenId = "garden-1",
            name = name,
            problemType = category,
            status = status,
            createdAt = 1000L,
            updatedAt = 1000L,
            severity = ProblemSeverity.MAJOR,
            confidence = Confidence.HIGH,
            recordStatus = RecordStatus.ACTIVE,
            description = null,
            areaId = null,
            growingSpaceId = growingSpaceId,
            plantInstanceId = null,
            notes = null,
            priority = ProblemPriority.HIGH,
        )

    private fun samplePlant(
        id: String,
        name: String,
        family: String? = null,
        light: LightRequirement = LightRequirement.FULL_SUN,
    ): Plant =
        Plant(
            id = id,
            canonicalName = name,
            scientificName = null,
            genus = null,
            species = null,
            family = family,
            lifecycle = PlantLifecycle.ANNUAL,
            description = null,
            status = RecordStatus.ACTIVE,
            createdAt = 1000L,
            updatedAt = 1000L,
            growthRate = GrowthRate.MODERATE,
            supportRequirement = SupportRequirement.NONE,
            lightRequirement = light,
            shadeTolerance = ShadeTolerance.MODERATE,
            temperatureClass = TemperatureClass.WARM_SEASON,
            frostSensitivity = FrostSensitivity.SENSITIVE,
            heatTolerance = HeatTolerance.MODERATE,
            droughtTolerance = DroughtTolerance.MODERATE,
            salinityTolerance = SalinityTolerance.SENSITIVE,
            waterloggingTolerance = WaterloggingTolerance.LOW,
            maturity = MaturityClassification.MID_SEASON,
            maintenanceDemand = MaintenanceDemand.LOW,
            pollinationRequirement = PollinationRequirement.SELF_FERTILE,
            containerSuitable = true,
            fertilityRequirement = FertilityRequirement.MODERATE,
            toxicity = Toxicity.NON_TOXIC,
        )
}
