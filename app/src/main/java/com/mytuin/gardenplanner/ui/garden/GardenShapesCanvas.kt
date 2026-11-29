package com.mytuin.gardenplanner.ui.garden

import android.content.Context
import android.util.Log
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.ui.theme.Spacing
import kotlin.math.cos
import kotlin.math.log2
import kotlin.math.min
import kotlin.math.roundToInt
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.sources.GeoJsonSource

private const val TAG = "GardenShapesCanvas"
private const val EARTH_CIRCUMFERENCE_METRES = 40_075_016.686
private const val MAPLIBRE_TILE_DP = 512.0
private const val FIT_MARGIN_FACTOR = 0.85
private const val MIN_COS_LAT = 0.1
private const val MIN_FIT_EXTENT_METRES = 2.0
private const val DEFAULT_CANVAS_WIDTH_DP = 360f
private const val DEFAULT_CANVAS_HEIGHT_DP = 560f
private const val FALLBACK_ZOOM = 20.5
private const val MIN_FIT_ZOOM = 15.0
private const val MAX_FIT_ZOOM = 22.8
private const val MIN_CAMERA_ZOOM = 12.0
private const val MAX_CAMERA_ZOOM = 24.0
private const val PLANT_MARKER_DP = 32f
private const val MIN_VALID_LAT = -85.0
private const val MAX_VALID_LAT = 85.0
private const val MIN_VALID_LON = -180.0
private const val MAX_VALID_LON = 180.0

/**
 * Shared map canvas (Step 9i) used by both the interactive Garden
 * tab and the read-only history screen.
 *
 * Uses MapLibre TextureView mode so overlapping Compose sheets, cards,
 * and label pills composite cleanly without GLSurfaceView z-order issues.
 */
@Composable
fun rememberShapesCanvasHandle(): ShapesCanvasHandle {
    val context = LocalContext.current
    val handle =
        remember(context) {
            val mapView = createTextureMapView(context)
            ShapesCanvasHandle(
                mapView = mapView,
                mapRef = mutableStateOf(null),
                styleRef = mutableStateOf(null),
                styleVersion = mutableIntStateOf(0),
                recenterTrigger = mutableIntStateOf(0),
            )
        }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(handle, lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                val mapView = handle.mapView ?: return@LifecycleEventObserver
                if (handle.isDisposed.get()) return@LifecycleEventObserver
                dispatchMapLifecycle(mapView, event, handle)
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            handle.isDisposed.set(true)
            lifecycleOwner.lifecycle.removeObserver(observer)
            handle.styleRef.value = null
            handle.mapRef.value = null
            handle.mapView?.let { mv ->
                runCatching {
                    mv.setOnTouchListener(null)
                    mv.onPause()
                    mv.onStop()
                    mv.onDestroy()
                }
            }
        }
    }
    return handle
}

private fun createTextureMapView(context: Context): MapView? =
    runCatching {
        MapLibre.getInstance(context.applicationContext)
        val options =
            MapLibreMapOptions
                .createFromAttributes(context, null)
                .textureMode(true)
        MapView(context, options).also { it.onCreate(null) }
    }.onFailure { error ->
        Log.e(TAG, "Failed to initialise MapView", error)
    }.getOrNull()

private fun dispatchMapLifecycle(
    mapView: MapView,
    event: Lifecycle.Event,
    handle: ShapesCanvasHandle,
) {
    runCatching {
        when (event) {
            Lifecycle.Event.ON_START -> mapView.onStart()
            Lifecycle.Event.ON_RESUME -> mapView.onResume()
            Lifecycle.Event.ON_PAUSE -> mapView.onPause()
            Lifecycle.Event.ON_STOP -> mapView.onStop()
            else -> Unit
        }
    }.onFailure { error ->
        Log.e(TAG, "MapView lifecycle dispatch failed ($event)", error)
        if (event == Lifecycle.Event.ON_START || event == Lifecycle.Event.ON_RESUME) {
            handle.mapInitFailed.value = true
        }
    }
}

