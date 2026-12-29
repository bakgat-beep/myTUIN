package com.mytuin.gardenplanner.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mytuin.gardenplanner.data.entities.WeatherCacheEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WeatherCacheDao {
    @Query("SELECT * FROM weather_cache WHERE garden_id = :gardenId LIMIT 1")
    fun observeForGarden(gardenId: String): Flow<WeatherCacheEntity?>

    @Query("SELECT * FROM weather_cache WHERE garden_id = :gardenId LIMIT 1")
    suspend fun getForGarden(gardenId: String): WeatherCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WeatherCacheEntity)

    @Query("DELETE FROM weather_cache WHERE garden_id = :gardenId")
    suspend fun deleteForGarden(gardenId: String)

    @Query("DELETE FROM weather_cache")
    suspend fun clearAll()
}
