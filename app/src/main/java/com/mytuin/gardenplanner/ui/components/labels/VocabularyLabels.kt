package com.mytuin.gardenplanner.ui.components.labels

import androidx.annotation.StringRes
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossCause
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossSeverity
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemRelatedEntityType
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemType
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.PlanRecurrence
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension

private val ACTIVITY_TYPE_LABELS: Map<ActivityType, Int> =
    mapOf(
        ActivityType.PLANTING to R.string.activity_type_planting,
        ActivityType.WATERING to R.string.activity_type_watering,
        ActivityType.FEEDING to R.string.activity_type_feeding,
        ActivityType.PRUNING to R.string.activity_type_pruning,
        ActivityType.HARVESTING to R.string.activity_type_harvesting,
        ActivityType.OBSERVATION to R.string.activity_type_observation,
        ActivityType.INTERVENTION to R.string.activity_type_intervention,
        ActivityType.SOIL_WORK to R.string.activity_type_soil_work,
        ActivityType.MAINTENANCE to R.string.activity_type_maintenance,
        ActivityType.MOVING to R.string.activity_type_moving,
        ActivityType.REMOVAL to R.string.activity_type_removal,
    )

private val OBSERVATION_TYPE_LABELS: Map<ObservationType, Int> =
    mapOf(
        ObservationType.PLANT to R.string.obs_type_plant,
        ObservationType.SOIL to R.string.obs_type_soil,
        ObservationType.WATER to R.string.obs_type_water,
        ObservationType.WEATHER to R.string.obs_type_weather,
        ObservationType.PEST to R.string.obs_type_pest,
        ObservationType.DISEASE to R.string.obs_type_disease,
        ObservationType.GROWTH to R.string.obs_type_growth,
        ObservationType.FLOWERING to R.string.obs_type_flowering,
        ObservationType.FRUITING to R.string.obs_type_fruiting,
        ObservationType.HARVEST to R.string.obs_type_harvest,
        ObservationType.ENVIRONMENT to R.string.obs_type_environment,
        ObservationType.INFRASTRUCTURE to R.string.obs_type_infrastructure,
        ObservationType.GENERAL to R.string.obs_type_general,
    )

private val MEASUREMENT_PROPERTY_LABELS: Map<MeasurementProperty, Int> =
    mapOf(
        MeasurementProperty.PH to R.string.meas_prop_ph,
        MeasurementProperty.TEMPERATURE to R.string.meas_prop_temperature,
        MeasurementProperty.MOISTURE to R.string.meas_prop_moisture,
        MeasurementProperty.HUMIDITY to R.string.meas_prop_humidity,
        MeasurementProperty.LIGHT_INTENSITY to R.string.meas_prop_light_intensity,
        MeasurementProperty.SUNLIGHT_HOURS to R.string.meas_prop_sunlight_hours,
        MeasurementProperty.DRAINAGE_TIME to R.string.meas_prop_drainage_time,
        MeasurementProperty.ELECTRICAL_CONDUCTIVITY to R.string.meas_prop_electrical_conductivity,
        MeasurementProperty.ORGANIC_MATTER to R.string.meas_prop_organic_matter,
        MeasurementProperty.RAINFALL to R.string.meas_prop_rainfall,
        MeasurementProperty.WIND_SPEED to R.string.meas_prop_wind_speed,
        MeasurementProperty.NITROGEN to R.string.meas_prop_nitrogen,
        MeasurementProperty.PHOSPHORUS to R.string.meas_prop_phosphorus,
        MeasurementProperty.POTASSIUM to R.string.meas_prop_potassium,
        MeasurementProperty.CALCIUM to R.string.meas_prop_calcium,
        MeasurementProperty.MAGNESIUM to R.string.meas_prop_magnesium,
        MeasurementProperty.SULFUR to R.string.meas_prop_sulfur,
    )

private val PLANNING_STATUS_LABELS: Map<PlanningStatus, Int> =
    mapOf(
        PlanningStatus.IDEA to R.string.plan_status_idea,
        PlanningStatus.PLANNED to R.string.plan_status_planned,
        PlanningStatus.SCHEDULED to R.string.plan_status_scheduled,
        PlanningStatus.IN_PROGRESS to R.string.plan_status_in_progress,
        PlanningStatus.PARTIALLY_COMPLETED to R.string.plan_status_partially_completed,
        PlanningStatus.COMPLETED to R.string.plan_status_completed,
        PlanningStatus.SKIPPED to R.string.plan_status_skipped,
        PlanningStatus.CANCELLED to R.string.plan_status_cancelled,
        PlanningStatus.EXPIRED to R.string.plan_status_expired,
        PlanningStatus.SUPERSEDED to R.string.plan_status_superseded,
    )

private val PLANNING_PRIORITY_LABELS: Map<PlanningPriority, Int> =
    mapOf(
        PlanningPriority.LOW to R.string.plan_priority_low,
        PlanningPriority.NORMAL to R.string.plan_priority_normal,
        PlanningPriority.HIGH to R.string.plan_priority_high,
        PlanningPriority.CRITICAL to R.string.plan_priority_critical,
    )

