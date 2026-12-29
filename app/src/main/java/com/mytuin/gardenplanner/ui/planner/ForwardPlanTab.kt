package com.mytuin.gardenplanner.ui.planner

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Yard
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.garden.OccupancyStatus
import com.mytuin.gardenplanner.domain.recommendations.PlantRecommendationEvaluation
import com.mytuin.gardenplanner.ui.components.EmptyState
import com.mytuin.gardenplanner.ui.theme.Spacing
import com.mytuin.gardenplanner.ui.theme.TouchTarget

private val FORWARD_BOTTOM_CLEARANCE = 88.dp
private const val HORIZON_SHORT = 3
private const val HORIZON_LONG = 6

@Suppress("LongParameterList")
@Composable
fun ForwardPlanTab(
    uiState: PlannerUiState,
    onSelectHorizon: (Int) -> Unit,
    onSelectGroupBy: (ForwardPlanGroupBy) -> Unit,
    onToggleUnplannedOnly: () -> Unit,
    onExploreSpaceMonth: (spaceId: String, month: Int?) -> Unit,
    onPlanCropInSpaceMonth: (spaceId: String, month: Int, evaluation: PlantRecommendationEvaluation) -> Unit,
    onInspectEvaluation: (spaceId: String, month: Int, evaluation: PlantRecommendationEvaluation) -> Unit,
    onCreateGrowingSpace: () -> Unit,
) {
    if (uiState.growingSpaces.isEmpty()) {
        EmptyState(
            title = stringResource(R.string.growing_spaces_list_empty_title),
            description = stringResource(R.string.planner_no_spaces_description),
            icon = Icons.Filled.Yard,
            actionLabel = stringResource(R.string.growing_spaces_list_empty_action),
            onAction = onCreateGrowingSpace,
            modifier = Modifier.fillMaxSize(),
        )
        return
    }

    val visibleForecasts =
        if (uiState.forwardUnplannedOnly) {
            uiState.forwardSpaceForecasts.filter { it.isUnplanned }
        } else {
            uiState.forwardSpaceForecasts
        }

    ForwardForecastContent(
        uiState = uiState,
        visibleForecasts = visibleForecasts,
        onSelectHorizon = onSelectHorizon,
        onSelectGroupBy = onSelectGroupBy,
        onToggleUnplannedOnly = onToggleUnplannedOnly,
        onExploreSpaceMonth = onExploreSpaceMonth,
        onPlanCropInSpaceMonth = onPlanCropInSpaceMonth,
        onInspectEvaluation = onInspectEvaluation,
    )
}

@Suppress("LongParameterList")
@Composable
private fun ForwardForecastContent(
    uiState: PlannerUiState,
    visibleForecasts: List<ForwardSpaceForecast>,
    onSelectHorizon: (Int) -> Unit,
    onSelectGroupBy: (ForwardPlanGroupBy) -> Unit,
    onToggleUnplannedOnly: () -> Unit,
    onExploreSpaceMonth: (spaceId: String, month: Int?) -> Unit,
    onPlanCropInSpaceMonth: (spaceId: String, month: Int, evaluation: PlantRecommendationEvaluation) -> Unit,
    onInspectEvaluation: (spaceId: String, month: Int, evaluation: PlantRecommendationEvaluation) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("planner_forward_tab"),
        contentPadding = PaddingValues(start = Spacing.screenMargin, end = Spacing.screenMargin, bottom = FORWARD_BOTTOM_CLEARANCE),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        item {
            ForwardControlsRow(
                horizonMonths = uiState.forwardPlanHorizonMonths,
                groupBy = uiState.forwardPlanGroupBy,
                unplannedOnly = uiState.forwardUnplannedOnly,
                onSelectHorizon = onSelectHorizon,
                onSelectGroupBy = onSelectGroupBy,
                onToggleUnplannedOnly = onToggleUnplannedOnly,
            )
        }
        when {
            uiState.isLoadingForwardPlan ->
                item {
                    Box(Modifier.fillMaxWidth().padding(Spacing.l), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            visibleForecasts.isEmpty() ->
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.planner_forward_empty_filtered),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(Spacing.m),
                        )
                    }
                }
            uiState.forwardPlanGroupBy == ForwardPlanGroupBy.BY_SPACE ->
                items(visibleForecasts, key = { it.space.id }) { forecast ->
                    ForwardSpaceCard(forecast, uiState.unitSystem, onExploreSpaceMonth, onPlanCropInSpaceMonth, onInspectEvaluation)
                }
            else -> {
                val months = ForwardPlanSupport.upcomingMonths(uiState.currentMonth, uiState.forwardPlanHorizonMonths)
                items(months, key = { it }) { month ->
                    ForwardMonthCard(
                        month,
                        visibleForecasts,
                        onExploreSpaceMonth,
                        onPlanCropInSpaceMonth,
                        onInspectEvaluation,
                    )
                }
            }
        }
    }
}

