package com.mytuin.gardenplanner.ui.garden

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Yard
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import java.util.concurrent.atomic.AtomicBoolean
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.MapBasemap
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.model.garden.evaluateLocationCompleteness
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.ui.components.EmptyState
import com.mytuin.gardenplanner.ui.components.ErrorState
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.util.Locale

private const val PLANT_TAP_TOLERANCE_METRES = 0.5
private const val NEAR_TARGET_TOLERANCE_METRES = 1.2
private const val MIN_SPACE_DIM_METRES = 0.2
private const val DEFAULT_SPACE_WIDTH_METRES = 2.0
private const val DEFAULT_SPACE_LENGTH_METRES = 1.0
private const val DEFAULT_AREA_WIDTH_METRES = 4.0
private const val DEFAULT_AREA_LENGTH_METRES = 3.0
internal val MAP_TOP_OVERLAY_START_PADDING = 84.dp
private val MAP_BOTTOM_END_CLEARANCE = 96.dp
private val EMPTY_BANNER_BOTTOM_PADDING = 88.dp

@Composable
fun GardenMapScreen(
    uiState: GardenMapUiState,
    filterState: MapFilterState,
    editState: GardenMapEditUiState,
    callbacks: GardenMapScreenCallbacks,
    modifier: Modifier = Modifier,
    activeGardenId: String? = null,
    gardens: List<Garden> = emptyList(),
    unplacedSpaces: List<GrowingSpace> = emptyList(),
    unplacedAreas: List<Area> = emptyList(),
    mapBasemap: MapBasemap = MapBasemap.DEFAULT,
    unitSystem: UnitSystem = UnitSystem.DEFAULT,
    transientErrorRes: Int? = null,
) {
    var showLayersSheet by rememberSaveable { mutableStateOf(false) }
    var showUnplacedSheet by rememberSaveable { mutableStateOf(false) }
    var rejectedDragNonce by remember { mutableStateOf(0) }
    var offlineClearedNonce by remember { mutableStateOf(0) }
    val offlineCacheStates = remember { mutableStateMapOf<String, OfflineCacheState>() }
    val isComposed = remember { AtomicBoolean(true) }
    DisposableEffect(Unit) {
        isComposed.set(true)
        onDispose { isComposed.set(false) }
    }
    val activeRegionKey = activeGardenId?.let { MapBasemapConfig.regionKeyFor(it, mapBasemap) }
    val offlineCacheState = activeRegionKey?.let { offlineCacheStates[it] } ?: OfflineCacheState.Idle
    val updateRegionState: (String, OfflineCacheState) -> Unit =
        remember(offlineCacheStates, isComposed) {
            { key, next ->
                if (isComposed.get()) {
                    offlineCacheStates[key] = next
                }
            }
        }
    val snackbarHostState = remember { SnackbarHostState() }
    val title = (uiState as? GardenMapUiState.Ready)?.gardenName ?: stringResource(R.string.nav_garden)
    val availableGardens = (uiState as? GardenMapUiState.Ready)?.gardens?.ifEmpty { gardens } ?: gardens
    val (readyOrigin, readyHasCoords) = resolveActiveGardenGeo(uiState, activeGardenId, availableGardens)
    val hasSuitabilityErr = (uiState as? GardenMapUiState.Ready)?.suitabilityEvaluationFailed == true
    var pendingClearKey by remember { mutableStateOf<String?>(null) }
    val basemapConfig =
        rememberBasemapSheetState(
            activeGardenId,
            mapBasemap,
            readyHasCoords,
            readyOrigin,
            offlineCacheState,
            onClearRequested = { key -> pendingClearKey = key },
            callbacks = callbacks,
        )
    val offlineClearedMsg = stringResource(R.string.map_offline_cleared_feedback)
    LaunchedEffect(offlineClearedNonce) {
        if (offlineClearedNonce > 0) {
            snackbarHostState.showSnackbar(offlineClearedMsg)
        }
    }
    GardenMapFeedbackEffects(
        editState,
        hasSuitabilityErr,
        filterState.selectedSuitabilityPlantId,
        rejectedDragNonce,
        snackbarHostState,
        callbacks,
        transientErrorRes = transientErrorRes,
    )
    OfflineCacheStatusEffect(
        showLayersSheet = showLayersSheet,
        activeGardenId = activeGardenId,
        mapBasemap = mapBasemap,
        readyHasCoords = readyHasCoords,
        pendingClearKey = pendingClearKey,
        onStateChange = updateRegionState,
        onOfflineCleared = {
            pendingClearKey = null
            offlineClearedNonce++
        },
        onClearFailed = { pendingClearKey = null },
    )
    val renderModel =
        GardenMapRenderModel(
            uiState = uiState,
            title = title,
            activeGardenId = activeGardenId,
            availableGardens = availableGardens,
            filterState = filterState,
            editState = editState,
            readyOrigin = readyOrigin,
            readyHasCoords = readyHasCoords,
            mapBasemap = mapBasemap,
            unitSystem = unitSystem,
            unplacedSpaces = unplacedSpaces,
            unplacedAreas = unplacedAreas,
            snackbarHostState = snackbarHostState,
            basemapConfig = basemapConfig,
        )
    GardenMapScreenContent(
        model = renderModel,
        callbacks = callbacks,
        showLayersSheet = showLayersSheet,
        showUnplacedSheet = showUnplacedSheet,
        onLayersSheetVisible = { showLayersSheet = it },
        onUnplacedSheetVisible = { showUnplacedSheet = it },
        onEditRejected = { rejectedDragNonce++ },
        modifier = modifier,
    )
}

private data class GardenMapRenderModel(
    val uiState: GardenMapUiState,
    val title: String,
    val activeGardenId: String?,
    val availableGardens: List<Garden>,
    val filterState: MapFilterState,
    val editState: GardenMapEditUiState,
    val readyOrigin: Wgs84,
    val readyHasCoords: Boolean,
    val mapBasemap: MapBasemap,
    val unitSystem: UnitSystem,
    val unplacedSpaces: List<GrowingSpace>,
    val unplacedAreas: List<Area>,
    val snackbarHostState: SnackbarHostState,
    val basemapConfig: BasemapSheetState,
)

@Composable
private fun GardenMapScreenContent(
    model: GardenMapRenderModel,
    callbacks: GardenMapScreenCallbacks,
    showLayersSheet: Boolean,
    showUnplacedSheet: Boolean,
    onLayersSheetVisible: (Boolean) -> Unit,
    onUnplacedSheetVisible: (Boolean) -> Unit,
    onEditRejected: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GardenMapScaffold(
        model = model,
        callbacks = callbacks,
        onOpenLayers = { onLayersSheetVisible(true) },
        onOpenUnplacedSheet = { onUnplacedSheetVisible(true) },
        onEditRejected = onEditRejected,
        modifier = modifier,
    )
    GardenMapModalSheets(
        model.uiState,
        model.filterState,
        model.unplacedSpaces,
        model.unplacedAreas,
        showLayersSheet,
        showUnplacedSheet,
        model.basemapConfig,
        { onLayersSheetVisible(false) },
        { onUnplacedSheetVisible(false) },
        callbacks,
    )
}

