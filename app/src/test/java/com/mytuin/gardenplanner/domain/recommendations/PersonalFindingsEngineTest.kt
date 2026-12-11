package com.mytuin.gardenplanner.domain.recommendations

import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.ExperimentLink
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.HarvestLoss
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.recommendation.Recommendation
import com.mytuin.gardenplanner.domain.model.recommendation.UserDecision
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentLinkType
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossCause
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossSeverity
import com.mytuin.gardenplanner.domain.vocabulary.HarvestSizeCategory
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationSubjectType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.UserDecisionType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonalFindingsEngineTest {
    @Test
    fun empty_garden_emits_no_findings_and_never_invents_patterns() {
        val findings =
            PersonalFindingsEngine.derive(
                PersonalFindingsInput(
                    gardenId = "g_1",
                    gardenName = "Empty Plot",
                    zoneId = ZoneOffset.UTC,
                ),
            )
        assertTrue(findings.isEmpty())
    }

    @Test
    fun derives_crop_yield_success_crop_struggle_and_mixed_findings_backed_by_records() {
        val tomato = samplePlant("p_tomato", "Tomato")
        val basil = samplePlant("p_basil", "Basil")
        val kale = samplePlant("p_kale", "Kale")
        val bed = sampleSpace("s_1", "North Bed")
        val instTomato = sampleInstance("pi_tom", "p_tomato", "s_1", "Roma", PlantInstanceLifecycle.HARVESTED)
        val instBasil = sampleInstance("pi_basil", "p_basil", "s_1", "Sweet", PlantInstanceLifecycle.FAILED)
        val instKale = sampleInstance("pi_kale", "p_kale", "s_1", "Lacinato", PlantInstanceLifecycle.PLANTED)

        val findings =
            PersonalFindingsEngine.derive(
                PersonalFindingsInput(
                    gardenId = "g_1",
                    gardenName = "Plot",
                    zoneId = ZoneOffset.UTC,
                    unitSystem = UnitSystem.METRIC,
                    spaces = listOf(bed),
                    plants = listOf(tomato, basil, kale),
                    plantInstances = listOf(instTomato, instBasil, instKale),
                    harvests =
                        listOf(
                            Harvest(
                                "h_1",
                                "a_1",
                                "g_1",
                                KnownDate(LocalDate.of(2026, 2, 1)),
                                2.5,
                                QuantityUnit.KILOGRAM,
                                100L,
                                HarvestSizeCategory.LARGE,
                                "pi_tom",
                                "s_1",
                                null,
                            ),
                            Harvest(
                                "h_2",
                                "a_2",
                                "g_1",
                                KnownDate(LocalDate.of(2026, 2, 8)),
                                1.5,
                                QuantityUnit.KILOGRAM,
                                200L,
                                HarvestSizeCategory.REGULAR,
                                "pi_tom",
                                "s_1",
                                null,
                            ),
                            Harvest(
                                "h_3",
                                "a_3",
                                "g_1",
                                KnownDate(LocalDate.of(2026, 2, 5)),
                                0.8,
                                QuantityUnit.KILOGRAM,
                                150L,
                                null,
                                "pi_kale",
                                "s_1",
                                null,
                            ),
                        ),
                    harvestLosses =
                        listOf(
                            HarvestLoss(
                                "l_1",
                                "g_1",
                                KnownDate(LocalDate.of(2026, 2, 3)),
                                0.5,
                                QuantityUnit.KILOGRAM,
                                120L,
                                null,
                                HarvestLossCause.PEST,
                                HarvestLossSeverity.MODERATE,
                                "pi_basil",
                                "s_1",
                                null,
                            ),
                            HarvestLoss(
                                "l_2",
                                "g_1",
                                KnownDate(LocalDate.of(2026, 2, 6)),
                                0.2,
                                QuantityUnit.KILOGRAM,
                                160L,
                                null,
                                HarvestLossCause.DISEASE,
                                HarvestLossSeverity.MINOR,
                                "pi_kale",
                                "s_1",
                                null,
                            ),
                        ),
                ),
            )

        assertTrue(findings.all { it.supportingRecords.isNotEmpty() })

        val tomatoFinding = findings.single { it.subjectId == "p_tomato" }
        assertEquals(PersonalFindingCategory.YIELD_SUCCESS, tomatoFinding.category)
        assertEquals(Confidence.HIGH, tomatoFinding.confidence)
        assertEquals(2, tomatoFinding.supportingRecords.size)
        assertTrue(tomatoFinding.detailSummary?.contains("4") == true)

        val basilFinding = findings.single { it.subjectId == "p_basil" }
        assertEquals(PersonalFindingCategory.CROP_STRUGGLE, basilFinding.category)
        assertTrue(basilFinding.statement.contains("pest"))
        assertEquals(Confidence.HIGH, basilFinding.confidence)

        val kaleFinding = findings.single { it.subjectId == "p_kale" }
        assertEquals(PersonalFindingCategory.CROP_STRUGGLE, kaleFinding.category)
        assertTrue(kaleFinding.statement.contains("Mixed results"))
    }

    @Test
    fun derives_soil_ph_trends_and_space_problem_patterns() {
        val bedAcidic = sampleSpace("s_acid", "Blueberry Bed")
        val bedAlkaline = sampleSpace("s_alk", "Chalk Bed")
        val findings =
            PersonalFindingsEngine.derive(
                PersonalFindingsInput(
                    gardenId = "g_1",
                    gardenName = "Plot",
                    zoneId = ZoneOffset.UTC,
                    spaces = listOf(bedAcidic, bedAlkaline),
                    measurements =
                        listOf(
                            phMeasurement("m_1", "s_acid", 5.2, LocalDate.of(2026, 1, 5)),
                            phMeasurement("m_2", "s_acid", 5.4, LocalDate.of(2026, 2, 5)),
                            phMeasurement("m_3", "s_acid", 5.5, LocalDate.of(2026, 3, 5)),
                            phMeasurement("m_4", "s_alk", 7.6, LocalDate.of(2026, 1, 10)),
                            phMeasurement("m_5", "s_alk", 7.8, LocalDate.of(2026, 2, 10)),
                        ),
                    problems =
                        listOf(
                            Problem(
                                "prob_1",
                                "g_1",
                                "Powdery mildew",
                                ProblemCategory.DISEASE,
                                ProblemStatus.ACTIVE,
                                100L,
                                1000L,
                                ProblemSeverity.MAJOR,
                                Confidence.HIGH,
                                RecordStatus.ACTIVE,
                                null,
                                null,
                                "s_alk",
                                null,
                                null,
                                null,
                            ),
                            Problem(
                                "prob_2",
                                "g_1",
                                "Late blight",
                                ProblemCategory.DISEASE,
                                ProblemStatus.RECURRING,
                                200L,
                                2000L,
                                ProblemSeverity.CRITICAL,
                                Confidence.HIGH,
                                RecordStatus.ACTIVE,
                                null,
                                null,
                                "s_alk",
                                null,
                                null,
                                null,
                            ),
                        ),
                ),
            )

        val acidFinding = findings.single { it.id == "finding_soil_ph_s_acid" }
        assertEquals(PersonalFindingCategory.SOIL_TREND, acidFinding.category)
        assertEquals(Confidence.HIGH, acidFinding.confidence)
        assertTrue(acidFinding.statement.contains("acidic"))

        val alkFinding = findings.single { it.id == "finding_soil_ph_s_alk" }
        assertTrue(alkFinding.statement.contains("alkaline"))

        val problemFinding = findings.single { it.id == "finding_space_problem_s_alk" }
        assertEquals(PersonalFindingCategory.SPACE_PATTERN, problemFinding.category)
        assertTrue(problemFinding.statement.contains("2 recorded disease issues"))
        assertEquals(2, problemFinding.supportingRecords.size)
        assertEquals(RecommendationEvidenceSourceType.PROBLEM, problemFinding.supportingRecords.first().sourceType)
    }

    @Test
    fun derives_experiment_conclusions_with_links_and_decision_override_patterns() {
        val bed = sampleSpace("s_1", "Tunnel Bed")
        val tomato = samplePlant("p_tomato", "Tomato")
        val exp =
            Experiment(
                id = "exp_1",
                gardenId = "g_1",
                name = "Black Plastic vs Straw",
                question = "Which warms soil faster?",
                status = ExperimentStatus.COMPLETED,
                createdAt = 100L,
                updatedAt = 5_000L,
                hypothesis = "Black plastic warms sooner",
                startDate = KnownDate(LocalDate.of(2026, 1, 1)),
                endDate = KnownDate(LocalDate.of(2026, 2, 1)),
                notes = "Baseline.\nObserved result: 2C warmer top 5cm\nGarden conclusion: Black plastic accelerated root establishment.",
            )
        val rec =
            Recommendation(
                id = "rec_1",
                gardenId = "g_1",
                createdAt = 2_000L,
                subjectType = RecommendationSubjectType.PLANT,
                subjectId = "p_tomato",
                recommendationType = ActivityType.PLANTING,
                status = RecommendationStatus.NOT_RECOMMENDED,
                confidence = Confidence.HIGH,
                overallResult = "Too cold",
                expiresAt = null,
                context = "growing_space:s_1",
                notes = null,
            )
        val plan =
            Plan(
                id = "plan_1",
                gardenId = "g_1",
                planType = ActivityType.PLANTING,
                status = PlanningStatus.PLANNED,
                recordStatus = RecordStatus.ACTIVE,
                createdAt = 3_000L,
                updatedAt = 3_000L,
                plannedStart = KnownDate(LocalDate.of(2026, 3, 1)),
                plannedEnd = null,
                quantity = null,
                unit = null,
                priority = PlanningPriority.NORMAL,
                recurrence = null,
                notes = null,
            )
        val decision =
            UserDecision(
                id = "dec_1",
                gardenId = "g_1",
                decisionType = UserDecisionType.OVERRIDDEN,
                decidedAt = 3_500L,
                createdAt = 3_500L,
                recommendationId = "rec_1",
                planId = "plan_1",
                reason = "Black mulch warmed bed ahead of season",
                notes = null,
            )

        val findings =
            PersonalFindingsEngine.derive(
                PersonalFindingsInput(
                    gardenId = "g_1",
                    gardenName = "Plot",
                    zoneId = ZoneOffset.UTC,
                    spaces = listOf(bed),
                    plants = listOf(tomato),
                    experiments = listOf(exp),
                    experimentLinks =
                        mapOf(
                            "exp_1" to
                                listOf(
                                    ExperimentLink("exp_1", ExperimentLinkType.MEASUREMENT, "m_temp", "Temp probe"),
                                    ExperimentLink("exp_1", ExperimentLinkType.PLAN, "plan_1", "Planting plan"),
                                ),
                        ),
                    recommendations = listOf(rec),
                    userDecisions = listOf(decision),
                    plans = listOf(plan),
                ),
            )

        val expFinding = findings.single { it.category == PersonalFindingCategory.EXPERIMENT_CONCLUSION }
        assertEquals("Black plastic accelerated root establishment.", expFinding.statement)
        assertEquals("2C warmer top 5cm", expFinding.detailSummary)
        assertEquals(Confidence.HIGH, expFinding.confidence)
        assertEquals(3, expFinding.supportingRecords.size)
        assertEquals("plan_1", expFinding.supportingRecords.last().planId)

        val decFinding = findings.single { it.category == PersonalFindingCategory.DECISION_PATTERN }
        assertTrue(decFinding.statement.contains("Black mulch warmed bed ahead of season"))
        assertEquals("Spaces: Tunnel Bed", decFinding.detailSummary)
        assertEquals("plan_1", decFinding.supportingRecords.single().planId)
        assertEquals("s_1", PersonalFindingsEngine.parseSpaceIdFromContext("growing_space:s_1"))
        assertNull(PersonalFindingsEngine.parseSpaceIdFromContext("garden:g_1"))
    }

    private fun phMeasurement(
        id: String,
        spaceId: String,
        value: Double,
        date: LocalDate,
    ) = Measurement(
        id = id,
        gardenId = "g_1",
        property = MeasurementProperty.PH,
        value = value,
        unit = QuantityUnit.PH,
        measuredAt = KnownDate(date),
        confidence = Confidence.HIGH,
        createdAt = Instant.now().toEpochMilli(),
        areaId = null,
        growingSpaceId = spaceId,
        spatialObjectId = null,
        plantInstanceId = null,
        sourceId = null,
        notes = null,
    )

    private fun sampleSpace(
        id: String,
        name: String,
    ) = GrowingSpace(
        id = id,
        gardenId = "g_1",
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
        createdAt = 1L,
        updatedAt = 1L,
    )

    private fun sampleInstance(
        id: String,
        plantId: String,
        spaceId: String,
        name: String,
        lifecycle: PlantInstanceLifecycle,
    ) = PlantInstance(
        id = id,
        gardenId = "g_1",
        plantId = plantId,
        status = RecordStatus.ACTIVE,
        cultivarId = null,
        growingSpaceId = spaceId,
        spatialObjectId = null,
        name = name,
        quantity = 4,
        plannedDate = null,
        plantedDate = KnownDate(LocalDate.of(2026, 1, 1)),
        expectedEndDate = null,
        removedDate = null,
        plantingStock = null,
        lifecycle = lifecycle,
        geometry = null,
        notes = null,
        createdAt = 10L,
        updatedAt = 200L,
    )

    private fun samplePlant(
        id: String,
        name: String,
    ) = Plant(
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
        containerSuitable = true,
        fertilityRequirement = null,
        toxicity = null,
        dataOrigin = DataOrigin.BUILT_IN,
    )
}
