package com.mytuin.gardenplanner.ui.planner

import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.recommendation.Recommendation
import com.mytuin.gardenplanner.domain.model.recommendation.RecommendationFactor
import com.mytuin.gardenplanner.domain.model.recommendation.UserDecision
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.recommendation.ObserveGardenFindings
import com.mytuin.gardenplanner.domain.usecases.recommendation.ObserveRecommendationHistory
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationReasonType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationSubjectType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension
import com.mytuin.gardenplanner.domain.vocabulary.UserDecisionType
import com.mytuin.gardenplanner.testdoubles.FakeActiveGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeDisplayPreferencesRepository
import com.mytuin.gardenplanner.testdoubles.FakeExperimentRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestLossRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestRepository
import com.mytuin.gardenplanner.testdoubles.FakeMeasurementRepository
import com.mytuin.gardenplanner.testdoubles.FakePlanRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantRepository
import com.mytuin.gardenplanner.testdoubles.FakeProblemRepository
import com.mytuin.gardenplanner.testdoubles.FakeRecommendationRepository
import com.mytuin.gardenplanner.testdoubles.FakeSourceRepository
import com.mytuin.gardenplanner.testdoubles.FakeUserDecisionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DecisionHistoryViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val clock = FakeClock(50_000L)

    private lateinit var gardenRepo: FakeGardenRepository
    private lateinit var spaceRepo: FakeGrowingSpaceRepository
    private lateinit var plantRepo: FakePlantRepository
    private lateinit var experimentRepo: FakeExperimentRepository
    private lateinit var recRepo: FakeRecommendationRepository
    private lateinit var decisionRepo: FakeUserDecisionRepository
    private lateinit var planRepo: FakePlanRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        gardenRepo = FakeGardenRepository()
        spaceRepo = FakeGrowingSpaceRepository()
        plantRepo = FakePlantRepository(initialPlants = listOf(samplePlant("p_tomato", "Tomato")))
        experimentRepo = FakeExperimentRepository()
        recRepo = FakeRecommendationRepository()
        decisionRepo = FakeUserDecisionRepository()
        planRepo = FakePlanRepository()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun buildVm(): DecisionHistoryViewModel {
        val findingsUseCase =
            ObserveGardenFindings(
                gardenRepository = gardenRepo,
                growingSpaceRepository = spaceRepo,
                plantRepository = plantRepo,
                plantInstanceRepository = FakePlantInstanceRepository(),
                harvestRepository = FakeHarvestRepository(),
                harvestLossRepository = FakeHarvestLossRepository(),
                measurementRepository = FakeMeasurementRepository(),
                problemRepository = FakeProblemRepository(),
                experimentRepository = experimentRepo,
                recommendationRepository = recRepo,
                userDecisionRepository = decisionRepo,
                planRepository = planRepo,
                displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                clock = clock,
            )
        val historyUseCase =
            ObserveRecommendationHistory(
                recommendationRepository = recRepo,
                userDecisionRepository = decisionRepo,
                planRepository = planRepo,
                growingSpaceRepository = spaceRepo,
                plantRepository = plantRepo,
                sourceRepository = FakeSourceRepository(),
                problemRepository = FakeProblemRepository(),
                experimentRepository = experimentRepo,
                clock = clock,
            )
        return DecisionHistoryViewModel(
            observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
            observeGardenFindings = findingsUseCase,
            observeRecommendationHistory = historyUseCase,
            clock = clock,
        ).also { it.computeDispatcher = dispatcher }
    }

    @Test
    fun emits_NoGarden_when_no_active_garden() =
        runTest(dispatcher) {
            val vm = buildVm()
            val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()
            assertEquals(DecisionHistoryUiState.NoGarden, vm.uiState.value)
            job.cancel()
        }

    @Test
    fun switches_tabs_filters_decisions_and_inspects_snapshots() =
        runTest(dispatcher) {
            gardenRepo.insert(
                Garden("g_1", "Plot", null, "ZA", null, null, null, null, "UTC", Hemisphere.SOUTHERN, RecordStatus.ACTIVE, 1L, 1L),
            )
            spaceRepo.insert(sampleSpace("s_1", "Bed A"))
            planRepo.insert(
                Plan(
                    id = "plan_1",
                    gardenId = "g_1",
                    planType = ActivityType.PLANTING,
                    status = PlanningStatus.PLANNED,
                    recordStatus = RecordStatus.ACTIVE,
                    createdAt = 1_000L,
                    updatedAt = 1_000L,
                    plannedStart = null,
                    plannedEnd = null,
                    quantity = null,
                    unit = null,
                    priority = PlanningPriority.NORMAL,
                    recurrence = null,
                    notes = null,
                ),
            )
            recRepo.insertRecommendation(
                Recommendation(
                    id = "rec_1",
                    gardenId = "g_1",
                    createdAt = 2_000L,
                    subjectType = RecommendationSubjectType.PLANT,
                    subjectId = "p_tomato",
                    recommendationType = ActivityType.PLANTING,
                    status = RecommendationStatus.NOT_RECOMMENDED,
                    confidence = Confidence.HIGH,
                    overallResult = "Early frost warning",
                    expiresAt = null,
                    context = "growing_space:s_1",
                    notes = null,
                ),
            )
            recRepo.insertFactor(
                RecommendationFactor(
                    id = "rf_1",
                    recommendationId = "rec_1",
                    dimension = SuitabilityDimension.TEMPERATURE,
                    result = RecommendationFactorResult.POOR,
                    confidence = Confidence.HIGH,
                    weight = 1.0,
                    reasonType = RecommendationReasonType.TEMPERATURE_CONSTRAINT,
                    notes = "Minimum 2C expected",
                ),
            )
            decisionRepo.insert(
                UserDecision(
                    id = "dec_override",
                    gardenId = "g_1",
                    decisionType = UserDecisionType.OVERRIDDEN,
                    decidedAt = 3_000L,
                    createdAt = 3_000L,
                    recommendationId = "rec_1",
                    planId = "plan_1",
                    reason = "Insulated fleece cloche",
                    notes = null,
                ),
            )
            decisionRepo.insert(
                UserDecision(
                    id = "dec_accept",
                    gardenId = "g_1",
                    decisionType = UserDecisionType.ACCEPTED,
                    decidedAt = 2_500L,
                    createdAt = 2_500L,
                    recommendationId = "rec_1",
                    planId = null,
                    reason = null,
                    notes = null,
                ),
            )
            decisionRepo.insert(
                UserDecision(
                    id = "dec_defer",
                    gardenId = "g_1",
                    decisionType = UserDecisionType.DEFERRED,
                    decidedAt = 2_200L,
                    createdAt = 2_200L,
                    recommendationId = "rec_1",
                    planId = null,
                    reason = null,
                    notes = null,
                ),
            )
            experimentRepo.insert(
                Experiment(
                    id = "exp_1",
                    gardenId = "g_1",
                    name = "Cloche Warmth",
                    question = "Does cloche protect night lows?",
                    status = ExperimentStatus.COMPLETED,
                    createdAt = 500L,
                    updatedAt = 4_000L,
                    hypothesis = null,
                    startDate = null,
                    endDate = null,
                    notes = "Garden conclusion: Added 3C overnight buffer.",
                ),
            )

            val vm = buildVm()
            val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()

            val initial = vm.uiState.value as DecisionHistoryUiState.Ready
            assertEquals(DecisionHistoryTab.FINDINGS, initial.activeTab)
            assertEquals(2, initial.findings.size)
            assertEquals(3, initial.decisions.size)
            assertEquals(1, initial.recommendations.size)

            vm.selectTab(DecisionHistoryTab.DECISIONS)
            vm.selectDecisionFilter(DecisionHistoryFilter.OVERRIDDEN)
            testScheduler.advanceUntilIdle()
            val overriddenState = vm.uiState.value as DecisionHistoryUiState.Ready
            assertEquals(DecisionHistoryTab.DECISIONS, overriddenState.activeTab)
            assertEquals(1, overriddenState.decisions.size)
            assertEquals(
                "dec_override",
                overriddenState.decisions
                    .single()
                    .decision.id,
            )

            vm.selectDecisionFilter(DecisionHistoryFilter.ACCEPTED)
            testScheduler.advanceUntilIdle()
            assertEquals(
                listOf("dec_accept"),
                (vm.uiState.value as DecisionHistoryUiState.Ready).decisions.map { it.decision.id },
            )

            vm.selectDecisionFilter(DecisionHistoryFilter.DECLINED_DEFERRED)
            testScheduler.advanceUntilIdle()
            assertEquals(
                listOf("dec_defer"),
                (vm.uiState.value as DecisionHistoryUiState.Ready).decisions.map { it.decision.id },
            )

            vm.selectTab(DecisionHistoryTab.ASSESSMENTS)
            vm.inspectRecommendation("rec_1")
            testScheduler.advanceUntilIdle()
            val withSnapshot = vm.uiState.value as DecisionHistoryUiState.Ready
            assertEquals(DecisionHistoryTab.ASSESSMENTS, withSnapshot.activeTab)
            assertTrue(withSnapshot.inspectedSnapshot?.factors?.size == 1)

            vm.dismissSnapshot()
            testScheduler.advanceUntilIdle()
            assertNull((vm.uiState.value as DecisionHistoryUiState.Ready).inspectedSnapshot)
            job.cancel()
        }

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
