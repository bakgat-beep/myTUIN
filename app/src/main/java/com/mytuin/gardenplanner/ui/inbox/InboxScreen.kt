package com.mytuin.gardenplanner.ui.inbox

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.InboxItem
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.platform.time.SystemClock
import com.mytuin.gardenplanner.ui.components.EmptyState
import com.mytuin.gardenplanner.ui.components.labels.inboxItemTypeLabelResById
import com.mytuin.gardenplanner.ui.theme.Spacing

private val FAB_CLEARANCE = 88.dp

@Suppress("LongParameterList")
@Composable
fun InboxScreen(
    modifier: Modifier = Modifier,
    onCreateGarden: () -> Unit = {},
    onNavigateToGardenDetail: (gardenId: String) -> Unit = {},
    onNavigateToPlanner: () -> Unit = {},
    onNavigateToPlannerForSpace: (spaceId: String) -> Unit = { onNavigateToPlanner() },
    onNavigateToPlanDetail: (planId: String) -> Unit = { onNavigateToPlanner() },
    onNavigateToProblemDetail: (problemId: String) -> Unit = { onNavigateToPlanner() },
    onNavigateToPlants: () -> Unit = {},
    onNavigateToSoil: (spaceId: String?) -> Unit = {},
    onNavigateToExperiments: (experimentId: String?) -> Unit = {},
    onNavigateToSpaceDetail: (spaceId: String) -> Unit = {},
    onNavigateToPreferences: () -> Unit = {},
    viewModel: InboxViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    InboxContent(
        uiState = uiState,
        onSelectTab = viewModel::selectTab,
        onRefresh = viewModel::refresh,
        onRetryLoad = viewModel::retryLoad,
        onComplete = viewModel::complete,
        onDismiss = viewModel::dismiss,
        onMuteWeek = { id -> viewModel.muteDays(id, INBOX_MUTE_SEVEN_DAYS) },
        onMuteMonth = { id -> viewModel.muteDays(id, INBOX_MUTE_THIRTY_DAYS) },
        onMuteUntilDate = viewModel::muteUntilEpochMillis,
        onMutePermanent = viewModel::mutePermanently,
        onUnmute = viewModel::unmute,
        onReopen = viewModel::reopen,
        onMuteCategory = viewModel::muteCategory,
        onUnmuteCategory = viewModel::unmuteCategory,
        onMuteSpace = viewModel::muteSpace,
        onUnmuteSpace = viewModel::unmuteSpace,
        onCreateGarden = onCreateGarden,
        onActionRoute = { item ->
            routeInboxItem(
                item = item,
                gardenId = uiState.garden?.id,
                spaceId = uiState.itemSpaceIds[item.id],
                onNavigateToGardenDetail = onNavigateToGardenDetail,
                onNavigateToPlanner = onNavigateToPlanner,
                onNavigateToPlannerForSpace = onNavigateToPlannerForSpace,
                onNavigateToPlanDetail = onNavigateToPlanDetail,
                onNavigateToProblemDetail = onNavigateToProblemDetail,
                onNavigateToPlants = onNavigateToPlants,
                onNavigateToSoil = onNavigateToSoil,
                onNavigateToExperiments = onNavigateToExperiments,
                onNavigateToSpaceDetail = onNavigateToSpaceDetail,
            )
        },
        modifier = modifier,
        onNavigateToPreferences = onNavigateToPreferences,
        onClearError = viewModel::clearError,
        onUndo = viewModel::undoLastAction,
        onClearUndo = viewModel::clearUndo,
        nowMillisProvider = viewModel::nowMillis,
    )
}

