package com.mytuin.gardenplanner.ui.garden

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.mytuin.gardenplanner.BuildConfig
import com.mytuin.gardenplanner.domain.display.MapBasemap
import com.mytuin.gardenplanner.platform.network.SharedHttpClient
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import org.json.JSONObject
import org.maplibre.android.MapLibre
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.module.http.HttpRequestUtil
import org.maplibre.android.offline.OfflineManager
import org.maplibre.android.offline.OfflineRegion
import org.maplibre.android.offline.OfflineRegionError
import org.maplibre.android.offline.OfflineRegionStatus
import org.maplibre.android.offline.OfflineTilePyramidRegionDefinition

private const val TAG = "MapOfflineCacheManager"
private const val AMBIENT_CACHE_MAX_BYTES = 150L * 1024L * 1024L
private const val METADATA_KEY_REGION = "regionKey"
private const val STYLE_DIR_NAME = "map_styles"
private const val ORIGINS_PREFS_NAME = "offline_map_origins"
private const val FULL_PERCENT = 100

enum class OfflineCacheErrorKind {
    SAVE_FAILED,
    STATUS_CHECK_FAILED,
    CLEAR_FAILED,
    TILE_LIMIT_EXCEEDED,
}

/**
 * Current state of explicit offline tile storage for a garden's basemap area.
 */
sealed interface OfflineCacheState {
    data object Idle : OfflineCacheState

    data object Checking : OfflineCacheState

    data class Downloading(
        val progressPercent: Int,
    ) : OfflineCacheState

    data class Cached(
        val sizeBytes: Long,
    ) : OfflineCacheState

    data class Error(
        val kind: OfflineCacheErrorKind = OfflineCacheErrorKind.SAVE_FAILED,
    ) : OfflineCacheState
}

/**
 * Manages MapLibre's ambient tile cache (automatic offline reuse of viewed
 * tiles) and optional explicit property-area downloads around a garden,
 * keeping the Compose fallback tile cache in sync.
 */
object MapOfflineCacheManager {
    private val cacheScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val activePrecacheJobs = ConcurrentHashMap<String, Job>()
    private val activeClearJobs = ConcurrentHashMap<String, Job>()
    private val ambientCacheConfigured = AtomicBoolean(false)
    private val lastRegionOrigins = ConcurrentHashMap<String, Wgs84>()

    private val _regionStates = MutableStateFlow<Map<String, OfflineCacheState>>(emptyMap())
    val regionStates: StateFlow<Map<String, OfflineCacheState>> = _regionStates.asStateFlow()

    fun stateForRegion(regionKey: String): Flow<OfflineCacheState> =
        _regionStates
            .map { it[regionKey] ?: OfflineCacheState.Idle }
            .distinctUntilChanged()

    private fun publishState(
        regionKey: String,
        state: OfflineCacheState,
        onState: ((OfflineCacheState) -> Unit)? = null,
    ) {
        _regionStates.update { it + (regionKey to state) }
        if (onState != null) {
            postState(onState, state)
        }
    }

