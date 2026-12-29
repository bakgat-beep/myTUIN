package com.mytuin.gardenplanner.ui.garden

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.MapBasemap
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.ui.components.drawPlantMapPin
import com.mytuin.gardenplanner.ui.theme.Spacing
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

private const val FIT_MARGIN_FACTOR = 0.86f
private const val MIN_VIEWPORT_EXTENT_METRES = 2.0
private const val MIN_BASE_PX_PER_METRE = 4f
private const val MAX_BASE_PX_PER_METRE = 320f
private const val MIN_ZOOM_FACTOR = 0.25f
private const val MAX_ZOOM_FACTOR = 8f
private const val MAJOR_GRID_STEP_METRES = 5
private const val MINOR_GRID_STEP_METRES = 1
private const val MAX_GRID_LINES_PER_AXIS = 120
private const val MAX_GRID_COORD_METRES = 1_000_000.0
private const val MIN_GRID_PIXEL_SPACING = 18f
private val ADAPTIVE_GRID_STEPS = intArrayOf(1, 5, 10, 25, 50)
private const val GRID_MINOR_STROKE_PX = 1f
private const val GRID_MAJOR_STROKE_PX = 1.6f
private const val SELECTION_STROKE_DP = 3f
private const val DRAW_STROKE_DP = 2.5f
private const val VERTEX_RADIUS_DP = 6f
private const val VERTEX_BORDER_DP = 2f
private const val PLANT_POINT_RADIUS_DP = 14f
private const val OTHER_POINT_RADIUS_DP = 5.5f
private const val POINT_OUTLINE_DP = 2f
private const val HIT_TOLERANCE_DP = 24f
private const val LABEL_CULL_MARGIN_PX = 160f
private const val DASH_ON_PX = 12f
private const val DASH_OFF_PX = 8f
private const val SCALE_BADGE_ALPHA = 0.88f
private const val GRID_MINOR_ALPHA = 0.55f
private const val GRID_SATELLITE_MINOR_ALPHA = 0.22f
private const val GRID_SATELLITE_MAJOR_ALPHA = 0.38f
private const val GRID_STREET_MINOR_ALPHA = 0.12f
private const val GRID_STREET_MAJOR_ALPHA = 0.22f
private val SCALE_PILL_WITH_ATTRIBUTION_BOTTOM_PADDING = 36.dp

private val STREET_GRID_INK = Color(0xFF2B2A26)
private const val DARK_LUMINANCE_THRESHOLD = 0.5f

@Immutable
private data class FallbackCanvasPalette(
    val background: Color,
    val gridMinor: Color,
    val gridMajor: Color,
    val selection: Color,
    val drawPreview: Color,
    val pointRing: Color,
    val isDark: Boolean,
)

/**
 * Interactive editor bindings passed through [GardenShapesCanvas] when
 * rendering with [ComposeFallbackMapCanvas].
 */
data class FallbackMapInteraction(
    val drawMode: MapEditMode = MapEditMode.SELECT,
    val drawVertices: List<Coordinate> = emptyList(),
    val editGeometryEnabled: Boolean = false,
    val controller: MapEditorController? = null,
    val customTapHandler: ((Coordinate) -> Boolean)? = null,
    val onClearSelection: (() -> Unit)? = null,
    val onAddDrawVertex: ((Coordinate) -> Unit)? = null,
    val onSaveGeometry: ((MapShape, Geometry) -> Unit)? = null,
    val onSaveTransform: ((MapShape, Geometry) -> Unit)? = null,
    val onMultiShapeHit: ((List<String>) -> Unit)? = null,
    val onEditRejected: (() -> Unit)? = null,
)

@Immutable
internal data class ComposeMapProjection(
    val canvasSize: IntSize,
    val centerX: Double,
    val centerY: Double,
    val pixelsPerMetre: Float,
) {
    val isReady: Boolean get() = canvasSize.width > 0 && canvasSize.height > 0 && pixelsPerMetre > 0f

    fun toScreen(coordinate: Coordinate): Offset {
        val sx = canvasSize.width / 2f + ((coordinate.x - centerX) * pixelsPerMetre).toFloat()
        val sy = canvasSize.height / 2f - ((coordinate.y - centerY) * pixelsPerMetre).toFloat()
        return Offset(sx, sy)
    }

    fun toWorld(screenPoint: Offset): Coordinate {
        val wx = centerX + (screenPoint.x - canvasSize.width / 2f) / pixelsPerMetre
        val wy = centerY - (screenPoint.y - canvasSize.height / 2f) / pixelsPerMetre
        return Coordinate(wx, wy)
    }

    fun visibleBoundsMetres(): BoundingBox {
        val topLeft = toWorld(Offset(0f, 0f))
        val bottomRight = toWorld(Offset(canvasSize.width.toFloat(), canvasSize.height.toFloat()))
        return BoundingBox(
            minX = topLeft.x,
            minY = bottomRight.y,
            maxX = bottomRight.x,
            maxY = topLeft.y,
        )
    }

    companion object {
        fun compute(
            canvasSize: IntSize,
            viewport: MapViewport,
            zoomFactor: Float,
            panOffsetMetres: Coordinate,
        ): ComposeMapProjection {
            if (canvasSize.width <= 0 || canvasSize.height <= 0) {
                return ComposeMapProjection(canvasSize, viewport.centerX, viewport.centerY, MIN_BASE_PX_PER_METRE)
            }
            val safeWidthM = viewport.widthMetres.coerceAtLeast(MIN_VIEWPORT_EXTENT_METRES)
            val safeHeightM = viewport.heightMetres.coerceAtLeast(MIN_VIEWPORT_EXTENT_METRES)
            val scaleX = (canvasSize.width * FIT_MARGIN_FACTOR) / safeWidthM.toFloat()
            val scaleY = (canvasSize.height * FIT_MARGIN_FACTOR) / safeHeightM.toFloat()
            val baseScale = min(scaleX, scaleY).coerceIn(MIN_BASE_PX_PER_METRE, MAX_BASE_PX_PER_METRE)
            return ComposeMapProjection(
                canvasSize = canvasSize,
                centerX = viewport.centerX + panOffsetMetres.x,
                centerY = viewport.centerY + panOffsetMetres.y,
                pixelsPerMetre = baseScale * zoomFactor,
            )
        }
    }
}

/**
 * Pure Jetpack Compose 2D metric canvas fallback for GardenShapesCanvas
 * when MapLibre native rendering or GL surface initialisation is
 * unavailable. Supports pan, zoom, shape selection, plant/bed placement,
 * vertex/shape drag editing, and draw mode.
 */
