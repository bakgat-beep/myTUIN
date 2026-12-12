package com.mytuin.gardenplanner.ui.garden

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GeometryDimensionsCalculator
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.NewArea
import com.mytuin.gardenplanner.domain.model.garden.NewGarden
import com.mytuin.gardenplanner.domain.model.garden.NewGrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.NewPlantInstanceLocation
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
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(GardenMapEditUiState())
        val uiState: StateFlow<GardenMapEditUiState> = _uiState.asStateFlow()
        private var archiveNoticeNonce: Long = 0L

        fun selectShape(id: String) {
            _uiState.update { it.copy(selectedShapeId = id) }
        }

        fun clearSelection() {
            _uiState.update { it.copy(selectedShapeId = null) }
        }

        fun saveGeometry(
            shape: MapShape,
            geometry: Geometry,
            growingSpaces: List<GrowingSpace> = emptyList(),
        ) {
            if (_uiState.value.isSaving) return
            when (val kind = shape.kind) {
                is MapShapeKind.Plant -> handleSavePlantGeometry(shape, kind, geometry, growingSpaces)
                is MapShapeKind.GrowingSpace,
                is MapShapeKind.SpatialObject,
                is MapShapeKind.Area,
                -> saveNonPlantGeometry(shape, geometry)
            }
        }

        private fun handleSavePlantGeometry(
            shape: MapShape,
            kind: MapShapeKind.Plant,
            geometry: Geometry,
            growingSpaces: List<GrowingSpace>,
        ) {
            val point = MapEditorGeometryOps.centroidOf(geometry)
            val candidates =
                if (point != null && growingSpaces.isNotEmpty()) {
                    MapEditorGeometryOps.findGrowingSpacesForPoint(point, growingSpaces)
                } else {
                    emptyList()
                }
            val currentSpaceId = kind.growingSpaceId
            val keepsExisting = currentSpaceId != null && candidates.any { it.id == currentSpaceId }
            if (!keepsExisting && candidates.size > 1) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        error = false,
                        pendingPlantSpaceChoice = PendingPlantSpaceChoice(shape, geometry, candidates),
                    )
                }
                return
            }
            val targetSpaceId =
                when {
                    keepsExisting -> currentSpaceId
                    candidates.size == 1 -> candidates.single().id
                    else -> currentSpaceId
                }
            persistPlantMove(shape.id, targetSpaceId, geometry)
        }

        fun confirmPlantMoveSpace(spaceId: String) {
            val pending = _uiState.value.pendingPlantSpaceChoice ?: return
            if (pending.candidates.none { it.id == spaceId } || _uiState.value.isSaving) return
            _uiState.update { it.copy(pendingPlantSpaceChoice = null) }
            persistPlantMove(pending.plantShape.id, spaceId, pending.newGeometry)
        }

        fun dismissPlantMoveSpaceChoice() {
            _uiState.update { it.copy(pendingPlantSpaceChoice = null) }
        }

        private fun persistPlantMove(
            plantInstanceId: String,
            growingSpaceId: String?,
            geometry: Geometry,
        ) {
            _uiState.update { it.copy(isSaving = true, error = false) }
            viewModelScope.launch {
                try {
                    updatePlantInstanceLocation(
                        plantInstanceId = plantInstanceId,
                        location =
                            NewPlantInstanceLocation(
                                growingSpaceId = growingSpaceId,
                                geometry = geometry,
                            ),
                        reason = PLANT_MOVE_REASON,
                    )
                    _uiState.update { it.copy(isSaving = false) }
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
        ) {
            _uiState.update { it.copy(isSaving = true, error = false) }
            viewModelScope.launch {
                try {
                    when (shape.kind) {
                        is MapShapeKind.GrowingSpace ->
                            updateGrowingSpaceGeometry(shape.id, geometry, MAP_EDIT_REASON)
                        is MapShapeKind.SpatialObject ->
                            updateSpatialObjectGeometry(shape.id, geometry, MAP_EDIT_REASON)
                        is MapShapeKind.Area ->
                            updateArea.updateGeometry(shape.id, geometry)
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
        ) {
            if (_uiState.value.isSaving) return
            _uiState.update { it.copy(isSaving = true, error = false) }
            viewModelScope.launch {
                try {
                    updateGrowingSpaceGeometry(spaceId, geometry, SPACE_PLACED_REASON)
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

        fun createSpaceOnMap(
            gardenId: String?,
            name: String,
            spaceType: GrowingSpaceType,
            geometry: Geometry,
            widthMetres: Double? = null,
            lengthMetres: Double? = null,
        ) {
            if (_uiState.value.isSaving || name.isBlank()) return
            _uiState.update { it.copy(isSaving = true, error = false) }
            viewModelScope.launch {
                try {
                    val resolvedGardenId =
                        gardenId ?: observeActiveGarden().firstOrNull()?.id
                            ?: createGarden(NewGarden(name = "My Garden")).also { newGardenId ->
                                setActiveGarden(newGardenId)
                            }
                    val derived = GeometryDimensionsCalculator.computeDimensions(geometry)
                    val newId =
                        createGrowingSpace(
                            NewGrowingSpace(
                                gardenId = resolvedGardenId,
                                name = name.trim(),
                                spaceType = spaceType,
                                geometry = geometry,
                                widthMetres = widthMetres ?: derived?.widthMetres,
                                lengthMetres = lengthMetres ?: derived?.lengthMetres,
                                areaSquareMetres = derived?.areaSquareMetres,
                            ),
                        )
                    _uiState.update { it.copy(isSaving = false, selectedShapeId = newId) }
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to create growing space on map", e)
                    _uiState.update { it.copy(isSaving = false, error = true) }
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to create growing space on map", e)
                    _uiState.update { it.copy(isSaving = false, error = true) }
                }
            }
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

        fun createAreaOnMap(
            gardenId: String?,
            name: String,
            areaType: AreaType,
            geometry: Geometry,
            description: String? = null,
        ) {
            if (_uiState.value.isSaving || name.isBlank()) return
            _uiState.update { it.copy(isSaving = true, error = false) }
            viewModelScope.launch {
                try {
                    val resolvedGardenId =
                        gardenId ?: observeActiveGarden().firstOrNull()?.id
                            ?: createGarden(NewGarden(name = "My Garden")).also { newGardenId ->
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
                    Log.w(TAG, "Failed to create area on map", e)
                    _uiState.update { it.copy(isSaving = false, error = true) }
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to create area on map", e)
                    _uiState.update { it.copy(isSaving = false, error = true) }
                }
            }
        }

        fun autoPlaceUnplacedSpaces(
            unplacedSpaces: List<GrowingSpace>,
            existingShapes: List<MapShape>,
        ) {
            if (_uiState.value.isSaving || unplacedSpaces.isEmpty()) return
            _uiState.update { it.copy(isSaving = true, error = false) }
            viewModelScope.launch {
                try {
                    val occupied = existingShapes.map { it.geometry }.toMutableList()
                    unplacedSpaces.forEach { space ->
                        val width = space.widthMetres?.takeIf { it > 0.0 } ?: DEFAULT_AUTO_PLACE_WIDTH_M
                        val length = space.lengthMetres?.takeIf { it > 0.0 } ?: DEFAULT_AUTO_PLACE_LENGTH_M
                        val rect = MapEditorGeometryOps.nextNonOverlappingRect(occupied, width, length)
                        updateGrowingSpaceGeometry(space.id, rect, SPACE_PLACED_REASON)
                        occupied += rect
                    }
                    _uiState.update { it.copy(isSaving = false) }
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to auto-place growing spaces", e)
                    _uiState.update { it.copy(isSaving = false, error = true) }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to auto-place growing spaces", e)
                    _uiState.update { it.copy(isSaving = false, error = true) }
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
                    Log.w(TAG, "Failed to archive ${shape.id}", e)
                    _uiState.update { it.copy(isSaving = false, error = true) }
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
                    Log.w(TAG, "Failed to undo archive for ${notice.shapeId}", e)
                    _uiState.update { it.copy(isSaving = false, error = true) }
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
            if (_uiState.value.isSaving) return
            _uiState.update { it.copy(isSaving = true, error = false) }
            viewModelScope.launch {
                try {
                    when (shape.kind) {
                        is MapShapeKind.GrowingSpace -> undoGrowingSpaceGeometry(shape.id)
                        is MapShapeKind.SpatialObject -> undoSpatialObjectGeometry(shape.id)
                        is MapShapeKind.Plant, is MapShapeKind.Area -> Unit
                    }
                    _uiState.update { it.copy(isSaving = false) }
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to undo edit for ${shape.id}", e)
                    _uiState.update { it.copy(isSaving = false, error = true) }
                }
            }
        }

        fun onErrorHandled() {
            _uiState.update { it.copy(error = false) }
        }

        private fun handleSaveError(
            message: String,
            error: Throwable,
        ) {
            Log.w(TAG, message, error)
            _uiState.update { it.copy(isSaving = false, error = true) }
        }

        private companion object {
            const val TAG = "GardenMapEditVM"
            const val MAP_EDIT_REASON = "Edited on map"
            const val PLANT_MOVE_REASON = "Moved on map"
            const val SPACE_PLACED_REASON = "Placed on map"
            const val DEFAULT_AUTO_PLACE_WIDTH_M = 1.5
            const val DEFAULT_AUTO_PLACE_LENGTH_M = 2.0
        }
    }