    private fun postState(
        onState: (OfflineCacheState) -> Unit,
        state: OfflineCacheState,
    ) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            onState(state)
        } else {
            mainHandler.post { onState(state) }
        }
    }

    internal val sharedHttpClient: OkHttpClient
        get() = SharedHttpClient.mapTileClient

    internal fun persistRegionOrigin(
        context: Context,
        regionKey: String,
        origin: Wgs84,
    ) {
        lastRegionOrigins[regionKey] = origin
        context.applicationContext
            .getSharedPreferences(ORIGINS_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(regionKey, "${origin.latitude},${origin.longitude}")
            .apply()
    }

    internal fun loadPersistedRegionOrigin(
        context: Context,
        regionKey: String,
    ): Wgs84? {
        lastRegionOrigins[regionKey]?.let { return it }
        val raw =
            context.applicationContext
                .getSharedPreferences(ORIGINS_PREFS_NAME, Context.MODE_PRIVATE)
                .getString(regionKey, null)
                ?: return null
        val parts = raw.split(',')
        if (parts.size != 2) return null
        val lat = parts[0].toDoubleOrNull() ?: return null
        val lon = parts[1].toDoubleOrNull() ?: return null
        return Wgs84(lat, lon).also { lastRegionOrigins[regionKey] = it }
    }

    internal fun removePersistedRegionOrigin(
        context: Context,
        regionKey: String,
    ) {
        lastRegionOrigins.remove(regionKey)
        context.applicationContext
            .getSharedPreferences(ORIGINS_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(regionKey)
            .apply()
    }

    fun configureAmbientCache(context: Context) {
        if (!ambientCacheConfigured.compareAndSet(false, true)) return
        runCatching {
            val appContext = context.applicationContext
            MapLibre.getInstance(appContext)
            configureHttpClient()
            OfflineManager
                .getInstance(appContext)
                .setMaximumAmbientCacheSize(
                    AMBIENT_CACHE_MAX_BYTES,
                    object : OfflineManager.FileSourceCallback {
                        override fun onSuccess() = Unit

                        override fun onError(message: String) {
                            Log.w(TAG, "Failed to configure MapLibre ambient cache size: $message")
                        }
                    },
                )
        }.onFailure { error ->
            ambientCacheConfigured.set(false)
            Log.w(TAG, "Unable to initialize MapLibre ambient cache", error)
        }
    }

    private fun configureHttpClient() {
        HttpRequestUtil.setOkHttpClient(sharedHttpClient)
        HttpRequestUtil.setPrintRequestUrlOnFailure(BuildConfig.DEBUG)
    }

    fun checkGardenCacheStatus(
        context: Context,
        gardenId: String,
        basemap: MapBasemap,
        onState: ((OfflineCacheState) -> Unit)? = null,
    ) {
        val regionKey = MapBasemapConfig.regionKeyFor(gardenId, basemap)
        val emit: (OfflineCacheState) -> Unit = { state -> publishState(regionKey, state, onState) }
        if (basemap == MapBasemap.NONE) {
            emit(OfflineCacheState.Idle)
            return
        }
        emit(OfflineCacheState.Checking)
        withOfflineManager(context, emit) { manager ->
            manager.listOfflineRegions(
                object : OfflineManager.ListOfflineRegionsCallback {
                    override fun onList(offlineRegions: Array<OfflineRegion>?) {
                        val existing =
                            offlineRegions
                                ?.filter { readRegionKey(it.metadata) == regionKey }
                                ?.maxByOrNull { it.id }
                        if (existing == null) {
                            emit(OfflineCacheState.Idle)
                            return
                        }
                        existing.getStatus(
                            object : OfflineRegion.OfflineRegionStatusCallback {
                                override fun onStatus(status: OfflineRegionStatus?) {
                                    if (status != null && status.isComplete) {
                                        emit(OfflineCacheState.Cached(status.completedResourceSize))
                                    } else {
                                        Log.i(TAG, "Offline region $regionKey is incomplete or missing status")
                                        emit(OfflineCacheState.Idle)
                                    }
                                }

                                override fun onError(error: String?) {
                                    Log.w(TAG, "Failed to query offline region status for $regionKey: $error")
                                    emit(OfflineCacheState.Error(OfflineCacheErrorKind.STATUS_CHECK_FAILED))
                                }
                            },
                        )
                    }

                    override fun onError(error: String) {
                        Log.w(TAG, "Failed to list offline map regions: $error")
                        emit(OfflineCacheState.Error(OfflineCacheErrorKind.STATUS_CHECK_FAILED))
                    }
                },
            )
        }
    }

    @Suppress("LongParameterList")
    fun downloadGardenArea(
        context: Context,
        gardenId: String,
        origin: Wgs84,
        basemap: MapBasemap,
        pixelRatio: Float,
        onState: ((OfflineCacheState) -> Unit)? = null,
    ) {
        val appContext = context.applicationContext
        val regionKey = MapBasemapConfig.regionKeyFor(gardenId, basemap)
        val emit: (OfflineCacheState) -> Unit = { state -> publishState(regionKey, state, onState) }
        val cacheBounds = MapBasemapConfig.computeGardenCacheBounds(origin)
        val zoomRange = MapBasemapConfig.offlineZoomRangeFor(basemap)
        cancelPrecache(regionKey)
        emit(OfflineCacheState.Downloading(progressPercent = 0))
        cacheScope.launch {
            persistRegionOrigin(appContext, regionKey, origin)
            val styleFile = writeOfflineStyleFile(appContext, basemap)
            if (styleFile == null) {
                emit(OfflineCacheState.Error(OfflineCacheErrorKind.SAVE_FAILED))
                return@launch
            }
            mainHandler.post {
                val bounds =
                    LatLngBounds
                        .Builder()
                        .include(LatLng(cacheBounds.northLat, cacheBounds.eastLon))
                        .include(LatLng(cacheBounds.southLat, cacheBounds.westLon))
                        .build()
                val definition =
                    OfflineTilePyramidRegionDefinition(
                        "file://${styleFile.absolutePath}",
                        bounds,
                        zoomRange.start,
                        zoomRange.endInclusive,
                        pixelRatio.coerceAtLeast(1f),
                    )
                val metadata = encodeRegionMetadata(regionKey)
                withOfflineManager(appContext, emit) { manager ->
                    createAndDownloadRegion(
                        manager = manager,
                        regionKey = regionKey,
                        definition = definition,
                        metadata = metadata,
                        onDownloadStarted = {
                            startFallbackPrecache(
                                appContext = appContext,
                                regionKey = regionKey,
                                basemap = basemap,
                                cacheBounds = cacheBounds,
                                zoomRange = zoomRange,
                            )
                        },
                        onState = emit,
                    )
                }
            }
        }
    }

    fun clearGardenArea(
        context: Context,
        gardenId: String,
        basemap: MapBasemap,
        origin: Wgs84? = null,
        onState: ((OfflineCacheState) -> Unit)? = null,
    ) {
        val appContext = context.applicationContext
        val regionKey = MapBasemapConfig.regionKeyFor(gardenId, basemap)
        val previousPrecache = activePrecacheJobs.remove(regionKey)
        val previousClear = activeClearJobs.remove(regionKey)
        val clearJob =
            cacheScope.launch(start = CoroutineStart.LAZY) {
                previousPrecache?.cancelAndJoin()
                previousClear?.join()
                val effectiveOrigin = origin ?: loadPersistedRegionOrigin(appContext, regionKey)
                removePersistedRegionOrigin(appContext, regionKey)
                if (effectiveOrigin != null) {
                    val bounds = MapBasemapConfig.computeGardenCacheBounds(effectiveOrigin)
                    val zoomRange = MapBasemapConfig.offlineZoomRangeFor(basemap)
                    FallbackTileCache.clearGardenBounds(
                        context = appContext,
                        basemap = basemap,
                        bounds = bounds,
                        minZoom = zoomRange.start.toInt(),
                        maxZoom = zoomRange.endInclusive.toInt(),
                    )
                }
            }
        activeClearJobs[regionKey] = clearJob
        clearJob.invokeOnCompletion { activeClearJobs.remove(regionKey, clearJob) }
        clearJob.start()
        val emit: (OfflineCacheState) -> Unit = { state -> publishState(regionKey, state, onState) }
        withOfflineManager(appContext, emit, OfflineCacheErrorKind.CLEAR_FAILED) { manager ->
            deleteMatchingRegions(
                manager = manager,
                regionKey = regionKey,
                excludeRegionId = null,
                onComplete = { emit(OfflineCacheState.Idle) },
                onError = { emit(OfflineCacheState.Error(OfflineCacheErrorKind.CLEAR_FAILED)) },
            )
        }
    }

    private fun cancelPrecache(regionKey: String) {
        activePrecacheJobs.remove(regionKey)?.cancel()
    }

    private fun startFallbackPrecache(
        appContext: Context,
        regionKey: String,
        basemap: MapBasemap,
        cacheBounds: MapBasemapConfig.CacheBounds,
        zoomRange: ClosedFloatingPointRange<Double>,
    ) {
        cancelPrecache(regionKey)
        val pendingClear = activeClearJobs.remove(regionKey)
        val job =
            cacheScope.launch(start = CoroutineStart.LAZY) {
                pendingClear?.cancelAndJoin()
                ensureActive()
                // Keep the Compose fallback disk cache synced so offline mode
                // works even if MapLibre falls back to the Compose renderer.
                FallbackTileCache.precacheGardenBounds(
                    context = appContext,
                    basemap = basemap,
                    bounds = cacheBounds,
                    minZoom = zoomRange.start.toInt(),
                    maxZoom = zoomRange.endInclusive.toInt(),
                )
            }
        activePrecacheJobs[regionKey] = job
        job.invokeOnCompletion { activePrecacheJobs.remove(regionKey, job) }
        job.start()
    }

    private fun withOfflineManager(
        context: Context,
        onState: (OfflineCacheState) -> Unit,
        errorKind: OfflineCacheErrorKind = OfflineCacheErrorKind.SAVE_FAILED,
        block: (OfflineManager) -> Unit,
    ) {
        runCatching {
            val appContext = context.applicationContext
            configureAmbientCache(appContext)
            MapLibre.getInstance(appContext)
            block(OfflineManager.getInstance(appContext))
        }.onFailure { error ->
            Log.w(TAG, "OfflineManager operation failed", error)
            onState(OfflineCacheState.Error(errorKind))
        }
    }

    private fun deleteMatchingRegions(
        manager: OfflineManager,
        regionKey: String,
        excludeRegionId: Long?,
        onComplete: () -> Unit,
        onError: ((String) -> Unit)? = null,
    ) {
        manager.listOfflineRegions(
            object : OfflineManager.ListOfflineRegionsCallback {
                override fun onList(offlineRegions: Array<OfflineRegion>?) {
                    val matches =
                        offlineRegions
                            ?.filter { readRegionKey(it.metadata) == regionKey && it.id != excludeRegionId }
                            .orEmpty()
                    if (matches.isEmpty()) {
                        onComplete()
                        return
                    }
                    val remaining = AtomicInteger(matches.size)
                    val firstError = java.util.concurrent.atomic.AtomicReference<String?>(null)
                    val finishOne = {
                        if (remaining.decrementAndGet() <= 0) {
                            val err = firstError.get()
                            if (err != null && onError != null) {
                                onError(err)
                            } else {
                                onComplete()
                            }
                        }
                    }
                    matches.forEach { region ->
                        region.delete(
                            object : OfflineRegion.OfflineRegionDeleteCallback {
                                override fun onDelete() = finishOne()

                                override fun onError(error: String) {
                                    Log.w(TAG, "Failed to delete offline region: $error")
                                    firstError.compareAndSet(null, error)
                                    finishOne()
                                }
                            },
                        )
                    }
                }

                override fun onError(error: String) {
                    Log.w(TAG, "Failed to list regions prior to delete: $error")
                    if (onError != null) {
                        onError(error)
                    } else {
                        onComplete()
                    }
                }
            },
        )
    }

    @Suppress("LongParameterList")
    private fun createAndDownloadRegion(
        manager: OfflineManager,
        regionKey: String,
        definition: OfflineTilePyramidRegionDefinition,
        metadata: ByteArray,
        onDownloadStarted: () -> Unit,
        onState: (OfflineCacheState) -> Unit,
    ) {
        manager.createOfflineRegion(
            definition,
            metadata,
            object : OfflineManager.CreateOfflineRegionCallback {
                override fun onCreate(offlineRegion: OfflineRegion) {
                    onDownloadStarted()
                    observeAndStartDownload(manager, regionKey, offlineRegion, onState)
                }

                override fun onError(error: String) {
                    Log.w(TAG, "Failed to create offline map region: $error")
                    cancelPrecache(regionKey)
                    onState(OfflineCacheState.Error(OfflineCacheErrorKind.SAVE_FAILED))
                }
            },
        )
    }

    private fun observeAndStartDownload(
        manager: OfflineManager,
        regionKey: String,
        offlineRegion: OfflineRegion,
        onState: (OfflineCacheState) -> Unit,
    ) {
        val completed = AtomicBoolean(false)
        offlineRegion.setObserver(
            object : OfflineRegion.OfflineRegionObserver {
                override fun onStatusChanged(status: OfflineRegionStatus) {
                    if (status.isComplete) {
                        if (!completed.compareAndSet(false, true)) return
                        offlineRegion.setDownloadState(OfflineRegion.STATE_INACTIVE)
                        // Replace old cached regions only after the new download completes so
                        // a failed offline update never wipes a previously working cache.
                        deleteMatchingRegions(
                            manager = manager,
                            regionKey = regionKey,
                            excludeRegionId = offlineRegion.id,
                            onComplete = { onState(OfflineCacheState.Cached(status.completedResourceSize)) },
                        )
                        return
                    }
                    if (completed.get()) return
                    val pct =
                        if (status.requiredResourceCount > 0) {
                            ((status.completedResourceCount.toDouble() / status.requiredResourceCount.toDouble()) * FULL_PERCENT)
                                .toInt()
                                .coerceIn(0, FULL_PERCENT)
                        } else {
                            0
                        }
                    onState(OfflineCacheState.Downloading(progressPercent = pct))
                }

                override fun onError(error: OfflineRegionError) {
                    if (completed.get()) return
                    Log.w(TAG, "Offline region download error (${error.reason}): ${error.message}")
                    cancelPrecache(regionKey)
                    offlineRegion.setDownloadState(OfflineRegion.STATE_INACTIVE)
                    cleanupFailedRegion(offlineRegion)
                    onState(OfflineCacheState.Error(OfflineCacheErrorKind.SAVE_FAILED))
                }

                override fun mapboxTileCountLimitExceeded(limit: Long) {
                    if (completed.get()) return
                    Log.w(TAG, "Offline tile count limit exceeded: $limit")
                    cancelPrecache(regionKey)
                    offlineRegion.setDownloadState(OfflineRegion.STATE_INACTIVE)
                    cleanupFailedRegion(offlineRegion)
                    onState(OfflineCacheState.Error(OfflineCacheErrorKind.TILE_LIMIT_EXCEEDED))
                }
            },
        )
        offlineRegion.setDownloadState(OfflineRegion.STATE_ACTIVE)
    }

    private fun cleanupFailedRegion(region: OfflineRegion) {
        runCatching {
            region.delete(
                object : OfflineRegion.OfflineRegionDeleteCallback {
                    override fun onDelete() = Unit

                    override fun onError(error: String) {
                        Log.w(TAG, "Failed to remove incomplete offline region: $error")
                    }
                },
            )
        }.onFailure { error ->
            Log.w(TAG, "Failed to initiate cleanup of incomplete offline region", error)
        }
    }

    private fun writeOfflineStyleFile(
        context: Context,
        basemap: MapBasemap,
    ): File? =
        runCatching {
            val json = MapBasemapConfig.buildOfflineStyleJson(basemap) ?: return@runCatching null
            val styleDir = File(context.applicationContext.filesDir, STYLE_DIR_NAME).apply { mkdirs() }
            File(styleDir, "basemap_${basemap.id}.json").apply { writeText(json, Charsets.UTF_8) }
        }.onFailure { error ->
            Log.w(TAG, "Failed to write offline basemap style file", error)
        }.getOrNull()

    private fun encodeRegionMetadata(regionKey: String): ByteArray =
        JSONObject()
            .put(METADATA_KEY_REGION, regionKey)
            .toString()
            .toByteArray(Charsets.UTF_8)

    private fun readRegionKey(metadata: ByteArray?): String? =
        runCatching {
            if (metadata == null || metadata.isEmpty()) return@runCatching null
            JSONObject(String(metadata, Charsets.UTF_8)).optString(METADATA_KEY_REGION).takeIf { it.isNotBlank() }
        }.getOrNull()
}
