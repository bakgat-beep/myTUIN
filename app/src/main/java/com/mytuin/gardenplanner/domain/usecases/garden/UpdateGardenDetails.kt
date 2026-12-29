package com.mytuin.gardenplanner.domain.usecases.garden

import com.mytuin.gardenplanner.domain.error.ValidationError
import com.mytuin.gardenplanner.domain.repository.GardenRepository
import com.mytuin.gardenplanner.domain.time.Clock
import javax.inject.Inject

/**
 * Update a garden's mutable name and description.
 */
class UpdateGardenDetails
    @Inject
    constructor(
        private val repository: GardenRepository,
        private val clock: Clock,
    ) {
        suspend operator fun invoke(
            gardenId: String,
            name: String,
            description: String?,
        ) {
            val trimmedName = name.trim()
            if (trimmedName.isEmpty()) {
                throw ValidationError(
                    field = "name",
                    reason = "Name must not be blank",
                )
            }
            val cleanedDescription = description?.trim()?.ifEmpty { null }
            repository.updateDetails(
                id = gardenId,
                name = trimmedName,
                description = cleanedDescription,
                updatedAt = clock.nowMillis(),
            )
        }
    }
