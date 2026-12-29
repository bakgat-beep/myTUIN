package com.mytuin.gardenplanner.ui.problem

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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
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
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.MediaEntityType
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.ui.components.PhotoAttachmentsSection
import com.mytuin.gardenplanner.ui.activity.EditLogDialog
import com.mytuin.gardenplanner.ui.activity.EditableLogRecord
import com.mytuin.gardenplanner.ui.activity.QuickLogDialog
import com.mytuin.gardenplanner.ui.activity.QuickLogMode
import com.mytuin.gardenplanner.ui.components.DateFormatters
import com.mytuin.gardenplanner.ui.components.ErrorState
import com.mytuin.gardenplanner.ui.components.StatusPill
import com.mytuin.gardenplanner.ui.components.labels.activityDetailMethodLabelRes
import com.mytuin.gardenplanner.ui.components.labels.activityTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.confidenceLabelRes
import com.mytuin.gardenplanner.ui.components.labels.observationTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.problemCategoryLabelRes
import com.mytuin.gardenplanner.ui.components.labels.problemEvidenceDirectionLabelRes
import com.mytuin.gardenplanner.ui.components.labels.problemPriorityLabelRes
import com.mytuin.gardenplanner.ui.components.labels.problemSeverityLabelRes
import com.mytuin.gardenplanner.ui.components.labels.problemStatusLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.time.ZoneId
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProblemDetailScreen(
    onNavigateBack: () -> Unit,
    onSpaceClick: (String) -> Unit = {},
    onPlantInstanceClick: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: ProblemDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var showEditDialog by rememberSaveable { mutableStateOf(false) }
    var showLinkObsDialog by rememberSaveable { mutableStateOf(false) }
    var showQuickLogDialog by rememberSaveable { mutableStateOf(false) }
    var showArchiveConfirm by rememberSaveable { mutableStateOf(false) }
    var editingLogRecordKey by rememberSaveable { mutableStateOf<String?>(null) }
    val editingLogRecord =
        remember(editingLogRecordKey, uiState.linkedObservations, uiState.relatedActivities) {
            val key = editingLogRecordKey ?: return@remember null
            when {
                key.startsWith("obs:") -> {
                    val targetId = key.removePrefix("obs:")
                    uiState.linkedObservations
                        .firstOrNull { it.observation.id == targetId }
                        ?.let { EditableLogRecord.ObservationRecord(it.observation) }
                }
                key.startsWith("activity:") -> {
                    val targetId = key.removePrefix("activity:")
                    uiState.relatedActivities
                        .firstOrNull { it.id == targetId }
                        ?.let { EditableLogRecord.ActivityRecord(it) }
                }
                else -> null
            }
        }

    val resolvedActionMsg = uiState.actionMessageRes?.let { stringResource(it) } ?: uiState.actionMessage
    val resolvedErrorMsg = uiState.errorMessageRes?.let { stringResource(it) } ?: uiState.errorMessage
    val dialogShowsError = showEditDialog || showLinkObsDialog
    val undoLabel = stringResource(R.string.action_undo)
    val archivedMsg = stringResource(R.string.problem_detail_archived_feedback)
    val obsUnlinkedMsg = stringResource(R.string.problem_detail_obs_unlinked_feedback)
    val suppressActionSnackbar =
        uiState.actionMessageRes == R.string.problem_detail_archived_feedback ||
            uiState.actionMessageRes == R.string.problem_detail_obs_unlinked_feedback

    LaunchedEffect(resolvedActionMsg, resolvedErrorMsg, dialogShowsError, suppressActionSnackbar) {
        val msg =
            when {
                resolvedActionMsg != null && !suppressActionSnackbar -> resolvedActionMsg
                resolvedErrorMsg != null && !dialogShowsError -> resolvedErrorMsg
                else -> {
                    if (suppressActionSnackbar) viewModel.clearMessages()
                    return@LaunchedEffect
                }
            }
        try {
            snackbarHostState.showSnackbar(msg)
        } finally {
            viewModel.clearMessages()
        }
    }

    ProblemDetailModals(
        uiState = uiState,
        showEditDialog = showEditDialog,
        showLinkObsDialog = showLinkObsDialog,
        showQuickLogDialog = showQuickLogDialog,
        showArchiveConfirm = showArchiveConfirm,
        editingLogRecord = editingLogRecord,
        dialogErrorMessage = resolvedErrorMsg,
        onDismissEdit = {
            viewModel.clearMessages()
            showEditDialog = false
        },
        onDismissLinkObs = {
            viewModel.clearMessages()
            showLinkObsDialog = false
        },
        onDismissQuickLog = { showQuickLogDialog = false },
        onDismissArchiveConfirm = { showArchiveConfirm = false },
        onConfirmArchive = {
            showArchiveConfirm = false
            viewModel.archive {
                coroutineScope.launch {
                    val result =
                        snackbarHostState.showSnackbar(
                            message = archivedMsg,
                            actionLabel = undoLabel,
                            duration = SnackbarDuration.Long,
                        )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.restore()
                    }
                }
            }
        },
        onDismissEditLog = { editingLogRecordKey = null },
        viewModel = viewModel,
    )

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        containerColor = Color.Transparent,
        modifier =
            modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .testTag("problem_detail_screen"),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            ProblemDetailTopBar(
                canEdit = uiState.problem != null,
                scrollBehavior = scrollBehavior,
                onNavigateBack = onNavigateBack,
                onOpenEdit = {
                    viewModel.clearMessages()
                    showEditDialog = true
                },
            )
        },
    ) { innerPadding ->
        ProblemDetailScaffoldBody(
            uiState = uiState,
            onOpenEdit = {
                viewModel.clearMessages()
                showEditDialog = true
            },
            onOpenLinkObs = {
                viewModel.clearMessages()
                showLinkObsDialog = true
            },
            onOpenQuickLog = { showQuickLogDialog = true },
            onRequestArchive = { showArchiveConfirm = true },
            onUnlinkObs = { observationId ->
                viewModel.unlinkObservation(observationId) { removedLink ->
                    coroutineScope.launch {
                        val result =
                            snackbarHostState.showSnackbar(
                                message = obsUnlinkedMsg,
                                actionLabel = undoLabel,
                                duration = SnackbarDuration.Long,
                            )
                        if (result == SnackbarResult.ActionPerformed) {
                            viewModel.relinkObservation(removedLink)
                        }
                    }
                }
            },
            onEditRecord = { editingLogRecordKey = it.savedKey },
            onSpaceClick = onSpaceClick,
            onPlantInstanceClick = onPlantInstanceClick,
            viewModel = viewModel,
            modifier = Modifier.padding(innerPadding),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProblemDetailTopBar(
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
        title = { Text(stringResource(R.string.problem_detail_title)) },
        navigationIcon = {
            IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("problem_detail_back_button")) {
                Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back_action))
            }
        },
        actions = {
            if (canEdit) {
                IconButton(onClick = onOpenEdit, modifier = Modifier.testTag("problem_detail_edit_button")) {
                    Icon(imageVector = Icons.Filled.Edit, contentDescription = stringResource(R.string.problem_detail_edit_action))
                }
            }
        },
    )
}

