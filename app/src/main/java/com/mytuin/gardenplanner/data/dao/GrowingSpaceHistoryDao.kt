package com.mytuin.gardenplanner.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.mytuin.gardenplanner.data.entities.GrowingSpaceHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GrowingSpaceHistoryDao {
    @Insert
    suspend fun insert(history: GrowingSpaceHistoryEntity)

    @Query("SELECT * FROM growing_space_history WHERE id = :id")
    suspend fun getById(id: String): GrowingSpaceHistoryEntity?

    @Query(
        """
        SELECT * FROM growing_space_history
        WHERE growing_space_id = :growingSpaceId
        ORDER BY valid_from DESC, valid_to DESC, id DESC
        """,
    )
    fun observeForSpace(growingSpaceId: String): Flow<List<GrowingSpaceHistoryEntity>>

    @Query(
        """
        SELECT * FROM growing_space_history
        WHERE growing_space_id = :growingSpaceId
        ORDER BY valid_from DESC, valid_to DESC, id DESC
        """,
    )
    suspend fun getForSpace(growingSpaceId: String): List<GrowingSpaceHistoryEntity>

    @Query(
        """
        SELECT * FROM growing_space_history
        WHERE growing_space_id = :growingSpaceId
        ORDER BY valid_from DESC, valid_to DESC, id DESC
        LIMIT 1
        """,
    )
    suspend fun getLatestForSpace(growingSpaceId: String): GrowingSpaceHistoryEntity?

    @Query(
        """
        SELECT * FROM growing_space_history
        WHERE growing_space_id = :growingSpaceId
          AND valid_from <= :atMillis
          AND valid_to > :atMillis
        ORDER BY valid_to DESC, valid_from DESC, id DESC
        LIMIT 1
        """,
    )
    suspend fun getAsOf(
        growingSpaceId: String,
        atMillis: Long,
    ): GrowingSpaceHistoryEntity?

    @Query(
        """
        SELECT h.* FROM growing_space_history h
        INNER JOIN growing_space gs ON gs.id = h.growing_space_id
        WHERE gs.garden_id = :gardenId
        ORDER BY h.valid_from DESC, h.valid_to DESC, h.id DESC
        """,
    )
    suspend fun getForGarden(gardenId: String): List<GrowingSpaceHistoryEntity>

    @Query("DELETE FROM growing_space_history WHERE id = :id")
    suspend fun deleteById(id: String)
}
