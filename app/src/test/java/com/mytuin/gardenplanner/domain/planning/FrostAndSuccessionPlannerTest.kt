package com.mytuin.gardenplanner.domain.planning

import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FrostAndSuccessionPlannerTest {
    private fun baseGarden(
        hemisphere: Hemisphere = Hemisphere.SOUTHERN,
        lastSpringMonth: Int? = 9,
        lastSpringDay: Int? = 15,
        firstAutumnMonth: Int? = 5,
        firstAutumnDay: Int? = 1,
    ) = Garden(
        id = "g1",
        name = "Homestead",
        description = null,
        countryCode = "ZA",
        region = "WC",
        locality = "Cape Town",
        latitude = -33.9,
        longitude = 18.4,
        timezone = "Africa/Johannesburg",
        hemisphere = hemisphere,
        status = RecordStatus.ACTIVE,
        createdAt = 1L,
        updatedAt = 1L,
        lastSpringFrostMonth = lastSpringMonth,
        lastSpringFrostDay = lastSpringDay,
        firstAutumnFrostMonth = firstAutumnMonth,
        firstAutumnFrostDay = firstAutumnDay,
        hardinessZone = "9b",
        frostDatesUserConfirmed = true,
    )

    @Test
    fun isFrostRiskMonth_handles_wrapped_and_hemisphere_ranges() {
        val southern = baseGarden()
        assertTrue(FrostAndSuccessionPlanner.isFrostRiskMonth(6, southern))
        assertTrue(FrostAndSuccessionPlanner.isFrostRiskMonth(9, southern))
        assertFalse(FrostAndSuccessionPlanner.isFrostRiskMonth(12, southern))

        val northernFallback = baseGarden(hemisphere = Hemisphere.NORTHERN, lastSpringMonth = null, firstAutumnMonth = null)
        assertTrue(FrostAndSuccessionPlanner.isFrostRiskMonth(1, northernFallback))
        assertTrue(FrostAndSuccessionPlanner.isFrostRiskMonth(12, northernFallback))
        assertFalse(FrostAndSuccessionPlanner.isFrostRiskMonth(7, northernFallback))
    }

    @Test
    fun frostCountdown_rolls_past_dates_to_next_year() {
        val countdown = FrostAndSuccessionPlanner.frostCountdown(baseGarden(), LocalDate.of(2026, 6, 1))
        assertEquals(LocalDate.of(2026, 9, 15), countdown.lastSpringFrostDate)
        assertEquals(LocalDate.of(2027, 5, 1), countdown.firstAutumnFrostDate)
        assertEquals(106L, countdown.daysUntilLastSpringFrost)
        assertTrue(countdown.isUserConfirmed)
    }

    @Test
    fun generateSuccessionSeries_computes_sow_and_expected_harvest_dates() {
        val series =
            FrostAndSuccessionPlanner.generateSuccessionSeries(
                startDate = LocalDate.of(2026, 3, 1),
                intervalWeeks = 2,
                batchCount = 3,
                daysToMaturity = 45,
            )
        assertEquals(3, series.size)
        assertEquals(LocalDate.of(2026, 3, 1), series[0].sowDate)
        assertEquals(LocalDate.of(2026, 4, 15), series[0].expectedHarvestDate)
        assertEquals(LocalDate.of(2026, 3, 15), series[1].sowDate)
        assertEquals(LocalDate.of(2026, 3, 29), series[2].sowDate)
    }
}
