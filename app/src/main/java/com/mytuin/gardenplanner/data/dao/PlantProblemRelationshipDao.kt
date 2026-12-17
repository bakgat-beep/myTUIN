package com.mytuin.gardenplanner.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.mytuin.gardenplanner.data.entities.PlantProblemRelationshipEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlantProblemRelationshipDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(relationship: PlantProblemRelationshipEntity)

    @Query("SELECT * FROM plant_problem_relationship WHERE plant_id = :plantId")
    fun observeForPlant(plantId: String): Flow<List<PlantProblemRelationshipEntity>>

    @Query("SELECT * FROM plant_problem_relationship WHERE source_id = :sourceId")
    suspend fun getForSource(sourceId: String): List<PlantProblemRelationshipEntity>

    @Query("SELECT * FROM plant_problem_relationship")
    suspend fun getAll(): List<PlantProblemRelationshipEntity>

    @Query("SELECT * FROM plant_problem_relationship")
    fun observeAll(): Flow<List<PlantProblemRelationshipEntity>>

    @Query("DELETE FROM plant_problem_relationship WHERE plant_id = :plantId")
    suspend fun deleteForPlant(plantId: String)

    @Transaction
    suspend fun replaceForPlant(
        plantId: String,
        relationships: List<PlantProblemRelationshipEntity>,
    ) {
        deleteForPlant(plantId)
        relationships.forEach { upsert(it) }
    }
}
