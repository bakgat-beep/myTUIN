package com.mytuin.gardenplanner.domain.usecases.recommendation

import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GardenPlantPreference
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.SoilRecord
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.recommendation.Recommendation
import com.mytuin.gardenplanner.domain.model.recommendation.UserDecision
import com.mytuin.gardenplanner.domain.recommendations.PLANT_KNOWLEDGE_VERSION
import com.mytuin.gardenplanner.domain.recommendations.RecommendationEngine
import com.mytuin.gardenplanner.domain.recommendations.RecommendationRuleRegistry
import com.mytuin.gardenplanner.domain.recommendations.SoilProfileEstimator
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.GardenPlantPreferenceKind
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.InfrastructureType
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationSubjectType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.UserDecisionType
import com.mytuin.gardenplanner.testdoubles.FakeActivityRepository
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
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceHistoryRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantRepository
import com.mytuin.gardenplanner.testdoubles.FakeProblemRepository
import com.mytuin.gardenplanner.testdoubles.FakeRecommendationRepository
import com.mytuin.gardenplanner.testdoubles.FakeRotationGroupRepository
import com.mytuin.gardenplanner.testdoubles.FakeSoilRecordRepository
import com.mytuin.gardenplanner.testdoubles.FakeSpatialObjectRepository
import com.mytuin.gardenplanner.testdoubles.FakeUserDecisionRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EvaluateSpaceRecommendationsTest {
    private val clock = FakeClock(1_700_000_000_000L)

    @Test
    fun loads_cultivarOverrides_computes_dynamic_knowledgeVersion_and_propagates_decisions() =
        runTest {
            val gardenRepo =
                FakeGardenRepository().apply {
                    insert(
                        Garden(
                            id = "g1",
                            name = "Plot",
                            description = null,
                            countryCode = "NL",
                            region = null,
                            locality = null,
                            latitude = null,
                            longitude = null,
                            timezone = null,
                            hemisphere = Hemisphere.NORTHERN,
                            status = RecordStatus.ACTIVE,
                            createdAt = 1L,
                            updatedAt = 1L,
                        ),
                    )
                }
            val spaceRepo =
                FakeGrowingSpaceRepository().apply {
                    insert(
                        GrowingSpace(
                            id = "pot1",
                            gardenId = "g1",
                            name = "Balcony Pot",
                            spaceType = GrowingSpaceType.POT,
                            status = RecordStatus.ACTIVE,
                            geometry = null,
                            lengthMetres = null,
                            widthMetres = null,
                            heightMetres = null,
                            diameterMetres = 0.4,
                            areaSquareMetres = null,
                            volumeCubicMetres = null,
                            description = null,
                            areaId = null,
                            notes = null,
                            createdAt = 1L,
                            updatedAt = 1L,
                        ),
                    )
                }
            val plantRepo =
                FakePlantRepository(
                    initialPlants =
                        listOf(
                            samplePlant("p_tom", "Tomato", containerSuitable = false, origin = DataOrigin.USER_CREATED),
                        ),
                    initialCultivars =
                        listOf(
                            Cultivar("cv_patio", "p_tom", "Tiny Tim", "Compact pot tomato", null, RecordStatus.ACTIVE, 1L, 1L),
                            Cultivar("cv_beef", "p_tom", "Brandywine", "Large vine", null, RecordStatus.ACTIVE, 1L, 1L),
                        ),
                )
            val writeRepo =
                FakePlantKnowledgeWriteRepository(
                    plantRepository = plantRepo,
                    initialOverrides =
                        listOf(
                            CultivarTraitOverride(cultivarId = "cv_patio", containerSuitable = true),
                            CultivarTraitOverride(cultivarId = "cv_beef", containerSuitable = false),
                        ),
                )
            val recRepo = FakeRecommendationRepository()
            val decRepo = FakeUserDecisionRepository()
            val pastTime = clock.nowMillis() - 40L * 86_400_000L
            recRepo.insertRecommendation(
                Recommendation(
                    id = "rec_old",
                    gardenId = "g1",
                    createdAt = pastTime,
                    subjectType = RecommendationSubjectType.PLANT,
                    subjectId = "p_tom",
                    recommendationType = ActivityType.PLANTING,
                    status = RecommendationStatus.POSSIBLE,
                    confidence = Confidence.MODERATE,
                    overallResult = "possible",
                    expiresAt = pastTime + 30L * 86_400_000L,
                    context = "growing_space:pot1",
                    notes = null,
                ),
            )
            decRepo.insert(
                UserDecision(
                    id = "dec_old",
                    gardenId = "g1",
                    decisionType = UserDecisionType.ACCEPTED,
                    decidedAt = pastTime,
                    createdAt = pastTime,
                    recommendationId = "rec_old",
                    planId = null,
                    reason = null,
                    notes = null,
                ),
            )

            val measurementRepo = FakeMeasurementRepository()
            val useCase =
                EvaluateSpaceRecommendations(
                    gardenRepository = gardenRepo,
                    areaRepository =
                        com.mytuin.gardenplanner.testdoubles
                            .FakeAreaRepository(),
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
                    spatialObjectRepository = FakeSpatialObjectRepository(),
                    gardenPreferenceRepository = FakeGardenPreferenceRepository(),
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    activityRepository = FakeActivityRepository(),
                    experimentRepository = FakeExperimentRepository(),
                    recommendationRepository = recRepo,
                    userDecisionRepository = decRepo,
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    engine = RecommendationEngine(SoilProfileEstimator()),
                    clock = clock,
                )

            val report = useCase("g1", "pot1")
            val eval = requireNotNull(report?.evaluations?.singleOrNull())
            assertNotEquals(PLANT_KNOWLEDGE_VERSION, report?.knowledgeVersion)
            assertEquals("cv_patio", eval.matchedCultivar?.id)
            assertTrue(eval.cultivarRuleApplied)
            assertEquals(UserDecisionType.ACCEPTED, eval.latestDecisionType)
            assertTrue(eval.latestDecisionExpired)

            val forced = useCase.evaluatePlantCultivarInSpace("g1", "pot1", "p_tom", "cv_beef")
            assertEquals("cv_beef", forced?.matchedCultivar?.id)

            val seqBefore = useCase.observeSpaceEvaluationTriggers("g1").first()
            decRepo.insert(
                UserDecision(
                    id = "dec_new",
                    gardenId = "g1",
                    decisionType = UserDecisionType.DEFERRED,
                    decidedAt = clock.nowMillis(),
                    createdAt = clock.nowMillis(),
                    recommendationId = "rec_old",
                    planId = null,
                    reason = null,
                    notes = null,
                ),
            )
            val seqAfter = useCase.observeSpaceEvaluationTriggers("g1").first()
            assertTrue(seqAfter >= seqBefore)
        }

    @Test
    fun observeSpaceEvaluationTriggers_reacts_to_soil_activity_spatial_preference_and_cultivar_changes() =
        runTest {
            val gardenRepo = FakeGardenRepository()
            val plantRepo =
                FakePlantRepository(
                    initialPlants = listOf(samplePlant("p1", "Basil", containerSuitable = true, origin = DataOrigin.USER_CREATED)),
                )
            val soilRepo = FakeSoilRecordRepository()
            val activityRepo = FakeActivityRepository()
            val spatialRepo = FakeSpatialObjectRepository()
            val prefRepo = FakeGardenPreferenceRepository()
            val useCase =
                EvaluateSpaceRecommendations(
                    gardenRepository = gardenRepo,
                    areaRepository =
                        com.mytuin.gardenplanner.testdoubles
                            .FakeAreaRepository(),
                    growingSpaceRepository = FakeGrowingSpaceRepository(),
                    plantRepository = plantRepo,
                    plantKnowledgeWriteRepository = FakePlantKnowledgeWriteRepository(plantRepo),
                    plantInstanceRepository = FakePlantInstanceRepository(),
                    plantInstanceHistoryRepository = FakePlantInstanceHistoryRepository(),
                    measurementRepository = FakeMeasurementRepository(),
                    observationRepository = FakeObservationRepository(),
                    soilRecordRepository = soilRepo,
                    harvestRepository = FakeHarvestRepository(),
                    harvestLossRepository = FakeHarvestLossRepository(),
                    problemRepository = FakeProblemRepository(),
                    spatialObjectRepository = spatialRepo,
                    gardenPreferenceRepository = prefRepo,
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    activityRepository = activityRepo,
                    experimentRepository = FakeExperimentRepository(),
                    recommendationRepository = FakeRecommendationRepository(),
                    userDecisionRepository = FakeUserDecisionRepository(),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    engine = RecommendationEngine(SoilProfileEstimator()),
                    clock = clock,
                )

            val emissions = mutableListOf<Long>()
            val collector =
                launch(UnconfinedTestDispatcher(testScheduler)) {
                    useCase.observeSpaceEvaluationTriggers("g1").collect { emissions.add(it) }
                }

            soilRepo.insert(
                SoilRecord(
                    id = "sr1",
                    gardenId = "g1",
                    status = RecordStatus.ACTIVE,
                    createdAt = 100L,
                    updatedAt = 100L,
                    areaId = null,
                    growingSpaceId = "pot1",
                    name = "Loam topsoil",
                    notes = null,
                ),
            )
            advanceTimeBy(150L)
            runCurrent()
            activityRepo.insert(
                Activity(
                    id = "act1",
                    gardenId = "g1",
                    activityType = ActivityType.WATERING,
                    occurredAt = 100L,
                    createdAt = 100L,
                    areaId = null,
                    growingSpaceId = "pot1",
                    spatialObjectId = null,
                    plantInstanceId = null,
                    planId = null,
                    quantity = null,
                    unit = null,
                    detail = ActivityDetail.Plain,
                    dataOrigin = DataOrigin.USER_CREATED,
                    status = RecordStatus.ACTIVE,
                    notes = null,
                ),
            )
            advanceTimeBy(150L)
            runCurrent()
            spatialRepo.insert(
                SpatialObject(
                    id = "so1",
                    gardenId = "g1",
                    objectType = InfrastructureType.IRRIGATION,
                    geometry = Geometry.Point(Coordinate(0.0, 0.0)),
                    status = RecordStatus.ACTIVE,
                    name = "Drip",
                    description = null,
                    areaId = null,
                    notes = null,
                    createdAt = 1L,
                    updatedAt = 1L,
                ),
            )
            advanceTimeBy(150L)
            runCurrent()
            prefRepo.addPlantPreference(GardenPlantPreference("g1", "p1", GardenPlantPreferenceKind.FAVOURITE))
            advanceTimeBy(150L)
            runCurrent()
            plantRepo.setPlants(
                listOf(
                    samplePlant("p1", "Basil", containerSuitable = true, origin = DataOrigin.USER_CREATED),
                    samplePlant("p2", "Thyme", containerSuitable = true, origin = DataOrigin.USER_CREATED),
                ),
            )
            advanceTimeBy(150L)
            runCurrent()
            plantRepo.upsertCultivarRecord(
                Cultivar("cv1", "p1", "Genovese", null, null, RecordStatus.ACTIVE, 1L, 1L),
            )
            advanceTimeBy(150L)
            runCurrent()
            collector.cancel()

            assertTrue("Expected >= 7 emissions (initial + 6 updates), got ${emissions.size}", emissions.size >= 7)
        }

    @Test
    fun disabling_experimental_rules_preference_triggers_reevaluation_and_hides_experimental_factor() =
        runTest {
            val gardenRepo =
                FakeGardenRepository().apply {
                    insert(
                        Garden(
                            id = "g1",
                            name = "Plot",
                            description = null,
                            countryCode = "NL",
                            region = null,
                            locality = null,
                            latitude = null,
                            longitude = null,
                            timezone = null,
                            hemisphere = Hemisphere.NORTHERN,
                            status = RecordStatus.ACTIVE,
                            createdAt = 1L,
                            updatedAt = 1L,
                        ),
                    )
                }
            val spaceRepo =
                FakeGrowingSpaceRepository().apply {
                    insert(
                        GrowingSpace(
                            id = "bed1",
                            gardenId = "g1",
                            name = "Main Bed",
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
                        ),
                    )
                }
            val plantRepo =
                FakePlantRepository(
                    initialPlants = listOf(samplePlant("p_tom", "Tomato", containerSuitable = true, origin = DataOrigin.USER_CREATED)),
                )
            val expRepo =
                FakeExperimentRepository().apply {
                    insert(
                        Experiment(
                            id = "exp1",
                            gardenId = "g1",
                            name = "Tomato compost trial",
                            question = "Improves yield?",
                            hypothesis = "Rich compost helps",
                            status = ExperimentStatus.COMPLETED,
                            startDate = null,
                            endDate = null,
                            notes = "Observed result: strong yields.\nGarden conclusion: Tomato thrived with deep mulch.",
                            createdAt = 1L,
                            updatedAt = 2L,
                        ),
                    )
                }
            val displayPrefsRepo = FakeDisplayPreferencesRepository()
            val useCase =
                EvaluateSpaceRecommendations(
                    gardenRepository = gardenRepo,
                    areaRepository =
                        com.mytuin.gardenplanner.testdoubles
                            .FakeAreaRepository(),
                    growingSpaceRepository = spaceRepo,
                    plantRepository = plantRepo,
                    plantKnowledgeWriteRepository = FakePlantKnowledgeWriteRepository(plantRepo),
                    plantInstanceRepository = FakePlantInstanceRepository(),
                    plantInstanceHistoryRepository = FakePlantInstanceHistoryRepository(),
                    measurementRepository = FakeMeasurementRepository(),
                    observationRepository = FakeObservationRepository(),
                    soilRecordRepository = FakeSoilRecordRepository(),
                    harvestRepository = FakeHarvestRepository(),
                    harvestLossRepository = FakeHarvestLossRepository(),
                    problemRepository = FakeProblemRepository(),
                    spatialObjectRepository = FakeSpatialObjectRepository(),
                    gardenPreferenceRepository = FakeGardenPreferenceRepository(),
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    activityRepository = FakeActivityRepository(),
                    experimentRepository = expRepo,
                    recommendationRepository = FakeRecommendationRepository(),
                    userDecisionRepository = FakeUserDecisionRepository(),
                    displayPreferencesRepository = displayPrefsRepo,
                    engine = RecommendationEngine(SoilProfileEstimator()),
                    clock = clock,
                )

            val enabledEval = useCase("g1", "bed1")!!.evaluations.single()
            assertTrue(enabledEval.factors.any { it.ruleId == RecommendationRuleRegistry.RULE_EXPERIMENT_FINDING })

            val seqBefore = useCase.observeSpaceEvaluationTriggers("g1").first()
            displayPrefsRepo.setIncludeExperimentalRules(false)
            val seqAfter = useCase.observeSpaceEvaluationTriggers("g1").first()
            assertTrue(seqAfter >= seqBefore)

            val disabledEval = useCase("g1", "bed1")!!.evaluations.single()
            assertTrue(disabledEval.factors.none { it.ruleId == RecommendationRuleRegistry.RULE_EXPERIMENT_FINDING })
            assertEquals(null, disabledEval.experimentNotes)
        }

    @Test
    fun recommendation_uses_midpoint_for_range_only_spacing_and_avoids_per_experiment_link_queries() =
        runTest {
            val gardenRepo =
                FakeGardenRepository().apply {
                    insert(
                        Garden(
                            id = "g1",
                            name = "Plot",
                            description = null,
                            countryCode = "ZA",
                            region = null,
                            locality = null,
                            latitude = null,
                            longitude = null,
                            timezone = null,
                            hemisphere = Hemisphere.SOUTHERN,
                            status = RecordStatus.ACTIVE,
                            createdAt = 1L,
                            updatedAt = 1L,
                        ),
                    )
                }
            val spaceRepo =
                FakeGrowingSpaceRepository().apply {
                    insert(
                        GrowingSpace(
                            id = "bed1",
                            gardenId = "g1",
                            name = "Small Box",
                            spaceType = GrowingSpaceType.RAISED_BED,
                            status = RecordStatus.ACTIVE,
                            geometry = null,
                            lengthMetres = 0.5,
                            widthMetres = 0.3,
                            heightMetres = null,
                            diameterMetres = null,
                            areaSquareMetres = 0.15,
                            volumeCubicMetres = null,
                            description = null,
                            areaId = null,
                            notes = null,
                            createdAt = 1L,
                            updatedAt = 1L,
                        ),
                    )
                }
            val plantRepo =
                FakePlantRepository(
                    initialPlants = listOf(samplePlant("p_pepper", "Pepper", containerSuitable = true, origin = DataOrigin.BUILT_IN)),
                    initialNumericFacts =
                        listOf(
                            com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact(
                                plantId = "p_pepper",
                                factKind = com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind.SPACING,
                                minValue = 20.0,
                                maxValue = 60.0,
                                typicalValue = null,
                                unit = com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit.CENTIMETRE,
                                notes = null,
                            ),
                        ),
                )
            var perExperimentCalls = 0
            var gardenLinkCalls = 0
            val backingExpRepo = FakeExperimentRepository()
            backingExpRepo.insert(
                Experiment(
                    id = "exp1",
                    gardenId = "g1",
                    name = "Trial 1",
                    question = "Q1?",
                    hypothesis = null,
                    status = ExperimentStatus.ACTIVE,
                    startDate = null,
                    endDate = null,
                    notes = null,
                    createdAt = 1L,
                    updatedAt = 1L,
                ),
            )
            val expRepo =
                object : com.mytuin.gardenplanner.domain.repository.ExperimentRepository by backingExpRepo {
                    override fun observeLinksForExperiment(experimentId: String) =
                        kotlinx.coroutines.flow.flow {
                            perExperimentCalls += 1
                            emit(emptyList<com.mytuin.gardenplanner.domain.model.garden.ExperimentLink>())
                        }

                    override fun observeLinksInGarden(gardenId: String) =
                        kotlinx.coroutines.flow.flow {
                            gardenLinkCalls += 1
                            emit(emptyList<com.mytuin.gardenplanner.domain.model.garden.ExperimentLink>())
                        }
                }
            val instanceRepo =
                FakePlantInstanceRepository().apply {
                    insert(
                        com.mytuin.gardenplanner.domain.model.garden.PlantInstance(
                            id = "pi_existing",
                            gardenId = "g1",
                            plantId = "p_pepper",
                            status = RecordStatus.ACTIVE,
                            cultivarId = null,
                            growingSpaceId = "bed1",
                            spatialObjectId = null,
                            name = "Pepper",
                            quantity = 1,
                            plannedDate = null,
                            plantedDate = null,
                            expectedEndDate = null,
                            removedDate = null,
                            plantingStock = null,
                            lifecycle = com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle.PLANTED,
                            geometry = null,
                            notes = null,
                            createdAt = 1L,
                            updatedAt = 1L,
                        ),
                    )
                }
            val useCase =
                EvaluateSpaceRecommendations(
                    gardenRepository = gardenRepo,
                    areaRepository =
                        com.mytuin.gardenplanner.testdoubles
                            .FakeAreaRepository(),
                    growingSpaceRepository = spaceRepo,
                    plantRepository = plantRepo,
                    plantKnowledgeWriteRepository = FakePlantKnowledgeWriteRepository(plantRepo),
                    plantInstanceRepository = instanceRepo,
                    plantInstanceHistoryRepository = FakePlantInstanceHistoryRepository(),
                    measurementRepository = FakeMeasurementRepository(),
                    observationRepository = FakeObservationRepository(),
                    soilRecordRepository = FakeSoilRecordRepository(),
                    harvestRepository = FakeHarvestRepository(),
                    harvestLossRepository = FakeHarvestLossRepository(),
                    problemRepository = FakeProblemRepository(),
                    spatialObjectRepository = FakeSpatialObjectRepository(),
                    gardenPreferenceRepository = FakeGardenPreferenceRepository(),
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    activityRepository = FakeActivityRepository(),
                    experimentRepository = expRepo,
                    recommendationRepository = FakeRecommendationRepository(),
                    userDecisionRepository = FakeUserDecisionRepository(),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    engine = RecommendationEngine(SoilProfileEstimator()),
                    clock = clock,
                )

            val eval = useCase("g1", "bed1")!!.evaluations.single()
            assertEquals(0, perExperimentCalls)
            assertEquals(1, gardenLinkCalls)
            assertEquals(40.0, eval.cropFitEstimate?.spec?.spacingCm ?: 0.0, 1e-4)
            assertTrue(
                eval.factors.any {
                    it.ruleId == RecommendationRuleRegistry.RULE_SPACE_OCCUPANCY &&
                        it.result == com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult.MARGINAL
                },
            )
        }

    @Test
    fun observeSpaceEvaluationTriggers_emits_when_recommendation_inserted() =
        runTest {
            val plantRepo =
                FakePlantRepository(
                    initialPlants = listOf(samplePlant("p1", "Basil", containerSuitable = true, origin = DataOrigin.USER_CREATED)),
                )
            val recRepo = FakeRecommendationRepository()
            val useCase =
                EvaluateSpaceRecommendations(
                    gardenRepository = FakeGardenRepository(),
                    areaRepository =
                        com.mytuin.gardenplanner.testdoubles
                            .FakeAreaRepository(),
                    growingSpaceRepository = FakeGrowingSpaceRepository(),
                    plantRepository = plantRepo,
                    plantKnowledgeWriteRepository = FakePlantKnowledgeWriteRepository(plantRepo),
                    plantInstanceRepository = FakePlantInstanceRepository(),
                    plantInstanceHistoryRepository = FakePlantInstanceHistoryRepository(),
                    measurementRepository = FakeMeasurementRepository(),
                    observationRepository = FakeObservationRepository(),
                    soilRecordRepository = FakeSoilRecordRepository(),
                    harvestRepository = FakeHarvestRepository(),
                    harvestLossRepository = FakeHarvestLossRepository(),
                    problemRepository = FakeProblemRepository(),
                    spatialObjectRepository = FakeSpatialObjectRepository(),
                    gardenPreferenceRepository = FakeGardenPreferenceRepository(),
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    activityRepository = FakeActivityRepository(),
                    experimentRepository = FakeExperimentRepository(),
                    recommendationRepository = recRepo,
                    userDecisionRepository = FakeUserDecisionRepository(),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    engine = RecommendationEngine(SoilProfileEstimator()),
                    clock = clock,
                )

            val emissions = mutableListOf<Long>()
            val collector =
                launch(UnconfinedTestDispatcher(testScheduler)) {
                    useCase.observeSpaceEvaluationTriggers("g1").collect { emissions.add(it) }
                }

            recRepo.insertRecommendation(
                Recommendation(
                    id = "rec_new",
                    gardenId = "g1",
                    createdAt = clock.nowMillis(),
                    subjectType = RecommendationSubjectType.PLANT,
                    subjectId = "p1",
                    recommendationType = ActivityType.PLANTING,
                    status = RecommendationStatus.RECOMMENDED,
                    confidence = Confidence.HIGH,
                    overallResult = "recommended",
                    expiresAt = null,
                    context = "growing_space:bed1",
                    notes = null,
                ),
            )
            advanceTimeBy(150L)
            runCurrent()
            collector.cancel()

            assertTrue("Expected trigger emission after recommendation insert, got ${emissions.size}", emissions.size >= 2)
        }

    @Test
    fun archived_historical_plant_participates_in_rotation_penalty_while_excluded_from_catalog() =
        runTest {
            val gardenRepo =
                FakeGardenRepository().apply {
                    insert(
                        Garden(
                            id = "g1",
                            name = "Plot",
                            description = null,
                            countryCode = "NL",
                            region = null,
                            locality = null,
                            latitude = null,
                            longitude = null,
                            timezone = null,
                            hemisphere = Hemisphere.NORTHERN,
                            status = RecordStatus.ACTIVE,
                            createdAt = 1L,
                            updatedAt = 1L,
                        ),
                    )
                }
            val spaceRepo =
                FakeGrowingSpaceRepository().apply {
                    insert(
                        GrowingSpace(
                            id = "bed1",
                            gardenId = "g1",
                            name = "Main Bed",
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
                        ),
                    )
                }
            val archivedSolanaceae =
                samplePlant("p_old_eggplant", "Old Eggplant", containerSuitable = true, origin = DataOrigin.USER_CREATED)
                    .copy(status = RecordStatus.ARCHIVED)
            val activePepper =
                samplePlant("p_pepper", "Bell Pepper", containerSuitable = true, origin = DataOrigin.USER_CREATED)
            val plantRepo = FakePlantRepository(initialPlants = listOf(archivedSolanaceae, activePepper))
            val instanceRepo =
                FakePlantInstanceRepository().apply {
                    insert(
                        com.mytuin.gardenplanner.domain.model.garden.PlantInstance(
                            id = "pi_arch",
                            gardenId = "g1",
                            plantId = "p_old_eggplant",
                            status = RecordStatus.ARCHIVED,
                            cultivarId = null,
                            growingSpaceId = "bed1",
                            spatialObjectId = null,
                            name = "Old Eggplant",
                            quantity = 1,
                            plannedDate = null,
                            plantedDate = null,
                            expectedEndDate = null,
                            removedDate =
                                com.mytuin.gardenplanner.domain.model.garden
                                    .KnownDate(java.time.LocalDate.of(2023, 8, 1)),
                            plantingStock = null,
                            lifecycle = com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle.HARVESTED,
                            geometry = null,
                            notes = null,
                            createdAt = 1L,
                            updatedAt = 1L,
                        ),
                    )
                }

            val useCase =
                EvaluateSpaceRecommendations(
                    gardenRepository = gardenRepo,
                    areaRepository =
                        com.mytuin.gardenplanner.testdoubles
                            .FakeAreaRepository(),
                    growingSpaceRepository = spaceRepo,
                    plantRepository = plantRepo,
                    plantKnowledgeWriteRepository = FakePlantKnowledgeWriteRepository(plantRepo),
                    plantInstanceRepository = instanceRepo,
                    plantInstanceHistoryRepository = FakePlantInstanceHistoryRepository(),
                    measurementRepository = FakeMeasurementRepository(),
                    observationRepository = FakeObservationRepository(),
                    soilRecordRepository = FakeSoilRecordRepository(),
                    harvestRepository = FakeHarvestRepository(),
                    harvestLossRepository = FakeHarvestLossRepository(),
                    problemRepository = FakeProblemRepository(),
                    spatialObjectRepository = FakeSpatialObjectRepository(),
                    gardenPreferenceRepository = FakeGardenPreferenceRepository(),
                    rotationGroupRepository = FakeRotationGroupRepository(),
                    activityRepository = FakeActivityRepository(),
                    experimentRepository = FakeExperimentRepository(),
                    recommendationRepository = FakeRecommendationRepository(),
                    userDecisionRepository = FakeUserDecisionRepository(),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    engine = RecommendationEngine(SoilProfileEstimator()),
                    clock = clock,
                )

            val report = useCase("g1", "bed1")!!
            assertEquals(listOf("p_pepper"), report.evaluations.map { it.plant.id })
            val pepperEval = report.evaluations.single()
            val rotFactor = pepperEval.factors.firstOrNull { it.ruleId == RecommendationRuleRegistry.RULE_ROTATION_HISTORY }
            assertEquals(com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult.MARGINAL, rotFactor?.result)
        }

    private fun samplePlant(
        id: String,
        name: String,
        containerSuitable: Boolean?,
        origin: DataOrigin,
    ): Plant =
        Plant(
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
            containerSuitable = containerSuitable,
            fertilityRequirement = null,
            toxicity = null,
            dataOrigin = origin,
        )
}
