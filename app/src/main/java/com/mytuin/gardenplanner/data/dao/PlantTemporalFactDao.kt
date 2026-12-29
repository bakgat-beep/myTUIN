package com.mytuin.gardenplanner.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.mytuin.gardenplanner.data.entities.PlantTemporalFactEntity
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind
import kotlinx.coroutines.flow.Flow

@Dao
interface PlantTemporalFactDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(fact: PlantTemporalFactEntity)

    @Query("DELETE FROM plant_temporal_fact WHERE plant_id = :plantId AND fact_kind = :factKind")
    suspend fun deleteForPlantByKind(
        plantId: String,
        factKind: PlantTemporalFactKind,
    )

    @Query("SELECT * FROM plant_temporal_fact WHERE plant_id = :plantId ORDER BY fact_kind ASC, hemisphere ASC, start_month ASC")
    fun observeForPlant(plantId: String): Flow<List<PlantTemporalFactEntity>>

    @Query("SELECT * FROM plant_temporal_fact ORDER BY plant_id ASC, fact_kind ASC, hemisphere ASC, start_month ASC")
    suspend fun getAll(): List<PlantTemporalFactEntity>

    @Query("SELECT * FROM plant_temporal_fact ORDER BY plant_id ASC, fact_kind ASC, hemisphere ASC, start_month ASC")
    fun observeAll(): Flow<List<PlantTemporalFactEntity>>

    @Query("DELETE FROM plant_temporal_fact WHERE plant_id = :plantId")
    suspend fun deleteForPlant(plantId: String)

    @Transaction
    suspend fun replaceForPlant(
        plantId: String,
        facts: List<PlantTemporalFactEntity>,
    ) {
        deleteForPlant(plantId)
        facts.forEach { upsert(it) }
    }
}