@Suppress("LongParameterList")
@Composable
private fun ProblemDetailModals(
    uiState: ProblemDetailUiState,
    showEditDialog: Boolean,
    showLinkObsDialog: Boolean,
    showQuickLogDialog: Boolean,
    showArchiveConfirm: Boolean,
    editingLogRecord: EditableLogRecord?,
    dialogErrorMessage: String?,
    onDismissEdit: () -> Unit,
    onDismissLinkObs: () -> Unit,
    onDismissQuickLog: () -> Unit,
    onDismissArchiveConfirm: () -> Unit,
    onConfirmArchive: () -> Unit,
    onDismissEditLog: () -> Unit,
    viewModel: ProblemDetailViewModel,
) {
    val problem = uiState.problem ?: return
    if (showEditDialog) {
        EditProblemDialog(
            problem = problem,
            isSaving = uiState.isSaving,
            errorMessage = dialogErrorMessage,
            onDismiss = onDismissEdit,
            onSave = { name, cat, st, sev, prio, conf, desc, notes, reason ->
                viewModel.saveProblemEdits(name, cat, st, sev, prio, conf, desc, notes, reason, onSuccess = onDismissEdit)
            },
        )
    }
    if (showLinkObsDialog) {
        LinkObservationDialog(
            availableObservations = uiState.availableObservations,
            gardenZoneId = uiState.gardenZoneId,
            isSaving = uiState.isSaving,
            errorMessage = dialogErrorMessage,
            onDismiss = onDismissLinkObs,
            onLink = { obsId, direction, notes ->
                viewModel.linkObservation(obsId, direction, notes, onSuccess = onDismissLinkObs)
            },
        )
    }
    if (showArchiveConfirm) {
        AlertDialog(
            onDismissRequest = onDismissArchiveConfirm,
            title = { Text(stringResource(R.string.problem_archive_confirm_title)) },
            text = { Text(stringResource(R.string.problem_archive_confirm_body, problem.name)) },
            confirmButton = {
                TextButton(
                    onClick = onConfirmArchive,
                    modifier = Modifier.testTag("problem_archive_confirm_button"),
                ) {
                    Text(stringResource(R.string.problems_archive_action))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissArchiveConfirm) {
                    Text(stringResource(R.string.form_action_cancel))
                }
            },
        )
    }
    if (showQuickLogDialog) {
        QuickLogDialog(
            mode = QuickLogMode.GeneralActivity(ActivityType.INTERVENTION),
            onDismiss = onDismissQuickLog,
            initialSpaceId = problem.growingSpaceId,
            initialPlantInstanceId = problem.plantInstanceId,
        )
    }
    editingLogRecord?.let { record ->
        EditLogDialog(record = record, onDismiss = onDismissEditLog)
    }
}

