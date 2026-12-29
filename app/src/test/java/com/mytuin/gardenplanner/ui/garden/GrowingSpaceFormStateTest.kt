package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class GrowingSpaceFormStateTest {
    @Test
    fun imperial_seed_and_toFormData_round_trip_canonical_metric_values() {
        val space =
            GrowingSpace(
                id = "space_1",
                gardenId = "garden_1",
                name = "Raised Bed",
                spaceType = GrowingSpaceType.RAISED_BED,
                status = RecordStatus.ACTIVE,
                geometry = null,
                lengthMetres = 3.048,
                widthMetres = 1.2192,
                heightMetres = 0.3048,
                diameterMetres = null,
                areaSquareMetres = 3.71612,
                volumeCubicMetres = 1.13267,
                description = null,
                areaId = null,
                notes = null,
                createdAt = 1L,
                updatedAt = 1L,
            )

        val seed = GrowingSpaceFormSeed.fromSpace(space, UnitSystem.IMPERIAL)
        assertEquals("10.0", seed.lengthText)
        assertEquals("4.0", seed.widthText)
        assertEquals("1.0", seed.heightText)
        assertEquals("40.0", seed.areaText)
        assertEquals("40.0", seed.volumeText)

        val formState = GrowingSpaceFormState(seed)
        formState.name = "Renamed Bed"
        val data = formState.toFormData(UnitSystem.IMPERIAL)
        assertNotNull(data)
        val fields = requireNotNull(data).fields
        assertEquals(3.048, fields.lengthMetres ?: 0.0, 0.0)
        assertEquals(1.2192, fields.widthMetres ?: 0.0, 0.0)
        assertEquals(0.3048, fields.heightMetres ?: 0.0, 0.0)
        assertEquals(3.71612, fields.areaSquareMetres ?: 0.0, 0.0)
        assertEquals(1.13267, fields.volumeCubicMetres ?: 0.0, 0.0)
    }

    @Test
    fun editing_single_imperial_dimension_converts_edited_and_preserves_untouched() {
        val space =
            GrowingSpace(
                id = "space_2",
                gardenId = "garden_1",
                name = "Bed",
                spaceType = GrowingSpaceType.RAISED_BED,
                status = RecordStatus.ACTIVE,
                geometry = null,
                lengthMetres = 2.5,
                widthMetres = 1.15,
                heightMetres = null,
                diameterMetres = null,
                areaSquareMetres = null,
                volumeCubicMetres = null,
                description = null,
                areaId = null,
                notes = null,
                createdAt = 1L,
                updatedAt = 1L,
            )

        val formState = GrowingSpaceFormState(GrowingSpaceFormSeed.fromSpace(space, UnitSystem.IMPERIAL))
        formState.lengthText = "10"

        val fields = requireNotNull(formState.toFormData(UnitSystem.IMPERIAL)).fields
        assertEquals(3.048, fields.lengthMetres ?: 0.0, 0.001)
        assertEquals(1.15, fields.widthMetres ?: 0.0, 0.0)
    }

    @Test
    fun syncSeedIfUnedited_updates_untouched_fields_and_preserves_user_edits() {
        val space =
            GrowingSpace(
                id = "space_3",
                gardenId = "garden_1",
                name = "Bed",
                spaceType = GrowingSpaceType.RAISED_BED,
                status = RecordStatus.ACTIVE,
                geometry = null,
                lengthMetres = 3.048,
                widthMetres = 1.2192,
                heightMetres = null,
                diameterMetres = null,
                areaSquareMetres = null,
                volumeCubicMetres = null,
                description = null,
                areaId = null,
                notes = null,
                createdAt = 1L,
                updatedAt = 1L,
            )

        val formState = GrowingSpaceFormState(GrowingSpaceFormSeed.fromSpace(space, UnitSystem.METRIC))
        formState.widthText = "5.0"

        formState.syncSeedIfUnedited(GrowingSpaceFormSeed.fromSpace(space, UnitSystem.IMPERIAL))

        assertEquals("10.0", formState.lengthText)
        assertEquals("5.0", formState.widthText)
    }
}
