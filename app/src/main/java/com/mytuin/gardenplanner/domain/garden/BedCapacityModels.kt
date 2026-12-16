package com.mytuin.gardenplanner.domain.garden

enum class DimensionSource {
    EXPLICIT_AREA,
    EXPLICIT_RECT,
    DIAMETER,
    COMPUTED_GEOMETRY,
    UNKNOWN,
}

enum class OccupancyStatus {
    EMPTY,
    PLENTY_OF_ROOM,
    NEAR_CAPACITY,
    FULL,
    OVERCROWDED,
    UNKNOWN_DIMENSIONS,
}

data class SpaceDimensionsSummary(
    val lengthMetres: Double?,
    val widthMetres: Double?,
    val heightMetres: Double?,
    val diameterMetres: Double?,
    val areaSquareMetres: Double?,
    val volumeCubicMetres: Double?,
    val areaSource: DimensionSource,
    val volumeIsComputed: Boolean,
) {
    val effectiveDepthCm: Double?
        get() = heightMetres?.let { it * CM_PER_METRE }

    val minHorizontalCm: Double?
        get() =
            listOfNotNull(lengthMetres, widthMetres, diameterMetres)
                .filter { it > 0.0 }
                .minOrNull()
                ?.let { it * CM_PER_METRE }

    val areaIsComputed: Boolean
        get() = areaSource != DimensionSource.EXPLICIT_AREA && areaSource != DimensionSource.UNKNOWN

    companion object {
        private const val CM_PER_METRE = 100.0
    }
}

enum class SpacingResolutionSource {
    CULTIVAR_OVERRIDE,
    TYPICAL_FACT,
    RANGE_MIDPOINT,
    CONSERVATIVE_MAX,
    MATURE_WIDTH,
    LOWER_BOUND_FALLBACK,
    DEFAULT_FALLBACK,
}

data class ResolvedFactCentimetres(
    val valueCm: Double,
    val isEstimated: Boolean,
    val source: SpacingResolutionSource,
)

data class PlantSpacingSpec(
    val plantId: String,
    val plantName: String,
    val cultivarId: String?,
    val cultivarName: String?,
    val spacingCm: Double,
    val minSpacingCm: Double?,
    val maxSpacingCm: Double?,
    val rowSpacingCm: Double?,
    val matureWidthCm: Double?,
    val isEstimatedFallback: Boolean,
    val isCultivarOverride: Boolean,
    val resolutionSource: SpacingResolutionSource = SpacingResolutionSource.TYPICAL_FACT,
) {
    val effectiveRowSpacingCm: Double
        get() = rowSpacingCm ?: spacingCm

    val footprintSqM: Double
        get() = (spacingCm / CM_PER_METRE) * (effectiveRowSpacingCm / CM_PER_METRE)

    companion object {
        private const val CM_PER_METRE = 100.0
    }
}

data class OccupiedCropShare(
    val instanceId: String,
    val plantId: String,
    val plantName: String,
    val cultivarName: String?,
    val quantity: Int,
    val isPlanned: Boolean,
    val spacingCm: Double,
    val rowSpacingCm: Double?,
    val isEstimatedSpacing: Boolean,
    val occupiedSqM: Double,
    val percentOfBed: Double?,
    val resolutionSource: SpacingResolutionSource = SpacingResolutionSource.TYPICAL_FACT,
)

data class BedCapacitySummary(
    val spaceId: String,
    val spaceName: String,
    val dimensions: SpaceDimensionsSummary,
    val activeOccupiedSqM: Double,
    val plannedOccupiedSqM: Double,
    val remainingSqM: Double?,
    val overageSqM: Double,
    val utilizationPercent: Double?,
    val activeUtilizationPercent: Double?,
    val plannedUtilizationPercent: Double?,
    val status: OccupancyStatus,
    val cropShares: List<OccupiedCropShare>,
) {
    val totalCommittedSqM: Double
        get() = activeOccupiedSqM + plannedOccupiedSqM

    val activeInstanceCount: Int
        get() = cropShares.count { !it.isPlanned }

    val plannedInstanceCount: Int
        get() = cropShares.count { it.isPlanned }
}

data class GridLayout(
    val rows: Int,
    val plantsPerRow: Int,
    val inRowSpacingCm: Double,
    val rowSpacingCm: Double,
) {
    val totalPlants: Int
        get() = rows * plantsPerRow
}

data class CropFitEstimate(
    val spec: PlantSpacingSpec,
    val maxInEmptyBed: Int?,
    val hexFitInEmptyBed: Int?,
    val additionalFitRemaining: Int?,
    val gridLayout: GridLayout?,
    val candidateQuantity: Int,
    val candidateAreaSqM: Double,
    val selectedQuantityFits: Boolean?,
    val selectedQuantityUsagePercent: Double?,
    val projectedTotalUtilizationPercent: Double?,
)
