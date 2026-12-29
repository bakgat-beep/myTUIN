package com.mytuin.gardenplanner.domain.usecases.garden

import com.mytuin.gardenplanner.domain.database.TransactionRunner
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceHistoryRepository
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.time.Clock
import javax.inject.Inject

/**
 * Reverts the most recent geometry edit for a GrowingSpace inside a
 * single transaction by restoring the latest history snapshot and
 * popping that history row so sequential undos step cleanly backwards
 * instead of toggling between two states.
 */
class UndoGrowingSpaceGeometry
    @Inject
    constructor(
        private val repository: GrowingSpaceRepository,
        private val historyRepository: GrowingSpaceHistoryRepository,
        private val transactionRunner: TransactionRunner,
        private val clock: Clock,
    ) {
        suspend operator fun invoke(growingSpaceId: String): Boolean =
            transactionRunner.runInTransaction {
                val latest =
                    historyRepository
                        .getHistoryForSpace(growingSpaceId)
                        .firstOrNull()
                        ?: return@runInTransaction false
                val current = repository.getGrowingSpace(growingSpaceId)
                val preserveManualDimensions = current != null && current.updatedAt > latest.recordedAt
                repository.revertGeometryWithoutHistory(
                    id = growingSpaceId,
                    geometry = latest.geometry,
                    updatedAt = clock.nowMillis(),
                    lengthMetres = latest.lengthMetres,
                    widthMetres = latest.widthMetres,
                    diameterMetres = latest.diameterMetres,
                    areaSquareMetres = latest.areaSquareMetres,
                    volumeCubicMetres = latest.volumeCubicMetres,
                    preserveDimensions = preserveManualDimensions,
                )
                historyRepository.deleteById(latest.id)
                true
            }

        suspend fun hasHistory(growingSpaceId: String): Boolean = historyRepository.getHistoryForSpace(growingSpaceId).isNotEmpty()
    }
