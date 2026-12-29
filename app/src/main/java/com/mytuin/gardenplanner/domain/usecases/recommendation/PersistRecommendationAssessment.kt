package com.mytuin.gardenplanner.domain.usecases.recommendation

import com.mytuin.gardenplanner.domain.identifiers.IdGenerator
import com.mytuin.gardenplanner.domain.model.recommendation.Recommendation
import com.mytuin.gardenplanner.domain.model.recommendation.RecommendationEvidence
import com.mytuin.gardenplanner.domain.model.recommendation.RecommendationFactor
import com.mytuin.gardenplanner.domain.recommendations.PLANT_KNOWLEDGE_VERSION
import com.mytuin.gardenplanner.domain.recommendations.PlantRecommendationEvaluation
import com.mytuin.gardenplanner.domain.recommendations.RECOMMENDATION_RULE_VERSION
import com.mytuin.gardenplanner.domain.repository.RecommendationRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationSubjectType
import javax.inject.Inject

/**
 * Persists a deterministic recommendation snapshot alongside its factors
 * and evidence links for Plan/Override decision traceability.
 */
class PersistRecommendationAssessment
    @Inject
    constructor(
        private val recommendationRepository: RecommendationRepository,
        private val idGenerator: IdGenerator,
        private val clock: Clock,
    ) {
        suspend operator fun invoke(
            gardenId: String,
            growingSpaceId: String,
            evaluation: PlantRecommendationEvaluation,
            ruleVersion: String = RECOMMENDATION_RULE_VERSION,
            knowledgeVersion: String = PLANT_KNOWLEDGE_VERSION,
        ): String {
            val now = clock.nowMillis()
            val recommendationId = idGenerator.newRecommendationId()
            val baseNote = evaluation.preferenceNotes ?: evaluation.personalHistoryNotes
            val metaNote =
                listOfNotNull(
                    evaluation.matchedCultivar?.let { "Cultivar: ${it.name} (${it.id})" },
                    "Engine $ruleVersion / $knowledgeVersion",
                    baseNote,
                ).joinToString(" · ")
            val recommendation =
                Recommendation(
                    id = recommendationId,
                    gardenId = gardenId,
                    createdAt = now,
                    subjectType = RecommendationSubjectType.PLANT,
                    subjectId = evaluation.plant.id,
                    recommendationType = ActivityType.PLANTING,
                    status = evaluation.status,
                    confidence = evaluation.confidence,
                    overallResult = evaluation.summaryLine,
                    expiresAt = now + ASSESSMENT_EXPIRY_MILLIS,
                    context = "growing_space:$growingSpaceId",
                    notes = metaNote,
                )
            val factors =
                evaluation.factors.map { factor ->
                    RecommendationFactor(
                        id = idGenerator.newRecommendationFactorId(),
                        recommendationId = recommendationId,
                        dimension = factor.dimension,
                        result = factor.result,
                        confidence = factor.confidence,
                        weight = factor.weight,
                        reasonType = factor.reasonType,
                        notes = factor.detailExplanation,
                    )
                }
            val evidence =
                evaluation.evidenceRefs.map { ref ->
                    RecommendationEvidence(
                        id = idGenerator.newRecommendationEvidenceId(),
                        recommendationId = recommendationId,
                        sourceType = ref.sourceType,
                        sourceId = ref.sourceId,
                        role = ref.role,
                        notes = ref.summary,
                    )
                }
            recommendationRepository.insertRecommendationSnapshot(
                recommendation = recommendation,
                factors = factors,
                evidence = evidence,
            )
            return recommendationId
        }

        private companion object {
            const val ASSESSMENT_EXPIRY_MILLIS = 30L * 24L * 60L * 60L * 1000L
        }
    }