private val PLAN_RECURRENCE_LABELS: Map<PlanRecurrence, Int> =
    mapOf(
        PlanRecurrence.WEEKLY to R.string.plan_recurrence_weekly,
        PlanRecurrence.FORTNIGHTLY to R.string.plan_recurrence_fortnightly,
        PlanRecurrence.MONTHLY to R.string.plan_recurrence_monthly,
        PlanRecurrence.SEASONAL to R.string.plan_recurrence_seasonal,
    )

private val EXPERIMENT_STATUS_LABELS: Map<ExperimentStatus, Int> =
    mapOf(
        ExperimentStatus.DRAFT to R.string.exp_status_draft,
        ExperimentStatus.PLANNED to R.string.exp_status_planned,
        ExperimentStatus.ACTIVE to R.string.exp_status_active,
        ExperimentStatus.COMPLETED to R.string.exp_status_completed,
        ExperimentStatus.CANCELLED to R.string.exp_status_cancelled,
        ExperimentStatus.ABANDONED to R.string.exp_status_abandoned,
    )

private val HARVEST_LOSS_CAUSE_LABELS: Map<HarvestLossCause, Int> =
    mapOf(
        HarvestLossCause.ROT to R.string.loss_cause_rot,
        HarvestLossCause.PEST to R.string.loss_cause_pest,
        HarvestLossCause.DISEASE to R.string.loss_cause_disease,
        HarvestLossCause.WEATHER to R.string.loss_cause_weather,
        HarvestLossCause.PHYSICAL_DAMAGE to R.string.loss_cause_physical_damage,
        HarvestLossCause.OVERRIPE to R.string.loss_cause_overripe,
        HarvestLossCause.ANIMAL to R.string.loss_cause_animal,
        HarvestLossCause.UNKNOWN to R.string.vocab_common_unknown,
        HarvestLossCause.OTHER to R.string.vocab_common_other,
    )

private val HARVEST_LOSS_SEVERITY_LABELS: Map<HarvestLossSeverity, Int> =
    mapOf(
        HarvestLossSeverity.MINOR to R.string.vocab_severity_minor,
        HarvestLossSeverity.MODERATE to R.string.vocab_severity_moderate,
        HarvestLossSeverity.MAJOR to R.string.vocab_severity_major,
        HarvestLossSeverity.CRITICAL to R.string.vocab_severity_critical,
        HarvestLossSeverity.UNKNOWN to R.string.vocab_common_unknown,
    )

private val CONFIDENCE_LABELS: Map<Confidence, Int> =
    mapOf(
        Confidence.VERY_LOW to R.string.confidence_very_low,
        Confidence.LOW to R.string.quick_log_confidence_low,
        Confidence.MODERATE to R.string.quick_log_confidence_moderate,
        Confidence.HIGH to R.string.quick_log_confidence_high,
        Confidence.VERY_HIGH to R.string.confidence_very_high,
        Confidence.NOT_ASSESSED to R.string.quick_log_confidence_not_assessed,
    )

private val EVIDENCE_SOURCE_TYPE_LABELS: Map<RecommendationEvidenceSourceType, Int> =
    mapOf(
        RecommendationEvidenceSourceType.PLANT to R.string.rec_source_plant,
        RecommendationEvidenceSourceType.CULTIVAR to R.string.rec_source_cultivar,
        RecommendationEvidenceSourceType.GROWING_SPACE to R.string.rec_source_growing_space,
        RecommendationEvidenceSourceType.OBSERVATION to R.string.rec_source_observation,
        RecommendationEvidenceSourceType.MEASUREMENT to R.string.rec_source_measurement,
        RecommendationEvidenceSourceType.PLANT_INSTANCE to R.string.rec_source_plant_instance,
        RecommendationEvidenceSourceType.ACTIVITY to R.string.rec_source_activity,
        RecommendationEvidenceSourceType.PROBLEM to R.string.rec_source_problem,
        RecommendationEvidenceSourceType.HARVEST to R.string.rec_source_harvest,
        RecommendationEvidenceSourceType.GARDEN_PREFERENCE to R.string.rec_source_garden_preference,
        RecommendationEvidenceSourceType.SOURCE to R.string.rec_source_source,
        RecommendationEvidenceSourceType.EXPERIMENT to R.string.rec_source_experiment,
    )

