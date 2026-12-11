package com.mytuin.gardenplanner.domain.transfer

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class SimpleJsonTest {
    @Test
    fun `asIntOrNull returns null on out-of-range integers and parses exact bounds`() {
        val maxVal = SimpleJson.parse(Int.MAX_VALUE.toString())
        val minVal = SimpleJson.parse(Int.MIN_VALUE.toString())
        val aboveMax = SimpleJson.parse((Int.MAX_VALUE.toLong() + 1L).toString())
        val belowMin = SimpleJson.parse((Int.MIN_VALUE.toLong() - 1L).toString())

        assertEquals(Int.MAX_VALUE, maxVal.asIntOrNull())
        assertEquals(Int.MIN_VALUE, minVal.asIntOrNull())
        assertNull(aboveMax.asIntOrNull())
        assertNull(belowMin.asIntOrNull())
    }

    @Test
    fun `parse throws IllegalArgumentException when nesting exceeds MAX_DEPTH`() {
        val overLimit = SimpleJson.MAX_DEPTH + 1
        val deepArray = "[".repeat(overLimit) + "1" + "]".repeat(overLimit)
        val deepObject = "{\"a\":".repeat(overLimit) + "1" + "}".repeat(overLimit)

        assertThrows(IllegalArgumentException::class.java) {
            SimpleJson.parse(deepArray)
        }
        assertThrows(IllegalArgumentException::class.java) {
            SimpleJson.parse(deepObject)
        }

        val atLimit = "[".repeat(SimpleJson.MAX_DEPTH) + "1" + "]".repeat(SimpleJson.MAX_DEPTH)
        assertEquals(1, atLimit.count { it == '1' })
        SimpleJson.parse(atLimit)
    }

    @Test
    fun `parse and toJson reject non-finite and overflowing numbers`() {
        assertThrows(IllegalArgumentException::class.java) {
            SimpleJson.parse("1e400")
        }
        assertThrows(IllegalArgumentException::class.java) {
            SimpleJson.parse("-1e400")
        }
        assertThrows(IllegalArgumentException::class.java) {
            Double.NaN.toJson()
        }
        assertThrows(IllegalArgumentException::class.java) {
            Double.POSITIVE_INFINITY.toJson()
        }
    }
}
