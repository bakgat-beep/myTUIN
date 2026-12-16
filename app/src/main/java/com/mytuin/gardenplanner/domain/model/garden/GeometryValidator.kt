package com.mytuin.gardenplanner.domain.model.garden

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private const val MIN_LINESTRING_VERTICES = 2
private const val MINIMUM_POLYGON_RING_SIZE = 4
private const val MIN_DISTINCT_POLYGON_VERTICES = 3
private const val ZERO_AREA_RATIO_THRESHOLD = 1e-12
private const val COLLINEAR_EPSILON_SQ = 1e-20
private const val SEGMENT_BOUND_EPSILON = 1e-12

/**
 * Centralised geometry and coordinate validation in local metre coordinates.
 *
 * Enforces structural, numeric finiteness, area, and simple-polygon
 * invariants across domain construction, editing, and persistence.
 */
object GeometryValidator {
    fun validateCoordinate(coordinate: Coordinate) {
        require(coordinate.x.isFinite()) { "Coordinate x must be finite; got ${coordinate.x}" }
        require(coordinate.y.isFinite()) { "Coordinate y must be finite; got ${coordinate.y}" }
    }

    fun validateLineString(vertices: List<Coordinate>) {
        require(vertices.size >= MIN_LINESTRING_VERTICES) {
            "LineString requires at least $MIN_LINESTRING_VERTICES vertices; got ${vertices.size}"
        }
        vertices.forEach(::validateCoordinate)
    }

    fun validatePolygonRing(ring: List<Coordinate>) {
        require(ring.size >= MINIMUM_POLYGON_RING_SIZE) {
            "Polygon ring requires at least $MINIMUM_POLYGON_RING_SIZE coordinates (closed); got ${ring.size}"
        }
        ring.forEach(::validateCoordinate)
        require(ring.first() == ring.last()) {
            "Polygon ring must be closed: first coordinate must equal last"
        }
        require(!hasAdjacentDuplicates(ring)) {
            "Polygon ring must not contain repeated adjacent vertices"
        }
        val distinctCount = ring.dropLast(1).distinct().size
        require(distinctCount >= MIN_DISTINCT_POLYGON_VERTICES) {
            "Polygon ring requires at least $MIN_DISTINCT_POLYGON_VERTICES distinct vertices; got $distinctCount"
        }
        require(hasNonZeroArea(ring)) {
            "Polygon ring must enclose a non-zero area"
        }
        require(!hasSelfIntersection(ring)) {
            "Polygon ring must not self-intersect"
        }
    }

    fun isValidPolygonRing(ring: List<Coordinate>): Boolean = runCatching { validatePolygonRing(ring) }.isSuccess

    fun tryPolygon(ring: List<Coordinate>): Geometry.Polygon? = runCatching { Geometry.Polygon(ring) }.getOrNull()

    fun tryLineString(vertices: List<Coordinate>): Geometry.LineString? = runCatching { Geometry.LineString(vertices) }.getOrNull()

    private fun hasAdjacentDuplicates(ring: List<Coordinate>): Boolean = (0 until ring.lastIndex).any { i -> ring[i] == ring[i + 1] }

    private fun hasNonZeroArea(ring: List<Coordinate>): Boolean {
        var twiceArea = 0.0
        var totalEdgeLenSq = 0.0
        for (i in 0 until ring.lastIndex) {
            val a = ring[i]
            val b = ring[i + 1]
            twiceArea += (a.x * b.y) - (b.x * a.y)
            val dx = b.x - a.x
            val dy = b.y - a.y
            totalEdgeLenSq += dx * dx + dy * dy
        }
        return totalEdgeLenSq > 0.0 && abs(twiceArea) > ZERO_AREA_RATIO_THRESHOLD * totalEdgeLenSq
    }

    private fun hasSelfIntersection(ring: List<Coordinate>): Boolean {
        val edgeCount = ring.size - 1
        for (i in 0 until edgeCount) {
            for (j in (i + 1) until edgeCount) {
                val adjacent = (j == i + 1) || (i == 0 && j == edgeCount - 1)
                val intersects =
                    if (adjacent) {
                        adjacentEdgesOverlap(ring, i, j, edgeCount)
                    } else {
                        segmentsIntersect(ring[i], ring[i + 1], ring[j], ring[j + 1])
                    }
                if (intersects) return true
            }
        }
        return false
    }

