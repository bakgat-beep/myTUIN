package com.mytuin.gardenplanner.domain.recommendations

import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.effectiveHemisphere
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.plant.ResolvedCultivarTraits
import com.mytuin.gardenplanner.domain.rules.AdaptedTemporalWindow
import com.mytuin.gardenplanner.domain.rules.SeasonResolver
import com.mytuin.gardenplanner.domain.rules.TemporalApplicability
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.HeatTolerance
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantingMethod
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceRole
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationReasonType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.Season
import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension
import com.mytuin.gardenplanner.domain.vocabulary.TemperatureClass
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

@Suppress("TooManyFunctions")
internal object RecommendationPlanningEvaluators {
    private const val WEIGHT_LOW = 0.5
    private const val WEIGHT_MEDIUM = 1.0
    private const val WEIGHT_HIGH = 1.5
    private const val WEIGHT_CRITICAL = 2.0
    private const val PROTECTED_MONTH_GRACE = 2
    private const val TEMP_MARGINAL_TOLERANCE_C = 3.0
    private const val FAHRENHEIT_OFFSET = 32.0
    private const val FAHRENHEIT_SCALE = 5.0 / 9.0
    private const val RECENT_ROTATION_DAYS = 365.0
    private const val DEFAULT_ROTATION_YEARS = 3.0
    private const val EXTENDED_ROTATION_YEARS = 4.0
    private const val DAYS_PER_YEAR = 365.25
    private val EXTENDED_ROTATION_FAMILIES = setOf("brassicaceae", "cruciferae", "alliaceae", "amaryllidaceae")
    private val EXTENDED_ROTATION_GROUPS = setOf("rotationgroup_brassicaceae", "rotationgroup_amaryllidaceae")

    private val FROST_TENDER_LEVELS = setOf(FrostSensitivity.VERY_SENSITIVE, FrostSensitivity.SENSITIVE)
    private val PROTECTED_SPACE_TYPES = setOf(GrowingSpaceType.GREENHOUSE, GrowingSpaceType.POLYTUNNEL)
    private val PAST_LIFECYCLES =
        setOf(
            PlantInstanceLifecycle.HARVESTED,
            PlantInstanceLifecycle.REMOVED,
            PlantInstanceLifecycle.COMPLETED,
            PlantInstanceLifecycle.FAILED,
        )
    private val PLANTING_FACT_KINDS =
        setOf(
            PlantTemporalFactKind.PLANTING_PERIOD,
            PlantTemporalFactKind.SOWING_PERIOD,
            PlantTemporalFactKind.TRANSPLANTING_PERIOD,
        )

    data class TimingOutcome(
        val windowNote: String?,
        val timingDistance: Int?,
        val methodWindows: List<PlantingMethodTimingSummary> = emptyList(),
    )

    private data class CandidateTimingWindow(
        val fact: PlantTemporalFact,
        val kind: PlantTemporalFactKind,
        val adapted: AdaptedTemporalWindow,
        val startMonth: Int,
        val endMonth: Int,
        val inWindow: Boolean,
        val distance: Int,
        val confidence: Confidence,
    )

