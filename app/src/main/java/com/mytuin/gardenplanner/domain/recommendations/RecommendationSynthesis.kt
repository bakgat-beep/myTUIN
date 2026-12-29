package com.mytuin.gardenplanner.domain.recommendations

import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.HarvestLoss
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.DroughtTolerance
import com.mytuin.gardenplanner.domain.vocabulary.GardenPlantPreferenceKind
import com.mytuin.gardenplanner.domain.vocabulary.GardenPreferenceKey
import com.mytuin.gardenplanner.domain.vocabulary.GardenPriority
import com.mytuin.gardenplanner.domain.vocabulary.MaintenanceDemand
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantRole
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceRole
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationReasonType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension
import com.mytuin.gardenplanner.domain.vocabulary.WaterRequirement
import java.time.ZoneId

@Suppress("TooManyFunctions")
internal object RecommendationSynthesis {
    private const val WEIGHT_LOW = 0.5
    private const val INSUFFICIENT_UNKNOWN_THRESHOLD = 2
    private const val CRITICAL_UNKNOWN_COUNT = 3
    private const val MAX_PROBLEMS_EVALUATED = 2
    private const val RANK_MARGINAL = 3
    private const val RANK_INSUFFICIENT = 4
    private const val RANK_NOT_REC = 5
    private const val RANK_UNSUITABLE = 6
    private const val RANK_EXPIRED = 7

    private const val SCORE_EXCELLENT = 2.0
    private const val SCORE_GOOD = 1.0
    private const val SCORE_MARGINAL = -0.8
    private const val SCORE_POOR = -2.5
    private const val SCORE_UNKNOWN = -0.25
    private const val CONF_WEIGHT_HIGH = 1.0
    private const val CONF_WEIGHT_MODERATE = 0.8
    private const val CONF_WEIGHT_LOW = 0.6
    private const val CONF_WEIGHT_VERY_LOW = 0.4
    private const val CONF_WEIGHT_NONE = 0.5
    private const val PREF_SCORE_FAVOURITE = 2.5
    private const val PREF_SCORE_ALIGNED = 1.2
    private const val PREF_SCORE_PENALISED = -1.2
    private const val PREF_SCORE_AVOID = -5.0
    private const val HISTORY_SCORE_DELTA = 0.8
    private const val TIMING_IN_WINDOW_BONUS = 0.8
    private const val TIMING_DISTANCE_PENALTY = 0.3

    private val HARD_DIMENSIONS =
        setOf(SuitabilityDimension.SPACE, SuitabilityDimension.LIGHT, SuitabilityDimension.WATER, SuitabilityDimension.PH)
    private val CORE_DIMENSIONS =
        setOf(
            SuitabilityDimension.LIGHT,
            SuitabilityDimension.WATER,
            SuitabilityDimension.SOIL,
            SuitabilityDimension.PH,
            SuitabilityDimension.TEMPERATURE,
            SuitabilityDimension.SPACE,
        )
    private val CRITICAL_CORE_DIMENSIONS = CORE_DIMENSIONS + SuitabilityDimension.TIMING
    private val NATIVE_WORD_REGEX = Regex("""\bnative\b""", RegexOption.IGNORE_CASE)
    private val NON_NATIVE_REGEX = Regex("""\bnon[\s-]+native\b""", RegexOption.IGNORE_CASE)
    private val NATIVE_ECOSYSTEM_ROLES =
        setOf(
            PlantRole.WILDLIFE_SUPPORT,
            PlantRole.POLLINATOR_SUPPORT,
            PlantRole.GROUND_COVER,
            PlantRole.SOIL_IMPROVEMENT,
        )
    private val HIGH_DROUGHT_LEVELS = setOf(DroughtTolerance.HIGH, DroughtTolerance.VERY_HIGH)
    private val LOW_DROUGHT_LEVELS = setOf(DroughtTolerance.LOW, DroughtTolerance.VERY_LOW)

    data class HistoryOutcome(
        val effect: PersonalHistoryEffectType,
        val note: String?,
    )

    data class SynthesisOutcome(
        val status: RecommendationStatus,
        val confidence: Confidence,
        val coverage: List<DimensionCoverageSummary> = emptyList(),
    )

    data class PreferenceOutcome(
        val effect: PreferenceEffectType,
        val note: String?,
    )

    private data class AttributedRecord<T>(
        val record: T,
        val resolvedSpaceId: String?,
        val cultivarId: String?,
    )

