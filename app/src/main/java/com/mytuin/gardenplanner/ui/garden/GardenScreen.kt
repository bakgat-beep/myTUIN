package com.mytuin.gardenplanner.ui.garden

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType

@Suppress("LongParameterList")
@Composable
fun GardenScreen(
    onNavigateToHistory: () -> Unit,
    onNavigateToCreateGarden: () -> Unit = {},
    onNavigateToGrowingSpaces: () -> Unit = {},
    onNavigateToCreateGrowingSpace: () -> Unit = {},
    onAddPlantAtLocation: (spaceId: String, coordX: Double, coordY: Double) -> Unit = { _, _, _ -> },
    onNavigateToGrowingSpaceDetail: (spaceId: String) -> Unit = {},
    onNavigateToPlantInstanceDetail: (plantInstanceId: String) -> Unit = {},
    onNavigateToSpatialObjectDetail: (spatialObjectId: String) -> Unit = {},
    onNavigateToAreaDetail: (areaId: String) -> Unit = {},
    onNavigateToGardenDetail: (gardenId: String) -> Unit = {},
    onSelectionContextChanged: (spaceId: String?, plantInstanceId: String?) -> Unit = { _, _ -> },
    createdSpaceIdToMove: String? = null,
    onCreatedSpaceIdHandled: () -> Unit = {},
    focusAreaId: String? = null,
    onFocusAreaIdHandled: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: GardenMapViewModel = hiltViewModel(),
    editViewModel: GardenMapEditViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val filterState by viewModel.filterState.collectAsStateWithLifecycle()
    val editState by editViewModel.uiState.collectAsStateWithLifecycle()
    val activeGardenId by viewModel.activeGardenId.collectAsStateWithLifecycle()
    val gardens by viewModel.gardens.collectAsStateWithLifecycle()
    val unplacedSpaces by viewModel.unplacedSpaces.collectAsStateWithLifecycle()
    val unplacedAreas by viewModel.unplacedAreas.collectAsStateWithLifecycle()
    val mapBasemap by viewModel.mapBasemap.collectAsStateWithLifecycle()
    val unitSystem by viewModel.unitSystem.collectAsStateWithLifecycle()
    val transientErrorRes by viewModel.transientErrorRes.collectAsStateWithLifecycle()
    var pendingPlaceSpaceId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingPlaceAreaId by rememberSaveable { mutableStateOf<String?>(null) }
    val pendingPlaceSpace =
        remember(pendingPlaceSpaceId, unplacedSpaces) {
            pendingPlaceSpaceId?.let { id -> unplacedSpaces.firstOrNull { it.id == id } }
        }
    val pendingPlaceArea =
        remember(pendingPlaceAreaId, unplacedAreas) {
            pendingPlaceAreaId?.let { id -> unplacedAreas.firstOrNull { it.id == id } }
        }

    GardenScreenEffects(
        activeGardenId = activeGardenId,
        focusAreaId = focusAreaId,
        onFocusAreaIdHandled = onFocusAreaIdHandled,
        createdSpaceIdToMove = createdSpaceIdToMove,
        onCreatedSpaceIdHandled = onCreatedSpaceIdHandled,
        selectedShapeId = editState.selectedShapeId,
        uiState = uiState,
        viewModel = viewModel,
        editViewModel = editViewModel,
        onClearPendingPlacement = {
            pendingPlaceSpaceId = null
            pendingPlaceAreaId = null
        },
        onSelectionContextChanged = onSelectionContextChanged,
    )

    val filterCallbacks = rememberFilterCallbacks(viewModel)
    val callbacks =
        rememberScreenCallbacks(
            viewModel = viewModel,
            editViewModel = editViewModel,
            filterCallbacks = filterCallbacks,
            pendingPlaceSpace = pendingPlaceSpace,
            onRequestPlaceSpace = { space -> pendingPlaceSpaceId = space?.id },
            pendingPlaceArea = pendingPlaceArea,
            onRequestPlaceArea = { area -> pendingPlaceAreaId = area?.id },
            onNavigateToHistory = onNavigateToHistory,
            onNavigateToCreateGarden = onNavigateToCreateGarden,
            onNavigateToGrowingSpaces = onNavigateToGrowingSpaces,
            onNavigateToCreateGrowingSpace = onNavigateToCreateGrowingSpace,
            onAddPlantAtLocation = onAddPlantAtLocation,
            onNavigateToGrowingSpaceDetail = onNavigateToGrowingSpaceDetail,
            onNavigateToPlantInstanceDetail = onNavigateToPlantInstanceDetail,
            onNavigateToSpatialObjectDetail = onNavigateToSpatialObjectDetail,
            onNavigateToAreaDetail = onNavigateToAreaDetail,
            onNavigateToGardenDetail = onNavigateToGardenDetail,
        )

    GardenMapScreen(
        uiState = uiState,
        filterState = filterState,
        editState = editState,
        callbacks = callbacks,
        activeGardenId = activeGardenId,
        gardens = gardens,
        unplacedSpaces = unplacedSpaces,
        unplacedAreas = unplacedAreas,
        mapBasemap = mapBasemap,
        unitSystem = unitSystem,
        transientErrorRes = transientErrorRes,
        modifier = modifier,
    )
}

