package com.mytuin.gardenplanner.domain.usecases.garden

import com.mytuin.gardenplanner.domain.error.ValidationError
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.NewArea
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.testdoubles.FakeAreaRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AreaUseCasesTest {
    private val repository = FakeAreaRepository()
    private val idGenerator = FakeIdGenerator(nextAreaIdValue = "area_test_0001")
    private val clock = FakeClock(nowMillisValue = 1_700_000_000_000L)
    private val createArea = CreateArea(repository, idGenerator, clock)

    @Test
    fun createArea_persistsMetadataGeometryAndAllAreaTypes() =
        runBlocking {
            val polygon =
                Geometry.Polygon(
                    listOf(
                        Coordinate(0.0, 0.0),
                        Coordinate(5.0, 0.0),
                        Coordinate(5.0, 4.0),
                        Coordinate(0.0, 4.0),
                        Coordinate(0.0, 0.0),
                    ),
                )
            val id =
                createArea(
                    NewArea(
                        gardenId = "garden_test_0001",
                        name = "Vegetable Garden",
                        areaType = AreaType.ZONE,
                        description = "North side, sunny",
                        geometry = polygon,
                    ),
                )
            assertEquals("area_test_0001", id)
            val created = repository.snapshot().single()
            assertEquals(RecordStatus.ACTIVE, created.status)
            assertEquals(polygon, created.geometry)
            assertEquals("North side, sunny", created.description)

            AreaType.entries.forEach { type ->
                createArea(NewArea(gardenId = "garden_test_0001", name = "A-${type.id}", areaType = type))
            }
            assertEquals(AreaType.entries.toSet(), repository.snapshot().map { it.areaType }.toSet())
        }

    @Test(expected = ValidationError::class)
    fun updateArea_rejectsBlankName() =
        runBlocking {
            val id = createArea(NewArea(gardenId = "garden_test_0001", name = "South Zone", areaType = AreaType.ZONE))
            UpdateArea(repository, clock).updateFields(
                areaId = id,
                name = "   ",
                areaType = AreaType.ZONE,
                description = null,
            )
        }

    @Test
    fun updateArea_trimsFieldsAndUpdatesGeometry() =
        runBlocking {
            val id = createArea(NewArea(gardenId = "garden_test_0001", name = "South Zone", areaType = AreaType.ZONE))
            val updateClock = FakeClock(nowMillisValue = 1_700_000_500_000L)
            val updateArea = UpdateArea(repository, updateClock)

            updateArea.updateFields(
                areaId = id,
                name = "  North Patio  ",
                areaType = AreaType.SECTION,
                description = "   ",
            )
            val geom =
                Geometry.Polygon(
                    listOf(
                        Coordinate(0.0, 0.0),
                        Coordinate(4.0, 0.0),
                        Coordinate(4.0, 3.0),
                        Coordinate(0.0, 3.0),
                        Coordinate(0.0, 0.0),
                    ),
                )
            updateArea.updateGeometry(id, geom)

            val updated = repository.snapshot().single()
            assertEquals("North Patio", updated.name)
            assertEquals(AreaType.SECTION, updated.areaType)
            assertNull(updated.description)
            assertEquals(geom, updated.geometry)
            assertEquals(1_700_000_500_000L, updated.updatedAt)
        }
}
