package com.mytuin.gardenplanner.domain.recommendations

import com.mytuin.gardenplanner.domain.catalog.CatalogPlantProblems
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.model.plant.PlantProblemRelationship
import com.mytuin.gardenplanner.domain.model.plant.PlantRelationship
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.DroughtTolerance
import com.mytuin.gardenplanner.domain.vocabulary.FertilityRequirement
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.GrowthRate
import com.mytuin.gardenplanner.domain.vocabulary.GrowthStage
import com.mytuin.gardenplanner.domain.vocabulary.HeatTolerance
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.MaintenanceDemand
import com.mytuin.gardenplanner.domain.vocabulary.MaturityClassification
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantProblemRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantRelationshipType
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
import com.mytuin.gardenplanner.domain.vocabulary.WaterloggingTolerance
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendationAuditRegressionTest {
    private val engine = RecommendationEngine(SoilProfileEstimator())
    private val nhSpringMillis = epochMillis(2026, 5, 10)

    @Test
    fun neighbor_relationships_are_bidirectional_and_deduplicated_by_species() {
        val tomato = samplePlant("plant_tomato", "Tomato", family = "Solanaceae")
        val basil = samplePlant("plant_basil", "Sweet Basil", family = "Lamiaceae")
        val forwardRel =
            PlantRelationship(
                plantId = "plant_tomato",
                relatedPlantId = "plant_basil",
                relationshipType = PlantRelationshipType.COMPANION,
                strength = "strong",
                reason = "Classic warm-season companion.",
                sourceId = null,
                confidence = Confidence.MODERATE,
                notes = null,
            )
        val context =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.NORTHERN),
                space = sampleSpace("space-1", "Bed 1"),
                nowMillis = nhSpringMillis,
                plantInstances =
                    listOf(
                        sampleInstance("t1", "plant_tomato", "space-1", PlantInstanceLifecycle.PLANTED),
                        sampleInstance("t2", "plant_tomato", "space-1", PlantInstanceLifecycle.PLANTED),
                        sampleInstance("t3", "plant_tomato", "space-1", PlantInstanceLifecycle.PLANTED),
                    ),
                allPlantsById = mapOf("plant_tomato" to tomato, "plant_basil" to basil),
                relationshipsByPlantId = mapOf("plant_tomato" to listOf(forwardRel)),
            )

        val eval = engine.evaluateSpace(context, listOf(PlantKnowledgeBundle(basil))).evaluations.single()
        val relFactors = eval.factors.filter { it.ruleId == RecommendationRuleRegistry.RULE_ACTIVE_NEIGHBOR }
        assertEquals(1, relFactors.size)
        assertEquals(RecommendationFactorResult.GOOD, relFactors.single().result)
        assertTrue(relFactors.single().shortSummary.contains("Tomato"))
        assertTrue(relFactors.single().shortSummary.contains("3"))
    }

    @Test
    fun growth_stage_does_not_mark_young_crop_harvestable_from_calendar_window_alone() {
        val tomato = samplePlant("plant_tomato", "Tomato", family = "Solanaceae")
        val planted25DaysAgo =
            sampleInstance("t1", "plant_tomato", "space-1", PlantInstanceLifecycle.PLANTED)
                .copy(plantedDate = KnownDate(LocalDate.of(2026, 6, 15)))
        val bundle =
            PlantKnowledgeBundle(
                plant = tomato,
                numericFacts =
                    listOf(
                        PlantNumericFact("plant_tomato", PlantNumericFactKind.DAYS_TO_MATURITY, 60.0, 85.0, 75.0, QuantityUnit.DAY, null),
                    ),
                temporalFacts =
                    listOf(
                        PlantTemporalFact(
                            plantId = "plant_tomato",
                            factKind = PlantTemporalFactKind.HARVEST_PERIOD,
                            startMonth = 7,
                            startDay = null,
                            endMonth = 9,
                            endDay = null,
                            season = Season.SUMMER,
                            hemisphere = Hemisphere.NORTHERN,
                            geographicScope = null,
                            notes = null,
                        ),
                    ),
            )
        val context =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.NORTHERN),
                space = sampleSpace("space-1", "Bed 1"),
                nowMillis = epochMillis(2026, 7, 10),
                plantInstances = listOf(planted25DaysAgo),
            )

        val eval = engine.evaluateSpace(context, listOf(bundle)).evaluations.single()
        assertNotEquals(GrowthStage.HARVESTABLE, eval.evaluatedGrowthStage)
        assertNotEquals(GrowthStage.FRUITING, eval.evaluatedGrowthStage)
    }

    @Test
    fun missing_days_to_maturity_emits_unknown_hint_instead_of_hardcoded_default() {
        val bean = samplePlant("plant_bean", "Mystery Bean")
        val activeInstance =
            sampleInstance("b1", "plant_bean", "space-1", PlantInstanceLifecycle.PLANTED)
                .copy(plantedDate = KnownDate(LocalDate.of(2026, 4, 20)))
        val context =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.NORTHERN),
                space = sampleSpace("space-1", "Bed 1"),
                nowMillis = nhSpringMillis,
                plantInstances = listOf(activeInstance),
            )

        val eval = engine.evaluateSpace(context, listOf(PlantKnowledgeBundle(bean))).evaluations.single()
        assertTrue(
            eval.factors.any {
                it.ruleId == RecommendationRuleRegistry.RULE_GROWTH_STAGE &&
                    it.result == RecommendationFactorResult.UNKNOWN &&
                    it.missingInfoHint != null
            },
        )
    }

    @Test
    fun disease_resistance_matching_ignores_stopwords_and_partial_substrings() {
        val tomato = samplePlant("plant_tomato", "Tomato", family = "Solanaceae")
        val resistantCultivar =
            Cultivar(
                id = "c_res",
                plantId = "plant_tomato",
                name = "Resilient Hybrid",
                description = "Resistant to late blight",
                notes = null,
                status = RecordStatus.ACTIVE,
                createdAt = 1000L,
                updatedAt = 1000L,
            )
        val unrelatedFrostProblem =
            sampleProblem("p_frost", "Late frost injury", ProblemCategory.ENVIRONMENTAL_STRESS, ProblemStatus.ACTIVE)
        val bundle = PlantKnowledgeBundle(plant = tomato, cultivars = listOf(resistantCultivar))
        val context =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.NORTHERN),
                space = sampleSpace("space-1", "Bed 1"),
                nowMillis = nhSpringMillis,
                problems = listOf(unrelatedFrostProblem),
            )

        val eval = engine.evaluateForCultivar(context, bundle, "c_res")
        assertFalse(
            eval.cultivarMatchNote.orEmpty().contains("late frost", ignoreCase = true) ||
                eval.cultivarMatchNote.orEmpty().contains("resistance", ignoreCase = true),
        )
        assertFalse(
            eval.factors.any { it.shortSummary.contains("resistance", ignoreCase = true) },
        )
    }

    @Test
    fun succession_fit_matches_recently_harvested_crop_and_quick_catch_crop() {
        val radish = samplePlant("plant_radish", "Radish", family = "Brassicaceae")
        val lettuce = samplePlant("plant_lettuce", "Lettuce", family = "Asteraceae")
        val successionRel =
            PlantRelationship(
                plantId = "plant_radish",
                relatedPlantId = "plant_lettuce",
                relationshipType = PlantRelationshipType.SUCCESSION,
                strength = null,
                reason = "Radishes clear early before lettuce fills the bed.",
                sourceId = null,
                confidence = Confidence.MODERATE,
                notes = null,
            )
        val harvestedRadish =
            sampleInstance("r1", "plant_radish", "space-1", PlantInstanceLifecycle.HARVESTED)
                .copy(removedDate = KnownDate(LocalDate.of(2026, 4, 28)))
        val context =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.NORTHERN),
                space = sampleSpace("space-1", "Bed 1"),
                nowMillis = nhSpringMillis,
                plantInstances = listOf(harvestedRadish),
                allPlantsById = mapOf("plant_radish" to radish, "plant_lettuce" to lettuce),
                relationshipsByPlantId = mapOf("plant_radish" to listOf(successionRel)),
            )

        val lettuceEval = engine.evaluateSpace(context, listOf(PlantKnowledgeBundle(lettuce))).evaluations.single()
        assertTrue(
            lettuceEval.factors.any {
                it.ruleId == RecommendationRuleRegistry.RULE_SUCCESSION_FIT &&
                    it.result == RecommendationFactorResult.GOOD &&
                    it.shortSummary.contains("Radish")
            },
        )

        val fastSpinach = samplePlant("plant_spinach", "Spinach", family = "Amaranthaceae")
        val spinachBundle =
            PlantKnowledgeBundle(
                plant = fastSpinach,
                numericFacts =
                    listOf(
                        PlantNumericFact("plant_spinach", PlantNumericFactKind.DAYS_TO_MATURITY, 30.0, 42.0, 35.0, QuantityUnit.DAY, null),
                    ),
            )
        val spinachEval = engine.evaluateSpace(context, listOf(spinachBundle)).evaluations.single()
        assertTrue(
            spinachEval.factors.any {
                it.ruleId == RecommendationRuleRegistry.RULE_SUCCESSION_FIT &&
                    it.shortSummary.contains("catch-crop", ignoreCase = true)
            },
        )
    }

    @Test
    fun target_month_occupancy_excludes_active_crop_clearing_before_future_month() {
        val radish = samplePlant("plant_radish", "Radish", family = "Brassicaceae")
        val lettuce = samplePlant("plant_lettuce", "Lettuce", family = "Asteraceae")
        val activeRadish =
            sampleInstance("r1", "plant_radish", "space-1", PlantInstanceLifecycle.PLANTED)
                .copy(plantedDate = KnownDate(LocalDate.of(2026, 5, 1)))
        val context =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.NORTHERN),
                space = sampleSpace("space-1", "Bed 1").copy(areaSquareMetres = 0.25, lengthMetres = 0.5, widthMetres = 0.5),
                nowMillis = epochMillis(2026, 5, 10),
                targetMonth = 7,
                plantInstances = listOf(activeRadish),
                allPlantsById = mapOf("plant_radish" to radish, "plant_lettuce" to lettuce),
                numericFactsByPlantId =
                    mapOf(
                        "plant_radish" to
                            listOf(
                                PlantNumericFact(
                                    "plant_radish",
                                    PlantNumericFactKind.DAYS_TO_MATURITY,
                                    25.0,
                                    32.0,
                                    28.0,
                                    QuantityUnit.DAY,
                                    null,
                                ),
                                PlantNumericFact(
                                    "plant_radish",
                                    PlantNumericFactKind.SPACING,
                                    20.0,
                                    30.0,
                                    25.0,
                                    QuantityUnit.CENTIMETRE,
                                    null,
                                ),
                            ),
                    ),
            )
        val effective =
            RecommendationSuccessionAndTimingEvaluator.effectiveInstancesForOccupancy(
                context = context,
                numericFactsByPlantId = context.numericFactsByPlantId,
                temporalFactsByPlantId = emptyMap(),
                cultivarOverridesById = emptyMap(),
            )
        assertTrue(effective.isEmpty())
    }

    @Test
    fun maturity_window_warns_when_long_warm_crop_lacks_remaining_season() {
        val butternut = samplePlant("plant_butternut", "Butternut Squash", family = "Cucurbitaceae")
        val bundle =
            PlantKnowledgeBundle(
                plant = butternut,
                numericFacts =
                    listOf(
                        PlantNumericFact(
                            "plant_butternut",
                            PlantNumericFactKind.DAYS_TO_MATURITY,
                            95.0,
                            120.0,
                            110.0,
                            QuantityUnit.DAY,
                            null,
                        ),
                        PlantNumericFact(
                            "plant_butternut",
                            PlantNumericFactKind.GERMINATION_TIME,
                            6.0,
                            12.0,
                            8.0,
                            QuantityUnit.DAY,
                            null,
                        ),
                    ),
                cultivarOverrides =
                    mapOf(
                        "c_slow" to CultivarTraitOverride(cultivarId = "c_slow", daysToMaturityTypical = 110),
                        "c_fast" to CultivarTraitOverride(cultivarId = "c_fast", daysToMaturityTypical = 45),
                    ),
                cultivars =
                    listOf(
                        Cultivar("c_slow", "plant_butternut", "Late Waltham", null, null, RecordStatus.ACTIVE, 1000L, 1000L),
                        Cultivar("c_fast", "plant_butternut", "Early Bush", null, null, RecordStatus.ACTIVE, 1000L, 1000L),
                    ),
            )
        val lateSeasonContext =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.SOUTHERN),
                space = sampleSpace("space-1", "Bed 1"),
                // March in SH -> warm season ending May (approx 90 days remaining)
                nowMillis = epochMillis(2026, 3, 10),
            )

        val slowEval = engine.evaluateForCultivar(lateSeasonContext, bundle, "c_slow")
        val slowMaturityFactor = slowEval.factors.first { it.ruleId == RecommendationRuleRegistry.RULE_MATURITY_WINDOW }
        assertEquals(RecommendationFactorResult.POOR, slowMaturityFactor.result)
        assertTrue(slowEval.conditionsRequired.any { it.mitigatesDimension == SuitabilityDimension.TIMING })

        val earlyCultivarEval = engine.evaluateForCultivar(lateSeasonContext, bundle, "c_fast")
        val earlyMaturityFactor = earlyCultivarEval.factors.first { it.ruleId == RecommendationRuleRegistry.RULE_MATURITY_WINDOW }
        assertEquals(RecommendationFactorResult.GOOD, earlyMaturityFactor.result)
        assertTrue(earlyMaturityFactor.cultivarSpecific)
    }

    @Test
    fun disease_evaluator_filters_unrelated_hosts_credits_resistance_and_persists_soilborne() {
        val tomato = samplePlant("plant_tomato", "Tomato", family = "Solanaceae")
        val carrot = samplePlant("plant_carrot", "Carrot", family = "Apiaceae")
        val tomatoInst = sampleInstance("t1", "plant_tomato", "space-1", PlantInstanceLifecycle.PLANTED)
        val lateBlight =
            sampleProblem("p_blight", "Late Blight", ProblemCategory.DISEASE, ProblemStatus.ACTIVE, severity = ProblemSeverity.CRITICAL)
                .copy(plantInstanceId = "t1")
        val resolvedClubroot =
            sampleProblem("p_club", "Clubroot", ProblemCategory.DISEASE, ProblemStatus.RESOLVED, severity = ProblemSeverity.MAJOR)
                .copy(updatedAt = epochMillis(2024, 5, 1))
        val kale = samplePlant("plant_kale", "Kale", family = "Brassicaceae")
        val context =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.NORTHERN),
                space = sampleSpace("space-1", "Bed 1"),
                nowMillis = nhSpringMillis,
                plantInstances = listOf(tomatoInst),
                problems = listOf(lateBlight, resolvedClubroot),
                allPlantsById = mapOf("plant_tomato" to tomato, "plant_carrot" to carrot, "plant_kale" to kale),
            )

        // Carrot should not be penalized by tomato-linked Late Blight
        val carrotEval = engine.evaluateSpace(context, listOf(PlantKnowledgeBundle(carrot))).evaluations.single()
        assertFalse(carrotEval.factors.any { it.evidenceRefs.any { ref -> ref.sourceId == "p_blight" } })

        // Tomato with explicit RESISTANT_TO gets GOOD credit
        val resistantTomato =
            PlantKnowledgeBundle(
                plant = tomato,
                problemRelationships =
                    listOf(
                        PlantProblemRelationship(
                            plantId = "plant_tomato",
                            cultivarId = null,
                            problemId = "p_blight",
                            relationshipType = PlantProblemRelationshipType.RESISTANT_TO,
                            responseCharacteristic = null,
                            growthStage = null,
                            severity = null,
                            reason = "Bred resistance",
                            sourceId = null,
                            confidence = Confidence.MODERATE,
                            notes = "Bred resistance",
                        ),
                    ),
            )
        val tomatoEval = engine.evaluateSpace(context, listOf(resistantTomato)).evaluations.single()
        assertTrue(
            tomatoEval.factors.any {
                it.ruleId == RecommendationRuleRegistry.RULE_GARDEN_PROBLEMS &&
                    it.result == RecommendationFactorResult.GOOD
            },
        )

        // Kale sees resolved Clubroot persistence 2 years later
        val kaleEval = engine.evaluateSpace(context, listOf(PlantKnowledgeBundle(kale))).evaluations.single()
        assertTrue(
            kaleEval.factors.any {
                it.ruleId == RecommendationRuleRegistry.RULE_SOILBORNE_DISEASE_HISTORY &&
                    it.result == RecommendationFactorResult.MARGINAL &&
                    it.shortSummary.contains("Clubroot")
            },
        )
    }

    @Test
    fun brassicaceae_rotation_uses_four_year_window() {
        val kale = samplePlant("plant_kale", "Kale", family = "Brassicaceae")
        val oldKale =
            sampleInstance("k1", "plant_kale", "space-1", PlantInstanceLifecycle.HARVESTED)
                .copy(removedDate = KnownDate(LocalDate.of(2022, 10, 1)))
        val context =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.NORTHERN),
                space = sampleSpace("space-1", "Bed 1"),
                nowMillis = nhSpringMillis,
                plantInstances = listOf(oldKale),
                allPlantsById = mapOf("plant_kale" to kale),
            )
        val eval = engine.evaluateSpace(context, listOf(PlantKnowledgeBundle(kale))).evaluations.single()
        val rot = eval.factors.first { it.ruleId == RecommendationRuleRegistry.RULE_ROTATION_HISTORY }
        // 3.6 years ago is inside Brassicaceae 4-year break window
        assertEquals(RecommendationFactorResult.MARGINAL, rot.result)
    }

    @Test
    fun high_humidity_triggers_microclimate_fungal_risk_for_susceptible_crop() {
        val tomato = samplePlant("plant_tomato", "Tomato", family = "Solanaceae")
        val context =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.NORTHERN),
                space = sampleSpace("space-1", "Bed 1"),
                nowMillis = nhSpringMillis,
                measurements =
                    listOf(
                        sampleMeasurement("m_hum", MeasurementProperty.HUMIDITY, 84.0, QuantityUnit.PERCENT),
                    ),
            )
        val eval = engine.evaluateSpace(context, listOf(PlantKnowledgeBundle(tomato))).evaluations.single()
        assertTrue(eval.factors.any { it.ruleId == RecommendationRuleRegistry.RULE_MICROCLIMATE_DISEASE_RISK })
    }

    @Test
    fun nearby_bed_triggers_companion_disease_spread_and_southern_hemisphere_sun_side_shade() {
        val lettuce = samplePlant("plant_lettuce", "Lettuce", family = "Asteraceae")
        val tomato = samplePlant("plant_tomato", "Tomato", family = "Solanaceae")
        val targetBed = sampleSpace("space-1", "Target Bed", geom = rectGeometry(0.0, 0.0, 1.0, 1.0))
        // Directly north (+y) in Southern Hemisphere => sun-facing side
        val northBed = sampleSpace("space-2", "North Bed", geom = rectGeometry(0.0, 1.5, 1.0, 2.5))
        val tomatoInNorth = sampleInstance("t_north", "plant_tomato", "space-2", PlantInstanceLifecycle.PLANTED)
        val blightInNorth =
            sampleProblem("p_blight_n", "Downy Mildew", ProblemCategory.DISEASE, ProblemStatus.ACTIVE, severity = ProblemSeverity.MAJOR)
                .copy(growingSpaceId = "space-2")
        val rel =
            PlantRelationship(
                plantId = "plant_lettuce",
                relatedPlantId = "plant_tomato",
                relationshipType = PlantRelationshipType.COMPANION,
                strength = null,
                reason = "Close bed companion.",
                sourceId = null,
                confidence = Confidence.MODERATE,
                notes = null,
            )
        val context =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.SOUTHERN),
                space = targetBed,
                allSpacesInGarden = listOf(targetBed, northBed),
                nowMillis = epochMillis(2026, 11, 10),
                plantInstances = listOf(tomatoInNorth),
                problems = listOf(blightInNorth),
                allPlantsById = mapOf("plant_lettuce" to lettuce, "plant_tomato" to tomato),
                relationshipsByPlantId = mapOf("plant_lettuce" to listOf(rel)),
                numericFactsByPlantId =
                    mapOf(
                        "plant_tomato" to
                            listOf(
                                PlantNumericFact(
                                    "plant_tomato",
                                    PlantNumericFactKind.MATURE_HEIGHT,
                                    120.0,
                                    200.0,
                                    170.0,
                                    QuantityUnit.CENTIMETRE,
                                    null,
                                ),
                            ),
                    ),
            )
        val lettuceBundle =
            PlantKnowledgeBundle(
                plant = lettuce,
                relationships = listOf(rel),
                numericFacts =
                    listOf(
                        PlantNumericFact(
                            "plant_lettuce",
                            PlantNumericFactKind.MATURE_HEIGHT,
                            15.0,
                            30.0,
                            22.0,
                            QuantityUnit.CENTIMETRE,
                            null,
                        ),
                    ),
            )

        val eval = engine.evaluateSpace(context, listOf(lettuceBundle)).evaluations.single()
        val adjacencyFactors = eval.factors.filter { it.ruleId == RecommendationRuleRegistry.RULE_NEARBY_ADJACENCY }
        assertTrue(adjacencyFactors.any { it.shortSummary.contains("Nearby companion") })
        assertTrue(adjacencyFactors.any { it.shortSummary.contains("Potential shade") })
        assertTrue(adjacencyFactors.any { it.shortSummary.contains("Nearby disease") })
    }

    @Test
    fun all_33_built_in_plants_have_catalog_problem_guides() {
        val allIds =
            listOf(
                "plant_tomato",
                "plant_carrot",
                "plant_lettuce",
                "plant_bell_pepper",
                "plant_basil",
                "plant_strawberry",
                "plant_spinach",
                "plant_cucumber",
                "plant_pea",
                "plant_zucchini",
                "plant_rosemary",
                "plant_chives",
                "plant_mint",
                "plant_parsley",
                "plant_coriander",
                "plant_kale",
                "plant_broccoli",
                "plant_radish",
                "plant_garlic",
                "plant_beetroot",
                "plant_onion",
                "plant_bush_bean",
                "plant_crimson_clover",
                "plant_blueberry",
                "plant_marigold",
                "plant_swiss_chard",
                "plant_butternut",
                "plant_sweet_potato",
                "plant_thyme",
                "plant_lemon",
                "plant_fig",
                "plant_spekboom",
                "plant_kei_apple",
            )
        assertEquals(33, allIds.size)
        allIds.forEach { id ->
            assertTrue("Expected CatalogPlantProblems guide for $id", CatalogPlantProblems.forPlant(id).isNotEmpty())
        }
    }

    @Test
    fun resistant_to_suppresses_soilborne_disease_history_penalty() {
        val kale = samplePlant("plant_kale", "Kale", family = "Brassicaceae")
        val resolvedClubroot =
            sampleProblem("p_club", "Clubroot", ProblemCategory.DISEASE, ProblemStatus.RESOLVED, severity = ProblemSeverity.MAJOR)
                .copy(updatedAt = epochMillis(2024, 5, 1))
        val resistantBundle =
            PlantKnowledgeBundle(
                plant = kale,
                problemRelationships =
                    listOf(
                        PlantProblemRelationship(
                            plantId = "plant_kale",
                            cultivarId = null,
                            problemId = "p_club",
                            relationshipType = PlantProblemRelationshipType.RESISTANT_TO,
                            responseCharacteristic = null,
                            growthStage = null,
                            severity = null,
                            reason = "Clubroot resistant",
                            sourceId = null,
                            confidence = Confidence.HIGH,
                            notes = null,
                        ),
                    ),
            )
        val context =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.NORTHERN),
                space = sampleSpace("space-1", "Bed 1"),
                nowMillis = nhSpringMillis,
                problems = listOf(resolvedClubroot),
                allPlantsById = mapOf("plant_kale" to kale),
            )

        val eval = engine.evaluateSpace(context, listOf(resistantBundle)).evaluations.single()
        assertFalse(eval.factors.any { it.ruleId == RecommendationRuleRegistry.RULE_SOILBORNE_DISEASE_HISTORY })
    }

    @Test
    fun two_marginal_factors_produce_marginal_status_even_when_mitigable_condition_present() {
        val tomato =
            samplePlant("plant_tomato", "Tomato", family = "Solanaceae")
                .copy(supportRequirement = SupportRequirement.REQUIRED)
        val bundle =
            PlantKnowledgeBundle(
                plant = tomato,
                numericFacts =
                    listOf(
                        PlantNumericFact("plant_tomato", PlantNumericFactKind.SPACING, 40.0, 60.0, 50.0, QuantityUnit.CENTIMETRE, null),
                    ),
            )
        // Narrow 25cm width (MARGINAL) + high humidity fungal risk (MARGINAL) + missing trellis (ConditionRequirement)
        val narrowBed = sampleSpace("space-1", "Narrow Box").copy(widthMetres = 0.25, lengthMetres = 2.0, areaSquareMetres = 0.5)
        val context =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.NORTHERN),
                space = narrowBed,
                nowMillis = nhSpringMillis,
                measurements =
                    listOf(
                        sampleMeasurement("m_hum", MeasurementProperty.HUMIDITY, 85.0, QuantityUnit.PERCENT),
                        sampleMeasurement("m_sun", MeasurementProperty.SUNLIGHT_HOURS, 8.0, QuantityUnit.HOUR),
                        sampleMeasurement("m_ph", MeasurementProperty.PH, 6.5, QuantityUnit.PH),
                        sampleMeasurement("m_moist", MeasurementProperty.MOISTURE, 50.0, QuantityUnit.PERCENT),
                    ),
            )

        val eval = engine.evaluateSpace(context, listOf(bundle)).evaluations.single()
        assertTrue(eval.factors.none { it.result == RecommendationFactorResult.POOR })
        assertTrue(eval.factors.count { it.result == RecommendationFactorResult.MARGINAL } >= 2)
        assertTrue(eval.conditionsRequired.isNotEmpty())
        assertEquals(RecommendationStatus.MARGINAL, eval.status)
    }

    @Test
    fun summer_shade_reach_caps_distance_and_wrong_side_centroid_bed_does_not_shade() {
        val lettuce = samplePlant("plant_lettuce", "Lettuce", family = "Asteraceae")
        val tomato = samplePlant("plant_tomato", "Tomato", family = "Solanaceae")
        val targetBed = sampleSpace("space-1", "Target Bed", geom = rectGeometry(0.0, 0.0, 1.0, 1.0))
        // North bed 2.0m north: exceeds ~1.3m SH summer reach for 200cm height diff (2.0 * 0.65 = 1.3m)
        val distantNorthBed = sampleSpace("space-north", "North Bed", geom = rectGeometry(0.0, 3.0, 1.0, 4.0))
        // Surrounding L-shaped bed centered south (centroid y < 0.5) despite narrow finger extending north to y = 2.0
        val surroundingWrongSideGeom =
            Geometry.Polygon(
                ring =
                    listOf(
                        Coordinate(-2.0, -4.0),
                        Coordinate(3.0, -4.0),
                        Coordinate(3.0, 2.0),
                        Coordinate(2.7, 2.0),
                        Coordinate(2.7, -1.5),
                        Coordinate(-2.0, -1.5),
                        Coordinate(-2.0, -4.0),
                    ),
            )
        val wrongSideBed = sampleSpace("space-south", "South Wrap Bed", geom = surroundingWrongSideGeom)
        val lettuceBundle =
            PlantKnowledgeBundle(
                plant = lettuce,
                numericFacts =
                    listOf(
                        PlantNumericFact(
                            "plant_lettuce",
                            PlantNumericFactKind.MATURE_HEIGHT,
                            15.0,
                            25.0,
                            20.0,
                            QuantityUnit.CENTIMETRE,
                            null,
                        ),
                    ),
            )
        val tallFact =
            mapOf(
                "plant_tomato" to
                    listOf(
                        PlantNumericFact(
                            "plant_tomato",
                            PlantNumericFactKind.MATURE_HEIGHT,
                            180.0,
                            240.0,
                            220.0,
                            QuantityUnit.CENTIMETRE,
                            null,
                        ),
                    ),
            )

        val summerCtx =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.SOUTHERN),
                space = targetBed,
                allSpacesInGarden = listOf(targetBed, distantNorthBed),
                nowMillis = epochMillis(2026, 12, 10),
                plantInstances =
                    listOf(
                        sampleInstance("t_north", "plant_tomato", "space-north", PlantInstanceLifecycle.PLANTED),
                    ),
                allPlantsById = mapOf("plant_lettuce" to lettuce, "plant_tomato" to tomato),
                numericFactsByPlantId = tallFact,
            )
        val summerEval = engine.evaluateSpace(summerCtx, listOf(lettuceBundle)).evaluations.single()
        assertFalse(
            summerEval.factors.any {
                it.ruleId == RecommendationRuleRegistry.RULE_NEARBY_ADJACENCY &&
                    it.shortSummary.contains("Potential shade")
            },
        )

        val wrongSideCtx =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.SOUTHERN),
                space = targetBed,
                allSpacesInGarden = listOf(targetBed, wrongSideBed),
                nowMillis = epochMillis(2026, 6, 10),
                plantInstances =
                    listOf(
                        sampleInstance("t_south", "plant_tomato", "space-south", PlantInstanceLifecycle.PLANTED),
                    ),
                allPlantsById = mapOf("plant_lettuce" to lettuce, "plant_tomato" to tomato),
                numericFactsByPlantId = tallFact,
            )
        val wrongSideEval = engine.evaluateSpace(wrongSideCtx, listOf(lettuceBundle)).evaluations.single()
        assertFalse(
            wrongSideEval.factors.any {
                it.ruleId == RecommendationRuleRegistry.RULE_NEARBY_ADJACENCY &&
                    it.shortSummary.contains("Potential shade")
            },
        )
    }

    @Test
    fun distant_pollination_partner_uses_environmental_constraint_and_container_volume_filters_units() {
        val apple =
            samplePlant("plant_apple", "Apple", family = "Rosaceae")
                .copy(pollinationRequirement = PollinationRequirement.CROSS_POLLINATION_REQUIRED)
        val crabapple = samplePlant("plant_crab", "Crabapple", family = "Rosaceae")
        val targetPot =
            sampleSpace("space-1", "Balcony Pot", geom = rectGeometry(0.0, 0.0, 0.4, 0.4))
                .copy(
                    spaceType = GrowingSpaceType.POT,
                    lengthMetres = null,
                    widthMetres = null,
                    areaSquareMetres = null,
                    volumeCubicMetres = 0.01,
                )
        val farBed = sampleSpace("space-far", "Far Orchard", geom = rectGeometry(31.0, 0.0, 32.0, 1.0))
        val pollRel =
            PlantRelationship(
                plantId = "plant_apple",
                relatedPlantId = "plant_crab",
                relationshipType = PlantRelationshipType.POLLINATION_PARTNER,
                strength = null,
                reason = null,
                sourceId = null,
                confidence = Confidence.HIGH,
                notes = null,
            )
        val cmSizeBundle =
            PlantKnowledgeBundle(
                plant = apple,
                relationships = listOf(pollRel),
                numericFacts =
                    listOf(
                        PlantNumericFact(
                            "plant_apple",
                            PlantNumericFactKind.CONTAINER_SIZE,
                            50.0,
                            60.0,
                            50.0,
                            QuantityUnit.CENTIMETRE,
                            null,
                        ),
                    ),
            )
        val mlSizeBundle =
            PlantKnowledgeBundle(
                plant = apple,
                relationships = listOf(pollRel),
                numericFacts =
                    listOf(
                        PlantNumericFact(
                            "plant_apple",
                            PlantNumericFactKind.CONTAINER_SIZE,
                            15000.0,
                            20000.0,
                            15000.0,
                            QuantityUnit.MILLILITRE,
                            null,
                        ),
                    ),
            )
        val context =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.SOUTHERN),
                space = targetPot,
                allSpacesInGarden = listOf(targetPot, farBed),
                nowMillis = nhSpringMillis,
                plantInstances = listOf(sampleInstance("crab_1", "plant_crab", "space-far", PlantInstanceLifecycle.PLANTED)),
                allPlantsById = mapOf("plant_apple" to apple, "plant_crab" to crabapple),
                relationshipsByPlantId = mapOf("plant_apple" to listOf(pollRel)),
            )

        val cmEval = engine.evaluateSpace(context, listOf(cmSizeBundle)).evaluations.single()
        val pollFactor = cmEval.factors.first { it.ruleId == RecommendationRuleRegistry.RULE_POLLINATION_PARTNER }
        assertEquals(RecommendationFactorResult.MARGINAL, pollFactor.result)
        assertEquals(RecommendationReasonType.ENVIRONMENTAL_CONSTRAINT, pollFactor.reasonType)
        assertFalse(cmEval.factors.any { it.shortSummary.contains("Container volume") })

        val mlEval = engine.evaluateSpace(context, listOf(mlSizeBundle)).evaluations.single()
        assertTrue(
            mlEval.factors.any {
                it.ruleId == RecommendationRuleRegistry.RULE_CONTAINER_FIT &&
                    it.shortSummary.contains("Container volume 10L < 15L")
            },
        )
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
            countryCode = if (hemisphere == Hemisphere.SOUTHERN) "ZA" else "NL",
            region = null,
            locality = null,
            latitude = null,
            longitude = null,
            timezone = null,
            hemisphere = hemisphere,
            status = RecordStatus.ACTIVE,
            createdAt = 1000L,
            updatedAt = 1000L,
        )

    private fun sampleSpace(
        id: String,
        name: String,
        geom: Geometry? = null,
    ): GrowingSpace =
        GrowingSpace(
            id = id,
            gardenId = "garden-1",
            name = name,
            spaceType = GrowingSpaceType.RAISED_BED,
            status = RecordStatus.ACTIVE,
            geometry = geom,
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
    ): Measurement =
        Measurement(
            id = id,
            gardenId = "garden-1",
            property = property,
            value = value,
            unit = unit,
            measuredAt = KnownDate(LocalDate.of(2026, 5, 1)),
            confidence = Confidence.HIGH,
            createdAt = 1000L,
            areaId = null,
            growingSpaceId = "space-1",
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
            plantedDate = KnownDate(LocalDate.of(2026, 4, 1)),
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
        severity: ProblemSeverity = ProblemSeverity.MODERATE,
    ): Problem =
        Problem(
            id = id,
            gardenId = "garden-1",
            name = name,
            problemType = category,
            status = status,
            createdAt = 1000L,
            updatedAt = 1000L,
            severity = severity,
            confidence = Confidence.HIGH,
            recordStatus = RecordStatus.ACTIVE,
            description = null,
            areaId = null,
            growingSpaceId = "space-1",
            plantInstanceId = null,
            notes = null,
            priority = ProblemPriority.MODERATE,
        )

    private fun samplePlant(
        id: String,
        name: String,
        family: String? = null,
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
            lightRequirement = LightRequirement.FULL_SUN,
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
