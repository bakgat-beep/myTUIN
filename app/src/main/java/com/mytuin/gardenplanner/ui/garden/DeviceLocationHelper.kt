package com.mytuin.gardenplanner.ui.garden

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.platform.time.SystemClock
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "DeviceLocationHelper"
private const val OVERALL_LOCATION_TIMEOUT_MS = 8_000L
private const val GPS_TIMEOUT_MS = 4_500L
private const val FALLBACK_PROVIDER_TIMEOUT_MS = 3_000L
private const val FRESH_LOCATION_MAX_AGE_MS = 2L * 60L * 1_000L
private const val MAX_CACHE_ACCURACY_METRES = 50f
private const val SIGNIFICANT_RECENCY_MS = 2L * 60L * 1_000L
private const val EQUATORIAL_THRESHOLD_DEG = 0.5
private const val COORDINATE_DECIMALS = 6
private const val MAX_GEOCODE_RESULTS = 1
private const val GEOCODE_TIMEOUT_MS = 2_500L

/**
 * Captured device GPS coordinates with optional best-effort reverse-geocoded
 * administrative labels.
 */
data class DeviceLocationResult(
    val latitude: Double,
    val longitude: Double,
    val accuracyMetres: Float? = null,
    val countryCode: String? = null,
    val region: String? = null,
    val locality: String? = null,
)

enum class DeviceLocationError(
    @StringRes val messageRes: Int,
) {
    PERMISSION_DENIED(R.string.location_permission_denied),
    LOCATION_DISABLED(R.string.location_services_disabled),
    UNAVAILABLE(R.string.location_unavailable),
}

sealed interface DeviceLocationFetchResult {
    data class Success(
        val location: DeviceLocationResult,
    ) : DeviceLocationFetchResult

    data class Failure(
        val error: DeviceLocationError,
    ) : DeviceLocationFetchResult
}

/**
 * Pure Kotlin helpers for formatting and deriving garden metadata from GPS coordinates.
 */
object DeviceLocationMath {
    fun formatCoordinate(value: Double): String = String.format(Locale.US, "%.${COORDINATE_DECIMALS}f", value)

    fun inferHemisphere(latitude: Double): Hemisphere =
        when {
            !latitude.isFinite() -> Hemisphere.UNKNOWN
            latitude < -EQUATORIAL_THRESHOLD_DEG -> Hemisphere.SOUTHERN
            latitude > EQUATORIAL_THRESHOLD_DEG -> Hemisphere.NORTHERN
            else -> Hemisphere.EQUATORIAL
        }

    fun isFresh(
        locationTimeMs: Long,
        nowMs: Long,
        maxAgeMs: Long = FRESH_LOCATION_MAX_AGE_MS,
    ): Boolean = locationTimeMs > 0L && (nowMs - locationTimeMs) in 0L..maxAgeMs

    fun isUsableCachedFix(
        locationTimeMs: Long,
        nowMs: Long,
        accuracyMetres: Float?,
    ): Boolean =
        isFresh(locationTimeMs, nowMs) &&
            accuracyMetres != null &&
            accuracyMetres.isFinite() &&
            accuracyMetres <= MAX_CACHE_ACCURACY_METRES

    /**
     * Returns true when [candidate] should replace [current]. Prefers a fix that
     * is more than [SIGNIFICANT_RECENCY_MS] newer; otherwise prefers better accuracy.
     */
    fun isBetterFix(
        candidateTimeMs: Long,
        candidateAccuracyM: Float?,
        currentTimeMs: Long,
        currentAccuracyM: Float?,
    ): Boolean {
        val timeDelta = candidateTimeMs - currentTimeMs
        val candAcc = candidateAccuracyM?.takeIf { it.isFinite() } ?: Float.MAX_VALUE
        val currAcc = currentAccuracyM?.takeIf { it.isFinite() } ?: Float.MAX_VALUE
        return when {
            timeDelta > SIGNIFICANT_RECENCY_MS -> true
            timeDelta < -SIGNIFICANT_RECENCY_MS -> false
            candAcc < currAcc -> true
            candAcc == currAcc -> candidateTimeMs > currentTimeMs
            else -> false
        }
    }