    fun evaluatePersonalHistory(
        context: GardenContextInput,
        plant: Plant,
        selectedCultivarId: String?,
        factors: MutableList<EvaluatedFactor>,
    ): HistoryOutcome {
        val plantInstances = context.plantInstances.filter { it.plantId == plant.id }
        val instancesById = plantInstances.associateBy { it.id }
        val instanceIds = instancesById.keys
        val zoneId = context.garden.resolvedZoneId()
        val allHarvests =
            context.harvests
                .filter { it.plantInstanceId in instanceIds }
                .map { harvest ->
                    AttributedRecord(
                        record = harvest,
                        resolvedSpaceId = resolveEventSpaceId(harvest.growingSpaceId, harvest.plantInstanceId, harvest.date, context, zoneId),
                        cultivarId = harvest.plantInstanceId?.let { instancesById[it]?.cultivarId },
                    )
                }
        val allLosses =
            context.harvestLosses
                .filter { it.plantInstanceId in instanceIds }
                .map { loss ->
                    AttributedRecord(
                        record = loss,
                        resolvedSpaceId = resolveEventSpaceId(loss.growingSpaceId, loss.plantInstanceId, loss.date, context, zoneId),
                        cultivarId = loss.plantInstanceId?.let { instancesById[it]?.cultivarId },
                    )
                }
        val allFailed =
            plantInstances
                .filter { it.lifecycle == PlantInstanceLifecycle.FAILED }
                .map { inst ->
                    AttributedRecord(
                        record = inst,
                        resolvedSpaceId = inst.growingSpaceId,
                        cultivarId = inst.cultivarId,
                    )
                }
        if (allHarvests.isEmpty() && allLosses.isEmpty() && allFailed.isEmpty()) {
            return HistoryOutcome(PersonalHistoryEffectType.NONE, null)
        }
        val spaceNamesById =
            buildMap {
                context.allSpacesInGarden.forEach { put(it.id, it.name) }
                put(context.space.id, context.space.name)
            }
        val scoped =
            resolveScopedHistory(
                context = context,
                allHarvests = allHarvests,
                allLosses = allLosses,
                allFailed = allFailed,
                selectedCultivarId = selectedCultivarId,
            )
        val evidence = buildHistoryEvidence(scoped.harvests, scoped.losses, scoped.failed, spaceNamesById)
        return recordHistoryOutcome(
            goodHarvests = scoped.harvests.map { it.record },
            losses = scoped.losses.map { it.record },
            failed = scoped.failed.map { it.record },
            scopeTag = scoped.scopeTag,
            evidence = evidence,
            factors = factors,
        )
    }

    /**
     * Resolves where a harvest or loss physically occurred at the time of the event.
     * Priority:
     * 1. Explicit [explicitSpaceId] recorded on the event itself.
     * 2. Matching [PlantInstanceHistory] interval covering [eventDate].
     * 3. `null` (never infer historical event location from the instance's current space).
     */
    private fun resolveEventSpaceId(
        explicitSpaceId: String?,
        plantInstanceId: String?,
        eventDate: KnownDate,
        context: GardenContextInput,
        zoneId: ZoneId,
    ): String? {
        if (!explicitSpaceId.isNullOrBlank()) return explicitSpaceId
        if (plantInstanceId == null) return null
        val rows = context.plantHistoryInSpace.filter { it.plantInstanceId == plantInstanceId }
        if (rows.isEmpty()) return null
        return if (eventDate.time != null) {
            val eventMillis = eventDate.date.atTime(eventDate.time).atZone(zoneId).toInstant().toEpochMilli()
            rows.firstOrNull { eventMillis >= it.validFrom && eventMillis < it.validTo }?.growingSpaceId
        } else {
            val dayStart = eventDate.date.atStartOfDay(zoneId).toInstant().toEpochMilli()
            val dayEnd = eventDate.date.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
            val overlapping = rows.filter { it.validFrom < dayEnd && it.validTo > dayStart }
            val distinctSpaces = overlapping.mapNotNull { it.growingSpaceId }.distinct()
            if (overlapping.size == 1) {
                overlapping.first().growingSpaceId
            } else if (distinctSpaces.size == 1 && overlapping.all { it.growingSpaceId != null }) {
                distinctSpaces.first()
            } else {
                null
            }
        }
    }

    private data class ScopedHistory(
        val harvests: List<AttributedRecord<Harvest>>,
        val losses: List<AttributedRecord<HarvestLoss>>,
        val failed: List<AttributedRecord<PlantInstance>>,
        val scopeTag: String,
    )

