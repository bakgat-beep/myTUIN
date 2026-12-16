@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.mytuin.gardenplanner.ui.garden

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.ui.theme.Spacing

private val CONTROL_PANEL_ELEVATION = 3.dp
private val MIN_TOUCH_TARGET = 48.dp
private val CHIP_ICON_SIZE = 18.dp
private const val ROTATE_FINE_DEGREES = 15.0
private const val ROTATE_QUARTER_DEGREES = 90.0

/**
 * Action strip shown when a shape is selected (Step 9g + Move/Lock controls).
 *
 * For growing spaces/beds, [showGeometryEditToggle] requires the user to
 * explicitly toggle Edit geometry before vertex handles, drags, or Draw mode
 * become active. Move mode allows rigid drag and rotation without changing
 * the bed's geometry.
 */
@Composable
fun MapEditorControlPanel(
    mode: MapEditMode,
    isSaving: Boolean,
    canCloseRing: Boolean,
    callbacks: MapEditorCallbacks,
    modifier: Modifier = Modifier,
    showUndo: Boolean = true,
    showGeometryEditToggle: Boolean = false,
    editGeometryEnabled: Boolean = false,
) {
    Surface(
        modifier = modifier.testTag("map_editor_control_panel"),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = CONTROL_PANEL_ELEVATION,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = Spacing.m, vertical = Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            ModeToggle(
                currentMode = mode,
                enabled = !isSaving,
                showGeometryEditToggle = showGeometryEditToggle,
                editGeometryEnabled = editGeometryEnabled,
                onModeChange = callbacks.onModeChange,
                onToggleEditGeometry = callbacks.onToggleEditGeometry,
            )
            when (mode) {
                MapEditMode.SELECT ->
                    SelectActions(
                        isSaving = isSaving,
                        showUndo = showUndo,
                        showGeometryEditToggle = showGeometryEditToggle,
                        editGeometryEnabled = editGeometryEnabled,
                        onDelete = callbacks.onDelete,
                        onUndo = callbacks.onUndo,
                        onDone = callbacks.onDone,
                    )
                MapEditMode.MOVE ->
                    MoveActions(
                        isSaving = isSaving,
                        onRotateDegrees = callbacks.onRotateDegrees,
                        onDone = callbacks.onDone,
                    )
                MapEditMode.DRAW ->
                    DrawActions(
                        isSaving = isSaving,
                        canCloseRing = canCloseRing,
                        onCloseRing = callbacks.onCloseRing,
                        onClearVertices = callbacks.onClearVertices,
                        onCancelDraw = callbacks.onCancelDraw,
                    )
            }
        }
    }
}

data class MapEditorCallbacks(
    val onModeChange: (MapEditMode) -> Unit,
    val onDelete: () -> Unit,
    val onUndo: () -> Unit,
    val onCloseRing: () -> Unit,
    val onClearVertices: () -> Unit,
    val onCancelDraw: () -> Unit,
    val onToggleEditGeometry: (Boolean) -> Unit = {},
    val onRotateDegrees: (Double) -> Unit = {},
    val onDone: () -> Unit = {},
)

