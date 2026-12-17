package com.mytuin.gardenplanner.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.mytuin.gardenplanner.data.entities.PlantRelationshipEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlantRelationshipDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(relationship: PlantRelationshipEntity)

    @Query("SELECT * FROM plant_relationship WHERE plant_id = :plantId")
    fun observeForPlant(plantId: String): Flow<List<PlantRelationshipEntity>>

    @Query("SELECT * FROM plant_relationship WHERE source_id = :sourceId")
    suspend fun getForSource(sourceId: String): List<PlantRelationshipEntity>

    @Query("SELECT * FROM plant_relationship")
    suspend fun getAll(): List<PlantRelationshipEntity>

    @Query("SELECT * FROM plant_relationship")
    fun observeAll(): Flow<List<PlantRelationshipEntity>>

    @Query("DELETE FROM plant_relationship WHERE plant_id = :plantId")
    suspend fun deleteForPlant(plantId: String)

    @Transaction
    suspend fun replaceForPlant(
        plantId: String,
        relationships: List<PlantRelationshipEntity>,
    ) {
        deleteForPlant(plantId)
        relationships.forEach { upsert(it) }
    }
}
