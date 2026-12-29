package com.mytuin.gardenplanner.domain.recommendations

import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.effectiveHemisphere
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.model.plant.PlantRelationship
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.plant.ResolvedCultivarTraits
import com.mytuin.gardenplanner.domain.rules.SeasonResolver
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantingStockType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceRole
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationReasonType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension
import com.mytuin.gardenplanner.domain.vocabulary.TemperatureClass
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * Evaluates succession planting relationships, temporal bed clearance for
 * future target-month planning, and whether a crop has enough remaining
 * safe-season runway to germinate, grow, and mature/fruit.
 */
@Suppress("TooManyFunctions")
internal object RecommendationSuccessionAndTimingEvaluator {
    private const val WEIGHT_LOW = 0.5
    private const val WEIGHT_MEDIUM = 1.0
    private const val WEIGHT_HIGH = 1.5
    private const val RECENT_SUCCESSION_DAYS = 180L
    private const val QUICK_CATCH_CROP_MAX_DAYS = 45
    private const val PROTECTED_GRACE_DAYS = 60
    private const val TIGHT_RUNWAY_BUFFER_DAYS = 14
    private const val MONTHS_IN_YEAR = 12
    private const val SH_WARM_SEASON_END_MONTH = 5
    private const val NH_WARM_SEASON_END_MONTH = 10
    private const val SH_COOL_SEASON_END_MONTH = 12
    private const val NH_COOL_SEASON_END_MONTH = 6
    private const val MAX_WARM_RUNWAY_MONTHS = 9
    private const val MAX_COOL_RUNWAY_MONTHS = 6

    private val PAST_LIFECYCLES =
        setOf(
            PlantInstanceLifecycle.HARVESTED,
            PlantInstanceLifecycle.REMOVED,
            PlantInstanceLifecycle.COMPLETED,
            PlantInstanceLifecycle.FAILED,
        )
    private val FROST_TENDER_LEVELS = setOf(FrostSensitivity.VERY_SENSITIVE, FrostSensitivity.SENSITIVE)
    private val PROTECTED_SPACES = setOf(GrowingSpaceType.GREENHOUSE, GrowingSpaceType.POLYTUNNEL)

    /**
     * When evaluating for a future targetMonth, excludes active crops in the space
     * expected to finish before that target month starts.
     */
    fun effectiveInstancesForOccupancy(
        context: GardenContextInput,
        numericFactsByPlantId: Map<String, List<PlantNumericFact>>,
        temporalFactsByPlantId: Map<String, List<PlantTemporalFact>>,
        cultivarOverridesById: Map<String, CultivarTraitOverride>,
    ): List<PlantInstance> {
        val targetMonth = context.targetMonth ?: return context.plantInstances
        val zoneId = context.garden.resolvedZoneId()
        val nowDate = Instant.ofEpochMilli(context.nowMillis).atZone(zoneId).toLocalDate()
        if (targetMonth == nowDate.monthValue) return context.plantInstances

        val targetDate = resolveNextOccurrenceOfMonth(nowDate, targetMonth)
        return context.plantInstances.filter { inst ->
            if (!isActiveUnplannedInSpace(inst, context.space.id)) {
                true
            } else {
                !isExpectedToClearBefore(
                    instance = inst,
                    targetDate = targetDate,
                    hemisphere = context.garden.effectiveHemisphere(),
                    numericFacts = numericFactsByPlantId[inst.plantId].orEmpty(),
                    temporalFacts = temporalFactsByPlantId[inst.plantId].orEmpty(),
                    override = inst.cultivarId?.let { cultivarOverridesById[it] },
                )
            }
        }
    }

    private fun isActiveUnplannedInSpace(
        inst: PlantInstance,
        spaceId: String,
    ): Boolean {
        val inSpace = inst.growingSpaceId == spaceId && inst.status == RecordStatus.ACTIVE
        return inSpace && inst.lifecycle !in PAST_LIFECYCLES && inst.lifecycle != PlantInstanceLifecycle.PLANNED
    }

