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
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.SquareFoot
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
import java.util.Locale

private val CONTROL_PANEL_ELEVATION = 3.dp
private val MIN_TOUCH_TARGET = 48.dp
private val CHIP_ICON_SIZE = 18.dp
private const val ROTATE_FINE_DEGREES = 15.0
private const val ROTATE_QUARTER_DEGREES = 90.0

/**
 * Action strip shown when a shape is selected (Step 9g + Move/Lock + geospatial Draw controls).
 */
@Suppress("LongParameterList")
@Composable
fun MapEditorControlPanel(
    mode: MapEditMode,
    isSaving: Boolean,
    canCloseRing: Boolean,
    callbacks: MapEditorCallbacks,
    modifier: Modifier = Modifier,
    showUndo: Boolean = true,
    canUndo: Boolean = true,
    showGeometryEditToggle: Boolean = false,
    editGeometryEnabled: Boolean = false,
    drawMetrics: MapDrawMetrics? = null,
    orthoSnapEnabled: Boolean = false,
    isDroppingGpsCorner: Boolean = false,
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
                        canUndo = canUndo,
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
                        drawMetrics = drawMetrics,
                        orthoSnapEnabled = orthoSnapEnabled,
                        isDroppingGpsCorner = isDroppingGpsCorner,
                        onToggleOrthoSnap = callbacks.onToggleOrthoSnap,
                        onDropGpsCorner = callbacks.onDropGpsCorner,
                        onUndoVertex = callbacks.onUndoVertex,
                        onCloseRing = callbacks.onCloseRing,
                        onClearVertices = callbacks.onClearVertices,
                        onCancelDraw = callbacks.onCancelDraw,
                    )
            }
        }
    }
}

data class MapDrawMetrics(
    val vertexCount: Int,
    val areaSquareMetres: Double?,
    val lastEdgeLengthMetres: Double?,
    val centerWgs84Label: String?,
    val isInvalidClosedShape: Boolean,
)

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
    val onToggleOrthoSnap: (Boolean) -> Unit = {},
    val onDropGpsCorner: () -> Unit = {},
    val onUndoVertex: () -> Unit = {},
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
    canUndo: Boolean,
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
            TextButton(
                onClick = onDelete,
                enabled = !isSaving,
                modifier = Modifier.heightIn(min = MIN_TOUCH_TARGET).testTag("map_editor_delete_button"),
            ) {
                Text(stringResource(R.string.map_editor_delete_action))
            }
            if (showUndo) {
                TextButton(
                    onClick = onUndo,
                    enabled = !isSaving && canUndo,
                    modifier = Modifier.testTag("map_editor_undo_button"),
                ) {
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

@Suppress("LongParameterList")
@Composable
private fun DrawActions(
    isSaving: Boolean,
    canCloseRing: Boolean,
    drawMetrics: MapDrawMetrics?,
    orthoSnapEnabled: Boolean,
    isDroppingGpsCorner: Boolean,
    onToggleOrthoSnap: (Boolean) -> Unit,
    onDropGpsCorner: () -> Unit,
    onUndoVertex: () -> Unit,
    onCloseRing: () -> Unit,
    onClearVertices: () -> Unit,
    onCancelDraw: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        if (drawMetrics != null && drawMetrics.vertexCount > 0) {
            val parts =
                buildList {
                    add(stringResource(R.string.map_draw_corners_format, drawMetrics.vertexCount))
                    drawMetrics.lastEdgeLengthMetres?.let {
                        add(String.format(Locale.getDefault(), "%.1f m", it))
                    }
                    drawMetrics.areaSquareMetres?.let {
                        add(String.format(Locale.getDefault(), "%.1f m²", it))
                    }
                }
            Text(
                text = parts.joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color =
                    if (drawMetrics.isInvalidClosedShape) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                modifier = Modifier.testTag("map_draw_metrics_label"),
            )
            drawMetrics.centerWgs84Label?.let { wgs ->
                Text(
                    text = wgs,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("map_draw_wgs84_label"),
                )
            }
            if (drawMetrics.isInvalidClosedShape) {
                Text(
                    text = stringResource(R.string.map_draw_invalid_polygon_warning),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            FilterChip(
                selected = orthoSnapEnabled,
                onClick = { onToggleOrthoSnap(!orthoSnapEnabled) },
                label = { Text(stringResource(R.string.map_draw_ortho_snap)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.SquareFoot,
                        contentDescription = null,
                        modifier = Modifier.size(CHIP_ICON_SIZE),
                    )
                },
                enabled = !isSaving,
                modifier = Modifier.testTag("map_draw_ortho_snap_chip"),
            )
            FilterChip(
                selected = false,
                onClick = onDropGpsCorner,
                label = {
                    Text(
                        stringResource(
                            if (isDroppingGpsCorner) R.string.map_draw_gps_corner_loading else R.string.map_draw_gps_corner_action,
                        ),
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.MyLocation,
                        contentDescription = null,
                        modifier = Modifier.size(CHIP_ICON_SIZE),
                    )
                },
                enabled = !isSaving && !isDroppingGpsCorner,
                modifier = Modifier.testTag("map_draw_gps_corner_chip"),
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            TextButton(
                onClick = onCloseRing,
                enabled = !isSaving && canCloseRing,
                modifier = Modifier.heightIn(min = MIN_TOUCH_TARGET).testTag("map_editor_close_ring_button"),
            ) {
                Text(stringResource(R.string.map_editor_close_ring_action))
            }
            TextButton(
                onClick = onUndoVertex,
                enabled = !isSaving && (drawMetrics?.vertexCount ?: 0) > 0,
                modifier = Modifier.heightIn(min = MIN_TOUCH_TARGET).testTag("map_draw_undo_vertex_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = null,
                    modifier = Modifier.size(CHIP_ICON_SIZE),
                )
                Text(
                    text = stringResource(R.string.map_editor_undo_action),
                    modifier = Modifier.padding(start = Spacing.xs),
                )
            }
            TextButton(
                onClick = onClearVertices,
                enabled = !isSaving && (drawMetrics?.vertexCount ?: 0) > 0,
                modifier = Modifier.heightIn(min = MIN_TOUCH_TARGET).testTag("map_editor_clear_vertices_button"),
            ) {
                Text(stringResource(R.string.map_editor_clear_vertices_action))
            }
            TextButton(
                onClick = onCancelDraw,
                enabled = !isSaving,
                modifier = Modifier.heightIn(min = MIN_TOUCH_TARGET).testTag("map_editor_cancel_draw_button"),
            ) {
                Text(stringResource(R.string.map_editor_cancel_draw_action))
            }
        }
    }
}