@Composable
private fun rememberFilterCallbacks(viewModel: GardenMapViewModel): MapLayersCallbacks =
    remember(viewModel) {
        MapLayersCallbacks(
            onShowAreasChange = viewModel::setShowAreas,
            onShowGrowingSpacesChange = viewModel::setShowGrowingSpaces,
            onShowSpatialObjectsChange = viewModel::setShowSpatialObjects,
            onShowPlantsChange = viewModel::setShowPlants,
            onToggleGrowingSpaceType = viewModel::toggleHiddenGrowingSpaceType,
            onToggleInfrastructureType = viewModel::toggleHiddenInfrastructureType,
            onReset = viewModel::resetFilters,
            onShowPlannedPlantsChange = viewModel::setShowPlannedPlants,
            onShowActivePlantsChange = viewModel::setShowActivePlants,
            onShowHistoricalPlantsChange = viewModel::setShowHistoricalPlants,
            onSelectOverlay = viewModel::setThematicOverlay,
            onSelectSuitabilityPlant = viewModel::selectSuitabilityPlant,
            onSelectAreaFilter = viewModel::selectAreaFilter,
            onSelectPlantFilter = viewModel::selectPlantFilter,
            onSelectPlantFamilyFilter = viewModel::selectPlantFamilyFilter,
            onSelectCultivarFilter = viewModel::selectCultivarFilter,
            onSelectSeasonFilter = viewModel::selectSeasonFilter,
        )
    }

@Suppress("LongParameterList")
@Composable
private fun rememberScreenCallbacks(
    viewModel: GardenMapViewModel,
    editViewModel: GardenMapEditViewModel,
    filterCallbacks: MapLayersCallbacks,
    pendingPlaceSpace: GrowingSpace?,
    onRequestPlaceSpace: (GrowingSpace?) -> Unit,
    pendingPlaceArea: Area?,
    onRequestPlaceArea: (Area?) -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToCreateGarden: () -> Unit,
    onNavigateToGrowingSpaces: () -> Unit,
    onNavigateToCreateGrowingSpace: () -> Unit,
    onAddPlantAtLocation: (spaceId: String, coordX: Double, coordY: Double) -> Unit,
    onNavigateToGrowingSpaceDetail: (spaceId: String) -> Unit,
    onNavigateToPlantInstanceDetail: (plantInstanceId: String) -> Unit,
    onNavigateToSpatialObjectDetail: (spatialObjectId: String) -> Unit,
    onNavigateToAreaDetail: (areaId: String) -> Unit,
    onNavigateToGardenDetail: (gardenId: String) -> Unit,
): GardenMapScreenCallbacks {
    val defaultGardenName = stringResource(R.string.garden_default_name)
    return remember(
        viewModel,
        editViewModel,
        filterCallbacks,
        onNavigateToHistory,
        onNavigateToCreateGarden,
        onNavigateToGrowingSpaces,
        onNavigateToCreateGrowingSpace,
        onAddPlantAtLocation,
        onNavigateToGrowingSpaceDetail,
        onNavigateToPlantInstanceDetail,
        onNavigateToSpatialObjectDetail,
        onNavigateToAreaDetail,
        onNavigateToGardenDetail,
        pendingPlaceSpace,
        pendingPlaceArea,
        defaultGardenName,
    ) {
        createGardenMapScreenCallbacks(
            viewModel = viewModel,
            editViewModel = editViewModel,
            filterCallbacks = filterCallbacks,
            pendingPlaceSpace = pendingPlaceSpace,
            onRequestPlaceSpace = onRequestPlaceSpace,
            pendingPlaceArea = pendingPlaceArea,
            onRequestPlaceArea = onRequestPlaceArea,
            onNavigateToHistory = onNavigateToHistory,
            onNavigateToCreateGarden = onNavigateToCreateGarden,
            onNavigateToGrowingSpaces = onNavigateToGrowingSpaces,
            onNavigateToCreateGrowingSpace = onNavigateToCreateGrowingSpace,
            onAddPlantAtLocation = onAddPlantAtLocation,
            onNavigateToGrowingSpaceDetail = onNavigateToGrowingSpaceDetail,
            onNavigateToPlantInstanceDetail = onNavigateToPlantInstanceDetail,
            onNavigateToSpatialObjectDetail = onNavigateToSpatialObjectDetail,
            onNavigateToAreaDetail = onNavigateToAreaDetail,
            onNavigateToGardenDetail = onNavigateToGardenDetail,
            defaultGardenName = defaultGardenName,
        )
    }
}

