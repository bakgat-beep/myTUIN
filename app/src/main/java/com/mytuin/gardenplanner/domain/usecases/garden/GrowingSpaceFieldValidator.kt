package com.mytuin.gardenplanner.domain.usecases.garden

import com.mytuin.gardenplanner.domain.error.ValidationError

/**
 * Shared scalar field trimming and dimension validation used by
 * [CreateGrowingSpace] and [UpdateGrowingSpaceFields].
 */
internal object GrowingSpaceFieldValidator {
    fun requireNonBlankName(name: String): String {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            throw ValidationError(field = "name", reason = "Name must not be blank")
        }
        return trimmed
    }

    @Suppress("LongParameterList")
    fun validateDimensions(
        lengthMetres: Double?,
        widthMetres: Double?,
        heightMetres: Double?,
        diameterMetres: Double?,
        areaSquareMetres: Double?,
        volumeCubicMetres: Double?,
    ) {
        requirePositive(lengthMetres, "length")
        requirePositive(widthMetres, "width")
        requirePositive(heightMetres, "height")
        requirePositive(diameterMetres, "diameter")
        requirePositive(areaSquareMetres, "area")
        requirePositive(volumeCubicMetres, "volume")
    }

    fun normalizeOptional(value: String?): String? = value?.trim()?.ifBlank { null }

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