    private fun isExpectedToClearBefore(
        instance: PlantInstance,
        targetDate: LocalDate,
        hemisphere: Hemisphere,
        numericFacts: List<PlantNumericFact>,
        temporalFacts: List<PlantTemporalFact>,
        override: CultivarTraitOverride?,
    ): Boolean {
        val planted = instance.plantedDate?.date
        val dtm = resolveClearanceDays(numericFacts, override)
        if (planted != null && dtm != null && dtm > 0) {
            val germ =
                if (instance.plantingStock == null || instance.plantingStock == PlantingStockType.SEED) {
                    resolveGerminationDays(numericFacts)
                } else {
                    0
                }
            return !planted.plusDays((dtm + germ).toLong()).isAfter(targetDate)
        }
        val harvestFact = temporalFacts.firstOrNull { it.factKind == PlantTemporalFactKind.HARVEST_PERIOD } ?: return false
        val adapted = SeasonResolver.adaptWindow(harvestFact, hemisphere)
        val endMonth = adapted.endMonth ?: return false
        val monthsPastEnd = (targetDate.monthValue - endMonth + MONTHS_IN_YEAR) % MONTHS_IN_YEAR
        return !SeasonResolver.isMonthInWindow(targetDate.monthValue, adapted.startMonth ?: endMonth, endMonth) &&
            monthsPastEnd in 1..2
    }

    private fun resolveClearanceDays(
        numericFacts: List<PlantNumericFact>,
        override: CultivarTraitOverride?,
    ): Int? {
        val overrideDays = override?.daysToMaturityTypical ?: override?.daysToMaturityMax ?: override?.daysToMaturityMin
        if (overrideDays != null) return overrideDays
        val fact = numericFacts.firstOrNull { it.factKind == PlantNumericFactKind.DAYS_TO_MATURITY }
        return fact?.let { (it.maxValue ?: it.typicalValue ?: it.minValue)?.toInt() }
    }

    private fun resolveGerminationDays(numericFacts: List<PlantNumericFact>): Int {
        val fact = numericFacts.firstOrNull { it.factKind == PlantNumericFactKind.GERMINATION_TIME }
        return fact?.let { (it.typicalValue ?: it.maxValue ?: it.minValue)?.toInt() } ?: 0
    }

    fun evaluateSuccessionFit(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        factors: MutableList<EvaluatedFactor>,
        resolvedTraits: ResolvedCultivarTraits? = null,
    ) {
        val zoneId = context.garden.resolvedZoneId()
        val nowDate = Instant.ofEpochMilli(context.nowMillis).atZone(zoneId).toLocalDate()
        val recentPast = collectRecentPastInstances(context, nowDate)
        val activeInSpace =
            context.plantInstances.filter {
                it.growingSpaceId == context.space.id &&
                    it.status == RecordStatus.ACTIVE &&
                    it.lifecycle !in PAST_LIFECYCLES
            }

        evaluatePastSuccessionMatch(context, bundle, recentPast, factors)
        evaluateActiveFollowOnMatch(context, bundle, activeInSpace, factors)
        evaluateQuickCatchCropOption(context, bundle, recentPast, activeInSpace, resolvedTraits, factors)
    }

    private fun collectRecentPastInstances(
        context: GardenContextInput,
        nowDate: LocalDate,
    ): List<PlantInstance> {
        val zoneId = context.garden.resolvedZoneId()
        val historyValidToByInstanceId =
            context.plantHistoryInSpace
                .filter { it.growingSpaceId == context.space.id }
                .groupBy { it.plantInstanceId }
                .mapValues { (_, rows) -> rows.maxOf { it.validTo } }
        val inSpace =
            context.plantInstances.filter { inst ->
                inst.growingSpaceId == context.space.id && inst.lifecycle in PAST_LIFECYCLES
            }
        val fromHistory =
            context.plantInstances.filter { inst ->
                (inst.lifecycle in PAST_LIFECYCLES || inst.growingSpaceId != context.space.id) &&
                    inst.id in historyValidToByInstanceId
            }
        return (inSpace + fromHistory)
            .distinctBy { it.id }
            .filter { inst ->
                val historyValidToMillis = historyValidToByInstanceId[inst.id]
                val historyExitDate = historyValidToMillis?.let { Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate() }
                val isCurrentSpace = inst.growingSpaceId == context.space.id
                val refDate =
                    if (!isCurrentSpace && historyExitDate != null) {
                        historyExitDate
                    } else {
                        inst.removedDate?.date ?: historyExitDate ?: inst.plantedDate?.date
                    }
                if (refDate != null) {
                    ChronoUnit.DAYS.between(refDate, nowDate).coerceAtLeast(0L) <= RECENT_SUCCESSION_DAYS
                } else {
                    val fallbackMillis = historyValidToMillis ?: inst.updatedAt
                    SoilProfileInference.daysSinceEpochMillis(fallbackMillis, context.nowMillis) <= RECENT_SUCCESSION_DAYS
                }
            }
    }

