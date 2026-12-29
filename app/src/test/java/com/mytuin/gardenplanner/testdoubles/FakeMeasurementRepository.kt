package com.mytuin.gardenplanner.testdoubles

import com.mytuin.gardenplanner.domain.error.NotFoundError
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.repository.MeasurementRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeMeasurementRepository : MeasurementRepository {
    private val store = MutableStateFlow<List<Measurement>>(emptyList())

    override fun observeMeasurementsInGarden(gardenId: String): Flow<List<Measurement>> =
        store.map { rows ->
            rows.filter { it.gardenId == gardenId }.sortedByDescending { it.measuredAt.date }
        }

    override fun observeRecentMeasurementsInGarden(
        gardenId: String,
        limit: Int,
    ): Flow<List<Measurement>> =
        store.map { rows ->
            rows
                .filter { it.gardenId == gardenId }
                .sortedWith(
                    compareByDescending<Measurement> { it.measuredAt.date }
                        .thenByDescending { it.createdAt }
                        .thenByDescending { it.id },
                ).take(limit.coerceAtLeast(0))
        }

    override fun observeHasMeasurementsOfPropertiesInGarden(
        gardenId: String,
        properties: Set<com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty>,
    ): Flow<Boolean> =
        store.map { rows ->
            properties.isNotEmpty() && rows.any { it.gardenId == gardenId && it.property in properties }
        }

    override fun observeMeasurementsForPlantInstance(plantInstanceId: String): Flow<List<Measurement>> =
        store.map { rows ->
            rows.filter { it.plantInstanceId == plantInstanceId }.sortedByDescending { it.measuredAt.date }
        }

    override fun observeMeasurementsInGrowingSpace(growingSpaceId: String): Flow<List<Measurement>> =
        store.map { rows ->
            rows.filter { it.growingSpaceId == growingSpaceId }.sortedByDescending { it.measuredAt.date }
        }

    override fun observeMeasurement(id: String): Flow<Measurement?> = store.map { rows -> rows.firstOrNull { it.id == id } }

    override suspend fun getMeasurement(id: String): Measurement? = store.value.firstOrNull { it.id == id }

    override suspend fun insert(measurement: Measurement) {
        store.value = store.value + measurement
    }

    override suspend fun update(measurement: Measurement) {
        if (store.value.none { it.id == measurement.id }) {
            throw NotFoundError("Measurement", measurement.id)
        }
        store.value = store.value.map { if (it.id == measurement.id) measurement else it }
    }

    fun snapshot(): List<Measurement> = store.value
}
