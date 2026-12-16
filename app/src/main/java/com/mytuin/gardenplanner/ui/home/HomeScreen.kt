package com.mytuin.gardenplanner.ui.home

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Yard
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.InboxItem
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.ui.components.EmptyState
import com.mytuin.gardenplanner.ui.components.ErrorState
import com.mytuin.gardenplanner.ui.components.labels.activityTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.experimentStatusLabelRes
import com.mytuin.gardenplanner.ui.components.labels.inboxItemTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.observationTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.planningStatusLabelRes
import com.mytuin.gardenplanner.ui.components.labels.seasonLabelRes
import com.mytuin.gardenplanner.ui.theme.PaperCardDefaults
import com.mytuin.gardenplanner.ui.theme.Spacing

private val HOME_BOTTOM_CLEARANCE = 88.dp

@Suppress("LongParameterList")
@Composable
fun HomeScreen(
    onNavigateToCreateGarden: () -> Unit,
    onGardenClick: (gardenId: String) -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToPlanner: () -> Unit = {},
    onNavigateToInbox: () -> Unit = {},
    onNavigateToAddSpace: () -> Unit = {},
    onNavigateToAddPlant: () -> Unit = {},
    onNavigateToPreferences: () -> Unit = {},
    onNavigateToSettings: () -> Unit = onNavigateToPreferences,
    onNavigateToSoil: () -> Unit = {},
    onNavigateToHistory: () -> Unit = {},
    onNavigateToExperiments: () -> Unit = {},
    onNavigateToSources: () -> Unit = {},
    onPlanClick: (planId: String) -> Unit = {},
    onFeedItemClick: (HomeFeedItem) -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    HomeContent(
        uiState = uiState,
        onNavigateToCreateGarden = onNavigateToCreateGarden,
        onGardenClick = onGardenClick,
        onNavigateToPlanner = onNavigateToPlanner,
        onNavigateToInbox = onNavigateToInbox,
        onNavigateToAddSpace = onNavigateToAddSpace,
        onNavigateToAddPlant = onNavigateToAddPlant,
        onNavigateToPreferences = onNavigateToPreferences,
        onNavigateToSettings = onNavigateToSettings,
        onNavigateToSoil = onNavigateToSoil,
        onNavigateToHistory = onNavigateToHistory,
        onNavigateToExperiments = onNavigateToExperiments,
        onNavigateToSources = onNavigateToSources,
        onPlanClick = onPlanClick,
        onFeedItemClick = onFeedItemClick,
        onSelectGarden = viewModel::selectGarden,
        onDismissSetup = viewModel::dismissSetupChecklist,
        modifier = modifier,
    )
}

