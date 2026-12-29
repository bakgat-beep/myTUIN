package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GeometryDimensionsCalculator
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure Kotlin helper for oriented bed plant distribution, live polygon
 * measurements, orthogonal edge snapping, and WGS84 coordinate readouts.
 */
object MapBedLayoutHelper {
    const val MAX_VISUAL_UNITS_PER_INSTANCE = 24
    private const val DEFAULT_INSET_FRACTION = 0.14
    private const val POINT_CLUSTER_BASE_RADIUS_M = 0.18
    private const val ORTHO_SNAP_DEFAULT_TOLERANCE_DEG = 10.0
    private const val HALF = 0.5
    private const val FULL_TURN = 2.0 * Math.PI
    private const val RIGHT_ANGLE_RAD = Math.PI / 2.0

    /**
     * Returns the angle (radians) of the longest edge of a polygon so
     * distributed plants align neatly along rotated raised beds.
     */
    fun dominantOrientationAngle(polygon: Geometry.Polygon): Double {
        val ring = polygon.ring
        if (ring.size < 3) return 0.0
        var bestLen = 0.0
        var bestAngle = 0.0
        for (i in 0 until ring.lastIndex) {
            val a = ring[i]
            val b = ring[i + 1]
            val dx = b.x - a.x
            val dy = b.y - a.y
            val len = hypot(dx, dy)
            if (len > bestLen) {
                bestLen = len
                bestAngle = atan2(dy, dx)
            }
        }
        return bestAngle
    }

    /**
     * Distributes up to [maxUnits] visual unit dots inside [geometry],
     * aligned with the polygon's dominant orientation.
     */
    fun distributeUnits(
        geometry: Geometry,
        quantity: Int,
        maxUnits: Int = MAX_VISUAL_UNITS_PER_INSTANCE,
        centerOverride: Coordinate? = null,
        clusterRadiusMetres: Double = POINT_CLUSTER_BASE_RADIUS_M,
    ): List<Coordinate> {
        if (quantity <= 1) return emptyList()
        val visualCount = quantity.coerceAtMost(maxUnits)
        val anchor = centerOverride ?: MapEditorGeometryOps.centroidOf(geometry) ?: return emptyList()
        if (geometry !is Geometry.Polygon) {
            return distributeAroundPoint(anchor, visualCount, clusterRadiusMetres)
        }
        return distributeInOrientedPolygon(geometry, visualCount, anchor)
    }

    private fun distributeAroundPoint(
        center: Coordinate,
        count: Int,
        baseRadius: Double,
    ): List<Coordinate> {
        if (count <= 0) return emptyList()
        val ringCapacity = 8
        return List(count) { idx ->
            val ringIndex = idx / ringCapacity
            val indexInRing = idx % ringCapacity
            val itemsInRing = min(ringCapacity, count - ringIndex * ringCapacity)
            val radius = baseRadius * (ringIndex + 1)
            val angle = FULL_TURN * indexInRing / itemsInRing.coerceAtLeast(1)
            Coordinate(center.x + radius * cos(angle), center.y + radius * sin(angle))
        }
    }

    private fun distributeInOrientedPolygon(
        polygon: Geometry.Polygon,
        count: Int,
        centroid: Coordinate,
    ): List<Coordinate> {
        val angle = dominantOrientationAngle(polygon)
        val cosA = cos(-angle)
        val sinA = sin(-angle)
        val cosB = cos(angle)
        val sinB = sin(angle)

        fun toLocal(c: Coordinate): Coordinate {
            val dx = c.x - centroid.x
            val dy = c.y - centroid.y
            return Coordinate(dx * cosA - dy * sinA, dx * sinA + dy * cosA)
        }

        fun toWorld(c: Coordinate): Coordinate =
            Coordinate(
                centroid.x + c.x * cosB - c.y * sinB,
                centroid.y + c.x * sinB + c.y * cosB,
            )

        val localRing = polygon.ring.map(::toLocal)
        val minX = localRing.minOf { it.x }
        val maxX = localRing.maxOf { it.x }
        val minY = localRing.minOf { it.y }
        val maxY = localRing.maxOf { it.y }
        val width = (maxX - minX).coerceAtLeast(0.05)
        val height = (maxY - minY).coerceAtLeast(0.05)
        val insetX = width * DEFAULT_INSET_FRACTION
        val insetY = height * DEFAULT_INSET_FRACTION
        val usableW = (width - insetX * 2.0).coerceAtLeast(0.02)
        val usableH = (height - insetY * 2.0).coerceAtLeast(0.02)

        val aspect = (usableW / usableH).coerceIn(0.25, 4.0)
        val cols = ceil(sqrt(count * aspect)).toInt().coerceAtLeast(1)
        val rows = ceil(count.toDouble() / cols).toInt().coerceAtLeast(1)

        val result = ArrayList<Coordinate>(count)
        for (i in 0 until count) {
            val col = i % cols
            val row = i / cols
            val fx = (col + HALF) / cols
            val fy = (row + HALF) / rows
            val localPt =
                Coordinate(
                    x = minX + insetX + fx * usableW,
                    y = minY + insetY + fy * usableH,
                )
            val worldPt = toWorld(localPt)
            val safePt =
                if (MapEditorGeometryOps.containsPoint(polygon, worldPt, pointToleranceMetres = 0.0)) {
                    worldPt
                } else {
                    nudgeTowardCentroid(polygon, worldPt, centroid)
                }
            result += safePt
        }
        return result
    }