    @Suppress("LongParameterList")
    private fun resolveScopedHistory(
        context: GardenContextInput,
        allHarvests: List<AttributedRecord<Harvest>>,
        allLosses: List<AttributedRecord<HarvestLoss>>,
        allFailed: List<AttributedRecord<PlantInstance>>,
        selectedCultivarId: String?,
    ): ScopedHistory {
        val spaceHarvests = allHarvests.filter { it.resolvedSpaceId == context.space.id }
        val spaceLosses = allLosses.filter { it.resolvedSpaceId == context.space.id }
        val spaceFailed = allFailed.filter { it.resolvedSpaceId == context.space.id }
        if (spaceHarvests.isNotEmpty() || spaceLosses.isNotEmpty() || spaceFailed.isNotEmpty()) {
            return ScopedHistory(spaceHarvests, spaceLosses, spaceFailed, " in ${context.space.name}")
        }
        if (selectedCultivarId != null) {
            val cultivarHarvests = allHarvests.filter { it.cultivarId == selectedCultivarId }
            val cultivarLosses = allLosses.filter { it.cultivarId == selectedCultivarId }
            val cultivarFailed = allFailed.filter { it.cultivarId == selectedCultivarId }
            if (cultivarHarvests.isNotEmpty() || cultivarLosses.isNotEmpty() || cultivarFailed.isNotEmpty()) {
                return ScopedHistory(cultivarHarvests, cultivarLosses, cultivarFailed, " for this cultivar")
            }
        }
        return ScopedHistory(allHarvests, allLosses, allFailed, " in garden")
    }

    @Suppress("LongParameterList")
    private fun recordHistoryOutcome(
        goodHarvests: List<com.mytuin.gardenplanner.domain.model.garden.Harvest>,
        losses: List<com.mytuin.gardenplanner.domain.model.garden.HarvestLoss>,
        failed: List<com.mytuin.gardenplanner.domain.model.garden.PlantInstance>,
        scopeTag: String,
        evidence: List<EvidenceRef>,
        factors: MutableList<EvaluatedFactor>,
    ): HistoryOutcome {
        val hasPositive = goodHarvests.isNotEmpty()
        val hasNegative = losses.isNotEmpty() || failed.isNotEmpty()
        val desc =
            when {
                hasNegative && !hasPositive ->
                    HistoryDescriptor(
                        effect = PersonalHistoryEffectType.NEGATIVE_PAST_LOSS_OR_FAILURE,
                        result = RecommendationFactorResult.MARGINAL,
                        confidence = Confidence.MODERATE,
                        reasonType = RecommendationReasonType.NEGATIVE_HISTORY,
                        summary = "Past losses or failures$scopeTag",
                        note = "${losses.size} harvest loss(es) and ${failed.size} failed planting(s) recorded$scopeTag.",
                    )
                hasPositive && !hasNegative ->
                    HistoryDescriptor(
                        effect = PersonalHistoryEffectType.POSITIVE_PAST_HARVEST,
                        result = RecommendationFactorResult.GOOD,
                        confidence = Confidence.HIGH,
                        reasonType = RecommendationReasonType.POSITIVE_HISTORY,
                        summary = "Proven positive harvest$scopeTag",
                        note = "${goodHarvests.size} successful harvest(s) recorded$scopeTag.",
                    )
                else ->
                    HistoryDescriptor(
                        effect = PersonalHistoryEffectType.MIXED,
                        result = RecommendationFactorResult.MARGINAL,
                        confidence = Confidence.MODERATE,
                        reasonType = RecommendationReasonType.NEGATIVE_HISTORY,
                        summary = "Mixed harvest history$scopeTag",
                        note = "Mixed history$scopeTag: ${goodHarvests.size} harvest(s) and ${losses.size + failed.size} issue(s).",
                    )
            }
        factors.add(historyFactor(desc.result, desc.confidence, desc.reasonType, desc.summary, desc.note, evidence))
        return HistoryOutcome(desc.effect, desc.note)
    }

    private data class HistoryDescriptor(
        val effect: PersonalHistoryEffectType,
        val result: RecommendationFactorResult,
        val confidence: Confidence,
        val reasonType: RecommendationReasonType,
        val summary: String,
        val note: String,
    )

