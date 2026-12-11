package com.mytuin.gardenplanner.ui.plants

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.vocabulary.PreservationMethod
import com.mytuin.gardenplanner.domain.vocabulary.PropagationMethod
import com.mytuin.gardenplanner.ui.components.labels.preservationMethodLabelRes
import com.mytuin.gardenplanner.ui.components.labels.propagationMethodLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PropagationAndPreservationSections(
    selectedPropagationMethods: Set<PropagationMethod>,
    selectedPreservationMethods: Set<PreservationMethod>,
    onTogglePropagation: (PropagationMethod) -> Unit,
    onTogglePreservation: (PreservationMethod) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            text = stringResource(R.string.plant_editor_propagation_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            PropagationMethod.entries.filter { it != PropagationMethod.UNKNOWN }.forEach { opt ->
                FilterChip(
                    selected = opt in selectedPropagationMethods,
                    onClick = { onTogglePropagation(opt) },
                    label = { Text(stringResource(propagationMethodLabelRes(opt))) },
                    modifier = Modifier.testTag("plant_editor_propagation_${opt.id}"),
                )
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            text = stringResource(R.string.plant_editor_preservation_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            PreservationMethod.entries.filter { it != PreservationMethod.UNKNOWN }.forEach { opt ->
                FilterChip(
                    selected = opt in selectedPreservationMethods,
                    onClick = { onTogglePreservation(opt) },
                    label = { Text(stringResource(preservationMethodLabelRes(opt))) },
                    modifier = Modifier.testTag("plant_editor_preservation_${opt.id}"),
                )
            }
        }
    }
}