@Suppress("LongParameterList")
@Composable
fun ComposeFallbackMapCanvas(
    shapes: List<MapShape>,
    viewport: MapViewport,
    recenterTrigger: Int,
    selectedShapeId: String?,
    onShapeTap: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
    gardenId: String? = null,
    cameraSessionKey: String? = null,
    interaction: FallbackMapInteraction? = null,
    origin: Wgs84 = Wgs84(MetresToWgs84.FALLBACK_ORIGIN_LAT, MetresToWgs84.FALLBACK_ORIGIN_LON),
    basemap: MapBasemap = MapBasemap.NONE,
    hasValidCoordinates: Boolean = false,
) {
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val cameraState =
        rememberFallbackCameraState(cameraSessionKey, gardenId, shapes.isEmpty(), recenterTrigger, viewport)
    val projection =
        remember(canvasSize, viewport, cameraState.zoomFactor, cameraState.panOffset) {
            ComposeMapProjection.compute(canvasSize, viewport, cameraState.zoomFactor, cameraState.panOffset)
        }
    val selectedShape = selectedShapeId?.let { id -> shapes.firstOrNull { it.id == id } }
    val density = LocalDensity.current
    val hitTolerancePx = with(density) { HIT_TOLERANCE_DP.dp.toPx() }
    val latestProjection by rememberUpdatedState(projection)
    val latestShapes by rememberUpdatedState(shapes)
    val latestSelected by rememberUpdatedState(selectedShape)
    val latestInteraction by rememberUpdatedState(interaction)
    val latestOnShapeTap by rememberUpdatedState(onShapeTap)
    val drawMetrics = rememberDrawMetrics(density.density)
    val effectiveBasemap = MapBasemapConfig.effectiveBasemap(basemap, hasValidCoordinates)
    val palette = fallbackCanvasPalette(effectiveBasemap)
    val basemapState = rememberFallbackBasemapState(effectiveBasemap, origin, projection)
    val styledShapes = remember(shapes) { prepareStyledShapes(shapes) }

    FallbackMapBox(
        modifier = modifier,
        background = palette.background,
        onSizeChanged = { canvasSize = it },
        hitTolerancePx = hitTolerancePx,
        projectionProvider = { latestProjection },
        shapesProvider = { latestShapes },
        selectedProvider = { latestSelected },
        interactionProvider = { latestInteraction },
        onShapeTapProvider = { latestOnShapeTap },
        onPanZoom = { zoom, pan, centroid ->
            cameraState.applyPanZoom(
                zoomChange = zoom,
                panDeltaPx = pan,
                pixelsPerMetre = latestProjection.pixelsPerMetre,
                hasNonEmptyShapes = shapes.isNotEmpty(),
                anchorPx = centroid,
                canvasSize = latestProjection.canvasSize,
            )
        },
    ) {
        FallbackMapContent(
            projectionProvider = { latestProjection },
            styledShapes = styledShapes,
            shapes = shapes,
            selectedShape = selectedShape,
            selectedShapeId = selectedShapeId,
            interaction = interaction,
            drawMetrics = drawMetrics,
            palette = palette,
            basemapState = basemapState,
            hasAttribution = MapBasemapConfig.attributionFor(effectiveBasemap) != null,
            onShapeTap = onShapeTap,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun FallbackMapBox(
    modifier: Modifier,
    background: Color,
    onSizeChanged: (IntSize) -> Unit,
    hitTolerancePx: Float,
    projectionProvider: () -> ComposeMapProjection,
    shapesProvider: () -> List<MapShape>,
    selectedProvider: () -> MapShape?,
    interactionProvider: () -> FallbackMapInteraction?,
    onShapeTapProvider: () -> ((String) -> Unit)?,
    onPanZoom: (Float, Offset, Offset?) -> Unit,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
) {
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(background)
                .clipToBounds()
                .testTag("garden_map_fallback_canvas")
                .onSizeChanged(onSizeChanged)
                .fallbackCanvasGestures(
                    hitTolerancePx = hitTolerancePx,
                    projectionProvider = projectionProvider,
                    shapesProvider = shapesProvider,
                    selectedProvider = selectedProvider,
                    interactionProvider = interactionProvider,
                    onShapeTapProvider = onShapeTapProvider,
                    onPanZoom = onPanZoom,
                ),
    ) {
        content()
    }
}

@Composable
private fun fallbackCanvasPalette(effectiveBasemap: MapBasemap): FallbackCanvasPalette {
    val (gridMinor, gridMajor) =
        when (effectiveBasemap) {
            MapBasemap.SATELLITE ->
                Color.White.copy(alpha = GRID_SATELLITE_MINOR_ALPHA) to
                    Color.White.copy(alpha = GRID_SATELLITE_MAJOR_ALPHA)
            MapBasemap.STREET ->
                // Keep street-map grid lines dark even in app dark mode since OSM tiles are bright.
                STREET_GRID_INK.copy(alpha = GRID_STREET_MINOR_ALPHA) to
                    STREET_GRID_INK.copy(alpha = GRID_STREET_MAJOR_ALPHA)
            MapBasemap.NONE ->
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = GRID_MINOR_ALPHA) to
                    MaterialTheme.colorScheme.outlineVariant
        }
    return FallbackCanvasPalette(
        background = MaterialTheme.colorScheme.surface,
        gridMinor = gridMinor,
        gridMajor = gridMajor,
        selection = MaterialTheme.colorScheme.primary,
        drawPreview = MaterialTheme.colorScheme.onPrimaryContainer,
        pointRing = MaterialTheme.colorScheme.surfaceContainerLowest,
        isDark = MaterialTheme.colorScheme.surface.luminance() < DARK_LUMINANCE_THRESHOLD,
    )
}

private class FallbackCameraState(
    private val cameraSessionKey: String?,
    private val gardenId: String?,
    initialZoomFactor: Float,
    initialPanOffset: Coordinate,
    initialRecenterTrigger: Int,
) {
    var zoomFactor by mutableFloatStateOf(initialZoomFactor)
    var panOffset by mutableStateOf(initialPanOffset)
    var handledRecenterTrigger by mutableIntStateOf(initialRecenterTrigger)

    @Suppress("LongParameterList")
    fun applyPanZoom(
        zoomChange: Float,
        panDeltaPx: Offset,
        pixelsPerMetre: Float,
        hasNonEmptyShapes: Boolean,
        anchorPx: Offset? = null,
        canvasSize: IntSize = IntSize.Zero,
    ) {
        val nextZoom = (zoomFactor * zoomChange).coerceIn(MIN_ZOOM_FACTOR, MAX_ZOOM_FACTOR)
        val effectiveZoomRatio = if (zoomFactor > 0f) nextZoom / zoomFactor else 1f
        val pxPerM = pixelsPerMetre.coerceAtLeast(MIN_BASE_PX_PER_METRE)
        val hasCanvas = canvasSize.width > 0 && canvasSize.height > 0
        val anchorShiftPx =
            if (anchorPx != null && hasCanvas && effectiveZoomRatio != 1f) {
                val centerPx = Offset(canvasSize.width / 2f, canvasSize.height / 2f)
                (anchorPx - centerPx) * (1f - effectiveZoomRatio)
            } else {
                Offset.Zero
            }
        val totalPanPx = panDeltaPx + anchorShiftPx
        val nextPxPerM = pxPerM * effectiveZoomRatio
        val nextPan = Coordinate(x = panOffset.x - totalPanPx.x / nextPxPerM, y = panOffset.y + totalPanPx.y / nextPxPerM)
        update(nextZoom, nextPan, hasNonEmptyShapes)
    }

    fun update(
        zoom: Float,
        pan: Coordinate,
        hasNonEmptyShapes: Boolean,
    ) {
        zoomFactor = zoom
        panOffset = pan
        if (cameraSessionKey != null) {
            MapCameraSessionStore.updateFallback(
                key = cameraSessionKey,
                gardenId = gardenId,
                hasNonEmptyShapes = hasNonEmptyShapes,
                zoomFactor = zoom,
                panX = pan.x,
                panY = pan.y,
            )
        }
    }

    fun resetToFit(hasNonEmptyShapes: Boolean) {
        update(1f, Coordinate(0.0, 0.0), hasNonEmptyShapes)
    }
}

@Composable
private fun rememberFallbackCameraState(
    cameraSessionKey: String?,
    gardenId: String?,
    shapesEmpty: Boolean,
    recenterTrigger: Int,
    viewport: MapViewport,
): FallbackCameraState {
    val state =
        remember(cameraSessionKey, gardenId) {
            val saved = cameraSessionKey?.let { MapCameraSessionStore.get(it) }?.takeIf { it.gardenId == gardenId }
            FallbackCameraState(
                cameraSessionKey = cameraSessionKey,
                gardenId = gardenId,
                initialZoomFactor = saved?.fallbackZoomFactor ?: 1f,
                initialPanOffset = Coordinate(saved?.fallbackPanX ?: 0.0, saved?.fallbackPanY ?: 0.0),
                initialRecenterTrigger = recenterTrigger,
            )
        }
    LaunchedEffect(recenterTrigger, shapesEmpty, viewport, cameraSessionKey, gardenId) {
        val recenterPressed = recenterTrigger != state.handledRecenterTrigger
        state.handledRecenterTrigger = recenterTrigger
        val saved = cameraSessionKey?.let { MapCameraSessionStore.get(it) }?.takeIf { it.gardenId == gardenId }
        val firstShapeAdded = saved != null && !saved.hasNonEmptyShapes && !shapesEmpty
        if (recenterPressed || firstShapeAdded || cameraSessionKey == null) {
            state.resetToFit(hasNonEmptyShapes = !shapesEmpty)
        } else if (saved == null) {
            state.update(state.zoomFactor, state.panOffset, hasNonEmptyShapes = !shapesEmpty)
        }
    }
    return state
}

@Suppress("LongParameterList")
@Composable
private fun androidx.compose.foundation.layout.BoxScope.FallbackMapContent(
    projectionProvider: () -> ComposeMapProjection,
    styledShapes: List<StyledFallbackShape>,
    shapes: List<MapShape>,
    selectedShape: MapShape?,
    selectedShapeId: String?,
    interaction: FallbackMapInteraction?,
    drawMetrics: FallbackDrawMetrics,
    palette: FallbackCanvasPalette,
    basemapState: FallbackBasemapRenderState,
    hasAttribution: Boolean,
    onShapeTap: ((String) -> Unit)?,
) {
    FallbackVectorCanvas(
        projectionProvider = projectionProvider,
        styledShapes = styledShapes,
        selectedShape = selectedShape,
        interaction = interaction,
        drawMetrics = drawMetrics,
        palette = palette,
        basemapState = basemapState,
    )
    FallbackShapeLabels(
        projectionProvider = projectionProvider,
        shapes = shapes,
        selectedShapeId = selectedShapeId,
        interaction = interaction,
        onShapeTap = onShapeTap,
    )
    if (basemapState.hasLoadFailure) {
        Surface(
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = Spacing.l)
                    .testTag("garden_map_tiles_unavailable_hint"),
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = SCALE_BADGE_ALPHA),
        ) {
            Text(
                text = stringResource(R.string.map_tiles_unavailable_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.s, vertical = Spacing.xs),
            )
        }
    }
    MetricScalePill(
        modifier =
            Modifier
                .align(Alignment.BottomEnd)
                .padding(
                    end = Spacing.l,
                    bottom = if (hasAttribution) SCALE_PILL_WITH_ATTRIBUTION_BOTTOM_PADDING else Spacing.l,
                ),
    )
}

