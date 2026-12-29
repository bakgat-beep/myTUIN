package com.mytuin.gardenplanner.ui.garden

import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.mytuin.gardenplanner.domain.display.MapBasemap
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.platform.network.SharedHttpClient
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import okhttp3.Request
import okhttp3.Response
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.sinh
import kotlin.math.tan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

private const val TAG = "FallbackBasemapTiles"
private const val EARTH_CIRCUMFERENCE_METRES = 40_075_016.686
private const val MIN_COS_LAT = 0.1
private const val MAX_VISIBLE_TILES = 36
private const val MAX_MEMORY_CACHE_BYTES = 16 * 1024 * 1024
private const val MAX_DISK_CACHE_BYTES = 50L * 1024L * 1024L
private const val MAX_TILE_BYTES = 2 * 1024 * 1024
private const val DOWNLOAD_BUFFER_BYTES = 8 * 1024
private const val DISK_EVICT_TARGET_RATIO = 0.8
private const val EVICT_CHECK_INTERVAL = 16
private const val MAX_CONCURRENT_DOWNLOADS = 4
private const val CACHE_DIR_NAME = "map_tiles"
private const val MIN_MERCATOR_LAT = -85.05112878
private const val MAX_MERCATOR_LAT = 85.05112878
private const val DEGREES_HALF_CIRCLE = 180.0
private const val DEGREES_FULL_CIRCLE = 360.0
private const val BYTES_PER_PIXEL_ARGB8888 = 4
private const val BYTES_FALLBACK_TILE =
    MapBasemapConfig.TILE_SIZE_PX * MapBasemapConfig.TILE_SIZE_PX * BYTES_PER_PIXEL_ARGB8888

internal data class VisibleTileWindow(
    val basemap: MapBasemap,
    val zoom: Int,
    val startX: Int,
    val endX: Int,
    val startY: Int,
    val endY: Int,
)

internal data class VisibleBasemapTile(
    val basemap: MapBasemap,
    val zoom: Int,
    val tileX: Int,
    val tileY: Int,
    val northWestWorld: Coordinate,
    val southEastWorld: Coordinate,
) {
    val cacheKey: String get() = "${basemap.id}/$zoom/$tileX/$tileY"
}

internal object FallbackBasemapMath {
    fun tileZoomForScale(
        pixelsPerMetre: Float,
        originLat: Double,
    ): Int {
        if (!pixelsPerMetre.isFinite() || pixelsPerMetre <= 0f) {
            return MapBasemapConfig.MIN_TILE_ZOOM
        }
        val cosLat = cos(Math.toRadians(originLat)).coerceAtLeast(MIN_COS_LAT)
        val tilesAcrossWorld = (pixelsPerMetre * EARTH_CIRCUMFERENCE_METRES * cosLat) / MapBasemapConfig.TILE_SIZE_PX
        if (!tilesAcrossWorld.isFinite() || tilesAcrossWorld <= 0.0) {
            return MapBasemapConfig.MIN_TILE_ZOOM
        }
        return floor(log2(tilesAcrossWorld))
            .toInt()
            .coerceIn(MapBasemapConfig.MIN_TILE_ZOOM, MapBasemapConfig.MAX_TILE_ZOOM)
    }

