package com.mytuin.gardenplanner.domain.usecases

import com.mytuin.gardenplanner.domain.error.ValidationError
import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.HarvestLoss
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.NewActivity
import com.mytuin.gardenplanner.domain.model.garden.NewHarvest
import com.mytuin.gardenplanner.domain.model.garden.NewHarvestLoss
import com.mytuin.gardenplanner.domain.model.garden.NewMeasurement
import com.mytuin.gardenplanner.domain.model.garden.NewPlan
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.usecases.activity.CreateActivity
import com.mytuin.gardenplanner.domain.usecases.activity.UpdateActivity
import com.mytuin.gardenplanner.domain.usecases.activity.UpdateActivityInput
import com.mytuin.gardenplanner.domain.usecases.harvest.CreateHarvest
import com.mytuin.gardenplanner.domain.usecases.harvest.CreateHarvestLoss
import com.mytuin.gardenplanner.domain.usecases.harvest.UpdateHarvest
import com.mytuin.gardenplanner.domain.usecases.harvest.UpdateHarvestInput
import com.mytuin.gardenplanner.domain.usecases.harvest.UpdateHarvestLoss
import com.mytuin.gardenplanner.domain.usecases.harvest.UpdateHarvestLossInput
import com.mytuin.gardenplanner.domain.usecases.measurement.CreateMeasurement
import com.mytuin.gardenplanner.domain.usecases.measurement.UpdateMeasurement
import com.mytuin.gardenplanner.domain.usecases.measurement.UpdateMeasurementInput
import com.mytuin.gardenplanner.domain.usecases.observation.UpdateObservation
import com.mytuin.gardenplanner.domain.usecases.observation.UpdateObservationInput
import com.mytuin.gardenplanner.domain.usecases.plan.CreatePlan
import com.mytuin.gardenplanner.domain.usecases.plan.UpdatePlan
import com.mytuin.gardenplanner.domain.usecases.plan.UpdatePlanInput
import com.mytuin.gardenplanner.domain.usecases.problem.UpdateProblem
import com.mytuin.gardenplanner.domain.usecases.problem.UpdateProblemInput
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossCause
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossSeverity
import com.mytuin.gardenplanner.domain.vocabulary.HarvestSizeCategory
import com.mytuin.gardenplanner.domain.vocabulary.InterventionType
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.PlanRecurrence
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.PreservationMethod
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemPriority
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.WateringMethod
import com.mytuin.gardenplanner.testdoubles.FakeActivityRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeHarvestLossRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestRepository
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import com.mytuin.gardenplanner.testdoubles.FakeMeasurementRepository
import com.mytuin.gardenplanner.testdoubles.FakeObservationRepository
import com.mytuin.gardenplanner.testdoubles.FakePlanRepository
import com.mytuin.gardenplanner.testdoubles.FakeProblemRepository
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class UpdateLogUseCasesTest {
    private val correctedMillis = Instant.parse("2026-04-10T09:00:00Z").toEpochMilli()
    private val clock = FakeClock(correctedMillis)

    @Test
    fun appendHistoricalCorrectionNote_handles_blank_and_reason_combinations() {
        assertNull(appendHistoricalCorrectionNote("   ", correctedMillis, null, "  "))
        assertEquals(
            "Mulched",
            appendHistoricalCorrectionNote("  Mulched ", correctedMillis, null, null),
        )
        assertEquals(
            "Mulched\n[Corrected 2026-04-10: watering on 2026-04-01 — Wrong date]",
            appendHistoricalCorrectionNote("Mulched", correctedMillis, "watering on 2026-04-01", "Wrong date"),
        )
    }

    @Test
    fun updateActivity_preserves_createdAt_validates_quantity_and_records_audit() =
        runBlocking {
            val repo = FakeActivityRepository()
            val originalOccurred = Instant.parse("2026-04-01T08:00:00Z").toEpochMilli()
            repo.insert(
                Activity(
                    id = "act_1",
                    gardenId = "garden_1",
                    activityType = ActivityType.WATERING,
                    occurredAt = originalOccurred,
                    createdAt = 1_000L,
                    areaId = null,
                    growingSpaceId = "space_1",
                    spatialObjectId = null,
                    plantInstanceId = null,
                    planId = null,
                    quantity = 5.0,
                    unit = QuantityUnit.LITRE,
                    detail = ActivityDetail.Watering(WateringMethod.DRIP),
                    dataOrigin = DataOrigin.USER_CREATED,
                    status = RecordStatus.ACTIVE,
                    notes = "Morning soak",
                ),
            )
            val useCase = UpdateActivity(repo, clock)

            try {
                useCase(
                    UpdateActivityInput(
                        id = "act_1",
                        activityType = ActivityType.WATERING,
                        occurredAt = originalOccurred,
                        detail = ActivityDetail.Watering(WateringMethod.DRIP),
                        quantity = -1.0,
                        unit = QuantityUnit.LITRE,
                        areaId = null,
                        growingSpaceId = "space_1",
                        spatialObjectId = null,
                        plantInstanceId = null,
                        planId = null,
                        notes = "Bad",
                    ),
                )
                fail("Expected ValidationError")
            } catch (_: ValidationError) {
            }

            val updatedOccurred = Instant.parse("2026-04-02T08:00:00Z").toEpochMilli()
            useCase(
                UpdateActivityInput(
                    id = "act_1",
                    activityType = ActivityType.WATERING,
                    occurredAt = updatedOccurred,
                    detail = ActivityDetail.Watering(WateringMethod.DRIP),
                    quantity = 10.0,
                    unit = QuantityUnit.LITRE,
                    areaId = null,
                    growingSpaceId = "space_1",
                    spatialObjectId = null,
                    plantInstanceId = null,
                    planId = null,
                    notes = "Deep soak",
                    correctionReason = "Used larger can",
                ),
            )

            val saved = repo.getActivity("act_1")!!
            assertEquals(1_000L, saved.createdAt)
            assertEquals(DataOrigin.USER_CREATED, saved.dataOrigin)
            assertEquals(10.0, saved.quantity!!, 0.0)
            assertTrue(saved.notes!!.contains("[Corrected 2026-04-10: watering on 2026-04-01 (5.0 litre) — Used larger can]"))

            useCase(
                UpdateActivityInput(
                    id = "act_1",
                    activityType = ActivityType.INTERVENTION,
                    occurredAt = updatedOccurred,
                    detail = ActivityDetail.Intervention(InterventionType.PEST_CONTROL),
                    quantity = 10.0,
                    unit = QuantityUnit.LITRE,
                    areaId = null,
                    growingSpaceId = "space_1",
                    spatialObjectId = null,
                    plantInstanceId = null,
                    planId = null,
                    notes = "Applied neem",
                    correctionReason = "Categorised intervention",
                ),
            )
            val intervened = repo.getActivity("act_1")!!
            assertEquals(ActivityType.INTERVENTION, intervened.activityType)
            assertEquals(ActivityDetail.Intervention(InterventionType.PEST_CONTROL), intervened.detail)
            assertTrue(
                intervened.notes!!.contains("[Corrected 2026-04-10: watering on 2026-04-02 (10.0 litre) — Categorised intervention]"),
            )
        }

    @Test
    fun updateObservation_preserves_createdAt_and_appends_audit() =
        runBlocking {
            val repo = FakeObservationRepository()
            val observed = Instant.parse("2026-04-01T12:00:00Z").toEpochMilli()
            repo.insert(
                Observation(
                    id = "obs_1",
                    activityId = "act_obs",
                    gardenId = "garden_1",
                    observedAt = observed,
                    observationType = ObservationType.SOIL,
                    confidence = Confidence.LOW,
                    createdAt = 2_000L,
                    areaId = null,
                    growingSpaceId = "space_1",
                    spatialObjectId = null,
                    plantInstanceId = null,
                    structuredValues = null,
                    notes = "Looks dry",
                ),
            )
            UpdateObservation(repo, clock)(
                UpdateObservationInput(
                    id = "obs_1",
                    observedAt = observed,
                    observationType = ObservationType.SOIL,
                    confidence = Confidence.HIGH,
                    areaId = null,
                    growingSpaceId = "space_1",
                    spatialObjectId = null,
                    plantInstanceId = null,
                    structuredValues = null,
                    notes = "Checked deeper",
                    correctionReason = "Dug 10cm down",
                ),
            )

            val saved = repo.getObservation("obs_1")!!
            assertEquals(2_000L, saved.createdAt)
            assertEquals(Confidence.HIGH, saved.confidence)
            assertTrue(saved.notes!!.contains("[Corrected 2026-04-10: soil on 2026-04-01 — Dug 10cm down]"))
        }

    @Test
    fun updateHarvest_and_updateHarvestLoss_preserve_createdAt_validate_and_record_audit() =
        runBlocking {
            val harvestRepo = FakeHarvestRepository()
            harvestRepo.insert(
                Harvest(
                    id = "har_1",
                    activityId = "act_har",
                    gardenId = "garden_1",
                    date = KnownDate(LocalDate.of(2026, 3, 20)),
                    quantity = 2.0,
                    unit = QuantityUnit.KILOGRAM,
                    createdAt = 3_000L,
                    sizeCategory = HarvestSizeCategory.REGULAR,
                    plantInstanceId = "inst_1",
                    growingSpaceId = "space_1",
                    notes = null,
                ),
            )
            UpdateHarvest(harvestRepo, clock)(
                UpdateHarvestInput(
                    id = "har_1",
                    date = KnownDate(LocalDate.of(2026, 3, 20)),
                    quantity = 2.5,
                    unit = QuantityUnit.KILOGRAM,
                    sizeCategory = HarvestSizeCategory.LARGE,
                    plantInstanceId = "inst_1",
                    growingSpaceId = "space_1",
                    notes = "Re-weighed",
                    correctionReason = "Scale zeroed",
                    preservationMethod = PreservationMethod.FREEZING,
                ),
            )
            val savedHarvest = harvestRepo.getHarvest("har_1")!!
            assertEquals(3_000L, savedHarvest.createdAt)
            assertEquals(2.5, savedHarvest.quantity, 0.0)
            assertEquals(PreservationMethod.FREEZING, savedHarvest.preservationMethod)
            assertTrue(savedHarvest.notes!!.contains("[Corrected 2026-04-10: 2.0 kilogram on 2026-03-20 — Scale zeroed]"))

            // Updating only preservationMethod counts as a material change
            UpdateHarvest(harvestRepo, clock)(
                UpdateHarvestInput(
                    id = "har_1",
                    date = KnownDate(LocalDate.of(2026, 3, 20)),
                    quantity = 2.5,
                    unit = QuantityUnit.KILOGRAM,
                    sizeCategory = HarvestSizeCategory.LARGE,
                    plantInstanceId = "inst_1",
                    growingSpaceId = "space_1",
                    notes = "Moved to preserves",
                    correctionReason = "Made jam",
                    preservationMethod = PreservationMethod.CANNING,
                ),
            )
            val rePreserved = harvestRepo.getHarvest("har_1")!!
            assertEquals(PreservationMethod.CANNING, rePreserved.preservationMethod)
            assertTrue(rePreserved.notes!!.contains("[Corrected 2026-04-10: 2.5 kilogram on 2026-03-20 — Made jam]"))

            val lossRepo = FakeHarvestLossRepository()
            lossRepo.insert(
                HarvestLoss(
                    id = "loss_1",
                    gardenId = "garden_1",
                    date = KnownDate(LocalDate.of(2026, 3, 22)),
                    quantity = 0.5,
                    unit = QuantityUnit.KILOGRAM,
                    createdAt = 4_000L,
                    activityId = null,
                    cause = HarvestLossCause.PEST,
                    severity = HarvestLossSeverity.MINOR,
                    plantInstanceId = "inst_1",
                    growingSpaceId = "space_1",
                    notes = null,
                ),
            )
            UpdateHarvestLoss(lossRepo, clock)(
                UpdateHarvestLossInput(
                    id = "loss_1",
                    date = KnownDate(LocalDate.of(2026, 3, 22)),
                    quantity = 1.0,
                    unit = QuantityUnit.KILOGRAM,
                    cause = HarvestLossCause.WEATHER,
                    severity = HarvestLossSeverity.MODERATE,
                    plantInstanceId = "inst_1",
                    growingSpaceId = "space_1",
                    notes = "Overnight freeze",
                    correctionReason = null,
                ),
            )
            val savedLoss = lossRepo.getHarvestLoss("loss_1")!!
            assertEquals(4_000L, savedLoss.createdAt)
            assertEquals(HarvestLossCause.WEATHER, savedLoss.cause)
            assertTrue(savedLoss.notes!!.contains("[Corrected 2026-04-10: 0.5 kilogram on 2026-03-22]"))
        }

    @Test
    fun updateMeasurement_validates_finite_value_preserves_createdAt_and_records_audit() =
        runBlocking {
            val repo = FakeMeasurementRepository()
            repo.insert(
                Measurement(
                    id = "meas_1",
                    gardenId = "garden_1",
                    property = MeasurementProperty.PH,
                    value = 6.0,
                    unit = QuantityUnit.PH,
                    measuredAt = KnownDate(LocalDate.of(2026, 4, 2)),
                    confidence = Confidence.MODERATE,
                    createdAt = 5_000L,
                    areaId = null,
                    growingSpaceId = "space_1",
                    spatialObjectId = null,
                    plantInstanceId = null,
                    sourceId = null,
                    notes = null,
                ),
            )
            val useCase = UpdateMeasurement(repo, clock)
            try {
                useCase(
                    UpdateMeasurementInput(
                        id = "meas_1",
                        property = MeasurementProperty.PH,
                        value = Double.NaN,
                        unit = QuantityUnit.PH,
                        measuredAt = KnownDate(LocalDate.of(2026, 4, 2)),
                        confidence = Confidence.MODERATE,
                        areaId = null,
                        growingSpaceId = "space_1",
                        spatialObjectId = null,
                        plantInstanceId = null,
                        notes = null,
                    ),
                )
                fail("Expected ValidationError")
            } catch (_: ValidationError) {
            }

            useCase(
                UpdateMeasurementInput(
                    id = "meas_1",
                    property = MeasurementProperty.PH,
                    value = 6.6,
                    unit = QuantityUnit.PH,
                    measuredAt = KnownDate(LocalDate.of(2026, 4, 2)),
                    confidence = Confidence.HIGH,
                    areaId = null,
                    growingSpaceId = "space_1",
                    spatialObjectId = null,
                    plantInstanceId = null,
                    notes = "Calibrated probe",
                    correctionReason = "Meter recalibrated",
                ),
            )
            val saved = repo.getMeasurement("meas_1")!!
            assertEquals(5_000L, saved.createdAt)
            assertEquals(6.6, saved.value, 0.0)
            assertTrue(saved.notes!!.contains("[Corrected 2026-04-10: ph 6.0 ph on 2026-04-02 — Meter recalibrated]"))
        }

    @Test
    fun updatePlan_and_updateProblem_validate_inputs_and_preserve_createdAt() =
        runBlocking {
            val planRepo = FakePlanRepository()
            planRepo.insert(
                Plan(
                    id = "plan_1",
                    gardenId = "garden_1",
                    planType = ActivityType.FEEDING,
                    status = PlanningStatus.IDEA,
                    recordStatus = RecordStatus.ACTIVE,
                    createdAt = 6_000L,
                    updatedAt = 6_000L,
                    plannedStart = null,
                    plannedEnd = null,
                    quantity = null,
                    unit = null,
                    priority = PlanningPriority.LOW,
                    recurrence = null,
                    notes = null,
                ),
            )
            UpdatePlan(planRepo, clock)(
                UpdatePlanInput(
                    id = "plan_1",
                    planType = ActivityType.FEEDING,
                    status = PlanningStatus.PLANNED,
                    plannedStart = KnownDate(LocalDate.of(2026, 4, 15)),
                    plannedEnd = null,
                    quantity = 5.0,
                    unit = QuantityUnit.LITRE,
                    priority = PlanningPriority.HIGH,
                    recurrence = PlanRecurrence.MONTHLY,
                    notes = "Compost tea",
                ),
            )
            val savedPlan = planRepo.getPlan("plan_1")!!
            assertEquals(6_000L, savedPlan.createdAt)
            assertEquals(correctedMillis, savedPlan.updatedAt)
            assertEquals(PlanningStatus.PLANNED, savedPlan.status)
            assertEquals(PlanRecurrence.MONTHLY, savedPlan.recurrence)

            val problemRepo = FakeProblemRepository()
            problemRepo.insert(
                Problem(
                    id = "prob_1",
                    gardenId = "garden_1",
                    name = "Leaf curl",
                    problemType = ProblemCategory.PEST,
                    status = ProblemStatus.SUSPECTED,
                    createdAt = 7_000L,
                    updatedAt = 7_000L,
                    severity = ProblemSeverity.MINOR,
                    confidence = Confidence.LOW,
                    recordStatus = RecordStatus.ACTIVE,
                    description = null,
                    areaId = null,
                    growingSpaceId = "space_1",
                    plantInstanceId = null,
                    notes = null,
                    priority = ProblemPriority.MODERATE,
                ),
            )
            val updateProblem = UpdateProblem(problemRepo, clock)
            try {
                updateProblem(
                    UpdateProblemInput(
                        id = "prob_1",
                        name = "   ",
                        problemType = ProblemCategory.PEST,
                        status = ProblemStatus.SUSPECTED,
                        severity = null,
                        confidence = null,
                        priority = null,
                        description = null,
                        growingSpaceId = "space_1",
                        plantInstanceId = null,
                        notes = null,
                    ),
                )
                fail("Expected ValidationError")
            } catch (_: ValidationError) {
            }
            updateProblem(
                UpdateProblemInput(
                    id = "prob_1",
                    name = "Peach leaf curl",
                    problemType = ProblemCategory.DISEASE,
                    status = ProblemStatus.CONFIRMED,
                    severity = ProblemSeverity.MODERATE,
                    confidence = Confidence.HIGH,
                    priority = ProblemPriority.HIGH,
                    description = "Blistered spring foliage",
                    growingSpaceId = "space_1",
                    plantInstanceId = null,
                    notes = "Confirmed close-up",
                ),
            )
            val savedProblem = problemRepo.getProblem("prob_1")!!
            assertEquals(7_000L, savedProblem.createdAt)
            assertEquals("Peach leaf curl", savedProblem.name)
            assertEquals(ProblemCategory.DISEASE, savedProblem.problemType)
            assertEquals(ProblemPriority.HIGH, savedProblem.priority)
        }

    @Test
    fun appendHistoricalCorrectionNote_respects_supplied_zoneId() {
        val lateUtcMillis = Instant.parse("2026-04-10T22:00:00Z").toEpochMilli()
        val line =
            appendHistoricalCorrectionNote(
                baseNotes = null,
                correctedAtMillis = lateUtcMillis,
                priorSummary = null,
                reason = "Night edit",
                zoneId = ZoneId.of("Pacific/Auckland"),
            )
        assertEquals("[Corrected 2026-04-11: Night edit]", line)
    }

    @Test
    fun create_and_update_usecases_reject_nan_and_infinity_values() =
        runBlocking {
            val idGen = FakeIdGenerator()
            val harvestRepo = FakeHarvestRepository()
            val lossRepo = FakeHarvestLossRepository()
            val activityRepo = FakeActivityRepository()
            val measurementRepo = FakeMeasurementRepository()
            val planRepo = FakePlanRepository()

            suspend fun expectValidationError(block: suspend () -> Unit) {
                try {
                    block()
                    fail("Expected ValidationError")
                } catch (_: ValidationError) {
                }
            }

            val createHarvest = CreateHarvest(harvestRepo, idGen, clock)
            expectValidationError {
                createHarvest(NewHarvest("g1", KnownDate(LocalDate.of(2026, 4, 1)), Double.NaN, QuantityUnit.KILOGRAM))
            }
            expectValidationError {
                createHarvest(NewHarvest("g1", KnownDate(LocalDate.of(2026, 4, 1)), Double.POSITIVE_INFINITY, QuantityUnit.KILOGRAM))
            }

            val createLoss = CreateHarvestLoss(lossRepo, idGen, clock)
            expectValidationError {
                createLoss(NewHarvestLoss("g1", KnownDate(LocalDate.of(2026, 4, 1)), Double.NaN, QuantityUnit.COUNT))
            }

            val createActivity = CreateActivity(activityRepo, idGen, clock)
            expectValidationError {
                createActivity(NewActivity("g1", ActivityType.WATERING, correctedMillis, quantity = Double.NaN, unit = QuantityUnit.LITRE))
            }
            expectValidationError {
                createActivity(NewActivity("g1", ActivityType.WATERING, correctedMillis, quantity = 2.0, unit = null))
            }

            val createMeasurement = CreateMeasurement(measurementRepo, idGen, clock)
            expectValidationError {
                createMeasurement(
                    NewMeasurement(
                        gardenId = "g1",
                        property = MeasurementProperty.PH,
                        value = Double.POSITIVE_INFINITY,
                        unit = QuantityUnit.PH,
                        measuredAt = KnownDate(LocalDate.of(2026, 4, 1)),
                    ),
                )
            }

            val createPlan = CreatePlan(planRepo, idGen, clock)
            expectValidationError {
                createPlan(NewPlan("g1", ActivityType.FEEDING, quantity = Double.POSITIVE_INFINITY, unit = QuantityUnit.LITRE))
            }
            expectValidationError {
                createPlan(NewPlan("g1", ActivityType.FEEDING, quantity = null, unit = QuantityUnit.LITRE))
            }

            expectValidationError {
                UpdateHarvest(harvestRepo, clock)(
                    UpdateHarvestInput(
                        "missing",
                        KnownDate(LocalDate.of(2026, 4, 1)),
                        Double.NaN,
                        QuantityUnit.KILOGRAM,
                        null,
                        null,
                        null,
                        null,
                    ),
                )
            }
            expectValidationError {
                UpdateHarvestLoss(lossRepo, clock)(
                    UpdateHarvestLossInput(
                        "missing",
                        KnownDate(LocalDate.of(2026, 4, 1)),
                        Double.POSITIVE_INFINITY,
                        QuantityUnit.COUNT,
                        null,
                        null,
                        null,
                        null,
                        null,
                    ),
                )
            }
            expectValidationError {
                UpdatePlan(planRepo, clock)(
                    UpdatePlanInput(
                        "missing",
                        ActivityType.FEEDING,
                        PlanningStatus.IDEA,
                        null,
                        null,
                        Double.NaN,
                        QuantityUnit.LITRE,
                        null,
                        null,
                        null,
                    ),
                )
            }
        }
}
