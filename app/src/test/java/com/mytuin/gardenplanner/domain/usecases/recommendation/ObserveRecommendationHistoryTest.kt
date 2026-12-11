package com.mytuin.gardenplanner.domain.usecases.recommendation

import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.recommendation.Recommendation
import com.mytuin.gardenplanner.domain.model.recommendation.RecommendationEvidence
import com.mytuin.gardenplanner.domain.model.recommendation.RecommendationFactor
import com.mytuin.gardenplanner.domain.model.recommendation.UserDecision
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceRole
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationReasonType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationSubjectType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceType
import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension
import com.mytuin.gardenplanner.domain.vocabulary.UserDecisionType
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeExperimentRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakePlanRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantRepository
import com.mytuin.gardenplanner.testdoubles.FakeProblemRepository
import com.mytuin.gardenplanner.testdoubles.FakeRecommendationRepository
import com.mytuin.gardenplanner.testdoubles.FakeSourceRepository
import com.mytuin.gardenplanner.testdoubles.FakeUserDecisionRepository
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ObserveRecommendationHistoryTest {
    private val nowMillis = 10_000L
    private lateinit var recRepo: FakeRecommendationRepository
    private lateinit var decisionRepo: FakeUserDecisionRepository
    private lateinit var planRepo: FakePlanRepository
    private lateinit var spaceRepo: FakeGrowingSpaceRepository
    private lateinit var plantRepo: FakePlantRepository
    private lateinit var sourceRepo: FakeSourceRepository
    private lateinit var problemRepo: FakeProblemRepository
    private lateinit var experimentRepo: FakeExperimentRepository
    private lateinit var useCase: ObserveRecommendationHistory

    @Before
    fun setUp() {
        recRepo = FakeRecommendationRepository()
        decisionRepo = FakeUserDecisionRepository()
        planRepo = FakePlanRepository()
        spaceRepo = FakeGrowingSpaceRepository()
        plantRepo = FakePlantRepository(initialPlants = listOf(samplePlant("p_carrot", "Carrot")))
        sourceRepo = FakeSourceRepository()
        problemRepo = FakeProblemRepository()
        experimentRepo = FakeExperimentRepository()
        useCase =
            ObserveRecommendationHistory(
                recommendationRepository = recRepo,
                userDecisionRepository = decisionRepo,
                planRepository = planRepo,
                growingSpaceRepository = spaceRepo,
                plantRepository = plantRepo,
                sourceRepository = sourceRepo,
                problemRepository = problemRepo,
                experimentRepository = experimentRepo,
                clock = FakeClock(nowMillis),
            )
    }

    @Test
    fun resolves_decisions_assessments_expiry_and_recommendation_snapshots() =
        runTest {
            spaceRepo.insert(sampleSpace("s_1", "Bed 1"))
            spaceRepo.insert(sampleSpace("s_2", "Patio Pot"))
            planRepo.insert(
                Plan(
                    id = "plan_1",
                    gardenId = "g_1",
                    planType = ActivityType.PLANTING,
                    status = PlanningStatus.PLANNED,
                    recordStatus = RecordStatus.ACTIVE,
                    createdAt = 2_000L,
                    updatedAt = 2_000L,
                    plannedStart = KnownDate(LocalDate.of(2026, 4, 1)),
                    plannedEnd = null,
                    quantity = null,
                    unit = null,
                    priority = PlanningPriority.NORMAL,
                    recurrence = null,
                    notes = "Deep bed sow",
                ),
            )
            planRepo.addTarget("plan_1", PlanTargetType.PLANT, "p_carrot", null)
            planRepo.addTarget("plan_1", PlanTargetType.GROWING_SPACE, "s_1", null)

            recRepo.insertRecommendation(
                Recommendation(
                    id = "rec_active",
                    gardenId = "g_1",
                    createdAt = 4_000L,
                    subjectType = RecommendationSubjectType.PLANT,
                    subjectId = "p_carrot",
                    recommendationType = ActivityType.PLANTING,
                    status = RecommendationStatus.MARGINAL,
                    confidence = Confidence.MODERATE,
                    overallResult = "Shallow bed depth for roots",
                    expiresAt = nowMillis + 5_000L,
                    context = "growing_space:s_1",
                    notes = "Try half-long roots",
                ),
            )
            recRepo.insertRecommendation(
                Recommendation(
                    id = "rec_expired",
                    gardenId = "g_1",
                    createdAt = 1_000L,
                    subjectType = RecommendationSubjectType.GROWING_SPACE,
                    subjectId = "s_2",
                    recommendationType = ActivityType.PLANTING,
                    status = RecommendationStatus.RECOMMENDED,
                    confidence = Confidence.HIGH,
                    overallResult = "Seasonal window passed",
                    expiresAt = nowMillis - 1L,
                    context = null,
                    notes = null,
                ),
            )
            recRepo.insertFactor(
                RecommendationFactor(
                    id = "rf_1",
                    recommendationId = "rec_active",
                    dimension = SuitabilityDimension.SPACE,
                    result = RecommendationFactorResult.MARGINAL,
                    confidence = Confidence.MODERATE,
                    weight = 1.0,
                    reasonType = RecommendationReasonType.SPACE_CONSTRAINT,
                    notes = "Raised height is 20cm",
                ),
            )
            recRepo.insertEvidence(
                RecommendationEvidence(
                    id = "re_1",
                    recommendationId = "rec_active",
                    sourceType = RecommendationEvidenceSourceType.GROWING_SPACE,
                    sourceId = "s_1",
                    role = RecommendationEvidenceRole.WEAKLY_CONTRADICTS,
                    notes = "Recorded depth constraint",
                ),
            )
            decisionRepo.insert(
                UserDecision(
                    id = "dec_override",
                    gardenId = "g_1",
                    decisionType = UserDecisionType.OVERRIDDEN,
                    decidedAt = 5_000L,
                    createdAt = 5_000L,
                    recommendationId = "rec_active",
                    planId = "plan_1",
                    reason = "Sowing short Nantes cultivar",
                    notes = null,
                ),
            )
            decisionRepo.insert(
                UserDecision(
                    id = "dec_plan_only",
                    gardenId = "g_1",
                    decisionType = UserDecisionType.ACCEPTED,
                    decidedAt = 3_000L,
                    createdAt = 3_000L,
                    recommendationId = null,
                    planId = "plan_1",
                    reason = null,
                    notes = null,
                ),
            )

            val decisions = useCase.observeDecisionsInGarden("g_1").first()
            assertEquals(2, decisions.size)
            assertEquals("dec_override", decisions[0].decision.id)
            assertEquals("Carrot", decisions[0].subjectLabel)
            assertEquals("Bed 1", decisions[0].spaceName)
            assertEquals("plan_1", decisions[0].linkedPlan?.id)

            // Plan-only decision still resolves plant & space via plan targets.
            assertEquals("dec_plan_only", decisions[1].decision.id)
            assertEquals("Carrot", decisions[1].subjectLabel)
            assertEquals("s_1", decisions[1].spaceId)

            val recs = useCase.observeRecommendationsInGarden("g_1").first()
            assertEquals(2, recs.size)
            val activeEntry = recs.first { it.recommendation.id == "rec_active" }
            val expiredEntry = recs.first { it.recommendation.id == "rec_expired" }
            assertFalse(activeEntry.isExpired)
            assertEquals("dec_override", activeEntry.latestDecision?.id)
            assertTrue(expiredEntry.isExpired)
            assertEquals("Patio Pot", expiredEntry.subjectLabel)

            val snapshot = requireNotNull(useCase.observeRecommendationSnapshot("rec_active").first())
            assertEquals("Carrot", snapshot.subjectLabel)
            assertEquals("s_1", snapshot.spaceId)
            assertEquals("Bed 1", snapshot.spaceName)
            assertEquals(1, snapshot.factors.size)
            assertEquals(1, snapshot.evidence.size)
            assertEquals(1, snapshot.decisions.size)
            assertEquals("Bed 1", snapshot.resolvedEvidence.single().title)
            assertNull(snapshot.resolvedEvidence.single().targetSourceId)

            assertNull(useCase.observeRecommendationSnapshot("missing_rec").first())
        }

    @Test
    fun resolveEvidence_populates_source_problem_and_experiment_titles() =
        runTest {
            sourceRepo.insert(
                Source(
                    id = "src_1",
                    sourceType = SourceType.EXTENSION_SERVICE,
                    status = SourceStatus.VERIFIED,
                    createdAt = 1L,
                    title = "Root Depth Guide",
                    authorOrOrganisation = "Agri Extension",
                    publicationDate = null,
                    accessDate = null,
                    url = null,
                    geographicScope = null,
                    hemisphere = null,
                    context = null,
                    notes = null,
                ),
            )
            problemRepo.insert(
                Problem(
                    id = "prob_1",
                    gardenId = "g_1",
                    name = "Carrot Fly",
                    problemType = ProblemCategory.PEST,
                    status = ProblemStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                    severity = null,
                    confidence = null,
                    recordStatus = RecordStatus.ACTIVE,
                    description = null,
                    areaId = null,
                    growingSpaceId = null,
                    plantInstanceId = null,
                    notes = null,
                    priority = null,
                ),
            )
            experimentRepo.insert(
                Experiment(
                    id = "exp_1",
                    gardenId = "g_1",
                    name = "Raised Bed Trial",
                    question = "Does deeper soil improve root length?",
                    status = ExperimentStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                    hypothesis = null,
                    startDate = null,
                    endDate = null,
                    notes = null,
                ),
            )
            recRepo.insertRecommendation(
                Recommendation(
                    id = "rec_ev",
                    gardenId = "g_1",
                    createdAt = 4_000L,
                    subjectType = RecommendationSubjectType.PLANT,
                    subjectId = "p_carrot",
                    recommendationType = ActivityType.PLANTING,
                    status = RecommendationStatus.RECOMMENDED,
                    confidence = Confidence.HIGH,
                    overallResult = "Looks good",
                    expiresAt = null,
                    context = null,
                    notes = null,
                ),
            )
            recRepo.insertEvidence(
                RecommendationEvidence(
                    "ev_src",
                    "rec_ev",
                    RecommendationEvidenceSourceType.SOURCE,
                    "src_1",
                    RecommendationEvidenceRole.SUPPORTS,
                    null,
                ),
            )
            recRepo.insertEvidence(
                RecommendationEvidence(
                    "ev_prob",
                    "rec_ev",
                    RecommendationEvidenceSourceType.PROBLEM,
                    "prob_1",
                    RecommendationEvidenceRole.CONTRADICTS,
                    null,
                ),
            )
            recRepo.insertEvidence(
                RecommendationEvidence(
                    "ev_exp",
                    "rec_ev",
                    RecommendationEvidenceSourceType.EXPERIMENT,
                    "exp_1",
                    RecommendationEvidenceRole.SUPPORTS,
                    null,
                ),
            )

            val snapshot = requireNotNull(useCase.observeRecommendationSnapshot("rec_ev").first())
            val byId = snapshot.resolvedEvidence.associateBy { it.evidence.id }
            assertEquals("Root Depth Guide", byId.getValue("ev_src").title)
            assertEquals(SourceStatus.VERIFIED, byId.getValue("ev_src").sourceStatus)
            assertEquals("src_1", byId.getValue("ev_src").targetSourceId)
            assertEquals("Carrot Fly", byId.getValue("ev_prob").title)
            assertNull(byId.getValue("ev_prob").targetSourceId)
            assertEquals("Raised Bed Trial", byId.getValue("ev_exp").title)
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
        heightMetres = 0.2,
        diameterMetres = null,
        areaSquareMetres = 2.0,
        volumeCubicMetres = 0.4,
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
        family = "Apiaceae",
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
