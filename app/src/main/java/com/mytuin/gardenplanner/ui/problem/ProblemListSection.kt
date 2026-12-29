package com.mytuin.gardenplanner.ui.problem

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.ui.components.StatusPill
import com.mytuin.gardenplanner.ui.components.labels.problemCategoryLabelRes
import com.mytuin.gardenplanner.ui.components.labels.problemSeverityLabelRes
import com.mytuin.gardenplanner.ui.components.labels.problemStatusLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing

private val COMMON_PROBLEM_CATEGORIES =
    listOf(
        ProblemCategory.PEST,
        ProblemCategory.DISEASE,
        ProblemCategory.NUTRIENT_ISSUE,
        ProblemCategory.WATER_STRESS,
        ProblemCategory.SOIL_PROBLEM,
        ProblemCategory.WEATHER_DAMAGE,
        ProblemCategory.WEED,
        ProblemCategory.OTHER,
    )

private val INITIAL_PROBLEM_STATUSES =
    listOf(
        ProblemStatus.SUSPECTED,
        ProblemStatus.CONFIRMED,
        ProblemStatus.ACTIVE,
    )

private data class ReportProblemDraft(
    val name: String = "",
    val category: ProblemCategory = ProblemCategory.PEST,
    val severity: ProblemSeverity = ProblemSeverity.MODERATE,
    val status: ProblemStatus = ProblemStatus.SUSPECTED,
    val notes: String = "",
)

@Suppress("LongParameterList")
@Composable
fun ProblemListSection(
    gardenId: String,
    growingSpaceId: String?,
    plantInstanceId: String?,
    emptyText: String,
    onFeedbackMessage: (String) -> Unit = {},
    onFeedbackWithUndo: ((message: String, undoLabel: String, onUndo: () -> Unit) -> Unit)? = null,
    onProblemClick: (problemId: String) -> Unit = {},
    areaId: String? = null,
    viewModel: GardenProblemsViewModel = hiltViewModel(),
) {
    ProblemScopeEffects(
        gardenId = gardenId,
        growingSpaceId = growingSpaceId,
        plantInstanceId = plantInstanceId,
        areaId = areaId,
        viewModel = viewModel,
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showReportDialog by rememberSaveable { mutableStateOf(false) }
    var pendingArchiveId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingArchiveName by rememberSaveable { mutableStateOf<String?>(null) }
    var undoArchiveId by rememberSaveable { mutableStateOf<String?>(null) }
    val resolvedMsg = stringResource(R.string.problems_resolved_message)
    val archivedMsg = stringResource(R.string.problems_archived_message)
    val restoredMsg = stringResource(R.string.problem_detail_restored_feedback)
    val undoLabel = stringResource(R.string.action_undo)

    val resolvedError = uiState.errorMessageRes?.let { stringResource(it) } ?: uiState.errorMessage

    LaunchedEffect(resolvedError, showReportDialog) {
        val message = resolvedError
        if (!showReportDialog && message != null) {
            onFeedbackMessage(message)
            viewModel.clearError()
        }
    }

    ProblemSectionHeader(onReportClick = {
        viewModel.clearError()
        showReportDialog = true
    })
    undoArchiveId?.let { archivedId ->
        if (onFeedbackWithUndo == null) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.xs),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.m, vertical = Spacing.xs),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = archivedMsg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = {
                            undoArchiveId = null
                            viewModel.restore(archivedId) { onFeedbackMessage(restoredMsg) }
                        },
                    ) {
                        Text(undoLabel)
                    }
                    TextButton(onClick = { undoArchiveId = null }) {
                        Text(stringResource(R.string.action_dismiss))
                    }
                }
            }
        }
    }
    ProblemListBody(
        problems = uiState.problems,
        emptyText = emptyText,
        onProblemClick = onProblemClick,
        onUpdateStatus = { id, nextStatus ->
            viewModel.updateStatus(id, nextStatus) {
                if (nextStatus == ProblemStatus.RESOLVED) onFeedbackMessage(resolvedMsg)
            }
        },
        onArchive = { problem ->
            pendingArchiveId = problem.id
            pendingArchiveName = problem.name
        },
    )

    pendingArchiveId?.let { archiveId ->
        AlertDialog(
            onDismissRequest = {
                pendingArchiveId = null
                pendingArchiveName = null
            },
            title = { Text(stringResource(R.string.problem_archive_confirm_title)) },
            text = { Text(stringResource(R.string.problem_archive_confirm_body, pendingArchiveName.orEmpty())) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingArchiveId = null
                        pendingArchiveName = null
                        viewModel.archive(archiveId) {
                            if (onFeedbackWithUndo != null) {
                                onFeedbackWithUndo(archivedMsg, undoLabel) {
                                    viewModel.restore(archiveId) { onFeedbackMessage(restoredMsg) }
                                }
                            } else {
                                undoArchiveId = archiveId
                            }
                        }
                    },
                    modifier = Modifier.testTag("problem_list_archive_confirm_button"),
                ) {
                    Text(stringResource(R.string.problems_archive_action))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingArchiveId = null
                        pendingArchiveName = null
                    },
                ) {
                    Text(stringResource(R.string.form_action_cancel))
                }
            },
        )
    }

    if (showReportDialog) {
        ProblemReportDialogHost(
            gardenId = gardenId,
            growingSpaceId = growingSpaceId,
            plantInstanceId = plantInstanceId,
            areaId = areaId,
            isSaving = uiState.isSaving,
            errorMessage = resolvedError,
            viewModel = viewModel,
            onDismiss = {
                viewModel.clearError()
                showReportDialog = false
            },
            onSaved = { msg ->
                showReportDialog = false
                onFeedbackMessage(msg)
            },
        )
    }
}

