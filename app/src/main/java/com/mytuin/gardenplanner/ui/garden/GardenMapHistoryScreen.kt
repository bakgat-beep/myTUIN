package com.mytuin.gardenplanner.ui.garden

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Yard
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.ui.components.EmptyState
import com.mytuin.gardenplanner.ui.components.ErrorState
import com.mytuin.gardenplanner.ui.components.labels.plantInstanceLifecycleLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing

private val PLANTINGS_PANEL_MAX_HEIGHT = 220.dp
private val PANEL_TONAL_ELEVATION = 1.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GardenMapHistoryScreen(
    onNavigateBack: () -> Unit,
    onOpenUnifiedHistory: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: GardenMapHistoryViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        containerColor = Color.Transparent,
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                title = { Text(stringResource(R.string.garden_history_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_action),
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = onOpenUnifiedHistory,
                        modifier = Modifier.testTag("map_history_open_ledger_button"),
                    ) {
                        Text(stringResource(R.string.unified_history_action_short))
                    }
                },
            )
        },
    ) { innerPadding ->
        GardenMapHistoryContent(
            uiState = uiState,
            onTimeChange = viewModel::setTime,
            onJumpToNow = viewModel::jumpToNow,
            onSpaceFilterChange = viewModel::setSpaceFilter,
            onRetry = viewModel::retry,
            modifier = Modifier.padding(innerPadding),
        )
    }
}

@Composable
fun GardenMapHistoryContent(
    uiState: GardenMapHistoryUiState,
    onTimeChange: (Long) -> Unit,
    onJumpToNow: () -> Unit,
    modifier: Modifier = Modifier,
    onSpaceFilterChange: (String?) -> Unit = {},
    onRetry: () -> Unit = {},
) {
    when (uiState) {
        GardenMapHistoryUiState.Loading ->
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        GardenMapHistoryUiState.NoGarden ->
            EmptyState(
                title = stringResource(R.string.garden_history_no_garden_title),
                description = stringResource(R.string.garden_history_no_garden_description),
                icon = Icons.Filled.Yard,
                modifier = modifier.fillMaxSize(),
            )
        GardenMapHistoryUiState.NoShapes ->
            EmptyState(
                title = stringResource(R.string.garden_history_no_shapes_title),
                description = stringResource(R.string.garden_history_no_shapes_description),
                icon = Icons.Filled.Yard,
                modifier = modifier.fillMaxSize(),
            )
        GardenMapHistoryUiState.NoHistory ->
            EmptyState(
                title = stringResource(R.string.garden_history_no_history_title),
                description = stringResource(R.string.garden_history_no_history_description),
                icon = Icons.Filled.History,
                modifier = modifier.fillMaxSize(),
            )
        GardenMapHistoryUiState.Error ->
            ErrorState(
                message = stringResource(R.string.garden_history_error),
                onRetry = onRetry,
                modifier = modifier,
            )
        is GardenMapHistoryUiState.Ready ->
            ReadyHistory(
                uiState = uiState,
                onTimeChange = onTimeChange,
                onJumpToNow = onJumpToNow,
                onSpaceFilterChange = onSpaceFilterChange,
                modifier = modifier,
            )
    }
}

