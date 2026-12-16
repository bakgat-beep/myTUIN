package com.mytuin.gardenplanner.testdoubles

import com.mytuin.gardenplanner.domain.model.garden.PlantInstanceHistory
import com.mytuin.gardenplanner.domain.repository.PlantInstanceHistoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakePlantInstanceHistoryRepository : PlantInstanceHistoryRepository {
    private val store = MutableStateFlow<List<PlantInstanceHistory>>(emptyList())
    private var gardenIdByPlantId: Map<String, String> = emptyMap()
    var getHistoryForCalls: Int = 0
        private set
    var getHistoryForGardenCalls: Int = 0
        private set

    override fun observeHistoryFor(plantInstanceId: String): Flow<List<PlantInstanceHistory>> =
        store.map { rows ->
            rows.filter { it.plantInstanceId == plantInstanceId }.sortedByDescending { it.validFrom }
        }

    override suspend fun getHistoryFor(plantInstanceId: String): List<PlantInstanceHistory> {
        getHistoryForCalls += 1
        return store.value.filter { it.plantInstanceId == plantInstanceId }
    }

    override suspend fun getHistoryAsOf(
        plantInstanceId: String,
        atMillis: Long,
    ): PlantInstanceHistory? =
        store.value.firstOrNull {
            it.plantInstanceId == plantInstanceId &&
                it.validFrom <= atMillis &&
                it.validTo > atMillis
        }

    override suspend fun getHistoryById(id: String): PlantInstanceHistory? = store.value.firstOrNull { it.id == id }

    override suspend fun getHistoryForSpace(growingSpaceId: String): List<PlantInstanceHistory> =
        store.value
            .filter { it.growingSpaceId == growingSpaceId }
            .sortedByDescending { it.validFrom }

    override suspend fun getHistoryForGarden(gardenId: String): List<PlantInstanceHistory> {
        getHistoryForGardenCalls += 1
        return store.value
            .filter { row ->
                val ownerGarden = gardenIdByPlantId[row.plantInstanceId]
                ownerGarden == null || ownerGarden == gardenId
            }.sortedByDescending { it.validFrom }
    }

    override suspend fun insert(history: PlantInstanceHistory) {
        store.value = store.value + history
    }

    fun seed(rows: List<PlantInstanceHistory>) {
        store.value = rows
    }

    fun assignGardens(mapping: Map<String, String>) {
        gardenIdByPlantId = mapping
    }

    fun snapshot(): List<PlantInstanceHistory> = store.value
}
