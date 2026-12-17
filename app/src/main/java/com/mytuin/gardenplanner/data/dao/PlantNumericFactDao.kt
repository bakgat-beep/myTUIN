package com.mytuin.gardenplanner.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.mytuin.gardenplanner.data.entities.PlantNumericFactEntity
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import kotlinx.coroutines.flow.Flow

@Dao
interface PlantNumericFactDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(fact: PlantNumericFactEntity)

    @Query("DELETE FROM plant_numeric_fact WHERE plant_id = :plantId AND fact_kind = :factKind")
    suspend fun deleteForPlantByKind(
        plantId: String,
        factKind: PlantNumericFactKind,
    )

    @Query("SELECT * FROM plant_numeric_fact WHERE plant_id = :plantId")
    fun observeForPlant(plantId: String): Flow<List<PlantNumericFactEntity>>

    @Query("SELECT * FROM plant_numeric_fact")
    suspend fun getAll(): List<PlantNumericFactEntity>

    @Query("SELECT * FROM plant_numeric_fact")
    fun observeAll(): Flow<List<PlantNumericFactEntity>>

    @Query("DELETE FROM plant_numeric_fact WHERE plant_id = :plantId")
    suspend fun deleteForPlant(plantId: String)

    @Transaction
    suspend fun replaceForPlant(
        plantId: String,
        facts: List<PlantNumericFactEntity>,
    ) {
        deleteForPlant(plantId)
        facts.forEach { upsert(it) }
    }
}