@Suppress("LongParameterList")
private fun Modifier.fallbackCanvasGestures(
    hitTolerancePx: Float,
    projectionProvider: () -> ComposeMapProjection,
    shapesProvider: () -> List<MapShape>,
    selectedProvider: () -> MapShape?,
    interactionProvider: () -> FallbackMapInteraction?,
    onShapeTapProvider: () -> ((String) -> Unit)?,
    onPanZoom: (zoomChange: Float, panDeltaPx: Offset, anchorPx: Offset?) -> Unit,
): Modifier =
    fallbackTapGestures(
        hitTolerancePx = hitTolerancePx,
        projectionProvider = projectionProvider,
        shapesProvider = shapesProvider,
        selectedProvider = selectedProvider,
        interactionProvider = interactionProvider,
        onShapeTapProvider = onShapeTapProvider,
    ).fallbackPanZoomAndDragGestures(
        hitTolerancePx = hitTolerancePx,
        projectionProvider = projectionProvider,
        selectedProvider = selectedProvider,
        interactionProvider = interactionProvider,
        onPanZoom = onPanZoom,
    )

private data class FallbackDrawMetrics(
    val density: Float,
    val selectionStrokePx: Float,
    val drawStrokePx: Float,
    val vertexRadiusPx: Float,
    val vertexBorderPx: Float,
    val plantPointRadiusPx: Float,
    val otherPointRadiusPx: Float,
    val pointOutlinePx: Float,
)

