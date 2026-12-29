package com.mytuin.gardenplanner.domain.repository

import com.mytuin.gardenplanner.domain.model.weather.WeatherSnapshot
import kotlinx.coroutines.flow.Flow

interface WeatherCacheRepository {
    fun observeForGarden(gardenId: String): Flow<WeatherSnapshot?>

    suspend fun getForGarden(gardenId: String): WeatherSnapshot?

    suspend fun save(snapshot: WeatherSnapshot)

    suspend fun deleteForGarden(gardenId: String)

    suspend fun clearAll()
}
