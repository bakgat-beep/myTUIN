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
        val areaId: String? = null,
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
    ) : MapShapeKind

    data class Plant(
        val plantName: String,
        val isPlanned: Boolean = false,
        val isHistorical: Boolean = false,
        val growingSpaceId: String? = null,
        val areaId: String? = null,
        val plantId: String? = null,
        val canonicalPlantName: String? = null,
        val plantFamily: String? = null,
    ) : MapShapeKind {
        fun iconKind(): PlantIconKind =
            PlantIconResolver.resolve(
                plantId = plantId,
                plantName = plantName,
                canonicalName = canonicalPlantName,
                family = plantFamily,
            )
    }
}