@Suppress("LongParameterList")
@Composable
fun HomeContent(
    uiState: HomeUiState,
    onNavigateToCreateGarden: () -> Unit,
    onGardenClick: (gardenId: String) -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToPlanner: () -> Unit = {},
    onNavigateToInbox: () -> Unit = {},
    onNavigateToAddSpace: () -> Unit = {},
    onNavigateToAddPlant: () -> Unit = {},
    onNavigateToPreferences: () -> Unit = {},
    onNavigateToSettings: () -> Unit = onNavigateToPreferences,
    onNavigateToSoil: () -> Unit = {},
    onNavigateToHistory: () -> Unit = {},
    onNavigateToExperiments: () -> Unit = {},
    onNavigateToSources: () -> Unit = {},
    onPlanClick: (planId: String) -> Unit = {},
    onFeedItemClick: (HomeFeedItem) -> Unit = {},
    onSelectGarden: (gardenId: String) -> Unit = {},
    onDismissSetup: () -> Unit = {},
) {
    when (uiState) {
        HomeUiState.Loading ->
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        HomeUiState.NoGarden ->
            Box(modifier = modifier.fillMaxSize()) {
                EmptyState(
                    title = stringResource(R.string.home_no_garden_title),
                    description = stringResource(R.string.home_no_garden_description),
                    icon = Icons.Filled.Yard,
                    actionLabel = stringResource(R.string.home_no_garden_action),
                    onAction = onNavigateToCreateGarden,
                    modifier = Modifier.fillMaxSize(),
                )
                IconButton(
                    onClick = onNavigateToSettings,
                    modifier =
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(Spacing.m)
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("home_empty_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = stringResource(R.string.settings_open_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        is HomeUiState.Ready ->
            HomeDashboard(
                state = uiState,
                onGardenClick = { onGardenClick(uiState.garden.id) },
                onNavigateToCreateGarden = onNavigateToCreateGarden,
                onSelectGarden = onSelectGarden,
                onNavigateToPlanner = onNavigateToPlanner,
                onNavigateToInbox = onNavigateToInbox,
                onNavigateToAddSpace = onNavigateToAddSpace,
                onNavigateToAddPlant = onNavigateToAddPlant,
                onNavigateToSettings = onNavigateToSettings,
                onNavigateToSoil = onNavigateToSoil,
                onNavigateToHistory = onNavigateToHistory,
                onNavigateToExperiments = onNavigateToExperiments,
                onNavigateToSources = onNavigateToSources,
                onPlanClick = onPlanClick,
                onFeedItemClick = onFeedItemClick,
                onDismissSetup = onDismissSetup,
                modifier = modifier,
            )
        HomeUiState.Error ->
            ErrorState(
                message = stringResource(R.string.home_error_generic),
                modifier = modifier,
            )
    }
}

@Suppress("LongParameterList")
@Composable
private fun HomeDashboard(
    state: HomeUiState.Ready,
    onGardenClick: () -> Unit,
    onNavigateToCreateGarden: () -> Unit,
    onSelectGarden: (gardenId: String) -> Unit,
    onNavigateToPlanner: () -> Unit,
    onNavigateToInbox: () -> Unit,
    onNavigateToAddSpace: () -> Unit,
    onNavigateToAddPlant: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToSoil: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToExperiments: () -> Unit,
    onNavigateToSources: () -> Unit,
    onPlanClick: (planId: String) -> Unit,
    onFeedItemClick: (HomeFeedItem) -> Unit,
    onDismissSetup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("home_dashboard"),
        contentPadding = PaddingValues(Spacing.screenMargin, Spacing.screenMargin, Spacing.screenMargin, HOME_BOTTOM_CLEARANCE),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        item {
            GardenSummaryCard(state, onGardenClick, onSelectGarden, onNavigateToCreateGarden, onNavigateToSettings)
        }
        item {
            QuickToolsRow(
                onNavigateToPlanner = onNavigateToPlanner,
                onNavigateToSoil = onNavigateToSoil,
                onNavigateToHistory = onNavigateToHistory,
                onNavigateToExperiments = onNavigateToExperiments,
                onNavigateToSources = onNavigateToSources,
                onNavigateToSettings = onNavigateToSettings,
            )
        }
        if (state.showSetupChecklist && state.setupSteps.isNotEmpty()) {
            item {
                SetupChecklistCard(
                    steps = state.setupSteps,
                    onStepClick = { kind ->
                        handleSetupStepClick(kind, onGardenClick, onNavigateToAddSpace, onNavigateToSoil, onNavigateToAddPlant)
                    },
                    onDismiss = onDismissSetup,
                )
            }
        }
        if (state.priorityInbox.isNotEmpty()) {
            item { PriorityInboxCard(items = state.priorityInbox, onOpenInbox = onNavigateToInbox) }
        }
        if (state.activePlans.isNotEmpty()) {
            item {
                ActivePlansCard(
                    plans = state.activePlans,
                    onOpenPlanner = onNavigateToPlanner,
                    onPlanClick = onPlanClick,
                )
            }
        }
        if (state.activeExperiments.isNotEmpty()) {
            item { ActiveExperimentsCard(experiments = state.activeExperiments, onOpenExperiments = onNavigateToExperiments) }
        }
        if (state.recentFeed.isNotEmpty()) {
            item { RecentActivityCard(feed = state.recentFeed, onFeedItemClick = onFeedItemClick) }
        }
    }
}

private fun handleSetupStepClick(
    kind: SetupStepKind,
    onGardenClick: () -> Unit,
    onNavigateToAddSpace: () -> Unit,
    onNavigateToSoil: () -> Unit,
    onNavigateToAddPlant: () -> Unit,
) {
    when (kind) {
        SetupStepKind.LOCATION -> onGardenClick()
        SetupStepKind.GROWING_SPACE -> onNavigateToAddSpace()
        SetupStepKind.SOIL_CONDITION -> onNavigateToSoil()
        SetupStepKind.ADD_PLANT -> onNavigateToAddPlant()
    }
}

@Composable
private fun GardenSummaryCard(
    state: HomeUiState.Ready,
    onClick: () -> Unit,
    onSelectGarden: (String) -> Unit,
    onCreateNewGarden: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val garden = state.garden
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).testTag("home_garden_summary_card"),
        colors = PaperCardDefaults.botanicalWashColors(),
        border = PaperCardDefaults.hairlineBorder(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            GardenSummaryHeader(
                garden = garden,
                allGardens = state.allGardens,
                onSelectGarden = onSelectGarden,
                onCreateNewGarden = onCreateNewGarden,
                onOpenSettings = onOpenSettings,
            )
            if (!garden.description.isNullOrBlank()) {
                Text(
                    text = garden.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Text(
                text =
                    stringResource(
                        R.string.home_summary_counts_format,
                        state.activeSpacesCount,
                        state.activePlantsCount,
                        stringResource(seasonLabelRes(state.currentSeason)),
                    ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
            )
            Text(
                text = stringResource(statusLabelRes(garden.status)),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
            )
        }
    }
}

@Composable
private fun GardenSummaryHeader(
    garden: com.mytuin.gardenplanner.domain.model.garden.Garden,
    allGardens: List<com.mytuin.gardenplanner.domain.model.garden.Garden>,
    onSelectGarden: (String) -> Unit,
    onCreateNewGarden: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = garden.name,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.weight(1f),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier =
                        Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("home_garden_switcher_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.SwapHoriz,
                        contentDescription = stringResource(R.string.home_switch_garden_cd),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                GardenSwitcherMenu(
                    expanded = menuExpanded,
                    currentGardenId = garden.id,
                    gardens = allGardens,
                    onDismiss = { menuExpanded = false },
                    onSelectGarden = { id ->
                        menuExpanded = false
                        onSelectGarden(id)
                    },
                    onCreateNewGarden = {
                        menuExpanded = false
                        onCreateNewGarden()
                    },
                )
            }
            IconButton(
                onClick = onOpenSettings,
                modifier =
                    Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("home_settings_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = stringResource(R.string.settings_open_cd),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}

@Composable
private fun GardenSwitcherMenu(
    expanded: Boolean,
    currentGardenId: String,
    gardens: List<com.mytuin.gardenplanner.domain.model.garden.Garden>,
    onDismiss: () -> Unit,
    onSelectGarden: (String) -> Unit,
    onCreateNewGarden: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        gardens.forEach { item ->
            DropdownMenuItem(
                text = { Text(item.name) },
                leadingIcon =
                    if (item.id == currentGardenId) {
                        { Icon(Icons.Filled.Check, contentDescription = null) }
                    } else {
                        null
                    },
                onClick = { onSelectGarden(item.id) },
                modifier = Modifier.testTag("home_garden_switch_${item.id}"),
            )
        }
        if (gardens.isNotEmpty()) {
            HorizontalDivider()
        }
        DropdownMenuItem(
            text = { Text(stringResource(R.string.home_create_new_garden)) },
            leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) },
            onClick = onCreateNewGarden,
            modifier = Modifier.testTag("home_create_new_garden_item"),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickToolsRow(
    onNavigateToPlanner: () -> Unit,
    onNavigateToSoil: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToExperiments: () -> Unit,
    onNavigateToSources: () -> Unit,
    onNavigateToSettings: () -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        PaperQuickToolChip(R.string.home_action_what_to_grow, Icons.Filled.EditCalendar, "home_planner_shortcut", onNavigateToPlanner)
        PaperQuickToolChip(R.string.soil_overview_title, Icons.Filled.Layers, "home_soil_shortcut", onNavigateToSoil)
        PaperQuickToolChip(R.string.unified_history_action_short, Icons.Filled.History, "home_history_shortcut", onNavigateToHistory)
        PaperQuickToolChip(R.string.experiments_action_short, Icons.Filled.Science, "home_experiments_shortcut", onNavigateToExperiments)
        PaperQuickToolChip(R.string.home_tool_sources, Icons.AutoMirrored.Filled.MenuBook, "home_sources_shortcut", onNavigateToSources)
        PaperQuickToolChip(R.string.settings_screen_title, Icons.Filled.Settings, "home_settings_shortcut", onNavigateToSettings)
    }
}

@Composable
private fun PaperQuickToolChip(
    @StringRes labelRes: Int,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tag: String,
    onClick: () -> Unit,
) {
    AssistChip(
        onClick = onClick,
        label = { Text(stringResource(labelRes)) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        colors =
            AssistChipDefaults.assistChipColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                labelColor = MaterialTheme.colorScheme.onSurface,
                leadingIconContentColor = MaterialTheme.colorScheme.primary,
            ),
        border =
            AssistChipDefaults.assistChipBorder(
                enabled = true,
                borderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
        modifier = Modifier.testTag(tag),
    )
}

@Composable
private fun SetupChecklistCard(
    steps: List<SetupStepItem>,
    onStepClick: (SetupStepKind) -> Unit,
    onDismiss: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("home_setup_checklist"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.home_setup_title), style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.home_setup_hide))
                }
            }
            steps.forEach { step ->
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { onStepClick(step.kind) }.padding(vertical = Spacing.xs),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (step.isComplete) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (step.isComplete) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(setupStepTitleRes(step.kind)), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = stringResource(setupStepSubtitleRes(step.kind)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PriorityInboxCard(
    items: List<InboxItem>,
    onOpenInbox: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("home_priority_inbox"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Inbox, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.home_inbox_title), style = MaterialTheme.typography.titleMedium)
                }
                TextButton(onClick = onOpenInbox) { Text(stringResource(R.string.home_view_all)) }
            }
            items.forEach { item ->
                Column(
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenInbox).padding(vertical = Spacing.xs),
                ) {
                    Text(item.title ?: stringResource(inboxItemTypeLabelRes(item.itemType)), style = MaterialTheme.typography.bodyMedium)
                    item.description?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivePlansCard(
    plans: List<Plan>,
    onOpenPlanner: () -> Unit,
    onPlanClick: (String) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("home_active_plans"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.home_plans_title), style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onOpenPlanner) { Text(stringResource(R.string.home_view_all)) }
            }
            plans.forEach { plan ->
                val title = stringResource(activityTypeLabelRes(plan.planType))
                val statusLabel = stringResource(planningStatusLabelRes(plan.status))
                Text(
                    text = "• $title ($statusLabel)${plan.notes?.let { ": $it" }.orEmpty()}",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable { onPlanClick(plan.id) }
                            .padding(vertical = Spacing.xs)
                            .testTag("home_plan_row_${plan.id}"),
                )
            }
        }
    }
}

