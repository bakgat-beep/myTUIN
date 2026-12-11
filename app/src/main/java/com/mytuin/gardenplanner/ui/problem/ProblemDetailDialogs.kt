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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.mytuin.gardenplanner.ui.components.labels.confidenceLabelRes
import com.mytuin.gardenplanner.ui.components.labels.observationTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.problemCategoryLabelRes
import com.mytuin.gardenplanner.ui.components.labels.problemEvidenceDirectionLabelRes
import com.mytuin.gardenplanner.ui.components.labels.problemPriorityLabelRes
import com.mytuin.gardenplanner.ui.components.labels.problemSeverityLabelRes
import com.mytuin.gardenplanner.ui.components.labels.problemStatusLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val OBS_DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd")

private val EDIT_PROBLEM_CATEGORIES =
    listOf(
        ProblemCategory.PEST,
        ProblemCategory.DISEASE,
        ProblemCategory.NUTRIENT_ISSUE,
        ProblemCategory.WATER_STRESS,
        ProblemCategory.SOIL_PROBLEM,
        ProblemCategory.WEATHER_DAMAGE,
        ProblemCategory.WEED,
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

private class EditProblemDraft(
    problem: Problem,
) {
    var name by mutableStateOf(problem.name)
    var category by mutableStateOf(problem.problemType)
    var status by mutableStateOf(problem.status)
    var severity by mutableStateOf(problem.severity)
    var priority by mutableStateOf(problem.priority)
    var confidence by mutableStateOf(problem.confidence)
    var description by mutableStateOf(problem.description.orEmpty())
    var notes by mutableStateOf(problem.notes.orEmpty())
    var correctionReason by mutableStateOf("")
}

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
) {
    val draft = remember(problem.id) { EditProblemDraft(problem) }
    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text(stringResource(R.string.problem_detail_edit_title)) },
        text = { EditProblemBody(draft = draft) },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        draft.name,
                        draft.category,
                        draft.status,
                        draft.severity,
                        draft.priority,
                        draft.confidence,
                        draft.description,
                        draft.notes,
                        draft.correctionReason,
                    )
                },
                enabled = !isSaving && draft.name.isNotBlank(),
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

@Composable
private fun EditProblemBody(draft: EditProblemDraft) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        OutlinedTextField(
            value = draft.name,
            onValueChange = { draft.name = it },
            label = { Text(stringResource(R.string.problems_name_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("edit_problem_name_input"),
        )
        EditProblemCategoryAndStatus(draft = draft)
        EditProblemAssessmentChips(draft = draft)
        OutlinedTextField(
            value = draft.description,
            onValueChange = { draft.description = it },
            label = { Text(stringResource(R.string.problem_detail_description_label)) },
            minLines = 2,
            modifier = Modifier.fillMaxWidth().testTag("edit_problem_desc_input"),
        )
        OutlinedTextField(
            value = draft.notes,
            onValueChange = { draft.notes = it },
            label = { Text(stringResource(R.string.problems_notes_label)) },
            minLines = 2,
            modifier = Modifier.fillMaxWidth().testTag("edit_problem_notes_input"),
        )
        OutlinedTextField(
            value = draft.correctionReason,
            onValueChange = { draft.correctionReason = it },
            label = { Text(stringResource(R.string.edit_log_correction_reason_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("edit_problem_reason_input"),
        )
    }
}

@Composable
private fun EditProblemCategoryAndStatus(draft: EditProblemDraft) {
    Text(stringResource(R.string.problems_category_label), style = MaterialTheme.typography.labelMedium)
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        EDIT_PROBLEM_CATEGORIES.forEach { cat ->
            FilterChip(
                selected = draft.category == cat,
                onClick = { draft.category = cat },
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
                selected = draft.status == st,
                onClick = { draft.status = st },
                label = { Text(stringResource(problemStatusLabelRes(st))) },
            )
        }
    }
}

@Composable
private fun EditProblemAssessmentChips(draft: EditProblemDraft) {
    Text(stringResource(R.string.problems_severity_label), style = MaterialTheme.typography.labelMedium)
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        listOf(ProblemSeverity.MINOR, ProblemSeverity.MODERATE, ProblemSeverity.MAJOR, ProblemSeverity.CRITICAL).forEach { sev ->
            FilterChip(
                selected = draft.severity == sev,
                onClick = { draft.severity = sev },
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
                selected = draft.priority == prio,
                onClick = { draft.priority = prio },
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
                selected = draft.confidence == conf,
                onClick = { draft.confidence = conf },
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
) {
    var selectedObsId by remember(availableObservations) { mutableStateOf(availableObservations.firstOrNull()?.id) }
    var selectedDirection by remember { mutableStateOf(ProblemEvidenceDirection.SUPPORTS) }
    var notes by remember { mutableStateOf("") }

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
                onSelectDirection = { selectedDirection = it },
                notes = notes,
                onNotesChange = { notes = it },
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
) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        if (availableObservations.isEmpty()) {
            Text(text = stringResource(R.string.problem_detail_no_unlinked_obs), style = MaterialTheme.typography.bodyMedium)
            return
        }
        Text(stringResource(R.string.problem_detail_pick_observation), style = MaterialTheme.typography.labelMedium)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            availableObservations.forEach { obs ->
                val obsDate = Instant.ofEpochMilli(obs.observedAt).atZone(gardenZoneId).toLocalDate()
                val dateStr = obsDate.format(OBS_DATE_FORMATTER)
                val typeStr = stringResource(observationTypeLabelRes(obs.observationType))
                val snippet =
                    obs.notes
                        ?.take(OBS_SNIPPET_LIMIT)
                        ?.let { ": $it" }
                        .orEmpty()
                FilterChip(
                    selected = selectedObsId == obs.id,
                    onClick = { onSelectObs(obs.id) },
                    label = { Text("$typeStr · $dateStr$snippet") },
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
    }
}
