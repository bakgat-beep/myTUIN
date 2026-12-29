package com.mytuin.gardenplanner.ui.garden

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Coordinate
import com.mytuin.gardenplanner.domain.model.garden.GeometryValidator
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpaceFields
import com.mytuin.gardenplanner.domain.validation.NumberInputParser
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType

private const val RECT_FIELD_COUNT = 4

@Stable
class GrowingSpaceFormState(
    seed: GrowingSpaceFormSeed,
    initialAttempted: Boolean = false,
) {
    var name by mutableStateOf(seed.name)
    var spaceType by mutableStateOf(seed.spaceType)
    var description by mutableStateOf(seed.description)
    var lengthText by mutableStateOf(seed.lengthText)
    var widthText by mutableStateOf(seed.widthText)
    var heightText by mutableStateOf(seed.heightText)
    var diameterText by mutableStateOf(seed.diameterText)
    var areaText by mutableStateOf(seed.areaText)
    var volumeText by mutableStateOf(seed.volumeText)
    var notes by mutableStateOf(seed.notes)
    var rectX1 by mutableStateOf(seed.rectX1)
    var rectY1 by mutableStateOf(seed.rectY1)
    var rectX2 by mutableStateOf(seed.rectX2)
    var rectY2 by mutableStateOf(seed.rectY2)
    var areaId by mutableStateOf(seed.areaId)
    var attempted by mutableStateOf(initialAttempted)

    private var seedLengthText: String = seed.lengthText
    private var seedWidthText: String = seed.widthText
    private var seedHeightText: String = seed.heightText
    private var seedDiameterText: String = seed.diameterText
    private var seedAreaText: String = seed.areaText
    private var seedVolumeText: String = seed.volumeText
    private var canonicalDimensions: CanonicalDimensions = seed.canonicalDimensions

    val errors: GrowingSpaceFormErrors
        get() = if (attempted) validate() else GrowingSpaceFormErrors.NONE

    fun isDirty(seed: GrowingSpaceFormSeed): Boolean {
        val current =
            listOf(
                name,
                spaceType,
                description,
                lengthText,
                widthText,
                heightText,
                diameterText,
                areaText,
                volumeText,
                notes,
                rectX1,
                rectY1,
                rectX2,
                rectY2,
                areaId,
            )
        val baseline =
            listOf(
                seed.name,
                seed.spaceType,
                seed.description,
                seedLengthText,
                seedWidthText,
                seedHeightText,
                seedDiameterText,
                seedAreaText,
                seedVolumeText,
                seed.notes,
                seed.rectX1,
                seed.rectY1,
                seed.rectX2,
                seed.rectY2,
                seed.areaId,
            )
        return current != baseline
    }

    internal fun savedCanonicalDimensions(): CanonicalDimensions = canonicalDimensions

    internal fun savedSeedDimensionTexts(): List<String> =
        listOf(
            seedLengthText,
            seedWidthText,
            seedHeightText,
            seedDiameterText,
            seedAreaText,
            seedVolumeText,
        )

    fun syncSeedIfUnedited(newSeed: GrowingSpaceFormSeed) {
        if (lengthText == seedLengthText) {
            lengthText = newSeed.lengthText
            seedLengthText = newSeed.lengthText
        }
        if (widthText == seedWidthText) {
            widthText = newSeed.widthText
            seedWidthText = newSeed.widthText
        }
        if (heightText == seedHeightText) {
            heightText = newSeed.heightText
            seedHeightText = newSeed.heightText
        }
        if (diameterText == seedDiameterText) {
            diameterText = newSeed.diameterText
            seedDiameterText = newSeed.diameterText
        }
        if (areaText == seedAreaText) {
            areaText = newSeed.areaText
            seedAreaText = newSeed.areaText
        }
        if (volumeText == seedVolumeText) {
            volumeText = newSeed.volumeText
            seedVolumeText = newSeed.volumeText
        }
        canonicalDimensions = newSeed.canonicalDimensions
    }

    fun toFormData(unitSystem: UnitSystem = UnitSystem.DEFAULT): GrowingSpaceFormData? {
        if (!validate().isValid) return null
        return GrowingSpaceFormData(
            fields =
                GrowingSpaceFields(
                    name = name.trim(),
                    spaceType = spaceType,
                    description = description.trim().ifBlank { null },
                    lengthMetres =
                        resolveLength(lengthText, seedLengthText, canonicalDimensions.lengthMetres, unitSystem),
                    widthMetres =
                        resolveLength(widthText, seedWidthText, canonicalDimensions.widthMetres, unitSystem),
                    heightMetres =
                        resolveLength(heightText, seedHeightText, canonicalDimensions.heightMetres, unitSystem),
                    diameterMetres =
                        resolveLength(diameterText, seedDiameterText, canonicalDimensions.diameterMetres, unitSystem),
                    areaSquareMetres =
                        resolveDimension(
                            text = areaText,
                            seedText = seedAreaText,
                            canonical = canonicalDimensions.areaSquareMetres,
                        ) { UnitConverter.areaToSqMetres(it, unitSystem) },
                    volumeCubicMetres =
                        resolveDimension(
                            text = volumeText,
                            seedText = seedVolumeText,
                            canonical = canonicalDimensions.volumeCubicMetres,
                        ) { UnitConverter.volumeToCuMetres(it, unitSystem) },
                    notes = notes.trim().ifBlank { null },
                    areaId = areaId,
                ),
            geometryEdit = computeGeometryEdit(),
        )
    }

    private fun resolveLength(
        text: String,
        seedText: String,
        canonical: Double?,
        unitSystem: UnitSystem,
    ): Double? =
        resolveDimension(text, seedText, canonical) {
            UnitConverter.lengthToMetres(it, unitSystem)
        }

    private fun resolveDimension(
        text: String,
        seedText: String,
        canonical: Double?,
        convertToMetric: (Double) -> Double,
    ): Double? {
        if (canonical != null && text == seedText) return canonical
        return parseNumber(text)?.let(convertToMetric)
    }

    private fun parseNumber(text: String): Double? = NumberInputParser.parseFiniteDouble(text)

    private fun validate(): GrowingSpaceFormErrors =
        GrowingSpaceFormErrors(
            nameBlank = name.isBlank(),
            lengthInvalid = dimensionInvalid(lengthText),
            widthInvalid = dimensionInvalid(widthText),
            heightInvalid = dimensionInvalid(heightText),
            diameterInvalid = dimensionInvalid(diameterText),
            areaInvalid = dimensionInvalid(areaText),
            volumeInvalid = dimensionInvalid(volumeText),
            geometryInvalid = !isGeometryValid(),
        )

    private fun dimensionInvalid(text: String): Boolean = text.isNotBlank() && (parseNumber(text)?.let { it > 0.0 } != true)

    private fun isGeometryValid(): Boolean =
        when (rectFieldCount()) {
            0 -> true
            RECT_FIELD_COUNT -> {
                val rect = rectValues() ?: return false
                GeometryValidator.isValidPolygonRing(rect.toClosedRing())
            }
            else -> false
        }

    private fun computeGeometryEdit(): GeometryEdit {
        if (rectFieldCount() == 0) return GeometryEdit.Unchanged
        val rect = rectValues() ?: return GeometryEdit.Unchanged
        return GeometryValidator
            .tryPolygon(rect.toClosedRing())
            ?.let { GeometryEdit.Replace(it) }
            ?: GeometryEdit.Unchanged
    }

    private fun RectValues.toClosedRing(): List<Coordinate> =
        listOf(
            Coordinate(x1, y1),
            Coordinate(x2, y1),
            Coordinate(x2, y2),
            Coordinate(x1, y2),
            Coordinate(x1, y1),
        )

    private fun rectFieldCount(): Int = listOf(rectX1, rectY1, rectX2, rectY2).count { it.isNotBlank() }

    private fun rectValues(): RectValues? {
        val values =
            listOf(rectX1, rectY1, rectX2, rectY2)
                .map { parseNumber(it) }
        if (values.any { it == null }) return null
        val iterator = values.filterNotNull().iterator()
        return RectValues(iterator.next(), iterator.next(), iterator.next(), iterator.next())
    }

    private data class RectValues(
        val x1: Double,
        val y1: Double,
        val x2: Double,
        val y2: Double,
    )
}

