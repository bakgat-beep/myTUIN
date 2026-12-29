package com.mytuin.gardenplanner.ui.garden

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.database.TransactionRunner
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpaceFields
import com.mytuin.gardenplanner.domain.model.garden.NewArea
import com.mytuin.gardenplanner.domain.model.garden.NewGarden
import com.mytuin.gardenplanner.domain.model.garden.NewPlantInstanceLocation
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.repository.AreaRepository
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.repository.PlantInstanceRepository
import com.mytuin.gardenplanner.domain.repository.SpatialObjectRepository
import com.mytuin.gardenplanner.domain.usecases.garden.ArchiveArea
import com.mytuin.gardenplanner.domain.usecases.garden.ArchiveGrowingSpace
import com.mytuin.gardenplanner.domain.usecases.garden.ArchiveSpatialObject
import com.mytuin.gardenplanner.domain.usecases.garden.CreateArea
import com.mytuin.gardenplanner.domain.usecases.garden.CreateGarden
import com.mytuin.gardenplanner.domain.usecases.garden.CreateGrowingSpace
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.RestoreArea
import com.mytuin.gardenplanner.domain.usecases.garden.RestoreGrowingSpace
import com.mytuin.gardenplanner.domain.usecases.garden.RestoreSpatialObject
import com.mytuin.gardenplanner.domain.usecases.garden.SetActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.UndoGrowingSpaceGeometry
import com.mytuin.gardenplanner.domain.usecases.garden.UndoSpatialObjectGeometry
import com.mytuin.gardenplanner.domain.usecases.garden.UpdateArea
import com.mytuin.gardenplanner.domain.usecases.garden.UpdateGrowingSpaceFields
import com.mytuin.gardenplanner.domain.usecases.garden.UpdateGrowingSpaceGeometry
import com.mytuin.gardenplanner.domain.usecases.garden.UpdateSpatialObjectGeometry
import com.mytuin.gardenplanner.domain.usecases.plant.ArchivePlantInstance
import com.mytuin.gardenplanner.domain.usecases.plant.RestorePlantInstance
import com.mytuin.gardenplanner.domain.usecases.plant.UpdatePlantInstanceLocation
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.ui.components.launchHandlingErrors
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Edit actions for the Garden map (Step 9g + interactive placement).
 *
 * Separated from GardenMapViewModel (observation) so each stays
 * cleanly modularized and has a single responsibility.
 */