@Composable
private fun rememberDrawMetrics(density: Float): FallbackDrawMetrics =
    remember(density) {
        FallbackDrawMetrics(
            density = density,
            selectionStrokePx = SELECTION_STROKE_DP * density,
            drawStrokePx = DRAW_STROKE_DP * density,
            vertexRadiusPx = VERTEX_RADIUS_DP * density,
            vertexBorderPx = VERTEX_BORDER_DP * density,
            plantPointRadiusPx = PLANT_POINT_RADIUS_DP * density,
            otherPointRadiusPx = OTHER_POINT_RADIUS_DP * density,
            pointOutlinePx = POINT_OUTLINE_DP * density,
        )
    }

private data class StyledFallbackShape(
    val shape: MapShape,
    val fillColor: Color,
    val strokeColor: Color,
    val strokeWidthDp: Float,
)

private fun prepareStyledShapes(shapes: List<MapShape>): List<StyledFallbackShape> {
    val areas = shapes.filter { it.kind is MapShapeKind.Area }
    val objects = shapes.filter { it.kind is MapShapeKind.SpatialObject }
    val spaces = shapes.filter { it.kind is MapShapeKind.GrowingSpace }
    val plants = shapes.filter { it.kind is MapShapeKind.Plant }
    return (areas + objects + spaces + plants).map { shape ->
        val style = MapShapeStyle.forKind(shape.kind)
        StyledFallbackShape(
            shape = shape,
            fillColor = parseHexColor(style.fillColor).copy(alpha = style.fillOpacity),
            strokeColor = parseHexColor(style.strokeColor),
            strokeWidthDp = style.strokeWidth,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun FallbackVectorCanvas(
    projectionProvider: () -> ComposeMapProjection,
    styledShapes: List<StyledFallbackShape>,
    selectedShape: MapShape?,
    interaction: FallbackMapInteraction?,
    drawMetrics: FallbackDrawMetrics,
    palette: FallbackCanvasPalette,
    basemapState: FallbackBasemapRenderState,
) {
    val controller = interaction?.controller
    val drawMode = interaction?.drawMode ?: MapEditMode.SELECT
    val drawVertices = interaction?.drawVertices.orEmpty()
    val reusablePath = remember { Path() }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val projection = projectionProvider()
        if (!projection.isReady) return@Canvas
        val dragPreviewGeom =
            if (controller != null && controller.isDragging) {
                controller.inProgressGeometry()
            } else {
                null
            }
        drawFallbackBasemapTiles(basemapState, projection)
        drawMetricGrid(projection, palette)
        styledShapes.forEach { styled ->
            drawStyledShape(styled, projection, drawMetrics, palette, reusablePath)
        }
        val selectionGeometry = dragPreviewGeom ?: selectedShape?.geometry
        if (selectionGeometry != null) {
            val showVertices =
                selectedShape != null &&
                    canEditGeometry(selectedShape, drawMode, interaction?.editGeometryEnabled == true) &&
                    controller?.isDragging != true
            drawSelectionHighlight(
                geometry = selectionGeometry,
                showVertices = showVertices,
                projection = projection,
                metrics = drawMetrics,
                palette = palette,
                path = reusablePath,
            )
        }
        if (drawVertices.isNotEmpty()) {
            drawDrawModePreview(drawVertices, projection, drawMetrics, palette, reusablePath)
        }
    }
}

@Composable
private fun FallbackShapeLabels(
    projectionProvider: () -> ComposeMapProjection,
    shapes: List<MapShape>,
    selectedShapeId: String?,
    interaction: FallbackMapInteraction?,
    onShapeTap: ((String) -> Unit)?,
) {
    val centroidsById =
        remember(shapes) {
            shapes
                .mapNotNull { shape ->
                    MapEditorGeometryOps.centroidOf(shape.geometry)?.let { shape.id to it }
                }.toMap()
        }
    val controller = interaction?.controller
    val plantOffsetPx = with(LocalDensity.current) { PLANT_LABEL_OFFSET_DP.toPx() }

    Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
        shapes.forEach { shape ->
            val staticAnchor = centroidsById[shape.id] ?: return@forEach
            val offsetY = if (shape.kind is MapShapeKind.Plant) plantOffsetPx else 0f
            ShapeLabelContent(
                shape = shape,
                isSelected = shape.id == selectedShapeId,
                onShapeTap = onShapeTap,
                modifier =
                    Modifier.fallbackLabelLayout(
                        projectionProvider = projectionProvider,
                        staticAnchor = staticAnchor,
                        isSelected = shape.id == selectedShapeId,
                        controller = controller,
                        offsetY = offsetY,
                    ),
            )
        }
    }
}

private fun Modifier.fallbackLabelLayout(
    projectionProvider: () -> ComposeMapProjection,
    staticAnchor: Coordinate,
    isSelected: Boolean,
    controller: MapEditorController?,
    offsetY: Float,
): Modifier =
    layout { measurable, constraints ->
        val projection = projectionProvider()
        val worldAnchor = resolveLabelWorldAnchor(staticAnchor, isSelected, controller)
        val pt = projection.toScreen(worldAnchor)
        val targetY = pt.y + offsetY
        if (!projection.isReady || !isLabelInViewport(pt.x, targetY, projection)) {
            return@layout layout(0, 0) {}
        }
        val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
        layout(0, 0) {
            placeable.placeRelative(
                x = (pt.x - placeable.width / 2f).roundToInt(),
                y = (targetY - placeable.height / 2f).roundToInt(),
            )
        }
    }

private fun resolveLabelWorldAnchor(
    staticAnchor: Coordinate,
    isSelected: Boolean,
    controller: MapEditorController?,
): Coordinate {
    val activeDrag = isSelected && controller != null && controller.isDragging
    return if (activeDrag) {
        controller.inProgressGeometry()?.let { MapEditorGeometryOps.centroidOf(it) } ?: staticAnchor
    } else {
        staticAnchor
    }
}

private fun isLabelInViewport(
    x: Float,
    y: Float,
    projection: ComposeMapProjection,
): Boolean {
    if (!x.isFinite() || !y.isFinite()) return false
    val maxWidth = projection.canvasSize.width + LABEL_CULL_MARGIN_PX
    val maxHeight = projection.canvasSize.height + LABEL_CULL_MARGIN_PX
    return x >= -LABEL_CULL_MARGIN_PX && x <= maxWidth && y >= -LABEL_CULL_MARGIN_PX && y <= maxHeight
}

@Composable
private fun MetricScalePill(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.testTag("garden_map_scale_badge"),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface.copy(alpha = SCALE_BADGE_ALPHA),
        tonalElevation = 1.dp,
    ) {
        Text(
            text = stringResource(R.string.garden_map_grid_badge),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Spacing.s, vertical = Spacing.xs),
        )
    }
}

