package com.mytuin.gardenplanner.domain.repository

import com.mytuin.gardenplanner.domain.model.garden.Measurement
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/**
 * Repository interface for Measurement.
 *
 * No archive or restore: Measurement has no status column (M7, M8).
 * The queries take no includeArchived parameter for the same reason.
 * Same shape as PlantInstanceHistoryRepository.
 */
interface MeasurementRepository {
    fun observeMeasurementsInGarden(gardenId: String): Flow<List<Measurement>>

    fun observeRecentMeasurementsInGarden(
        gardenId: String,
        limit: Int,
    ): Flow<List<Measurement>>

    fun observeHasMeasurementsOfPropertiesInGarden(
        gardenId: String,
        properties: Set<com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty>,
    ): Flow<Boolean>

    fun observeMeasurementsForPlantInstance(plantInstanceId: String): Flow<List<Measurement>>

    fun observeMeasurementsInGrowingSpace(growingSpaceId: String): Flow<List<Measurement>>

    fun observeMeasurement(id: String): Flow<Measurement?>

    suspend fun getMeasurement(id: String): Measurement?

    suspend fun insert(measurement: Measurement)

    suspend fun update(measurement: Measurement)

    suspend fun getDistinctGrowingSpaceIdsInGarden(gardenId: String): Set<String> =
        observeMeasurementsInGarden(gardenId)
            .first()
            .mapNotNull { it.growingSpaceId }
            .toSet()
}