@Suppress("LongParameterList")
@Composable
fun GardenShapesCanvas(
    handle: ShapesCanvasHandle,
    shapes: List<MapShape>,
    viewport: MapViewport,
    origin: Wgs84,
    modifier: Modifier = Modifier,
    gardenId: String? = null,
    cameraSessionKey: String? = null,
    selectedShapeId: String? = null,
    onShapeTap: ((String) -> Unit)? = null,
    onMapReady: ((MapLibreMap, MapView, Style) -> Unit)? = null,
    fallbackInteraction: FallbackMapInteraction? = null,
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    val cameraTick = remember { mutableIntStateOf(0) }
    val mapViewSize = remember { mutableStateOf(IntSize.Zero) }
    val mapView = handle.mapView

    if (mapView == null || handle.mapInitFailed.value) {
        FallbackCanvasContainer(
            handle = handle,
            shapes = shapes,
            viewport = viewport,
            gardenId = gardenId,
            cameraSessionKey = cameraSessionKey,
            selectedShapeId = selectedShapeId,
            onShapeTap = onShapeTap,
            fallbackInteraction = fallbackInteraction,
            modifier = modifier,
            overlay = overlay,
        )
        return
    }

    MapLibreCanvasContainer(
        mapView = mapView,
        handle = handle,
        shapes = shapes,
        viewport = viewport,
        origin = origin,
        gardenId = gardenId,
        cameraSessionKey = cameraSessionKey,
        selectedShapeId = selectedShapeId,
        onShapeTap = onShapeTap,
        onMapReady = onMapReady,
        cameraTick = cameraTick,
        mapViewSize = mapViewSize,
        modifier = modifier,
        overlay = overlay,
    )
}

@Suppress("LongParameterList")
@Composable
private fun MapLibreCanvasContainer(
    mapView: MapView,
    handle: ShapesCanvasHandle,
    shapes: List<MapShape>,
    viewport: MapViewport,
    origin: Wgs84,
    gardenId: String?,
    cameraSessionKey: String?,
    selectedShapeId: String?,
    onShapeTap: ((String) -> Unit)?,
    onMapReady: ((MapLibreMap, MapView, Style) -> Unit)?,
    cameraTick: androidx.compose.runtime.MutableIntState,
    mapViewSize: androidx.compose.runtime.MutableState<IntSize>,
    modifier: Modifier = Modifier,
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    val sessionMeta =
        remember(cameraSessionKey, gardenId) {
            CameraSessionMeta(cameraSessionKey, gardenId)
        }
    sessionMeta.hasNonEmptyShapes = shapes.isNotEmpty()

    Box(modifier = modifier) {
        MapAndroidView(
            mapView = mapView,
            handle = handle,
            cameraTick = cameraTick,
            mapViewSize = mapViewSize,
            sessionMeta = sessionMeta,
            onMapReady = onMapReady,
        )
        BaseShapeLayersEffect(handle = handle, shapes = shapes, viewport = viewport, origin = origin)
        FitViewportEffect(
            handle = handle,
            mapViewSize = mapViewSize.value,
            viewport = viewport,
            origin = origin,
            shapesEmpty = shapes.isEmpty(),
            gardenId = gardenId,
            cameraSessionKey = cameraSessionKey,
        )
        if (handle.styleVersion.intValue > 0) {
            MapLabelsOverlay(
                map = handle.mapRef.value,
                cameraTick = cameraTick.intValue,
                shapes = shapes,
                origin = origin,
                selectedShapeId = selectedShapeId,
                onShapeTap = onShapeTap,
            )
        }
        RecenterFab(onClick = handle::recenter)
        overlay()
    }
}

@Suppress("LongParameterList")
@Composable
private fun FallbackCanvasContainer(
    handle: ShapesCanvasHandle,
    shapes: List<MapShape>,
    viewport: MapViewport,
    gardenId: String?,
    cameraSessionKey: String?,
    selectedShapeId: String?,
    onShapeTap: ((String) -> Unit)?,
    fallbackInteraction: FallbackMapInteraction?,
    modifier: Modifier = Modifier,
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    Box(modifier = modifier) {
        ComposeFallbackMapCanvas(
            shapes = shapes,
            viewport = viewport,
            recenterTrigger = handle.recenterTrigger.intValue,
            selectedShapeId = selectedShapeId,
            onShapeTap = onShapeTap,
            gardenId = gardenId,
            cameraSessionKey = cameraSessionKey,
            interaction = fallbackInteraction,
            modifier = Modifier.fillMaxSize(),
        )
        RecenterFab(onClick = handle::recenter)
        overlay()
    }
}

private class CameraSessionMeta(
    val cameraSessionKey: String?,
    val gardenId: String?,
) {
    var hasNonEmptyShapes: Boolean = false
}

