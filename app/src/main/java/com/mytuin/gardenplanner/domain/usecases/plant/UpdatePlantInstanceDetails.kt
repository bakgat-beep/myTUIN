package com.mytuin.gardenplanner.domain.usecases.plant

import com.mytuin.gardenplanner.domain.error.ValidationError
import com.mytuin.gardenplanner.domain.model.garden.PlantInstanceDetailsUpdate
import com.mytuin.gardenplanner.domain.repository.PlantInstanceRepository
import com.mytuin.gardenplanner.domain.time.Clock
import javax.inject.Inject

class UpdatePlantInstanceDetails
    @Inject
    constructor(
        private val repository: PlantInstanceRepository,
        private val clock: Clock,
    ) {
        suspend operator fun invoke(
            plantInstanceId: String,
            details: PlantInstanceDetailsUpdate,
        ) {
            if (details.quantity != null && details.quantity <= 0) {
                throw ValidationError(field = "quantity", reason = "Quantity must be greater than zero")
            }
            val normalized =
                details.copy(
                    name = details.name?.trim()?.takeIf { it.isNotEmpty() },
                    notes = details.notes?.trim()?.takeIf { it.isNotEmpty() },
                )
            repository.updateDetails(
                id = plantInstanceId,
                details = normalized,
                updatedAt = clock.nowMillis(),
            )
        }
    }
