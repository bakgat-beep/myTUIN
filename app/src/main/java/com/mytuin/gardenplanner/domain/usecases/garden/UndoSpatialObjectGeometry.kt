package com.mytuin.gardenplanner.domain.usecases.garden

import com.mytuin.gardenplanner.domain.database.TransactionRunner
import com.mytuin.gardenplanner.domain.repository.SpatialObjectHistoryRepository
import com.mytuin.gardenplanner.domain.repository.SpatialObjectRepository
import com.mytuin.gardenplanner.domain.time.Clock
import javax.inject.Inject

/**
 * Reverts the most recent geometry edit for a SpatialObject inside a
 * single transaction by restoring the latest history snapshot and
 * popping that history row so sequential undos step cleanly backwards.
 */
class UndoSpatialObjectGeometry
    @Inject
    constructor(
        private val repository: SpatialObjectRepository,
        private val historyRepository: SpatialObjectHistoryRepository,
        private val transactionRunner: TransactionRunner,
        private val clock: Clock,
    ) {
        suspend operator fun invoke(spatialObjectId: String): Boolean =
            transactionRunner.runInTransaction {
                val latest =
                    historyRepository
                        .getHistoryForObject(spatialObjectId)
                        .firstOrNull()
                        ?: return@runInTransaction false
                repository.revertGeometryWithoutHistory(
                    id = spatialObjectId,
                    geometry = latest.geometry,
                    updatedAt = clock.nowMillis(),
                )
                historyRepository.deleteById(latest.id)
                true
            }

        suspend fun hasHistory(spatialObjectId: String): Boolean = historyRepository.getHistoryForObject(spatialObjectId).isNotEmpty()
    }