private fun isValidGridInput(
    projection: ComposeMapProjection,
    bounds: BoundingBox,
): Boolean =
    projection.pixelsPerMetre.isFinite() &&
        bounds.minX.isFinite() &&
        bounds.maxX.isFinite() &&
        bounds.minY.isFinite() &&
        bounds.maxY.isFinite()

private fun DrawScope.drawMetricGrid(
    projection: ComposeMapProjection,
    palette: FallbackCanvasPalette,
) {
    val bounds = projection.visibleBoundsMetres()
    if (!isValidGridInput(projection, bounds)) {
        return
    }
    val clampedMinX = bounds.minX.coerceIn(-MAX_GRID_COORD_METRES, MAX_GRID_COORD_METRES)
    val clampedMaxX = bounds.maxX.coerceIn(-MAX_GRID_COORD_METRES, MAX_GRID_COORD_METRES)
    val clampedMinY = bounds.minY.coerceIn(-MAX_GRID_COORD_METRES, MAX_GRID_COORD_METRES)
    val clampedMaxY = bounds.maxY.coerceIn(-MAX_GRID_COORD_METRES, MAX_GRID_COORD_METRES)
    val spanX = (clampedMaxX - clampedMinX).coerceAtLeast(1.0)
    val spanY = (clampedMaxY - clampedMinY).coerceAtLeast(1.0)
    val maxSpan = maxOf(spanX, spanY)
    val minStepByDensity =
        ADAPTIVE_GRID_STEPS.firstOrNull { step ->
            step * projection.pixelsPerMetre >= MIN_GRID_PIXEL_SPACING
        } ?: ADAPTIVE_GRID_STEPS.last()
    val minSafeStep = ceil(maxSpan / MAX_GRID_LINES_PER_AXIS).toLong().coerceAtLeast(MINOR_GRID_STEP_METRES.toLong())
    val minorStep = maxOf(minStepByDensity.toLong(), minSafeStep)
    val majorStep = minorStep * MAJOR_GRID_STEP_METRES.toLong()

    val startX = floor(clampedMinX / minorStep).toLong() * minorStep
    val endX = ceil(clampedMaxX / minorStep).toLong() * minorStep
    val startY = floor(clampedMinY / minorStep).toLong() * minorStep
    val endY = ceil(clampedMaxY / minorStep).toLong() * minorStep

    var x = startX
    while (x <= endX) {
        val isMajor = x % majorStep == 0L
        val screenX = projection.toScreen(Coordinate(x.toDouble(), 0.0)).x
        drawLine(
            color = if (isMajor) palette.gridMajor else palette.gridMinor,
            start = Offset(screenX, 0f),
            end = Offset(screenX, size.height),
            strokeWidth = if (isMajor) GRID_MAJOR_STROKE_PX else GRID_MINOR_STROKE_PX,
        )
        x += minorStep
    }
    var y = startY
    while (y <= endY) {
        val isMajor = y % majorStep == 0L
        val screenY = projection.toScreen(Coordinate(0.0, y.toDouble())).y
        drawLine(
            color = if (isMajor) palette.gridMajor else palette.gridMinor,
            start = Offset(0f, screenY),
            end = Offset(size.width, screenY),
            strokeWidth = if (isMajor) GRID_MAJOR_STROKE_PX else GRID_MINOR_STROKE_PX,
        )
        y += minorStep
    }
}

private fun DrawScope.drawStyledShape(
    styled: StyledFallbackShape,
    projection: ComposeMapProjection,
    metrics: FallbackDrawMetrics,
    palette: FallbackCanvasPalette,
    path: Path,
) {
    val strokePx = styled.strokeWidthDp * metrics.density
    when (val geom = styled.shape.geometry) {
        is Geometry.Polygon -> drawPolygonShape(geom.ring, styled.fillColor, styled.strokeColor, strokePx, projection, path)
        is Geometry.LineString -> drawLineShape(geom.vertices, styled.strokeColor, strokePx, projection, path)
        is Geometry.Point -> drawPointShape(geom.at, styled.shape.kind, styled.strokeColor, projection, metrics, palette)
    }
}

@Suppress("LongParameterList")
private fun DrawScope.drawPolygonShape(
    ring: List<Coordinate>,
    fillColor: Color,
    strokeColor: Color,
    strokePx: Float,
    projection: ComposeMapProjection,
    path: Path,
) {
    if (ring.size < MIN_POLYGON_VERTEX_COUNT) return
    path.reset()
    val first = projection.toScreen(ring.first())
    path.moveTo(first.x, first.y)
    for (i in 1 until ring.size) {
        val pt = projection.toScreen(ring[i])
        path.lineTo(pt.x, pt.y)
    }
    path.close()
    drawPath(path = path, color = fillColor)
    drawPath(
        path = path,
        color = strokeColor,
        style = Stroke(width = strokePx, join = StrokeJoin.Round),
    )
}

