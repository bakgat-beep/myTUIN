package com.mytuin.gardenplanner.data.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

@Entity(
    tableName = "weather_cache",
    foreignKeys = [
        ForeignKey(
            entity = GardenEntity::class,
            parentColumns = ["id"],
            childColumns = ["garden_id"],
            onDelete = ForeignKey.CASCADE,
            onUpdate = ForeignKey.RESTRICT,
        ),
    ],
)
data class WeatherCacheEntity(
    @PrimaryKey
    val garden_id: String,
    val fetched_at: Long,
    val latitude: Double,
    val longitude: Double,
    val forecast_json: String,
    val attribution: String,
)