    private fun evaluatePastSuccessionMatch(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        recentPast: List<PlantInstance>,
        factors: MutableList<EvaluatedFactor>,
    ) {
        recentPast
            .groupBy { it.plantId }
            .forEach { (pastPlantId, instances) ->
                if (pastPlantId == bundle.plant.id) return@forEach
                val rel = findSuccessionEdge(bundle, context, pastPlantId) ?: return@forEach
                val pastName = context.allPlantsById[pastPlantId]?.canonicalName ?: "previous crop"
                factors.add(
                    EvaluatedFactor(
                        dimension = SuitabilityDimension.ROTATION,
                        result = RecommendationFactorResult.GOOD,
                        confidence = rel.confidence ?: Confidence.MODERATE,
                        weight = WEIGHT_LOW,
                        reasonType = RecommendationReasonType.ROTATION_COMPATIBLE,
                        shortSummary = "Good succession after $pastName",
                        detailExplanation = rel.reason ?: "Recommended follow-on crop after recently cleared $pastName.",
                        evidenceRefs =
                            listOf(
                                EvidenceRef(
                                    RecommendationEvidenceSourceType.PLANT_INSTANCE,
                                    instances.first().id,
                                    RecommendationEvidenceRole.SUPPORTS,
                                    "Recent $pastName in space",
                                ),
                            ),
                        ruleId = RecommendationRuleRegistry.RULE_SUCCESSION_FIT,
                    ),
                )
            }
    }

    private fun evaluateActiveFollowOnMatch(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        activeInSpace: List<PlantInstance>,
        factors: MutableList<EvaluatedFactor>,
    ) {
        activeInSpace
            .groupBy { it.plantId }
            .forEach { (activePlantId, instances) ->
                if (activePlantId == bundle.plant.id) return@forEach
                val rel = findSuccessionEdge(bundle, context, activePlantId) ?: return@forEach
                val activeName = context.allPlantsById[activePlantId]?.canonicalName ?: "current crop"
                val isPlanned = instances.all { it.lifecycle == PlantInstanceLifecycle.PLANNED }
                val summary =
                    if (isPlanned) {
                        "Succession pair with planned $activeName"
                    } else {
                        "Succession option once $activeName clears"
                    }
                factors.add(
                    EvaluatedFactor(
                        dimension = SuitabilityDimension.ROTATION,
                        result = RecommendationFactorResult.GOOD,
                        confidence = rel.confidence ?: Confidence.MODERATE,
                        weight = WEIGHT_LOW,
                        reasonType = RecommendationReasonType.ROTATION_COMPATIBLE,
                        shortSummary = summary,
                        detailExplanation = rel.reason ?: "Pairs sequentially with $activeName in the same bed.",
                        evidenceRefs =
                            listOf(
                                EvidenceRef(
                                    RecommendationEvidenceSourceType.PLANT_INSTANCE,
                                    instances.first().id,
                                    RecommendationEvidenceRole.SUPPORTS,
                                    "Succession link with $activeName",
                                ),
                            ),
                        ruleId = RecommendationRuleRegistry.RULE_SUCCESSION_FIT,
                    ),
                )
            }
    }

