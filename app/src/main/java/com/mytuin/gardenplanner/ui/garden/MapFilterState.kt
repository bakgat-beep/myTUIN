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
    val selectedAreaId: String? = null,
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
                selectedAreaId == null &&
                hiddenGrowingSpaceTypes.isEmpty() &&
                hiddenInfrastructureTypes.isEmpty()

    val visibleKindCount: Int
        get() =
            (if (showAreas) 1 else 0) +
                (if (showGrowingSpaces) 1 else 0) +
                (if (showSpatialObjects) 1 else 0) +
                (if (showPlants) 1 else 0)

    fun isShapeVisible(shape: MapShape): Boolean {
        if (!isKindVisible(shape.kind)) return false
        val areaFilter = selectedAreaId ?: return true
        return matchesSelectedArea(shape, areaFilter)
    }

    private fun isKindVisible(kind: MapShapeKind): Boolean =
        when (kind) {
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

    private fun matchesSelectedArea(
        shape: MapShape,
        areaFilter: String,
    ): Boolean =
        when (val kind = shape.kind) {
            is MapShapeKind.Area -> shape.id == areaFilter
            is MapShapeKind.GrowingSpace -> kind.areaId == areaFilter
            is MapShapeKind.SpatialObject -> kind.areaId == areaFilter
            is MapShapeKind.Plant -> kind.areaId == areaFilter
        }
}