    fun evaluateTimingFactor(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        factors: MutableList<EvaluatedFactor>,
    ): TimingOutcome {
        val allPlantingFacts = bundle.temporalFacts.filter { it.factKind in PLANTING_FACT_KINDS }
        if (allPlantingFacts.isEmpty()) {
            factors.add(
                missingTimingFactor(
                    summary = "Planting window unknown",
                    detail = "No sowing, transplanting, or planting window is recorded for ${bundle.plant.canonicalName}.",
                    missingInfoHint = "Add planting window for ${bundle.plant.canonicalName}",
                ),
            )
            return TimingOutcome("Planting window unknown", null)
        }

        val targetKinds = resolveTargetFactKinds(context.preferredPlantingMethod)
        val allAdapted =
            allPlantingFacts.map { fact ->
                val adapted = SeasonResolver.adaptWindow(fact, context.garden.effectiveHemisphere(), context.garden)
                fact to adapted
            }
        val allMethodSummaries = buildMethodSummaries(allAdapted, condition.evaluatedMonth)

        val scopedAdapted =
            if (targetKinds != null) {
                allAdapted.filter { (fact, _) -> fact.factKind in targetKinds }
            } else {
                allAdapted
            }
        if (scopedAdapted.isEmpty()) {
            val methodLabel = context.preferredPlantingMethod?.id?.replace('_', ' ') ?: "selected method"
            val altText =
                allMethodSummaries
                    .takeIf { it.isNotEmpty() }
                    ?.joinToString("; ") { "${RecommendationSiteEvaluators.label(it.factKind.id)}: ${it.windowLabel}" }
            val detail =
                if (altText != null) {
                    "No $methodLabel window recorded for ${bundle.plant.canonicalName}. Other recorded windows: $altText."
                } else {
                    "No $methodLabel window recorded for ${bundle.plant.canonicalName}."
                }
            factors.add(
                missingTimingFactor(
                    summary = "No $methodLabel window recorded",
                    detail = detail,
                    missingInfoHint = "Add $methodLabel window for ${bundle.plant.canonicalName}",
                ),
            )
            return TimingOutcome(detail, null, allMethodSummaries)
        }

        val usableCandidates =
            scopedAdapted.mapNotNull { (fact, adapted) ->
                if (adapted.applicability == TemporalApplicability.INAPPLICABLE ||
                    adapted.applicability == TemporalApplicability.UNKNOWN
                ) {
                    return@mapNotNull null
                }
                val start = adapted.startMonth ?: return@mapNotNull null
                val end = adapted.endMonth ?: return@mapNotNull null
                val inWindow = SeasonResolver.isMonthInWindow(condition.evaluatedMonth, start, end)
                val distance = SeasonResolver.monthDistanceToWindow(condition.evaluatedMonth, start, end)
                CandidateTimingWindow(
                    fact = fact,
                    kind = fact.factKind,
                    adapted = adapted,
                    startMonth = start,
                    endMonth = end,
                    inWindow = inWindow,
                    distance = distance,
                    confidence = resolveTimingConfidence(fact, adapted),
                )
            }
        if (usableCandidates.isEmpty()) {
            val (fallbackFact, fallbackAdapted) = scopedAdapted.first()
            val reason =
                fallbackAdapted.applicabilityReason
                    ?: "Planting window data lacks usable months or applicable season."
            val summary =
                when (fallbackAdapted.applicability) {
                    TemporalApplicability.INAPPLICABLE -> "Planting window not applicable here"
                    TemporalApplicability.UNKNOWN -> "Planting window applicability unknown"
                    else -> "Planting window incomplete"
                }
            factors.add(
                missingTimingFactor(
                    summary = summary,
                    detail = reason,
                    missingInfoHint = "Add local planting window for ${bundle.plant.canonicalName}",
                    evidenceRefs = buildTimingEvidence(fallbackFact, fallbackAdapted),
                ),
            )
            return TimingOutcome(reason, null, allMethodSummaries)
        }

        val best =
            usableCandidates.minWith(
                compareBy<CandidateTimingWindow>(
                    { if (it.inWindow) 0 else 1 },
                    { it.distance },
                    { applicabilityRank(it.adapted.applicability) },
                ),
            )
        val isProtected = condition.space.spaceType in PROTECTED_SPACE_TYPES
        val timingResult = resolveTimingResult(best, isProtected)
        val allWindowsLabel =
            usableCandidates
                .joinToString(", ") { SeasonResolver.monthRangeLabel(it.startMonth, it.endMonth) }
                .distinctLabel()
        val viableAlternatives =
            usableCandidates
                .filter { it.kind != best.kind }
                .joinToString("; ") { cand ->
                    val range = SeasonResolver.monthRangeLabel(cand.startMonth, cand.endMonth)
                    val status = if (cand.inWindow) "in window" else "${cand.distance} mo away"
                    "${RecommendationSiteEvaluators.label(cand.kind.id)} $range ($status)"
                }.takeIf { it.isNotBlank() }
        factors.add(buildTimingFactor(best, timingResult, allWindowsLabel, viableAlternatives))
        val noteBase = best.adapted.adaptationSummary ?: "Windows: $allWindowsLabel"
        val finalNote = if (viableAlternatives != null) "$noteBase | Alternatives: $viableAlternatives" else noteBase
        return TimingOutcome(finalNote, best.distance, allMethodSummaries)
    }

    private fun resolveTargetFactKinds(method: PlantingMethod?): Set<PlantTemporalFactKind>? =
        when (method) {
            PlantingMethod.DIRECT_SOW -> setOf(PlantTemporalFactKind.SOWING_PERIOD)
            PlantingMethod.TRANSPLANT -> setOf(PlantTemporalFactKind.TRANSPLANTING_PERIOD)
            PlantingMethod.PLANTING_BARE_ROOT,
            PlantingMethod.PLANTING_CONTAINER,
            PlantingMethod.DIVISION,
            PlantingMethod.PROPAGATION,
            -> setOf(PlantTemporalFactKind.PLANTING_PERIOD)
            PlantingMethod.OTHER, PlantingMethod.UNKNOWN, null -> null
        }

    private fun buildMethodSummaries(
        adaptedFacts: List<Pair<PlantTemporalFact, AdaptedTemporalWindow>>,
        evaluatedMonth: Int,
    ): List<PlantingMethodTimingSummary> =
        adaptedFacts.mapNotNull { (fact, adapted) ->
            val start = adapted.startMonth ?: return@mapNotNull null
            val end = adapted.endMonth ?: return@mapNotNull null
            val inWindow = SeasonResolver.isMonthInWindow(evaluatedMonth, start, end)
            val dist = SeasonResolver.monthDistanceToWindow(evaluatedMonth, start, end)
            PlantingMethodTimingSummary(
                factKind = fact.factKind,
                windowLabel = SeasonResolver.monthRangeLabel(start, end),
                inWindow = inWindow,
                distanceMonths = dist,
                applicability = adapted.applicability,
                confidence = resolveTimingConfidence(fact, adapted),
                note = adapted.adaptationSummary,
            )
        }

