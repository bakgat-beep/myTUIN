package com.mytuin.gardenplanner.domain.analytics

import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.HarvestLoss
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossCause
import com.mytuin.gardenplanner.domain.vocabulary.PreservationMethod
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class HarvestAnalyticsAggregatorTest {
    @Test
    fun aggregates_mass_volume_and_count_without_mixing_units() {
        val harvests =
            listOf(
                Harvest("h1", "a1", "g1", KnownDate(LocalDate.of(2026, 2, 10)), 1500.0, QuantityUnit.GRAM, 1L, null, "p1", "s1", null, PreservationMethod.STORING),
                Harvest("h2", "a2", "g1", KnownDate(LocalDate.of(2026, 2, 15)), 2.5, QuantityUnit.KILOGRAM, 2L, null, "p1", "s1", null, PreservationMethod.CANNING),
                Harvest("h3", "a3", "g1", KnownDate(LocalDate.of(2026, 3, 1)), 500.0, QuantityUnit.MILLILITRE, 3L, null, "p2", "s2", null, PreservationMethod.FREEZING),
                Harvest("h4", "a4", "g1", KnownDate(LocalDate.of(2026, 3, 5)), 6.0, QuantityUnit.COUNT, 4L, null, "p2", "s2", null, PreservationMethod.STORING),
                Harvest("h_prev", "a5", "g1", KnownDate(LocalDate.of(2025, 2, 10)), 2.0, QuantityUnit.KILOGRAM, 5L, null, "p1", "s1", null, PreservationMethod.STORING),
            )
        val losses =
            listOf(
                HarvestLoss("l1", "g1", KnownDate(LocalDate.of(2026, 2, 20)), 500.0, QuantityUnit.GRAM, 6L, null, HarvestLossCause.PEST, null, "p1", "s1", null),
            )

        val summary =
            HarvestAnalyticsAggregator.aggregate(
                harvests = harvests,
                losses = losses,
                cropNameForInstance = { if (it == "p1") "Tomato" else "Herbs" },
                spaceNameForId = { if (it == "s1") "Bed A" else "Bed B" },
                filterStart = LocalDate.of(2026, 1, 1),
                filterEnd = LocalDate.of(2026, 12, 31),
                comparisonYear = 2026,
            )

        assertEquals(4.0, summary.totalMassKg, 0.001)
        assertEquals(0.5, summary.totalVolumeLitres, 0.001)
        assertEquals(6.0, summary.totalCountItems, 0.001)
        assertEquals(4, summary.harvestEventCount)
        assertEquals(1, summary.lossEventCount)
        assertEquals(0.5, summary.totalLossMassKg, 0.001)
        assertEquals(2.0, summary.previousYearMassKg, 0.001)
        assertEquals(4.0, summary.currentYearMassKg, 0.001)
        assertEquals(100.0, summary.yoyDeltaPercent ?: 0.0, 0.001)
        assertEquals(2, summary.preservationBreakdown[PreservationMethod.STORING])
        assertEquals(1, summary.lossCauseBreakdown[HarvestLossCause.PEST])
        assertEquals("Tomato", summary.topCrops.first().label)
        assertEquals("Bed A", summary.topSpaces.first().label)
    }
}
