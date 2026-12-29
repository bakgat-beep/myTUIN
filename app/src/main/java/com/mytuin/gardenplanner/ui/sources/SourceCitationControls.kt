package com.mytuin.gardenplanner.ui.sources

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import com.mytuin.gardenplanner.ui.theme.Spacing

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SourceCitationPickerRow(
    @StringRes labelRes: Int,
    @StringRes pickActionRes: Int,
    @StringRes clearContentDescRes: Int,
    availableSources: List<Source>,
    selectedSourceId: String?,
    onSelectSource: (Source) -> Unit,
    onClearSelection: () -> Unit,
    onCreateNewSource: ((NewSource) -> Unit)? = null,
    testTagPrefix: String = "citation_source",
    modifier: Modifier = Modifier,
) {
    var showPicker by rememberSaveable(testTagPrefix) { mutableStateOf(false) }
    val selectedSource =
        remember(availableSources, selectedSourceId) {
            selectedSourceId?.let { id -> availableSources.firstOrNull { it.id == id } }
        }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (selectedSource != null) {
            SelectedSourceChipCard(
                source = selectedSource,
                clearContentDescRes = clearContentDescRes,
                testTagPrefix = testTagPrefix,
                onPick = { showPicker = true },
                onClear = onClearSelection,
            )
        } else {
            OutlinedButton(
                onClick = { showPicker = true },
                modifier = Modifier.fillMaxWidth().testTag("${testTagPrefix}_pick_button"),
            ) {
                Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(Spacing.l))
                Spacer(Modifier.size(Spacing.xs))
                Text(stringResource(pickActionRes))
            }
        }
    }

    if (showPicker) {
        SourcePickerDialog(
            sources = availableSources,
            selectedSourceId = selectedSourceId,
            onSelectSource = onSelectSource,
            onClearSelection = if (selectedSourceId != null) onClearSelection else null,
            onCreateNewSourceAction = onCreateNewSource,
            onDismiss = { showPicker = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectedSourceChipCard(
    source: Source,
    @StringRes clearContentDescRes: Int,
    testTagPrefix: String,
    onPick: () -> Unit,
    onClear: () -> Unit,
) {
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clickable(onClick = onPick)
                .testTag("${testTagPrefix}_selected"),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = Spacing.s, top = Spacing.xs, bottom = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Text(
                    text = sourceDisplayTitle(source),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                SourceStatusPill(status = source.status)
            }
            IconButton(
                onClick = onClear,
                modifier = Modifier.testTag("${testTagPrefix}_clear"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Clear,
                    contentDescription = stringResource(clearContentDescRes),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
    }
}

@Composable
fun SourceCitationBadge(
    sourceTitle: String,
    sourceStatus: SourceStatus?,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier =
            modifier
                .defaultMinSize(minHeight = 48.dp)
                .clickable(onClick = onClick)
                .testTag(testTag),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.s, vertical = Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.MenuBook,
                contentDescription = null,
                modifier = Modifier.size(Spacing.m),
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(R.string.measurement_source_badge_format, sourceTitle),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            sourceStatus?.let { SourceStatusPill(status = it) }
        }
    }
}