private fun DrawScope.drawLineShape(
    vertices: List<Coordinate>,
    strokeColor: Color,
    strokePx: Float,
    projection: ComposeMapProjection,
    path: Path,
) {
    if (vertices.size < 2) return
    path.reset()
    val first = projection.toScreen(vertices.first())
    path.moveTo(first.x, first.y)
    for (i in 1 until vertices.size) {
        val pt = projection.toScreen(vertices[i])
        path.lineTo(pt.x, pt.y)
    }
    drawPath(
        path = path,
        color = strokeColor,
        style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

@Suppress("LongParameterList")
private fun DrawScope.drawPointShape(
    at: Coordinate,
    kind: MapShapeKind,
    strokeColor: Color,
    projection: ComposeMapProjection,
    metrics: FallbackDrawMetrics,
    palette: FallbackCanvasPalette,
) {
    val center = projection.toScreen(at)
    if (kind is MapShapeKind.Plant) {
        drawPlantMapPin(
            center = center,
            radius = metrics.plantPointRadiusPx,
            kind = kind.iconKind(),
            isPlanned = kind.isPlanned,
            isHistorical = kind.isHistorical,
            darkTheme = palette.isDark,
        )
        return
    }
    drawCircle(color = strokeColor, radius = metrics.otherPointRadiusPx, center = center)
    drawCircle(
        color = palette.pointRing,
        radius = metrics.otherPointRadiusPx,
        center = center,
        style = Stroke(width = metrics.pointOutlinePx),
    )
}

@Suppress("LongParameterList")
private fun DrawScope.drawSelectionHighlight(
    geometry: Geometry,
    showVertices: Boolean,
    projection: ComposeMapProjection,
    metrics: FallbackDrawMetrics,
    palette: FallbackCanvasPalette,
    path: Path,
) {
    when (geometry) {
        is Geometry.Polygon -> {
            drawPolygonShape(geometry.ring, Color.Transparent, palette.selection, metrics.selectionStrokePx, projection, path)
            if (showVertices) {
                val uniqueCount = (geometry.ring.size - 1).coerceAtLeast(0)
                geometry.ring.take(uniqueCount).forEach { vertex ->
                    val center = projection.toScreen(vertex)
                    drawCircle(color = palette.pointRing, radius = metrics.vertexRadiusPx, center = center)
                    drawCircle(
                        color = palette.selection,
                        radius = metrics.vertexRadiusPx,
                        center = center,
                        style = Stroke(width = metrics.vertexBorderPx),
                    )
                }
            }
        }
        is Geometry.LineString -> {
            drawLineShape(geometry.vertices, palette.selection, metrics.selectionStrokePx, projection, path)
            if (showVertices) {
                geometry.vertices.forEach { vertex ->
                    val center = projection.toScreen(vertex)
                    drawCircle(color = palette.pointRing, radius = metrics.vertexRadiusPx, center = center)
                    drawCircle(
                        color = palette.selection,
                        radius = metrics.vertexRadiusPx,
                        center = center,
                        style = Stroke(width = metrics.vertexBorderPx),
                    )
                }
            }
        }
        is Geometry.Point -> {
            val center = projection.toScreen(geometry.at)
            drawCircle(
                color = palette.selection,
                radius = metrics.plantPointRadiusPx + metrics.vertexBorderPx,
                center = center,
                style = Stroke(width = metrics.selectionStrokePx),
            )
        }
    }
}

private fun DrawScope.drawDrawModePreview(
    vertices: List<Coordinate>,
    projection: ComposeMapProjection,
    metrics: FallbackDrawMetrics,
    palette: FallbackCanvasPalette,
    path: Path,
) {
    if (vertices.size >= 2) {
        path.reset()
        val first = projection.toScreen(vertices.first())
        path.moveTo(first.x, first.y)
        for (i in 1 until vertices.size) {
            val pt = projection.toScreen(vertices[i])
            path.lineTo(pt.x, pt.y)
        }
        drawPath(
            path = path,
            color = palette.drawPreview,
            style =
                Stroke(
                    width = metrics.drawStrokePx,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH_ON_PX, DASH_OFF_PX), 0f),
                ),
        )
    }
    vertices.forEach { vertex ->
        val center = projection.toScreen(vertex)
        drawCircle(color = palette.drawPreview, radius = metrics.vertexRadiusPx, center = center)
        drawCircle(
            color = palette.pointRing,
            radius = metrics.vertexRadiusPx,
            center = center,
            style = Stroke(width = metrics.vertexBorderPx),
        )
    }
}

@Suppress("LongParameterList")
private fun Modifier.fallbackTapGestures(
    hitTolerancePx: Float,
    projectionProvider: () -> ComposeMapProjection,
    shapesProvider: () -> List<MapShape>,
    selectedProvider: () -> MapShape?,
    interactionProvider: () -> FallbackMapInteraction?,
    onShapeTapProvider: () -> ((String) -> Unit)?,
): Modifier =
    pointerInput(hitTolerancePx) {
        detectTapGestures(
            onTap = { tapOffset ->
                val projection = projectionProvider()
                if (!projection.isReady) return@detectTapGestures
                val coord = projection.toWorld(tapOffset)
                val interaction = interactionProvider()
                if (interaction?.customTapHandler?.invoke(coord) == true) return@detectTapGestures
                if (interaction?.drawMode == MapEditMode.DRAW && selectedProvider() != null) {
                    interaction.onAddDrawVertex?.invoke(coord)
                    return@detectTapGestures
                }
                val tolMetres = (hitTolerancePx / projection.pixelsPerMetre).toDouble()
                val hits = hitTestAllShapes(shapesProvider(), coord, tolMetres)
                when {
                    hits.size > 1 && interaction?.onMultiShapeHit != null -> interaction.onMultiShapeHit.invoke(hits)
                    hits.isNotEmpty() -> onShapeTapProvider()?.invoke(hits.first())
                    selectedProvider() != null -> interaction?.onClearSelection?.invoke()
                }
            },
            onLongPress = { pressOffset ->
                handleFallbackLongPress(
                    pressOffset = pressOffset,
                    hitTolerancePx = hitTolerancePx,
                    projection = projectionProvider(),
                    selected = selectedProvider(),
                    interaction = interactionProvider(),
                )
            },
        )
    }

@Suppress("LongParameterList")
private fun Modifier.fallbackPanZoomAndDragGestures(
    hitTolerancePx: Float,
    projectionProvider: () -> ComposeMapProjection,
    selectedProvider: () -> MapShape?,
    interactionProvider: () -> FallbackMapInteraction?,
    onPanZoom: (zoomChange: Float, panDeltaPx: Offset, anchorPx: Offset?) -> Unit,
): Modifier =
    pointerInput(hitTolerancePx) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            handlePointerGestureStream(
                startPosition = down.position,
                touchSlop = viewConfiguration.touchSlop,
                hitTolerancePx = hitTolerancePx,
                projectionProvider = projectionProvider,
                selectedProvider = selectedProvider,
                interactionProvider = interactionProvider,
                onPanZoom = onPanZoom,
            )
        }
    }

private data class PointerGestureState(
    var pastSlop: Boolean = false,
    var draggingShape: Boolean = false,
)