    private fun buildHistoryEvidence(
        goodHarvests: List<AttributedRecord<Harvest>>,
        losses: List<AttributedRecord<HarvestLoss>>,
        failed: List<AttributedRecord<PlantInstance>>,
        spaceNamesById: Map<String, String>,
    ): List<EvidenceRef> {
        fun locationTag(resolvedSpaceId: String?): String {
            val name = resolvedSpaceId?.let { spaceNamesById[it] }
            return when {
                name != null -> " in $name"
                resolvedSpaceId != null -> " in another space"
                else -> " in garden (location unrecorded)"
            }
        }
        return buildList {
            goodHarvests.take(MAX_PROBLEMS_EVALUATED).forEach { entry ->
                add(
                    EvidenceRef(
                        RecommendationEvidenceSourceType.HARVEST,
                        entry.record.id,
                        RecommendationEvidenceRole.SUPPORTS,
                        "Harvest recorded${locationTag(entry.resolvedSpaceId)}",
                    ),
                )
            }
            losses.take(MAX_PROBLEMS_EVALUATED).forEach { entry ->
                val loss = entry.record
                val locTag = locationTag(entry.resolvedSpaceId)
                add(
                    EvidenceRef(
                        RecommendationEvidenceSourceType.HARVEST,
                        loss.id,
                        RecommendationEvidenceRole.CONTRADICTS,
                        loss.notes ?: "Harvest loss (${loss.cause?.id ?: "unknown"})$locTag",
                    ),
                )
            }
            failed.take(MAX_PROBLEMS_EVALUATED).forEach { entry ->
                add(
                    EvidenceRef(
                        RecommendationEvidenceSourceType.PLANT_INSTANCE,
                        entry.record.id,
                        RecommendationEvidenceRole.CONTRADICTS,
                        "Failed planting${locationTag(entry.resolvedSpaceId)}",
                    ),
                )
            }
        }
    }

    @Suppress("LongParameterList")
    private fun historyFactor(
        result: RecommendationFactorResult,
        confidence: Confidence,
        reasonType: RecommendationReasonType,
        summary: String,
        detail: String,
        evidence: List<EvidenceRef>,
    ): EvaluatedFactor =
        EvaluatedFactor(
            dimension = SuitabilityDimension.HISTORY,
            result = result,
            confidence = confidence,
            weight = WEIGHT_LOW,
            reasonType = reasonType,
            shortSummary = summary,
            detailExplanation = detail,
            evidenceRefs = evidence,
            ruleId = RecommendationRuleRegistry.RULE_PERSONAL_HISTORY,
        )

    fun synthesizeStatusAndConfidence(
        factors: List<EvaluatedFactor>,
        conditions: List<ConditionRequirement>,
        condition: SpaceConditionSummary,
        conflictNotes: List<String> = condition.conflictNotes,
        isTemperatureRelevant: Boolean = true,
    ): SynthesisOutcome {
        val coverage = computeDimensionCoverage(factors, isTemperatureRelevant)
        val status = synthesizeStatus(factors, conditions, coverage)
        val confidence = synthesizeConfidence(conflictNotes, coverage)
        return SynthesisOutcome(status, confidence, coverage)
    }

    fun computeDimensionCoverage(
        factors: List<EvaluatedFactor>,
        isTemperatureRelevant: Boolean = true,
    ): List<DimensionCoverageSummary> {
        val grouped = factors.groupBy { it.dimension }
        val dimensions = (CRITICAL_CORE_DIMENSIONS + grouped.keys).toList()
        return dimensions.map { dimension ->
            val dimFactors = grouped[dimension].orEmpty()
            val assessed = dimFactors.filter { it.result != RecommendationFactorResult.UNKNOWN }
            val unknownCount = dimFactors.size - assessed.size
            val lowestConfidence = assessed.minByOrNull { confidenceOrder(it.confidence) }?.confidence
            val state =
                when {
                    dimension == SuitabilityDimension.TEMPERATURE && dimFactors.isEmpty() && !isTemperatureRelevant ->
                        DimensionAssessmentState.NOT_APPLICABLE
                    dimFactors.isEmpty() || assessed.isEmpty() ->
                        DimensionAssessmentState.UNKNOWN
                    unknownCount > 0 || assessed.all(::isLowOrUnassessedConfidence) ->
                        DimensionAssessmentState.PARTIALLY_ASSESSED
                    else -> DimensionAssessmentState.ASSESSED
                }
            DimensionCoverageSummary(
                dimension = dimension,
                state = state,
                assessedFactorCount = assessed.size,
                unknownFactorCount = unknownCount,
                lowestConfidence = lowestConfidence,
            )
        }
    }

    private fun confidenceOrder(confidence: Confidence): Int =
        when (confidence) {
            Confidence.NOT_ASSESSED -> 0
            Confidence.VERY_LOW -> 1
            Confidence.LOW -> 2
            Confidence.MODERATE -> 3
            Confidence.HIGH -> 4
            Confidence.VERY_HIGH -> 5
        }

    fun detectConflicts(
        factors: List<EvaluatedFactor>,
        condition: SpaceConditionSummary,
        historyOutcome: HistoryOutcome,
    ): List<String> =
        buildList {
            addAll(condition.conflictNotes)
            addAll(detectHistoryConflicts(factors, historyOutcome))
            addAll(detectExperimentConflicts(factors))
        }.distinct()

