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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.mytuin.gardenplanner.ui.components.ErrorState
import com.mytuin.gardenplanner.ui.components.StatusPill
import com.mytuin.gardenplanner.ui.components.labels.activityTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.planRecurrenceLabelRes
import com.mytuin.gardenplanner.ui.components.labels.planningPriorityLabelRes
import com.mytuin.gardenplanner.ui.components.labels.planningStatusLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanDetailScreen(
    onNavigateBack: () -> Unit,
    onSpaceClick: (String) -> Unit = {},
    onPlantClick: (String) -> Unit = {},
    onPlantFromPlan: (plantId: String, spaceId: String?, planId: String?, cultivarId: String?) -> Unit = { _, _, _, _ -> },
    onSourceClick: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: PlanDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showEditDialog by remember { mutableStateOf(false) }
    var showAddTargetDialog by remember { mutableStateOf(false) }
    var showQuickLogDialog by remember { mutableStateOf(false) }
    var editingActivity by remember { mutableStateOf<Activity?>(null) }
    var showRecommendationSnapshot by remember { mutableStateOf(false) }

    PlanDetailEffectsAndOverlays(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        showRecommendationSnapshot = showRecommendationSnapshot,
        showEditDialog = showEditDialog,
        showAddTargetDialog = showAddTargetDialog,
        showQuickLogDialog = showQuickLogDialog,
        editingActivity = editingActivity,
        onDismissSnapshot = { showRecommendationSnapshot = false },
        onSpaceClick = onSpaceClick,
        onSourceClick = onSourceClick,
        onDismissEdit = { showEditDialog = false },
        onDismissAddTarget = { showAddTargetDialog = false },
        onDismissQuickLog = { showQuickLogDialog = false },
        onDismissEditActivity = { editingActivity = null },
        viewModel = viewModel,
    )

    Scaffold(
        modifier = modifier.fillMaxSize().testTag("plan_detail_screen"),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            PlanDetailTopBar(
                canEdit = uiState.plan != null,
                onNavigateBack = onNavigateBack,
                onOpenEdit = { showEditDialog = true },
            )
        },
    ) { innerPadding ->
        PlanDetailScaffoldBody(
            uiState = uiState,
            onOpenEdit = { showEditDialog = true },
            onOpenAddTarget = { showAddTargetDialog = true },
            onOpenQuickLog = { showQuickLogDialog = true },
            onEditActivity = { editingActivity = it },
            onSpaceClick = onSpaceClick,
            onPlantClick = onPlantClick,
            onPlantFromPlan = onPlantFromPlan,
            onInspectRecommendation = { showRecommendationSnapshot = true },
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
    showRecommendationSnapshot: Boolean,
    showEditDialog: Boolean,
    showAddTargetDialog: Boolean,
    showQuickLogDialog: Boolean,
    editingActivity: Activity?,
    onDismissSnapshot: () -> Unit,
    onSpaceClick: (String) -> Unit,
    onSourceClick: (String) -> Unit,
    onDismissEdit: () -> Unit,
    onDismissAddTarget: () -> Unit,
    onDismissQuickLog: () -> Unit,
    onDismissEditActivity: () -> Unit,
    viewModel: PlanDetailViewModel,
) {
    LaunchedEffect(uiState.actionMessage, uiState.errorMessage) {
        val msg = uiState.actionMessage ?: uiState.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearMessages()
    }

    if (showRecommendationSnapshot) {
        uiState.originRecommendation?.let { snapshot ->
            RecommendationSnapshotDialog(
                snapshot = snapshot,
                zoneId = uiState.gardenZoneId,
                onDismiss = onDismissSnapshot,
                onOpenSpace = { spaceId ->
                    onDismissSnapshot()
                    onSpaceClick(spaceId)
                },
                onOpenSource = { sourceId ->
                    onDismissSnapshot()
                    onSourceClick(sourceId)
                },
            )
        }
    }

    PlanDetailModals(
        uiState = uiState,
        showEditDialog = showEditDialog,
        showAddTargetDialog = showAddTargetDialog,
        showQuickLogDialog = showQuickLogDialog,
        editingActivity = editingActivity,
        onDismissEdit = onDismissEdit,
        onDismissAddTarget = onDismissAddTarget,
        onDismissQuickLog = onDismissQuickLog,
        onDismissEditActivity = onDismissEditActivity,
        viewModel = viewModel,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlanDetailTopBar(
    canEdit: Boolean,
    onNavigateBack: () -> Unit,
    onOpenEdit: () -> Unit,
) {
    TopAppBar(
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
    editingActivity: Activity?,
    onDismissEdit: () -> Unit,
    onDismissAddTarget: () -> Unit,
    onDismissQuickLog: () -> Unit,
    onDismissEditActivity: () -> Unit,
    viewModel: PlanDetailViewModel,
) {
    val plan = uiState.plan ?: return
    if (showEditDialog) {
        EditPlanDialog(
            plan = plan,
            gardenZoneId = uiState.gardenZoneId,
            isSaving = uiState.isSaving,
            onDismiss = onDismissEdit,
            onSave = { type, status, priority, recurrence, start, end, notes, reason ->
                viewModel.savePlanEdits(type, status, priority, recurrence, start, end, notes, reason, onSuccess = onDismissEdit)
            },
        )
    }
    if (showAddTargetDialog) {
        AddPlanTargetDialog(
            spaces = uiState.spaces,
            plants = uiState.plants,
            existingTargets = uiState.targets,
            isSaving = uiState.isSaving,
            onDismiss = onDismissAddTarget,
            onAddTarget = { type, id, notes ->
                viewModel.addTarget(type, id, notes, onSuccess = onDismissAddTarget)
            },
        )
    }
    if (showQuickLogDialog) {
        PlanDetailQuickLogModal(plan = plan, targets = uiState.targets, onDismiss = onDismissQuickLog)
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
) {
    val spaceId =
        targets
            .firstOrNull { it.target.targetType == PlanTargetType.GROWING_SPACE }
            ?.target
            ?.targetId
    val instanceId =
        targets
            .firstOrNull { it.target.targetType == PlanTargetType.PLANT_INSTANCE }
            ?.target
            ?.targetId
    QuickLogDialog(
        mode = quickLogModeForPlanType(plan.planType),
        onDismiss = onDismiss,
        initialSpaceId = spaceId,
        initialPlantInstanceId = instanceId,
        initialPlanId = plan.id,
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
    onSpaceClick: (String) -> Unit,
    onPlantClick: (String) -> Unit,
    onPlantFromPlan: (plantId: String, spaceId: String?, planId: String?, cultivarId: String?) -> Unit,
    onInspectRecommendation: () -> Unit,
    viewModel: PlanDetailViewModel,
    modifier: Modifier = Modifier,
) {
    when {
        uiState.isLoading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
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
                onPlantFromPlan = onPlantFromPlan,
                onInspectRecommendation = onInspectRecommendation,
                onUpdateStatus = viewModel::setStatus,
                onToggleTarget = viewModel::toggleTargetCompletion,
                onRemoveTarget = viewModel::removeTarget,
                onArchive = viewModel::archive,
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
    onToggleTarget: (PlanTarget) -> Unit,
    onRemoveTarget: (PlanTarget) -> Unit,
    onArchive: () -> Unit,
    onRestore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(Spacing.screenMargin),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        if (plan.recordStatus == RecordStatus.ARCHIVED) {
            item { ArchivedPlanBanner(onRestore = onRestore) }
        }
        item {
            PlanSummaryCard(
                plan = plan,
                isOverdue = uiState.isOverdue,
                onEdit = onOpenEdit,
            )
        }
        item {
            PlanActionsCard(
                plan = plan,
                targets = uiState.targets,
                onPlantFromPlan = onPlantFromPlan,
                onOpenQuickLog = onOpenQuickLog,
                onUpdateStatus = onUpdateStatus,
                onArchive = onArchive,
            )
        }
        item {
            PlanDetailTargetsCard(
                targets = uiState.targets,
                onToggleTarget = onToggleTarget,
                onRemoveTarget = onRemoveTarget,
                onAddTarget = onOpenAddTarget,
                onSpaceClick = onSpaceClick,
                onPlantClick = onPlantClick,
            )
        }
        if (uiState.linkedDecisions.isNotEmpty() || uiState.originRecommendation != null) {
            item {
                PlanDecisionProvenanceCard(
                    decisions = uiState.linkedDecisions,
                    originRecommendation = uiState.originRecommendation,
                    zoneId = uiState.gardenZoneId,
                    onInspectRecommendation = onInspectRecommendation,
                )
            }
        }
        planDetailActivitiesItems(
            activities = uiState.linkedActivities,
            zoneId = uiState.gardenZoneId,
            onEditActivity = onEditActivity,
        )
    }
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
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(Spacing.m),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.plan_detail_archived_banner), style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onRestore) {
                Text(stringResource(R.string.plan_detail_restore_action))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlanSummaryCard(
    plan: Plan,
    isOverdue: Boolean,
    onEdit: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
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
                TextButton(onClick = onEdit) {
                    Text(stringResource(R.string.plan_detail_edit_action))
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
                Text(
                    text = "${stringResource(R.string.plan_detail_start_date_label)}: $start",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            plan.plannedEnd?.date?.let { end ->
                Text(
                    text = "${stringResource(R.string.plan_detail_end_date_label)}: $end",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            plan.notes?.let { Text(text = it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlanActionsCard(
    plan: Plan,
    targets: List<PlanTargetUi>,
    onPlantFromPlan: (plantId: String, spaceId: String?, planId: String?, cultivarId: String?) -> Unit,
    onOpenQuickLog: () -> Unit,
    onUpdateStatus: (PlanningStatus) -> Unit,
    onArchive: () -> Unit,
) {
    val plantId = targets.firstOrNull { it.target.targetType == PlanTargetType.PLANT }?.target?.targetId
    val spaceId = targets.firstOrNull { it.target.targetType == PlanTargetType.GROWING_SPACE }?.target?.targetId
    val cultivarId = targets.firstOrNull { it.target.targetType == PlanTargetType.CULTIVAR }?.target?.targetId
    val isOpen = plan.status != PlanningStatus.COMPLETED && plan.status != PlanningStatus.CANCELLED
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
        }
        if (plan.status != PlanningStatus.COMPLETED) {
            OutlinedButton(
                onClick = { onUpdateStatus(PlanningStatus.COMPLETED) },
                modifier = Modifier.testTag("plan_detail_complete_button"),
            ) {
                Icon(Icons.Filled.Check, contentDescription = null)
                Spacer(Modifier.size(Spacing.xs))
                Text(stringResource(R.string.plan_detail_complete_occurrence))
            }
        }
        if (isOpen && plan.status != PlanningStatus.SKIPPED) {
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

@Composable
private fun PlanDetailTargetsCard(
    targets: List<PlanTargetUi>,
    onToggleTarget: (PlanTarget) -> Unit,
    onRemoveTarget: (PlanTarget) -> Unit,
    onAddTarget: () -> Unit,
    onSpaceClick: (String) -> Unit,
    onPlantClick: (String) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.plan_detail_targets_title), style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onAddTarget, modifier = Modifier.testTag("plan_detail_add_target_button")) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text(stringResource(R.string.plan_detail_add_target_action))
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
                        when (item.target.targetType) {
                            PlanTargetType.GROWING_SPACE -> ({ onSpaceClick(item.target.targetId) })
                            PlanTargetType.PLANT -> ({ onPlantClick(item.target.targetId) })
                            else -> null
                        }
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
                                onCheckedChange = { onToggleTarget(item.target) },
                            )
                            Text(text = item.label, style = MaterialTheme.typography.bodyMedium)
                        }
                        IconButton(onClick = { onRemoveTarget(item.target) }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.planner_remove_target_cd))
                        }
                    }
                }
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
    val dateText =
        Instant
            .ofEpochMilli(activity.occurredAt)
            .atZone(zoneId)
            .toLocalDate()
            .format(DATE_FORMATTER)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(Spacing.m),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    text = "${stringResource(activityTypeLabelRes(activity.activityType))} · $dateText",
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