@Suppress("LongParameterList")
private fun createGardenMapScreenCallbacks(
    viewModel: GardenMapViewModel,
    editViewModel: GardenMapEditViewModel,
    filterCallbacks: MapLayersCallbacks,
    pendingPlaceSpace: GrowingSpace?,
    onRequestPlaceSpace: (GrowingSpace?) -> Unit,
    pendingPlaceArea: Area?,
    onRequestPlaceArea: (Area?) -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToCreateGarden: () -> Unit,
    onNavigateToGrowingSpaces: () -> Unit,
    onNavigateToCreateGrowingSpace: () -> Unit,
    onAddPlantAtLocation: (spaceId: String, coordX: Double, coordY: Double) -> Unit,
    onNavigateToGrowingSpaceDetail: (spaceId: String) -> Unit,
    onNavigateToPlantInstanceDetail: (plantInstanceId: String) -> Unit,
    onNavigateToSpatialObjectDetail: (spatialObjectId: String) -> Unit,
    onNavigateToAreaDetail: (areaId: String) -> Unit,
    onNavigateToGardenDetail: (gardenId: String) -> Unit,
    defaultGardenName: String,
): GardenMapScreenCallbacks =
    GardenMapScreenCallbacks(
        onSelectShape = editViewModel::selectShape,
        onClearSelection = editViewModel::clearSelection,
        onSaveGeometry = { shape, geometry, spaces, objects ->
            editViewModel.saveGeometry(shape, geometry, spaces, spatialObjects = objects)
        },
        onArchiveSelected = editViewModel::archiveSelected,
        onUndoSelected = editViewModel::undoLastEdit,
        onNavigateToHistory = onNavigateToHistory,
        onNavigateToCreateGarden = onNavigateToCreateGarden,
        onNavigateToGrowingSpaces = onNavigateToGrowingSpaces,
        onNavigateToCreateGrowingSpace = onNavigateToCreateGrowingSpace,
        onAddPlantAtLocation = onAddPlantAtLocation,
        onNavigateToGrowingSpaceDetail = onNavigateToGrowingSpaceDetail,
        onNavigateToPlantInstanceDetail = onNavigateToPlantInstanceDetail,
        onNavigateToSpatialObjectDetail = onNavigateToSpatialObjectDetail,
        onNavigateToAreaDetail = onNavigateToAreaDetail,
        onPlaceExistingSpace = { spaceId, geometry, preserveDimensions ->
            editViewModel.placeExistingSpace(spaceId, geometry, preserveDimensions)
        },
        onCreateSpaceOnMap = createSpaceOnMapHandler(editViewModel, defaultGardenName),
        onPlaceExistingArea = editViewModel::placeExistingArea,
        onCreateAreaOnMap = createAreaOnMapHandler(editViewModel, defaultGardenName),
        onAutoPlaceUnplacedSpaces = editViewModel::autoPlaceUnplacedSpaces,
        onAutoPlaceUnplacedGeometries = editViewModel::autoPlaceUnplacedGeometries,
        onErrorHandled = editViewModel::onErrorHandled,
        pendingPlaceSpace = pendingPlaceSpace,
        onRequestPlaceSpace = onRequestPlaceSpace,
        pendingPlaceArea = pendingPlaceArea,
        onRequestPlaceArea = onRequestPlaceArea,
        onUndoArchive = editViewModel::undoArchive,
        onDismissArchiveUndo = editViewModel::dismissArchiveUndo,
        onUndoDetachedPlant = editViewModel::undoDetachedPlant,
        onDismissDetachedPlant = editViewModel::dismissDetachedPlantNotice,
        onDismissPlantsOutsideSpaceNotice = editViewModel::dismissPlantsOutsideSpaceNotice,
        onConfirmPlantMoveSpace = editViewModel::confirmPlantMoveSpace,
        onDismissPlantMoveSpaceChoice = editViewModel::dismissPlantMoveSpaceChoice,
        onSelectGarden = viewModel::switchGarden,
        onSaveTransform = { shape, geometry, spaces, objects ->
            editViewModel.saveGeometry(shape, geometry, spaces, preserveDimensions = true, spatialObjects = objects)
        },
        onConsumePendingMoveMode = editViewModel::consumePendingMoveMode,
        onSelectBasemap = viewModel::setMapBasemap,
        onNavigateToGardenDetail = onNavigateToGardenDetail,
        onRetry = viewModel::retry,
        onTransientErrorHandled = viewModel::clearTransientError,
        filterCallbacks = filterCallbacks,
    )

