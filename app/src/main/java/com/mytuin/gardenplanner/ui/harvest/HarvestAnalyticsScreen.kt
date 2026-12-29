package com.mytuin.gardenplanner.ui.harvest

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.analytics.HarvestAnalyticsSummary
import com.mytuin.gardenplanner.domain.analytics.MonthlyYieldPoint
import com.mytuin.gardenplanner.domain.analytics.RankedHarvestTotal
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.ui.components.EmptyState
import com.mytuin.gardenplanner.ui.components.labels.harvestLossCauseLabelRes
import com.mytuin.gardenplanner.ui.components.labels.monthShortLabelRes
import com.mytuin.gardenplanner.ui.components.labels.preservationMethodLabelRes
import com.mytuin.gardenplanner.ui.theme.PaperCardDefaults
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.util.Locale

private const val KG_TO_LB = 2.20462
private const val LITRE_TO_GAL = 0.264172

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HarvestAnalyticsScreen(
    onBack: () -> Unit,
    viewModel: HarvestAnalyticsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val exportLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("text/csv"),
        ) { uri ->
            if (uri != null) viewModel.exportCsvToUri(uri)
        }

    LaunchedEffect(uiState.exportFeedbackRes, uiState.errorRes) {
        val messageRes = uiState.exportFeedbackRes ?: uiState.errorRes ?: return@LaunchedEffect
        try {
            snackbarHostState.showSnackbar(context.getString(messageRes))
        } finally {
            viewModel.clearMessages()
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text(stringResource(R.string.harvest_analytics_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("harvest_analytics_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    IconButton(
                        onClick = { exportLauncher.launch(uiState.suggestedCsvFileName) },
                        enabled = uiState.summary != null && uiState.summary?.isEmpty == false,
                        modifier = Modifier.testTag("harvest_analytics_export_csv"),
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = stringResource(R.string.harvest_export_csv_action))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        val summary = uiState.summary
        when {
            uiState.isLoading -> {
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            summary == null || summary.isEmpty -> {
                Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    PeriodFilterRow(uiState.selectedPeriod, viewModel::selectPeriod)
                    EmptyState(
                        title = stringResource(R.string.harvest_analytics_empty_title),
                        description = stringResource(R.string.harvest_analytics_empty_desc),
                        icon = Icons.Outlined.Eco,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(innerPadding).testTag("harvest_analytics_list"),
                    contentPadding = PaddingValues(Spacing.screenMargin),
                    verticalArrangement = Arrangement.spacedBy(Spacing.m),
                ) {
                    item {
                        PeriodFilterRow(uiState.selectedPeriod, viewModel::selectPeriod)
                    }
                    item {
                        KpiTotalsRow(summary, uiState.unitSystem)
                    }
                    item {
                        YearOverYearComparisonCard(summary, uiState.unitSystem)
                    }
                    if (summary.topCrops.isNotEmpty()) {
                        item {
                            RankedBarCard(
                                title = stringResource(R.string.harvest_analytics_top_crops),
                                items = summary.topCrops,
                                unitSystem = uiState.unitSystem,
                                barColor = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    if (summary.topSpaces.isNotEmpty()) {
                        item {
                            RankedBarCard(
                                title = stringResource(R.string.harvest_analytics_top_spaces),
                                items = summary.topSpaces,
                                unitSystem = uiState.unitSystem,
                                barColor = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                    if (summary.preservationBreakdown.isNotEmpty()) {
                        item {
                            PreservationCard(summary, uiState.unitSystem)
                        }
                    }
                    if (summary.lossCauseBreakdown.isNotEmpty()) {
                        item {
                            LossCausesCard(summary, uiState.unitSystem)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodFilterRow(
    selected: HarvestPeriodFilter,
    onSelect: (HarvestPeriodFilter) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        val options =
            listOf(
                HarvestPeriodFilter.THIS_SEASON to R.string.harvest_period_season,
                HarvestPeriodFilter.THIS_YEAR to R.string.harvest_period_this_year,
                HarvestPeriodFilter.LAST_YEAR to R.string.harvest_period_last_year,
                HarvestPeriodFilter.ALL_TIME to R.string.harvest_period_all_time,
            )
        options.forEach { (filter, labelRes) ->
            FilterChip(
                selected = selected == filter,
                onClick = { onSelect(filter) },
                label = { Text(stringResource(labelRes)) },
                modifier = Modifier.testTag("harvest_period_${filter.name.lowercase(Locale.ROOT)}"),
            )
        }
    }
}

@Composable
private fun KpiTotalsRow(
    summary: HarvestAnalyticsSummary,
    unitSystem: UnitSystem,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            KpiTile(
                title = stringResource(R.string.harvest_kpi_mass),
                value = formatMass(summary.totalMassKg, unitSystem),
                subtitle = stringResource(R.string.harvest_kpi_entries_format, summary.harvestEventCount),
                icon = Icons.Outlined.LocalFlorist,
                modifier = Modifier.weight(1f),
            )
            KpiTile(
                title = stringResource(R.string.harvest_kpi_volume),
                value = formatVolume(summary.totalVolumeLitres, unitSystem),
                subtitle = if (unitSystem == UnitSystem.IMPERIAL) "gal" else "L",
                icon = Icons.Outlined.WaterDrop,
                modifier = Modifier.weight(1f),
            )
            KpiTile(
                title = stringResource(R.string.harvest_kpi_count),
                value = String.format(Locale.getDefault(), "%.0f", summary.totalCountItems),
                subtitle = stringResource(R.string.harvest_kpi_units_label),
                icon = Icons.Outlined.Inventory2,
                modifier = Modifier.weight(1f),
            )
        }
        if (summary.lossEventCount > 0) {
            val lossText =
                if (summary.totalLossMassKg > 0.0) {
                    "${stringResource(R.string.harvest_kpi_losses_format, summary.lossEventCount)} · ${formatMass(summary.totalLossMassKg, unitSystem)}"
                } else {
                    stringResource(R.string.harvest_kpi_losses_format, summary.lossEventCount)
                }
            Text(
                text = lossText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 4.dp).testTag("harvest_kpi_losses_summary"),
            )
        }
    }
}

@Composable
private fun KpiTile(
    title: String,
    value: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.s), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text(text = title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RankedBarCard(
    title: String,
    items: List<RankedHarvestTotal>,
    unitSystem: UnitSystem,
    barColor: Color,
) {
    val hasMass = items.any { it.massKg > 0.0 }
    val hasVolume = items.any { it.volumeLitres > 0.0 }
    val hasCount = items.any { it.countTotal > 0.0 }
    val maxMass = items.maxOfOrNull { it.massKg }?.coerceAtLeast(0.01) ?: 1.0
    val maxVolume = items.maxOfOrNull { it.volumeLitres }?.coerceAtLeast(0.01) ?: 1.0
    val maxCount = items.maxOfOrNull { it.countTotal }?.coerceAtLeast(1.0) ?: 1.0
    val maxEntries = items.maxOfOrNull { it.entryCount.toDouble() }?.coerceAtLeast(1.0) ?: 1.0

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            items.forEach { item ->
                val fraction =
                    when {
                        hasMass -> if (item.massKg > 0.0) (item.massKg / maxMass).toFloat().coerceIn(0.05f, 1f) else 0f
                        hasVolume -> if (item.volumeLitres > 0.0) (item.volumeLitres / maxVolume).toFloat().coerceIn(0.05f, 1f) else 0f
                        hasCount -> if (item.countTotal > 0.0) (item.countTotal / maxCount).toFloat().coerceIn(0.05f, 1f) else 0f
                        else -> (item.entryCount.toDouble() / maxEntries).toFloat().coerceIn(0.05f, 1f)
                    }
                val valueLabel =
                    formatBreakdownTotals(
                        massKg = item.massKg,
                        volumeLitres = item.volumeLitres,
                        countTotal = item.countTotal,
                        unitSystem = unitSystem,
                    ).ifEmpty { stringResource(R.string.harvest_kpi_entries_format, item.entryCount) }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(Spacing.s))
                        Text(
                            text = valueLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (fraction > 0f) {
                        LinearProgressIndicator(
                            progress = { fraction },
                            color = barColor,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreservationCard(
    summary: HarvestAnalyticsSummary,
    unitSystem: UnitSystem,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(text = stringResource(R.string.harvest_analytics_preservation), style = MaterialTheme.typography.titleSmall)
            summary.preservationBreakdown.entries.sortedByDescending { it.value }.forEach { (method, count) ->
                val totals =
                    formatBreakdownTotals(
                        massKg = summary.preservationMassKg[method] ?: 0.0,
                        volumeLitres = summary.preservationVolumeLitres[method] ?: 0.0,
                        countTotal = summary.preservationCountTotal[method] ?: 0.0,
                        unitSystem = unitSystem,
                    )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(preservationMethodLabelRes(method)), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.width(Spacing.s))
                    Text(
                        text = if (totals.isNotEmpty()) "$totals · $count" else "$count",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun LossCausesCard(
    summary: HarvestAnalyticsSummary,
    unitSystem: UnitSystem,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(text = stringResource(R.string.harvest_analytics_losses), style = MaterialTheme.typography.titleSmall)
            summary.lossCauseBreakdown.entries.sortedByDescending { it.value }.forEach { (cause, count) ->
                val totals =
                    formatBreakdownTotals(
                        massKg = summary.lossCauseMassKg[cause] ?: 0.0,
                        volumeLitres = summary.lossCauseVolumeLitres[cause] ?: 0.0,
                        countTotal = summary.lossCauseCountTotal[cause] ?: 0.0,
                        unitSystem = unitSystem,
                    )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(harvestLossCauseLabelRes(cause)), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.width(Spacing.s))
                    Text(
                        text = if (totals.isNotEmpty()) "$totals · $count" else "$count",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

private fun formatBreakdownTotals(
    massKg: Double,
    volumeLitres: Double,
    countTotal: Double,
    unitSystem: UnitSystem,
): String {
    val parts = mutableListOf<String>()
    if (massKg > 0.0) parts += formatMass(massKg, unitSystem)
    if (volumeLitres > 0.0) parts += formatVolume(volumeLitres, unitSystem)
    if (countTotal > 0.0) parts += String.format(Locale.getDefault(), "%.0f", countTotal)
    return parts.joinToString(" + ")
}

@Composable
private fun YearOverYearComparisonCard(
    summary: HarvestAnalyticsSummary,
    unitSystem: UnitSystem,
) {
    val currentColor = MaterialTheme.colorScheme.primary
    val prevColor = MaterialTheme.colorScheme.outlineVariant
    val maxMonth =
        summary.yearOverYearMonths
            .maxOfOrNull { maxOf(it.currentYearMassKg, it.previousYearMassKg) }
            ?.coerceAtLeast(0.01) ?: 1.0

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.harvest_analytics_yoy_title, summary.currentYear - 1, summary.currentYear),
                    style = MaterialTheme.typography.titleSmall,
                )
                summary.yoyDeltaPercent?.let { delta ->
                    val sign = if (delta >= 0) "+" else ""
                    Surface(
                        color = if (delta >= 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = "$sign${String.format(Locale.getDefault(), "%.0f", delta)}%",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m), verticalAlignment = Alignment.CenterVertically) {
                LegendDot(currentColor, "${summary.currentYear}: ${formatMass(summary.currentYearMassKg, unitSystem)}")
                LegendDot(prevColor, "${summary.currentYear - 1}: ${formatMass(summary.previousYearMassKg, unitSystem)}")
            }
            MonthlyComparisonBars(
                points = summary.yearOverYearMonths,
                maxMonth = maxMonth,
                currentColor = currentColor,
                prevColor = prevColor,
            )
        }
    }
}

@Composable
private fun LegendDot(
    color: androidx.compose.ui.graphics.Color,
    label: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(modifier = Modifier.size(10.dp)) {
            drawCircle(color = color)
        }
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MonthlyComparisonBars(
    points: List<MonthlyYieldPoint>,
    maxMonth: Double,
    currentColor: androidx.compose.ui.graphics.Color,
    prevColor: androidx.compose.ui.graphics.Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(modifier = Modifier.fillMaxWidth().height(92.dp)) {
            val groupWidth = size.width / points.size.coerceAtLeast(1)
            val barWidth = (groupWidth * 0.34f).coerceAtLeast(4f)
            points.forEachIndexed { idx, pt ->
                val xStart = idx * groupWidth + (groupWidth - barWidth * 2f - 2f) / 2f
                val prevH = ((pt.previousYearMassKg / maxMonth) * size.height).toFloat()
                val currH = ((pt.currentYearMassKg / maxMonth) * size.height).toFloat()
                if (prevH > 0f) {
                    drawRoundRect(
                        color = prevColor,
                        topLeft = Offset(xStart, size.height - prevH),
                        size = Size(barWidth, prevH),
                        cornerRadius = CornerRadius(3f, 3f),
                    )
                }
                if (currH > 0f) {
                    drawRoundRect(
                        color = currentColor,
                        topLeft = Offset(xStart + barWidth + 2f, size.height - currH),
                        size = Size(barWidth, currH),
                        cornerRadius = CornerRadius(3f, 3f),
                    )
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            points.forEach { pt ->
                val monthText = monthShortLabelRes(pt.month)?.let { stringResource(it).take(1) } ?: pt.month.toString()
                Text(
                    text = monthText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

internal fun formatMass(
    massKg: Double,
    unitSystem: UnitSystem,
): String =
    if (unitSystem == UnitSystem.IMPERIAL) {
        String.format(Locale.getDefault(), "%.1f lb", massKg * KG_TO_LB)
    } else {
        String.format(Locale.getDefault(), "%.1f kg", massKg)
    }

internal fun formatVolume(
    litres: Double,
    unitSystem: UnitSystem,
): String =
    if (unitSystem == UnitSystem.IMPERIAL) {
        String.format(Locale.getDefault(), "%.1f gal", litres * LITRE_TO_GAL)
    } else {
        String.format(Locale.getDefault(), "%.1f L", litres)
    }