@Suppress("LongParameterList")
@Composable
fun InboxContent(
    uiState: InboxUiState,
    onSelectTab: (InboxTab) -> Unit,
    onRefresh: () -> Unit,
    onComplete: (String) -> Unit,
    onDismiss: (String) -> Unit,
    onMuteWeek: (String) -> Unit,
    onUnmute: (String) -> Unit,
    onReopen: (String) -> Unit,
    onCreateGarden: () -> Unit,
    onActionRoute: (InboxItem) -> Unit,
    modifier: Modifier = Modifier,
    onRetryLoad: () -> Unit = onRefresh,
    onMuteMonth: (String) -> Unit = {},
    onMuteUntilDate: (String, Long) -> Unit = { _, _ -> },
    onMutePermanent: (String) -> Unit = {},
    onMuteCategory: (InboxItemType) -> Unit = {},
    onUnmuteCategory: (String) -> Unit = {},
    onMuteSpace: (String) -> Unit = {},
    onUnmuteSpace: (String) -> Unit = {},
    onNavigateToPreferences: () -> Unit = {},
    onClearError: () -> Unit = {},
    onUndo: () -> Unit = {},
    onClearUndo: () -> Unit = {},
    nowMillisProvider: () -> Long = { SystemClock().nowMillis() },
) {
    var muteTargetId by rememberSaveable { mutableStateOf<String?>(null) }
    var showDatePickerForId by rememberSaveable { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val gardenZoneId = remember(uiState.garden) { uiState.garden.resolvedZoneId() }
    val context = LocalContext.current

    LaunchedEffect(uiState.errorMessage, uiState.errorMessageRes) {
        val message = uiState.errorMessage ?: uiState.errorMessageRes?.let(context::getString) ?: return@LaunchedEffect
        try {
            snackbarHostState.showSnackbar(message)
        } finally {
            onClearError()
        }
    }

    LaunchedEffect(uiState.pendingUndo) {
        val undo = uiState.pendingUndo ?: return@LaunchedEffect
        val labelRes =
            when (undo.kind) {
                InboxUndoKind.COMPLETED -> R.string.inbox_undo_completed
                InboxUndoKind.DISMISSED -> R.string.inbox_undo_dismissed
                InboxUndoKind.MUTED -> R.string.inbox_undo_muted
            }
        try {
            val result =
                snackbarHostState.showSnackbar(
                    message = context.getString(labelRes),
                    actionLabel = context.getString(R.string.undo_action),
                    duration = SnackbarDuration.Short,
                )
            if (result == SnackbarResult.ActionPerformed) {
                onUndo()
            }
        } finally {
            onClearUndo()
        }
    }

    InboxMuteDialogs(
        muteTargetId = muteTargetId,
        showDatePickerForId = showDatePickerForId,
        gardenZoneId = gardenZoneId,
        nowMillisProvider = nowMillisProvider,
        onDismissMute = { muteTargetId = null },
        onDismissDatePicker = { showDatePickerForId = null },
        onPickDate = { id ->
            muteTargetId = null
            showDatePickerForId = id
        },
        onMuteWeek = onMuteWeek,
        onMuteMonth = onMuteMonth,
        onMuteUntilDate = onMuteUntilDate,
        onMutePermanent = onMutePermanent,
    )

    Box(modifier = modifier.fillMaxSize()) {
        InboxMainScaffold(
            uiState = uiState,
            onSelectTab = onSelectTab,
            onRefresh = onRefresh,
            onRetryLoad = onRetryLoad,
            onComplete = onComplete,
            onDismiss = onDismiss,
            onRequestMute = { muteTargetId = it },
            onUnmute = onUnmute,
            onReopen = onReopen,
            onMuteCategory = onMuteCategory,
            onUnmuteCategory = onUnmuteCategory,
            onMuteSpace = onMuteSpace,
            onUnmuteSpace = onUnmuteSpace,
            onCreateGarden = onCreateGarden,
            onActionRoute = onActionRoute,
            onNavigateToPreferences = onNavigateToPreferences,
            nowMillisProvider = nowMillisProvider,
            modifier = Modifier.fillMaxSize(),
        )
        SnackbarHost(
            hostState = snackbarHostState,
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = FAB_CLEARANCE),
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun InboxMainScaffold(
    uiState: InboxUiState,
    onSelectTab: (InboxTab) -> Unit,
    onRefresh: () -> Unit,
    onRetryLoad: () -> Unit,
    onComplete: (String) -> Unit,
    onDismiss: (String) -> Unit,
    onRequestMute: (String) -> Unit,
    onUnmute: (String) -> Unit,
    onReopen: (String) -> Unit,
    onMuteCategory: (InboxItemType) -> Unit,
    onUnmuteCategory: (String) -> Unit,
    onMuteSpace: (String) -> Unit,
    onUnmuteSpace: (String) -> Unit,
    onCreateGarden: () -> Unit,
    onActionRoute: (InboxItem) -> Unit,
    onNavigateToPreferences: () -> Unit,
    nowMillisProvider: () -> Long,
    modifier: Modifier = Modifier,
) {
    when {
        uiState.isLoading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        uiState.loadFailed && uiState.garden == null ->
            EmptyState(
                title = stringResource(R.string.inbox_load_error_title),
                description = stringResource(R.string.inbox_load_error_description),
                icon = Icons.Filled.Warning,
                actionLabel = stringResource(R.string.error_retry),
                onAction = onRetryLoad,
                modifier = modifier.fillMaxSize().testTag("inbox_load_error_state"),
            )
        uiState.garden == null ->
            EmptyState(
                title = stringResource(R.string.empty_inbox_title),
                description = stringResource(R.string.inbox_no_garden_description),
                icon = Icons.Filled.Inbox,
                actionLabel = stringResource(R.string.home_no_garden_action),
                onAction = onCreateGarden,
                modifier = modifier.fillMaxSize(),
            )
        else ->
            InboxPopulatedBody(
                uiState = uiState,
                onSelectTab = onSelectTab,
                onRefresh = onRefresh,
                onComplete = onComplete,
                onDismiss = onDismiss,
                onRequestMute = onRequestMute,
                onUnmute = onUnmute,
                onReopen = onReopen,
                onMuteCategory = onMuteCategory,
                onUnmuteCategory = onUnmuteCategory,
                onMuteSpace = onMuteSpace,
                onUnmuteSpace = onUnmuteSpace,
                onActionRoute = onActionRoute,
                onNavigateToPreferences = onNavigateToPreferences,
                nowMillisProvider = nowMillisProvider,
                modifier = modifier,
            )
    }
}

@Suppress("LongParameterList")
@Composable
private fun InboxPopulatedBody(
    uiState: InboxUiState,
    onSelectTab: (InboxTab) -> Unit,
    onRefresh: () -> Unit,
    onComplete: (String) -> Unit,
    onDismiss: (String) -> Unit,
    onRequestMute: (String) -> Unit,
    onUnmute: (String) -> Unit,
    onReopen: (String) -> Unit,
    onMuteCategory: (InboxItemType) -> Unit,
    onUnmuteCategory: (String) -> Unit,
    onMuteSpace: (String) -> Unit,
    onUnmuteSpace: (String) -> Unit,
    onActionRoute: (InboxItem) -> Unit,
    onNavigateToPreferences: () -> Unit,
    nowMillisProvider: () -> Long,
    modifier: Modifier = Modifier,
) {
    val shownItems =
        when (uiState.selectedTab) {
            InboxTab.ACTIVE -> uiState.activeItems
            InboxTab.MUTED -> uiState.mutedItems
            InboxTab.HISTORY -> uiState.historyItems
        }
    Column(modifier = modifier.fillMaxSize().testTag("inbox_screen")) {
        InboxHeader(
            uiState = uiState,
            onSelectTab = onSelectTab,
            onRefresh = onRefresh,
            onNavigateToPreferences = onNavigateToPreferences,
        )
        if (uiState.mutedCategoryIds.isNotEmpty() || uiState.mutedSpaceIds.isNotEmpty()) {
            MutedFiltersBanner(
                mutedCategoryIds = uiState.mutedCategoryIds,
                mutedSpaceIds = uiState.mutedSpaceIds,
                spaceNamesById = uiState.spaceNamesById,
                onUnmuteCategory = onUnmuteCategory,
                onUnmuteSpace = onUnmuteSpace,
            )
        }
        if (shownItems.isEmpty()) {
            InboxTabEmptyState(tab = uiState.selectedTab, filteredByMutesCount = uiState.activeFilteredByMutesCount)
        } else {
            InboxItemsList(
                items = shownItems,
                uiState = uiState,
                nowMillisProvider = nowMillisProvider,
                onComplete = onComplete,
                onDismiss = onDismiss,
                onRequestMute = onRequestMute,
                onUnmute = onUnmute,
                onReopen = onReopen,
                onMuteCategory = onMuteCategory,
                onMuteSpace = onMuteSpace,
                onActionRoute = onActionRoute,
            )
        }
    }
}

@Composable
private fun InboxTabEmptyState(
    tab: InboxTab,
    filteredByMutesCount: Int,
) {
    when (tab) {
        InboxTab.ACTIVE -> {
            val description =
                if (filteredByMutesCount > 0) {
                    stringResource(R.string.inbox_empty_active_filtered_description, filteredByMutesCount)
                } else {
                    stringResource(R.string.empty_inbox_description)
                }
            EmptyState(
                title = stringResource(R.string.inbox_empty_active_title),
                description = description,
                icon = Icons.Filled.Inbox,
                modifier = Modifier.fillMaxSize().testTag("inbox_empty_active"),
            )
        }
        InboxTab.MUTED ->
            EmptyState(
                title = stringResource(R.string.inbox_empty_muted_title),
                description = stringResource(R.string.inbox_empty_muted_description),
                icon = Icons.Filled.NotificationsOff,
                modifier = Modifier.fillMaxSize().testTag("inbox_empty_muted"),
            )
        InboxTab.HISTORY ->
            EmptyState(
                title = stringResource(R.string.inbox_empty_history_title),
                description = stringResource(R.string.inbox_empty_history_description),
                icon = Icons.Filled.History,
                modifier = Modifier.fillMaxSize().testTag("inbox_empty_history"),
            )
    }
}

@Suppress("LongParameterList")
@Composable
private fun InboxItemsList(
    items: List<InboxItem>,
    uiState: InboxUiState,
    nowMillisProvider: () -> Long,
    onComplete: (String) -> Unit,
    onDismiss: (String) -> Unit,
    onRequestMute: (String) -> Unit,
    onUnmute: (String) -> Unit,
    onReopen: (String) -> Unit,
    onMuteCategory: (InboxItemType) -> Unit,
    onMuteSpace: (String) -> Unit,
    onActionRoute: (InboxItem) -> Unit,
) {
    val gardenZoneId = remember(uiState.garden) { uiState.garden.resolvedZoneId() }
    val nowMillis = remember(items, uiState.selectedTab) { nowMillisProvider() }
    val sections =
        remember(items, uiState.selectedTab) {
            if (uiState.selectedTab == InboxTab.ACTIVE) {
                groupActiveByPriority(items)
            } else {
                listOf(null to items)
            }
        }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Spacing.screenMargin, end = Spacing.screenMargin, bottom = FAB_CLEARANCE),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        sections.forEach { (headerRes, sectionItems) ->
            if (headerRes != null) {
                item(key = "section_$headerRes") {
                    Text(
                        text = stringResource(headerRes),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = Spacing.xs).testTag("inbox_priority_header_$headerRes"),
                    )
                }
            }
            items(sectionItems, key = { it.id }) { item ->
                val spaceId = uiState.itemSpaceIds[item.id]
                val spaceName = spaceId?.let { uiState.spaceNamesById[it] }
                val alsoHiddenByFilter =
                    item.itemType.id in uiState.mutedCategoryIds ||
                        (spaceId != null && spaceId in uiState.mutedSpaceIds)
                InboxItemCard(
                    item = item,
                    uiState = uiState,
                    tab = uiState.selectedTab,
                    spaceName = spaceName,
                    alsoHiddenByFilter = alsoHiddenByFilter,
                    gardenZoneId = gardenZoneId,
                    nowMillis = nowMillis,
                    callbacks =
                        InboxCardCallbacks(
                            onComplete = { onComplete(item.id) },
                            onDismiss = { onDismiss(item.id) },
                            onRequestMute = { onRequestMute(item.id) },
                            onUnmute = { onUnmute(item.id) },
                            onReopen = { onReopen(item.id) },
                            onMuteCategory = { onMuteCategory(item.itemType) },
                            onMuteSpace = spaceId?.let { id -> { onMuteSpace(id) } },
                            onOpenTarget = { onActionRoute(item) },
                        ),
                )
            }
        }
    }
}

