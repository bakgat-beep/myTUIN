package com.mytuin.gardenplanner.ui.garden

import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import java.util.concurrent.atomic.AtomicBoolean
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style

/**
 * Shared handle for the MapView used by GardenShapesCanvas (Step 9i).
 *
 * Owns the MapView lifecycle (remembered, started/stopped via
 * LifecycleObserver, destroyed in onDispose) plus the mutable refs
 * that shape effects read. Callers that need extra layers or
 * gestures (the editor) get access to the style and map via this
 * handle's public properties; callers that only need display (the
 * history screen) ignore them.
 */
internal class CameraSessionMeta(
    @Volatile var cameraSessionKey: String? = null,
    @Volatile var gardenId: String? = null,
    @Volatile var hasNonEmptyShapes: Boolean = false,
)

class ShapesCanvasHandle internal constructor(
    internal val mapView: MapView?,
    internal val mapRef: MutableState<MapLibreMap?>,
    internal val styleRef: MutableState<Style?>,
    internal val styleVersion: MutableIntState,
    internal val recenterTrigger: MutableIntState,
    internal val isDisposed: AtomicBoolean = AtomicBoolean(false),
    internal val mapInitFailed: MutableState<Boolean> = mutableStateOf(mapView == null),
    internal var asyncMapRequested: Boolean = false,
    internal var hasInitializedCamera: Boolean = false,
    internal var lifecycleStarted: Boolean = false,
    internal var lifecycleResumed: Boolean = false,
    internal var cameraMoveListener: MapLibreMap.OnCameraMoveListener? = null,
    internal var cameraIdleListener: MapLibreMap.OnCameraIdleListener? = null,
    internal val cameraSessionMeta: CameraSessionMeta = CameraSessionMeta(),
) {
    val currentStyle: Style? get() = styleRef.value
    val currentStyleVersion: Int get() = styleVersion.intValue
    val currentMap: MapLibreMap? get() = mapRef.value

    fun recenter() {
        recenterTrigger.intValue += 1
    }
}