    private fun detectHistoryConflicts(
        factors: List<EvaluatedFactor>,
        historyOutcome: HistoryOutcome,
    ): List<String> {
        val bioFactors = factors.filter { it.dimension != SuitabilityDimension.HISTORY }
        val bioIssues =
            bioFactors.filter { factor ->
                factor.result == RecommendationFactorResult.POOR ||
                    factor.result == RecommendationFactorResult.MARGINAL
            }
        val bioPositiveCount =
            bioFactors.count { factor ->
                factor.result == RecommendationFactorResult.EXCELLENT ||
                    factor.result == RecommendationFactorResult.GOOD
            }
        val bioPoorCount = bioFactors.count { it.result == RecommendationFactorResult.POOR }
        return buildList {
            when {
                historyOutcome.effect == PersonalHistoryEffectType.POSITIVE_PAST_HARVEST && bioIssues.isNotEmpty() -> {
                    val issueText = bioIssues.take(MAX_PROBLEMS_EVALUATED).joinToString("; ") { it.shortSummary }
                    add(
                        "Past positive harvests conflict with site constraints ($issueText); " +
                            "local care or microclimate may offset risk.",
                    )
                }
                historyOutcome.effect == PersonalHistoryEffectType.NEGATIVE_PAST_LOSS_OR_FAILURE &&
                    bioPoorCount == 0 &&
                    bioPositiveCount >= 2 ->
                    add("Past harvest losses or failures conflict with good site suitability; check pests or cultivar fit.")
                historyOutcome.effect == PersonalHistoryEffectType.MIXED ->
                    add("Mixed personal history (both harvests and failures) leaves local reliability uncertain.")
            }
        }
    }

    private fun detectExperimentConflicts(factors: List<EvaluatedFactor>): List<String> {
        val expFactors = factors.filter { it.ruleId == RecommendationRuleRegistry.RULE_EXPERIMENT_FINDING }
        if (expFactors.isEmpty()) return emptyList()
        val bioFactors = factors.filter { it.dimension != SuitabilityDimension.HISTORY }
        val bioPoor = bioFactors.filter { it.result == RecommendationFactorResult.POOR }
        val bioPositiveCount =
            bioFactors.count { it.result == RecommendationFactorResult.EXCELLENT || it.result == RecommendationFactorResult.GOOD }
        return buildList {
            expFactors.forEach { exp ->
                when {
                    exp.result == RecommendationFactorResult.GOOD && bioPoor.isNotEmpty() ->
                        add("${exp.shortSummary} conflicts with ${bioPoor.first().shortSummary}.")
                    exp.result == RecommendationFactorResult.MARGINAL && bioPoor.isEmpty() && bioPositiveCount >= 2 ->
                        add("${exp.shortSummary} reported issues despite favourable site traits.")
                }
            }
        }
    }

    private fun synthesizeStatus(
        factors: List<EvaluatedFactor>,
        conditions: List<ConditionRequirement>,
        coverage: List<DimensionCoverageSummary>,
    ): RecommendationStatus {
        val poorFactors = factors.filter { it.result == RecommendationFactorResult.POOR }
        val marginalCount = factors.count { it.result == RecommendationFactorResult.MARGINAL }
        val unknownDimCount = coverage.count { it.state == DimensionAssessmentState.UNKNOWN }
        val unknownCoreCount =
            coverage.count { it.dimension in CRITICAL_CORE_DIMENSIONS && it.state == DimensionAssessmentState.UNKNOWN }
        val positiveCount =
            factors.count { it.result == RecommendationFactorResult.EXCELLENT || it.result == RecommendationFactorResult.GOOD }
        val hardUnresolvable =
            poorFactors.any { factor ->
                factor.dimension in HARD_DIMENSIONS && !isFactorMitigated(factor, conditions)
            }
        val allPoorMitigated =
            poorFactors.isNotEmpty() && poorFactors.all { factor -> isFactorMitigated(factor, conditions) }
        return when {
            hardUnresolvable -> RecommendationStatus.UNSUITABLE
            allPoorMitigated -> RecommendationStatus.CONDITIONAL
            poorFactors.isNotEmpty() -> RecommendationStatus.NOT_RECOMMENDED
            unknownCoreCount >= CRITICAL_UNKNOWN_COUNT && positiveCount < 2 -> RecommendationStatus.INSUFFICIENT_INFORMATION
            positiveCount == 0 && unknownDimCount >= INSUFFICIENT_UNKNOWN_THRESHOLD -> RecommendationStatus.INSUFFICIENT_INFORMATION
            marginalCount >= 2 -> RecommendationStatus.MARGINAL
            conditions.isNotEmpty() -> RecommendationStatus.CONDITIONAL
            marginalCount == 1 || unknownCoreCount >= INSUFFICIENT_UNKNOWN_THRESHOLD -> RecommendationStatus.POSSIBLE
            else -> RecommendationStatus.RECOMMENDED
        }
    }

