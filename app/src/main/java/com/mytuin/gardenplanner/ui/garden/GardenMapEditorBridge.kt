package com.mytuin.gardenplanner.ui.garden

import android.util.Log
import android.view.MotionEvent
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView

/**
 * Bridges MapLibre touch and gesture events to the editor state
 * (Step 9g).
 *
 * The state suppliers are bundled into EditorStateBundle so handlers
 * read fresh state safely and tolerate layout/disposal transitions.
 */
object GardenMapEditorBridge {
    data class TapHandlers(
        val onSelect: (String) -> Unit,
        val onClearSelection: () -> Unit,
        val onAddDrawVertex: (Coordinate) -> Unit,
        val onMultiShapeHit: ((List<String>) -> Unit)? = null,
    )

    data class EditorStateBundle(
        val stateSupplier: () -> GardenMapEditUiState,
        val drawStateSupplier: () -> MapDrawState,
        val shapesSupplier: () -> List<MapShape>,
        val originSupplier: () -> Wgs84,
        val customTapHandlerSupplier: () -> ((Coordinate) -> Boolean)? = { null },
    )

    fun installTapHandler(
        map: MapLibreMap,
        bundle: EditorStateBundle,
        tapHandlers: TapHandlers,
        density: Float = 1f,
    ): MapLibreMap.OnMapClickListener {
        val safeDensity = density.coerceAtLeast(1f)
        val listener =
            MapLibreMap.OnMapClickListener { latLng ->
                val tappedCoordinate =
                    MetresToWgs84.toCoordinate(
                        bundle.originSupplier(),
                        Wgs84(latLng.latitude, latLng.longitude),
                    )
                if (!tappedCoordinate.x.isFinite() || !tappedCoordinate.y.isFinite()) {
                    return@OnMapClickListener false
                }
                val customHandler = bundle.customTapHandlerSupplier()
                if (customHandler != null && customHandler(tappedCoordinate)) {
                    return@OnMapClickListener true
                }
                val state = bundle.stateSupplier()
                val drawState = bundle.drawStateSupplier()
                if (drawState.mode == MapEditMode.DRAW && state.selectedShapeId != null) {
                    tapHandlers.onAddDrawVertex(tappedCoordinate)
                } else {
                    val hits = hitTestAll(map, latLng, safeDensity)
                    when {
                        hits.size > 1 && tapHandlers.onMultiShapeHit != null -> tapHandlers.onMultiShapeHit.invoke(hits)
                        hits.isNotEmpty() -> tapHandlers.onSelect(hits.first())
                        state.selectedShapeId != null -> tapHandlers.onClearSelection()
                    }
                }
                true
            }
        map.addOnMapClickListener(listener)
        return listener
    }

    @Suppress("LongParameterList")
    fun installTouchHandler(
        mapView: MapView,
        map: MapLibreMap,
        controller: MapEditorController,
        bundle: EditorStateBundle,
        onSave: (MapShape, Geometry) -> Unit,
        onEditRejected: (() -> Unit)? = null,
        onSaveTransform: (MapShape, Geometry) -> Unit = onSave,
        density: Float = 1f,
    ) {
        val safeDensity = density.coerceAtLeast(1f)
        mapView.setOnTouchListener { _, event ->
            val drawState = bundle.drawStateSupplier()
            if (drawState.mode == MapEditMode.DRAW) {
                return@setOnTouchListener false
            }
            if (bundle.customTapHandlerSupplier() != null) {
                return@setOnTouchListener false
            }
            val state = bundle.stateSupplier()
            val shapes = bundle.shapesSupplier()
            val selectionId = state.selectedShapeId
            when {
                controller.isDragging -> {
                    val shape = selectionId?.let { id -> shapes.firstOrNull { it.id == id } }
                    if (shape != null) {
                        val saveFn = if (drawState.mode == MapEditMode.MOVE) onSaveTransform else onSave
                        handleActiveDrag(event, map, controller, shape, bundle.originSupplier(), saveFn, onEditRejected)
                    } else {
                        controller.cancel()
                        false
                    }
                }
                selectionId != null && event.actionMasked == MotionEvent.ACTION_DOWN -> {
                    val selected = shapes.firstOrNull { it.id == selectionId }
                    if (selected != null && canMoveShape(selected, drawState.mode, drawState.editGeometryEnabled)) {
                        val allowVertexDrag = canEditGeometry(selected, drawState.mode, drawState.editGeometryEnabled)
                        val allowBodyDrag = drawState.mode == MapEditMode.MOVE || selected.kind !is MapShapeKind.Area
                        beginDragForSelection(
                            selected = selected,
                            event = event,
                            map = map,
                            controller = controller,
                            origin = bundle.originSupplier(),
                            allowVertexDrag = allowVertexDrag,
                            allowBodyDrag = allowBodyDrag,
                            density = safeDensity,
                        )
                    } else {
                        false
                    }
                }
                else -> false
            }
        }
    }