@Suppress("LongParameterList")
@Composable
private fun MapAndroidView(
    mapView: MapView,
    handle: ShapesCanvasHandle,
    cameraTick: androidx.compose.runtime.MutableIntState,
    mapViewSize: androidx.compose.runtime.MutableState<IntSize>,
    sessionMeta: CameraSessionMeta,
    onMapReady: ((MapLibreMap, MapView, Style) -> Unit)?,
) {
    val layoutListener =
        remember(handle, mapViewSize, cameraTick) {
            View.OnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
                val width = right - left
                val height = bottom - top
                val sizeChanged = width != (oldRight - oldLeft) || height != (oldBottom - oldTop)
                val hasSize = width > 0 && height > 0
                if (sizeChanged && hasSize && !handle.isDisposed.get()) {
                    mapViewSize.value = IntSize(width, height)
                    cameraTick.intValue += 1
                }
            }
        }
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = {
            mapView.apply {
                removeOnLayoutChangeListener(layoutListener)
                addOnLayoutChangeListener(layoutListener)
                if (!handle.asyncMapRequested) {
                    handle.asyncMapRequested = true
                    initializeMapAsync(this, handle, cameraTick, sessionMeta, onMapReady)
                }
            }
        },
        onRelease = { view ->
            // Handle ownership lives in rememberShapesCanvasHandle(); only detach transient view listeners here.
            view.removeOnLayoutChangeListener(layoutListener)
        },
    )
}

private fun initializeMapAsync(
    mapView: MapView,
    handle: ShapesCanvasHandle,
    cameraTick: androidx.compose.runtime.MutableIntState,
    sessionMeta: CameraSessionMeta,
    onMapReady: ((MapLibreMap, MapView, Style) -> Unit)?,
) {
    runCatching {
        mapView.getMapAsync { map ->
            if (handle.isDisposed.get()) return@getMapAsync
            handle.mapRef.value = map
            map.setMinZoomPreference(MIN_CAMERA_ZOOM)
            map.setMaxZoomPreference(MAX_CAMERA_ZOOM)
            map.addOnCameraMoveListener {
                if (!handle.isDisposed.get()) {
                    cameraTick.intValue += 1
                    persistMapLibreCamera(handle, map, sessionMeta)
                }
            }
            map.addOnCameraIdleListener {
                if (!handle.isDisposed.get()) {
                    cameraTick.intValue += 1
                    persistMapLibreCamera(handle, map, sessionMeta)
                }
            }
            val markerPx = (PLANT_MARKER_DP * mapView.context.resources.displayMetrics.density).roundToInt()
            map.setStyle(Style.Builder().fromJson(MapLibreStyleConstants.LOCAL_STYLE_JSON)) { style ->
                if (handle.isDisposed.get()) return@setStyle
                runCatching {
                    handle.styleRef.value = style
                    GardenMapStyle.install(style, markerPx)
                    handle.styleVersion.intValue += 1
                    cameraTick.intValue += 1
                    onMapReady?.invoke(map, mapView, style)
                }.onFailure { error ->
                    Log.e(TAG, "Failed to install garden map style", error)
                    handle.mapInitFailed.value = true
                }
            }
        }
    }.onFailure { error ->
        Log.e(TAG, "getMapAsync failed", error)
        handle.mapInitFailed.value = true
    }
}

private fun persistMapLibreCamera(
    handle: ShapesCanvasHandle,
    map: MapLibreMap,
    sessionMeta: CameraSessionMeta,
) {
    val key = sessionMeta.cameraSessionKey ?: return
    if (!handle.hasInitializedCamera) return
    val target = map.cameraPosition.target ?: return
    MapCameraSessionStore.updateMapLibre(
        key = key,
        gardenId = sessionMeta.gardenId,
        hasNonEmptyShapes = sessionMeta.hasNonEmptyShapes,
        lat = target.latitude,
        lon = target.longitude,
        zoom = map.cameraPosition.zoom,
    )
}