    private fun applicabilityRank(applicability: TemporalApplicability): Int =
        when (applicability) {
            TemporalApplicability.DIRECT -> 0
            TemporalApplicability.ADAPTABLE -> 1
            TemporalApplicability.PARTIAL -> 2
            TemporalApplicability.UNKNOWN -> 3
            TemporalApplicability.INAPPLICABLE -> 4
        }

    internal fun resolveTimingConfidence(
        fact: PlantTemporalFact,
        adapted: AdaptedTemporalWindow,
    ): Confidence {
        val base =
            when {
                fact.confidence == Confidence.VERY_HIGH -> Confidence.HIGH
                fact.confidence != Confidence.NOT_ASSESSED -> fact.confidence
                !fact.sourceId.isNullOrBlank() -> Confidence.MODERATE
                else -> Confidence.LOW
            }
        val provenanceCapped =
            if (fact.sourceId.isNullOrBlank() && base == Confidence.HIGH) {
                Confidence.MODERATE
            } else {
                base
            }
        val afterAdaptation =
            when (adapted.applicability) {
                TemporalApplicability.DIRECT -> provenanceCapped
                TemporalApplicability.ADAPTABLE -> downgradeConfidence(provenanceCapped)
                TemporalApplicability.PARTIAL -> capConfidenceAt(downgradeConfidence(provenanceCapped), Confidence.LOW)
                TemporalApplicability.UNKNOWN, TemporalApplicability.INAPPLICABLE -> Confidence.NOT_ASSESSED
            }
        return if (adapted.derivedFromSeasonOnly && afterAdaptation == Confidence.HIGH) {
            Confidence.MODERATE
        } else {
            afterAdaptation
        }
    }

    private fun downgradeConfidence(confidence: Confidence): Confidence =
        when (confidence) {
            Confidence.VERY_HIGH, Confidence.HIGH -> Confidence.MODERATE
            Confidence.MODERATE -> Confidence.LOW
            Confidence.LOW -> Confidence.VERY_LOW
            Confidence.VERY_LOW -> Confidence.VERY_LOW
            Confidence.NOT_ASSESSED -> Confidence.NOT_ASSESSED
        }

    private fun capConfidenceAt(
        confidence: Confidence,
        max: Confidence,
    ): Confidence {
        fun rank(c: Confidence): Int =
            when (c) {
                Confidence.NOT_ASSESSED -> 0
                Confidence.VERY_LOW -> 1
                Confidence.LOW -> 2
                Confidence.MODERATE -> 3
                Confidence.HIGH -> 4
                Confidence.VERY_HIGH -> 5
            }
        return if (rank(confidence) > rank(max)) max else confidence
    }

    private fun missingTimingFactor(
        summary: String,
        detail: String,
        missingInfoHint: String,
        evidenceRefs: List<EvidenceRef> = emptyList(),
    ): EvaluatedFactor =
        EvaluatedFactor(
            dimension = SuitabilityDimension.TIMING,
            result = RecommendationFactorResult.UNKNOWN,
            confidence = Confidence.NOT_ASSESSED,
            weight = WEIGHT_HIGH,
            reasonType = RecommendationReasonType.MISSING_INFORMATION,
            shortSummary = summary,
            detailExplanation = detail,
            evidenceRefs = evidenceRefs,
            missingInfoHint = missingInfoHint,
            ruleId = RecommendationRuleRegistry.RULE_SEASONAL_TIMING,
        )

    private fun buildTimingEvidence(
        fact: PlantTemporalFact,
        adapted: AdaptedTemporalWindow,
        role: RecommendationEvidenceRole = RecommendationEvidenceRole.NEUTRAL,
    ): List<EvidenceRef> =
        buildList {
            val factSummary =
                buildString {
                    append(RecommendationSiteEvaluators.label(fact.factKind.id))
                    append(" (")
                    append(adapted.applicability.name.lowercase())
                    if (adapted.wasHemisphereAdapted) append(", hemisphere-adapted")
                    if (adapted.derivedFromSeasonOnly) append(", season-only")
                    append(")")
                }
            add(
                EvidenceRef(
                    sourceType = RecommendationEvidenceSourceType.PLANT,
                    sourceId = "${fact.plantId}:${fact.factKind.id}",
                    role = role,
                    summary = factSummary,
                ),
            )
            fact.sourceId?.takeIf { it.isNotBlank() }?.let { srcId ->
                add(
                    EvidenceRef(
                        sourceType = RecommendationEvidenceSourceType.SOURCE,
                        sourceId = srcId,
                        role = role,
                        summary = "Temporal window source for ${RecommendationSiteEvaluators.label(fact.factKind.id)}",
                    ),
                )
            }
        }

    private fun resolveTimingResult(
        best: CandidateTimingWindow,
        isProtected: Boolean,
    ): RecommendationFactorResult =
        when {
            best.inWindow -> RecommendationFactorResult.EXCELLENT
            best.distance <= 1 -> RecommendationFactorResult.MARGINAL
            isProtected && best.distance <= PROTECTED_MONTH_GRACE -> RecommendationFactorResult.MARGINAL
            else -> RecommendationFactorResult.POOR
        }

