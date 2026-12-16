package com.mytuin.gardenplanner.data.repositories

import android.database.sqlite.SQLiteConstraintException
import com.mytuin.gardenplanner.data.dao.PlantInstanceHistoryDao
import com.mytuin.gardenplanner.domain.error.ValidationError
import com.mytuin.gardenplanner.domain.model.garden.PlantInstanceHistory
import com.mytuin.gardenplanner.domain.repository.PlantInstanceHistoryRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PlantInstanceHistoryRepositoryImpl
    @Inject
    constructor(
        private val plantInstanceHistoryDao: PlantInstanceHistoryDao,
    ) : PlantInstanceHistoryRepository {
        override fun observeHistoryFor(plantInstanceId: String): Flow<List<PlantInstanceHistory>> =
            plantInstanceHistoryDao
                .observeForInstance(plantInstanceId)
                .map { rows -> rows.map { it.toDomain() } }

        override suspend fun getHistoryFor(plantInstanceId: String): List<PlantInstanceHistory> =
            plantInstanceHistoryDao.getForInstance(plantInstanceId).map { it.toDomain() }

        override suspend fun getHistoryAsOf(
            plantInstanceId: String,
            atMillis: Long,
        ): PlantInstanceHistory? = plantInstanceHistoryDao.getAsOf(plantInstanceId, atMillis)?.toDomain()

        override suspend fun getHistoryById(id: String): PlantInstanceHistory? = plantInstanceHistoryDao.getById(id)?.toDomain()

        override suspend fun getHistoryForSpace(growingSpaceId: String): List<PlantInstanceHistory> =
            plantInstanceHistoryDao.getForSpace(growingSpaceId).map { it.toDomain() }

        override suspend fun getHistoryForGarden(gardenId: String): List<PlantInstanceHistory> =
            plantInstanceHistoryDao.getForGarden(gardenId).map { it.toDomain() }

        override suspend fun insert(history: PlantInstanceHistory) {
            try {
                plantInstanceHistoryDao.insert(history.toEntity())
            } catch (e: SQLiteConstraintException) {
                throw ValidationError(
                    field = "plant_instance_history",
                    reason = e.message ?: "constraint violation",
                    cause = e,
                )
            }
        }
    }
