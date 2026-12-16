package com.mytuin.gardenplanner.ui.garden

/**
 * Interaction mode for the map editor (Step 9g).
 *
 * SELECT — tap a shape to select, inspect, Delete / Undo. For growing
 * spaces/beds, geometry editing is locked until explicitly toggled on.
 *
 * MOVE — drag the whole shape rigidly and rotate it around its centroid
 * without showing vertex handles or editing its geometry.
 *
 * DRAW — tap on the map to place vertices for a new outline of the
 * currently selected shape. Close ring to save (replaces geometry,
 * writes history), Clear to start over, Cancel to exit draw mode.
 *
 * MOVE and DRAW require a selection; the composable resets to SELECT
 * when the selection clears.
 */
enum class MapEditMode {
    SELECT,
    MOVE,
    DRAW,
}
