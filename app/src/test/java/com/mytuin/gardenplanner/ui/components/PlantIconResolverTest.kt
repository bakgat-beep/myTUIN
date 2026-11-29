package com.mytuin.gardenplanner.ui.components

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test

class PlantIconResolverTest {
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
    fun `custom nicknames resolve via canonical name and aliases`() {
        assertEquals(PlantIconKind.TOMATO, PlantIconResolver.resolve(plantName = "Sweet 100s", canonicalName = "Tomato"))
        assertEquals(PlantIconKind.ZUCCHINI, PlantIconResolver.resolve(plantName = "Courgette Bed"))
        assertEquals(PlantIconKind.ONION_GARLIC, PlantIconResolver.resolve(plantName = "Purple Garlic"))
        assertEquals(PlantIconKind.BRASSICA, PlantIconResolver.resolve(plantName = "Lacinato Kale"))
        assertEquals(PlantIconKind.FLOWER, PlantIconResolver.resolve(plantName = "Giant Sunflower"))
    }

    @Test
    fun `botanical family fallback resolves unknown variety names`() {
        assertEquals(PlantIconKind.PEA, PlantIconResolver.resolve(plantName = "Mystery Cultivar", family = "Fabaceae"))
        assertEquals(PlantIconKind.BASIL, PlantIconResolver.resolve(plantName = "Garden Herb", family = "Lamiaceae"))
        assertEquals(PlantIconKind.GENERIC, PlantIconResolver.resolve(plantName = "Unknown Specimen", family = null))
    }

    @Test
    fun `mapLibreImageId distinguishes planned vs active markers`() {
        val activeId = PlantIconResolver.mapLibreImageId(PlantIconKind.CARROT, isPlanned = false)
        val plannedId = PlantIconResolver.mapLibreImageId(PlantIconKind.CARROT, isPlanned = true)
        assertNotEquals(activeId, plannedId)
    }
}
