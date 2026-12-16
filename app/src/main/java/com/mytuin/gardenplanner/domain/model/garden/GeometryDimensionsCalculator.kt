package com.mytuin.gardenplanner.domain.model.garden

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToLong

data class ComputedDimensions(
    val widthMetres: Double?,
    val lengthMetres: Double?,
    val areaSquareMetres: Double?,
)

/**
 * Pure geometry dimension calculations in local metre coordinates.
 */
object GeometryDimensionsCalculator {
    private const val MIN_POLYGON_VERTICES = 3
    private const val ROUND_FACTOR = 1000.0
    private const val MIN_NON_ZERO = 1e-6
    private const val CENTROID_AREA_EPSILON = 1e-9
    private const val CENTROID_DIVISOR = 3.0
    private const val CIRCULARITY_TOLERANCE_FRACTION = 0.1
    private const val MIN_CIRCLE_VERTICES = 8
    private const val AXIS_ALIGNED_EPSILON = 1e-3

    fun polygonAreaSquareMetres(ring: List<Coordinate>): Double {
        if (ring.size < MIN_POLYGON_VERTICES) return 0.0
        val vertices =
            if (ring.size > 1 && ring.first() == ring.last()) {
                ring
            } else {
                ring + ring.first()
            }
        if (vertices.size < MIN_POLYGON_VERTICES + 1) return 0.0
        var twiceArea = 0.0
        for (i in 0 until vertices.lastIndex) {
            val a = vertices[i]
            val b = vertices[i + 1]
            twiceArea += (a.x * b.y) - (b.x * a.y)
        }
        return round3(abs(twiceArea) / 2.0)
    }

    fun polylineLengthMetres(vertices: List<Coordinate>): Double {
        if (vertices.size < 2) return 0.0
        var total = 0.0
        for (i in 0 until vertices.lastIndex) {
            val a = vertices[i]
            val b = vertices[i + 1]
            total += hypot(b.x - a.x, b.y - a.y)
        }
        return round3(total)
    }

    fun computeDimensions(geometry: Geometry): ComputedDimensions? =
        when (geometry) {
            is Geometry.Point -> null
            is Geometry.LineString -> {
                val len = polylineLengthMetres(geometry.vertices)
                if (len <= MIN_NON_ZERO) {
                    null
                } else {
                    ComputedDimensions(widthMetres = null, lengthMetres = len, areaSquareMetres = null)
                }
            }
            is Geometry.Polygon -> computePolygonDimensions(geometry.ring)
        }

    fun isApproximatelyCircular(
        ring: List<Coordinate>,
        toleranceFraction: Double = CIRCULARITY_TOLERANCE_FRACTION,
    ): Boolean {
        val uniqueVerts =
            if (ring.size > 1 && ring.first() == ring.last()) ring.dropLast(1) else ring
        if (uniqueVerts.size < MIN_CIRCLE_VERTICES) return false
        val centroid = polygonCentroid(ring) ?: return false
        val radii = uniqueVerts.map { hypot(it.x - centroid.x, it.y - centroid.y) }
        val avgRadius = radii.average()
        if (!avgRadius.isFinite() || avgRadius <= MIN_NON_ZERO) return false
        return radii.all { abs(it - avgRadius) / avgRadius <= toleranceFraction }
    }

    fun approximateDiameterMetres(ring: List<Coordinate>): Double? {
        if (!isApproximatelyCircular(ring)) return null
        val uniqueVerts =
            if (ring.size > 1 && ring.first() == ring.last()) ring.dropLast(1) else ring
        val centroid = polygonCentroid(ring) ?: return null
        val avgRadius = uniqueVerts.map { hypot(it.x - centroid.x, it.y - centroid.y) }.average()
        return round3(avgRadius * 2.0).takeIf { it > MIN_NON_ZERO }
    }

    private fun computePolygonDimensions(ring: List<Coordinate>): ComputedDimensions? {
        if (ring.isEmpty()) return null
        val area = polygonAreaSquareMetres(ring)
        val aabbWidth = round3(ring.maxOf { it.x } - ring.minOf { it.x })
        val aabbLength = round3(ring.maxOf { it.y } - ring.minOf { it.y })
        if (aabbWidth <= MIN_NON_ZERO && aabbLength <= MIN_NON_ZERO && area <= MIN_NON_ZERO) {
            return null
        }
        val (width, length) =
            if (isAxisAlignedPolygon(ring)) {
                aabbWidth to aabbLength
            } else {
                minimumOrientedBoundingBox(ring) ?: (aabbWidth to aabbLength)
            }
        return ComputedDimensions(
            widthMetres = width.takeIf { it > MIN_NON_ZERO },
            lengthMetres = length.takeIf { it > MIN_NON_ZERO },
            areaSquareMetres = area.takeIf { it > MIN_NON_ZERO },
        )
    }

