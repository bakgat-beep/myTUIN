package com.mytuin.gardenplanner.ui.garden

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Yard
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.mytuin.gardenplanner.ui.activity.EditLogDialog
import com.mytuin.gardenplanner.ui.activity.EditableLogRecord
import com.mytuin.gardenplanner.ui.components.EmptyState
import com.mytuin.gardenplanner.ui.components.ErrorState
import com.mytuin.gardenplanner.ui.components.labels.activityDetailMethodLabelRes
import com.mytuin.gardenplanner.ui.components.labels.activityTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.confidenceLabelRes
import com.mytuin.gardenplanner.ui.components.labels.experimentStatusLabelRes
import com.mytuin.gardenplanner.ui.components.labels.harvestLossCauseLabelRes
import com.mytuin.gardenplanner.ui.components.labels.harvestSizeCategoryLabelRes
import com.mytuin.gardenplanner.ui.components.labels.measurementPropertyLabelRes
import com.mytuin.gardenplanner.ui.components.labels.observationTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.planningStatusLabelRes
import com.mytuin.gardenplanner.ui.components.labels.plantInstanceLifecycleLabelRes
import com.mytuin.gardenplanner.ui.components.labels.preservationMethodLabelRes
import com.mytuin.gardenplanner.ui.components.labels.recommendationStatusLabelRes
import com.mytuin.gardenplanner.ui.components.labels.userDecisionTypeLabelRes
import com.mytuin.gardenplanner.ui.planner.RecommendationSnapshotDialog
import com.mytuin.gardenplanner.ui.sources.SourceCitationBadge
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.launch

