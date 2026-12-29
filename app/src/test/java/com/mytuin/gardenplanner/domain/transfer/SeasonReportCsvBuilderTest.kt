package com.mytuin.gardenplanner.domain.transfer

import com.mytuin.gardenplanner.domain.analytics.HarvestAnalyticsAggregator
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.HarvestLoss
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossCause
import com.mytuin.gardenplanner.domain.vocabulary.PreservationMethod
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import java.time.LocalDate
import org.junit.Assert.assertTrue
import org.junit.Test

class SeasonReportCsvBuilderTest {
    @Test
    fun neutralizes_formula_injection_and_includes_summary_sections() {
        val harvests =
            listOf(
                Harvest("h1", "a1", "g1", KnownDate(LocalDate.of(2026, 3, 1)), 2.0, QuantityUnit.KILOGRAM, 1L, null, "p1", "s1", "=CMD('calc')", PreservationMethod.CANNING),
            )
        val losses =
            listOf(
                HarvestLoss("l1", "g1", KnownDate(LocalDate.of(2026, 3, 2)), 0.5, QuantityUnit.KILOGRAM, 2L, null, HarvestLossCause.WEATHER, null, "p1", "s1", "+risk, note"),
            )
        val summary =
            HarvestAnalyticsAggregator.aggregate(
                harvests = harvests,
                losses = losses,
                cropNameForInstance = { "Basil" },
                spaceNameForId = { "Box 1" },
                comparisonYear = 2026,
            )

        val csv =
            SeasonReportCsvBuilder.build(
                gardenName = "@Home",
                periodLabel = "2026",
                summary = summary,
                harvests = harvests,
                losses = losses,
                cropNameForInstance = { "Basil" },
                spaceNameForId = { "Box 1" },
            )

        assertTrue(csv.contains("section,label,date,quantity,unit,category,notes"))
        assertTrue(csv.contains("Summary,'@Home,2026,2.00,kg,total_mass"))
        assertTrue(csv.contains("TopCrop,Basil"))
        assertTrue(csv.contains("'=CMD('calc')"))
        assertTrue(csv.contains("\"'"+ "+risk, note\""))
    }

    @Test
    fun neutralizes_whitespace_prefixed_formulas_and_includes_volume_and_count_extras() {
        val harvests =
            listOf(
                Harvest("h1", "a1", "g1", KnownDate(LocalDate.of(2026, 3, 1)), 2.5, QuantityUnit.LITRE, 1L, null, "p1", "s1", " =SUM(1,2)", PreservationMethod.FREEZING),
                Harvest("h2", "a2", "g1", KnownDate(LocalDate.of(2026, 3, 2)), 4.0, QuantityUnit.COUNT, 2L, null, "p1", "s1", "\t@CMD()", PreservationMethod.STORING),
            )
        val summary =
            HarvestAnalyticsAggregator.aggregate(
                harvests = harvests,
                losses = emptyList(),
                cropNameForInstance = { "Berry" },
                spaceNameForId = { "Bed A" },
                comparisonYear = 2026,
            )

        val csv =
            SeasonReportCsvBuilder.build(
                gardenName = "Main",
                periodLabel = "2026",
                summary = summary,
                harvests = harvests,
                losses = emptyList(),
                cropNameForInstance = { "Berry" },
                spaceNameForId = { "Bed A" },
            )

        assertTrue(csv.contains("TopCrop,Berry,2026,0.00,kg,entries:2,2.50 L; 4 count"))
        assertTrue(csv.contains("\"' =SUM(1,2)\""))
        assertTrue(csv.contains("'\t@CMD()"))
    }
}