    private fun buildTimingFactor(
        best: CandidateTimingWindow,
        timingResult: RecommendationFactorResult,
        allWindowsLabel: String,
        viableAlternatives: String?,
    ): EvaluatedFactor {
        val bestLabel = SeasonResolver.monthRangeLabel(best.startMonth, best.endMonth)
        val summary =
            if (best.inWindow) {
                "In ${RecommendationSiteEvaluators.label(best.kind.id)} window ($bestLabel)"
            } else {
                "Outside window ($allWindowsLabel)"
            }
        val reasonType =
            if (timingResult == RecommendationFactorResult.EXCELLENT) {
                RecommendationReasonType.TIMING_MATCH
            } else {
                RecommendationReasonType.TIMING_CONSTRAINT
            }
        val role =
            if (timingResult == RecommendationFactorResult.EXCELLENT) {
                RecommendationEvidenceRole.SUPPORTS
            } else {
                RecommendationEvidenceRole.CONTRADICTS
            }
        val baseDetail = best.adapted.adaptationSummary ?: "Recommended window(s): $allWindowsLabel."
        val detail = if (viableAlternatives != null) "$baseDetail Other options: $viableAlternatives." else baseDetail
        return EvaluatedFactor(
            dimension = SuitabilityDimension.TIMING,
            result = timingResult,
            confidence = best.confidence,
            weight = WEIGHT_HIGH,
            reasonType = reasonType,
            shortSummary = summary,
            detailExplanation = detail,
            evidenceRefs = buildTimingEvidence(best.fact, best.adapted, role),
            ruleId = RecommendationRuleRegistry.RULE_SEASONAL_TIMING,
        )
    }

    private fun String.distinctLabel(): String =
        split(", ")
            .distinct()
            .joinToString(", ")

    fun evaluateTemperatureFactor(
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        resolvedTraits: ResolvedCultivarTraits?,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
    ) {
        val isProtected = condition.space.spaceType in PROTECTED_SPACE_TYPES
        val frostSensitivity = resolvedTraits?.frostSensitivity?.value ?: bundle.plant.frostSensitivity
        val frostOverridden = resolvedTraits?.frostSensitivity?.isOverridden == true
        val isFrostTender = frostSensitivity in FROST_TENDER_LEVELS
        when {
            condition.frostRiskActive && isFrostTender ->
                addFrostFactor(bundle, frostSensitivity, frostOverridden, condition, factors, conditions)
            bundle.plant.temperatureClass == TemperatureClass.COOL_SEASON &&
                condition.currentSeason == Season.SUMMER &&
                (bundle.plant.heatTolerance == null || bundle.plant.heatTolerance == HeatTolerance.UNKNOWN) ->
                factors.add(
                    EvaluatedFactor(
                        dimension = SuitabilityDimension.TEMPERATURE,
                        result = RecommendationFactorResult.MARGINAL,
                        confidence = Confidence.MODERATE,
                        weight = WEIGHT_MEDIUM,
                        reasonType = RecommendationReasonType.TEMPERATURE_CONSTRAINT,
                        shortSummary = "Summer heat stress risk (bolting)",
                        detailExplanation = "Cool-season crop may bolt in summer warmth; provide shade or wait for cooler weather.",
                        ruleId = RecommendationRuleRegistry.RULE_HEAT_TOLERANCE,
                    ),
                )
            bundle.plant.temperatureClass != null ->
                factors.add(
                    EvaluatedFactor(
                        dimension = SuitabilityDimension.TEMPERATURE,
                        result = RecommendationFactorResult.GOOD,
                        confidence = Confidence.MODERATE,
                        weight = WEIGHT_MEDIUM,
                        reasonType = RecommendationReasonType.TEMPERATURE_MATCH,
                        shortSummary = "Matches ${RecommendationSiteEvaluators.label(condition.currentSeason.id)} climate",
                        detailExplanation =
                            "${RecommendationSiteEvaluators.label(bundle.plant.temperatureClass.id)} crop aligns with " +
                                "${RecommendationSiteEvaluators.label(condition.currentSeason.id)} season.",
                        ruleId = RecommendationRuleRegistry.RULE_TEMPERATURE_RANGE,
                    ),
                )
        }
        evaluateTemperatureBounds(bundle, condition, isProtected, factors, conditions)
    }

    private fun addFrostFactor(
        bundle: PlantKnowledgeBundle,
        frostSensitivity: FrostSensitivity?,
        cultivarSpecific: Boolean,
        condition: SpaceConditionSummary,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
    ) {
        val sensitivityLabel = RecommendationSiteEvaluators.label(frostSensitivity?.id ?: "tender")
        factors.add(
            EvaluatedFactor(
                dimension = SuitabilityDimension.FROST,
                result = RecommendationFactorResult.POOR,
                confidence = Confidence.HIGH,
                weight = WEIGHT_CRITICAL,
                reasonType = RecommendationReasonType.TEMPERATURE_CONSTRAINT,
                shortSummary = "Frost risk for $sensitivityLabel crop",
                detailExplanation =
                    "Frost/winter risk in ${RecommendationSiteEvaluators.label(condition.currentSeason.id)} " +
                        "for frost-sensitive ${bundle.plant.canonicalName}.",
                ruleId = RecommendationRuleRegistry.RULE_FROST_RISK,
                cultivarSpecific = cultivarSpecific,
            ),
        )
        conditions.add(
            ConditionRequirement(
                title = "Frost protection",
                detail = "Start indoors, wait until after last frost, or add cloches.",
                mitigatesDimension = SuitabilityDimension.FROST,
                mitigatesRuleId = RecommendationRuleRegistry.RULE_FROST_RISK,
            ),
        )
    }

