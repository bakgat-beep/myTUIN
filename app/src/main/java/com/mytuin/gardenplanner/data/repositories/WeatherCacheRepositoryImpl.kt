package com.mytuin.gardenplanner.data.repositories

import com.mytuin.gardenplanner.data.dao.WeatherCacheDao
import com.mytuin.gardenplanner.data.entities.WeatherCacheEntity
import com.mytuin.gardenplanner.domain.model.weather.DailyWeatherForecast
import com.mytuin.gardenplanner.domain.model.weather.WeatherSnapshot
import com.mytuin.gardenplanner.domain.repository.WeatherCacheRepository
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

class WeatherCacheRepositoryImpl
    @Inject
    constructor(
        private val dao: WeatherCacheDao,
    ) : WeatherCacheRepository {
        override fun observeForGarden(gardenId: String): Flow<WeatherSnapshot?> =
            dao.observeForGarden(gardenId).map { entity -> entity?.toDomain() }

        override suspend fun getForGarden(gardenId: String): WeatherSnapshot? = dao.getForGarden(gardenId)?.toDomain()

        override suspend fun save(snapshot: WeatherSnapshot) {
            dao.upsert(snapshot.toEntity())
        }

        override suspend fun deleteForGarden(gardenId: String) = dao.deleteForGarden(gardenId)

        override suspend fun clearAll() = dao.clearAll()
    }

internal fun WeatherSnapshot.toEntity(): WeatherCacheEntity {
    val array = JSONArray()
    daily.forEach { day ->
        val obj =
            JSONObject()
                .put("date", day.date.toString())
                .put("tempMinC", day.tempMinC)
                .put("tempMaxC", day.tempMaxC)
        day.precipitationMm?.let { obj.put("precipitationMm", it) }
        day.precipitationProbabilityPercent?.let { obj.put("precipitationProb", it) }
        day.soilTempC?.let { obj.put("soilTempC", it) }
        day.soilMoistureFraction?.let { obj.put("soilMoisture", it) }
        array.put(obj)
    }
    return WeatherCacheEntity(
        garden_id = gardenId,
        fetched_at = fetchedAtMillis,
        latitude = latitude,
        longitude = longitude,
        forecast_json = array.toString(),
        attribution = attribution,
    )
}

internal fun WeatherCacheEntity.toDomain(): WeatherSnapshot? =
    runCatching {
        val array = JSONArray(forecast_json)
        val days = ArrayList<DailyWeatherForecast>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            days +=
                DailyWeatherForecast(
                    date = LocalDate.parse(obj.getString("date")),
                    tempMinC = obj.getDouble("tempMinC"),
                    tempMaxC = obj.getDouble("tempMaxC"),
                    precipitationMm =
                        if (obj.has("precipitationMm") && !obj.isNull("precipitationMm")) {
                            obj.optDouble("precipitationMm", Double.NaN).takeIf { it.isFinite() }
                        } else {
                            null
                        },
                    precipitationProbabilityPercent =
                        if (obj.has("precipitationProb") && !obj.isNull("precipitationProb")) {
                            obj.optDouble("precipitationProb", Double.NaN).takeIf { it.isFinite() }?.toInt()
                        } else {
                            null
                        },
                    soilTempC = if (obj.has("soilTempC") && !obj.isNull("soilTempC")) obj.getDouble("soilTempC") else null,
                    soilMoistureFraction =
                        if (obj.has("soilMoisture") && !obj.isNull("soilMoisture")) obj.getDouble("soilMoisture") else null,
                )
        }
        WeatherSnapshot(
            gardenId = garden_id,
            fetchedAtMillis = fetched_at,
            latitude = latitude,
            longitude = longitude,
            daily = days,
            attribution = attribution,
        )
    }.getOrNull()
