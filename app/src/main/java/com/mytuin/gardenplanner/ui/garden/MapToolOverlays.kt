package com.mytuin.gardenplanner.ui.garden

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Yard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ChipColors
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.validation.NumberInputParser
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.ui.components.PlantIcon
import com.mytuin.gardenplanner.ui.components.labels.areaTypeLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.util.Locale

private const val MIN_SPACE_DIMENSION_M = 0.2
private const val DEFAULT_SPACE_WIDTH_M = 2.0
private const val DEFAULT_SPACE_LENGTH_M = 1.0
private val BANNER_MAX_WIDTH = 520.dp
private val SPACE_CARD_MAX_WIDTH = 480.dp
private val PLANT_CARD_MAX_WIDTH = 420.dp
private val CHIP_ICON_SIZE = 18.dp
private val SMALL_ICON_SIZE = 16.dp
private val INLINE_SPACER_SMALL = 4.dp
private val INLINE_SPACER_MEDIUM = 6.dp
private val CARD_ELEVATION = 3.dp
private val BANNER_ELEVATION = 4.dp

@Composable
fun MapQuickToolsBar(
    unplacedCount: Int,
    onStartPlacePlant: () -> Unit,
    onStartPlaceNewSpace: () -> Unit,
    onOpenUnplacedSheet: () -> Unit,
    modifier: Modifier = Modifier,
    onStartPlaceNewArea: () -> Unit = {},
) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        QuickToolChip(
            label = stringResource(R.string.map_tool_add_plant),
            icon = Icons.Filled.Eco,
            testTag = "map_tool_add_plant",
            colors =
                AssistChipDefaults.assistChipColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    labelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    leadingIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            onClick = onStartPlacePlant,
        )
        QuickToolChip(
            label = stringResource(R.string.map_tool_new_bed),
            icon = Icons.Filled.AddLocationAlt,
            testTag = "map_tool_new_bed",
            colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.surface),
            onClick = onStartPlaceNewSpace,
        )
        QuickToolChip(
            label = stringResource(R.string.map_tool_new_area),
            icon = Icons.Filled.GridView,
            testTag = "map_tool_new_area",
            colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.surface),
            onClick = onStartPlaceNewArea,
        )
        if (unplacedCount > 0) {
            QuickToolChip(
                label = stringResource(R.string.map_tool_place_spaces_format, unplacedCount),
                icon = Icons.Filled.Yard,
                testTag = "map_tool_place_unplaced",
                colors =
                    AssistChipDefaults.assistChipColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        labelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        leadingIconContentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    ),
                onClick = onOpenUnplacedSheet,
            )
        }
    }
}

@Composable
private fun QuickToolChip(
    label: String,
    icon: ImageVector,
    testTag: String,
    colors: ChipColors,
    onClick: () -> Unit,
) {
    AssistChip(
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(CHIP_ICON_SIZE),
            )
        },
        colors = colors,
        modifier = Modifier.testTag(testTag),
    )
}

@Composable
fun EmptyGardenMapBanner(
    unplacedCount: Int,
    onTapToAddBed: () -> Unit,
    onAutoPlaceAll: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.widthIn(max = BANNER_MAX_WIDTH),
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        tonalElevation = BANNER_ELEVATION,
        shadowElevation = CARD_ELEVATION,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = Spacing.m, vertical = Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.map_empty_banner_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("map_empty_banner_dismiss"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.inbox_dismiss_action),
                        modifier = Modifier.size(SMALL_ICON_SIZE),
                    )
                }
            }
            Text(
                text = stringResource(R.string.map_empty_banner_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                Button(
                    onClick = onTapToAddBed,
                    modifier = Modifier.testTag("map_empty_banner_add_bed"),
                ) {
                    Text(stringResource(R.string.map_empty_banner_tap_to_add))
                }
                if (unplacedCount > 0) {
                    FilledTonalButton(
                        onClick = onAutoPlaceAll,
                        modifier = Modifier.testTag("map_empty_banner_auto_place"),
                    ) {
                        Text(stringResource(R.string.map_unplaced_auto_place_all))
                    }
                }
            }
        }
    }
}

@Composable
fun ToolModeInstructionBanner(
    toolMode: MapToolMode,
    hintMessage: String?,
    onCancel: () -> Unit,
    onPlaceAtCenter: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val promptText = toolModePromptText(toolMode) ?: return
    Surface(
        modifier = modifier.widthIn(max = BANNER_MAX_WIDTH),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = MaterialTheme.shapes.medium,
        tonalElevation = BANNER_ELEVATION,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = Spacing.m, vertical = Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Text(
                text = promptText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            if (hintMessage != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text(
                        text = hintMessage,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = Spacing.s, vertical = Spacing.xs),
                    )
                }
            }
            ToolModeBannerActions(onCancel = onCancel, onPlaceAtCenter = onPlaceAtCenter)
        }
    }
}

