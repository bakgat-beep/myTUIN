package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GeometryDimensionsCalculator
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.NewGrowingSpace
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType

internal data class PlantSpaceDropResolution(
    val candidates: List<GrowingSpace>,
    val targetSpaceId: String?,
    val isAmbiguous: Boolean,
)

internal object MapPlacementHelper {
    private const val DEFAULT_AUTO_PLACE_WIDTH_M = 1.5
    private const val DEFAULT_AUTO_PLACE_LENGTH_M = 2.0

    fun hasManualDimensions(space: GrowingSpace): Boolean =
        space.lengthMetres != null ||
            space.widthMetres != null ||
            space.diameterMetres != null ||
            space.areaSquareMetres != null ||
            space.volumeCubicMetres != null

    fun resolvePlantSpaceDrop(
        geometry: Geometry,
        currentSpaceId: String?,
        growingSpaces: List<GrowingSpace>,
    ): PlantSpaceDropResolution {
        val point = MapEditorGeometryOps.centroidOf(geometry)
        val exactCandidates =
            if (point != null && growingSpaces.isNotEmpty()) {
                MapEditorGeometryOps.findExactGrowingSpacesForPoint(point, growingSpaces)
            } else {
                emptyList()
            }
        val candidates =
            exactCandidates.ifEmpty {
                if (point != null && growingSpaces.isNotEmpty()) {
                    MapEditorGeometryOps.findGrowingSpacesForPoint(point, growingSpaces)
                } else {
                    emptyList()
                }
            }
        val keepsExisting =
            currentSpaceId != null &&
                if (exactCandidates.isNotEmpty()) {
                    exactCandidates.any { it.id == currentSpaceId }
                } else {
                    candidates.size == 1 && candidates.single().id == currentSpaceId
                }
        val isAmbiguous = !keepsExisting && candidates.size > 1
        val targetSpaceId =
            when {
                keepsExisting -> currentSpaceId
                candidates.size == 1 -> candidates.single().id
                else -> null
            }
        return PlantSpaceDropResolution(candidates, targetSpaceId, isAmbiguous)
    }

    @Suppress("LongParameterList")
    fun buildNewGrowingSpace(
        gardenId: String,
        name: String,
        spaceType: GrowingSpaceType,
        geometry: Geometry,
        widthMetres: Double?,
        lengthMetres: Double?,
        areaId: String?,
    ): NewGrowingSpace {
        val derived = GeometryDimensionsCalculator.computeDimensions(geometry)
        val resolvedArea =
            if (widthMetres != null && lengthMetres != null) {
                widthMetres * lengthMetres
            } else {
                derived?.areaSquareMetres
            }
        val derivedDiameter =
            if (geometry is Geometry.Polygon) {
                GeometryDimensionsCalculator.approximateDiameterMetres(geometry.ring)
            } else {
                null
            }
        return NewGrowingSpace(
            gardenId = gardenId,
            name = name.trim(),
            spaceType = spaceType,
            geometry = geometry,
            widthMetres = widthMetres ?: derived?.widthMetres,
            lengthMetres = lengthMetres ?: derived?.lengthMetres,
            diameterMetres = derivedDiameter,
            areaSquareMetres = resolvedArea,
            areaId = areaId,
        )
    }

    fun inferContainingAreaId(
        geometry: Geometry,
        areaShapes: List<MapShape>,
    ): String? {
        if (areaShapes.isEmpty()) return null
        val centroid = MapEditorGeometryOps.centroidOf(geometry) ?: return null
        return areaShapes
            .filter { it.kind is MapShapeKind.Area && it.geometry is Geometry.Polygon }
            .filter { MapEditorGeometryOps.containsPoint(it.geometry, centroid) }
            .minByOrNull { shape ->
                GeometryDimensionsCalculator.polygonAreaSquareMetres((shape.geometry as Geometry.Polygon).ring)
            }?.id
    }

    fun inferContainingAreaIdFromAreas(
        geometry: Geometry,
        areas: List<Area>,
    ): String? {
        if (areas.isEmpty()) return null
        val centroid = MapEditorGeometryOps.centroidOf(geometry) ?: return null
        return areas
            .mapNotNull { area -> (area.geometry as? Geometry.Polygon)?.let { area to it } }
            .filter { (_, poly) -> MapEditorGeometryOps.containsPoint(poly, centroid) }
            .minByOrNull { (_, poly) ->
                GeometryDimensionsCalculator.polygonAreaSquareMetres(poly.ring)
            }?.first
            ?.id
    }

    fun resolveAutoPlaceGeometry(
        space: GrowingSpace,
        occupied: List<Geometry>,
    ): Geometry {
        val diameter = space.diameterMetres?.takeIf { it.isFinite() && it > 0.0 }
        val explicitW = space.widthMetres?.takeIf { it.isFinite() && it > 0.0 }
        val explicitL = space.lengthMetres?.takeIf { it.isFinite() && it > 0.0 }
        val width = explicitW ?: diameter ?: DEFAULT_AUTO_PLACE_WIDTH_M
        val length = explicitL ?: diameter ?: DEFAULT_AUTO_PLACE_LENGTH_M
        val placement = MapEditorGeometryOps.nextNonOverlappingRect(occupied, width, length)
        val isCircular = diameter != null && explicitW == null && explicitL == null
        val center = if (isCircular) MapEditorGeometryOps.centroidOf(placement) else null
        return if (isCircular && center != null) {
            MapEditorGeometryOps.circlePolygon(center.x, center.y, diameter)
        } else {
            placement
        }
    }
}
