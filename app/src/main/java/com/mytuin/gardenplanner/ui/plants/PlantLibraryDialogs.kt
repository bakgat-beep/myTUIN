package com.mytuin.gardenplanner.ui.plants

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.ui.components.PlantIcon
import com.mytuin.gardenplanner.ui.components.PlantIconResolver
import com.mytuin.gardenplanner.ui.theme.Spacing
import com.mytuin.gardenplanner.ui.theme.TouchTarget
import java.util.Locale

@Composable
fun DeletePlantConfirmationDialog(
    plantName: String,
    activeInstanceCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmTag: String = "plant_delete_confirm_button",
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.plant_delete_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Text(stringResource(R.string.plant_delete_dialog_message_format, plantName))
                if (activeInstanceCount > 0) {
                    Text(
                        text =
                            pluralStringResource(
                                R.plurals.plant_delete_active_instances_note,
                                activeInstanceCount,
                                activeInstanceCount,
                            ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                modifier = Modifier.testTag(confirmTag),
            ) {
                Text(stringResource(R.string.plant_delete_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.form_action_cancel))
            }
        },
    )
}

@Composable
fun DeleteCultivarConfirmationDialog(
    cultivarName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmTag: String = "cultivar_delete_confirm_button",
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.cultivar_delete_dialog_title)) },
        text = { Text(stringResource(R.string.cultivar_delete_dialog_message_format, cultivarName)) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                modifier = Modifier.testTag(confirmTag),
            ) {
                Text(stringResource(R.string.cultivar_delete_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.form_action_cancel))
            }
        },
    )
}

@Composable
fun SelectParentPlantForCultivarDialog(
    plants: List<Plant>,
    onPlantSelected: (Plant) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val filtered =
        remember(plants, query) {
            val trimmed = query.trim().lowercase(Locale.ROOT)
            if (trimmed.isEmpty()) {
                plants.sortedBy { it.canonicalName.lowercase(Locale.ROOT) }
            } else {
                plants
                    .filter {
                        it.canonicalName.lowercase(Locale.ROOT).contains(trimmed) ||
                            it.scientificName?.lowercase(Locale.ROOT)?.contains(trimmed) == true
                    }.sortedBy { it.canonicalName.lowercase(Locale.ROOT) }
            }
        }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.cultivar_select_parent_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().testTag("cultivar_parent_search_input"),
                    placeholder = { Text(stringResource(R.string.search_plants_hint)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = { query = "" },
                                modifier = Modifier.testTag("cultivar_parent_search_clear"),
                            ) {
                                Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.plants_clear_search_cd))
                            }
                        }
                    },
                    singleLine = true,
                )
                if (filtered.isEmpty()) {
                    Text(
                        text = stringResource(R.string.cultivar_select_parent_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
                        items(filtered, key = { it.id }) { plant ->
                            ParentPlantPickerRow(plant = plant, onClick = { onPlantSelected(plant) })
                            HorizontalDivider()
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.form_action_cancel))
            }
        },
    )
}

@Composable
private fun ParentPlantPickerRow(
    plant: Plant,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = TouchTarget.minimum)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(vertical = Spacing.s, horizontal = Spacing.xs)
                .testTag("cultivar_parent_option_${plant.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        PlantIcon(
            kind =
                PlantIconResolver.resolve(
                    plantId = plant.id,
                    plantName = plant.canonicalName,
                    family = plant.family,
                    plantIconKey = plant.iconKey,
                ),
            modifier = Modifier.size(28.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = plant.canonicalName,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            plant.scientificName?.let { sci ->
                Text(
                    text = sci,
                    style = MaterialTheme.typography.bodySmall,
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
