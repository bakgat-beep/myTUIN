package com.mytuin.gardenplanner.domain.usecases.garden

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
 * id.
 *
 * The garden_id and area_id foreign keys are enforced by Room. A
 * missing Garden or Area surfaces as ValidationError from the
 * repository with the offending field named.
 */
class CreateGrowingSpace
    @Inject
    constructor(
        private val repository: GrowingSpaceRepository,
        private val idGenerator: IdGenerator,
        private val clock: Clock,
    ) {
        suspend operator fun invoke(input: NewGrowingSpace): String {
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
                    name = input.name,
                    spaceType = input.spaceType,
                    status = RecordStatus.ACTIVE,
                    geometry = input.geometry,
                    lengthMetres = resolvedLength,
                    widthMetres = resolvedWidth,
                    heightMetres = input.heightMetres,
                    diameterMetres = input.diameterMetres,
                    areaSquareMetres = resolvedArea,
                    volumeCubicMetres = resolvedVolume,
                    description = input.description,
                    areaId = input.areaId,
                    notes = input.notes,
                    createdAt = now,
                    updatedAt = now,
                )
            repository.insert(growingSpace)
            return growingSpace.id
        }
    }