    fun installLongPressHandler(
        map: MapLibreMap,
        bundle: EditorStateBundle,
        onGeometryReplace: (MapShape, Geometry) -> Unit,
        onEditRejected: (() -> Unit)? = null,
        density: Float = 1f,
    ): MapLibreMap.OnMapLongClickListener {
        val safeDensity = density.coerceAtLeast(1f)
        val listener =
            MapLibreMap.OnMapLongClickListener { latLng ->
                val drawState = bundle.drawStateSupplier()
                if (drawState.mode == MapEditMode.DRAW) return@OnMapLongClickListener false
                val selectedId = bundle.stateSupplier().selectedShapeId ?: return@OnMapLongClickListener false
                val shape = bundle.shapesSupplier().firstOrNull { it.id == selectedId } ?: return@OnMapLongClickListener false
                if (!canEditGeometry(shape, drawState.mode, drawState.editGeometryEnabled)) {
                    return@OnMapLongClickListener false
                }
                val origin = bundle.originSupplier()
                val pixel = safeToScreenLocation(map, latLng) ?: return@OnMapLongClickListener false
                when (val geom = shape.geometry) {
                    is Geometry.Polygon ->
                        handlePolygonLongPress(map, shape, geom, origin, pixel, safeDensity, onGeometryReplace, onEditRejected)
                    is Geometry.LineString ->
                        handleLineLongPress(map, shape, geom, origin, pixel, safeDensity, onGeometryReplace, onEditRejected)
                    is Geometry.Point -> false
                }
            }
        map.addOnMapLongClickListener(listener)
        return listener
    }

    @Suppress("LongParameterList")
    private fun handlePolygonLongPress(
        map: MapLibreMap,
        shape: MapShape,
        polygon: Geometry.Polygon,
        origin: Wgs84,
        pixel: android.graphics.PointF,
        density: Float,
        onGeometryReplace: (MapShape, Geometry) -> Unit,
        onEditRejected: (() -> Unit)?,
    ): Boolean {
        val deleteIndex = findVertexNearPixels(map, polygon, origin, pixel.x, pixel.y, density)
        if (deleteIndex != null) {
            val deleted = MapEditorGeometryOps.deleteVertex(polygon, deleteIndex)
            if (deleted != null) {
                onGeometryReplace(shape, deleted)
            } else {
                onEditRejected?.invoke()
            }
            return true
        }
        val edgeIndex = findEdgeNearPixels(map, polygon, origin, pixel.x, pixel.y, density)
        if (edgeIndex != null) {
            val inserted = MapEditorGeometryOps.insertVertexAtEdgeMidpoint(polygon, edgeIndex)
            if (inserted != null) {
                onGeometryReplace(shape, inserted)
            } else {
                onEditRejected?.invoke()
            }
            return true
        }
        return false
    }

    @Suppress("LongParameterList")
    private fun handleLineLongPress(
        map: MapLibreMap,
        shape: MapShape,
        line: Geometry.LineString,
        origin: Wgs84,
        pixel: android.graphics.PointF,
        density: Float,
        onGeometryReplace: (MapShape, Geometry) -> Unit,
        onEditRejected: (() -> Unit)?,
    ): Boolean {
        val deleteIndex = findLineVertexNearPixels(map, line, origin, pixel.x, pixel.y, density)
        if (deleteIndex != null) {
            val deleted = MapEditorGeometryOps.deleteLineStringVertex(line, deleteIndex)
            if (deleted != null) {
                onGeometryReplace(shape, deleted)
            } else {
                onEditRejected?.invoke()
            }
            return true
        }
        val segIndex = findLineSegmentNearPixels(map, line, origin, pixel.x, pixel.y, density)
        if (segIndex != null) {
            val inserted = MapEditorGeometryOps.insertLineStringVertexAtSegmentMidpoint(line, segIndex)
            if (inserted != null) {
                onGeometryReplace(shape, inserted)
            } else {
                onEditRejected?.invoke()
            }
            return true
        }
        return false
    }

