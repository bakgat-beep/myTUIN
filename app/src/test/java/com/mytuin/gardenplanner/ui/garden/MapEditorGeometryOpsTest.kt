package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MapEditorGeometryOpsTest {
    private val delta = Coordinate(2.0, 3.0)

    private fun samplePolygon() =
        Geometry.Polygon(
            listOf(
                Coordinate(0.0, 0.0),
                Coordinate(4.0, 0.0),
                Coordinate(4.0, 4.0),
                Coordinate(0.0, 4.0),
                Coordinate(0.0, 0.0),
            ),
        )

    @Test
    fun `translate point shifts both coordinates`() {
        val result = MapEditorGeometryOps.translate(Geometry.Point(Coordinate(1.0, 1.0)), delta) as Geometry.Point
        assertEquals(Coordinate(3.0, 4.0), result.at)
    }

    @Test
    fun `translate linestring shifts every vertex`() {
        val geometry =
            Geometry.LineString(listOf(Coordinate(0.0, 0.0), Coordinate(1.0, 1.0)))
        val result = MapEditorGeometryOps.translate(geometry, delta) as Geometry.LineString
        assertEquals(listOf(Coordinate(2.0, 3.0), Coordinate(3.0, 4.0)), result.vertices)
    }

    @Test
    fun `translate polygon preserves closed ring`() {
        val result = MapEditorGeometryOps.translate(samplePolygon(), delta) as Geometry.Polygon
        assertEquals(result.ring.first(), result.ring.last())
        assertEquals(Coordinate(2.0, 3.0), result.ring.first())
    }

    @Test
    fun `replaceVertex mid-ring replaces only that vertex`() {
        val result = MapEditorGeometryOps.replaceVertex(samplePolygon(), 1, delta)
        assertEquals(Coordinate(6.0, 3.0), result?.ring?.get(1))
        assertEquals(Coordinate(0.0, 0.0), result?.ring?.get(0))
    }

    @Test
    fun `replaceVertex at index 0 also updates closing coordinate`() {
        val result = MapEditorGeometryOps.replaceVertex(samplePolygon(), 0, delta)
        assertEquals(Coordinate(2.0, 3.0), result?.ring?.get(0))
        assertEquals(Coordinate(2.0, 3.0), result?.ring?.last())
    }

    @Test
    fun `replaceVertex at last index also updates opening coordinate`() {
        val result = MapEditorGeometryOps.replaceVertex(samplePolygon(), 4, delta)
        assertEquals(Coordinate(2.0, 3.0), result?.ring?.get(4))
        assertEquals(Coordinate(2.0, 3.0), result?.ring?.get(0))
    }

    @Test
    fun `replaceVertex returns null for null polygon`() {
        assertNull(MapEditorGeometryOps.replaceVertex(null, 0, delta))
    }

    @Test
    fun `replaceVertex returns null for out-of-bounds index`() {
        assertNull(MapEditorGeometryOps.replaceVertex(samplePolygon(), 99, delta))
    }

    @Test
    fun `deleteVertex removes an interior vertex`() {
        val result = MapEditorGeometryOps.deleteVertex(samplePolygon(), 1)
        assertNotNull(result)
        assertEquals(4, result!!.ring.size)
        assertEquals(Coordinate(0.0, 0.0), result.ring[0])
        assertEquals(Coordinate(4.0, 4.0), result.ring[1])
    }

    @Test
    fun `deleteVertex at endpoints returns null`() {
        assertNull(MapEditorGeometryOps.deleteVertex(samplePolygon(), 0))
        assertNull(MapEditorGeometryOps.deleteVertex(samplePolygon(), 4))
    }

    @Test
    fun `deleteVertex returns null when ring would become too small`() {
        val minimal =
            Geometry.Polygon(
                listOf(
                    Coordinate(0.0, 0.0),
                    Coordinate(1.0, 0.0),
                    Coordinate(1.0, 1.0),
                    Coordinate(0.0, 0.0),
                ),
            )
        assertNull(MapEditorGeometryOps.deleteVertex(minimal, 1))
    }

    @Test
    fun `insertVertexAtEdgeMidpoint places midpoint of chosen edge`() {
        val result = MapEditorGeometryOps.insertVertexAtEdgeMidpoint(samplePolygon(), 0)
        assertNotNull(result)
        assertEquals(6, result!!.ring.size)
        assertEquals(Coordinate(2.0, 0.0), result.ring[1])
    }

    @Test
    fun `insertVertexAtEdgeMidpoint returns null for out-of-range index`() {
        assertNull(MapEditorGeometryOps.insertVertexAtEdgeMidpoint(samplePolygon(), 99))
        assertNull(MapEditorGeometryOps.insertVertexAtEdgeMidpoint(samplePolygon(), -1))
    }

    @Test
    fun `containsPoint detects interior boundary and exterior points`() {
        val polygon = samplePolygon()
        assertTrue(MapEditorGeometryOps.containsPoint(polygon, Coordinate(2.0, 2.0)))
        assertTrue(MapEditorGeometryOps.containsPoint(polygon, Coordinate(0.0, 2.0)))
        assertFalse(MapEditorGeometryOps.containsPoint(polygon, Coordinate(6.0, 2.0)))
    }

    @Test
    fun `replaceVertex returns null instead of throwing if move creates invalid polygon`() {
        val polygon = samplePolygon()
        // Moving vertex 1 (4, 0) by (-4, 0) collapses it onto vertex 0 (0, 0)
        assertNull(MapEditorGeometryOps.replaceVertex(polygon, 1, Coordinate(-4.0, 0.0)))
    }

    @Test
    fun `findSpacesAtPoint returns single matching growing space and empty outside`() {
        val bed1 = spaceShape("bed_1", "North Bed", 0.0, 0.0, 2.0, 2.0)
        val bed2 = spaceShape("bed_2", "South Bed", 4.0, 0.0, 6.0, 2.0)

        val match = MapEditorGeometryOps.findSpacesAtPoint(Coordinate(5.0, 1.0), listOf(bed1, bed2))
        assertEquals(listOf("bed_2"), match.map { it.id })
        assertTrue(MapEditorGeometryOps.findSpacesAtPoint(Coordinate(20.0, 20.0), listOf(bed1, bed2)).isEmpty())
    }

    @Test
    fun `findSpacesAtPoint returns all overlapping spaces containing point`() {
        val bed1 = spaceShape("bed_1", "Bed A", 0.0, 0.0, 4.0, 4.0)
        val bed2 = spaceShape("bed_2", "Bed B", 2.0, 0.0, 6.0, 4.0)

        val matches = MapEditorGeometryOps.findSpacesAtPoint(Coordinate(3.0, 2.0), listOf(bed1, bed2))
        assertEquals(setOf("bed_1", "bed_2"), matches.map { it.id }.toSet())
    }

    @Test
    fun `findSpacesAtPoint returns nested enclosed spaces ordered smallest first`() {
        val outer = spaceShape("outer", "Main Border", 0.0, 0.0, 10.0, 10.0)
        val inner = spaceShape("inner", "Herb Planter", 2.0, 2.0, 4.0, 4.0)

        val matches = MapEditorGeometryOps.findSpacesAtPoint(Coordinate(3.0, 3.0), listOf(outer, inner))
        assertEquals(listOf("inner", "outer"), matches.map { it.id })
    }

    @Test
    fun `findSpacesAtPoint returns adjacent spaces on shared boundary or within tolerance`() {
        val left = spaceShape("left", "Left Bed", 0.0, 0.0, 2.0, 2.0)
        val rightTouch = spaceShape("right", "Right Bed", 2.0, 0.0, 4.0, 2.0)
        val boundaryMatches = MapEditorGeometryOps.findSpacesAtPoint(Coordinate(2.0, 1.0), listOf(left, rightTouch))
        assertEquals(setOf("left", "right"), boundaryMatches.map { it.id }.toSet())

        val rightGap = spaceShape("right_gap", "Right Bed Gap", 2.3, 0.0, 4.3, 2.0)
        val nearMatches =
            MapEditorGeometryOps.findSpacesAtPoint(
                point = Coordinate(2.15, 1.0),
                shapes = listOf(left, rightGap),
                toleranceMetres = 0.4,
            )
        assertEquals(setOf("left", "right_gap"), nearMatches.map { it.id }.toSet())
    }

    @Test
    fun `findGrowingSpacesForPoint matches overlapping and outside cases accurately`() {
        val bed1 = domainSpace("gs_1", "Bed 1", 0.0, 0.0, 4.0, 4.0)
        val bed2 = domainSpace("gs_2", "Bed 2", 2.0, 0.0, 6.0, 4.0)

        val overlapMatches = MapEditorGeometryOps.findGrowingSpacesForPoint(Coordinate(3.0, 2.0), listOf(bed1, bed2))
        assertEquals(setOf("gs_1", "gs_2"), overlapMatches.map { it.id }.toSet())
        assertTrue(MapEditorGeometryOps.findGrowingSpacesForPoint(Coordinate(12.0, 12.0), listOf(bed1, bed2)).isEmpty())
    }

    private fun spaceShape(
        id: String,
        name: String,
        x1: Double,
        y1: Double,
        x2: Double,
        y2: Double,
    ) = MapShape(
        id = id,
        kind = MapShapeKind.GrowingSpace(GrowingSpaceType.RAISED_BED, name = name),
        geometry = MapEditorGeometryOps.rectangle(x1, y1, x2, y2),
    )

    private fun domainSpace(
        id: String,
        name: String,
        x1: Double,
        y1: Double,
        x2: Double,
        y2: Double,
    ) = com.mytuin.gardenplanner.domain.model.garden.GrowingSpace(
        id = id,
        gardenId = "g_1",
        name = name,
        spaceType = GrowingSpaceType.RAISED_BED,
        status = com.mytuin.gardenplanner.domain.vocabulary.RecordStatus.ACTIVE,
        geometry = MapEditorGeometryOps.rectangle(x1, y1, x2, y2),
        lengthMetres = null,
        widthMetres = null,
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

    @Test
    fun `nextNonOverlappingRect skips occupied area`() {
        val existing = listOf(MapEditorGeometryOps.rectangle(0.0, 0.0, 1.5, 2.0))
        val next = MapEditorGeometryOps.nextNonOverlappingRect(existing, width = 1.5, length = 2.0)
        val existingBox = MapEditorGeometryOps.boundingBoxOf(existing.first())!!
        val nextBox = MapEditorGeometryOps.boundingBoxOf(next)!!
        val overlaps =
            existingBox.minX < nextBox.maxX &&
                existingBox.maxX > nextBox.minX &&
                existingBox.minY < nextBox.maxY &&
                existingBox.maxY > nextBox.minY
        assertFalse(overlaps)
    }

    @Test
    fun `distributedPointInGeometry spreads multiple plants inside polygon`() {
        val polygon = samplePolygon()
        val p0 = MapEditorGeometryOps.distributedPointInGeometry(polygon, 0, 4)!!
        val p1 = MapEditorGeometryOps.distributedPointInGeometry(polygon, 1, 4)!!
        val p2 = MapEditorGeometryOps.distributedPointInGeometry(polygon, 2, 4)!!
        val p3 = MapEditorGeometryOps.distributedPointInGeometry(polygon, 3, 4)!!
        assertTrue(MapEditorGeometryOps.containsPoint(polygon, p0))
        assertTrue(MapEditorGeometryOps.containsPoint(polygon, p1))
        assertTrue(MapEditorGeometryOps.containsPoint(polygon, p2))
        assertTrue(MapEditorGeometryOps.containsPoint(polygon, p3))
        assertNotEquals(p0, p1)
        assertNotEquals(p0, p2)
        assertNotEquals(p1, p3)
    }

    @Test
    fun `centroidOf computes exact area-weighted centroid for rectangle and triangle`() {
        val rectCenter = MapEditorGeometryOps.centroidOf(samplePolygon())!!
        assertEquals(2.0, rectCenter.x, 1e-9)
        assertEquals(2.0, rectCenter.y, 1e-9)

        val triangle =
            Geometry.Polygon(
                listOf(
                    Coordinate(0.0, 0.0),
                    Coordinate(6.0, 0.0),
                    Coordinate(0.0, 3.0),
                    Coordinate(0.0, 0.0),
                ),
            )
        val triCenter = MapEditorGeometryOps.centroidOf(triangle)!!
        assertEquals(2.0, triCenter.x, 1e-9)
        assertEquals(1.0, triCenter.y, 1e-9)
    }

    @Test
    fun `centroidOf computes area-weighted centroid for asymmetric L-shape independent of winding`() {
        val ccw =
            listOf(
                Coordinate(0.0, 0.0),
                Coordinate(4.0, 0.0),
                Coordinate(4.0, 1.0),
                Coordinate(1.0, 1.0),
                Coordinate(1.0, 4.0),
                Coordinate(0.0, 4.0),
                Coordinate(0.0, 0.0),
            )
        val cw = ccw.reversed()
        val ccwCenter = MapEditorGeometryOps.centroidOf(Geometry.Polygon(ccw))!!
        val cwCenter = MapEditorGeometryOps.centroidOf(Geometry.Polygon(cw))!!
        val expected = 9.5 / 7.0

        assertEquals(expected, ccwCenter.x, 1e-9)
        assertEquals(expected, ccwCenter.y, 1e-9)
        assertEquals(ccwCenter.x, cwCenter.x, 1e-9)
        assertEquals(ccwCenter.y, cwCenter.y, 1e-9)
    }

    @Test
    fun `centroidOf is unaffected by extra collinear vertices along one edge`() {
        val subdividedSquare =
            Geometry.Polygon(
                listOf(
                    Coordinate(0.0, 0.0),
                    Coordinate(1.0, 0.0),
                    Coordinate(2.0, 0.0),
                    Coordinate(3.0, 0.0),
                    Coordinate(4.0, 0.0),
                    Coordinate(4.0, 4.0),
                    Coordinate(0.0, 4.0),
                    Coordinate(0.0, 0.0),
                ),
            )
        val center = MapEditorGeometryOps.centroidOf(subdividedSquare)!!
        assertEquals(2.0, center.x, 1e-9)
        assertEquals(2.0, center.y, 1e-9)
    }

    @Test
    fun `centroidOf handles very thin valid polygon and domain rejects degenerate inputs`() {
        val thinTriangle =
            Geometry.Polygon(
                listOf(
                    Coordinate(0.0, 0.0),
                    Coordinate(4.0, 0.0),
                    Coordinate(4.0, 0.01),
                    Coordinate(0.0, 0.0),
                ),
            )
        val center = MapEditorGeometryOps.centroidOf(thinTriangle)!!
        assertEquals(8.0 / 3.0, center.x, 1e-9)
        assertEquals(0.01 / 3.0, center.y, 1e-9)

        val collinearRejected =
            runCatching {
                Geometry.Polygon(
                    listOf(
                        Coordinate(0.0, 0.0),
                        Coordinate(2.0, 0.0),
                        Coordinate(4.0, 0.0),
                        Coordinate(0.0, 0.0),
                    ),
                )
            }.exceptionOrNull()
        assertTrue(collinearRejected is IllegalArgumentException)

        val nonFiniteRejected =
            runCatching { Coordinate(Double.NaN, 1.0) }.exceptionOrNull()
        assertTrue(nonFiniteRejected is IllegalArgumentException)
    }

    @Test
    fun `rotateByDegrees preserves polygon area centroid and ring closure`() {
        val rect = MapEditorGeometryOps.rectangle(0.0, 0.0, 2.0, 1.0)
        val originalArea = MapEditorGeometryOps.polygonAreaSquareMetres(rect.ring)
        val originalCentroid = MapEditorGeometryOps.centroidOf(rect)!!

        val rotated = MapEditorGeometryOps.rotateByDegrees(rect, 45.0) as Geometry.Polygon
        assertEquals(rotated.ring.first(), rotated.ring.last())
        assertEquals(originalArea, MapEditorGeometryOps.polygonAreaSquareMetres(rotated.ring), 1e-9)
        val newCentroid = MapEditorGeometryOps.centroidOf(rotated)!!
        assertEquals(originalCentroid.x, newCentroid.x, 1e-9)
        assertEquals(originalCentroid.y, newCentroid.y, 1e-9)

        val rotatedFull = MapEditorGeometryOps.rotateByDegrees(rect, 90.0) as Geometry.Polygon
        val box = MapEditorGeometryOps.boundingBoxOf(rotatedFull)!!
        assertEquals(1.0, box.width, 1e-9)
        assertEquals(2.0, box.height, 1e-9)
    }

    @Test
    fun `rotateByDegrees rotates linestring around centroid and leaves point unchanged`() {
        val line = Geometry.LineString(listOf(Coordinate(0.0, 0.0), Coordinate(2.0, 0.0)))
        val rotatedLine = MapEditorGeometryOps.rotateByDegrees(line, 90.0) as Geometry.LineString
        assertEquals(1.0, rotatedLine.vertices[0].x, 1e-9)
        assertEquals(-1.0, rotatedLine.vertices[0].y, 1e-9)
        assertEquals(1.0, rotatedLine.vertices[1].x, 1e-9)
        assertEquals(1.0, rotatedLine.vertices[1].y, 1e-9)

        val point = Geometry.Point(Coordinate(3.0, 4.0))
        assertEquals(point, MapEditorGeometryOps.rotateByDegrees(point, 45.0))
    }
}