    private fun evaluateTemperatureBounds(
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        isProtected: Boolean,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
    ) {
        val minFact = bundle.numericFacts.firstOrNull { it.factKind == PlantNumericFactKind.MINIMUM_TEMPERATURE }
        val maxFact = bundle.numericFacts.firstOrNull { it.factKind == PlantNumericFactKind.MAXIMUM_TEMPERATURE }
        val germFact = bundle.numericFacts.firstOrNull { it.factKind == PlantNumericFactKind.GERMINATION_TEMPERATURE }
        val minC = minFact?.let { toCelsius(it.minValue ?: it.typicalValue, it.unit) }
        val maxC = maxFact?.let { toCelsius(it.maxValue ?: it.typicalValue, it.unit) }
        val germMinC = germFact?.let { toCelsius(it.minValue, it.unit) }

        val tempC = condition.temperatureC.value
        if (tempC == null) {
            if (minC != null || maxC != null || germMinC != null) {
                val rangeParts =
                    buildList {
                        minC?.let { add("min ${it.toInt()}°C") }
                        maxC?.let { add("max ${it.toInt()}°C") }
                        germMinC?.let { add("germination ${it.toInt()}°C+") }
                    }.joinToString(", ")
                factors.add(
                    EvaluatedFactor(
                        dimension = SuitabilityDimension.TEMPERATURE,
                        result = RecommendationFactorResult.UNKNOWN,
                        confidence = Confidence.NOT_ASSESSED,
                        weight = WEIGHT_MEDIUM,
                        reasonType = RecommendationReasonType.MISSING_INFORMATION,
                        shortSummary = "Site temperature not yet recorded",
                        detailExplanation =
                            "${bundle.plant.canonicalName} has recorded temperature bounds ($rangeParts), " +
                                "but no temperature measurement is available for ${condition.space.name}.",
                        missingInfoHint = "Record soil or air temperature for ${condition.space.name}",
                        ruleId = RecommendationRuleRegistry.RULE_TEMPERATURE_RANGE,
                    ),
                )
            }
            return
        }
        if (minC != null && tempC < minC) {
            addBelowMinTempFactor(bundle, condition, tempC, minC, isProtected, factors, conditions)
            return
        }
        if (maxC != null && tempC > maxC) {
            addAboveMaxTempFactor(bundle, condition, tempC, maxC, isProtected, factors)
            return
        }
        evaluateGerminationWindow(tempC, germFact, condition, factors)
    }

    @Suppress("LongParameterList")
    private fun addBelowMinTempFactor(
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        tempC: Double,
        minC: Double,
        isProtected: Boolean,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
    ) {
        val isSevere = (minC - tempC) > TEMP_MARGINAL_TOLERANCE_C && !isProtected
        factors.add(
            EvaluatedFactor(
                dimension = SuitabilityDimension.TEMPERATURE,
                result = if (isSevere) RecommendationFactorResult.POOR else RecommendationFactorResult.MARGINAL,
                confidence = condition.temperatureC.confidence,
                weight = if (isSevere) WEIGHT_HIGH else WEIGHT_MEDIUM,
                reasonType = RecommendationReasonType.TEMPERATURE_CONSTRAINT,
                shortSummary = "Site ${tempC.toInt()}°C below ${minC.toInt()}°C minimum",
                detailExplanation = "${bundle.plant.canonicalName} tolerates down to ${minC.toInt()}°C; measured ${tempC.toInt()}°C.",
                evidenceRefs = condition.temperatureC.sourceEvidence,
                ruleId = RecommendationRuleRegistry.RULE_TEMPERATURE_RANGE,
            ),
        )
        conditions.add(
            ConditionRequirement(
                title = "Warmth protection",
                detail = "Use cold frame, fleece, or delay until soil warms.",
                mitigatesDimension = SuitabilityDimension.TEMPERATURE,
                mitigatesRuleId = RecommendationRuleRegistry.RULE_TEMPERATURE_RANGE,
            ),
        )
    }

