package com.mytuin.gardenplanner.ui.components

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PlantIconResolverTest {
    @Test
    fun `all 34 icon kinds are distinct and round-trip through fromKey`() {
        assertEquals(34, PlantIconKind.entries.size)
        PlantIconKind.entries.forEach { kind ->
            assertEquals(kind, PlantIconResolver.fromKey(kind.name))
            assertEquals(kind, PlantIconResolver.fromKey(kind.name.lowercase()))
        }
        assertNull(PlantIconResolver.fromKey(null))
        assertNull(PlantIconResolver.fromKey(""))
        assertNull(PlantIconResolver.fromKey("UNKNOWN_ICON"))
    }

    @Test
    fun `all seeded plant ids resolve to distinct species icons`() {
        val expected =
            mapOf(
                "plant_tomato" to PlantIconKind.TOMATO,
                "plant_carrot" to PlantIconKind.CARROT,
                "plant_lettuce" to PlantIconKind.LETTUCE,
                "plant_bell_pepper" to PlantIconKind.BELL_PEPPER,
                "plant_basil" to PlantIconKind.BASIL,
                "plant_strawberry" to PlantIconKind.STRAWBERRY,
                "plant_spinach" to PlantIconKind.SPINACH,
                "plant_cucumber" to PlantIconKind.CUCUMBER,
                "plant_pea" to PlantIconKind.PEA,
                "plant_zucchini" to PlantIconKind.ZUCCHINI,
            )
        expected.forEach { (id, kind) ->
            assertEquals(kind, PlantIconResolver.resolve(plantId = id))
        }
        assertEquals(expected.size, expected.values.toSet().size)
    }

    @Test
    fun `instance icon overrides cultivar icon which overrides plant icon and automatic matching`() {
        assertEquals(
            PlantIconKind.PUMPKIN,
            PlantIconResolver.resolve(
                plantId = "plant_tomato",
                plantName = "Tomato",
                plantIconKey = "CHILI_PEPPER",
                cultivarIconKey = "STRAWBERRY",
                instanceIconKey = "PUMPKIN",
            ),
        )
        assertEquals(
            PlantIconKind.STRAWBERRY,
            PlantIconResolver.resolve(
                plantId = "plant_tomato",
                plantName = "Tomato",
                plantIconKey = "CHILI_PEPPER",
                cultivarIconKey = "STRAWBERRY",
                instanceIconKey = null,
            ),
        )
        assertEquals(
            PlantIconKind.CHILI_PEPPER,
            PlantIconResolver.resolve(
                plantId = "plant_tomato",
                plantName = "Tomato",
                plantIconKey = "CHILI_PEPPER",
                cultivarIconKey = "INVALID_CULTIVAR_ICON",
                instanceIconKey = "",
            ),
        )
        assertEquals(
            PlantIconKind.TOMATO,
            PlantIconResolver.resolve(
                plantId = "plant_tomato",
                plantName = "Tomato",
                plantIconKey = "NOT_A_REAL_KEY",
                cultivarIconKey = "",
                instanceIconKey = "",
            ),
        )
    }

    @Test
    fun `custom nicknames resolve via canonical name and expanded keywords`() {
        assertEquals(PlantIconKind.TOMATO, PlantIconResolver.resolve(plantName = "Sweet 100s", canonicalName = "Tomato"))
        assertEquals(PlantIconKind.ZUCCHINI, PlantIconResolver.resolve(plantName = "Courgette Bed"))
        assertEquals(PlantIconKind.ONION_GARLIC, PlantIconResolver.resolve(plantName = "Purple Garlic"))
        assertEquals(PlantIconKind.KALE, PlantIconResolver.resolve(plantName = "Lacinato Kale"))
        assertEquals(PlantIconKind.EGGPLANT, PlantIconResolver.resolve(plantName = "Aubergine Patch"))
        assertEquals(PlantIconKind.CORN, PlantIconResolver.resolve(plantName = "Sweet Mealies"))
        assertEquals(PlantIconKind.ROSEMARY, PlantIconResolver.resolve(plantName = "Coastal Rosemary"))
        assertEquals(PlantIconKind.CITRUS, PlantIconResolver.resolve(plantName = "Meyer Lemon"))
        assertEquals(PlantIconKind.FLOWER, PlantIconResolver.resolve(plantName = "Giant Sunflower"))
    }

    @Test
    fun `botanical family fallback resolves unknown variety names`() {
        assertEquals(PlantIconKind.PEA, PlantIconResolver.resolve(plantName = "Mystery Cultivar", family = "Fabaceae"))
        assertEquals(PlantIconKind.BASIL, PlantIconResolver.resolve(plantName = "Garden Herb", family = "Lamiaceae"))
        assertEquals(PlantIconKind.GENERIC, PlantIconResolver.resolve(plantName = "Unknown Specimen", family = null))
    }

    @Test
    fun `quantity scale and badge helpers follow expected tiers`() {
        assertNull(PlantIconResolver.badgeLabelFor(null))
        assertNull(PlantIconResolver.badgeLabelFor(1))
        assertEquals("×2", PlantIconResolver.badgeLabelFor(2))
        assertEquals("×12", PlantIconResolver.badgeLabelFor(12))
        assertEquals("99+", PlantIconResolver.badgeLabelFor(150))

        assertTrue(PlantIconResolver.quantityScaleFor(1) < PlantIconResolver.quantityScaleFor(3))
        assertTrue(PlantIconResolver.quantityScaleFor(3) < PlantIconResolver.quantityScaleFor(7))
        assertTrue(PlantIconResolver.quantityScaleFor(7) < PlantIconResolver.quantityScaleFor(15))
    }

    @Test
    fun `mapLibreImageId distinguishes planned active historical and quantity badges`() {
        val activeId = PlantIconResolver.mapLibreImageId(PlantIconKind.CARROT, isPlanned = false)
        val plannedId = PlantIconResolver.mapLibreImageId(PlantIconKind.CARROT, isPlanned = true)
        val historicalId = PlantIconResolver.mapLibreImageId(PlantIconKind.CARROT, isPlanned = false, isHistorical = true)
        val qtyFiveId = PlantIconResolver.mapLibreImageId(PlantIconKind.CARROT, isPlanned = false, quantity = 5)
        assertNotEquals(activeId, plannedId)
        assertNotEquals(activeId, historicalId)
        assertNotEquals(plannedId, historicalId)
        assertNotEquals(activeId, qtyFiveId)
    }
}
