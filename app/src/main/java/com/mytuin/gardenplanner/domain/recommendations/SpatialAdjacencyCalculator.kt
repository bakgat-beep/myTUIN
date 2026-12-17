package com.mytuin.gardenplanner.domain.recommendations

import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GeometryDimensionsCalculator
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.Season
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Pure local-metre spatial proximity helpers for cross-bed adjacency,
 * companion/disease radius, and hemisphere/season-aware tall-crop shade estimation.
 */
internal object SpatialAdjacencyCalculator {
    private const val MIN_SHADE_BEARING_OFFSET_M = 0.2
    private const val MAX_LATERAL_FLOOR_M = 1.0
    private const val MAX_LATERAL_RATIO = 1.5
    private const val CM_PER_METRE = 100.0
    private const val SUMMER_SHADE_FACTOR = 0.65
    private const val EQUINOX_SHADE_FACTOR = 1.0
    private const val WINTER_SHADE_FACTOR = 1.75
    private const val DEFAULT_SHADE_FACTOR = 1.0
    private const val LATITUDE_BASELINE_DEG = 35.0
    private const val EQUATORIAL_BAND_DEG = 15.0
    private const val LATITUDE_SLOPE_PER_DEG = 0.015
    private const val MIN_LATITUDE_FACTOR = 0.7
    private const val MAX_LATITUDE_FACTOR = 1.45
    private const val EPSILON = 1e-9
    private const val MIN_POLYGON_VERTICES = 3

    fun centroid(geometry: Geometry): Coordinate = centroidOrNull(geometry) ?: Coordinate(0.0, 0.0)

    fun centroidOrNull(geometry: Geometry): Coordinate? = GeometryDimensionsCalculator.centroidOf(geometry)

    /**
     * Approximate horizontal shadow cast length in metres for a height difference in cm,
     * scaled by season and (when available) garden latitude.
     */
    fun shadeReachMetres(
        heightDiffCm: Double,
        season: Season? = null,
        latitudeDeg: Double? = null,
    ): Double {
        if (heightDiffCm <= 0.0) return 0.0
        val isNearEquator = latitudeDeg != null && latitudeDeg.isFinite() && abs(latitudeDeg) < EQUATORIAL_BAND_DEG
        val seasonFactor =
            if (isNearEquator) {
                EQUINOX_SHADE_FACTOR
            } else {
                when (season) {
                    Season.SUMMER -> SUMMER_SHADE_FACTOR
                    Season.WINTER -> WINTER_SHADE_FACTOR
                    Season.SPRING, Season.AUTUMN -> EQUINOX_SHADE_FACTOR
                    else -> DEFAULT_SHADE_FACTOR
                }
            }
        val latFactor =
            if (latitudeDeg != null && latitudeDeg.isFinite()) {
                (1.0 + (abs(latitudeDeg) - LATITUDE_BASELINE_DEG) * LATITUDE_SLOPE_PER_DEG)
                    .coerceIn(MIN_LATITUDE_FACTOR, MAX_LATITUDE_FACTOR)
            } else {
                1.0
            }
        return (heightDiffCm / CM_PER_METRE) * seasonFactor * latFactor
    }

    fun minDistanceMetres(
        a: Geometry,
        b: Geometry,
    ): Double {
        val segsA = segmentsOf(a)
        val segsB = segmentsOf(b)
        if (segsA.isEmpty() || segsB.isEmpty()) return Double.MAX_VALUE
        if (polygonsOverlap(a, b)) return 0.0

        var best = Double.MAX_VALUE
        for ((a1, a2) in segsA) {
            for ((b1, b2) in segsB) {
                val dist = segmentToSegmentDistance(a1, a2, b1, b2)
                if (dist == 0.0) return 0.0
                best = min(best, dist)
            }
        }
        return best
    }

    /**
     * Checks whether [neighbor] sits on the sun-facing side of [target]
     * using local map coordinates (y increases northwards).
     * Uses horizontal extent overlap so long parallel beds offset laterally
     * still register direct shading.
     */
    fun isOnSunSide(
        target: Geometry,
        neighbor: Geometry,
        hemisphere: Hemisphere,
    ): Boolean {
        val targetCenter = centroidOrNull(target)
        val neighborCenter = centroidOrNull(neighbor)
        val targetVerts = verticesOf(target)
        val neighborVerts = verticesOf(neighbor)
        if (targetCenter == null || neighborCenter == null) return false
        if (targetVerts.isEmpty() || neighborVerts.isEmpty()) return false
        val dy = neighborCenter.y - targetCenter.y
        return hasAcceptableLateralOverlap(targetVerts, neighborVerts, dy) &&
            matchesSunBearing(targetVerts, neighborVerts, dy, hemisphere)
    }

    private fun hasAcceptableLateralOverlap(
        targetVerts: List<Coordinate>,
        neighborVerts: List<Coordinate>,
        dy: Double,
    ): Boolean {
        val tMinX = targetVerts.minOf { it.x }
        val tMaxX = targetVerts.maxOf { it.x }
        val nMinX = neighborVerts.minOf { it.x }
        val nMaxX = neighborVerts.maxOf { it.x }
        val lateralGap = max(0.0, max(tMinX - nMaxX, nMinX - tMaxX))
        val maxAllowedLateral = max(MAX_LATERAL_FLOOR_M, abs(dy) * MAX_LATERAL_RATIO)
        return lateralGap <= maxAllowedLateral
    }

