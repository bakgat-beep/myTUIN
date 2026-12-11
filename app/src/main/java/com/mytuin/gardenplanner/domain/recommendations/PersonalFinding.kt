package com.mytuin.gardenplanner.domain.recommendations

import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType

enum class PersonalFindingSubjectType {
    PLANT,
    GROWING_SPACE,
    GARDEN,
}

enum class PersonalFindingCategory {
    YIELD_SUCCESS,
    CROP_STRUGGLE,
    SPACE_PATTERN,
    SOIL_TREND,
    EXPERIMENT_CONCLUSION,
    DECISION_PATTERN,
}

data class PersonalFindingSupport(
    val sourceType: RecommendationEvidenceSourceType,
    val sourceId: String,
    val label: String,
    val timestampMillis: Long? = null,
    val plantInstanceId: String? = null,
    val growingSpaceId: String? = null,
    val planId: String? = null,
    val problemId: String? = null,
)

/**
 * Derived personal garden pattern (V1_DATABASE_SCHEMA §51).
 *
 * Always generated strictly from the user's own authoritative garden records
 * (harvests, losses, plantings, soil measurements, problems, experiments, and
 * user decisions). Never represents universal horticultural knowledge.
 */
data class PersonalFinding(
    val id: String,
    val subjectType: PersonalFindingSubjectType,
    val subjectId: String,
    val subjectLabel: String,
    val category: PersonalFindingCategory,
    val statement: String,
    val detailSummary: String?,
    val supportingRecords: List<PersonalFindingSupport>,
    val confidence: Confidence,
    val createdAt: Long,
)
