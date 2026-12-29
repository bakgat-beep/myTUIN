package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.model.garden.ComputedDimensions
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GeometryDimensionsCalculator
import com.mytuin.gardenplanner.domain.model.garden.GeometryValidator
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val MINIMUM_POLYGON_RING_SIZE = 4
private const val DEFAULT_POINT_HIT_RADIUS_METRES = 0.6
private const val DEFAULT_GRID_GAP_METRES = 0.6
private const val GRID_WRAP_COLUMNS = 3
private const val DEFAULT_TOLERANCE_M = 0.4
private const val MIN_BOX_SIZE_M = 0.4
private const val DEFAULT_CENTERED_W_M = 2.0
private const val DEFAULT_CENTERED_L_M = 1.0
private const val DEFAULT_AUTO_W_M = 1.5
private const val DEFAULT_AUTO_L_M = 2.0
private const val MAX_PLACEMENT_ATTEMPTS = 100
private const val NON_POINT_SPREAD_RADIUS_M = 0.25
private const val INSET_FRACTION = 0.16
private const val CELL_CENTER_OFFSET = 0.5
private const val NUDGE_STEPS = 4
private const val NUDGE_DENOMINATOR = 5.0
private const val MIN_POLYGON_VERTICES = 3
private const val MIN_CIRCLE_SEGMENTS = 8
private const val BOUNDARY_EPSILON = 1e-6

data class BoundingBox(
    val minX: Double,
    val minY: Double,
    val maxX: Double,
    val maxY: Double,
) {
    val width: Double get() = maxX - minX
    val height: Double get() = maxY - minY
}

/**
 * Pure geometry operations used by the map editor and placement engine.
 *
 * No MapLibre types. No Android. Testable in src/test.
 */
@Suppress("TooManyFunctions")
object MapEditorGeometryOps {
    fun translate(
        geometry: Geometry,
        delta: Coordinate,
    ): Geometry =
        when (geometry) {
            is Geometry.Point -> Geometry.Point(Coordinate(geometry.at.x + delta.x, geometry.at.y + delta.y))
            is Geometry.LineString ->
                Geometry.LineString(
                    geometry.vertices.map { Coordinate(it.x + delta.x, it.y + delta.y) },
                )
            is Geometry.Polygon ->
                Geometry.Polygon(
                    geometry.ring.map { Coordinate(it.x + delta.x, it.y + delta.y) },
                )
        }

    fun rotate(
        geometry: Geometry,
        pivot: Coordinate,
        angleRadians: Double,
    ): Geometry {
        if (!angleRadians.isFinite() || angleRadians == 0.0) return geometry
        val cosA = cos(angleRadians)
        val sinA = sin(angleRadians)

        fun rotatePoint(c: Coordinate): Coordinate {
            val dx = c.x - pivot.x
            val dy = c.y - pivot.y
            return Coordinate(
                x = pivot.x + dx * cosA - dy * sinA,
                y = pivot.y + dx * sinA + dy * cosA,
            )
        }
        return when (geometry) {
            is Geometry.Point -> geometry
            is Geometry.LineString -> Geometry.LineString(geometry.vertices.map(::rotatePoint))
            is Geometry.Polygon -> {
                val rotatedRing = geometry.ring.map(::rotatePoint).toMutableList()
                if (rotatedRing.isNotEmpty()) {
                    rotatedRing[rotatedRing.lastIndex] = rotatedRing[0]
                }
                Geometry.Polygon(rotatedRing)
            }
        }
    }

    fun rotateByDegrees(
        geometry: Geometry,
        degrees: Double,
    ): Geometry {
        val pivot = centroidOf(geometry) ?: return geometry
        return rotate(geometry, pivot, Math.toRadians(degrees))
    }