@Composable
private fun ForwardControlsRow(
    horizonMonths: Int,
    groupBy: ForwardPlanGroupBy,
    unplannedOnly: Boolean,
    onSelectHorizon: (Int) -> Unit,
    onSelectGroupBy: (ForwardPlanGroupBy) -> Unit,
    onToggleUnplannedOnly: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        FilterChip(
            selected = horizonMonths == HORIZON_SHORT,
            onClick = { onSelectHorizon(HORIZON_SHORT) },
            label = { Text(stringResource(R.string.planner_forward_horizon_3m)) },
            modifier = Modifier.testTag("forward_horizon_3m"),
        )
        FilterChip(
            selected = horizonMonths == HORIZON_LONG,
            onClick = { onSelectHorizon(HORIZON_LONG) },
            label = { Text(stringResource(R.string.planner_forward_horizon_6m)) },
            modifier = Modifier.testTag("forward_horizon_6m"),
        )
        FilterChip(
            selected = groupBy == ForwardPlanGroupBy.BY_SPACE,
            onClick = { onSelectGroupBy(ForwardPlanGroupBy.BY_SPACE) },
            label = { Text(stringResource(R.string.planner_forward_group_by_space)) },
            modifier = Modifier.testTag("forward_group_space"),
        )
        FilterChip(
            selected = groupBy == ForwardPlanGroupBy.BY_MONTH,
            onClick = { onSelectGroupBy(ForwardPlanGroupBy.BY_MONTH) },
            label = { Text(stringResource(R.string.planner_forward_group_by_month)) },
            modifier = Modifier.testTag("forward_group_month"),
        )
        FilterChip(
            selected = unplannedOnly,
            onClick = onToggleUnplannedOnly,
            label = { Text(stringResource(R.string.planner_forward_unplanned_only)) },
            modifier = Modifier.testTag("forward_unplanned_filter"),
        )
    }
}

@Composable
private fun ForwardSpaceCard(
    forecast: ForwardSpaceForecast,
    unitSystem: UnitSystem,
    onExploreSpaceMonth: (spaceId: String, month: Int?) -> Unit,
    onPlanCropInSpaceMonth: (spaceId: String, month: Int, evaluation: PlantRecommendationEvaluation) -> Unit,
    onInspectEvaluation: (spaceId: String, month: Int, evaluation: PlantRecommendationEvaluation) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("forward_space_card_${forecast.space.id}"),
        colors =
            CardDefaults.cardColors(
                containerColor =
                    if (forecast.isUnplanned) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
            ),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            ForwardSpaceHeader(
                forecast = forecast,
                unitSystem = unitSystem,
                onExplore = { onExploreSpaceMonth(forecast.space.id, null) },
            )
            forecast.monthSlices.forEach { slice ->
                ForwardSliceRow(
                    spaceId = forecast.space.id,
                    month = slice.month,
                    title = localizedMonthLabel(slice.month),
                    evaluations = slice.topEvaluations,
                    onPlan = { eval -> onPlanCropInSpaceMonth(forecast.space.id, slice.month, eval) },
                    onInspect = { eval -> onInspectEvaluation(forecast.space.id, slice.month, eval) },
                    onOpenSlice = { onExploreSpaceMonth(forecast.space.id, slice.month) },
                )
            }
        }
    }
}

