package com.mytuin.gardenplanner.domain.recommendations

import com.mytuin.gardenplanner.domain.garden.BedCapacitySummary
import com.mytuin.gardenplanner.domain.garden.CropFitEstimate
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.plant.ResolvedCultivarTraits
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.GrowthStage
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationReasonType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension
import com.mytuin.gardenplanner.domain.vocabulary.UserDecisionType

const val RECOMMENDATION_RULE_VERSION = "v1.2.0"
const val PLANT_KNOWLEDGE_VERSION = "seed_v1"

enum class PreferenceEffectType {
    NEUTRAL,
    BOOSTED_FAVOURITE,
    SUPPRESSED_AVOID,
    ALIGNED_GARDEN_PRIORITY,
    PENALISED_GARDEN_PRIORITY,
}

enum class PersonalHistoryEffectType {
    NONE,
    POSITIVE_PAST_HARVEST,
    NEGATIVE_PAST_LOSS_OR_FAILURE,
    MIXED,
}

data class EvaluatedFactor(
    val dimension: SuitabilityDimension,
    val result: RecommendationFactorResult,
    val confidence: Confidence,
    val weight: Double,
    val reasonType: RecommendationReasonType,
    val shortSummary: String,
    val detailExplanation: String,
    val evidenceRefs: List<EvidenceRef> = emptyList(),
    val missingInfoHint: String? = null,
    val ruleId: String? = null,
    val ruleStatus: RuleStatus = RuleStatus.ACTIVE,
    val cultivarSpecific: Boolean = false,
)

data class ConditionRequirement(
    val title: String,
    val detail: String,
    val mitigatesDimension: SuitabilityDimension? = null,
    val mitigatesRuleId: String? = null,
    val mitigatesEvidenceId: String? = null,
)

data class PlantRecommendationEvaluation(
    val plant: Plant,
    val matchedCultivar: Cultivar?,
    val availableCultivars: List<Cultivar> = emptyList(),
    val cultivarMatchNote: String? = null,
    val resolvedCultivarTraits: ResolvedCultivarTraits? = null,
    val cultivarRuleApplied: Boolean = false,
    val status: RecommendationStatus,
    val confidence: Confidence,
    val summaryLine: String,
    val factors: List<EvaluatedFactor>,
    val conditionsRequired: List<ConditionRequirement>,
    val missingInformation: List<String>,
    val preferenceEffect: PreferenceEffectType,
    val preferenceNotes: String?,
    val personalHistoryEffect: PersonalHistoryEffectType,
    val personalHistoryNotes: String?,
    val experimentNotes: String? = null,
    val rotationGroupNames: List<String>,
    val companionNotes: List<String>,
    val avoidConflictNotes: List<String>,
    val seasonalWindowNote: String?,
    val evidenceRefs: List<EvidenceRef>,
    val latestDecisionType: UserDecisionType? = null,
    val latestDecisionAtMillis: Long? = null,
    val latestDecisionExpired: Boolean = false,
    val evaluatedGrowthStage: GrowthStage? = null,
    val conflictNotes: List<String> = emptyList(),
    val rankingScore: Double = 0.0,
    val cropFitEstimate: CropFitEstimate? = null,
)

data class SpaceEvaluationReport(
    val garden: Garden,
    val space: GrowingSpace,
    val spaceCondition: SpaceConditionSummary,
    val evaluatedAtMillis: Long,
    val ruleVersion: String,
    val knowledgeVersion: String,
    val evaluations: List<PlantRecommendationEvaluation>,
    val nothingSuitableRightNow: Boolean,
    val topBlockingReasons: List<String>,
    val bedCapacitySummary: BedCapacitySummary? = null,
)