@Suppress("LongParameterList")
@Composable
private fun ProblemDetailScaffoldBody(
    uiState: ProblemDetailUiState,
    onOpenEdit: () -> Unit,
    onOpenLinkObs: () -> Unit,
    onOpenQuickLog: () -> Unit,
    onRequestArchive: () -> Unit,
    onUnlinkObs: (String) -> Unit,
    onEditRecord: (EditableLogRecord) -> Unit,
    onSpaceClick: (String) -> Unit,
    onPlantInstanceClick: (String) -> Unit,
    viewModel: ProblemDetailViewModel,
    modifier: Modifier = Modifier,
) {
    when {
        uiState.isLoading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        uiState.loadFailed ->
            ErrorState(
                message = stringResource(R.string.problem_detail_error_load),
                onRetry = viewModel::retryLoad,
                modifier = modifier,
            )
        uiState.notFound || uiState.problem == null ->
            ErrorState(message = stringResource(R.string.problem_detail_not_found), modifier = modifier)
        else ->
            ProblemDetailContent(
                uiState = uiState,
                problem = uiState.problem,
                onOpenEdit = onOpenEdit,
                onOpenLinkObs = onOpenLinkObs,
                onOpenQuickLog = onOpenQuickLog,
                onEditRecord = onEditRecord,
                onSpaceClick = onSpaceClick,
                onPlantInstanceClick = onPlantInstanceClick,
                onUpdateStatus = viewModel::updateStatus,
                onUnlinkObs = onUnlinkObs,
                onArchive = onRequestArchive,
                onRestore = viewModel::restore,
                modifier = modifier,
            )
    }
}

