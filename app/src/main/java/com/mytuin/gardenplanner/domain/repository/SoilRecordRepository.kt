package com.mytuin.gardenplanner.domain.repository

import com.mytuin.gardenplanner.domain.model.garden.SoilRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/**
 * Repository interface for SoilRecord.
 *
 * Standard pattern for a state record with RecordStatus.
 * Archive/restore follow Area, SpatialObject and PlantInstance.
 */
interface SoilRecordRepository {
    fun observeSoilRecordsInGarden(
        gardenId: String,
        includeArchived: Boolean = false,
    ): Flow<List<SoilRecord>>

    fun observeHasSoilRecordsInGarden(gardenId: String): Flow<Boolean>

    fun observeSoilRecord(id: String): Flow<SoilRecord?>

    suspend fun getSoilRecord(id: String): SoilRecord?

    suspend fun insert(soilRecord: SoilRecord)

    suspend fun archive(
        id: String,
        archivedAt: Long,
    )

    suspend fun restore(
        id: String,
        restoredAt: Long,
    )

    suspend fun getDistinctActiveGrowingSpaceIdsInGarden(gardenId: String): Set<String> =
        observeSoilRecordsInGarden(gardenId)
            .first()
            .mapNotNull { it.growingSpaceId }
            .toSet()
}