    /**
     * Distributes a single instance slot inside an oriented polygon so multiple
     * distinct crops sit naturally along rotated raised beds.
     */
    fun orientedSlotPoint(
        geometry: Geometry,
        index: Int,
        totalCount: Int,
    ): Coordinate? {
        if (totalCount <= 1 || geometry !is Geometry.Polygon) {
            return MapEditorGeometryOps.distributedPointInGeometry(geometry, index, totalCount)
        }
        val centroid = MapEditorGeometryOps.centroidOf(geometry) ?: return null
        val slots = distributeInOrientedPolygon(geometry, totalCount, centroid)
        return slots.getOrNull(index.coerceIn(0, slots.lastIndex))
    }

    private fun nudgeTowardCentroid(
        polygon: Geometry.Polygon,
        candidate: Coordinate,
        centroid: Coordinate,
    ): Coordinate {
        for (step in 1..6) {
            val t = step / 6.0
            val p =
                Coordinate(
                    x = candidate.x + (centroid.x - candidate.x) * t,
                    y = candidate.y + (centroid.y - candidate.y) * t,
                )
            if (MapEditorGeometryOps.containsPoint(polygon, p, pointToleranceMetres = 0.0)) return p
        }
        return centroid
    }

    /**
     * Edge lengths in metres for an open draft polyline or closed polygon vertices.
     */
    fun draftEdgeLengths(
        vertices: List<Coordinate>,
        closeRing: Boolean = false,
    ): List<EdgeMeasurement> {
        if (vertices.size < 2) return emptyList()
        val edges = mutableListOf<EdgeMeasurement>()
        val segmentCount = if (closeRing && vertices.size >= 3) vertices.size else vertices.size - 1
        for (i in 0 until segmentCount) {
            val a = vertices[i]
            val b = vertices[(i + 1) % vertices.size]
            edges +=
                EdgeMeasurement(
                    start = a,
                    end = b,
                    midpoint = Coordinate((a.x + b.x) * HALF, (a.y + b.y) * HALF),
                    lengthMetres = hypot(b.x - a.x, b.y - a.y),
                )
        }
        return edges
    }

    /**
     * Shoelace polygon area in square metres for draft vertex lists (>= 3 corners).
     */
    fun draftAreaSquareMetres(vertices: List<Coordinate>): Double? {
        if (vertices.size < 3) return null
        val closed = vertices + vertices.first()
        val area = GeometryDimensionsCalculator.polygonAreaSquareMetres(closed)
        return area.takeIf { it.isFinite() && it > 0.0 }
    }

    /**
     * Snaps [candidate] to a 90° angle relative to the previous edge (from [prev] to [anchor])
     * when within [toleranceDeg] degrees, helping align rectangular beds on satellite imagery.
     */
    fun snapOrthogonal(
        prev: Coordinate?,
        anchor: Coordinate?,
        candidate: Coordinate,
        toleranceDeg: Double = ORTHO_SNAP_DEFAULT_TOLERANCE_DEG,
    ): Coordinate {
        if (prev == null || anchor == null) return candidate
        val refDx = anchor.x - prev.x
        val refDy = anchor.y - prev.y
        val refLen = hypot(refDx, refDy)
        val candDx = candidate.x - anchor.x
        val candDy = candidate.y - anchor.y
        val candLen = hypot(candDx, candDy)
        if (refLen < 0.05 || candLen < 0.05) return candidate

        val refAngle = atan2(refDy, refDx)
        val candAngle = atan2(candDy, candDx)
        val rel = normalizeAngle(candAngle - refAngle)
        val toleranceRad = Math.toRadians(toleranceDeg)

        val nearestMultiple = Math.round(rel / RIGHT_ANGLE_RAD) * RIGHT_ANGLE_RAD
        return if (abs(rel - nearestMultiple) <= toleranceRad) {
            val snappedAngle = refAngle + nearestMultiple
            Coordinate(
                x = anchor.x + candLen * cos(snappedAngle),
                y = anchor.y + candLen * sin(snappedAngle),
            )
        } else {
            candidate
        }
    }

    private fun normalizeAngle(angle: Double): Double {
        var a = angle % FULL_TURN
        if (a > Math.PI) a -= FULL_TURN
        if (a < -Math.PI) a += FULL_TURN
        return a
    }

    fun formatWgs84(
        origin: Wgs84,
        coordinate: Coordinate,
    ): String {
        val wgs = MetresToWgs84.toWgs84(origin, coordinate)
        return String.format(java.util.Locale.US, "%.6f, %.6f", wgs.latitude, wgs.longitude)
    }

    fun formatWgs84Point(point: Wgs84): String =
        String.format(java.util.Locale.US, "%.6f, %.6f", point.latitude, point.longitude)
}

data class EdgeMeasurement(
    val start: Coordinate,
    val end: Coordinate,
    val midpoint: Coordinate,
    val lengthMetres: Double,
)
