package com.mytuin.gardenplanner.ui.weather

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.data.weather.OpenMeteoWeatherClient
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.evaluateLocationCompleteness
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.model.weather.WeatherSnapshot
import com.mytuin.gardenplanner.domain.repository.ActiveGardenRepository
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.GardenRepository
import com.mytuin.gardenplanner.domain.repository.PlantInstanceRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.repository.WeatherCacheRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.weather.WeatherAlert
import com.mytuin.gardenplanner.domain.weather.WeatherAlertEvaluator
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

data class WeatherCardUiState(
    val enabled: Boolean = false,
    val hasCoordinates: Boolean = false,
    val isRefreshing: Boolean = false,
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    val snapshot: WeatherSnapshot? = null,
    val alerts: List<WeatherAlert> = emptyList(),
    val errorRes: Int? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class WeatherCardViewModel
    @Inject
    constructor(
        activeGardenRepository: ActiveGardenRepository,
        gardenRepository: GardenRepository,
        displayPreferencesRepository: DisplayPreferencesRepository,
        private val weatherCacheRepository: WeatherCacheRepository,
        private val weatherClient: OpenMeteoWeatherClient,
        private val plantInstanceRepository: PlantInstanceRepository,
        private val plantRepository: PlantRepository,
        private val clock: Clock,
    ) : ViewModel() {
        private val _isRefreshing = MutableStateFlow(false)
        private val _errorRes = MutableStateFlow<Int?>(null)

        private var activeGarden: Garden? = null
        private var lastAttemptedKey: AutoFetchKey? = null

        private val _uiState = MutableStateFlow(WeatherCardUiState())
        val uiState: StateFlow<WeatherCardUiState> = _uiState.asStateFlow()

        init {
            val gardenFlow =
                activeGardenRepository.activeGardenId.flatMapLatest { id ->
                    if (id.isNullOrBlank()) flowOf(null) else gardenRepository.observeGarden(id)
                }

            val autoFetchTargetFlow =
                combine(gardenFlow, displayPreferencesRepository.preferences) { garden, prefs ->
                    garden to prefs.weatherEnabled
                }.flatMapLatest { (garden, enabled) ->
                    if (!enabled || garden == null || !garden.evaluateLocationCompleteness().hasValidCoordinates) {
                        flowOf(null)
                    } else {
                        val lat = OpenMeteoWeatherClient.roundCoordinate(requireNotNull(garden.latitude))
                        val lon = OpenMeteoWeatherClient.roundCoordinate(requireNotNull(garden.longitude))
                        weatherCacheRepository.observeForGarden(garden.id).combine(flowOf(AutoFetchKey(garden.id, lat, lon))) { snap, key ->
                            key to snap
                        }
                    }
                }.distinctUntilChanged()

            viewModelScope.launch {
                autoFetchTargetFlow.collect { target ->
                    if (target == null) {
                        lastAttemptedKey = null
                        return@collect
                    }
                    val (key, snapshot) = target
                    val coordsChanged =
                        snapshot != null &&
                            (
                                OpenMeteoWeatherClient.roundCoordinate(snapshot.latitude) != key.roundedLat ||
                                    OpenMeteoWeatherClient.roundCoordinate(snapshot.longitude) != key.roundedLon
                            )
                    val isStale = snapshot == null || coordsChanged || (clock.nowMillis() - snapshot.fetchedAtMillis) > CACHE_TTL_MILLIS
                    if (isStale && lastAttemptedKey != key) {
                        lastAttemptedKey = key
                        refreshWeather()
                    }
                }
            }

            viewModelScope.launch {
                combine(
                    gardenFlow,
                    displayPreferencesRepository.preferences,
                    _isRefreshing,
                    _errorRes,
                ) { garden, prefs, refreshing, err ->
                    Tuple4(garden, prefs.weatherEnabled, prefs.unitSystem, Pair(refreshing, err))
                }.flatMapLatest { (garden, enabled, unitSystem, flags) ->
                    activeGarden = garden
                    if (!enabled || garden == null) {
                        flowOf(WeatherCardUiState(enabled = false, unitSystem = unitSystem))
                    } else {
                        val hasCoords = garden.evaluateLocationCompleteness().hasValidCoordinates
                        val zoneId = garden.resolvedZoneId()
                        combine(
                            weatherCacheRepository.observeForGarden(garden.id),
                            plantInstanceRepository.observePlantInstancesInGarden(garden.id),
                            plantRepository.observePlants(),
                        ) { snapshot, instances, plants ->
                            val plantById = plants.associateBy { it.id }
                            val activePlants =
                                instances
                                    .asSequence()
                                    .filter { it.status == RecordStatus.ACTIVE }
                                    .map { it.plantId }
                                    .distinct()
                                    .mapNotNull { plantById[it] }
                                    .toList()
                            val today = Instant.ofEpochMilli(clock.nowMillis()).atZone(zoneId).toLocalDate()
                            val alerts =
                                if (snapshot != null) {
                                    WeatherAlertEvaluator.evaluate(snapshot, activePlants, today)
                                } else {
                                    emptyList()
                                }
                            WeatherCardUiState(
                                enabled = true,
                                hasCoordinates = hasCoords,
                                isRefreshing = flags.first,
                                unitSystem = unitSystem,
                                snapshot = snapshot,
                                alerts = alerts,
                                errorRes = flags.second,
                            )
                        }
                    }
                }.collect { _uiState.value = it }
            }
        }

        fun refreshWeather() {
            val garden = activeGarden ?: return
            val lat = garden.latitude
            val lon = garden.longitude
            if (lat == null || lon == null || !garden.evaluateLocationCompleteness().hasValidCoordinates) return
            if (_isRefreshing.value) return
            viewModelScope.launch {
                _isRefreshing.value = true
                _errorRes.value = null
                try {
                    val snapshot = weatherClient.fetchForecast(garden.id, lat, lon, clock.nowMillis())
                    weatherCacheRepository.save(snapshot)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: IOException) {
                    Log.w(TAG, "Weather refresh failed (offline or HTTP error)", e)
                    _errorRes.value = R.string.weather_error_offline
                } catch (e: Exception) {
                    Log.w(TAG, "Weather refresh parse error", e)
                    _errorRes.value = R.string.weather_error_offline
                } finally {
                    _isRefreshing.value = false
                }
            }
        }

        private data class AutoFetchKey(
            val gardenId: String,
            val roundedLat: Double,
            val roundedLon: Double,
        )

        private data class Tuple4<A, B, C, D>(
            val a: A,
            val b: B,
            val c: C,
            val d: D,
        )

        private companion object {
            const val TAG = "WeatherCardVM"
            const val CACHE_TTL_MILLIS = 3 * 60 * 60 * 1000L
        }
    }
