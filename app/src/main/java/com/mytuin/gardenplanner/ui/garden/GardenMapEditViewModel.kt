package com.mytuin.gardenplanner.ui.garden

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.database.TransactionRunner
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpaceFields
import com.mytuin.gardenplanner.domain.model.garden.NewArea
import com.mytuin.gardenplanner.domain.model.garden.NewGarden
import com.mytuin.gardenplanner.domain.model.garden.NewPlantInstanceLocation
import com.mytuin.gardenplanner.domain.repository.AreaRepository
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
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
@Suppress("LongParameterList", "TooManyFunctions")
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
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(GardenMapEditUiState())
        val uiState: StateFlow<GardenMapEditUiState> = _uiState.asStateFlow()
        private var archiveNoticeNonce: Long = 0L
        private val areaUndoHistory = mutableMapOf<String, ArrayDeque<Geometry>>()
        private val plantUndoHistory = mutableMapOf<String, ArrayDeque<NewPlantInstanceLocation>>()

        fun selectShape(id: String) {
            _uiState.update { it.copy(selectedShapeId = id) }
        }

        fun clearSelection() {
            _uiState.update { it.copy(selectedShapeId = null) }
        }

        fun focusCreatedSpaceInMoveMode(spaceId: String) {
            _uiState.update { it.copy(selectedShapeId = spaceId, pendingEnterMoveSpaceId = spaceId) }
        }

        fun consumePendingMoveMode() {
            _uiState.update { it.copy(pendingEnterMoveSpaceId = null) }
        }

        fun saveGeometry(
            shape: MapShape,
            geometry: Geometry,
            growingSpaces: List<GrowingSpace> = emptyList(),
            preserveDimensions: Boolean = false,
        ) {
            if (_uiState.value.isSaving) return
            when (val kind = shape.kind) {
                is MapShapeKind.Plant -> handleSavePlantGeometry(shape, kind, geometry, growingSpaces)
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
        ) {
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
                                spatialObjectId = kind.spatialObjectId,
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
            persistPlantMove(shape.id, resolution.targetSpaceId, kind.spatialObjectId, geometry, detachedNotice, previousLocation)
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
            _uiState.update { it.copy(lastDetachedPlant = null) }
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

        fun confirmPlantMoveSpace(spaceId: String) {
            val pending = _uiState.value.pendingPlantSpaceChoice ?: return
            if (pending.candidates.none { it.id == spaceId } || _uiState.value.isSaving) return
            _uiState.update { it.copy(pendingPlantSpaceChoice = null) }
            val prevLoc =
                NewPlantInstanceLocation(
                    growingSpaceId = (pending.plantShape.kind as? MapShapeKind.Plant)?.growingSpaceId,
                    spatialObjectId = pending.spatialObjectId,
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
            _uiState.update { it.copy(isSaving = true, error = false) }
            viewModelScope.launch {
                try {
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
                        )
                    }
                } catch (e: DomainError) {
                    handleSaveError("Failed to save geometry for $plantInstanceId", e)
                } catch (e: IllegalArgumentException) {
                    handleSaveError("Failed to save geometry for $plantInstanceId", e)
                } catch (e: IllegalStateException) {
                    handleSaveError("Failed to save geometry for $plantInstanceId", e)
                }
            }
        }

        private fun saveNonPlantGeometry(
            shape: MapShape,
            geometry: Geometry,
            preserveDimensions: Boolean,
        ) {
            val reason = if (preserveDimensions) PLANT_MOVE_REASON else MAP_EDIT_REASON
            _uiState.update { it.copy(isSaving = true, error = false) }
            viewModelScope.launch {
                try {
                    when (shape.kind) {
                        is MapShapeKind.GrowingSpace ->
                            transactionRunner.runInTransaction {
                                updateGrowingSpaceGeometry(
                                    growingSpaceId = shape.id,
                                    newGeometry = geometry,
                                    reason = reason,
                                    preserveDimensions = preserveDimensions,
                                )
                                syncSpaceAreaId(shape.id, geometry)
                            }
                        is MapShapeKind.SpatialObject ->
                            updateSpatialObjectGeometry(shape.id, geometry, reason)
                        is MapShapeKind.Area -> {
                            updateArea.updateGeometry(shape.id, geometry)
                            pushBoundedUndo(areaUndoHistory, shape.id, shape.geometry)
                        }
                        is MapShapeKind.Plant -> Unit
                    }
                    _uiState.update { it.copy(isSaving = false) }
                } catch (e: DomainError) {
                    handleSaveError("Failed to save geometry for ${shape.id}", e)
                } catch (e: IllegalArgumentException) {
                    handleSaveError("Failed to save geometry for ${shape.id}", e)
                } catch (e: IllegalStateException) {
                    handleSaveError("Failed to save geometry for ${shape.id}", e)
                }
            }
        }

        fun placeExistingSpace(
            spaceId: String,
            geometry: Geometry,
            preserveDimensions: Boolean = false,
        ) {
            if (_uiState.value.isSaving) return
            _uiState.update { it.copy(isSaving = true, error = false) }
            viewModelScope.launch {
                try {
                    transactionRunner.runInTransaction {
                        updateGrowingSpaceGeometry(
                            growingSpaceId = spaceId,
                            newGeometry = geometry,
                            reason = SPACE_PLACED_REASON,
                            preserveDimensions = preserveDimensions,
                        )
                        syncSpaceAreaId(spaceId, geometry)
                    }
                    _uiState.update { it.copy(isSaving = false, selectedShapeId = spaceId) }
                } catch (e: DomainError) {
                    handleSaveError("Failed to place growing space $spaceId", e)
                } catch (e: IllegalArgumentException) {
                    handleSaveError("Failed to place growing space $spaceId", e)
                } catch (e: IllegalStateException) {
                    handleSaveError("Failed to place growing space $spaceId", e)
                }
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
            _uiState.update { it.copy(isSaving = true, error = false) }
            viewModelScope.launch {
                try {
                    val resolvedGardenName = defaultGardenName.ifBlank { DEFAULT_GARDEN_NAME }
                    val resolvedGardenId =
                        gardenId ?: observeActiveGarden().firstOrNull()?.id
                            ?: createGarden(NewGarden(name = resolvedGardenName)).also { newGardenId ->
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
                } catch (e: DomainError) {
                    handleSaveError("Failed to create growing space on map", e)
                } catch (e: IllegalArgumentException) {
                    handleSaveError("Failed to create growing space on map", e)
                } catch (e: IllegalStateException) {
                    handleSaveError("Failed to create growing space on map", e)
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
            _uiState.update { it.copy(isSaving = true, error = false) }
            viewModelScope.launch {
                try {
                    updateArea.updateGeometry(areaId, geometry)
                    _uiState.update { it.copy(isSaving = false, selectedShapeId = areaId) }
                } catch (e: DomainError) {
                    handleSaveError("Failed to place area $areaId", e)
                } catch (e: IllegalArgumentException) {
                    handleSaveError("Failed to place area $areaId", e)
                } catch (e: IllegalStateException) {
                    handleSaveError("Failed to place area $areaId", e)
                }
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
            _uiState.update { it.copy(isSaving = true, error = false) }
            viewModelScope.launch {
                try {
                    val resolvedGardenName = defaultGardenName.ifBlank { DEFAULT_GARDEN_NAME }
                    val resolvedGardenId =
                        gardenId ?: observeActiveGarden().firstOrNull()?.id
                            ?: createGarden(NewGarden(name = resolvedGardenName)).also { newGardenId ->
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
                } catch (e: DomainError) {
                    handleSaveError("Failed to create area on map", e)
                } catch (e: IllegalArgumentException) {
                    handleSaveError("Failed to create area on map", e)
                } catch (e: IllegalStateException) {
                    handleSaveError("Failed to create area on map", e)
                }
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
            _uiState.update { it.copy(isSaving = true, error = false) }
            viewModelScope.launch {
                try {
                    val occupied = occupiedGeometries.toMutableList()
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
                            occupied += geometry
                        }
                    }
                    _uiState.update { it.copy(isSaving = false) }
                } catch (e: DomainError) {
                    handleSaveError("Failed to auto-place growing spaces", e)
                } catch (e: IllegalArgumentException) {
                    handleSaveError("Failed to auto-place growing spaces", e)
                } catch (e: IllegalStateException) {
                    handleSaveError("Failed to auto-place growing spaces", e)
                }
            }
        }

        fun archiveSelected(shape: MapShape) {
            if (_uiState.value.isSaving) return
            _uiState.update { it.copy(isSaving = true, error = false) }
            viewModelScope.launch {
                try {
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
                } catch (e: DomainError) {
                    handleSaveError("Failed to archive ${shape.id}", e)
                } catch (e: IllegalArgumentException) {
                    handleSaveError("Failed to archive ${shape.id}", e)
                } catch (e: IllegalStateException) {
                    handleSaveError("Failed to archive ${shape.id}", e)
                }
            }
        }

        fun undoArchive(notice: ArchivedMapShapeNotice) {
            if (_uiState.value.isSaving) return
            _uiState.update { it.copy(isSaving = true, error = false, lastArchived = null) }
            viewModelScope.launch {
                try {
                    when (notice.kind) {
                        is MapShapeKind.GrowingSpace -> restoreGrowingSpace(notice.shapeId)
                        is MapShapeKind.SpatialObject -> restoreSpatialObject(notice.shapeId)
                        is MapShapeKind.Plant -> restorePlantInstance(notice.shapeId)
                        is MapShapeKind.Area -> restoreArea(notice.shapeId)
                    }
                    _uiState.update { it.copy(isSaving = false, selectedShapeId = notice.shapeId) }
                } catch (e: DomainError) {
                    handleSaveError("Failed to undo archive for ${notice.shapeId}", e)
                } catch (e: IllegalArgumentException) {
                    handleSaveError("Failed to undo archive for ${notice.shapeId}", e)
                } catch (e: IllegalStateException) {
                    handleSaveError("Failed to undo archive for ${notice.shapeId}", e)
                }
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
            _uiState.update { it.copy(isSaving = true, error = false) }
            viewModelScope.launch {
                try {
                    applyUndoOperation(shape)
                    _uiState.update { state ->
                        val clearDetached =
                            shape.kind is MapShapeKind.Plant && state.lastDetachedPlant?.plantInstanceId == shape.id
                        state.copy(
                            isSaving = false,
                            lastDetachedPlant = if (clearDetached) null else state.lastDetachedPlant,
                        )
                    }
                } catch (e: DomainError) {
                    handleSaveError("Failed to undo edit for ${shape.id}", e)
                } catch (e: IllegalArgumentException) {
                    handleSaveError("Failed to undo edit for ${shape.id}", e)
                } catch (e: IllegalStateException) {
                    handleSaveError("Failed to undo edit for ${shape.id}", e)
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
                is MapShapeKind.GrowingSpace -> undoGrowingSpaceGeometry(shape.id)
                is MapShapeKind.SpatialObject -> undoSpatialObjectGeometry(shape.id)
                is MapShapeKind.Area -> {
                    val previous = areaUndoHistory[shape.id]?.removeLastOrNull()
                    if (previous != null) updateArea.updateGeometry(shape.id, previous)
                }
                is MapShapeKind.Plant -> {
                    val previous = plantUndoHistory[shape.id]?.removeLastOrNull()
                    if (previous != null) {
                        updatePlantInstanceLocation(shape.id, previous, UNDO_REASON)
                    }
                }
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

        private fun handleSaveError(
            message: String,
            error: Throwable,
        ) {
            Log.w(TAG, message, error)
            _uiState.update { it.copy(isSaving = false, error = true) }
        }

        companion object {
            private const val TAG = "GardenMapEditVM"
            private const val MAX_UNDO_HISTORY = 20
            private const val DEFAULT_GARDEN_NAME = "My Garden"
            private const val MAP_EDIT_REASON = "Edited on map"
            private const val PLANT_MOVE_REASON = "Moved on map"
            private const val UNDO_REASON = "Undo map edit"
            private const val SPACE_PLACED_REASON = "Placed on map"

            fun hasManualDimensions(space: GrowingSpace): Boolean = MapPlacementHelper.hasManualDimensions(space)
        }
    }