    /**
     * Matches a reverse-geocoded region label against curated dropdown options
     * (case-insensitive) so GPS auto-fill aligns with picker choices.
     */
    fun matchCuratedRegion(
        countryCode: String,
        rawRegion: String?,
    ): String? {
        val trimmed = rawRegion?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val options = GardenLocationReference.regionsForCountry(countryCode)
        return options.firstOrNull { it.equals(trimmed, ignoreCase = true) }
            ?: options.firstOrNull { trimmed.contains(it, ignoreCase = true) }
            ?: trimmed
    }
}

/**
 * Fetches a one-shot device location via Android's [LocationManager] (zero extra
 * Play Services dependency) and performs optional best-effort reverse geocoding.
 */
object DeviceLocationFetcher {
    private val defaultClock: Clock = SystemClock()

    fun hasLocationPermission(context: Context): Boolean =
        hasPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ||
            hasPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)

    private fun hasPermission(
        context: Context,
        permission: String,
    ): Boolean = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    suspend fun fetchCurrentLocation(
        context: Context,
        clock: Clock = defaultClock,
    ): DeviceLocationFetchResult {
        val appContext = context.applicationContext
        if (!hasLocationPermission(appContext)) {
            return DeviceLocationFetchResult.Failure(DeviceLocationError.PERMISSION_DENIED)
        }
        val manager =
            appContext.getSystemService(LocationManager::class.java)
                ?: return DeviceLocationFetchResult.Failure(DeviceLocationError.UNAVAILABLE)
        val hasFine = hasPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION)
        val enabledProviders = resolveEnabledProviders(manager, hasFine)
        return if (enabledProviders.isEmpty()) {
            DeviceLocationFetchResult.Failure(DeviceLocationError.LOCATION_DISABLED)
        } else {
            fetchFromEnabledProviders(appContext, manager, enabledProviders, clock)
        }
    }

    private suspend fun fetchFromEnabledProviders(
        appContext: Context,
        manager: LocationManager,
        enabledProviders: List<String>,
        clock: Clock,
    ): DeviceLocationFetchResult {
        val rawLocation =
            obtainFreshLocation(appContext, manager, enabledProviders, clock)
                ?: pickBestLastKnownLocation(manager, enabledProviders)
                ?: return DeviceLocationFetchResult.Failure(DeviceLocationError.UNAVAILABLE)
        val address = reverseGeocodeBestEffort(appContext, rawLocation.latitude, rawLocation.longitude)
        return DeviceLocationFetchResult.Success(
            DeviceLocationResult(
                latitude = rawLocation.latitude,
                longitude = rawLocation.longitude,
                accuracyMetres = rawLocation.takeIf { it.hasAccuracy() }?.accuracy,
                countryCode =
                    address
                        ?.countryCode
                        ?.trim()
                        ?.uppercase(Locale.US)
                        ?.takeIf { it.length == 2 },
                region = address?.adminArea?.trim()?.takeIf { it.isNotEmpty() },
                locality =
                    (address?.locality ?: address?.subAdminArea)
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() },
            ),
        )
    }

    private fun resolveEnabledProviders(
        manager: LocationManager,
        hasFine: Boolean,
    ): List<String> {
        val candidates = buildProviderCandidates(hasFine)
        return candidates.filter { provider ->
            runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)
        }
    }

    private fun buildProviderCandidates(hasFine: Boolean): List<String> =
        buildList {
            if (hasFine) {
                add(LocationManager.GPS_PROVIDER)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
        }

    private val legacyGeocodeExecutor =
        Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "mytuin-geocoder").apply { isDaemon = true }
        }

    private suspend fun obtainFreshLocation(
        context: Context,
        manager: LocationManager,
        enabledProviders: List<String>,
        clock: Clock,
    ): Location? {
        val cached = pickBestLastKnownLocation(manager, enabledProviders)
        val cachedAccuracy = cached?.takeIf { it.hasAccuracy() }?.accuracy
        if (cached != null && DeviceLocationMath.isUsableCachedFix(cached.time, clock.nowMillis(), cachedAccuracy)) {
            return cached
        }
        val bestRef = AtomicReference(cached)
        withTimeoutOrNull(OVERALL_LOCATION_TIMEOUT_MS) {
            for (provider in enabledProviders) {
                val timeoutMs =
                    if (provider == LocationManager.GPS_PROVIDER) GPS_TIMEOUT_MS else FALLBACK_PROVIDER_TIMEOUT_MS
                val fetched =
                    withTimeoutOrNull(timeoutMs) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            requestCurrentApi30(context, manager, provider)
                        } else {
                            requestSingleUpdateLegacy(manager, provider)
                        }
                    }
                if (fetched != null) {
                    bestRef.updateAndGet { current -> selectBetterLocation(current, fetched) }
                    val acc = fetched.takeIf { it.hasAccuracy() }?.accuracy
                    if (acc != null && acc <= MAX_CACHE_ACCURACY_METRES) {
                        return@withTimeoutOrNull
                    }
                }
            }
        }
        return bestRef.get()
    }

    private fun selectBetterLocation(
        current: Location?,
        candidate: Location,
    ): Location {
        if (current == null) return candidate
        val currentAcc = current.takeIf { it.hasAccuracy() }?.accuracy
        val candidateAcc = candidate.takeIf { it.hasAccuracy() }?.accuracy
        return if (DeviceLocationMath.isBetterFix(candidate.time, candidateAcc, current.time, currentAcc)) {
            candidate
        } else {
            current
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestCurrentApi30(
        context: Context,
        manager: LocationManager,
        provider: String,
    ): Location? =
        suspendCancellableCoroutine { continuation ->
            val signal = CancellationSignal()
            continuation.invokeOnCancellation { signal.cancel() }
            runCatching {
                manager.getCurrentLocation(
                    provider,
                    signal,
                    ContextCompat.getMainExecutor(context),
                ) { location ->
                    if (continuation.isActive) continuation.resume(location)
                }
            }.onFailure { error ->
                Log.w(TAG, "getCurrentLocation failed for provider=$provider", error)
                if (continuation.isActive) continuation.resume(null)
            }
        }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    private suspend fun requestSingleUpdateLegacy(
        manager: LocationManager,
        provider: String,
    ): Location? =
        suspendCancellableCoroutine { continuation ->
            val listener =
                object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        if (continuation.isActive) continuation.resume(location)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onStatusChanged(
                        provider: String?,
                        status: Int,
                        extras: Bundle?,
                    ) = Unit

                    override fun onProviderEnabled(provider: String) = Unit

                    override fun onProviderDisabled(provider: String) {
                        if (continuation.isActive) continuation.resume(null)
                    }
                }
            continuation.invokeOnCancellation {
                runCatching { manager.removeUpdates(listener) }
            }
            runCatching {
                manager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
            }.onFailure { error ->
                Log.w(TAG, "requestSingleUpdate failed for provider=$provider", error)
                if (continuation.isActive) continuation.resume(null)
            }
        }

    @SuppressLint("MissingPermission")
    private fun pickBestLastKnownLocation(
        manager: LocationManager,
        providers: List<String>,
    ): Location? {
        var best: Location? = null
        providers.forEach { provider ->
            val candidate = runCatching { manager.getLastKnownLocation(provider) }.getOrNull() ?: return@forEach
            best = selectBetterLocation(best, candidate)
        }
        return best
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun reverseGeocodeBestEffort(
        context: Context,
        latitude: Double,
        longitude: Double,
    ): Address? {
        if (!Geocoder.isPresent()) return null
        return withTimeoutOrNull(GEOCODE_TIMEOUT_MS) {
            try {
                val geocoder = Geocoder(context, Locale.getDefault())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    geocodeApi33(geocoder, latitude, longitude)
                } else {
                    geocodeLegacy(geocoder, latitude, longitude)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "Reverse geocoding failed", error)
                null
            }
        }
    }

    private suspend fun geocodeApi33(
        geocoder: Geocoder,
        latitude: Double,
        longitude: Double,
    ): Address? =
        suspendCancellableCoroutine { continuation ->
            geocoder.getFromLocation(
                latitude,
                longitude,
                MAX_GEOCODE_RESULTS,
                object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<Address>) {
                        if (continuation.isActive) continuation.resume(addresses.firstOrNull())
                    }

                    override fun onError(errorMessage: String?) {
                        Log.w(TAG, "Reverse geocoding failed: $errorMessage")
                        if (continuation.isActive) continuation.resume(null)
                    }
                },
            )
        }

    @Suppress("DEPRECATION")
    private suspend fun geocodeLegacy(
        geocoder: Geocoder,
        latitude: Double,
        longitude: Double,
    ): Address? =
        suspendCancellableCoroutine { continuation ->
            val future =
                legacyGeocodeExecutor.submit {
                    val result =
                        runCatching {
                            geocoder.getFromLocation(latitude, longitude, MAX_GEOCODE_RESULTS)?.firstOrNull()
                        }.getOrNull()
                    if (continuation.isActive) continuation.resume(result)
                }
            continuation.invokeOnCancellation {
                future.cancel(true)
            }
        }
}

