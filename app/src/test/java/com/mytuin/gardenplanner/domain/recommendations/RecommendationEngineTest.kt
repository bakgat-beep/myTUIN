package com.mytuin.gardenplanner.domain.recommendations

import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.ExperimentLink
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GardenPlantPreference
import com.mytuin.gardenplanner.domain.model.garden.GardenPreference
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.HarvestLoss
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.PlantInstanceHistory
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.model.plant.PlantProblemRelationship
import com.mytuin.gardenplanner.domain.model.plant.PlantRelationship
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.model.recommendation.Recommendation
import com.mytuin.gardenplanner.domain.model.recommendation.UserDecision
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.DroughtTolerance
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentLinkType
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.FertilityRequirement
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GardenPlantPreferenceKind
import com.mytuin.gardenplanner.domain.vocabulary.GardenPreferenceKey
import com.mytuin.gardenplanner.domain.vocabulary.GardenPriority
import com.mytuin.gardenplanner.domain.vocabulary.GrowingMethod
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.GrowthRate
import com.mytuin.gardenplanner.domain.vocabulary.GrowthStage
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossCause
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossSeverity
import com.mytuin.gardenplanner.domain.vocabulary.HarvestSizeCategory
import com.mytuin.gardenplanner.domain.vocabulary.HeatTolerance
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.InfrastructureType
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.MaintenanceDemand
import com.mytuin.gardenplanner.domain.vocabulary.MaturityClassification
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantProblemRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantRole
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PollinationRequirement
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemPriority
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceRole
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationSubjectType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.SalinityTolerance
import com.mytuin.gardenplanner.domain.vocabulary.Season
import com.mytuin.gardenplanner.domain.vocabulary.ShadeTolerance
import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension
import com.mytuin.gardenplanner.domain.vocabulary.SupportRequirement
import com.mytuin.gardenplanner.domain.vocabulary.TemperatureClass
import com.mytuin.gardenplanner.domain.vocabulary.Toxicity
import com.mytuin.gardenplanner.domain.vocabulary.UserDecisionType
import com.mytuin.gardenplanner.domain.vocabulary.WaterRequirement
import com.mytuin.gardenplanner.domain.vocabulary.WaterloggingTolerance
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendationEngineTest {
    private val engine = RecommendationEngine(SoilProfileEstimator())
    private val springMillis =
        LocalDate
            .of(2026, 5, 10)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

    @Test
    fun well_matched_crop_with_measured_site_receives_recommended_or_possible() {
        val lettuce = samplePlant("plant_lettuce", "Lettuce", family = "Asteraceae", light = LightRequirement.FULL_SUN)
        val context =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.NORTHERN),
                space = sampleSpace(GrowingSpaceType.RAISED_BED),
                nowMillis = springMillis,
                measurements =
                    listOf(
                        sampleMeasurement("m1", MeasurementProperty.PH, 6.5, QuantityUnit.PH),
                        sampleMeasurement("m2", MeasurementProperty.SUNLIGHT_HOURS, 7.0, QuantityUnit.HOUR),
                        sampleMeasurement("m3", MeasurementProperty.MOISTURE, 50.0, QuantityUnit.PERCENT),
                    ),
            )
        val phFact = PlantNumericFact("plant_lettuce", PlantNumericFactKind.PREFERRED_PH, 6.0, 7.0, 6.5, QuantityUnit.PH, null)
        val report =
            engine.evaluateSpace(
                context = context,
                candidates = listOf(PlantKnowledgeBundle(plant = lettuce, numericFacts = listOf(phFact))),
            )

        val eval = report.evaluations.single()
        assertTrue(eval.status == RecommendationStatus.RECOMMENDED || eval.status == RecommendationStatus.POSSIBLE)
        assertTrue(eval.missingInformation.none { it.contains("sunlight", ignoreCase = true) })
    }

    @Test
    fun container_unsuitable_and_severe_ph_mismatch_yield_unsuitable_or_not_recommended() {
        val tree = samplePlant("plant_orchard", "Dwarf Apple", family = "Rosaceae", containerSuitable = false)
        val context =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.NORTHERN),
                space = sampleSpace(GrowingSpaceType.POT),
                nowMillis = springMillis,
                measurements = listOf(sampleMeasurement("m1", MeasurementProperty.PH, 4.2, QuantityUnit.PH)),
            )
        val phFact = PlantNumericFact("plant_orchard", PlantNumericFactKind.PREFERRED_PH, 6.0, 7.0, 6.5, QuantityUnit.PH, null)
        val report =
            engine.evaluateSpace(
                context = context,
                candidates = listOf(PlantKnowledgeBundle(plant = tree, numericFacts = listOf(phFact))),
            )
        val eval = report.evaluations.single()
        assertTrue(eval.status == RecommendationStatus.UNSUITABLE || eval.status == RecommendationStatus.NOT_RECOMMENDED)
    }

    @Test
    fun companion_and_antagonist_and_rotation_and_preferences_are_transparent() {
        val basil = samplePlant("plant_basil", "Basil", family = "Lamiaceae")
        val tomato = samplePlant("plant_tomato", "Tomato", family = "Solanaceae")
        val potato = samplePlant("plant_potato", "Potato", family = "Solanaceae")
        val allPlants = mapOf(basil.id to basil, tomato.id to tomato, potato.id to potato)
        val context =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.NORTHERN),
                space = sampleSpace(GrowingSpaceType.RAISED_BED),
                nowMillis = springMillis,
                plantInstances =
                    listOf(
                        sampleInstance("inst-1", potato.id, "space-1", PlantInstanceLifecycle.PLANTED),
                        sampleInstance("inst-tomato-old", tomato.id, "space-1", PlantInstanceLifecycle.FAILED),
                    ),
                allPlantsById = allPlants,
                multiValuesByPlantId =
                    mapOf(
                        potato.id to listOf(PlantMultiValue.Rotation(potato.id, "rot_sol", null)),
                        tomato.id to listOf(PlantMultiValue.Rotation(tomato.id, "rot_sol", null)),
                    ),
                preferences = listOf(GardenPreference("garden-1", GardenPreferenceKey.LOW_MAINTENANCE_PREFERENCE, GardenPriority.HIGH)),
                plantPreferences =
                    listOf(
                        GardenPlantPreference("garden-1", basil.id, GardenPlantPreferenceKind.FAVOURITE),
                        GardenPlantPreference("garden-1", tomato.id, GardenPlantPreferenceKind.AVOID),
                    ),
                harvestLosses =
                    listOf(
                        HarvestLoss(
                            id = "loss-1",
                            gardenId = "garden-1",
                            date = KnownDate(LocalDate.of(2026, 4, 20)),
                            quantity = 2.0,
                            unit = QuantityUnit.KILOGRAM,
                            createdAt = 1000L,
                            activityId = null,
                            cause = HarvestLossCause.DISEASE,
                            severity = HarvestLossSeverity.MAJOR,
                            plantInstanceId = "inst-tomato-old",
                            growingSpaceId = "space-1",
                            notes = "Blight affected tomatoes",
                        ),
                    ),
            )
        val report =
            engine.evaluateSpace(
                context = context,
                candidates =
                    listOf(
                        PlantKnowledgeBundle(
                            plant = tomato,
                            relationships =
                                listOf(
                                    PlantRelationship(tomato.id, potato.id, PlantRelationshipType.AVOID, null, null, null, null, null),
                                ),
                        ),
                        PlantKnowledgeBundle(
                            plant = basil,
                            relationships =
                                listOf(
                                    PlantRelationship(basil.id, potato.id, PlantRelationshipType.COMPANION, null, null, null, null, null),
                                ),
                        ),
                    ),
            )

        val tomatoEval = report.evaluations.first { it.plant.id == tomato.id }
        val basilEval = report.evaluations.first { it.plant.id == basil.id }

        assertEquals(PreferenceEffectType.BOOSTED_FAVOURITE, basilEval.preferenceEffect)
        assertEquals(PreferenceEffectType.SUPPRESSED_AVOID, tomatoEval.preferenceEffect)
        assertTrue(
            tomatoEval.factors.any { it.result == RecommendationFactorResult.MARGINAL || it.result == RecommendationFactorResult.POOR },
        )
        assertNotNull(tomatoEval.personalHistoryNotes)
        assertEquals(
            basil.id,
            report.evaluations
                .first()
                .plant.id,
        )
    }

    @Test
    fun fertility_requirement_evaluates_feeding_activity_and_soil_amendment_condition() {
        val heavyFeeder =
            samplePlant("plant_zucchini", "Zucchini").copy(fertilityRequirement = FertilityRequirement.HIGH)
        val poorSoilContext =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.NORTHERN),
                space = sampleSpace(GrowingSpaceType.RAISED_BED),
                nowMillis = springMillis,
                measurements = listOf(sampleMeasurement("m1", MeasurementProperty.ORGANIC_MATTER, 1.5, QuantityUnit.PERCENT)),
            )
        val poorReport = engine.evaluateSpace(poorSoilContext, listOf(PlantKnowledgeBundle(heavyFeeder)))
        val poorFertilityFactor =
            poorReport.evaluations
                .single()
                .factors
                .first { it.dimension == SuitabilityDimension.FERTILITY }
        assertEquals(RecommendationFactorResult.MARGINAL, poorFertilityFactor.result)
        assertTrue(
            poorReport.evaluations
                .single()
                .conditionsRequired
                .isNotEmpty(),
        )

        val fedContext =
            poorSoilContext.copy(
                measurements = emptyList(),
                activities =
                    listOf(
                        Activity(
                            id = "act-compost",
                            gardenId = "garden-1",
                            activityType = ActivityType.FEEDING,
                            occurredAt = springMillis - 86_400_000L,
                            createdAt = 1000L,
                            areaId = null,
                            growingSpaceId = "space-1",
                            spatialObjectId = null,
                            plantInstanceId = null,
                            planId = null,
                            quantity = null,
                            unit = null,
                            detail = ActivityDetail.Plain,
                            dataOrigin = DataOrigin.USER_CREATED,
                            status = RecordStatus.ACTIVE,
                            notes = "Top dressed with aged compost",
                        ),
                    ),
            )
        val fedReport = engine.evaluateSpace(fedContext, listOf(PlantKnowledgeBundle(heavyFeeder)))
        val fedFertilityFactor =
            fedReport.evaluations
                .single()
                .factors
                .first { it.dimension == SuitabilityDimension.FERTILITY }
        assertEquals(RecommendationFactorResult.EXCELLENT, fedFertilityFactor.result)
    }

    @Test
    fun cultivar_matching_selects_compact_variety_for_container_and_integrates_experiment_conclusions() {
        val tomato = samplePlant("plant_tomato", "Tomato")
        val beefsteak =
            Cultivar(
                id = "c_beef",
                plantId = "plant_tomato",
                name = "Brandywine Beefsteak",
                description = "Large indeterminate heirloom vine",
                status = RecordStatus.ACTIVE,
                createdAt = 1000L,
                updatedAt = 1000L,
                notes = "Needs deep bed and tall trellis",
            )
        val patio =
            Cultivar(
                id = "c_patio",
                plantId = "plant_tomato",
                name = "Tiny Tim",
                description = "Compact bush dwarf cherry for pots",
                status = RecordStatus.ACTIVE,
                createdAt = 1000L,
                updatedAt = 1000L,
                notes = "Early 55 days fruiting",
            )
        val instance = sampleInstance("inst-exp", tomato.id, "space-1", PlantInstanceLifecycle.COMPLETED)
        val experiment =
            Experiment(
                id = "exp-1",
                gardenId = "garden-1",
                name = "Tiny Tim yield test",
                question = "Does Tiny Tim outperform large vines in balcony pots?",
                status = ExperimentStatus.COMPLETED,
                createdAt = 1000L,
                updatedAt = 2000L,
                hypothesis = "Dwarf determinate varieties set earlier in pots",
                startDate = KnownDate(LocalDate.of(2026, 3, 1)),
                endDate = KnownDate(LocalDate.of(2026, 5, 1)),
                notes =
                    "Observed result: Double fruit count\n" +
                        "Garden conclusion: Tiny Tim outperformed large vines in container tests.",
            )
        val context =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.NORTHERN),
                space = sampleSpace(GrowingSpaceType.POT),
                nowMillis = springMillis,
                plantInstances = listOf(instance),
                experiments = listOf(experiment),
                experimentLinks = mapOf("exp-1" to listOf(ExperimentLink("exp-1", ExperimentLinkType.OBSERVATION, "obs-exp", null))),
            )
        val report =
            engine.evaluateSpace(
                context = context,
                candidates = listOf(PlantKnowledgeBundle(plant = tomato, cultivars = listOf(beefsteak, patio))),
            )
        val eval = report.evaluations.single()
        assertEquals("c_patio", eval.matchedCultivar?.id)
        assertNotNull(eval.cultivarMatchNote)
        assertNotNull(eval.experimentNotes)
        assertTrue(eval.evidenceRefs.any { it.sourceType == RecommendationEvidenceSourceType.EXPERIMENT })
    }

    @Test
    fun native_and_experimentation_preferences_and_target_month_succession_work() {
        val borage = samplePlant("plant_borage", "Borage").copy(description = "Native Mediterranean herb great for bees")
        val summerBean = samplePlant("plant_bean", "French Bean")
        val borageRoles = listOf(PlantMultiValue.Role(borage.id, PlantRole.POLLINATOR_SUPPORT, null))
        val summerWindow =
            PlantTemporalFact(
                plantId = summerBean.id,
                factKind = PlantTemporalFactKind.SOWING_PERIOD,
                startMonth = 6,
                startDay = null,
                endMonth = 8,
                endDay = null,
                season = Season.SUMMER,
                hemisphere = Hemisphere.NORTHERN,
                geographicScope = null,
                notes = null,
            )
        val frostObs =
            Observation(
                id = "obs-frost",
                activityId = "act-frost",
                gardenId = "garden-1",
                observedAt = springMillis - 3_600_000L,
                observationType = ObservationType.WEATHER,
                confidence = Confidence.HIGH,
                createdAt = springMillis,
                areaId = null,
                growingSpaceId = "space-1",
                spatialObjectId = null,
                plantInstanceId = null,
                structuredValues = null,
                notes = "Late spring frost warning",
            )
        val context =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.NORTHERN),
                space = sampleSpace(GrowingSpaceType.RAISED_BED),
                nowMillis = springMillis,
                observations = listOf(frostObs),
                multiValuesByPlantId = mapOf(borage.id to borageRoles),
                preferences =
                    listOf(
                        GardenPreference("garden-1", GardenPreferenceKey.NATIVE_PLANT_PREFERENCE, GardenPriority.HIGH),
                        GardenPreference("garden-1", GardenPreferenceKey.EXPERIMENTATION_PREFERENCE, GardenPriority.NORMAL),
                    ),
                targetMonth = 7,
            )
        val report =
            engine.evaluateSpace(
                context = context,
                candidates =
                    listOf(
                        PlantKnowledgeBundle(plant = borage, multiValues = borageRoles),
                        PlantKnowledgeBundle(plant = summerBean, temporalFacts = listOf(summerWindow)),
                    ),
            )
        val borageEval = report.evaluations.first { it.plant.id == borage.id }
        val beanEval = report.evaluations.first { it.plant.id == summerBean.id }

        assertEquals(7, report.spaceCondition.evaluatedMonth)
        assertEquals(PreferenceEffectType.ALIGNED_GARDEN_PRIORITY, borageEval.preferenceEffect)
        assertEquals(
            RecommendationFactorResult.EXCELLENT,
            beanEval.factors.first { it.dimension == SuitabilityDimension.TIMING }.result,
        )
        assertTrue(beanEval.factors.none { it.detailExplanation.contains("frost", ignoreCase = true) })
    }

    @Test
    fun cultivar_trait_overrides_and_evaluateForCultivar_affect_factor_outcomes() {
        val tomato = samplePlant("plant_tomato", "Tomato", containerSuitable = false)
        val bush = Cultivar("c_bush", "plant_tomato", "Patio Star", "Dwarf pot variety", null, RecordStatus.ACTIVE, 1L, 1L)
        val vine = Cultivar("c_vine", "plant_tomato", "Brandywine", "Large vine", null, RecordStatus.ACTIVE, 1L, 1L)
        val bundle =
            PlantKnowledgeBundle(
                plant = tomato,
                cultivars = listOf(vine, bush),
                cultivarOverrides =
                    mapOf(
                        "c_bush" to CultivarTraitOverride(cultivarId = "c_bush", containerSuitable = true, spacingCm = 30.0),
                        "c_vine" to CultivarTraitOverride(cultivarId = "c_vine", containerSuitable = false, spacingCm = 90.0),
                    ),
            )
        val context =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.NORTHERN),
                space = sampleSpace(GrowingSpaceType.POT).copy(areaSquareMetres = 0.25, lengthMetres = 0.5, widthMetres = 0.5),
                nowMillis = springMillis,
                measurements = listOf(sampleMeasurement("m1", MeasurementProperty.SUNLIGHT_HOURS, 7.0, QuantityUnit.HOUR)),
            )

        val autoEval = engine.evaluateSpace(context, listOf(bundle)).evaluations.single()
        assertEquals("c_bush", autoEval.matchedCultivar?.id)
        assertTrue(autoEval.cultivarRuleApplied)
        val bushSpace = autoEval.factors.first { it.dimension == SuitabilityDimension.SPACE }
        assertTrue(bushSpace.cultivarSpecific)
        assertTrue(bushSpace.result == RecommendationFactorResult.EXCELLENT || bushSpace.result == RecommendationFactorResult.GOOD)

        val vineEval = engine.evaluateForCultivar(context, bundle, "c_vine")
        assertEquals("c_vine", vineEval.matchedCultivar?.id)
        val vineSpace = vineEval.factors.first { it.dimension == SuitabilityDimension.SPACE }
        assertEquals(RecommendationFactorResult.POOR, vineSpace.result)
    }

    @Test
    fun temperature_thresholds_heat_and_salinity_and_growing_method_rules_evaluate_accurately() {
        val pepper =
            samplePlant("plant_pepper", "Chili Pepper").copy(
                heatTolerance = HeatTolerance.VERY_SENSITIVE,
                salinityTolerance = SalinityTolerance.SENSITIVE,
            )
        val context =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.NORTHERN),
                space =
                    sampleSpace(GrowingSpaceType.POT).copy(
                        lengthMetres = 0.4,
                        widthMetres = 0.4,
                        heightMetres = 0.25,
                        areaSquareMetres = 0.16,
                        geometry = Geometry.Point(Coordinate(0.5, 0.0)),
                    ),
                nowMillis = springMillis,
                measurements =
                    listOf(
                        sampleMeasurement("m-temp", MeasurementProperty.TEMPERATURE, 33.0, QuantityUnit.CELSIUS),
                        sampleMeasurement("m-moist", MeasurementProperty.MOISTURE, 15.0, QuantityUnit.PERCENT),
                    ),
                observations =
                    listOf(
                        Observation(
                            id = "obs-salt",
                            activityId = "act-salt",
                            gardenId = "garden-1",
                            observedAt = springMillis,
                            observationType = ObservationType.SOIL,
                            confidence = Confidence.HIGH,
                            createdAt = springMillis,
                            areaId = null,
                            growingSpaceId = "space-1",
                            spatialObjectId = null,
                            plantInstanceId = null,
                            structuredValues = null,
                            notes = "Coastal saline spray noticed",
                        ),
                    ),
                spatialObjects =
                    listOf(
                        SpatialObject(
                            id = "obj-irr",
                            gardenId = "garden-1",
                            objectType = InfrastructureType.IRRIGATION,
                            geometry = Geometry.Point(Coordinate(0.0, 0.0)),
                            status = RecordStatus.ACTIVE,
                            name = "Hydro pump",
                            description = null,
                            areaId = null,
                            notes = null,
                            createdAt = 1L,
                            updatedAt = 1L,
                        ),
                    ),
            )
        val bundle =
            PlantKnowledgeBundle(
                plant = pepper,
                multiValues =
                    listOf(
                        PlantMultiValue.Growing("plant_pepper", GrowingMethod.IN_GROUND, notes = null),
                        PlantMultiValue.WaterRequirementLevel("plant_pepper", WaterRequirement.HIGH, notes = null),
                    ),
                numericFacts =
                    listOf(
                        PlantNumericFact(
                            plantId = "plant_pepper",
                            factKind = PlantNumericFactKind.MAXIMUM_TEMPERATURE,
                            minValue = null,
                            maxValue = 28.0,
                            typicalValue = 24.0,
                            unit = QuantityUnit.CELSIUS,
                            notes = null,
                        ),
                        PlantNumericFact(
                            plantId = "plant_pepper",
                            factKind = PlantNumericFactKind.ROOT_DEPTH,
                            minValue = null,
                            maxValue = 45.0,
                            typicalValue = 40.0,
                            unit = QuantityUnit.CENTIMETRE,
                            notes = null,
                        ),
                    ),
            )
        val eval = engine.evaluateSpace(context, listOf(bundle)).evaluations.single()
        assertTrue(eval.factors.any { it.dimension == SuitabilityDimension.TEMPERATURE })
        assertTrue(
            eval.factors.any {
                it.ruleId == RecommendationRuleRegistry.RULE_SALINITY_TOLERANCE &&
                    it.result == RecommendationFactorResult.MARGINAL
            },
        )
        assertTrue(eval.factors.any { it.dimension == SuitabilityDimension.SPACE && it.result != RecommendationFactorResult.EXCELLENT })
        assertTrue(
            eval.factors.any {
                it.dimension == SuitabilityDimension.WATER &&
                    it.evidenceRefs.any { ref -> ref.sourceId == "obj-irr" }
            },
        )
    }

    @Test
    fun pollination_perennial_maturity_and_time_decayed_rotation_work() {
        val apple =
            samplePlant("plant_apple", "Apple").copy(
                lifecycle = PlantLifecycle.PERENNIAL,
                pollinationRequirement = PollinationRequirement.CROSS_POLLINATION_REQUIRED,
                maturity = MaturityClassification.LATE,
            )
        val tomato = samplePlant("plant_tomato", "Tomato", family = "Solanaceae")
        val tomatoBundle =
            PlantKnowledgeBundle(
                plant = tomato,
                multiValues = listOf(PlantMultiValue.Rotation(tomato.id, "rot_solanaceae", notes = null)),
            )
        val twoYearsDate = LocalDate.of(2024, 5, 1)
        val fiveYearsDate = LocalDate.of(2021, 5, 1)
        val twoYearsAgo = twoYearsDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val fiveYearsAgo = fiveYearsDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

        val appleContext =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.NORTHERN),
                space = sampleSpace(GrowingSpaceType.POT),
                nowMillis = springMillis,
            )
        val appleEval = engine.evaluateSpace(appleContext, listOf(PlantKnowledgeBundle(apple))).evaluations.single()
        assertTrue(
            appleEval.factors.any {
                it.ruleId == RecommendationRuleRegistry.RULE_POLLINATION_PARTNER &&
                    it.result == RecommendationFactorResult.MARGINAL
            },
        )
        assertTrue(
            appleEval.factors.any {
                it.ruleId == RecommendationRuleRegistry.RULE_PERENNIAL_MATURITY &&
                    it.result == RecommendationFactorResult.MARGINAL
            },
        )

        val recentPastInstance =
            sampleInstance("pi-old", tomato.id, "space-1", PlantInstanceLifecycle.HARVESTED).copy(
                removedDate = KnownDate(twoYearsDate),
            )
        val recentRotationContext =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.NORTHERN),
                space = sampleSpace(GrowingSpaceType.RAISED_BED),
                nowMillis = springMillis,
                plantInstances = listOf(recentPastInstance),
                plantHistoryInSpace =
                    listOf(
                        PlantInstanceHistory(
                            id = "hist-1",
                            plantInstanceId = "pi-old",
                            growingSpaceId = "space-1",
                            spatialObjectId = null,
                            geometry = null,
                            validFrom = twoYearsAgo,
                            validTo = twoYearsAgo,
                            recordedAt = twoYearsAgo,
                            reason = "Harvested Solanaceae tomato",
                        ),
                    ),
                allPlantsById = mapOf(tomato.id to tomato),
            )
        val recentRotEval = engine.evaluateSpace(recentRotationContext, listOf(tomatoBundle)).evaluations.single()
        val recentRotFactor = recentRotEval.factors.first { it.dimension == SuitabilityDimension.ROTATION }
        assertTrue(
            recentRotFactor.result == RecommendationFactorResult.MARGINAL ||
                recentRotFactor.result == RecommendationFactorResult.POOR,
        )

        val clearedRotationContext =
            recentRotationContext.copy(
                plantInstances = listOf(recentPastInstance.copy(removedDate = KnownDate(fiveYearsDate))),
                plantHistoryInSpace =
                    listOf(
                        recentRotationContext.plantHistoryInSpace.single().copy(
                            validFrom = fiveYearsAgo,
                            validTo = fiveYearsAgo,
                            recordedAt = fiveYearsAgo,
                        ),
                    ),
            )
        val clearedRotEval = engine.evaluateSpace(clearedRotationContext, listOf(tomatoBundle)).evaluations.single()
        val clearedRotFactor = clearedRotEval.factors.first { it.dimension == SuitabilityDimension.ROTATION }
        assertEquals(RecommendationFactorResult.GOOD, clearedRotFactor.result)
    }

    @Test
    fun problems_mixed_history_penalised_priority_southern_hemisphere_and_decisions_propagate() {
        val basil =
            samplePlant("plant_basil", "Basil").copy(
                maintenanceDemand = MaintenanceDemand.HIGH,
                description = "Fast annual culinary herb",
            )
        val winterWindow =
            PlantTemporalFact(
                plantId = basil.id,
                factKind = PlantTemporalFactKind.SOWING_PERIOD,
                startMonth = 11,
                startDay = null,
                endMonth = 12,
                endDay = null,
                season = Season.WINTER,
                hemisphere = Hemisphere.NORTHERN,
                geographicScope = null,
                notes = null,
            )
        val decOld = springMillis - 45L * 86_400_000L
        val context =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.SOUTHERN),
                space = sampleSpace(GrowingSpaceType.RAISED_BED),
                nowMillis = springMillis,
                plantInstances = listOf(sampleInstance("pi-1", basil.id, "space-1", PlantInstanceLifecycle.PLANTED)),
                harvests =
                    listOf(
                        Harvest(
                            id = "har-1",
                            activityId = "act-har-1",
                            gardenId = "garden-1",
                            date = KnownDate(LocalDate.of(2026, 4, 1)),
                            quantity = 1.0,
                            unit = QuantityUnit.KILOGRAM,
                            createdAt = 1000L,
                            sizeCategory = HarvestSizeCategory.REGULAR,
                            plantInstanceId = "pi-1",
                            growingSpaceId = "space-1",
                            notes = null,
                        ),
                    ),
                harvestLosses =
                    listOf(
                        HarvestLoss(
                            id = "loss-1",
                            gardenId = "garden-1",
                            date = KnownDate(LocalDate.of(2026, 4, 15)),
                            quantity = 0.5,
                            unit = QuantityUnit.KILOGRAM,
                            createdAt = 1000L,
                            activityId = null,
                            cause = HarvestLossCause.PEST,
                            severity = HarvestLossSeverity.MODERATE,
                            plantInstanceId = "pi-1",
                            growingSpaceId = "space-1",
                            notes = "Aphids",
                        ),
                    ),
                problems =
                    listOf(
                        Problem(
                            id = "prob-active",
                            gardenId = "garden-1",
                            name = "Root rot pressure",
                            problemType = ProblemCategory.DISEASE,
                            status = ProblemStatus.ACTIVE,
                            createdAt = 1000L,
                            updatedAt = 1000L,
                            severity = ProblemSeverity.CRITICAL,
                            confidence = Confidence.HIGH,
                            recordStatus = RecordStatus.ACTIVE,
                            description = "Fungal buildup",
                            areaId = null,
                            growingSpaceId = "space-1",
                            plantInstanceId = null,
                            notes = null,
                            priority = ProblemPriority.URGENT,
                        ),
                    ),
                preferences = listOf(GardenPreference("garden-1", GardenPreferenceKey.LOW_MAINTENANCE_PREFERENCE, GardenPriority.HIGH)),
                latestRecommendationsByPlantId =
                    mapOf(
                        basil.id to
                            Recommendation(
                                id = "rec-1",
                                gardenId = "garden-1",
                                createdAt = decOld,
                                subjectType = RecommendationSubjectType.PLANT,
                                subjectId = basil.id,
                                recommendationType = ActivityType.PLANTING,
                                status = RecommendationStatus.POSSIBLE,
                                confidence = Confidence.MODERATE,
                                overallResult = "possible",
                                expiresAt = decOld + 30L * 86_400_000L,
                                context = "growing_space:space-1",
                                notes = null,
                            ),
                    ),
                latestDecisionsByPlantId =
                    mapOf(
                        basil.id to
                            UserDecision(
                                id = "dec-1",
                                gardenId = "garden-1",
                                decisionType = UserDecisionType.DEFERRED,
                                decidedAt = decOld,
                                createdAt = decOld,
                                recommendationId = "rec-1",
                                planId = null,
                                reason = "Wait for soil",
                                notes = null,
                            ),
                    ),
            )

        val bundle = PlantKnowledgeBundle(basil, temporalFacts = listOf(winterWindow))
        val eval = engine.evaluateSpace(context, listOf(bundle)).evaluations.single()
        assertEquals(PersonalHistoryEffectType.MIXED, eval.personalHistoryEffect)
        assertEquals(PreferenceEffectType.PENALISED_GARDEN_PRIORITY, eval.preferenceEffect)
        assertTrue(eval.evidenceRefs.any { it.sourceType == RecommendationEvidenceSourceType.PROBLEM && it.sourceId == "prob-active" })
        assertTrue(
            eval.evidenceRefs.any {
                it.sourceType == RecommendationEvidenceSourceType.HARVEST &&
                    it.role == RecommendationEvidenceRole.SUPPORTS
            },
        )
        assertTrue(
            eval.evidenceRefs.any {
                it.sourceType == RecommendationEvidenceSourceType.HARVEST &&
                    it.role == RecommendationEvidenceRole.CONTRADICTS
            },
        )
        assertEquals(RecommendationFactorResult.EXCELLENT, eval.factors.first { it.dimension == SuitabilityDimension.TIMING }.result)
        assertEquals(UserDecisionType.DEFERRED, eval.latestDecisionType)
        assertTrue(eval.latestDecisionExpired)
    }

    @Test
    fun unmitigated_poor_factor_with_unrelated_condition_yields_not_recommended() {
        val lateBean = samplePlant("plant_bean", "Late Bean")
        val autumnWindow =
            PlantTemporalFact(
                plantId = lateBean.id,
                factKind = PlantTemporalFactKind.SOWING_PERIOD,
                startMonth = 9,
                startDay = null,
                endMonth = 10,
                endDay = null,
                season = Season.AUTUMN,
                hemisphere = Hemisphere.NORTHERN,
                geographicScope = null,
                notes = null,
            )
        val unrelatedProblem =
            Problem(
                id = "prob-1",
                gardenId = "garden-1",
                name = "Slug check",
                problemType = ProblemCategory.PEST,
                status = ProblemStatus.ACTIVE,
                createdAt = 1000L,
                updatedAt = 1000L,
                severity = ProblemSeverity.MINOR,
                confidence = Confidence.MODERATE,
                recordStatus = RecordStatus.ACTIVE,
                description = null,
                areaId = null,
                growingSpaceId = "space-1",
                plantInstanceId = null,
                notes = null,
                priority = ProblemPriority.LOW,
            )
        val outOfSeasonContext =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.NORTHERN),
                space = sampleSpace(GrowingSpaceType.RAISED_BED),
                nowMillis = springMillis,
                problems = listOf(unrelatedProblem),
                measurements = listOf(sampleMeasurement("m1", MeasurementProperty.SUNLIGHT_HOURS, 7.0, QuantityUnit.HOUR)),
            )
        val outOfSeasonEval =
            engine
                .evaluateSpace(
                    outOfSeasonContext,
                    listOf(PlantKnowledgeBundle(lateBean, temporalFacts = listOf(autumnWindow))),
                ).evaluations
                .single()
        assertEquals(RecommendationFactorResult.POOR, outOfSeasonEval.factors.first { it.dimension == SuitabilityDimension.TIMING }.result)
        assertTrue(outOfSeasonEval.conditionsRequired.isNotEmpty())
        assertEquals(RecommendationStatus.NOT_RECOMMENDED, outOfSeasonEval.status)

        val winterFrostContext =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.NORTHERN),
                space = sampleSpace(GrowingSpaceType.RAISED_BED),
                nowMillis =
                    LocalDate
                        .of(2026, 1, 15)
                        .atStartOfDay(ZoneOffset.UTC)
                        .toInstant()
                        .toEpochMilli(),
                measurements = listOf(sampleMeasurement("m2", MeasurementProperty.SUNLIGHT_HOURS, 7.0, QuantityUnit.HOUR)),
            )
        val frostMitigatedEval =
            engine
                .evaluateSpace(
                    winterFrostContext,
                    listOf(PlantKnowledgeBundle(lateBean)),
                ).evaluations
                .single()
        val frostResult = frostMitigatedEval.factors.first { it.dimension == SuitabilityDimension.FROST }.result
        assertEquals(RecommendationFactorResult.POOR, frostResult)
        assertEquals(RecommendationStatus.CONDITIONAL, frostMitigatedEval.status)
    }

    @Test
    fun experimental_rules_toggle_controls_experiment_factor_visibility() {
        val tomato = samplePlant("plant_tomato", "Tomato", light = LightRequirement.FULL_SUN)
        val experiment =
            Experiment(
                id = "exp-1",
                gardenId = "garden-1",
                name = "Tomato Mulch Trial",
                question = "Does straw mulch help Tomato?",
                status = ExperimentStatus.COMPLETED,
                createdAt = 1000L,
                updatedAt = 2000L,
                hypothesis = "Mulch keeps soil moisture steady",
                startDate = KnownDate(LocalDate.of(2026, 3, 1)),
                endDate = KnownDate(LocalDate.of(2026, 5, 1)),
                notes = "Observed result: steady soil moisture.\nGarden conclusion: Tomato yielded strongly with straw mulch.",
            )
        val baseContext =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.NORTHERN),
                space = sampleSpace(GrowingSpaceType.RAISED_BED),
                nowMillis = springMillis,
                measurements = listOf(sampleMeasurement("m1", MeasurementProperty.SUNLIGHT_HOURS, 7.0, QuantityUnit.HOUR)),
                experiments = listOf(experiment),
                includeExperimentalRules = true,
            )
        val enabledEval = engine.evaluateSpace(baseContext, listOf(PlantKnowledgeBundle(tomato))).evaluations.single()
        val expFactor = enabledEval.factors.firstOrNull { it.ruleId == RecommendationRuleRegistry.RULE_EXPERIMENT_FINDING }
        assertNotNull(expFactor)
        assertEquals(RuleStatus.EXPERIMENTAL, expFactor?.ruleStatus)
        assertNotNull(enabledEval.experimentNotes)

        val disabledEval =
            engine
                .evaluateSpace(baseContext.copy(includeExperimentalRules = false), listOf(PlantKnowledgeBundle(tomato)))
                .evaluations
                .single()
        assertFalse(disabledEval.factors.any { it.ruleId == RecommendationRuleRegistry.RULE_EXPERIMENT_FINDING })
        assertNull(disabledEval.experimentNotes)
    }

    @Test
    fun positive_harvest_conflicting_with_poor_site_surfaces_conflict_and_lowers_confidence() {
        val pepper = samplePlant("plant_pepper", "Pepper", light = LightRequirement.FULL_SUN)
        val pastInstance = sampleInstance("inst-1", "plant_pepper", "space-1", PlantInstanceLifecycle.COMPLETED)
        val harvest =
            Harvest(
                id = "harv-1",
                activityId = "act-harv-1",
                gardenId = "garden-1",
                date = KnownDate(LocalDate.of(2026, 4, 20)),
                quantity = 2.0,
                unit = QuantityUnit.KILOGRAM,
                createdAt = 1000L,
                sizeCategory = HarvestSizeCategory.REGULAR,
                plantInstanceId = "inst-1",
                growingSpaceId = "space-1",
                notes = "Strong crop",
            )
        val conflictContext =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.NORTHERN),
                space = sampleSpace(GrowingSpaceType.RAISED_BED),
                nowMillis = springMillis,
                measurements =
                    listOf(
                        sampleMeasurement("m1", MeasurementProperty.SUNLIGHT_HOURS, 1.5, QuantityUnit.HOUR),
                        sampleMeasurement("m2", MeasurementProperty.PH, 6.5, QuantityUnit.PH),
                        sampleMeasurement("m3", MeasurementProperty.MOISTURE, 50.0, QuantityUnit.PERCENT),
                    ),
                plantInstances = listOf(pastInstance),
                harvests = listOf(harvest),
            )
        val eval = engine.evaluateSpace(conflictContext, listOf(PlantKnowledgeBundle(pepper))).evaluations.single()
        assertEquals(PersonalHistoryEffectType.POSITIVE_PAST_HARVEST, eval.personalHistoryEffect)
        assertTrue(eval.factors.any { it.dimension == SuitabilityDimension.LIGHT && it.result == RecommendationFactorResult.POOR })
        assertTrue(eval.conflictNotes.any { it.contains("conflict", ignoreCase = true) })
        assertTrue(eval.confidence == Confidence.MODERATE || eval.confidence == Confidence.LOW)
    }

    @Test
    fun negative_past_losses_conflicting_with_favourable_site_surfaces_conflict_note() {
        val basil = samplePlant("plant_basil", "Basil", light = LightRequirement.FULL_SUN)
        val pastInstance = sampleInstance("inst-loss", "plant_basil", "space-1", PlantInstanceLifecycle.FAILED)
        val loss =
            HarvestLoss(
                id = "loss-1",
                gardenId = "garden-1",
                date = KnownDate(LocalDate.of(2026, 4, 10)),
                quantity = 1.0,
                unit = QuantityUnit.KILOGRAM,
                createdAt = 1000L,
                activityId = null,
                cause = HarvestLossCause.DISEASE,
                severity = HarvestLossSeverity.MAJOR,
                plantInstanceId = "inst-loss",
                growingSpaceId = "space-1",
                notes = "Downy mildew",
            )
        val goodSiteContext =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.NORTHERN),
                space = sampleSpace(GrowingSpaceType.RAISED_BED),
                nowMillis = springMillis,
                measurements =
                    listOf(
                        sampleMeasurement("m1", MeasurementProperty.SUNLIGHT_HOURS, 7.5, QuantityUnit.HOUR),
                        sampleMeasurement("m2", MeasurementProperty.PH, 6.5, QuantityUnit.PH),
                        sampleMeasurement("m3", MeasurementProperty.MOISTURE, 55.0, QuantityUnit.PERCENT),
                    ),
                plantInstances = listOf(pastInstance),
                harvestLosses = listOf(loss),
            )
        val eval = engine.evaluateSpace(goodSiteContext, listOf(PlantKnowledgeBundle(basil))).evaluations.single()
        assertEquals(PersonalHistoryEffectType.NEGATIVE_PAST_LOSS_OR_FAILURE, eval.personalHistoryEffect)
        assertTrue(eval.conflictNotes.any { it.contains("Past harvest losses", ignoreCase = true) })
    }

    @Test
    fun dormant_active_instance_produces_dormancy_growth_stage_factor() {
        val blueberry = samplePlant("plant_blueberry", "Blueberry").copy(lifecycle = PlantLifecycle.PERENNIAL)
        val dormantInstance = sampleInstance("inst-dorm", "plant_blueberry", "space-1", PlantInstanceLifecycle.DORMANT)
        val context =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.NORTHERN),
                space = sampleSpace(GrowingSpaceType.RAISED_BED),
                nowMillis = springMillis,
                plantInstances = listOf(dormantInstance),
            )
        val eval = engine.evaluateSpace(context, listOf(PlantKnowledgeBundle(blueberry))).evaluations.single()
        assertEquals(GrowthStage.DORMANCY, eval.evaluatedGrowthStage)
        assertTrue(
            eval.factors.any {
                it.ruleId == RecommendationRuleRegistry.RULE_GROWTH_STAGE &&
                    it.result == RecommendationFactorResult.GOOD
            },
        )
    }

    @Test
    fun fruiting_instance_with_dry_soil_and_stage_problem_link_emits_growth_stage_risks() {
        val tomato = samplePlant("plant_tomato", "Tomato")
        val fruitingInstance =
            sampleInstance("inst-fruit", "plant_tomato", "space-1", PlantInstanceLifecycle.PLANTED)
                .copy(plantedDate = KnownDate(LocalDate.of(2026, 2, 15)))
        val dtmFact =
            PlantNumericFact(
                plantId = "plant_tomato",
                factKind = PlantNumericFactKind.DAYS_TO_MATURITY,
                minValue = 70.0,
                maxValue = 80.0,
                typicalValue = 75.0,
                unit = QuantityUnit.DAY,
                notes = null,
            )
        val fruitingProblem =
            PlantProblemRelationship(
                plantId = "plant_tomato",
                problemId = "blossom_end_rot",
                relationshipType = PlantProblemRelationshipType.SUSCEPTIBLE_TO,
                cultivarId = null,
                responseCharacteristic = null,
                growthStage = GrowthStage.HARVESTABLE,
                severity = ProblemSeverity.MODERATE,
                reason = "Calcium uptake disruption during dry-wet swings",
                sourceId = null,
                confidence = Confidence.HIGH,
                notes = "Irregular moisture during harvest triggers blossom end rot.",
            )
        val dryContext =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.NORTHERN),
                space = sampleSpace(GrowingSpaceType.RAISED_BED),
                nowMillis = springMillis,
                measurements = listOf(sampleMeasurement("m-dry", MeasurementProperty.MOISTURE, 22.0, QuantityUnit.PERCENT)),
                plantInstances = listOf(fruitingInstance),
            )
        val eval =
            engine
                .evaluateSpace(
                    dryContext,
                    listOf(PlantKnowledgeBundle(tomato, numericFacts = listOf(dtmFact), problemRelationships = listOf(fruitingProblem))),
                ).evaluations
                .single()
        assertEquals(GrowthStage.HARVESTABLE, eval.evaluatedGrowthStage)
        assertTrue(
            eval.factors.any {
                it.ruleId == RecommendationRuleRegistry.RULE_GROWTH_STAGE &&
                    it.shortSummary.contains("Stage susceptibility", ignoreCase = true)
            },
        )
    }

    @Test
    fun active_instance_without_planted_date_under_frost_emits_unknown_growth_stage_hint() {
        val bean = samplePlant("plant_bean", "Bean")
        val undatedInstance =
            sampleInstance("inst-undated", "plant_bean", "space-1", PlantInstanceLifecycle.PLANTED)
                .copy(plantedDate = null)
        val frostContext =
            GardenContextInput(
                garden = sampleGarden(Hemisphere.NORTHERN),
                space = sampleSpace(GrowingSpaceType.RAISED_BED),
                nowMillis =
                    LocalDate
                        .of(2026, 1, 15)
                        .atStartOfDay(ZoneOffset.UTC)
                        .toInstant()
                        .toEpochMilli(),
                plantInstances = listOf(undatedInstance),
            )
        val eval = engine.evaluateSpace(frostContext, listOf(PlantKnowledgeBundle(bean))).evaluations.single()
        assertEquals(GrowthStage.UNKNOWN, eval.evaluatedGrowthStage)
        assertTrue(
            eval.factors.any {
                it.ruleId == RecommendationRuleRegistry.RULE_GROWTH_STAGE &&
                    it.result == RecommendationFactorResult.UNKNOWN &&
                    it.missingInfoHint != null
            },
        )
    }

    private fun sampleGarden(hemisphere: Hemisphere): Garden =
        Garden(
            id = "garden-1",
            name = "Home Garden",
            description = null,
            countryCode = "NL",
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

    private fun sampleSpace(type: GrowingSpaceType): GrowingSpace =
        GrowingSpace(
            id = "space-1",
            gardenId = "garden-1",
            name = "Bed 1",
            spaceType = type,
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

    private fun samplePlant(
        id: String,
        name: String,
        family: String? = null,
        light: LightRequirement? = LightRequirement.FULL_SUN,
        containerSuitable: Boolean? = true,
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
            containerSuitable = containerSuitable,
            fertilityRequirement = FertilityRequirement.MODERATE,
            toxicity = Toxicity.NON_TOXIC,
        )
}