    private const val TAP_BOX_HALF_DP = 20f
    private const val POINT_HIT_MULTIPLIER = 1.5f

    private const val TAG = "GardenMapEditorBridge"

    private fun queryFeaturesSafely(
        description: String,
        query: () -> List<org.maplibre.geojson.Feature>,
    ): List<org.maplibre.geojson.Feature> =
        runCatching(query)
            .onFailure { error -> Log.w(TAG, "Failed hit-test query for $description", error) }
            .getOrDefault(emptyList())

    private fun hitTestAll(
        map: MapLibreMap,
        latLng: LatLng,
        density: Float,
    ): List<String> {
        val pixel = safeToScreenLocation(map, latLng) ?: return emptyList()
        val touchBox = touchBoxAround(pixel.x, pixel.y, density)
        val plantHits =
            queryFeaturesSafely("plants") {
                map.queryRenderedFeatures(
                    touchBox,
                    MapLibreStyleConstants.LAYER_PLANTS_SYMBOL,
                    MapLibreStyleConstants.LAYER_PLANTS_CIRCLE,
                    MapLibreStyleConstants.LAYER_PLANTS_FILL,
                )
            }
        val fillHits =
            queryFeaturesSafely("fills") {
                map.queryRenderedFeatures(
                    pixel,
                    MapLibreStyleConstants.LAYER_GROWING_SPACES_FILL,
                    MapLibreStyleConstants.LAYER_SPATIAL_OBJECTS_FILL,
                )
            }
        val edgeOrLineHits =
            queryFeaturesSafely("edges") {
                map.queryRenderedFeatures(
                    touchBox,
                    MapLibreStyleConstants.LAYER_SPATIAL_OBJECTS_LINE,
                    MapLibreStyleConstants.LAYER_SPATIAL_OBJECTS_CIRCLE,
                    MapLibreStyleConstants.LAYER_SPATIAL_OBJECTS_FILL,
                    MapLibreStyleConstants.LAYER_GROWING_SPACES_LINE,
                    MapLibreStyleConstants.LAYER_GROWING_SPACES_CIRCLE,
                    MapLibreStyleConstants.LAYER_GROWING_SPACES_FILL,
                )
            }
        val areaFillHits =
            queryFeaturesSafely("area_fills") {
                map.queryRenderedFeatures(
                    pixel,
                    MapLibreStyleConstants.LAYER_AREAS_FILL,
                )
            }
        val areaEdgeHits =
            queryFeaturesSafely("area_edges") {
                map.queryRenderedFeatures(
                    touchBox,
                    MapLibreStyleConstants.LAYER_AREAS_LINE,
                    MapLibreStyleConstants.LAYER_AREAS_FILL,
                )
            }
        return (plantHits + fillHits + edgeOrLineHits + areaFillHits + areaEdgeHits)
            .mapNotNull { it.getStringProperty(MapLibreStyleConstants.PROP_SHAPE_ID) }
            .distinct()
    }

    private fun touchBoxAround(
        x: Float,
        y: Float,
        density: Float,
    ): android.graphics.RectF {
        val halfPx = TAP_BOX_HALF_DP * density
        return android.graphics.RectF(
            x - halfPx,
            y - halfPx,
            x + halfPx,
            y + halfPx,
        )
    }

    @Suppress("LongParameterList")
    private fun beginDragForSelection(
        selected: MapShape,
        event: MotionEvent,
        map: MapLibreMap,
        controller: MapEditorController,
        origin: Wgs84,
        allowVertexDrag: Boolean,
        allowBodyDrag: Boolean,
        density: Float,
    ): Boolean {
        val downPoint = safeFromScreenLocation(map, event.x, event.y) ?: return false
        val downMeters = MetresToWgs84.toCoordinate(origin, Wgs84(downPoint.latitude, downPoint.longitude))
        if (!downMeters.x.isFinite() || !downMeters.y.isFinite()) return false

        val vertexIndex =
            if (allowVertexDrag) {
                when (val geom = selected.geometry) {
                    is Geometry.Polygon -> findVertexNearPixels(map, geom, origin, event.x, event.y, density)
                    is Geometry.LineString -> findLineVertexNearPixels(map, geom, origin, event.x, event.y, density)
                    is Geometry.Point -> null
                }
            } else {
                null
            }
        val started =
            when {
                vertexIndex != null -> {
                    controller.beginVertexDrag(vertexIndex, downMeters, selected.geometry)
                    true
                }
                allowBodyDrag &&
                    (isPointShapeHit(map, selected.geometry as? Geometry.Point, origin, event, density) ||
                        isShapeBodyHit(map, selected, event, density)) -> {
                    controller.beginShapeDrag(downMeters, selected.geometry)
                    true
                }
                else -> false
            }
        return started
    }

