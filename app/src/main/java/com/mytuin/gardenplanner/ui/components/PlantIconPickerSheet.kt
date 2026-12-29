package com.mytuin.gardenplanner.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.ui.components.labels.plantIconCategoryLabelRes
import com.mytuin.gardenplanner.ui.components.labels.plantIconLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing
import com.mytuin.gardenplanner.ui.theme.TouchTarget

private val PICKER_GRID_HEIGHT = 340.dp
private val PICKER_CELL_ICON_SIZE = 32.dp
private val PICKER_TILE_MIN_HEIGHT = 76.dp
private val PICKER_SELECTED_BORDER = 2.dp
private val PICKER_DEFAULT_BORDER = 1.dp

/**
 * Categorized bottom sheet for picking an explicit [PlantIconKind] (or resetting to automatic matching).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlantIconPickerSheet(
    selectedIconKey: String?,
    automaticIcon: PlantIconKind,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf(PlantIconCategory.ALL) }
    val explicitKind = PlantIconResolver.fromKey(selectedIconKey)
    val effectiveKind = explicitKind ?: automaticIcon
    val labelsByKind =
        PlantIconKind.entries.associateWith { kind ->
            stringResource(plantIconLabelRes(kind))
        }
    val trimmedQuery = query.trim().lowercase()
    val filteredKinds =
        PlantIconKind.entries.filter { kind ->
            val categoryMatch = selectedCategory == PlantIconCategory.ALL || kind.category == selectedCategory
            val label = labelsByKind[kind].orEmpty().lowercase()
            val queryMatch = trimmedQuery.isEmpty() || label.contains(trimmedQuery) || kind.name.lowercase().contains(trimmedQuery)
            categoryMatch && queryMatch
        }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.m)
                    .padding(bottom = Spacing.l)
                    .testTag("plant_icon_picker_sheet"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.plant_icon_picker_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.action_close),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.s),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                    modifier = Modifier.weight(1f),
                ) {
                    PlantIcon(kind = effectiveKind, modifier = Modifier.size(PICKER_CELL_ICON_SIZE))
                    Text(
                        text =
                            if (explicitKind == null) {
                                stringResource(R.string.plant_icon_picker_auto_summary, labelsByKind[automaticIcon].orEmpty())
                            } else {
                                labelsByKind[explicitKind].orEmpty()
                            },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(
                    onClick = {
                        onSelect(null)
                        onDismiss()
                    },
                    enabled = explicitKind != null,
                    modifier = Modifier.heightIn(min = TouchTarget.minimum).testTag("plant_icon_picker_reset_auto"),
                ) {
                    Text(stringResource(R.string.plant_icon_picker_reset_auto))
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(stringResource(R.string.plant_icon_picker_search_hint)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("plant_icon_picker_search"),
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                contentPadding = PaddingValues(vertical = Spacing.s),
            ) {
                items(PlantIconCategory.entries, key = { it.name }) { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                        label = { Text(stringResource(plantIconCategoryLabelRes(category))) },
                        modifier = Modifier.testTag("plant_icon_category_${category.name}"),
                    )
                }
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                modifier = Modifier.fillMaxWidth().height(PICKER_GRID_HEIGHT),
            ) {
                items(filteredKinds, key = { it.name }) { kind ->
                    val isSelected = explicitKind == kind || (explicitKind == null && automaticIcon == kind)
                    val label = labelsByKind[kind].orEmpty()
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color =
                            if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                        border =
                            BorderStroke(
                                width = if (isSelected) PICKER_SELECTED_BORDER else PICKER_DEFAULT_BORDER,
                                color =
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                            ),
                        modifier =
                            Modifier
                                .heightIn(min = PICKER_TILE_MIN_HEIGHT)
                                .clickable {
                                    onSelect(kind.name)
                                    onDismiss()
                                }.testTag("plant_icon_option_${kind.name}"),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = Spacing.xs, vertical = Spacing.xs),
                        ) {
                            PlantIcon(kind = kind, modifier = Modifier.size(PICKER_CELL_ICON_SIZE))
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact selector row showing the current resolved [PlantIcon] and opening [PlantIconPickerSheet].
 */
@Composable
fun PlantIconPickerField(
    selectedIconKey: String?,
    automaticIcon: PlantIconKind,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
    inheritedLabel: Boolean = false,
    testTagPrefix: String = "plant_icon_field",
) {
    var showSheet by rememberSaveable { mutableStateOf(false) }
    val explicitKind = PlantIconResolver.fromKey(selectedIconKey)
    val displayKind = explicitKind ?: automaticIcon
    val autoName = stringResource(plantIconLabelRes(automaticIcon))
    val valueText =
        if (explicitKind != null) {
            stringResource(plantIconLabelRes(explicitKind))
        } else {
            val formatRes = if (inheritedLabel) R.string.plant_icon_field_inherit_format else R.string.plant_icon_field_auto_format
            stringResource(formatRes, autoName)
        }

    Surface(
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(PICKER_DEFAULT_BORDER, MaterialTheme.colorScheme.outlineVariant),
        color = MaterialTheme.colorScheme.surface,
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = TouchTarget.minimum)
                .clickable { showSheet = true }
                .testTag("${testTagPrefix}_trigger"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.m, vertical = Spacing.s),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            PlantIcon(kind = displayKind, modifier = Modifier.size(PICKER_CELL_ICON_SIZE))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.plant_icon_field_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(
                onClick = { showSheet = true },
                modifier = Modifier.heightIn(min = TouchTarget.minimum).testTag("${testTagPrefix}_change_button"),
            ) {
                Text(stringResource(R.string.plant_icon_field_change_action))
            }
        }
    }

    if (showSheet) {
        PlantIconPickerSheet(
            selectedIconKey = selectedIconKey,
            automaticIcon = automaticIcon,
            onSelect = onSelect,
            onDismiss = { showSheet = false },
        )
    }
}