@Suppress("LongParameterList")
private suspend fun AwaitPointerEventScope.handlePointerGestureStream(
    startPosition: Offset,
    touchSlop: Float,
    hitTolerancePx: Float,
    projectionProvider: () -> ComposeMapProjection,
    selectedProvider: () -> MapShape?,
    interactionProvider: () -> FallbackMapInteraction?,
    onPanZoom: (zoomChange: Float, panDeltaPx: Offset, anchorPx: Offset?) -> Unit,
) {
    val gesture = PointerGestureState()
    var active = true
    while (active) {
        val event = awaitPointerEvent()
        val pressedCount = event.changes.count { it.pressed }
        val interaction = interactionProvider()
        val projection = projectionProvider()
        when {
            pressedCount == 0 -> {
                if (gesture.draggingShape) commitFallbackDrag(selectedProvider(), interaction)
                active = false
            }
            pressedCount >= 2 -> {
                if (gesture.draggingShape) {
                    interaction?.controller?.cancel()
                    gesture.draggingShape = false
                }
                applyPinchZoomEvent(event, onPanZoom)
            }
            else -> {
                handleSinglePointerChange(
                    change = event.changes.firstOrNull { it.pressed },
                    gesture = gesture,
                    startPosition = startPosition,
                    touchSlop = touchSlop,
                    hitTolerancePx = hitTolerancePx,
                    projection = projection,
                    selected = selectedProvider(),
                    interaction = interaction,
                    onPanZoom = onPanZoom,
                )
            }
        }
    }
}

@Suppress("LongParameterList")
private fun handleSinglePointerChange(
    change: androidx.compose.ui.input.pointer.PointerInputChange?,
    gesture: PointerGestureState,
    startPosition: Offset,
    touchSlop: Float,
    hitTolerancePx: Float,
    projection: ComposeMapProjection,
    selected: MapShape?,
    interaction: FallbackMapInteraction?,
    onPanZoom: (zoomChange: Float, panDeltaPx: Offset, anchorPx: Offset?) -> Unit,
) {
    if (change == null) return
    val dist = hypot(change.position.x - startPosition.x, change.position.y - startPosition.y)
    if (!gesture.pastSlop && dist > touchSlop) {
        gesture.pastSlop = true
        gesture.draggingShape =
            shouldBeginShapeDrag(startPosition, hitTolerancePx, projection, selected, interaction)
    }
    if (gesture.pastSlop) {
        if (gesture.draggingShape && projection.isReady) {
            interaction?.controller?.updateDrag(projection.toWorld(change.position))
        } else {
            onPanZoom(1f, change.positionChange(), null)
        }
        change.consume()
    }
}

private fun applyPinchZoomEvent(
    event: PointerEvent,
    onPanZoom: (zoomChange: Float, panDeltaPx: Offset, anchorPx: Offset?) -> Unit,
) {
    val zoom = event.calculateZoom()
    val pan = event.calculatePan()
    val centroid = event.calculateCentroid(useCurrent = true).takeIf { it != Offset.Unspecified }
    onPanZoom(zoom, pan, centroid)
    event.changes.forEach { it.consume() }
}

private fun shouldBeginShapeDrag(
    startPosition: Offset,
    hitTolerancePx: Float,
    projection: ComposeMapProjection,
    selected: MapShape?,
    interaction: FallbackMapInteraction?,
): Boolean {
    val controller = interaction?.controller
    if (controller == null || selected == null) return false
    val canSave =
        if (interaction.drawMode == MapEditMode.MOVE) {
            interaction.onSaveTransform != null || interaction.onSaveGeometry != null
        } else {
            interaction.onSaveGeometry != null
        }
    val blocked =
        !projection.isReady ||
            !canMoveShape(selected, interaction.drawMode, interaction.editGeometryEnabled) ||
            interaction.customTapHandler != null ||
            !canSave
    if (blocked) return false
    val allowVertexDrag = canEditGeometry(selected, interaction.drawMode, interaction.editGeometryEnabled)
    tryStartSelectedShapeDrag(
        startOffset = startPosition,
        hitTolerancePx = hitTolerancePx,
        projection = projection,
        selected = selected,
        controller = controller,
        allowVertexDrag = allowVertexDrag,
    )
    return controller.isDragging
}

@Suppress("LongParameterList")
private fun tryStartSelectedShapeDrag(
    startOffset: Offset,
    hitTolerancePx: Float,
    projection: ComposeMapProjection,
    selected: MapShape,
    controller: MapEditorController,
    allowVertexDrag: Boolean,
) {
    val startCoord = projection.toWorld(startOffset)
    val vertexIndex =
        if (allowVertexDrag) {
            when (val geom = selected.geometry) {
                is Geometry.Polygon -> findNearestVertexIndex(geom, startOffset, projection, hitTolerancePx)
                is Geometry.LineString -> findNearestLineVertexIndex(geom, startOffset, projection, hitTolerancePx)
                is Geometry.Point -> null
            }
        } else {
            null
        }
    if (vertexIndex != null) {
        controller.beginVertexDrag(vertexIndex, startCoord, selected.geometry)
    } else {
        val tolMetres = (hitTolerancePx / projection.pixelsPerMetre).toDouble()
        val bodyHit =
            MapEditorGeometryOps.containsPoint(selected.geometry, startCoord) ||
                MapEditorGeometryOps.distanceToGeometry(selected.geometry, startCoord) <= tolMetres
        if (bodyHit) {
            controller.beginShapeDrag(startCoord, selected.geometry)
        }
    }
}

private fun commitFallbackDrag(
    selected: MapShape?,
    interaction: FallbackMapInteraction?,
) {
    val controller = interaction?.controller ?: return
    val committed = controller.endDrag()
    if (controller.consumeRejectedDrag()) {
        interaction.onEditRejected?.invoke()
    } else if (committed != null && selected != null && committed != selected.geometry) {
        val saveFn =
            if (interaction.drawMode == MapEditMode.MOVE) {
                interaction.onSaveTransform ?: interaction.onSaveGeometry
            } else {
                interaction.onSaveGeometry
            }
        saveFn?.invoke(selected, committed)
    }
}

private fun handleFallbackLongPress(
    pressOffset: Offset,
    hitTolerancePx: Float,
    projection: ComposeMapProjection,
    selected: MapShape?,
    interaction: FallbackMapInteraction?,
) {
    val target = selected ?: return
    if (!projection.isReady || interaction == null) return
    if (!canEditGeometry(target, interaction.drawMode, interaction.editGeometryEnabled)) return
    val saveFn = interaction.onSaveGeometry ?: return
    val rejectedFn = interaction.onEditRejected
    when (val geom = target.geometry) {
        is Geometry.Polygon -> handleFallbackPolygonLongPress(target, geom, pressOffset, hitTolerancePx, projection, saveFn, rejectedFn)
        is Geometry.LineString -> handleFallbackLineLongPress(target, geom, pressOffset, hitTolerancePx, projection, saveFn, rejectedFn)
        is Geometry.Point -> Unit
    }
}

