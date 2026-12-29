package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType

/**
 * Initial values for the growing space form.
 *
 * Bundles everything into one argument so the state holder can take
 * a single seed rather than fifteen parameters (same pattern as
 * LocationFormState in step 9b).
 *
 * The `xxxText` fields hold the raw strings the user sees. The seed
 * converts from domain models (via the companion helpers) so the
 * form does not need to re-derive display strings from Doubles on
 * every recomposition.
 */
data class CanonicalDimensions(
    val lengthMetres: Double? = null,
    val widthMetres: Double? = null,
    val heightMetres: Double? = null,
    val diameterMetres: Double? = null,
    val areaSquareMetres: Double? = null,
    val volumeCubicMetres: Double? = null,
)

data class GrowingSpaceFormSeed(
    val name: String = "",
    val spaceType: GrowingSpaceType = GrowingSpaceType.GARDEN_BED,
    val description: String = "",
    val lengthText: String = "",
    val widthText: String = "",
    val heightText: String = "",
    val diameterText: String = "",
    val areaText: String = "",
    val volumeText: String = "",
    val notes: String = "",
    val rectX1: String = "",
    val rectY1: String = "",
    val rectX2: String = "",
    val rectY2: String = "",
    val areaId: String? = null,
    val canonicalDimensions: CanonicalDimensions = CanonicalDimensions(),
) {
    companion object {
        fun fromSpace(
            space: GrowingSpace,
            unitSystem: UnitSystem = UnitSystem.DEFAULT,
        ): GrowingSpaceFormSeed =
            GrowingSpaceFormSeed(
                name = space.name,
                spaceType = space.spaceType,
                description = space.description ?: "",
                lengthText = formatLen(space.lengthMetres, unitSystem),
                widthText = formatLen(space.widthMetres, unitSystem),
                heightText = formatLen(space.heightMetres, unitSystem),
                diameterText = formatLen(space.diameterMetres, unitSystem),
                areaText =
                    space.areaSquareMetres?.let {
                        if (unitSystem == UnitSystem.METRIC) {
                            it.toString()
                        } else {
                            UnitConverter.formatNumber(UnitConverter.areaToDisplay(it, unitSystem))
                        }
                    } ?: "",
                volumeText =
                    space.volumeCubicMetres?.let {
                        if (unitSystem == UnitSystem.METRIC) {
                            it.toString()
                        } else {
                            UnitConverter.formatNumber(UnitConverter.volumeToDisplay(it, unitSystem))
                        }
                    } ?: "",
                notes = space.notes ?: "",
                areaId = space.areaId,
                canonicalDimensions =
                    CanonicalDimensions(
                        lengthMetres = space.lengthMetres,
                        widthMetres = space.widthMetres,
                        heightMetres = space.heightMetres,
                        diameterMetres = space.diameterMetres,
                        areaSquareMetres = space.areaSquareMetres,
                        volumeCubicMetres = space.volumeCubicMetres,
                    ),
            )

        private fun formatLen(
            metres: Double?,
            unitSystem: UnitSystem,
        ): String =
            metres?.let {
                if (unitSystem == UnitSystem.METRIC) {
                    it.toString()
                } else {
                    UnitConverter.formatNumber(UnitConverter.lengthToDisplay(it, unitSystem))
                }
            } ?: ""
    }
}