@Composable
private fun GardenMapScaffold(
    model: GardenMapRenderModel,
    callbacks: GardenMapScreenCallbacks,
    onOpenLayers: () -> Unit,
    onOpenUnplacedSheet: () -> Unit,
    onEditRejected: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = { GardenMapTopBar(model.title, model.activeGardenId, model.availableGardens, callbacks) },
        snackbarHost = { SnackbarHost(model.snackbarHostState) },
    ) { innerPadding ->
        GardenMapBody(
            uiState = model.uiState,
            title = model.title,
            availableGardens = model.availableGardens,
            filterState = model.filterState,
            editState = model.editState,
            callbacks = callbacks,
            activeGardenId = model.activeGardenId,
            activeGardenOrigin = model.readyOrigin,
            activeGardenHasCoords = model.readyHasCoords,
            mapBasemap = model.mapBasemap,
            unitSystem = model.unitSystem,
            unplacedSpaces = model.unplacedSpaces,
            unplacedAreas = model.unplacedAreas,
            onOpenLayers = onOpenLayers,
            onOpenUnplacedSheet = onOpenUnplacedSheet,
            onEditRejected = onEditRejected,
            modifier = Modifier.fillMaxSize().padding(innerPadding),
        )
    }
}

@Composable
private fun OfflineCacheStatusEffect(
    showLayersSheet: Boolean,
    activeGardenId: String?,
    mapBasemap: MapBasemap,
    readyHasCoords: Boolean,
    pendingClearKey: String?,
    onStateChange: (String, OfflineCacheState) -> Unit,
    onOfflineCleared: () -> Unit,
    onClearFailed: () -> Unit,
) {
    val context = LocalContext.current
    val currentPendingClearKey by rememberUpdatedState(pendingClearKey)
    LaunchedEffect(activeGardenId, mapBasemap) {
        val gardenId = activeGardenId ?: return@LaunchedEffect
        val key = MapBasemapConfig.regionKeyFor(gardenId, mapBasemap)
        MapOfflineCacheManager.stateForRegion(key).collect { state ->
            onStateChange(key, state)
            if (currentPendingClearKey == key) {
                if (state is OfflineCacheState.Idle) {
                    onOfflineCleared()
                } else if (state is OfflineCacheState.Error) {
                    onClearFailed()
                }
            }
        }
    }
    LaunchedEffect(showLayersSheet, activeGardenId, mapBasemap, readyHasCoords) {
        val gardenId = activeGardenId ?: return@LaunchedEffect
        if (showLayersSheet && readyHasCoords && mapBasemap != MapBasemap.NONE) {
            MapOfflineCacheManager.checkGardenCacheStatus(context, gardenId, mapBasemap)
        }
    }
}

private fun resolveActiveGardenGeo(
    uiState: GardenMapUiState,
    activeGardenId: String?,
    availableGardens: List<Garden>,
): Pair<Wgs84, Boolean> {
    val ready = uiState as? GardenMapUiState.Ready
    val activeGardenRecord = activeGardenId?.let { id -> availableGardens.firstOrNull { it.id == id } }
    val hasCoords =
        ready?.hasValidCoordinates
            ?: (activeGardenRecord?.evaluateLocationCompleteness()?.hasValidCoordinates == true)
    val origin =
        ready?.origin
            ?: activeGardenRecord?.let { MapShapeBuilder.originOf(it) }
            ?: Wgs84(MetresToWgs84.FALLBACK_ORIGIN_LAT, MetresToWgs84.FALLBACK_ORIGIN_LON)
    return origin to hasCoords
}

