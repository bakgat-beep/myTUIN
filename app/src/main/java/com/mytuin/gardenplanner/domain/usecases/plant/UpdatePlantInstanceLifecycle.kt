package com.mytuin.gardenplanner.domain.usecases.plant

import com.mytuin.gardenplanner.domain.repository.PlantInstanceRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import javax.inject.Inject

class UpdatePlantInstanceLifecycle
    @Inject
    constructor(
        private val repository: PlantInstanceRepository,
        private val clock: Clock,
    ) {
        suspend operator fun invoke(
            plantInstanceId: String,
            lifecycle: PlantInstanceLifecycle,
        ) {
            repository.updateLifecycle(
                id = plantInstanceId,
                lifecycle = lifecycle,
                updatedAt = clock.nowMillis(),
            )
        }
    }