@Composable
private fun ForwardSpaceHeader(
    forecast: ForwardSpaceForecast,
    unitSystem: UnitSystem,
    onExplore: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = Spacing.s)) {
            Text(
                text = forecast.space.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (forecast.isUnplanned) {
                Text(
                    text = stringResource(R.string.planner_forward_unplanned_badge),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                Text(
                    text =
                        stringResource(
                            R.string.planner_forward_occupied_format,
                            forecast.activePlantCount,
                            forecast.plannedCount,
                        ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            forecast.bedCapacity?.let { cap ->
                if (cap.dimensions.areaSquareMetres != null && cap.dimensions.areaSquareMetres > 0.0) {
                    val pctInt = kotlin.math.round(cap.utilizationPercent ?: 0.0).toInt()
                    val freeLabel =
                        if (cap.status == OccupancyStatus.OVERCROWDED) {
                            stringResource(R.string.bed_capacity_over_format, UnitConverter.formatArea(cap.overageSqM, unitSystem))
                        } else {
                            stringResource(R.string.bed_capacity_free_format, UnitConverter.formatArea(cap.remainingSqM ?: 0.0, unitSystem))
                        }
                    Text(
                        text = stringResource(R.string.planner_bed_capacity_strip_format, pctInt, freeLabel),
                        style = MaterialTheme.typography.labelSmall,
                        color =
                            if (cap.status == OccupancyStatus.OVERCROWDED) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                    )
                }
            }
        }
        TextButton(onClick = onExplore) {
            Text(
                text = stringResource(R.string.planner_forward_explore_action),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ForwardMonthCard(
    month: Int,
    forecasts: List<ForwardSpaceForecast>,
    onExploreSpaceMonth: (spaceId: String, month: Int?) -> Unit,
    onPlanCropInSpaceMonth: (spaceId: String, month: Int, evaluation: PlantRecommendationEvaluation) -> Unit,
    onInspectEvaluation: (spaceId: String, month: Int, evaluation: PlantRecommendationEvaluation) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth().testTag("forward_month_card_$month")) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Text(
                text = localizedMonthLabel(month),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            forecasts.forEach { forecast ->
                val slice = forecast.monthSlices.firstOrNull { it.month == month }
                val capPercent = forecast.bedCapacity?.utilizationPercent?.let { kotlin.math.round(it).toInt() }
                val spaceLabel =
                    when {
                        forecast.isUnplanned && capPercent != null ->
                            stringResource(
                                R.string.planner_forward_space_unplanned_capacity_format,
                                forecast.space.name,
                                capPercent,
                            )
                        forecast.isUnplanned ->
                            stringResource(R.string.planner_forward_space_unplanned_format, forecast.space.name)
                        capPercent != null ->
                            stringResource(
                                R.string.planner_forward_space_capacity_format,
                                forecast.space.name,
                                capPercent,
                            )
                        else -> forecast.space.name
                    }
                ForwardSliceRow(
                    spaceId = forecast.space.id,
                    month = month,
                    title = spaceLabel,
                    evaluations = slice?.topEvaluations.orEmpty(),
                    onPlan = { eval -> onPlanCropInSpaceMonth(forecast.space.id, month, eval) },
                    onInspect = { eval -> onInspectEvaluation(forecast.space.id, month, eval) },
                    onOpenSlice = { onExploreSpaceMonth(forecast.space.id, month) },
                )
            }
        }
    }
}

@Composable
private fun ForwardSliceRow(
    spaceId: String,
    month: Int,
    title: String,
    evaluations: List<PlantRecommendationEvaluation>,
    onPlan: (PlantRecommendationEvaluation) -> Unit,
    onInspect: (PlantRecommendationEvaluation) -> Unit,
    onOpenSlice: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = TouchTarget.minimum)
                    .clickable(role = Role.Button, onClick = onOpenSlice),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (evaluations.isEmpty()) {
            Text(
                text = stringResource(R.string.planner_forward_no_matches),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                evaluations.forEach { eval ->
                    ForwardEvaluationRow(
                        spaceId = spaceId,
                        month = month,
                        evaluation = eval,
                        onPlan = { onPlan(eval) },
                        onInspect = { onInspect(eval) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ForwardEvaluationRow(
    spaceId: String,
    month: Int,
    evaluation: PlantRecommendationEvaluation,
    onPlan: () -> Unit,
    onInspect: () -> Unit,
) {
    val fitCount = evaluation.cropFitEstimate?.let { it.additionalFitRemaining ?: it.maxInEmptyBed }
    val chipLabel =
        if (fitCount != null) {
            stringResource(R.string.planner_forward_chip_with_fit_format, evaluation.plant.canonicalName, fitCount)
        } else {
            evaluation.plant.canonicalName
        }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AssistChip(
            onClick = onInspect,
            label = { Text(chipLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            modifier =
                Modifier
                    .weight(1f, fill = false)
                    .testTag("forward_eval_chip_${spaceId}_${month}_${evaluation.plant.id}"),
        )
        Spacer(Modifier.weight(1f))
        OutlinedButton(
            onClick = onPlan,
            modifier = Modifier.testTag("forward_plan_button_${spaceId}_${month}_${evaluation.plant.id}"),
        ) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text(stringResource(R.string.planner_forward_plan_crop_action), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