private fun groupActiveByPriority(items: List<InboxItem>): List<Pair<Int?, List<InboxItem>>> {
    val urgent = items.filter { it.priority == PlanningPriority.CRITICAL || it.priority == PlanningPriority.HIGH }
    val normal = items.filter { it.priority == PlanningPriority.NORMAL }
    val low = items.filter { it.priority == PlanningPriority.LOW }
    return buildList {
        if (urgent.isNotEmpty()) add(R.string.inbox_priority_group_urgent to urgent)
        if (normal.isNotEmpty()) add(R.string.inbox_priority_group_normal to normal)
        if (low.isNotEmpty()) add(R.string.inbox_priority_group_low to low)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MutedFiltersBanner(
    mutedCategoryIds: Set<String>,
    mutedSpaceIds: Set<String>,
    spaceNamesById: Map<String, String>,
    onUnmuteCategory: (String) -> Unit,
    onUnmuteSpace: (String) -> Unit,
) {
    val fallbackBed = stringResource(R.string.inbox_muted_space_fallback)
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screenMargin, vertical = Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Text(
            text = stringResource(R.string.inbox_muted_filters_header),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            mutedCategoryIds.forEach { categoryId ->
                val label = stringResource(inboxItemTypeLabelResById(categoryId))
                AssistChip(
                    onClick = { onUnmuteCategory(categoryId) },
                    label = { Text(stringResource(R.string.inbox_unmute_type_chip, label)) },
                    trailingIcon = { Icon(Icons.Filled.Close, contentDescription = null) },
                    modifier = Modifier.testTag("inbox_unmute_category_$categoryId"),
                )
            }
            mutedSpaceIds.forEach { spaceId ->
                val spaceLabel = spaceNamesById[spaceId] ?: fallbackBed
                AssistChip(
                    onClick = { onUnmuteSpace(spaceId) },
                    label = { Text(stringResource(R.string.inbox_unmute_space_chip, spaceLabel)) },
                    trailingIcon = { Icon(Icons.Filled.Close, contentDescription = null) },
                    modifier = Modifier.testTag("inbox_unmute_space_$spaceId"),
                )
            }
        }
    }
}

@Composable
private fun InboxHeader(
    uiState: InboxUiState,
    onSelectTab: (InboxTab) -> Unit,
    onRefresh: () -> Unit,
    onNavigateToPreferences: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screenMargin, vertical = Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.nav_inbox),
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onNavigateToPreferences,
                    modifier = Modifier.testTag("inbox_reminder_settings_button"),
                ) {
                    Icon(
                        Icons.Filled.Notifications,
                        contentDescription = stringResource(R.string.inbox_reminder_settings_cd),
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    enabled = !uiState.isRefreshing,
                    modifier = Modifier.testTag("inbox_refresh_button"),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.inbox_refresh_action))
                }
            }
        }
        if (uiState.isRefreshing) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().testTag("inbox_refreshing_indicator"))
        }
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            val tabs = InboxTab.entries
            tabs.forEachIndexed { index, tab ->
                val count =
                    when (tab) {
                        InboxTab.ACTIVE -> uiState.activeItems.size
                        InboxTab.MUTED -> uiState.mutedItems.size
                        InboxTab.HISTORY -> uiState.historyItems.size
                    }
                val label =
                    when (tab) {
                        InboxTab.ACTIVE -> stringResource(R.string.inbox_tab_active, count)
                        InboxTab.MUTED -> stringResource(R.string.inbox_tab_muted, count)
                        InboxTab.HISTORY -> stringResource(R.string.inbox_tab_history, count)
                    }
                SegmentedButton(
                    selected = uiState.selectedTab == tab,
                    onClick = { onSelectTab(tab) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
                    modifier = Modifier.testTag("inbox_tab_${tab.name.lowercase()}"),
                ) {
                    Text(
                        text = label,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
