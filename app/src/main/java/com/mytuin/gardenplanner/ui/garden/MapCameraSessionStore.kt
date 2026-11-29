package com.mytuin.gardenplanner.ui.garden

import java.util.concurrent.ConcurrentHashMap

/**
 * Process-lifetime in-memory camera store so user zoom and pan persist
 * when switching tabs or opening detail screens while the app is open,
 * while resetting to a garden-fitted view on fresh launch.
 */
data class SavedMapCamera(
    val gardenId: String?,
    val hasNonEmptyShapes: Boolean,
    val mapLibreLat: Double? = null,
    val mapLibreLon: Double? = null,
    val mapLibreZoom: Double? = null,
    val fallbackZoomFactor: Float = 1f,
    val fallbackPanX: Double = 0.0,
    val fallbackPanY: Double = 0.0,
)

internal object MapCameraSessionStore {
    const val MAIN_GARDEN_KEY = "garden_map"

    private val cameras = ConcurrentHashMap<String, SavedMapCamera>()

    fun get(key: String): SavedMapCamera? = cameras[key]

    fun put(
        key: String,
        camera: SavedMapCamera,
    ) {
        cameras[key] = camera
    }

    fun updateMapLibre(
        key: String,
        gardenId: String?,
        hasNonEmptyShapes: Boolean,
        lat: Double,
        lon: Double,
        zoom: Double,
    ) {
        val previous = cameras[key]?.takeIf { it.gardenId == gardenId }
        cameras[key] =
            (previous ?: SavedMapCamera(gardenId = gardenId, hasNonEmptyShapes = hasNonEmptyShapes)).copy(
                gardenId = gardenId,
                hasNonEmptyShapes = hasNonEmptyShapes,
                mapLibreLat = lat,
                mapLibreLon = lon,
                mapLibreZoom = zoom,
            )
    }

    fun updateFallback(
        key: String,
        gardenId: String?,
        hasNonEmptyShapes: Boolean,
        zoomFactor: Float,
        panX: Double,
        panY: Double,
    ) {
        val previous = cameras[key]?.takeIf { it.gardenId == gardenId }
        cameras[key] =
            (previous ?: SavedMapCamera(gardenId = gardenId, hasNonEmptyShapes = hasNonEmptyShapes)).copy(
                gardenId = gardenId,
                hasNonEmptyShapes = hasNonEmptyShapes,
                fallbackZoomFactor = zoomFactor,
                fallbackPanX = panX,
                fallbackPanY = panY,
            )
    }

    fun clear(key: String) {
        cameras.remove(key)
    }

    fun clearAll() {
        cameras.clear()
    }
}
