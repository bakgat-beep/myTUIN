package com.mytuin.gardenplanner.data.repositories

import android.database.sqlite.SQLiteConstraintException
import com.mytuin.gardenplanner.data.dao.GrowingSpaceHistoryDao
import com.mytuin.gardenplanner.domain.error.ValidationError
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpaceHistory
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceHistoryRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class GrowingSpaceHistoryRepositoryImpl
    @Inject
    constructor(
        private val growingSpaceHistoryDao: GrowingSpaceHistoryDao,
    ) : GrowingSpaceHistoryRepository {
        override fun observeHistoryForSpace(growingSpaceId: String): Flow<List<GrowingSpaceHistory>> =
            growingSpaceHistoryDao
                .observeForSpace(growingSpaceId)
                .map { rows -> rows.map { it.toDomain() } }

        override suspend fun getHistoryForSpace(growingSpaceId: String): List<GrowingSpaceHistory> =
            growingSpaceHistoryDao.getForSpace(growingSpaceId).map { it.toDomain() }

        override suspend fun getHistoryForGarden(gardenId: String): List<GrowingSpaceHistory> =
            growingSpaceHistoryDao.getForGarden(gardenId).map { it.toDomain() }

        override suspend fun getHistoryAsOf(
            growingSpaceId: String,
            atMillis: Long,
        ): GrowingSpaceHistory? = growingSpaceHistoryDao.getAsOf(growingSpaceId, atMillis)?.toDomain()

        override suspend fun getHistoryById(id: String): GrowingSpaceHistory? = growingSpaceHistoryDao.getById(id)?.toDomain()

        override suspend fun insert(history: GrowingSpaceHistory) {
            try {
                growingSpaceHistoryDao.insert(history.toEntity())
            } catch (e: SQLiteConstraintException) {
                throw ValidationError(
                    field = "growing_space_history",
                    reason = e.message ?: "constraint violation",
                    cause = e,
                )
            }
        }

        override suspend fun deleteById(id: String) {
            growingSpaceHistoryDao.deleteById(id)
        }
    }
