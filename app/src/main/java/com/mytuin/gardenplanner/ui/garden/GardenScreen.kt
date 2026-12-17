package com.mytuin.gardenplanner.ui.garden

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
    onSelectionContextChanged: (spaceId: String?, plantInstanceId: String?) -> Unit = { _, _ -> },
    createdSpaceIdToMove: String? = null,
    onCreatedSpaceIdHandled: () -> Unit = {},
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
    var pendingPlaceSpace by remember { mutableStateOf<GrowingSpace?>(null) }
    var pendingPlaceArea by remember { mutableStateOf<Area?>(null) }

    LaunchedEffect(createdSpaceIdToMove) {
        if (createdSpaceIdToMove != null) {
            editViewModel.focusCreatedSpaceInMoveMode(createdSpaceIdToMove)
            onCreatedSpaceIdHandled()
        }
    }

    LaunchedEffect(editState.selectedShapeId, uiState) {
        val selectedId = editState.selectedShapeId
        val ready = uiState as? GardenMapUiState.Ready
        val shape = if (selectedId != null && ready != null) ready.shapes.firstOrNull { it.id == selectedId } else null
        when (val kind = shape?.kind) {
            is MapShapeKind.GrowingSpace -> onSelectionContextChanged(shape.id, null)
            is MapShapeKind.Plant -> onSelectionContextChanged(kind.growingSpaceId, shape.id)
            else -> onSelectionContextChanged(null, null)
        }
    }

    val filterCallbacks = rememberFilterCallbacks(viewModel)
    val callbacks =
        rememberScreenCallbacks(
            viewModel = viewModel,
            editViewModel = editViewModel,
            filterCallbacks = filterCallbacks,
            pendingPlaceSpace = pendingPlaceSpace,
            onRequestPlaceSpace = { space -> pendingPlaceSpace = space },
            pendingPlaceArea = pendingPlaceArea,
            onRequestPlaceArea = { area -> pendingPlaceArea = area },
            onNavigateToHistory = onNavigateToHistory,
            onNavigateToCreateGarden = onNavigateToCreateGarden,
            onNavigateToGrowingSpaces = onNavigateToGrowingSpaces,
            onNavigateToCreateGrowingSpace = onNavigateToCreateGrowingSpace,
            onAddPlantAtLocation = onAddPlantAtLocation,
            onNavigateToGrowingSpaceDetail = onNavigateToGrowingSpaceDetail,
            onNavigateToPlantInstanceDetail = onNavigateToPlantInstanceDetail,
            onNavigateToSpatialObjectDetail = onNavigateToSpatialObjectDetail,
            onNavigateToAreaDetail = onNavigateToAreaDetail,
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
    defaultGardenName: String,
): GardenMapScreenCallbacks =
    GardenMapScreenCallbacks(
        onSelectShape = editViewModel::selectShape,
        onClearSelection = editViewModel::clearSelection,
        onSaveGeometry = { shape, geometry, spaces ->
            editViewModel.saveGeometry(shape, geometry, spaces)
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
        onConfirmPlantMoveSpace = editViewModel::confirmPlantMoveSpace,
        onDismissPlantMoveSpaceChoice = editViewModel::dismissPlantMoveSpaceChoice,
        onSelectGarden = viewModel::switchGarden,
        onSaveTransform = { shape, geometry, spaces ->
            editViewModel.saveGeometry(shape, geometry, spaces, preserveDimensions = true)
        },
        onConsumePendingMoveMode = editViewModel::consumePendingMoveMode,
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