private const val SAVED_IDX_LENGTH = 3
private const val SAVED_IDX_WIDTH = 4
private const val SAVED_IDX_HEIGHT = 5
private const val SAVED_IDX_DIAMETER = 6
private const val SAVED_IDX_AREA = 7
private const val SAVED_IDX_VOLUME = 8
private const val SAVED_IDX_ATTEMPTED = 14
private const val SAVED_IDX_AREA_ID = 15
private const val SAVED_IDX_CANONICAL_LENGTH = 16
private const val SAVED_IDX_CANONICAL_WIDTH = 17
private const val SAVED_IDX_CANONICAL_HEIGHT = 18
private const val SAVED_IDX_CANONICAL_DIAMETER = 19
private const val SAVED_IDX_CANONICAL_AREA = 20
private const val SAVED_IDX_CANONICAL_VOLUME = 21
private const val SAVED_IDX_SEED_LENGTH = 22
private const val SAVED_IDX_SEED_WIDTH = 23
private const val SAVED_IDX_SEED_HEIGHT = 24
private const val SAVED_IDX_SEED_DIAMETER = 25
private const val SAVED_IDX_SEED_AREA = 26
private const val SAVED_IDX_SEED_VOLUME = 27

private val GrowingSpaceFormStateSaver =
    listSaver<GrowingSpaceFormState, String>(
        save = { state ->
            val canonical = state.savedCanonicalDimensions()
            val seedDims = state.savedSeedDimensionTexts()
            listOf(
                state.name,
                state.spaceType.id,
                state.description,
                state.lengthText,
                state.widthText,
                state.heightText,
                state.diameterText,
                state.areaText,
                state.volumeText,
                state.notes,
                state.rectX1,
                state.rectY1,
                state.rectX2,
                state.rectY2,
                state.attempted.toString(),
                state.areaId.orEmpty(),
                canonical.lengthMetres?.toString().orEmpty(),
                canonical.widthMetres?.toString().orEmpty(),
                canonical.heightMetres?.toString().orEmpty(),
                canonical.diameterMetres?.toString().orEmpty(),
                canonical.areaSquareMetres?.toString().orEmpty(),
                canonical.volumeCubicMetres?.toString().orEmpty(),
                seedDims[0],
                seedDims[1],
                seedDims[2],
                seedDims[3],
                seedDims[4],
                seedDims[5],
            )
        },
        restore = { saved ->
            val seed =
                GrowingSpaceFormSeed(
                    name = saved[0],
                    spaceType = GrowingSpaceType.fromId(saved[1]) ?: GrowingSpaceType.GARDEN_BED,
                    description = saved[2],
                    lengthText = saved.getOrElse(SAVED_IDX_SEED_LENGTH) { saved[SAVED_IDX_LENGTH] },
                    widthText = saved.getOrElse(SAVED_IDX_SEED_WIDTH) { saved[SAVED_IDX_WIDTH] },
                    heightText = saved.getOrElse(SAVED_IDX_SEED_HEIGHT) { saved[SAVED_IDX_HEIGHT] },
                    diameterText = saved.getOrElse(SAVED_IDX_SEED_DIAMETER) { saved[SAVED_IDX_DIAMETER] },
                    areaText = saved.getOrElse(SAVED_IDX_SEED_AREA) { saved[SAVED_IDX_AREA] },
                    volumeText = saved.getOrElse(SAVED_IDX_SEED_VOLUME) { saved[SAVED_IDX_VOLUME] },
                    notes = saved[9],
                    rectX1 = saved[10],
                    rectY1 = saved[11],
                    rectX2 = saved[12],
                    rectY2 = saved[13],
                    areaId = saved.getOrNull(SAVED_IDX_AREA_ID)?.ifBlank { null },
                    canonicalDimensions =
                        CanonicalDimensions(
                            lengthMetres = saved.getOrNull(SAVED_IDX_CANONICAL_LENGTH)?.toDoubleOrNull(),
                            widthMetres = saved.getOrNull(SAVED_IDX_CANONICAL_WIDTH)?.toDoubleOrNull(),
                            heightMetres = saved.getOrNull(SAVED_IDX_CANONICAL_HEIGHT)?.toDoubleOrNull(),
                            diameterMetres = saved.getOrNull(SAVED_IDX_CANONICAL_DIAMETER)?.toDoubleOrNull(),
                            areaSquareMetres = saved.getOrNull(SAVED_IDX_CANONICAL_AREA)?.toDoubleOrNull(),
                            volumeCubicMetres = saved.getOrNull(SAVED_IDX_CANONICAL_VOLUME)?.toDoubleOrNull(),
                        ),
                )
            GrowingSpaceFormState(
                seed = seed,
                initialAttempted = saved[SAVED_IDX_ATTEMPTED].toBooleanStrictOrNull() ?: false,
            ).apply {
                lengthText = saved[SAVED_IDX_LENGTH]
                widthText = saved[SAVED_IDX_WIDTH]
                heightText = saved[SAVED_IDX_HEIGHT]
                diameterText = saved[SAVED_IDX_DIAMETER]
                areaText = saved[SAVED_IDX_AREA]
                volumeText = saved[SAVED_IDX_VOLUME]
            }
        },
    )

@Composable
fun rememberGrowingSpaceFormState(
    seed: GrowingSpaceFormSeed,
    initialAttempted: Boolean = false,
    unitSystem: UnitSystem = UnitSystem.DEFAULT,
    key: String? = null,
): GrowingSpaceFormState {
    val formState =
        rememberSaveable(key, saver = GrowingSpaceFormStateSaver) {
            GrowingSpaceFormState(seed = seed, initialAttempted = initialAttempted)
        }
    LaunchedEffect(seed, unitSystem) {
        formState.syncSeedIfUnedited(seed)
    }
    return formState
}
