package com.mytuin.gardenplanner.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.mytuin.gardenplanner.data.entities.ActivityEntity
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface ActivityDao {
    @Insert
    suspend fun insert(activity: ActivityEntity)

    @Update
    suspend fun update(activity: ActivityEntity): Int

    @Query("SELECT * FROM activity WHERE id = :id")
    suspend fun getById(id: String): ActivityEntity?

    @Query("SELECT * FROM activity WHERE id = :id")
    fun observeById(id: String): Flow<ActivityEntity?>

    @Query(
        """
    SELECT * FROM activity
    WHERE garden_id = :gardenId
      AND (status IS NULL OR status != 'archived')
    ORDER BY occurred_at DESC
    """,
    )
    fun observeActiveForGarden(gardenId: String): Flow<List<ActivityEntity>>

    @Query(
        """
    SELECT * FROM activity
    WHERE garden_id = :gardenId
      AND (status IS NULL OR status != 'archived')
    ORDER BY occurred_at DESC, id DESC
    LIMIT :limit
    """,
    )
    fun observeRecentActiveForGarden(
        gardenId: String,
        limit: Int,
    ): Flow<List<ActivityEntity>>

    @Query(
        """
    SELECT * FROM activity
    WHERE garden_id = :gardenId
    ORDER BY occurred_at DESC
    """,
    )
    fun observeAllForGarden(gardenId: String): Flow<List<ActivityEntity>>

    @Query(
        """
    SELECT * FROM activity
    WHERE plant_instance_id = :plantInstanceId
      AND (status IS NULL OR status != 'archived')
    ORDER BY occurred_at DESC
    """,
    )
    fun observeActiveForPlantInstance(plantInstanceId: String): Flow<List<ActivityEntity>>

    @Query(
        """
    SELECT * FROM activity
    WHERE plant_instance_id = :plantInstanceId
    ORDER BY occurred_at DESC
    """,
    )
    fun observeAllForPlantInstance(plantInstanceId: String): Flow<List<ActivityEntity>>

    @Query(
        """
    SELECT * FROM activity
    WHERE growing_space_id = :growingSpaceId
      AND (status IS NULL OR status != 'archived')
    ORDER BY occurred_at DESC
    """,
    )
    fun observeActiveForGrowingSpace(growingSpaceId: String): Flow<List<ActivityEntity>>

    @Query(
        """
    SELECT * FROM activity
    WHERE growing_space_id = :growingSpaceId
    ORDER BY occurred_at DESC
    """,
    )
    fun observeAllForGrowingSpace(growingSpaceId: String): Flow<List<ActivityEntity>>

    @Query(
        """
    SELECT * FROM activity
    WHERE plan_id = :planId
      AND (status IS NULL OR status != 'archived')
    ORDER BY occurred_at DESC
    """,
    )
    fun observeActiveForPlan(planId: String): Flow<List<ActivityEntity>>

    @Query(
        """
    SELECT * FROM activity
    WHERE plan_id = :planId
    ORDER BY occurred_at DESC
    """,
    )
    fun observeAllForPlan(planId: String): Flow<List<ActivityEntity>>

    @Query(
        """
        UPDATE activity
        SET status = :status
        WHERE id = :id
        """,
    )
    suspend fun updateStatus(
        id: String,
        status: RecordStatus,
    ): Int

    @Query(
        """
        SELECT (
            EXISTS(SELECT 1 FROM observation WHERE activity_id = :activityId)
            OR EXISTS(SELECT 1 FROM harvest WHERE activity_id = :activityId)
            OR EXISTS(SELECT 1 FROM harvest_loss WHERE activity_id = :activityId)
        )
        """,
    )
    suspend fun hasLinkedRecords(activityId: String): Boolean
}
