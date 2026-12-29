package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject

/**
 * State for the Garden map screen (Steps 9f and 9h).
 *
 * Six distinct states. The user must understand which applies —
 * the empty-state message differs materially between:
 *   NoGarden        ("create a garden")
 *   NoGeometries    ("add a shape")
 *   AllLayersHidden ("your filters hide everything; reset them")
 *
 * AllLayersHidden is distinct from NoGeometries because the fix is
 * different: reset the filters vs create a shape. Folding them
 * together would make both messages half-wrong in the other case.
 */
sealed interface GardenMapUiState {
    data object Loading : GardenMapUiState

    data object NoGarden : GardenMapUiState

    data object NoGeometries : GardenMapUiState

    data object AllLayersHidden : GardenMapUiState

    data class Ready(
        val gardenName: String,
        val origin: Wgs84,
        val shapes: List<MapShape>,
        val viewport: MapViewport,
        val gardenId: String? = null,
        val growingSpaces: List<GrowingSpace> = emptyList(),
        val unplacedSpaces: List<GrowingSpace> = emptyList(),
        val areas: List<Area> = emptyList(),
        val unplacedAreas: List<Area> = emptyList(),
        val spatialObjects: List<SpatialObject> = emptyList(),
        val plantInstances: List<PlantInstance> = emptyList(),
        val overlayLegend: List<MapOverlayLegendItem> = emptyList(),
        val gardens: List<Garden> = emptyList(),
        val filterOptions: MapFilterOptions = MapFilterOptions(),
        val suitabilityPlantOptions: List<MapFilterOption> = emptyList(),
        val suitabilityEvaluationFailed: Boolean = false,
        val occupiedGeometries: List<Geometry> = emptyList(),
        val hasValidCoordinates: Boolean = false,
    ) : GardenMapUiState

    data object Error : GardenMapUiState
}
