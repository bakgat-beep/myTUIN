package com.mytuin.gardenplanner.domain.garden

import com.mytuin.gardenplanner.domain.model.garden.GeometryDimensionsCalculator
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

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

/**
 * Pure deterministic calculator for growing-space dimensions, bed capacity utilization,
 * and cultivar-aware plant/row spacing fit counts.
 */
@Suppress("TooManyFunctions")
object BedCapacityCalculator {
    const val DEFAULT_SPACING_CM = 30.0
    private const val CM_PER_METRE = 100.0
    private const val CM_PER_INCH = 2.54
    private const val MM_PER_CM = 10.0
    private const val FLOAT_EPSILON = 1e-6
    private const val PERCENT_SCALE = 100.0
    private const val NEAR_CAPACITY_PERCENT = 80.0
    private const val FULL_PERCENT = 98.0
    private const val OVERCROWDED_PERCENT = 100.01
    private const val HEX_ROW_HEIGHT_FACTOR = 0.8660254037844386
    private const val HALF_OFFSET = 0.5
    private const val AREA_RATIO_RECT_THRESHOLD = 0.15

    private val PAST_LIFECYCLES =
        setOf(
            PlantInstanceLifecycle.HARVESTED,
            PlantInstanceLifecycle.REMOVED,
            PlantInstanceLifecycle.COMPLETED,
            PlantInstanceLifecycle.FAILED,
        )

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

    fun resolveSpacingSpec(
        plantId: String,
        plantName: String,
        numericFacts: List<PlantNumericFact>,
        cultivar: Cultivar? = null,
        cultivarOverride: CultivarTraitOverride? = null,
    ): PlantSpacingSpec {
        val spacingFact = numericFacts.firstOrNull { it.factKind == PlantNumericFactKind.SPACING }
        val rowFact = numericFacts.firstOrNull { it.factKind == PlantNumericFactKind.ROW_SPACING }
        val widthFact = numericFacts.firstOrNull { it.factKind == PlantNumericFactKind.MATURE_WIDTH }

        val minCm = positiveFactCm(spacingFact) { it.minValue }
        val maxCm = positiveFactCm(spacingFact) { it.maxValue }
        val factTypicalCm = positivePrimaryFactCm(spacingFact)
        val widthCm = cultivarOverride?.matureWidthCm?.takeIf { it > 0.0 } ?: positivePrimaryFactCm(widthFact)
        val overrideSpacingCm = cultivarOverride?.spacingCm?.takeIf { it > 0.0 }
        val rowCm = positivePrimaryFactCm(rowFact)

        val (effectiveSpacingCm, isEstimatedFallback, isCultivarOverride) =
            chooseEffectiveSpacing(
                overrideSpacingCm = overrideSpacingCm,
                factTypicalCm = factTypicalCm,
                widthCm = widthCm,
                hasOverrideWidth = cultivarOverride?.matureWidthCm != null,
            )

        return PlantSpacingSpec(
            plantId = plantId,
            plantName = plantName,
            cultivarId = cultivar?.id,
            cultivarName = cultivar?.name,
            spacingCm = effectiveSpacingCm,
            minSpacingCm = minCm.takeIf { overrideSpacingCm == null },
            maxSpacingCm = maxCm.takeIf { overrideSpacingCm == null },
            rowSpacingCm = rowCm?.takeIf { it >= effectiveSpacingCm * HALF_OFFSET },
            matureWidthCm = widthCm,
            isEstimatedFallback = isEstimatedFallback,
            isCultivarOverride = isCultivarOverride,
        )
    }

    private fun positiveFactCm(
        fact: PlantNumericFact?,
        selector: (PlantNumericFact) -> Double?,
    ): Double? = fact?.let { selector(it)?.let { value -> toCentimetres(value, it.unit) } }?.takeIf { it > 0.0 }

    private fun positivePrimaryFactCm(fact: PlantNumericFact?): Double? =
        positiveFactCm(fact) { it.typicalValue ?: it.minValue ?: it.maxValue }

    private fun chooseEffectiveSpacing(
        overrideSpacingCm: Double?,
        factTypicalCm: Double?,
        widthCm: Double?,
        hasOverrideWidth: Boolean,
    ): Triple<Double, Boolean, Boolean> =
        when {
            overrideSpacingCm != null -> Triple(overrideSpacingCm, false, true)
            factTypicalCm != null -> Triple(factTypicalCm, false, false)
            widthCm != null -> Triple(widthCm, false, hasOverrideWidth)
            else -> Triple(DEFAULT_SPACING_CM, true, false)
        }