@Stable
class CurrentLocationRequesterState(
    val isLoading: Boolean,
    val error: DeviceLocationError?,
    val requestLocation: () -> Unit,
    val clearError: () -> Unit,
)

/**
 * Remembers a permission-aware GPS requester usable from both Create Garden and
 * Edit Garden Location screens.
 */
@Composable
fun rememberCurrentLocationRequester(onLocationFetched: (DeviceLocationResult) -> Unit): CurrentLocationRequesterState {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latestOnFetched by rememberUpdatedState(onLocationFetched)
    var isLoading by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<DeviceLocationError?>(null) }

    val startFetch: () -> Unit = {
        isLoading = true
        error = null
        scope.launch {
            when (val result = DeviceLocationFetcher.fetchCurrentLocation(context)) {
                is DeviceLocationFetchResult.Success -> {
                    isLoading = false
                    error = null
                    latestOnFetched(result.location)
                }
                is DeviceLocationFetchResult.Failure -> {
                    isLoading = false
                    error = result.error
                }
            }
        }
    }

    ResumePendingLocationEffect(
        isLoading = isLoading,
        context = context,
        onResume = startFetch,
        onPermissionMissing = {
            isLoading = false
            error = DeviceLocationError.PERMISSION_DENIED
        },
    )

    val permissionLauncher =
        rememberLocationPermissionLauncher(
            onGranted = startFetch,
            onDenied = {
                isLoading = false
                error = DeviceLocationError.PERMISSION_DENIED
            },
        )

    val requestLocation: () -> Unit = {
        if (!isLoading) {
            if (DeviceLocationFetcher.hasLocationPermission(context)) {
                startFetch()
            } else {
                error = null
                permissionLauncher.launch(LOCATION_PERMISSIONS)
            }
        }
    }

    return CurrentLocationRequesterState(
        isLoading = isLoading,
        error = error,
        requestLocation = requestLocation,
        clearError = { error = null },
    )
}

