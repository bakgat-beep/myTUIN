package com.mytuin.gardenplanner.domain.rules

import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.Season
import java.time.Instant
import java.time.ZoneId

data class AdaptedTemporalWindow(
    val startMonth: Int?,
    val endMonth: Int?,
    val season: Season,
    val wasHemisphereAdapted: Boolean,
    val adaptationSummary: String?,
    val sourceHemisphere: Hemisphere? = null,
    val targetHemisphere: Hemisphere? = null,
)

object SeasonResolver {
    private const val MONTHS_IN_YEAR = 12
    private const val HEMISPHERE_MONTH_OFFSET = 6
    private const val SPRING_START_NORTH = 3
    private const val SPRING_END_NORTH = 5
    private const val SUMMER_START_NORTH = 6
    private const val SUMMER_END_NORTH = 8
    private const val AUTUMN_START_NORTH = 9
    private const val AUTUMN_END_NORTH = 11

    fun currentMonth(
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Int = Instant.ofEpochMilli(nowMillis).atZone(zoneId).monthValue

    fun resolveSeason(
        month: Int,
        hemisphere: Hemisphere,
    ): Season =
        when (hemisphere) {
            Hemisphere.NORTHERN -> northernSeasonForMonth(month)
            Hemisphere.SOUTHERN -> southernSeasonForMonth(month)
            Hemisphere.EQUATORIAL -> Season.YEAR_ROUND
            Hemisphere.GLOBAL, Hemisphere.UNKNOWN -> Season.UNKNOWN
        }

    fun adaptWindow(
        fact: PlantTemporalFact,
        targetHemisphere: Hemisphere,
    ): AdaptedTemporalWindow {
        val factHemisphere = fact.hemisphere
        val shouldShift = shouldShiftHemisphere(factHemisphere, targetHemisphere)
        val adaptedStart = adaptMonth(fact.startMonth, shouldShift)
        val adaptedEnd = adaptMonth(fact.endMonth, shouldShift)
        val note = buildAdaptationNote(shouldShift, factHemisphere, targetHemisphere, adaptedStart, adaptedEnd)
        return AdaptedTemporalWindow(
            startMonth = adaptedStart,
            endMonth = adaptedEnd,
            season = fact.season ?: Season.UNKNOWN,
            wasHemisphereAdapted = shouldShift,
            adaptationSummary = note,
            sourceHemisphere = factHemisphere.takeIf { shouldShift },
            targetHemisphere = targetHemisphere.takeIf { shouldShift },
        )
    }

    private fun shouldShiftHemisphere(
        source: Hemisphere?,
        target: Hemisphere,
    ): Boolean =
        (source == Hemisphere.NORTHERN && target == Hemisphere.SOUTHERN) ||
            (source == Hemisphere.SOUTHERN && target == Hemisphere.NORTHERN)

    private fun adaptMonth(
        month: Int?,
        shouldShift: Boolean,
    ): Int? =
        month?.let { value ->
            if (shouldShift) shiftMonth(value, HEMISPHERE_MONTH_OFFSET) else value
        }

    private fun buildAdaptationNote(
        shouldShift: Boolean,
        source: Hemisphere?,
        target: Hemisphere,
        adaptedStart: Int?,
        adaptedEnd: Int?,
    ): String? {
        if (!shouldShift || adaptedStart == null || adaptedEnd == null) return null
        return "Shifted +6 months from ${source?.id ?: "reference"} data for ${target.id} hemisphere " +
            "(${monthRangeLabel(adaptedStart, adaptedEnd)})"
    }

    fun isMonthInWindow(
        month: Int,
        startMonth: Int,
        endMonth: Int,
    ): Boolean =
        if (startMonth <= endMonth) {
            month in startMonth..endMonth
        } else {
            month >= startMonth || month <= endMonth
        }

    fun monthDistanceToWindow(
        month: Int,
        startMonth: Int,
        endMonth: Int,
    ): Int {
        if (isMonthInWindow(month, startMonth, endMonth)) return 0
        var minDistance = MONTHS_IN_YEAR
        for (candidate in 1..MONTHS_IN_YEAR) {
            if (isMonthInWindow(candidate, startMonth, endMonth)) {
                val forward = (candidate - month + MONTHS_IN_YEAR) % MONTHS_IN_YEAR
                val backward = (month - candidate + MONTHS_IN_YEAR) % MONTHS_IN_YEAR
                val dist = minOf(forward, backward)
                if (dist < minDistance) minDistance = dist
            }
        }
        return minDistance
    }

    fun monthName(month: Int): String =
        when (month) {
            1 -> "Jan"
            2 -> "Feb"
            MONTH_THREE -> "Mar"
            SPRING_END_NORTH - 1 -> "Apr"
            SPRING_END_NORTH -> "May"
            SUMMER_START_NORTH -> "Jun"
            SUMMER_START_NORTH + 1 -> "Jul"
            SUMMER_END_NORTH -> "Aug"
            AUTUMN_START_NORTH -> "Sep"
            AUTUMN_START_NORTH + 1 -> "Oct"
            AUTUMN_END_NORTH -> "Nov"
            MONTHS_IN_YEAR -> "Dec"
            else -> "M$month"
        }

    fun monthRangeLabel(
        startMonth: Int,
        endMonth: Int,
    ): String = "${monthName(startMonth)}–${monthName(endMonth)}"

    private fun shiftMonth(
        month: Int,
        offset: Int,
    ): Int = ((month - 1 + offset) % MONTHS_IN_YEAR) + 1

    private fun northernSeasonForMonth(month: Int): Season =
        when (month) {
            in SPRING_START_NORTH..SPRING_END_NORTH -> Season.SPRING
            in SUMMER_START_NORTH..SUMMER_END_NORTH -> Season.SUMMER
            in AUTUMN_START_NORTH..AUTUMN_END_NORTH -> Season.AUTUMN
            else -> Season.WINTER
        }

    private fun southernSeasonForMonth(month: Int): Season =
        when (northernSeasonForMonth(month)) {
            Season.SPRING -> Season.AUTUMN
            Season.SUMMER -> Season.WINTER
            Season.AUTUMN -> Season.SPRING
            Season.WINTER -> Season.SUMMER
            Season.YEAR_ROUND -> Season.YEAR_ROUND
            Season.UNKNOWN -> Season.UNKNOWN
        }

    private const val MONTH_THREE = 3
}