    private fun isPointShapeHit(
        map: MapLibreMap,
        pointGeom: Geometry.Point?,
        origin: Wgs84,
        event: MotionEvent,
        density: Float,
    ): Boolean {
        val ptScreen = pointGeom?.let { screenPoint(map, it.at, origin) } ?: return false
        val distPx = kotlin.math.hypot(ptScreen.x - event.x, ptScreen.y - event.y)
        return distPx <= TAP_BOX_HALF_DP * density * POINT_HIT_MULTIPLIER
    }

    private fun isShapeBodyHit(
        map: MapLibreMap,
        selected: MapShape,
        event: MotionEvent,
        density: Float,
    ): Boolean {
        val touchBox = touchBoxAround(event.x, event.y, density)
        val hits =
            runCatching {
                map.queryRenderedFeatures(
                    touchBox,
                    MapLibreStyleConstants.LAYER_PLANTS_SYMBOL,
                    MapLibreStyleConstants.LAYER_PLANTS_CIRCLE,
                    MapLibreStyleConstants.LAYER_PLANTS_FILL,
                    MapLibreStyleConstants.LAYER_SPATIAL_OBJECTS_FILL,
                    MapLibreStyleConstants.LAYER_SPATIAL_OBJECTS_LINE,
                    MapLibreStyleConstants.LAYER_SPATIAL_OBJECTS_CIRCLE,
                    MapLibreStyleConstants.LAYER_GROWING_SPACES_FILL,
                    MapLibreStyleConstants.LAYER_GROWING_SPACES_LINE,
                    MapLibreStyleConstants.LAYER_GROWING_SPACES_CIRCLE,
                    MapLibreStyleConstants.LAYER_AREAS_FILL,
                    MapLibreStyleConstants.LAYER_AREAS_LINE,
                )
            }.getOrDefault(emptyList())
        return hits.any { it.getStringProperty(MapLibreStyleConstants.PROP_SHAPE_ID) == selected.id }
    }

