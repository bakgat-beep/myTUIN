package com.mytuin.gardenplanner.ui.garden

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GeometryValidator

internal const val MIN_POLYGON_VERTEX_COUNT = 3

@Stable
class MapDrawState(
    initialMode: MapEditMode = MapEditMode.SELECT,
    initialVertices: List<Coordinate> = emptyList(),
    initialEditGeometryEnabled: Boolean = false,
    initialOrthoSnapEnabled: Boolean = false,
) {
    var mode by mutableStateOf(initialMode)
        private set

    var vertices by mutableStateOf(initialVertices)
        private set

    var editGeometryEnabled by mutableStateOf(initialEditGeometryEnabled)
        private set

    var orthoSnapEnabled by mutableStateOf(initialOrthoSnapEnabled)
        private set

    fun enterMove() {
        mode = MapEditMode.MOVE
        editGeometryEnabled = false
        vertices = emptyList()
    }

    fun exitToSelect(lockGeometry: Boolean = false) {
        mode = MapEditMode.SELECT
        vertices = emptyList()
        if (lockGeometry) {
            editGeometryEnabled = false
        }
    }

    fun updateEditGeometryEnabled(enabled: Boolean) {
        editGeometryEnabled = enabled
        if (enabled) {
            if (mode == MapEditMode.MOVE) {
                mode = MapEditMode.SELECT
            }
        } else if (mode == MapEditMode.DRAW) {
            mode = MapEditMode.SELECT
            vertices = emptyList()
        }
    }

    fun updateOrthoSnapEnabled(enabled: Boolean) {
        orthoSnapEnabled = enabled
    }

    fun enterDraw() {
        editGeometryEnabled = true
        mode = MapEditMode.DRAW
        vertices = emptyList()
    }

    fun exitDraw(lockGeometry: Boolean = false) {
        mode = MapEditMode.SELECT
        vertices = emptyList()
        if (lockGeometry) {
            editGeometryEnabled = false
        }
    }

    fun resetForSelectionChange() {
        mode = MapEditMode.SELECT
        vertices = emptyList()
        editGeometryEnabled = false
    }

    fun addVertex(coordinate: Coordinate) {
        if (mode != MapEditMode.DRAW) return
        val adjusted =
            if (orthoSnapEnabled && vertices.size >= 2) {
                MapBedLayoutHelper.snapOrthogonal(
                    prev = vertices[vertices.size - 2],
                    anchor = vertices.last(),
                    candidate = coordinate,
                )
            } else {
                coordinate
            }
        if (vertices.lastOrNull() != adjusted) {
            vertices = vertices + adjusted
        }
    }

    fun addGpsVertex(
        point: Wgs84,
        origin: Wgs84,
    ) {
        if (mode != MapEditMode.DRAW) return
        val coord = MetresToWgs84.toCoordinate(origin, point)
        if (coord.x.isFinite() && coord.y.isFinite() && vertices.lastOrNull() != coord) {
            vertices = vertices + coord
        }
    }

    fun undoLastVertex() {
        if (vertices.isNotEmpty()) {
            vertices = vertices.dropLast(1)
        }
    }

    fun clearVertices() {
        vertices = emptyList()
    }

    fun isValidCandidatePolygon(): Boolean = buildPolygon() != null

    fun hasInvalidClosedCandidate(): Boolean = vertices.size >= MIN_POLYGON_VERTEX_COUNT && buildPolygon() == null

    fun areaSquareMetres(): Double? = MapBedLayoutHelper.draftAreaSquareMetres(vertices)

    fun edgeMeasurements(): List<EdgeMeasurement> =
        MapBedLayoutHelper.draftEdgeLengths(vertices, closeRing = vertices.size >= MIN_POLYGON_VERTEX_COUNT)

    fun lastEdgeLengthMetres(): Double? =
        if (vertices.size < 2) null else MapBedLayoutHelper.draftEdgeLengths(vertices, closeRing = false).lastOrNull()?.lengthMetres

    fun centerWgs84(origin: Wgs84): Wgs84? {
        if (vertices.isEmpty()) return null
        val avgX = vertices.map { it.x }.average()
        val avgY = vertices.map { it.y }.average()
        return MetresToWgs84.toWgs84(origin, Coordinate(avgX, avgY))
    }

    fun buildPolygon(): Geometry.Polygon? {
        if (vertices.size < MIN_POLYGON_VERTEX_COUNT) return null
        val closed = vertices + vertices.first()
        return GeometryValidator.tryPolygon(closed)
    }
}

/**
 * Returns true when vertex dragging, vertex handle rendering, and long-press
 * vertex insertion/deletion are permitted for [shape].
 *
 * Growing spaces/beds require the explicit [editGeometryEnabled] toggle while
 * in [MapEditMode.SELECT]. Rigid [MapEditMode.MOVE] and [MapEditMode.DRAW]
 * never permit direct vertex editing.
 */
fun canEditGeometry(
    shape: MapShape,
    mode: MapEditMode,
    editGeometryEnabled: Boolean,
): Boolean =
    when (mode) {
        MapEditMode.DRAW, MapEditMode.MOVE -> false
        MapEditMode.SELECT ->
            when (shape.kind) {
                is MapShapeKind.GrowingSpace -> editGeometryEnabled
                is MapShapeKind.SpatialObject,
                is MapShapeKind.Area,
                is MapShapeKind.Plant,
                -> true
            }
    }

/**
 * Returns true when dragging the whole body of [shape] is permitted.
 */
fun canMoveShape(
    shape: MapShape,
    mode: MapEditMode,
    editGeometryEnabled: Boolean,
): Boolean =
    when (mode) {
        MapEditMode.DRAW -> false
        MapEditMode.MOVE -> true
        MapEditMode.SELECT ->
            when (shape.kind) {
                is MapShapeKind.GrowingSpace -> editGeometryEnabled
                is MapShapeKind.SpatialObject,
                is MapShapeKind.Area,
                is MapShapeKind.Plant,
                -> true
            }
    }

private val MapDrawStateSaver =
    listSaver<MapDrawState, String>(
        save = { state ->
            listOf(
                state.mode.name,
                state.vertices.joinToString(";") { "${it.x},${it.y}" },
                state.editGeometryEnabled.toString(),
                state.orthoSnapEnabled.toString(),
            )
        },
        restore = { saved ->
            MapDrawState(
                initialMode = MapEditMode.entries.firstOrNull { it.name == saved.getOrNull(0) } ?: MapEditMode.SELECT,
                initialVertices = parseVertices(saved.getOrNull(1).orEmpty()),
                initialEditGeometryEnabled = saved.getOrNull(2)?.toBooleanStrictOrNull() ?: false,
                initialOrthoSnapEnabled = saved.getOrNull(3)?.toBooleanStrictOrNull() ?: false,
            )
        },
    )

private fun parseVertices(raw: String): List<Coordinate> {
    if (raw.isEmpty()) return emptyList()
    return raw.split(";").mapNotNull { pair ->
        val parts = pair.split(",")
        if (parts.size != 2) return@mapNotNull null
        val x = parts[0].toDoubleOrNull() ?: return@mapNotNull null
        val y = parts[1].toDoubleOrNull() ?: return@mapNotNull null
        Coordinate(x, y)
    }
}

@Composable
fun rememberMapDrawState(): MapDrawState = rememberSaveable(saver = MapDrawStateSaver) { MapDrawState() }
