package com.mytuin.gardenplanner.data.repositories

import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class GeometryGeoJsonValidationTest {
    @Test
    fun decode_rejectsPersistedDegenerateOrSelfIntersectingPolygon() {
        val degenerateGeoJson =
            """{"type":"Polygon","coordinates":[[[0,0],[1,0],[1,0],[0,0]]]}"""
        assertThrows(IllegalArgumentException::class.java) {
            GeometryGeoJson.decode(degenerateGeoJson)
        }

        val bowtieGeoJson =
            """{"type":"Polygon","coordinates":[[[0,0],[2,2],[2,0],[0,2],[0,0]]]}"""
        assertThrows(IllegalArgumentException::class.java) {
            GeometryGeoJson.decode(bowtieGeoJson)
        }
    }

    @Test
    fun encodeAndDecode_preservesValidPolygon() {
        val validGeoJson =
            GeometryGeoJson.encode(
                Geometry.Polygon(
                    listOf(
                        Coordinate(0.0, 0.0),
                        Coordinate(2.0, 0.0),
                        Coordinate(2.0, 1.0),
                        Coordinate(0.0, 1.0),
                        Coordinate(0.0, 0.0),
                    ),
                ),
            )
        assertNotNull(GeometryGeoJson.decode(validGeoJson))
    }
}
