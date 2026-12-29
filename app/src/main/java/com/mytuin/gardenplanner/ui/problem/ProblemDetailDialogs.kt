package com.mytuin.gardenplanner.ui.problem

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemEvidenceDirection
import com.mytuin.gardenplanner.domain.vocabulary.ProblemPriority
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.ui.components.DateFormatters
import com.mytuin.gardenplanner.ui.components.labels.confidenceLabelRes
import com.mytuin.gardenplanner.ui.components.labels.observationTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.problemCategoryLabelRes
import com.mytuin.gardenplanner.ui.components.labels.problemEvidenceDirectionLabelRes
import com.mytuin.gardenplanner.ui.components.labels.problemPriorityLabelRes
import com.mytuin.gardenplanner.ui.components.labels.problemSeverityLabelRes
import com.mytuin.gardenplanner.ui.components.labels.problemStatusLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.time.ZoneId
import java.time.ZoneOffset

private val EDIT_PROBLEM_CATEGORIES =
    listOf(
        ProblemCategory.PEST,
        ProblemCategory.DISEASE,
        ProblemCategory.NUTRIENT_ISSUE,
        ProblemCategory.WATER_STRESS,
        ProblemCategory.SOIL_PROBLEM,
        ProblemCategory.WEATHER_DAMAGE,
        ProblemCategory.WEED,
        ProblemCategory.GROWTH_PROBLEM,
        ProblemCategory.ANIMAL_DAMAGE,
        ProblemCategory.ENVIRONMENTAL_STRESS,
        ProblemCategory.PHYSICAL_DAMAGE,
        ProblemCategory.OTHER,
    )

private val EDIT_PROBLEM_STATUSES =
    listOf(
        ProblemStatus.SUSPECTED,
        ProblemStatus.CONFIRMED,
        ProblemStatus.ACTIVE,
        ProblemStatus.IMPROVING,
        ProblemStatus.RESOLVED,
        ProblemStatus.RECURRING,
    )

@Composable
internal fun EditProblemDialog(
    problem: Problem,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        category: ProblemCategory,
        status: ProblemStatus,
        severity: ProblemSeverity?,
        priority: ProblemPriority?,
        confidence: Confidence?,
        description: String?,
        notes: String?,
        correctionReason: String?,
    ) -> Unit,
    isSaving: Boolean = false,
    errorMessage: String? = null,
) {
    var name by rememberSaveable(problem.id) { mutableStateOf(problem.name) }
    var categoryName by rememberSaveable(problem.id) { mutableStateOf(problem.problemType.name) }
    var statusName by rememberSaveable(problem.id) { mutableStateOf(problem.status.name) }
    var severityName by rememberSaveable(problem.id) { mutableStateOf(problem.severity?.name) }
    var priorityName by rememberSaveable(problem.id) { mutableStateOf(problem.priority?.name) }
    var confidenceName by rememberSaveable(problem.id) { mutableStateOf(problem.confidence?.name) }
    var description by rememberSaveable(problem.id) { mutableStateOf(problem.description.orEmpty()) }
    var notes by rememberSaveable(problem.id) { mutableStateOf(problem.notes.orEmpty()) }
    var correctionReason by rememberSaveable(problem.id) { mutableStateOf("") }
    var isDirty by rememberSaveable(problem.id) { mutableStateOf(false) }

    LaunchedEffect(problem, isDirty) {
        if (!isDirty) {
            name = problem.name
            categoryName = problem.problemType.name
            statusName = problem.status.name
            severityName = problem.severity?.name
            priorityName = problem.priority?.name
            confidenceName = problem.confidence?.name
            description = problem.description.orEmpty()
            notes = problem.notes.orEmpty()
        }
    }

    val category = runCatching { ProblemCategory.valueOf(categoryName) }.getOrDefault(problem.problemType)
    val status = runCatching { ProblemStatus.valueOf(statusName) }.getOrDefault(problem.status)
    val severity = severityName?.let { runCatching { ProblemSeverity.valueOf(it) }.getOrNull() }
    val priority = priorityName?.let { runCatching { ProblemPriority.valueOf(it) }.getOrNull() }
    val confidence = confidenceName?.let { runCatching { Confidence.valueOf(it) }.getOrNull() }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text(stringResource(R.string.problem_detail_edit_title)) },
        text = {
            EditProblemBody(
                name = name,
                onNameChange = { name = it; isDirty = true },
                category = category,
                onCategoryChange = { categoryName = it.name; isDirty = true },
                status = status,
                onStatusChange = { statusName = it.name; isDirty = true },
                severity = severity,
                onSeverityChange = { severityName = it?.name; isDirty = true },
                priority = priority,
                onPriorityChange = { priorityName = it?.name; isDirty = true },
                confidence = confidence,
                onConfidenceChange = { confidenceName = it?.name; isDirty = true },
                description = description,
                onDescriptionChange = { description = it; isDirty = true },
                notes = notes,
                onNotesChange = { notes = it; isDirty = true },
                correctionReason = correctionReason,
                onCorrectionReasonChange = { correctionReason = it; isDirty = true },
                errorMessage = errorMessage,
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        name,
                        category,
                        status,
                        severity,
                        priority,
                        confidence,
                        description,
                        notes,
                        correctionReason,
                    )
                },
                enabled = !isSaving && name.isNotBlank(),
                modifier = Modifier.testTag("edit_problem_save_button"),
            ) {
                Text(stringResource(R.string.form_action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text(stringResource(R.string.form_action_cancel))
            }
        },
    )
}

