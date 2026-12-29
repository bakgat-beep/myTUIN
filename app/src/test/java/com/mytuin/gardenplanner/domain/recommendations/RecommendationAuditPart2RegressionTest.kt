package com.mytuin.gardenplanner.domain.recommendations

import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.HarvestLoss
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.PlantInstanceHistory
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.model.plant.PlantRelationship
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.rules.SeasonResolver
import com.mytuin.gardenplanner.domain.rules.TemporalApplicability
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.DroughtTolerance
import com.mytuin.gardenplanner.domain.vocabulary.FertilityRequirement
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GeographicScope
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.GrowthHabit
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
import com.mytuin.gardenplanner.domain.vocabulary.PlantRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantingMethod
import com.mytuin.gardenplanner.domain.vocabulary.PollinationRequirement
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendationAuditPart2RegressionTest {
    private val estimator = SoilProfileEstimator()
    private val engine = RecommendationEngine(estimator)
    private val nowMillis = epochMillis(2026, 4, 15)

    // -------------------------------------------------------------------------
    // Finding 1: Geographic applicability & season-only temporal facts
    // -------------------------------------------------------------------------

    @Test
    fun temperate_only_fact_in_tropical_context_is_inapplicable_and_emits_unknown_timing() {
        val fact =
            PlantTemporalFact(
                plantId = "tomato",
                factKind = PlantTemporalFactKind.SOWING_PERIOD,
                startMonth = 3,
                startDay = null,
                endMonth = 5,
                endDay = null,
                season = Season.SPRING,
                hemisphere = Hemisphere.NORTHERN,
                geographicScope = GeographicScope.CLIMATE_ZONE,
                notes = "Temperate maritime gardens only",
                sourceId = "src-temp-1",
                confidence = Confidence.HIGH,
            )
        val tropicalGarden = sampleGarden(hemisphere = Hemisphere.EQUATORIAL, latitude = 1.3)
        val adapted = SeasonResolver.adaptWindow(fact, tropicalGarden.hemisphere!!, tropicalGarden)
        assertEquals(TemporalApplicability.INAPPLICABLE, adapted.applicability)

        val eval =
            engine.evaluateSpace(
                GardenContextInput(
                    garden = tropicalGarden,
                    space = sampleSpace("bed-a", "Bed A"),
                    nowMillis = nowMillis,
                    targetMonth = 4,
                ),
                listOf(PlantKnowledgeBundle(samplePlant("tomato", "Tomato"), temporalFacts = listOf(fact))),
            ).evaluations.single()

        val timing = eval.factors.single { it.dimension == SuitabilityDimension.TIMING }
        assertEquals(RecommendationFactorResult.UNKNOWN, timing.result)
        assertTrue(timing.detailExplanation.contains("Temperate", ignoreCase = true))
    }

    @Test
    fun opposite_hemisphere_fact_is_marked_adaptable_and_shifted_six_months() {
        val fact =
            PlantTemporalFact(
                plantId = "tomato",
                factKind = PlantTemporalFactKind.SOWING_PERIOD,
                startMonth = 3,
                startDay = null,
                endMonth = 5,
                endDay = null,
                season = Season.SPRING,
                hemisphere = Hemisphere.NORTHERN,
                geographicScope = GeographicScope.HEMISPHERE,
                notes = null,
                sourceId = "src-nh-1",
                confidence = Confidence.HIGH,
            )
        val southernGarden = sampleGarden(hemisphere = Hemisphere.SOUTHERN, latitude = -33.9)
        val adapted = SeasonResolver.adaptWindow(fact, Hemisphere.SOUTHERN, southernGarden)

        assertEquals(TemporalApplicability.ADAPTABLE, adapted.applicability)
        assertTrue(adapted.wasHemisphereAdapted)
        assertEquals(9, adapted.startMonth)
        assertEquals(11, adapted.endMonth)
    }

    @Test
    fun season_only_fact_without_month_bounds_resolves_against_target_hemisphere() {
        val fact =
            PlantTemporalFact(
                plantId = "lettuce",
                factKind = PlantTemporalFactKind.SOWING_PERIOD,
                startMonth = null,
                startDay = null,
                endMonth = null,
                endDay = null,
                season = Season.SPRING,
                hemisphere = Hemisphere.GLOBAL,
                geographicScope = GeographicScope.GLOBAL,
                notes = null,
                sourceId = "src-season-1",
                confidence = Confidence.HIGH,
            )
        val adaptedNorth = SeasonResolver.adaptWindow(fact, Hemisphere.NORTHERN, sampleGarden(Hemisphere.NORTHERN, 52.0))
        assertTrue(adaptedNorth.derivedFromSeasonOnly)
        assertEquals(3, adaptedNorth.startMonth)
        assertEquals(5, adaptedNorth.endMonth)

        val adaptedSouth = SeasonResolver.adaptWindow(fact, Hemisphere.SOUTHERN, sampleGarden(Hemisphere.SOUTHERN, -33.9))
        assertTrue(adaptedSouth.derivedFromSeasonOnly)
        assertEquals(9, adaptedSouth.startMonth)
        assertEquals(11, adaptedSouth.endMonth)

        val eval =
            engine.evaluateSpace(
                GardenContextInput(
                    garden = sampleGarden(Hemisphere.NORTHERN, 52.0),
                    space = sampleSpace("bed-a", "Bed A"),
                    nowMillis = nowMillis,
                    targetMonth = 4,
                ),
                listOf(PlantKnowledgeBundle(samplePlant("lettuce", "Lettuce"), temporalFacts = listOf(fact))),
            ).evaluations.single()
        val timing = eval.factors.single { it.dimension == SuitabilityDimension.TIMING }
        assertEquals(RecommendationFactorResult.EXCELLENT, timing.result)
        // Season-only derivation downgrades HIGH -> MODERATE
        assertEquals(Confidence.MODERATE, timing.confidence)
    }

    @Test
    fun unknown_geographic_scope_emits_unknown_timing_factor() {
        val fact =
            PlantTemporalFact(
                plantId = "bean",
                factKind = PlantTemporalFactKind.SOWING_PERIOD,
                startMonth = 4,
                startDay = null,
                endMonth = 6,
                endDay = null,
                season = Season.SPRING,
                hemisphere = Hemisphere.NORTHERN,
                geographicScope = GeographicScope.UNKNOWN,
                notes = null,
            )
        val adapted = SeasonResolver.adaptWindow(fact, Hemisphere.NORTHERN, sampleGarden(Hemisphere.NORTHERN, 52.0))
        assertEquals(TemporalApplicability.UNKNOWN, adapted.applicability)

        val eval =
            engine.evaluateSpace(
                GardenContextInput(
                    garden = sampleGarden(Hemisphere.NORTHERN, 52.0),
                    space = sampleSpace("bed-a", "Bed A"),
                    nowMillis = nowMillis,
                    targetMonth = 4,
                ),
                listOf(PlantKnowledgeBundle(samplePlant("bean", "Bean"), temporalFacts = listOf(fact))),
            ).evaluations.single()
        val timing = eval.factors.single { it.dimension == SuitabilityDimension.TIMING }
        assertEquals(RecommendationFactorResult.UNKNOWN, timing.result)
    }

    // -------------------------------------------------------------------------
    // Finding 2: Missing timing & temperature information emit UNKNOWN factors
    // -------------------------------------------------------------------------

    @Test
    fun missing_temporal_facts_emit_unknown_timing_and_prevent_high_confidence() {
        val tomato = samplePlant("tomato", "Tomato")
        val measurements =
            listOf(
                sampleMeasurement("m-ph", MeasurementProperty.PH, 6.5, QuantityUnit.PH),
                sampleMeasurement("m-sun", MeasurementProperty.SUNLIGHT_HOURS, 8.0, QuantityUnit.HOUR),
                sampleMeasurement("m-moist", MeasurementProperty.MOISTURE, 50.0, QuantityUnit.PERCENT),
            )
        val eval =
            engine.evaluateSpace(
                GardenContextInput(
                    garden = sampleGarden(),
                    space = sampleSpace("bed-a", "Bed A"),
                    nowMillis = nowMillis,
                    measurements = measurements,
                    targetMonth = 4,
                ),
                listOf(PlantKnowledgeBundle(tomato, temporalFacts = emptyList())),
            ).evaluations.single()

        assertTrue(eval.factors.any { it.dimension == SuitabilityDimension.TIMING && it.result == RecommendationFactorResult.UNKNOWN })
        assertNotEquals(Confidence.HIGH, eval.confidence)
    }

    @Test
    fun missing_site_temperature_with_plant_bounds_emits_unknown_temperature_factor() {
        val pepper = samplePlant("pepper", "Pepper")
        val tempFact =
            PlantNumericFact(
                plantId = pepper.id,
                factKind = PlantNumericFactKind.MINIMUM_TEMPERATURE,
                minValue = 10.0,
                maxValue = null,
                typicalValue = 12.0,
                unit = QuantityUnit.CELSIUS,
                notes = null,
            )
        val eval =
            engine.evaluateSpace(
                GardenContextInput(
                    garden = sampleGarden(),
                    space = sampleSpace("bed-a", "Bed A"),
                    nowMillis = nowMillis,
                    measurements = emptyList(),
                    targetMonth = 4,
                ),
                listOf(PlantKnowledgeBundle(pepper, numericFacts = listOf(tempFact))),
            ).evaluations.single()

        val tempUnknown =
            eval.factors.firstOrNull {
                it.dimension == SuitabilityDimension.TEMPERATURE && it.result == RecommendationFactorResult.UNKNOWN
            }
        assertTrue(tempUnknown != null)
        assertTrue(tempUnknown!!.missingInfoHint != null)
    }

    // -------------------------------------------------------------------------
    // Finding 3: Personal history attribution after plant is moved
    // -------------------------------------------------------------------------

    @Test
    fun moved_plant_harvest_is_attributed_to_original_bed_not_current_bed() {
        val tomato = samplePlant("tomato", "Tomato")
        val bedA = sampleSpace("bed-a", "Bed A")
        val bedB = sampleSpace("bed-b", "Bed B")
        // Instance now lives in Bed B, but harvest occurred in Bed A
        val movedInst = sampleInstance("inst-1", "tomato", "bed-b", PlantInstanceLifecycle.PLANTED)
        val harvestInA =
            Harvest(
                id = "h-1",
                activityId = "act-1",
                gardenId = "garden-1",
                date = KnownDate(LocalDate.of(2026, 3, 20)),
                quantity = 3.0,
                unit = QuantityUnit.KILOGRAM,
                createdAt = epochMillis(2026, 3, 20),
                sizeCategory = null,
                plantInstanceId = movedInst.id,
                growingSpaceId = "bed-a",
                notes = null,
            )
        val historyRowA =
            PlantInstanceHistory(
                id = "hist-a",
                plantInstanceId = movedInst.id,
                growingSpaceId = "bed-a",
                spatialObjectId = null,
                geometry = null,
                validFrom = epochMillis(2026, 1, 1),
                validTo = epochMillis(2026, 4, 1),
                recordedAt = epochMillis(2026, 4, 1),
                reason = "Moved to Bed B",
            )

        val bedAFactors = mutableListOf<EvaluatedFactor>()
        val bedAOutcome =
            RecommendationSynthesis.evaluatePersonalHistory(
                context =
                    GardenContextInput(
                        garden = sampleGarden(),
                        space = bedA,
                        nowMillis = nowMillis,
                        plantInstances = listOf(movedInst),
                        harvests = listOf(harvestInA),
                        plantHistoryInSpace = listOf(historyRowA),
                        allSpacesInGarden = listOf(bedA, bedB),
                    ),
                plant = tomato,
                selectedCultivarId = null,
                factors = bedAFactors,
            )
        assertEquals(PersonalHistoryEffectType.POSITIVE_PAST_HARVEST, bedAOutcome.effect)
        assertTrue(bedAFactors.single().shortSummary.contains("in Bed A"))
        assertTrue(bedAFactors.single().evidenceRefs.single().summary.contains("in Bed A"))

        // Bed B must NOT treat Bed A's harvest as Bed B-specific success
        val bedBFactors = mutableListOf<EvaluatedFactor>()
        RecommendationSynthesis.evaluatePersonalHistory(
            context =
                GardenContextInput(
                    garden = sampleGarden(),
                    space = bedB,
                    nowMillis = nowMillis,
                    plantInstances = listOf(movedInst),
                    harvests = listOf(harvestInA),
                    plantHistoryInSpace = listOf(historyRowA),
                    allSpacesInGarden = listOf(bedA, bedB),
                ),
            plant = tomato,
            selectedCultivarId = null,
            factors = bedBFactors,
        )
        assertTrue(bedBFactors.single().shortSummary.contains("in garden"))
        assertTrue(bedBFactors.single().evidenceRefs.single().summary.contains("in Bed A"))
    }

    @Test
    fun loss_with_null_space_resolves_location_via_history_interval_never_current_space() {
        val tomato = samplePlant("tomato", "Tomato")
        val bedA = sampleSpace("bed-a", "Bed A")
        val bedB = sampleSpace("bed-b", "Bed B")
        val movedInst = sampleInstance("inst-1", "tomato", "bed-b", PlantInstanceLifecycle.PLANTED)
        val lossNullSpace =
            HarvestLoss(
                id = "loss-1",
                gardenId = "garden-1",
                date = KnownDate(LocalDate.of(2026, 3, 15)),
                quantity = 1.0,
                unit = QuantityUnit.KILOGRAM,
                createdAt = epochMillis(2026, 3, 15),
                activityId = null,
                cause = null,
                severity = null,
                plantInstanceId = movedInst.id,
                growingSpaceId = null,
                notes = null,
            )
        val historyRowA =
            PlantInstanceHistory(
                id = "hist-a",
                plantInstanceId = movedInst.id,
                growingSpaceId = "bed-a",
                spatialObjectId = null,
                geometry = null,
                validFrom = epochMillis(2026, 2, 1),
                validTo = epochMillis(2026, 4, 1),
                recordedAt = epochMillis(2026, 4, 1),
                reason = "Moved",
            )

        // When evaluated for Bed A, history resolves the null-space loss to Bed A
        val bedAFactors = mutableListOf<EvaluatedFactor>()
        RecommendationSynthesis.evaluatePersonalHistory(
            context =
                GardenContextInput(
                    garden = sampleGarden(),
                    space = bedA,
                    nowMillis = nowMillis,
                    plantInstances = listOf(movedInst),
                    harvestLosses = listOf(lossNullSpace),
                    plantHistoryInSpace = listOf(historyRowA),
                    allSpacesInGarden = listOf(bedA, bedB),
                ),
            plant = tomato,
            selectedCultivarId = null,
            factors = bedAFactors,
        )
        assertTrue(bedAFactors.single().shortSummary.contains("in Bed A"))

        // When evaluated for Bed B with NO history row matching, location stays unrecorded (never falls back to Bed B)
        val bedBFactors = mutableListOf<EvaluatedFactor>()
        RecommendationSynthesis.evaluatePersonalHistory(
            context =
                GardenContextInput(
                    garden = sampleGarden(),
                    space = bedB,
                    nowMillis = nowMillis,
                    plantInstances = listOf(movedInst),
                    harvestLosses = listOf(lossNullSpace),
                    plantHistoryInSpace = emptyList(),
                    allSpacesInGarden = listOf(bedA, bedB),
                ),
            plant = tomato,
            selectedCultivarId = null,
            factors = bedBFactors,
        )
        assertTrue(bedBFactors.single().shortSummary.contains("in garden"))
        assertTrue(bedBFactors.single().evidenceRefs.single().summary.contains("unrecorded"))
    }

    // -------------------------------------------------------------------------
    // Finding 4: Succession uses PlantInstanceHistory.validTo for moved instances
    // -------------------------------------------------------------------------

    @Test
    fun succession_uses_history_validTo_for_moved_plant_and_removedDate_for_in_place_removal() {
        val brassica = samplePlant("kale", "Kale", family = "Brassicaceae").copy(fertilityRequirement = FertilityRequirement.HIGH)
        val movedOut =
            sampleInstance("moved-kale", "kale", "bed-b", PlantInstanceLifecycle.PLANTED).copy(
                plantedDate = KnownDate(LocalDate.of(2025, 1, 1)),
                removedDate = null,
            )
        val historyRow =
            PlantInstanceHistory(
                id = "hist-kale",
                plantInstanceId = movedOut.id,
                growingSpaceId = "bed-a",
                spatialObjectId = null,
                geometry = null,
                validFrom = epochMillis(2025, 1, 1),
                validTo = epochMillis(2026, 3, 15),
                recordedAt = epochMillis(2026, 3, 15),
                reason = "Moved",
            )
        val movedFactors = mutableListOf<EvaluatedFactor>()
        val successionRel =
            PlantRelationship(
                plantId = "cabbage",
                relatedPlantId = "kale",
                relationshipType = PlantRelationshipType.SUCCESSION,
                strength = "moderate",
                reason = "Follows kale after bed clears",
                sourceId = null,
                confidence = Confidence.MODERATE,
                notes = null,
            )
        val cabbageBundle =
            PlantKnowledgeBundle(
                plant = samplePlant("cabbage", "Cabbage", family = "Brassicaceae"),
                relationships = listOf(successionRel),
            )
        RecommendationSuccessionAndTimingEvaluator.evaluateSuccessionFit(
            context =
                GardenContextInput(
                    garden = sampleGarden(),
                    space = sampleSpace("bed-a", "Bed A"),
                    nowMillis = nowMillis,
                    plantInstances = listOf(movedOut),
                    plantHistoryInSpace = listOf(historyRow),
                    allPlantsById = mapOf("kale" to brassica),
                ),
            bundle = cabbageBundle,
            factors = movedFactors,
        )
        assertTrue(movedFactors.any { it.ruleId == RecommendationRuleRegistry.RULE_SUCCESSION_FIT })

        // In-place removed plant uses its removedDate
        val removedInPlace =
            sampleInstance("rem-kale", "kale", "bed-a", PlantInstanceLifecycle.REMOVED).copy(
                plantedDate = KnownDate(LocalDate.of(2025, 1, 1)),
                removedDate = KnownDate(LocalDate.of(2026, 3, 20)),
            )
        val removedFactors = mutableListOf<EvaluatedFactor>()
        RecommendationSuccessionAndTimingEvaluator.evaluateSuccessionFit(
            context =
                GardenContextInput(
                    garden = sampleGarden(),
                    space = sampleSpace("bed-a", "Bed A"),
                    nowMillis = nowMillis,
                    plantInstances = listOf(removedInPlace),
                    allPlantsById = mapOf("kale" to brassica),
                ),
            bundle = cabbageBundle,
            factors = removedFactors,
        )
        assertTrue(removedFactors.any { it.ruleId == RecommendationRuleRegistry.RULE_SUCCESSION_FIT })
    }

    // -------------------------------------------------------------------------
    // Finding 5: Invalid/archived/foreign forced cultivar never silently falls back
    // -------------------------------------------------------------------------

    @Test
    fun forced_cultivar_invalid_archived_or_foreign_returns_unavailable_without_fallback() {
        val tomato = samplePlant("tomato", "Tomato")
        val activeCult = sampleCultivar("cv-active", "tomato", "Sungold", RecordStatus.ACTIVE)
        val archivedCult = sampleCultivar("cv-archived", "tomato", "Old Heirloom", RecordStatus.ARCHIVED)
        val bundle = PlantKnowledgeBundle(tomato, cultivars = listOf(activeCult, archivedCult))
        val context =
            GardenContextInput(
                garden = sampleGarden(),
                space = sampleSpace("bed-a", "Bed A"),
                nowMillis = nowMillis,
            )

        // Valid active cultivar works
        val validEval = engine.evaluateForCultivar(context, bundle, "cv-active")
        assertFalse(validEval.requestedCultivarUnavailable)
        assertEquals("cv-active", validEval.matchedCultivar?.id)

        // Invalid, archived, and foreign cultivar IDs must NOT fall back to cv-active
        listOf("cv-missing", "cv-archived", "cv-from-pepper").forEach { badId ->
            val badEval = engine.evaluateForCultivar(context, bundle, badId)
            assertTrue("Expected unavailable for $badId", badEval.requestedCultivarUnavailable)
            assertEquals(badId, badEval.requestedCultivarId)
            assertNull("Must not substitute active cultivar for $badId", badEval.matchedCultivar)
            assertEquals(RecommendationStatus.INSUFFICIENT_INFORMATION, badEval.status)
            assertTrue(badEval.factors.isEmpty())
        }
    }

    // -------------------------------------------------------------------------
    // Finding 6: Timing confidence derives from provenance, adaptation & scope
    // -------------------------------------------------------------------------

    @Test
    fun timing_confidence_reflects_provenance_adaptation_scope_and_attaches_source_evidence() {
        val tomato = samplePlant("tomato", "Tomato")
        val contextNorth =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.NORTHERN, 52.0),
                space = sampleSpace("bed-a", "Bed A"),
                nowMillis = nowMillis,
                targetMonth = 4,
            )

        // 1. Direct, provenanced, HIGH confidence -> HIGH + SOURCE evidence ref
        val directHigh =
            PlantTemporalFact(
                plantId = "tomato",
                factKind = PlantTemporalFactKind.SOWING_PERIOD,
                startMonth = 3,
                startDay = null,
                endMonth = 5,
                endDay = null,
                season = Season.SPRING,
                hemisphere = Hemisphere.NORTHERN,
                geographicScope = GeographicScope.GLOBAL,
                notes = null,
                sourceId = "src-rhs",
                confidence = Confidence.HIGH,
            )
        val evalHigh = engine.evaluateSpace(contextNorth, listOf(PlantKnowledgeBundle(tomato, temporalFacts = listOf(directHigh)))).evaluations.single()
        val timingHigh = evalHigh.factors.single { it.dimension == SuitabilityDimension.TIMING }
        assertEquals(Confidence.HIGH, timingHigh.confidence)
        assertTrue(timingHigh.evidenceRefs.any { it.sourceType == RecommendationEvidenceSourceType.SOURCE && it.sourceId == "src-rhs" })

        // 2. Hemisphere-adapted from SOUTHERN to NORTHERN -> downgraded to MODERATE
        val adaptedFact = directHigh.copy(hemisphere = Hemisphere.SOUTHERN, startMonth = 9, endMonth = 11)
        val evalAdapted = engine.evaluateSpace(contextNorth, listOf(PlantKnowledgeBundle(tomato, temporalFacts = listOf(adaptedFact)))).evaluations.single()
        assertEquals(Confidence.MODERATE, evalAdapted.factors.single { it.dimension == SuitabilityDimension.TIMING }.confidence)

        // 3. Partial scope (REGION) -> downgraded to LOW
        val partialFact = directHigh.copy(geographicScope = GeographicScope.REGION)
        val evalPartial = engine.evaluateSpace(contextNorth, listOf(PlantKnowledgeBundle(tomato, temporalFacts = listOf(partialFact)))).evaluations.single()
        assertEquals(Confidence.LOW, evalPartial.factors.single { it.dimension == SuitabilityDimension.TIMING }.confidence)

        // 4. Unprovenanced + NOT_ASSESSED -> LOW (never hardcoded HIGH)
        val weakFact = directHigh.copy(sourceId = null, confidence = Confidence.NOT_ASSESSED)
        val evalWeak = engine.evaluateSpace(contextNorth, listOf(PlantKnowledgeBundle(tomato, temporalFacts = listOf(weakFact)))).evaluations.single()
        assertEquals(Confidence.LOW, evalWeak.factors.single { it.dimension == SuitabilityDimension.TIMING }.confidence)
    }

    // -------------------------------------------------------------------------
    // Finding 7: Explicit preferredPlantingMethod input & method summaries
    // -------------------------------------------------------------------------

    @Test
    fun preferred_planting_method_filters_matching_fact_and_emits_unknown_when_missing() {
        val tomato = samplePlant("tomato", "Tomato")
        val transplantFact =
            PlantTemporalFact(
                plantId = "tomato",
                factKind = PlantTemporalFactKind.TRANSPLANTING_PERIOD,
                startMonth = 4,
                startDay = null,
                endMonth = 6,
                endDay = null,
                season = Season.SPRING,
                hemisphere = Hemisphere.NORTHERN,
                geographicScope = GeographicScope.GLOBAL,
                notes = null,
                sourceId = "src-tp",
                confidence = Confidence.HIGH,
            )
        val bundle = PlantKnowledgeBundle(tomato, temporalFacts = listOf(transplantFact))

        val transplantEval =
            engine.evaluateSpace(
                GardenContextInput(
                    garden = sampleGarden(),
                    space = sampleSpace("bed-a", "Bed A"),
                    nowMillis = nowMillis,
                    targetMonth = 4,
                    preferredPlantingMethod = PlantingMethod.TRANSPLANT,
                ),
                listOf(bundle),
            ).evaluations.single()
        assertEquals(RecommendationFactorResult.EXCELLENT, transplantEval.factors.single { it.dimension == SuitabilityDimension.TIMING }.result)
        assertEquals(1, transplantEval.timingByMethod.size)
        assertEquals(PlantTemporalFactKind.TRANSPLANTING_PERIOD, transplantEval.timingByMethod.single().factKind)

        // Asking for DIRECT_SOW when only TRANSPLANTING_PERIOD exists emits UNKNOWN timing and notes alternative
        val directSowEval =
            engine.evaluateSpace(
                GardenContextInput(
                    garden = sampleGarden(),
                    space = sampleSpace("bed-a", "Bed A"),
                    nowMillis = nowMillis,
                    targetMonth = 4,
                    preferredPlantingMethod = PlantingMethod.DIRECT_SOW,
                ),
                listOf(bundle),
            ).evaluations.single()
        val timingMissing = directSowEval.factors.single { it.dimension == SuitabilityDimension.TIMING }
        assertEquals(RecommendationFactorResult.UNKNOWN, timingMissing.result)
        assertTrue(timingMissing.detailExplanation.contains("transplant", ignoreCase = true))
        assertEquals(1, directSowEval.timingByMethod.size)
    }

    // -------------------------------------------------------------------------
    // Finding 8: Dimension coverage counts distinct dimensions, not raw factors
    // -------------------------------------------------------------------------

    @Test
    fun multiple_unknown_factors_in_same_dimension_count_as_one_unknown_dimension() {
        val known =
            listOf(
                SuitabilityDimension.LIGHT,
                SuitabilityDimension.SOIL,
                SuitabilityDimension.PH,
                SuitabilityDimension.TEMPERATURE,
                SuitabilityDimension.SPACE,
                SuitabilityDimension.TIMING,
            ).map { dim ->
                EvaluatedFactor(
                    dimension = dim,
                    result = RecommendationFactorResult.GOOD,
                    confidence = Confidence.HIGH,
                    weight = 1.0,
                    reasonType = RecommendationReasonType.LIGHT_MATCH,
                    shortSummary = "$dim ok",
                    detailExplanation = "$dim ok",
                )
            }
        val threeWaterUnknowns =
            (1..3).map { i ->
                EvaluatedFactor(
                    dimension = SuitabilityDimension.WATER,
                    result = RecommendationFactorResult.UNKNOWN,
                    confidence = Confidence.NOT_ASSESSED,
                    weight = 1.0,
                    reasonType = RecommendationReasonType.WATER_CONSTRAINT,
                    shortSummary = "Water unknown $i",
                    detailExplanation = "Missing water data $i",
                )
            }
        val outcome =
            RecommendationSynthesis.synthesizeStatusAndConfidence(
                factors = known + threeWaterUnknowns,
                conditions = emptyList(),
                condition = estimator.summarize(sampleSpace("bed-a", "Bed A"), emptyList(), emptyList(), emptyList(), Hemisphere.NORTHERN, nowMillis),
            )
        val waterCov = outcome.coverage.single { it.dimension == SuitabilityDimension.WATER }
        assertEquals(DimensionAssessmentState.UNKNOWN, waterCov.state)
        assertEquals(3, waterCov.unknownFactorCount)
        assertEquals(0, waterCov.assessedFactorCount)
        // Only 1 unknown dimension (WATER) -> MODERATE confidence, NOT LOW (which raw count=3 would have caused)
        assertEquals(Confidence.MODERATE, outcome.confidence)
        assertEquals(RecommendationStatus.RECOMMENDED, outcome.status)
    }

    // -------------------------------------------------------------------------
    // Finding 9: Cultivar transparency & structured-trait guardrails over keywords
    // -------------------------------------------------------------------------

    @Test
    fun cultivar_selection_exposes_structured_comparisons_and_blocks_keyword_override() {
        val tomato = samplePlant("tomato", "Tomato")
        // Cultivar A has misleading "compact patio dwarf" keywords BUT structured containerSuitable = false
        val misleadingCultivar =
            sampleCultivar("cv-mislead", "tomato", "Patio Dwarf Giant", RecordStatus.ACTIVE).copy(
                description = "Compact patio dwarf bush cherry variety",
            )
        val misleadOverride =
            CultivarTraitOverride(
                cultivarId = "cv-mislead",
                containerSuitable = false,
                growthHabit = GrowthHabit.VINING,
            )
        // Cultivar B has structured containerSuitable = true and compact habit
        val trueCompact =
            sampleCultivar("cv-compact", "tomato", "Balcony Star", RecordStatus.ACTIVE).copy(
                description = "Balanced garden crop",
            )
        val compactOverride =
            CultivarTraitOverride(
                cultivarId = "cv-compact",
                containerSuitable = true,
                growthHabit = GrowthHabit.BUSHY,
            )

        val containerSpace = sampleSpace("pot-1", "Patio Pot").copy(spaceType = GrowingSpaceType.CONTAINER)
        val eval =
            engine.evaluateSpace(
                GardenContextInput(
                    garden = sampleGarden(),
                    space = containerSpace,
                    nowMillis = nowMillis,
                ),
                listOf(
                    PlantKnowledgeBundle(
                        plant = tomato,
                        cultivars = listOf(misleadingCultivar, trueCompact),
                        cultivarOverrides = mapOf("cv-mislead" to misleadOverride, "cv-compact" to compactOverride),
                    ),
                ),
            ).evaluations.single()

        assertEquals("cv-compact", eval.matchedCultivar?.id)
        assertEquals(2, eval.cultivarComparisons.size)
        val misleadSummary = eval.cultivarComparisons.single { it.cultivarId == "cv-mislead" }
        assertFalse(misleadSummary.selected)
        assertTrue(misleadSummary.reasons.any { it.isStructuredTrait && it.delta < 0 })
        // Keyword bonus for "compact/patio/dwarf" MUST NOT have been added for misleading cultivar
        assertFalse(misleadSummary.reasons.any { !it.isStructuredTrait && it.delta > 0 && it.label.contains("compact", ignoreCase = true) })

        val compactSummary = eval.cultivarComparisons.single { it.cultivarId == "cv-compact" }
        assertTrue(compactSummary.selected)
        assertTrue(compactSummary.reasons.any { it.isStructuredTrait && it.delta > 0 })
    }

    private fun epochMillis(
        year: Int,
        month: Int,
        day: Int,
    ): Long = LocalDate.of(year, month, day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private fun sampleGarden(
        hemisphere: Hemisphere = Hemisphere.NORTHERN,
        latitude: Double? = 52.0,
    ): Garden =
        Garden(
            id = "garden-1",
            name = "Test Garden",
            description = null,
            countryCode = "NL",
            region = null,
            locality = null,
            latitude = latitude,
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
            plantedDate = KnownDate(LocalDate.of(2026, 2, 1)),
            expectedEndDate = null,
            removedDate = null,
            plantingStock = null,
            lifecycle = lifecycle,
            geometry = null,
            notes = null,
            createdAt = 1000L,
            updatedAt = 1000L,
        )

    private fun sampleCultivar(
        id: String,
        plantId: String,
        name: String,
        status: RecordStatus,
    ): Cultivar =
        Cultivar(
            id = id,
            plantId = plantId,
            name = name,
            description = null,
            notes = null,
            status = status,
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
            measuredAt = KnownDate(LocalDate.of(2026, 4, 10)),
            confidence = Confidence.HIGH,
            createdAt = nowMillis,
            areaId = null,
            growingSpaceId = "bed-a",
            spatialObjectId = null,
            plantInstanceId = null,
            sourceId = null,
            notes = null,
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
