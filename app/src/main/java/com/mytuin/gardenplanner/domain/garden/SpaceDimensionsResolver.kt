package com.mytuin.gardenplanner.domain.garden

import com.mytuin.gardenplanner.domain.model.garden.GeometryDimensionsCalculator
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import kotlin.math.PI

/**
 * Resolves effective growing-space dimensions, area, and volume with provenance
 * tracking so callers can distinguish explicit measurements from computed values.
 */
internal object SpaceDimensionsResolver {
    fun resolveDimensions(space: GrowingSpace): SpaceDimensionsSummary {
        val geomDims = space.geometry?.let { GeometryDimensionsCalculator.computeDimensions(it) }
        val lengthM = space.lengthMetres?.takeIf { it > 0.0 } ?: geomDims?.lengthMetres?.takeIf { it > 0.0 }
        val widthM = space.widthMetres?.takeIf { it > 0.0 } ?: geomDims?.widthMetres?.takeIf { it > 0.0 }
        val heightM = space.heightMetres?.takeIf { it > 0.0 }
        val diameterM = space.diameterMetres?.takeIf { it > 0.0 }

        val (areaSqM, areaSource) = resolveArea(space, lengthM, widthM, diameterM, geomDims?.areaSquareMetres)
        val explicitVolume = space.volumeCubicMetres?.takeIf { it > 0.0 }
        val computedVolume =
            if (explicitVolume == null && areaSqM != null && heightM != null) {
                areaSqM * heightM
            } else {
                null
            }
        return SpaceDimensionsSummary(
            lengthMetres = lengthM,
            widthMetres = widthM,
            heightMetres = heightM,
            diameterMetres = diameterM,
            areaSquareMetres = areaSqM,
            volumeCubicMetres = explicitVolume ?: computedVolume,
            areaSource = areaSource,
            volumeIsComputed = explicitVolume == null && computedVolume != null,
        )
    }

    private fun resolveArea(
        space: GrowingSpace,
        lengthM: Double?,
        widthM: Double?,
        diameterM: Double?,
        geomAreaSqM: Double?,
    ): Pair<Double?, DimensionSource> {
        val explicitArea = space.areaSquareMetres?.takeIf { it > 0.0 }
        val explicitLength = space.lengthMetres?.takeIf { it > 0.0 }
        val explicitWidth = space.widthMetres?.takeIf { it > 0.0 }
        return when {
            explicitArea != null -> explicitArea to DimensionSource.EXPLICIT_AREA
            diameterM != null -> {
                val radius = diameterM / 2.0
                (PI * radius * radius) to DimensionSource.DIAMETER
            }
            explicitLength != null && explicitWidth != null ->
                (explicitLength * explicitWidth) to DimensionSource.EXPLICIT_RECT
            geomAreaSqM != null && geomAreaSqM > 0.0 ->
                geomAreaSqM to DimensionSource.COMPUTED_GEOMETRY
            lengthM != null && widthM != null ->
                (lengthM * widthM) to DimensionSource.COMPUTED_GEOMETRY
            else -> null to DimensionSource.UNKNOWN
        }
    }
}
