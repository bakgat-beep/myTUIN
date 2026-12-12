package com.mytuin.gardenplanner.domain.garden

import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit

/**
 * Resolves cultivar-aware plant and row spacing specifications without silently
 * biasing capacity estimates upwards toward lower-bound minimums.
 */
internal object PlantSpacingResolver {
    const val DEFAULT_SPACING_CM = 30.0
    private const val CM_PER_METRE = 100.0
    private const val CM_PER_INCH = 2.54
    private const val MM_PER_CM = 10.0
    private const val HALF_OFFSET = 0.5

    fun resolveSpacingSpec(
        plantId: String,
        plantName: String,
        numericFacts: List<PlantNumericFact>,
        cultivar: Cultivar? = null,
        cultivarOverride: CultivarTraitOverride? = null,
    ): PlantSpacingSpec {
        val spacingFact = numericFacts.firstOrNull { it.factKind == PlantNumericFactKind.SPACING }
        val rowFact = numericFacts.firstOrNull { it.factKind == PlantNumericFactKind.ROW_SPACING }
        val widthFact = numericFacts.firstOrNull { it.factKind == PlantNumericFactKind.MATURE_WIDTH }

        val minCm = positiveFactCm(spacingFact) { it.minValue }
        val maxCm = positiveFactCm(spacingFact) { it.maxValue }
        val resolvedSpacing = resolveFactCentimetres(spacingFact)
        val overrideSpacingCm = cultivarOverride?.spacingCm?.takeIf { it > 0.0 }
        val overrideWidthCm = cultivarOverride?.matureWidthCm?.takeIf { it > 0.0 }
        val resolvedWidth = resolveFactCentimetres(widthFact)
        val widthCm = overrideWidthCm ?: resolvedWidth?.valueCm
        val rowCm = resolveFactCentimetres(rowFact)?.valueCm

        val choice =
            chooseEffectiveSpacing(
                overrideSpacingCm = overrideSpacingCm,
                resolvedSpacing = resolvedSpacing,
                overrideWidthCm = overrideWidthCm,
                resolvedWidth = resolvedWidth,
            )

        return PlantSpacingSpec(
            plantId = plantId,
            plantName = plantName,
            cultivarId = cultivar?.id,
            cultivarName = cultivar?.name,
            spacingCm = choice.spacingCm,
            minSpacingCm = minCm.takeIf { overrideSpacingCm == null },
            maxSpacingCm = maxCm.takeIf { overrideSpacingCm == null },
            rowSpacingCm = rowCm?.takeIf { it >= choice.spacingCm * HALF_OFFSET },
            matureWidthCm = widthCm,
            isEstimatedFallback = choice.isEstimatedFallback,
            isCultivarOverride = choice.isCultivarOverride,
            resolutionSource = choice.source,
        )
    }

    fun resolveFactCentimetres(fact: PlantNumericFact?): ResolvedFactCentimetres? {
        if (fact == null) return null
        val typical = positiveFactCm(fact) { it.typicalValue }
        val min = positiveFactCm(fact) { it.minValue }
        val max = positiveFactCm(fact) { it.maxValue }
        return when {
            typical != null ->
                ResolvedFactCentimetres(
                    valueCm = typical,
                    isEstimated = false,
                    source = SpacingResolutionSource.TYPICAL_FACT,
                )
            min != null && max != null ->
                ResolvedFactCentimetres(
                    valueCm = (min + max) / 2.0,
                    isEstimated = true,
                    source = SpacingResolutionSource.RANGE_MIDPOINT,
                )
            max != null ->
                ResolvedFactCentimetres(
                    valueCm = max,
                    isEstimated = true,
                    source = SpacingResolutionSource.CONSERVATIVE_MAX,
                )
            min != null ->
                ResolvedFactCentimetres(
                    valueCm = min,
                    isEstimated = true,
                    source = SpacingResolutionSource.LOWER_BOUND_FALLBACK,
                )
            else -> null
        }
    }

    fun resolvePrimaryFactCentimetres(fact: PlantNumericFact?): Double? = resolveFactCentimetres(fact)?.valueCm

    fun toCentimetres(
        value: Double?,
        unit: QuantityUnit?,
    ): Double? {
        if (value == null) return null
        return when (unit) {
            QuantityUnit.METRE -> value * CM_PER_METRE
            QuantityUnit.MILLIMETRES -> value / MM_PER_CM
            QuantityUnit.INCHES -> value * CM_PER_INCH
            else -> value
        }
    }

    private fun positiveFactCm(
        fact: PlantNumericFact?,
        selector: (PlantNumericFact) -> Double?,
    ): Double? = fact?.let { selector(it)?.let { value -> toCentimetres(value, it.unit) } }?.takeIf { it > 0.0 }

    private fun chooseEffectiveSpacing(
        overrideSpacingCm: Double?,
        resolvedSpacing: ResolvedFactCentimetres?,
        overrideWidthCm: Double?,
        resolvedWidth: ResolvedFactCentimetres?,
    ): EffectiveSpacingChoice =
        when {
            overrideSpacingCm != null ->
                EffectiveSpacingChoice(
                    spacingCm = overrideSpacingCm,
                    isEstimatedFallback = false,
                    isCultivarOverride = true,
                    source = SpacingResolutionSource.CULTIVAR_OVERRIDE,
                )
            resolvedSpacing != null && resolvedSpacing.source != SpacingResolutionSource.LOWER_BOUND_FALLBACK ->
                EffectiveSpacingChoice(
                    spacingCm = resolvedSpacing.valueCm,
                    isEstimatedFallback = resolvedSpacing.isEstimated,
                    isCultivarOverride = false,
                    source = resolvedSpacing.source,
                )
            overrideWidthCm != null ->
                EffectiveSpacingChoice(
                    spacingCm = overrideWidthCm,
                    isEstimatedFallback = false,
                    isCultivarOverride = true,
                    source = SpacingResolutionSource.CULTIVAR_OVERRIDE,
                )
            resolvedSpacing != null &&
                resolvedWidth != null &&
                resolvedWidth.valueCm >= resolvedSpacing.valueCm ->
                EffectiveSpacingChoice(
                    spacingCm = resolvedWidth.valueCm,
                    isEstimatedFallback = true,
                    isCultivarOverride = false,
                    source = SpacingResolutionSource.MATURE_WIDTH,
                )
            resolvedSpacing != null ->
                EffectiveSpacingChoice(
                    spacingCm = resolvedSpacing.valueCm,
                    isEstimatedFallback = true,
                    isCultivarOverride = false,
                    source = resolvedSpacing.source,
                )
            resolvedWidth != null ->
                EffectiveSpacingChoice(
                    spacingCm = resolvedWidth.valueCm,
                    isEstimatedFallback = true,
                    isCultivarOverride = false,
                    source = SpacingResolutionSource.MATURE_WIDTH,
                )
            else ->
                EffectiveSpacingChoice(
                    spacingCm = DEFAULT_SPACING_CM,
                    isEstimatedFallback = true,
                    isCultivarOverride = false,
                    source = SpacingResolutionSource.DEFAULT_FALLBACK,
                )
        }

    private data class EffectiveSpacingChoice(
        val spacingCm: Double,
        val isEstimatedFallback: Boolean,
        val isCultivarOverride: Boolean,
        val source: SpacingResolutionSource,
    )
}
