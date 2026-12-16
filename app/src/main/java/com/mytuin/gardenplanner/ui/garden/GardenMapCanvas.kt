package com.mytuin.gardenplanner.ui.garden

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.ui.theme.Spacing
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.sources.GeoJsonSource

private val EDITOR_SIDE_BY_SIDE_MIN_WIDTH = 600.dp
private val EDITOR_MAX_WIDTH = 600.dp

/**
 * Interactive garden map (Steps 9f–9h) with edit overlays.
 *
 * The base map (shapes, viewport, recentre FAB, lifecycle) lives in
 * GardenShapesCanvas; this composable adds the editor-specific
 * layers, gesture handlers, and the edit control panel.
 */
@Suppress("LongParameterList")
@Composable
fun GardenMapCanvas(
    uiState: GardenMapUiState.Ready,
    editState: GardenMapEditUiState,
    onSelectShape: (String) -> Unit,
    onClearSelection: () -> Unit,
    onSaveGeometry: (MapShape, Geometry) -> Unit,
    onArchiveSelected: (MapShape) -> Unit,
    onUndoSelected: (MapShape) -> Unit,
    modifier: Modifier = Modifier,
    toolMode: MapToolMode = MapToolMode.Browse,
    onCustomMapTap: ((Coordinate) -> Boolean)? = null,
    onMultiShapeHit: ((List<String>) -> Unit)? = null,
    onAddPlantInSpace: (spaceId: String, spaceName: String) -> Unit = { _, _ -> },
    onViewGrowingSpaceDetail: (spaceId: String) -> Unit = {},
    onViewPlantInstanceDetail: (plantInstanceId: String) -> Unit = {},
    onViewSpatialObjectDetail: (spatialObjectId: String) -> Unit = {},
    onViewAreaDetail: (areaId: String) -> Unit = {},
    activeAreaFilterId: String? = null,
    onToggleAreaFilter: (areaId: String) -> Unit = {},
    onEditRejected: () -> Unit = {},
    onSaveTransform: (MapShape, Geometry) -> Unit = onSaveGeometry,
    onConsumePendingMoveMode: () -> Unit = {},
) {
    val shapesHandle = rememberShapesCanvasHandle()
    val editorSession = rememberEditorSession(editState, uiState.shapes, uiState.origin, onCustomMapTap)
    val drawState = rememberMapDrawState()
    var pendingArchiveShape by remember { mutableStateOf<MapShape?>(null) }
    var lastSelectedShapeId by remember { mutableStateOf<String?>(null) }
    val selectedShape = editState.selectedShapeId?.let { id -> uiState.shapes.firstOrNull { it.id == id } }

    LaunchedEffect(selectedShape?.id, editState.pendingEnterMoveSpaceId) {
        val currentId = selectedShape?.id
        if (currentId != lastSelectedShapeId) {
            lastSelectedShapeId = currentId
            drawState.resetForSelectionChange()
        }
        val pendingId = editState.pendingEnterMoveSpaceId
        if (pendingId != null && currentId == pendingId) {
            drawState.enterMove()
            onConsumePendingMoveMode()
        }
    }

    GardenMapCanvasHost(
        shapesHandle = shapesHandle,
        editorSession = editorSession,
        drawState = drawState,
        uiState = uiState,
        editState = editState,
        selectedShape = selectedShape,
        toolMode = toolMode,
        onSelectShape = onSelectShape,
        onClearSelection = onClearSelection,
        onSaveGeometry = onSaveGeometry,
        onSaveTransform = onSaveTransform,
        onUndoSelected = onUndoSelected,
        onRequestArchive = { pendingArchiveShape = it },
        onCustomMapTap = onCustomMapTap,
        onMultiShapeHit = onMultiShapeHit,
        onAddPlantInSpace = onAddPlantInSpace,
        onViewGrowingSpaceDetail = onViewGrowingSpaceDetail,
        onViewPlantInstanceDetail = onViewPlantInstanceDetail,
        onViewSpatialObjectDetail = onViewSpatialObjectDetail,
        onViewAreaDetail = onViewAreaDetail,
        activeAreaFilterId = activeAreaFilterId,
        onToggleAreaFilter = onToggleAreaFilter,
        onEditRejected = onEditRejected,
        modifier = modifier,
    )

    pendingArchiveShape?.let { target ->
        ArchiveMapShapeConfirmDialog(
            shape = target,
            onConfirm = {
                pendingArchiveShape = null
                onArchiveSelected(target)
            },
            onDismiss = { pendingArchiveShape = null },
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun GardenMapCanvasHost(
    shapesHandle: ShapesCanvasHandle,
    editorSession: EditorSession,
    drawState: MapDrawState,
    uiState: GardenMapUiState.Ready,
    editState: GardenMapEditUiState,
    selectedShape: MapShape?,
    toolMode: MapToolMode,
    onSelectShape: (String) -> Unit,
    onClearSelection: () -> Unit,
    onSaveGeometry: (MapShape, Geometry) -> Unit,
    onSaveTransform: (MapShape, Geometry) -> Unit,
    onUndoSelected: (MapShape) -> Unit,
    onRequestArchive: (MapShape) -> Unit,
    onCustomMapTap: ((Coordinate) -> Boolean)?,
    onMultiShapeHit: ((List<String>) -> Unit)?,
    onAddPlantInSpace: (spaceId: String, spaceName: String) -> Unit,
    onViewGrowingSpaceDetail: (spaceId: String) -> Unit,
    onViewPlantInstanceDetail: (plantInstanceId: String) -> Unit,
    onViewSpatialObjectDetail: (spatialObjectId: String) -> Unit,
    onViewAreaDetail: (areaId: String) -> Unit,
    activeAreaFilterId: String?,
    onToggleAreaFilter: (areaId: String) -> Unit,
    onEditRejected: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val actions =
        MapEditorActions(onSelectShape, onClearSelection, onSaveGeometry, onSaveTransform, onMultiShapeHit, onEditRejected)
    val controlActions =
        EditorControlActions(
            onArchiveSelected = onRequestArchive,
            onUndoSelected = onUndoSelected,
            onSaveGeometry = onSaveGeometry,
            onSaveTransform = onSaveTransform,
            onAddPlantInSpace = onAddPlantInSpace,
            onViewGrowingSpaceDetail = onViewGrowingSpaceDetail,
            onViewPlantInstanceDetail = onViewPlantInstanceDetail,
            onViewSpatialObjectDetail = onViewSpatialObjectDetail,
            onViewAreaDetail = onViewAreaDetail,
            activeAreaFilterId = activeAreaFilterId,
            onToggleAreaFilter = onToggleAreaFilter,
        )

    GardenShapesCanvas(
        handle = shapesHandle,
        shapes = uiState.shapes,
        viewport = uiState.viewport,
        origin = uiState.origin,
        modifier = modifier,
        gardenId = uiState.gardenId,
        cameraSessionKey = MapCameraSessionStore.MAIN_GARDEN_KEY,
        selectedShapeId = if (toolMode is MapToolMode.Browse) editState.selectedShapeId else null,
        onShapeTap = if (toolMode is MapToolMode.Browse && drawState.mode != MapEditMode.DRAW) onSelectShape else null,
        onMapReady = { map, mapView, style ->
            installEditorHandlers(map, mapView, style, editorSession, drawState, actions)
        },
        fallbackInteraction =
            buildFallbackInteraction(
                drawState,
                editorSession.controller,
                onCustomMapTap,
                onClearSelection,
                onSaveGeometry,
                onSaveTransform,
                onMultiShapeHit,
                onEditRejected,
            ),
    ) {
        GardenMapEditorOverlay(
            shapesHandle = shapesHandle,
            selectedShape = selectedShape,
            drawState = drawState,
            controller = editorSession.controller,
            origin = uiState.origin,
            showControls = toolMode is MapToolMode.Browse,
            isSaving = editState.isSaving,
            controlActions = controlActions,
        )
    }
}

@Suppress("LongParameterList")
private fun buildFallbackInteraction(
    drawState: MapDrawState,
    controller: MapEditorController,
    onCustomMapTap: ((Coordinate) -> Boolean)?,
    onClearSelection: () -> Unit,
    onSaveGeometry: (MapShape, Geometry) -> Unit,
    onSaveTransform: (MapShape, Geometry) -> Unit,
    onMultiShapeHit: ((List<String>) -> Unit)?,
    onEditRejected: () -> Unit,
): FallbackMapInteraction =
    FallbackMapInteraction(
        drawMode = drawState.mode,
        drawVertices = drawState.vertices,
        editGeometryEnabled = drawState.editGeometryEnabled,
        controller = controller,
        customTapHandler = onCustomMapTap,
        onClearSelection = onClearSelection,
        onAddDrawVertex = drawState::addVertex,
        onSaveGeometry = onSaveGeometry,
        onSaveTransform = onSaveTransform,
        onMultiShapeHit = onMultiShapeHit,
        onEditRejected = onEditRejected,
    )

@Suppress("LongParameterList")
@Composable
private fun BoxScope.GardenMapEditorOverlay(
    shapesHandle: ShapesCanvasHandle,
    selectedShape: MapShape?,
    drawState: MapDrawState,
    controller: MapEditorController,
    origin: Wgs84,
    showControls: Boolean,
    isSaving: Boolean,
    controlActions: EditorControlActions,
) {
    EditorSelectionEffect(
        styleRef = shapesHandle.currentStyle,
        styleVersion = shapesHandle.currentStyleVersion,
        selectedShape = selectedShape,
        mode = drawState.mode,
        editGeometryEnabled = drawState.editGeometryEnabled,
        controller = controller,
        origin = origin,
    )
    EditorDrawPreviewEffect(
        styleRef = shapesHandle.currentStyle,
        styleVersion = shapesHandle.currentStyleVersion,
        drawState = drawState,
        origin = origin,
    )
    if (showControls) {
        EditorControls(
            selectedShape = selectedShape,
            drawState = drawState,
            isSaving = isSaving,
            actions = controlActions,
        )
    }
}

private data class EditorControlActions(
    val onArchiveSelected: (MapShape) -> Unit,
    val onUndoSelected: (MapShape) -> Unit,
    val onSaveGeometry: (MapShape, Geometry) -> Unit,
    val onSaveTransform: (MapShape, Geometry) -> Unit,
    val onAddPlantInSpace: (spaceId: String, spaceName: String) -> Unit,
    val onViewGrowingSpaceDetail: (spaceId: String) -> Unit,
    val onViewPlantInstanceDetail: (plantInstanceId: String) -> Unit,
    val onViewSpatialObjectDetail: (spatialObjectId: String) -> Unit,
    val onViewAreaDetail: (areaId: String) -> Unit,
    val activeAreaFilterId: String?,
    val onToggleAreaFilter: (areaId: String) -> Unit,
)

private data class MapEditorActions(
    val onSelectShape: (String) -> Unit,
    val onClearSelection: () -> Unit,
    val onSaveGeometry: (MapShape, Geometry) -> Unit,
    val onSaveTransform: (MapShape, Geometry) -> Unit,
    val onMultiShapeHit: ((List<String>) -> Unit)? = null,
    val onEditRejected: () -> Unit = {},
)

private fun installEditorHandlers(
    map: MapLibreMap,
    mapView: MapView,
    style: Style,
    session: EditorSession,
    drawState: MapDrawState,
    actions: MapEditorActions,
) {
    MapEditorLayers.install(style)
    val bundle =
        GardenMapEditorBridge.EditorStateBundle(
            stateSupplier = { session.stateRef.value },
            drawStateSupplier = { drawState },
            shapesSupplier = { session.shapesRef.value },
            originSupplier = { session.originRef.value },
            customTapHandlerSupplier = { session.customTapHandlerRef.value },
        )
    GardenMapEditorBridge.installTapHandler(
        map = map,
        bundle = bundle,
        tapHandlers =
            GardenMapEditorBridge.TapHandlers(
                onSelect = actions.onSelectShape,
                onClearSelection = actions.onClearSelection,
                onAddDrawVertex = drawState::addVertex,
                onMultiShapeHit = actions.onMultiShapeHit,
            ),
    )
    GardenMapEditorBridge.installTouchHandler(
        mapView = mapView,
        map = map,
        controller = session.controller,
        bundle = bundle,
        onSave = actions.onSaveGeometry,
        onEditRejected = actions.onEditRejected,
        onSaveTransform = actions.onSaveTransform,
    )
    GardenMapEditorBridge.installLongPressHandler(
        map = map,
        bundle = bundle,
        onGeometryReplace = actions.onSaveGeometry,
        onEditRejected = actions.onEditRejected,
    )
}

private class EditorSession(
    val controller: MapEditorController,
) {
    var stateRef: MutableState<GardenMapEditUiState> = mutableStateOf(GardenMapEditUiState())
    var shapesRef: MutableState<List<MapShape>> = mutableStateOf(emptyList())
    var originRef: MutableState<Wgs84> = mutableStateOf(Wgs84(0.0, 0.0))
    var customTapHandlerRef: MutableState<((Coordinate) -> Boolean)?> = mutableStateOf(null)
}

@Composable
private fun rememberEditorSession(
    editState: GardenMapEditUiState,
    shapes: List<MapShape>,
    origin: Wgs84,
    onCustomMapTap: ((Coordinate) -> Boolean)?,
): EditorSession {
    val session = remember { EditorSession(MapEditorController()) }
    LaunchedEffect(editState, shapes, origin, onCustomMapTap) {
        session.stateRef.value = editState
        session.shapesRef.value = shapes
        session.originRef.value = origin
        session.customTapHandlerRef.value = onCustomMapTap
    }
    return session
}

@Suppress("LongParameterList")
@Composable
private fun EditorSelectionEffect(
    styleRef: Style?,
    styleVersion: Int,
    selectedShape: MapShape?,
    mode: MapEditMode,
    editGeometryEnabled: Boolean,
    controller: MapEditorController,
    origin: Wgs84,
) {
    LaunchedEffect(
        styleVersion,
        selectedShape?.id,
        selectedShape?.geometry,
        mode,
        editGeometryEnabled,
        origin,
        controller.isDragging,
        controller.dragCurrentMeters,
    ) {
        if (styleVersion == 0) return@LaunchedEffect
        val style = styleRef ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        runCatching {
            val geometry = controller.inProgressGeometry() ?: selectedShape?.geometry
            if (geometry != null) {
                style
                    .getSourceAs<GeoJsonSource>(MapEditorLayers.SOURCE_SELECTION)
                    ?.setGeoJson(MapEditorFeatures.selection(geometry, origin))
            } else {
                style
                    .getSourceAs<GeoJsonSource>(MapEditorLayers.SOURCE_SELECTION)
                    ?.setGeoJson(MapEditorFeatures.empty())
            }
            val showVertices =
                selectedShape != null &&
                    canEditGeometry(selectedShape, mode, editGeometryEnabled) &&
                    !controller.isDragging
            val vertexCollection =
                if (showVertices) {
                    when (geometry) {
                        is Geometry.Polygon -> MapEditorFeatures.vertices(geometry, origin)
                        is Geometry.LineString -> MapEditorFeatures.vertices(geometry, origin)
                        is Geometry.Point, null -> MapEditorFeatures.empty()
                    }
                } else {
                    MapEditorFeatures.empty()
                }
            style
                .getSourceAs<GeoJsonSource>(MapEditorLayers.SOURCE_VERTICES)
                ?.setGeoJson(vertexCollection)
        }
    }
}

@Composable
private fun EditorDrawPreviewEffect(
    styleRef: Style?,
    styleVersion: Int,
    drawState: MapDrawState,
    origin: Wgs84,
) {
    LaunchedEffect(styleVersion, drawState.vertices, origin) {
        if (styleVersion == 0) return@LaunchedEffect
        val style = styleRef ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        runCatching {
            val vertices = drawState.vertices
            val lineCollection =
                if (vertices.size >= 2) {
                    MapEditorFeatures.drawPreview(vertices, origin)
                } else {
                    MapEditorFeatures.empty()
                }
            style
                .getSourceAs<GeoJsonSource>(MapEditorLayers.SOURCE_DRAW_LINE)
                ?.setGeoJson(lineCollection)
            style
                .getSourceAs<GeoJsonSource>(MapEditorLayers.SOURCE_DRAW_VERTICES)
                ?.setGeoJson(MapEditorFeatures.drawVertices(vertices, origin))
        }
    }
}

@Composable
private fun BoxScope.EditorControls(
    selectedShape: MapShape?,
    drawState: MapDrawState,
    isSaving: Boolean,
    actions: EditorControlActions,
) {
    if (selectedShape == null) return
    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
        contentAlignment = Alignment.TopCenter,
    ) {
        val isWide = maxWidth >= EDITOR_SIDE_BY_SIDE_MIN_WIDTH
        val controlsPadding =
            if (isWide) {
                Modifier.padding(start = MAP_TOP_OVERLAY_START_PADDING, top = Spacing.l, end = Spacing.l)
            } else {
                Modifier.padding(start = Spacing.l, top = MAP_TOP_OVERLAY_START_PADDING, end = Spacing.l)
            }
        Column(
            modifier = controlsPadding.widthIn(max = EDITOR_MAX_WIDTH),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (selectedShape.kind !is MapShapeKind.Plant) {
                val isGrowingSpace = selectedShape.kind is MapShapeKind.GrowingSpace
                MapEditorControlPanel(
                    mode = drawState.mode,
                    isSaving = isSaving,
                    canCloseRing = drawState.vertices.size >= MIN_POLYGON_VERTEX_COUNT,
                    showUndo = selectedShape.kind !is MapShapeKind.Area,
                    showGeometryEditToggle = isGrowingSpace,
                    editGeometryEnabled = drawState.editGeometryEnabled,
                    callbacks = buildEditorCallbacks(selectedShape, isGrowingSpace, drawState, actions),
                )
            }
            if (drawState.mode == MapEditMode.SELECT) {
                SelectedShapeContextCard(
                    shape = selectedShape,
                    onAddPlantInSpace = actions.onAddPlantInSpace,
                    onViewGrowingSpaceDetail = actions.onViewGrowingSpaceDetail,
                    onViewPlantInstanceDetail = actions.onViewPlantInstanceDetail,
                    onDeletePlant = actions.onArchiveSelected,
                    onViewSpatialObjectDetail = actions.onViewSpatialObjectDetail,
                    onViewAreaDetail = actions.onViewAreaDetail,
                    isAreaFiltered = selectedShape.kind is MapShapeKind.Area && actions.activeAreaFilterId == selectedShape.id,
                    onToggleAreaFilter = actions.onToggleAreaFilter,
                    modifier = Modifier.padding(top = Spacing.xs),
                )
            }
        }
    }
}

private fun buildEditorCallbacks(
    selectedShape: MapShape,
    isGrowingSpace: Boolean,
    drawState: MapDrawState,
    actions: EditorControlActions,
): MapEditorCallbacks =
    MapEditorCallbacks(
        onModeChange = { mode ->
            when (mode) {
                MapEditMode.SELECT -> drawState.exitToSelect(lockGeometry = false)
                MapEditMode.MOVE -> drawState.enterMove()
                MapEditMode.DRAW -> drawState.enterDraw()
            }
        },
        onDelete = { actions.onArchiveSelected(selectedShape) },
        onUndo = { actions.onUndoSelected(selectedShape) },
        onCloseRing = {
            val polygon = drawState.buildPolygon()
            if (polygon != null) {
                actions.onSaveGeometry(selectedShape, polygon)
                drawState.exitDraw(lockGeometry = isGrowingSpace)
            }
        },
        onClearVertices = drawState::clearVertices,
        onCancelDraw = { drawState.exitDraw(lockGeometry = false) },
        onToggleEditGeometry = drawState::updateEditGeometryEnabled,
        onRotateDegrees = { degrees ->
            val rotated = MapEditorGeometryOps.rotateByDegrees(selectedShape.geometry, degrees)
            if (rotated != selectedShape.geometry) {
                actions.onSaveTransform(selectedShape, rotated)
            }
        },
        onDone = { drawState.exitToSelect(lockGeometry = true) },
    )
