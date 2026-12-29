package com.mytuin.gardenplanner.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.mytuin.gardenplanner.data.entities.MeasurementEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MeasurementDao {
    @Insert
    suspend fun insert(measurement: MeasurementEntity)

    @Update
    suspend fun update(measurement: MeasurementEntity): Int

    @Query("SELECT * FROM measurement WHERE id = :id")
    suspend fun getById(id: String): MeasurementEntity?

    @Query("SELECT * FROM measurement WHERE id = :id")
    fun observeById(id: String): Flow<MeasurementEntity?>

    @Query(
        """
    SELECT * FROM measurement
    WHERE garden_id = :gardenId
    ORDER BY measured_at_epoch_day DESC
    """,
    )
    fun observeForGarden(gardenId: String): Flow<List<MeasurementEntity>>

    @Query(
        """
    SELECT * FROM measurement
    WHERE garden_id = :gardenId
    ORDER BY measured_at_epoch_day DESC, created_at DESC, id DESC
    LIMIT :limit
    """,
    )
    fun observeRecentForGarden(
        gardenId: String,
        limit: Int,
    ): Flow<List<MeasurementEntity>>

    @Query(
        """
    SELECT EXISTS(
        SELECT 1 FROM measurement
        WHERE garden_id = :gardenId
          AND property IN (:properties)
    )
    """,
    )
    fun observeExistsOfPropertiesForGarden(
        gardenId: String,
        properties: List<com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty>,
    ): Flow<Boolean>

    @Query(
        """
    SELECT * FROM measurement
    WHERE plant_instance_id = :plantInstanceId
    ORDER BY measured_at_epoch_day DESC
    """,
    )
    fun observeForPlantInstance(plantInstanceId: String): Flow<List<MeasurementEntity>>

    @Query(
        """
    SELECT * FROM measurement
    WHERE growing_space_id = :growingSpaceId
    ORDER BY measured_at_epoch_day DESC
    """,
    )
    fun observeForGrowingSpace(growingSpaceId: String): Flow<List<MeasurementEntity>>

    @Query(
        """
    SELECT * FROM measurement
    WHERE source_id = :sourceId
    ORDER BY measured_at_epoch_day DESC
    """,
    )
    suspend fun getForSource(sourceId: String): List<MeasurementEntity>

    @Query(
        """
    SELECT DISTINCT growing_space_id FROM measurement
    WHERE garden_id = :gardenId
      AND growing_space_id IS NOT NULL
    """,
    )
    suspend fun getDistinctGrowingSpaceIds(gardenId: String): List<String>
}