    fun replaceVertex(
        polygon: Geometry.Polygon?,
        index: Int,
        delta: Coordinate,
    ): Geometry.Polygon? {
        if (polygon == null || index !in polygon.ring.indices) return null
        val newRing = polygon.ring.toMutableList()
        val orig = newRing[index]
        newRing[index] = Coordinate(orig.x + delta.x, orig.y + delta.y)
        if (index == 0) {
            newRing[newRing.lastIndex] = newRing[0]
        } else if (index == polygon.ring.lastIndex) {
            newRing[0] = newRing[newRing.lastIndex]
        }
        return GeometryValidator.tryPolygon(newRing)
    }

    fun replaceLineStringVertex(
        line: Geometry.LineString?,
        index: Int,
        delta: Coordinate,
    ): Geometry.LineString? {
        if (line == null || index !in line.vertices.indices) return null
        val newVertices = line.vertices.toMutableList()
        val orig = newVertices[index]
        newVertices[index] = Coordinate(orig.x + delta.x, orig.y + delta.y)
        return GeometryValidator.tryLineString(newVertices)
    }

    /**
     * Removes vertices[index] from a LineString, preserving at least 2 vertices.
     * Returns null if out of range or would leave fewer than 2 vertices.
     */
    fun deleteLineStringVertex(
        line: Geometry.LineString,
        index: Int,
    ): Geometry.LineString? {
        if (index !in line.vertices.indices || line.vertices.size <= 2) return null
        val newVertices = line.vertices.toMutableList().apply { removeAt(index) }
        return GeometryValidator.tryLineString(newVertices)
    }

    /**
     * Inserts a midpoint vertex on the segment starting at vertices[segmentStartIndex].
     */
    fun insertLineStringVertexAtSegmentMidpoint(
        line: Geometry.LineString,
        segmentStartIndex: Int,
    ): Geometry.LineString? {
        if (segmentStartIndex < 0 || segmentStartIndex >= line.vertices.lastIndex) return null
        val a = line.vertices[segmentStartIndex]
        val b = line.vertices[segmentStartIndex + 1]
        val midpoint = Coordinate((a.x + b.x) / 2.0, (a.y + b.y) / 2.0)
        val newVertices = line.vertices.toMutableList().apply { add(segmentStartIndex + 1, midpoint) }
        return GeometryValidator.tryLineString(newVertices)
    }

    /**
     * Removes ring[index] from the polygon. Endpoints (index 0 and
     * ring.lastIndex) cannot be deleted directly because they carry
     * the shared closure coordinate; the user must reshape via drag
     * instead. Returns null if the deletion would leave an invalid
     * or degenerate polygon.
     */
    fun deleteVertex(
        polygon: Geometry.Polygon,
        index: Int,
    ): Geometry.Polygon? {
        if (index <= 0 || index >= polygon.ring.lastIndex) return null
        if (polygon.ring.size - 1 < MINIMUM_POLYGON_RING_SIZE) return null
        val newRing = polygon.ring.toMutableList().apply { removeAt(index) }
        return GeometryValidator.tryPolygon(newRing)
    }

    /**
     * Inserts a new vertex at the midpoint of the edge starting at
     * ring[edgeStartIndex]. Returns null if edgeStartIndex is out of
     * range for a closed ring or would create an invalid polygon.
     */
    fun insertVertexAtEdgeMidpoint(
        polygon: Geometry.Polygon,
        edgeStartIndex: Int,
    ): Geometry.Polygon? {
        if (edgeStartIndex < 0 || edgeStartIndex >= polygon.ring.lastIndex) return null
        val a = polygon.ring[edgeStartIndex]
        val b = polygon.ring[edgeStartIndex + 1]
        val midpoint = Coordinate((a.x + b.x) / 2.0, (a.y + b.y) / 2.0)
        val newRing = polygon.ring.toMutableList().apply { add(edgeStartIndex + 1, midpoint) }
        return GeometryValidator.tryPolygon(newRing)
    }

    fun centroidOf(geometry: Geometry): Coordinate? = GeometryDimensionsCalculator.centroidOf(geometry)