    fun resolveSpacingSpec(
        plant: Plant,
        numericFacts: List<PlantNumericFact>,
        cultivar: Cultivar? = null,
        cultivarOverride: CultivarTraitOverride? = null,
    ): PlantSpacingSpec =
        resolveSpacingSpec(
            plantId = plant.id,
            plantName = plant.canonicalName,
            numericFacts = numericFacts,
            cultivar = cultivar,
            cultivarOverride = cultivarOverride,
        )

    fun summarizeBedCapacity(
        space: GrowingSpace,
        instances: List<PlantInstance>,
        plantsById: Map<String, Plant>,
        numericFactsByPlantId: Map<String, List<PlantNumericFact>>,
        cultivarsById: Map<String, Cultivar> = emptyMap(),
        cultivarOverridesById: Map<String, CultivarTraitOverride> = emptyMap(),
        fallbackSpacingCmByPlantId: Map<String, Double> = emptyMap(),
    ): BedCapacitySummary {
        val dimensions = resolveDimensions(space)
        val bedArea = dimensions.areaSquareMetres?.takeIf { it > 0.0 }
        val shares =
            instances
                .asSequence()
                .filter {
                    it.growingSpaceId == space.id &&
                        it.status == RecordStatus.ACTIVE &&
                        it.lifecycle !in PAST_LIFECYCLES
                }.map { instance ->
                    buildOccupiedCropShare(
                        instance = instance,
                        bedArea = bedArea,
                        plantsById = plantsById,
                        numericFactsByPlantId = numericFactsByPlantId,
                        cultivarsById = cultivarsById,
                        cultivarOverridesById = cultivarOverridesById,
                        fallbackSpacingCmByPlantId = fallbackSpacingCmByPlantId,
                    )
                }.sortedByDescending { it.occupiedSqM }
                .toList()

        val activeSqM = shares.filterNot { it.isPlanned }.sumOf { it.occupiedSqM }
        val plannedSqM = shares.filter { it.isPlanned }.sumOf { it.occupiedSqM }
        val totalCommitted = activeSqM + plannedSqM
        val utilPct = bedArea?.let { (totalCommitted / it) * PERCENT_SCALE }

        return BedCapacitySummary(
            spaceId = space.id,
            spaceName = space.name,
            dimensions = dimensions,
            activeOccupiedSqM = activeSqM,
            plannedOccupiedSqM = plannedSqM,
            remainingSqM = bedArea?.let { (it - totalCommitted).coerceAtLeast(0.0) },
            overageSqM = bedArea?.let { (totalCommitted - it).coerceAtLeast(0.0) } ?: 0.0,
            utilizationPercent = utilPct,
            activeUtilizationPercent = bedArea?.let { (activeSqM / it) * PERCENT_SCALE },
            plannedUtilizationPercent = bedArea?.let { (plannedSqM / it) * PERCENT_SCALE },
            status = resolveOccupancyStatus(bedArea, shares.isEmpty(), utilPct),
            cropShares = shares,
        )
    }

    private fun buildOccupiedCropShare(
        instance: PlantInstance,
        bedArea: Double?,
        plantsById: Map<String, Plant>,
        numericFactsByPlantId: Map<String, List<PlantNumericFact>>,
        cultivarsById: Map<String, Cultivar>,
        cultivarOverridesById: Map<String, CultivarTraitOverride>,
        fallbackSpacingCmByPlantId: Map<String, Double>,
    ): OccupiedCropShare {
        val spec =
            resolveSpecForInstance(
                instance = instance,
                plant = plantsById[instance.plantId],
                cultivar = instance.cultivarId?.let { cultivarsById[it] },
                override = instance.cultivarId?.let { cultivarOverridesById[it] },
                facts = numericFactsByPlantId[instance.plantId].orEmpty(),
                fallbackSpacingCm = fallbackSpacingCmByPlantId[instance.plantId],
            )
        val qty = (instance.quantity ?: 1).coerceAtLeast(1)
        val occupiedSqM = spec.footprintSqM * qty
        return OccupiedCropShare(
            instanceId = instance.id,
            plantId = instance.plantId,
            plantName = instance.name?.takeIf { it.isNotBlank() } ?: spec.plantName,
            cultivarName = spec.cultivarName,
            quantity = qty,
            isPlanned = instance.lifecycle == PlantInstanceLifecycle.PLANNED,
            spacingCm = spec.spacingCm,
            rowSpacingCm = spec.rowSpacingCm,
            isEstimatedSpacing = spec.isEstimatedFallback,
            occupiedSqM = occupiedSqM,
            percentOfBed = bedArea?.let { (occupiedSqM / it) * PERCENT_SCALE },
        )
    }

