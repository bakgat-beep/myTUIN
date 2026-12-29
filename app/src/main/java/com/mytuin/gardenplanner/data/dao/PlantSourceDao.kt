package com.mytuin.gardenplanner.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.mytuin.gardenplanner.data.entities.PlantSourceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlantSourceDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(link: PlantSourceEntity)

    @Query("SELECT * FROM plant_source WHERE plant_id = :plantId ORDER BY source_id ASC, source_relationship ASC")
    fun observeForPlant(plantId: String): Flow<List<PlantSourceEntity>>

    @Query("SELECT * FROM plant_source WHERE source_id = :sourceId ORDER BY plant_id ASC, source_relationship ASC")
    suspend fun getForSource(sourceId: String): List<PlantSourceEntity>

    @Query("SELECT * FROM plant_source ORDER BY plant_id ASC, source_id ASC, source_relationship ASC")
    suspend fun getAll(): List<PlantSourceEntity>

    @Query("DELETE FROM plant_source WHERE plant_id = :plantId")
    suspend fun deleteForPlant(plantId: String)

    @Transaction
    suspend fun replaceForPlant(
        plantId: String,
        sources: List<PlantSourceEntity>,
    ) {
        deleteForPlant(plantId)
        sources.forEach { upsert(it) }
    }
}
