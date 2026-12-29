package com.mytuin.gardenplanner.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mytuin.gardenplanner.data.entities.ExperimentLinkEntity
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentLinkType
import kotlinx.coroutines.flow.Flow

@Dao
interface ExperimentLinkDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(link: ExperimentLinkEntity)

    @Query("SELECT * FROM experiment_link WHERE experiment_id = :experimentId ORDER BY linked_type ASC, linked_id ASC")
    fun observeForExperiment(experimentId: String): Flow<List<ExperimentLinkEntity>>

    @Query(
        """
        SELECT el.* FROM experiment_link el
        INNER JOIN experiment e ON e.id = el.experiment_id
        WHERE e.garden_id = :gardenId
        ORDER BY el.experiment_id ASC, el.linked_type ASC, el.linked_id ASC
        """,
    )
    fun observeForGarden(gardenId: String): Flow<List<ExperimentLinkEntity>>

    @Query(
        "SELECT * FROM experiment_link WHERE linked_type = :linkedType AND linked_id = :linkedId " +
            "ORDER BY experiment_id ASC",
    )
    suspend fun getByLinkedRef(
        linkedType: ExperimentLinkType,
        linkedId: String,
    ): List<ExperimentLinkEntity>

    @Query(
        "SELECT * FROM experiment_link WHERE linked_type = :linkedType AND linked_id IN (:linkedIds) " +
            "ORDER BY experiment_id ASC, linked_id ASC",
    )
    suspend fun getByLinkedRefs(
        linkedType: ExperimentLinkType,
        linkedIds: List<String>,
    ): List<ExperimentLinkEntity>

    @Query(
        """
        DELETE FROM experiment_link
        WHERE experiment_id = :experimentId
          AND linked_type = :linkedType
          AND linked_id = :linkedId
        """,
    )
    suspend fun delete(
        experimentId: String,
        linkedType: ExperimentLinkType,
        linkedId: String,
    )
}
