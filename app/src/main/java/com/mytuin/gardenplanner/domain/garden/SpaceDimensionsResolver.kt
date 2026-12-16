package com.mytuin.gardenplanner.domain.garden

import com.mytuin.gardenplanner.domain.model.garden.GeometryDimensionsCalculator
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import kotlin.math.PI

/**
 * Resolves effective growing-space dimensions, area, and volume with provenance
 * tracking so callers can distinguish explicit measurements from computed values.
 */
internal object SpaceDimensionsResolver {
    private fun Double?.positiveFinite(): Double? = this?.takeIf { it.isFinite() && it > 0.0 }

    fun resolveDimensions(space: GrowingSpace): SpaceDimensionsSummary {
        val geomDims = space.geometry?.let { GeometryDimensionsCalculator.computeDimensions(it) }
        val lengthM = space.lengthMetres.positiveFinite() ?: geomDims?.lengthMetres.positiveFinite()
        val widthM = space.widthMetres.positiveFinite() ?: geomDims?.widthMetres.positiveFinite()
        val heightM = space.heightMetres.positiveFinite()
        val diameterM = space.diameterMetres.positiveFinite()

        val (areaSqM, areaSource) = resolveArea(space, lengthM, widthM, diameterM, geomDims?.areaSquareMetres)
        val explicitVolume = space.volumeCubicMetres.positiveFinite()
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
        val explicitArea = space.areaSquareMetres.positiveFinite()
        val explicitLength = space.lengthMetres.positiveFinite()
        val explicitWidth = space.widthMetres.positiveFinite()
        val safeGeomArea = geomAreaSqM.positiveFinite()
        return when {
            explicitArea != null -> explicitArea to DimensionSource.EXPLICIT_AREA
            diameterM != null -> {
                val radius = diameterM / 2.0
                (PI * radius * radius) to DimensionSource.DIAMETER
            }
            explicitLength != null && explicitWidth != null ->
                (explicitLength * explicitWidth) to DimensionSource.EXPLICIT_RECT
            safeGeomArea != null ->
                safeGeomArea to DimensionSource.COMPUTED_GEOMETRY
            lengthM != null && widthM != null ->
                (lengthM * widthM) to DimensionSource.COMPUTED_GEOMETRY
            else -> null to DimensionSource.UNKNOWN
        }
    }
}
