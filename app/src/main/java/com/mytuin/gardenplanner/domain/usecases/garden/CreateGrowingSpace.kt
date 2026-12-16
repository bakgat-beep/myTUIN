package com.mytuin.gardenplanner.domain.usecases.garden

import com.mytuin.gardenplanner.domain.error.ValidationError
import com.mytuin.gardenplanner.domain.identifiers.IdGenerator
import com.mytuin.gardenplanner.domain.model.garden.GeometryDimensionsCalculator
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.NewGrowingSpace
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import javax.inject.Inject

/**
 * Create a new GrowingSpace.
 *
 * Assigns id, status (ACTIVE), createdAt, updatedAt. Returns the new
 * id. Validates name is non-blank and any supplied dimensions are
 * finite and strictly positive.
 *
 * The garden_id and area_id foreign keys are enforced by Room. A
 * missing Garden or mismatched Area surfaces as ValidationError from
 * the repository with the offending field named.
 */
class CreateGrowingSpace
    @Inject
    constructor(
        private val repository: GrowingSpaceRepository,
        private val idGenerator: IdGenerator,
        private val clock: Clock,
    ) {
        suspend operator fun invoke(input: NewGrowingSpace): String {
            val trimmedName = input.name.trim()
            if (trimmedName.isEmpty()) {
                throw ValidationError(field = "name", reason = "Name must not be blank")
            }
            requirePositive(input.lengthMetres, "length")
            requirePositive(input.widthMetres, "width")
            requirePositive(input.heightMetres, "height")
            requirePositive(input.diameterMetres, "diameter")
            requirePositive(input.areaSquareMetres, "area")
            requirePositive(input.volumeCubicMetres, "volume")

            val now = clock.nowMillis()
            val derived = input.geometry?.let(GeometryDimensionsCalculator::computeDimensions)
            val resolvedLength = input.lengthMetres ?: derived?.lengthMetres
            val resolvedWidth = input.widthMetres ?: derived?.widthMetres
            val resolvedArea = input.areaSquareMetres ?: derived?.areaSquareMetres
            val resolvedVolume =
                input.volumeCubicMetres
                    ?: if (resolvedArea != null && input.heightMetres != null) {
                        resolvedArea * input.heightMetres
                    } else {
                        null
                    }
            val growingSpace =
                GrowingSpace(
                    id = idGenerator.newGrowingSpaceId(),
                    gardenId = input.gardenId,
                    name = trimmedName,
                    spaceType = input.spaceType,
                    status = RecordStatus.ACTIVE,
                    geometry = input.geometry,
                    lengthMetres = resolvedLength,
                    widthMetres = resolvedWidth,
                    heightMetres = input.heightMetres,
                    diameterMetres = input.diameterMetres,
                    areaSquareMetres = resolvedArea,
                    volumeCubicMetres = resolvedVolume,
                    description = input.description?.trim()?.ifBlank { null },
                    areaId = input.areaId?.trim()?.ifBlank { null },
                    notes = input.notes?.trim()?.ifBlank { null },
                    createdAt = now,
                    updatedAt = now,
                )
            repository.insert(growingSpace)
            return growingSpace.id
        }

        private fun requirePositive(
            value: Double?,
            field: String,
        ) {
            if (value != null && (!value.isFinite() || value <= 0.0)) {
                throw ValidationError(
                    field = field,
                    reason = "Value must be a finite number greater than zero",
                )
            }
        }
    }