@Composable
private fun toolModePromptText(toolMode: MapToolMode): String? =
    when (toolMode) {
        MapToolMode.Browse -> null
        is MapToolMode.PlacePlant ->
            if (toolMode.targetSpaceName != null) {
                stringResource(R.string.map_mode_place_plant_in_space, toolMode.targetSpaceName)
            } else {
                stringResource(R.string.map_mode_place_plant_any_space)
            }
        is MapToolMode.PlaceSpace ->
            stringResource(R.string.map_mode_place_existing_space, toolMode.space.name)
        MapToolMode.PlaceNewSpace ->
            stringResource(R.string.map_mode_place_new_space)
        is MapToolMode.PlaceArea ->
            stringResource(R.string.map_mode_place_existing_area, toolMode.area.name)
        MapToolMode.PlaceNewArea ->
            stringResource(R.string.map_mode_place_new_area)
    }

@Composable
private fun ToolModeBannerActions(
    onCancel: () -> Unit,
    onPlaceAtCenter: (() -> Unit)?,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onPlaceAtCenter != null) {
            FilledTonalButton(
                onClick = onPlaceAtCenter,
                modifier = Modifier.testTag("map_mode_place_at_center_button"),
            ) {
                Text(stringResource(R.string.map_mode_place_at_center))
            }
        }
        TextButton(
            onClick = onCancel,
            modifier = Modifier.testTag("map_mode_cancel_button"),
        ) {
            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(SMALL_ICON_SIZE))
            Spacer(Modifier.size(INLINE_SPACER_SMALL))
            Text(stringResource(R.string.form_action_cancel))
        }
    }
}

@Suppress("LongParameterList")
@Composable
fun SelectedShapeContextCard(
    shape: MapShape,
    onAddPlantInSpace: (spaceId: String, spaceName: String) -> Unit,
    onViewGrowingSpaceDetail: (spaceId: String) -> Unit,
    onViewPlantInstanceDetail: (plantInstanceId: String) -> Unit,
    onDeletePlant: (MapShape) -> Unit,
    modifier: Modifier = Modifier,
    onUndoPlant: (MapShape) -> Unit = {},
    canUndoPlant: Boolean = false,
    onViewSpatialObjectDetail: (spatialObjectId: String) -> Unit = {},
    onViewAreaDetail: (areaId: String) -> Unit = {},
    isAreaFiltered: Boolean = false,
    onToggleAreaFilter: (areaId: String) -> Unit = {},
) {
    when (val kind = shape.kind) {
        is MapShapeKind.GrowingSpace ->
            SelectedSpaceCard(
                shapeId = shape.id,
                kind = kind,
                onAddPlantInSpace = onAddPlantInSpace,
                onViewGrowingSpaceDetail = onViewGrowingSpaceDetail,
                modifier = modifier,
            )
        is MapShapeKind.Plant ->
            SelectedPlantCard(
                shape = shape,
                kind = kind,
                onViewPlantInstanceDetail = onViewPlantInstanceDetail,
                onDeletePlant = onDeletePlant,
                onUndoPlant = onUndoPlant,
                canUndoPlant = canUndoPlant,
                modifier = modifier,
            )
        is MapShapeKind.SpatialObject ->
            SelectedSpatialObjectCard(
                shapeId = shape.id,
                kind = kind,
                onViewDetail = onViewSpatialObjectDetail,
                modifier = modifier,
            )
        is MapShapeKind.Area ->
            SelectedAreaCard(
                shapeId = shape.id,
                kind = kind,
                isFiltered = isAreaFiltered,
                onToggleFilter = onToggleAreaFilter,
                onViewAreaDetail = onViewAreaDetail,
                modifier = modifier,
            )
    }
}

