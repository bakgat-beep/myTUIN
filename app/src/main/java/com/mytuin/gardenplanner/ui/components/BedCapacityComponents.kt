package com.mytuin.gardenplanner.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.garden.BedCapacitySummary
import com.mytuin.gardenplanner.domain.garden.CropFitEstimate
import com.mytuin.gardenplanner.domain.garden.OccupancyStatus
import com.mytuin.gardenplanner.domain.garden.OccupiedCropShare
import com.mytuin.gardenplanner.domain.garden.SpacingResolutionSource
import com.mytuin.gardenplanner.ui.theme.Spacing
import kotlin.math.PI
import kotlin.math.min

private const val PERCENT_DIVISOR = 100f
private const val CANDIDATE_PREVIEW_ALPHA = 0.55f
private const val TRACK_ALPHA = 0.5f
private val PROGRESS_BAR_HEIGHT = 10.dp
private val PROGRESS_BAR_CORNER = 5.dp

@Composable
fun CapacityProgressBar(
    activeFraction: Float,
    plannedFraction: Float,
    modifier: Modifier = Modifier,
    candidateFraction: Float = 0f,
    isOvercrowded: Boolean = false,
) {
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = TRACK_ALPHA)
    val activeColor =
        if (isOvercrowded) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val plannedColor =
        if (isOvercrowded) MaterialTheme.colorScheme.error.copy(alpha = 0.72f) else MaterialTheme.colorScheme.tertiary
    val candidateColor =
        if (isOvercrowded) {
            MaterialTheme.colorScheme.error.copy(alpha = CANDIDATE_PREVIEW_ALPHA)
        } else {
            MaterialTheme.colorScheme.secondary.copy(alpha = CANDIDATE_PREVIEW_ALPHA)
        }

    Canvas(
        modifier =
            modifier
                .fillMaxWidth()
                .height(PROGRESS_BAR_HEIGHT),
    ) {
        val corner = CornerRadius(PROGRESS_BAR_CORNER.toPx(), PROGRESS_BAR_CORNER.toPx())
        drawRoundRect(color = trackColor, cornerRadius = corner)

        val clampedActive = activeFraction.coerceIn(0f, 1f)
        val clampedPlanned = plannedFraction.coerceIn(0f, (1f - clampedActive).coerceAtLeast(0f))
        val clampedCand = candidateFraction.coerceIn(0f, (1f - clampedActive - clampedPlanned).coerceAtLeast(0f))

        drawSegment(startX = 0f, widthFraction = clampedActive, color = activeColor, corner = corner)
        val plannedStart = size.width * clampedActive
        drawSegment(startX = plannedStart, widthFraction = clampedPlanned, color = plannedColor, corner = corner)
        val candStart = size.width * (clampedActive + clampedPlanned)
        drawSegment(startX = candStart, widthFraction = clampedCand, color = candidateColor, corner = corner)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSegment(
    startX: Float,
    widthFraction: Float,
    color: Color,
    corner: CornerRadius,
) {
    if (widthFraction <= 0f) return
    val segmentWidth = min(size.width - startX, size.width * widthFraction)
    if (segmentWidth <= 0f) return
    drawRoundRect(
        color = color,
        topLeft = Offset(startX, 0f),
        size = Size(segmentWidth, size.height),
        cornerRadius = corner,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BedCapacityDetailCard(
    summary: BedCapacitySummary,
    unitSystem: UnitSystem,
    fitPreviews: List<CropFitEstimate>,
    onEditSpace: () -> Unit,
    onAddPlant: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth().testTag("growing_space_capacity_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.GridView,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(R.string.bed_capacity_card_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                CapacityStatusChip(status = summary.status)
            }

            val areaSqM = summary.dimensions.areaSquareMetres
            if (areaSqM == null || areaSqM <= 0.0) {
                Text(
                    text = stringResource(R.string.bed_capacity_no_dimensions_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(
                    onClick = onEditSpace,
                    modifier = Modifier.testTag("bed_capacity_set_dimensions_button"),
                ) {
                    Text(stringResource(R.string.bed_capacity_set_dimensions_action))
                }
            } else {
                BedCapacityMetricsBody(
                    summary = summary,
                    areaSqM = areaSqM,
                    unitSystem = unitSystem,
                    fitPreviews = fitPreviews,
                    onAddPlant = onAddPlant,
                )
            }
        }
    }
}

@Composable
private fun BedCapacityMetricsBody(
    summary: BedCapacitySummary,
    areaSqM: Double,
    unitSystem: UnitSystem,
    fitPreviews: List<CropFitEstimate>,
    onAddPlant: () -> Unit,
) {
    val activeFrac = ((summary.activeUtilizationPercent ?: 0.0) / PERCENT_DIVISOR).toFloat()
    val plannedFrac = ((summary.plannedUtilizationPercent ?: 0.0) / PERCENT_DIVISOR).toFloat()
    val isOvercrowded = summary.status == OccupancyStatus.OVERCROWDED

    CapacityProgressBar(
        activeFraction = activeFrac,
        plannedFraction = plannedFrac,
        isOvercrowded = isOvercrowded,
        modifier = Modifier.testTag("bed_capacity_progress_bar"),
    )
    BedCapacityUsageSummaryRow(summary = summary, areaSqM = areaSqM, unitSystem = unitSystem, isOvercrowded = isOvercrowded)
    if (isOvercrowded) {
        OvercrowdedWarningRow()
    }
    if (summary.cropShares.isNotEmpty()) {
        HorizontalDivider(modifier = Modifier.padding(vertical = Spacing.xs))
        Text(
            text = stringResource(R.string.bed_capacity_crop_breakdown_title),
            style = MaterialTheme.typography.labelLarge,
        )
        summary.cropShares.forEach { share ->
            CropShareRow(share = share, unitSystem = unitSystem)
        }
    }
    if (fitPreviews.isNotEmpty()) {
        BedCapacityFitSection(fitPreviews = fitPreviews, unitSystem = unitSystem, onAddPlant = onAddPlant)
    }
}

@Composable
private fun BedCapacityUsageSummaryRow(
    summary: BedCapacitySummary,
    areaSqM: Double,
    unitSystem: UnitSystem,
    isOvercrowded: Boolean,
) {
    val utilPctInt = kotlin.math.round(summary.utilizationPercent ?: 0.0).toInt()
    val usedFormatted = UnitConverter.formatArea(summary.totalCommittedSqM, unitSystem)
    val totalFormatted = UnitConverter.formatArea(areaSqM, unitSystem)
    val freeText =
        if (isOvercrowded) {
            stringResource(R.string.bed_capacity_over_format, UnitConverter.formatArea(summary.overageSqM, unitSystem))
        } else {
            stringResource(R.string.bed_capacity_free_format, UnitConverter.formatArea(summary.remainingSqM ?: 0.0, unitSystem))
        }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.bed_capacity_usage_format, utilPctInt, usedFormatted, totalFormatted),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = freeText,
            style = MaterialTheme.typography.labelMedium,
            color = if (isOvercrowded) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        )
    }
    if (summary.activeOccupiedSqM > 0.0 || summary.plannedOccupiedSqM > 0.0) {
        Text(
            text =
                stringResource(
                    R.string.bed_capacity_active_planned_breakdown_format,
                    UnitConverter.formatArea(summary.activeOccupiedSqM, unitSystem),
                    UnitConverter.formatArea(summary.plannedOccupiedSqM, unitSystem),
                ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BedCapacityFitSection(
    fitPreviews: List<CropFitEstimate>,
    unitSystem: UnitSystem,
    onAddPlant: () -> Unit,
) {
    HorizontalDivider(modifier = Modifier.padding(vertical = Spacing.xs))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.bed_capacity_fit_estimator_title),
            style = MaterialTheme.typography.labelLarge,
        )
        TextButton(
            onClick = onAddPlant,
            modifier = Modifier.testTag("bed_capacity_add_plant_button"),
        ) {
            Text(stringResource(R.string.action_add_plant))
        }
    }
    fitPreviews.forEach { estimate ->
        CropFitPreviewRow(estimate = estimate, unitSystem = unitSystem)
    }
}

@Composable
private fun OvercrowdedWarningRow() {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth().testTag("bed_capacity_overcrowded_banner"),
    ) {
        Row(
            modifier = Modifier.padding(Spacing.s),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
            )
            Text(
                text = stringResource(R.string.bed_capacity_overcrowded_warning),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

@Composable
private fun CropShareRow(
    share: OccupiedCropShare,
    unitSystem: UnitSystem,
) {
    val label =
        if (share.cultivarName != null) {
            "${share.plantName} (${share.cultivarName})"
        } else {
            share.plantName
        }
    val spacingText = UnitConverter.formatSpacingCm(share.spacingCm, unitSystem)
    val areaText = UnitConverter.formatArea(share.occupiedSqM, unitSystem)
    val pctInt = kotlin.math.round(share.percentOfBed ?: 0.0).toInt()
    val statusSuffix =
        if (share.isPlanned) " · ${stringResource(R.string.create_plant_status_planned)}" else ""
    val estSuffix = spacingProvenanceSuffix(share.resolutionSource, share.isEstimatedSpacing)
    val isGenericFallback = share.resolutionSource == SpacingResolutionSource.DEFAULT_FALLBACK
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = Spacing.s)) {
            Text(
                text = "$label × ${share.quantity}$statusSuffix",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = stringResource(R.string.bed_capacity_crop_spacing_line_format, spacingText, estSuffix),
                style = MaterialTheme.typography.labelSmall,
                color = if (isGenericFallback) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = "$areaText ($pctInt%)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CropFitPreviewRow(
    estimate: CropFitEstimate,
    unitSystem: UnitSystem,
) {
    val spacingText = UnitConverter.formatSpacingCm(estimate.spec.spacingCm, unitSystem)
    val provenanceSuffix = spacingProvenanceSuffix(estimate.spec.resolutionSource, estimate.spec.isEstimatedFallback)
    val isGenericFallback = estimate.spec.resolutionSource == SpacingResolutionSource.DEFAULT_FALLBACK
    val fitCount = estimate.additionalFitRemaining ?: estimate.maxInEmptyBed ?: 0
    val grid = estimate.gridLayout
    val fitLabel =
        when {
            fitCount <= 0 -> stringResource(R.string.bed_capacity_fit_none)
            grid != null && estimate.additionalFitRemaining == estimate.maxInEmptyBed ->
                stringResource(R.string.bed_capacity_fit_grid_format, fitCount, grid.rows, grid.plantsPerRow)
            else -> stringResource(R.string.bed_capacity_fit_remaining_format, fitCount)
        }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = Spacing.s)) {
            Text(
                text = "${estimate.spec.plantName} ($spacingText$provenanceSuffix)",
                style = MaterialTheme.typography.bodySmall,
                color = if (isGenericFallback) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
            if (isGenericFallback) {
                Text(
                    text = stringResource(R.string.bed_capacity_generic_fallback_warning),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        Text(
            text = fitLabel,
            style = MaterialTheme.typography.labelMedium,
            color = if (fitCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun spacingProvenanceSuffix(
    source: SpacingResolutionSource,
    isEstimated: Boolean,
): String {
    val resId =
        when (source) {
            SpacingResolutionSource.CULTIVAR_OVERRIDE -> R.string.bed_capacity_source_cultivar_override
            SpacingResolutionSource.TYPICAL_FACT -> if (isEstimated) R.string.bed_capacity_estimated_spacing_short else null
            SpacingResolutionSource.RANGE_MIDPOINT -> R.string.bed_capacity_source_midpoint
            SpacingResolutionSource.CONSERVATIVE_MAX -> R.string.bed_capacity_source_max_bound
            SpacingResolutionSource.MATURE_WIDTH -> R.string.bed_capacity_source_mature_width
            SpacingResolutionSource.LOWER_BOUND_FALLBACK -> R.string.bed_capacity_source_lower_bound
            SpacingResolutionSource.DEFAULT_FALLBACK -> R.string.bed_capacity_source_default_fallback
        }
    return resId?.let { " · ${stringResource(it)}" }.orEmpty()
}

@Composable
private fun CapacityStatusChip(status: OccupancyStatus) {
    val containerColor =
        when (status) {
            OccupancyStatus.OVERCROWDED -> MaterialTheme.colorScheme.errorContainer
            OccupancyStatus.FULL, OccupancyStatus.NEAR_CAPACITY -> MaterialTheme.colorScheme.tertiaryContainer
            OccupancyStatus.PLENTY_OF_ROOM, OccupancyStatus.EMPTY -> MaterialTheme.colorScheme.primaryContainer
            OccupancyStatus.UNKNOWN_DIMENSIONS -> MaterialTheme.colorScheme.surfaceContainerHigh
        }
    val contentColor =
        when (status) {
            OccupancyStatus.OVERCROWDED -> MaterialTheme.colorScheme.onErrorContainer
            OccupancyStatus.FULL, OccupancyStatus.NEAR_CAPACITY -> MaterialTheme.colorScheme.onTertiaryContainer
            OccupancyStatus.PLENTY_OF_ROOM, OccupancyStatus.EMPTY -> MaterialTheme.colorScheme.onPrimaryContainer
            OccupancyStatus.UNKNOWN_DIMENSIONS -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    Surface(
        color = containerColor,
        shape = MaterialTheme.shapes.small,
    ) {
        Text(
            text = stringResource(occupancyStatusLabelRes(status)),
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            modifier = Modifier.padding(horizontal = Spacing.s, vertical = Spacing.xs),
        )
    }
}

@StringRes
fun occupancyStatusLabelRes(status: OccupancyStatus): Int =
    when (status) {
        OccupancyStatus.EMPTY -> R.string.bed_capacity_status_empty
        OccupancyStatus.PLENTY_OF_ROOM -> R.string.bed_capacity_status_room
        OccupancyStatus.NEAR_CAPACITY -> R.string.bed_capacity_status_near_full
        OccupancyStatus.FULL -> R.string.bed_capacity_status_full
        OccupancyStatus.OVERCROWDED -> R.string.bed_capacity_status_overcrowded
        OccupancyStatus.UNKNOWN_DIMENSIONS -> R.string.bed_capacity_status_unknown
    }

@Composable
fun DimensionPreviewBanner(
    lengthMetres: Double?,
    widthMetres: Double?,
    heightMetres: Double?,
    diameterMetres: Double?,
    explicitAreaSqM: Double?,
    unitSystem: UnitSystem,
    modifier: Modifier = Modifier,
) {
    val computedAreaSqM =
        computePreviewAreaSqM(
            lengthMetres = lengthMetres,
            widthMetres = widthMetres,
            diameterMetres = diameterMetres,
            explicitAreaSqM = explicitAreaSqM,
        ) ?: return

    val areaStr = UnitConverter.formatArea(computedAreaSqM, unitSystem)
    val volumeStr =
        heightMetres?.takeIf { it > 0.0 }?.let { h ->
            val vol = computedAreaSqM * h
            "${UnitConverter.formatNumber(UnitConverter.volumeToDisplay(vol, unitSystem))} ${UnitConverter.volumeUnitLabel(unitSystem)}"
        }

    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.small,
        modifier = modifier.fillMaxWidth().testTag("dimension_preview_banner"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.s, vertical = Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Straighten,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            val text =
                if (volumeStr != null) {
                    stringResource(R.string.form_growing_space_calculated_area_volume_format, areaStr, volumeStr)
                } else {
                    stringResource(R.string.form_growing_space_calculated_area_format, areaStr)
                }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

private fun computePreviewAreaSqM(
    lengthMetres: Double?,
    widthMetres: Double?,
    diameterMetres: Double?,
    explicitAreaSqM: Double?,
): Double? =
    when {
        explicitAreaSqM != null && explicitAreaSqM > 0.0 -> explicitAreaSqM
        diameterMetres != null && diameterMetres > 0.0 -> {
            val radius = diameterMetres / 2.0
            PI * radius * radius
        }
        lengthMetres != null && lengthMetres > 0.0 && widthMetres != null && widthMetres > 0.0 ->
            lengthMetres * widthMetres
        else -> null
    }