    private fun adjacentEdgesOverlap(
        ring: List<Coordinate>,
        i: Int,
        j: Int,
        edgeCount: Int,
    ): Boolean {
        val shared = if (j == i + 1) ring[j] else ring[0]
        val otherI = if (j == i + 1) ring[i] else ring[1]
        val otherJ = if (j == i + 1) ring[j + 1] else ring[edgeCount - 1]
        val ux = otherI.x - shared.x
        val uy = otherI.y - shared.y
        val vx = otherJ.x - shared.x
        val vy = otherJ.y - shared.y
        val lenProd = (ux * ux + uy * uy) * (vx * vx + vy * vy)
        if (lenProd <= 0.0) return true
        val cross = ux * vy - uy * vx
        val dot = ux * vx + uy * vy
        return (cross * cross <= COLLINEAR_EPSILON_SQ * lenProd) && dot > 0.0
    }

    private data class SegmentOrientations(
        val ab1: Int,
        val ab2: Int,
        val ba1: Int,
        val ba2: Int,
    ) {
        fun allNonZero(): Boolean = ab1 != 0 && ab2 != 0 && ba1 != 0 && ba2 != 0

        fun strictlyStraddle(): Boolean = ab1 != ab2 && ba1 != ba2
    }

    private fun segmentsIntersect(
        a1: Coordinate,
        a2: Coordinate,
        b1: Coordinate,
        b2: Coordinate,
    ): Boolean {
        if (!boundingBoxesOverlap(a1, a2, b1, b2)) return false
        val o =
            SegmentOrientations(
                ab1 = orientation(a1, a2, b1),
                ab2 = orientation(a1, a2, b2),
                ba1 = orientation(b1, b2, a1),
                ba2 = orientation(b1, b2, a2),
            )
        return if (o.allNonZero()) o.strictlyStraddle() else hasCollinearPointOnSegment(a1, a2, b1, b2, o)
    }

    private fun boundingBoxesOverlap(
        a1: Coordinate,
        a2: Coordinate,
        b1: Coordinate,
        b2: Coordinate,
    ): Boolean {
        val xOverlap = max(a1.x, a2.x) >= min(b1.x, b2.x) && max(b1.x, b2.x) >= min(a1.x, a2.x)
        val yOverlap = max(a1.y, a2.y) >= min(b1.y, b2.y) && max(b1.y, b2.y) >= min(a1.y, a2.y)
        return xOverlap && yOverlap
    }

    private fun hasCollinearPointOnSegment(
        a1: Coordinate,
        a2: Coordinate,
        b1: Coordinate,
        b2: Coordinate,
        o: SegmentOrientations,
    ): Boolean =
        (o.ab1 == 0 && onSegment(a1, a2, b1)) ||
            (o.ab2 == 0 && onSegment(a1, a2, b2)) ||
            (o.ba1 == 0 && onSegment(b1, b2, a1)) ||
            (o.ba2 == 0 && onSegment(b1, b2, a2))

    private fun orientation(
        p: Coordinate,
        q: Coordinate,
        r: Coordinate,
    ): Int {
        val dx = q.x - p.x
        val dy = q.y - p.y
        val rx = r.x - p.x
        val ry = r.y - p.y
        val cross = dx * ry - dy * rx
        val lenSq = (dx * dx + dy * dy) * (rx * rx + ry * ry)
        return when {
            lenSq == 0.0 || cross * cross <= COLLINEAR_EPSILON_SQ * lenSq -> 0
            cross > 0.0 -> 1
            else -> -1
        }
    }

    private fun onSegment(
        p: Coordinate,
        q: Coordinate,
        r: Coordinate,
    ): Boolean {
        val eps = SEGMENT_BOUND_EPSILON * max(abs(q.x - p.x), abs(q.y - p.y))
        return r.x >= min(p.x, q.x) - eps &&
            r.x <= max(p.x, q.x) + eps &&
            r.y >= min(p.y, q.y) - eps &&
            r.y <= max(p.y, q.y) + eps
    }
}
