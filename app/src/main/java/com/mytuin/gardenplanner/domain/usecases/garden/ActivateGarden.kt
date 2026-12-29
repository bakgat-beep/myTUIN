package com.mytuin.gardenplanner.domain.usecases.garden

import com.mytuin.gardenplanner.domain.repository.GardenRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import javax.inject.Inject

/**
 * Transition a garden to [RecordStatus.ACTIVE].
 */
class ActivateGarden
    @Inject
    constructor(
        private val repository: GardenRepository,
        private val clock: Clock,
    ) {
        suspend operator fun invoke(gardenId: String) {
            repository.updateStatus(
                id = gardenId,
                status = RecordStatus.ACTIVE,
                updatedAt = clock.nowMillis(),
            )
        }
    }
