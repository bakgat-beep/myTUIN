package com.mytuin.gardenplanner.data.weather

import com.mytuin.gardenplanner.domain.model.weather.DailyWeatherForecast
import com.mytuin.gardenplanner.domain.model.weather.WeatherSnapshot
import com.mytuin.gardenplanner.platform.network.SharedHttpClient
import java.io.IOException
import java.time.LocalDate
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight HTTPS client for the opt-in Open-Meteo Forecast API.
 * Strictly gated by user consent (weatherEnabled == true).
 * Attribution: "Weather data by Open-Meteo.com" (CC BY 4.0, non-commercial free tier).
 */
@Singleton
class OpenMeteoWeatherClient
    @Inject
    constructor(
        private val httpClient: OkHttpClient,
    ) {
        constructor() : this(SharedHttpClient.weatherClient)

        suspend fun fetchForecast(
            gardenId: String,
            latitude: Double,
            longitude: Double,
            fetchedAtMillis: Long,
        ): WeatherSnapshot =
            withContext(Dispatchers.IO) {
                val roundedLat = roundCoordinate(latitude)
                val roundedLon = roundCoordinate(longitude)
                val url =
                    String.format(
                        Locale.ROOT,
                        "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f" +
                            "&daily=temperature_2m_max,temperature_2m_min,precipitation_sum,precipitation_probability_max" +
                            "&hourly=soil_temperature_0cm,soil_moisture_0_to_1cm&forecast_days=7&timezone=auto",
                        roundedLat,
                        roundedLon,
                    )
                val request = Request.Builder().url(url).get().build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("Weather API returned HTTP ${response.code}")
                    }
                    val body = response.body?.string() ?: throw IOException("Empty weather response")
                    parseForecastJson(gardenId, roundedLat, roundedLon, fetchedAtMillis, body)
                }
            }

        internal fun parseForecastJson(
            gardenId: String,
            latitude: Double,
            longitude: Double,
            fetchedAtMillis: Long,
            jsonText: String,
        ): WeatherSnapshot {
            val root = JSONObject(jsonText)
            val dailyObj = root.getJSONObject("daily")
            val dates = dailyObj.getJSONArray("time")
            val tempMax = dailyObj.getJSONArray("temperature_2m_max")
            val tempMin = dailyObj.getJSONArray("temperature_2m_min")
            val precipSum = dailyObj.optJSONArray("precipitation_sum")
            val precipProb = dailyObj.optJSONArray("precipitation_probability_max")

            val soilByDate = parseHourlySoilByDate(root.optJSONObject("hourly"))
            val dailyList = ArrayList<DailyWeatherForecast>(dates.length())
            for (i in 0 until dates.length()) {
                val minC = tempMin.finiteDoubleAt(i) ?: continue
                val maxC = tempMax.finiteDoubleAt(i) ?: continue
                val dateStr = dates.optString(i).takeIf { it.isNotBlank() } ?: continue
                val parsedDate = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: continue
                val soil = soilByDate[dateStr]
                val precip = precipSum.finiteDoubleAt(i)?.coerceAtLeast(0.0) ?: 0.0
                val prob =
                    if (precipProb != null && i in 0 until precipProb.length() && !precipProb.isNull(i)) {
                        precipProb.optInt(i, 0).coerceIn(0, 100)
                    } else {
                        0
                    }
                dailyList +=
                    DailyWeatherForecast(
                        date = parsedDate,
                        tempMinC = minC,
                        tempMaxC = maxC,
                        precipitationMm = precip,
                        precipitationProbabilityPercent = prob,
                        soilTempC = soil?.first,
                        soilMoistureFraction = soil?.second,
                    )
            }
            return WeatherSnapshot(
                gardenId = gardenId,
                fetchedAtMillis = fetchedAtMillis,
                latitude = latitude,
                longitude = longitude,
                daily = dailyList,
                attribution = ATTRIBUTION,
            )
        }

        private fun parseHourlySoilByDate(hourlyObj: JSONObject?): Map<String, Pair<Double?, Double?>> {
            if (hourlyObj == null) return emptyMap()
            val times = hourlyObj.optJSONArray("time") ?: return emptyMap()
            val temps = hourlyObj.optJSONArray("soil_temperature_0cm")
            val moistures = hourlyObj.optJSONArray("soil_moisture_0_to_1cm")

            val tempBuckets = mutableMapOf<String, MutableList<Double>>()
            val moistureBuckets = mutableMapOf<String, MutableList<Double>>()
            for (i in 0 until times.length()) {
                val datePart = times.optString(i).take(10)
                if (datePart.length != 10) continue
                temps.finiteDoubleAt(i)?.let { tempBuckets.getOrPut(datePart) { mutableListOf() }.add(it) }
                moistures.finiteDoubleAt(i)?.let { moistureBuckets.getOrPut(datePart) { mutableListOf() }.add(it) }
            }
            val keys = tempBuckets.keys + moistureBuckets.keys
            return keys.associateWith { key ->
                val avgTemp = tempBuckets[key]?.takeIf { it.isNotEmpty() }?.average()
                val avgMoist = moistureBuckets[key]?.takeIf { it.isNotEmpty() }?.average()
                avgTemp to avgMoist
            }
        }

        private fun JSONArray?.finiteDoubleAt(index: Int): Double? {
            if (this == null || index !in 0 until length() || isNull(index)) return null
            val v = optDouble(index, Double.NaN)
            return v.takeIf { it.isFinite() }
        }

        companion object {
            const val ATTRIBUTION: String = "Weather data by Open-Meteo.com"

            internal fun roundCoordinate(value: Double): Double = kotlin.math.round(value * 100.0) / 100.0
        }
    }