    @Suppress("LongParameterList")
    private fun addAboveMaxTempFactor(
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        tempC: Double,
        maxC: Double,
        isProtected: Boolean,
        factors: MutableList<EvaluatedFactor>,
    ) {
        val isSevereHeat = (tempC - maxC) > TEMP_MARGINAL_TOLERANCE_C * 2 && !isProtected
        factors.add(
            EvaluatedFactor(
                dimension = SuitabilityDimension.TEMPERATURE,
                result = if (isSevereHeat) RecommendationFactorResult.POOR else RecommendationFactorResult.MARGINAL,
                confidence = condition.temperatureC.confidence,
                weight = if (isSevereHeat) WEIGHT_HIGH else WEIGHT_MEDIUM,
                reasonType = RecommendationReasonType.TEMPERATURE_CONSTRAINT,
                shortSummary = "Site ${tempC.toInt()}°C exceeds ${maxC.toInt()}°C ideal max",
                detailExplanation = "Warm conditions (${tempC.toInt()}°C) may stress ${bundle.plant.canonicalName}.",
                evidenceRefs = condition.temperatureC.sourceEvidence,
                ruleId = RecommendationRuleRegistry.RULE_TEMPERATURE_RANGE,
            ),
        )
    }

    private fun evaluateGerminationWindow(
        tempC: Double,
        germFact: PlantNumericFact?,
        condition: SpaceConditionSummary,
        factors: MutableList<EvaluatedFactor>,
    ) {
        if (germFact == null) return
        val minG = toCelsius(germFact.minValue, germFact.unit) ?: return
        val maxG = toCelsius(germFact.maxValue, germFact.unit) ?: minG
        when {
            tempC in minG..maxG ->
                factors.add(
                    EvaluatedFactor(
                        dimension = SuitabilityDimension.TEMPERATURE,
                        result = RecommendationFactorResult.EXCELLENT,
                        confidence = condition.temperatureC.confidence,
                        weight = WEIGHT_LOW,
                        reasonType = RecommendationReasonType.TEMPERATURE_MATCH,
                        shortSummary = "Soil/site ${tempC.toInt()}°C ideal for germination",
                        detailExplanation = "Germination range is ${minG.toInt()}–${maxG.toInt()}°C.",
                        evidenceRefs = condition.temperatureC.sourceEvidence,
                        ruleId = RecommendationRuleRegistry.RULE_TEMPERATURE_RANGE,
                    ),
                )
            tempC < minG -> {
                val tooCold = (minG - tempC) > TEMP_MARGINAL_TOLERANCE_C
                factors.add(
                    EvaluatedFactor(
                        dimension = SuitabilityDimension.TEMPERATURE,
                        result = RecommendationFactorResult.MARGINAL,
                        confidence = condition.temperatureC.confidence,
                        weight = if (tooCold) WEIGHT_MEDIUM else WEIGHT_LOW,
                        reasonType = RecommendationReasonType.TEMPERATURE_CONSTRAINT,
                        shortSummary =
                            if (tooCold) {
                                "Too cold for direct germination (${tempC.toInt()}°C vs ${minG.toInt()}°C)"
                            } else {
                                "Cool for direct germination (${tempC.toInt()}°C vs ${minG.toInt()}°C)"
                            },
                        detailExplanation = "Germination is unreliable below ${minG.toInt()}°C; pre-sprout indoors or wait.",
                        evidenceRefs = condition.temperatureC.sourceEvidence,
                        ruleId = RecommendationRuleRegistry.RULE_TEMPERATURE_RANGE,
                    ),
                )
            }
        }
    }

    fun evaluateRotationAndRelationships(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        factors: MutableList<EvaluatedFactor>,
        effectiveInstances: List<PlantInstance> = context.plantInstances,
    ) {
        evaluateRotationHistory(context, bundle, effectiveInstances, factors)
        evaluateNeighborRelationships(context, bundle, effectiveInstances, factors)
    }

    private fun evaluateRotationHistory(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        effectiveInstances: List<PlantInstance>,
        factors: MutableList<EvaluatedFactor>,
    ) {
        val candidateGroups =
            bundle.multiValues
                .filterIsInstance<PlantMultiValue.Rotation>()
                .map { it.rotationGroupId }
                .toSet()
        val requiredRotationYears = resolveRotationWindowYears(bundle.plant.family, candidateGroups)
        val requiredRotationDays = requiredRotationYears * DAYS_PER_YEAR
        val pastInstances = collectPastInstancesInSpace(context)
        val historyValidToByInstanceId =
            context.plantHistoryInSpace
                .filter { it.growingSpaceId == context.space.id }
                .groupBy { it.plantInstanceId }
                .mapValues { (_, rows) -> rows.maxOf { it.validTo } }
        val recentConflicts =
            pastInstances
                .mapNotNull { past ->
                    if (!isSameRotationFamily(context, bundle, candidateGroups, past)) return@mapNotNull null
                    val ageDays =
                        instanceAgeDays(
                            instance = past,
                            isCurrentSpace = past.growingSpaceId == context.space.id,
                            historyValidToMillis = historyValidToByInstanceId[past.id],
                            nowMillis = context.nowMillis,
                            zoneId = context.garden.resolvedZoneId(),
                        )
                    if (ageDays > requiredRotationDays) null else past to ageDays
                }.sortedBy { it.second }
        val activeSameFamily =
            effectiveInstances.any { inst ->
                inst.growingSpaceId == context.space.id &&
                    inst.status == RecordStatus.ACTIVE &&
                    inst.lifecycle !in PAST_LIFECYCLES &&
                    isSameRotationFamily(context, bundle, candidateGroups, inst)
            }

        val worst = recentConflicts.firstOrNull()
        if (worst != null) {
            factors.add(buildRotationConflictFactor(context, worst.first, worst.second, requiredRotationYears))
        } else if (pastInstances.isNotEmpty() && candidateGroups.isNotEmpty() && !activeSameFamily) {
            factors.add(
                EvaluatedFactor(
                    dimension = SuitabilityDimension.ROTATION,
                    result = RecommendationFactorResult.GOOD,
                    confidence = Confidence.MODERATE,
                    weight = WEIGHT_LOW,
                    reasonType = RecommendationReasonType.ROTATION_COMPATIBLE,
                    shortSummary = "Good rotation fit after prior crops",
                    detailExplanation = "Distinct or well-rested rotation group for ${context.space.name}.",
                    ruleId = RecommendationRuleRegistry.RULE_ROTATION_HISTORY,
                ),
            )
        }
    }