    fun wgs84ToTileXY(
        point: Wgs84,
        zoom: Int,
    ): Pair<Double, Double> {
        val n = (1 shl zoom).toDouble()
        val clampedLat = point.latitude.coerceIn(MIN_MERCATOR_LAT, MAX_MERCATOR_LAT)
        val latRad = Math.toRadians(clampedLat)
        val x = ((point.longitude + DEGREES_HALF_CIRCLE) / DEGREES_FULL_CIRCLE) * n
        val y = ((1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0) * n
        return x to y
    }

    fun tileXYToWgs84(
        tileX: Double,
        tileY: Double,
        zoom: Int,
    ): Wgs84 {
        val n = (1 shl zoom).toDouble()
        val lon = (tileX / n) * DEGREES_FULL_CIRCLE - DEGREES_HALF_CIRCLE
        val latRad = atan(sinh(PI * (1.0 - 2.0 * tileY / n)))
        return Wgs84(latitude = Math.toDegrees(latRad), longitude = lon)
    }

    fun computeVisibleTileWindow(
        basemap: MapBasemap,
        origin: Wgs84,
        projection: ComposeMapProjection,
    ): VisibleTileWindow? {
        if (basemap == MapBasemap.NONE || !projection.isReady) return null
        val zoom = tileZoomForScale(projection.pixelsPerMetre, origin.latitude)
        val n = 1 shl zoom
        val bounds = projection.visibleBoundsMetres()
        val nwWgs = MetresToWgs84.toWgs84(origin, Coordinate(bounds.minX, bounds.maxY))
        val seWgs = MetresToWgs84.toWgs84(origin, Coordinate(bounds.maxX, bounds.minY))
        val (minFx, minFy) = wgs84ToTileXY(nwWgs, zoom)
        val (maxFx, maxFy) = wgs84ToTileXY(seWgs, zoom)
        val startX = floor(minFx).toInt()
        val endX = ceil(maxFx).toInt() - 1
        val startY = floor(minFy).toInt().coerceIn(0, n - 1)
        val endY = (ceil(maxFy).toInt() - 1).coerceIn(0, n - 1)
        if (startX > endX || startY > endY) return null
        return VisibleTileWindow(basemap, zoom, startX, endX, startY, endY)
    }

    fun tilesForWindow(
        window: VisibleTileWindow?,
        origin: Wgs84,
    ): List<VisibleBasemapTile> {
        if (window == null) return emptyList()
        val n = 1 shl window.zoom
        val tiles = mutableListOf<VisibleBasemapTile>()
        for (y in window.startY..window.endY) {
            for (x in window.startX..window.endX) {
                if (tiles.size >= MAX_VISIBLE_TILES) return tiles
                val wrappedX = ((x % n) + n) % n
                val nw = MetresToWgs84.toCoordinate(origin, tileXYToWgs84(x.toDouble(), y.toDouble(), window.zoom))
                val se = MetresToWgs84.toCoordinate(origin, tileXYToWgs84((x + 1).toDouble(), (y + 1).toDouble(), window.zoom))
                tiles.add(VisibleBasemapTile(window.basemap, window.zoom, wrappedX, y, nw, se))
            }
        }
        return tiles
    }

    fun computeVisibleTiles(
        basemap: MapBasemap,
        origin: Wgs84,
        projection: ComposeMapProjection,
    ): List<VisibleBasemapTile> = tilesForWindow(computeVisibleTileWindow(basemap, origin, projection), origin)

    fun tileKeysForBounds(
        basemap: MapBasemap,
        bounds: MapBasemapConfig.CacheBounds,
        minZoom: Int,
        maxZoom: Int,
    ): List<Triple<Int, Int, Int>> {
        if (basemap == MapBasemap.NONE) return emptyList()
        val result = mutableListOf<Triple<Int, Int, Int>>()
        for (zoom in minZoom..maxZoom) {
            val n = 1 shl zoom
            val (westFx, northFy) = wgs84ToTileXY(Wgs84(bounds.northLat, bounds.westLon), zoom)
            val (eastFx, southFy) = wgs84ToTileXY(Wgs84(bounds.southLat, bounds.eastLon), zoom)
            val startX = floor(westFx).toInt().coerceIn(0, n - 1)
            val endX = floor(eastFx).toInt().coerceIn(0, n - 1)
            val startY = floor(northFy).toInt().coerceIn(0, n - 1)
            val endY = floor(southFy).toInt().coerceIn(0, n - 1)
            for (y in startY..endY) {
                for (x in startX..endX) {
                    result.add(Triple(zoom, x, y))
                }
            }
        }
        return result
    }
}

internal object FallbackTileCache {
    private val writesSinceEvict = AtomicInteger(0)
    private val evictInProgress = AtomicBoolean(false)
    private val downloadSemaphore = Semaphore(MAX_CONCURRENT_DOWNLOADS)
    private val memoryCache =
        object : LruCache<String, ImageBitmap>(MAX_MEMORY_CACHE_BYTES) {
            override fun sizeOf(
                key: String,
                value: ImageBitmap,
            ): Int {
                val bytes = runCatching { value.asAndroidBitmap().allocationByteCount }.getOrDefault(0)
                return if (bytes > 0) bytes else BYTES_FALLBACK_TILE
            }
        }

    fun getMemory(key: String): ImageBitmap? = memoryCache.get(key)

    @Suppress("DEPRECATION")
    fun trimMemory(level: Int) {
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
                level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> memoryCache.evictAll()
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> memoryCache.trimToSize(MAX_MEMORY_CACHE_BYTES / 2)
        }
    }

    fun clearMemory() {
        memoryCache.evictAll()
    }

