package com.mytuin.gardenplanner.ui.components.labels

import androidx.annotation.StringRes
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.FeedingMethod
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossCause
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossSeverity
import com.mytuin.gardenplanner.domain.vocabulary.HarvestSizeCategory
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemRelatedEntityType
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemType
import com.mytuin.gardenplanner.domain.vocabulary.InterventionType
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.PlanRecurrence
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.PlantingMethod
import com.mytuin.gardenplanner.domain.vocabulary.PreservationMethod
import com.mytuin.gardenplanner.domain.vocabulary.PropagationMethod
import com.mytuin.gardenplanner.domain.vocabulary.PruningMethod
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.SoilWorkMethod
import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension
import com.mytuin.gardenplanner.domain.vocabulary.WateringMethod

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
        PlanRecurrence.DAILY to R.string.plan_recurrence_daily,
        PlanRecurrence.EVERY_N_DAYS to R.string.plan_recurrence_every_n_days,
        PlanRecurrence.SPECIFIC_WEEKDAYS to R.string.plan_recurrence_weekdays,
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
        RecommendationEvidenceSourceType.SPATIAL_OBJECT to R.string.rec_source_spatial_object,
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

@StringRes
fun plantingMethodLabelRes(method: PlantingMethod): Int =
    when (method) {
        PlantingMethod.DIRECT_SOW -> R.string.planting_method_direct_sow
        PlantingMethod.TRANSPLANT -> R.string.planting_method_transplant
        PlantingMethod.PLANTING_BARE_ROOT -> R.string.planting_method_bare_root
        PlantingMethod.PLANTING_CONTAINER -> R.string.planting_method_container
        PlantingMethod.DIVISION -> R.string.planting_method_division
        PlantingMethod.PROPAGATION -> R.string.planting_method_propagation
        PlantingMethod.OTHER -> R.string.vocab_common_other
        PlantingMethod.UNKNOWN -> R.string.vocab_common_unknown
    }

@StringRes
fun wateringMethodLabelRes(method: WateringMethod): Int =
    when (method) {
        WateringMethod.HAND_WATERED -> R.string.watering_method_hand_watered
        WateringMethod.HOSE -> R.string.watering_method_hose
        WateringMethod.WATERING_CAN -> R.string.watering_method_watering_can
        WateringMethod.DRIP -> R.string.watering_method_drip
        WateringMethod.SPRINKLER -> R.string.watering_method_sprinkler
        WateringMethod.IRRIGATION_SYSTEM -> R.string.watering_method_irrigation_system
        WateringMethod.RAIN -> R.string.watering_method_rain
        WateringMethod.OTHER -> R.string.vocab_common_other
        WateringMethod.UNKNOWN -> R.string.vocab_common_unknown
    }

@StringRes
fun feedingMethodLabelRes(method: FeedingMethod): Int =
    when (method) {
        FeedingMethod.SURFACE_APPLICATION -> R.string.feeding_method_surface_application
        FeedingMethod.INCORPORATED -> R.string.feeding_method_incorporated
        FeedingMethod.LIQUID_FEED -> R.string.feeding_method_liquid_feed
        FeedingMethod.FOLIAR_FEED -> R.string.feeding_method_foliar_feed
        FeedingMethod.COMPOST_APPLICATION -> R.string.feeding_method_compost_application
        FeedingMethod.OTHER -> R.string.vocab_common_other
        FeedingMethod.UNKNOWN -> R.string.vocab_common_unknown
    }

@StringRes
fun pruningMethodLabelRes(method: PruningMethod): Int =
    when (method) {
        PruningMethod.DEADHEADING -> R.string.pruning_method_deadheading
        PruningMethod.THINNING -> R.string.pruning_method_thinning
        PruningMethod.HEADING_BACK -> R.string.pruning_method_heading_back
        PruningMethod.SHAPING -> R.string.pruning_method_shaping
        PruningMethod.REMOVAL_OF_DAMAGED_GROWTH -> R.string.pruning_method_damaged_growth
        PruningMethod.REJUVENATION -> R.string.pruning_method_rejuvenation
        PruningMethod.OTHER -> R.string.vocab_common_other
        PruningMethod.UNKNOWN -> R.string.vocab_common_unknown
    }

