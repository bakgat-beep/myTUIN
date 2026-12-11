package com.mytuin.gardenplanner.ui.inbox

import androidx.annotation.StringRes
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.InboxItem
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.usecases.inbox.RefreshInboxItems
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemRelatedEntityType
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.ui.components.EmptyState
import com.mytuin.gardenplanner.ui.components.labels.inboxEntityTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.inboxItemTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.inboxItemTypeLabelResById
import com.mytuin.gardenplanner.ui.components.labels.planningPriorityLabelRes
import com.mytuin.gardenplanner.ui.theme.PaperCardDefaults
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val FAB_CLEARANCE = 88.dp
private const val MUTE_SEVEN_DAYS = 7
private const val MUTE_THIRTY_DAYS = 30
private const val MILLIS_IN_DAY = 24L * 60L * 60L * 1000L
private const val PERMANENT_THRESHOLD_MILLIS = 50L * 365L * MILLIS_IN_DAY

@Suppress("LongParameterList")
@Composable
fun InboxScreen(
    modifier: Modifier = Modifier,
    onCreateGarden: () -> Unit = {},
    onNavigateToGardenDetail: (gardenId: String) -> Unit = {},
    onNavigateToPlanner: () -> Unit = {},
    onNavigateToPlants: () -> Unit = {},
    onNavigateToSoil: (spaceId: String?) -> Unit = {},
    onNavigateToExperiments: () -> Unit = {},
    onNavigateToSpaceDetail: (spaceId: String) -> Unit = {},
    onNavigateToPreferences: () -> Unit = {},
    viewModel: InboxViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    InboxContent(
        uiState = uiState,
        onSelectTab = viewModel::selectTab,
        onRefresh = viewModel::refresh,
        onComplete = viewModel::complete,
        onDismiss = viewModel::dismiss,
        onMuteWeek = { id -> viewModel.muteDays(id, MUTE_SEVEN_DAYS) },
        onMuteMonth = { id -> viewModel.muteDays(id, MUTE_THIRTY_DAYS) },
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
                onNavigateToPlants = onNavigateToPlants,
                onNavigateToSoil = onNavigateToSoil,
                onNavigateToExperiments = onNavigateToExperiments,
                onNavigateToSpaceDetail = onNavigateToSpaceDetail,
            )
        },
        modifier = modifier,
        onNavigateToPreferences = onNavigateToPreferences,
        onClearError = viewModel::clearError,
    )
}

@Suppress("LongParameterList")
private fun routeInboxItem(
    item: InboxItem,
    gardenId: String?,
    spaceId: String?,
    onNavigateToGardenDetail: (String) -> Unit,
    onNavigateToPlanner: () -> Unit,
    onNavigateToPlants: () -> Unit,
    onNavigateToSoil: (String?) -> Unit,
    onNavigateToExperiments: () -> Unit,
    onNavigateToSpaceDetail: (String) -> Unit,
) {
    val handledByRule =
        routeByRuleId(
            item = item,
            gardenId = gardenId,
            onNavigateToGardenDetail = onNavigateToGardenDetail,
            onNavigateToPlanner = onNavigateToPlanner,
            onNavigateToPlants = onNavigateToPlants,
            onNavigateToSoil = onNavigateToSoil,
        )
    if (handledByRule) return
    when (item.relatedEntityType) {
        InboxItemRelatedEntityType.EXPERIMENT -> onNavigateToExperiments()
        InboxItemRelatedEntityType.PROBLEM ->
            if (spaceId != null) onNavigateToSpaceDetail(spaceId) else onNavigateToPlanner()
        InboxItemRelatedEntityType.PLAN -> onNavigateToPlanner()
        else ->
            routeByLegacyTitle(
                title = item.title,
                gardenId = gardenId,
                onNavigateToGardenDetail = onNavigateToGardenDetail,
                onNavigateToPlanner = onNavigateToPlanner,
                onNavigateToPlants = onNavigateToPlants,
                onNavigateToSoil = onNavigateToSoil,
            )
    }
}