    private fun isFactorMitigated(
        factor: EvaluatedFactor,
        conditions: List<ConditionRequirement>,
    ): Boolean =
        conditions.any { cond ->
            when {
                cond.mitigatesEvidenceId != null ->
                    factor.evidenceRefs.any { it.sourceId == cond.mitigatesEvidenceId }
                cond.mitigatesRuleId != null ->
                    cond.mitigatesRuleId == factor.ruleId
                else ->
                    cond.mitigatesDimension != null && cond.mitigatesDimension == factor.dimension
            }
        }

    private fun synthesizeConfidence(
        conflictNotes: List<String>,
        coverage: List<DimensionCoverageSummary>,
    ): Confidence {
        val unknownDimCount = coverage.count { it.state == DimensionAssessmentState.UNKNOWN }
        val notAssessedDimCount =
            coverage.count {
                it.state != DimensionAssessmentState.NOT_APPLICABLE &&
                    it.lowestConfidence == Confidence.NOT_ASSESSED
            }
        val veryLowDimCount = coverage.count { it.lowestConfidence == Confidence.VERY_LOW }
        val lowDimCount =
            coverage.count {
                it.lowestConfidence == Confidence.LOW ||
                    it.lowestConfidence == Confidence.VERY_LOW ||
                    it.lowestConfidence == Confidence.NOT_ASSESSED
            }
        val coreLowDimCount =
            coverage.count {
                it.dimension in CORE_DIMENSIONS &&
                    (
                        it.lowestConfidence == Confidence.LOW ||
                            it.lowestConfidence == Confidence.VERY_LOW ||
                            it.lowestConfidence == Confidence.NOT_ASSESSED
                    )
            }
        val isLow =
            unknownDimCount >= CRITICAL_UNKNOWN_COUNT ||
                coreLowDimCount >= CRITICAL_UNKNOWN_COUNT ||
                notAssessedDimCount >= CRITICAL_UNKNOWN_COUNT ||
                conflictNotes.size >= 2 ||
                (conflictNotes.isNotEmpty() && unknownDimCount >= 1)
        val isModerate =
            conflictNotes.isNotEmpty() ||
                unknownDimCount >= 1 ||
                notAssessedDimCount >= 1 ||
                veryLowDimCount >= 2 ||
                lowDimCount >= 2 ||
                coreLowDimCount >= 1
        return when {
            isLow -> Confidence.LOW
            isModerate -> Confidence.MODERATE
            else -> Confidence.HIGH
        }
    }

    private fun isLowOrUnassessedConfidence(factor: EvaluatedFactor): Boolean =
        factor.confidence == Confidence.LOW ||
            factor.confidence == Confidence.VERY_LOW ||
            factor.confidence == Confidence.NOT_ASSESSED

    fun evaluatePreferenceEffects(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        biologicalStatus: RecommendationStatus,
    ): PreferenceOutcome {
        val plantPref = context.plantPreferences.firstOrNull { it.plantId == bundle.plant.id }
        if (plantPref?.kind == GardenPlantPreferenceKind.AVOID) {
            return PreferenceOutcome(
                PreferenceEffectType.SUPPRESSED_AVOID,
                "Marked 'Avoid' in garden preferences (biological fit: ${RecommendationSiteEvaluators.label(biologicalStatus.id)}).",
            )
        }
        val highPriorities = context.preferences.filter { it.priority == GardenPriority.HIGH || it.priority == GardenPriority.CRITICAL }
        if (plantPref?.kind == GardenPlantPreferenceKind.FAVOURITE) {
            val penalised = highPriorities.filter { conflictsGardenPriority(it.key, bundle) }.map { it.key }
            val note =
                if (penalised.isNotEmpty()) {
                    "Boosted as a Favourite plant in this garden; note tension with " +
                        "${penalised.joinToString(", ") { RecommendationSiteEvaluators.label(it.id) }}."
                } else {
                    "Boosted as a Favourite plant in this garden."
                }
            return PreferenceOutcome(PreferenceEffectType.BOOSTED_FAVOURITE, note)
        }

        val aligned = highPriorities.filter { matchesGardenPriority(it.key, context, bundle) }.map { it.key }
        val penalised = highPriorities.filter { conflictsGardenPriority(it.key, bundle) }.map { it.key }

        return when {
            aligned.isNotEmpty() && penalised.isEmpty() ->
                PreferenceOutcome(
                    PreferenceEffectType.ALIGNED_GARDEN_PRIORITY,
                    "Aligns with ${aligned.joinToString(", ") { RecommendationSiteEvaluators.label(it.id) }}.",
                )
            penalised.isNotEmpty() && aligned.isEmpty() ->
                PreferenceOutcome(
                    PreferenceEffectType.PENALISED_GARDEN_PRIORITY,
                    "Conflicts with ${penalised.joinToString(", ") { RecommendationSiteEvaluators.label(it.id) }}.",
                )
            aligned.isNotEmpty() && penalised.isNotEmpty() ->
                PreferenceOutcome(
                    PreferenceEffectType.ALIGNED_GARDEN_PRIORITY,
                    "Aligns with ${aligned.joinToString(", ") { RecommendationSiteEvaluators.label(it.id) }}; " +
                        "note tension with ${penalised.joinToString(", ") { RecommendationSiteEvaluators.label(it.id) }}.",
                )
            else -> PreferenceOutcome(PreferenceEffectType.NEUTRAL, null)
        }
    }

