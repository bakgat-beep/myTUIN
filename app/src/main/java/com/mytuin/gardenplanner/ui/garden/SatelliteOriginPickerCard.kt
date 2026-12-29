package com.mytuin.gardenplanner.ui.garden

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.MapBasemap
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style

private val ORIGIN_PREVIEW_HEIGHT = 200.dp
private val ORIGIN_PIN_SIZE = 34.dp
private const val ORIGIN_DEFAULT_ZOOM = 18.0
private const val ORIGIN_DARK_LUMINANCE = 0.5f

/**
 * Interactive satellite/street origin pin adjuster embedded in Edit Garden Location.
 * Panning the map moves the garden datum crosshair cleanly over real aerial imagery.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SatelliteOriginPickerCard(
    latitude: Double,
    longitude: Double,
    onOriginMoved: (Double, Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var basemap by remember { mutableStateOf(MapBasemap.SATELLITE) }
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < ORIGIN_DARK_LUMINANCE
    val currentOnOriginMoved by rememberUpdatedState(onOriginMoved)
    val currentBasemap by rememberUpdatedState(basemap)
    val currentDarkTheme by rememberUpdatedState(isDarkTheme)
    val currentLatitude by rememberUpdatedState(latitude)
    val currentLongitude by rememberUpdatedState(longitude)
    val mapView =
        remember(context) {
            runCatching {
                MapLibre.getInstance(context.applicationContext)
                val options =
                    MapLibreMapOptions
                        .createFromAttributes(context, null)
                        .textureMode(true)
                MapView(context, options).apply { onCreate(null) }
            }.onFailure { error ->
                Log.w("SatelliteOriginPicker", "Failed to initialize origin picker MapView", error)
            }.getOrNull()
        } ?: return
    val isDestroyed = remember(mapView) { AtomicBoolean(false) }
    val asyncMapRequested = remember(mapView) { AtomicBoolean(false) }
    var lifecycleStarted by remember(mapView) { mutableStateOf(false) }
    var lifecycleResumed by remember(mapView) { mutableStateOf(false) }
    var mapRef by remember(mapView) { mutableStateOf<MapLibreMap?>(null) }
    var styleRef by remember(mapView) { mutableStateOf<Style?>(null) }
    var idleListenerRef by remember(mapView) { mutableStateOf<MapLibreMap.OnCameraIdleListener?>(null) }
    var suppressMoveCallback by remember(mapView) { mutableStateOf(false) }

    val destroyMapView: () -> Unit = {
        if (isDestroyed.compareAndSet(false, true)) {
            mapRef?.let { map ->
                runCatching {
                    idleListenerRef?.let(map::removeOnCameraIdleListener)
                }.onFailure { error ->
                    Log.w("SatelliteOriginPicker", "Failed to detach camera listener", error)
                }
            }
            idleListenerRef = null
            styleRef = null
            mapRef = null
            runCatching {
                mapView.setOnTouchListener(null)
                if (lifecycleResumed) {
                    mapView.onPause()
                    lifecycleResumed = false
                }
                if (lifecycleStarted) {
                    mapView.onStop()
                    lifecycleStarted = false
                }
                mapView.onDestroy()
            }.onFailure { error ->
                Log.w("SatelliteOriginPicker", "Failed to destroy origin picker MapView", error)
            }
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (isDestroyed.get()) return@LifecycleEventObserver
                runCatching {
                    when (event) {
                        Lifecycle.Event.ON_START -> {
                            if (!lifecycleStarted) {
                                mapView.onStart()
                                lifecycleStarted = true
                            }
                        }
                        Lifecycle.Event.ON_RESUME -> {
                            if (!lifecycleResumed) {
                                mapView.onResume()
                                lifecycleResumed = true
                            }
                        }
                        Lifecycle.Event.ON_PAUSE -> {
                            if (lifecycleResumed) {
                                mapView.onPause()
                                lifecycleResumed = false
                            }
                        }
                        Lifecycle.Event.ON_STOP -> {
                            if (lifecycleStarted) {
                                mapView.onStop()
                                lifecycleStarted = false
                            }
                        }
                        Lifecycle.Event.ON_DESTROY -> destroyMapView()
                        else -> Unit
                    }
                }.onFailure { error ->
                    Log.w("SatelliteOriginPicker", "MapView lifecycle dispatch failed ($event)", error)
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            destroyMapView()
        }
    }

    LaunchedEffect(mapRef, latitude, longitude) {
        if (isDestroyed.get()) return@LaunchedEffect
        val map = mapRef ?: return@LaunchedEffect
        val target = map.cameraPosition.target
        if (target == null ||
            kotlin.math.abs(target.latitude - latitude) > 1e-5 ||
            kotlin.math.abs(target.longitude - longitude) > 1e-5
        ) {
            suppressMoveCallback = true
            runCatching {
                map.moveCamera(
                    CameraUpdateFactory.newCameraPosition(
                        CameraPosition
                            .Builder()
                            .target(LatLng(latitude, longitude))
                            .zoom(map.cameraPosition.zoom.takeIf { it > 2.0 } ?: ORIGIN_DEFAULT_ZOOM)
                            .build(),
                    ),
                )
            }
            suppressMoveCallback = false
        }
    }

    LaunchedEffect(styleRef, basemap, isDarkTheme) {
        if (isDestroyed.get()) return@LaunchedEffect
        val style = styleRef ?: return@LaunchedEffect
        runCatching {
            GardenMapStyle.applyBasemap(
                style = style,
                basemap = basemap,
                hasValidCoordinates = true,
                darkTheme = isDarkTheme,
            )
        }.onFailure { error ->
            Log.w("SatelliteOriginPicker", "Failed to apply basemap $basemap", error)
        }
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth().testTag("satellite_origin_picker_card"),
    ) {
        Column(
            modifier = Modifier.padding(Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Text(
                    text = stringResource(R.string.origin_picker_title),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.align(Alignment.CenterVertically).padding(end = Spacing.xs),
                )
                FilterChip(
                    selected = basemap == MapBasemap.SATELLITE,
                    onClick = { basemap = MapBasemap.SATELLITE },
                    label = { Text(stringResource(R.string.map_basemap_satellite)) },
                    modifier = Modifier.testTag("origin_picker_satellite_chip"),
                )
                FilterChip(
                    selected = basemap == MapBasemap.STREET,
                    onClick = { basemap = MapBasemap.STREET },
                    label = { Text(stringResource(R.string.map_basemap_street)) },
                    modifier = Modifier.testTag("origin_picker_street_chip"),
                )
            }
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(ORIGIN_PREVIEW_HEIGHT)
                        .clip(MaterialTheme.shapes.small),
            ) {
                AndroidView(
                    factory = {
                        mapView.apply {
                            if (asyncMapRequested.compareAndSet(false, true)) {
                                runCatching {
                                    getMapAsync { map ->
                                        if (isDestroyed.get()) return@getMapAsync
                                        mapRef = map
                                        map.uiSettings.isRotateGesturesEnabled = false
                                        map.uiSettings.isTiltGesturesEnabled = false
                                        map.setStyle(
                                            Style.Builder().fromJson(MapLibreStyleConstants.LOCAL_STYLE_JSON),
                                        ) { style ->
                                            if (isDestroyed.get()) return@setStyle
                                            styleRef = style
                                            runCatching {
                                                GardenMapStyle.applyBasemap(
                                                    style = style,
                                                    basemap = currentBasemap,
                                                    hasValidCoordinates = true,
                                                    darkTheme = currentDarkTheme,
                                                )
                                            }
                                        }
                                        map.moveCamera(
                                            CameraUpdateFactory.newCameraPosition(
                                                CameraPosition
                                                    .Builder()
                                                    .target(LatLng(currentLatitude, currentLongitude))
                                                    .zoom(ORIGIN_DEFAULT_ZOOM)
                                                    .build(),
                                            ),
                                        )
                                        val idleListener =
                                            MapLibreMap.OnCameraIdleListener {
                                                if (!isDestroyed.get() && !suppressMoveCallback) {
                                                    val center = map.cameraPosition.target
                                                    if (center != null && center.latitude.isFinite() && center.longitude.isFinite()) {
                                                        currentOnOriginMoved(center.latitude, center.longitude)
                                                    }
                                                }
                                            }
                                        idleListenerRef = idleListener
                                        map.addOnCameraIdleListener(idleListener)
                                    }
                                }.onFailure { error ->
                                    Log.w("SatelliteOriginPicker", "getMapAsync failed", error)
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                    onRelease = { view ->
                        view.setOnTouchListener(null)
                    },
                )
                Icon(
                    imageVector = Icons.Filled.LocationOn,
                    contentDescription = stringResource(R.string.origin_picker_pin_cd),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier =
                        Modifier
                            .align(Alignment.Center)
                            .padding(bottom = ORIGIN_PIN_SIZE / 2)
                            .size(ORIGIN_PIN_SIZE),
                )
            }
            Text(
                text =
                    stringResource(
                        R.string.origin_picker_coords_format,
                        String.format(Locale.US, "%.6f", latitude),
                        String.format(Locale.US, "%.6f", longitude),
                    ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.origin_picker_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
