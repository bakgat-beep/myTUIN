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
        val data = formState.toFormData(UnitSystem.IMPERIAL)
        assertNotNull(data)
        val fields = requireNotNull(data).fields
        assertEquals(3.048, fields.lengthMetres ?: 0.0, 0.01)
        assertEquals(1.2192, fields.widthMetres ?: 0.0, 0.01)
        assertEquals(0.3048, fields.heightMetres ?: 0.0, 0.01)
        assertEquals(3.716, fields.areaSquareMetres ?: 0.0, 0.05)
        assertEquals(1.133, fields.volumeCubicMetres ?: 0.0, 0.05)
    }
}
