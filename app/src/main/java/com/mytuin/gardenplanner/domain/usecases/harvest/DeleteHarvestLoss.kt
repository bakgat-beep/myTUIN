package com.mytuin.gardenplanner.domain.usecases.harvest

import com.mytuin.gardenplanner.domain.repository.HarvestLossRepository
import javax.inject.Inject

/**
 * Deletes a standalone HarvestLoss record (used for immediate Undo after logging).
 */
class DeleteHarvestLoss
    @Inject
    constructor(
        private val repository: HarvestLossRepository,
    ) {
        suspend operator fun invoke(id: String) {
            repository.delete(id)
        }
    }
