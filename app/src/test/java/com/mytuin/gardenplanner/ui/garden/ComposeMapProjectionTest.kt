package com.mytuin.gardenplanner.ui.garden

import androidx.compose.ui.unit.IntSize
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import kotlin.math.abs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ComposeMapProjectionTest {
    @Test
    fun `zero canvas size returns non-ready projection safely`() {
        val projection =
            ComposeMapProjection.compute(
                canvasSize = IntSize.Zero,
                viewport = MapViewport(-5.0, -5.0, 5.0, 5.0),
                zoomFactor = 1f,
                panOffsetMetres = Coordinate(0.0, 0.0),
            )
        assertFalse(projection.isReady)
    }

    @Test
    fun `compute centers viewport and round-trips coordinates cleanly`() {
        val canvasSize = IntSize(width = 1000, height = 800)
        val viewport = MapViewport(minX = -4.0, minY = -2.0, maxX = 8.0, maxY = 6.0)
        val pan = Coordinate(x = 1.5, y = -0.5)
        val projection =
            ComposeMapProjection.compute(
                canvasSize = canvasSize,
                viewport = viewport,
                zoomFactor = 1.75f,
                panOffsetMetres = pan,
            )

        assertTrue(projection.isReady)
        val expectedCenter = Coordinate(viewport.centerX + pan.x, viewport.centerY + pan.y)
        val screenCenter = projection.toScreen(expectedCenter)
        assertEquals(canvasSize.width / 2f, screenCenter.x, 1e-3f)
        assertEquals(canvasSize.height / 2f, screenCenter.y, 1e-3f)

        val testPoints =
            listOf(
                Coordinate(0.0, 0.0),
                Coordinate(3.25, -4.75),
                Coordinate(-6.5, 5.125),
            )
        for (world in testPoints) {
            val screen = projection.toScreen(world)
            val roundTripped = projection.toWorld(screen)
            assertTrue(abs(roundTripped.x - world.x) < 1e-4)
            assertTrue(abs(roundTripped.y - world.y) < 1e-4)
        }
    }

    @Test
    fun `visibleBoundsMetres covers canvas bounds and zooms symmetrically`() {
        val canvasSize = IntSize(width = 800, height = 600)
        val viewport = MapViewport(minX = -10.0, minY = -10.0, maxX = 10.0, maxY = 10.0)
        val base =
            ComposeMapProjection.compute(
                canvasSize = canvasSize,
                viewport = viewport,
                zoomFactor = 1f,
                panOffsetMetres = Coordinate(0.0, 0.0),
            )
        val zoomed =
            ComposeMapProjection.compute(
                canvasSize = canvasSize,
                viewport = viewport,
                zoomFactor = 2f,
                panOffsetMetres = Coordinate(0.0, 0.0),
            )

        val baseBounds = base.visibleBoundsMetres()
        val zoomedBounds = zoomed.visibleBoundsMetres()

        assertTrue(baseBounds.minX < baseBounds.maxX)
        assertTrue(baseBounds.minY < baseBounds.maxY)
        assertEquals(baseBounds.width / 2.0, zoomedBounds.width, 1e-6)
        assertEquals(baseBounds.height / 2.0, zoomedBounds.height, 1e-6)
    }
}
