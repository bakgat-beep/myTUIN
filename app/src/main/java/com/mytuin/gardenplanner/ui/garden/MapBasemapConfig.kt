package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.display.MapBasemap
import com.mytuin.gardenplanner.domain.model.garden.Coordinate

/**
 * Pure Kotlin definitions for remote raster basemap tiles, attribution,
 * offline style JSON generation, and property-centred cache bounds.
 */
object MapBasemapConfig {
    const val TILE_SIZE_PX = 256
    const val MIN_TILE_ZOOM = 0
    const val MAX_TILE_ZOOM = 19
    const val DEFAULT_CACHE_RADIUS_METRES = 250.0
    const val OFFLINE_CACHE_MIN_ZOOM = 15.0
    const val OFFLINE_CACHE_MAX_ZOOM = 19.0
    const val STREET_OFFLINE_CACHE_MAX_ZOOM = 18.0
    private const val MIN_VALID_LAT = -85.0
    private const val MAX_VALID_LAT = 85.0
    private const val MIN_VALID_LON = -180.0
    private const val MAX_VALID_LON = 180.0

    const val SATELLITE_TILE_URL =
        "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}"
    const val STREET_TILE_URL =
        "https://tile.openstreetmap.org/{z}/{x}/{y}.png"

    const val SATELLITE_ATTRIBUTION = "© Esri, Earthstar Geographics, GIS User Community"
    const val STREET_ATTRIBUTION = "© OpenStreetMap contributors"
    const val TILE_USER_AGENT = "myTUIN-GardenPlanner/1.0 (Android)"

    data class CacheBounds(
        val southLat: Double,
        val westLon: Double,
        val northLat: Double,
        val eastLon: Double,
    )

    fun tileUrlFor(basemap: MapBasemap): String? =
        when (basemap) {
            MapBasemap.NONE -> null
            MapBasemap.SATELLITE -> SATELLITE_TILE_URL
            MapBasemap.STREET -> STREET_TILE_URL
        }

    fun resolveTileUrl(
        basemap: MapBasemap,
        zoom: Int,
        tileX: Int,
        tileY: Int,
    ): String? {
        val template = tileUrlFor(basemap) ?: return null
        return template
            .replace("{z}", zoom.toString())
            .replace("{x}", tileX.toString())
            .replace("{y}", tileY.toString())
    }

    fun attributionFor(basemap: MapBasemap): String? =
        when (basemap) {
            MapBasemap.NONE -> null
            MapBasemap.SATELLITE -> SATELLITE_ATTRIBUTION
            MapBasemap.STREET -> STREET_ATTRIBUTION
        }

    fun effectiveBasemap(
        basemap: MapBasemap,
        hasValidCoordinates: Boolean,
    ): MapBasemap = if (hasValidCoordinates) basemap else MapBasemap.NONE

    fun regionKeyFor(
        gardenId: String,
        basemap: MapBasemap,
    ): String = "mytuin_garden_${gardenId}_${basemap.id}"

    fun computeGardenCacheBounds(
        origin: Wgs84,
        radiusMetres: Double = DEFAULT_CACHE_RADIUS_METRES,
    ): CacheBounds {
        val safeRadius = radiusMetres.takeIf { it.isFinite() && it > 0.0 } ?: DEFAULT_CACHE_RADIUS_METRES
        val sw = MetresToWgs84.toWgs84(origin, Coordinate(-safeRadius, -safeRadius))
        val ne = MetresToWgs84.toWgs84(origin, Coordinate(safeRadius, safeRadius))
        return CacheBounds(
            southLat = sw.latitude.coerceIn(MIN_VALID_LAT, MAX_VALID_LAT),
            westLon = sw.longitude.coerceIn(MIN_VALID_LON, MAX_VALID_LON),
            northLat = ne.latitude.coerceIn(MIN_VALID_LAT, MAX_VALID_LAT),
            eastLon = ne.longitude.coerceIn(MIN_VALID_LON, MAX_VALID_LON),
        )
    }

    fun offlineZoomRangeFor(basemap: MapBasemap): ClosedFloatingPointRange<Double> =
        when (basemap) {
            MapBasemap.SATELLITE -> OFFLINE_CACHE_MIN_ZOOM..OFFLINE_CACHE_MAX_ZOOM
            // Respect OpenStreetMap public tile usage guidelines by keeping explicit
            // offline downloads tightly bounded below max zoom 19.
            MapBasemap.STREET -> OFFLINE_CACHE_MIN_ZOOM..STREET_OFFLINE_CACHE_MAX_ZOOM
            MapBasemap.NONE -> OFFLINE_CACHE_MIN_ZOOM..OFFLINE_CACHE_MIN_ZOOM
        }

    /**
     * Minimal MapLibre style JSON containing only the raster basemap source
     * so [org.maplibre.android.offline.OfflineManager] downloads and caches
     * imagery tiles cleanly without extra vector/glyph requests.
     */
    fun buildOfflineStyleJson(basemap: MapBasemap): String? {
        val tileUrl = tileUrlFor(basemap) ?: return null
        val escapedUrl = escapeJsonString(tileUrl)
        val escapedName = escapeJsonString("myTUIN ${basemap.id}")
        val escapedAttribution = escapeJsonString(attributionFor(basemap).orEmpty())
        return """
            {
              "version": 8,
              "name": "$escapedName",
              "sources": {
                "basemap": {
                  "type": "raster",
                  "tiles": ["$escapedUrl"],
                  "tileSize": $TILE_SIZE_PX,
                  "minzoom": $MIN_TILE_ZOOM,
                  "maxzoom": $MAX_TILE_ZOOM,
                  "attribution": "$escapedAttribution"
                }
              },
              "layers": [
                {
                  "id": "basemap-layer",
                  "type": "raster",
                  "source": "basemap"
                }
              ]
            }
            """.trimIndent()
    }

    internal fun escapeJsonString(value: String): String =
        buildString(value.length) {
            value.forEach { ch ->
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> append(ch)
                }
            }
        }
}