    private fun resolveOccupancyStatus(
        bedArea: Double?,
        isEmpty: Boolean,
        utilPct: Double?,
    ): OccupancyStatus =
        when {
            bedArea == null -> OccupancyStatus.UNKNOWN_DIMENSIONS
            isEmpty -> OccupancyStatus.EMPTY
            utilPct != null && utilPct > OVERCROWDED_PERCENT -> OccupancyStatus.OVERCROWDED
            utilPct != null && utilPct >= FULL_PERCENT -> OccupancyStatus.FULL
            utilPct != null && utilPct >= NEAR_CAPACITY_PERCENT -> OccupancyStatus.NEAR_CAPACITY
            else -> OccupancyStatus.PLENTY_OF_ROOM
        }

    private fun resolveSpecForInstance(
        instance: PlantInstance,
        plant: Plant?,
        cultivar: Cultivar?,
        override: CultivarTraitOverride?,
        facts: List<PlantNumericFact>,
        fallbackSpacingCm: Double?,
    ): PlantSpacingSpec {
        val base =
            resolveSpacingSpec(
                plantId = instance.plantId,
                plantName = plant?.canonicalName ?: "Plant",
                numericFacts = facts,
                cultivar = cultivar,
                cultivarOverride = override,
            )
        return if (base.isEstimatedFallback && fallbackSpacingCm != null && fallbackSpacingCm > 0.0) {
            base.copy(spacingCm = fallbackSpacingCm, isEstimatedFallback = false)
        } else {
            base
        }
    }

    fun estimateCropFit(
        capacity: BedCapacitySummary,
        spec: PlantSpacingSpec,
        candidateQuantity: Int = 1,
    ): CropFitEstimate {
        val dims = capacity.dimensions
        val bedArea = dims.areaSquareMetres?.takeIf { it > 0.0 }
        val safeQty = candidateQuantity.coerceAtLeast(1)
        val candidateSqM = spec.footprintSqM * safeQty
        val gridFit = computeBestGridLayout(dims, spec)
        val maxFit = resolveMaxEmptyBedFit(dims, bedArea, spec, gridFit)
        val hexFit = resolveHexFit(dims, spec, maxFit)
        val additionalFit = resolveAdditionalFit(bedArea, capacity, spec, maxFit)

        return CropFitEstimate(
            spec = spec,
            maxInEmptyBed = maxFit,
            hexFitInEmptyBed = hexFit,
            additionalFitRemaining = additionalFit,
            gridLayout = gridFit,
            candidateQuantity = safeQty,
            candidateAreaSqM = candidateSqM,
            selectedQuantityFits = additionalFit?.let { safeQty <= it },
            selectedQuantityUsagePercent = bedArea?.let { (candidateSqM / it) * PERCENT_SCALE },
            projectedTotalUtilizationPercent = bedArea?.let { ((capacity.totalCommittedSqM + candidateSqM) / it) * PERCENT_SCALE },
        )
    }

    private fun resolveMaxEmptyBedFit(
        dims: SpaceDimensionsSummary,
        bedArea: Double?,
        spec: PlantSpacingSpec,
        gridFit: GridLayout?,
    ): Int? {
        if (bedArea == null) return null
        val rawAreaFit = floor((bedArea / spec.footprintSqM) + FLOAT_EPSILON).toInt().coerceAtLeast(0)
        return when {
            gridFit != null && dims.areaSource != DimensionSource.DIAMETER -> {
                val bboxArea = (dims.lengthMetres ?: 0.0) * (dims.widthMetres ?: 0.0)
                val nonRectangular =
                    bboxArea > 0.0 &&
                        kotlin.math.abs(bboxArea - bedArea) / bboxArea > AREA_RATIO_RECT_THRESHOLD
                if (nonRectangular) minOf(gridFit.totalPlants, rawAreaFit) else gridFit.totalPlants
            }
            dims.diameterMetres != null -> {
                if (dims.diameterMetres * CM_PER_METRE + FLOAT_EPSILON < spec.spacingCm) {
                    0
                } else {
                    max(1, rawAreaFit)
                }
            }
            else -> rawAreaFit
        }
    }

