package com.mytuin.gardenplanner.domain.usecases.garden

import com.mytuin.gardenplanner.domain.model.garden.GrowingSpaceFields
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.time.Clock
import javax.inject.Inject

/**
 * Update the mutable scalar fields of an existing GrowingSpace.
 *
 * Guards (D8 (a)):
 *   - name must not be blank after trim
 *   - any dimension that is supplied must be strictly positive
 *
 * Geometry and status are intentionally not touched. The repository
 * DAO query updates only the scalar columns.
 *
 * A missing growing space throws NotFoundError from the repository.
 */
class UpdateGrowingSpaceFields
    @Inject
    constructor(
        private val repository: GrowingSpaceRepository,
        private val clock: Clock,
    ) {
        suspend operator fun invoke(
            growingSpaceId: String,
            fields: GrowingSpaceFields,
        ) {
            val trimmedName = GrowingSpaceFieldValidator.requireNonBlankName(fields.name)
            GrowingSpaceFieldValidator.validateDimensions(
                lengthMetres = fields.lengthMetres,
                widthMetres = fields.widthMetres,
                heightMetres = fields.heightMetres,
                diameterMetres = fields.diameterMetres,
                areaSquareMetres = fields.areaSquareMetres,
                volumeCubicMetres = fields.volumeCubicMetres,
            )

            repository.updateFields(
                id = growingSpaceId,
                fields =
                    fields.copy(
                        name = trimmedName,
                        description = GrowingSpaceFieldValidator.normalizeOptional(fields.description),
                        notes = GrowingSpaceFieldValidator.normalizeOptional(fields.notes),
                        areaId = GrowingSpaceFieldValidator.normalizeOptional(fields.areaId),
                    ),
                updatedAt = clock.nowMillis(),
            )
        }
    }
