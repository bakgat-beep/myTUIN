package com.mytuin.gardenplanner.ui.planner

import androidx.lifecycle.SavedStateHandle
import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.recommendation.Recommendation
import com.mytuin.gardenplanner.domain.model.recommendation.RecommendationEvidence
import com.mytuin.gardenplanner.domain.model.recommendation.RecommendationFactor
import com.mytuin.gardenplanner.domain.model.recommendation.UserDecision
import com.mytuin.gardenplanner.domain.usecases.plan.AddPlanTarget
import com.mytuin.gardenplanner.domain.usecases.plan.ArchivePlan
import com.mytuin.gardenplanner.domain.usecases.plan.CompletePlanOccurrence
import com.mytuin.gardenplanner.domain.usecases.plan.CompletePlanTarget
import com.mytuin.gardenplanner.domain.usecases.plan.RemovePlanTarget
import com.mytuin.gardenplanner.domain.usecases.plan.RestorePlan
import com.mytuin.gardenplanner.domain.usecases.plan.SkipPlanOccurrence
import com.mytuin.gardenplanner.domain.usecases.plan.UncompletePlanTarget
import com.mytuin.gardenplanner.domain.usecases.plan.UpdatePlan
import com.mytuin.gardenplanner.domain.usecases.plan.UpdatePlanStatus
import com.mytuin.gardenplanner.domain.usecases.recommendation.ObserveRecommendationHistory
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.InfrastructureType
import com.mytuin.gardenplanner.domain.vocabulary.PlanRecurrence
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceRole
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationReasonType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationSubjectType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension
import com.mytuin.gardenplanner.domain.vocabulary.UserDecisionType
import com.mytuin.gardenplanner.testdoubles.FakeActivityRepository
import com.mytuin.gardenplanner.testdoubles.FakeAreaRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeExperimentRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import com.mytuin.gardenplanner.testdoubles.FakePlanRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantRepository
import com.mytuin.gardenplanner.testdoubles.FakeProblemRepository
import com.mytuin.gardenplanner.testdoubles.FakeRecommendationRepository
import com.mytuin.gardenplanner.testdoubles.FakeSourceRepository
import com.mytuin.gardenplanner.testdoubles.FakeSpatialObjectRepository
import com.mytuin.gardenplanner.testdoubles.FakeTransactionRunner
import com.mytuin.gardenplanner.testdoubles.FakeUserDecisionRepository
import com.mytuin.gardenplanner.ui.activity.QuickLogMode
import com.mytuin.gardenplanner.ui.activity.QuickLogSavedResult
import com.mytuin.gardenplanner.ui.navigation.Routes
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlanDetailViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val nowMillis = Instant.parse("2026-04-10T10:00:00Z").toEpochMilli()
    private val clock = FakeClock(nowMillis)
    private val idGen = FakeIdGenerator()

    private lateinit var planRepo: FakePlanRepository
    private lateinit var activityRepo: FakeActivityRepository
    private lateinit var spaceRepo: FakeGrowingSpaceRepository
    private lateinit var plantRepo: FakePlantRepository
    private lateinit var plantInstanceRepo: FakePlantInstanceRepository
    private lateinit var areaRepo: FakeAreaRepository
    private lateinit var spatialObjectRepo: FakeSpatialObjectRepository
    private lateinit var gardenRepo: FakeGardenRepository
    private lateinit var recRepo: FakeRecommendationRepository
    private lateinit var decisionRepo: FakeUserDecisionRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        planRepo = FakePlanRepository()
        activityRepo = FakeActivityRepository()
        spaceRepo = FakeGrowingSpaceRepository()
        plantRepo = FakePlantRepository()
        plantInstanceRepo = FakePlantInstanceRepository()
        areaRepo = FakeAreaRepository()
        spatialObjectRepo = FakeSpatialObjectRepository()
        gardenRepo = FakeGardenRepository()
        recRepo = FakeRecommendationRepository()
        decisionRepo = FakeUserDecisionRepository()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun buildVm(planId: String) =
        PlanDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf(Routes.PLAN_DETAIL_ARG_ID to planId)),
            planRepository = planRepo,
            activityRepository = activityRepo,
            growingSpaceRepository = spaceRepo,
            plantRepository = plantRepo,
            plantInstanceRepository = plantInstanceRepo,
            areaRepository = areaRepo,
            spatialObjectRepository = spatialObjectRepo,
            gardenRepository = gardenRepo,
            userDecisionRepository = decisionRepo,
            observeRecommendationHistory =
                ObserveRecommendationHistory(
                    recommendationRepository = recRepo,
                    userDecisionRepository = decisionRepo,
                    planRepository = planRepo,
                    growingSpaceRepository = spaceRepo,
                    plantRepository = plantRepo,
                    sourceRepository = FakeSourceRepository(),
                    problemRepository = FakeProblemRepository(),
                    experimentRepository = FakeExperimentRepository(),
                    clock = clock,
                ),
            updatePlan = UpdatePlan(planRepo, clock),
            updatePlanStatus = UpdatePlanStatus(planRepo, clock),
            archivePlan = ArchivePlan(planRepo, clock),
            restorePlan = RestorePlan(planRepo, clock),
            completePlanOccurrence = CompletePlanOccurrence(planRepo, FakeTransactionRunner(), idGen, clock),
            skipPlanOccurrence = SkipPlanOccurrence(planRepo, FakeTransactionRunner(), clock),
            completePlanTarget = CompletePlanTarget(planRepo, clock),
            uncompletePlanTarget = UncompletePlanTarget(planRepo),
            addPlanTarget = AddPlanTarget(planRepo),
            removePlanTarget = RemovePlanTarget(planRepo),
            clock = clock,
            transactionRunner = FakeTransactionRunner(),
        )

    @Test
    fun missing_plan_sets_notFound() =
        runTest(dispatcher) {
            val vm = buildVm("missing_plan")
            advanceUntilIdle()
            assertTrue(vm.uiState.value.notFound)
        }

    @Test
    fun observes_targets_and_linked_activities_and_edits_or_completes_or_archives_plan() =
        runTest(dispatcher) {
            gardenRepo.insert(
                Garden("g_1", "Plot", null, "ZA", null, null, null, null, "UTC", Hemisphere.SOUTHERN, RecordStatus.ACTIVE, 1L, 1L),
            )
            spaceRepo.insert(
                GrowingSpace(
                    "s_1",
                    "g_1",
                    "North Bed",
                    GrowingSpaceType.RAISED_BED,
                    RecordStatus.ACTIVE,
                    null,
                    2.0,
                    1.0,
                    null,
                    null,
                    2.0,
                    null,
                    null,
                    null,
                    null,
                    1L,
                    1L,
                ),
            )
            spaceRepo.insert(
                GrowingSpace(
                    "s_2",
                    "g_1",
                    "South Bed",
                    GrowingSpaceType.RAISED_BED,
                    RecordStatus.ACTIVE,
                    null,
                    2.0,
                    1.0,
                    null,
                    null,
                    2.0,
                    null,
                    null,
                    null,
                    null,
                    1L,
                    1L,
                ),
            )
            planRepo.insert(
                Plan(
                    id = "plan_1",
                    gardenId = "g_1",
                    planType = ActivityType.WATERING,
                    status = PlanningStatus.PLANNED,
                    recordStatus = RecordStatus.ACTIVE,
                    createdAt = 1_000L,
                    updatedAt = 1_000L,
                    plannedStart = KnownDate(LocalDate.of(2026, 4, 1)),
                    plannedEnd = null,
                    quantity = null,
                    unit = null,
                    priority = PlanningPriority.NORMAL,
                    recurrence = PlanRecurrence.WEEKLY,
                    notes = "Weekly deep soak",
                ),
            )
            planRepo.addTarget("plan_1", PlanTargetType.GROWING_SPACE, "s_1", null)
            activityRepo.insert(
                Activity(
                    id = "act_1",
                    gardenId = "g_1",
                    activityType = ActivityType.WATERING,
                    occurredAt = nowMillis - 10_000L,
                    createdAt = 2_000L,
                    areaId = null,
                    growingSpaceId = "s_1",
                    spatialObjectId = null,
                    plantInstanceId = null,
                    planId = "plan_1",
                    quantity = null,
                    unit = null,
                    detail = ActivityDetail.Watering(null),
                    dataOrigin = DataOrigin.USER_CREATED,
                    status = RecordStatus.ACTIVE,
                    notes = "Soaked well",
                ),
            )

            val vm = buildVm("plan_1")
            advanceUntilIdle()

            val state = vm.uiState.value
            assertEquals("plan_1", state.plan?.id)
            assertEquals(1, state.targets.size)
            assertEquals("North Bed", state.targets.single().label)
            assertEquals(1, state.linkedActivities.size)
            assertTrue(state.isOverdue)

            vm.addTarget(PlanTargetType.GROWING_SPACE, "s_2", null)
            advanceUntilIdle()
            assertEquals(2, vm.uiState.value.targets.size)

            val addedTarget =
                vm.uiState.value.targets
                    .first { it.target.targetId == "s_2" }
                    .target
            vm.toggleTargetCompletion(addedTarget)
            advanceUntilIdle()
            assertNotNull(
                vm.uiState.value.targets
                    .first { it.target.targetId == "s_2" }
                    .target.completedAt,
            )

            vm.toggleTargetCompletion(
                vm.uiState.value.targets
                    .first { it.target.targetId == "s_2" }
                    .target,
            )
            advanceUntilIdle()
            assertNull(
                vm.uiState.value.targets
                    .first { it.target.targetId == "s_2" }
                    .target.completedAt,
            )

            vm.removeTarget(addedTarget)
            advanceUntilIdle()
            assertEquals(1, vm.uiState.value.targets.size)

            vm.savePlanEdits(
                planType = ActivityType.FEEDING,
                status = PlanningStatus.IN_PROGRESS,
                priority = PlanningPriority.HIGH,
                recurrence = PlanRecurrence.FORTNIGHTLY,
                plannedStart = KnownDate(LocalDate.of(2026, 4, 12)),
                plannedEnd = null,
                notes = "Liquid kelp",
                correctionReason = "Switched to feeding",
            )
            advanceUntilIdle()
            val edited = planRepo.getPlan("plan_1")!!
            assertEquals(ActivityType.FEEDING, edited.planType)
            assertEquals(PlanningPriority.HIGH, edited.priority)
            assertTrue(edited.notes!!.contains("[Corrected 2026-04-10:"))

            vm.setStatus(PlanningStatus.COMPLETED)
            advanceUntilIdle()
            assertEquals(2, planRepo.snapshot().size)

            vm.archive()
            advanceUntilIdle()
            assertEquals(RecordStatus.ARCHIVED, planRepo.getPlan("plan_1")?.recordStatus)

            vm.restore()
            advanceUntilIdle()
            assertEquals(RecordStatus.ACTIVE, planRepo.getPlan("plan_1")?.recordStatus)
        }

    @Test
    fun observes_linked_decisions_override_reason_and_origin_recommendation_snapshot() =
        runTest(dispatcher) {
            gardenRepo.insert(
                Garden("g_1", "Plot", null, "ZA", null, null, null, null, "UTC", Hemisphere.SOUTHERN, RecordStatus.ACTIVE, 1L, 1L),
            )
            spaceRepo.insert(
                GrowingSpace(
                    "s_1",
                    "g_1",
                    "North Bed",
                    GrowingSpaceType.RAISED_BED,
                    RecordStatus.ACTIVE,
                    null,
                    2.0,
                    1.0,
                    null,
                    null,
                    2.0,
                    null,
                    null,
                    null,
                    null,
                    1L,
                    1L,
                ),
            )
            planRepo.insert(
                Plan(
                    id = "plan_1",
                    gardenId = "g_1",
                    planType = ActivityType.PLANTING,
                    status = PlanningStatus.PLANNED,
                    recordStatus = RecordStatus.ACTIVE,
                    createdAt = 1_000L,
                    updatedAt = 1_000L,
                    plannedStart = KnownDate(LocalDate.of(2026, 4, 15)),
                    plannedEnd = null,
                    quantity = null,
                    unit = null,
                    priority = PlanningPriority.NORMAL,
                    recurrence = null,
                    notes = "Try tomatoes under fleece",
                ),
            )
            recRepo.insertRecommendation(
                Recommendation(
                    id = "rec_1",
                    gardenId = "g_1",
                    createdAt = 900L,
                    subjectType = RecommendationSubjectType.GROWING_SPACE,
                    subjectId = "s_1",
                    recommendationType = ActivityType.PLANTING,
                    status = RecommendationStatus.MARGINAL,
                    confidence = Confidence.MODERATE,
                    overallResult = "Soil drains slowly after rain",
                    expiresAt = null,
                    context = "growing_space:s_1",
                    notes = null,
                ),
            )
            recRepo.insertFactor(
                RecommendationFactor(
                    id = "rf_1",
                    recommendationId = "rec_1",
                    dimension = SuitabilityDimension.WATER,
                    result = RecommendationFactorResult.MARGINAL,
                    confidence = Confidence.MODERATE,
                    weight = 1.0,
                    reasonType = RecommendationReasonType.WATER_CONSTRAINT,
                    notes = "Add gravel drainage",
                ),
            )
            recRepo.insertEvidence(
                RecommendationEvidence(
                    id = "re_1",
                    recommendationId = "rec_1",
                    sourceType = RecommendationEvidenceSourceType.MEASUREMENT,
                    sourceId = "meas_drain",
                    role = RecommendationEvidenceRole.WEAKLY_CONTRADICTS,
                    notes = "Recorded 4h puddle after storm",
                ),
            )
            decisionRepo.insert(
                UserDecision(
                    id = "dec_override",
                    gardenId = "g_1",
                    decisionType = UserDecisionType.OVERRIDDEN,
                    decidedAt = 950L,
                    createdAt = 950L,
                    recommendationId = "rec_1",
                    planId = "plan_1",
                    reason = "Raised collar keeps crown dry",
                    notes = null,
                ),
            )

            val vm = buildVm("plan_1")
            advanceUntilIdle()

            val state = vm.uiState.value
            assertEquals(1, state.linkedDecisions.size)
            assertEquals(UserDecisionType.OVERRIDDEN, state.linkedDecisions.single().decisionType)
            assertEquals("Raised collar keeps crown dry", state.linkedDecisions.single().reason)

            val snapshot = requireNotNull(state.originRecommendation)
            assertEquals("rec_1", snapshot.recommendation.id)
            assertEquals(1, snapshot.factors.size)
            assertEquals(1, snapshot.evidence.size)
            assertEquals(1, snapshot.decisions.size)
        }

    @Test
    fun onQuickLogSaved_completes_matching_targets_and_undoPlanCompletion_reverts() =
        runTest(dispatcher) {
            gardenRepo.insert(
                Garden("g_1", "Plot", null, "ZA", null, null, null, null, "UTC", Hemisphere.SOUTHERN, RecordStatus.ACTIVE, 1L, 1L),
            )
            spaceRepo.insert(
                GrowingSpace(
                    "s_1",
                    "g_1",
                    "North Bed",
                    GrowingSpaceType.RAISED_BED,
                    RecordStatus.ACTIVE,
                    null,
                    2.0,
                    1.0,
                    null,
                    null,
                    2.0,
                    null,
                    null,
                    null,
                    null,
                    1L,
                    1L,
                ),
            )
            planRepo.insert(
                Plan(
                    id = "plan_ql",
                    gardenId = "g_1",
                    planType = ActivityType.WATERING,
                    status = PlanningStatus.PLANNED,
                    recordStatus = RecordStatus.ACTIVE,
                    createdAt = 1_000L,
                    updatedAt = 1_000L,
                    plannedStart = KnownDate(LocalDate.of(2026, 4, 1)),
                    plannedEnd = null,
                    quantity = null,
                    unit = null,
                    priority = PlanningPriority.NORMAL,
                    recurrence = PlanRecurrence.WEEKLY,
                    notes = "Weekly water",
                ),
            )
            planRepo.addTarget("plan_ql", PlanTargetType.GROWING_SPACE, "s_1", null)

            val vm = buildVm("plan_ql")
            advanceUntilIdle()

            vm.onQuickLogSaved(
                QuickLogSavedResult(
                    mode = QuickLogMode.Water,
                    recordId = "act_ql_1",
                    spaceId = "s_1",
                ),
            )
            advanceUntilIdle()

            assertEquals(PlanningStatus.COMPLETED, planRepo.getPlan("plan_ql")?.status)
            assertEquals(2, planRepo.snapshot().size)
            val spawned = planRepo.snapshot().single { it.id != "plan_ql" }
            assertEquals(RecordStatus.ACTIVE, spawned.recordStatus)

            vm.undoPlanCompletionForRecord("act_ql_1")
            advanceUntilIdle()

            assertEquals(PlanningStatus.PLANNED, planRepo.getPlan("plan_ql")?.status)
            assertNull(planRepo.targetsSnapshot().single { it.planId == "plan_ql" }.completedAt)
            assertEquals(RecordStatus.ARCHIVED, planRepo.getPlan(spawned.id)?.recordStatus)
        }

    @Test
    fun savePlanEdits_completing_recurring_spawns_next_and_rejects_end_before_start() =
        runTest(dispatcher) {
            gardenRepo.insert(
                Garden("g_1", "Plot", null, "ZA", null, null, null, null, "UTC", Hemisphere.SOUTHERN, RecordStatus.ACTIVE, 1L, 1L),
            )
            planRepo.insert(
                Plan(
                    id = "plan_edit",
                    gardenId = "g_1",
                    planType = ActivityType.FEEDING,
                    status = PlanningStatus.PLANNED,
                    recordStatus = RecordStatus.ACTIVE,
                    createdAt = 1_000L,
                    updatedAt = 1_000L,
                    plannedStart = KnownDate(LocalDate.of(2026, 4, 1)),
                    plannedEnd = null,
                    quantity = null,
                    unit = null,
                    priority = PlanningPriority.NORMAL,
                    recurrence = PlanRecurrence.WEEKLY,
                    notes = "Feed bed",
                ),
            )
            planRepo.addTarget("plan_edit", PlanTargetType.GROWING_SPACE, "s_1", null)

            val vm = buildVm("plan_edit")
            advanceUntilIdle()

            vm.savePlanEdits(
                planType = ActivityType.FEEDING,
                status = PlanningStatus.PLANNED,
                priority = PlanningPriority.NORMAL,
                recurrence = PlanRecurrence.WEEKLY,
                plannedStart = KnownDate(LocalDate.of(2026, 4, 10)),
                plannedEnd = KnownDate(LocalDate.of(2026, 4, 5)),
                notes = "Bad range",
                correctionReason = null,
            )
            advanceUntilIdle()
            assertNotNull(vm.uiState.value.errorMessage)
            assertEquals(LocalDate.of(2026, 4, 1), planRepo.getPlan("plan_edit")?.plannedStart?.date)

            vm.clearMessages()
            vm.savePlanEdits(
                planType = ActivityType.FEEDING,
                status = PlanningStatus.COMPLETED,
                priority = PlanningPriority.HIGH,
                recurrence = PlanRecurrence.WEEKLY,
                plannedStart = KnownDate(LocalDate.of(2026, 4, 10)),
                plannedEnd = KnownDate(LocalDate.of(2026, 4, 12)),
                notes = "Fed well",
                correctionReason = null,
            )
            advanceUntilIdle()

            assertEquals(PlanningStatus.COMPLETED, planRepo.getPlan("plan_edit")?.status)
            assertEquals(2, planRepo.snapshot().size)
            val next = planRepo.snapshot().single { it.id != "plan_edit" }
            assertEquals(LocalDate.of(2026, 4, 17), next.plannedStart?.date)
        }

    @Test
    fun archived_entity_targets_resolve_real_names_in_detail_state() =
        runTest(dispatcher) {
            gardenRepo.insert(
                Garden("g_1", "Plot", null, "ZA", null, null, null, null, "UTC", Hemisphere.SOUTHERN, RecordStatus.ACTIVE, 1L, 1L),
            )
            plantRepo.upsertPlantRecord(
                Plant(
                    id = "plant_arch",
                    canonicalName = "Heritage Beet",
                    scientificName = null,
                    genus = null,
                    species = null,
                    family = null,
                    lifecycle = null,
                    description = null,
                    status = RecordStatus.ARCHIVED,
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
                ),
            )
            plantRepo.upsertCultivarRecord(
                Cultivar("cult_arch", "plant_arch", "Chioggia", null, null, RecordStatus.ARCHIVED, 1L, 1L),
            )
            plantInstanceRepo.insert(
                PlantInstance(
                    id = "inst_arch",
                    gardenId = "g_1",
                    plantId = "plant_arch",
                    status = RecordStatus.ARCHIVED,
                    cultivarId = "cult_arch",
                    growingSpaceId = null,
                    spatialObjectId = null,
                    name = "South Beet Patch",
                    quantity = 4,
                    plannedDate = null,
                    plantedDate = null,
                    expectedEndDate = null,
                    removedDate = null,
                    plantingStock = null,
                    lifecycle = PlantInstanceLifecycle.HARVESTED,
                    geometry = null,
                    notes = null,
                    createdAt = 1L,
                    updatedAt = 1L,
                ),
            )
            areaRepo.insert(Area("area_arch", "g_1", "Terrace Slope", AreaType.ZONE, null, null, RecordStatus.ARCHIVED, 1L, 1L))
            spatialObjectRepo.insert(
                SpatialObject(
                    id = "obj_arch",
                    gardenId = "g_1",
                    objectType = InfrastructureType.WATER_SOURCE,
                    geometry = Geometry.Point(Coordinate(0.0, 0.0)),
                    status = RecordStatus.ARCHIVED,
                    name = "Rain Barrel Tap",
                    description = null,
                    areaId = null,
                    notes = null,
                    createdAt = 1L,
                    updatedAt = 1L,
                ),
            )
            planRepo.insert(
                Plan(
                    id = "plan_arch_targets",
                    gardenId = "g_1",
                    planType = ActivityType.MAINTENANCE,
                    status = PlanningStatus.PLANNED,
                    recordStatus = RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                    plannedStart = null,
                    plannedEnd = null,
                    quantity = null,
                    unit = null,
                    priority = PlanningPriority.NORMAL,
                    recurrence = null,
                    notes = "Review old targets",
                ),
            )
            planRepo.addTarget("plan_arch_targets", PlanTargetType.PLANT, "plant_arch", null)
            planRepo.addTarget("plan_arch_targets", PlanTargetType.CULTIVAR, "cult_arch", null)
            planRepo.addTarget("plan_arch_targets", PlanTargetType.PLANT_INSTANCE, "inst_arch", null)
            planRepo.addTarget("plan_arch_targets", PlanTargetType.AREA, "area_arch", null)
            planRepo.addTarget("plan_arch_targets", PlanTargetType.SPATIAL_OBJECT, "obj_arch", null)

            val vm = buildVm("plan_arch_targets")
            advanceUntilIdle()

            val targets = vm.uiState.value.targets
            assertEquals(
                listOf("Heritage Beet", "Chioggia", "South Beet Patch", "Terrace Slope", "Rain Barrel Tap"),
                targets.map { it.label },
            )
            assertTrue(targets.none { it.isFallbackLabel })
        }
}