@Suppress("LongParameterList")
private fun handleFallbackPolygonLongPress(
    selected: MapShape,
    geom: Geometry.Polygon,
    pressOffset: Offset,
    hitTolerancePx: Float,
    projection: ComposeMapProjection,
    saveFn: (MapShape, Geometry) -> Unit,
    rejectedFn: (() -> Unit)?,
) {
    val deleteIndex = findNearestVertexIndex(geom, pressOffset, projection, hitTolerancePx)
    if (deleteIndex != null) {
        MapEditorGeometryOps.deleteVertex(geom, deleteIndex)?.let { saveFn(selected, it) } ?: rejectedFn?.invoke()
        return
    }
    val edgeIndex = findNearestEdgeIndex(geom, pressOffset, projection, hitTolerancePx)
    if (edgeIndex != null) {
        MapEditorGeometryOps.insertVertexAtEdgeMidpoint(geom, edgeIndex)?.let { saveFn(selected, it) } ?: rejectedFn?.invoke()
    }
}

@Suppress("LongParameterList")
private fun handleFallbackLineLongPress(
    selected: MapShape,
    geom: Geometry.LineString,
    pressOffset: Offset,
    hitTolerancePx: Float,
    projection: ComposeMapProjection,
    saveFn: (MapShape, Geometry) -> Unit,
    rejectedFn: (() -> Unit)?,
) {
    val deleteIndex = findNearestLineVertexIndex(geom, pressOffset, projection, hitTolerancePx)
    if (deleteIndex != null) {
        MapEditorGeometryOps.deleteLineStringVertex(geom, deleteIndex)?.let { saveFn(selected, it) } ?: rejectedFn?.invoke()
        return
    }
    val segIndex = findNearestSegmentIndex(geom.vertices, pressOffset, projection, hitTolerancePx)
    if (segIndex != null) {
        MapEditorGeometryOps.insertLineStringVertexAtSegmentMidpoint(geom, segIndex)?.let { saveFn(selected, it) } ?: rejectedFn?.invoke()
    }
}

internal fun hitTestAllShapes(
    shapes: List<MapShape>,
    coord: Coordinate,
    toleranceMetres: Double,
): List<String> {
    val plants =
        shapes
            .filter { it.kind is MapShapeKind.Plant }
            .map { it to MapEditorGeometryOps.distanceToGeometry(it.geometry, coord) }
            .filter { (_, d) -> d <= toleranceMetres }
            .sortedBy { (_, d) -> d }
            .map { (shape, _) -> shape.id }
    val spacesAndObjects = shapes.filter { it.kind is MapShapeKind.GrowingSpace || it.kind is MapShapeKind.SpatialObject }
    val exactContainers =
        spacesAndObjects
            .filter { MapEditorGeometryOps.containsPoint(it.geometry, coord) }
            .map { it.id }
    val nearEdges =
        spacesAndObjects
            .map { it to MapEditorGeometryOps.distanceToGeometry(it.geometry, coord) }
            .filter { (_, d) -> d <= toleranceMetres }
            .sortedBy { (_, d) -> d }
            .map { (shape, _) -> shape.id }
    val areas = shapes.filter { it.kind is MapShapeKind.Area }
    val exactAreas =
        areas
            .filter { MapEditorGeometryOps.containsPoint(it.geometry, coord) }
            .map { it.id }
    val nearAreaEdges =
        areas
            .map { it to MapEditorGeometryOps.distanceToGeometry(it.geometry, coord) }
            .filter { (_, d) -> d <= toleranceMetres }
            .sortedBy { (_, d) -> d }
            .map { (shape, _) -> shape.id }
    return (plants + exactContainers + nearEdges + exactAreas + nearAreaEdges).distinct()
}

private fun findNearestVertexIndex(
    polygon: Geometry.Polygon,
    targetPx: Offset,
    projection: ComposeMapProjection,
    hitTolerancePx: Float,
): Int? {
    var bestIndex: Int? = null
    var bestDist = hitTolerancePx
    for (i in 0 until polygon.ring.lastIndex) {
        val screenPt = projection.toScreen(polygon.ring[i])
        val dist = hypot(screenPt.x - targetPx.x, screenPt.y - targetPx.y)
        if (dist <= bestDist) {
            bestDist = dist
            bestIndex = i
        }
    }
    return bestIndex
}

private fun findNearestLineVertexIndex(
    line: Geometry.LineString,
    targetPx: Offset,
    projection: ComposeMapProjection,
    hitTolerancePx: Float,
): Int? {
    var bestIndex: Int? = null
    var bestDist = hitTolerancePx
    line.vertices.forEachIndexed { i, vertex ->
        val screenPt = projection.toScreen(vertex)
        val dist = hypot(screenPt.x - targetPx.x, screenPt.y - targetPx.y)
        if (dist <= bestDist) {
            bestDist = dist
            bestIndex = i
        }
    }
    return bestIndex
}

private fun findNearestEdgeIndex(
    polygon: Geometry.Polygon,
    targetPx: Offset,
    projection: ComposeMapProjection,
    hitTolerancePx: Float,
): Int? = findNearestSegmentIndex(polygon.ring, targetPx, projection, hitTolerancePx)

private fun findNearestSegmentIndex(
    vertices: List<Coordinate>,
    targetPx: Offset,
    projection: ComposeMapProjection,
    hitTolerancePx: Float,
): Int? {
    var bestIndex: Int? = null
    var bestDist = hitTolerancePx
    for (i in 0 until vertices.lastIndex) {
        val a = projection.toScreen(vertices[i])
        val b = projection.toScreen(vertices[i + 1])
        val dist = pointToSegmentDistancePx(targetPx, a, b)
        if (dist <= bestDist) {
            bestDist = dist
            bestIndex = i
        }
    }
    return bestIndex
}

private fun pointToSegmentDistancePx(
    p: Offset,
    a: Offset,
    b: Offset,
): Float {
    val dx = b.x - a.x
    val dy = b.y - a.y
    val lenSq = dx * dx + dy * dy
    if (lenSq == 0f) return hypot(p.x - a.x, p.y - a.y)
    val t = (((p.x - a.x) * dx + (p.y - a.y) * dy) / lenSq).coerceIn(0f, 1f)
    return hypot(p.x - (a.x + t * dx), p.y - (a.y + t * dy))
}

private fun parseHexColor(hex: String): Color = Color(hex.toColorInt())
