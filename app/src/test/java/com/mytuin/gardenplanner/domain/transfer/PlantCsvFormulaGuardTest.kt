package com.mytuin.gardenplanner.domain.transfer

import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PlantCsvFormulaGuardTest {
    private fun samplePlant(
        name: String,
        description: String?,
        family: String?,
    ) = Plant(
        id = "plant_formula_test",
        canonicalName = name,
        scientificName = "-note",
        genus = null,
        species = null,
        family = family,
        lifecycle = null,
        description = description,
        status = RecordStatus.ACTIVE,
        createdAt = 1L,
        updatedAt = 1L,
        growthRate = null,
        supportRequirement = null,
        lightRequirement = null,
        shadeTolerance = null,
        temperatureClass = null,
        frostSensitivity = null,
        heatTolerance = null,
        droughtTolerance = null,
        salinityTolerance = null,
        waterloggingTolerance = null,
        maturity = null,
        maintenanceDemand = null,
        pollinationRequirement = null,
        containerSuitable = null,
        fertilityRequirement = null,
        toxicity = null,
        dataOrigin = DataOrigin.USER_CREATED,
    )

    @Test
    fun serialize_neutralizes_formula_prefixes_while_preserving_negative_numbers() {
        val entry =
            PlantPackEntry(
                plant =
                    samplePlant(
                        name = "=SUM(A1:A2)",
                        description = "@CMD|' /C calc'!A0",
                        family = "+Malicious",
                    ),
                numericFacts =
                    listOf(
                        PlantNumericFact(
                            plantId = "plant_formula_test",
                            factKind = PlantNumericFactKind.SPACING,
                            minValue = -5.5,
                            maxValue = 25.0,
                            typicalValue = 18.0,
                            unit = QuantityUnit.CENTIMETRE,
                            notes = null,
                        ),
                    ),
            )

        val csv = PlantCsvSerializer.serialize(listOf(entry))

        assertTrue(csv.contains("'=SUM(A1:A2)"), "Expected '=' formula prefix to be neutralized: $csv")
        assertTrue(csv.contains("'@CMD|' /C calc'!A0"), "Expected '@' formula prefix to be neutralized: $csv")
        assertTrue(csv.contains("'+Malicious"), "Expected '+' formula prefix to be neutralized: $csv")
        assertTrue(csv.contains("'-note"), "Expected leading '-' on non-numeric text to be neutralized: $csv")
        assertTrue(csv.contains("-5.5"), "Expected legitimate negative numeric value to stay unprefixed: $csv")
        assertFalse(csv.contains("'-5.5"), "Negative numbers must not be prefixed with apostrophe: $csv")
    }
}
