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
            is Geometry.Polygon -> {
                val coords = geometry.ring
                if (coords.isEmpty()) {
                    null
                } else {
                    val width = round3(coords.maxOf { it.x } - coords.minOf { it.x })
                    val length = round3(coords.maxOf { it.y } - coords.minOf { it.y })
                    val area = polygonAreaSquareMetres(coords)
                    if (width <= MIN_NON_ZERO && length <= MIN_NON_ZERO && area <= MIN_NON_ZERO) {
                        null
                    } else {
                        ComputedDimensions(
                            widthMetres = width.takeIf { it > MIN_NON_ZERO },
                            lengthMetres = length.takeIf { it > MIN_NON_ZERO },
                            areaSquareMetres = area.takeIf { it > MIN_NON_ZERO },
                        )
                    }
                }
            }
        }

    private fun round3(value: Double): Double = (value * ROUND_FACTOR).roundToLong() / ROUND_FACTOR
}