    private fun matchesGardenPriority(
        key: GardenPreferenceKey,
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
    ): Boolean =
        when (key) {
            GardenPreferenceKey.WATER_CONSERVATION_PRIORITY -> bundle.plant.droughtTolerance in HIGH_DROUGHT_LEVELS
            GardenPreferenceKey.LOW_MAINTENANCE_PREFERENCE -> bundle.plant.maintenanceDemand == MaintenanceDemand.LOW
            GardenPreferenceKey.POLLINATOR_PRIORITY ->
                bundle.multiValues.any { it is PlantMultiValue.Role && it.role == PlantRole.POLLINATOR_SUPPORT }
            GardenPreferenceKey.FOOD_PRODUCTION_PRIORITY ->
                bundle.multiValues.any { it is PlantMultiValue.FoodProduction }
            GardenPreferenceKey.NATIVE_PLANT_PREFERENCE ->
                bundle.multiValues.any { it is PlantMultiValue.Role && it.role in NATIVE_ECOSYSTEM_ROLES } ||
                    isAffirmativeNativeDescription(bundle.plant.description)
            GardenPreferenceKey.EXPERIMENTATION_PREFERENCE ->
                context.plantInstances.none { it.plantId == bundle.plant.id } ||
                    bundle.cultivars.count { it.status == RecordStatus.ACTIVE } > 1 ||
                    RecommendationExperimentAndCultivarEvaluator.isPlantInExperiments(context, bundle)
        }

    private fun isAffirmativeNativeDescription(description: String?): Boolean {
        if (description.isNullOrBlank()) return false
        val stripped = NON_NATIVE_REGEX.replace(description, " ")
        return NATIVE_WORD_REGEX.containsMatchIn(stripped)
    }

    private fun conflictsGardenPriority(
        key: GardenPreferenceKey,
        bundle: PlantKnowledgeBundle,
    ): Boolean =
        when (key) {
            GardenPreferenceKey.WATER_CONSERVATION_PRIORITY -> {
                val waterReqs =
                    bundle.multiValues
                        .filterIsInstance<PlantMultiValue.WaterRequirementLevel>()
                        .map { it.requirement }
                waterReqs.any { it == WaterRequirement.HIGH || it == WaterRequirement.VERY_HIGH } ||
                    bundle.plant.droughtTolerance in LOW_DROUGHT_LEVELS
            }
            GardenPreferenceKey.LOW_MAINTENANCE_PREFERENCE -> bundle.plant.maintenanceDemand == MaintenanceDemand.HIGH
            else -> false
        }

    fun computeRankingScore(
        factors: List<EvaluatedFactor>,
        preferenceEffect: PreferenceEffectType,
        historyEffect: PersonalHistoryEffectType,
        timingDistance: Int?,
    ): Double =
        factors.sumOf(::factorScoreContribution) +
            preferenceScoreBonus(preferenceEffect) +
            historyScoreBonus(historyEffect) +
            timingScoreBonus(timingDistance)

    private fun factorScoreContribution(factor: EvaluatedFactor): Double =
        factor.weight * confidenceMultiplier(factor.confidence) * factorResultWeight(factor.result)

    private fun confidenceMultiplier(confidence: Confidence): Double =
        when (confidence) {
            Confidence.VERY_HIGH, Confidence.HIGH -> CONF_WEIGHT_HIGH
            Confidence.MODERATE -> CONF_WEIGHT_MODERATE
            Confidence.LOW -> CONF_WEIGHT_LOW
            Confidence.VERY_LOW -> CONF_WEIGHT_VERY_LOW
            Confidence.NOT_ASSESSED -> CONF_WEIGHT_NONE
        }

    private fun factorResultWeight(result: RecommendationFactorResult): Double =
        when (result) {
            RecommendationFactorResult.EXCELLENT -> SCORE_EXCELLENT
            RecommendationFactorResult.GOOD -> SCORE_GOOD
            RecommendationFactorResult.MARGINAL -> SCORE_MARGINAL
            RecommendationFactorResult.POOR -> SCORE_POOR
            RecommendationFactorResult.UNKNOWN -> SCORE_UNKNOWN
        }

