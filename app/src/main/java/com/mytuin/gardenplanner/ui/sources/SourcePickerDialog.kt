package com.mytuin.gardenplanner.ui.sources

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.NewSource
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.ui.components.labels.sourceTypeLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing

@Suppress("LongMethod")
@Composable
fun SourcePickerDialog(
    sources: List<Source>,
    selectedSourceId: String?,
    onSelectSource: (Source) -> Unit,
    onClearSelection: (() -> Unit)? = null,
    onCreateNewSourceAction: ((NewSource) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var showCreateEditor by rememberSaveable { mutableStateOf(false) }

    val filtered =
        remember(sources, query) {
            val q = query.trim().lowercase()
            if (q.isEmpty()) {
                sources
            } else {
                sources.filter { src ->
                    src.title
                        .orEmpty()
                        .lowercase()
                        .contains(q) ||
                        src.authorOrOrganisation
                            .orEmpty()
                            .lowercase()
                            .contains(q) ||
                        src.notes
                            .orEmpty()
                            .lowercase()
                            .contains(q)
                }
            }
        }

    if (showCreateEditor && onCreateNewSourceAction != null) {
        SourceEditorDialog(
            initialSource = null,
            isSaving = false,
            errorMessageRes = null,
            onDismiss = { showCreateEditor = false },
            onSave = { _, title, author, sourceType, status, pubDate, accessDate, url, geoScope, hemisphere, context, notes ->
                onCreateNewSourceAction(
                    NewSource(
                        sourceType = sourceType,
                        status = status,
                        title = title.trim().takeIf { it.isNotEmpty() },
                        authorOrOrganisation = author.trim().takeIf { it.isNotEmpty() },
                        publicationDate = pubDate,
                        accessDate = accessDate,
                        url = url.trim().takeIf { it.isNotEmpty() },
                        geographicScope = geoScope,
                        hemisphere = hemisphere,
                        context = context.trim().takeIf { it.isNotEmpty() },
                        notes = notes.trim().takeIf { it.isNotEmpty() },
                    ),
                )
                showCreateEditor = false
            },
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("source_picker_dialog"),
        title = { Text(stringResource(R.string.source_picker_title)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.source_picker_search_hint)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("source_picker_search"),
                )

                if (onCreateNewSourceAction != null) {
                    OutlinedButton(
                        onClick = { showCreateEditor = true },
                        modifier = Modifier.fillMaxWidth().testTag("source_picker_create_new_button"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.padding(end = Spacing.xs))
                        Text(stringResource(R.string.source_picker_new_action))
                    }
                }

                if (filtered.isEmpty()) {
                    Text(
                        text = stringResource(R.string.source_picker_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                    ) {
                        items(filtered, key = { it.id }) { source ->
                            val isSelected = source.id == selectedSourceId
                            Surface(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onSelectSource(source)
                                            onDismiss()
                                        }.testTag("source_picker_item_${source.id}"),
                                shape = MaterialTheme.shapes.small,
                                color =
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    },
                            ) {
                                Column(
                                    modifier = Modifier.padding(Spacing.s),
                                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = sourceDisplayTitle(source),
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).padding(end = Spacing.xs),
                                        )
                                        SourceStatusPill(status = source.status)
                                    }
                                    val sub =
                                        listOfNotNull(
                                            source.authorOrOrganisation,
                                            stringResource(sourceTypeLabelRes(source.sourceType)),
                                        ).joinToString(stringResource(R.string.common_dot_separator))
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.source_detail_close_action))
            }
        },
        dismissButton = {
            if (selectedSourceId != null && onClearSelection != null) {
                TextButton(
                    onClick = {
                        onClearSelection()
                        onDismiss()
                    },
                    modifier = Modifier.testTag("source_picker_clear_button"),
                ) {
                    Text(stringResource(R.string.source_picker_clear_action))
                }
            }
        },
    )
}
