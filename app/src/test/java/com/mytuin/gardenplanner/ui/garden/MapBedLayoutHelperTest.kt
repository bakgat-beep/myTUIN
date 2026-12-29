package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MapBedLayoutHelperTest {
    @Test
    fun `dominantOrientationAngle detects rotated rectangular bed`() {
        val angleRad = Math.toRadians(30.0)
        val dx = cos(angleRad)
        val dy = sin(angleRad)
        val nx = -dy
        val ny = dx
        val length = 6.0
        val width = 1.5
        val poly =
            Geometry.Polygon(
                listOf(
                    Coordinate(0.0, 0.0),
                    Coordinate(length * dx, length * dy),
                    Coordinate(length * dx + width * nx, length * dy + width * ny),
                    Coordinate(width * nx, width * ny),
                    Coordinate(0.0, 0.0),
                ),
            )
        val detected = Math.toDegrees(MapBedLayoutHelper.dominantOrientationAngle(poly))
        val delta = abs(((detected - 30.0 + 90.0) % 180.0 + 180.0) % 180.0 - 90.0)
        assertTrue(delta < 0.5, "Expected ~30° but got $detected°")
    }

    @Test
    fun `distributeUnits stays within polygon and caps high quantities`() {
        val bed =
            Geometry.Polygon(
                listOf(
                    Coordinate(0.0, 0.0),
                    Coordinate(4.0, 0.0),
                    Coordinate(4.0, 2.0),
                    Coordinate(0.0, 2.0),
                    Coordinate(0.0, 0.0),
                ),
            )
        val anchor = Coordinate(2.0, 1.0)
        assertTrue(MapBedLayoutHelper.distributeUnits(bed, quantity = 1, centerOverride = anchor).isEmpty())

        val small = MapBedLayoutHelper.distributeUnits(bed, quantity = 5, centerOverride = anchor)
        assertEquals(5, small.size)
        small.forEach { pt ->
            assertTrue(MapEditorGeometryOps.containsPoint(bed, pt, pointToleranceMetres = 0.0), "Point $pt escaped bed")
        }

        val capped = MapBedLayoutHelper.distributeUnits(bed, quantity = 100, maxUnits = 24, centerOverride = anchor)
        assertEquals(24, capped.size)
    }

    @Test
    fun `orientedSlotPoint places all slots inside rotated rectangle`() {
        val angle = Math.toRadians(45.0)
        val dx = cos(angle)
        val dy = sin(angle)
        val nx = -dy
        val ny = dx
        val bed =
            Geometry.Polygon(
                listOf(
                    Coordinate(0.0, 0.0),
                    Coordinate(5.0 * dx, 5.0 * dy),
                    Coordinate(5.0 * dx + 2.0 * nx, 5.0 * dy + 2.0 * ny),
                    Coordinate(2.0 * nx, 2.0 * ny),
                    Coordinate(0.0, 0.0),
                ),
            )
        for (i in 0 until 8) {
            val pt = MapBedLayoutHelper.orientedSlotPoint(bed, index = i, totalCount = 8)
            assertNotNull(pt)
            assertTrue(MapEditorGeometryOps.containsPoint(bed, pt!!, pointToleranceMetres = 0.0), "Slot $i ($pt) outside bed")
        }
    }

    @Test
    fun `draftEdgeLengths and draftAreaSquareMetres match 4x3 rectangle`() {
        val vertices = listOf(Coordinate(0.0, 0.0), Coordinate(4.0, 0.0), Coordinate(4.0, 3.0), Coordinate(0.0, 3.0))
        val edges = MapBedLayoutHelper.draftEdgeLengths(vertices)
        assertEquals(3, edges.size)
        assertEquals(4.0, edges[0].lengthMetres, 1e-6)
        assertEquals(3.0, edges[1].lengthMetres, 1e-6)
        assertEquals(4.0, edges[2].lengthMetres, 1e-6)

        val closedEdges = MapBedLayoutHelper.draftEdgeLengths(vertices, closeRing = true)
        assertEquals(4, closedEdges.size)
        assertEquals(3.0, closedEdges[3].lengthMetres, 1e-6)

        val area = MapBedLayoutHelper.draftAreaSquareMetres(vertices)
        assertNotNull(area)
        assertEquals(12.0, area!!, 1e-6)
    }

    @Test
    fun `snapOrthogonal snaps near 90 degree angles cleanly`() {
        val a = Coordinate(0.0, 0.0)
        val b = Coordinate(4.0, 0.0)
        val candidate = Coordinate(4.15, 3.0)
        val snapped = MapBedLayoutHelper.snapOrthogonal(prev = a, anchor = b, candidate = candidate)
        // Keeps candidate length along the exact perpendicular direction (x = 4.0)
        assertEquals(4.0, snapped.x, 1e-6)
        assertTrue(snapped.y > 2.9 && snapped.y < 3.1)

        val diagonal = Coordinate(7.0, 3.0)
        val unsnapped = MapBedLayoutHelper.snapOrthogonal(prev = a, anchor = b, candidate = diagonal)
        assertEquals(diagonal.x, unsnapped.x, 1e-6)
        assertEquals(diagonal.y, unsnapped.y, 1e-6)
    }

    @Test
    fun `formatWgs84 and formatWgs84Point format decimal degrees cleanly`() {
        val origin = Wgs84(-33.9249, 18.4241)
        assertEquals("-33.924900, 18.424100", MapBedLayoutHelper.formatWgs84Point(origin))
        assertEquals("-33.924900, 18.424100", MapBedLayoutHelper.formatWgs84(origin, Coordinate(0.0, 0.0)))
    }
}
