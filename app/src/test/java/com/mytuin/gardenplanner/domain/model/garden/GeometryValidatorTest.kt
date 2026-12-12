package com.mytuin.gardenplanner.domain.model.garden

import com.mytuin.gardenplanner.ui.garden.MapDrawState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GeometryValidatorTest {
    @Test
    fun `accepts valid rectangle`() {
        val polygon =
            Geometry.Polygon(
                listOf(
                    Coordinate(0.0, 0.0),
                    Coordinate(4.0, 0.0),
                    Coordinate(4.0, 2.5),
                    Coordinate(0.0, 2.5),
                    Coordinate(0.0, 0.0),
                ),
            )
        assertEquals(5, polygon.ring.size)
        assertTrue(GeometryValidator.isValidPolygonRing(polygon.ring))
    }

    @Test
    fun `accepts valid concave L-shaped polygon`() {
        val concave =
            Geometry.Polygon(
                listOf(
                    Coordinate(0.0, 0.0),
                    Coordinate(4.0, 0.0),
                    Coordinate(4.0, 2.0),
                    Coordinate(2.0, 2.0),
                    Coordinate(2.0, 4.0),
                    Coordinate(0.0, 4.0),
                    Coordinate(0.0, 0.0),
                ),
            )
        assertEquals(7, concave.ring.size)
        assertTrue(GeometryValidator.isValidPolygonRing(concave.ring))
    }

    @Test
    fun `accepts very small valid polygon without arbitrary minimum size restriction`() {
        val tinySquare =
            Geometry.Polygon(
                listOf(
                    Coordinate(0.0, 0.0),
                    Coordinate(1e-6, 0.0),
                    Coordinate(1e-6, 1e-6),
                    Coordinate(0.0, 1e-6),
                    Coordinate(0.0, 0.0),
                ),
            )
        assertEquals(5, tinySquare.ring.size)

        val tinyTriangle =
            Geometry.Polygon(
                listOf(
                    Coordinate(1.0, 1.0),
                    Coordinate(1.00001, 1.0),
                    Coordinate(1.0, 1.00001),
                    Coordinate(1.0, 1.0),
                ),
            )
        assertEquals(4, tinyTriangle.ring.size)
    }

    @Test
    fun `rejects polygon with fewer than three distinct vertices`() {
        assertThrows(IllegalArgumentException::class.java) {
            Geometry.Polygon(
                listOf(
                    Coordinate(0.0, 0.0),
                    Coordinate(1.0, 0.0),
                    Coordinate(1.0, 0.0),
                    Coordinate(0.0, 0.0),
                ),
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            Geometry.Polygon(
                listOf(
                    Coordinate(0.0, 0.0),
                    Coordinate(2.0, 0.0),
                    Coordinate(0.0, 0.0),
                ),
            )
        }
    }

    @Test
    fun `rejects polygon with zero area from collinear vertices`() {
        assertThrows(IllegalArgumentException::class.java) {
            Geometry.Polygon(
                listOf(
                    Coordinate(0.0, 0.0),
                    Coordinate(1.0, 0.0),
                    Coordinate(2.0, 0.0),
                    Coordinate(0.0, 0.0),
                ),
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            Geometry.Polygon(
                listOf(
                    Coordinate(0.1, 0.1),
                    Coordinate(0.2, 0.2),
                    Coordinate(0.3, 0.3),
                    Coordinate(0.1, 0.1),
                ),
            )
        }
    }

    @Test
    fun `rejects polygon with missing closing coordinate`() {
        assertThrows(IllegalArgumentException::class.java) {
            Geometry.Polygon(
                listOf(
                    Coordinate(0.0, 0.0),
                    Coordinate(2.0, 0.0),
                    Coordinate(2.0, 2.0),
                    Coordinate(0.0, 2.0),
                ),
            )
        }
    }

    @Test
    fun `rejects self-intersecting bowtie polygon and touching figure-eight`() {
        assertThrows(IllegalArgumentException::class.java) {
            Geometry.Polygon(
                listOf(
                    Coordinate(0.0, 0.0),
                    Coordinate(2.0, 2.0),
                    Coordinate(2.0, 0.0),
                    Coordinate(0.0, 2.0),
                    Coordinate(0.0, 0.0),
                ),
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            Geometry.Polygon(
                listOf(
                    Coordinate(0.0, 0.0),
                    Coordinate(2.0, 0.0),
                    Coordinate(1.0, 1.0),
                    Coordinate(0.0, 2.0),
                    Coordinate(2.0, 2.0),
                    Coordinate(1.0, 1.0),
                    Coordinate(0.0, 0.0),
                ),
            )
        }
    }

    @Test
    fun `rejects coordinates containing NaN`() {
        assertThrows(IllegalArgumentException::class.java) {
            Coordinate(Double.NaN, 1.0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            Coordinate(1.0, Double.NaN)
        }
    }

    @Test
    fun `rejects coordinates containing positive or negative infinity`() {
        assertThrows(IllegalArgumentException::class.java) {
            Coordinate(Double.POSITIVE_INFINITY, 0.0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            Coordinate(0.0, Double.NEGATIVE_INFINITY)
        }
    }

    @Test
    fun `rejects polygon with repeated adjacent vertices`() {
        assertThrows(IllegalArgumentException::class.java) {
            Geometry.Polygon(
                listOf(
                    Coordinate(0.0, 0.0),
                    Coordinate(2.0, 0.0),
                    Coordinate(2.0, 0.0),
                    Coordinate(2.0, 2.0),
                    Coordinate(0.0, 2.0),
                    Coordinate(0.0, 0.0),
                ),
            )
        }
    }

    @Test
    fun `MapDrawState skips repeated adjacent taps and returns null for self-intersecting ring`() {
        val drawState = MapDrawState()
        drawState.enterDraw()
        drawState.addVertex(Coordinate(0.0, 0.0))
        drawState.addVertex(Coordinate(0.0, 0.0))
        assertEquals(1, drawState.vertices.size)

        drawState.addVertex(Coordinate(2.0, 2.0))
        drawState.addVertex(Coordinate(2.0, 0.0))
        drawState.addVertex(Coordinate(0.0, 2.0))
        assertFalse(GeometryValidator.isValidPolygonRing(drawState.vertices + drawState.vertices.first()))
        assertNull(drawState.buildPolygon())
    }
}
