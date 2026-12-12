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
)

data class GardenMapEditUiState(
    val selectedShapeId: String? = null,
    val isSaving: Boolean = false,
    val error: Boolean = false,
    val lastArchived: ArchivedMapShapeNotice? = null,
    val pendingPlantSpaceChoice: PendingPlantSpaceChoice? = null,
)
