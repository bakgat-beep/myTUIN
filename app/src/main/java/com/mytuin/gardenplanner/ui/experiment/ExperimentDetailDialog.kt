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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.ExperimentLink
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentLinkType
import com.mytuin.gardenplanner.ui.components.labels.activityTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.experimentLinkTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.measurementPropertyLabelRes
import com.mytuin.gardenplanner.ui.components.labels.observationTypeLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing

private const val MAX_VISIBLE_CANDIDATES = 25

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
    onRemoveLink: (ExperimentLinkType, String, onRemoved: (ExperimentLink) -> Unit) -> Unit,
    onRestoreLink: (ExperimentLink) -> Unit = {},
) {
    val parsed = remember(experiment.id, experiment.notes) { ExperimentNotesFormat.parse(experiment.notes) }
    var setupNotes by rememberSaveable(experiment.id) { mutableStateOf(parsed.setupNotes) }
    var observedResult by rememberSaveable(experiment.id) { mutableStateOf(parsed.observedResult) }
    var conclusion by rememberSaveable(experiment.id) { mutableStateOf(parsed.conclusion) }
    var isDirty by rememberSaveable(experiment.id) { mutableStateOf(false) }
    var removedLinkForUndo by remember { mutableStateOf<ExperimentLink?>(null) }

    LaunchedEffect(experiment.id, experiment.notes, isDirty) {
        if (!isDirty) {
            setupNotes = parsed.setupNotes
            observedResult = parsed.observedResult
            conclusion = parsed.conclusion
        }
    }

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
                    onSetupNotesChange = {
                        setupNotes = it
                        isDirty = true
                    },
                    observedResult = observedResult,
                    onObservedResultChange = {
                        observedResult = it
                        isDirty = true
                    },
                    conclusion = conclusion,
                    onConclusionChange = {
                        conclusion = it
                        isDirty = true
                    },
                )
                removedLinkForUndo?.let { removed ->
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.s, vertical = Spacing.xs),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.experiments_link_removed_feedback),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = {
                                    removedLinkForUndo = null
                                    onRestoreLink(removed)
                                },
                            ) {
                                Text(stringResource(R.string.action_undo))
                            }
                            TextButton(onClick = { removedLinkForUndo = null }) {
                                Text(stringResource(R.string.action_dismiss))
                            }
                        }
                    }
                }
                ExperimentLinksSection(
                    links = links,
                    candidates = candidates,
                    onAddLink = onAddLink,
                    onRemoveLink = { type, linkedId ->
                        onRemoveLink(type, linkedId) { removed ->
                            removedLinkForUndo = removed
                        }
                    },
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
        text = stringResource(R.string.common_label_value_format, stringResource(R.string.experiments_detail_question), question),
        style = MaterialTheme.typography.bodyMedium,
    )
    hypothesis?.let { hyp ->
        Text(
            text = stringResource(R.string.common_label_value_format, stringResource(R.string.experiments_detail_hypothesis), hyp),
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
    var showLinkPicker by rememberSaveable { mutableStateOf(false) }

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
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedTypeName by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedType = selectedTypeName?.let { runCatching { ExperimentLinkType.valueOf(it) }.getOrNull() }
    val alreadyLinked = remember(links) { links.map { it.linkedType to it.linkedId }.toSet() }
    val trimmedQuery = searchQuery.trim()

    val available =
        remember(candidates, alreadyLinked, selectedType, trimmedQuery) {
            candidates
                .filterNot { (it.linkedType to it.linkedId) in alreadyLinked }
                .filter { selectedType == null || it.linkedType == selectedType }
                .filter {
                    trimmedQuery.isEmpty() ||
                        it.title.contains(trimmedQuery, ignoreCase = true) ||
                        it.subtitle.contains(trimmedQuery, ignoreCase = true)
                }
        }
    val visible = remember(available) { available.take(MAX_VISIBLE_CANDIDATES) }
    val hiddenCount = (available.size - visible.size).coerceAtLeast(0)
    val availableTypes = remember(candidates) { candidates.map { it.linkedType }.distinct() }

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = { Text(stringResource(R.string.experiments_link_search_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("experiment_link_search_input"),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            FilterChip(
                selected = selectedType == null,
                onClick = { selectedTypeName = null },
                label = { Text(stringResource(R.string.common_filter_all)) },
            )
            availableTypes.forEach { linkType ->
                FilterChip(
                    selected = selectedType == linkType,
                    onClick = { selectedTypeName = if (selectedType == linkType) null else linkType.name },
                    label = { Text(stringResource(experimentLinkTypeLabelRes(linkType))) },
                )
            }
        }
        if (visible.isEmpty()) {
            Text(
                text = stringResource(R.string.experiments_link_no_matches),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                visible.forEach { candidate ->
                    AssistChip(
                        onClick = { onSelectCandidate(candidate) },
                        label = { Text(experimentCandidateLabel(candidate)) },
                    )
                }
            }
            if (hiddenCount > 0) {
                Text(
                    text = stringResource(R.string.experiments_link_more_count, hiddenCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun experimentCandidateLabel(candidate: ExperimentLinkCandidate): String =
    when (val kind = candidate.kind) {
        is ExperimentCandidateKind.Observation ->
            stringResource(R.string.timeline_observation_format, stringResource(observationTypeLabelRes(kind.type)))
        is ExperimentCandidateKind.Measurement ->
            stringResource(R.string.common_label_value_format, stringResource(measurementPropertyLabelRes(kind.property)), kind.valueText)
        is ExperimentCandidateKind.Activity ->
            stringResource(R.string.experiment_link_activity_format, stringResource(activityTypeLabelRes(kind.type)))
        is ExperimentCandidateKind.Plan ->
            stringResource(R.string.experiment_link_plan_format, stringResource(activityTypeLabelRes(kind.type)))
        null -> candidate.title
    }