    private fun resolveHexFit(
        dims: SpaceDimensionsSummary,
        spec: PlantSpacingSpec,
        maxFit: Int?,
    ): Int? =
        if (maxFit != null && dims.areaSource != DimensionSource.DIAMETER && spec.rowSpacingCm == null) {
            computeHexGridFit(dims, spec.spacingCm)?.takeIf { it > maxFit }
        } else {
            null
        }

    private fun resolveAdditionalFit(
        bedArea: Double?,
        capacity: BedCapacitySummary,
        spec: PlantSpacingSpec,
        maxFit: Int?,
    ): Int? =
        when {
            bedArea == null -> null
            capacity.cropShares.isEmpty() -> maxFit
            else -> {
                val rem = capacity.remainingSqM ?: 0.0
                val byArea = floor((rem / spec.footprintSqM) + FLOAT_EPSILON).toInt().coerceAtLeast(0)
                if (maxFit != null) minOf(byArea, maxFit) else byArea
            }
        }

    private fun computeBestGridLayout(
        dims: SpaceDimensionsSummary,
        spec: PlantSpacingSpec,
    ): GridLayout? {
        val lenM = dims.lengthMetres?.takeIf { it > 0.0 } ?: return null
        val widM = dims.widthMetres?.takeIf { it > 0.0 } ?: return null
        val lenCm = lenM * CM_PER_METRE
        val widCm = widM * CM_PER_METRE
        val plantCm = spec.spacingCm
        val rowCm = spec.effectiveRowSpacingCm

        val optA =
            GridLayout(
                rows = floor((lenCm / rowCm) + FLOAT_EPSILON).toInt().coerceAtLeast(0),
                plantsPerRow = floor((widCm / plantCm) + FLOAT_EPSILON).toInt().coerceAtLeast(0),
                inRowSpacingCm = plantCm,
                rowSpacingCm = rowCm,
            )
        val optB =
            GridLayout(
                rows = floor((widCm / rowCm) + FLOAT_EPSILON).toInt().coerceAtLeast(0),
                plantsPerRow = floor((lenCm / plantCm) + FLOAT_EPSILON).toInt().coerceAtLeast(0),
                inRowSpacingCm = plantCm,
                rowSpacingCm = rowCm,
            )
        val best = if (optA.totalPlants >= optB.totalPlants) optA else optB
        return best.takeIf { it.totalPlants > 0 }
    }

    private fun computeHexGridFit(
        dims: SpaceDimensionsSummary,
        spacingCm: Double,
    ): Int? {
        val lenM = dims.lengthMetres?.takeIf { it > 0.0 } ?: return null
        val widM = dims.widthMetres?.takeIf { it > 0.0 } ?: return null
        val lenCm = lenM * CM_PER_METRE
        val widCm = widM * CM_PER_METRE
        val countA = hexCountForOrientation(widthCm = widCm, lengthCm = lenCm, spacingCm = spacingCm)
        val countB = hexCountForOrientation(widthCm = lenCm, lengthCm = widCm, spacingCm = spacingCm)
        return max(countA, countB).takeIf { it > 0 }
    }

    private fun hexCountForOrientation(
        widthCm: Double,
        lengthCm: Double,
        spacingCm: Double,
    ): Int {
        if (widthCm + FLOAT_EPSILON < spacingCm || lengthCm + FLOAT_EPSILON < spacingCm) return 0
        val rowPitch = spacingCm * HEX_ROW_HEIGHT_FACTOR
        val totalRows = 1 + floor(((lengthCm - spacingCm) / rowPitch) + FLOAT_EPSILON).toInt().coerceAtLeast(0)
        val evenCols = floor((widthCm / spacingCm) + FLOAT_EPSILON).toInt().coerceAtLeast(0)
        val oddCols =
            if (widthCm + FLOAT_EPSILON >= spacingCm * (1.0 + HALF_OFFSET)) {
                floor(((widthCm - spacingCm * HALF_OFFSET) / spacingCm) + FLOAT_EPSILON).toInt().coerceAtLeast(0)
            } else {
                0
            }
        val oddRowCount = totalRows / 2
        val evenRowCount = totalRows - oddRowCount
        return (evenRowCount * evenCols) + (oddRowCount * oddCols)
    }

    fun toCentimetres(
        value: Double?,
        unit: QuantityUnit?,
    ): Double? {
        if (value == null) return null
        return when (unit) {
            QuantityUnit.METRE -> value * CM_PER_METRE
            QuantityUnit.MILLIMETRES -> value / MM_PER_CM
            QuantityUnit.INCHES -> value * CM_PER_INCH
            else -> value
        }
    }

    fun roundPercentInt(percent: Double): Int = percent.roundToInt()
}
