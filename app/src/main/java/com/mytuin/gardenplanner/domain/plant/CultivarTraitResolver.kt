package com.mytuin.gardenplanner.domain.plant

import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GrowthHabit
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit

data class ResolvedTrait<T>(
    val value: T?,
    val isOverridden: Boolean,
)

data class DaysToMaturityRange(
    val min: Int?,
    val max: Int?,
    val typical: Int?,
)

data class ResolvedCultivarTraits(
    val cultivar: Cultivar,
    val parentPlant: Plant,
    val daysToMaturity: ResolvedTrait<DaysToMaturityRange>,
    val spacingCm: ResolvedTrait<Double>,
    val matureHeightCm: ResolvedTrait<Double>,
    val matureWidthCm: ResolvedTrait<Double>,
    val frostSensitivity: ResolvedTrait<FrostSensitivity>,
    val lightRequirement: ResolvedTrait<LightRequirement>,
    val growthHabit: ResolvedTrait<GrowthHabit>,
    val containerSuitable: ResolvedTrait<Boolean>,
    val diseaseResistanceNotes: String?,
)

/**
 * Resolves effective horticultural traits for a [Cultivar] by overlaying sparse
 * [CultivarTraitOverride] fields onto the parent [Plant] and its facts.
 */
object CultivarTraitResolver {
    private const val CM_PER_METRE = 100.0
    private const val CM_PER_INCH = 2.54
    private const val MM_PER_CM = 10.0

    fun resolve(
        cultivar: Cultivar,
        parentPlant: Plant,
        override: CultivarTraitOverride?,
        numericFacts: List<PlantNumericFact>,
        multiValues: List<PlantMultiValue>,
    ): ResolvedCultivarTraits {
        val factByKind = numericFacts.associateBy { it.factKind }
        val parentHabit = multiValues.filterIsInstance<PlantMultiValue.Habit>().firstOrNull()?.habit
        return ResolvedCultivarTraits(
            cultivar = cultivar,
            parentPlant = parentPlant,
            daysToMaturity = resolveDaysToMaturity(override, factByKind[PlantNumericFactKind.DAYS_TO_MATURITY]),
            spacingCm = resolveLengthCm(override?.spacingCm, factByKind[PlantNumericFactKind.SPACING]),
            matureHeightCm = resolveLengthCm(override?.matureHeightCm, factByKind[PlantNumericFactKind.MATURE_HEIGHT]),
            matureWidthCm = resolveLengthCm(override?.matureWidthCm, factByKind[PlantNumericFactKind.MATURE_WIDTH]),
            frostSensitivity = resolveEnum(override?.frostSensitivity, parentPlant.frostSensitivity),
            lightRequirement = resolveEnum(override?.lightRequirement, parentPlant.lightRequirement),
            growthHabit = resolveEnum(override?.growthHabit, parentHabit),
            containerSuitable = resolveEnum(override?.containerSuitable, parentPlant.containerSuitable),
            diseaseResistanceNotes = override?.diseaseResistanceNotes?.takeIf { it.isNotBlank() },
        )
    }

    private fun resolveDaysToMaturity(
        override: CultivarTraitOverride?,
        parentFact: PlantNumericFact?,
    ): ResolvedTrait<DaysToMaturityRange> {
        if (override != null && override.hasDaysToMaturityOverride()) {
            return ResolvedTrait(
                value =
                    DaysToMaturityRange(
                        min = override.daysToMaturityMin,
                        max = override.daysToMaturityMax,
                        typical = override.daysToMaturityTypical,
                    ),
                isOverridden = true,
            )
        }
        val parentValue =
            parentFact?.let {
                DaysToMaturityRange(
                    min = it.minValue?.toInt(),
                    max = it.maxValue?.toInt(),
                    typical = it.typicalValue?.toInt(),
                )
            }
        return ResolvedTrait(value = parentValue, isOverridden = false)
    }

    private fun CultivarTraitOverride.hasDaysToMaturityOverride(): Boolean =
        daysToMaturityMin != null || daysToMaturityMax != null || daysToMaturityTypical != null

    private fun resolveLengthCm(
        overrideCm: Double?,
        parentFact: PlantNumericFact?,
    ): ResolvedTrait<Double> {
        if (overrideCm != null) {
            return ResolvedTrait(value = overrideCm, isOverridden = true)
        }
        val parentRaw = parentFact?.typicalValue ?: parentFact?.maxValue ?: parentFact?.minValue
        val parentCm = parentRaw?.let { toCentimetres(it, parentFact?.unit) }
        return ResolvedTrait(value = parentCm, isOverridden = false)
    }

    private fun toCentimetres(
        value: Double,
        unit: QuantityUnit?,
    ): Double =
        when (unit) {
            QuantityUnit.METRE -> value * CM_PER_METRE
            QuantityUnit.MILLIMETRES -> value / MM_PER_CM
            QuantityUnit.INCHES -> value * CM_PER_INCH
            else -> value
        }

    private fun <T> resolveEnum(
        overrideValue: T?,
        parentValue: T?,
    ): ResolvedTrait<T> =
        if (overrideValue != null) {
            ResolvedTrait(value = overrideValue, isOverridden = true)
        } else {
            ResolvedTrait(value = parentValue, isOverridden = false)
        }
}