    private fun buildRotationConflictFactor(
        context: GardenContextInput,
        conflict: PlantInstance,
        ageDays: Double,
        requiredRotationYears: Double,
    ): EvaluatedFactor {
        val pastName = context.allPlantsById[conflict.plantId]?.canonicalName ?: "related crop"
        val isRecent = ageDays <= RECENT_ROTATION_DAYS
        val yearsAgo = ageDays / DAYS_PER_YEAR
        val recencyDesc = if (isRecent) "recently grown" else String.format(java.util.Locale.US, "%.1f yr ago", yearsAgo)
        return EvaluatedFactor(
            dimension = SuitabilityDimension.ROTATION,
            result = RecommendationFactorResult.MARGINAL,
            confidence = Confidence.MODERATE,
            weight = if (isRecent) WEIGHT_HIGH else WEIGHT_LOW,
            reasonType = RecommendationReasonType.ROTATION_RISK,
            shortSummary = "Same rotation family $recencyDesc ($pastName)",
            detailExplanation =
                "Growing $pastName in this space $recencyDesc increases soil disease/depletion risk " +
                    "(recommended break: ${requiredRotationYears.toInt()} years).",
            evidenceRefs =
                listOf(
                    EvidenceRef(
                        RecommendationEvidenceSourceType.PLANT_INSTANCE,
                        conflict.id,
                        RecommendationEvidenceRole.CONTRADICTS,
                        "Past $pastName in space",
                    ),
                ),
            ruleId = RecommendationRuleRegistry.RULE_ROTATION_HISTORY,
        )
    }

    internal fun resolveRotationWindowYears(
        family: String?,
        rotationGroups: Set<String>,
    ): Double {
        val famLower = family?.lowercase()
        val needsExtended =
            (famLower != null && famLower in EXTENDED_ROTATION_FAMILIES) ||
                rotationGroups.any { it.lowercase() in EXTENDED_ROTATION_GROUPS }
        return if (needsExtended) EXTENDED_ROTATION_YEARS else DEFAULT_ROTATION_YEARS
    }

    private fun collectPastInstancesInSpace(context: GardenContextInput): List<PlantInstance> {
        val inSpace = context.plantInstances.filter { it.growingSpaceId == context.space.id && it.lifecycle in PAST_LIFECYCLES }
        val historical =
            context.plantInstances.filter { inst ->
                (inst.lifecycle in PAST_LIFECYCLES || inst.growingSpaceId != context.space.id) &&
                    context.plantHistoryInSpace.any { it.plantInstanceId == inst.id && it.growingSpaceId == context.space.id }
            }
        return (inSpace + historical).distinctBy { it.id }
    }

    private fun isSameRotationFamily(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        candidateGroups: Set<String>,
        past: PlantInstance,
    ): Boolean {
        val pastGroups =
            context.multiValuesByPlantId[past.plantId]
                .orEmpty()
                .filterIsInstance<PlantMultiValue.Rotation>()
                .map { it.rotationGroupId }
                .toSet()
        val pastPlant = context.allPlantsById[past.plantId]
        return (candidateGroups.isNotEmpty() && candidateGroups.intersect(pastGroups).isNotEmpty()) ||
            (bundle.plant.family != null && bundle.plant.family == pastPlant?.family)
    }

    private fun instanceAgeDays(
        instance: PlantInstance,
        isCurrentSpace: Boolean,
        historyValidToMillis: Long?,
        nowMillis: Long,
        zoneId: ZoneId,
    ): Double {
        val nowDate = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val historyExitDate = historyValidToMillis?.let { Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate() }
        val refDate =
            if (!isCurrentSpace && historyExitDate != null) {
                historyExitDate
            } else {
                instance.removedDate?.date ?: historyExitDate ?: instance.plantedDate?.date
            }
        return if (refDate != null) {
            ChronoUnit.DAYS
                .between(refDate, nowDate)
                .coerceAtLeast(0L)
                .toDouble()
        } else {
            val fallbackMillis = historyValidToMillis ?: instance.updatedAt
            ((nowMillis - fallbackMillis).coerceAtLeast(0L) / SoilProfileInference.MILLIS_PER_DAY.toDouble())
        }
    }

