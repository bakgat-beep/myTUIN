package com.mytuin.gardenplanner.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.mytuin.gardenplanner.data.entities.PlantMultiValueEntity
import com.mytuin.gardenplanner.domain.vocabulary.PlantMultiValueKind
import kotlinx.coroutines.flow.Flow

/**
 * Insert uses REPLACE so re-adding the same (plant_id, kind,
 * value_id) triple updates notes rather than raising a constraint
 * error. Nothing references plant_multi_value rows via FK, so
 * REPLACE is safe.
 */
@Dao
interface PlantMultiValueDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: PlantMultiValueEntity)

    @Query("SELECT * FROM plant_multi_value WHERE plant_id = :plantId ORDER BY kind ASC, value_id ASC")
    fun observeForPlant(plantId: String): Flow<List<PlantMultiValueEntity>>

    @Query(
        """
        SELECT * FROM plant_multi_value
        WHERE plant_id = :plantId AND kind = :kind
        ORDER BY value_id ASC
        """,
    )
    fun observeForPlantByKind(
        plantId: String,
        kind: PlantMultiValueKind,
    ): Flow<List<PlantMultiValueEntity>>

    @Query("SELECT * FROM plant_multi_value ORDER BY plant_id ASC, kind ASC, value_id ASC")
    suspend fun getAll(): List<PlantMultiValueEntity>

    @Query("SELECT * FROM plant_multi_value ORDER BY plant_id ASC, kind ASC, value_id ASC")
    fun observeAll(): Flow<List<PlantMultiValueEntity>>

    @Query("DELETE FROM plant_multi_value WHERE plant_id = :plantId AND kind = :kind")
    suspend fun deleteForPlantByKind(
        plantId: String,
        kind: PlantMultiValueKind,
    )

    @Query("DELETE FROM plant_multi_value WHERE plant_id = :plantId")
    suspend fun deleteForPlant(plantId: String)

    @Transaction
    suspend fun replaceForPlantByKind(
        plantId: String,
        kind: PlantMultiValueKind,
        values: List<PlantMultiValueEntity>,
    ) {
        deleteForPlantByKind(plantId, kind)
        values.forEach { upsert(it) }
    }

    @Transaction
    suspend fun replaceForPlant(
        plantId: String,
        values: List<PlantMultiValueEntity>,
    ) {
        deleteForPlant(plantId)
        values.forEach { upsert(it) }
    }
}
