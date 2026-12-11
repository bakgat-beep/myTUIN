package com.mytuin.gardenplanner.ui.garden

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.ui.components.StatusPill
import com.mytuin.gardenplanner.ui.components.labels.areaTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.recordStatusLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing

@Suppress("LongParameterList")
@Composable
internal fun GardenAreasSection(
    areas: List<Area>,
    areaChildCounts: Map<String, AreaChildCounts>,
    hasArchivedAreas: Boolean,
    showArchivedAreas: Boolean,
    onToggleShowArchived: () -> Unit,
    onOpenAddArea: () -> Unit,
    onAreaClick: (String) -> Unit,
    onEditArea: (Area) -> Unit,
    onArchiveArea: (String) -> Unit,
    onRestoreArea: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = stringResource(R.string.garden_detail_areas_section), style = MaterialTheme.typography.titleMedium)
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (hasArchivedAreas || showArchivedAreas) {
                FilterChip(
                    selected = showArchivedAreas,
                    onClick = onToggleShowArchived,
                    label = { Text(stringResource(R.string.areas_show_archived_chip)) },
                    modifier = Modifier.testTag("garden_detail_show_archived_areas_chip"),
                )
            }
            TextButton(onClick = onOpenAddArea, modifier = Modifier.testTag("garden_detail_add_area_button")) {
                Text(stringResource(R.string.garden_detail_add_area_action))
            }
        }
    }
    if (areas.isEmpty()) {
        Text(
            text = stringResource(R.string.garden_detail_areas_empty),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            areas.forEach { area ->
                AreaRowCard(
                    area = area,
                    childCounts = areaChildCounts[area.id] ?: AreaChildCounts(),
                    onClick = { onAreaClick(area.id) },
                    onEdit = { onEditArea(area) },
                    onArchive = { onArchiveArea(area.id) },
                    onRestore = { onRestoreArea(area.id) },
                )
            }
        }
    }
}

@Composable
private fun AreaRowCard(
    area: Area,
    childCounts: AreaChildCounts,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    onRestore: () -> Unit,
) {
    val isArchived = area.status == RecordStatus.ARCHIVED
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .testTag("garden_area_${area.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.m, vertical = Spacing.s),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AreaRowSummaryColumn(
                area = area,
                childCounts = childCounts,
                isArchived = isArchived,
                modifier = Modifier.weight(1f),
            )
            AreaRowActions(
                areaId = area.id,
                isArchived = isArchived,
                onEdit = onEdit,
                onArchive = onArchive,
                onRestore = onRestore,
            )
        }
    }
}

@Composable
private fun AreaRowSummaryColumn(
    area: Area,
    childCounts: AreaChildCounts,
    isArchived: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
            Text(text = area.name, style = MaterialTheme.typography.titleSmall)
            if (isArchived) {
                area.status?.let { StatusPill(text = stringResource(recordStatusLabelRes(it))) }
            }
        }
        val mapStateLabel =
            stringResource(if (area.geometry != null) R.string.area_on_map_badge else R.string.area_not_on_map_badge)
        Text(
            text = "${stringResource(areaTypeLabelRes(area.areaType))} · $mapStateLabel",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = stringResource(R.string.area_child_counts_format, childCounts.spaceCount, childCounts.spatialObjectCount),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        area.description?.let { desc ->
            Text(text = desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AreaRowActions(
    areaId: String,
    isArchived: Boolean,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    onRestore: () -> Unit,
) {
    Row {
        IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_area_$areaId")) {
            Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.area_edit_action))
        }
        if (isArchived) {
            IconButton(onClick = onRestore, modifier = Modifier.testTag("restore_area_$areaId")) {
                Icon(Icons.Filled.RestoreFromTrash, contentDescription = stringResource(R.string.area_restore_action))
            }
        } else {
            IconButton(onClick = onArchive, modifier = Modifier.testTag("archive_area_$areaId")) {
                Icon(Icons.Filled.Archive, contentDescription = stringResource(R.string.garden_detail_archive_action))
            }
        }
    }
}

@Suppress("LongParameterList")
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AreaEditorDialog(
    @StringRes titleRes: Int,
    seedKey: String,
    initialName: String,
    initialType: AreaType,
    initialDescription: String,
    errorText: String?,
    onSave: (String, AreaType, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable(seedKey) { mutableStateOf(initialName) }
    var description by rememberSaveable(seedKey) { mutableStateOf(initialDescription) }
    var areaType by rememberSaveable(seedKey) { mutableStateOf(initialType) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(titleRes)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.garden_detail_area_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("add_area_name_field"),
                )
                Text(stringResource(R.string.garden_detail_area_type_label), style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    AreaType.entries.forEach { type ->
                        FilterChip(
                            selected = areaType == type,
                            onClick = { areaType = type },
                            label = { Text(stringResource(areaTypeLabelRes(type))) },
                            modifier = Modifier.testTag("area_type_${type.id}"),
                        )
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.garden_detail_area_desc_label)) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("add_area_desc_field"),
                )
                errorText?.let { Text(text = it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, areaType, description) }, modifier = Modifier.testTag("save_area_button")) {
                Text(stringResource(R.string.form_action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.form_action_cancel)) }
        },
    )
}
