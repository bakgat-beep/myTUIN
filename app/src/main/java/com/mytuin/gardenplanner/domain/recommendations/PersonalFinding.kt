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

enum class SoilPhClassification {
    ACIDIC,
    NEUTRAL,
    ALKALINE,
}

sealed interface LocalizedFindingText {
    data class Literal(
        val text: String,
    ) : LocalizedFindingText

    data class CropSuccess(
        val plantName: String,
        val harvestCount: Int,
        val spaces: List<String>,
    ) : LocalizedFindingText

    data class CropMixed(
        val plantName: String,
        val harvestCount: Int,
        val lossCount: Int,
        val failedCount: Int,
    ) : LocalizedFindingText

    data class CropStruggle(
        val plantName: String,
        val lossCount: Int,
        val failedCount: Int,
        val topCause: String?,
    ) : LocalizedFindingText

    data class ObservedIn(
        val spaces: List<String>,
    ) : LocalizedFindingText

    data class HarvestTotal(
        val formattedTotals: String,
    ) : LocalizedFindingText

    data class SoilPhTrend(
        val spaceName: String,
        val classification: SoilPhClassification,
        val averagePh: String,
        val readingCount: Int,
    ) : LocalizedFindingText

    data class MostRecent(
        val value: String,
        val date: String,
    ) : LocalizedFindingText

    data class SpaceRecurringProblem(
        val spaceName: String,
        val count: Int,
        val category: String,
    ) : LocalizedFindingText

    data class SpaceSevereProblem(
        val spaceName: String,
        val count: Int,
    ) : LocalizedFindingText

    data class DecisionOverride(
        val count: Int,
        val plantName: String,
        val reason: String?,
    ) : LocalizedFindingText

    data class DecisionDeclined(
        val plantName: String,
        val count: Int,
    ) : LocalizedFindingText

    data class SpacesList(
        val spaces: List<String>,
    ) : LocalizedFindingText

    data class SupportHarvest(
        val quantity: String,
        val date: String,
    ) : LocalizedFindingText

    data class SupportLoss(
        val quantity: String,
        val cause: String?,
    ) : LocalizedFindingText

    data class SupportFailedPlanting(
        val label: String,
    ) : LocalizedFindingText

    data class SupportPhReading(
        val value: String,
        val date: String,
    ) : LocalizedFindingText

    data class SupportExperiment(
        val name: String,
    ) : LocalizedFindingText

    data class SupportLinkedRecord(
        val typeId: String,
    ) : LocalizedFindingText

    data class SupportDecision(
        val decisionTypeId: String,
        val statusId: String,
    ) : LocalizedFindingText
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
    val localizedLabel: LocalizedFindingText? = null,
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
    val localizedStatement: LocalizedFindingText? = null,
    val localizedDetail: LocalizedFindingText? = null,
)