private fun createSpaceOnMapHandler(
    editViewModel: GardenMapEditViewModel,
    defaultGardenName: String,
): (
    String?,
    String,
    GrowingSpaceType,
    Geometry,
    Double,
    Double,
    List<MapShape>,
) -> Unit =
    { gardenId, name, type, geometry, w, l, areaShapes ->
        editViewModel.createSpaceOnMap(
            gardenId = gardenId,
            name = name,
            spaceType = type,
            geometry = geometry,
            widthMetres = w,
            lengthMetres = l,
            areaShapes = areaShapes,
            defaultGardenName = defaultGardenName,
        )
    }

private fun createAreaOnMapHandler(
    editViewModel: GardenMapEditViewModel,
    defaultGardenName: String,
): (
    String?,
    String,
    AreaType,
    Geometry,
    String?,
) -> Unit =
    { gardenId, name, type, geometry, description ->
        editViewModel.createAreaOnMap(
            gardenId = gardenId,
            name = name,
            areaType = type,
            geometry = geometry,
            description = description,
            defaultGardenName = defaultGardenName,
        )
    }

@Suppress("LongParameterList")
@Composable
private fun GardenScreenEffects(
    activeGardenId: String?,
    focusAreaId: String?,
    onFocusAreaIdHandled: () -> Unit,
    createdSpaceIdToMove: String?,
    onCreatedSpaceIdHandled: () -> Unit,
    selectedShapeId: String?,
    uiState: GardenMapUiState,
    viewModel: GardenMapViewModel,
    editViewModel: GardenMapEditViewModel,
    onClearPendingPlacement: () -> Unit,
    onSelectionContextChanged: (spaceId: String?, plantInstanceId: String?) -> Unit,
) {
    LaunchedEffect(activeGardenId) {
        onClearPendingPlacement()
        editViewModel.onGardenChanged(activeGardenId)
    }
    LaunchedEffect(focusAreaId) {
        if (focusAreaId != null) {
            editViewModel.clearSelection()
            viewModel.selectAreaFilter(focusAreaId)
            onFocusAreaIdHandled()
        }
    }
    LaunchedEffect(createdSpaceIdToMove) {
        if (createdSpaceIdToMove != null) {
            editViewModel.focusCreatedSpaceInMoveMode(createdSpaceIdToMove)
            onCreatedSpaceIdHandled()
        }
    }
    val selectedShape =
        remember(selectedShapeId, uiState) {
            val ready = uiState as? GardenMapUiState.Ready
            if (selectedShapeId != null && ready != null) ready.shapes.firstOrNull { it.id == selectedShapeId } else null
        }
    val selectedKind = selectedShape?.kind
    val selectedContextPlantSpaceId = (selectedKind as? MapShapeKind.Plant)?.growingSpaceId
    LaunchedEffect(selectedShapeId, selectedKind?.javaClass) {
        editViewModel.refreshUndoAvailability(selectedShapeId, selectedKind)
    }
    LaunchedEffect(selectedShapeId, selectedKind?.javaClass, selectedContextPlantSpaceId) {
        when (selectedKind) {
            is MapShapeKind.GrowingSpace -> onSelectionContextChanged(selectedShapeId, null)
            is MapShapeKind.Plant -> onSelectionContextChanged(selectedContextPlantSpaceId, selectedShapeId)
            else -> onSelectionContextChanged(null, null)
        }
    }
}
