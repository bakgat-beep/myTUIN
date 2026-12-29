package com.mytuin.gardenplanner.ui.planner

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlanTarget
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.ui.activity.EditLogDialog
import com.mytuin.gardenplanner.ui.activity.EditableLogRecord
import com.mytuin.gardenplanner.ui.activity.QuickLogDialog
import com.mytuin.gardenplanner.ui.activity.QuickLogMode
import com.mytuin.gardenplanner.ui.activity.QuickLogSavedEvent
import com.mytuin.gardenplanner.ui.activity.QuickLogSavedResult
import com.mytuin.gardenplanner.ui.activity.QuickLogSnackbarEffect
import com.mytuin.gardenplanner.ui.activity.QuickLogSnackbarHost
import com.mytuin.gardenplanner.ui.components.DateFormatters
import com.mytuin.gardenplanner.ui.components.ErrorState
import com.mytuin.gardenplanner.ui.components.StatusPill
import com.mytuin.gardenplanner.ui.components.labels.activityTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.planRecurrenceLabelRes
import com.mytuin.gardenplanner.ui.components.labels.planningPriorityLabelRes
import com.mytuin.gardenplanner.ui.components.labels.planningStatusLabelRes
import com.mytuin.gardenplanner.ui.theme.PaperCardDefaults
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.time.ZoneId
import kotlinx.coroutines.launch

private class PlanDetailOverlayState {
    var showEditDialog by mutableStateOf(false)
    var showAddTargetDialog by mutableStateOf(false)
    var showQuickLogDialog by mutableStateOf(false)
    var showArchiveConfirmDialog by mutableStateOf(false)
    var editingActivityId by mutableStateOf<String?>(null)
    var showRecommendationSnapshot by mutableStateOf(false)
    var lastSavedEvent by mutableStateOf<QuickLogSavedEvent?>(null)
}