    suspend fun loadOrFetch(
        context: Context,
        tile: VisibleBasemapTile,
    ): ImageBitmap? {
        memoryCache.get(tile.cacheKey)?.let { return it }
        return withContext(Dispatchers.IO) {
            val diskFile = tileDiskFile(context, tile.basemap, tile.zoom, tile.tileX, tile.tileY)
            val decodeConfig = preferredBitmapConfig(tile.basemap)
            val fromDisk = readBitmapFromDisk(diskFile, decodeConfig)
            if (fromDisk != null) {
                memoryCache.put(tile.cacheKey, fromDisk)
                return@withContext fromDisk
            }
            val url = MapBasemapConfig.resolveTileUrl(tile.basemap, tile.zoom, tile.tileX, tile.tileY) ?: return@withContext null
            val bytes = downloadSemaphore.withPermit { downloadTileBytes(url) } ?: return@withContext null
            val decoded = decodeBitmap(bytes, decodeConfig) ?: return@withContext null
            writeBytesAtomically(context, diskFile, bytes)
            memoryCache.put(tile.cacheKey, decoded)
            decoded
        }
    }

    /**
     * Pre-fetches tiles for a garden's bounding box into the fallback disk cache
     * so offline downloads stay usable even when MapLibre falls back to Compose.
     */
    suspend fun precacheGardenBounds(
        context: Context,
        basemap: MapBasemap,
        bounds: MapBasemapConfig.CacheBounds,
        minZoom: Int = MapBasemapConfig.OFFLINE_CACHE_MIN_ZOOM.toInt(),
        maxZoom: Int = MapBasemapConfig.OFFLINE_CACHE_MAX_ZOOM.toInt(),
    ) {
        if (basemap == MapBasemap.NONE) return
        val coords = FallbackBasemapMath.tileKeysForBounds(basemap, bounds, minZoom, maxZoom)
        withContext(Dispatchers.IO) {
            coroutineScope {
                coords
                    .map { (zoom, tileX, tileY) ->
                        async {
                            val diskFile = tileDiskFile(context, basemap, zoom, tileX, tileY)
                            if (diskFile.isFile && diskFile.length() > 0L) return@async
                            val url = MapBasemapConfig.resolveTileUrl(basemap, zoom, tileX, tileY) ?: return@async
                            val bytes = downloadSemaphore.withPermit { downloadTileBytes(url) } ?: return@async
                            if (isValidImageBytes(bytes)) {
                                writeBytesAtomically(context, diskFile, bytes)
                            }
                        }
                    }.awaitAll()
            }
        }
    }

    /**
     * Removes cached fallback tiles for a garden's bounding box from both memory
     * and disk without disturbing other gardens.
     */
    fun clearGardenBounds(
        context: Context,
        basemap: MapBasemap,
        bounds: MapBasemapConfig.CacheBounds,
        minZoom: Int = MapBasemapConfig.OFFLINE_CACHE_MIN_ZOOM.toInt(),
        maxZoom: Int = MapBasemapConfig.OFFLINE_CACHE_MAX_ZOOM.toInt(),
    ) {
        if (basemap == MapBasemap.NONE) return
        val coords = FallbackBasemapMath.tileKeysForBounds(basemap, bounds, minZoom, maxZoom)
        coords.forEach { (zoom, tileX, tileY) ->
            memoryCache.remove("${basemap.id}/$zoom/$tileX/$tileY")
            runCatching {
                val file = tileDiskFile(context, basemap, zoom, tileX, tileY)
                if (file.exists() && !file.delete()) {
                    Log.w(TAG, "Failed to delete cached fallback tile ${file.name}")
                }
            }.onFailure { error ->
                Log.w(TAG, "Error deleting cached fallback tile $zoom/$tileX/$tileY", error)
            }
        }
    }

    private fun preferredBitmapConfig(basemap: MapBasemap): Bitmap.Config =
        if (basemap == MapBasemap.SATELLITE) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888

    private fun cacheRootDir(context: Context): File = File(context.applicationContext.cacheDir, CACHE_DIR_NAME)

    private fun tileDiskFile(
        context: Context,
        basemap: MapBasemap,
        zoom: Int,
        tileX: Int,
        tileY: Int,
    ): File = File(cacheRootDir(context), "${basemap.id}/$zoom/$tileX/$tileY.tile")