@Composable
private fun ProblemScopeEffects(
    gardenId: String,
    growingSpaceId: String?,
    plantInstanceId: String?,
    areaId: String?,
    viewModel: GardenProblemsViewModel,
) {
    LaunchedEffect(gardenId, growingSpaceId, plantInstanceId, areaId) {
        when {
            plantInstanceId != null -> viewModel.setPlantScope(plantInstanceId)
            growingSpaceId != null -> viewModel.setSpaceScope(growingSpaceId)
            areaId != null -> viewModel.setAreaScope(gardenId, areaId)
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun ProblemReportDialogHost(
    gardenId: String,
    growingSpaceId: String?,
    plantInstanceId: String?,
    areaId: String?,
    isSaving: Boolean,
    errorMessage: String?,
    viewModel: GardenProblemsViewModel,
    onDismiss: () -> Unit,
    onSaved: (String) -> Unit,
) {
    val savedMsg = stringResource(R.string.problems_saved_message)
    ReportProblemDialog(
        isSaving = isSaving,
        errorMessage = errorMessage,
        onDismiss = onDismiss,
        onSave = { draft ->
            viewModel.reportProblem(
                request =
                    ReportProblemRequest(
                        gardenId = gardenId,
                        growingSpaceId = growingSpaceId,
                        plantInstanceId = plantInstanceId,
                        name = draft.name,
                        category = draft.category,
                        severity = draft.severity,
                        status = draft.status,
                        notes = draft.notes.ifBlank { null },
                        areaId = areaId,
                    ),
                onSuccess = { onSaved(savedMsg) },
            )
        },
    )
}

@Composable
private fun ProblemListBody(
    problems: List<Problem>,
    emptyText: String,
    onProblemClick: (String) -> Unit,
    onUpdateStatus: (String, ProblemStatus) -> Unit,
    onArchive: (Problem) -> Unit,
) {
    if (problems.isEmpty()) {
        Text(
            text = emptyText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            problems.forEach { problem ->
                ProblemItemCard(
                    problem = problem,
                    onClick = { onProblemClick(problem.id) },
                    onUpdateStatus = { nextStatus -> onUpdateStatus(problem.id, nextStatus) },
                    onArchive = { onArchive(problem) },
                )
            }
        }
    }
}

@Composable
private fun ProblemSectionHeader(onReportClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.problems_section_title),
            style = MaterialTheme.typography.titleMedium,
        )
        TextButton(
            onClick = onReportClick,
            modifier = Modifier.testTag("report_problem_button"),
        ) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Spacer(modifier = Modifier.padding(2.dp))
            Text(stringResource(R.string.problems_report_action))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProblemItemCard(
    problem: Problem,
    onClick: () -> Unit,
    onUpdateStatus: (ProblemStatus) -> Unit,
    onArchive: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).testTag("problem_card_${problem.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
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
                    Icon(
                        imageVector = Icons.Filled.BugReport,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                    Text(text = problem.name, style = MaterialTheme.typography.titleSmall)
                }
                StatusPill(
                    text = stringResource(problemStatusLabelRes(problem.status)),
                )
            }
            val catLabel = stringResource(problemCategoryLabelRes(problem.problemType))
            val sevLabel = problem.severity?.let { stringResource(problemSeverityLabelRes(it)) }
            val meta =
                if (sevLabel != null) {
                    stringResource(R.string.common_dot_pair_format, catLabel, sevLabel)
                } else {
                    catLabel
                }
            Text(text = meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            problem.notes?.let { notes ->
                Text(text = notes, style = MaterialTheme.typography.bodySmall)
            }
            ProblemItemActions(status = problem.status, onUpdateStatus = onUpdateStatus, onArchive = onArchive)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProblemItemActions(
    status: ProblemStatus,
    onUpdateStatus: (ProblemStatus) -> Unit,
    onArchive: () -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        if (status == ProblemStatus.SUSPECTED) {
            AssistChip(
                onClick = { onUpdateStatus(ProblemStatus.CONFIRMED) },
                label = { Text(stringResource(R.string.problems_confirm_action)) },
            )
        }
        if (status != ProblemStatus.IMPROVING && status != ProblemStatus.RESOLVED) {
            AssistChip(
                onClick = { onUpdateStatus(ProblemStatus.IMPROVING) },
                label = { Text(stringResource(R.string.problems_mark_improving)) },
            )
        }
        if (status != ProblemStatus.RESOLVED) {
            AssistChip(
                onClick = { onUpdateStatus(ProblemStatus.RESOLVED) },
                label = { Text(stringResource(R.string.problems_mark_resolved)) },
            )
        }
        TextButton(onClick = onArchive) {
            Text(stringResource(R.string.problems_archive_action))
        }
    }
}

@Composable
private fun ReportProblemDialog(
    isSaving: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (ReportProblemDraft) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var categoryName by rememberSaveable { mutableStateOf(ProblemCategory.PEST.name) }
    var severityName by rememberSaveable { mutableStateOf(ProblemSeverity.MODERATE.name) }
    var statusName by rememberSaveable { mutableStateOf(ProblemStatus.SUSPECTED.name) }
    var notes by rememberSaveable { mutableStateOf("") }
    val draft =
        remember(name, categoryName, severityName, statusName, notes) {
            ReportProblemDraft(
                name = name,
                category = runCatching { ProblemCategory.valueOf(categoryName) }.getOrDefault(ProblemCategory.PEST),
                severity = runCatching { ProblemSeverity.valueOf(severityName) }.getOrDefault(ProblemSeverity.MODERATE),
                status = runCatching { ProblemStatus.valueOf(statusName) }.getOrDefault(ProblemStatus.SUSPECTED),
                notes = notes,
            )
        }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.problems_dialog_title)) },
        text = {
            ReportProblemBody(
                draft = draft,
                onDraftChange = { updated ->
                    name = updated.name
                    categoryName = updated.category.name
                    severityName = updated.severity.name
                    statusName = updated.status.name
                    notes = updated.notes
                },
                errorMessage = errorMessage,
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(draft) },
                enabled = !isSaving,
                modifier = Modifier.testTag("report_problem_save_button"),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(Spacing.m))
                } else {
                    Text(stringResource(R.string.form_action_save))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.form_action_cancel))
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReportProblemBody(
    draft: ReportProblemDraft,
    onDraftChange: (ReportProblemDraft) -> Unit,
    errorMessage: String?,
) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        OutlinedTextField(
            value = draft.name,
            onValueChange = { onDraftChange(draft.copy(name = it)) },
            label = { Text(stringResource(R.string.problems_name_label)) },
            placeholder = { Text(stringResource(R.string.problems_name_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("report_problem_name_input"),
        )
        Text(text = stringResource(R.string.problems_category_label), style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            COMMON_PROBLEM_CATEGORIES.forEach { cat ->
                FilterChip(
                    selected = draft.category == cat,
                    onClick = { onDraftChange(draft.copy(category = cat)) },
                    label = { Text(stringResource(problemCategoryLabelRes(cat))) },
                )
            }
        }
        Text(text = stringResource(R.string.problems_severity_label), style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            listOf(ProblemSeverity.MINOR, ProblemSeverity.MODERATE, ProblemSeverity.MAJOR, ProblemSeverity.CRITICAL).forEach { sev ->
                FilterChip(
                    selected = draft.severity == sev,
                    onClick = { onDraftChange(draft.copy(severity = sev)) },
                    label = { Text(stringResource(problemSeverityLabelRes(sev))) },
                )
            }
        }
        Text(text = stringResource(R.string.problems_status_label), style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            INITIAL_PROBLEM_STATUSES.forEach { st ->
                FilterChip(
                    selected = draft.status == st,
                    onClick = { onDraftChange(draft.copy(status = st)) },
                    label = { Text(stringResource(problemStatusLabelRes(st))) },
                )
            }
        }
        OutlinedTextField(
            value = draft.notes,
            onValueChange = { onDraftChange(draft.copy(notes = it)) },
            label = { Text(stringResource(R.string.problems_notes_label)) },
            minLines = 2,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth().testTag("report_problem_notes_input"),
        )
        errorMessage?.let { err ->
            Text(text = err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}
