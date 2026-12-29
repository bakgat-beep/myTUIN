package com.mytuin.gardenplanner.ui.sources

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import com.mytuin.gardenplanner.ui.components.DateFormatters
import com.mytuin.gardenplanner.ui.components.labels.geographicScopeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.hemisphereLabelRes
import com.mytuin.gardenplanner.ui.components.labels.measurementPropertyLabelRes
import com.mytuin.gardenplanner.ui.components.labels.plantRelationshipTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.sourceRelationshipLabelRes
import com.mytuin.gardenplanner.ui.components.labels.sourceStatusLabelRes
import com.mytuin.gardenplanner.ui.components.labels.sourceTypeLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing

@Suppress("LongParameterList")
@Composable
fun SourceDetailSheet(
    detail: SourceDetailUi,
    onDismiss: () -> Unit,
    onEdit: (Source) -> Unit,
    onStatusChange: (SourceStatus) -> Unit,
    onPlantClick: (String) -> Unit,
    onSpaceClick: (String) -> Unit,
    onDecisionHistoryClick: () -> Unit,
    onExperimentsClick: () -> Unit,
) {
    val source = detail.source
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.padding(horizontal = Spacing.screenMargin).testTag("source_detail_dialog"),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(text = sourceDisplayTitle(source), style = MaterialTheme.typography.titleLarge)
                SourceStatusPill(status = source.status)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                SourceStatusSection(currentStatus = source.status, onStatusChange = onStatusChange)
                detail.statusErrorRes?.let { errorRes ->
                    Text(
                        text = stringResource(errorRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SourceMetadataSection(source = source)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SourceUsagesSection(
                    detail = detail,
                    onPlantClick = onPlantClick,
                    onSpaceClick = onSpaceClick,
                    onDecisionHistoryClick = onDecisionHistoryClick,
                    onExperimentsClick = onExperimentsClick,
                )
            }
        },
        confirmButton = {
            OutlinedButton(
                onClick = { onEdit(source) },
                modifier = Modifier.testTag("source_detail_edit_button"),
            ) {
                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.padding(end = Spacing.xs))
                Text(stringResource(R.string.source_detail_edit_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("source_detail_close_button")) {
                Text(stringResource(R.string.source_detail_close_action))
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourceStatusSection(
    currentStatus: SourceStatus,
    onStatusChange: (SourceStatus) -> Unit,
) {
    Text(
        text = stringResource(R.string.source_detail_status_section),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        SourceStatus.entries.forEach { statusOption ->
            FilterChip(
                selected = currentStatus == statusOption,
                onClick = { onStatusChange(statusOption) },
                label = { Text(stringResource(sourceStatusLabelRes(statusOption))) },
                modifier = Modifier.testTag("source_detail_status_${statusOption.id}"),
            )
        }
    }
}

@Composable
private fun SourceMetadataSection(source: Source) {
    Text(
        text = stringResource(R.string.source_detail_metadata_section),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    MetadataRow(R.string.source_detail_type_label, stringResource(sourceTypeLabelRes(source.sourceType)))
    source.authorOrOrganisation?.let { MetadataRow(R.string.source_detail_author_label, it) }
    source.geographicScope?.let { MetadataRow(R.string.source_detail_scope_label, stringResource(geographicScopeLabelRes(it))) }
    source.hemisphere?.let { MetadataRow(R.string.source_detail_hemisphere_label, stringResource(hemisphereLabelRes(it))) }
    source.publicationDate?.let { MetadataRow(R.string.source_detail_pub_date_label, DateFormatters.rememberMediumDate(it.date)) }
    source.accessDate?.let { MetadataRow(R.string.source_detail_access_date_label, DateFormatters.rememberMediumDate(it.date)) }
    source.url?.let { MetadataRow(R.string.source_detail_url_label, it) }
    source.context?.let { MetadataRow(R.string.source_detail_context_label, it) }
    source.notes?.let { MetadataRow(R.string.source_detail_notes_label, it) }
}

@Composable
private fun SourceUsagesSection(
    detail: SourceDetailUi,
    onPlantClick: (String) -> Unit,
    onSpaceClick: (String) -> Unit,
    onDecisionHistoryClick: () -> Unit,
    onExperimentsClick: () -> Unit,
) {
    val usages = detail.usages
    Text(
        text = stringResource(R.string.source_detail_usages_section, usages.totalCount),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    when {
        detail.isLoadingUsages -> CircularProgressIndicator()
        detail.usagesError ->
            Text(
                text = stringResource(R.string.source_detail_error_usages_load),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        usages.totalCount == 0 ->
            Text(
                text = stringResource(R.string.source_detail_usages_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        else -> {
            SourcePlantAndProblemUsageRows(
                usages = usages,
                onPlantClick = onPlantClick,
            )
            SourceGardenUsageRows(
                usages = usages,
                onSpaceClick = onSpaceClick,
                onDecisionHistoryClick = onDecisionHistoryClick,
                onExperimentsClick = onExperimentsClick,
            )
        }
    }
}

@Composable
private fun SourcePlantAndProblemUsageRows(
    usages: com.mytuin.gardenplanner.domain.model.garden.SourceUsageSummary,
    onPlantClick: (String) -> Unit,
) {
    usages.plantCitations.forEach { citation ->
        val relLabel = citation.relationship?.let { stringResource(sourceRelationshipLabelRes(it)) }
        val base = stringResource(R.string.source_detail_usage_plant_format, citation.plantName)
        UsageRow(
            label = if (relLabel != null) stringResource(R.string.common_dot_pair_format, base, relLabel) else base,
            tag = "source_usage_plant_${citation.plantId}",
            onClick = { onPlantClick(citation.plantId) },
        )
    }
    usages.relationshipCitations.forEach { citation ->
        UsageRow(
            label =
                stringResource(
                    R.string.source_detail_usage_rel_format,
                    citation.plantName,
                    citation.relatedPlantName,
                    stringResource(plantRelationshipTypeLabelRes(citation.relationshipType)),
                ),
            tag = "source_usage_rel_${citation.plantId}_${citation.relatedPlantId}",
            onClick = { onPlantClick(citation.plantId) },
        )
    }
    usages.problemCitations.forEach { citation ->
        UsageRow(
            label = stringResource(R.string.source_detail_usage_problem_format, citation.plantName, citation.problemName),
            tag = "source_usage_problem_${citation.plantId}_${citation.problemId}",
            onClick = { onPlantClick(citation.plantId) },
        )
    }
}

@Composable
private fun SourceGardenUsageRows(
    usages: com.mytuin.gardenplanner.domain.model.garden.SourceUsageSummary,
    onSpaceClick: (String) -> Unit,
    onDecisionHistoryClick: () -> Unit,
    onExperimentsClick: () -> Unit,
) {
    usages.measurementCitations.forEach { citation ->
        val propLabel = stringResource(measurementPropertyLabelRes(citation.property))
        val targetName = citation.spaceName ?: citation.gardenName
        val formattedValue = UnitConverter.formatMeasurement(citation.value, citation.unit, UnitSystem.DEFAULT)
        val formattedDate = DateFormatters.rememberMediumDate(citation.measuredAt.date)
        UsageRow(
            label =
                stringResource(
                    R.string.source_detail_usage_meas_format,
                    stringResource(R.string.common_dot_pair_format, targetName, "$propLabel $formattedValue"),
                    formattedDate,
                ),
            tag = "source_usage_meas_${citation.measurementId}",
            onClick = citation.spaceId?.let { spaceId -> { onSpaceClick(spaceId) } },
        )
    }
    usages.recommendationCitations.forEach { citation ->
        val label = citation.subjectLabel ?: citation.overallResult ?: citation.recommendationId
        UsageRow(
            label = stringResource(R.string.source_detail_usage_rec_format, label),
            tag = "source_usage_rec_${citation.recommendationId}",
            onClick = onDecisionHistoryClick,
        )
    }
    usages.experimentCitations.forEach { citation ->
        UsageRow(
            label = stringResource(R.string.source_detail_usage_exp_format, citation.name),
            tag = "source_usage_exp_${citation.experimentId}",
            onClick = onExperimentsClick,
        )
    }
}

@Composable
private fun MetadataRow(
    labelRes: Int,
    value: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text = value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun UsageRow(
    label: String,
    tag: String,
    onClick: (() -> Unit)?,
) {
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .then(
                    if (onClick != null) {
                        Modifier.defaultMinSize(minHeight = 48.dp).clickable(onClick = onClick)
                    } else {
                        Modifier
                    },
                ).testTag(tag),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.s, vertical = Spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = if (onClick != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