    private fun writeBytesAtomically(
        context: Context,
        diskFile: File,
        bytes: ByteArray,
    ) {
        runCatching {
            val parent = diskFile.parentFile ?: return@runCatching
            parent.mkdirs()
            val tempFile = File.createTempFile("${diskFile.name}.", ".tmp", parent)
            try {
                tempFile.writeBytes(bytes)
                if (!tempFile.renameTo(diskFile)) {
                    diskFile.delete()
                    if (!tempFile.renameTo(diskFile)) {
                        Log.w(TAG, "Failed to move temp fallback tile into place: ${diskFile.name}")
                    }
                }
            } finally {
                if (tempFile.exists()) tempFile.delete()
            }
            if (writesSinceEvict.incrementAndGet() >= EVICT_CHECK_INTERVAL &&
                writesSinceEvict.getAndSet(0) >= EVICT_CHECK_INTERVAL
            ) {
                evictDiskCacheIfNeeded(cacheRootDir(context))
            }
        }.onFailure { error ->
            Log.w(TAG, "Failed writing fallback tile ${diskFile.name}", error)
        }
    }

    internal fun runSingleFlightEviction(
        rootDir: File,
        action: (File) -> Unit = ::evictDiskCacheLocked,
    ): Boolean {
        if (!evictInProgress.compareAndSet(false, true)) return false
        return try {
            action(rootDir)
            true
        } finally {
            evictInProgress.set(false)
        }
    }

    private fun evictDiskCacheIfNeeded(rootDir: File) {
        runSingleFlightEviction(rootDir, ::evictDiskCacheLocked)
    }

    private fun evictDiskCacheLocked(rootDir: File) {
        if (!rootDir.isDirectory) return
        val files = rootDir.walkTopDown().filter { it.isFile && it.name.endsWith(".tile") }.toList()
        var totalBytes = files.sumOf { it.length() }
        if (totalBytes <= MAX_DISK_CACHE_BYTES) return
        val targetBytes = (MAX_DISK_CACHE_BYTES * DISK_EVICT_TARGET_RATIO).toLong()
        files
            .sortedBy { it.lastModified() }
            .forEach { file ->
                if (totalBytes <= targetBytes) return
                val len = file.length()
                if (file.delete()) {
                    totalBytes -= len
                }
            }
    }

    private fun readBitmapFromDisk(
        file: File,
        config: Bitmap.Config,
    ): ImageBitmap? {
        if (!file.isFile || file.length() <= 0L) return null
        val options = BitmapFactory.Options().apply { inPreferredConfig = config }
        val decoded = runCatching { BitmapFactory.decodeFile(file.absolutePath, options)?.asImageBitmap() }.getOrNull()
        if (decoded == null) {
            runCatching {
                if (file.exists() && !file.delete()) {
                    Log.w(TAG, "Failed to delete corrupt fallback tile ${file.name}")
                }
            }.onFailure { error ->
                Log.w(TAG, "Error deleting corrupt fallback tile ${file.name}", error)
            }
        }
        return decoded
    }

    private fun decodeBitmap(
        bytes: ByteArray,
        config: Bitmap.Config,
    ): ImageBitmap? {
        val options = BitmapFactory.Options().apply { inPreferredConfig = config }
        return runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap() }.getOrNull()
    }

    private fun isValidImageBytes(bytes: ByteArray): Boolean {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        return runCatching {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            options.outWidth > 0 && options.outHeight > 0
        }.getOrDefault(false)
    }

    private fun readBytesCapped(
        input: InputStream,
        maxBytes: Int,
    ): ByteArray? {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) return output.toByteArray()
            total += read
            if (total > maxBytes) {
                return null
            }
            output.write(buffer, 0, read)
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private fun downloadTileBytes(urlString: String): ByteArray? =
        try {
            val request = Request.Builder().url(urlString).get().build()
            SharedHttpClient.fallbackTileClient.newCall(request).execute().use { response ->
                readResponseTileBytes(response, urlString)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Failed to download fallback tile $urlString", error)
            null
        }

    private fun readResponseTileBytes(
        response: Response,
        urlString: String,
    ): ByteArray? {
        if (!response.isSuccessful) {
            Log.w(TAG, "Tile HTTP ${response.code} for $urlString")
            return null
        }
        val body = response.body ?: return null
        val contentType = response.header("Content-Type").orEmpty()
        val contentLength = body.contentLength()
        return when {
            !contentType.startsWith("image/", ignoreCase = true) -> {
                Log.w(TAG, "Unexpected tile content-type '$contentType' for $urlString")
                null
            }
            contentLength > MAX_TILE_BYTES -> {
                Log.w(TAG, "Tile exceeded max size ($contentLength bytes) for $urlString")
                null
            }
            else -> body.byteStream().use { readBytesCapped(it, MAX_TILE_BYTES) }
        }
    }
}

internal class FallbackBasemapRenderState(
    val tiles: List<VisibleBasemapTile>,
    val version: Int,
    val hasLoadFailure: Boolean,
)