private val SUITABILITY_DIMENSION_LABELS: Map<SuitabilityDimension, Int> =
    mapOf(
        SuitabilityDimension.LIGHT to R.string.suitability_dim_light,
        SuitabilityDimension.WATER to R.string.suitability_dim_water,
        SuitabilityDimension.MOISTURE to R.string.suitability_dim_moisture,
        SuitabilityDimension.SOIL to R.string.suitability_dim_soil,
        SuitabilityDimension.PH to R.string.suitability_dim_ph,
        SuitabilityDimension.FERTILITY to R.string.suitability_dim_fertility,
        SuitabilityDimension.NUTRIENTS to R.string.suitability_dim_nutrients,
        SuitabilityDimension.TEMPERATURE to R.string.suitability_dim_temperature,
        SuitabilityDimension.FROST to R.string.suitability_dim_frost,
        SuitabilityDimension.TIMING to R.string.suitability_dim_timing,
        SuitabilityDimension.SPACE to R.string.suitability_dim_space,
        SuitabilityDimension.ROTATION to R.string.suitability_dim_rotation,
        SuitabilityDimension.RELATIONSHIPS to R.string.suitability_dim_relationships,
        SuitabilityDimension.INFRASTRUCTURE to R.string.suitability_dim_infrastructure,
        SuitabilityDimension.HISTORY to R.string.suitability_dim_history,
    )

private val INBOX_ITEM_TYPE_LABELS: Map<InboxItemType, Int> =
    mapOf(
        InboxItemType.ACTION to R.string.inbox_item_type_action,
        InboxItemType.WARNING to R.string.inbox_item_type_warning,
        InboxItemType.OBSERVATION_REQUEST to R.string.inbox_item_type_observation_request,
        InboxItemType.INFORMATION_REQUEST to R.string.inbox_item_type_information_request,
        InboxItemType.EXPERIMENT to R.string.inbox_item_type_experiment,
        InboxItemType.KNOWLEDGE to R.string.inbox_item_type_knowledge,
    )

private val INBOX_ENTITY_TYPE_LABELS: Map<InboxItemRelatedEntityType, Int> =
    mapOf(
        InboxItemRelatedEntityType.PLAN to R.string.inbox_entity_plan,
        InboxItemRelatedEntityType.RECOMMENDATION to R.string.inbox_entity_recommendation,
        InboxItemRelatedEntityType.PROBLEM to R.string.inbox_entity_problem,
        InboxItemRelatedEntityType.OBSERVATION to R.string.inbox_entity_observation,
        InboxItemRelatedEntityType.EXPERIMENT to R.string.inbox_entity_experiment,
    )

@StringRes
fun activityTypeLabelRes(type: ActivityType): Int = ACTIVITY_TYPE_LABELS[type] ?: R.string.vocab_common_unknown

@StringRes
fun observationTypeLabelRes(type: ObservationType): Int = OBSERVATION_TYPE_LABELS[type] ?: R.string.vocab_common_unknown

@StringRes
fun measurementPropertyLabelRes(property: MeasurementProperty): Int = MEASUREMENT_PROPERTY_LABELS[property] ?: R.string.vocab_common_unknown

@StringRes
fun planningStatusLabelRes(status: PlanningStatus): Int = PLANNING_STATUS_LABELS[status] ?: R.string.vocab_common_unknown

@StringRes
fun planningPriorityLabelRes(priority: PlanningPriority): Int = PLANNING_PRIORITY_LABELS[priority] ?: R.string.vocab_common_unknown

@StringRes
fun planRecurrenceLabelRes(recurrence: PlanRecurrence): Int = PLAN_RECURRENCE_LABELS[recurrence] ?: R.string.vocab_common_unknown

@StringRes
fun experimentStatusLabelRes(status: ExperimentStatus): Int = EXPERIMENT_STATUS_LABELS[status] ?: R.string.vocab_common_unknown

@StringRes
fun harvestLossCauseLabelRes(cause: HarvestLossCause): Int = HARVEST_LOSS_CAUSE_LABELS[cause] ?: R.string.vocab_common_unknown

@StringRes
fun harvestLossSeverityLabelRes(severity: HarvestLossSeverity): Int =
    HARVEST_LOSS_SEVERITY_LABELS[severity] ?: R.string.vocab_common_unknown

@StringRes
fun confidenceLabelRes(confidence: Confidence): Int = CONFIDENCE_LABELS[confidence] ?: R.string.vocab_common_unknown

@StringRes
fun evidenceSourceTypeLabelRes(sourceType: RecommendationEvidenceSourceType): Int =
    EVIDENCE_SOURCE_TYPE_LABELS[sourceType] ?: R.string.vocab_common_unknown

@StringRes
fun suitabilityDimensionLabelRes(dimension: SuitabilityDimension): Int =
    SUITABILITY_DIMENSION_LABELS[dimension] ?: R.string.vocab_common_unknown

@StringRes
fun inboxItemTypeLabelRes(itemType: InboxItemType): Int = INBOX_ITEM_TYPE_LABELS[itemType] ?: R.string.vocab_common_unknown

@StringRes
fun inboxItemTypeLabelResById(rawId: String): Int =
    InboxItemType.fromId(rawId)?.let(::inboxItemTypeLabelRes) ?: R.string.vocab_common_unknown

@StringRes
fun inboxEntityTypeLabelRes(entityType: InboxItemRelatedEntityType): Int =
    INBOX_ENTITY_TYPE_LABELS[entityType] ?: R.string.inbox_triggered_source_rule
