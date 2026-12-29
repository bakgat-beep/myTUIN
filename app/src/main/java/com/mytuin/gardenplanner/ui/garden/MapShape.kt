package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.InfrastructureType
import com.mytuin.gardenplanner.ui.components.PlantIconKind
import com.mytuin.gardenplanner.ui.components.PlantIconResolver

/**
 * One drawable shape on the garden map.
 *
 * Bundles the domain geometry with semantic kind (growing space /
 * spatial object / area / plant) plus subtype used by MapShapeStyle.
 */
data class MapShape(
    val id: String,
    val kind: MapShapeKind,
    val geometry: Geometry,
)

sealed interface MapShapeKind {
    data class GrowingSpace(
        val type: GrowingSpaceType,
        val plantNames: List<String> = emptyList(),
        val name: String = "",
        val thematicStyle: ShapeStyle? = null,
        val overlayBadge: String? = null,
        @androidx.annotation.StringRes val overlayBadgeRes: Int? = null,
        val overlayBadgeArgs: List<Any> = emptyList(),
        val areaId: String? = null,
        val containedPlantTags: List<SpacePlantFilterTag> = emptyList(),
        val totalPlantCount: Int = 0,
    ) : MapShapeKind

    data class SpatialObject(
        val type: InfrastructureType,
        val name: String = "",
        val areaId: String? = null,
    ) : MapShapeKind

    data class Area(
        val name: String = "",
        val areaType: AreaType = AreaType.ZONE,
        val description: String? = null,
        val spaceCount: Int = 0,
        val containedPlantTags: List<SpacePlantFilterTag> = emptyList(),
    ) : MapShapeKind

    data class Plant(
        val plantName: String,
        val isPlanned: Boolean = false,
        val isHistorical: Boolean = false,
        val growingSpaceId: String? = null,
        val spatialObjectId: String? = null,
        val areaId: String? = null,
        val plantId: String? = null,
        val canonicalPlantName: String? = null,
        val plantFamily: String? = null,
        val cultivarId: String? = null,
        val cultivarName: String? = null,
        val seasonMatch: MapSeasonMatch = MapSeasonMatch.NONE,
        val quantity: Int? = null,
        val plantIconKey: String? = null,
        val cultivarIconKey: String? = null,
        val instanceIconKey: String? = null,
        val spreadPoints: List<com.mytuin.gardenplanner.domain.model.garden.Coordinate> = emptyList(),
    ) : MapShapeKind {
        fun iconKind(): PlantIconKind =
            PlantIconResolver.resolve(
                plantId = plantId,
                plantName = plantName,
                canonicalName = canonicalPlantName,
                family = plantFamily,
                plantIconKey = plantIconKey,
                cultivarIconKey = cultivarIconKey,
                instanceIconKey = instanceIconKey,
            )
    }
}