@Composable
internal fun rememberFallbackBasemapState(
    effectiveBasemap: MapBasemap,
    origin: Wgs84,
    projection: ComposeMapProjection,
): FallbackBasemapRenderState {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val window = FallbackBasemapMath.computeVisibleTileWindow(effectiveBasemap, origin, projection)
    val visibleTiles =
        remember(window, origin) {
            FallbackBasemapMath.tilesForWindow(window, origin)
        }
    val inFlightJobs = remember { mutableMapOf<String, Job>() }
    var version by remember { mutableIntStateOf(0) }
    val failedKeysState = remember { mutableStateOf(emptySet<String>()) }
    val currentActiveKeys by rememberUpdatedState(
        remember(visibleTiles) { visibleTiles.mapTo(mutableSetOf()) { it.cacheKey } },
    )

    LaunchedEffect(effectiveBasemap) {
        failedKeysState.value = emptySet()
    }

    DisposableEffect(Unit) {
        onDispose {
            inFlightJobs.values.forEach { it.cancel() }
            inFlightJobs.clear()
        }
    }

    LaunchedEffect(window, origin, effectiveBasemap, context) {
        reconcileTileDownloads(
            context = context,
            scope = scope,
            visibleTiles = visibleTiles,
            inFlightJobs = inFlightJobs,
            onLoaded = { key ->
                val current = failedKeysState.value
                if (key in current) {
                    failedKeysState.value = current - key
                }
                version += 1
            },
            onFailed = { key ->
                if (key in currentActiveKeys) {
                    failedKeysState.value = failedKeysState.value + key
                }
            },
        )
    }

    val failedKeys = failedKeysState.value
    val allMissingFailed =
        effectiveBasemap != MapBasemap.NONE &&
            visibleTiles.isNotEmpty() &&
            visibleTiles.none { FallbackTileCache.getMemory(it.cacheKey) != null } &&
            visibleTiles.all { it.cacheKey in failedKeys }
    return FallbackBasemapRenderState(
        tiles = visibleTiles,
        version = version,
        hasLoadFailure = allMissingFailed,
    )
}

@Suppress("LongParameterList")
private fun reconcileTileDownloads(
    context: Context,
    scope: kotlinx.coroutines.CoroutineScope,
    visibleTiles: List<VisibleBasemapTile>,
    inFlightJobs: MutableMap<String, Job>,
    onLoaded: (String) -> Unit,
    onFailed: (String) -> Unit,
) {
    val activeKeys = visibleTiles.mapTo(mutableSetOf()) { it.cacheKey }
    val iterator = inFlightJobs.entries.iterator()
    while (iterator.hasNext()) {
        val entry = iterator.next()
        if (entry.key !in activeKeys || entry.value.isCompleted) {
            if (!entry.value.isCompleted) entry.value.cancel()
            iterator.remove()
        }
    }
    visibleTiles.forEach { tile ->
        if (FallbackTileCache.getMemory(tile.cacheKey) != null || tile.cacheKey in inFlightJobs) {
            return@forEach
        }
        val job =
            scope.launch(start = CoroutineStart.LAZY) {
                try {
                    val loaded = FallbackTileCache.loadOrFetch(context, tile)
                    if (loaded != null) {
                        onLoaded(tile.cacheKey)
                    } else if (tile.cacheKey in activeKeys) {
                        onFailed(tile.cacheKey)
                    }
                } finally {
                    if (inFlightJobs[tile.cacheKey] === coroutineContext[Job]) {
                        inFlightJobs.remove(tile.cacheKey)
                    }
                }
            }
        inFlightJobs[tile.cacheKey] = job
        job.start()
    }
}

internal fun DrawScope.drawFallbackBasemapTiles(
    state: FallbackBasemapRenderState,
    projection: ComposeMapProjection,
) {
    // Reading version triggers redraw as async tiles finish decoding.
    if (state.version < 0 || state.tiles.isEmpty()) return
    state.tiles.forEach { tile ->
        val bitmap = FallbackTileCache.getMemory(tile.cacheKey) ?: return@forEach
        val nw = projection.toScreen(tile.northWestWorld)
        val se = projection.toScreen(tile.southEastWorld)
        val left = floor(nw.x).toInt()
        val top = floor(nw.y).toInt()
        val right = ceil(se.x).toInt()
        val bottom = ceil(se.y).toInt()
        val width = (right - left).coerceAtLeast(1)
        val height = (bottom - top).coerceAtLeast(1)
        drawImage(
            image = bitmap,
            dstOffset = IntOffset(left, top),
            dstSize = IntSize(width, height),
        )
    }
}
