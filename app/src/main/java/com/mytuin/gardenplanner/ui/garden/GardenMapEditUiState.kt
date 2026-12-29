package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace

/**
 * Durable edit state for the Garden map (Step 9g).
 *
 * Selection, save-in-flight and save-error are ViewModel state
 * because they survive recomposition and configuration change.
 * Mid-gesture state lives in MapEditorController.
 */
data class ArchivedMapShapeNotice(
    val shapeId: String,
    val shapeName: String?,
    val kind: MapShapeKind,
    val nonce: Long,
)

data class PendingPlantSpaceChoice(
    val plantShape: MapShape,
    val newGeometry: Geometry,
    val candidates: List<GrowingSpace>,
    val spatialObjectId: String? = null,
)

data class DetachedPlantNotice(
    val plantInstanceId: String,
    val plantName: String?,
    val previousGrowingSpaceId: String,
    val previousSpatialObjectId: String?,
    val previousGeometry: Geometry,
    val nonce: Long,
)

data class PlantsOutsideSpaceNotice(
    val spaceId: String,
    val outsideCount: Int,
    val nonce: Long,
)

data class GardenMapEditUiState(
    val selectedShapeId: String? = null,
    val isSaving: Boolean = false,
    val error: Boolean = false,
    val canUndoSelected: Boolean = false,
    val lastArchived: ArchivedMapShapeNotice? = null,
    val lastDetachedPlant: DetachedPlantNotice? = null,
    val plantsOutsideSpaceNotice: PlantsOutsideSpaceNotice? = null,
    val pendingPlantSpaceChoice: PendingPlantSpaceChoice? = null,
    val pendingEnterMoveSpaceId: String? = null,
)