private val LOCATION_PERMISSIONS =
    arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    )

@Composable
private fun rememberLocationPermissionLauncher(
    onGranted: () -> Unit,
    onDenied: () -> Unit,
) = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions(),
) { grants ->
    val granted =
        grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    if (granted) onGranted() else onDenied()
}

@Composable
private fun ResumePendingLocationEffect(
    isLoading: Boolean,
    context: Context,
    onResume: () -> Unit,
    onPermissionMissing: () -> Unit,
) {
    // Resume an in-flight location fetch if the screen was recreated (e.g. rotation).
    LaunchedEffect(Unit) {
        if (isLoading) {
            if (DeviceLocationFetcher.hasLocationPermission(context)) {
                onResume()
            } else {
                onPermissionMissing()
            }
        }
    }
}

/**
 * Shared Material 3 button that triggers GPS coordinate capture with inline
 * loading and error feedback.
 */
@Composable
fun UseCurrentLocationButton(
    state: CurrentLocationRequesterState,
    enabled: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        OutlinedButton(
            onClick = state.requestLocation,
            enabled = enabled && !state.isLoading,
            modifier = Modifier.fillMaxWidth().testTag(testTag),
        ) {
            if (state.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(Spacing.l),
                    strokeWidth = Spacing.xs / 2,
                )
                Spacer(Modifier.width(Spacing.s))
                Text(stringResource(R.string.location_fetching))
            } else {
                Icon(
                    imageVector = Icons.Default.MyLocation,
                    contentDescription = null,
                    modifier = Modifier.size(Spacing.l),
                )
                Spacer(Modifier.width(Spacing.s))
                Text(stringResource(R.string.location_use_current_action))
            }
        }
        state.error?.let { error ->
            Text(
                text = stringResource(error.messageRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("${testTag}_error"),
            )
        }
    }
}