    fun boundingBoxOf(geometry: Geometry): BoundingBox? {
        val coords =
            when (geometry) {
                is Geometry.Point -> listOf(geometry.at)
                is Geometry.LineString -> geometry.vertices
                is Geometry.Polygon -> geometry.ring
            }
        if (coords.isEmpty()) return null
        return BoundingBox(
            minX = coords.minOf { it.x },
            minY = coords.minOf { it.y },
            maxX = coords.maxOf { it.x },
            maxY = coords.maxOf { it.y },
        )
    }

    fun polygonAreaSquareMetres(ring: List<Coordinate>): Double = GeometryDimensionsCalculator.polygonAreaSquareMetres(ring)

    fun dimensionsOf(geometry: Geometry): ComputedDimensions? = GeometryDimensionsCalculator.computeDimensions(geometry)

    fun containsPoint(
        geometry: Geometry,
        point: Coordinate,
        pointToleranceMetres: Double = DEFAULT_POINT_HIT_RADIUS_METRES,
    ): Boolean =
        when (geometry) {
            is Geometry.Point ->
                hypot(point.x - geometry.at.x, point.y - geometry.at.y) <= pointToleranceMetres
            is Geometry.LineString ->
                distanceToLineString(geometry.vertices, point) <= pointToleranceMetres
            is Geometry.Polygon -> containsPointInPolygon(geometry.ring, point)
        }

    fun distanceToGeometry(
        geometry: Geometry,
        point: Coordinate,
    ): Double =
        when (geometry) {
            is Geometry.Point -> hypot(point.x - geometry.at.x, point.y - geometry.at.y)
            is Geometry.LineString -> distanceToLineString(geometry.vertices, point)
            is Geometry.Polygon ->
                if (containsPointInPolygon(geometry.ring, point)) {
                    0.0
                } else {
                    distanceToLineString(geometry.ring, point)
                }
        }

    fun findSpacesAtPoint(
        point: Coordinate,
        shapes: List<MapShape>,
        toleranceMetres: Double = DEFAULT_TOLERANCE_M,
    ): List<MapShape> {
        val spaceShapes = shapes.filter { it.kind is MapShapeKind.GrowingSpace }
        val exactMatches = spaceShapes.filter { containsPoint(it.geometry, point) }
        if (exactMatches.isNotEmpty()) {
            return exactMatches.sortedBy { geometryAreaOrderKey(it.geometry) }
        }
        return spaceShapes
            .map { it to distanceToGeometry(it.geometry, point) }
            .filter { (_, distance) -> distance <= toleranceMetres }
            .sortedBy { (_, distance) -> distance }
            .map { (shape, _) -> shape }
    }

    fun findExactGrowingSpacesForPoint(
        point: Coordinate,
        spaces: List<GrowingSpace>,
        pointToleranceMetres: Double = DEFAULT_POINT_HIT_RADIUS_METRES,
    ): List<GrowingSpace> =
        spaces
            .mapNotNull { space -> space.geometry?.let { space to it } }
            .filter { (_, geometry) -> containsPoint(geometry, point, pointToleranceMetres) }
            .sortedBy { (_, geometry) -> geometryAreaOrderKey(geometry) }
            .map { (space, _) -> space }

    fun findGrowingSpacesForPoint(
        point: Coordinate,
        spaces: List<GrowingSpace>,
        toleranceMetres: Double = DEFAULT_TOLERANCE_M,
    ): List<GrowingSpace> {
        val withGeometry = spaces.mapNotNull { space -> space.geometry?.let { space to it } }
        val exactMatches = withGeometry.filter { (_, geometry) -> containsPoint(geometry, point) }
        if (exactMatches.isNotEmpty()) {
            return exactMatches
                .sortedBy { (_, geometry) -> geometryAreaOrderKey(geometry) }
                .map { (space, _) -> space }
        }
        return withGeometry
            .map { (space, geometry) -> space to distanceToGeometry(geometry, point) }
            .filter { (_, distance) -> distance <= toleranceMetres }
            .sortedBy { (_, distance) -> distance }
            .map { (space, _) -> space }
    }

    private fun geometryAreaOrderKey(geometry: Geometry): Double =
        when (geometry) {
            is Geometry.Polygon -> rawPolygonArea(geometry.ring)
            is Geometry.Point, is Geometry.LineString -> Double.MAX_VALUE
        }

