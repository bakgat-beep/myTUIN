package com.mytuin.gardenplanner.ui.components.labels

import androidx.annotation.StringRes
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.recommendations.PersonalFindingCategory
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceRole
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationReasonType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationSubjectType
import com.mytuin.gardenplanner.domain.vocabulary.UserDecisionType

@StringRes
fun userDecisionTypeLabelRes(type: UserDecisionType): Int =
    when (type) {
        UserDecisionType.ACCEPTED -> R.string.decision_type_accepted
        UserDecisionType.REJECTED -> R.string.decision_type_rejected
        UserDecisionType.MODIFIED -> R.string.decision_type_modified
        UserDecisionType.OVERRIDDEN -> R.string.decision_type_overridden
        UserDecisionType.DEFERRED -> R.string.decision_type_deferred
        UserDecisionType.CANCELLED -> R.string.decision_type_cancelled
    }

@StringRes
fun recommendationStatusLabelRes(status: RecommendationStatus): Int =
    when (status) {
        RecommendationStatus.RECOMMENDED -> R.string.rec_status_recommended
        RecommendationStatus.CONDITIONAL -> R.string.rec_status_conditional
        RecommendationStatus.POSSIBLE -> R.string.rec_status_possible
        RecommendationStatus.MARGINAL -> R.string.rec_status_marginal
        RecommendationStatus.NOT_RECOMMENDED -> R.string.rec_status_not_recommended
        RecommendationStatus.UNSUITABLE -> R.string.rec_status_unsuitable
        RecommendationStatus.INSUFFICIENT_INFORMATION -> R.string.rec_status_insufficient
        RecommendationStatus.EXPIRED -> R.string.rec_status_expired
    }

@StringRes
fun recommendationSubjectTypeLabelRes(type: RecommendationSubjectType): Int =
    when (type) {
        RecommendationSubjectType.PLANT -> R.string.rec_subject_plant
        RecommendationSubjectType.CULTIVAR -> R.string.rec_subject_cultivar
        RecommendationSubjectType.PLANT_INSTANCE -> R.string.rec_subject_plant_instance
        RecommendationSubjectType.GROWING_SPACE -> R.string.rec_subject_growing_space
        RecommendationSubjectType.AREA -> R.string.rec_subject_area
        RecommendationSubjectType.SPATIAL_OBJECT -> R.string.rec_subject_spatial_object
    }

@StringRes
fun recommendationFactorResultLabelRes(result: RecommendationFactorResult): Int =
    when (result) {
        RecommendationFactorResult.EXCELLENT -> R.string.rec_factor_result_excellent
        RecommendationFactorResult.GOOD -> R.string.rec_factor_result_good
        RecommendationFactorResult.MARGINAL -> R.string.rec_factor_result_marginal
        RecommendationFactorResult.POOR -> R.string.rec_factor_result_poor
        RecommendationFactorResult.UNKNOWN -> R.string.vocab_common_unknown
    }

@StringRes
fun recommendationEvidenceRoleLabelRes(role: RecommendationEvidenceRole): Int =
    when (role) {
        RecommendationEvidenceRole.SUPPORTS -> R.string.rec_evidence_role_supports
        RecommendationEvidenceRole.WEAKLY_SUPPORTS -> R.string.rec_evidence_role_weakly_supports
        RecommendationEvidenceRole.NEUTRAL -> R.string.rec_evidence_role_neutral
        RecommendationEvidenceRole.WEAKLY_CONTRADICTS -> R.string.rec_evidence_role_weakly_contradicts
        RecommendationEvidenceRole.CONTRADICTS -> R.string.rec_evidence_role_contradicts
        RecommendationEvidenceRole.UNKNOWN -> R.string.vocab_common_unknown
    }

@StringRes
fun recommendationReasonTypeLabelRes(reason: RecommendationReasonType): Int =
    when (reason) {
        RecommendationReasonType.LIGHT_MATCH -> R.string.rec_reason_light_match
        RecommendationReasonType.WATER_MATCH -> R.string.rec_reason_water_match
        RecommendationReasonType.SOIL_MATCH -> R.string.rec_reason_soil_match
        RecommendationReasonType.PH_MATCH -> R.string.rec_reason_ph_match
        RecommendationReasonType.FERTILITY_MATCH -> R.string.rec_reason_fertility_match
        RecommendationReasonType.TEMPERATURE_MATCH -> R.string.rec_reason_temperature_match
        RecommendationReasonType.TIMING_MATCH -> R.string.rec_reason_timing_match
        RecommendationReasonType.SPACE_AVAILABLE -> R.string.rec_reason_space_available
        RecommendationReasonType.ROTATION_COMPATIBLE -> R.string.rec_reason_rotation_compatible
        RecommendationReasonType.INFRASTRUCTURE_AVAILABLE -> R.string.rec_reason_infrastructure_available
        RecommendationReasonType.POSITIVE_HISTORY -> R.string.rec_reason_positive_history
        RecommendationReasonType.RELATIONSHIP_SUPPORT -> R.string.rec_reason_relationship_support
        RecommendationReasonType.USER_PREFERENCE -> R.string.rec_reason_user_preference
        RecommendationReasonType.ROTATION_RISK -> R.string.rec_reason_rotation_risk
        RecommendationReasonType.SPACE_CONSTRAINT -> R.string.rec_reason_space_constraint
        RecommendationReasonType.SOIL_CONSTRAINT -> R.string.rec_reason_soil_constraint
        RecommendationReasonType.TIMING_CONSTRAINT -> R.string.rec_reason_timing_constraint
        RecommendationReasonType.TEMPERATURE_CONSTRAINT -> R.string.rec_reason_temperature_constraint
        RecommendationReasonType.WATER_CONSTRAINT -> R.string.rec_reason_water_constraint
        RecommendationReasonType.PERENNIAL_MATURITY_CONSTRAINT -> R.string.rec_reason_perennial_maturity_constraint
        RecommendationReasonType.ENVIRONMENTAL_CONSTRAINT -> R.string.rec_reason_environmental_constraint
        RecommendationReasonType.NEGATIVE_HISTORY -> R.string.rec_reason_negative_history
        RecommendationReasonType.MISSING_INFORMATION -> R.string.rec_reason_missing_information
    }

@StringRes
fun personalFindingCategoryLabelRes(category: PersonalFindingCategory): Int =
    when (category) {
        PersonalFindingCategory.YIELD_SUCCESS -> R.string.finding_cat_yield_success
        PersonalFindingCategory.CROP_STRUGGLE -> R.string.finding_cat_crop_struggle
        PersonalFindingCategory.SPACE_PATTERN -> R.string.finding_cat_space_pattern
        PersonalFindingCategory.SOIL_TREND -> R.string.finding_cat_soil_trend
        PersonalFindingCategory.EXPERIMENT_CONCLUSION -> R.string.finding_cat_experiment_conclusion
        PersonalFindingCategory.DECISION_PATTERN -> R.string.finding_cat_decision_pattern
    }