    private fun matchesSunBearing(
        targetVerts: List<Coordinate>,
        neighborVerts: List<Coordinate>,
        dy: Double,
        hemisphere: Hemisphere,
    ): Boolean {
        val isNorth =
            dy >= MIN_SHADE_BEARING_OFFSET_M ||
                (dy >= 0.0 && neighborVerts.maxOf { it.y } >= targetVerts.maxOf { it.y } + MIN_SHADE_BEARING_OFFSET_M)
        val isSouth =
            dy <= -MIN_SHADE_BEARING_OFFSET_M ||
                (dy <= 0.0 && neighborVerts.minOf { it.y } <= targetVerts.minOf { it.y } - MIN_SHADE_BEARING_OFFSET_M)
        return when (hemisphere) {
            Hemisphere.SOUTHERN -> isNorth
            Hemisphere.NORTHERN -> isSouth
            Hemisphere.EQUATORIAL -> isNorth || isSouth
            else -> false
        }
    }

    private fun polygonsOverlap(
        a: Geometry,
        b: Geometry,
    ): Boolean {
        if (a is Geometry.Polygon && verticesOf(b).any { pointInPolygon(it, a.ring) }) return true
        if (b is Geometry.Polygon && verticesOf(a).any { pointInPolygon(it, b.ring) }) return true
        return false
    }

    private fun pointInPolygon(
        point: Coordinate,
        ring: List<Coordinate>,
    ): Boolean {
        if (ring.size < MIN_POLYGON_VERTICES) return false
        val closed = if (ring.first() == ring.last()) ring else ring + ring.first()
        var inside = false
        for (i in 0 until closed.lastIndex) {
            val a = closed[i]
            val b = closed[i + 1]
            val crossesY = (a.y > point.y) != (b.y > point.y)
            if (crossesY) {
                val intersectX = ((b.x - a.x) * (point.y - a.y)) / (b.y - a.y) + a.x
                if (point.x < intersectX) inside = !inside
            }
        }
        return inside
    }

    private fun verticesOf(geometry: Geometry): List<Coordinate> =
        when (geometry) {
            is Geometry.Point -> listOf(geometry.at)
            is Geometry.LineString -> geometry.vertices
            is Geometry.Polygon -> geometry.ring
        }

    private fun segmentsOf(geometry: Geometry): List<Pair<Coordinate, Coordinate>> =
        when (geometry) {
            is Geometry.Point -> listOf(geometry.at to geometry.at)
            is Geometry.LineString ->
                if (geometry.vertices.size == 1) {
                    listOf(geometry.vertices[0] to geometry.vertices[0])
                } else {
                    geometry.vertices.zipWithNext()
                }
            is Geometry.Polygon -> {
                val ring = geometry.ring
                if (ring.isEmpty()) {
                    emptyList()
                } else {
                    val closed = if (ring.size > 1 && ring.first() == ring.last()) ring else ring + ring.first()
                    closed.zipWithNext()
                }
            }
        }

    private fun segmentToSegmentDistance(
        a1: Coordinate,
        a2: Coordinate,
        b1: Coordinate,
        b2: Coordinate,
    ): Double {
        if (segmentsIntersect(a1, a2, b1, b2)) return 0.0
        val d1 = pointToSegmentDistance(a1, b1, b2)
        val d2 = pointToSegmentDistance(a2, b1, b2)
        val d3 = pointToSegmentDistance(b1, a1, a2)
        val d4 = pointToSegmentDistance(b2, a1, a2)
        return min(min(d1, d2), min(d3, d4))
    }

    private fun pointToSegmentDistance(
        p: Coordinate,
        a: Coordinate,
        b: Coordinate,
    ): Double {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val lenSq = dx * dx + dy * dy
        if (lenSq <= EPSILON) return hypot(p.x - a.x, p.y - a.y)
        val t = (((p.x - a.x) * dx) + ((p.y - a.y) * dy)) / lenSq
        val clamped = t.coerceIn(0.0, 1.0)
        return hypot(p.x - (a.x + clamped * dx), p.y - (a.y + clamped * dy))
    }

    private fun segmentsIntersect(
        a1: Coordinate,
        a2: Coordinate,
        b1: Coordinate,
        b2: Coordinate,
    ): Boolean {
        val o1 = orientation(a1, a2, b1)
        val o2 = orientation(a1, a2, b2)
        val o3 = orientation(b1, b2, a1)
        val o4 = orientation(b1, b2, a2)
        return when {
            o1 != o2 && o3 != o4 -> true
            o1 == 0 && onSegment(a1, b1, a2) -> true
            o2 == 0 && onSegment(a1, b2, a2) -> true
            o3 == 0 && onSegment(b1, a1, b2) -> true
            o4 == 0 && onSegment(b1, a2, b2) -> true
            else -> false
        }
    }

    private fun orientation(
        p: Coordinate,
        q: Coordinate,
        r: Coordinate,
    ): Int {
        val value = (q.y - p.y) * (r.x - q.x) - (q.x - p.x) * (r.y - q.y)
        return when {
            abs(value) <= EPSILON -> 0
            value > 0.0 -> 1
            else -> -1
        }
    }

    private fun onSegment(
        p: Coordinate,
        q: Coordinate,
        r: Coordinate,
    ): Boolean =
        q.x <= max(p.x, r.x) + EPSILON &&
            q.x >= min(p.x, r.x) - EPSILON &&
            q.y <= max(p.y, r.y) + EPSILON &&
            q.y >= min(p.y, r.y) - EPSILON
}