    @Suppress("LongParameterList")
    private fun handleActiveDrag(
        event: MotionEvent,
        map: MapLibreMap,
        controller: MapEditorController,
        selected: MapShape,
        origin: Wgs84,
        onSave: (MapShape, Geometry) -> Unit,
        onEditRejected: (() -> Unit)?,
    ): Boolean =
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                updateDragFromTouchEvent(event, map, origin, controller)
                true
            }
            MotionEvent.ACTION_UP -> {
                updateDragFromTouchEvent(event, map, origin, controller)
                val committed = controller.endDrag()
                if (controller.consumeRejectedDrag()) {
                    onEditRejected?.invoke()
                } else if (committed != null && committed != selected.geometry) {
                    onSave(selected, committed)
                }
                true
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                // Cancel single-finger edit drag when a second finger lands so pinch-zoom won't jump vertices.
                controller.cancel()
                false
            }
            MotionEvent.ACTION_CANCEL -> {
                controller.cancel()
                true
            }
            else -> false
        }

    private fun updateDragFromTouchEvent(
        event: MotionEvent,
        map: MapLibreMap,
        origin: Wgs84,
        controller: MapEditorController,
    ) {
        val point = safeFromScreenLocation(map, event.x, event.y) ?: return
        val coord = MetresToWgs84.toCoordinate(origin, Wgs84(point.latitude, point.longitude))
        if (coord.x.isFinite() && coord.y.isFinite()) {
            controller.updateDrag(coord)
        }
    }

    @Suppress("LongParameterList")
    private fun findVertexNearPixels(
        map: MapLibreMap,
        polygon: Geometry.Polygon?,
        origin: Wgs84,
        downX: Float,
        downY: Float,
        density: Float,
    ): Int? {
        if (polygon == null) return null
        var bestIndex: Int? = null
        var bestDistance = MapEditorLayers.VERTEX_HIT_RADIUS_DP * density
        polygon.ring.forEachIndexed { index, coord ->
            if (index == polygon.ring.lastIndex) return@forEachIndexed
            val vertexPixel = screenPoint(map, coord, origin) ?: return@forEachIndexed
            val dx = vertexPixel.x - downX
            val dy = vertexPixel.y - downY
            val dist = kotlin.math.sqrt(dx * dx + dy * dy)
            if (dist < bestDistance) {
                bestDistance = dist
                bestIndex = index
            }
        }
        return bestIndex
    }

    @Suppress("LongParameterList")
    private fun findEdgeNearPixels(
        map: MapLibreMap,
        polygon: Geometry.Polygon,
        origin: Wgs84,
        downX: Float,
        downY: Float,
        density: Float,
    ): Int? = findSegmentNearPixels(map, polygon.ring, origin, downX, downY, density)

    @Suppress("LongParameterList")
    private fun findLineVertexNearPixels(
        map: MapLibreMap,
        line: Geometry.LineString,
        origin: Wgs84,
        downX: Float,
        downY: Float,
        density: Float,
    ): Int? {
        var bestIndex: Int? = null
        var bestDistance = MapEditorLayers.VERTEX_HIT_RADIUS_DP * density
        line.vertices.forEachIndexed { index, coord ->
            val vertexPixel = screenPoint(map, coord, origin) ?: return@forEachIndexed
            val dist = kotlin.math.hypot(vertexPixel.x - downX, vertexPixel.y - downY)
            if (dist < bestDistance) {
                bestDistance = dist
                bestIndex = index
            }
        }
        return bestIndex
    }

    @Suppress("LongParameterList")
    private fun findLineSegmentNearPixels(
        map: MapLibreMap,
        line: Geometry.LineString,
        origin: Wgs84,
        downX: Float,
        downY: Float,
        density: Float,
    ): Int? = findSegmentNearPixels(map, line.vertices, origin, downX, downY, density)

    @Suppress("LongParameterList")
    private fun findSegmentNearPixels(
        map: MapLibreMap,
        vertices: List<Coordinate>,
        origin: Wgs84,
        downX: Float,
        downY: Float,
        density: Float,
    ): Int? {
        var bestIndex: Int? = null
        var bestDistance = MapEditorLayers.EDGE_HIT_RADIUS_DP * density
        for (i in 0 until vertices.lastIndex) {
            val a = screenPoint(map, vertices[i], origin)
            val b = screenPoint(map, vertices[i + 1], origin)
            if (a != null && b != null) {
                val distance = distanceToSegment(downX, downY, a.x, a.y, b.x, b.y)
                if (distance < bestDistance) {
                    bestDistance = distance
                    bestIndex = i
                }
            }
        }
        return bestIndex
    }

    private fun screenPoint(
        map: MapLibreMap,
        coordinate: Coordinate,
        origin: Wgs84,
    ): android.graphics.PointF? {
        val wgs = MetresToWgs84.toWgs84(origin, coordinate)
        return safeToScreenLocation(map, LatLng(wgs.latitude, wgs.longitude))
    }

    private fun safeToScreenLocation(
        map: MapLibreMap,
        latLng: LatLng,
    ): android.graphics.PointF? =
        runCatching {
            map.projection.toScreenLocation(latLng).takeIf { it.x.isFinite() && it.y.isFinite() }
        }.getOrNull()

    private fun safeFromScreenLocation(
        map: MapLibreMap,
        x: Float,
        y: Float,
    ): LatLng? =
        runCatching {
            map.projection.fromScreenLocation(android.graphics.PointF(x, y)).takeIf {
                it.latitude.isFinite() && it.longitude.isFinite()
            }
        }.getOrNull()

    private fun distanceToSegment(
        px: Float,
        py: Float,
        ax: Float,
        ay: Float,
        bx: Float,
        by: Float,
    ): Float {
        val dx = bx - ax
        val dy = by - ay
        val lengthSquared = dx * dx + dy * dy
        if (lengthSquared == 0f) return kotlin.math.hypot(px - ax, py - ay)
        val t = (((px - ax) * dx + (py - ay) * dy) / lengthSquared).coerceIn(0f, 1f)
        val projX = ax + t * dx
        val projY = ay + t * dy
        return kotlin.math.hypot(px - projX, py - projY)
    }
}
