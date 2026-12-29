package com.mytuin.gardenplanner.data.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.mytuin.gardenplanner.data.entities.CultivarOverrideEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CultivarOverrideDao {
    @Upsert
    suspend fun upsert(override: CultivarOverrideEntity)

    @Query("SELECT * FROM cultivar_override WHERE cultivar_id = :cultivarId")
    suspend fun getByCultivarId(cultivarId: String): CultivarOverrideEntity?

    @Query("SELECT * FROM cultivar_override WHERE cultivar_id = :cultivarId")
    fun observeForCultivar(cultivarId: String): Flow<CultivarOverrideEntity?>

    @Query(
        """
        SELECT o.* FROM cultivar_override o
        INNER JOIN cultivar c ON o.cultivar_id = c.id
        WHERE c.plant_id = :plantId
        ORDER BY o.cultivar_id ASC
        """,
    )
    fun observeForPlant(plantId: String): Flow<List<CultivarOverrideEntity>>

    @Query("SELECT * FROM cultivar_override ORDER BY cultivar_id ASC")
    fun observeAll(): Flow<List<CultivarOverrideEntity>>

    @Query("SELECT * FROM cultivar_override ORDER BY cultivar_id ASC")
    suspend fun getAll(): List<CultivarOverrideEntity>
}