@Composable
private fun SelectedSpaceCard(
    shapeId: String,
    kind: MapShapeKind.GrowingSpace,
    onAddPlantInSpace: (spaceId: String, spaceName: String) -> Unit,
    onViewGrowingSpaceDetail: (spaceId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.widthIn(max = SPACE_CARD_MAX_WIDTH),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = CARD_ELEVATION),
    ) {
        Column(
            modifier = Modifier.padding(Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Text(
                text = kind.name.ifBlank { stringResource(spaceTypeLabelRes(kind.type)) },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val typeLabel = stringResource(spaceTypeLabelRes(kind.type))
            val subtitle =
                if (kind.plantNames.isNotEmpty()) {
                    "$typeLabel · ${kind.plantNames.joinToString(", ")}"
                } else {
                    typeLabel
                }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = { onAddPlantInSpace(shapeId, kind.name) },
                    modifier = Modifier.testTag("map_selected_space_add_plant"),
                ) {
                    Icon(Icons.Filled.Eco, contentDescription = null, modifier = Modifier.size(CHIP_ICON_SIZE))
                    Spacer(Modifier.size(INLINE_SPACER_MEDIUM))
                    Text(stringResource(R.string.map_selected_add_plant_here))
                }
                OutlinedButton(
                    onClick = { onViewGrowingSpaceDetail(shapeId) },
                    modifier = Modifier.testTag("map_selected_space_details"),
                ) {
                    Text(stringResource(R.string.map_selected_details_action))
                }
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun SelectedPlantCard(
    shape: MapShape,
    kind: MapShapeKind.Plant,
    onViewPlantInstanceDetail: (plantInstanceId: String) -> Unit,
    onDeletePlant: (MapShape) -> Unit,
    onUndoPlant: (MapShape) -> Unit,
    canUndoPlant: Boolean,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.widthIn(max = PLANT_CARD_MAX_WIDTH),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = CARD_ELEVATION),
    ) {
        Column(
            modifier = Modifier.padding(Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                PlantIcon(
                    kind = kind.iconKind(),
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = kind.plantName.ifBlank { stringResource(R.string.map_shape_kind_plant) },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = stringResource(R.string.map_selected_plant_drag_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Button(
                    onClick = { onViewPlantInstanceDetail(shape.id) },
                    modifier = Modifier.testTag("map_selected_plant_details"),
                ) {
                    Text(stringResource(R.string.map_selected_details_action))
                }
                TextButton(
                    onClick = { onUndoPlant(shape) },
                    enabled = canUndoPlant,
                    modifier = Modifier.testTag("map_selected_plant_undo"),
                ) {
                    Text(stringResource(R.string.map_editor_undo_action))
                }
                TextButton(
                    onClick = { onDeletePlant(shape) },
                    modifier = Modifier.testTag("map_selected_plant_delete"),
                ) {
                    Text(stringResource(R.string.map_editor_delete_action))
                }
            }
        }
    }
}

@Composable
private fun SelectedSpatialObjectCard(
    shapeId: String,
    kind: MapShapeKind.SpatialObject,
    onViewDetail: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val typeLabel = stringResource(infrastructureTypeLabelRes(kind.type))
    val title = kind.name.ifBlank { typeLabel }
    Card(
        modifier = modifier.widthIn(max = PLANT_CARD_MAX_WIDTH),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = CARD_ELEVATION),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.m, vertical = Spacing.s),
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (kind.name.isNotBlank()) {
                    Text(
                        text = typeLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            OutlinedButton(
                onClick = { onViewDetail(shapeId) },
                modifier = Modifier.testTag("map_selected_spatial_details"),
            ) {
                Text(stringResource(R.string.map_selected_details_action))
            }
        }
    }
}

@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnplacedSpacesSheet(
    unplacedSpaces: List<GrowingSpace>,
    onDismiss: () -> Unit,
    onSelectSpaceToPlace: (GrowingSpace) -> Unit,
    onAutoPlaceAll: () -> Unit,
    unplacedAreas: List<Area> = emptyList(),
    onSelectAreaToPlace: (Area) -> Unit = {},
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.screenMargin)
                    .padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            Text(
                text = stringResource(R.string.map_unplaced_sheet_title),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = stringResource(R.string.map_unplaced_sheet_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (unplacedSpaces.isNotEmpty()) {
                Button(
                    onClick = {
                        onAutoPlaceAll()
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth().testTag("map_unplaced_auto_place_all_button"),
                ) {
                    Text(stringResource(R.string.map_unplaced_auto_place_all))
                }
                unplacedSpaces.forEach { space ->
                    UnplacedSpaceCard(
                        space = space,
                        onPlace = {
                            onSelectSpaceToPlace(space)
                            onDismiss()
                        },
                    )
                }
            }
            if (unplacedAreas.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.map_unplaced_areas_header),
                    style = MaterialTheme.typography.titleMedium,
                )
                unplacedAreas.forEach { area ->
                    UnplacedAreaCard(
                        area = area,
                        onPlace = {
                            onSelectAreaToPlace(area)
                            onDismiss()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun UnplacedSpaceCard(
    space: GrowingSpace,
    onPlace: () -> Unit,
) {
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onPlace)
                .testTag("map_unplaced_space_${space.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(Spacing.m),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = space.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(spaceTypeLabelRes(space.spaceType)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = stringResource(R.string.map_unplaced_place_action),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = Spacing.s),
            )
        }
    }
}

@Composable
fun QuickCreateSpaceOnMapDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, type: GrowingSpaceType, widthMetres: Double, lengthMetres: Double) -> Unit,
    unitSystem: UnitSystem = UnitSystem.DEFAULT,
) {
    val defaultWidth = formatQuickDim(UnitConverter.lengthToDisplay(DEFAULT_SPACE_WIDTH_M, unitSystem))
    val defaultLength = formatQuickDim(UnitConverter.lengthToDisplay(DEFAULT_SPACE_LENGTH_M, unitSystem))
    var name by rememberSaveable { mutableStateOf("") }
    var nameTouched by rememberSaveable { mutableStateOf(false) }
    var selectedType by rememberSaveable { mutableStateOf(GrowingSpaceType.RAISED_BED) }
    var widthText by rememberSaveable(unitSystem) { mutableStateOf(defaultWidth) }
    var lengthText by rememberSaveable(unitSystem) { mutableStateOf(defaultLength) }
    val parsedWidthM = parseValidSpaceDimensionMetres(widthText, unitSystem)
    val parsedLengthM = parseValidSpaceDimensionMetres(lengthText, unitSystem)
    val hasDimError = parsedWidthM == null || parsedLengthM == null
    val showNameError = nameTouched && name.isBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.map_quick_create_space_title)) },
        text = {
            QuickCreateSpaceFormContent(
                name = name,
                showNameError = showNameError,
                selectedType = selectedType,
                unitSystem = unitSystem,
                widthText = widthText,
                lengthText = lengthText,
                widthError = parsedWidthM == null,
                lengthError = parsedLengthM == null,
                showDimError = hasDimError,
                onNameChange = {
                    nameTouched = true
                    name = it
                },
                onTypeChange = { selectedType = it },
                onWidthChange = { widthText = it },
                onLengthChange = { lengthText = it },
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    nameTouched = true
                    if (parsedWidthM != null && parsedLengthM != null && name.isNotBlank()) {
                        onConfirm(name.trim(), selectedType, parsedWidthM, parsedLengthM)
                    }
                },
                enabled = name.isNotBlank() && !hasDimError,
                modifier = Modifier.testTag("map_quick_create_space_save"),
            ) {
                Text(stringResource(R.string.form_action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.form_action_cancel))
            }
        },
    )
}

