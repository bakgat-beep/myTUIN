package com.mytuin.gardenplanner.domain.usecases.garden

import com.mytuin.gardenplanner.domain.error.ValidationError
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.repository.AreaRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import javax.inject.Inject

/**
 * Update the mutable fields or geometry of an existing Area.
 */
class UpdateArea
    @Inject
    constructor(
        private val repository: AreaRepository,
        private val clock: Clock,
    ) {
        suspend fun updateFields(
            areaId: String,
            name: String,
            areaType: AreaType,
            description: String?,
        ) {
            val trimmedName = name.trim()
            if (trimmedName.isEmpty()) {
                throw ValidationError(
                    field = "name",
                    reason = "Name must not be blank",
                )
            }
            repository.updateFields(
                id = areaId,
                name = trimmedName,
                areaType = areaType,
                description = description?.trim()?.ifBlank { null },
                updatedAt = clock.nowMillis(),
            )
        }

        suspend fun updateGeometry(
            areaId: String,
            geometry: Geometry?,
        ) {
            repository.updateGeometry(
                id = areaId,
                geometry = geometry,
                updatedAt = clock.nowMillis(),
            )
        }
    }