@Suppress("LongParameterList")
@Composable
internal fun ProblemDetailContent(
    uiState: ProblemDetailUiState,
    problem: Problem,
    onOpenEdit: () -> Unit,
    onOpenLinkObs: () -> Unit,
    onOpenQuickLog: () -> Unit,
    onEditRecord: (EditableLogRecord) -> Unit,
    onSpaceClick: (String) -> Unit,
    onPlantInstanceClick: (String) -> Unit,
    onUpdateStatus: (ProblemStatus) -> Unit,
    onUnlinkObs: (String) -> Unit,
    onArchive: () -> Unit,
    onRestore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(Spacing.screenMargin),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        if (problem.recordStatus == RecordStatus.ARCHIVED) {
            item { ArchivedProblemBanner(onRestore = onRestore) }
        }
        item { ProblemSummaryCard(problem = problem, onEdit = onOpenEdit) }
        item { ProblemStatusActionsCard(problem = problem, onUpdateStatus = onUpdateStatus, onArchive = onArchive) }
        if (uiState.space != null || uiState.plantInstance != null) {
            item {
                ProblemContextCard(
                    spaceName = uiState.space?.name,
                    plantLabel = uiState.plantInstance?.name,
                    onOpenSpace = uiState.space?.let { s -> ({ onSpaceClick(s.id) }) },
                    onOpenPlant = uiState.plantInstance?.let { p -> ({ onPlantInstanceClick(p.id) }) },
                )
            }
        }
        item {
            PhotoAttachmentsSection(
                gardenId = problem.gardenId,
                entityType = MediaEntityType.PROBLEM,
                entityId = problem.id,
            )
        }
        problemDetailHistoryItems(uiState, onOpenLinkObs, onOpenQuickLog, onEditRecord, onUnlinkObs)
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.problemDetailHistoryItems(
    uiState: ProblemDetailUiState,
    onOpenLinkObs: () -> Unit,
    onOpenQuickLog: () -> Unit,
    onEditRecord: (EditableLogRecord) -> Unit,
    onUnlinkObs: (String) -> Unit,
) {
    item {
        SectionTitleWithAction(
            title = stringResource(R.string.problem_detail_evidence_title),
            actionLabel = stringResource(R.string.problem_detail_link_obs_action),
            actionTag = "problem_detail_link_obs_button",
            onAction = onOpenLinkObs,
        )
    }
    if (uiState.linkedObservations.isEmpty()) {
        item { ProblemEmptySectionText(R.string.problem_detail_evidence_empty) }
    } else {
        items(uiState.linkedObservations, key = { it.observation.id }) { item ->
            LinkedObservationCard(
                item = item,
                zoneId = uiState.gardenZoneId,
                onUnlink = { onUnlinkObs(item.observation.id) },
                onEdit = { onEditRecord(EditableLogRecord.ObservationRecord(item.observation)) },
            )
        }
    }
    item {
        SectionTitleWithAction(
            title = stringResource(R.string.problem_detail_activities_title),
            actionLabel = stringResource(R.string.problem_detail_log_action),
            actionTag = "problem_detail_log_button",
            onAction = onOpenQuickLog,
        )
    }
    if (uiState.relatedActivities.isEmpty()) {
        item { ProblemEmptySectionText(R.string.problem_detail_activities_empty) }
    } else {
        items(uiState.relatedActivities, key = { it.id }) { activity ->
            ProblemRelatedActivityCard(
                activity = activity,
                zoneId = uiState.gardenZoneId,
                onEdit = { onEditRecord(EditableLogRecord.ActivityRecord(activity)) },
            )
        }
    }
}

@Composable
private fun ProblemEmptySectionText(
    @androidx.annotation.StringRes textRes: Int,
) {
    Text(
        text = stringResource(textRes),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ArchivedProblemBanner(onRestore: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(Spacing.m),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.problem_detail_archived_banner), style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onRestore) {
                Text(stringResource(R.string.problem_detail_restore_action))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProblemSummaryCard(
    problem: Problem,
    onEdit: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Filled.BugReport, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Text(problem.name, style = MaterialTheme.typography.headlineSmall)
                }
                TextButton(onClick = onEdit) {
                    Text(stringResource(R.string.problem_detail_edit_action))
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                StatusPill(text = stringResource(problemCategoryLabelRes(problem.problemType)))
                StatusPill(text = stringResource(problemStatusLabelRes(problem.status)))
                problem.severity?.let { StatusPill(text = stringResource(problemSeverityLabelRes(it))) }
                problem.priority?.let { StatusPill(text = stringResource(problemPriorityLabelRes(it))) }
                problem.confidence?.let { StatusPill(text = stringResource(confidenceLabelRes(it))) }
            }
            problem.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            problem.notes?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProblemStatusActionsCard(
    problem: Problem,
    onUpdateStatus: (ProblemStatus) -> Unit,
    onArchive: () -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        if (problem.status == ProblemStatus.SUSPECTED) {
            AssistChip(
                onClick = { onUpdateStatus(ProblemStatus.CONFIRMED) },
                label = { Text(stringResource(R.string.problems_confirm_action)) },
            )
        }
        if (problem.status != ProblemStatus.IMPROVING && problem.status != ProblemStatus.RESOLVED) {
            AssistChip(
                onClick = { onUpdateStatus(ProblemStatus.IMPROVING) },
                label = { Text(stringResource(R.string.problems_mark_improving)) },
            )
        }
        if (problem.status != ProblemStatus.RESOLVED) {
            AssistChip(
                onClick = { onUpdateStatus(ProblemStatus.RESOLVED) },
                label = { Text(stringResource(R.string.problems_mark_resolved)) },
            )
        }
        if (problem.recordStatus != RecordStatus.ARCHIVED) {
            TextButton(onClick = onArchive) {
                Text(stringResource(R.string.problems_archive_action))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProblemContextCard(
    spaceName: String?,
    plantLabel: String?,
    onOpenSpace: (() -> Unit)?,
    onOpenPlant: (() -> Unit)?,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(stringResource(R.string.problem_detail_context_title), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                if (onOpenSpace != null) {
                    OutlinedButton(onClick = onOpenSpace) {
                        Text(spaceName ?: stringResource(R.string.problem_detail_open_space))
                    }
                }
                if (onOpenPlant != null) {
                    OutlinedButton(onClick = onOpenPlant) {
                        Text(plantLabel ?: stringResource(R.string.problem_detail_open_plant))
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitleWithAction(
    title: String,
    actionLabel: String,
    actionTag: String,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = onAction, modifier = Modifier.testTag(actionTag)) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Text(actionLabel)
        }
    }
}

@Composable
private fun LinkedObservationCard(
    item: LinkedObservationUi,
    zoneId: ZoneId,
    onUnlink: () -> Unit,
    onEdit: () -> Unit,
) {
    val obs = item.observation
    val dateStr = DateFormatters.rememberMediumDate(obs.observedAt, zoneId)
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
                val direction = item.link.evidenceDirection?.let { stringResource(problemEvidenceDirectionLabelRes(it)) }
                val typeText = stringResource(observationTypeLabelRes(obs.observationType))
                val baseHeader = stringResource(R.string.common_dot_pair_format, typeText, dateStr)
                val header =
                    if (direction != null) {
                        stringResource(R.string.common_dot_pair_format, baseHeader, direction)
                    } else {
                        baseHeader
                    }
                Text(text = header, style = MaterialTheme.typography.titleSmall)
                obs.notes?.let { Text(text = it, style = MaterialTheme.typography.bodySmall) }
                item.link.notes?.let {
                    Text(text = it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.edit_log_action))
                }
                IconButton(onClick = onUnlink) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.problem_detail_unlink_cd))
                }
            }
        }
    }
}

@Composable
private fun ProblemRelatedActivityCard(
    activity: Activity,
    zoneId: ZoneId,
    onEdit: () -> Unit,
) {
    val dateStr = DateFormatters.rememberMediumDate(activity.occurredAt, zoneId)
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
                val typeLabel = stringResource(activityTypeLabelRes(activity.activityType))
                val methodLabel = activityDetailMethodLabelRes(activity.detail)?.let { stringResource(it) }
                val activityTitle =
                    if (methodLabel != null) {
                        stringResource(R.string.timeline_activity_with_method_format, typeLabel, methodLabel)
                    } else {
                        typeLabel
                    }
                Text(
                    text = stringResource(R.string.common_dot_pair_format, activityTitle, dateStr),
                    style = MaterialTheme.typography.titleSmall,
                )
                activity.notes?.let { Text(text = it, style = MaterialTheme.typography.bodySmall) }
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.edit_log_action))
            }
        }
    }
}
