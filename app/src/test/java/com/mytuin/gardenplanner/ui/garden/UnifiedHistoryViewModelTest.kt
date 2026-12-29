package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.HarvestLoss
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.Source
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
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossCause
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossSeverity
import com.mytuin.gardenplanner.domain.vocabulary.HarvestSizeCategory
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationReasonType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationSubjectType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceType
import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension
import com.mytuin.gardenplanner.domain.vocabulary.UserDecisionType
import com.mytuin.gardenplanner.testdoubles.FakeActiveGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeActivityRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeDisplayPreferencesRepository
import com.mytuin.gardenplanner.testdoubles.FakeExperimentRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestLossRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestRepository
import com.mytuin.gardenplanner.testdoubles.FakeMeasurementRepository
import com.mytuin.gardenplanner.testdoubles.FakeObservationRepository
import com.mytuin.gardenplanner.testdoubles.FakePlanRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantRepository
import com.mytuin.gardenplanner.testdoubles.FakeProblemRepository
import com.mytuin.gardenplanner.testdoubles.FakeRecommendationRepository
import com.mytuin.gardenplanner.testdoubles.FakeSourceRepository
import com.mytuin.gardenplanner.testdoubles.FakeUserDecisionRepository
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UnifiedHistoryViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    private lateinit var gardenRepo: FakeGardenRepository
    private lateinit var spaceRepo: FakeGrowingSpaceRepository
    private lateinit var plantInstanceRepo: FakePlantInstanceRepository
    private lateinit var plantRepo: FakePlantRepository
    private lateinit var activityRepo: FakeActivityRepository
    private lateinit var observationRepo: FakeObservationRepository
    private lateinit var harvestRepo: FakeHarvestRepository
    private lateinit var harvestLossRepo: FakeHarvestLossRepository
    private lateinit var measurementRepo: FakeMeasurementRepository
    private lateinit var planRepo: FakePlanRepository
    private lateinit var experimentRepo: FakeExperimentRepository
    private lateinit var problemRepo: FakeProblemRepository
    private lateinit var recRepo: FakeRecommendationRepository
    private lateinit var decisionRepo: FakeUserDecisionRepository
    private lateinit var sourceRepo: FakeSourceRepository
    private val displayPrefsRepo = FakeDisplayPreferencesRepository()
    private val clock = FakeClock(Instant.parse("2026-04-10T10:00:00Z").toEpochMilli())

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        gardenRepo = FakeGardenRepository()
        spaceRepo = FakeGrowingSpaceRepository()
        plantInstanceRepo = FakePlantInstanceRepository()
        plantRepo = FakePlantRepository(initialPlants = listOf(samplePlant("p_tomato", "Tomato")))
        activityRepo = FakeActivityRepository()
        observationRepo = FakeObservationRepository()
        harvestRepo = FakeHarvestRepository()
        harvestLossRepo = FakeHarvestLossRepository()
        measurementRepo = FakeMeasurementRepository()
        planRepo = FakePlanRepository()
        experimentRepo = FakeExperimentRepository()
        problemRepo = FakeProblemRepository()
        recRepo = FakeRecommendationRepository()
        decisionRepo = FakeUserDecisionRepository()
        sourceRepo = FakeSourceRepository()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun buildVm(): UnifiedHistoryViewModel {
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
                sourceRepository = sourceRepo,
                problemRepository = problemRepo,
                experimentRepository = experimentRepo,
                clock = clock,
            )
        return UnifiedHistoryViewModel(
            observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
            growingSpaceRepository = spaceRepo,
            plantInstanceRepository = plantInstanceRepo,
            plantRepository = plantRepo,
            activityRepository = activityRepo,
            observationRepository = observationRepo,
            harvestRepository = harvestRepo,
            harvestLossRepository = harvestLossRepo,
            measurementRepository = measurementRepo,
            planRepository = planRepo,
            experimentRepository = experimentRepo,
            observeGardenFindings = observeGardenFindings,
            observeRecommendationHistory = observeRecommendationHistory,
            displayPreferencesRepository = displayPrefsRepo,
            sourceRepository = sourceRepo,
        ).also { it.computeDispatcher = dispatcher }
    }

    @Test
    fun emits_NoGarden_without_active_garden() =
        runTest(dispatcher) {
            val vm = buildVm()
            val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()
            assertEquals(UnifiedHistoryUiState.NoGarden, vm.uiState.value)
            job.cancel()
        }

    @Test
    fun merges_all_record_types_and_filters_by_category_year_space_plant_search_and_archived() =
        runTest(dispatcher) {
            seedHistoryRecords()
            val vm = buildVm()
            val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()

            val initial = vm.uiState.value as UnifiedHistoryUiState.Ready
            assertEquals(7, initial.totalCount)
            assertEquals(listOf(2026, 2025), initial.availableYears)

            vm.selectCategory(UnifiedHistoryCategory.SOIL)
            testScheduler.advanceUntilIdle()
            assertEquals(2, (vm.uiState.value as UnifiedHistoryUiState.Ready).totalCount)

            vm.selectCategory(UnifiedHistoryCategory.ALL)
            vm.selectYear(2025)
            testScheduler.advanceUntilIdle()
            assertEquals(1, (vm.uiState.value as UnifiedHistoryUiState.Ready).totalCount)

            vm.selectYear(null)
            vm.selectSpace("s_1")
            vm.selectPlant("p_tomato")
            vm.setSearchQuery("ripe")
            testScheduler.advanceUntilIdle()
            val searched = vm.uiState.value as UnifiedHistoryUiState.Ready
            assertEquals(1, searched.totalCount)
            assertTrue(
                searched.yearGroups
                    .single()
                    .items
                    .single()
                    .kind is UnifiedHistoryKind.HarvestEntry,
            )

            vm.selectSpace(null)
            vm.selectPlant(null)
            vm.setSearchQuery("")
            vm.setIncludeArchived(true)
            testScheduler.advanceUntilIdle()
            assertEquals(8, (vm.uiState.value as UnifiedHistoryUiState.Ready).totalCount)
            job.cancel()
        }

    @Test
    fun includes_decisions_recommendations_experiments_findings_and_snapshot_inspection() =
        runTest(dispatcher) {
            seedHistoryRecords()
            recRepo.insertRecommendation(
                Recommendation(
                    id = "rec_1",
                    gardenId = "g_1",
                    createdAt = Instant.parse("2026-03-10T09:00:00Z").toEpochMilli(),
                    subjectType = RecommendationSubjectType.PLANT,
                    subjectId = "p_tomato",
                    recommendationType = ActivityType.PLANTING,
                    status = RecommendationStatus.NOT_RECOMMENDED,
                    confidence = Confidence.HIGH,
                    overallResult = "Early frost risk",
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
                    notes = "Cold nights expected",
                ),
            )
            recRepo.insertRecommendation(
                Recommendation(
                    id = "rec_standalone",
                    gardenId = "g_1",
                    createdAt = Instant.parse("2026-03-11T09:00:00Z").toEpochMilli(),
                    subjectType = RecommendationSubjectType.PLANT,
                    subjectId = "p_tomato",
                    recommendationType = ActivityType.PLANTING,
                    status = RecommendationStatus.RECOMMENDED,
                    confidence = Confidence.MODERATE,
                    overallResult = "Great sunlight",
                    expiresAt = null,
                    context = "growing_space:s_1",
                    notes = null,
                ),
            )
            decisionRepo.insert(
                UserDecision(
                    id = "dec_1",
                    gardenId = "g_1",
                    decisionType = UserDecisionType.OVERRIDDEN,
                    decidedAt = Instant.parse("2026-03-12T09:00:00Z").toEpochMilli(),
                    createdAt = Instant.parse("2026-03-12T09:00:00Z").toEpochMilli(),
                    recommendationId = "rec_1",
                    planId = "plan_1",
                    reason = "Using row cover tunnel",
                    notes = null,
                ),
            )
            experimentRepo.insert(
                Experiment(
                    id = "exp_1",
                    gardenId = "g_1",
                    name = "Basalt Mulch Trial",
                    question = "Does rock dust hold soil moisture?",
                    status = ExperimentStatus.COMPLETED,
                    createdAt = Instant.parse("2026-03-05T08:00:00Z").toEpochMilli(),
                    updatedAt = Instant.parse("2026-03-20T08:00:00Z").toEpochMilli(),
                    hypothesis = "Higher retention in summer",
                    startDate = KnownDate(LocalDate.of(2026, 3, 5)),
                    endDate = KnownDate(LocalDate.of(2026, 3, 20)),
                    notes = "Garden conclusion: Straw outperformed basalt mulch.",
                ),
            )

            val vm = buildVm()
            val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()

            val ready = vm.uiState.value as UnifiedHistoryUiState.Ready
            assertTrue(ready.findings.isNotEmpty())

            vm.selectCategory(UnifiedHistoryCategory.DECISIONS)
            testScheduler.advanceUntilIdle()
            val decisionState = vm.uiState.value as UnifiedHistoryUiState.Ready
            assertEquals(2, decisionState.totalCount)

            vm.setSearchQuery("tunnel")
            testScheduler.advanceUntilIdle()
            val overrideMatch = vm.uiState.value as UnifiedHistoryUiState.Ready
            assertEquals(1, overrideMatch.totalCount)
            assertTrue(
                overrideMatch.yearGroups
                    .single()
                    .items
                    .single()
                    .kind is UnifiedHistoryKind.DecisionEntry,
            )

            vm.selectCategory(UnifiedHistoryCategory.EXPERIMENTS)
            vm.setSearchQuery("rock dust")
            testScheduler.advanceUntilIdle()
            val expState = vm.uiState.value as UnifiedHistoryUiState.Ready
            assertEquals(1, expState.totalCount)
            assertTrue(
                expState.yearGroups
                    .single()
                    .items
                    .single()
                    .kind is UnifiedHistoryKind.ExperimentEntry,
            )

            vm.inspectRecommendation("rec_1")
            testScheduler.advanceUntilIdle()
            val snapshotState = vm.uiState.value as UnifiedHistoryUiState.Ready
            assertEquals("rec_1", snapshotState.inspectedSnapshot?.recommendation?.id)
            assertEquals(1, snapshotState.inspectedSnapshot?.factors?.size)
            assertEquals(1, snapshotState.inspectedSnapshot?.decisions?.size)

            vm.dismissRecommendationSnapshot()
            testScheduler.advanceUntilIdle()
            assertEquals(null, (vm.uiState.value as UnifiedHistoryUiState.Ready).inspectedSnapshot)
            job.cancel()
        }

    @Test
    fun resolves_measurement_source_title_and_status_and_matches_source_search_query() =
        runTest(dispatcher) {
            seedHistoryRecords()
            sourceRepo.insert(
                Source(
                    id = "src_meter_1",
                    sourceType = SourceType.EXTENSION_SERVICE,
                    status = SourceStatus.PARTIALLY_VERIFIED,
                    createdAt = 10L,
                    title = "Extension Calibration Protocol",
                    authorOrOrganisation = "AgriLab",
                    publicationDate = null,
                    accessDate = null,
                    url = null,
                    geographicScope = null,
                    hemisphere = null,
                    context = null,
                    notes = null,
                ),
            )
            measurementRepo.insert(
                Measurement(
                    id = "meas_cited",
                    gardenId = "g_1",
                    property = MeasurementProperty.MOISTURE,
                    value = 42.0,
                    unit = QuantityUnit.PERCENT,
                    measuredAt = KnownDate(LocalDate.of(2026, 2, 10)),
                    confidence = Confidence.HIGH,
                    createdAt = 1L,
                    areaId = null,
                    growingSpaceId = "s_1",
                    spatialObjectId = null,
                    plantInstanceId = null,
                    sourceId = "src_meter_1",
                    notes = "Morning reading",
                ),
            )

            val vm = buildVm()
            val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()

            vm.setSearchQuery("Calibration Protocol")
            testScheduler.advanceUntilIdle()

            val ready = vm.uiState.value as UnifiedHistoryUiState.Ready
            assertEquals(1, ready.totalCount)
            val entry =
                ready.yearGroups
                    .single()
                    .items
                    .single()
                    .kind as UnifiedHistoryKind.MeasurementEntry
            assertEquals("src_meter_1", entry.sourceId)
            assertEquals("Extension Calibration Protocol", entry.sourceTitle)
            assertEquals(SourceStatus.PARTIALLY_VERIFIED, entry.sourceStatus)
            job.cancel()
        }

    @Test
    fun setSearchQuery_and_selectYear_do_not_resubscribe_upstream_daos() =
        runTest(dispatcher) {
            seedHistoryRecords()
            val activitySubscriptions = AtomicInteger(0)
            val countingActivityRepo =
                object : com.mytuin.gardenplanner.domain.repository.ActivityRepository by activityRepo {
                    override fun observeActivitiesInGarden(
                        gardenId: String,
                        includeArchived: Boolean,
                    ) = activityRepo
                        .observeActivitiesInGarden(gardenId, includeArchived)
                        .onStart { activitySubscriptions.incrementAndGet() }
                }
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
                    sourceRepository = sourceRepo,
                    problemRepository = problemRepo,
                    experimentRepository = experimentRepo,
                    clock = clock,
                )
            val vm =
                UnifiedHistoryViewModel(
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    growingSpaceRepository = spaceRepo,
                    plantInstanceRepository = plantInstanceRepo,
                    plantRepository = plantRepo,
                    activityRepository = countingActivityRepo,
                    observationRepository = observationRepo,
                    harvestRepository = harvestRepo,
                    harvestLossRepository = harvestLossRepo,
                    measurementRepository = measurementRepo,
                    planRepository = planRepo,
                    experimentRepository = experimentRepo,
                    observeGardenFindings = observeGardenFindings,
                    observeRecommendationHistory = observeRecommendationHistory,
                    displayPreferencesRepository = displayPrefsRepo,
                    sourceRepository = sourceRepo,
                ).also { it.computeDispatcher = dispatcher }

            val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            testScheduler.advanceUntilIdle()
            assertEquals(1, activitySubscriptions.get())

            vm.setSearchQuery("ripe")
            vm.selectYear(2026)
            vm.selectSpace("s_1")
            vm.selectPlant("p_tomato")
            testScheduler.advanceUntilIdle()
            assertEquals(1, activitySubscriptions.get())

            // Changing includeArchived must resubscribe with the new SQL query flag
            vm.setIncludeArchived(true)
            testScheduler.advanceUntilIdle()
            assertEquals(2, activitySubscriptions.get())
            job.cancel()
        }

    private suspend fun seedHistoryRecords() {
        gardenRepo.insert(
            Garden("g_1", "Plot", null, "ZA", null, null, null, null, "UTC", Hemisphere.SOUTHERN, RecordStatus.ACTIVE, 1L, 1L),
        )
        spaceRepo.insert(
            GrowingSpace(
                "s_1",
                "g_1",
                "Bed A",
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
        plantInstanceRepo.insert(
            PlantInstance(
                "pi_1",
                "g_1",
                "p_tomato",
                RecordStatus.ACTIVE,
                null,
                "s_1",
                null,
                "Roma",
                4,
                null,
                KnownDate(LocalDate.of(2026, 1, 15)),
                null,
                null,
                null,
                PlantInstanceLifecycle.PLANTED,
                null,
                "Spring bed",
                1L,
                1L,
            ),
        )
        activityRepo.insert(
            Activity(
                "act_soil",
                "g_1",
                ActivityType.SOIL_WORK,
                Instant.parse("2025-11-10T09:00:00Z").toEpochMilli(),
                1L,
                null,
                "s_1",
                null,
                null,
                null,
                null,
                null,
                ActivityDetail.SoilWork(null),
                DataOrigin.USER_CREATED,
                RecordStatus.ACTIVE,
                "Forked compost",
            ),
        )
        activityRepo.insert(
            Activity(
                "act_arch",
                "g_1",
                ActivityType.WATERING,
                Instant.parse("2026-02-01T09:00:00Z").toEpochMilli(),
                1L,
                null,
                "s_1",
                null,
                null,
                null,
                null,
                null,
                ActivityDetail.Watering(null),
                DataOrigin.USER_CREATED,
                RecordStatus.ARCHIVED,
                "Archived soak",
            ),
        )
        observationRepo.insert(
            Observation(
                "obs_1",
                "act_obs_linked",
                "g_1",
                Instant.parse("2026-02-05T10:00:00Z").toEpochMilli(),
                ObservationType.PLANT,
                Confidence.HIGH,
                1L,
                null,
                "s_1",
                null,
                "pi_1",
                null,
                "Strong stems",
            ),
        )
        harvestRepo.insert(
            Harvest(
                "har_1",
                "act_har_linked",
                "g_1",
                KnownDate(LocalDate.of(2026, 3, 1)),
                3.2,
                QuantityUnit.KILOGRAM,
                1L,
                HarvestSizeCategory.LARGE,
                "pi_1",
                "s_1",
                "First ripe picking",
            ),
        )
        harvestLossRepo.insert(
            HarvestLoss(
                "loss_1",
                "g_1",
                KnownDate(LocalDate.of(2026, 3, 2)),
                0.4,
                QuantityUnit.KILOGRAM,
                1L,
                null,
                HarvestLossCause.PEST,
                HarvestLossSeverity.MINOR,
                "pi_1",
                "s_1",
                "Bird pecked",
            ),
        )
        measurementRepo.insert(
            Measurement(
                "meas_1",
                "g_1",
                MeasurementProperty.PH,
                6.4,
                QuantityUnit.PH,
                KnownDate(LocalDate.of(2026, 1, 5)),
                Confidence.HIGH,
                1L,
                null,
                "s_1",
                null,
                null,
                null,
                "pH probe",
            ),
        )
        planRepo.insert(
            Plan(
                "plan_1",
                "g_1",
                ActivityType.PRUNING,
                PlanningStatus.PLANNED,
                RecordStatus.ACTIVE,
                1L,
                1L,
                KnownDate(LocalDate.of(2026, 4, 1)),
                null,
                null,
                null,
                PlanningPriority.NORMAL,
                "Pinch suckers",
                null,
            ),
        )
    }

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
    )
}
