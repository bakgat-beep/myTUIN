package com.mytuin.gardenplanner.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import com.mytuin.gardenplanner.data.entities.CultivarEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CultivarDao {
    @Insert
    suspend fun insert(cultivar: CultivarEntity)

    @Upsert
    suspend fun upsert(cultivar: CultivarEntity)

    @Query("SELECT * FROM cultivar WHERE id = :id")
    suspend fun getById(id: String): CultivarEntity?

    @Query("SELECT * FROM cultivar WHERE plant_id = :plantId ORDER BY name ASC, id ASC")
    suspend fun getForPlant(plantId: String): List<CultivarEntity>

    @Query("SELECT * FROM cultivar WHERE plant_id = :plantId ORDER BY name ASC, id ASC")
    fun observeForPlant(plantId: String): Flow<List<CultivarEntity>>

    @Query(
        """
        SELECT * FROM cultivar
        WHERE plant_id = :plantId
          AND name = :name COLLATE NOCASE
          AND id != :excludeId
        LIMIT 1
        """,
    )
    suspend fun findByPlantAndNameIgnoreCase(
        plantId: String,
        name: String,
        excludeId: String = "",
    ): CultivarEntity?

    @Query("SELECT * FROM cultivar ORDER BY plant_id ASC, name ASC, id ASC")
    suspend fun getAll(): List<CultivarEntity>

    @Query("SELECT * FROM cultivar ORDER BY plant_id ASC, name ASC, id ASC")
    fun observeAll(): Flow<List<CultivarEntity>>
}
