package com.mytuin.gardenplanner.domain.analytics

import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.HarvestLoss
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossCause
import com.mytuin.gardenplanner.domain.vocabulary.PreservationMethod
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import java.time.LocalDate

enum class HarvestUnitFamily {
    MASS,
    VOLUME,
    COUNT,
}

data class RankedHarvestTotal(
    val key: String,
    val label: String,
    val massKg: Double,
    val volumeLitres: Double,
    val countTotal: Double,
    val entryCount: Int,
)

data class MonthlyYieldPoint(
    val month: Int,
    val currentYearMassKg: Double,
    val previousYearMassKg: Double,
    val currentYearEntries: Int,
    val previousYearEntries: Int,
)

data class HarvestAnalyticsSummary(
    val totalMassKg: Double,
    val totalVolumeLitres: Double,
    val totalCountItems: Double,
    val harvestEventCount: Int,
    val lossEventCount: Int,
    val totalLossMassKg: Double,
    val topCrops: List<RankedHarvestTotal>,
    val topSpaces: List<RankedHarvestTotal>,
    val preservationBreakdown: Map<PreservationMethod, Int>,
    val preservationMassKg: Map<PreservationMethod, Double>,
    val lossCauseBreakdown: Map<HarvestLossCause, Int>,
    val lossCauseMassKg: Map<HarvestLossCause, Double>,
    val yearOverYearMonths: List<MonthlyYieldPoint>,
    val currentYear: Int,
    val previousYearMassKg: Double,
    val currentYearMassKg: Double,
    val preservationVolumeLitres: Map<PreservationMethod, Double> = emptyMap(),
    val preservationCountTotal: Map<PreservationMethod, Double> = emptyMap(),
    val lossCauseVolumeLitres: Map<HarvestLossCause, Double> = emptyMap(),
    val lossCauseCountTotal: Map<HarvestLossCause, Double> = emptyMap(),
) {
    val isEmpty: Boolean get() = harvestEventCount == 0 && lossEventCount == 0

    val yoyDeltaPercent: Double?
        get() =
            if (previousYearMassKg > 0.0) {
                ((currentYearMassKg - previousYearMassKg) / previousYearMassKg) * 100.0
            } else {
                null
            }
}

object HarvestAnalyticsAggregator {
    private const val GRAMS_PER_KG = 1000.0
    private const val ML_PER_LITRE = 1000.0
    private const val MONTHS_IN_YEAR = 12
    private const val TOP_LIMIT = 8

    fun unitFamilyOf(unit: QuantityUnit): HarvestUnitFamily =
        when (unit) {
            QuantityUnit.GRAM, QuantityUnit.KILOGRAM -> HarvestUnitFamily.MASS
            QuantityUnit.MILLILITRE, QuantityUnit.LITRE -> HarvestUnitFamily.VOLUME
            else -> HarvestUnitFamily.COUNT
        }

    fun toMassKg(
        quantity: Double,
        unit: QuantityUnit,
    ): Double =
        when (unit) {
            QuantityUnit.GRAM -> quantity / GRAMS_PER_KG
            QuantityUnit.KILOGRAM -> quantity
            else -> 0.0
        }

    fun toVolumeLitres(
        quantity: Double,
        unit: QuantityUnit,
    ): Double =
        when (unit) {
            QuantityUnit.MILLILITRE -> quantity / ML_PER_LITRE
            QuantityUnit.LITRE -> quantity
            else -> 0.0
        }

    fun toCountItems(
        quantity: Double,
        unit: QuantityUnit,
    ): Double = if (unitFamilyOf(unit) == HarvestUnitFamily.COUNT) quantity else 0.0