    private fun preferenceScoreBonus(preferenceEffect: PreferenceEffectType): Double =
        when (preferenceEffect) {
            PreferenceEffectType.BOOSTED_FAVOURITE -> PREF_SCORE_FAVOURITE
            PreferenceEffectType.ALIGNED_GARDEN_PRIORITY -> PREF_SCORE_ALIGNED
            PreferenceEffectType.PENALISED_GARDEN_PRIORITY -> PREF_SCORE_PENALISED
            PreferenceEffectType.SUPPRESSED_AVOID -> PREF_SCORE_AVOID
            PreferenceEffectType.NEUTRAL -> 0.0
        }

    private fun historyScoreBonus(historyEffect: PersonalHistoryEffectType): Double =
        when (historyEffect) {
            PersonalHistoryEffectType.POSITIVE_PAST_HARVEST -> HISTORY_SCORE_DELTA
            PersonalHistoryEffectType.NEGATIVE_PAST_LOSS_OR_FAILURE -> -HISTORY_SCORE_DELTA
            PersonalHistoryEffectType.MIXED, PersonalHistoryEffectType.NONE -> 0.0
        }

    private fun timingScoreBonus(timingDistance: Int?): Double =
        when (timingDistance) {
            null -> 0.0
            0 -> TIMING_IN_WINDOW_BONUS
            else -> -(timingDistance * TIMING_DISTANCE_PENALTY)
        }

    fun buildSummaryLine(
        status: RecommendationStatus,
        prefOutcome: PreferenceOutcome,
        factors: List<EvaluatedFactor>,
        plant: Plant,
    ): String {
        if (prefOutcome.effect == PreferenceEffectType.SUPPRESSED_AVOID) {
            return "Avoided by preference (${RecommendationSiteEvaluators.label(status.id)} biologically)."
        }
        val topIssue = findTopIssue(factors)
        val topPos =
            factors.firstOrNull { it.result == RecommendationFactorResult.EXCELLENT || it.result == RecommendationFactorResult.GOOD }
        return when (status) {
            RecommendationStatus.RECOMMENDED -> topPos?.shortSummary ?: "${plant.canonicalName} is well matched here."
            RecommendationStatus.CONDITIONAL -> topIssue?.shortSummary ?: "Suitable if conditions are met."
            RecommendationStatus.POSSIBLE, RecommendationStatus.MARGINAL -> topIssue?.shortSummary ?: "Usable with minor tradeoffs."
            RecommendationStatus.INSUFFICIENT_INFORMATION -> "Need site measurements or observations."
            RecommendationStatus.NOT_RECOMMENDED, RecommendationStatus.UNSUITABLE -> topIssue?.shortSummary ?: "Not suited right now."
            RecommendationStatus.EXPIRED -> "Expired assessment."
        }
    }

    private fun findTopIssue(factors: List<EvaluatedFactor>): EvaluatedFactor? =
        factors
            .filter { it.result == RecommendationFactorResult.POOR || it.result == RecommendationFactorResult.MARGINAL }
            .minWithOrNull(compareBy({ if (it.result == RecommendationFactorResult.POOR) 0 else 1 }, { -it.weight }))

    fun evaluationComparator(): Comparator<PlantRecommendationEvaluation> =
        compareBy<PlantRecommendationEvaluation>(
            { if (it.preferenceEffect == PreferenceEffectType.SUPPRESSED_AVOID) 1 else 0 },
            { statusRank(it.status) },
            { preferenceBoostRank(it.preferenceEffect) },
            { -it.rankingScore },
            { it.plant.canonicalName.lowercase() },
        )

    private fun statusRank(status: RecommendationStatus): Int =
        when (status) {
            RecommendationStatus.RECOMMENDED -> 0
            RecommendationStatus.CONDITIONAL -> 1
            RecommendationStatus.POSSIBLE -> 2
            RecommendationStatus.MARGINAL -> RANK_MARGINAL
            RecommendationStatus.INSUFFICIENT_INFORMATION -> RANK_INSUFFICIENT
            RecommendationStatus.NOT_RECOMMENDED -> RANK_NOT_REC
            RecommendationStatus.UNSUITABLE -> RANK_UNSUITABLE
            RecommendationStatus.EXPIRED -> RANK_EXPIRED
        }

    private fun preferenceBoostRank(effect: PreferenceEffectType): Int =
        when (effect) {
            PreferenceEffectType.BOOSTED_FAVOURITE -> 0
            PreferenceEffectType.ALIGNED_GARDEN_PRIORITY -> 1
            PreferenceEffectType.PENALISED_GARDEN_PRIORITY -> RANK_MARGINAL
            else -> 2
        }
}
