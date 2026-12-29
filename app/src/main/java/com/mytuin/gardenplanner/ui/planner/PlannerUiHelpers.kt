package com.mytuin.gardenplanner.ui.planner

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.rules.SeasonResolver
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.ui.components.labels.monthShortLabelRes

internal const val MIN_COMPARE_CANDIDATES = 2
internal const val MAX_COMPARE_CANDIDATES = 3

internal val OPEN_PLAN_CARD_STATUSES: Set<PlanningStatus> =
    setOf(
        PlanningStatus.IDEA,
        PlanningStatus.PLANNED,
        PlanningStatus.SCHEDULED,
        PlanningStatus.IN_PROGRESS,
        PlanningStatus.PARTIALLY_COMPLETED,
    )

@Composable
internal fun resolvePlannerMessage(message: PlannerMessage): String =
    if (message.args.isEmpty()) {
        stringResource(message.resId)
    } else {
        stringResource(message.resId, *message.args.toTypedArray())
    }

@StringRes
internal fun planTargetFallbackLabelRes(type: PlanTargetType): Int =
    when (type) {
        PlanTargetType.PLANT -> R.string.rec_subject_plant
        PlanTargetType.CULTIVAR -> R.string.rec_subject_cultivar
        PlanTargetType.PLANT_INSTANCE -> R.string.rec_subject_plant_instance
        PlanTargetType.GROWING_SPACE -> R.string.rec_subject_growing_space
        PlanTargetType.AREA -> R.string.rec_subject_area
        PlanTargetType.SPATIAL_OBJECT -> R.string.rec_subject_spatial_object
    }

@Composable
internal fun localizedMonthLabel(month: Int): String =
    monthShortLabelRes(month)?.let { stringResource(it) } ?: SeasonResolver.monthName(month)