@Suppress("LongParameterList")
private fun routeByRuleId(
    item: InboxItem,
    gardenId: String?,
    onNavigateToGardenDetail: (String) -> Unit,
    onNavigateToPlanner: () -> Unit,
    onNavigateToPlants: () -> Unit,
    onNavigateToSoil: (String?) -> Unit,
): Boolean {
    val entityId = item.relatedEntityId ?: return false
    return when {
        entityId == RefreshInboxItems.RULE_GARDEN_LOCATION && gardenId != null -> {
            onNavigateToGardenDetail(gardenId)
            true
        }
        entityId == RefreshInboxItems.RULE_UNPLACED_PLANTS ||
            entityId.startsWith(RefreshInboxItems.PREFIX_PLANTING_WINDOW) -> {
            onNavigateToPlants()
            true
        }
        entityId.startsWith(RefreshInboxItems.PREFIX_SPACE_CONDITIONS) -> {
            onNavigateToSoil(RefreshInboxItems.extractSpaceId(item))
            true
        }
        entityId.startsWith(RefreshInboxItems.PREFIX_ROTATION) ||
            entityId.startsWith(RefreshInboxItems.PREFIX_COMPANION_CONFLICT) ||
            entityId.startsWith(RefreshInboxItems.PREFIX_SPACE_OPPORTUNITY) -> {
            onNavigateToPlanner()
            true
        }
        else -> false
    }
}