@Suppress("LongParameterList")
@Composable
private fun QuickCreateSpaceFormContent(
    name: String,
    showNameError: Boolean,
    selectedType: GrowingSpaceType,
    unitSystem: UnitSystem,
    widthText: String,
    lengthText: String,
    widthError: Boolean,
    lengthError: Boolean,
    showDimError: Boolean,
    onNameChange: (String) -> Unit,
    onTypeChange: (GrowingSpaceType) -> Unit,
    onWidthChange: (String) -> Unit,
    onLengthChange: (String) -> Unit,
) {
    val unitLabel = UnitConverter.lengthUnitLabel(unitSystem)
    val minDisplay = formatQuickDim(UnitConverter.lengthToDisplay(MIN_SPACE_DIMENSION_M, unitSystem))
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Text(
            text = stringResource(R.string.map_quick_create_tap_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        QuickCreateSpaceNameField(
            name = name,
            showNameError = showNameError,
            onNameChange = onNameChange,
        )
        SpaceTypeSelectorBox(
            selectedType = selectedType,
            onSelectType = onTypeChange,
        )
        QuickSizePresetChips(
            unitSystem = unitSystem,
            onSelectPreset = { w, l ->
                onWidthChange(w)
                onLengthChange(l)
            },
        )
        SpaceDimensionsFields(
            unitLabel = unitLabel,
            widthText = widthText,
            widthError = widthError,
            onWidthChange = onWidthChange,
            lengthText = lengthText,
            lengthError = lengthError,
            onLengthChange = onLengthChange,
        )
        if (showDimError) {
            Text(
                text = stringResource(R.string.map_quick_create_dim_error_unit, minDisplay, unitLabel),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("map_quick_create_dim_error"),
            )
        }
    }
}

@Composable
private fun QuickCreateSpaceNameField(
    name: String,
    showNameError: Boolean,
    onNameChange: (String) -> Unit,
) {
    val supportingTextRes =
        if (showNameError) R.string.map_quick_create_name_error_blank else R.string.map_quick_create_name_required_hint
    OutlinedTextField(
        value = name,
        onValueChange = onNameChange,
        label = { Text(stringResource(R.string.form_growing_space_name_label)) },
        placeholder = { Text(stringResource(R.string.map_quick_create_name_hint)) },
        isError = showNameError,
        supportingText = { Text(text = stringResource(supportingTextRes)) },
        singleLine = true,
        keyboardOptions =
            KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next,
            ),
        modifier = Modifier.fillMaxWidth().testTag("map_quick_create_space_name"),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpaceTypeSelectorBox(
    selectedType: GrowingSpaceType,
    onSelectType: (GrowingSpaceType) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = stringResource(spaceTypeLabelRes(selectedType)),
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.form_growing_space_type_label)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier =
                Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth(),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            GrowingSpaceType.entries.forEach { type ->
                DropdownMenuItem(
                    text = { Text(stringResource(spaceTypeLabelRes(type))) },
                    onClick = {
                        onSelectType(type)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun QuickSizePresetChips(
    unitSystem: UnitSystem,
    onSelectPreset: (width: String, length: String) -> Unit,
) {
    val unitLabel = UnitConverter.lengthUnitLabel(unitSystem)
    val presets =
        when (unitSystem) {
            UnitSystem.METRIC ->
                listOf(
                    Triple("1", "2", "1.0" to "2.0"),
                    Triple("1.2", "2.4", "1.2" to "2.4"),
                    Triple("1", "1", "1.0" to "1.0"),
                )
            UnitSystem.IMPERIAL ->
                listOf(
                    Triple("3", "6", "3.0" to "6.0"),
                    Triple("4", "8", "4.0" to "8.0"),
                    Triple("4", "4", "4.0" to "4.0"),
                )
        }
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        presets.forEach { (wLabel, lLabel, dims) ->
            AssistChip(
                onClick = { onSelectPreset(dims.first, dims.second) },
                label = { Text(stringResource(R.string.map_quick_size_preset_format, wLabel, lLabel, unitLabel)) },
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun SpaceDimensionsFields(
    unitLabel: String,
    widthText: String,
    widthError: Boolean,
    onWidthChange: (String) -> Unit,
    lengthText: String,
    lengthError: Boolean,
    onLengthChange: (String) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        OutlinedTextField(
            value = widthText,
            onValueChange = onWidthChange,
            label = { Text(stringResource(R.string.map_quick_create_space_width_unit_label, unitLabel)) },
            isError = widthError,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
            modifier = Modifier.weight(1f).testTag("map_quick_create_space_width"),
        )
        OutlinedTextField(
            value = lengthText,
            onValueChange = onLengthChange,
            label = { Text(stringResource(R.string.map_quick_create_space_length_unit_label, unitLabel)) },
            isError = lengthError,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            modifier = Modifier.weight(1f).testTag("map_quick_create_space_length"),
        )
    }
}

private fun parseValidSpaceDimensionMetres(
    raw: String,
    unitSystem: UnitSystem,
): Double? =
    NumberInputParser
        .parseFiniteDouble(raw)
        ?.let { UnitConverter.lengthToMetres(it, unitSystem) }
        ?.takeIf { it > MIN_SPACE_DIMENSION_M }

private fun formatQuickDim(value: Double): String = String.format(Locale.US, "%.1f", value).removeSuffix(".0")

@Composable
fun OverlapShapePickerDialog(
    candidates: List<MapShape>,
    onSelectShape: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.map_overlap_picker_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    text = stringResource(R.string.map_overlap_picker_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                candidates.forEach { shape ->
                    OverlapShapeChoiceRow(
                        shape = shape,
                        onSelect = { onSelectShape(shape.id) },
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("map_overlap_cancel_button")) {
                Text(stringResource(R.string.form_action_cancel))
            }
        },
    )
}

@Composable
private fun OverlapShapeChoiceRow(
    shape: MapShape,
    onSelect: () -> Unit,
) {
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onSelect)
                .testTag("map_overlap_choice_${shape.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.m, vertical = Spacing.s),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OverlapShapeLeadingIcon(shape.kind)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = resolveShapeTitle(shape.kind),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = resolveShapeKindSubtitle(shape.kind),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun OverlapShapeLeadingIcon(kind: MapShapeKind) {
    when (kind) {
        is MapShapeKind.Plant -> PlantIcon(kind = kind.iconKind(), modifier = Modifier.size(20.dp))
        is MapShapeKind.GrowingSpace ->
            Icon(Icons.Filled.Yard, contentDescription = null, modifier = Modifier.size(20.dp))
        is MapShapeKind.SpatialObject, is MapShapeKind.Area ->
            Icon(Icons.Filled.AddLocationAlt, contentDescription = null, modifier = Modifier.size(20.dp))
    }
}

data class GrowingSpaceCandidateOption(
    val id: String,
    val name: String,
    val spaceType: GrowingSpaceType,
)

@Composable
fun GrowingSpaceChoicePickerDialog(
    candidates: List<GrowingSpaceCandidateOption>,
    onSelectSpace: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.map_plant_space_picker_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    text = stringResource(R.string.map_plant_space_picker_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                candidates.forEach { option ->
                    GrowingSpaceCandidateRow(
                        option = option,
                        onSelect = { onSelectSpace(option.id) },
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("plant_space_choice_cancel")) {
                Text(stringResource(R.string.form_action_cancel))
            }
        },
    )
}

@Composable
private fun GrowingSpaceCandidateRow(
    option: GrowingSpaceCandidateOption,
    onSelect: () -> Unit,
) {
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onSelect)
                .testTag("plant_space_choice_${option.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.m, vertical = Spacing.s),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Yard, contentDescription = null, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = option.name.ifBlank { stringResource(spaceTypeLabelRes(option.spaceType)) },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(spaceTypeLabelRes(option.spaceType)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun ArchiveMapShapeConfirmDialog(
    shape: MapShape,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    linkedPlantCount: Int = 0,
    linkedSpaceCount: Int = 0,
) {
    val label = resolveShapeTitle(shape.kind)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.map_archive_confirm_title, label)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(stringResource(R.string.map_archive_confirm_message))
                if (linkedSpaceCount > 0) {
                    Text(
                        text = pluralStringResource(R.plurals.map_archive_linked_spaces_warning, linkedSpaceCount, linkedSpaceCount),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (linkedPlantCount > 0) {
                    Text(
                        text = pluralStringResource(R.plurals.map_archive_linked_plants_warning, linkedPlantCount, linkedPlantCount),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.testTag("map_archive_confirm_button"),
            ) {
                Text(stringResource(R.string.map_archive_confirm_action))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("map_archive_cancel_button"),
            ) {
                Text(stringResource(R.string.form_action_cancel))
            }
        },
    )
}

private const val HEX_RADIX = 16
private const val OPAQUE_ALPHA_MASK = 0xFF000000L

@Composable
fun MapThematicLegendCard(
    overlay: MapThematicOverlay,
    items: List<MapOverlayLegendItem>,
    onClearOverlay: () -> Unit,
    modifier: Modifier = Modifier,
    selectedSuitabilityPlantName: String? = null,
) {
    if (overlay == MapThematicOverlay.NONE || items.isEmpty()) return
    val headerTitle =
        if (overlay == MapThematicOverlay.SUITABILITY && selectedSuitabilityPlantName != null) {
            stringResource(R.string.map_overlay_suitability_chip_format, selectedSuitabilityPlantName)
        } else {
            stringResource(R.string.map_overlay_chip_format, stringResource(overlayLabelRes(overlay)))
        }
    Surface(
        modifier = modifier.widthIn(max = BANNER_MAX_WIDTH).testTag("map_thematic_legend_card"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        tonalElevation = CARD_ELEVATION,
        shadowElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = Spacing.s, vertical = Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = headerTitle,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                IconButton(
                    onClick = onClearOverlay,
                    modifier = Modifier.testTag("map_thematic_legend_close"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.map_overlay_clear_cd),
                        modifier = Modifier.size(SMALL_ICON_SIZE),
                    )
                }
            }
            MapThematicLegendItemsRow(items = items)
        }
    }
}

@Composable
private fun MapThematicLegendItemsRow(items: List<MapOverlayLegendItem>) {
    val fallbackSwatchColor = MaterialTheme.colorScheme.outline
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { item ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(INLINE_SPACER_SMALL),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier.size(10.dp),
                    shape = MaterialTheme.shapes.extraSmall,
                    color = parseHexColorSafe(item.swatchHex, fallbackSwatchColor),
                ) {}
                Text(
                    text = stringResource(item.labelRes),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun parseHexColorSafe(
    hex: String,
    fallbackColor: androidx.compose.ui.graphics.Color,
): androidx.compose.ui.graphics.Color {
    val cleaned = hex.removePrefix("#")
    val rgb = cleaned.toLongOrNull(HEX_RADIX) ?: return fallbackColor
    return androidx.compose.ui.graphics
        .Color((OPAQUE_ALPHA_MASK or rgb).toInt())
}

@Composable
fun MapActiveFiltersStrip(
    filterState: MapFilterState,
    callbacks: MapLayersCallbacks,
    modifier: Modifier = Modifier,
    areas: List<Area> = emptyList(),
    filterOptions: MapFilterOptions = MapFilterOptions(),
    suitabilityPlantOptions: List<MapFilterOption> = emptyList(),
) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()).testTag("map_active_filters_strip"),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ActiveAreaAndOverlayFilterChips(
            filterState = filterState,
            areas = areas,
            suitabilityPlantOptions = suitabilityPlantOptions,
            callbacks = callbacks,
        )
        ActivePlantContentFilterChips(filterState = filterState, options = filterOptions, callbacks = callbacks)
        ActiveLayerFilterChips(filterState = filterState, callbacks = callbacks)
        ActivePlantLifecycleFilterChips(filterState = filterState, callbacks = callbacks)
        ActiveSubtypeFilterChips(filterState = filterState, callbacks = callbacks)
        AssistChip(
            onClick = callbacks.onReset,
            label = { Text(stringResource(R.string.map_filter_reset_chip)) },
            colors =
                AssistChipDefaults.assistChipColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    labelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
            modifier = Modifier.testTag("map_active_filter_reset"),
        )
    }
}

@Composable
private fun ActiveAreaAndOverlayFilterChips(
    filterState: MapFilterState,
    areas: List<Area>,
    suitabilityPlantOptions: List<MapFilterOption>,
    callbacks: MapLayersCallbacks,
) {
    if (filterState.selectedAreaId != null) {
        val areaName = areas.firstOrNull { it.id == filterState.selectedAreaId }?.name ?: stringResource(R.string.map_shape_kind_area)
        AssistChip(
            onClick = { callbacks.onSelectAreaFilter(null) },
            label = { Text(stringResource(R.string.map_filter_area_chip_format, areaName)) },
            trailingIcon = { Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(SMALL_ICON_SIZE)) },
            colors =
                AssistChipDefaults.assistChipColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    labelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
            modifier = Modifier.testTag("map_active_filter_area"),
        )
    }
    if (filterState.activeOverlay != MapThematicOverlay.NONE) {
        val selectedSuitabilityName =
            filterState.selectedSuitabilityPlantId?.let { id ->
                suitabilityPlantOptions.firstOrNull { it.id == id }?.label
            }
        val overlayChipLabel =
            if (filterState.activeOverlay == MapThematicOverlay.SUITABILITY && selectedSuitabilityName != null) {
                stringResource(R.string.map_overlay_suitability_chip_format, selectedSuitabilityName)
            } else {
                stringResource(R.string.map_overlay_chip_format, stringResource(overlayLabelRes(filterState.activeOverlay)))
            }
        AssistChip(
            onClick = { callbacks.onSelectOverlay(MapThematicOverlay.NONE) },
            label = { Text(overlayChipLabel) },
            trailingIcon = { Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(SMALL_ICON_SIZE)) },
            colors =
                AssistChipDefaults.assistChipColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    labelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            modifier = Modifier.testTag("map_active_overlay_chip"),
        )
    }
}

@Composable
private fun ActivePlantContentFilterChips(
    filterState: MapFilterState,
    options: MapFilterOptions,
    callbacks: MapLayersCallbacks,
) {
    filterState.selectedPlantId?.let { id ->
        val label = options.plants.firstOrNull { it.id == id }?.label ?: id
        ActiveRemovableChip(
            text = stringResource(R.string.map_filter_plant_chip_format, label),
            testTag = "map_active_filter_plant_id",
            onClick = { callbacks.onSelectPlantFilter(null) },
        )
    }
    filterState.selectedPlantFamily?.let { family ->
        ActiveRemovableChip(
            text = stringResource(R.string.map_filter_family_chip_format, family),
            testTag = "map_active_filter_family",
            onClick = { callbacks.onSelectPlantFamilyFilter(null) },
        )
    }
    filterState.selectedCultivarId?.let { id ->
        val label = options.cultivars.firstOrNull { it.id == id }?.label ?: id
        ActiveRemovableChip(
            text = stringResource(R.string.map_filter_cultivar_chip_format, label),
            testTag = "map_active_filter_cultivar",
            onClick = { callbacks.onSelectCultivarFilter(null) },
        )
    }
    if (filterState.seasonFilter != MapSeasonFilter.ANY) {
        ActiveRemovableChip(
            text = stringResource(seasonFilterLabelRes(filterState.seasonFilter)),
            testTag = "map_active_filter_season",
            onClick = { callbacks.onSelectSeasonFilter(MapSeasonFilter.ANY) },
        )
    }
}

@Composable
private fun ActiveRemovableChip(
    text: String,
    testTag: String,
    onClick: () -> Unit,
) {
    AssistChip(
        onClick = onClick,
        label = { Text(text) },
        trailingIcon = { Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(SMALL_ICON_SIZE)) },
        colors =
            AssistChipDefaults.assistChipColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                labelColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
        modifier = Modifier.testTag(testTag),
    )
}

@Composable
private fun ActiveSubtypeFilterChips(
    filterState: MapFilterState,
    callbacks: MapLayersCallbacks,
) {
    filterState.hiddenGrowingSpaceTypes.forEach { type ->
        AssistChip(
            onClick = { callbacks.onToggleGrowingSpaceType(type) },
            label = { Text(stringResource(spaceTypeLabelRes(type))) },
            trailingIcon = { Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(SMALL_ICON_SIZE)) },
            colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.testTag("map_active_filter_space_${type.id}"),
        )
    }
    filterState.hiddenInfrastructureTypes.forEach { type ->
        AssistChip(
            onClick = { callbacks.onToggleInfrastructureType(type) },
            label = { Text(stringResource(infrastructureTypeLabelRes(type))) },
            trailingIcon = { Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(SMALL_ICON_SIZE)) },
            colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.testTag("map_active_filter_object_${type.id}"),
        )
    }
}

