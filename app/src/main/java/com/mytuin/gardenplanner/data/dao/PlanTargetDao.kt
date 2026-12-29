package com.mytuin.gardenplanner.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mytuin.gardenplanner.data.entities.PlanTargetEntity
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import kotlinx.coroutines.flow.Flow

/**
 * PlanTarget has no stable id; its identity is the composite primary
 * key (plan_id, target_type, target_id). Insert uses REPLACE so
 * re-adding the same target updates notes rather than raising a
 * constraint error. Because REPLACE deletes-then-inserts, the
 * repository's addTarget reads the prior completed_at first and
 * includes it in the new row, preserving the completion state.
 */
@Dao
interface PlanTargetDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(target: PlanTargetEntity)

    @Query("SELECT * FROM plan_target WHERE plan_id = :planId ORDER BY target_type ASC, target_id ASC")
    fun observeForPlan(planId: String): Flow<List<PlanTargetEntity>>

    @Query("SELECT COUNT(*) FROM plan_target WHERE plan_id = :planId")
    suspend fun countForPlan(planId: String): Int

    @Query(
        """
        SELECT pt.* FROM plan_target pt
        INNER JOIN `plan` p ON pt.plan_id = p.id
        WHERE p.garden_id = :gardenId
        ORDER BY pt.plan_id ASC, pt.target_type ASC, pt.target_id ASC
        """,
    )
    fun observeForGarden(gardenId: String): Flow<List<PlanTargetEntity>>

    @Query(
        """
        SELECT * FROM plan_target
        WHERE plan_id = :planId
          AND target_type = :targetType
          AND target_id = :targetId
        """,
    )
    suspend fun get(
        planId: String,
        targetType: PlanTargetType,
        targetId: String,
    ): PlanTargetEntity?

    @Query(
        """
        UPDATE plan_target
        SET completed_at = :completedAt
        WHERE plan_id = :planId
          AND target_type = :targetType
          AND target_id = :targetId
        """,
    )
    suspend fun markCompleted(
        planId: String,
        targetType: PlanTargetType,
        targetId: String,
        completedAt: Long,
    ): Int

    @Query(
        """
        UPDATE plan_target
        SET completed_at = NULL
        WHERE plan_id = :planId
          AND target_type = :targetType
          AND target_id = :targetId
        """,
    )
    suspend fun clearCompleted(
        planId: String,
        targetType: PlanTargetType,
        targetId: String,
    ): Int

    @Query(
        """
        DELETE FROM plan_target
        WHERE plan_id = :planId
          AND target_type = :targetType
          AND target_id = :targetId
        """,
    )
    suspend fun delete(
        planId: String,
        targetType: PlanTargetType,
        targetId: String,
    )
}