@Suppress("LongParameterList")
private fun routeByLegacyTitle(
    title: String?,
    gardenId: String?,
    onNavigateToGardenDetail: (String) -> Unit,
    onNavigateToPlanner: () -> Unit,
    onNavigateToPlants: () -> Unit,
    onNavigateToSoil: (String?) -> Unit,
) {
    when {
        title == RefreshInboxItems.TITLE_SET_LOCATION && gardenId != null -> onNavigateToGardenDetail(gardenId)
        title == RefreshInboxItems.TITLE_UNPLACED_PLANTS -> onNavigateToPlants()
        title?.startsWith("Record light & soil") == true -> onNavigateToSoil(null)
        else -> onNavigateToPlanner()
    }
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
    onMuteMonth: (String) -> Unit = {},
    onMuteUntilDate: (String, Long) -> Unit = { _, _ -> },
    onMutePermanent: (String) -> Unit = {},
    onMuteCategory: (InboxItemType) -> Unit = {},
    onUnmuteCategory: (String) -> Unit = {},
    onMuteSpace: (String) -> Unit = {},
    onUnmuteSpace: (String) -> Unit = {},
    onNavigateToPreferences: () -> Unit = {},
    onClearError: () -> Unit = {},
) {
    var muteTargetId by remember { mutableStateOf<String?>(null) }
    var showDatePickerForId by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val gardenZoneId = remember(uiState.garden) { uiState.garden.resolvedZoneId() }

    LaunchedEffect(uiState.errorMessage) {
        val message = uiState.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onClearError()
    }

    InboxMuteDialogs(
        muteTargetId = muteTargetId,
        showDatePickerForId = showDatePickerForId,
        gardenZoneId = gardenZoneId,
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
            modifier = Modifier.fillMaxSize(),
        )
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun InboxMuteDialogs(
    muteTargetId: String?,
    showDatePickerForId: String?,
    gardenZoneId: ZoneId,
    onDismissMute: () -> Unit,
    onDismissDatePicker: () -> Unit,
    onPickDate: (String) -> Unit,
    onMuteWeek: (String) -> Unit,
    onMuteMonth: (String) -> Unit,
    onMuteUntilDate: (String, Long) -> Unit,
    onMutePermanent: (String) -> Unit,
) {
    muteTargetId?.let { id ->
        MuteOptionsDialog(
            onDismiss = onDismissMute,
            onMuteWeek = {
                onDismissMute()
                onMuteWeek(id)
            },
            onMuteMonth = {
                onDismissMute()
                onMuteMonth(id)
            },
            onPickDate = { onPickDate(id) },
            onMutePermanent = {
                onDismissMute()
                onMutePermanent(id)
            },
        )
    }
    showDatePickerForId?.let { id ->
        MuteDatePickerModal(
            gardenZoneId = gardenZoneId,
            onDismiss = onDismissDatePicker,
            onConfirmDate = { millis ->
                onDismissDatePicker()
                onMuteUntilDate(id, millis)
            },
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun InboxMainScaffold(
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
    onCreateGarden: () -> Unit,
    onActionRoute: (InboxItem) -> Unit,
    onNavigateToPreferences: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        uiState.isLoading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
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
            EmptyState(
                title = stringResource(R.string.inbox_empty_tab_title),
                description = stringResource(R.string.empty_inbox_description),
                icon = Icons.Filled.Inbox,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            InboxItemsList(
                items = shownItems,
                uiState = uiState,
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

@Suppress("LongParameterList")
@Composable
private fun InboxItemsList(
    items: List<InboxItem>,
    uiState: InboxUiState,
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
                InboxItemCard(
                    item = item,
                    tab = uiState.selectedTab,
                    spaceName = spaceName,
                    gardenZoneId = gardenZoneId,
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
                val spaceLabel = spaceNamesById[spaceId] ?: spaceId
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

private data class InboxCardCallbacks(
    val onComplete: () -> Unit,
    val onDismiss: () -> Unit,
    val onRequestMute: () -> Unit,
    val onUnmute: () -> Unit,
    val onReopen: () -> Unit,
    val onMuteCategory: () -> Unit,
    val onMuteSpace: (() -> Unit)?,
    val onOpenTarget: () -> Unit,
)

@Composable
private fun MuteOptionsDialog(
    onDismiss: () -> Unit,
    onMuteWeek: () -> Unit,
    onMuteMonth: () -> Unit,
    onPickDate: () -> Unit,
    onMutePermanent: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.inbox_mute_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                OutlinedButton(
                    onClick = onMuteWeek,
                    modifier = Modifier.fillMaxWidth().testTag("inbox_mute_option_7d"),
                ) {
                    Text(stringResource(R.string.inbox_mute_week_action))
                }
                OutlinedButton(
                    onClick = onMuteMonth,
                    modifier = Modifier.fillMaxWidth().testTag("inbox_mute_option_30d"),
                ) {
                    Text(stringResource(R.string.inbox_mute_month_action))
                }
                OutlinedButton(
                    onClick = onPickDate,
                    modifier = Modifier.fillMaxWidth().testTag("inbox_mute_option_date"),
                ) {
                    Text(stringResource(R.string.inbox_mute_until_date_action))
                }
                TextButton(
                    onClick = onMutePermanent,
                    modifier = Modifier.fillMaxWidth().testTag("inbox_mute_option_permanent"),
                ) {
                    Text(stringResource(R.string.inbox_mute_permanent_action))
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.form_action_cancel)) }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MuteDatePickerModal(
    gardenZoneId: ZoneId,
    onDismiss: () -> Unit,
    onConfirmDate: (Long) -> Unit,
) {
    val todayInGarden =
        remember(gardenZoneId) {
            Instant.ofEpochMilli(System.currentTimeMillis()).atZone(gardenZoneId).toLocalDate()
        }
    val todayUtcMillis =
        remember(todayInGarden) {
            todayInGarden.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
    val defaultUtcMillis =
        remember(todayInGarden) {
            todayInGarden
                .plusDays(MUTE_SEVEN_DAYS.toLong())
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        }
    val state =
        rememberDatePickerState(
            initialSelectedDateMillis = defaultUtcMillis,
            selectableDates =
                object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis >= todayUtcMillis
                },
        )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val chosen = state.selectedDateMillis ?: defaultUtcMillis
                    val pickedDate = Instant.ofEpochMilli(chosen).atZone(ZoneOffset.UTC).toLocalDate()
                    val endOfDay =
                        pickedDate
                            .plusDays(1)
                            .atStartOfDay(gardenZoneId)
                            .toInstant()
                            .toEpochMilli() - 1L
                    onConfirmDate(endOfDay)
                },
            ) {
                Text(stringResource(R.string.form_action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.form_action_cancel)) }
        },
    ) {
        DatePicker(state = state)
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
            Text(stringResource(R.string.nav_inbox), style = MaterialTheme.typography.headlineSmall)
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
                IconButton(onClick = onRefresh, modifier = Modifier.testTag("inbox_refresh_button")) {
                    Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.inbox_refresh_action))
                }
            }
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
                    Text(label)
                }
            }
        }
    }
}

