package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.display.MapBasemap
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MapBasemapConfigTest {
    @Test
    fun `MapBasemap fromId resolves known ids and falls back to DEFAULT for unknown`() {
        assertEquals(MapBasemap.NONE, MapBasemap.fromId("none"))
        assertEquals(MapBasemap.SATELLITE, MapBasemap.fromId("satellite"))
        assertEquals(MapBasemap.STREET, MapBasemap.fromId("street"))
        assertEquals(MapBasemap.DEFAULT, MapBasemap.fromId(null))
        assertEquals(MapBasemap.DEFAULT, MapBasemap.fromId("unknown"))
    }

    @Test
    fun `tile URLs use correct axis order for satellite and street`() {
        assertNull(MapBasemapConfig.tileUrlFor(MapBasemap.NONE))
        val satUrl = MapBasemapConfig.tileUrlFor(MapBasemap.SATELLITE)
        assertNotNull(satUrl)
        assertTrue(satUrl!!.contains("{z}/{y}/{x}"))

        val streetUrl = MapBasemapConfig.tileUrlFor(MapBasemap.STREET)
        assertNotNull(streetUrl)
        assertTrue(streetUrl!!.contains("{z}/{x}/{y}.png"))
    }

    @Test
    fun `attribution is provided only for remote basemaps`() {
        assertNull(MapBasemapConfig.attributionFor(MapBasemap.NONE))
        assertTrue(MapBasemapConfig.attributionFor(MapBasemap.SATELLITE)!!.contains("Esri"))
        assertTrue(MapBasemapConfig.attributionFor(MapBasemap.STREET)!!.contains("OpenStreetMap"))
    }

    @Test
    fun `effectiveBasemap falls back to NONE when coordinates are missing`() {
        assertEquals(MapBasemap.NONE, MapBasemapConfig.effectiveBasemap(MapBasemap.SATELLITE, false))
        assertEquals(MapBasemap.NONE, MapBasemapConfig.effectiveBasemap(MapBasemap.STREET, false))
        assertEquals(MapBasemap.SATELLITE, MapBasemapConfig.effectiveBasemap(MapBasemap.SATELLITE, true))
        assertEquals(MapBasemap.STREET, MapBasemapConfig.effectiveBasemap(MapBasemap.STREET, true))
        assertEquals(MapBasemap.NONE, MapBasemapConfig.effectiveBasemap(MapBasemap.NONE, true))
    }

    @Test
    fun `regionKeyFor distinguishes garden and basemap`() {
        val satKey = MapBasemapConfig.regionKeyFor("g1", MapBasemap.SATELLITE)
        val streetKey = MapBasemapConfig.regionKeyFor("g1", MapBasemap.STREET)
        val otherGardenKey = MapBasemapConfig.regionKeyFor("g2", MapBasemap.SATELLITE)
        assertTrue(satKey != streetKey)
        assertTrue(satKey != otherGardenKey)
        assertTrue(satKey.contains("g1") && satKey.contains("satellite"))
    }

    @Test
    fun `computeGardenCacheBounds surrounds origin and handles invalid radius`() {
        val origin = Wgs84(latitude = -33.9249, longitude = 18.4241)
        val bounds = MapBasemapConfig.computeGardenCacheBounds(origin, radiusMetres = 250.0)
        assertTrue(bounds.southLat < origin.latitude)
        assertTrue(bounds.northLat > origin.latitude)
        assertTrue(bounds.westLon < origin.longitude)
        assertTrue(bounds.eastLon > origin.longitude)

        val fallbackBounds = MapBasemapConfig.computeGardenCacheBounds(origin, radiusMetres = Double.NaN)
        assertEquals(bounds, fallbackBounds)
    }

    @Test
    fun `computeGardenCacheBounds clamps extreme coordinates`() {
        val polar = Wgs84(latitude = 84.9999, longitude = 179.9999)
        val bounds = MapBasemapConfig.computeGardenCacheBounds(polar, radiusMetres = 5000.0)
        assertTrue(bounds.northLat <= 85.0)
        assertTrue(bounds.eastLon <= 180.0)
        assertTrue(bounds.southLat >= -85.0)
        assertTrue(bounds.westLon >= -180.0)
    }

    @Test
    fun `buildOfflineStyleJson emits valid raster style only for remote basemaps`() {
        assertNull(MapBasemapConfig.buildOfflineStyleJson(MapBasemap.NONE))
        val satJson = MapBasemapConfig.buildOfflineStyleJson(MapBasemap.SATELLITE)!!
        assertTrue(satJson.contains("\"version\": 8"))
        assertTrue(satJson.contains("\"type\": \"raster\""))
        assertTrue(satJson.contains(MapBasemapConfig.SATELLITE_TILE_URL))
        assertTrue(satJson.contains(MapBasemapConfig.SATELLITE_ATTRIBUTION))

        val streetJson = MapBasemapConfig.buildOfflineStyleJson(MapBasemap.STREET)!!
        assertTrue(streetJson.contains(MapBasemapConfig.STREET_TILE_URL))
        assertTrue(streetJson.contains(MapBasemapConfig.STREET_ATTRIBUTION))
    }

    @Test
    fun `resolveTileUrl substitutes z x y in expected order and returns null for NONE`() {
        assertNull(MapBasemapConfig.resolveTileUrl(MapBasemap.NONE, zoom = 18, tileX = 144483, tileY = 158711))
        assertEquals(
            "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/18/158711/144483",
            MapBasemapConfig.resolveTileUrl(MapBasemap.SATELLITE, zoom = 18, tileX = 144483, tileY = 158711),
        )
        assertEquals(
            "https://tile.openstreetmap.org/18/144483/158711.png",
            MapBasemapConfig.resolveTileUrl(MapBasemap.STREET, zoom = 18, tileX = 144483, tileY = 158711),
        )
    }

    @Test
    fun `tileZoomForScale handles invalid scales and clamps within supported range`() {
        assertEquals(MapBasemapConfig.MIN_TILE_ZOOM, FallbackBasemapMath.tileZoomForScale(0f, -33.9))
        assertEquals(MapBasemapConfig.MIN_TILE_ZOOM, FallbackBasemapMath.tileZoomForScale(-5f, -33.9))
        assertEquals(MapBasemapConfig.MIN_TILE_ZOOM, FallbackBasemapMath.tileZoomForScale(Float.NaN, -33.9))
        assertEquals(MapBasemapConfig.MAX_TILE_ZOOM, FallbackBasemapMath.tileZoomForScale(10_000f, -33.9))
        val midZoom = FallbackBasemapMath.tileZoomForScale(20f, -33.9)
        assertTrue(midZoom in MapBasemapConfig.MIN_TILE_ZOOM..MapBasemapConfig.MAX_TILE_ZOOM)
    }

    @Test
    fun `wgs84ToTileXY and tileXYToWgs84 round trip accurately`() {
        val capeTown = Wgs84(latitude = -33.9249, longitude = 18.4241)
        val (tileX, tileY) = FallbackBasemapMath.wgs84ToTileXY(capeTown, zoom = 18)
        val restored = FallbackBasemapMath.tileXYToWgs84(tileX, tileY, zoom = 18)
        assertEquals(capeTown.latitude, restored.latitude, 1e-6)
        assertEquals(capeTown.longitude, restored.longitude, 1e-6)
    }

    @Test
    fun `computeVisibleTiles respects NONE basemap and caps tile count`() {
        val origin = Wgs84(latitude = -33.9249, longitude = 18.4241)
        val projection =
            ComposeMapProjection(
                canvasSize =
                    androidx.compose.ui.unit
                        .IntSize(width = 1080, height = 1920),
                centerX = 0.0,
                centerY = 0.0,
                pixelsPerMetre = 20f,
            )
        assertTrue(FallbackBasemapMath.computeVisibleTiles(MapBasemap.NONE, origin, projection).isEmpty())

        val visible = FallbackBasemapMath.computeVisibleTiles(MapBasemap.STREET, origin, projection)
        assertTrue(visible.isNotEmpty())
        assertTrue(visible.size <= 36)

        val zoomedOut = projection.copy(pixelsPerMetre = 0.001f)
        val capped = FallbackBasemapMath.computeVisibleTiles(MapBasemap.SATELLITE, origin, zoomedOut)
        assertTrue(capped.size <= 36)
    }

    @Test
    fun `offlineZoomRangeFor caps STREET at zoom 18 and allows SATELLITE up to 19`() {
        assertEquals(15.0..19.0, MapBasemapConfig.offlineZoomRangeFor(MapBasemap.SATELLITE))
        assertEquals(15.0..18.0, MapBasemapConfig.offlineZoomRangeFor(MapBasemap.STREET))
        assertEquals(15.0..15.0, MapBasemapConfig.offlineZoomRangeFor(MapBasemap.NONE))
    }

    @Test
    fun `escapeJsonString escapes quotes backslashes and control whitespace`() {
        val raw = "a\"b\\c\nd\re\tf"
        assertEquals("a\\\"b\\\\c\\nd\\re\\tf", MapBasemapConfig.escapeJsonString(raw))
    }

    @Test
    fun `computeVisibleTileWindow and tilesForWindow produce consistent results`() {
        val origin = Wgs84(latitude = -33.9249, longitude = 18.4241)
        val projection =
            ComposeMapProjection(
                canvasSize =
                    androidx.compose.ui.unit
                        .IntSize(width = 800, height = 800),
                centerX = 0.0,
                centerY = 0.0,
                pixelsPerMetre = 20f,
            )
        assertNull(FallbackBasemapMath.computeVisibleTileWindow(MapBasemap.NONE, origin, projection))
        assertTrue(FallbackBasemapMath.tilesForWindow(null, origin).isEmpty())

        val window = FallbackBasemapMath.computeVisibleTileWindow(MapBasemap.SATELLITE, origin, projection)
        assertNotNull(window)
        val fromWindow = FallbackBasemapMath.tilesForWindow(window, origin)
        val direct = FallbackBasemapMath.computeVisibleTiles(MapBasemap.SATELLITE, origin, projection)
        assertEquals(direct, fromWindow)
    }

    @Test
    fun `tileKeysForBounds covers garden bounds across zoom range and returns empty for NONE`() {
        val origin = Wgs84(latitude = -33.9249, longitude = 18.4241)
        val bounds = MapBasemapConfig.computeGardenCacheBounds(origin, radiusMetres = 100.0)
        assertTrue(FallbackBasemapMath.tileKeysForBounds(MapBasemap.NONE, bounds, 15, 16).isEmpty())

        val keys = FallbackBasemapMath.tileKeysForBounds(MapBasemap.STREET, bounds, 15, 16)
        assertTrue(keys.isNotEmpty())
        assertTrue(keys.all { (z, _, _) -> z in 15..16 })
        assertTrue(keys.any { (z, _, _) -> z == 15 })
        assertTrue(keys.any { (z, _, _) -> z == 16 })
    }
}