    @Suppress("LongParameterList")
    private fun evaluateQuickCatchCropOption(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        recentPast: List<PlantInstance>,
        activeInSpace: List<PlantInstance>,
        resolvedTraits: ResolvedCultivarTraits?,
        factors: MutableList<EvaluatedFactor>,
    ) {
        if (recentPast.isEmpty() || activeInSpace.isNotEmpty()) return
        if (factors.any { it.ruleId == RecommendationRuleRegistry.RULE_SUCCESSION_FIT }) return
        val dtm = resolveCandidateMaturityDays(bundle, resolvedTraits) ?: return
        if (dtm > QUICK_CATCH_CROP_MAX_DAYS) return
        val cultivarApplied = resolvedTraits?.daysToMaturity?.isOverridden == true
        factors.add(
            EvaluatedFactor(
                dimension = SuitabilityDimension.ROTATION,
                result = RecommendationFactorResult.GOOD,
                confidence = Confidence.MODERATE,
                weight = WEIGHT_LOW,
                reasonType = RecommendationReasonType.ROTATION_COMPATIBLE,
                shortSummary = "Fast catch-crop (~$dtm days) for cleared bed",
                detailExplanation =
                    "${bundle.plant.canonicalName} matures in ~$dtm days and fits neatly in ${context.space.name} " +
                        "between main seasonal plantings.",
                ruleId = RecommendationRuleRegistry.RULE_SUCCESSION_FIT,
                cultivarSpecific = cultivarApplied,
            ),
        )
    }

    private fun findSuccessionEdge(
        bundle: PlantKnowledgeBundle,
        context: GardenContextInput,
        otherPlantId: String,
    ): PlantRelationship? {
        val forward =
            bundle.relationships.firstOrNull {
                it.relatedPlantId == otherPlantId && it.relationshipType == PlantRelationshipType.SUCCESSION
            }
        if (forward != null) return forward
        return context.relationshipsByPlantId[otherPlantId]
            ?.firstOrNull { it.relatedPlantId == bundle.plant.id && it.relationshipType == PlantRelationshipType.SUCCESSION }
    }

    @Suppress("LongParameterList")
    fun evaluateMaturityWindow(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        resolvedTraits: ResolvedCultivarTraits?,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
    ) {
        if (bundle.plant.lifecycle == PlantLifecycle.PERENNIAL || bundle.plant.lifecycle == PlantLifecycle.BIENNIAL) return
        val hemisphere = context.garden.effectiveHemisphere()
        if (hemisphere == Hemisphere.EQUATORIAL || hemisphere == Hemisphere.UNKNOWN || hemisphere == Hemisphere.GLOBAL) return

        val dtmDays = resolveCandidateMaturityDays(bundle, resolvedTraits)
        if (dtmDays == null || dtmDays <= 0) return

        val germDays = resolveGerminationDays(bundle.numericFacts)
        val totalDaysNeeded = dtmDays + germDays
        val isProtected = condition.space.spaceType in PROTECTED_SPACES
        val frostSensitive = (resolvedTraits?.frostSensitivity?.value ?: bundle.plant.frostSensitivity) in FROST_TENDER_LEVELS
        val tempClass = bundle.plant.temperatureClass
        val cultivarApplied = resolvedTraits?.daysToMaturity?.isOverridden == true
        val startDate = resolveEvaluationStartDate(context)

        when {
            tempClass == TemperatureClass.WARM_SEASON || frostSensitive ->
                evaluateWarmRunway(
                    bundle = bundle,
                    startDate = startDate,
                    hemisphere = hemisphere,
                    totalDaysNeeded = totalDaysNeeded,
                    germDays = germDays,
                    isProtected = isProtected,
                    cultivarApplied = cultivarApplied,
                    factors = factors,
                    conditions = conditions,
                )
            tempClass == TemperatureClass.COOL_SEASON ->
                evaluateCoolRunway(
                    bundle = bundle,
                    startDate = startDate,
                    hemisphere = hemisphere,
                    totalDaysNeeded = totalDaysNeeded,
                    isProtected = isProtected,
                    cultivarApplied = cultivarApplied,
                    factors = factors,
                )
        }
    }

