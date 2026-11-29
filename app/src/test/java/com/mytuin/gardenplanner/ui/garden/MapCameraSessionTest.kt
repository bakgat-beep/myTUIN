package com.mytuin.gardenplanner.ui.garden

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MapCameraSessionTest {
    @AfterEach
    fun tearDown() {
        MapCameraSessionStore.clearAll()
    }

    @Test
    fun `computeMercatorFitZoom frames single bed closely instead of zooming far out`() {
        // 2m x 1m bed with 3m padding on each side => 8m x 7m viewport
        val bedViewport = MapViewport(minX = -3.0, minY = -3.0, maxX = 5.0, maxY = 4.0)
        val zoom =
            computeMercatorFitZoom(
                viewport = bedViewport,
                originLat = -43.5321,
                canvasWidthDp = 390f,
                canvasHeightDp = 640f,
            )
        assertTrue(zoom >= 20.0, "Expected close garden zoom >= 20.0, got $zoom")
        assertTrue(zoom <= 22.8, "Expected zoom clamped <= 22.8, got $zoom")
    }

    @Test
    fun `computeMercatorFitZoom zooms out for larger gardens while staying readable`() {
        val smallGarden = MapViewport(minX = 0.0, minY = 0.0, maxX = 8.0, maxY = 7.0)
        val largeGarden = MapViewport(minX = 0.0, minY = 0.0, maxX = 50.0, maxY = 50.0)
        val smallZoom = computeMercatorFitZoom(smallGarden, 52.3676, 390f, 640f)
        val largeZoom = computeMercatorFitZoom(largeGarden, 52.3676, 390f, 640f)
        assertTrue(smallZoom > largeZoom, "Smaller garden ($smallZoom) should zoom closer than larger garden ($largeZoom)")
        assertTrue(largeZoom >= 15.0)
    }

    @Test
    fun `computeMercatorFitZoom handles invalid viewport safely`() {
        val degenerate = MapViewport(minX = 0.0, minY = 0.0, maxX = 0.0, maxY = 0.0)
        val zoom = computeMercatorFitZoom(degenerate, 0.0, 390f, 640f)
        assertEquals(20.5, zoom)
    }

    @Test
    fun `session store persists maplibre and fallback zoom across calls for same garden`() {
        MapCameraSessionStore.updateMapLibre(
            key = MapCameraSessionStore.MAIN_GARDEN_KEY,
            gardenId = "garden_1",
            hasNonEmptyShapes = true,
            lat = -43.5321,
            lon = 172.6362,
            zoom = 21.4,
        )
        MapCameraSessionStore.updateFallback(
            key = MapCameraSessionStore.MAIN_GARDEN_KEY,
            gardenId = "garden_1",
            hasNonEmptyShapes = true,
            zoomFactor = 2.75f,
            panX = 1.5,
            panY = -0.8,
        )

        val restored = MapCameraSessionStore.get(MapCameraSessionStore.MAIN_GARDEN_KEY)
        assertNotNull(restored)
        assertEquals("garden_1", restored?.gardenId)
        assertEquals(21.4, restored?.mapLibreZoom)
        assertEquals(2.75f, restored?.fallbackZoomFactor)
        assertEquals(1.5, restored?.fallbackPanX)
        assertEquals(-0.8, restored?.fallbackPanY)

        // Switching to a different garden replaces stale camera state
        MapCameraSessionStore.updateFallback(
            key = MapCameraSessionStore.MAIN_GARDEN_KEY,
            gardenId = "garden_2",
            hasNonEmptyShapes = false,
            zoomFactor = 1f,
            panX = 0.0,
            panY = 0.0,
        )
        val switched = MapCameraSessionStore.get(MapCameraSessionStore.MAIN_GARDEN_KEY)
        assertEquals("garden_2", switched?.gardenId)
        assertNull(switched?.mapLibreZoom)
        assertEquals(1f, switched?.fallbackZoomFactor)
    }
}
