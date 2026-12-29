package com.mytuin.gardenplanner.domain.recommendations

import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.HarvestLoss
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.PlantInstanceHistory
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.DroughtTolerance
import com.mytuin.gardenplanner.domain.vocabulary.FertilityRequirement
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.GrowthRate
import com.mytuin.gardenplanner.domain.vocabulary.HeatTolerance
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.InfrastructureType
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.MaintenanceDemand
import com.mytuin.gardenplanner.domain.vocabulary.MaturityClassification
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PollinationRequirement
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationReasonType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.SalinityTolerance
import com.mytuin.gardenplanner.domain.vocabulary.ShadeTolerance
import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension
import com.mytuin.gardenplanner.domain.vocabulary.SupportRequirement
import com.mytuin.gardenplanner.domain.vocabulary.TemperatureClass
import com.mytuin.gardenplanner.domain.vocabulary.Toxicity
import com.mytuin.gardenplanner.domain.vocabulary.WaterRequirement
import com.mytuin.gardenplanner.domain.vocabulary.WaterloggingTolerance
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendationAuditFixesRegressionTest {
    private val estimator = SoilProfileEstimator()
    private val engine = RecommendationEngine(estimator)
    private val nowMillis = epochMillis(2026, 6, 15)

    @Test
    fun decayConfidence_preserves_not_assessed_and_decays_all_assessed_levels() {
        val ages = listOf(10L, 200L, 400L)
        ages.forEach { age ->
            assertEquals(Confidence.NOT_ASSESSED, SoilProfileInference.decayConfidence(Confidence.NOT_ASSESSED, age))
        }
        assertEquals(Confidence.HIGH, SoilProfileInference.decayConfidence(Confidence.HIGH, 10L))
        assertEquals(Confidence.MODERATE, SoilProfileInference.decayConfidence(Confidence.HIGH, 200L))
        assertEquals(Confidence.LOW, SoilProfileInference.decayConfidence(Confidence.HIGH, 400L))

        assertEquals(Confidence.MODERATE, SoilProfileInference.decayConfidence(Confidence.MODERATE, 10L))
        assertEquals(Confidence.LOW, SoilProfileInference.decayConfidence(Confidence.MODERATE, 200L))
        assertEquals(Confidence.LOW, SoilProfileInference.decayConfidence(Confidence.MODERATE, 400L))

        assertEquals(Confidence.LOW, SoilProfileInference.decayConfidence(Confidence.LOW, 10L))
        assertEquals(Confidence.LOW, SoilProfileInference.decayConfidence(Confidence.LOW, 200L))
        assertEquals(Confidence.LOW, SoilProfileInference.decayConfidence(Confidence.LOW, 400L))

        assertEquals(Confidence.VERY_LOW, SoilProfileInference.decayConfidence(Confidence.VERY_LOW, 10L))
        assertEquals(Confidence.VERY_LOW, SoilProfileInference.decayConfidence(Confidence.VERY_LOW, 200L))
        assertEquals(Confidence.LOW, SoilProfileInference.decayConfidence(Confidence.VERY_LOW, 400L))
    }

    @Test
    fun drainage_measurement_preserves_low_and_not_assessed_confidence() {
        val space = sampleSpace("bed-a", "Bed A")
        val lowMeasure =
            Measurement(
                id = "m-low",
                gardenId = "garden-1",
                property = MeasurementProperty.DRAINAGE_TIME,
                value = 30.0,
                unit = QuantityUnit.MINUTE,
                measuredAt = KnownDate(LocalDate.of(2026, 6, 10)),
                confidence = Confidence.LOW,
                createdAt = nowMillis,
                areaId = null,
                growingSpaceId = space.id,
                spatialObjectId = null,
                plantInstanceId = null,
                sourceId = null,
                notes = null,
            )
        val unassessedMeasure = lowMeasure.copy(id = "m-unassessed", confidence = Confidence.NOT_ASSESSED)

        val lowSummary =
            estimator.summarize(
                space = space,
                measurements = listOf(lowMeasure),
                observations = emptyList(),
                soilRecords = emptyList(),
                hemisphere = Hemisphere.NORTHERN,
                nowMillis = nowMillis,
            )
        val unassessedSummary =
            estimator.summarize(
                space = space,
                measurements = listOf(unassessedMeasure),
                observations = emptyList(),
                soilRecords = emptyList(),
                hemisphere = Hemisphere.NORTHERN,
                nowMillis = nowMillis,
            )

        assertEquals(Confidence.LOW, lowSummary.drainage.confidence)
        assertEquals(Confidence.NOT_ASSESSED, unassessedSummary.drainage.confidence)
    }

    @Test
    fun personal_history_scopes_evidence_to_space_before_calculating_outcome() {
        val tomato = samplePlant("tomato", "Tomato", family = "Solanaceae")
        val instBedA = sampleInstance("inst-a", "tomato", "bed-a", PlantInstanceLifecycle.PLANTED)
        val instBedB = sampleInstance("inst-b", "tomato", "bed-b", PlantInstanceLifecycle.FAILED)
        val harvestBedA =
            Harvest(
                id = "h-a",
                activityId = "act-h",
                gardenId = "garden-1",
                date = KnownDate(LocalDate.of(2026, 5, 20)),
                quantity = 2.0,
                unit = QuantityUnit.KILOGRAM,
                createdAt = nowMillis,
                sizeCategory = null,
                plantInstanceId = instBedA.id,
                growingSpaceId = "bed-a",
                notes = null,
            )
        val lossBedB =
            HarvestLoss(
                id = "l-b",
                gardenId = "garden-1",
                date = KnownDate(LocalDate.of(2026, 5, 21)),
                quantity = 1.0,
                unit = QuantityUnit.KILOGRAM,
                createdAt = nowMillis,
                activityId = null,
                cause = null,
                severity = null,
                plantInstanceId = instBedB.id,
                growingSpaceId = "bed-b",
                notes = "Blight in Bed B",
            )

        val bedAFactors = mutableListOf<EvaluatedFactor>()
        val bedAOutcome =
            RecommendationSynthesis.evaluatePersonalHistory(
                context =
                    GardenContextInput(
                        garden = sampleGarden(),
                        space = sampleSpace("bed-a", "Bed A"),
                        nowMillis = nowMillis,
                        plantInstances = listOf(instBedA, instBedB),
                        harvests = listOf(harvestBedA),
                        harvestLosses = listOf(lossBedB),
                    ),
                plant = tomato,
                selectedCultivarId = null,
                factors = bedAFactors,
            )

        assertEquals(PersonalHistoryEffectType.POSITIVE_PAST_HARVEST, bedAOutcome.effect)
        assertTrue(bedAFactors.single().shortSummary.contains("in Bed A"))
        assertEquals(listOf("h-a"), bedAFactors.single().evidenceRefs.map { it.sourceId })

        val bedCFactors = mutableListOf<EvaluatedFactor>()
        val bedCOutcome =
            RecommendationSynthesis.evaluatePersonalHistory(
                context =
                    GardenContextInput(
                        garden = sampleGarden(),
                        space = sampleSpace("bed-c", "Bed C"),
                        nowMillis = nowMillis,
                        plantInstances = listOf(instBedA, instBedB),
                        harvests = listOf(harvestBedA),
                        harvestLosses = listOf(lossBedB),
                    ),
                plant = tomato,
                selectedCultivarId = null,
                factors = bedCFactors,
            )
        assertEquals(PersonalHistoryEffectType.MIXED, bedCOutcome.effect)
        assertTrue(bedCFactors.single().shortSummary.contains("in garden"))
    }

    @Test
    fun rule_registry_status_is_enforced_centrally_for_factors_and_conditions() {
        val drainageFactor =
            EvaluatedFactor(
                dimension = SuitabilityDimension.WATER,
                result = RecommendationFactorResult.POOR,
                confidence = Confidence.HIGH,
                weight = 1.5,
                reasonType = RecommendationReasonType.WATER_CONSTRAINT,
                shortSummary = "Slow drainage",
                detailExplanation = "Drainage is slow.",
                ruleId = RecommendationRuleRegistry.RULE_DRAINAGE_FIT,
                ruleStatus = RuleStatus.ACTIVE,
            )
        val expFactor =
            EvaluatedFactor(
                dimension = SuitabilityDimension.HISTORY,
                result = RecommendationFactorResult.GOOD,
                confidence = Confidence.MODERATE,
                weight = 0.5,
                reasonType = RecommendationReasonType.POSITIVE_HISTORY,
                shortSummary = "Trial note",
                detailExplanation = "Trial looked good.",
                ruleId = RecommendationRuleRegistry.RULE_EXPERIMENT_FINDING,
                ruleStatus = RuleStatus.ACTIVE,
            )
        val drainageCond =
            ConditionRequirement(
                title = "Improve drainage",
                detail = "Add grit.",
                mitigatesDimension = SuitabilityDimension.WATER,
                mitigatesRuleId = RecommendationRuleRegistry.RULE_DRAINAGE_FIT,
            )
        val untaggedCond = ConditionRequirement(title = "General care", detail = "Mulch well.")

        val statusMap =
            mapOf(
                RecommendationRuleRegistry.RULE_DRAINAGE_FIT to RuleStatus.DISABLED,
                RecommendationRuleRegistry.RULE_EXPERIMENT_FINDING to RuleStatus.EXPERIMENTAL,
            )
        val (factorsNoExp, condsNoExp) =
            engine.resolveAndFilterFactorsAndConditions(
                factors = listOf(drainageFactor, expFactor),
                conditions = listOf(drainageCond, untaggedCond),
                includeExperimentalRules = false,
                statusResolver = { id -> statusMap[id] ?: RuleStatus.ACTIVE },
            )
        assertTrue(factorsNoExp.isEmpty())
        assertEquals(listOf("General care"), condsNoExp.map { it.title })

        val (factorsWithExp, _) =
            engine.resolveAndFilterFactorsAndConditions(
                factors = listOf(drainageFactor, expFactor),
                conditions = listOf(drainageCond, untaggedCond),
                includeExperimentalRules = true,
                statusResolver = { id -> statusMap[id] ?: RuleStatus.ACTIVE },
            )
        assertEquals(1, factorsWithExp.size)
        assertEquals(RecommendationRuleRegistry.RULE_EXPERIMENT_FINDING, factorsWithExp.single().ruleId)
        assertEquals(RuleStatus.EXPERIMENTAL, factorsWithExp.single().ruleStatus)
    }

    @Test
    fun missing_plant_water_and_drainage_emit_unknown_and_prevent_unconditional_recommended() {
        val sparsePlant =
            samplePlant("mystery", "Mystery Crop").copy(
                waterloggingTolerance = null,
                lightRequirement = LightRequirement.UNKNOWN,
            )
        val context =
            GardenContextInput(
                garden = sampleGarden(),
                space = sampleSpace("bed-a", "Bed A"),
                nowMillis = nowMillis,
            )
        val eval = engine.evaluateSpace(context, listOf(PlantKnowledgeBundle(sparsePlant))).evaluations.single()

        assertTrue(eval.factors.any { it.ruleId == RecommendationRuleRegistry.RULE_WATER_DEMAND && it.result == RecommendationFactorResult.UNKNOWN })
        assertTrue(eval.factors.any { it.ruleId == RecommendationRuleRegistry.RULE_DRAINAGE_FIT && it.result == RecommendationFactorResult.UNKNOWN })
        assertTrue(eval.factors.any { it.ruleId == RecommendationRuleRegistry.RULE_LIGHT_MATCH && it.result == RecommendationFactorResult.UNKNOWN })
        assertNotEquals(RecommendationStatus.RECOMMENDED, eval.status)
        assertNotEquals(Confidence.HIGH, eval.confidence)
    }

    @Test
    fun rotation_history_uses_validTo_for_moved_plant_and_removedDate_for_in_place_removed_plant() {
        val tomato = samplePlant("tomato", "Tomato", family = "Solanaceae")
        val movedToBedB =
            sampleInstance("moved", "tomato", "bed-b", PlantInstanceLifecycle.PLANTED).copy(
                plantedDate = KnownDate(LocalDate.of(2020, 4, 1)),
                removedDate = null,
            )
        val historyRow =
            PlantInstanceHistory(
                id = "hist-1",
                plantInstanceId = movedToBedB.id,
                growingSpaceId = "bed-a",
                spatialObjectId = null,
                geometry = null,
                validFrom = epochMillis(2026, 3, 1),
                validTo = epochMillis(2026, 5, 1),
                recordedAt = epochMillis(2026, 5, 1),
                reason = "Moved",
            )
        val movedEval =
            engine.evaluateSpace(
                GardenContextInput(
                    garden = sampleGarden(),
                    space = sampleSpace("bed-a", "Bed A"),
                    nowMillis = nowMillis,
                    plantInstances = listOf(movedToBedB),
                    plantHistoryInSpace = listOf(historyRow),
                    allPlantsById = mapOf("tomato" to tomato),
                ),
                listOf(PlantKnowledgeBundle(tomato)),
            ).evaluations.single()

        val movedRot = movedEval.factors.single { it.ruleId == RecommendationRuleRegistry.RULE_ROTATION_HISTORY }
        assertEquals(RecommendationFactorResult.MARGINAL, movedRot.result)
        assertTrue(movedRot.shortSummary.contains("recently grown"))

        val oldMovedHistory = historyRow.copy(validTo = epochMillis(2020, 5, 1))
        val restedEval =
            engine.evaluateSpace(
                GardenContextInput(
                    garden = sampleGarden(),
                    space = sampleSpace("bed-a", "Bed A"),
                    nowMillis = nowMillis,
                    plantInstances = listOf(movedToBedB.copy(plantedDate = KnownDate(LocalDate.of(2026, 6, 1)))),
                    plantHistoryInSpace = listOf(oldMovedHistory),
                    allPlantsById = mapOf("tomato" to tomato),
                ),
                listOf(PlantKnowledgeBundle(tomato)),
            ).evaluations.single()
        assertFalse(
            restedEval.factors.any {
                it.ruleId == RecommendationRuleRegistry.RULE_ROTATION_HISTORY && it.result == RecommendationFactorResult.MARGINAL
            },
        )
    }

    @Test
    fun light_matrix_handles_all_five_classes_and_partial_shade_heat_tolerance() {
        assertEquals(
            RecommendationFactorResult.GOOD to Confidence.HIGH,
            RecommendationSiteEvaluators.computeLightResult(
                LightRequirement.PARTIAL_SHADE,
                LightRequirement.FULL_SUN,
                ShadeTolerance.MODERATE,
                HeatTolerance.TOLERANT,
                Confidence.HIGH,
            ),
        )
        assertEquals(
            RecommendationFactorResult.GOOD to Confidence.HIGH,
            RecommendationSiteEvaluators.computeLightResult(
                LightRequirement.PARTIAL_SHADE,
                LightRequirement.FULL_SUN,
                ShadeTolerance.MODERATE,
                HeatTolerance.VERY_TOLERANT,
                Confidence.HIGH,
            ),
        )
        assertEquals(
            RecommendationFactorResult.MARGINAL to Confidence.HIGH,
            RecommendationSiteEvaluators.computeLightResult(
                LightRequirement.PARTIAL_SHADE,
                LightRequirement.FULL_SUN,
                ShadeTolerance.MODERATE,
                HeatTolerance.MODERATE,
                Confidence.HIGH,
            ),
        )
        assertEquals(
            RecommendationFactorResult.POOR to Confidence.HIGH,
            RecommendationSiteEvaluators.computeLightResult(
                LightRequirement.PARTIAL_SHADE,
                LightRequirement.FULL_SUN,
                ShadeTolerance.MODERATE,
                HeatTolerance.SENSITIVE,
                Confidence.HIGH,
            ),
        )
        assertEquals(
            RecommendationFactorResult.POOR to Confidence.HIGH,
            RecommendationSiteEvaluators.computeLightResult(
                LightRequirement.PARTIAL_SHADE,
                LightRequirement.FULL_SUN,
                ShadeTolerance.MODERATE,
                HeatTolerance.VERY_SENSITIVE,
                Confidence.HIGH,
            ),
        )
        assertEquals(
            RecommendationFactorResult.MARGINAL to Confidence.LOW,
            RecommendationSiteEvaluators.computeLightResult(
                LightRequirement.PARTIAL_SHADE,
                LightRequirement.FULL_SUN,
                ShadeTolerance.MODERATE,
                null,
                Confidence.HIGH,
            ),
        )
        assertEquals(
            RecommendationFactorResult.MARGINAL to Confidence.LOW,
            RecommendationSiteEvaluators.computeLightResult(
                LightRequirement.PARTIAL_SHADE,
                LightRequirement.FULL_SUN,
                ShadeTolerance.MODERATE,
                HeatTolerance.UNKNOWN,
                Confidence.HIGH,
            ),
        )
        assertEquals(
            RecommendationFactorResult.EXCELLENT to Confidence.HIGH,
            RecommendationSiteEvaluators.computeLightResult(
                LightRequirement.VARIABLE,
                LightRequirement.FULL_SHADE,
                ShadeTolerance.LOW,
                HeatTolerance.SENSITIVE,
                Confidence.HIGH,
            ),
        )
        assertEquals(
            RecommendationFactorResult.UNKNOWN to Confidence.NOT_ASSESSED,
            RecommendationSiteEvaluators.computeLightResult(
                LightRequirement.FULL_SUN,
                LightRequirement.UNKNOWN,
                ShadeTolerance.LOW,
                HeatTolerance.MODERATE,
                Confidence.HIGH,
            ),
        )
        assertEquals(
            RecommendationFactorResult.UNKNOWN to Confidence.NOT_ASSESSED,
            RecommendationSiteEvaluators.computeLightResult(
                LightRequirement.UNKNOWN,
                LightRequirement.FULL_SUN,
                ShadeTolerance.LOW,
                HeatTolerance.MODERATE,
                Confidence.HIGH,
            ),
        )
    }

    @Test
    fun recent_watering_alone_does_not_mask_dry_soil_or_replace_irrigation_infrastructure() {
        val thirsty = samplePlant("lettuce", "Lettuce")
        val bundle =
            PlantKnowledgeBundle(
                plant = thirsty,
                multiValues = listOf(PlantMultiValue.WaterRequirementLevel(thirsty.id, WaterRequirement.HIGH, notes = null)),
            )
        val dryMoisture =
            Measurement(
                id = "m-dry",
                gardenId = "garden-1",
                property = MeasurementProperty.MOISTURE,
                value = 15.0,
                unit = QuantityUnit.PERCENT,
                measuredAt = KnownDate(LocalDate.of(2026, 6, 14)),
                confidence = Confidence.HIGH,
                createdAt = nowMillis,
                areaId = null,
                growingSpaceId = "bed-a",
                spatialObjectId = null,
                plantInstanceId = null,
                sourceId = null,
                notes = null,
            )
        val recentWatering =
            Activity(
                id = "act-w",
                gardenId = "garden-1",
                activityType = ActivityType.WATERING,
                occurredAt = epochMillis(2026, 6, 14),
                createdAt = epochMillis(2026, 6, 14),
                areaId = null,
                growingSpaceId = "bed-a",
                spatialObjectId = null,
                plantInstanceId = null,
                planId = null,
                quantity = null,
                unit = null,
                detail = ActivityDetail.Watering(method = null),
                dataOrigin = null,
                status = RecordStatus.ACTIVE,
                notes = null,
            )
        val space = sampleSpace("bed-a", "Bed A")
        val wateringOnlyContext =
            GardenContextInput(
                garden = sampleGarden(),
                space = space,
                nowMillis = nowMillis,
                measurements = listOf(dryMoisture),
                activities = listOf(recentWatering),
            )
        assertFalse(RecommendationSiteEvaluators.hasWaterSupport(wateringOnlyContext))

        val wateringEval = engine.evaluateSpace(wateringOnlyContext, listOf(bundle)).evaluations.single()
        val waterFactor = wateringEval.factors.single { it.ruleId == RecommendationRuleRegistry.RULE_WATER_DEMAND }
        assertEquals(RecommendationFactorResult.MARGINAL, waterFactor.result)
        assertTrue(wateringEval.conditionsRequired.any { it.title == "Plan regular watering" })
        assertTrue(waterFactor.shortSummary.contains("confirm ongoing supply"))

        val irrigationContext =
            wateringOnlyContext.copy(
                space = space.copy(areaId = "area-1"),
                spatialObjects =
                    listOf(
                        SpatialObject(
                            id = "irr-1",
                            gardenId = "garden-1",
                            objectType = InfrastructureType.IRRIGATION,
                            geometry = Geometry.Point(Coordinate(0.0, 0.0)),
                            status = RecordStatus.ACTIVE,
                            name = "Drip line",
                            description = null,
                            areaId = "area-1",
                            notes = null,
                            createdAt = nowMillis,
                            updatedAt = nowMillis,
                        ),
                    ),
            )
        assertTrue(RecommendationSiteEvaluators.hasWaterSupport(irrigationContext))

        val irrigatedEval = engine.evaluateSpace(irrigationContext, listOf(bundle)).evaluations.single()
        val irrigatedWaterFactor = irrigatedEval.factors.single { it.ruleId == RecommendationRuleRegistry.RULE_WATER_DEMAND }
        assertEquals(RecommendationFactorResult.GOOD, irrigatedWaterFactor.result)
        assertFalse(irrigatedEval.conditionsRequired.any { it.title == "Plan regular watering" })
    }

    private fun epochMillis(
        year: Int,
        month: Int,
        day: Int,
    ): Long = LocalDate.of(year, month, day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private fun sampleGarden(): Garden =
        Garden(
            id = "garden-1",
            name = "Home Garden",
            description = null,
            countryCode = "NL",
            region = null,
            locality = null,
            latitude = null,
            longitude = null,
            timezone = "UTC",
            hemisphere = Hemisphere.NORTHERN,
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