    private fun evaluateNeighborRelationships(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        effectiveInstances: List<PlantInstance>,
        factors: MutableList<EvaluatedFactor>,
    ) {
        val activeByPlantId =
            effectiveInstances
                .filter {
                    it.growingSpaceId == context.space.id &&
                        it.status == RecordStatus.ACTIVE &&
                        it.lifecycle !in PAST_LIFECYCLES
                }.groupBy { it.plantId }

        activeByPlantId.forEach { (neighborPlantId, instances) ->
            if (neighborPlantId == bundle.plant.id) return@forEach
            val rel = resolveBidirectionalRelationship(bundle, context, neighborPlantId) ?: return@forEach
            val neighborName = context.allPlantsById[neighborPlantId]?.canonicalName ?: "neighbor"
            val totalCount = instances.sumOf { (it.quantity ?: 1).coerceAtLeast(1) }
            val countLabel = if (totalCount > 1) " ($totalCount)" else ""
            val primary = instances.first()
            buildNeighborFactor(rel, neighborName, countLabel, primary.id)?.let(factors::add)
        }
    }

    internal fun resolveBidirectionalRelationship(
        bundle: PlantKnowledgeBundle,
        context: GardenContextInput,
        otherPlantId: String,
    ): com.mytuin.gardenplanner.domain.model.plant.PlantRelationship? {
        val forward = bundle.relationships.filter { it.relatedPlantId == otherPlantId }
        val reverse =
            context.relationshipsByPlantId[otherPlantId]
                .orEmpty()
                .filter { it.relatedPlantId == bundle.plant.id }
        val all = forward + reverse
        if (all.isEmpty()) return null
        return all.minByOrNull { relationshipPriority(it.relationshipType) }
    }

    private val RELATIONSHIP_PRIORITY =
        listOf(
            PlantRelationshipType.AVOID,
            PlantRelationshipType.COMPETITIVE,
            PlantRelationshipType.POLLINATION_PARTNER,
            PlantRelationshipType.SUPPORTS,
            PlantRelationshipType.COMPANION,
        )

    private fun relationshipPriority(type: PlantRelationshipType): Int {
        val idx = RELATIONSHIP_PRIORITY.indexOf(type)
        return if (idx >= 0) idx else RELATIONSHIP_PRIORITY.size
    }

    private fun buildNeighborFactor(
        rel: com.mytuin.gardenplanner.domain.model.plant.PlantRelationship,
        neighborName: String,
        countLabel: String,
        sourceInstanceId: String,
    ): EvaluatedFactor? =
        when (rel.relationshipType) {
            PlantRelationshipType.COMPANION, PlantRelationshipType.POLLINATION_PARTNER, PlantRelationshipType.SUPPORTS ->
                EvaluatedFactor(
                    dimension = SuitabilityDimension.RELATIONSHIPS,
                    result = RecommendationFactorResult.GOOD,
                    confidence = rel.confidence ?: Confidence.MODERATE,
                    weight = WEIGHT_LOW,
                    reasonType = RecommendationReasonType.RELATIONSHIP_SUPPORT,
                    shortSummary = "Companion with active $neighborName$countLabel",
                    detailExplanation = rel.reason ?: "Known beneficial companion for $neighborName.",
                    evidenceRefs =
                        listOf(
                            EvidenceRef(
                                RecommendationEvidenceSourceType.PLANT_INSTANCE,
                                sourceInstanceId,
                                RecommendationEvidenceRole.SUPPORTS,
                                "Active companion $neighborName$countLabel in bed",
                            ),
                        ),
                    ruleId = RecommendationRuleRegistry.RULE_ACTIVE_NEIGHBOR,
                )
            PlantRelationshipType.AVOID, PlantRelationshipType.COMPETITIVE ->
                EvaluatedFactor(
                    dimension = SuitabilityDimension.RELATIONSHIPS,
                    result = RecommendationFactorResult.MARGINAL,
                    confidence = rel.confidence ?: Confidence.MODERATE,
                    weight = if (rel.relationshipType == PlantRelationshipType.AVOID) WEIGHT_HIGH else WEIGHT_MEDIUM,
                    reasonType = RecommendationReasonType.ENVIRONMENTAL_CONSTRAINT,
                    shortSummary = "Avoid planting near active $neighborName$countLabel",
                    detailExplanation = rel.reason ?: "Known negative interaction with $neighborName in this bed.",
                    evidenceRefs =
                        listOf(
                            EvidenceRef(
                                RecommendationEvidenceSourceType.PLANT_INSTANCE,
                                sourceInstanceId,
                                RecommendationEvidenceRole.WEAKLY_CONTRADICTS,
                                "Active $neighborName$countLabel nearby",
                            ),
                        ),
                    ruleId = RecommendationRuleRegistry.RULE_ACTIVE_NEIGHBOR,
                )
            else -> null
        }

    private fun toCelsius(
        value: Double?,
        unit: QuantityUnit?,
    ): Double? {
        if (value == null) return null
        return if (unit == QuantityUnit.FAHRENHEIT) (value - FAHRENHEIT_OFFSET) * FAHRENHEIT_SCALE else value
    }
}