@Composable
private fun ActiveExperimentsCard(
    experiments: List<Experiment>,
    onOpenExperiments: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("home_active_experiments"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.home_experiments_title), style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onOpenExperiments) { Text(stringResource(R.string.home_view_all)) }
            }
            experiments.forEach { exp ->
                val statusLabel = stringResource(experimentStatusLabelRes(exp.status))
                Text(
                    text = "• ${exp.name} ($statusLabel)",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenExperiments).padding(vertical = Spacing.xs),
                )
            }
        }
    }
}

@Composable
private fun RecentActivityCard(
    feed: List<HomeFeedItem>,
    onFeedItemClick: (HomeFeedItem) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("home_recent_feed"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(stringResource(R.string.home_recent_activity_title), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.padding(2.dp))
            feed.forEach { item ->
                val title = feedItemTitle(item)
                val subtitle = feedItemSubtitle(item)
                Text(
                    text = "• $title: $subtitle",
                    style = MaterialTheme.typography.bodySmall,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable { onFeedItemClick(item) }
                            .padding(vertical = Spacing.xs),
                )
            }
        }
    }
}

@Composable
private fun feedItemTitle(item: HomeFeedItem): String =
    when (val label = item.label) {
        is HomeFeedLabel.Activity -> stringResource(activityTypeLabelRes(label.activityType))
        is HomeFeedLabel.Observation ->
            stringResource(
                R.string.home_feed_observation_title_format,
                stringResource(observationTypeLabelRes(label.observationType)),
            )
        is HomeFeedLabel.Harvest -> stringResource(R.string.home_feed_harvest_title_format, label.quantityText)
        null -> item.title
    }

