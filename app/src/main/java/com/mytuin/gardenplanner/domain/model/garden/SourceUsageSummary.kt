package com.mytuin.gardenplanner.domain.model.garden

import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.PlantProblemRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceRole
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationSubjectType
import com.mytuin.gardenplanner.domain.vocabulary.SourceRelationship

/**
 * Aggregated backlinks showing everywhere a [Source] is cited across the app.
 */
data class SourceUsageSummary(
    val sourceId: String,
    val plantCitations: List<SourcePlantCitation> = emptyList(),
    val relationshipCitations: List<SourceRelationshipCitation> = emptyList(),
    val problemCitations: List<SourceProblemCitation> = emptyList(),
    val measurementCitations: List<SourceMeasurementCitation> = emptyList(),
    val recommendationCitations: List<SourceRecommendationCitation> = emptyList(),
    val experimentCitations: List<SourceExperimentCitation> = emptyList(),
) {
    val totalCount: Int
        get() =
            plantCitations.size +
                relationshipCitations.size +
                problemCitations.size +
                measurementCitations.size +
                recommendationCitations.size +
                experimentCitations.size
}

data class SourcePlantCitation(
    val plantId: String,
    val plantName: String,
    val relationship: SourceRelationship?,
    val notes: String?,
)

data class SourceRelationshipCitation(
    val plantId: String,
    val plantName: String,
    val relatedPlantId: String,
    val relatedPlantName: String,
    val relationshipType: PlantRelationshipType,
)

data class SourceProblemCitation(
    val plantId: String,
    val plantName: String,
    val problemId: String,
    val problemName: String,
    val relationshipType: PlantProblemRelationshipType,
)

data class SourceMeasurementCitation(
    val measurementId: String,
    val gardenId: String,
    val gardenName: String,
    val spaceId: String?,
    val spaceName: String?,
    val property: MeasurementProperty,
    val value: Double,
    val unit: QuantityUnit,
    val measuredAt: KnownDate,
)

data class SourceRecommendationCitation(
    val recommendationId: String,
    val gardenId: String,
    val subjectType: RecommendationSubjectType,
    val subjectId: String,
    val subjectLabel: String?,
    val overallResult: String?,
    val role: RecommendationEvidenceRole?,
)

data class SourceExperimentCitation(
    val experimentId: String,
    val gardenId: String,
    val name: String,
    val status: ExperimentStatus,
)
