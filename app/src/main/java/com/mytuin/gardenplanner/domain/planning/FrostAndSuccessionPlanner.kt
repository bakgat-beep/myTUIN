package com.mytuin.gardenplanner.domain.planning

import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class FrostCountdown(
    val lastSpringFrostDate: LocalDate?,
    val firstAutumnFrostDate: LocalDate?,
    val daysUntilLastSpringFrost: Long?,
    val daysUntilFirstAutumnFrost: Long?,
    val hardinessZone: String?,
    val isUserConfirmed: Boolean,
)

data class SuccessionBatch(
    val batchIndex: Int,
    val sowDate: LocalDate,
    val expectedHarvestDate: LocalDate?,
)

object FrostAndSuccessionPlanner {
    private const val DAYS_PER_WEEK = 7L

    fun frostCountdown(
        garden: Garden,
        today: LocalDate,
    ): FrostCountdown {
        val lastSpring = nextAnnualDate(garden.lastSpringFrostMonth, garden.lastSpringFrostDay, today)
        val firstAutumn = nextAnnualDate(garden.firstAutumnFrostMonth, garden.firstAutumnFrostDay, today)
        return FrostCountdown(
            lastSpringFrostDate = lastSpring,
            firstAutumnFrostDate = firstAutumn,
            daysUntilLastSpringFrost = lastSpring?.let { ChronoUnit.DAYS.between(today, it) },
            daysUntilFirstAutumnFrost = firstAutumn?.let { ChronoUnit.DAYS.between(today, it) },
            hardinessZone = garden.hardinessZone,
            isUserConfirmed = garden.frostDatesUserConfirmed,
        )
    }

    fun isFrostRiskMonth(
        month: Int,
        garden: Garden?,
    ): Boolean {
        if (garden != null &&
            garden.lastSpringFrostMonth != null &&
            garden.firstAutumnFrostMonth != null
        ) {
            return monthInWrappedRange(month, garden.firstAutumnFrostMonth, garden.lastSpringFrostMonth)
        }
        return when (garden?.hemisphere ?: Hemisphere.UNKNOWN) {
            Hemisphere.NORTHERN -> month in listOf(11, 12, 1, 2, 3)
            Hemisphere.SOUTHERN -> month in listOf(5, 6, 7, 8, 9)
            Hemisphere.EQUATORIAL, Hemisphere.GLOBAL, Hemisphere.UNKNOWN -> false
        }
    }

    fun monthInWrappedRange(
        month: Int,
        startMonth: Int,
        endMonth: Int,
    ): Boolean =
        if (startMonth <= endMonth) {
            month in startMonth..endMonth
        } else {
            month >= startMonth || month <= endMonth
        }

    fun estimateExpectedHarvestDate(
        plantedDate: LocalDate,
        daysToMaturity: Int?,
    ): LocalDate? {
        if (daysToMaturity == null || daysToMaturity <= 0) return null
        return plantedDate.plusDays(daysToMaturity.toLong())
    }

    fun generateSuccessionSeries(
        startDate: LocalDate,
        intervalWeeks: Int,
        batchCount: Int,
        daysToMaturity: Int?,
    ): List<SuccessionBatch> {
        val safeInterval = intervalWeeks.coerceIn(1, 26)
        val safeCount = batchCount.coerceIn(1, 12)
        return (1..safeCount).map { idx ->
            val sow = startDate.plusDays((idx - 1).toLong() * safeInterval * DAYS_PER_WEEK)
            SuccessionBatch(
                batchIndex = idx,
                sowDate = sow,
                expectedHarvestDate = estimateExpectedHarvestDate(sow, daysToMaturity),
            )
        }
    }

    private fun nextAnnualDate(
        month: Int?,
        day: Int?,
        today: LocalDate,
    ): LocalDate? {
        if (month == null || day == null || month !in 1..12) return null
        val thisYear = safeDate(today.year, month, day) ?: return null
        return if (!thisYear.isBefore(today)) thisYear else safeDate(today.year + 1, month, day)
    }

    private fun safeDate(
        year: Int,
        month: Int,
        day: Int,
    ): LocalDate? =
        runCatching {
            val maxDay = LocalDate.of(year, month, 1).lengthOfMonth()
            LocalDate.of(year, month, day.coerceIn(1, maxDay))
        }.getOrNull()
}