@Composable
private fun BaseShapeLayersEffect(
    handle: ShapesCanvasHandle,
    shapes: List<MapShape>,
    viewport: MapViewport,
    origin: Wgs84,
) {
    val styleVersion = handle.styleVersion.intValue
    val styleRef = handle.styleRef.value
    LaunchedEffect(styleVersion, viewport, origin) {
        if (styleVersion == 0 || handle.isDisposed.get()) return@LaunchedEffect
        val style = styleRef ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        runCatching {
            style
                .getSourceAs<GeoJsonSource>(MapLibreStyleConstants.SOURCE_GRID)
                ?.setGeoJson(GardenMapFeatures.grid(viewport, origin))
        }.onFailure { error ->
            Log.w(TAG, "Failed to update map grid layer", error)
        }
    }
    LaunchedEffect(styleVersion, shapes, origin) {
        if (styleVersion == 0 || handle.isDisposed.get()) return@LaunchedEffect
        val style = styleRef ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        runCatching {
            style
                .getSourceAs<GeoJsonSource>(MapLibreStyleConstants.SOURCE_AREAS)
                ?.setGeoJson(GardenMapFeatures.areas(shapes, origin))
            style
                .getSourceAs<GeoJsonSource>(MapLibreStyleConstants.SOURCE_SPATIAL_OBJECTS)
                ?.setGeoJson(GardenMapFeatures.spatialObjects(shapes, origin))
            style
                .getSourceAs<GeoJsonSource>(MapLibreStyleConstants.SOURCE_GROWING_SPACES)
                ?.setGeoJson(GardenMapFeatures.growingSpaces(shapes, origin))
            style
                .getSourceAs<GeoJsonSource>(MapLibreStyleConstants.SOURCE_PLANTS)
                ?.setGeoJson(GardenMapFeatures.plants(shapes, origin))
        }.onFailure { error ->
            Log.w(TAG, "Failed to update map shape layers", error)
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun FitViewportEffect(
    handle: ShapesCanvasHandle,
    mapViewSize: IntSize,
    viewport: MapViewport,
    origin: Wgs84,
    shapesEmpty: Boolean,
    gardenId: String?,
    cameraSessionKey: String?,
) {
    val styleVersion = handle.styleVersion.intValue
    val mapRef = handle.mapRef.value
    val recenterTrigger = handle.recenterTrigger.intValue
    val density = LocalDensity.current.density
    val lastRecenter = remember(handle) { mutableIntStateOf(recenterTrigger) }
    val fittedGarden = remember(handle) { mutableStateOf<String?>(null) }

    LaunchedEffect(styleVersion, mapViewSize, viewport, origin, shapesEmpty, gardenId, recenterTrigger) {
        if (styleVersion == 0 || handle.isDisposed.get()) return@LaunchedEffect
        val map = mapRef ?: return@LaunchedEffect
        val recenterRequested = recenterTrigger != lastRecenter.intValue
        lastRecenter.intValue = recenterTrigger
        resolveAndApplyCamera(
            map = map,
            handle = handle,
            mapViewSize = mapViewSize,
            density = density,
            viewport = viewport,
            origin = origin,
            shapesEmpty = shapesEmpty,
            gardenId = gardenId,
            cameraSessionKey = cameraSessionKey,
            recenterRequested = recenterRequested,
            fittedGarden = fittedGarden,
        )
    }
}

@Suppress("LongParameterList")
private fun resolveAndApplyCamera(
    map: MapLibreMap,
    handle: ShapesCanvasHandle,
    mapViewSize: IntSize,
    density: Float,
    viewport: MapViewport,
    origin: Wgs84,
    shapesEmpty: Boolean,
    gardenId: String?,
    cameraSessionKey: String?,
    recenterRequested: Boolean,
    fittedGarden: androidx.compose.runtime.MutableState<String?>,
) {
    val saved = cameraSessionKey?.let { MapCameraSessionStore.get(it) }?.takeIf { it.gardenId == gardenId }
    if (shouldRestoreSavedCamera(saved, shapesEmpty, recenterRequested)) {
        saved?.let { applySavedCamera(map, it) }
        handle.hasInitializedCamera = true
        fittedGarden.value = gardenId
        return
    }
    if (shouldSkipSessionlessFit(cameraSessionKey, handle.hasInitializedCamera, recenterRequested, fittedGarden.value == gardenId)) {
        return
    }
    val hasMeasuredView = mapViewSize.width > 0 && mapViewSize.height > 0
    val widthDp = if (hasMeasuredView) mapViewSize.width / density else DEFAULT_CANVAS_WIDTH_DP
    val heightDp = if (hasMeasuredView) mapViewSize.height / density else DEFAULT_CANVAS_HEIGHT_DP
    fitViewport(map, viewport, origin, widthDp, heightDp)
    handle.hasInitializedCamera = true
    fittedGarden.value = gardenId
    if (cameraSessionKey != null && hasMeasuredView) {
        persistFitCamera(cameraSessionKey, gardenId, shapesEmpty, map)
    }
}

private fun shouldRestoreSavedCamera(
    saved: SavedMapCamera?,
    shapesEmpty: Boolean,
    recenterRequested: Boolean,
): Boolean {
    if (saved == null || recenterRequested) return false
    val firstShapeAdded = !saved.hasNonEmptyShapes && !shapesEmpty
    if (firstShapeAdded) return false
    return saved.hasMapLibrePosition
}

private fun shouldSkipSessionlessFit(
    cameraSessionKey: String?,
    hasInitialized: Boolean,
    recenterRequested: Boolean,
    sameGarden: Boolean,
): Boolean = cameraSessionKey == null && hasInitialized && !recenterRequested && sameGarden

private fun persistFitCamera(
    cameraSessionKey: String,
    gardenId: String?,
    shapesEmpty: Boolean,
    map: MapLibreMap,
) {
    val target = map.cameraPosition.target ?: return
    MapCameraSessionStore.updateMapLibre(
        key = cameraSessionKey,
        gardenId = gardenId,
        hasNonEmptyShapes = !shapesEmpty,
        lat = target.latitude,
        lon = target.longitude,
        zoom = map.cameraPosition.zoom,
    )
}

private val SavedMapCamera.hasMapLibrePosition: Boolean
    get() = mapLibreLat != null && mapLibreLon != null && mapLibreZoom != null

private fun applySavedCamera(
    map: MapLibreMap,
    saved: SavedMapCamera,
) {
    val lat = saved.mapLibreLat ?: return
    val lon = saved.mapLibreLon ?: return
    val zoom = saved.mapLibreZoom ?: return
    runCatching {
        map.cameraPosition =
            CameraPosition
                .Builder()
                .target(LatLng(lat, lon))
                .zoom(zoom)
                .build()
    }
}

@Composable
private fun BoxScope.RecenterFab(onClick: () -> Unit) {
    FloatingActionButton(
        onClick = onClick,
        modifier =
            Modifier
                .align(Alignment.BottomStart)
                .padding(Spacing.l),
    ) {
        Icon(
            imageVector = Icons.Filled.MyLocation,
            contentDescription = stringResource(R.string.garden_map_recentre_action),
        )
    }
}

internal fun computeMercatorFitZoom(
    viewport: MapViewport,
    originLat: Double,
    canvasWidthDp: Float,
    canvasHeightDp: Float,
): Double {
    val widthM = viewport.widthMetres
    val heightM = viewport.heightMetres
    val hasFiniteBounds = widthM.isFinite() && heightM.isFinite()
    val hasPositiveExtent = widthM > 0.0 || heightM > 0.0
    if (!hasFiniteBounds || !hasPositiveExtent) {
        return FALLBACK_ZOOM
    }
    val cosLat = cos(Math.toRadians(originLat)).coerceAtLeast(MIN_COS_LAT)
    val safeWidthM = widthM.coerceAtLeast(MIN_FIT_EXTENT_METRES)
    val safeHeightM = heightM.coerceAtLeast(MIN_FIT_EXTENT_METRES)
    val effectiveWidthDp = if (canvasWidthDp > 0f) canvasWidthDp * FIT_MARGIN_FACTOR else DEFAULT_CANVAS_WIDTH_DP.toDouble()
    val effectiveHeightDp = if (canvasHeightDp > 0f) canvasHeightDp * FIT_MARGIN_FACTOR else DEFAULT_CANVAS_HEIGHT_DP.toDouble()
    val zoomX = log2((EARTH_CIRCUMFERENCE_METRES * cosLat * effectiveWidthDp) / (MAPLIBRE_TILE_DP * safeWidthM))
    val zoomY = log2((EARTH_CIRCUMFERENCE_METRES * cosLat * effectiveHeightDp) / (MAPLIBRE_TILE_DP * safeHeightM))
    return min(zoomX, zoomY).coerceIn(MIN_FIT_ZOOM, MAX_FIT_ZOOM)
}

private fun fitViewport(
    map: MapLibreMap,
    viewport: MapViewport,
    origin: Wgs84,
    canvasWidthDp: Float,
    canvasHeightDp: Float,
) {
    runCatching {
        val centreWgs =
            MetresToWgs84.toWgs84(
                origin,
                Coordinate(viewport.centerX, viewport.centerY),
            )
        val safeLat = centreWgs.latitude.takeIf { it.isFinite() }?.coerceIn(MIN_VALID_LAT, MAX_VALID_LAT) ?: origin.latitude
        val safeLon = centreWgs.longitude.takeIf { it.isFinite() }?.coerceIn(MIN_VALID_LON, MAX_VALID_LON) ?: origin.longitude
        val zoom = computeMercatorFitZoom(viewport, safeLat, canvasWidthDp, canvasHeightDp)
        map.cameraPosition =
            CameraPosition
                .Builder()
                .target(LatLng(safeLat, safeLon))
                .zoom(zoom)
                .build()
    }
}