    fun aggregate(
        harvests: List<Harvest>,
        losses: List<HarvestLoss>,
        cropNameForInstance: (String?) -> String,
        spaceNameForId: (String?) -> String,
        filterStart: LocalDate? = null,
        filterEnd: LocalDate? = null,
        comparisonYear: Int = LocalDate.now().year,
    ): HarvestAnalyticsSummary {
        val filteredHarvests =
            harvests.filter { h ->
                (filterStart == null || !h.date.date.isBefore(filterStart)) &&
                    (filterEnd == null || !h.date.date.isAfter(filterEnd))
            }
        val filteredLosses =
            losses.filter { l ->
                (filterStart == null || !l.date.date.isBefore(filterStart)) &&
                    (filterEnd == null || !l.date.date.isAfter(filterEnd))
            }

        var totalMassKg = 0.0
        var totalVolumeL = 0.0
        var totalCount = 0.0
        val cropBuckets = linkedMapOf<String, MutableBucket>()
        val spaceBuckets = linkedMapOf<String, MutableBucket>()
        val preservationCounts = linkedMapOf<PreservationMethod, Int>()
        val preservationMass = linkedMapOf<PreservationMethod, Double>()
        val preservationVolume = linkedMapOf<PreservationMethod, Double>()
        val preservationCount = linkedMapOf<PreservationMethod, Double>()

        filteredHarvests.forEach { h ->
            val mass = toMassKg(h.quantity, h.unit)
            val vol = toVolumeLitres(h.quantity, h.unit)
            val cnt = toCountItems(h.quantity, h.unit)
            totalMassKg += mass
            totalVolumeL += vol
            totalCount += cnt

            val cropLabel = cropNameForInstance(h.plantInstanceId)
            val cropKey = h.plantInstanceId ?: "unlinked"
            cropBuckets.getOrPut(cropKey) { MutableBucket(cropKey, cropLabel) }.add(mass, vol, cnt)

            val spaceLabel = spaceNameForId(h.growingSpaceId)
            val spaceKey = h.growingSpaceId ?: "unassigned"
            spaceBuckets.getOrPut(spaceKey) { MutableBucket(spaceKey, spaceLabel) }.add(mass, vol, cnt)

            val method = h.preservationMethod ?: PreservationMethod.UNKNOWN
            preservationCounts[method] = (preservationCounts[method] ?: 0) + 1
            preservationMass[method] = (preservationMass[method] ?: 0.0) + mass
            preservationVolume[method] = (preservationVolume[method] ?: 0.0) + vol
            preservationCount[method] = (preservationCount[method] ?: 0.0) + cnt
        }

        val lossCounts = linkedMapOf<HarvestLossCause, Int>()
        val lossMass = linkedMapOf<HarvestLossCause, Double>()
        val lossVolume = linkedMapOf<HarvestLossCause, Double>()
        val lossCount = linkedMapOf<HarvestLossCause, Double>()
        var totalLossMassKg = 0.0
        filteredLosses.forEach { loss ->
            val cause = loss.cause ?: HarvestLossCause.UNKNOWN
            val mass = if (loss.quantity != null && loss.unit != null) toMassKg(loss.quantity, loss.unit) else 0.0
            val vol = if (loss.quantity != null && loss.unit != null) toVolumeLitres(loss.quantity, loss.unit) else 0.0
            val cnt = if (loss.quantity != null && loss.unit != null) toCountItems(loss.quantity, loss.unit) else 0.0
            totalLossMassKg += mass
            lossCounts[cause] = (lossCounts[cause] ?: 0) + 1
            lossMass[cause] = (lossMass[cause] ?: 0.0) + mass
            lossVolume[cause] = (lossVolume[cause] ?: 0.0) + vol
            lossCount[cause] = (lossCount[cause] ?: 0.0) + cnt
        }

        val previousYear = comparisonYear - 1
        val currentMonthMass = DoubleArray(MONTHS_IN_YEAR)
        val prevMonthMass = DoubleArray(MONTHS_IN_YEAR)
        val currentMonthCount = IntArray(MONTHS_IN_YEAR)
        val prevMonthCount = IntArray(MONTHS_IN_YEAR)
        var currentYearMassTotal = 0.0
        var prevYearMassTotal = 0.0

        harvests.forEach { h ->
            val idx = h.date.date.monthValue - 1
            val mass = toMassKg(h.quantity, h.unit)
            when (h.date.date.year) {
                comparisonYear -> {
                    currentMonthMass[idx] += mass
                    currentMonthCount[idx] += 1
                    currentYearMassTotal += mass
                }

                previousYear -> {
                    prevMonthMass[idx] += mass
                    prevMonthCount[idx] += 1
                    prevYearMassTotal += mass
                }
            }
        }

        val yoyPoints =
            (1..MONTHS_IN_YEAR).map { m ->
                MonthlyYieldPoint(
                    month = m,
                    currentYearMassKg = currentMonthMass[m - 1],
                    previousYearMassKg = prevMonthMass[m - 1],
                    currentYearEntries = currentMonthCount[m - 1],
                    previousYearEntries = prevMonthCount[m - 1],
                )
            }

        return HarvestAnalyticsSummary(
            totalMassKg = totalMassKg,
            totalVolumeLitres = totalVolumeL,
            totalCountItems = totalCount,
            harvestEventCount = filteredHarvests.size,
            lossEventCount = filteredLosses.size,
            totalLossMassKg = totalLossMassKg,
            topCrops =
                cropBuckets.values
                    .map { it.toRanked() }
                    .sortedWith(compareByDescending<RankedHarvestTotal> { it.massKg }.thenByDescending { it.entryCount })
                    .take(TOP_LIMIT),
            topSpaces =
                spaceBuckets.values
                    .map { it.toRanked() }
                    .sortedWith(compareByDescending<RankedHarvestTotal> { it.massKg }.thenByDescending { it.entryCount })
                    .take(TOP_LIMIT),
            preservationBreakdown = preservationCounts,
            preservationMassKg = preservationMass,
            lossCauseBreakdown = lossCounts,
            lossCauseMassKg = lossMass,
            yearOverYearMonths = yoyPoints,
            currentYear = comparisonYear,
            previousYearMassKg = prevYearMassTotal,
            currentYearMassKg = currentYearMassTotal,
            preservationVolumeLitres = preservationVolume,
            preservationCountTotal = preservationCount,
            lossCauseVolumeLitres = lossVolume,
            lossCauseCountTotal = lossCount,
        )
    }

    private class MutableBucket(
        val key: String,
        val label: String,
    ) {
        var massKg: Double = 0.0
        var volumeLitres: Double = 0.0
        var countTotal: Double = 0.0
        var entryCount: Int = 0

        fun add(
            mass: Double,
            volume: Double,
            count: Double,
        ) {
            massKg += mass
            volumeLitres += volume
            countTotal += count
            entryCount += 1
        }

        fun toRanked(): RankedHarvestTotal =
            RankedHarvestTotal(
                key = key,
                label = label,
                massKg = massKg,
                volumeLitres = volumeLitres,
                countTotal = countTotal,
                entryCount = entryCount,
            )
    }
}
