package com.mytuin.gardenplanner.domain.usecases.plant

import com.mytuin.gardenplanner.domain.error.NotFoundError
import com.mytuin.gardenplanner.domain.error.runSuspendCatching
import com.mytuin.gardenplanner.domain.repository.PlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import javax.inject.Inject

/**
 * Removes a [Cultivar] (custom or pre-packaged) from the user's library.
 *
 * Uses soft deletion ([RecordStatus.ARCHIVED]) so existing garden planting history
 * remains intact and startup seed maintenance never resurrects deleted built-in cultivars.
 */
class DeleteCultivar
    @Inject
    constructor(
        private val plantRepository: PlantRepository,
        private val writeRepository: PlantKnowledgeWriteRepository,
        private val clock: Clock,
    ) {
        suspend operator fun invoke(cultivarId: String): Result<Unit> =
            runSuspendCatching {
                val existing =
                    plantRepository.getCultivar(cultivarId)
                        ?: throw NotFoundError("Cultivar", cultivarId)
                if (existing.status == RecordStatus.ARCHIVED) {
                    return@runSuspendCatching
                }
                writeRepository.upsertCultivar(
                    existing.copy(
                        status = RecordStatus.ARCHIVED,
                        updatedAt = clock.nowMillis(),
                    ),
                )
            }
    }
