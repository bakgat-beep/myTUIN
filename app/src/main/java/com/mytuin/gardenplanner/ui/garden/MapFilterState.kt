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
    CAPACITY,
    SUITABILITY,
}

enum class MapSeasonFilter {
    ANY,
    ACTIVE_THIS_MONTH,
    UPCOMING,
}

enum class MapSeasonMatch {
    NONE,
    ACTIVE,
    UPCOMING,
}

data class MapFilterOption(
    val id: String,
    val label: String,
)

data class MapFilterOptions(
    val plants: List<MapFilterOption> = emptyList(),
    val families: List<String> = emptyList(),
    val cultivars: List<MapFilterOption> = emptyList(),
)

data class SpacePlantFilterTag(
    val plantId: String?,
    val family: String?,
    val cultivarId: String?,
    val seasonMatch: MapSeasonMatch = MapSeasonMatch.NONE,
)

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
    val selectedSuitabilityPlantId: String? = null,
    val selectedAreaId: String? = null,
    val selectedPlantId: String? = null,
    val selectedPlantFamily: String? = null,
    val selectedCultivarId: String? = null,
    val seasonFilter: MapSeasonFilter = MapSeasonFilter.ANY,
) {
    val hasPlantContentFilter: Boolean
        get() =
            selectedPlantId != null ||
                selectedPlantFamily != null ||
                selectedCultivarId != null ||
                seasonFilter != MapSeasonFilter.ANY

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
                selectedSuitabilityPlantId == null &&
                selectedAreaId == null &&
                !hasPlantContentFilter &&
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
        if (selectedAreaId != null && !matchesSelectedArea(shape, selectedAreaId)) return false
        if (hasPlantContentFilter && !matchesPlantContentFilter(shape.kind)) return false
        return true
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

    private fun matchesPlantContentFilter(kind: MapShapeKind): Boolean =
        when (kind) {
            is MapShapeKind.Plant ->
                matchesTag(
                    SpacePlantFilterTag(
                        plantId = kind.plantId,
                        family = kind.plantFamily,
                        cultivarId = kind.cultivarId,
                        seasonMatch = kind.seasonMatch,
                    ),
                )
            is MapShapeKind.GrowingSpace -> kind.containedPlantTags.any(::matchesTag)
            is MapShapeKind.Area -> kind.containedPlantTags.any(::matchesTag)
            is MapShapeKind.SpatialObject -> false
        }

    private fun matchesTag(tag: SpacePlantFilterTag): Boolean {
        val matchesPlant = selectedPlantId == null || tag.plantId == selectedPlantId
        val matchesFamily =
            selectedPlantFamily == null || tag.family.equals(selectedPlantFamily, ignoreCase = true)
        val matchesCultivar = selectedCultivarId == null || tag.cultivarId == selectedCultivarId
        val matchesSeason =
            when (seasonFilter) {
                MapSeasonFilter.ANY -> true
                MapSeasonFilter.ACTIVE_THIS_MONTH -> tag.seasonMatch == MapSeasonMatch.ACTIVE
                MapSeasonFilter.UPCOMING -> tag.seasonMatch == MapSeasonMatch.UPCOMING
            }
        return matchesPlant && matchesFamily && matchesCultivar && matchesSeason
    }
}
