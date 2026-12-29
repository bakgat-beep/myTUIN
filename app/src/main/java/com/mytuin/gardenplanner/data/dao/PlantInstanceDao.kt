package com.mytuin.gardenplanner.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.mytuin.gardenplanner.data.entities.PlantInstanceEntity
import com.mytuin.gardenplanner.domain.vocabulary.GeometryType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface PlantInstanceDao {
    @Insert
    suspend fun insert(plantInstance: PlantInstanceEntity)

    @Query("SELECT * FROM plant_instance WHERE id = :id")
    suspend fun getById(id: String): PlantInstanceEntity?

    @Query("SELECT id FROM plant_instance WHERE id IN (:ids)")
    suspend fun getExistingIds(ids: List<String>): List<String>

    @Query("SELECT * FROM plant_instance WHERE id = :id")
    fun observeById(id: String): Flow<PlantInstanceEntity?>

    @Query(
        """
    SELECT * FROM plant_instance
    WHERE garden_id = :gardenId AND status != 'archived'
    ORDER BY name
    """,
    )
    fun observeActiveForGarden(gardenId: String): Flow<List<PlantInstanceEntity>>

    @Query(
        """
    SELECT * FROM plant_instance
    WHERE garden_id = :gardenId
    ORDER BY name
    """,
    )
    fun observeAllForGarden(gardenId: String): Flow<List<PlantInstanceEntity>>

    @Query(
        """
    SELECT * FROM plant_instance
    WHERE growing_space_id = :growingSpaceId AND status != 'archived'
    ORDER BY name
    """,
    )
    fun observeActiveForGrowingSpace(growingSpaceId: String): Flow<List<PlantInstanceEntity>>

    @Query(
        """
    SELECT * FROM plant_instance
    WHERE growing_space_id = :growingSpaceId
    ORDER BY name
    """,
    )
    fun observeAllForGrowingSpace(growingSpaceId: String): Flow<List<PlantInstanceEntity>>

    @Query(
        """
        UPDATE plant_instance
        SET status = :status,
            updated_at = :updatedAt
        WHERE id = :id
        """,
    )
    suspend fun updateStatus(
        id: String,
        status: RecordStatus,
        updatedAt: Long,
    ): Int

    @Query(
        """
        UPDATE plant_instance
        SET lifecycle = :lifecycle,
            updated_at = :updatedAt
        WHERE id = :id
        """,
    )
    suspend fun updateLifecycle(
        id: String,
        lifecycle: com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle,
        updatedAt: Long,
    ): Int

    /**
     * Updates all three location fields. H4: passing all four
     * location parameters as null clears the location.
     */
    @Query(
        """
        UPDATE plant_instance
        SET growing_space_id = :growingSpaceId,
            spatial_object_id = :spatialObjectId,
            geometry_type = :geometryType,
            geometry_data = :geometryData,
            updated_at = :updatedAt
        WHERE id = :id
        """,
    )
    suspend fun updateLocation(
        id: String,
        growingSpaceId: String?,
        spatialObjectId: String?,
        geometryType: GeometryType?,
        geometryData: String?,
        updatedAt: Long,
    ): Int

    @Suppress("LongParameterList")
    @Query(
        """
        UPDATE plant_instance
        SET name = :name,
            quantity = :quantity,
            cultivar_id = :cultivarId,
            planned_date_epoch_day = :plannedEpochDay,
            planned_date_time_of_day_millis = :plannedTimeOfDayMillis,
            planted_date_epoch_day = :plantedEpochDay,
            planted_date_time_of_day_millis = :plantedTimeOfDayMillis,
            planting_stock = :plantingStock,
            notes = :notes,
            icon_key = :iconKey,
            updated_at = :updatedAt
        WHERE id = :id
        """,
    )
    suspend fun updateDetails(
        id: String,
        name: String?,
        quantity: Int?,
        cultivarId: String?,
        plannedEpochDay: Int?,
        plannedTimeOfDayMillis: Int?,
        plantedEpochDay: Int?,
        plantedTimeOfDayMillis: Int?,
        plantingStock: com.mytuin.gardenplanner.domain.vocabulary.PlantingStockType?,
        notes: String?,
        iconKey: String? = null,
        updatedAt: Long,
    ): Int
}
