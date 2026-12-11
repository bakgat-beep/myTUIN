package com.mytuin.gardenplanner.ui.experiment

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.ExperimentLink
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentLinkType
import com.mytuin.gardenplanner.ui.components.labels.activityTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.experimentLinkTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.measurementPropertyLabelRes
import com.mytuin.gardenplanner.ui.components.labels.observationTypeLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing

@Suppress("LongParameterList")
@Composable
fun ExperimentDetailDialog(
    experiment: Experiment,
    links: List<ExperimentLink>,
    candidates: List<ExperimentLinkCandidate>,
    isSaving: Boolean,
    errorMessage: String? = null,
    onDismiss: () -> Unit,
    onSaveFindings: (setupNotes: String, observedResult: String, conclusion: String) -> Unit,
    onAddLink: (ExperimentLinkCandidate) -> Unit,
    onRemoveLink: (ExperimentLinkType, String) -> Unit,
) {
    val parsed = remember(experiment.id, experiment.notes) { ExperimentNotesFormat.parse(experiment.notes) }
    var setupNotes by remember(experiment.id, experiment.notes) { mutableStateOf(parsed.setupNotes) }
    var observedResult by remember(experiment.id, experiment.notes) { mutableStateOf(parsed.observedResult) }
    var conclusion by remember(experiment.id, experiment.notes) { mutableStateOf(parsed.conclusion) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(experiment.name) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                ExperimentQuestionSection(question = experiment.question, hypothesis = experiment.hypothesis)
                ExperimentFindingsFields(
                    setupNotes = setupNotes,
                    onSetupNotesChange = { setupNotes = it },
                    observedResult = observedResult,
                    onObservedResultChange = { observedResult = it },
                    conclusion = conclusion,
                    onConclusionChange = { conclusion = it },
                )
                ExperimentLinksSection(
                    links = links,
                    candidates = candidates,
                    onAddLink = onAddLink,
                    onRemoveLink = onRemoveLink,
                )
                errorMessage?.let { err ->
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveFindings(setupNotes, observedResult, conclusion) },
                enabled = !isSaving,
                modifier = Modifier.testTag("experiment_save_findings_button"),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(Spacing.m))
                } else {
                    Text(stringResource(R.string.experiments_save_findings_action))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.form_action_cancel)) }
        },
    )
}

@Composable
private fun ExperimentQuestionSection(
    question: String,
    hypothesis: String?,
) {
    Text(
        text = "${stringResource(R.string.experiments_detail_question)}: $question",
        style = MaterialTheme.typography.bodyMedium,
    )
    hypothesis?.let { hyp ->
        Text(
            text = "${stringResource(R.string.experiments_detail_hypothesis)}: $hyp",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun ExperimentFindingsFields(
    setupNotes: String,
    onSetupNotesChange: (String) -> Unit,
    observedResult: String,
    onObservedResultChange: (String) -> Unit,
    conclusion: String,
    onConclusionChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = setupNotes,
        onValueChange = onSetupNotesChange,
        label = { Text(stringResource(R.string.experiments_notes_label)) },
        minLines = 2,
        modifier = Modifier.fillMaxWidth().testTag("experiment_detail_setup_notes"),
    )
    OutlinedTextField(
        value = observedResult,
        onValueChange = onObservedResultChange,
        label = { Text(stringResource(R.string.experiments_detail_observed_result)) },
        placeholder = { Text(stringResource(R.string.experiments_detail_observed_hint)) },
        minLines = 2,
        modifier = Modifier.fillMaxWidth().testTag("experiment_detail_observed_input"),
    )
    OutlinedTextField(
        value = conclusion,
        onValueChange = onConclusionChange,
        label = { Text(stringResource(R.string.experiments_detail_conclusion)) },
        placeholder = { Text(stringResource(R.string.experiments_detail_conclusion_hint)) },
        minLines = 2,
        modifier = Modifier.fillMaxWidth().testTag("experiment_detail_conclusion_input"),
    )
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Row(
            modifier = Modifier.padding(Spacing.s),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(Spacing.m),
            )
            Text(
                text = stringResource(R.string.experiments_detail_conclusion_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

@Composable
private fun ExperimentLinksSection(
    links: List<ExperimentLink>,
    candidates: List<ExperimentLinkCandidate>,
    onAddLink: (ExperimentLinkCandidate) -> Unit,
    onRemoveLink: (ExperimentLinkType, String) -> Unit,
) {
    var showLinkPicker by remember { mutableStateOf(false) }

    Text(
        text = stringResource(R.string.experiments_detail_links_title, links.size),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(top = Spacing.xs),
    )
    if (links.isEmpty()) {
        Text(
            text = stringResource(R.string.experiments_detail_no_links),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        ExperimentLinksChipsRow(links = links, candidates = candidates, onRemoveLink = onRemoveLink)
    }

    if (candidates.isNotEmpty()) {
        OutlinedButton(onClick = { showLinkPicker = !showLinkPicker }) {
            Icon(Icons.Filled.AddLink, contentDescription = null, modifier = Modifier.padding(end = Spacing.xs))
            Text(stringResource(R.string.experiments_detail_add_link))
        }
    }

    if (showLinkPicker) {
        ExperimentLinkPickerRow(
            links = links,
            candidates = candidates,
            onSelectCandidate = { candidate ->
                onAddLink(candidate)
                showLinkPicker = false
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExperimentLinksChipsRow(
    links: List<ExperimentLink>,
    candidates: List<ExperimentLinkCandidate>,
    onRemoveLink: (ExperimentLinkType, String) -> Unit,
) {
    val candidatesByKey = remember(candidates) { candidates.associateBy { it.linkedType to it.linkedId } }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        links.forEach { link ->
            val matched = candidatesByKey[link.linkedType to link.linkedId]
            val label =
                matched?.let { experimentCandidateLabel(it) }
                    ?: stringResource(
                        R.string.exp_link_fallback_format,
                        stringResource(experimentLinkTypeLabelRes(link.linkedType)),
                        link.linkedId,
                    )
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.secondaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = Spacing.s),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    IconButton(onClick = { onRemoveLink(link.linkedType, link.linkedId) }) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(R.string.experiments_unlink_cd),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(Spacing.m),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExperimentLinkPickerRow(
    links: List<ExperimentLink>,
    candidates: List<ExperimentLinkCandidate>,
    onSelectCandidate: (ExperimentLinkCandidate) -> Unit,
) {
    val alreadyLinked = remember(links) { links.map { it.linkedType to it.linkedId }.toSet() }
    val available = remember(candidates, alreadyLinked) { candidates.filterNot { (it.linkedType to it.linkedId) in alreadyLinked } }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        available.forEach { candidate ->
            AssistChip(
                onClick = { onSelectCandidate(candidate) },
                label = { Text(experimentCandidateLabel(candidate)) },
            )
        }
    }
}

@Composable
private fun experimentCandidateLabel(candidate: ExperimentLinkCandidate): String =
    when (val kind = candidate.kind) {
        is ExperimentCandidateKind.Observation ->
            stringResource(R.string.timeline_observation_format, stringResource(observationTypeLabelRes(kind.type)))
        is ExperimentCandidateKind.Measurement ->
            "${stringResource(measurementPropertyLabelRes(kind.property))}: ${kind.valueText}"
        is ExperimentCandidateKind.Activity ->
            stringResource(R.string.experiment_link_activity_format, stringResource(activityTypeLabelRes(kind.type)))
        is ExperimentCandidateKind.Plan ->
            stringResource(R.string.experiment_link_plan_format, stringResource(activityTypeLabelRes(kind.type)))
        null -> candidate.title
    }