@Suppress("LongParameterList")
@Composable
private fun EditProblemBody(
    name: String,
    onNameChange: (String) -> Unit,
    category: ProblemCategory,
    onCategoryChange: (ProblemCategory) -> Unit,
    status: ProblemStatus,
    onStatusChange: (ProblemStatus) -> Unit,
    severity: ProblemSeverity?,
    onSeverityChange: (ProblemSeverity?) -> Unit,
    priority: ProblemPriority?,
    onPriorityChange: (ProblemPriority?) -> Unit,
    confidence: Confidence?,
    onConfidenceChange: (Confidence?) -> Unit,
    description: String,
    onDescriptionChange: (String) -> Unit,
    notes: String,
    onNotesChange: (String) -> Unit,
    correctionReason: String,
    onCorrectionReasonChange: (String) -> Unit,
    errorMessage: String?,
) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            label = { Text(stringResource(R.string.problems_name_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("edit_problem_name_input"),
        )
        EditProblemCategoryAndStatus(
            category = category,
            onCategoryChange = onCategoryChange,
            status = status,
            onStatusChange = onStatusChange,
        )
        EditProblemAssessmentChips(
            severity = severity,
            onSeverityChange = onSeverityChange,
            priority = priority,
            onPriorityChange = onPriorityChange,
            confidence = confidence,
            onConfidenceChange = onConfidenceChange,
        )
        OutlinedTextField(
            value = description,
            onValueChange = onDescriptionChange,
            label = { Text(stringResource(R.string.problem_detail_description_label)) },
            minLines = 2,
            modifier = Modifier.fillMaxWidth().testTag("edit_problem_desc_input"),
        )
        OutlinedTextField(
            value = notes,
            onValueChange = onNotesChange,
            label = { Text(stringResource(R.string.problems_notes_label)) },
            minLines = 2,
            modifier = Modifier.fillMaxWidth().testTag("edit_problem_notes_input"),
        )
        OutlinedTextField(
            value = correctionReason,
            onValueChange = onCorrectionReasonChange,
            label = { Text(stringResource(R.string.edit_log_correction_reason_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("edit_problem_reason_input"),
        )
        errorMessage?.let { err ->
            Text(text = err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun EditProblemCategoryAndStatus(
    category: ProblemCategory,
    onCategoryChange: (ProblemCategory) -> Unit,
    status: ProblemStatus,
    onStatusChange: (ProblemStatus) -> Unit,
) {
    Text(stringResource(R.string.problems_category_label), style = MaterialTheme.typography.labelMedium)
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        EDIT_PROBLEM_CATEGORIES.forEach { cat ->
            FilterChip(
                selected = category == cat,
                onClick = { onCategoryChange(cat) },
                label = { Text(stringResource(problemCategoryLabelRes(cat))) },
            )
        }
    }
    Text(stringResource(R.string.problems_status_label), style = MaterialTheme.typography.labelMedium)
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        EDIT_PROBLEM_STATUSES.forEach { st ->
            FilterChip(
                selected = status == st,
                onClick = { onStatusChange(st) },
                label = { Text(stringResource(problemStatusLabelRes(st))) },
            )
        }
    }
}

@Composable
private fun EditProblemAssessmentChips(
    severity: ProblemSeverity?,
    onSeverityChange: (ProblemSeverity?) -> Unit,
    priority: ProblemPriority?,
    onPriorityChange: (ProblemPriority?) -> Unit,
    confidence: Confidence?,
    onConfidenceChange: (Confidence?) -> Unit,
) {
    Text(stringResource(R.string.problems_severity_label), style = MaterialTheme.typography.labelMedium)
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        listOf(ProblemSeverity.MINOR, ProblemSeverity.MODERATE, ProblemSeverity.MAJOR, ProblemSeverity.CRITICAL).forEach { sev ->
            FilterChip(
                selected = severity == sev,
                onClick = { onSeverityChange(sev) },
                label = { Text(stringResource(problemSeverityLabelRes(sev))) },
            )
        }
    }
    Text(stringResource(R.string.problem_detail_priority_label), style = MaterialTheme.typography.labelMedium)
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        ProblemPriority.entries.forEach { prio ->
            FilterChip(
                selected = priority == prio,
                onClick = { onPriorityChange(prio) },
                label = { Text(stringResource(problemPriorityLabelRes(prio))) },
            )
        }
    }
    Text(stringResource(R.string.problem_detail_confidence_label), style = MaterialTheme.typography.labelMedium)
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Confidence.entries.forEach { conf ->
            FilterChip(
                selected = confidence == conf,
                onClick = { onConfidenceChange(conf) },
                label = { Text(stringResource(confidenceLabelRes(conf))) },
            )
        }
    }
}

private const val OBS_SNIPPET_LIMIT = 28

@Composable
internal fun LinkObservationDialog(
    availableObservations: List<Observation>,
    onDismiss: () -> Unit,
    onLink: (observationId: String, direction: ProblemEvidenceDirection?, notes: String?) -> Unit,
    gardenZoneId: ZoneId = ZoneOffset.UTC,
    isSaving: Boolean = false,
    errorMessage: String? = null,
) {
    var selectedObsId by rememberSaveable { mutableStateOf(availableObservations.firstOrNull()?.id) }
    var selectedDirectionName by rememberSaveable { mutableStateOf(ProblemEvidenceDirection.SUPPORTS.name) }
    var notes by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(availableObservations) {
        if (selectedObsId == null || availableObservations.none { it.id == selectedObsId }) {
            selectedObsId = availableObservations.firstOrNull()?.id
        }
    }
    val selectedDirection =
        runCatching { ProblemEvidenceDirection.valueOf(selectedDirectionName) }
            .getOrDefault(ProblemEvidenceDirection.SUPPORTS)

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text(stringResource(R.string.problem_detail_link_obs_title)) },
        text = {
            LinkObservationBody(
                availableObservations = availableObservations,
                gardenZoneId = gardenZoneId,
                selectedObsId = selectedObsId,
                onSelectObs = { selectedObsId = it },
                selectedDirection = selectedDirection,
                onSelectDirection = { selectedDirectionName = it.name },
                notes = notes,
                onNotesChange = { notes = it },
                errorMessage = errorMessage,
            )
        },
        confirmButton = {
            TextButton(
                onClick = { selectedObsId?.let { id -> onLink(id, selectedDirection, notes) } },
                enabled = !isSaving && selectedObsId != null,
                modifier = Modifier.testTag("link_obs_confirm_button"),
            ) {
                Text(stringResource(R.string.form_action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text(stringResource(R.string.form_action_cancel))
            }
        },
    )
}

@Suppress("LongParameterList")
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LinkObservationBody(
    availableObservations: List<Observation>,
    gardenZoneId: ZoneId,
    selectedObsId: String?,
    onSelectObs: (String) -> Unit,
    selectedDirection: ProblemEvidenceDirection,
    onSelectDirection: (ProblemEvidenceDirection) -> Unit,
    notes: String,
    onNotesChange: (String) -> Unit,
    errorMessage: String?,
) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        if (availableObservations.isEmpty()) {
            Text(text = stringResource(R.string.problem_detail_no_unlinked_obs), style = MaterialTheme.typography.bodyMedium)
            errorMessage?.let { err ->
                Text(text = err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            return
        }
        Text(stringResource(R.string.problem_detail_pick_observation), style = MaterialTheme.typography.labelMedium)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            val locale = DateFormatters.currentLocale()
            availableObservations.forEach { obs ->
                val dateStr =
                    remember(obs.observedAt, gardenZoneId, locale) {
                        DateFormatters.formatMediumDate(obs.observedAt, gardenZoneId, locale)
                    }
                val typeStr = stringResource(observationTypeLabelRes(obs.observationType))
                val snippet = obs.notes?.take(OBS_SNIPPET_LIMIT)?.takeIf { it.isNotBlank() }
                val labelText =
                    if (snippet != null) {
                        stringResource(R.string.problem_obs_chip_with_notes_format, typeStr, dateStr, snippet)
                    } else {
                        stringResource(R.string.common_dot_pair_format, typeStr, dateStr)
                    }
                FilterChip(
                    selected = selectedObsId == obs.id,
                    onClick = { onSelectObs(obs.id) },
                    label = { Text(labelText) },
                )
            }
        }
        Text(
            stringResource(R.string.problem_detail_evidence_direction_label),
            style = MaterialTheme.typography.labelMedium,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            ProblemEvidenceDirection.entries.forEach { dir ->
                FilterChip(
                    selected = selectedDirection == dir,
                    onClick = { onSelectDirection(dir) },
                    label = { Text(stringResource(problemEvidenceDirectionLabelRes(dir))) },
                )
            }
        }
        OutlinedTextField(
            value = notes,
            onValueChange = onNotesChange,
            label = { Text(stringResource(R.string.problems_notes_label)) },
            modifier = Modifier.fillMaxWidth(),
        )
        errorMessage?.let { err ->
            Text(text = err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}