@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanDetailScreen(
    onNavigateBack: () -> Unit,
    onSpaceClick: (String) -> Unit = {},
    onPlantClick: (String) -> Unit = {},
    onPlantFromPlan: (plantId: String, spaceId: String?, planId: String?, cultivarId: String?) -> Unit = { _, _, _, _ -> },
    onSourceClick: (String) -> Unit = {},
    onPlantInstanceClick: (String) -> Unit = {},
    onAreaClick: (String) -> Unit = {},
    onSpatialObjectClick: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: PlanDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val undoLabel = stringResource(R.string.undo_action)
    val archivedMsg = stringResource(R.string.plan_detail_archived_msg)
    val skippedMsg = stringResource(R.string.plan_detail_skipped_msg)
    val targetRemovedMsg = stringResource(R.string.plan_detail_target_removed_msg)

    val showEditDialog = rememberSaveable { mutableStateOf(false) }
    val showAddTargetDialog = rememberSaveable { mutableStateOf(false) }
    val showQuickLogDialog = rememberSaveable { mutableStateOf(false) }
    val showArchiveConfirmDialog = rememberSaveable { mutableStateOf(false) }
    val editingActivityId = rememberSaveable { mutableStateOf<String?>(null) }
    val showRecommendationSnapshot = rememberSaveable { mutableStateOf(false) }
    val lastSavedEvent = remember { mutableStateOf<QuickLogSavedEvent?>(null) }
    val modal =
        remember { PlanDetailOverlayState() }.also {
            it.showEditDialog = showEditDialog.value
            it.showAddTargetDialog = showAddTargetDialog.value
            it.showQuickLogDialog = showQuickLogDialog.value
            it.showArchiveConfirmDialog = showArchiveConfirmDialog.value
            it.editingActivityId = editingActivityId.value
            it.showRecommendationSnapshot = showRecommendationSnapshot.value
            it.lastSavedEvent = lastSavedEvent.value
        }

    PlanDetailEffectsAndOverlays(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        modal = modal,
        undoLabel = undoLabel,
        archivedMsg = archivedMsg,
        onDismissEdit = {
            showEditDialog.value = false
            viewModel.clearMessages()
        },
        onDismissAddTarget = {
            showAddTargetDialog.value = false
            viewModel.clearMessages()
        },
        onDismissQuickLog = { showQuickLogDialog.value = false },
        onDismissArchiveConfirm = { showArchiveConfirmDialog.value = false },
        onDismissEditActivity = { editingActivityId.value = null },
        onDismissSnapshot = { showRecommendationSnapshot.value = false },
        onSetLastSavedEvent = { lastSavedEvent.value = it },
        onSpaceClick = onSpaceClick,
        onSourceClick = onSourceClick,
        viewModel = viewModel,
    )

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        containerColor = Color.Transparent,
        modifier =
            modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .testTag("plan_detail_screen"),
        snackbarHost = { QuickLogSnackbarHost(snackbarHostState) },
        topBar = {
            val canEdit = uiState.plan?.let { it.recordStatus != RecordStatus.ARCHIVED } == true
            PlanDetailTopBar(
                canEdit = canEdit,
                scrollBehavior = scrollBehavior,
                onNavigateBack = onNavigateBack,
                onOpenEdit = { showEditDialog.value = true },
            )
        },
    ) { innerPadding ->
        PlanDetailScaffoldBody(
            uiState = uiState,
            onOpenEdit = { showEditDialog.value = true },
            onOpenAddTarget = { showAddTargetDialog.value = true },
            onOpenQuickLog = { showQuickLogDialog.value = true },
            onEditActivity = { editingActivityId.value = it.id },
            onRequestArchive = { showArchiveConfirmDialog.value = true },
            onUpdateStatusWithUndo = { newStatus ->
                if (newStatus == PlanningStatus.SKIPPED) {
                    viewModel.setStatus(newStatus, showSuccessMessage = false) { prevStatus ->
                        scope.launch {
                            val result =
                                snackbarHostState.showSnackbar(
                                    message = skippedMsg,
                                    actionLabel = undoLabel,
                                    duration = SnackbarDuration.Short,
                                )
                            if (result == SnackbarResult.ActionPerformed) {
                                viewModel.setStatus(prevStatus, showSuccessMessage = false)
                            }
                        }
                    }
                } else {
                    viewModel.setStatus(newStatus)
                }
            },
            onRemoveTargetWithUndo = { target ->
                viewModel.removeTarget(target) { removed ->
                    scope.launch {
                        val result =
                            snackbarHostState.showSnackbar(
                                message = targetRemovedMsg,
                                actionLabel = undoLabel,
                                duration = SnackbarDuration.Short,
                            )
                        if (result == SnackbarResult.ActionPerformed) {
                            viewModel.reAddTarget(removed)
                        }
                    }
                }
            },
            onSpaceClick = onSpaceClick,
            onPlantClick = onPlantClick,
            onPlantInstanceClick = onPlantInstanceClick,
            onAreaClick = onAreaClick,
            onSpatialObjectClick = onSpatialObjectClick,
            onPlantFromPlan = onPlantFromPlan,
            onInspectRecommendation = { showRecommendationSnapshot.value = true },
            viewModel = viewModel,
            modifier = Modifier.padding(innerPadding),
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun PlanDetailEffectsAndOverlays(
    uiState: PlanDetailUiState,
    snackbarHostState: SnackbarHostState,
    modal: PlanDetailOverlayState,
    undoLabel: String,
    archivedMsg: String,
    onDismissEdit: () -> Unit,
    onDismissAddTarget: () -> Unit,
    onDismissQuickLog: () -> Unit,
    onDismissArchiveConfirm: () -> Unit,
    onDismissEditActivity: () -> Unit,
    onDismissSnapshot: () -> Unit,
    onSetLastSavedEvent: (QuickLogSavedEvent?) -> Unit,
    onSpaceClick: (String) -> Unit,
    onSourceClick: (String) -> Unit,
    viewModel: PlanDetailViewModel,
) {
    val scope = rememberCoroutineScope()
    val resolvedActionMsg = uiState.actionMessage ?: uiState.actionMessageRes?.let { resolvePlannerMessage(it) }
    val resolvedErrorMsg = uiState.errorMessage ?: uiState.errorMessageRes?.let { resolvePlannerMessage(it) }
    val dialogShowsError = modal.showEditDialog || modal.showAddTargetDialog
    LaunchedEffect(resolvedActionMsg, resolvedErrorMsg, dialogShowsError) {
        val msg =
            resolvedActionMsg
                ?: (if (!dialogShowsError && !uiState.loadFailed) resolvedErrorMsg else null)
                ?: return@LaunchedEffect
        try {
            snackbarHostState.showSnackbar(msg)
        } finally {
            viewModel.clearMessages()
        }
    }
    QuickLogSnackbarEffect(
        event = modal.lastSavedEvent,
        snackbarHostState = snackbarHostState,
        onHandled = { onSetLastSavedEvent(null) },
    )
    SnapshotOverlay(
        visible = modal.showRecommendationSnapshot,
        snapshot = uiState.originRecommendation,
        zoneId = uiState.gardenZoneId,
        nowMillis = uiState.nowMillis,
        onDismiss = onDismissSnapshot,
        onSpaceClick = onSpaceClick,
        onSourceClick = onSourceClick,
    )
    val editingActivity = modal.editingActivityId?.let { id -> uiState.linkedActivities.firstOrNull { it.id == id } }
    PlanDetailModals(
        uiState = uiState,
        showEditDialog = modal.showEditDialog,
        showAddTargetDialog = modal.showAddTargetDialog,
        showQuickLogDialog = modal.showQuickLogDialog,
        showArchiveConfirmDialog = modal.showArchiveConfirmDialog,
        editingActivity = editingActivity,
        inlineErrorMessage = if (dialogShowsError) resolvedErrorMsg else null,
        onDismissEdit = onDismissEdit,
        onDismissAddTarget = onDismissAddTarget,
        onDismissQuickLog = onDismissQuickLog,
        onDismissArchiveConfirm = onDismissArchiveConfirm,
        onConfirmArchive = {
            onDismissArchiveConfirm()
            viewModel.archive(showSuccessMessage = false) {
                scope.launch {
                    val result =
                        snackbarHostState.showSnackbar(
                            message = archivedMsg,
                            actionLabel = undoLabel,
                            duration = SnackbarDuration.Short,
                        )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.restore(showSuccessMessage = false)
                    }
                }
            }
        },
        onQuickLogSaved = { plan, result, undo ->
            viewModel.onQuickLogSaved(result)
            onSetLastSavedEvent(
                QuickLogSavedEvent(result) {
                    undo()
                    viewModel.undoPlanCompletionForRecord(result.recordId ?: plan.id)
                },
            )
        },
        onDismissEditActivity = onDismissEditActivity,
        viewModel = viewModel,
    )
}

@Suppress("LongParameterList")
@Composable
private fun SnapshotOverlay(
    visible: Boolean,
    snapshot: com.mytuin.gardenplanner.domain.usecases.recommendation.RecommendationSnapshot?,
    zoneId: ZoneId,
    nowMillis: Long,
    onDismiss: () -> Unit,
    onSpaceClick: (String) -> Unit,
    onSourceClick: (String) -> Unit,
) {
    if (!visible || snapshot == null) return
    RecommendationSnapshotDialog(
        snapshot = snapshot,
        zoneId = zoneId,
        nowMillis = nowMillis,
        onDismiss = onDismiss,
        onOpenSpace = { spaceId ->
            onDismiss()
            onSpaceClick(spaceId)
        },
        onOpenSource = { sourceId ->
            onDismiss()
            onSourceClick(sourceId)
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlanDetailTopBar(
    canEdit: Boolean,
    scrollBehavior: androidx.compose.material3.TopAppBarScrollBehavior,
    onNavigateBack: () -> Unit,
    onOpenEdit: () -> Unit,
) {
    TopAppBar(
        scrollBehavior = scrollBehavior,
        colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        title = { Text(stringResource(R.string.plan_detail_title)) },
        navigationIcon = {
            IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("plan_detail_back_button")) {
                Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back_action))
            }
        },
        actions = {
            if (canEdit) {
                IconButton(onClick = onOpenEdit, modifier = Modifier.testTag("plan_detail_edit_button")) {
                    Icon(imageVector = Icons.Filled.Edit, contentDescription = stringResource(R.string.plan_detail_edit_action))
                }
            }
        },
    )
}

@Suppress("LongParameterList")
@Composable
private fun PlanDetailModals(
    uiState: PlanDetailUiState,
    showEditDialog: Boolean,
    showAddTargetDialog: Boolean,
    showQuickLogDialog: Boolean,
    showArchiveConfirmDialog: Boolean,
    editingActivity: Activity?,
    inlineErrorMessage: String?,
    onDismissEdit: () -> Unit,
    onDismissAddTarget: () -> Unit,
    onDismissQuickLog: () -> Unit,
    onDismissArchiveConfirm: () -> Unit,
    onConfirmArchive: () -> Unit,
    onQuickLogSaved: (Plan, QuickLogSavedResult, () -> Unit) -> Unit,
    onDismissEditActivity: () -> Unit,
    viewModel: PlanDetailViewModel,
) {
    val plan = uiState.plan ?: return
    if (showEditDialog) {
        EditPlanDialog(
            plan = plan,
            gardenZoneId = uiState.gardenZoneId,
            isSaving = uiState.isSaving,
            errorMessage = inlineErrorMessage,
            onDismiss = onDismissEdit,
            onSave = { type, status, priority, recurrence, intervalDays, daysMask, start, end, notes, reason ->
                viewModel.savePlanEdits(
                    planType = type,
                    status = status,
                    priority = priority,
                    recurrence = recurrence,
                    plannedStart = start,
                    plannedEnd = end,
                    notes = notes,
                    correctionReason = reason,
                    recurrenceIntervalDays = intervalDays,
                    recurrenceDaysOfWeek = daysMask,
                    onSuccess = onDismissEdit,
                )
            },
        )
    }
    if (showAddTargetDialog) {
        AddPlanTargetDialog(
            spaces = uiState.spaces,
            plants = uiState.plants,
            plantInstances = uiState.plantInstances,
            areas = uiState.areas,
            spatialObjects = uiState.spatialObjects,
            existingTargets = uiState.targets,
            isSaving = uiState.isSaving,
            errorMessage = inlineErrorMessage,
            onDismiss = onDismissAddTarget,
            onAddTarget = { type, id, notes ->
                viewModel.addTarget(type, id, notes, onSuccess = onDismissAddTarget)
            },
        )
    }
    if (showQuickLogDialog) {
        PlanDetailQuickLogModal(
            plan = plan,
            targets = uiState.targets,
            onDismiss = onDismissQuickLog,
            onSavedResult = { result, undo -> onQuickLogSaved(plan, result, undo) },
        )
    }
    if (showArchiveConfirmDialog) {
        AlertDialog(
            onDismissRequest = onDismissArchiveConfirm,
            title = { Text(stringResource(R.string.plan_detail_archive_confirm_title)) },
            text = { Text(stringResource(R.string.plan_detail_archive_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = onConfirmArchive,
                    modifier = Modifier.testTag("plan_detail_archive_confirm_button"),
                ) {
                    Text(stringResource(R.string.growing_space_detail_archive_action))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissArchiveConfirm) {
                    Text(stringResource(R.string.form_action_cancel))
                }
            },
        )
    }
    editingActivity?.let { activity ->
        EditLogDialog(
            record = EditableLogRecord.ActivityRecord(activity),
            onDismiss = onDismissEditActivity,
        )
    }
}

@Composable
private fun PlanDetailQuickLogModal(
    plan: Plan,
    targets: List<PlanTargetUi>,
    onDismiss: () -> Unit,
    onSavedResult: (QuickLogSavedResult, () -> Unit) -> Unit,
) {
    val spaceId =
        targets
            .firstOrNull { it.target.targetType == PlanTargetType.GROWING_SPACE && it.target.completedAt == null }
            ?.target
            ?.targetId
            ?: targets
                .firstOrNull { it.target.targetType == PlanTargetType.GROWING_SPACE }
                ?.target
                ?.targetId
    val instanceId =
        targets
            .firstOrNull { it.target.targetType == PlanTargetType.PLANT_INSTANCE && it.target.completedAt == null }
            ?.target
            ?.targetId
    QuickLogDialog(
        mode = quickLogModeForPlanType(plan.planType),
        onDismiss = onDismiss,
        initialSpaceId = spaceId,
        initialPlantInstanceId = instanceId,
        initialPlanId = plan.id,
        onSavedResult = onSavedResult,
    )
}

@Suppress("LongParameterList")
@Composable
private fun PlanDetailScaffoldBody(
    uiState: PlanDetailUiState,
    onOpenEdit: () -> Unit,
    onOpenAddTarget: () -> Unit,
    onOpenQuickLog: () -> Unit,
    onEditActivity: (Activity) -> Unit,
    onRequestArchive: () -> Unit,
    onUpdateStatusWithUndo: (PlanningStatus) -> Unit,
    onRemoveTargetWithUndo: (PlanTarget) -> Unit,
    onSpaceClick: (String) -> Unit,
    onPlantClick: (String) -> Unit,
    onPlantInstanceClick: (String) -> Unit,
    onAreaClick: (String) -> Unit,
    onSpatialObjectClick: (String) -> Unit,
    onPlantFromPlan: (plantId: String, spaceId: String?, planId: String?, cultivarId: String?) -> Unit,
    onInspectRecommendation: () -> Unit,
    viewModel: PlanDetailViewModel,
    modifier: Modifier = Modifier,
) {
    when {
        uiState.isLoading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        uiState.loadFailed ->
            ErrorState(
                message = stringResource(R.string.plan_detail_error_load),
                onRetry = viewModel::retryLoad,
                modifier = modifier,
            )
        uiState.notFound || uiState.plan == null ->
            ErrorState(message = stringResource(R.string.plan_detail_not_found), modifier = modifier)
        else ->
            PlanDetailContent(
                uiState = uiState,
                plan = uiState.plan,
                onOpenEdit = onOpenEdit,
                onOpenAddTarget = onOpenAddTarget,
                onOpenQuickLog = onOpenQuickLog,
                onEditActivity = onEditActivity,
                onSpaceClick = onSpaceClick,
                onPlantClick = onPlantClick,
                onPlantInstanceClick = onPlantInstanceClick,
                onAreaClick = onAreaClick,
                onSpatialObjectClick = onSpatialObjectClick,
                onPlantFromPlan = onPlantFromPlan,
                onInspectRecommendation = onInspectRecommendation,
                onUpdateStatus = onUpdateStatusWithUndo,
                onSkipOnce = viewModel::skipOccurrence,
                onToggleTarget = viewModel::toggleTargetCompletion,
                onRemoveTarget = onRemoveTargetWithUndo,
                onArchive = onRequestArchive,
                onRestore = viewModel::restore,
                modifier = modifier,
            )
    }
}

@Suppress("LongParameterList")
@Composable
internal fun PlanDetailContent(
    uiState: PlanDetailUiState,
    plan: Plan,
    onOpenEdit: () -> Unit,
    onOpenAddTarget: () -> Unit,
    onOpenQuickLog: () -> Unit,
    onEditActivity: (Activity) -> Unit,
    onSpaceClick: (String) -> Unit,
    onPlantClick: (String) -> Unit,
    onPlantFromPlan: (plantId: String, spaceId: String?, planId: String?, cultivarId: String?) -> Unit,
    onInspectRecommendation: () -> Unit = {},
    onUpdateStatus: (PlanningStatus) -> Unit,
    onSkipOnce: () -> Unit = {},
    onToggleTarget: (PlanTarget) -> Unit,
    onRemoveTarget: (PlanTarget) -> Unit,
    onArchive: () -> Unit,
    onRestore: () -> Unit,
    onPlantInstanceClick: (String) -> Unit = {},
    onAreaClick: (String) -> Unit = {},
    onSpatialObjectClick: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val isArchived = plan.recordStatus == RecordStatus.ARCHIVED
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(Spacing.screenMargin),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        if (isArchived) item { ArchivedPlanBanner(onRestore = onRestore) }
        item {
            PlanSummaryCard(
                plan = plan,
                zoneId = uiState.gardenZoneId,
                isOverdue = uiState.isOverdue,
                isArchived = isArchived,
                onEdit = onOpenEdit,
            )
        }
        if (!isArchived) {
            item { PlanActionsCard(plan, uiState.targets, onPlantFromPlan, onOpenQuickLog, onUpdateStatus, onSkipOnce, onArchive) }
        }
        item {
            PlanDetailTargetsCard(
                targets = uiState.targets,
                isArchived = isArchived,
                onToggleTarget = onToggleTarget,
                onRemoveTarget = onRemoveTarget,
                onAddTarget = onOpenAddTarget,
                onSpaceClick = onSpaceClick,
                onPlantClick = onPlantClick,
                onPlantInstanceClick = onPlantInstanceClick,
                onAreaClick = onAreaClick,
                onSpatialObjectClick = onSpatialObjectClick,
            )
        }
        if (uiState.linkedDecisions.isNotEmpty() || uiState.originRecommendation != null) {
            item { PlanProvenanceItem(uiState, onInspectRecommendation) }
        }
        planDetailActivitiesItems(uiState.linkedActivities, uiState.gardenZoneId, onEditActivity)
    }
}

@Composable
private fun PlanProvenanceItem(
    uiState: PlanDetailUiState,
    onInspectRecommendation: () -> Unit,
) {
    PlanDecisionProvenanceCard(
        decisions = uiState.linkedDecisions,
        originRecommendation = uiState.originRecommendation,
        zoneId = uiState.gardenZoneId,
        onInspectRecommendation = onInspectRecommendation,
    )
}

private fun androidx.compose.foundation.lazy.LazyListScope.planDetailActivitiesItems(
    activities: List<Activity>,
    zoneId: ZoneId,
    onEditActivity: (Activity) -> Unit,
) {
    item {
        Text(
            text = stringResource(R.string.plan_detail_activities_title),
            style = MaterialTheme.typography.titleMedium,
        )
    }
    if (activities.isEmpty()) {
        item {
            Text(
                text = stringResource(R.string.plan_detail_activities_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        items(activities, key = { it.id }) { activity ->
            LinkedActivityCard(
                activity = activity,
                zoneId = zoneId,
                onEdit = { onEditActivity(activity) },
            )
        }
    }
}

@Composable
private fun ArchivedPlanBanner(onRestore: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth().testTag("archived_plan_banner"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(Spacing.m),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.plan_detail_archived_banner), style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onRestore, modifier = Modifier.testTag("plan_detail_restore_button")) {
                Text(stringResource(R.string.plan_detail_restore_action))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlanSummaryCard(
    plan: Plan,
    zoneId: ZoneId,
    isOverdue: Boolean,
    isArchived: Boolean,
    onEdit: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(activityTypeLabelRes(plan.planType)),
                    style = MaterialTheme.typography.headlineSmall,
                )
                if (!isArchived) {
                    TextButton(onClick = onEdit, modifier = Modifier.testTag("plan_summary_edit_button")) {
                        Text(stringResource(R.string.plan_detail_edit_action))
                    }
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                StatusPill(text = stringResource(planningStatusLabelRes(plan.status)))
                plan.priority?.let { prio ->
                    StatusPill(text = stringResource(planningPriorityLabelRes(prio)))
                }
                plan.recurrence?.let { rec ->
                    StatusPill(
                        text = stringResource(planRecurrenceLabelRes(rec)),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                if (isOverdue) {
                    StatusPill(
                        text = stringResource(R.string.planner_overdue_badge),
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
                    )
                }
            }
            plan.plannedStart?.date?.let { start ->
                val startText = DateFormatters.rememberMediumDate(start.atStartOfDay(zoneId).toInstant().toEpochMilli(), zoneId)
                Text(
                    text = stringResource(R.string.common_label_value_format, stringResource(R.string.plan_detail_start_date_label), startText),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            plan.plannedEnd?.date?.let { end ->
                val endText = DateFormatters.rememberMediumDate(end.atStartOfDay(zoneId).toInstant().toEpochMilli(), zoneId)
                Text(
                    text = stringResource(R.string.common_label_value_format, stringResource(R.string.plan_detail_end_date_label), endText),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            plan.notes?.let { Text(text = it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@Suppress("LongParameterList")
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlanActionsCard(
    plan: Plan,
    targets: List<PlanTargetUi>,
    onPlantFromPlan: (plantId: String, spaceId: String?, planId: String?, cultivarId: String?) -> Unit,
    onOpenQuickLog: () -> Unit,
    onUpdateStatus: (PlanningStatus) -> Unit,
    onSkipOnce: () -> Unit,
    onArchive: () -> Unit,
) {
    val plantId = targets.firstOrNull { it.target.targetType == PlanTargetType.PLANT }?.target?.targetId
    val spaceId = targets.firstOrNull { it.target.targetType == PlanTargetType.GROWING_SPACE }?.target?.targetId
    val cultivarId = targets.firstOrNull { it.target.targetType == PlanTargetType.CULTIVAR }?.target?.targetId
    val isOpen = plan.status in OPEN_PLAN_CARD_STATUSES
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        if (isOpen && plan.planType == ActivityType.PLANTING && plantId != null) {
            Button(onClick = { onPlantFromPlan(plantId, spaceId, plan.id, cultivarId) }) {
                Text(stringResource(R.string.planner_plant_from_plan_action))
            }
        }
        if (isOpen) {
            OutlinedButton(onClick = onOpenQuickLog, modifier = Modifier.testTag("plan_detail_log_button")) {
                Text(stringResource(R.string.plan_detail_log_activity_action))
            }
            OutlinedButton(
                onClick = { onUpdateStatus(PlanningStatus.COMPLETED) },
                modifier = Modifier.testTag("plan_detail_complete_button"),
            ) {
                Icon(Icons.Filled.Check, contentDescription = null)
                Spacer(Modifier.size(Spacing.xs))
                Text(stringResource(R.string.plan_detail_complete_occurrence))
            }
            if (plan.recurrence != null) {
                TextButton(
                    onClick = onSkipOnce,
                    modifier = Modifier.testTag("plan_detail_skip_once_button"),
                ) {
                    Text(stringResource(R.string.plan_skip_once_action))
                }
            }
            TextButton(onClick = { onUpdateStatus(PlanningStatus.SKIPPED) }) {
                Text(stringResource(R.string.planner_skip_action))
            }
        }
        if (plan.recordStatus != RecordStatus.ARCHIVED) {
            TextButton(onClick = onArchive) {
                Text(stringResource(R.string.growing_space_detail_archive_action))
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun PlanDetailTargetsCard(
    targets: List<PlanTargetUi>,
    isArchived: Boolean,
    onToggleTarget: (PlanTarget) -> Unit,
    onRemoveTarget: (PlanTarget) -> Unit,
    onAddTarget: () -> Unit,
    onSpaceClick: (String) -> Unit,
    onPlantClick: (String) -> Unit,
    onPlantInstanceClick: (String) -> Unit,
    onAreaClick: (String) -> Unit,
    onSpatialObjectClick: (String) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.plan_detail_targets_title), style = MaterialTheme.typography.titleMedium)
                if (!isArchived) {
                    TextButton(onClick = onAddTarget, modifier = Modifier.testTag("plan_detail_add_target_button")) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Text(stringResource(R.string.plan_detail_add_target_action))
                    }
                }
            }
            if (targets.isEmpty()) {
                Text(
                    text = stringResource(R.string.plan_detail_targets_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                targets.forEach { item ->
                    val onOpen =
                        resolvePlanTargetClickHandler(
                            target = item.target,
                            onSpaceClick = onSpaceClick,
                            onPlantClick = onPlantClick,
                            onPlantInstanceClick = onPlantInstanceClick,
                            onAreaClick = onAreaClick,
                            onSpatialObjectClick = onSpatialObjectClick,
                        )
                    PlanDetailTargetRow(
                        item = item,
                        isArchived = isArchived,
                        canRemove = !isArchived && item.target.completedAt == null && targets.size > 1,
                        onOpen = onOpen,
                        onToggle = { onToggleTarget(item.target) },
                        onRemove = { onRemoveTarget(item.target) },
                    )
                }
            }
        }
    }
}

private fun resolvePlanTargetClickHandler(
    target: PlanTarget,
    onSpaceClick: (String) -> Unit,
    onPlantClick: (String) -> Unit,
    onPlantInstanceClick: (String) -> Unit,
    onAreaClick: (String) -> Unit,
    onSpatialObjectClick: (String) -> Unit,
): (() -> Unit)? =
    when (target.targetType) {
        PlanTargetType.GROWING_SPACE -> ({ onSpaceClick(target.targetId) })
        PlanTargetType.PLANT -> ({ onPlantClick(target.targetId) })
        PlanTargetType.PLANT_INSTANCE -> ({ onPlantInstanceClick(target.targetId) })
        PlanTargetType.AREA -> ({ onAreaClick(target.targetId) })
        PlanTargetType.SPATIAL_OBJECT -> ({ onSpatialObjectClick(target.targetId) })
        PlanTargetType.CULTIVAR -> null
    }

@Composable
private fun PlanDetailTargetRow(
    item: PlanTargetUi,
    isArchived: Boolean,
    canRemove: Boolean,
    onOpen: (() -> Unit)?,
    onToggle: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f).let { base -> if (onOpen != null) base.clickable(onClick = onOpen) else base },
        ) {
            Checkbox(
                checked = item.target.completedAt != null,
                enabled = !isArchived,
                onCheckedChange = { onToggle() },
            )
            Text(
                text =
                    if (item.isFallbackLabel) {
                        stringResource(planTargetFallbackLabelRes(item.target.targetType))
                    } else {
                        item.label
                    },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (canRemove) {
            IconButton(
                onClick = onRemove,
                modifier = Modifier.testTag("plan_detail_remove_target_${item.target.targetId}"),
            ) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.planner_remove_target_cd))
            }
        }
    }
}

@Composable
private fun LinkedActivityCard(
    activity: Activity,
    zoneId: ZoneId,
    onEdit: () -> Unit,
) {
    val dateText = DateFormatters.rememberMediumDate(activity.occurredAt, zoneId)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(Spacing.m),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    text = stringResource(R.string.common_dot_pair_format, stringResource(activityTypeLabelRes(activity.activityType)), dateText),
                    style = MaterialTheme.typography.titleSmall,
                )
                activity.notes?.let { Text(text = it, style = MaterialTheme.typography.bodySmall) }
            }
            IconButton(onClick = onEdit, modifier = Modifier.testTag("plan_activity_edit_${activity.id}")) {
                Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.edit_log_action))
            }
        }
    }
}

private fun quickLogModeForPlanType(type: ActivityType): QuickLogMode =
    when (type) {
        ActivityType.WATERING -> QuickLogMode.Water
        ActivityType.HARVESTING -> QuickLogMode.Harvest
        else -> QuickLogMode.GeneralActivity(type)
    }
