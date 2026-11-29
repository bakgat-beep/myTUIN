package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.InfrastructureType

enum class MapThematicOverlay {
    NONE,
    SOIL,
    LIGHT,
    WATER,
    ROTATION,
    PROBLEMS,
    EXPERIMENTS,
}

/**
 * View-only filter and thematic overlay state for the Garden map.
 */
data class MapFilterState(
    val showAreas: Boolean = true,
    val showGrowingSpaces: Boolean = true,
    val showSpatialObjects: Boolean = true,
    val showPlants: Boolean = true,
    val hiddenGrowingSpaceTypes: Set<GrowingSpaceType> = emptySet(),
    val hiddenInfrastructureTypes: Set<InfrastructureType> = emptySet(),
    val showPlannedPlants: Boolean = true,
    val showActivePlants: Boolean = true,
    val showHistoricalPlants: Boolean = false,
    val activeOverlay: MapThematicOverlay = MapThematicOverlay.NONE,
) {
    val isDefault: Boolean
        get() =
            showAreas &&
                showGrowingSpaces &&
                showSpatialObjects &&
                showPlants &&
                showPlannedPlants &&
                showActivePlants &&
                !showHistoricalPlants &&
                activeOverlay == MapThematicOverlay.NONE &&
                hiddenGrowingSpaceTypes.isEmpty() &&
                hiddenInfrastructureTypes.isEmpty()

    val visibleKindCount: Int
        get() =
            (if (showAreas) 1 else 0) +
                (if (showGrowingSpaces) 1 else 0) +
                (if (showSpatialObjects) 1 else 0) +
                (if (showPlants) 1 else 0)

    fun isShapeVisible(shape: MapShape): Boolean =
        when (val kind = shape.kind) {
            is MapShapeKind.Area -> showAreas
            is MapShapeKind.GrowingSpace -> showGrowingSpaces && kind.type !in hiddenGrowingSpaceTypes
            is MapShapeKind.SpatialObject -> showSpatialObjects && kind.type !in hiddenInfrastructureTypes
            is MapShapeKind.Plant ->
                showPlants &&
                    when {
                        kind.isHistorical -> showHistoricalPlants
                        kind.isPlanned -> showPlannedPlants
                        else -> showActivePlants
                    }
        }
}