    private fun rawPolygonArea(ring: List<Coordinate>): Double {
        var twiceArea = 0.0
        for (i in 0 until ring.lastIndex) {
            val a = ring[i]
            val b = ring[i + 1]
            twiceArea += (a.x * b.y) - (b.x * a.y)
        }
        return abs(twiceArea) / 2.0
    }

    fun rectangle(
        x1: Double,
        y1: Double,
        x2: Double,
        y2: Double,
    ): Geometry.Polygon {
        val minX = min(x1, x2)
        val maxX = max(x1, x2)
        val minY = min(y1, y2)
        val maxY = max(y1, y2)
        return Geometry.Polygon(
            listOf(
                Coordinate(minX, minY),
                Coordinate(maxX, minY),
                Coordinate(maxX, maxY),
                Coordinate(minX, maxY),
                Coordinate(minX, minY),
            ),
        )
    }

    fun centeredRectangle(
        centerX: Double,
        centerY: Double,
        width: Double = DEFAULT_CENTERED_W_M,
        length: Double = DEFAULT_CENTERED_L_M,
    ): Geometry.Polygon {
        val halfW = width.coerceAtLeast(MIN_BOX_SIZE_M) / 2.0
        val halfL = length.coerceAtLeast(MIN_BOX_SIZE_M) / 2.0
        return rectangle(centerX - halfW, centerY - halfL, centerX + halfW, centerY + halfL)
    }

    fun circlePolygon(
        centerX: Double,
        centerY: Double,
        diameterMetres: Double,
        segments: Int = 16,
    ): Geometry.Polygon {
        val safeSegments = segments.coerceAtLeast(MIN_CIRCLE_SEGMENTS)
        val radius = (diameterMetres.coerceAtLeast(MIN_BOX_SIZE_M)) / 2.0
        val ring =
            MutableList(safeSegments + 1) { i ->
                val angle = (2.0 * Math.PI * (i % safeSegments)) / safeSegments
                Coordinate(centerX + radius * cos(angle), centerY + radius * sin(angle))
            }
        ring[ring.lastIndex] = ring.first()
        return Geometry.Polygon(ring)
    }

    fun nextNonOverlappingRect(
        existing: List<Geometry>,
        width: Double = DEFAULT_AUTO_W_M,
        length: Double = DEFAULT_AUTO_L_M,
    ): Geometry.Polygon {
        val existingBoxes = existing.mapNotNull { boundingBoxOf(it) }
        val stepX = width + DEFAULT_GRID_GAP_METRES
        val stepY = length + DEFAULT_GRID_GAP_METRES
        var index = 0
        while (index < MAX_PLACEMENT_ATTEMPTS) {
            val col = index % GRID_WRAP_COLUMNS
            val row = index / GRID_WRAP_COLUMNS
            val x1 = col * stepX
            val y1 = row * stepY
            val candidate = BoundingBox(x1, y1, x1 + width, y1 + length)
            val overlaps =
                existingBoxes.any { box ->
                    candidate.minX < box.maxX &&
                        candidate.maxX > box.minX &&
                        candidate.minY < box.maxY &&
                        candidate.maxY > box.minY
                }
            if (!overlaps) {
                return rectangle(candidate.minX, candidate.minY, candidate.maxX, candidate.maxY)
            }
            index++
        }
        val fallbackY = (existingBoxes.maxOfOrNull { it.maxY } ?: 0.0) + DEFAULT_GRID_GAP_METRES
        return rectangle(0.0, fallbackY, width, fallbackY + length)
    }

    fun distributedPointInGeometry(
        geometry: Geometry,
        index: Int,
        totalCount: Int,
    ): Coordinate? {
        val centroid = centroidOf(geometry) ?: return null
        return when {
            totalCount <= 1 -> centroid
            geometry !is Geometry.Polygon -> {
                val angle = (2.0 * Math.PI * index) / totalCount
                Coordinate(
                    centroid.x + NON_POINT_SPREAD_RADIUS_M * cos(angle),
                    centroid.y + NON_POINT_SPREAD_RADIUS_M * sin(angle),
                )
            }
            else -> distributedPolygonPoint(geometry, centroid, index, totalCount)
        }
    }