@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnifiedHistoryScreen(
    onNavigateBack: () -> Unit,
    onOpenMapHistory: () -> Unit,
    onPlantInstanceClick: (plantInstanceId: String) -> Unit,
    onSpaceClick: (spaceId: String) -> Unit,
    onPlanClick: (planId: String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenDecisionHistory: () -> Unit = {},
    onSourceClick: (sourceId: String) -> Unit = {},
    viewModel: UnifiedHistoryViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var editingRecordKey by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    val editingRecord =
        remember(editingRecordKey, uiState) {
            val key = editingRecordKey ?: return@remember null
            val ready = uiState as? UnifiedHistoryUiState.Ready ?: return@remember null
            ready.yearGroups
                .asSequence()
                .flatMap { it.items.asSequence() }
                .mapNotNull { it.editableRecord }
                .firstOrNull { it.savedKey == key }
        }
    val editedFeedback = stringResource(R.string.edit_log_saved_feedback)

    UnifiedHistoryDialogsOverlay(
        uiState = uiState,
        editingRecord = editingRecord,
        onDismissEdit = { editingRecordKey = null },
        onEditSaved = { coroutineScope.launch { snackbarHostState.showSnackbar(editedFeedback) } },
        onDismissSnapshot = viewModel::dismissRecommendationSnapshot,
        onSpaceClick = onSpaceClick,
        onPlanClick = onPlanClick,
        onSourceClick = onSourceClick,
    )

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        containerColor = Color.Transparent,
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection).testTag("unified_history_screen"),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            UnifiedHistoryTopBar(
                onNavigateBack = onNavigateBack,
                onOpenDecisionHistory = onOpenDecisionHistory,
                onOpenMapHistory = onOpenMapHistory,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        UnifiedHistoryContent(
            uiState = uiState,
            viewModel = viewModel,
            onEditRecord = { editingRecordKey = it.savedKey },
            onOpenDecisionHistory = onOpenDecisionHistory,
            onSourceClick = onSourceClick,
            onItemClick = { item ->
                when {
                    item.recommendationId != null &&
                        (item.kind is UnifiedHistoryKind.DecisionEntry || item.kind is UnifiedHistoryKind.RecommendationEntry) ->
                        viewModel.inspectRecommendation(item.recommendationId)
                    item.plantInstanceId != null -> onPlantInstanceClick(item.plantInstanceId)
                    item.spaceId != null -> onSpaceClick(item.spaceId)
                    item.planId != null -> onPlanClick(item.planId)
                }
            },
            modifier = Modifier.padding(innerPadding),
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun UnifiedHistoryDialogsOverlay(
    uiState: UnifiedHistoryUiState,
    editingRecord: EditableLogRecord?,
    onDismissEdit: () -> Unit,
    onEditSaved: () -> Unit,
    onDismissSnapshot: () -> Unit,
    onSpaceClick: (String) -> Unit,
    onPlanClick: (String) -> Unit,
    onSourceClick: (String) -> Unit,
) {
    editingRecord?.let { record ->
        EditLogDialog(record = record, onDismiss = onDismissEdit, onSaved = onEditSaved)
    }

    (uiState as? UnifiedHistoryUiState.Ready)?.inspectedSnapshot?.let { snapshot ->
        RecommendationSnapshotDialog(
            snapshot = snapshot,
            zoneId = uiState.zoneId,
            onDismiss = onDismissSnapshot,
            onOpenSpace = { spaceId ->
                onDismissSnapshot()
                onSpaceClick(spaceId)
            },
            onOpenPlan = { planId ->
                onDismissSnapshot()
                onPlanClick(planId)
            },
            onOpenSource = { sourceId ->
                onDismissSnapshot()
                onSourceClick(sourceId)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnifiedHistoryTopBar(
    onNavigateBack: () -> Unit,
    onOpenDecisionHistory: () -> Unit,
    onOpenMapHistory: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior,
) {
    TopAppBar(
        scrollBehavior = scrollBehavior,
        colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        title = { Text(stringResource(R.string.unified_history_title)) },
        navigationIcon = {
            IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("unified_history_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back_action))
            }
        },
        actions = {
            IconButton(
                onClick = onOpenDecisionHistory,
                modifier = Modifier.testTag("unified_history_decisions_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Insights,
                    contentDescription = stringResource(R.string.unified_history_decisions_link),
                )
            }
            IconButton(
                onClick = onOpenMapHistory,
                modifier = Modifier.testTag("unified_history_map_timeline_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Map,
                    contentDescription = stringResource(R.string.unified_history_map_view_action),
                )
            }
        },
    )
}

@Suppress("LongParameterList")
@Composable
private fun UnifiedHistoryContent(
    uiState: UnifiedHistoryUiState,
    viewModel: UnifiedHistoryViewModel,
    onEditRecord: (EditableLogRecord) -> Unit,
    onOpenDecisionHistory: () -> Unit,
    onSourceClick: (String) -> Unit,
    onItemClick: (UnifiedHistoryItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (uiState) {
        UnifiedHistoryUiState.Loading ->
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        UnifiedHistoryUiState.NoGarden ->
            EmptyState(
                title = stringResource(R.string.unified_history_no_garden_title),
                description = stringResource(R.string.unified_history_no_garden_desc),
                icon = Icons.Filled.Yard,
                modifier = modifier.fillMaxSize(),
            )
        UnifiedHistoryUiState.Error ->
            ErrorState(message = stringResource(R.string.unified_history_error), onRetry = viewModel::retry, modifier = modifier)
        is UnifiedHistoryUiState.Ready ->
            UnifiedHistoryReadyBody(
                state = uiState,
                viewModel = viewModel,
                onEditRecord = onEditRecord,
                onOpenDecisionHistory = onOpenDecisionHistory,
                onSourceClick = onSourceClick,
                onItemClick = onItemClick,
                modifier = modifier,
            )
    }
}

@Suppress("LongParameterList")
@Composable
private fun UnifiedHistoryReadyBody(
    state: UnifiedHistoryUiState.Ready,
    viewModel: UnifiedHistoryViewModel,
    onEditRecord: (EditableLogRecord) -> Unit,
    onOpenDecisionHistory: () -> Unit,
    onSourceClick: (String) -> Unit,
    onItemClick: (UnifiedHistoryItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        HistoryFilterControls(state = state, viewModel = viewModel)
        HorizontalDivider()
        if (state.yearGroups.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.unified_history_empty_title),
                description = stringResource(R.string.unified_history_empty_desc),
                icon = Icons.Filled.History,
                modifier = Modifier.fillMaxSize().testTag("unified_history_empty"),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().testTag("unified_history_list"),
                contentPadding = PaddingValues(Spacing.screenMargin),
                verticalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                if (state.findings.isNotEmpty()) {
                    item(key = "findings_summary_banner") {
                        FindingsSummaryBanner(
                            count = state.findings.size,
                            onReview = onOpenDecisionHistory,
                        )
                    }
                }
                state.yearGroups.forEach { group ->
                    item(key = "year_${group.year}") {
                        Text(
                            text = group.year.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = Spacing.xs).testTag("unified_history_year_${group.year}"),
                        )
                    }
                    items(group.items, key = { it.id }) { item ->
                        UnifiedHistoryItemCard(
                            item = item,
                            zoneId = state.zoneId,
                            onClick = { onItemClick(item) },
                            onEdit = { item.editableRecord?.let(onEditRecord) },
                            onSourceClick = onSourceClick,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FindingsSummaryBanner(
    count: Int,
    onReview: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth().testTag("unified_history_findings_banner"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.m, vertical = Spacing.s),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Insights, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                Text(
                    text = stringResource(R.string.unified_history_findings_banner_format, count),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            TextButton(onClick = onReview, modifier = Modifier.testTag("unified_history_review_findings_button")) {
                Text(stringResource(R.string.unified_history_open_findings_action))
            }
        }
    }
}

@Composable
private fun HistoryFilterControls(
    state: UnifiedHistoryUiState.Ready,
    viewModel: UnifiedHistoryViewModel,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screenMargin, vertical = Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = viewModel::setSearchQuery,
            placeholder = { Text(stringResource(R.string.unified_history_search_hint)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (state.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.setSearchQuery("") }) {
                        Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.form_action_clear))
                    }
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("unified_history_search_input"),
        )
        HistoryCategoryChips(selected = state.selectedCategory, onSelect = viewModel::selectCategory)
        HistorySecondaryFiltersRow(state = state, viewModel = viewModel)
        Text(
            text = stringResource(R.string.unified_history_count_format, state.totalCount),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HistoryCategoryChips(
    selected: UnifiedHistoryCategory,
    onSelect: (UnifiedHistoryCategory) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        UnifiedHistoryCategory.entries.forEach { category ->
            FilterChip(
                selected = selected == category,
                onClick = { onSelect(category) },
                label = { Text(stringResource(categoryLabelRes(category))) },
                modifier = Modifier.testTag("history_category_${category.name.lowercase()}"),
            )
        }
    }
}

@Composable
private fun HistorySecondaryFiltersRow(
    state: UnifiedHistoryUiState.Ready,
    viewModel: UnifiedHistoryViewModel,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        FilterChip(
            selected = state.includeArchived,
            onClick = { viewModel.setIncludeArchived(!state.includeArchived) },
            label = { Text(stringResource(R.string.unified_history_include_archived)) },
            modifier = Modifier.testTag("history_include_archived_chip"),
        )
        if (state.availableYears.isNotEmpty()) {
            FilterChip(
                selected = state.selectedYear == null,
                onClick = { viewModel.selectYear(null) },
                label = { Text(stringResource(R.string.unified_history_all_years)) },
                modifier = Modifier.testTag("history_year_all"),
            )
            state.availableYears.forEach { year ->
                FilterChip(
                    selected = state.selectedYear == year,
                    onClick = { viewModel.selectYear(if (state.selectedYear == year) null else year) },
                    label = { Text(year.toString()) },
                    modifier = Modifier.testTag("history_year_filter_$year"),
                )
            }
        }
        state.spaces.forEach { space ->
            FilterChip(
                selected = state.selectedSpaceId == space.id,
                onClick = { viewModel.selectSpace(if (state.selectedSpaceId == space.id) null else space.id) },
                label = { Text(space.name) },
                modifier = Modifier.testTag("history_space_filter_${space.id}"),
            )
        }
        state.plantFilterOptions.forEach { option ->
            FilterChip(
                selected = state.selectedPlantId == option.plantId,
                onClick = { viewModel.selectPlant(if (state.selectedPlantId == option.plantId) null else option.plantId) },
                label = { Text(option.displayName) },
                modifier = Modifier.testTag("history_plant_filter_${option.plantId}"),
            )
        }
    }
}

@Composable
private fun UnifiedHistoryItemCard(
    item: UnifiedHistoryItem,
    zoneId: ZoneId,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onSourceClick: (String) -> Unit,
) {
    val clickable =
        item.recommendationId != null || item.plantInstanceId != null || item.spaceId != null || item.planId != null
    val clickableModifier = if (clickable) Modifier.clickable(onClick = onClick) else Modifier
    Card(
        modifier = Modifier.fillMaxWidth().then(clickableModifier).testTag("history_item_${item.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(Spacing.m),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                HistoryItemHeader(item = item)
                HistoryItemMetadata(item = item, zoneId = zoneId)
                val measurementKind = item.kind as? UnifiedHistoryKind.MeasurementEntry
                if (measurementKind?.sourceId != null && measurementKind.sourceTitle != null) {
                    SourceCitationBadge(
                        sourceTitle = measurementKind.sourceTitle,
                        sourceStatus = measurementKind.sourceStatus,
                        onClick = { onSourceClick(measurementKind.sourceId) },
                        testTag = "history_item_source_${item.id}",
                    )
                }
                if (!item.notes.isNullOrBlank()) {
                    Text(
                        text = item.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (item.editableRecord != null) {
                IconButton(onClick = onEdit, modifier = Modifier.testTag("history_edit_${item.id}")) {
                    Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.edit_log_action))
                }
            }
        }
    }
}

@Composable
private fun HistoryItemHeader(item: UnifiedHistoryItem) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = historyKindTitle(item.kind), style = MaterialTheme.typography.titleSmall)
        if (item.isArchived) {
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.outlineVariant) {
                Text(
                    text = stringResource(R.string.status_archived),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = Spacing.xs, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun HistoryItemMetadata(
    item: UnifiedHistoryItem,
    zoneId: ZoneId = ZoneOffset.UTC,
) {
    val dateText =
        com.mytuin.gardenplanner.ui.components.DateFormatters
            .rememberMediumDate(item.timestampMillis, zoneId)
    val parts =
        buildList {
            add(dateText)
            item.spaceName?.let(::add)
            item.plantLabel?.let(::add)
            historyKindSubtitle(item.kind)?.let(::add)
        }
    Text(
        text = parts.joinToString(" · "),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun historyKindTitle(kind: UnifiedHistoryKind): String =
    when (kind) {
        is UnifiedHistoryKind.Planting -> kind.plantName
        is UnifiedHistoryKind.ActivityEntry -> activityKindTitle(kind)
        is UnifiedHistoryKind.ObservationEntry -> stringResource(observationTypeLabelRes(kind.observationType))
        is UnifiedHistoryKind.HarvestEntry -> stringResource(R.string.unified_history_harvest_format, kind.quantityText)
        is UnifiedHistoryKind.HarvestLossEntry -> stringResource(R.string.unified_history_loss_format, kind.quantityText)
        is UnifiedHistoryKind.MeasurementEntry ->
            "${stringResource(measurementPropertyLabelRes(kind.property))}: ${kind.valueText}"
        is UnifiedHistoryKind.PlanEntry ->
            stringResource(R.string.unified_history_plan_format, stringResource(activityTypeLabelRes(kind.planType)))
        is UnifiedHistoryKind.DecisionEntry ->
            stringResource(R.string.unified_history_decision_format, stringResource(userDecisionTypeLabelRes(kind.decisionType)))
        is UnifiedHistoryKind.RecommendationEntry ->
            stringResource(R.string.unified_history_rec_format, stringResource(recommendationStatusLabelRes(kind.status)))
        is UnifiedHistoryKind.ExperimentEntry -> kind.name
    }

@Composable
private fun activityKindTitle(kind: UnifiedHistoryKind.ActivityEntry): String {
    val typeLabel = stringResource(activityTypeLabelRes(kind.activityType))
    val methodLabel = activityDetailMethodLabelRes(kind.detail)?.let { stringResource(it) }
    val base =
        if (methodLabel != null) {
            stringResource(R.string.timeline_activity_with_method_format, typeLabel, methodLabel)
        } else {
            typeLabel
        }
    return kind.quantityText?.let { "$base ($it)" } ?: base
}

@Composable
private fun historyKindSubtitle(kind: UnifiedHistoryKind): String? =
    when (kind) {
        is UnifiedHistoryKind.Planting -> kind.lifecycle?.let { stringResource(plantInstanceLifecycleLabelRes(it)) }
        is UnifiedHistoryKind.ObservationEntry -> stringResource(confidenceLabelRes(kind.confidence))
        is UnifiedHistoryKind.HarvestEntry -> harvestKindSubtitle(kind)
        is UnifiedHistoryKind.HarvestLossEntry -> kind.cause?.let { stringResource(harvestLossCauseLabelRes(it)) }
        is UnifiedHistoryKind.MeasurementEntry -> stringResource(confidenceLabelRes(kind.confidence))
        is UnifiedHistoryKind.PlanEntry -> stringResource(planningStatusLabelRes(kind.status))
        is UnifiedHistoryKind.DecisionEntry ->
            kind.recommendationStatus?.let { stringResource(recommendationStatusLabelRes(it)) }
        is UnifiedHistoryKind.RecommendationEntry -> recommendationKindSubtitle(kind)
        is UnifiedHistoryKind.ExperimentEntry -> stringResource(experimentStatusLabelRes(kind.status))
        is UnifiedHistoryKind.ActivityEntry -> null
    }

@Composable
private fun harvestKindSubtitle(kind: UnifiedHistoryKind.HarvestEntry): String? =
    listOfNotNull(
        kind.sizeCategory?.let { stringResource(harvestSizeCategoryLabelRes(it)) },
        kind.preservationMethod?.let { stringResource(preservationMethodLabelRes(it)) },
    ).takeIf { it.isNotEmpty() }?.joinToString(" · ")

@Composable
private fun recommendationKindSubtitle(kind: UnifiedHistoryKind.RecommendationEntry): String =
    listOfNotNull(
        stringResource(confidenceLabelRes(kind.confidence)),
        if (kind.isExpired) stringResource(R.string.decision_history_expired_badge) else null,
    ).joinToString(" · ")

private fun categoryLabelRes(category: UnifiedHistoryCategory): Int =
    when (category) {
        UnifiedHistoryCategory.ALL -> R.string.space_timeline_filter_all
        UnifiedHistoryCategory.PLANTINGS -> R.string.unified_history_cat_plantings
        UnifiedHistoryCategory.ACTIVITIES -> R.string.unified_history_cat_activities
        UnifiedHistoryCategory.OBSERVATIONS -> R.string.unified_history_cat_observations
        UnifiedHistoryCategory.HARVESTS_AND_LOSSES -> R.string.unified_history_cat_harvests
        UnifiedHistoryCategory.SOIL -> R.string.unified_history_cat_soil
        UnifiedHistoryCategory.PLANS -> R.string.unified_history_cat_plans
        UnifiedHistoryCategory.DECISIONS -> R.string.unified_history_cat_decisions
        UnifiedHistoryCategory.EXPERIMENTS -> R.string.unified_history_cat_experiments
    }
