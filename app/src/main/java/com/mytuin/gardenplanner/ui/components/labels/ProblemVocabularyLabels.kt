package com.mytuin.gardenplanner.ui.components.labels

import androidx.annotation.StringRes
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.vocabulary.PlantProblemRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemEvidenceDirection
import com.mytuin.gardenplanner.domain.vocabulary.ProblemPriority
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus

private val PLANT_PROBLEM_RELATIONSHIP_TYPE_LABELS: Map<PlantProblemRelationshipType, Int> =
    mapOf(
        PlantProblemRelationshipType.ASSOCIATED_WITH to R.string.plant_problem_rel_associated,
        PlantProblemRelationshipType.SUSCEPTIBLE_TO to R.string.plant_problem_rel_susceptible,
        PlantProblemRelationshipType.RESISTANT_TO to R.string.plant_problem_rel_resistant,
    )

private val PROBLEM_CATEGORY_LABELS: Map<ProblemCategory, Int> =
    mapOf(
        ProblemCategory.PEST to R.string.problem_cat_pest,
        ProblemCategory.DISEASE to R.string.problem_cat_disease,
        ProblemCategory.NUTRIENT_ISSUE to R.string.problem_cat_nutrient_issue,
        ProblemCategory.WATER_STRESS to R.string.problem_cat_water_stress,
        ProblemCategory.ENVIRONMENTAL_STRESS to R.string.problem_cat_environmental_stress,
        ProblemCategory.PHYSICAL_DAMAGE to R.string.problem_cat_physical_damage,
        ProblemCategory.WEED to R.string.problem_cat_weed,
        ProblemCategory.GROWTH_PROBLEM to R.string.problem_cat_growth_problem,
        ProblemCategory.SOIL_PROBLEM to R.string.problem_cat_soil_problem,
        ProblemCategory.WEATHER_DAMAGE to R.string.problem_cat_weather_damage,
        ProblemCategory.ANIMAL_DAMAGE to R.string.problem_cat_animal_damage,
        ProblemCategory.OTHER to R.string.vocab_common_other,
        ProblemCategory.UNKNOWN to R.string.vocab_common_unknown,
    )

private val PROBLEM_SEVERITY_LABELS: Map<ProblemSeverity, Int> =
    mapOf(
        ProblemSeverity.MINOR to R.string.vocab_severity_minor,
        ProblemSeverity.MODERATE to R.string.vocab_severity_moderate,
        ProblemSeverity.MAJOR to R.string.vocab_severity_major,
        ProblemSeverity.CRITICAL to R.string.vocab_severity_critical,
        ProblemSeverity.UNKNOWN to R.string.vocab_common_unknown,
    )

private val PROBLEM_STATUS_LABELS: Map<ProblemStatus, Int> =
    mapOf(
        ProblemStatus.SUSPECTED to R.string.problem_status_suspected,
        ProblemStatus.CONFIRMED to R.string.problem_status_confirmed,
        ProblemStatus.ACTIVE to R.string.problem_status_active,
        ProblemStatus.IMPROVING to R.string.problem_status_improving,
        ProblemStatus.RESOLVED to R.string.problem_status_resolved,
        ProblemStatus.RECURRING to R.string.problem_status_recurring,
        ProblemStatus.UNKNOWN to R.string.vocab_common_unknown,
    )

private val PROBLEM_PRIORITY_LABELS: Map<ProblemPriority, Int> =
    mapOf(
        ProblemPriority.LOW to R.string.problem_priority_low,
        ProblemPriority.MODERATE to R.string.problem_priority_moderate,
        ProblemPriority.HIGH to R.string.problem_priority_high,
        ProblemPriority.URGENT to R.string.problem_priority_urgent,
    )

private val PROBLEM_EVIDENCE_DIRECTION_LABELS: Map<ProblemEvidenceDirection, Int> =
    mapOf(
        ProblemEvidenceDirection.SUPPORTS to R.string.problem_evidence_supports,
        ProblemEvidenceDirection.WEAKLY_SUPPORTS to R.string.problem_evidence_weakly_supports,
        ProblemEvidenceDirection.NEUTRAL to R.string.problem_evidence_neutral,
        ProblemEvidenceDirection.WEAKLY_CONTRADICTS to R.string.problem_evidence_weakly_contradicts,
        ProblemEvidenceDirection.CONTRADICTS to R.string.problem_evidence_contradicts,
        ProblemEvidenceDirection.UNKNOWN to R.string.vocab_common_unknown,
    )

@StringRes
fun problemCategoryLabelRes(category: ProblemCategory): Int = PROBLEM_CATEGORY_LABELS[category] ?: R.string.vocab_common_unknown

@StringRes
fun problemSeverityLabelRes(severity: ProblemSeverity): Int = PROBLEM_SEVERITY_LABELS[severity] ?: R.string.vocab_common_unknown

@StringRes
fun problemStatusLabelRes(status: ProblemStatus): Int = PROBLEM_STATUS_LABELS[status] ?: R.string.vocab_common_unknown

@StringRes
fun problemPriorityLabelRes(priority: ProblemPriority): Int = PROBLEM_PRIORITY_LABELS[priority] ?: R.string.vocab_common_unknown

@StringRes
fun problemEvidenceDirectionLabelRes(direction: ProblemEvidenceDirection): Int =
    PROBLEM_EVIDENCE_DIRECTION_LABELS[direction] ?: R.string.vocab_common_unknown

@StringRes
fun plantProblemRelationshipTypeLabelRes(type: PlantProblemRelationshipType): Int =
    PLANT_PROBLEM_RELATIONSHIP_TYPE_LABELS[type] ?: R.string.vocab_common_unknown