@Composable
private fun feedItemSubtitle(item: HomeFeedItem): String {
    if (item.hasCustomSubtitle && item.subtitle.isNotBlank()) return item.subtitle
    return when (item.label) {
        is HomeFeedLabel.Activity -> stringResource(R.string.home_feed_activity_default_subtitle)
        is HomeFeedLabel.Observation -> stringResource(R.string.home_feed_observation_default_subtitle)
        is HomeFeedLabel.Harvest, null -> item.subtitle
    }
}

@StringRes
private fun setupStepTitleRes(kind: SetupStepKind): Int =
    when (kind) {
        SetupStepKind.LOCATION -> R.string.home_setup_step_location_title
        SetupStepKind.GROWING_SPACE -> R.string.home_setup_step_space_title
        SetupStepKind.SOIL_CONDITION -> R.string.home_setup_step_soil_title
        SetupStepKind.ADD_PLANT -> R.string.home_setup_step_plant_title
    }

@StringRes
private fun setupStepSubtitleRes(kind: SetupStepKind): Int =
    when (kind) {
        SetupStepKind.LOCATION -> R.string.home_setup_step_location_subtitle
        SetupStepKind.GROWING_SPACE -> R.string.home_setup_step_space_subtitle
        SetupStepKind.SOIL_CONDITION -> R.string.home_setup_step_soil_subtitle
        SetupStepKind.ADD_PLANT -> R.string.home_setup_step_plant_subtitle
    }

@StringRes
private fun statusLabelRes(status: RecordStatus): Int =
    when (status) {
        RecordStatus.DRAFT -> R.string.home_garden_summary_status_draft
        RecordStatus.ACTIVE -> R.string.home_garden_summary_status_active
        RecordStatus.INACTIVE -> R.string.home_garden_summary_status_inactive
        RecordStatus.DEPRECATED -> R.string.home_garden_summary_status_deprecated
        RecordStatus.ARCHIVED -> R.string.home_garden_summary_status_archived
    }