    internal fun resolveEvaluationStartDate(context: GardenContextInput): LocalDate {
        val nowDate = Instant.ofEpochMilli(context.nowMillis).atZone(context.garden.resolvedZoneId()).toLocalDate()
        val targetMonth = context.targetMonth
        return if (targetMonth != null && targetMonth != nowDate.monthValue) {
            resolveNextOccurrenceOfMonth(nowDate, targetMonth)
        } else {
            nowDate
        }
    }

    internal fun remainingSafeSeasonDays(
        startDate: LocalDate,
        hemisphere: Hemisphere,
        maxMonths: Int = MAX_WARM_RUNWAY_MONTHS,
        isWarm: Boolean = true,
    ): Int? {
        val seasonEndMonth =
            when {
                isWarm && hemisphere == Hemisphere.SOUTHERN -> SH_WARM_SEASON_END_MONTH
                isWarm -> NH_WARM_SEASON_END_MONTH
                hemisphere == Hemisphere.SOUTHERN -> SH_COOL_SEASON_END_MONTH
                else -> NH_COOL_SEASON_END_MONTH
            }
        val monthsLeft = monthsUntilEndInclusive(startDate.monthValue, seasonEndMonth)
        if (monthsLeft <= 0 || monthsLeft > maxMonths) return null
        val endYear = if (seasonEndMonth >= startDate.monthValue) startDate.year else startDate.year + 1
        val endDate = YearMonth.of(endYear, seasonEndMonth).atEndOfMonth()
        return ChronoUnit.DAYS
            .between(startDate, endDate)
            .toInt()
            .coerceAtLeast(0)
    }

    @Suppress("LongParameterList")
    private fun evaluateWarmRunway(
        bundle: PlantKnowledgeBundle,
        startDate: LocalDate,
        hemisphere: Hemisphere,
        totalDaysNeeded: Int,
        germDays: Int,
        isProtected: Boolean,
        cultivarApplied: Boolean,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
    ) {
        val seasonEndMonth =
            if (hemisphere == Hemisphere.SOUTHERN) SH_WARM_SEASON_END_MONTH else NH_WARM_SEASON_END_MONTH
        val baseDaysLeft =
            remainingSafeSeasonDays(
                startDate = startDate,
                hemisphere = hemisphere,
                maxMonths = MAX_WARM_RUNWAY_MONTHS,
                isWarm = true,
            ) ?: return
        val availableDays = baseDaysLeft + if (isProtected) PROTECTED_GRACE_DAYS else 0
        val germNote = if (germDays > 0) " (incl. ~${germDays}d germination)" else ""
        val endName = SeasonResolver.monthName(seasonEndMonth)
        when {
            totalDaysNeeded > availableDays -> {
                factors.add(
                    warmRunwayFactor(
                        result = RecommendationFactorResult.POOR,
                        weight = WEIGHT_HIGH,
                        reasonType = RecommendationReasonType.TIMING_CONSTRAINT,
                        summary = "Needs ~${totalDaysNeeded}d to mature; ~${availableDays}d left",
                        detail = "${bundle.plant.canonicalName} requires ~$totalDaysNeeded days$germNote before $endName cooling.",
                        cultivarApplied = cultivarApplied,
                    ),
                )
                conditions.add(
                    ConditionRequirement(
                        title = "Faster variety or cover",
                        detail = "Use a quick-maturing cultivar, transplant seedlings, or extend warmth with cloches.",
                        mitigatesDimension = SuitabilityDimension.TIMING,
                        mitigatesRuleId = RecommendationRuleRegistry.RULE_MATURITY_WINDOW,
                    ),
                )
            }
            totalDaysNeeded > availableDays - TIGHT_RUNWAY_BUFFER_DAYS ->
                factors.add(
                    warmRunwayFactor(
                        result = RecommendationFactorResult.MARGINAL,
                        weight = WEIGHT_MEDIUM,
                        reasonType = RecommendationReasonType.TIMING_CONSTRAINT,
                        summary = "Tight finish (~${totalDaysNeeded}d vs ~${availableDays}d season left)",
                        detail = "Start with transplants or an earlier cultivar to finish before $endName.",
                        cultivarApplied = cultivarApplied,
                    ),
                )
            else ->
                factors.add(
                    warmRunwayFactor(
                        result = RecommendationFactorResult.GOOD,
                        weight = WEIGHT_LOW,
                        reasonType = RecommendationReasonType.TIMING_MATCH,
                        summary = "Time to mature (~${totalDaysNeeded}d in ~${availableDays}d window)",
                        detail = "Estimated ~$totalDaysNeeded days$germNote fits before $endName cooling.",
                        cultivarApplied = cultivarApplied,
                    ),
                )
        }
    }

