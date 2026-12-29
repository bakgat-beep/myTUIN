package com.mytuin.gardenplanner.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.mytuin.gardenplanner.data.entities.PlantAliasEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlantAliasDao {
    @Insert
    suspend fun insert(alias: PlantAliasEntity)

    @Upsert
    suspend fun upsert(alias: PlantAliasEntity)

    @Query("DELETE FROM plant_alias WHERE plant_id = :plantId")
    suspend fun deleteForPlant(plantId: String)

    @Transaction
    suspend fun replaceForPlant(
        plantId: String,
        aliases: List<PlantAliasEntity>,
    ) {
        deleteForPlant(plantId)
        aliases.forEach { upsert(it) }
    }

    @Query("SELECT * FROM plant_alias WHERE plant_id = :plantId ORDER BY alias ASC, id ASC")
    suspend fun getForPlant(plantId: String): List<PlantAliasEntity>

    @Query("SELECT * FROM plant_alias WHERE plant_id = :plantId ORDER BY alias ASC, id ASC")
    fun observeForPlant(plantId: String): Flow<List<PlantAliasEntity>>

    @Query("SELECT * FROM plant_alias ORDER BY plant_id ASC, alias ASC, id ASC")
    fun observeAll(): Flow<List<PlantAliasEntity>>

    @Query("SELECT * FROM plant_alias ORDER BY plant_id ASC, alias ASC, id ASC")
    suspend fun getAll(): List<PlantAliasEntity>
}