@Composable
private fun ActiveLayerFilterChips(
    filterState: MapFilterState,
    callbacks: MapLayersCallbacks,
) {
    val toggledLayers =
        listOfNotNull(
            if (!filterState.showAreas) {
                Triple("areas", R.string.map_filter_hidden_areas) { callbacks.onShowAreasChange(true) }
            } else {
                null
            },
            if (!filterState.showGrowingSpaces) {
                Triple("spaces", R.string.map_filter_hidden_spaces) { callbacks.onShowGrowingSpacesChange(true) }
            } else {
                null
            },
            if (!filterState.showSpatialObjects) {
                Triple("objects", R.string.map_filter_hidden_objects) { callbacks.onShowSpatialObjectsChange(true) }
            } else {
                null
            },
            if (!filterState.showPlants) {
                Triple("plants", R.string.map_filter_hidden_plants) { callbacks.onShowPlantsChange(true) }
            } else {
                null
            },
        )
    toggledLayers.forEach { (key, labelRes, restore) ->
        AssistChip(
            onClick = restore,
            label = { Text(stringResource(labelRes)) },
            trailingIcon = { Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(SMALL_ICON_SIZE)) },
            colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.testTag("map_active_filter_layer_$key"),
        )
    }
}

@Composable
private fun ActivePlantLifecycleFilterChips(
    filterState: MapFilterState,
    callbacks: MapLayersCallbacks,
) {
    val chips =
        listOfNotNull(
            if (!filterState.showPlannedPlants) {
                Triple("planned", R.string.map_filter_hidden_planned) { callbacks.onShowPlannedPlantsChange(true) }
            } else {
                null
            },
            if (!filterState.showActivePlants) {
                Triple("active", R.string.map_filter_hidden_active) { callbacks.onShowActivePlantsChange(true) }
            } else {
                null
            },
            if (filterState.showHistoricalPlants) {
                Triple("historical", R.string.map_filter_shown_historical) { callbacks.onShowHistoricalPlantsChange(false) }
            } else {
                null
            },
        )
    chips.forEach { (key, labelRes, restore) ->
        AssistChip(
            onClick = restore,
            label = { Text(stringResource(labelRes)) },
            trailingIcon = { Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(SMALL_ICON_SIZE)) },
            colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.testTag("map_active_filter_plant_$key"),
        )
    }
}

@Composable
private fun resolveShapeTitle(kind: MapShapeKind): String =
    when (kind) {
        is MapShapeKind.GrowingSpace -> kind.name.ifBlank { stringResource(spaceTypeLabelRes(kind.type)) }
        is MapShapeKind.SpatialObject -> kind.name.ifBlank { stringResource(infrastructureTypeLabelRes(kind.type)) }
        is MapShapeKind.Plant -> kind.plantName.ifBlank { stringResource(R.string.map_shape_kind_plant) }
        is MapShapeKind.Area -> kind.name.ifBlank { stringResource(areaTypeLabelRes(kind.areaType)) }
    }

@Composable
private fun resolveShapeKindSubtitle(kind: MapShapeKind): String =
    when (kind) {
        is MapShapeKind.GrowingSpace -> stringResource(spaceTypeLabelRes(kind.type))
        is MapShapeKind.SpatialObject -> stringResource(infrastructureTypeLabelRes(kind.type))
        is MapShapeKind.Plant -> stringResource(R.string.map_shape_kind_plant)
        is MapShapeKind.Area -> stringResource(areaTypeLabelRes(kind.areaType))
    }