@Composable
private fun InboxItemCard(
    item: InboxItem,
    tab: InboxTab,
    spaceName: String?,
    gardenZoneId: ZoneId,
    callbacks: InboxCardCallbacks,
) {
    var expanded by remember { mutableStateOf(false) }
    val (icon, tint) = itemVisuals(item.itemType, item.priority)
    Card(
        modifier = Modifier.fillMaxWidth().testTag("inbox_item_card_${item.id}"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            InboxItemHeaderRow(
                item = item,
                icon = icon,
                tint = tint,
                expanded = expanded,
                spaceName = spaceName,
                onToggleExpanded = { expanded = !expanded },
                onMuteCategory = callbacks.onMuteCategory,
                onMuteSpace = callbacks.onMuteSpace,
            )
            if (tab == InboxTab.MUTED && item.mutedUntil != null) {
                InboxMutedBadge(mutedUntilMillis = item.mutedUntil, createdAtMillis = item.createdAt, zoneId = gardenZoneId)
            }
            item.description?.let { desc ->
                Text(text = desc, style = MaterialTheme.typography.bodyMedium)
            }
            if (expanded) {
                InboxItemDetailsBox(item = item, zoneId = gardenZoneId)
            }
            InboxCardActionsRow(itemId = item.id, tab = tab, callbacks = callbacks)
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun InboxItemHeaderRow(
    item: InboxItem,
    icon: ImageVector,
    tint: Color,
    expanded: Boolean,
    spaceName: String?,
    onToggleExpanded: () -> Unit,
    onMuteCategory: () -> Unit,
    onMuteSpace: (() -> Unit)?,
) {
    var showMenu by remember { mutableStateOf(false) }
    val typeLabel = stringResource(inboxItemTypeLabelRes(item.itemType))
    val priorityLabel = stringResource(planningPriorityLabelRes(item.priority))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = typeLabel, tint = tint)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title ?: typeLabel,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.inbox_priority_subtitle_format, priorityLabel, typeLabel),
                style = MaterialTheme.typography.labelSmall,
                color = tint,
            )
        }
        TextButton(onClick = onToggleExpanded) {
            Text(
                text =
                    if (expanded) {
                        stringResource(R.string.inbox_hide_details)
                    } else {
                        stringResource(R.string.inbox_show_details)
                    },
            )
        }
        Box {
            IconButton(
                onClick = { showMenu = true },
                modifier = Modifier.testTag("inbox_more_${item.id}"),
            ) {
                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.inbox_mute_action))
            }
            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.inbox_mute_category_action, typeLabel)) },
                    onClick = {
                        showMenu = false
                        onMuteCategory()
                    },
                )
                if (onMuteSpace != null && spaceName != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.inbox_mute_space_action, spaceName)) },
                        onClick = {
                            showMenu = false
                            onMuteSpace()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun InboxMutedBadge(
    mutedUntilMillis: Long,
    createdAtMillis: Long,
    zoneId: ZoneId = ZoneOffset.UTC,
) {
    val text =
        if (mutedUntilMillis - createdAtMillis > PERMANENT_THRESHOLD_MILLIS) {
            stringResource(R.string.inbox_muted_permanently)
        } else {
            stringResource(R.string.inbox_muted_until_format, formatInboxDate(mutedUntilMillis, zoneId))
        }
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.secondary,
    )
}