    @Suppress("LongParameterList")
    private fun warmRunwayFactor(
        result: RecommendationFactorResult,
        weight: Double,
        reasonType: RecommendationReasonType,
        summary: String,
        detail: String,
        cultivarApplied: Boolean,
    ): EvaluatedFactor =
        EvaluatedFactor(
            dimension = SuitabilityDimension.TIMING,
            result = result,
            confidence = Confidence.MODERATE,
            weight = weight,
            reasonType = reasonType,
            shortSummary = summary,
            detailExplanation = detail,
            ruleId = RecommendationRuleRegistry.RULE_MATURITY_WINDOW,
            cultivarSpecific = cultivarApplied,
        )

    internal fun resolveCandidateMaturityDays(
        bundle: PlantKnowledgeBundle,
        resolvedTraits: ResolvedCultivarTraits?,
    ): Int? {
        val dtmRange = resolvedTraits?.daysToMaturity?.value
        val fromRange = dtmRange?.typical ?: dtmRange?.max ?: dtmRange?.min
        if (fromRange != null) return fromRange
        val dtmFact = bundle.numericFacts.firstOrNull { it.factKind == PlantNumericFactKind.DAYS_TO_MATURITY }
        return dtmFact?.let { (it.typicalValue ?: it.maxValue ?: it.minValue)?.toInt() }
    }

    @Suppress("LongParameterList")
    private fun evaluateCoolRunway(
        bundle: PlantKnowledgeBundle,
        startDate: LocalDate,
        hemisphere: Hemisphere,
        totalDaysNeeded: Int,
        isProtected: Boolean,
        cultivarApplied: Boolean,
        factors: MutableList<EvaluatedFactor>,
    ) {
        if (isProtected) return
        val hotStartMonth =
            if (hemisphere == Hemisphere.SOUTHERN) SH_COOL_SEASON_END_MONTH else NH_COOL_SEASON_END_MONTH
        val availableDays =
            remainingSafeSeasonDays(
                startDate = startDate,
                hemisphere = hemisphere,
                maxMonths = MAX_COOL_RUNWAY_MONTHS,
                isWarm = false,
            ) ?: return
        if (totalDaysNeeded > availableDays) {
            factors.add(
                EvaluatedFactor(
                    dimension = SuitabilityDimension.TIMING,
                    result = RecommendationFactorResult.MARGINAL,
                    confidence = Confidence.LOW,
                    weight = WEIGHT_MEDIUM,
                    reasonType = RecommendationReasonType.TIMING_CONSTRAINT,
                    shortSummary = "May bolt before maturity (~${totalDaysNeeded}d vs ~${availableDays}d left)",
                    detailExplanation =
                        "Cool-season ${bundle.plant.canonicalName} (~${totalDaysNeeded}d) approaches summer heat around " +
                            "${SeasonResolver.monthName(hotStartMonth)}; afternoon shade helps.",
                    ruleId = RecommendationRuleRegistry.RULE_MATURITY_WINDOW,
                    cultivarSpecific = cultivarApplied,
                ),
            )
        }
    }

    private fun monthsUntilEndInclusive(
        startMonth: Int,
        endMonth: Int,
    ): Int {
        val diff = (endMonth - startMonth + MONTHS_IN_YEAR) % MONTHS_IN_YEAR
        return diff + 1
    }

    internal fun resolveNextOccurrenceOfMonth(
        nowDate: LocalDate,
        targetMonth: Int,
    ): LocalDate {
        val year = if (targetMonth > nowDate.monthValue) nowDate.year else nowDate.year + 1
        return LocalDate.of(year, targetMonth, 1)
    }
}