@Suppress("LongParameterList")
@Composable
private fun rememberBasemapSheetState(
    activeGardenId: String?,
    mapBasemap: MapBasemap,
    readyHasCoords: Boolean,
    readyOrigin: Wgs84,
    offlineCacheState: OfflineCacheState,
    onClearRequested: (String) -> Unit,
    callbacks: GardenMapScreenCallbacks,
): BasemapSheetState {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    return remember(
        context,
        density,
        activeGardenId,
        mapBasemap,
        readyHasCoords,
        readyOrigin,
        offlineCacheState,
        onClearRequested,
        callbacks,
    ) {
        BasemapSheetState(
            activeGardenId = activeGardenId,
            basemap = mapBasemap,
            hasValidCoordinates = readyHasCoords,
            offlineCacheState = offlineCacheState,
            onSelectBasemap = { next ->
                callbacks.onSelectBasemap(next)
            },
            onDownloadOffline = {
                activeGardenId?.let { gardenId ->
                    MapOfflineCacheManager.downloadGardenArea(
                        context = context,
                        gardenId = gardenId,
                        origin = readyOrigin,
                        basemap = mapBasemap,
                        pixelRatio = density,
                    )
                }
            },
            onClearOffline = {
                activeGardenId?.let { gardenId ->
                    val key = MapBasemapConfig.regionKeyFor(gardenId, mapBasemap)
                    onClearRequested(key)
                    MapOfflineCacheManager.clearGardenArea(
                        context = context,
                        gardenId = gardenId,
                        basemap = mapBasemap,
                        origin = readyOrigin,
                    )
                }
            },
            onSetCoordinates = { activeGardenId?.let(callbacks.onNavigateToGardenDetail) },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GardenMapTopBar(
    title: String,
    activeGardenId: String?,
    gardens: List<Garden>,
    callbacks: GardenMapScreenCallbacks,
) {
    Column {
        TopAppBar(
            title = {
                GardenSwitcherTitle(
                    title = title,
                    activeGardenId = activeGardenId,
                    gardens = gardens,
                    callbacks = callbacks,
                )
            },
            colors =
                TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            actions = { GardenMapTopBarActions(callbacks = callbacks) },
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun GardenSwitcherTitle(
    title: String,
    activeGardenId: String?,
    gardens: List<Garden>,
    callbacks: GardenMapScreenCallbacks,
) {
    if (gardens.isEmpty()) {
        Text(
            text = title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        return
    }
    var switcherExpanded by androidx.compose.runtime.saveable
        .rememberSaveable { mutableStateOf(false) }
    Box {
        Row(
            modifier =
                Modifier
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button) { switcherExpanded = true }
                    .padding(end = Spacing.xs)
                    .testTag("garden_map_switcher_trigger"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
                imageVector = Icons.Filled.ArrowDropDown,
                contentDescription = stringResource(R.string.map_switch_garden_cd),
            )
        }
        MapGardenSwitcherMenu(
            expanded = switcherExpanded,
            currentGardenId = activeGardenId,
            gardens = gardens,
            onDismiss = { switcherExpanded = false },
            onSelectGarden = { id ->
                switcherExpanded = false
                callbacks.onSelectGarden(id)
            },
            onCreateNewGarden = {
                switcherExpanded = false
                callbacks.onNavigateToCreateGarden()
            },
        )
    }
}

@Composable
private fun GardenMapTopBarActions(callbacks: GardenMapScreenCallbacks) {
    IconButton(
        onClick = callbacks.onNavigateToHistory,
        modifier = Modifier.testTag("garden_map_history_button"),
    ) {
        Icon(imageVector = Icons.Filled.History, contentDescription = stringResource(R.string.map_layers_history_action))
    }
    IconButton(
        onClick = callbacks.onNavigateToGrowingSpaces,
        modifier = Modifier.testTag("garden_map_growing_spaces_button"),
    ) {
        Icon(imageVector = Icons.Filled.Yard, contentDescription = stringResource(R.string.garden_nav_spaces_action))
    }
    IconButton(
        onClick = callbacks.onNavigateToCreateGrowingSpace,
        modifier = Modifier.testTag("garden_map_add_growing_space_button"),
    ) {
        Icon(imageVector = Icons.Filled.Add, contentDescription = stringResource(R.string.garden_nav_add_space_action))
    }
}

@Composable
private fun MapGardenSwitcherMenu(
    expanded: Boolean,
    currentGardenId: String?,
    gardens: List<Garden>,
    onDismiss: () -> Unit,
    onSelectGarden: (String) -> Unit,
    onCreateNewGarden: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        gardens.forEach { item ->
            DropdownMenuItem(
                text = { Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon =
                    if (item.id == currentGardenId) {
                        { Icon(Icons.Filled.Check, contentDescription = null) }
                    } else {
                        null
                    },
                onClick = { onSelectGarden(item.id) },
                modifier = Modifier.testTag("map_garden_switch_${item.id}"),
            )
        }
        if (gardens.isNotEmpty()) {
            HorizontalDivider()
        }
        DropdownMenuItem(
            text = { Text(stringResource(R.string.home_create_new_garden)) },
            leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) },
            onClick = onCreateNewGarden,
            modifier = Modifier.testTag("map_create_new_garden_item"),
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun GardenMapBody(
    uiState: GardenMapUiState,
    title: String,
    availableGardens: List<Garden>,
    filterState: MapFilterState,
    editState: GardenMapEditUiState,
    callbacks: GardenMapScreenCallbacks,
    activeGardenId: String?,
    activeGardenOrigin: Wgs84,
    activeGardenHasCoords: Boolean,
    mapBasemap: MapBasemap,
    unitSystem: UnitSystem,
    unplacedSpaces: List<GrowingSpace>,
    unplacedAreas: List<Area>,
    onOpenLayers: () -> Unit,
    onOpenUnplacedSheet: () -> Unit,
    onEditRejected: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val readyState: GardenMapUiState.Ready? =
        when (uiState) {
            is GardenMapUiState.Ready -> uiState
            GardenMapUiState.NoGeometries ->
                remember(
                    title,
                    availableGardens,
                    activeGardenId,
                    activeGardenOrigin,
                    activeGardenHasCoords,
                    unplacedSpaces,
                    unplacedAreas,
                ) {
                    GardenMapUiState.Ready(
                        gardenName = title,
                        origin = activeGardenOrigin,
                        shapes = emptyList(),
                        viewport = MapViewport.FALLBACK,
                        gardenId = activeGardenId,
                        gardens = availableGardens,
                        growingSpaces = unplacedSpaces,
                        unplacedSpaces = unplacedSpaces,
                        areas = unplacedAreas,
                        unplacedAreas = unplacedAreas,
                        hasValidCoordinates = activeGardenHasCoords,
                    )
                }
            GardenMapUiState.Loading,
            GardenMapUiState.NoGarden,
            GardenMapUiState.AllLayersHidden,
            GardenMapUiState.Error,
            -> null
        }

    if (readyState != null) {
        ReadyMap(
            uiState = readyState,
            filterState = filterState,
            editState = editState,
            mapBasemap = mapBasemap,
            unitSystem = unitSystem,
            callbacks = callbacks,
            onOpenLayers = onOpenLayers,
            onOpenUnplacedSheet = onOpenUnplacedSheet,
            onEditRejected = onEditRejected,
            isEmptyLayout = uiState is GardenMapUiState.NoGeometries || readyState.shapes.isEmpty(),
            modifier = modifier,
        )
    } else {
        NonMapBodyState(
            uiState = uiState,
            callbacks = callbacks,
            modifier = modifier,
        )
    }
}

@Composable
private fun NonMapBodyState(
    uiState: GardenMapUiState,
    callbacks: GardenMapScreenCallbacks,
    modifier: Modifier = Modifier,
) {
    when (uiState) {
        GardenMapUiState.Loading ->
            Box(modifier = modifier, contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        GardenMapUiState.NoGarden ->
            EmptyState(
                title = stringResource(R.string.garden_map_no_garden_title),
                description = stringResource(R.string.garden_map_no_garden_description),
                icon = Icons.Filled.Yard,
                actionLabel = stringResource(R.string.home_no_garden_action),
                onAction = callbacks.onNavigateToCreateGarden,
                modifier = modifier,
            )
        GardenMapUiState.AllLayersHidden ->
            EmptyState(
                title = stringResource(R.string.map_layers_all_hidden_title),
                description = stringResource(R.string.map_layers_all_hidden_description),
                icon = Icons.Filled.Layers,
                actionLabel = stringResource(R.string.map_layers_reset_action),
                onAction = callbacks.filterCallbacks.onReset,
                modifier = modifier,
            )
        GardenMapUiState.Error,
        GardenMapUiState.NoGeometries,
        is GardenMapUiState.Ready,
        -> ErrorState(message = stringResource(R.string.garden_map_error), onRetry = callbacks.onRetry, modifier = modifier)
    }
}

@Suppress("LongParameterList")
@Composable
private fun GardenMapModalSheets(
    uiState: GardenMapUiState,
    filterState: MapFilterState,
    unplacedSpaces: List<GrowingSpace>,
    unplacedAreas: List<Area>,
    showLayersSheet: Boolean,
    showUnplacedSheet: Boolean,
    basemapConfig: BasemapSheetState,
    onDismissLayers: () -> Unit,
    onDismissUnplaced: () -> Unit,
    callbacks: GardenMapScreenCallbacks,
) {
    val currentAreas = (uiState as? GardenMapUiState.Ready)?.areas ?: unplacedAreas
    val currentFilterOptions = (uiState as? GardenMapUiState.Ready)?.filterOptions ?: MapFilterOptions()
    val currentSuitabilityOptions = (uiState as? GardenMapUiState.Ready)?.suitabilityPlantOptions.orEmpty()
    if (showLayersSheet) {
        MapLayersSheet(
            filterState = filterState,
            onDismiss = onDismissLayers,
            onNavigateToHistory = callbacks.onNavigateToHistory,
            callbacks = callbacks.filterCallbacks,
            areas = currentAreas,
            filterOptions = currentFilterOptions,
            suitabilityPlantOptions = currentSuitabilityOptions,
            basemapState = basemapConfig,
        )
    }
    if (showUnplacedSheet) {
        val ready = uiState as? GardenMapUiState.Ready
        val currentUnplacedSpaces = ready?.unplacedSpaces ?: unplacedSpaces
        val currentUnplacedAreas = ready?.unplacedAreas ?: unplacedAreas
        val occupiedGeometries =
            ready
                ?.occupiedGeometries
                ?.ifEmpty {
                    ready.shapes.filter { it.kind !is MapShapeKind.Area }.map { it.geometry }
                }.orEmpty()
        UnplacedSpacesSheet(
            unplacedSpaces = currentUnplacedSpaces,
            onDismiss = onDismissUnplaced,
            onSelectSpaceToPlace = { space -> callbacks.onRequestPlaceSpace(space) },
            onAutoPlaceAll = { callbacks.onAutoPlaceUnplacedGeometries(currentUnplacedSpaces, occupiedGeometries) },
            unplacedAreas = currentUnplacedAreas,
            onSelectAreaToPlace = { area -> callbacks.onRequestPlaceArea(area) },
        )
    }
}

data class GardenMapScreenCallbacks(
    val onSelectShape: (String) -> Unit,
    val onClearSelection: () -> Unit,
    val onSaveGeometry: (MapShape, Geometry, List<GrowingSpace>, List<SpatialObject>) -> Unit,
    val onArchiveSelected: (MapShape) -> Unit,
    val onUndoSelected: (MapShape) -> Unit,
    val onNavigateToHistory: () -> Unit,
    val onNavigateToCreateGarden: () -> Unit = {},
    val onNavigateToGrowingSpaces: () -> Unit = {},
    val onNavigateToCreateGrowingSpace: () -> Unit = {},
    val onAddPlantAtLocation: (spaceId: String, coordX: Double, coordY: Double) -> Unit = { _, _, _ -> },
    val onNavigateToGrowingSpaceDetail: (spaceId: String) -> Unit = {},
    val onNavigateToPlantInstanceDetail: (plantInstanceId: String) -> Unit = {},
    val onNavigateToSpatialObjectDetail: (spatialObjectId: String) -> Unit = {},
    val onNavigateToAreaDetail: (areaId: String) -> Unit = {},
    val onPlaceExistingSpace: (spaceId: String, geometry: Geometry, preserveDimensions: Boolean) -> Unit = { _, _, _ -> },
    val onCreateSpaceOnMap: (
        gardenId: String?,
        name: String,
        type: GrowingSpaceType,
        geometry: Geometry,
        w: Double,
        l: Double,
        areaShapes: List<MapShape>,
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    val onPlaceExistingArea: (areaId: String, geometry: Geometry) -> Unit = { _, _ -> },
    val onCreateAreaOnMap: (gardenId: String?, name: String, type: AreaType, geometry: Geometry, description: String?) -> Unit =
        { _, _, _, _, _ -> },
    val onAutoPlaceUnplacedSpaces: (List<GrowingSpace>, List<MapShape>) -> Unit = { _, _ -> },
    val onAutoPlaceUnplacedGeometries: (List<GrowingSpace>, List<Geometry>) -> Unit = { _, _ -> },
    val onErrorHandled: () -> Unit = {},
    val pendingPlaceSpace: GrowingSpace? = null,
    val onRequestPlaceSpace: (GrowingSpace?) -> Unit = {},
    val pendingPlaceArea: Area? = null,
    val onRequestPlaceArea: (Area?) -> Unit = {},
    val onUndoArchive: (ArchivedMapShapeNotice) -> Unit = {},
    val onDismissArchiveUndo: () -> Unit = {},
    val onUndoDetachedPlant: (DetachedPlantNotice) -> Unit = {},
    val onDismissDetachedPlant: () -> Unit = {},
    val onDismissPlantsOutsideSpaceNotice: () -> Unit = {},
    val onConfirmPlantMoveSpace: (String) -> Unit = {},
    val onDismissPlantMoveSpaceChoice: () -> Unit = {},
    val onSelectGarden: (String) -> Unit = {},
    val onSaveTransform: (MapShape, Geometry, List<GrowingSpace>, List<SpatialObject>) -> Unit = onSaveGeometry,
    val onConsumePendingMoveMode: () -> Unit = {},
    val onSelectBasemap: (MapBasemap) -> Unit = {},
    val onNavigateToGardenDetail: (String) -> Unit = {},
    val onRetry: () -> Unit = {},
    val onTransientErrorHandled: () -> Unit = {},
    val filterCallbacks: MapLayersCallbacks,
)

private data class PendingPlacePlantSpaceChoice(
    val coord: Coordinate,
    val candidates: List<MapShape>,
)

private class ReadyMapInteractionState {
    var localToolMode by mutableStateOf<MapToolMode>(MapToolMode.Browse)
    var tapHint by mutableStateOf<String?>(null)
    var pendingNewSpaceCoord by mutableStateOf<Coordinate?>(null)
    var pendingNewAreaCoord by mutableStateOf<Coordinate?>(null)
    var overlapCandidateIds by mutableStateOf<List<String>>(emptyList())
    var pendingPlacePlantChoice by mutableStateOf<PendingPlacePlantSpaceChoice?>(null)
}

@Suppress("LongParameterList")
@Composable
private fun ReadyMap(
    uiState: GardenMapUiState.Ready,
    filterState: MapFilterState,
    editState: GardenMapEditUiState,
    mapBasemap: MapBasemap,
    unitSystem: UnitSystem,
    callbacks: GardenMapScreenCallbacks,
    onOpenLayers: () -> Unit,
    onOpenUnplacedSheet: () -> Unit,
    onEditRejected: () -> Unit,
    isEmptyLayout: Boolean,
    modifier: Modifier = Modifier,
) {
    val state = remember { ReadyMapInteractionState() }
    var bannerDismissed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(uiState.gardenId) {
        state.localToolMode = MapToolMode.Browse
        state.tapHint = null
        state.pendingNewSpaceCoord = null
        state.pendingNewAreaCoord = null
        state.overlapCandidateIds = emptyList()
        state.pendingPlacePlantChoice = null
    }

    val effectiveToolMode =
        callbacks.pendingPlaceSpace?.let { MapToolMode.PlaceSpace(it) }
            ?: callbacks.pendingPlaceArea?.let { MapToolMode.PlaceArea(it) }
            ?: state.localToolMode
    val otherBedHintFormat = stringResource(R.string.map_place_plant_other_bed_hint)
    val customTapHandler =
        rememberCustomTapHandler(
            effectiveToolMode = effectiveToolMode,
            uiState = uiState,
            outsideSpaceHint = stringResource(R.string.map_hint_tap_inside_space),
            otherBedHintFormat = otherBedHintFormat,
            callbacks = callbacks,
            onHintChange = { state.tapHint = it },
            onExitMode = { state.localToolMode = MapToolMode.Browse },
            onPendingNewSpace = { state.pendingNewSpaceCoord = it },
            onPendingNewArea = { state.pendingNewAreaCoord = it },
            onAmbiguousPlaceSpace = { coord, candidates ->
                state.pendingPlacePlantChoice = PendingPlacePlantSpaceChoice(coord, candidates)
            },
        )

    ReadyMapContent(
        uiState = uiState,
        filterState = filterState,
        editState = editState,
        mapBasemap = mapBasemap,
        effectiveToolMode = effectiveToolMode,
        tapHint = state.tapHint,
        showEmptyBanner = isEmptyLayout && !bannerDismissed,
        customTapHandler = customTapHandler,
        callbacks = callbacks,
        onOpenLayers = onOpenLayers,
        onOpenUnplacedSheet = onOpenUnplacedSheet,
        onEditRejected = onEditRejected,
        onDismissEmptyBanner = { bannerDismissed = true },
        onMultiShapeHit = { state.overlapCandidateIds = it },
        onToolModeChange = { nextMode ->
            state.tapHint = null
            state.localToolMode = nextMode
        },
        modifier = modifier,
    )

    ReadyMapOverlays(
        uiState = uiState,
        unitSystem = unitSystem,
        state = state,
        pendingMoveChoice = editState.pendingPlantSpaceChoice,
        callbacks = callbacks,
    )
}

@Composable
private fun ReadyMapOverlays(
    uiState: GardenMapUiState.Ready,
    unitSystem: UnitSystem,
    state: ReadyMapInteractionState,
    pendingMoveChoice: PendingPlantSpaceChoice?,
    callbacks: GardenMapScreenCallbacks,
) {
    ReadyMapOverlapAndCreateDialogs(
        uiState = uiState,
        unitSystem = unitSystem,
        overlapCandidateIds = state.overlapCandidateIds,
        pendingNewSpaceCoord = state.pendingNewSpaceCoord,
        pendingNewAreaCoord = state.pendingNewAreaCoord,
        callbacks = callbacks,
        onClearOverlap = { state.overlapCandidateIds = emptyList() },
        onClearPendingSpace = { state.pendingNewSpaceCoord = null },
        onClearPendingArea = { state.pendingNewAreaCoord = null },
        onResetToolMode = { state.localToolMode = MapToolMode.Browse },
    )
    PlantSpaceDisambiguationDialogs(
        pendingPlaceChoice = state.pendingPlacePlantChoice,
        pendingMoveChoice = pendingMoveChoice,
        onConfirmPlace = { spaceId ->
            val choice = state.pendingPlacePlantChoice ?: return@PlantSpaceDisambiguationDialogs
            state.pendingPlacePlantChoice = null
            state.tapHint = null
            state.localToolMode = MapToolMode.Browse
            callbacks.onAddPlantAtLocation(spaceId, choice.coord.x, choice.coord.y)
        },
        onDismissPlace = { state.pendingPlacePlantChoice = null },
        onConfirmMove = callbacks.onConfirmPlantMoveSpace,
        onDismissMove = callbacks.onDismissPlantMoveSpaceChoice,
    )
}

@Composable
private fun PlantSpaceDisambiguationDialogs(
    pendingPlaceChoice: PendingPlacePlantSpaceChoice?,
    pendingMoveChoice: PendingPlantSpaceChoice?,
    onConfirmPlace: (String) -> Unit,
    onDismissPlace: () -> Unit,
    onConfirmMove: (String) -> Unit,
    onDismissMove: () -> Unit,
) {
    if (pendingPlaceChoice != null) {
        val options =
            pendingPlaceChoice.candidates.mapNotNull { shape ->
                val kind = shape.kind as? MapShapeKind.GrowingSpace ?: return@mapNotNull null
                GrowingSpaceCandidateOption(id = shape.id, name = kind.name, spaceType = kind.type)
            }
        if (options.isNotEmpty()) {
            GrowingSpaceChoicePickerDialog(
                candidates = options,
                onSelectSpace = onConfirmPlace,
                onDismiss = onDismissPlace,
            )
        }
    } else if (pendingMoveChoice != null) {
        val options =
            pendingMoveChoice.candidates.map { space ->
                GrowingSpaceCandidateOption(id = space.id, name = space.name, spaceType = space.spaceType)
            }
        GrowingSpaceChoicePickerDialog(
            candidates = options,
            onSelectSpace = onConfirmMove,
            onDismiss = onDismissMove,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun ReadyMapOverlapAndCreateDialogs(
    uiState: GardenMapUiState.Ready,
    unitSystem: UnitSystem,
    overlapCandidateIds: List<String>,
    pendingNewSpaceCoord: Coordinate?,
    pendingNewAreaCoord: Coordinate?,
    callbacks: GardenMapScreenCallbacks,
    onClearOverlap: () -> Unit,
    onClearPendingSpace: () -> Unit,
    onClearPendingArea: () -> Unit,
    onResetToolMode: () -> Unit,
) {
    ReadyMapDialogs(
        shapes = uiState.shapes,
        unitSystem = unitSystem,
        overlapCandidateIds = overlapCandidateIds,
        pendingNewSpaceCoord = pendingNewSpaceCoord,
        pendingNewAreaCoord = pendingNewAreaCoord,
        onSelectOverlapShape = { selectedId ->
            onClearOverlap()
            callbacks.onSelectShape(selectedId)
        },
        onDismissOverlap = onClearOverlap,
        onConfirmNewSpace = { coord, name, type, width, length ->
            val rect = MapEditorGeometryOps.centeredRectangle(coord.x, coord.y, width, length)
            val areaShapes =
                uiState.areas.mapNotNull { area ->
                    area.geometry?.let { geom ->
                        MapShape(
                            id = area.id,
                            kind = MapShapeKind.Area(name = area.name, areaType = area.areaType),
                            geometry = geom,
                        )
                    }
                }
            callbacks.onCreateSpaceOnMap(uiState.gardenId, name, type, rect, width, length, areaShapes)
            onClearPendingSpace()
            onResetToolMode()
        },
        onDismissNewSpace = onClearPendingSpace,
        onConfirmNewArea = { coord, name, type, description, width, length ->
            val rect = MapEditorGeometryOps.centeredRectangle(coord.x, coord.y, width, length)
            callbacks.onCreateAreaOnMap(uiState.gardenId, name, type, rect, description)
            onClearPendingArea()
            onResetToolMode()
        },
        onDismissNewArea = onClearPendingArea,
    )
}

@Suppress("LongParameterList")
@Composable
private fun ReadyMapDialogs(
    shapes: List<MapShape>,
    unitSystem: UnitSystem,
    overlapCandidateIds: List<String>,
    pendingNewSpaceCoord: Coordinate?,
    pendingNewAreaCoord: Coordinate?,
    onSelectOverlapShape: (String) -> Unit,
    onDismissOverlap: () -> Unit,
    onConfirmNewSpace: (Coordinate, String, GrowingSpaceType, Double, Double) -> Unit,
    onDismissNewSpace: () -> Unit,
    onConfirmNewArea: (Coordinate, String, AreaType, String?, Double, Double) -> Unit,
    onDismissNewArea: () -> Unit,
) {
    val overlapCandidates =
        remember(overlapCandidateIds, shapes) {
            overlapCandidateIds.mapNotNull { id -> shapes.firstOrNull { it.id == id } }
        }
    if (overlapCandidates.size > 1) {
        OverlapShapePickerDialog(
            candidates = overlapCandidates,
            onSelectShape = onSelectOverlapShape,
            onDismiss = onDismissOverlap,
        )
    }
    pendingNewSpaceCoord?.let { coord ->
        QuickCreateSpaceOnMapDialog(
            onDismiss = onDismissNewSpace,
            onConfirm = { name, type, width, length ->
                onConfirmNewSpace(coord, name, type, width, length)
            },
            unitSystem = unitSystem,
        )
    }
    pendingNewAreaCoord?.let { coord ->
        QuickCreateAreaOnMapDialog(
            onDismiss = onDismissNewArea,
            onConfirm = { name, type, description, width, length ->
                onConfirmNewArea(coord, name, type, description, width, length)
            },
            unitSystem = unitSystem,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun rememberCustomTapHandler(
    effectiveToolMode: MapToolMode,
    uiState: GardenMapUiState.Ready,
    outsideSpaceHint: String,
    otherBedHintFormat: String,
    callbacks: GardenMapScreenCallbacks,
    onHintChange: (String?) -> Unit,
    onExitMode: () -> Unit,
    onPendingNewSpace: (Coordinate) -> Unit,
    onPendingNewArea: (Coordinate) -> Unit,
    onAmbiguousPlaceSpace: (Coordinate, List<MapShape>) -> Unit,
): ((Coordinate) -> Boolean)? =
    remember(
        effectiveToolMode,
        uiState.growingSpaces,
        uiState.shapes,
        outsideSpaceHint,
        otherBedHintFormat,
        callbacks,
        onHintChange,
        onExitMode,
        onPendingNewSpace,
        onPendingNewArea,
        onAmbiguousPlaceSpace,
    ) {
        when (effectiveToolMode) {
            MapToolMode.Browse -> null
            is MapToolMode.PlacePlant ->
                { tappedCoord ->
                    val unfilteredSpaceShapes = unfilteredGrowingSpaceShapes(uiState.growingSpaces)
                    handlePlacePlantTap(
                        tappedCoord = tappedCoord,
                        mode = effectiveToolMode,
                        shapes = unfilteredSpaceShapes.ifEmpty { uiState.shapes },
                        outsideSpaceHint = outsideSpaceHint,
                        otherBedHintFormat = otherBedHintFormat,
                        onHintChange = onHintChange,
                        onExitMode = onExitMode,
                        onAmbiguousPlaceSpace = onAmbiguousPlaceSpace,
                        onAddPlantAtLocation = callbacks.onAddPlantAtLocation,
                    )
                }
            is MapToolMode.PlaceSpace ->
                { tappedCoord ->
                    val space = effectiveToolMode.space
                    val hasManualDims = GardenMapEditViewModel.hasManualDimensions(space)
                    callbacks.onPlaceExistingSpace(space.id, resolvePlaceSpaceGeometry(space, tappedCoord), hasManualDims)
                    callbacks.onRequestPlaceSpace(null)
                    onExitMode()
                    onHintChange(null)
                    true
                }
            MapToolMode.PlaceNewSpace ->
                { tappedCoord ->
                    onPendingNewSpace(tappedCoord)
                    onHintChange(null)
                    true
                }
            is MapToolMode.PlaceArea ->
                { tappedCoord ->
                    val rect =
                        MapEditorGeometryOps.centeredRectangle(
                            tappedCoord.x,
                            tappedCoord.y,
                            DEFAULT_AREA_WIDTH_METRES,
                            DEFAULT_AREA_LENGTH_METRES,
                        )
                    callbacks.onPlaceExistingArea(effectiveToolMode.area.id, rect)
                    callbacks.onRequestPlaceArea(null)
                    onExitMode()
                    onHintChange(null)
                    true
                }
            MapToolMode.PlaceNewArea ->
                { tappedCoord ->
                    onPendingNewArea(tappedCoord)
                    onHintChange(null)
                    true
                }
        }
    }

private fun resolvePlaceSpaceGeometry(
    space: GrowingSpace,
    tappedCoord: Coordinate,
): Geometry {
    val diameter = space.diameterMetres?.takeIf { it.isFinite() && it > MIN_SPACE_DIM_METRES }
    val explicitW = space.widthMetres?.takeIf { it.isFinite() && it > MIN_SPACE_DIM_METRES }
    val explicitL = space.lengthMetres?.takeIf { it.isFinite() && it > MIN_SPACE_DIM_METRES }
    return if (diameter != null && explicitW == null && explicitL == null) {
        MapEditorGeometryOps.circlePolygon(tappedCoord.x, tappedCoord.y, diameter)
    } else {
        MapEditorGeometryOps.centeredRectangle(
            tappedCoord.x,
            tappedCoord.y,
            explicitW ?: diameter ?: DEFAULT_SPACE_WIDTH_METRES,
            explicitL ?: diameter ?: DEFAULT_SPACE_LENGTH_METRES,
        )
    }
}

@Suppress("LongParameterList")
private fun handlePlacePlantTap(
    tappedCoord: Coordinate,
    mode: MapToolMode.PlacePlant,
    shapes: List<MapShape>,
    outsideSpaceHint: String,
    otherBedHintFormat: String,
    onHintChange: (String?) -> Unit,
    onExitMode: () -> Unit,
    onAmbiguousPlaceSpace: (Coordinate, List<MapShape>) -> Unit,
    onAddPlantAtLocation: (spaceId: String, coordX: Double, coordY: Double) -> Unit,
): Boolean {
    val hitSpaces =
        MapEditorGeometryOps.findSpacesAtPoint(
            point = tappedCoord,
            shapes = shapes,
            toleranceMetres = PLANT_TAP_TOLERANCE_METRES,
        )
    val targetId = mode.targetSpaceId
    if (hitSpaces.size > 1) {
        if (targetId != null && hitSpaces.any { it.id == targetId }) {
            onHintChange(null)
            onExitMode()
            onAddPlantAtLocation(targetId, tappedCoord.x, tappedCoord.y)
            return true
        }
        onHintChange(null)
        onAmbiguousPlaceSpace(tappedCoord, hitSpaces)
        return true
    }
    val hitSpace = hitSpaces.singleOrNull()
    if (targetId != null && hitSpace != null && hitSpace.id != targetId) {
        val targetLabel =
            mode.targetSpaceName ?: (shapes.firstOrNull { it.id == targetId }?.kind as? MapShapeKind.GrowingSpace)?.name.orEmpty()
        onHintChange(String.format(Locale.getDefault(), otherBedHintFormat, targetLabel))
        return true
    }
    val resolvedId =
        when {
            hitSpace != null -> hitSpace.id
            targetId != null -> {
                val targetShape = shapes.firstOrNull { it.id == targetId }
                val near =
                    targetShape != null &&
                        MapEditorGeometryOps.distanceToGeometry(targetShape.geometry, tappedCoord) <=
                        NEAR_TARGET_TOLERANCE_METRES
                if (near) targetId else null
            }
            else -> null
        }
    if (resolvedId != null) {
        onHintChange(null)
        onExitMode()
        onAddPlantAtLocation(resolvedId, tappedCoord.x, tappedCoord.y)
    } else {
        onHintChange(outsideSpaceHint)
    }
    return true
}

@Suppress("LongParameterList")
@Composable
private fun ReadyMapContent(
    uiState: GardenMapUiState.Ready,
    filterState: MapFilterState,
    editState: GardenMapEditUiState,
    mapBasemap: MapBasemap,
    effectiveToolMode: MapToolMode,
    tapHint: String?,
    showEmptyBanner: Boolean,
    customTapHandler: ((Coordinate) -> Boolean)?,
    callbacks: GardenMapScreenCallbacks,
    onOpenLayers: () -> Unit,
    onOpenUnplacedSheet: () -> Unit,
    onEditRejected: () -> Unit,
    onDismissEmptyBanner: () -> Unit,
    onMultiShapeHit: (List<String>) -> Unit,
    onToolModeChange: (MapToolMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        GardenMapCanvas(
            uiState = uiState,
            editState = editState,
            onSelectShape = callbacks.onSelectShape,
            onClearSelection = callbacks.onClearSelection,
            onSaveGeometry = { shape, geom ->
                callbacks.onSaveGeometry(shape, geom, uiState.growingSpaces, uiState.spatialObjects)
            },
            onArchiveSelected = callbacks.onArchiveSelected,
            onUndoSelected = callbacks.onUndoSelected,
            toolMode = effectiveToolMode,
            onCustomMapTap = customTapHandler,
            onMultiShapeHit = onMultiShapeHit,
            onAddPlantInSpace = { spaceId, spaceName ->
                callbacks.onClearSelection()
                onToolModeChange(MapToolMode.PlacePlant(targetSpaceId = spaceId, targetSpaceName = spaceName))
            },
            onViewGrowingSpaceDetail = callbacks.onNavigateToGrowingSpaceDetail,
            onViewPlantInstanceDetail = callbacks.onNavigateToPlantInstanceDetail,
            onViewSpatialObjectDetail = callbacks.onNavigateToSpatialObjectDetail,
            onViewAreaDetail = callbacks.onNavigateToAreaDetail,
            activeAreaFilterId = filterState.selectedAreaId,
            onToggleAreaFilter = { areaId ->
                val next = if (filterState.selectedAreaId == areaId) null else areaId
                callbacks.filterCallbacks.onSelectAreaFilter(next)
            },
            onEditRejected = onEditRejected,
            onSaveTransform = { shape, geom ->
                callbacks.onSaveTransform(shape, geom, uiState.growingSpaces, uiState.spatialObjects)
            },
            onConsumePendingMoveMode = callbacks.onConsumePendingMoveMode,
            mapBasemap = mapBasemap,
            modifier = Modifier.fillMaxSize(),
        )
        ReadyMapHudOverlays(
            uiState = uiState,
            filterState = filterState,
            editState = editState,
            mapBasemap = mapBasemap,
            effectiveToolMode = effectiveToolMode,
            tapHint = tapHint,
            showEmptyBanner = showEmptyBanner,
            callbacks = callbacks,
            onOpenLayers = onOpenLayers,
            onOpenUnplacedSheet = onOpenUnplacedSheet,
            onDismissEmptyBanner = onDismissEmptyBanner,
            onToolModeChange = onToolModeChange,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun androidx.compose.foundation.layout.BoxScope.ReadyMapHudOverlays(
    uiState: GardenMapUiState.Ready,
    filterState: MapFilterState,
    editState: GardenMapEditUiState,
    mapBasemap: MapBasemap,
    effectiveToolMode: MapToolMode,
    tapHint: String?,
    showEmptyBanner: Boolean,
    callbacks: GardenMapScreenCallbacks,
    onOpenLayers: () -> Unit,
    onOpenUnplacedSheet: () -> Unit,
    onDismissEmptyBanner: () -> Unit,
    onToolModeChange: (MapToolMode) -> Unit,
) {
    MapLayersFab(
        showBadge = !filterState.isDefault,
        onClick = onOpenLayers,
        modifier = Modifier.align(Alignment.TopStart).padding(Spacing.l),
    )
    if (effectiveToolMode is MapToolMode.Browse && editState.selectedShapeId == null) {
        ReadyMapOverlayLegendAndChips(
            filterState = filterState,
            overlayLegend = uiState.overlayLegend,
            areas = uiState.areas,
            filterOptions = uiState.filterOptions,
            filterCallbacks = callbacks.filterCallbacks,
            suitabilityPlantOptions = uiState.suitabilityPlantOptions,
        )
    }
    ReadyMapToolOverlays(
        uiState = uiState,
        editState = editState,
        effectiveToolMode = effectiveToolMode,
        tapHint = tapHint,
        showEmptyBanner = showEmptyBanner,
        showBasemapCoordsPrompt =
            mapBasemap != MapBasemap.NONE && !uiState.hasValidCoordinates && uiState.gardenId != null,
        onSetBasemapCoordinates = { uiState.gardenId?.let(callbacks.onNavigateToGardenDetail) },
        onStartPlacePlant = { onToolModeChange(MapToolMode.PlacePlant()) },
        onStartPlaceNewSpace = { onToolModeChange(MapToolMode.PlaceNewSpace) },
        onStartPlaceNewArea = { onToolModeChange(MapToolMode.PlaceNewArea) },
        onOpenUnplacedSheet = onOpenUnplacedSheet,
        onAutoPlaceAll = {
            val occupied =
                uiState.occupiedGeometries.ifEmpty {
                    uiState.shapes.filter { it.kind !is MapShapeKind.Area }.map { it.geometry }
                }
            callbacks.onAutoPlaceUnplacedGeometries(uiState.unplacedSpaces, occupied)
        },
        onDismissEmptyBanner = onDismissEmptyBanner,
        onAddPlantAtLocation = { id, x, y ->
            onToolModeChange(MapToolMode.Browse)
            callbacks.onAddPlantAtLocation(id, x, y)
        },
        onCancelMode = {
            callbacks.onRequestPlaceSpace(null)
            callbacks.onRequestPlaceArea(null)
            onToolModeChange(MapToolMode.Browse)
        },
    )
}

@Suppress("LongParameterList")
@Composable
private fun androidx.compose.foundation.layout.BoxScope.ReadyMapToolOverlays(
    uiState: GardenMapUiState.Ready,
    editState: GardenMapEditUiState,
    effectiveToolMode: MapToolMode,
    tapHint: String?,
    showEmptyBanner: Boolean,
    showBasemapCoordsPrompt: Boolean,
    onSetBasemapCoordinates: () -> Unit,
    onStartPlacePlant: () -> Unit,
    onStartPlaceNewSpace: () -> Unit,
    onStartPlaceNewArea: () -> Unit,
    onOpenUnplacedSheet: () -> Unit,
    onAutoPlaceAll: () -> Unit,
    onDismissEmptyBanner: () -> Unit,
    onAddPlantAtLocation: (spaceId: String, coordX: Double, coordY: Double) -> Unit,
    onCancelMode: () -> Unit,
) {
    val overlayPadding = Modifier.padding(start = MAP_TOP_OVERLAY_START_PADDING, top = Spacing.l, end = Spacing.l)
    if (effectiveToolMode is MapToolMode.Browse && editState.selectedShapeId == null) {
        MapQuickToolsBar(
            unplacedCount = uiState.unplacedSpaces.size + uiState.unplacedAreas.size,
            onStartPlacePlant = onStartPlacePlant,
            onStartPlaceNewSpace = onStartPlaceNewSpace,
            onStartPlaceNewArea = onStartPlaceNewArea,
            onOpenUnplacedSheet = onOpenUnplacedSheet,
            modifier = Modifier.align(Alignment.TopEnd).then(overlayPadding),
        )
        if (showEmptyBanner || showBasemapCoordsPrompt) {
            Column(
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(start = Spacing.l, end = Spacing.l, bottom = EMPTY_BANNER_BOTTOM_PADDING),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (showBasemapCoordsPrompt) {
                    BasemapCoordsPromptChip(onSetCoordinates = onSetBasemapCoordinates)
                }
                if (showEmptyBanner) {
                    EmptyGardenMapBanner(
                        unplacedCount = uiState.unplacedSpaces.size + uiState.unplacedAreas.size,
                        onTapToAddBed = onStartPlaceNewSpace,
                        onAutoPlaceAll = onAutoPlaceAll,
                        onDismiss = onDismissEmptyBanner,
                    )
                }
            }
        }
    }
    if (effectiveToolMode !is MapToolMode.Browse) {
        val targetCenterAction =
            (effectiveToolMode as? MapToolMode.PlacePlant)?.targetSpaceId?.let { spaceId ->
                {
                    val geometry =
                        uiState.growingSpaces.firstOrNull { it.id == spaceId }?.geometry
                            ?: uiState.shapes.firstOrNull { it.id == spaceId }?.geometry
                    val center = geometry?.let { MapEditorGeometryOps.centroidOf(it) }
                    if (center != null) {
                        onCancelMode()
                        onAddPlantAtLocation(spaceId, center.x, center.y)
                    }
                }
            }
        ToolModeInstructionBanner(
            toolMode = effectiveToolMode,
            hintMessage = tapHint,
            onPlaceAtCenter = targetCenterAction,
            onCancel = onCancelMode,
            modifier = Modifier.align(Alignment.TopCenter).then(overlayPadding),
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.ReadyMapOverlayLegendAndChips(
    filterState: MapFilterState,
    overlayLegend: List<MapOverlayLegendItem>,
    areas: List<Area>,
    filterOptions: MapFilterOptions,
    filterCallbacks: MapLayersCallbacks,
    suitabilityPlantOptions: List<MapFilterOption> = emptyList(),
) {
    Column(
        modifier =
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = Spacing.l, end = MAP_BOTTOM_END_CLEARANCE, bottom = Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        val selectedSuitabilityName =
            filterState.selectedSuitabilityPlantId?.let { id ->
                suitabilityPlantOptions.firstOrNull { it.id == id }?.label
            }
        MapThematicLegendCard(
            overlay = filterState.activeOverlay,
            items = overlayLegend,
            selectedSuitabilityPlantName = selectedSuitabilityName,
            onClearOverlay = { filterCallbacks.onSelectOverlay(MapThematicOverlay.NONE) },
        )
        if (!filterState.isDefault) {
            MapActiveFiltersStrip(
                filterState = filterState,
                callbacks = filterCallbacks,
                areas = areas,
                filterOptions = filterOptions,
                suitabilityPlantOptions = suitabilityPlantOptions,
            )
        }
    }
}

private fun unfilteredGrowingSpaceShapes(growingSpaces: List<GrowingSpace>): List<MapShape> =
    growingSpaces.mapNotNull { space ->
        val geom = space.geometry ?: return@mapNotNull null
        MapShape(
            id = space.id,
            kind =
                MapShapeKind.GrowingSpace(
                    type = space.spaceType,
                    plantNames = emptyList(),
                    name = space.name,
                    areaId = space.areaId,
                ),
            geometry = geom,
        )
    }

@Composable
private fun BasemapCoordsPromptChip(
    onSetCoordinates: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.testTag("map_basemap_coords_banner"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer,
        shadowElevation = Spacing.xs,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.m, vertical = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            Text(
                text = stringResource(R.string.map_basemap_coords_banner),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f, fill = false),
            )
            TextButton(
                onClick = onSetCoordinates,
                modifier = Modifier.testTag("map_basemap_coords_banner_action"),
            ) {
                Text(stringResource(R.string.map_basemap_set_coords_action))
            }
        }
    }
}