    private fun isAxisAlignedPolygon(ring: List<Coordinate>): Boolean {
        val closed = if (ring.size > 1 && ring.first() == ring.last()) ring else ring + ring.first()
        var hasEdge = false
        for (i in 0 until closed.lastIndex) {
            val dx = abs(closed[i + 1].x - closed[i].x)
            val dy = abs(closed[i + 1].y - closed[i].y)
            val edgeLen = hypot(dx, dy)
            if (edgeLen <= MIN_NON_ZERO) continue
            hasEdge = true
            val minComponent = if (dx < dy) dx else dy
            if (minComponent / edgeLen > AXIS_ALIGNED_EPSILON) return false
        }
        return hasEdge
    }

    private fun minimumOrientedBoundingBox(ring: List<Coordinate>): Pair<Double, Double>? {
        val unique = if (ring.size > 1 && ring.first() == ring.last()) ring.dropLast(1) else ring
        if (unique.size < MIN_POLYGON_VERTICES) return null
        var bestArea = Double.MAX_VALUE
        var bestWidth = 0.0
        var bestLength = 0.0
        for (i in unique.indices) {
            val a = unique[i]
            val b = unique[(i + 1) % unique.size]
            val dx = b.x - a.x
            val dy = b.y - a.y
            val len = hypot(dx, dy)
            if (len <= MIN_NON_ZERO) continue
            val (spanU, spanV) = projectSpans(unique, dx / len, dy / len)
            val boxArea = spanU * spanV
            if (boxArea < bestArea) {
                bestArea = boxArea
                if (abs(dx) >= abs(dy)) {
                    bestWidth = spanU
                    bestLength = spanV
                } else {
                    bestWidth = spanV
                    bestLength = spanU
                }
            }
        }
        return if (bestArea < Double.MAX_VALUE) round3(bestWidth) to round3(bestLength) else null
    }

    private fun projectSpans(
        unique: List<Coordinate>,
        ux: Double,
        uy: Double,
    ): Pair<Double, Double> {
        val vx = -uy
        val vy = ux
        var minU = Double.MAX_VALUE
        var maxU = -Double.MAX_VALUE
        var minV = Double.MAX_VALUE
        var maxV = -Double.MAX_VALUE
        for (p in unique) {
            val projU = p.x * ux + p.y * uy
            val projV = p.x * vx + p.y * vy
            if (projU < minU) minU = projU
            if (projU > maxU) maxU = projU
            if (projV < minV) minV = projV
            if (projV > maxV) maxV = projV
        }
        return (maxU - minU) to (maxV - minV)
    }

    fun centroidOf(geometry: Geometry): Coordinate? =
        when (geometry) {
            is Geometry.Point ->
                geometry.at.takeIf { it.x.isFinite() && it.y.isFinite() }
            is Geometry.LineString -> {
                val verts = geometry.vertices
                if (verts.isEmpty() || verts.any { !it.x.isFinite() || !it.y.isFinite() }) {
                    null
                } else {
                    Coordinate(verts.map { it.x }.average(), verts.map { it.y }.average())
                }
            }
            is Geometry.Polygon -> polygonCentroid(geometry.ring)
        }

    private fun polygonCentroid(ring: List<Coordinate>): Coordinate? {
        if (ring.isEmpty()) return null
        val uniqueVerts =
            if (ring.size > 1 && ring.first() == ring.last()) ring.dropLast(1) else ring
        if (uniqueVerts.isEmpty() || uniqueVerts.any { !it.x.isFinite() || !it.y.isFinite() }) {
            return null
        }
        if (uniqueVerts.size >= MIN_POLYGON_VERTICES) {
            shoelaceCentroid(uniqueVerts)?.let { return it }
        }
        val avgX = uniqueVerts.map { it.x }.average()
        val avgY = uniqueVerts.map { it.y }.average()
        return if (avgX.isFinite() && avgY.isFinite()) Coordinate(avgX, avgY) else null
    }

    private fun shoelaceCentroid(uniqueVerts: List<Coordinate>): Coordinate? {
        val origin = uniqueVerts.first()
        var signedTwiceArea = 0.0
        var cxAcc = 0.0
        var cyAcc = 0.0
        val count = uniqueVerts.size
        for (i in 0 until count) {
            val a = uniqueVerts[i]
            val b = uniqueVerts[(i + 1) % count]
            val ax = a.x - origin.x
            val ay = a.y - origin.y
            val bx = b.x - origin.x
            val by = b.y - origin.y
            val cross = (ax * by) - (bx * ay)
            signedTwiceArea += cross
            cxAcc += (ax + bx) * cross
            cyAcc += (ay + by) * cross
        }
        if (!signedTwiceArea.isFinite() || abs(signedTwiceArea) <= CENTROID_AREA_EPSILON) return null
        val factor = 1.0 / (CENTROID_DIVISOR * signedTwiceArea)
        val cx = origin.x + (cxAcc * factor)
        val cy = origin.y + (cyAcc * factor)
        return if (cx.isFinite() && cy.isFinite()) Coordinate(cx, cy) else null
    }

    private fun round3(value: Double): Double = (value * ROUND_FACTOR).roundToLong() / ROUND_FACTOR
}