@Suppress("LongParameterList")
@Composable
private fun ModeToggle(
    currentMode: MapEditMode,
    enabled: Boolean,
    showGeometryEditToggle: Boolean,
    editGeometryEnabled: Boolean,
    onModeChange: (MapEditMode) -> Unit,
    onToggleEditGeometry: (Boolean) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        if (!showGeometryEditToggle) {
            FilterChip(
                selected = currentMode == MapEditMode.SELECT,
                onClick = { onModeChange(MapEditMode.SELECT) },
                label = { Text(stringResource(R.string.map_editor_mode_select)) },
                enabled = enabled,
                modifier = Modifier.testTag("map_editor_mode_select_chip"),
            )
        }
        FilterChip(
            selected = currentMode == MapEditMode.MOVE,
            onClick = {
                val next = if (currentMode == MapEditMode.MOVE) MapEditMode.SELECT else MapEditMode.MOVE
                onModeChange(next)
            },
            label = { Text(stringResource(R.string.map_editor_mode_move)) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.OpenWith,
                    contentDescription = null,
                    modifier = Modifier.size(CHIP_ICON_SIZE),
                )
            },
            enabled = enabled,
            modifier = Modifier.testTag("map_editor_mode_move_chip"),
        )
        if (showGeometryEditToggle) {
            FilterChip(
                selected = editGeometryEnabled,
                onClick = { onToggleEditGeometry(!editGeometryEnabled) },
                label = { Text(stringResource(R.string.map_editor_edit_geometry_toggle)) },
                leadingIcon = {
                    Icon(
                        imageVector = if (editGeometryEnabled) Icons.Filled.Edit else Icons.Filled.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(CHIP_ICON_SIZE),
                    )
                },
                enabled = enabled,
                modifier = Modifier.testTag("map_editor_edit_geometry_toggle"),
            )
        }
        if (!showGeometryEditToggle || editGeometryEnabled || currentMode == MapEditMode.DRAW) {
            FilterChip(
                selected = currentMode == MapEditMode.DRAW,
                onClick = { onModeChange(MapEditMode.DRAW) },
                label = { Text(stringResource(R.string.map_editor_mode_draw)) },
                enabled = enabled,
                modifier = Modifier.testTag("map_editor_mode_draw_chip"),
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun SelectActions(
    isSaving: Boolean,
    showUndo: Boolean,
    showGeometryEditToggle: Boolean,
    editGeometryEnabled: Boolean,
    onDelete: () -> Unit,
    onUndo: () -> Unit,
    onDone: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        if (showGeometryEditToggle && !editGeometryEnabled) {
            Text(
                text = stringResource(R.string.map_editor_geometry_locked_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("map_editor_geometry_locked_hint"),
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onDelete, enabled = !isSaving) {
                Text(stringResource(R.string.map_editor_delete_action))
            }
            if (showUndo) {
                TextButton(onClick = onUndo, enabled = !isSaving) {
                    Text(stringResource(R.string.map_editor_undo_action))
                }
            }
            if (showGeometryEditToggle && editGeometryEnabled) {
                TextButton(
                    onClick = onDone,
                    enabled = !isSaving,
                    modifier = Modifier.heightIn(min = MIN_TOUCH_TARGET).testTag("map_editor_done_button"),
                ) {
                    Text(stringResource(R.string.map_editor_done_action))
                }
            }
        }
    }
}

@Composable
private fun MoveActions(
    isSaving: Boolean,
    onRotateDegrees: (Double) -> Unit,
    onDone: () -> Unit,
) {
    val rotateLeft90Cd = stringResource(R.string.map_editor_rotate_left_90_cd)
    val rotateLeft15Cd = stringResource(R.string.map_editor_rotate_left_15_cd)
    val rotateRight15Cd = stringResource(R.string.map_editor_rotate_right_15_cd)
    val rotateRight90Cd = stringResource(R.string.map_editor_rotate_right_90_cd)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        RotateButton(
            label = stringResource(R.string.map_editor_rotate_left_90),
            description = rotateLeft90Cd,
            isLeft = true,
            enabled = !isSaving,
            testTag = "map_editor_rotate_left_90",
            onClick = { onRotateDegrees(ROTATE_QUARTER_DEGREES) },
        )
        RotateButton(
            label = stringResource(R.string.map_editor_rotate_left_15),
            description = rotateLeft15Cd,
            isLeft = true,
            enabled = !isSaving,
            testTag = "map_editor_rotate_left_15",
            onClick = { onRotateDegrees(ROTATE_FINE_DEGREES) },
        )
        RotateButton(
            label = stringResource(R.string.map_editor_rotate_right_15),
            description = rotateRight15Cd,
            isLeft = false,
            enabled = !isSaving,
            testTag = "map_editor_rotate_right_15",
            onClick = { onRotateDegrees(-ROTATE_FINE_DEGREES) },
        )
        RotateButton(
            label = stringResource(R.string.map_editor_rotate_right_90),
            description = rotateRight90Cd,
            isLeft = false,
            enabled = !isSaving,
            testTag = "map_editor_rotate_right_90",
            onClick = { onRotateDegrees(-ROTATE_QUARTER_DEGREES) },
        )
        TextButton(
            onClick = onDone,
            enabled = !isSaving,
            modifier = Modifier.heightIn(min = MIN_TOUCH_TARGET).testTag("map_editor_done_button"),
        ) {
            Text(stringResource(R.string.map_editor_done_action))
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun RotateButton(
    label: String,
    description: String,
    isLeft: Boolean,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = Spacing.s, vertical = Spacing.xs),
        modifier =
            Modifier
                .heightIn(min = MIN_TOUCH_TARGET)
                .semantics { contentDescription = description }
                .testTag(testTag),
    ) {
        Icon(
            imageVector =
                if (isLeft) Icons.AutoMirrored.Filled.RotateLeft else Icons.AutoMirrored.Filled.RotateRight,
            contentDescription = null,
            modifier = Modifier.size(CHIP_ICON_SIZE),
        )
        Text(
            text = label,
            modifier = Modifier.padding(start = Spacing.xs),
        )
    }
}

@Composable
private fun DrawActions(
    isSaving: Boolean,
    canCloseRing: Boolean,
    onCloseRing: () -> Unit,
    onClearVertices: () -> Unit,
    onCancelDraw: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(
            onClick = onCloseRing,
            enabled = !isSaving && canCloseRing,
        ) {
            Text(stringResource(R.string.map_editor_close_ring_action))
        }
        TextButton(
            onClick = onClearVertices,
            enabled = !isSaving,
        ) {
            Text(stringResource(R.string.map_editor_clear_vertices_action))
        }
        TextButton(onClick = onCancelDraw, enabled = !isSaving) {
            Text(stringResource(R.string.map_editor_cancel_draw_action))
        }
    }
}
