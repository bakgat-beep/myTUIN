package com.mytuin.gardenplanner.ui.planner

import androidx.lifecycle.SavedStateHandle
import com.mytuin.gardenplanner.domain.identifiers.IdGenerator
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlanTarget
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.recommendations.RECOMMENDATION_RULE_VERSION
import com.mytuin.gardenplanner.domain.recommendations.RecommendationEngine
import com.mytuin.gardenplanner.domain.recommendations.SoilProfileEstimator
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.plan.AddPlanTarget
import com.mytuin.gardenplanner.domain.usecases.plan.ArchivePlan
import com.mytuin.gardenplanner.domain.usecases.plan.CompletePlanOccurrence
import com.mytuin.gardenplanner.domain.usecases.plan.CompletePlanTarget
import com.mytuin.gardenplanner.domain.usecases.plan.CreatePlan
import com.mytuin.gardenplanner.domain.usecases.plan.RemovePlanTarget
import com.mytuin.gardenplanner.domain.usecases.plan.UncompletePlanTarget
import com.mytuin.gardenplanner.domain.usecases.plan.UpdatePlanStatus
import com.mytuin.gardenplanner.domain.usecases.recommendation.CreateUserDecision
import com.mytuin.gardenplanner.domain.usecases.recommendation.EvaluateSpaceRecommendations
import com.mytuin.gardenplanner.domain.usecases.recommendation.ObserveGardenFindings
import com.mytuin.gardenplanner.domain.usecases.recommendation.ObserveRecommendationHistory
import com.mytuin.gardenplanner.domain.usecases.recommendation.PersistRecommendationAssessment
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.InfrastructureType
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.PlanRecurrence
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.UserDecisionType
import com.mytuin.gardenplanner.testdoubles.FakeActiveGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeActivityRepository
import com.mytuin.gardenplanner.testdoubles.FakeAreaRepository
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
import com.mytuin.gardenplanner.testdoubles.FakePlanRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceHistoryRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantRepository
import com.mytuin.gardenplanner.testdoubles.FakeProblemRepository
import com.mytuin.gardenplanner.testdoubles.FakeRecommendationRepository
import com.mytuin.gardenplanner.testdoubles.FakeRotationGroupRepository
import com.mytuin.gardenplanner.testdoubles.FakeSoilRecordRepository
import com.mytuin.gardenplanner.testdoubles.FakeSourceRepository
import com.mytuin.gardenplanner.testdoubles.FakeSpatialObjectRepository
import com.mytuin.gardenplanner.testdoubles.FakeTransactionRunner
import com.mytuin.gardenplanner.testdoubles.FakeUserDecisionRepository
import com.mytuin.gardenplanner.ui.activity.QuickLogMode
import com.mytuin.gardenplanner.ui.activity.QuickLogSavedResult
import com.mytuin.gardenplanner.ui.navigation.Routes
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlannerViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private val clock = FakeClock(1_700_000_000_000L)
    private val seq = AtomicInteger(1)
    private val idGen =
        object : IdGenerator {
            private fun next(p: String) = "${p}_${seq.incrementAndGet()}"

            override fun newGardenId() = next("garden")

            override fun newGrowingSpaceId() = next("space")

            override fun newGrowingSpaceHistoryId() = next("spaceh")

            override fun newAreaId() = next("area")

            override fun newSpatialObjectId() = next("obj")

            override fun newSpatialObjectHistoryId() = next("objh")

            override fun newPlantInstanceId() = next("inst")

            override fun newPlantInstanceHistoryId() = next("insth")

            override fun newActivityId() = next("act")

            override fun newObservationId() = next("obs")

            override fun newMeasurementId() = next("meas")

            override fun newHarvestId() = next("har")

            override fun newHarvestLossId() = next("loss")

            override fun newProblemId() = next("prob")

            override fun newPlanId() = next("plan")

            override fun newSourceId() = next("src")

            override fun newSoilRecordId() = next("soil")

            override fun newRecommendationId() = next("rec")

            override fun newRecommendationFactorId() = next("recf")

            override fun newRecommendationEvidenceId() = next("rece")

            override fun newUserDecisionId() = next("dec")

            override fun newExperimentId() = next("exp")

            override fun newInboxItemId() = next("inbox")

            override fun newPlantId() = next("plant")

            override fun newPlantAliasId() = next("alias")

            override fun newCultivarId() = next("cult")
        }

    private lateinit var activeGardenRepo: FakeActiveGardenRepository
    private lateinit var gardenRepo: FakeGardenRepository
    private lateinit var spaceRepo: FakeGrowingSpaceRepository
    private lateinit var areaRepo: FakeAreaRepository
    private lateinit var spatialObjectRepo: FakeSpatialObjectRepository
    private lateinit var plantRepo: FakePlantRepository
    private lateinit var writeRepo: FakePlantKnowledgeWriteRepository
    private lateinit var measurementRepo: FakeMeasurementRepository
    private lateinit var planRepo: FakePlanRepository
    private lateinit var recRepo: FakeRecommendationRepository
    private lateinit var decisionRepo: FakeUserDecisionRepository

    @Before
    fun setUp() =
        runTest(testDispatcher) {
            Dispatchers.setMain(testDispatcher)
            activeGardenRepo = FakeActiveGardenRepository()
            gardenRepo = FakeGardenRepository()
            spaceRepo = FakeGrowingSpaceRepository()
            areaRepo = FakeAreaRepository()
            spatialObjectRepo = FakeSpatialObjectRepository()
            plantRepo = FakePlantRepository(initialPlants = listOf(samplePlant("plant_carrot", "Carrot")))
            writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            measurementRepo = FakeMeasurementRepository()
            planRepo = FakePlanRepository()
            recRepo = FakeRecommendationRepository()
            decisionRepo = FakeUserDecisionRepository()

            gardenRepo.insert(
                Garden(
                    id = "garden-1",
                    name = "Yard",
                    description = null,
                    countryCode = "NL",
                    region = null,
                    locality = null,
                    latitude = null,
                    longitude = null,
                    timezone = null,
                    hemisphere = Hemisphere.NORTHERN,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1000L,
                    updatedAt = 1000L,
                ),
            )
            spaceRepo.insert(
                GrowingSpace(
                    id = "space-1",
                    gardenId = "garden-1",
                    name = "Bed 1",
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
                ),
            )
        }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun buildViewModel(): PlannerViewModel {
        val evaluator =
            EvaluateSpaceRecommendations(
                gardenRepository = gardenRepo,
                areaRepository = areaRepo,
                growingSpaceRepository = spaceRepo,
                plantRepository = plantRepo,
                plantKnowledgeWriteRepository = writeRepo,
                plantInstanceRepository = FakePlantInstanceRepository(),
                plantInstanceHistoryRepository = FakePlantInstanceHistoryRepository(),
                measurementRepository = measurementRepo,
                observationRepository = FakeObservationRepository(),
                soilRecordRepository = FakeSoilRecordRepository(),
                harvestRepository = FakeHarvestRepository(),
                harvestLossRepository = FakeHarvestLossRepository(),
                problemRepository = FakeProblemRepository(),
                spatialObjectRepository = spatialObjectRepo,
                gardenPreferenceRepository = FakeGardenPreferenceRepository(),
                rotationGroupRepository = FakeRotationGroupRepository(),
                activityRepository = FakeActivityRepository(),
                experimentRepository = FakeExperimentRepository(),
                recommendationRepository = recRepo,
                userDecisionRepository = decisionRepo,
                displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                engine = RecommendationEngine(SoilProfileEstimator()),
                clock = clock,
                computeDispatcher = testDispatcher,
            )
        val plantInstanceRepo = FakePlantInstanceRepository()
        val harvestRepo = FakeHarvestRepository()
        val harvestLossRepo = FakeHarvestLossRepository()
        val problemRepo = FakeProblemRepository()
        val experimentRepo = FakeExperimentRepository()
        val displayPrefsRepo = FakeDisplayPreferencesRepository()
        val observeGardenFindings =
            ObserveGardenFindings(
                gardenRepository = gardenRepo,
                growingSpaceRepository = spaceRepo,
                plantRepository = plantRepo,
                plantInstanceRepository = plantInstanceRepo,
                harvestRepository = harvestRepo,
                harvestLossRepository = harvestLossRepo,
                measurementRepository = measurementRepo,
                problemRepository = problemRepo,
                experimentRepository = experimentRepo,
                recommendationRepository = recRepo,
                userDecisionRepository = decisionRepo,
                planRepository = planRepo,
                displayPreferencesRepository = displayPrefsRepo,
                clock = clock,
            )
        val observeRecommendationHistory =
            ObserveRecommendationHistory(
                recommendationRepository = recRepo,
                userDecisionRepository = decisionRepo,
                planRepository = planRepo,
                growingSpaceRepository = spaceRepo,
                plantRepository = plantRepo,
                sourceRepository = FakeSourceRepository(),
                problemRepository = problemRepo,
                experimentRepository = experimentRepo,
                clock = clock,
            )
        return PlannerViewModel(
            savedStateHandle = SavedStateHandle(mapOf(Routes.PLANNER_ARG_SPACE_ID to "space-1")),
            observeActiveGarden = ObserveActiveGarden(gardenRepo, activeGardenRepo),
            growingSpaceRepository = spaceRepo,
            plantRepository = plantRepo,
            plantInstanceRepository = plantInstanceRepo,
            planRepository = planRepo,
            areaRepository = areaRepo,
            spatialObjectRepository = spatialObjectRepo,
            evaluateSpaceRecommendations = evaluator,
            persistRecommendationAssessment = PersistRecommendationAssessment(recRepo, idGen, clock),
            createUserDecision = CreateUserDecision(decisionRepo, idGen, clock),
            observeGardenFindings = observeGardenFindings,
            observeRecommendationHistory = observeRecommendationHistory,
            createPlan = CreatePlan(planRepo, idGen, clock),
            addPlanTarget = AddPlanTarget(planRepo),
            completePlanTarget = CompletePlanTarget(planRepo, clock),
            uncompletePlanTarget = UncompletePlanTarget(planRepo),
            completePlanOccurrence = CompletePlanOccurrence(planRepo, FakeTransactionRunner(), idGen, clock),
            removePlanTarget = RemovePlanTarget(planRepo),
            updatePlanStatus = UpdatePlanStatus(planRepo, clock),
            archivePlan = ArchivePlan(planRepo, clock),
            displayPreferencesRepository = displayPrefsRepo,
            clock = clock,
            transactionRunner = FakeTransactionRunner(),
        )
    }

    @Test
    fun accept_and_override_recommendations_persist_decisions_and_plans() =
        runTest(testDispatcher) {
            val vm = buildViewModel()
            advanceUntilIdle()

            vm.selectFilter(SuitabilityFilter.SHOW_ALL)
            val eval =
                vm.uiState.value.evaluationReport
                    ?.evaluations
                    ?.single()!!

            vm.acceptAndCreatePlan(eval)
            advanceUntilIdle()

            assertEquals(1, planRepo.snapshot().size)
            assertEquals(UserDecisionType.ACCEPTED, decisionRepo.snapshot().single().decisionType)
            assertEquals(PlanningStatus.PLANNED, planRepo.snapshot().single().status)

            vm.confirmOverrideAndCreatePlan(eval, "Adding compost blanket")
            advanceUntilIdle()

            assertEquals(2, planRepo.snapshot().size)
            val overrideDecision = decisionRepo.snapshot().last()
            assertEquals(UserDecisionType.OVERRIDDEN, overrideDecision.decisionType)
            assertEquals("Adding compost blanket", overrideDecision.reason)
        }

    @Test
    fun partial_target_completion_keeps_plan_in_progress_until_all_targets_done() =
        runTest(testDispatcher) {
            val vm = buildViewModel()
            advanceUntilIdle()

            val eval =
                vm.uiState.value.evaluationReport
                    ?.evaluations
                    ?.single()!!
            vm.acceptAndCreatePlan(eval)
            advanceUntilIdle()

            val plan = planRepo.snapshot().single()
            val targets = planRepo.targetsSnapshot().filter { it.planId == plan.id }
            assertEquals(2, targets.size)

            val planItem =
                vm.uiState.value.plans
                    .single { it.plan.id == plan.id }
            vm.markTargetComplete(planItem, targets.first())
            advanceUntilIdle()
            assertTrue(planRepo.getPlan(plan.id)?.status == PlanningStatus.PARTIALLY_COMPLETED)

            val updatedItem =
                vm.uiState.value.plans
                    .single { it.plan.id == plan.id }
            vm.markTargetComplete(updatedItem, targets.last())
            advanceUntilIdle()
            assertEquals(PlanningStatus.COMPLETED, planRepo.getPlan(plan.id)?.status)
        }

    @Test
    fun defer_and_reject_recommendations_persist_decisions_without_plans() =
        runTest(testDispatcher) {
            val vm = buildViewModel()
            advanceUntilIdle()

            val eval =
                requireNotNull(
                    vm.uiState.value.evaluationReport
                        ?.evaluations
                        ?.singleOrNull(),
                )

            vm.deferRecommendation(eval)
            advanceUntilIdle()
            vm.rejectRecommendation(eval)
            advanceUntilIdle()

            assertEquals(0, planRepo.snapshot().size)
            val decisions = decisionRepo.snapshot()
            assertEquals(2, decisions.size)
            assertEquals(UserDecisionType.DEFERRED, decisions[0].decisionType)
            assertNull(decisions[0].planId)
            assertEquals(UserDecisionType.REJECTED, decisions[1].decisionType)
            assertNull(decisions[1].planId)
        }

    @Test
    fun createCustomPlan_persists_multi_targets_plannedStart_and_recurrence() =
        runTest(testDispatcher) {
            val vm = buildViewModel()
            advanceUntilIdle()

            val startDate = KnownDate(LocalDate.of(2025, 5, 1))
            vm.createCustomPlan(
                planType = ActivityType.FEEDING,
                notes = "Compost tea",
                targetSpaceIds = listOf("space-1"),
                targetPlantIds = listOf("plant_carrot"),
                priority = PlanningPriority.HIGH,
                plannedStart = startDate,
                recurrence = PlanRecurrence.FORTNIGHTLY,
            )
            advanceUntilIdle()

            val plan = planRepo.snapshot().single()
            assertEquals(ActivityType.FEEDING, plan.planType)
            assertEquals(PlanningPriority.HIGH, plan.priority)
            assertEquals(startDate, plan.plannedStart)
            assertEquals(PlanRecurrence.FORTNIGHTLY, plan.recurrence)
            assertEquals("Compost tea", plan.notes)
            assertEquals(2, planRepo.targetsSnapshot().count { it.planId == plan.id })
        }

    @Test
    fun completing_recurring_plan_spawns_next_occurrence() =
        runTest(testDispatcher) {
            val vm = buildViewModel()
            advanceUntilIdle()

            val startDate = KnownDate(LocalDate.of(2025, 5, 1))
            vm.createCustomPlan(
                planType = ActivityType.WATERING,
                notes = "Deep soak",
                targetSpaceIds = listOf("space-1"),
                targetPlantIds = emptyList(),
                priority = PlanningPriority.NORMAL,
                plannedStart = startDate,
                recurrence = PlanRecurrence.WEEKLY,
            )
            advanceUntilIdle()

            val firstPlan = planRepo.snapshot().single()
            vm.setPlanStatus(firstPlan.id, PlanningStatus.COMPLETED)
            advanceUntilIdle()

            val allPlans = planRepo.snapshot()
            assertEquals(2, allPlans.size)
            val completedPlan = allPlans.single { it.id == firstPlan.id }
            val nextPlan = allPlans.single { it.id != firstPlan.id }
            assertEquals(PlanningStatus.COMPLETED, completedPlan.status)
            assertEquals(PlanningStatus.PLANNED, nextPlan.status)
            assertEquals(LocalDate.of(2025, 5, 8), nextPlan.plannedStart?.date)
            assertEquals(1, planRepo.targetsSnapshot().count { it.planId == nextPlan.id })
        }

    @Test
    fun completePlanFromActivity_completes_only_matching_targets_and_supports_undo() =
        runTest(testDispatcher) {
            spaceRepo.insert(
                GrowingSpace(
                    id = "space-2",
                    gardenId = "garden-1",
                    name = "Bed 2",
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
                ),
            )
            val vm = buildViewModel()
            advanceUntilIdle()

            vm.createCustomPlan(
                planType = ActivityType.WATERING,
                notes = "Water two beds",
                targetSpaceIds = listOf("space-1", "space-2"),
                targetPlantIds = emptyList(),
                priority = PlanningPriority.NORMAL,
            )
            advanceUntilIdle()

            val planItem =
                vm.uiState.value.plans
                    .single()
            vm.completePlanFromActivity(
                planItem = planItem,
                result =
                    QuickLogSavedResult(
                        mode = QuickLogMode.Water,
                        recordId = "act-1",
                        spaceId = "space-1",
                    ),
            )
            advanceUntilIdle()

            assertEquals(PlanningStatus.PARTIALLY_COMPLETED, planRepo.getPlan(planItem.plan.id)?.status)
            val updatedTargets = planRepo.targetsSnapshot().filter { it.planId == planItem.plan.id }
            assertNotNull(updatedTargets.single { it.targetId == "space-1" }.completedAt)
            assertNull(updatedTargets.single { it.targetId == "space-2" }.completedAt)

            vm.undoPlanCompletionForRecord("act-1")
            advanceUntilIdle()
            assertEquals(PlanningStatus.PLANNED, planRepo.getPlan(planItem.plan.id)?.status)
            assertTrue(planRepo.targetsSnapshot().filter { it.planId == planItem.plan.id }.all { it.completedAt == null })
        }

    @Test
    fun overdue_open_plans_are_flagged_and_prioritized() =
        runTest(testDispatcher) {
            val vm = buildViewModel()
            advanceUntilIdle()

            vm.createCustomPlan(
                planType = ActivityType.PRUNING,
                notes = "Future task",
                targetSpaceIds = emptyList(),
                targetPlantIds = emptyList(),
                priority = PlanningPriority.NORMAL,
                plannedStart = KnownDate(LocalDate.of(2025, 1, 1)),
            )
            advanceUntilIdle()
            vm.createCustomPlan(
                planType = ActivityType.FEEDING,
                notes = "Past due task",
                targetSpaceIds = emptyList(),
                targetPlantIds = emptyList(),
                priority = PlanningPriority.NORMAL,
                plannedStart = KnownDate(LocalDate.of(2020, 1, 1)),
            )
            advanceUntilIdle()

            val items = vm.uiState.value.plans
            assertEquals(2, items.size)
            assertTrue(items[0].isOverdue)
            assertEquals("Past due task", items[0].plan.notes)
            assertTrue(!items[1].isOverdue)
        }

    @Test
    fun removeTarget_and_setPlanStatus_cancelled_update_plan() =
        runTest(testDispatcher) {
            val vm = buildViewModel()
            advanceUntilIdle()

            vm.createCustomPlan(
                planType = ActivityType.PLANTING,
                notes = "Spring bed",
                targetSpaceIds = listOf("space-1"),
                targetPlantIds = listOf("plant_carrot"),
                priority = PlanningPriority.NORMAL,
            )
            advanceUntilIdle()

            val planItem =
                vm.uiState.value.plans
                    .single()
            assertEquals(2, planItem.targets.size)

            vm.removeTarget(planItem, planItem.targets.first().target)
            advanceUntilIdle()
            assertEquals(
                1,
                vm.uiState.value.plans
                    .single()
                    .targets.size,
            )

            vm.setPlanStatus(planItem.plan.id, PlanningStatus.CANCELLED)
            advanceUntilIdle()
            assertEquals(PlanningStatus.CANCELLED, planRepo.getPlan(planItem.plan.id)?.status)
        }

    @Test
    fun setPlanStatus_and_removePlan_missing_id_sets_errorMessage_without_throwing() =
        runTest(testDispatcher) {
            val vm = buildViewModel()
            advanceUntilIdle()

            vm.setPlanStatus("missing-plan-id", PlanningStatus.CANCELLED)
            advanceUntilIdle()
            assertNotNull(vm.uiState.value.errorMessage)

            vm.clearMessages()
            assertNull(vm.uiState.value.errorMessage)

            vm.removePlan("missing-plan-id")
            advanceUntilIdle()
            assertNotNull(vm.uiState.value.errorMessage)
        }

    @Test
    fun plan_targets_update_reactively_and_selectSpace_updates_active_evaluation() =
        runTest(testDispatcher) {
            spaceRepo.insert(
                GrowingSpace(
                    id = "space-2",
                    gardenId = "garden-1",
                    name = "Bed 2",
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
                ),
            )
            val vm = buildViewModel()
            advanceUntilIdle()

            vm.createCustomPlan(
                planType = ActivityType.PLANTING,
                notes = "Reactive test",
                targetSpaceIds = listOf("space-1"),
                targetPlantIds = emptyList(),
                priority = PlanningPriority.NORMAL,
            )
            advanceUntilIdle()

            val plan = planRepo.snapshot().single()
            assertEquals(
                1,
                vm.uiState.value.plans
                    .single()
                    .targets.size,
            )

            // Simulate completing the target directly in repository; PlannerViewModel must observe it.
            planRepo.completeTarget(
                planId = plan.id,
                targetType = com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType.GROWING_SPACE,
                targetId = "space-1",
                completedAt = 2_000L,
            )
            advanceUntilIdle()

            assertNotNull(
                vm.uiState.value.plans
                    .single()
                    .targets
                    .single()
                    .target.completedAt,
            )

            vm.selectSpace("space-1")
            vm.selectSpace("space-2")
            advanceUntilIdle()

            assertEquals("space-2", vm.uiState.value.selectedSpaceId)
            assertEquals(
                "space-2",
                vm.uiState.value.evaluationReport
                    ?.space
                    ?.id,
            )
        }

    @Test
    fun selectTargetMonth_cultivar_plan_and_restAmendPlan_work_as_expected() =
        runTest(testDispatcher) {
            val vm = buildViewModel()
            advanceUntilIdle()

            vm.selectTargetMonth(8)
            advanceUntilIdle()
            assertEquals(8, vm.uiState.value.selectedTargetMonth)
            assertEquals(
                8,
                vm.uiState.value.evaluationReport
                    ?.spaceCondition
                    ?.evaluatedMonth,
            )

            val eval =
                vm.uiState.value.evaluationReport
                    ?.evaluations
                    ?.single()!!
            val cultivar =
                Cultivar(
                    id = "cult_nantes",
                    plantId = "plant_carrot",
                    name = "Nantes 2",
                    description = "Sweet summer carrot",
                    status = RecordStatus.ACTIVE,
                    createdAt = 1000L,
                    updatedAt = 1000L,
                    notes = null,
                )
            vm.acceptAndCreatePlan(eval, selectedCultivar = cultivar)
            advanceUntilIdle()

            val createdPlan = planRepo.snapshot().single()
            assertEquals(
                1,
                planRepo.targetsSnapshot().count {
                    it.planId == createdPlan.id &&
                        it.targetType == com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType.CULTIVAR &&
                        it.targetId == "cult_nantes"
                },
            )

            vm.createRestOrAmendPlan(vm.uiState.value.evaluationReport!!)
            advanceUntilIdle()
            assertTrue(planRepo.snapshot().any { it.planType == ActivityType.SOIL_WORK })
        }

    @Test
    fun reactive_triggers_reEvaluate_on_new_measurement_and_reflect_latest_decision() =
        runTest(testDispatcher) {
            val vm = buildViewModel()
            advanceUntilIdle()

            assertNull(
                vm.uiState.value.evaluationReport
                    ?.spaceCondition
                    ?.ph
                    ?.value,
            )
            measurementRepo.insert(
                Measurement(
                    id = "meas_ph",
                    gardenId = "garden-1",
                    property = MeasurementProperty.PH,
                    value = 6.5,
                    unit = QuantityUnit.PH,
                    measuredAt = KnownDate(LocalDate.of(2023, 11, 14)),
                    confidence = Confidence.HIGH,
                    createdAt = clock.nowMillis(),
                    areaId = null,
                    growingSpaceId = "space-1",
                    spatialObjectId = null,
                    plantInstanceId = null,
                    sourceId = null,
                    notes = null,
                ),
            )
            advanceUntilIdle()

            assertEquals(
                6.5,
                vm.uiState.value.evaluationReport
                    ?.spaceCondition
                    ?.ph
                    ?.value ?: 0.0,
                0.01,
            )

            val eval =
                requireNotNull(
                    vm.uiState.value.evaluationReport
                        ?.evaluations
                        ?.singleOrNull(),
                )
            vm.deferRecommendation(eval)
            advanceUntilIdle()

            val updatedEval =
                requireNotNull(
                    vm.uiState.value.evaluationReport
                        ?.evaluations
                        ?.singleOrNull(),
                )
            assertEquals(UserDecisionType.DEFERRED, updatedEval.latestDecisionType)
            val savedRec = recRepo.recommendationsSnapshot().single()
            assertNotNull(savedRec.expiresAt)
            assertTrue(savedRec.notes?.contains("Engine $RECOMMENDATION_RULE_VERSION") == true)
        }

    @Test
    fun selectCultivarForEvaluation_and_compare_selection_cap_at_three_work() =
        runTest(testDispatcher) {
            plantRepo.upsertPlantRecord(samplePlant("plant_tomato", "Tomato").copy(containerSuitable = false))
            plantRepo.upsertPlantRecord(samplePlant("plant_basil", "Basil"))
            plantRepo.upsertPlantRecord(samplePlant("plant_lettuce", "Lettuce"))
            plantRepo.upsertCultivarRecord(
                Cultivar("cv_giant", "plant_tomato", "Giant Vine", "Large", null, RecordStatus.ACTIVE, 1L, 1L),
            )
            plantRepo.upsertCultivarRecord(
                Cultivar("cv_dwarf", "plant_tomato", "Tiny Tim", "Dwarf pot", null, RecordStatus.ACTIVE, 1L, 1L),
            )
            writeRepo.upsertCultivarOverride(CultivarTraitOverride(cultivarId = "cv_giant", containerSuitable = false))
            writeRepo.upsertCultivarOverride(CultivarTraitOverride(cultivarId = "cv_dwarf", containerSuitable = true))

            val vm = buildViewModel()
            advanceUntilIdle()

            vm.selectCultivarForEvaluation("plant_tomato", "cv_giant")
            advanceUntilIdle()
            val tomatoEval =
                requireNotNull(
                    vm.uiState.value.evaluationReport
                        ?.evaluations
                        ?.firstOrNull { it.plant.id == "plant_tomato" },
                )
            assertEquals("cv_giant", tomatoEval.matchedCultivar?.id)

            vm.toggleCompareCandidate("plant_carrot")
            vm.toggleCompareCandidate("plant_tomato")
            vm.toggleCompareCandidate("plant_basil")
            vm.toggleCompareCandidate("plant_lettuce")
            assertEquals(listOf("plant_carrot", "plant_tomato", "plant_basil"), vm.uiState.value.compareCandidateIds)

            vm.openCompareSheet()
            assertTrue(vm.uiState.value.showCompareSheet)

            vm.dismissCompareSheet()
            assertEquals(false, vm.uiState.value.showCompareSheet)

            vm.clearCompareSelection()
            assertTrue(
                vm.uiState.value.compareCandidateIds
                    .isEmpty(),
            )
        }

    @Test
    fun buildPlanItems_resolves_cultivar_labels_and_respects_timezone_for_overdue() {
        val plan =
            Plan(
                id = "plan_cult",
                gardenId = "garden-1",
                planType = ActivityType.PLANTING,
                status = PlanningStatus.PLANNED,
                recordStatus = RecordStatus.ACTIVE,
                createdAt = 1L,
                updatedAt = 2L,
                plannedStart = KnownDate(LocalDate.of(2026, 6, 15)),
                plannedEnd = null,
                quantity = null,
                unit = null,
                priority = PlanningPriority.NORMAL,
                recurrence = null,
                notes = "Sow carrots",
            )
        val targets =
            listOf(
                PlanTarget("plan_cult", PlanTargetType.PLANT, "plant_carrot", completedAt = null, notes = "Carrot"),
                PlanTarget("plan_cult", PlanTargetType.CULTIVAR, "cult_nantes", completedAt = null, notes = "Nantes 2"),
                PlanTarget("plan_cult", PlanTargetType.CULTIVAR, "cult_blank", completedAt = null, notes = "  "),
            )
        val eveningUtcMillis = Instant.parse("2026-06-15T22:30:00Z").toEpochMilli()

        val utcItems =
            PlannerPlanSupport.buildPlanItems(
                plansWithTargets = listOf(plan to targets),
                spaces = emptyList(),
                plants = listOf(samplePlant("plant_carrot", "Carrot")),
                nowMillis = eveningUtcMillis,
            )
        assertEquals(listOf("Carrot", "Nantes 2", "cult_blank"), utcItems.single().targets.map { it.label })
        assertTrue(!utcItems.single().isOverdue)

        val aucklandItems =
            PlannerPlanSupport.buildPlanItems(
                plansWithTargets = listOf(plan to targets),
                spaces = emptyList(),
                plants = listOf(samplePlant("plant_carrot", "Carrot")),
                nowMillis = eveningUtcMillis,
                zoneId = ZoneId.of("Pacific/Auckland"),
            )
        assertTrue(aucklandItems.single().isOverdue)
    }

    @Test
    fun forwardPlan_generates_horizon_forecasts_filters_unplanned_opens_growHere_and_creates_plan() =
        runTest(testDispatcher) {
            spaceRepo.insert(
                GrowingSpace(
                    id = "space-2",
                    gardenId = "garden-1",
                    name = "Bed 2",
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
                ),
            )
            val vm = buildViewModel()
            advanceUntilIdle()

            vm.createCustomPlan(
                planType = ActivityType.PLANTING,
                notes = "Existing plan",
                targetSpaceIds = listOf("space-1"),
                targetPlantIds = emptyList(),
                priority = PlanningPriority.NORMAL,
            )
            advanceUntilIdle()

            vm.selectSection(PlannerSection.FORWARD_PLAN)
            advanceUntilIdle()

            val forecast3m = vm.uiState.value.forwardSpaceForecasts
            assertEquals(2, forecast3m.size)
            assertEquals(3, forecast3m.first().monthSlices.size)
            val space1Forecast = forecast3m.single { it.space.id == "space-1" }
            val space2Forecast = forecast3m.single { it.space.id == "space-2" }
            assertEquals(false, space1Forecast.isUnplanned)
            assertTrue(space2Forecast.isUnplanned)

            vm.setForwardHorizon(6)
            advanceUntilIdle()
            assertEquals(
                6,
                vm.uiState.value.forwardSpaceForecasts
                    .first()
                    .monthSlices.size,
            )

            vm.setForwardGroupBy(ForwardPlanGroupBy.BY_MONTH)
            assertEquals(ForwardPlanGroupBy.BY_MONTH, vm.uiState.value.forwardPlanGroupBy)
            vm.toggleForwardUnplannedOnly()
            assertTrue(vm.uiState.value.forwardUnplannedOnly)

            val firstSlice = space2Forecast.monthSlices.first()
            val topCrop = firstSlice.topEvaluations.first()
            vm.planForwardCrop("space-2", firstSlice.month, topCrop)
            advanceUntilIdle()
            assertEquals(2, planRepo.snapshot().size)

            vm.openGrowHereFor("space-2", firstSlice.month)
            advanceUntilIdle()
            assertEquals(PlannerSection.GROW_HERE, vm.uiState.value.activeSection)
            assertEquals("space-2", vm.uiState.value.selectedSpaceId)
            assertEquals(firstSlice.month, vm.uiState.value.selectedTargetMonth)
        }

    @Test
    fun override_populates_gardenFindings_pastDecisions_and_inspectRecommendationSnapshot() =
        runTest(testDispatcher) {
            val vm = buildViewModel()
            advanceUntilIdle()

            val eval =
                vm.uiState.value.evaluationReport
                    ?.evaluations
                    ?.single()!!

            vm.confirmOverrideAndCreatePlan(eval, "Sheltered cloche added")
            advanceUntilIdle()

            assertEquals(1, vm.uiState.value.pastDecisions.size)
            assertEquals(
                UserDecisionType.OVERRIDDEN,
                vm.uiState.value.pastDecisions
                    .single()
                    .decision.decisionType,
            )
            assertEquals(
                "Sheltered cloche added",
                vm.uiState.value.pastDecisions
                    .single()
                    .decision.reason,
            )
            assertTrue(
                vm.uiState.value.gardenFindings
                    .any { it.subjectId == "plant_carrot" },
            )

            val recId =
                vm.uiState.value.pastDecisions
                    .single()
                    .decision.recommendationId!!
            vm.inspectRecommendationSnapshot(recId)
            advanceUntilIdle()
            assertEquals(
                recId,
                vm.uiState.value.inspectedSnapshot
                    ?.recommendation
                    ?.id,
            )

            vm.dismissInspectedSnapshot()
            advanceUntilIdle()
            assertNull(vm.uiState.value.inspectedSnapshot)
        }

    @Test
    fun forwardPlan_sheet_inspection_cultivar_plan_and_defer_target_inspected_space_and_month() =
        runTest(testDispatcher) {
            spaceRepo.insert(
                GrowingSpace(
                    id = "space-2",
                    gardenId = "garden-1",
                    name = "Bed 2",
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
                ),
            )
            plantRepo.upsertCultivarRecord(
                Cultivar("cv_early", "plant_carrot", "Early Nantes", "Fast", null, RecordStatus.ACTIVE, 1L, 1L),
            )
            val vm = buildViewModel()
            advanceUntilIdle()

            vm.selectSection(PlannerSection.FORWARD_PLAN)
            advanceUntilIdle()

            val space2Slice =
                vm.uiState.value.forwardSpaceForecasts
                    .single { it.space.id == "space-2" }
                    .monthSlices
                    .first()
            val targetMonth = space2Slice.month
            val eval = space2Slice.topEvaluations.first()

            vm.openDetailSheet(evaluation = eval, spaceId = "space-2", targetMonth = targetMonth)
            assertEquals("space-2", vm.uiState.value.inspectedSpaceId)
            assertEquals(targetMonth, vm.uiState.value.inspectedTargetMonth)

            vm.selectCultivarForEvaluation(eval.plant.id, "cv_early")
            advanceUntilIdle()

            assertFalse(vm.uiState.value.isEvaluatingCultivar)
            assertEquals(
                "cv_early",
                vm.uiState.value.selectedEvaluation
                    ?.matchedCultivar
                    ?.id,
            )

            val updatedEval = requireNotNull(vm.uiState.value.selectedEvaluation)
            vm.acceptAndCreatePlan(updatedEval)
            advanceUntilIdle()

            val createdPlan = planRepo.snapshot().single()
            assertEquals(targetMonth, createdPlan.plannedStart?.date?.monthValue)
            assertTrue(
                planRepo.targetsSnapshot().any {
                    it.planId == createdPlan.id &&
                        it.targetType == PlanTargetType.GROWING_SPACE &&
                        it.targetId == "space-2"
                },
            )
            assertTrue(recRepo.recommendationsSnapshot().all { it.context == "growing_space:space-2" })

            vm.openDetailSheet(evaluation = updatedEval, spaceId = "space-2", targetMonth = targetMonth)
            vm.deferRecommendation(updatedEval)
            advanceUntilIdle()
            assertEquals(2, decisionRepo.snapshot().size)
            assertTrue(recRepo.recommendationsSnapshot().all { it.context == "growing_space:space-2" })

            vm.dismissDetailSheet()
            assertNull(vm.uiState.value.inspectedSpaceId)
            assertNull(vm.uiState.value.inspectedTargetMonth)
        }

    @Test
    fun forwardPlan_occupancy_counts_reconcile_when_plans_change() =
        runTest(testDispatcher) {
            val vm = buildViewModel()
            advanceUntilIdle()

            vm.selectSection(PlannerSection.FORWARD_PLAN)
            advanceUntilIdle()
            assertTrue(
                vm.uiState.value.forwardSpaceForecasts
                    .single()
                    .isUnplanned,
            )

            vm.createCustomPlan(
                planType = ActivityType.PLANTING,
                notes = "Sow carrots",
                targetSpaceIds = listOf("space-1"),
                targetPlantIds = emptyList(),
                priority = PlanningPriority.NORMAL,
            )
            advanceUntilIdle()

            val plannedForecast =
                vm.uiState.value.forwardSpaceForecasts
                    .single()
            assertEquals(1, plannedForecast.plannedCount)
            assertFalse(plannedForecast.isUnplanned)

            val planId = planRepo.snapshot().single().id
            vm.removePlan(planId)
            advanceUntilIdle()

            val archivedForecast =
                vm.uiState.value.forwardSpaceForecasts
                    .single()
            assertEquals(0, archivedForecast.plannedCount)
            assertTrue(archivedForecast.isUnplanned)
        }

    @Test
    fun switching_gardens_clears_transient_planner_selections() =
        runTest(testDispatcher) {
            val garden2 =
                Garden(
                    id = "garden-2",
                    name = "Terrace",
                    description = null,
                    countryCode = "ZA",
                    region = null,
                    locality = null,
                    latitude = null,
                    longitude = null,
                    timezone = null,
                    hemisphere = Hemisphere.SOUTHERN,
                    status = RecordStatus.ACTIVE,
                    createdAt = 2000L,
                    updatedAt = 2000L,
                )
            gardenRepo.insert(garden2)
            activeGardenRepo.setActiveGardenId("garden-1")

            val vm = buildViewModel()
            advanceUntilIdle()

            vm.selectTargetMonth(9)
            vm.toggleCompareCandidate("plant_carrot")
            val eval =
                vm.uiState.value.evaluationReport!!
                    .evaluations
                    .first()
            vm.openDetailSheet(eval, spaceId = "space-1", targetMonth = 9)
            assertEquals(9, vm.uiState.value.selectedTargetMonth)
            assertEquals(listOf("plant_carrot"), vm.uiState.value.compareCandidateIds)

            activeGardenRepo.setActiveGardenId("garden-2")
            advanceUntilIdle()

            assertNull(vm.uiState.value.selectedTargetMonth)
            assertTrue(
                vm.uiState.value.compareCandidateIds
                    .isEmpty(),
            )
            assertNull(vm.uiState.value.inspectedSpaceId)
            assertNull(vm.uiState.value.inspectedTargetMonth)
        }

    @Test
    fun toggleTargetCompletion_unchecks_and_buildPlanItems_resolves_archived_entities_and_fallbacks() {
        val archivedSpace =
            GrowingSpace(
                id = "space_arch",
                gardenId = "garden-1",
                name = "Old Frame",
                spaceType = GrowingSpaceType.RAISED_BED,
                status = RecordStatus.ARCHIVED,
                geometry = null,
                lengthMetres = 1.0,
                widthMetres = 1.0,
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
        val archivedPlant = samplePlant("plant_arch", "Old Parsnip").copy(status = RecordStatus.ARCHIVED)
        val archivedCultivar = Cultivar("cult_arch", "plant_arch", "Hollow Crown", null, null, RecordStatus.ARCHIVED, 1L, 1L)
        val archivedInstance =
            PlantInstance(
                id = "inst_arch",
                gardenId = "garden-1",
                plantId = "plant_arch",
                status = RecordStatus.ARCHIVED,
                cultivarId = null,
                growingSpaceId = null,
                spatialObjectId = null,
                name = "Row A",
                quantity = 1,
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
            )
        val archivedArea = Area("area_arch", "garden-1", "Orchard Zone", AreaType.ZONE, null, null, RecordStatus.ARCHIVED, 1L, 1L)
        val archivedObj =
            SpatialObject(
                id = "obj_arch",
                gardenId = "garden-1",
                objectType = InfrastructureType.WATER_SOURCE,
                geometry = Geometry.Point(Coordinate(1.0, 2.0)),
                status = RecordStatus.ARCHIVED,
                name = "North Tap",
                description = null,
                areaId = null,
                notes = null,
                createdAt = 1L,
                updatedAt = 1L,
            )
        val plan =
            Plan(
                id = "plan_targets",
                gardenId = "garden-1",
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
                notes = "Check targets",
            )
        val targets =
            listOf(
                PlanTarget("plan_targets", PlanTargetType.GROWING_SPACE, "space_arch", null, null),
                PlanTarget("plan_targets", PlanTargetType.PLANT, "plant_arch", null, null),
                PlanTarget("plan_targets", PlanTargetType.CULTIVAR, "cult_arch", null, null),
                PlanTarget("plan_targets", PlanTargetType.PLANT_INSTANCE, "inst_arch", null, null),
                PlanTarget("plan_targets", PlanTargetType.AREA, "area_arch", null, null),
                PlanTarget("plan_targets", PlanTargetType.SPATIAL_OBJECT, "obj_arch", null, null),
                PlanTarget("plan_targets", PlanTargetType.PLANT, "missing_plant", null, null),
            )
        val items =
            PlannerPlanSupport.buildPlanItems(
                plansWithTargets = listOf(plan to targets),
                spaces = listOf(archivedSpace),
                plants = listOf(archivedPlant),
                cultivars = listOf(archivedCultivar),
                plantInstances = listOf(archivedInstance),
                areas = listOf(archivedArea),
                spatialObjects = listOf(archivedObj),
                nowMillis = clock.nowMillis(),
            )
        val resolved = items.single().targets
        assertEquals(
            listOf("Old Frame", "Old Parsnip", "Hollow Crown", "Row A", "Orchard Zone", "North Tap", "Plant"),
            resolved.map { it.label },
        )
        assertEquals(listOf(false, false, false, false, false, false, true), resolved.map { it.isFallbackLabel })
    }

    @Test
    fun toggleTargetCompletion_unchecks_completed_target_and_reverts_plan_status() =
        runTest(testDispatcher) {
            val vm = buildViewModel()
            advanceUntilIdle()

            vm.createCustomPlan(
                planType = ActivityType.PLANTING,
                notes = "Toggle check",
                targetSpaceIds = listOf("space-1"),
                targetPlantIds = listOf("plant_carrot"),
                priority = PlanningPriority.NORMAL,
            )
            advanceUntilIdle()

            val planId = planRepo.snapshot().single().id
            val firstTarget =
                vm.uiState.value.plans
                    .single()
                    .targets
                    .first()
                    .target
            vm.toggleTargetCompletion(
                vm.uiState.value.plans
                    .single(),
                firstTarget,
            )
            advanceUntilIdle()
            assertEquals(PlanningStatus.PARTIALLY_COMPLETED, planRepo.getPlan(planId)?.status)

            val completedFirstTarget =
                vm.uiState.value.plans
                    .single()
                    .targets
                    .first { it.target.targetId == firstTarget.targetId }
                    .target
            vm.toggleTargetCompletion(
                vm.uiState.value.plans
                    .single(),
                completedFirstTarget,
            )
            advanceUntilIdle()
            assertEquals(PlanningStatus.PLANNED, planRepo.getPlan(planId)?.status)
        }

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
            family = "Apiaceae",
            lifecycle = null,
            description = null,
            status = RecordStatus.ACTIVE,
            createdAt = 1000L,
            updatedAt = 1000L,
            growthRate = null,
            supportRequirement = null,
            lightRequirement = LightRequirement.FULL_SUN,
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
        )
}
