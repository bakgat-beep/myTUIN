package com.mytuin.gardenplanner.ui.components.labels

import androidx.annotation.StringRes
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentLinkType
import com.mytuin.gardenplanner.domain.vocabulary.GardenPriority
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus

private val AREA_TYPE_LABELS: Map<AreaType, Int> =
    mapOf(
        AreaType.GARDEN to R.string.area_type_garden,
        AreaType.ZONE to R.string.area_type_zone,
        AreaType.SECTION to R.string.area_type_section,
    )

private val GARDEN_PRIORITY_LABELS: Map<GardenPriority, Int> =
    mapOf(
        GardenPriority.LOW to R.string.plan_priority_low,
        GardenPriority.NORMAL to R.string.plan_priority_normal,
        GardenPriority.HIGH to R.string.plan_priority_high,
        GardenPriority.CRITICAL to R.string.plan_priority_critical,
    )

private val RECORD_STATUS_LABELS: Map<RecordStatus, Int> =
    mapOf(
        RecordStatus.DRAFT to R.string.status_draft,
        RecordStatus.ACTIVE to R.string.status_active,
        RecordStatus.INACTIVE to R.string.status_inactive,
        RecordStatus.DEPRECATED to R.string.status_deprecated,
        RecordStatus.ARCHIVED to R.string.status_archived,
    )

private val GROWING_SPACE_TYPE_LABELS: Map<GrowingSpaceType, Int> =
    mapOf(
        GrowingSpaceType.GARDEN_BED to R.string.growing_space_type_garden_bed,
        GrowingSpaceType.RAISED_BED to R.string.growing_space_type_raised_bed,
        GrowingSpaceType.IN_GROUND_BED to R.string.growing_space_type_in_ground_bed,
        GrowingSpaceType.CONTAINER to R.string.growing_space_type_container,
        GrowingSpaceType.POT to R.string.growing_space_type_pot,
        GrowingSpaceType.PLANTER to R.string.growing_space_type_planter,
        GrowingSpaceType.GREENHOUSE to R.string.growing_space_type_greenhouse,
        GrowingSpaceType.POLYTUNNEL to R.string.growing_space_type_polytunnel,
        GrowingSpaceType.ORCHARD to R.string.growing_space_type_orchard,
        GrowingSpaceType.ROW to R.string.growing_space_type_row,
        GrowingSpaceType.BORDER to R.string.growing_space_type_border,
        GrowingSpaceType.VERTICAL_SPACE to R.string.growing_space_type_vertical_space,
        GrowingSpaceType.NURSERY_AREA to R.string.growing_space_type_nursery_area,
        GrowingSpaceType.LAWN to R.string.growing_space_type_lawn,
        GrowingSpaceType.MIXED_AREA to R.string.growing_space_type_mixed_area,
        GrowingSpaceType.OTHER to R.string.growing_space_type_other,
    )

private val EXPERIMENT_LINK_TYPE_LABELS: Map<ExperimentLinkType, Int> =
    mapOf(
        ExperimentLinkType.ACTIVITY to R.string.exp_link_type_activity,
        ExperimentLinkType.OBSERVATION to R.string.exp_link_type_observation,
        ExperimentLinkType.MEASUREMENT to R.string.exp_link_type_measurement,
        ExperimentLinkType.PLAN to R.string.exp_link_type_plan,
        ExperimentLinkType.RECOMMENDATION to R.string.exp_link_type_recommendation,
    )

@StringRes
fun areaTypeLabelRes(areaType: AreaType): Int = AREA_TYPE_LABELS[areaType] ?: R.string.vocab_common_unknown

@StringRes
fun gardenPriorityLabelRes(priority: GardenPriority): Int = GARDEN_PRIORITY_LABELS[priority] ?: R.string.vocab_common_unknown

@StringRes
fun recordStatusLabelRes(status: RecordStatus): Int = RECORD_STATUS_LABELS[status] ?: R.string.vocab_common_unknown

@StringRes
fun growingSpaceTypeLabelRes(type: GrowingSpaceType): Int = GROWING_SPACE_TYPE_LABELS[type] ?: R.string.vocab_common_unknown

@StringRes
fun experimentLinkTypeLabelRes(type: ExperimentLinkType): Int = EXPERIMENT_LINK_TYPE_LABELS[type] ?: R.string.vocab_common_unknown
