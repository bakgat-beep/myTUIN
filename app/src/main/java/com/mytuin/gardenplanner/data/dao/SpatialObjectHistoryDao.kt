package com.mytuin.gardenplanner.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.mytuin.gardenplanner.data.entities.SpatialObjectHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SpatialObjectHistoryDao {
    @Insert
    suspend fun insert(history: SpatialObjectHistoryEntity)

    @Query("SELECT * FROM spatial_object_history WHERE id = :id")
    suspend fun getById(id: String): SpatialObjectHistoryEntity?

    @Query(
        """
        SELECT * FROM spatial_object_history
        WHERE spatial_object_id = :spatialObjectId
        ORDER BY valid_from DESC, valid_to DESC, id DESC
        """,
    )
    fun observeForObject(spatialObjectId: String): Flow<List<SpatialObjectHistoryEntity>>

    @Query(
        """
        SELECT * FROM spatial_object_history
        WHERE spatial_object_id = :spatialObjectId
        ORDER BY valid_from DESC, valid_to DESC, id DESC
        """,
    )
    suspend fun getForObject(spatialObjectId: String): List<SpatialObjectHistoryEntity>

    @Query(
        """
        SELECT * FROM spatial_object_history
        WHERE spatial_object_id = :spatialObjectId
        ORDER BY valid_from DESC, valid_to DESC, id DESC
        LIMIT 1
        """,
    )
    suspend fun getLatestForObject(spatialObjectId: String): SpatialObjectHistoryEntity?

    @Query(
        """
        SELECT * FROM spatial_object_history
        WHERE spatial_object_id = :spatialObjectId
          AND valid_from <= :atMillis
          AND valid_to > :atMillis
        ORDER BY valid_to DESC, valid_from DESC, id DESC
        LIMIT 1
        """,
    )
    suspend fun getAsOf(
        spatialObjectId: String,
        atMillis: Long,
    ): SpatialObjectHistoryEntity?

    @Query(
        """
        SELECT h.* FROM spatial_object_history h
        INNER JOIN spatial_object so ON so.id = h.spatial_object_id
        WHERE so.garden_id = :gardenId
        ORDER BY h.valid_from DESC, h.valid_to DESC, h.id DESC
        """,
    )
    suspend fun getForGarden(gardenId: String): List<SpatialObjectHistoryEntity>

    @Query("DELETE FROM spatial_object_history WHERE id = :id")
    suspend fun deleteById(id: String)
}