@StringRes
fun soilWorkMethodLabelRes(method: SoilWorkMethod): Int =
    when (method) {
        SoilWorkMethod.DIGGING -> R.string.soil_work_method_digging
        SoilWorkMethod.LOOSENING -> R.string.soil_work_method_loosening
        SoilWorkMethod.CULTIVATION -> R.string.soil_work_method_cultivation
        SoilWorkMethod.BED_PREPARATION -> R.string.soil_work_method_bed_preparation
        SoilWorkMethod.AMENDMENT_INCORPORATION -> R.string.soil_work_method_amendment
        SoilWorkMethod.MULCHING -> R.string.soil_work_method_mulching
        SoilWorkMethod.DRAINAGE_WORK -> R.string.soil_work_method_drainage_work
        SoilWorkMethod.OTHER -> R.string.vocab_common_other
        SoilWorkMethod.UNKNOWN -> R.string.vocab_common_unknown
    }

@StringRes
fun interventionTypeLabelRes(type: InterventionType): Int =
    when (type) {
        InterventionType.PEST_CONTROL -> R.string.intervention_type_pest_control
        InterventionType.DISEASE_MANAGEMENT -> R.string.intervention_type_disease_management
        InterventionType.WEED_CONTROL -> R.string.intervention_type_weed_control
        InterventionType.PHYSICAL_PROTECTION -> R.string.intervention_type_physical_protection
        InterventionType.SHADE_OR_FROST_COVER -> R.string.intervention_type_shade_or_frost_cover
        InterventionType.SUPPORT_OR_STAKING -> R.string.intervention_type_support_or_staking
        InterventionType.SOIL_AMENDMENT -> R.string.intervention_type_soil_amendment
        InterventionType.CORRECTIVE_TREATMENT -> R.string.intervention_type_corrective_treatment
        InterventionType.OTHER -> R.string.vocab_common_other
        InterventionType.UNKNOWN -> R.string.vocab_common_unknown
    }

@StringRes
fun harvestSizeCategoryLabelRes(category: HarvestSizeCategory): Int =
    when (category) {
        HarvestSizeCategory.VERY_SMALL -> R.string.harvest_size_very_small
        HarvestSizeCategory.SMALL -> R.string.harvest_size_small
        HarvestSizeCategory.REGULAR -> R.string.harvest_size_regular
        HarvestSizeCategory.LARGE -> R.string.harvest_size_large
        HarvestSizeCategory.VERY_LARGE -> R.string.harvest_size_very_large
    }

@StringRes
fun preservationMethodLabelRes(method: PreservationMethod): Int =
    when (method) {
        PreservationMethod.CANNING -> R.string.preservation_method_canning
        PreservationMethod.FREEZING -> R.string.preservation_method_freezing
        PreservationMethod.DRYING -> R.string.preservation_method_drying
        PreservationMethod.FERMENTING -> R.string.preservation_method_fermenting
        PreservationMethod.PICKLING -> R.string.preservation_method_pickling
        PreservationMethod.STORING -> R.string.preservation_method_storing
        PreservationMethod.OTHER -> R.string.vocab_common_other
        PreservationMethod.UNKNOWN -> R.string.vocab_common_unknown
    }

@StringRes
fun propagationMethodLabelRes(method: PropagationMethod): Int =
    when (method) {
        PropagationMethod.SEED -> R.string.propagation_method_seed
        PropagationMethod.DIVISION -> R.string.propagation_method_division
        PropagationMethod.CUTTING -> R.string.propagation_method_cutting
        PropagationMethod.LAYERING -> R.string.propagation_method_layering
        PropagationMethod.GRAFTING -> R.string.propagation_method_grafting
        PropagationMethod.BUDDING -> R.string.propagation_method_budding
        PropagationMethod.OFFSET -> R.string.propagation_method_offset
        PropagationMethod.RUNNER -> R.string.propagation_method_runner
        PropagationMethod.TISSUE_CULTURE -> R.string.propagation_method_tissue_culture
        PropagationMethod.UNKNOWN -> R.string.vocab_common_unknown
    }

@StringRes
fun activityDetailMethodLabelRes(detail: ActivityDetail): Int? =
    when (detail) {
        ActivityDetail.Plain -> null
        is ActivityDetail.Planting -> detail.method?.let(::plantingMethodLabelRes)
        is ActivityDetail.Watering -> detail.method?.let(::wateringMethodLabelRes)
        is ActivityDetail.Feeding -> detail.method?.let(::feedingMethodLabelRes)
        is ActivityDetail.Pruning -> detail.method?.let(::pruningMethodLabelRes)
        is ActivityDetail.SoilWork -> detail.method?.let(::soilWorkMethodLabelRes)
        is ActivityDetail.Intervention -> detail.method?.let(::interventionTypeLabelRes)
    }