@Composable
private fun ReadyHistory(
    uiState: GardenMapHistoryUiState.Ready,
    onTimeChange: (Long) -> Unit,
    onJumpToNow: () -> Unit,
    onSpaceFilterChange: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val handle = rememberShapesCanvasHandle()
    var showPlantingsPanel by rememberSaveable { mutableStateOf(true) }

    Column(modifier = modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            GardenShapesCanvas(
                handle = handle,
                shapes = uiState.shapes,
                viewport = uiState.viewport,
                origin = uiState.origin,
                selectedShapeId = uiState.selectedSpaceFilterId,
                onShapeTap = { tappedId ->
                    val isSpace = uiState.spaceFilterOptions.any { it.first == tappedId }
                    if (isSpace) {
                        val nextFilter = if (uiState.selectedSpaceFilterId == tappedId) null else tappedId
                        onSpaceFilterChange(nextFilter)
                        showPlantingsPanel = true
                    }
                },
                basemap = uiState.mapBasemap,
                hasValidCoordinates = uiState.hasValidCoordinates,
                modifier = Modifier.fillMaxSize(),
            )
        }
        HistoricalPlantingsPanel(
            plantings = uiState.plantingsAtTime,
            spaceOptions = uiState.spaceFilterOptions,
            selectedSpaceId = uiState.selectedSpaceFilterId,
            expanded = showPlantingsPanel,
            onToggleExpanded = { showPlantingsPanel = !showPlantingsPanel },
            onSelectSpace = onSpaceFilterChange,
        )
        HistorySlider(
            currentTime = uiState.currentTime,
            minTime = uiState.timeline.minTime,
            maxTime = uiState.timeline.maxTime,
            onTimeChange = onTimeChange,
            onJumpToNow = onJumpToNow,
            yearMilestones = uiState.timeline.yearMilestones,
            zoneId = uiState.zoneId,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun HistoricalPlantingsPanel(
    plantings: List<HistoricalPlantingEntry>,
    spaceOptions: List<Pair<String, String>>,
    selectedSpaceId: String?,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onSelectSpace: (String?) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("history_plantings_panel"),
        tonalElevation = PANEL_TONAL_ELEVATION,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screenMargin, vertical = Spacing.xs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Eco, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = stringResource(R.string.garden_history_plantings_title, plantings.size),
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                TextButton(onClick = onToggleExpanded, modifier = Modifier.testTag("history_toggle_plantings")) {
                    Text(
                        text =
                            if (expanded) {
                                stringResource(R.string.garden_history_hide_panel)
                            } else {
                                stringResource(R.string.garden_history_show_panel)
                            },
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
                        contentDescription = null,
                    )
                }
            }
            if (expanded) {
                Text(
                    text = stringResource(R.string.garden_history_scope_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = Spacing.xs),
                )
                if (spaceOptions.isNotEmpty()) {
                    HistorySpaceFilterRow(
                        spaceOptions = spaceOptions,
                        selectedSpaceId = selectedSpaceId,
                        onSelectSpace = onSelectSpace,
                    )
                }
                HistoricalPlantingsList(plantings = plantings)
            }
        }
    }
}

@Composable
private fun HistorySpaceFilterRow(
    spaceOptions: List<Pair<String, String>>,
    selectedSpaceId: String?,
    onSelectSpace: (String?) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        FilterChip(
            selected = selectedSpaceId == null,
            onClick = { onSelectSpace(null) },
            label = { Text(stringResource(R.string.garden_history_all_spaces)) },
        )
        spaceOptions.forEach { (id, name) ->
            FilterChip(
                selected = selectedSpaceId == id,
                onClick = { onSelectSpace(if (selectedSpaceId == id) null else id) },
                label = { Text(name) },
            )
        }
    }
}

@Composable
private fun HistoricalPlantingsList(plantings: List<HistoricalPlantingEntry>) {
    if (plantings.isEmpty()) {
        Text(
            text = stringResource(R.string.garden_history_plantings_empty),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = Spacing.s),
        )
        return
    }
    val unplacedLabel = stringResource(R.string.garden_history_unplaced_group)
    val grouped =
        plantings.groupBy { it.growingSpaceId ?: "__unplaced__" }.entries.toList()
    LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = PLANTINGS_PANEL_MAX_HEIGHT).padding(bottom = Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        items(grouped, key = { it.key }) { (_, entries) ->
            val spaceLabel = entries.firstOrNull()?.growingSpaceName ?: unplacedLabel
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Column(modifier = Modifier.padding(Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(
                        text = spaceLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    entries.forEach { entry ->
                        HistoricalPlantingRow(entry = entry)
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoricalPlantingRow(entry: HistoricalPlantingEntry) {
    val lifecycleLabel =
        entry.lifecycle?.let { lifecycle ->
            val base = stringResource(plantInstanceLifecycleLabelRes(lifecycle))
            if (entry.lifecycleIsCurrent) {
                stringResource(R.string.garden_history_lifecycle_current_format, base)
            } else {
                base
            }
        }
    val cultivarLabel =
        entry.cultivarName?.let { cultivar ->
            if (entry.cultivarIsCurrent) {
                stringResource(R.string.garden_history_lifecycle_current_format, cultivar)
            } else {
                cultivar
            }
        }
    val details =
        listOfNotNull(
            cultivarLabel,
            lifecycleLabel,
            entry.dateSummary,
        ).joinToString(" · ")
    val displayName = entry.plantName.ifBlank { stringResource(R.string.map_shape_kind_plant) }
    Text(
        text = if (details.isNotEmpty()) "$displayName — $details" else displayName,
        style = MaterialTheme.typography.bodySmall,
    )
}
