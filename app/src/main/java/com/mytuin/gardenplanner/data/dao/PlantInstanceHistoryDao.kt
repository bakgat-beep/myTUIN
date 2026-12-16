package com.mytuin.gardenplanner.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.mytuin.gardenplanner.data.entities.PlantInstanceHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlantInstanceHistoryDao {
    @Insert
    suspend fun insert(history: PlantInstanceHistoryEntity)

    @Query("SELECT * FROM plant_instance_history WHERE id = :id")
    suspend fun getById(id: String): PlantInstanceHistoryEntity?

    @Query(
        """
        SELECT * FROM plant_instance_history
        WHERE plant_instance_id = :plantInstanceId
        ORDER BY valid_from DESC, valid_to DESC, id DESC
        """,
    )
    fun observeForInstance(plantInstanceId: String): Flow<List<PlantInstanceHistoryEntity>>

    @Query(
        """
        SELECT * FROM plant_instance_history
        WHERE plant_instance_id = :plantInstanceId
        ORDER BY valid_from DESC, valid_to DESC, id DESC
        """,
    )
    suspend fun getForInstance(plantInstanceId: String): List<PlantInstanceHistoryEntity>

    @Query(
        """
        SELECT * FROM plant_instance_history
        WHERE plant_instance_id = :plantInstanceId
        ORDER BY valid_from DESC, valid_to DESC, id DESC
        LIMIT 1
        """,
    )
    suspend fun getLatestForInstance(plantInstanceId: String): PlantInstanceHistoryEntity?

    @Query(
        """
        SELECT * FROM plant_instance_history
        WHERE plant_instance_id = :plantInstanceId
          AND valid_from <= :atMillis
          AND valid_to > :atMillis
        ORDER BY valid_to DESC, valid_from DESC, id DESC
        LIMIT 1
        """,
    )
    suspend fun getAsOf(
        plantInstanceId: String,
        atMillis: Long,
    ): PlantInstanceHistoryEntity?

    @Query(
        """
        SELECT * FROM plant_instance_history
        WHERE growing_space_id = :growingSpaceId
        ORDER BY valid_from DESC, valid_to DESC, id DESC
        """,
    )
    suspend fun getForSpace(growingSpaceId: String): List<PlantInstanceHistoryEntity>

    @Query(
        """
        SELECT h.* FROM plant_instance_history h
        INNER JOIN plant_instance pi ON pi.id = h.plant_instance_id
        WHERE pi.garden_id = :gardenId
        ORDER BY h.valid_from DESC, h.valid_to DESC, h.id DESC
        """,
    )
    suspend fun getForGarden(gardenId: String): List<PlantInstanceHistoryEntity>
}