    private fun distributedPolygonPoint(
        polygon: Geometry.Polygon,
        centroid: Coordinate,
        index: Int,
        totalCount: Int,
    ): Coordinate {
        val box = boundingBoxOf(polygon) ?: return centroid
        val cols = ceil(sqrt(totalCount.toDouble())).toInt().coerceAtLeast(1)
        val rows = ceil(totalCount.toDouble() / cols).toInt().coerceAtLeast(1)
        val col = index % cols
        val row = index / cols

        val insetX = box.width * INSET_FRACTION
        val insetY = box.height * INSET_FRACTION
        val usableMinX = box.minX + insetX
        val usableMaxX = box.maxX - insetX
        val usableMinY = box.minY + insetY
        val usableMaxY = box.maxY - insetY

        val fx = (col + CELL_CENTER_OFFSET) / cols
        val fy = (row + CELL_CENTER_OFFSET) / rows
        val candidate =
            Coordinate(
                x = usableMinX + fx * (usableMaxX - usableMinX),
                y = usableMinY + fy * (usableMaxY - usableMinY),
            )
        return if (containsPointInPolygon(polygon.ring, candidate)) {
            candidate
        } else {
            nudgeInsidePolygon(polygon.ring, candidate, centroid)
        }
    }

    private fun nudgeInsidePolygon(
        ring: List<Coordinate>,
        candidate: Coordinate,
        centroid: Coordinate,
    ): Coordinate {
        for (step in 1..NUDGE_STEPS) {
            val t = step / NUDGE_DENOMINATOR
            val nudged =
                Coordinate(
                    x = candidate.x + (centroid.x - candidate.x) * t,
                    y = candidate.y + (centroid.y - candidate.y) * t,
                )
            if (containsPointInPolygon(ring, nudged)) return nudged
        }
        return centroid
    }

    private fun containsPointInPolygon(
        ring: List<Coordinate>,
        point: Coordinate,
    ): Boolean {
        if (ring.size < MIN_POLYGON_VERTICES) return false
        val closedRing = if (ring.first() == ring.last()) ring else ring + ring.first()
        if (distanceToLineString(closedRing, point) <= BOUNDARY_EPSILON) return true
        var inside = false
        var j = ring.lastIndex
        for (i in ring.indices) {
            val xi = ring[i].x
            val yi = ring[i].y
            val xj = ring[j].x
            val yj = ring[j].y
            val intersects =
                ((yi > point.y) != (yj > point.y)) &&
                    (point.x < (xj - xi) * (point.y - yi) / (yj - yi) + xi)
            if (intersects) inside = !inside
            j = i
        }
        return inside
    }

    private fun distanceToLineString(
        vertices: List<Coordinate>,
        point: Coordinate,
    ): Double {
        if (vertices.isEmpty()) return Double.MAX_VALUE
        if (vertices.size == 1) return hypot(point.x - vertices[0].x, point.y - vertices[0].y)
        var minDist = Double.MAX_VALUE
        for (i in 0 until vertices.lastIndex) {
            val a = vertices[i]
            val b = vertices[i + 1]
            val dist = distanceToSegment(point.x, point.y, a.x, a.y, b.x, b.y)
            if (dist < minDist) minDist = dist
        }
        return minDist
    }

    private fun distanceToSegment(
        px: Double,
        py: Double,
        ax: Double,
        ay: Double,
        bx: Double,
        by: Double,
    ): Double {
        val dx = bx - ax
        val dy = by - ay
        val lenSq = dx * dx + dy * dy
        if (lenSq == 0.0) return hypot(px - ax, py - ay)
        val t = (((px - ax) * dx + (py - ay) * dy) / lenSq).coerceIn(0.0, 1.0)
        return hypot(px - (ax + t * dx), py - (ay + t * dy))
    }
}