@Suppress("LongParameterList", "TooManyFunctions", "LargeClass")
@HiltViewModel
class GardenMapEditViewModel
    @Inject
    constructor(
        private val updateGrowingSpaceGeometry: UpdateGrowingSpaceGeometry,
        private val updateSpatialObjectGeometry: UpdateSpatialObjectGeometry,
        private val updatePlantInstanceLocation: UpdatePlantInstanceLocation,
        private val createGrowingSpace: CreateGrowingSpace,
        private val createGarden: CreateGarden,
        private val observeActiveGarden: ObserveActiveGarden,
        private val setActiveGarden: SetActiveGarden,
        private val archiveGrowingSpace: ArchiveGrowingSpace,
        private val archiveSpatialObject: ArchiveSpatialObject,
        private val archivePlantInstance: ArchivePlantInstance,
        private val restoreGrowingSpace: RestoreGrowingSpace,
        private val restoreSpatialObject: RestoreSpatialObject,
        private val restorePlantInstance: RestorePlantInstance,
        private val undoGrowingSpaceGeometry: UndoGrowingSpaceGeometry,
        private val undoSpatialObjectGeometry: UndoSpatialObjectGeometry,
        private val createArea: CreateArea,
        private val updateArea: UpdateArea,
        private val archiveArea: ArchiveArea,
        private val restoreArea: RestoreArea,
        private val growingSpaceRepository: GrowingSpaceRepository,
        private val updateGrowingSpaceFields: UpdateGrowingSpaceFields,
        private val areaRepository: AreaRepository,
        private val transactionRunner: TransactionRunner,
        private val plantInstanceRepository: PlantInstanceRepository,
        private val spatialObjectRepository: SpatialObjectRepository,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(GardenMapEditUiState())
        val uiState: StateFlow<GardenMapEditUiState> = _uiState.asStateFlow()
        private var archiveNoticeNonce: Long = 0L
        private var lastGardenId: String? = null
        private val areaUndoHistory = mutableMapOf<String, ArrayDeque<Geometry>>()
        private val plantUndoHistory = mutableMapOf<String, ArrayDeque<NewPlantInstanceLocation>>()
        private val linkedPlantUndoByShapeId = mutableMapOf<String, ArrayDeque<List<Pair<String, NewPlantInstanceLocation>>>>()

        fun onGardenChanged(gardenId: String?) {
            val previous = lastGardenId
            lastGardenId = gardenId
            if (previous != null && previous != gardenId) {
                areaUndoHistory.clear()
                plantUndoHistory.clear()
                linkedPlantUndoByShapeId.clear()
                _uiState.value = GardenMapEditUiState()
            }
        }

        fun selectShape(
            id: String,
            kind: MapShapeKind? = null,
        ) {
            val syncUndo =
                when (kind) {
                    is MapShapeKind.Plant -> !plantUndoHistory[id].isNullOrEmpty()
                    is MapShapeKind.Area -> !areaUndoHistory[id].isNullOrEmpty()
                    else -> !plantUndoHistory[id].isNullOrEmpty() || !areaUndoHistory[id].isNullOrEmpty()
                }
            _uiState.update { it.copy(selectedShapeId = id, canUndoSelected = syncUndo) }
            if (kind == null || kind is MapShapeKind.GrowingSpace || kind is MapShapeKind.SpatialObject) {
                refreshUndoAvailability(id, kind)
            }
        }

        fun refreshUndoAvailability(
            shapeId: String?,
            kind: MapShapeKind? = null,
        ) {
            if (shapeId == null) {
                _uiState.update { it.copy(canUndoSelected = false) }
                return
            }
            when (kind) {
                is MapShapeKind.Plant ->
                    _uiState.update {
                        if (it.selectedShapeId == shapeId) {
                            it.copy(canUndoSelected = !plantUndoHistory[shapeId].isNullOrEmpty())
                        } else {
                            it
                        }
                    }
                is MapShapeKind.Area ->
                    _uiState.update {
                        if (it.selectedShapeId == shapeId) {
                            it.copy(canUndoSelected = !areaUndoHistory[shapeId].isNullOrEmpty())
                        } else {
                            it
                        }
                    }
                else ->
                    viewModelScope.launch {
                        val hasDbUndo =
                            when (kind) {
                                is MapShapeKind.GrowingSpace -> undoGrowingSpaceGeometry.hasHistory(shapeId)
                                is MapShapeKind.SpatialObject -> undoSpatialObjectGeometry.hasHistory(shapeId)
                                else ->
                                    !plantUndoHistory[shapeId].isNullOrEmpty() ||
                                        !areaUndoHistory[shapeId].isNullOrEmpty() ||
                                        undoGrowingSpaceGeometry.hasHistory(shapeId) ||
                                        undoSpatialObjectGeometry.hasHistory(shapeId)
                            }
                        _uiState.update { state ->
                            if (state.selectedShapeId == shapeId) state.copy(canUndoSelected = hasDbUndo) else state
                        }
                    }
            }
        }

        fun clearSelection() {
            _uiState.update { it.copy(selectedShapeId = null, canUndoSelected = false) }
        }

        fun focusCreatedSpaceInMoveMode(spaceId: String) {
            _uiState.update { it.copy(selectedShapeId = spaceId, pendingEnterMoveSpaceId = spaceId, canUndoSelected = false) }
        }

        fun consumePendingMoveMode() {
            _uiState.update { it.copy(pendingEnterMoveSpaceId = null) }
        }

        fun saveGeometry(
            shape: MapShape,
            geometry: Geometry,
            growingSpaces: List<GrowingSpace> = emptyList(),
            preserveDimensions: Boolean = false,
            spatialObjects: List<SpatialObject> = emptyList(),
        ) {
            if (_uiState.value.isSaving) {
                Log.d(TAG, "Ignoring saveGeometry for ${shape.id}: save already in flight")
                return
            }
            when (val kind = shape.kind) {
                is MapShapeKind.Plant -> handleSavePlantGeometry(shape, kind, geometry, growingSpaces, spatialObjects)
                is MapShapeKind.GrowingSpace,
                is MapShapeKind.SpatialObject,
                is MapShapeKind.Area,
                -> saveNonPlantGeometry(shape, geometry, preserveDimensions)
            }
        }

        private fun handleSavePlantGeometry(
            shape: MapShape,
            kind: MapShapeKind.Plant,
            geometry: Geometry,
            growingSpaces: List<GrowingSpace>,
            spatialObjects: List<SpatialObject>,
        ) {
            val nextSpatialObjectId = resolveNextSpatialObjectId(kind.spatialObjectId, geometry, spatialObjects)
            val resolution = MapPlacementHelper.resolvePlantSpaceDrop(geometry, kind.growingSpaceId, growingSpaces)
            if (resolution.isAmbiguous) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        error = false,
                        pendingPlantSpaceChoice =
                            PendingPlantSpaceChoice(
                                plantShape = shape,
                                newGeometry = geometry,
                                candidates = resolution.candidates,
                                spatialObjectId = nextSpatialObjectId,
                            ),
                    )
                }
                return
            }
            val detachedNotice = buildDetachedPlantNotice(shape, kind, resolution.targetSpaceId)
            val previousLocation =
                NewPlantInstanceLocation(
                    growingSpaceId = kind.growingSpaceId,
                    spatialObjectId = kind.spatialObjectId,
                    geometry = shape.geometry,
                )
            persistPlantMove(shape.id, resolution.targetSpaceId, nextSpatialObjectId, geometry, detachedNotice, previousLocation)
        }

        private fun resolveNextSpatialObjectId(
            currentSpatialObjectId: String?,
            newGeometry: Geometry,
            spatialObjects: List<SpatialObject>,
        ): String? {
            if (currentSpatialObjectId == null) return null
            val obj = spatialObjects.firstOrNull { it.id == currentSpatialObjectId } ?: return null
            val point = MapEditorGeometryOps.centroidOf(newGeometry) ?: return null
            val distance = MapEditorGeometryOps.distanceToGeometry(obj.geometry, point)
            return if (distance <= SPATIAL_OBJECT_KEEP_RADIUS_M) currentSpatialObjectId else null
        }

        private fun buildDetachedPlantNotice(
            shape: MapShape,
            kind: MapShapeKind.Plant,
            targetSpaceId: String?,
        ): DetachedPlantNotice? {
            val previousSpaceId = kind.growingSpaceId ?: return null
            if (targetSpaceId != null) return null
            return DetachedPlantNotice(
                plantInstanceId = shape.id,
                plantName = kind.plantName,
                previousGrowingSpaceId = previousSpaceId,
                previousSpatialObjectId = kind.spatialObjectId,
                previousGeometry = shape.geometry,
                nonce = ++archiveNoticeNonce,
            )
        }

        fun undoDetachedPlant(notice: DetachedPlantNotice) {
            if (_uiState.value.isSaving) return
            persistPlantMove(
                plantInstanceId = notice.plantInstanceId,
                growingSpaceId = notice.previousGrowingSpaceId,
                spatialObjectId = notice.previousSpatialObjectId,
                geometry = notice.previousGeometry,
            )
        }

        fun dismissDetachedPlantNotice() {
            _uiState.update { it.copy(lastDetachedPlant = null) }
        }

        fun dismissPlantsOutsideSpaceNotice() {
            _uiState.update { it.copy(plantsOutsideSpaceNotice = null) }
        }

        fun confirmPlantMoveSpace(spaceId: String) {
            val pending = _uiState.value.pendingPlantSpaceChoice ?: return
            if (pending.candidates.none { it.id == spaceId } || _uiState.value.isSaving) return
            _uiState.update { it.copy(pendingPlantSpaceChoice = null) }
            val prevLoc =
                NewPlantInstanceLocation(
                    growingSpaceId = (pending.plantShape.kind as? MapShapeKind.Plant)?.growingSpaceId,
                    spatialObjectId = (pending.plantShape.kind as? MapShapeKind.Plant)?.spatialObjectId,
                    geometry = pending.plantShape.geometry,
                )
            persistPlantMove(pending.plantShape.id, spaceId, pending.spatialObjectId, pending.newGeometry, previousLocation = prevLoc)
        }

        fun dismissPlantMoveSpaceChoice() {
            _uiState.update { it.copy(pendingPlantSpaceChoice = null) }
        }

        @Suppress("LongParameterList")
        private fun persistPlantMove(
            plantInstanceId: String,
            growingSpaceId: String?,
            spatialObjectId: String?,
            geometry: Geometry,
            detachedNotice: DetachedPlantNotice? = null,
            previousLocation: NewPlantInstanceLocation? = null,
        ) {
            runSave("Failed to save geometry for $plantInstanceId") {
                updatePlantInstanceLocation(
                    plantInstanceId = plantInstanceId,
                    location =
                        NewPlantInstanceLocation(
                            growingSpaceId = growingSpaceId,
                            spatialObjectId = spatialObjectId,
                            geometry = geometry,
                        ),
                    reason = PLANT_MOVE_REASON,
                )
                if (previousLocation != null) {
                    pushBoundedUndo(plantUndoHistory, plantInstanceId, previousLocation)
                }
                _uiState.update {
                    val updatedNotice =
                        when {
                            detachedNotice != null -> detachedNotice
                            it.lastDetachedPlant?.plantInstanceId == plantInstanceId -> null
                            else -> it.lastDetachedPlant
                        }
                    it.copy(
                        isSaving = false,
                        lastDetachedPlant = updatedNotice,
                        canUndoSelected =
                            if (it.selectedShapeId == plantInstanceId) {
                                !plantUndoHistory[plantInstanceId].isNullOrEmpty()
                            } else {
                                it.canUndoSelected
                            },
                    )
                }
            }
        }

        private fun saveNonPlantGeometry(
            shape: MapShape,
            geometry: Geometry,
            preserveDimensions: Boolean,
        ) {
            val delta = computeCentroidDelta(shape.geometry, geometry)
            runSave("Failed to save geometry for ${shape.id}") {
                val outsideCount = persistNonPlantShape(shape, geometry, preserveDimensions, delta)
                val outsideNotice =
                    if (outsideCount > 0) {
                        PlantsOutsideSpaceNotice(shape.id, outsideCount, ++archiveNoticeNonce)
                    } else {
                        null
                    }
                _uiState.update { state ->
                    val nextOutsideNotice =
                        when {
                            outsideNotice != null -> outsideNotice
                            shape.kind is MapShapeKind.GrowingSpace && !preserveDimensions && state.plantsOutsideSpaceNotice?.spaceId == shape.id -> null
                            else -> state.plantsOutsideSpaceNotice
                        }
                    state.copy(
                        isSaving = false,
                        plantsOutsideSpaceNotice = nextOutsideNotice,
                        canUndoSelected = if (state.selectedShapeId == shape.id) true else state.canUndoSelected,
                    )
                }
            }
        }

        private suspend fun persistNonPlantShape(
            shape: MapShape,
            geometry: Geometry,
            preserveDimensions: Boolean,
            delta: Coordinate?,
        ): Int {
            val reason = if (preserveDimensions) PLANT_MOVE_REASON else MAP_EDIT_REASON
            return when (shape.kind) {
                is MapShapeKind.GrowingSpace -> {
                    var outsideCount = 0
                    val undoEntries =
                        transactionRunner.runInTransaction {
                            updateGrowingSpaceGeometry(
                                growingSpaceId = shape.id,
                                newGeometry = geometry,
                                reason = reason,
                                preserveDimensions = preserveDimensions,
                            )
                            syncSpaceAreaId(shape.id, geometry)
                            if (preserveDimensions && delta != null) {
                                translateLinkedPlantsForSpace(shape.id, delta)
                            } else {
                                if (!preserveDimensions) {
                                    outsideCount = countPlantsOutsideGeometry(shape.id, geometry)
                                }
                                emptyList()
                            }
                        }
                    pushBoundedUndo(linkedPlantUndoByShapeId, shape.id, undoEntries)
                    outsideCount
                }
                is MapShapeKind.SpatialObject -> {
                    val undoEntries =
                        transactionRunner.runInTransaction {
                            updateSpatialObjectGeometry(shape.id, geometry, reason)
                            if (preserveDimensions && delta != null) {
                                translateLinkedPlantsForObject(shape.id, delta)
                            } else {
                                emptyList()
                            }
                        }
                    pushBoundedUndo(linkedPlantUndoByShapeId, shape.id, undoEntries)
                    0
                }
                is MapShapeKind.Area -> {
                    updateArea.updateGeometry(shape.id, geometry)
                    pushBoundedUndo(areaUndoHistory, shape.id, shape.geometry)
                    0
                }
                is MapShapeKind.Plant -> 0
            }
        }

        private fun computeCentroidDelta(
            from: Geometry,
            to: Geometry,
        ): Coordinate? {
            val oldCentroid = MapEditorGeometryOps.centroidOf(from) ?: return null
            val newCentroid = MapEditorGeometryOps.centroidOf(to) ?: return null
            val dx = newCentroid.x - oldCentroid.x
            val dy = newCentroid.y - oldCentroid.y
            return if (dx != 0.0 || dy != 0.0) Coordinate(dx, dy) else null
        }

        private suspend fun translateLinkedPlantsForSpace(
            spaceId: String,
            delta: Coordinate,
        ): List<Pair<String, NewPlantInstanceLocation>> {
            val linked =
                plantInstanceRepository
                    .observePlantInstancesInGrowingSpace(spaceId)
                    .firstOrNull()
                    .orEmpty()
                    .filter { it.status == RecordStatus.ACTIVE && it.geometry != null }
            return translateAndBuildUndo(linked, delta)
        }

        private suspend fun translateLinkedPlantsForObject(
            spatialObjectId: String,
            delta: Coordinate,
        ): List<Pair<String, NewPlantInstanceLocation>> {
            val obj = spatialObjectRepository.getSpatialObject(spatialObjectId) ?: return emptyList()
            val linked =
                plantInstanceRepository
                    .observePlantInstancesInGarden(obj.gardenId)
                    .firstOrNull()
                    .orEmpty()
                    .filter { it.status == RecordStatus.ACTIVE && it.spatialObjectId == spatialObjectId && it.geometry != null }
            return translateAndBuildUndo(linked, delta)
        }

        private suspend fun translateAndBuildUndo(
            linked: List<com.mytuin.gardenplanner.domain.model.garden.PlantInstance>,
            delta: Coordinate,
        ): List<Pair<String, NewPlantInstanceLocation>> {
            if (linked.isEmpty()) return emptyList()
            val undoEntries = mutableListOf<Pair<String, NewPlantInstanceLocation>>()
            linked.forEach { plant ->
                val geom = plant.geometry ?: return@forEach
                undoEntries +=
                    plant.id to
                    NewPlantInstanceLocation(
                        growingSpaceId = plant.growingSpaceId,
                        spatialObjectId = plant.spatialObjectId,
                        geometry = geom,
                    )
                updatePlantInstanceLocation(
                    plantInstanceId = plant.id,
                    location =
                        NewPlantInstanceLocation(
                            growingSpaceId = plant.growingSpaceId,
                            spatialObjectId = plant.spatialObjectId,
                            geometry = MapEditorGeometryOps.translate(geom, delta),
                        ),
                    reason = PLANT_FOLLOW_MOVE_REASON,
                )
            }
            return undoEntries
        }

        private suspend fun countPlantsOutsideGeometry(
            spaceId: String,
            geometry: Geometry,
        ): Int {
            val linked =
                plantInstanceRepository
                    .observePlantInstancesInGrowingSpace(spaceId)
                    .firstOrNull()
                    .orEmpty()
                    .filter { it.status == RecordStatus.ACTIVE && it.geometry != null }
            return linked.count { plant ->
                val point = plant.geometry?.let(MapEditorGeometryOps::centroidOf) ?: return@count false
                !MapEditorGeometryOps.containsPoint(geometry, point)
            }
        }

        fun placeExistingSpace(
            spaceId: String,
            geometry: Geometry,
            preserveDimensions: Boolean = false,
        ) {
            if (_uiState.value.isSaving) return
            runSave("Failed to place growing space $spaceId") {
                transactionRunner.runInTransaction {
                    updateGrowingSpaceGeometry(
                        growingSpaceId = spaceId,
                        newGeometry = geometry,
                        reason = SPACE_PLACED_REASON,
                        preserveDimensions = preserveDimensions,
                    )
                    syncSpaceAreaId(spaceId, geometry)
                }
                pushBoundedUndo(linkedPlantUndoByShapeId, spaceId, emptyList())
                _uiState.update { it.copy(isSaving = false, selectedShapeId = spaceId) }
            }
        }

        @Suppress("LongParameterList")
        fun createSpaceOnMap(
            gardenId: String?,
            name: String,
            spaceType: GrowingSpaceType,
            geometry: Geometry,
            widthMetres: Double? = null,
            lengthMetres: Double? = null,
            areaShapes: List<MapShape> = emptyList(),
            defaultGardenName: String = DEFAULT_GARDEN_NAME,
        ) {
            if (_uiState.value.isSaving || name.isBlank()) return
            runSave("Failed to create growing space on map") {
                val resolvedGardenName = defaultGardenName.ifBlank { DEFAULT_GARDEN_NAME }
                val resolvedGardenId =
                    gardenId ?: observeActiveGarden().firstOrNull()?.id
                        ?: createGarden(NewGarden(name = resolvedGardenName)).also { newGardenId ->
                            // Record the newly created garden id before activating it so onGardenChanged does not clear our selection.
                            lastGardenId = newGardenId
                            setActiveGarden(newGardenId)
                        }
                val inferredAreaId =
                    MapPlacementHelper.inferContainingAreaId(geometry, areaShapes)
                        ?: inferAreaIdFromRepo(resolvedGardenId, geometry)
                val newId =
                    createGrowingSpace(
                        MapPlacementHelper.buildNewGrowingSpace(
                            gardenId = resolvedGardenId,
                            name = name,
                            spaceType = spaceType,
                            geometry = geometry,
                            widthMetres = widthMetres,
                            lengthMetres = lengthMetres,
                            areaId = inferredAreaId,
                        ),
                    )
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        selectedShapeId = newId,
                        pendingEnterMoveSpaceId = newId,
                    )
                }
            }
        }

        private suspend fun syncSpaceAreaId(
            spaceId: String,
            geometry: Geometry,
        ) {
            val space = growingSpaceRepository.getGrowingSpace(spaceId) ?: return
            val activeAreas = areaRepository.observeAreasInGarden(space.gardenId).firstOrNull().orEmpty()
            val currentAreaHasNoGeometry =
                space.areaId != null && activeAreas.firstOrNull { it.id == space.areaId }?.geometry == null
            if (currentAreaHasNoGeometry) return
            val inferredAreaId = MapPlacementHelper.inferContainingAreaIdFromAreas(geometry, activeAreas)
            if (inferredAreaId != space.areaId) {
                updateGrowingSpaceFields(
                    growingSpaceId = space.id,
                    fields =
                        GrowingSpaceFields(
                            name = space.name,
                            spaceType = space.spaceType,
                            description = space.description,
                            lengthMetres = space.lengthMetres,
                            widthMetres = space.widthMetres,
                            heightMetres = space.heightMetres,
                            diameterMetres = space.diameterMetres,
                            areaSquareMetres = space.areaSquareMetres,
                            volumeCubicMetres = space.volumeCubicMetres,
                            notes = space.notes,
                            areaId = inferredAreaId,
                        ),
                )
            }
        }

        private suspend fun inferAreaIdFromRepo(
            gardenId: String,
            geometry: Geometry,
        ): String? {
            val areas = areaRepository.observeAreasInGarden(gardenId).firstOrNull().orEmpty()
            return MapPlacementHelper.inferContainingAreaIdFromAreas(geometry, areas)
        }

        fun placeExistingArea(
            areaId: String,
            geometry: Geometry,
        ) {
            if (_uiState.value.isSaving) return
            runSave("Failed to place area $areaId") {
                updateArea.updateGeometry(areaId, geometry)
                _uiState.update { it.copy(isSaving = false, selectedShapeId = areaId) }
            }
        }

        @Suppress("LongParameterList")
        fun createAreaOnMap(
            gardenId: String?,
            name: String,
            areaType: AreaType,
            geometry: Geometry,
            description: String? = null,
            defaultGardenName: String = DEFAULT_GARDEN_NAME,
        ) {
            if (_uiState.value.isSaving || name.isBlank()) return
            runSave("Failed to create area on map") {
                val resolvedGardenName = defaultGardenName.ifBlank { DEFAULT_GARDEN_NAME }
                val resolvedGardenId =
                    gardenId ?: observeActiveGarden().firstOrNull()?.id
                        ?: createGarden(NewGarden(name = resolvedGardenName)).also { newGardenId ->
                            // Record the newly created garden id before activating it so onGardenChanged does not clear our selection.
                            lastGardenId = newGardenId
                            setActiveGarden(newGardenId)
                        }
                val newId =
                    createArea(
                        NewArea(
                            gardenId = resolvedGardenId,
                            name = name.trim(),
                            areaType = areaType,
                            description = description?.trim()?.ifBlank { null },
                            geometry = geometry,
                        ),
                    )
                _uiState.update { it.copy(isSaving = false, selectedShapeId = newId) }
            }
        }

        fun autoPlaceUnplacedSpaces(
            unplacedSpaces: List<GrowingSpace>,
            existingShapes: List<MapShape>,
        ) {
            val occupiedGeometries =
                existingShapes
                    .filter { it.kind !is MapShapeKind.Area }
                    .map { it.geometry }
            autoPlaceUnplacedGeometries(unplacedSpaces, occupiedGeometries)
        }

        fun autoPlaceUnplacedGeometries(
            unplacedSpaces: List<GrowingSpace>,
            occupiedGeometries: List<Geometry>,
        ) {
            if (_uiState.value.isSaving || unplacedSpaces.isEmpty()) return
            runSave("Failed to auto-place growing spaces") {
                val occupied = occupiedGeometries.toMutableList()
                val placedIds = mutableListOf<String>()
                transactionRunner.runInTransaction {
                    unplacedSpaces.forEach { space ->
                        val geometry = MapPlacementHelper.resolveAutoPlaceGeometry(space, occupied)
                        updateGrowingSpaceGeometry(
                            growingSpaceId = space.id,
                            newGeometry = geometry,
                            reason = SPACE_PLACED_REASON,
                            preserveDimensions = hasManualDimensions(space),
                        )
                        syncSpaceAreaId(space.id, geometry)
                        placedIds += space.id
                        occupied += geometry
                    }
                }
                placedIds.forEach { spaceId ->
                    pushBoundedUndo(linkedPlantUndoByShapeId, spaceId, emptyList())
                }
                _uiState.update { it.copy(isSaving = false) }
            }
        }

        fun archiveSelected(shape: MapShape) {
            if (_uiState.value.isSaving) return
            runSave("Failed to archive ${shape.id}") {
                when (shape.kind) {
                    is MapShapeKind.GrowingSpace -> archiveGrowingSpace(shape.id)
                    is MapShapeKind.SpatialObject -> archiveSpatialObject(shape.id)
                    is MapShapeKind.Plant -> archivePlantInstance(shape.id)
                    is MapShapeKind.Area -> archiveArea(shape.id)
                }
                val notice =
                    ArchivedMapShapeNotice(
                        shapeId = shape.id,
                        shapeName = resolveShapeNoticeName(shape.kind),
                        kind = shape.kind,
                        nonce = ++archiveNoticeNonce,
                    )
                _uiState.update { it.copy(isSaving = false, selectedShapeId = null, lastArchived = notice) }
            }
        }

        fun undoArchive(notice: ArchivedMapShapeNotice) {
            if (_uiState.value.isSaving) return
            runSave("Failed to undo archive for ${notice.shapeId}", clearLastArchived = true) {
                when (notice.kind) {
                    is MapShapeKind.GrowingSpace -> restoreGrowingSpace(notice.shapeId)
                    is MapShapeKind.SpatialObject -> restoreSpatialObject(notice.shapeId)
                    is MapShapeKind.Plant -> restorePlantInstance(notice.shapeId)
                    is MapShapeKind.Area -> restoreArea(notice.shapeId)
                }
                _uiState.update { it.copy(isSaving = false, selectedShapeId = notice.shapeId) }
            }
        }

        fun dismissArchiveUndo() {
            _uiState.update { it.copy(lastArchived = null) }
        }

        private fun resolveShapeNoticeName(kind: MapShapeKind): String? =
            when (kind) {
                is MapShapeKind.GrowingSpace -> kind.name.takeIf { it.isNotBlank() }
                is MapShapeKind.SpatialObject -> kind.name.takeIf { it.isNotBlank() }
                is MapShapeKind.Plant -> kind.plantName.takeIf { it.isNotBlank() }
                is MapShapeKind.Area -> kind.name.takeIf { it.isNotBlank() }
            }

        fun undoLastEdit(shape: MapShape) {
            if (_uiState.value.isSaving || !canUndoShape(shape)) return
            runSave("Failed to undo edit for ${shape.id}") {
                applyUndoOperation(shape)
                val remainingUndo =
                    when (shape.kind) {
                        is MapShapeKind.Plant -> !plantUndoHistory[shape.id].isNullOrEmpty()
                        is MapShapeKind.Area -> !areaUndoHistory[shape.id].isNullOrEmpty()
                        is MapShapeKind.GrowingSpace -> undoGrowingSpaceGeometry.hasHistory(shape.id)
                        is MapShapeKind.SpatialObject -> undoSpatialObjectGeometry.hasHistory(shape.id)
                    }
                _uiState.update { state ->
                    val clearDetached =
                        shape.kind is MapShapeKind.Plant && state.lastDetachedPlant?.plantInstanceId == shape.id
                    state.copy(
                        isSaving = false,
                        lastDetachedPlant = if (clearDetached) null else state.lastDetachedPlant,
                        canUndoSelected = if (state.selectedShapeId == shape.id) remainingUndo else state.canUndoSelected,
                    )
                }
            }
        }

        private fun canUndoShape(shape: MapShape): Boolean =
            when (shape.kind) {
                is MapShapeKind.Plant -> !plantUndoHistory[shape.id].isNullOrEmpty()
                is MapShapeKind.Area -> !areaUndoHistory[shape.id].isNullOrEmpty()
                is MapShapeKind.GrowingSpace, is MapShapeKind.SpatialObject -> true
            }

        private suspend fun applyUndoOperation(shape: MapShape) {
            when (shape.kind) {
                is MapShapeKind.GrowingSpace -> {
                    val undone =
                        transactionRunner.runInTransaction {
                            val didUndo = undoGrowingSpaceGeometry(shape.id)
                            if (didUndo) restoreLinkedPlantsUndo(shape.id)
                            didUndo
                        }
                    if (undone) linkedPlantUndoByShapeId[shape.id]?.removeLastOrNull()
                }
                is MapShapeKind.SpatialObject -> {
                    val undone =
                        transactionRunner.runInTransaction {
                            val didUndo = undoSpatialObjectGeometry(shape.id)
                            if (didUndo) restoreLinkedPlantsUndo(shape.id)
                            didUndo
                        }
                    if (undone) linkedPlantUndoByShapeId[shape.id]?.removeLastOrNull()
                }
                is MapShapeKind.Area -> {
                    val stack = areaUndoHistory[shape.id]
                    val previous = stack?.lastOrNull()
                    if (previous != null) {
                        updateArea.updateGeometry(shape.id, previous)
                        stack.removeLastOrNull()
                    }
                }
                is MapShapeKind.Plant -> {
                    val stack = plantUndoHistory[shape.id]
                    val previous = stack?.lastOrNull()
                    if (previous != null) {
                        updatePlantInstanceLocation(shape.id, previous, UNDO_REASON)
                        stack.removeLastOrNull()
                    }
                }
            }
        }

        private suspend fun restoreLinkedPlantsUndo(ownerShapeId: String) {
            val entries = linkedPlantUndoByShapeId[ownerShapeId]?.lastOrNull() ?: return
            entries.forEach { (plantId, previousLoc) ->
                updatePlantInstanceLocation(plantId, previousLoc, UNDO_REASON)
            }
        }

        fun onErrorHandled() {
            _uiState.update { it.copy(error = false) }
        }

        private fun <T> pushBoundedUndo(
            history: MutableMap<String, ArrayDeque<T>>,
            id: String,
            entry: T,
        ) {
            val deque = history.getOrPut(id) { ArrayDeque() }
            while (deque.size >= MAX_UNDO_HISTORY) {
                deque.removeFirst()
            }
            deque.addLast(entry)
        }

        private fun runSave(
            logMessage: String,
            clearLastArchived: Boolean = false,
            block: suspend () -> Unit,
        ) {
            _uiState.update {
                it.copy(
                    isSaving = true,
                    error = false,
                    lastArchived = if (clearLastArchived) null else it.lastArchived,
                )
            }
            launchHandlingErrors(
                tag = TAG,
                logMessage = logMessage,
                onError = { _uiState.update { it.copy(isSaving = false, error = true) } },
            ) {
                block()
            }
        }

        companion object {
            private const val TAG = "GardenMapEditVM"
            private const val MAX_UNDO_HISTORY = 20
            private const val DEFAULT_GARDEN_NAME = "My Garden"
            private const val MAP_EDIT_REASON = "Edited on map"
            private const val PLANT_MOVE_REASON = "Moved on map"
            private const val PLANT_FOLLOW_MOVE_REASON = "Moved with bed or structure"
            private const val UNDO_REASON = "Undo map edit"
            private const val SPACE_PLACED_REASON = "Placed on map"
            private const val SPATIAL_OBJECT_KEEP_RADIUS_M = 0.8

            fun hasManualDimensions(space: GrowingSpace): Boolean = MapPlacementHelper.hasManualDimensions(space)
        }
    }
