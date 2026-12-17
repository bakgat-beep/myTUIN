package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.ExperimentLink
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.PlanTarget
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.recommendation.Recommendation
import com.mytuin.gardenplanner.domain.recommendations.SoilProfileEstimator
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentLinkType
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemPriority
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationSubjectType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class MapThematicOverlayEvaluatorTest {
    private val estimator = SoilProfileEstimator()
    private val nowMillis = Instant.parse("2026-06-15T12:00:00Z").toEpochMilli()
    private val oneYearMs = 365L * 24L * 60L * 60L * 1000L

    private fun space(id: String = "gs_1") =
        GrowingSpace(
            id = id,
            gardenId = "g_1",
            name = "Bed $id",
            spaceType = GrowingSpaceType.RAISED_BED,
            status = RecordStatus.ACTIVE,
            geometry = null,
            lengthMetres = null,
            widthMetres = null,
            heightMetres = null,
            diameterMetres = null,
            areaSquareMetres = null,
            volumeCubicMetres = null,
            description = null,
            areaId = null,
            notes = null,
            createdAt = 1L,
            updatedAt = 1L,
        )

    private fun baseContext(
        measurements: List<Measurement> = emptyList(),
        activities: List<Activity> = emptyList(),
        activeInstances: List<PlantInstance> = emptyList(),
        plantMap: Map<String, Plant> = emptyMap(),
        problems: List<Problem> = emptyList(),
        experiments: List<Experiment> = emptyList(),
        experimentLinks: List<ExperimentLink> = emptyList(),
        planTargets: List<PlanTarget> = emptyList(),
        recommendations: List<Recommendation> = emptyList(),
        suitabilityBySpaceId: Map<String, RecommendationStatus> = emptyMap(),
    ) = MapOverlayContext(
        hemisphere = Hemisphere.SOUTHERN,
        nowMillis = nowMillis,
        measurements = measurements,
        observations = emptyList(),
        soilRecords = emptyList(),
        activities = activities,
        activeInstances = activeInstances,
        plantMap = plantMap,
        problems = problems,
        experiments = experiments,
        experimentLinks = experimentLinks,
        zoneId = ZoneOffset.UTC,
        planTargets = planTargets,
        recommendations = recommendations,
        suitabilityBySpaceId = suitabilityBySpaceId,
    )

    private fun phMeasurement(
        value: Double,
        spaceId: String = "gs_1",
    ) = Measurement(
        id = "m_$value",
        gardenId = "g_1",
        property = MeasurementProperty.PH,
        value = value,
        unit = QuantityUnit.PH,
        measuredAt = KnownDate(LocalDate.of(2026, 6, 1)),
        confidence = Confidence.HIGH,
        createdAt = nowMillis - 1000L,
        areaId = null,
        growingSpaceId = spaceId,
        spatialObjectId = null,
        plantInstanceId = null,
        sourceId = null,
        notes = null,
    )

    private fun plant(
        id: String,
        name: String,
        family: String,
    ) = Plant(
        id = id,
        canonicalName = name,
        scientificName = null,
        genus = null,
        species = null,
        family = family,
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
    )

    private fun instance(
        id: String,
        plantId: String,
        lifecycle: PlantInstanceLifecycle,
        updatedAt: Long,
        spaceId: String = "gs_1",
    ) = PlantInstance(
        id = id,
        gardenId = "g_1",
        plantId = plantId,
        status = RecordStatus.ACTIVE,
        cultivarId = null,
        growingSpaceId = spaceId,
        spatialObjectId = null,
        name = null,
        quantity = 1,
        plannedDate = null,
        plantedDate = null,
        expectedEndDate = null,
        removedDate = null,
        plantingStock = null,
        lifecycle = lifecycle,
        geometry = null,
        notes = null,
        createdAt = 1L,
        updatedAt = updatedAt,
    )

    private fun problem(
        id: String,
        severity: ProblemSeverity,
        spaceId: String = "gs_1",
    ) = Problem(
        id = id,
        gardenId = "g_1",
        name = "Issue $id",
        problemType = ProblemCategory.PEST,
        status = ProblemStatus.CONFIRMED,
        createdAt = 1L,
        updatedAt = 1L,
        severity = severity,
        confidence = Confidence.HIGH,
        recordStatus = RecordStatus.ACTIVE,
        description = null,
        areaId = null,
        growingSpaceId = spaceId,
        plantInstanceId = null,
        notes = null,
        priority = ProblemPriority.MODERATE,
    )

    private fun experiment(
        id: String,
        status: ExperimentStatus,
    ) = Experiment(
        id = id,
        gardenId = "g_1",
        name = "Exp $id",
        question = "Q?",
        status = status,
        createdAt = 1L,
        updatedAt = 1L,
        hypothesis = null,
        startDate = null,
        endDate = null,
        notes = null,
    )

    @Test
    fun `soil overlay uses alert style for extreme measured pH and good style for optimal pH`() {
        val bed = space()
        val acidic =
            MapThematicOverlayEvaluator.evaluateSpace(
                MapThematicOverlay.SOIL,
                bed,
                baseContext(measurements = listOf(phMeasurement(4.6))),
                estimator,
            )
        val alkaline =
            MapThematicOverlayEvaluator.evaluateSpace(
                MapThematicOverlay.SOIL,
                bed,
                baseContext(measurements = listOf(phMeasurement(8.4))),
                estimator,
            )
        val optimal =
            MapThematicOverlayEvaluator.evaluateSpace(
                MapThematicOverlay.SOIL,
                bed,
                baseContext(measurements = listOf(phMeasurement(6.5))),
                estimator,
            )

        assertEquals(MapShapeStyle.overlayAlertStyle, acidic?.style)
        assertEquals("pH 4.6", acidic?.badge)
        assertEquals(MapShapeStyle.overlayAlertStyle, alkaline?.style)
        assertEquals("pH 8.4", alkaline?.badge)
        assertEquals(MapShapeStyle.overlayGoodStyle, optimal?.style)
        assertEquals("pH 6.5", optimal?.badge)
    }

    @Test
    fun `problems overlay keeps multiple minor issues moderate and major or critical alert`() {
        val bed = space()
        val minorOnly =
            MapThematicOverlayEvaluator.evaluateSpace(
                MapThematicOverlay.PROBLEMS,
                bed,
                baseContext(
                    problems =
                        listOf(
                            problem("p1", ProblemSeverity.MINOR),
                            problem("p2", ProblemSeverity.MINOR),
                        ),
                ),
                estimator,
            )
        val withMajor =
            MapThematicOverlayEvaluator.evaluateSpace(
                MapThematicOverlay.PROBLEMS,
                bed,
                baseContext(problems = listOf(problem("p1", ProblemSeverity.MAJOR))),
                estimator,
            )
        val withCritical =
            MapThematicOverlayEvaluator.evaluateSpace(
                MapThematicOverlay.PROBLEMS,
                bed,
                baseContext(problems = listOf(problem("p1", ProblemSeverity.CRITICAL))),
                estimator,
            )

        assertEquals(MapShapeStyle.overlayModerateStyle, minorOnly?.style)
        assertEquals("2 issues", minorOnly?.badge)
        assertEquals(MapShapeStyle.overlayAlertStyle, withMajor?.style)
        assertEquals(MapShapeStyle.overlayAlertStyle, withCritical?.style)
    }

    @Test
    fun `rotation overlay ignores past crops older than three years and counts multiple repeats`() {
        val bed = space()
        val plants =
            mapOf(
                "p_tom" to plant("p_tom", "Tomato", "Solanaceae"),
                "p_bean" to plant("p_bean", "Bean", "Fabaceae"),
            )
        val oldPastOnly =
            baseContext(
                activeInstances =
                    listOf(
                        instance("curr", "p_tom", PlantInstanceLifecycle.PLANTED, updatedAt = nowMillis),
                        instance("old", "p_tom", PlantInstanceLifecycle.HARVESTED, updatedAt = nowMillis - (4L * oneYearMs)),
                    ),
                plantMap = plants,
            )
        val multiRepeat =
            baseContext(
                activeInstances =
                    listOf(
                        instance("curr1", "p_tom", PlantInstanceLifecycle.PLANTED, updatedAt = nowMillis),
                        instance("curr2", "p_bean", PlantInstanceLifecycle.PLANTED, updatedAt = nowMillis),
                        instance("past1", "p_tom", PlantInstanceLifecycle.HARVESTED, updatedAt = nowMillis - oneYearMs),
                        instance("past2", "p_bean", PlantInstanceLifecycle.REMOVED, updatedAt = nowMillis - oneYearMs),
                    ),
                plantMap = plants,
            )

        val cleanResult = MapThematicOverlayEvaluator.evaluateSpace(MapThematicOverlay.ROTATION, bed, oldPastOnly, estimator)
        val repeatResult = MapThematicOverlayEvaluator.evaluateSpace(MapThematicOverlay.ROTATION, bed, multiRepeat, estimator)

        assertEquals(MapShapeStyle.overlayGoodStyle, cleanResult?.style)
        assertEquals("Solanaceae", cleanResult?.badge)
        assertEquals(MapShapeStyle.overlayAlertStyle, repeatResult?.style)
        assertEquals("2 repeats", repeatResult?.badge)
    }

    @Test
    fun `experiments overlay excludes cancelled and abandoned experiments and evaluateSpaces matches evaluateSpace`() {
        val bed1 = space("gs_1")
        val bed2 = space("gs_2")
        val activity1 =
            Activity(
                id = "a1",
                gardenId = "g_1",
                activityType = ActivityType.WATERING,
                occurredAt = nowMillis - 1000L,
                createdAt = nowMillis - 1000L,
                areaId = null,
                growingSpaceId = "gs_1",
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
        val activity2 = activity1.copy(id = "a2", growingSpaceId = "gs_2")
        val ctx =
            baseContext(
                activities = listOf(activity1, activity2),
                experiments =
                    listOf(
                        experiment("e_cancelled", ExperimentStatus.CANCELLED),
                        experiment("e_abandoned", ExperimentStatus.ABANDONED),
                        experiment("e_active", ExperimentStatus.ACTIVE),
                    ),
                experimentLinks =
                    listOf(
                        ExperimentLink("e_cancelled", ExperimentLinkType.ACTIVITY, "a1", null),
                        ExperimentLink("e_abandoned", ExperimentLinkType.ACTIVITY, "a1", null),
                        ExperimentLink("e_active", ExperimentLinkType.ACTIVITY, "a2", null),
                    ),
            )

        val batch = MapThematicOverlayEvaluator.evaluateSpaces(MapThematicOverlay.EXPERIMENTS, listOf(bed1, bed2), ctx, estimator)
        assertEquals(MapThematicOverlayEvaluator.evaluateSpace(MapThematicOverlay.EXPERIMENTS, bed1, ctx, estimator), batch["gs_1"])
        assertEquals(MapThematicOverlayEvaluator.evaluateSpace(MapThematicOverlay.EXPERIMENTS, bed2, ctx, estimator), batch["gs_2"])
        assertEquals(MapShapeStyle.overlayUnknownStyle, batch["gs_1"]?.style)
        assertNull(batch["gs_1"]?.badge)
        assertEquals(MapShapeStyle.overlayGoodStyle, batch["gs_2"]?.style)
        assertEquals("1 exp", batch["gs_2"]?.badge)
    }

    @Test
    fun `experiments overlay resolves PLAN and RECOMMENDATION links to growing spaces`() {
        val bed1 = space("gs_1").copy(areaId = "area_1")
        val bed2 = space("gs_2")
        val bed3 = space("gs_3")
        val plantInBed3 = instance("pi_3", "p_tom", PlantInstanceLifecycle.PLANTED, updatedAt = 1L, spaceId = "gs_3")
        val ctx =
            baseContext(
                activeInstances = listOf(plantInBed3),
                experiments =
                    listOf(
                        experiment("exp_plan_area", ExperimentStatus.ACTIVE),
                        experiment("exp_plan_inst", ExperimentStatus.COMPLETED),
                        experiment("exp_rec_ctx", ExperimentStatus.ACTIVE),
                        experiment("exp_rec_direct", ExperimentStatus.ACTIVE),
                    ),
                experimentLinks =
                    listOf(
                        ExperimentLink("exp_plan_area", ExperimentLinkType.PLAN, "plan_1", null),
                        ExperimentLink("exp_plan_inst", ExperimentLinkType.PLAN, "plan_2", null),
                        ExperimentLink("exp_rec_ctx", ExperimentLinkType.RECOMMENDATION, "rec_1", null),
                        ExperimentLink("exp_rec_direct", ExperimentLinkType.RECOMMENDATION, "rec_2", null),
                    ),
                planTargets =
                    listOf(
                        PlanTarget("plan_1", PlanTargetType.AREA, "area_1", null, null),
                        PlanTarget("plan_2", PlanTargetType.PLANT_INSTANCE, "pi_3", null, null),
                    ),
                recommendations =
                    listOf(
                        Recommendation(
                            id = "rec_1",
                            gardenId = "g_1",
                            createdAt = nowMillis,
                            subjectType = RecommendationSubjectType.PLANT,
                            subjectId = "p_tom",
                            recommendationType = ActivityType.PLANTING,
                            status = RecommendationStatus.RECOMMENDED,
                            confidence = Confidence.HIGH,
                            overallResult = "Good",
                            expiresAt = null,
                            context = "growing_space:gs_2",
                            notes = null,
                        ),
                        Recommendation(
                            id = "rec_2",
                            gardenId = "g_1",
                            createdAt = nowMillis,
                            subjectType = RecommendationSubjectType.GROWING_SPACE,
                            subjectId = "gs_1",
                            recommendationType = ActivityType.SOIL_WORK,
                            status = RecommendationStatus.POSSIBLE,
                            confidence = Confidence.MODERATE,
                            overallResult = "Ok",
                            expiresAt = null,
                            context = null,
                            notes = null,
                        ),
                    ),
            )

        val visuals = MapThematicOverlayEvaluator.evaluateSpaces(MapThematicOverlay.EXPERIMENTS, listOf(bed1, bed2, bed3), ctx, estimator)
        assertEquals("2 exp", visuals["gs_1"]?.badge)
        assertEquals("1 exp", visuals["gs_2"]?.badge)
        assertEquals(MapShapeStyle.overlayModerateStyle, visuals["gs_3"]?.style)
        assertEquals("1 exp", visuals["gs_3"]?.badge)
    }

    @Test
    fun `suitability overlay distinguishes recommended vs possible and insufficient vs expired vs null`() {
        val spaces = listOf(space("s_rec"), space("s_pos"), space("s_ins"), space("s_exp"), space("s_null"))
        val ctx =
            baseContext(
                suitabilityBySpaceId =
                    mapOf(
                        "s_rec" to RecommendationStatus.RECOMMENDED,
                        "s_pos" to RecommendationStatus.POSSIBLE,
                        "s_ins" to RecommendationStatus.INSUFFICIENT_INFORMATION,
                        "s_exp" to RecommendationStatus.EXPIRED,
                    ),
            )

        val visuals = MapThematicOverlayEvaluator.evaluateSpaces(MapThematicOverlay.SUITABILITY, spaces, ctx, estimator)
        assertEquals(MapShapeStyle.overlayGoodStyle, visuals["s_rec"]?.style)
        assertEquals("Best", visuals["s_rec"]?.badge)
        assertEquals(MapShapeStyle.overlayPossibleStyle, visuals["s_pos"]?.style)
        assertEquals("Good", visuals["s_pos"]?.badge)
        assertEquals(MapShapeStyle.overlayUnknownStyle, visuals["s_ins"]?.style)
        assertEquals("Low data", visuals["s_ins"]?.badge)
        assertEquals(MapShapeStyle.overlayExpiredStyle, visuals["s_exp"]?.style)
        assertEquals("Expired", visuals["s_exp"]?.badge)
        assertEquals(MapShapeStyle.overlayUnknownStyle, visuals["s_null"]?.style)
        assertNull(visuals["s_null"]?.badge)
        assertEquals(7, MapThematicOverlayEvaluator.legendFor(MapThematicOverlay.SUITABILITY).size)
    }
}