@Composable
private fun InboxItemDetailsBox(
    item: InboxItem,
    zoneId: ZoneId = ZoneOffset.UTC,
) {
    val dateLabel = remember(item.createdAt, zoneId) { formatInboxDate(item.createdAt, zoneId) }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            text = stringResource(R.string.inbox_why_title),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        val triggeredSource =
            item.relatedEntityType?.let { stringResource(inboxEntityTypeLabelRes(it)) }
                ?: stringResource(R.string.inbox_triggered_source_rule)
        Text(
            text = stringResource(R.string.inbox_triggered_format, dateLabel, triggeredSource),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        item.dueAt?.let { dueMillis ->
            Text(
                text = stringResource(R.string.inbox_due_date_format, formatInboxDate(dueMillis, zoneId)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = stringResource(R.string.inbox_ignored_risk_title),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = stringResource(ignoredRiskRes(item)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InboxCardActionsRow(
    itemId: String,
    tab: InboxTab,
    callbacks: InboxCardCallbacks,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        OutlinedButton(onClick = callbacks.onOpenTarget) {
            Text(stringResource(R.string.inbox_open_action))
        }
        when (tab) {
            InboxTab.ACTIVE -> {
                TextButton(onClick = callbacks.onComplete, modifier = Modifier.testTag("inbox_complete_$itemId")) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null)
                    Spacer(Modifier.padding(2.dp))
                    Text(stringResource(R.string.inbox_complete_action))
                }
                TextButton(onClick = callbacks.onRequestMute, modifier = Modifier.testTag("inbox_mute_$itemId")) {
                    Icon(Icons.Filled.NotificationsOff, contentDescription = null)
                    Spacer(Modifier.padding(2.dp))
                    Text(stringResource(R.string.inbox_mute_action))
                }
                TextButton(onClick = callbacks.onDismiss) {
                    Text(stringResource(R.string.inbox_dismiss_action))
                }
            }
            InboxTab.MUTED -> {
                TextButton(onClick = callbacks.onUnmute) { Text(stringResource(R.string.inbox_unmute_action)) }
                TextButton(onClick = callbacks.onComplete) { Text(stringResource(R.string.inbox_complete_action)) }
            }
            InboxTab.HISTORY -> {
                TextButton(onClick = callbacks.onReopen) { Text(stringResource(R.string.inbox_reopen_action)) }
            }
        }
    }
}

@StringRes
private fun ignoredRiskRes(item: InboxItem): Int =
    ignoredRiskByRuleId(item.relatedEntityId)
        ?: ignoredRiskByEntityType(item.relatedEntityType)
        ?: ignoredRiskByLegacyTitle(item.relatedEntityId, item.title)
        ?: R.string.inbox_ignored_risk_default

private fun ignoredRiskByRuleId(entityId: String?): Int? {
    if (entityId == null) return null
    return when {
        entityId == RefreshInboxItems.RULE_GARDEN_LOCATION -> R.string.inbox_ignored_risk_location
        entityId == RefreshInboxItems.RULE_UNPLACED_PLANTS -> R.string.inbox_ignored_risk_unplaced
        entityId.startsWith(RefreshInboxItems.PREFIX_SPACE_CONDITIONS) -> R.string.inbox_ignored_risk_soil
        entityId.startsWith(RefreshInboxItems.PREFIX_ROTATION) -> R.string.inbox_ignored_risk_rotation
        entityId.startsWith(RefreshInboxItems.PREFIX_COMPANION_CONFLICT) -> R.string.inbox_ignored_risk_companion
        entityId.startsWith(RefreshInboxItems.PREFIX_SPACE_OPPORTUNITY) -> R.string.inbox_ignored_risk_opportunity
        entityId.startsWith(RefreshInboxItems.PREFIX_PLAN_OVERDUE) -> R.string.inbox_ignored_risk_overdue
        entityId.startsWith(RefreshInboxItems.PREFIX_PLANTING_WINDOW) -> R.string.inbox_ignored_risk_planting_window
        else -> null
    }
}

private fun ignoredRiskByEntityType(type: InboxItemRelatedEntityType?): Int? =
    when (type) {
        InboxItemRelatedEntityType.PROBLEM -> R.string.inbox_ignored_risk_problem
        InboxItemRelatedEntityType.EXPERIMENT -> R.string.inbox_ignored_risk_experiment
        InboxItemRelatedEntityType.PLAN -> R.string.inbox_ignored_risk_plan
        else -> null
    }

private fun ignoredRiskByLegacyTitle(
    entityId: String?,
    title: String?,
): Int? {
    if (entityId != null || title == null) return null
    return when {
        title == RefreshInboxItems.TITLE_SET_LOCATION -> R.string.inbox_ignored_risk_location
        title == RefreshInboxItems.TITLE_UNPLACED_PLANTS -> R.string.inbox_ignored_risk_unplaced
        title.startsWith("Record light & soil") -> R.string.inbox_ignored_risk_soil
        title.startsWith("Rotation") -> R.string.inbox_ignored_risk_rotation
        else -> null
    }
}

private fun formatInboxDate(
    millis: Long,
    zoneId: ZoneId = ZoneOffset.UTC,
): String =
    Instant
        .ofEpochMilli(millis)
        .atZone(zoneId)
        .toLocalDate()
        .format(DateTimeFormatter.ISO_LOCAL_DATE)

@Composable
private fun itemVisuals(
    type: InboxItemType,
    priority: PlanningPriority,
): Pair<ImageVector, Color> =
    when (type) {
        InboxItemType.WARNING ->
            Icons.Filled.Warning to
                if (priority == PlanningPriority.CRITICAL) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.tertiary
                }
        InboxItemType.INFORMATION_REQUEST -> Icons.Filled.Info to MaterialTheme.colorScheme.secondary
        else ->
            Icons.Filled.CheckCircle to
                if (priority == PlanningPriority.HIGH) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    MaterialTheme.colorScheme.primary
                }
    }
