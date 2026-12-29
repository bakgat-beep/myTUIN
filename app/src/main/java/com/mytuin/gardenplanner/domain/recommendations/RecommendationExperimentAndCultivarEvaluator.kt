package com.mytuin.gardenplanner.domain.recommendations

import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.ExperimentLink
import com.mytuin.gardenplanner.domain.model.garden.effectiveHemisphere
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.plant.CultivarTraitResolver
import com.mytuin.gardenplanner.domain.plant.ResolvedCultivarTraits
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentLinkType
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GrowthHabit
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.PlantLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantProblemRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceRole
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationReasonType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.Season
import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension
import com.mytuin.gardenplanner.domain.vocabulary.TemperatureClass

internal data class CultivarMatchOutcome(
    val selected: Cultivar?,
    val activeCultivars: List<Cultivar>,
    val resolvedTraits: ResolvedCultivarTraits?,
    val hasOverrideApplied: Boolean,
    val matchNote: String?,
    val requestedCultivarId: String? = null,
    val requestedCultivarUnavailable: Boolean = false,
    val selectionReasons: List<CultivarSelectionReason> = emptyList(),
    val comparisons: List<CultivarCandidateSummary> = emptyList(),
)

@Suppress("TooManyFunctions")
internal object RecommendationExperimentAndCultivarEvaluator {
    private const val WEIGHT_LOW = 0.5
    private const val COMPACT_BONUS = 3
    private const val STRUCTURED_PENALTY = 3
    private const val STRUCTURED_BONUS = 2
    private const val EARLY_DAYS_THRESHOLD = 65
    private const val COMPACT_WIDTH_CM = 45.0
    private const val TIGHT_RUNWAY_BUFFER_DAYS = 14
    private const val INDETERMINATE_CONTAINER_PENALTY = 1
    private const val EARLY_BONUS = 2
    private const val MAX_EXPERIMENT_SUMMARY_LENGTH = 100
    private const val MAX_EXPERIMENTS_SHOWN = 3
    private const val MIN_DISEASE_TOKEN_LENGTH = 4
    private const val OBSERVED_HEADER = "Observed result:"
    private const val CONCLUSION_HEADER = "Garden conclusion:"
    private val COMPACT_KEYWORDS = listOf("determinate", "bush", "compact", "cherry", "patio", "dwarf")
    private val INDETERMINATE_KEYWORDS = listOf("indeterminate", "vining")
    private val EARLY_KEYWORDS = listOf("early", "fast", "cut-and-come-again")
    private val WARM_KEYWORDS = listOf("heat", "bolt", "cut-and-come-again")
    private val COMPACT_HABITS = setOf(GrowthHabit.BUSHY, GrowthHabit.CLUMPING, GrowthHabit.MOUNDING, GrowthHabit.ROSETTE)
    private val SPRAWLING_HABITS = setOf(GrowthHabit.VINING, GrowthHabit.CLIMBING, GrowthHabit.TRAILING)
    private val FROST_HARDY_LEVELS = setOf(FrostSensitivity.TOLERANT, FrostSensitivity.VERY_TOLERANT)
    private val FROST_SENSITIVE_LEVELS = setOf(FrostSensitivity.SENSITIVE, FrostSensitivity.VERY_SENSITIVE)
    private const val DOMAIN_COMPACT = "compact"
    private const val DOMAIN_MATURITY = "maturity"
    private const val DOMAIN_FROST = "frost"
    private const val DOMAIN_LIGHT = "light"
    private val NEGATIVE_KEYWORDS = setOf("failed", "blight", "rot", "bolted", "poor", "stunted", "wilt", "died", "damaged")
    private val POSITIVE_KEYWORDS = setOf("thrived", "strong", "high yield", "successful", "improved", "healthy", "sweet")
    private val RESISTANCE_STOPWORDS =
        setOf(
            "from",
            "with",
            "very",
            "good",
            "high",
            "mild",
            "some",
            "most",
            "well",
            "this",
            "that",
            "late",
            "early",
            "resistant",
            "resistance",
            "tolerant",
            "tolerance",
            "disease",
            "diseases",
            "notes",
            "note",
            "against",
            "variety",
            "strong",
        )
    private val WORD_SPLIT_REGEX = Regex("[^a-z0-9]+")

    fun selectCultivar(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        cultivarOverrides: Map<String, CultivarTraitOverride>,
        timingDistance: Int?,
        forcedCultivarId: String? = null,
    ): CultivarMatchOutcome {
        val active = bundle.cultivars.filter { it.status == RecordStatus.ACTIVE }
        if (forcedCultivarId != null) {
            val forced = active.firstOrNull { it.id == forcedCultivarId }
            if (forced == null) {
                return CultivarMatchOutcome(
                    selected = null,
                    activeCultivars = active,
                    resolvedTraits = null,
                    hasOverrideApplied = false,
                    matchNote = "Requested cultivar '$forcedCultivarId' is unavailable or inactive for ${bundle.plant.canonicalName}.",
                    requestedCultivarId = forcedCultivarId,
                    requestedCultivarUnavailable = true,
                )
            }
            val resolved = resolveTraits(forced, bundle, cultivarOverrides[forced.id])
            val note = forced.notes?.takeIf { it.isNotBlank() } ?: forced.description?.let { "${forced.name}: $it" }
            return CultivarMatchOutcome(
                selected = forced,
                activeCultivars = active,
                resolvedTraits = resolved,
                hasOverrideApplied = hasAnyOverride(resolved),
                matchNote = note,
                requestedCultivarId = forcedCultivarId,
                requestedCultivarUnavailable = false,
                comparisons =
                    listOf(
                        CultivarCandidateSummary(
                            cultivarId = forced.id,
                            cultivarName = forced.name,
                            score = 0,
                            reasons = emptyList(),
                            selected = true,
                        ),
                    ),
            )
        }
        if (active.isEmpty()) return CultivarMatchOutcome(null, emptyList(), null, false, null)

        val scored =
            active
                .map { cultivar ->
                    val resolved = resolveTraits(cultivar, bundle, cultivarOverrides[cultivar.id])
                    scoreCultivar(cultivar, bundle, resolved, context, condition, timingDistance)
                }.sortedWith(compareByDescending<ScoredCultivar> { it.score }.thenBy { it.cultivar.name.lowercase() })
        val best = scored.firstOrNull() ?: return CultivarMatchOutcome(null, active, null, false, null)
        val comparisons =
            scored.map { candidate ->
                CultivarCandidateSummary(
                    cultivarId = candidate.cultivar.id,
                    cultivarName = candidate.cultivar.name,
                    score = candidate.score,
                    reasons = candidate.reasons,
                    selected = candidate.cultivar.id == best.cultivar.id,
                )
            }
        val reasonNote = buildMatchNote(best.cultivar, best.reasons)
        return CultivarMatchOutcome(
            selected = best.cultivar,
            activeCultivars = active,
            resolvedTraits = best.resolved,
            hasOverrideApplied = hasAnyOverride(best.resolved),
            matchNote = reasonNote,
            selectionReasons = best.reasons,
            comparisons = comparisons,
        )
    }

    private data class ScoredCultivar(
        val cultivar: Cultivar,
        val resolved: ResolvedCultivarTraits,
        val score: Int,
        val reasons: List<CultivarSelectionReason>,
    )

    private fun resolveTraits(
        cultivar: Cultivar,
        bundle: PlantKnowledgeBundle,
        override: CultivarTraitOverride?,
    ): ResolvedCultivarTraits =
        CultivarTraitResolver.resolve(
            cultivar = cultivar,
            parentPlant = bundle.plant,
            override = override,
            numericFacts = bundle.numericFacts,
            multiValues = bundle.multiValues,
        )

    private fun hasAnyOverride(resolved: ResolvedCultivarTraits): Boolean =
        resolved.daysToMaturity.isOverridden ||
            resolved.spacingCm.isOverridden ||
            resolved.matureHeightCm.isOverridden ||
            resolved.matureWidthCm.isOverridden ||
            resolved.frostSensitivity.isOverridden ||
            resolved.lightRequirement.isOverridden ||
            resolved.growthHabit.isOverridden ||
            resolved.containerSuitable.isOverridden ||
            resolved.diseaseResistanceNotes != null

    @Suppress("LongParameterList")
    private fun scoreCultivar(
        cultivar: Cultivar,
        bundle: PlantKnowledgeBundle,
        resolved: ResolvedCultivarTraits,
        context: GardenContextInput,
        condition: SpaceConditionSummary,
        timingDistance: Int?,
    ): ScoredCultivar {
        val reasons = mutableListOf<CultivarSelectionReason>()
        val adverseDomains = mutableSetOf<String>()
        val isTightRunway = isTightSeasonRunway(bundle, resolved, context, timingDistance)
        var score = scoreStructuredTraits(bundle, resolved, context, condition, isTightRunway, reasons, adverseDomains)
        score += scoreKeywordFallbacks(cultivar, resolved, context, condition, isTightRunway, adverseDomains, reasons)
        return ScoredCultivar(cultivar, resolved, score, reasons)
    }

    private fun isTightSeasonRunway(
        bundle: PlantKnowledgeBundle,
        resolved: ResolvedCultivarTraits,
        context: GardenContextInput,
        timingDistance: Int?,
    ): Boolean {
        if ((timingDistance ?: 0) >= 1) return true
        val isAnnualLike =
            bundle.plant.lifecycle != PlantLifecycle.PERENNIAL &&
                bundle.plant.lifecycle != PlantLifecycle.BIENNIAL
        val isWarm =
            bundle.plant.temperatureClass == TemperatureClass.WARM_SEASON ||
                (resolved.frostSensitivity.value ?: bundle.plant.frostSensitivity) in FROST_SENSITIVE_LEVELS
        if (!isAnnualLike || !isWarm) return false
        val startDate = RecommendationSuccessionAndTimingEvaluator.resolveEvaluationStartDate(context)
        val remainingDays =
            RecommendationSuccessionAndTimingEvaluator.remainingSafeSeasonDays(
                startDate = startDate,
                hemisphere = context.garden.effectiveHemisphere(),
                isWarm = true,
            )
        val speciesDtm = RecommendationSuccessionAndTimingEvaluator.resolveCandidateMaturityDays(bundle, null)
        val cultivarDtm = RecommendationSuccessionAndTimingEvaluator.resolveCandidateMaturityDays(bundle, resolved)
        val checkDtm = maxOf(speciesDtm ?: 0, cultivarDtm ?: 0)
        return remainingDays != null && checkDtm > 0 && checkDtm > remainingDays - TIGHT_RUNWAY_BUFFER_DAYS
    }

    @Suppress("LongParameterList")
    private fun scoreStructuredTraits(
        bundle: PlantKnowledgeBundle,
        resolved: ResolvedCultivarTraits,
        context: GardenContextInput,
        condition: SpaceConditionSummary,
        isTightTiming: Boolean,
        reasons: MutableList<CultivarSelectionReason>,
        adverseDomains: MutableSet<String>,
    ): Int {
        var score = 0
        if (RecommendationSiteEvaluators.isContainerSpace(context.space.spaceType)) {
            score += scoreCompactFit(resolved, context.space.name, reasons, adverseDomains)
        }
        val dtm = resolved.daysToMaturity.value?.typical ?: resolved.daysToMaturity.value?.max
        if (isTightTiming && dtm != null) {
            if (dtm <= EARLY_DAYS_THRESHOLD) {
                score += STRUCTURED_BONUS
                reasons.add(CultivarSelectionReason("fast $dtm-day maturity fits tight window", STRUCTURED_BONUS, isStructuredTrait = true))
            } else if (resolved.daysToMaturity.isOverridden) {
                score -= STRUCTURED_BONUS
                adverseDomains.add(DOMAIN_MATURITY)
                reasons.add(
                    CultivarSelectionReason(
                        "slower $dtm-day maturity exceeds tight window",
                        -STRUCTURED_BONUS,
                        isStructuredTrait = true,
                    ),
                )
            }
        }
        if (condition.frostRiskActive && resolved.frostSensitivity.isOverridden) {
            when (resolved.frostSensitivity.value) {
                in FROST_HARDY_LEVELS -> {
                    score += STRUCTURED_BONUS
                    reasons.add(CultivarSelectionReason("hardier cultivar tolerates cool snaps", STRUCTURED_BONUS, isStructuredTrait = true))
                }
                in FROST_SENSITIVE_LEVELS -> {
                    score -= STRUCTURED_BONUS
                    adverseDomains.add(DOMAIN_FROST)
                    reasons.add(
                        CultivarSelectionReason(
                            "frost-sensitive cultivar increases cold risk",
                            -STRUCTURED_BONUS,
                            isStructuredTrait = true,
                        ),
                    )
                }
                else -> Unit
            }
        }
        val siteLight = condition.lightCondition.value
        val reqLight = resolved.lightRequirement.value
        if (resolved.lightRequirement.isOverridden && siteLight != null && reqLight != null) {
            if (reqLight == siteLight) {
                score += STRUCTURED_BONUS
                reasons.add(CultivarSelectionReason("matches bed light", STRUCTURED_BONUS, isStructuredTrait = true))
            } else if (siteLight != LightRequirement.UNKNOWN && reqLight != LightRequirement.VARIABLE && reqLight != LightRequirement.UNKNOWN) {
                score -= STRUCTURED_BONUS
                adverseDomains.add(DOMAIN_LIGHT)
                reasons.add(
                    CultivarSelectionReason(
                        "light requirement (${RecommendationSiteEvaluators.label(reqLight.id)}) conflicts with bed light",
                        -STRUCTURED_BONUS,
                        isStructuredTrait = true,
                    ),
                )
            }
        }
        score += scoreDiseaseResistance(bundle, resolved.diseaseResistanceNotes, context, reasons)
        return score
    }

    private fun scoreCompactFit(
        resolved: ResolvedCultivarTraits,
        spaceName: String,
        reasons: MutableList<CultivarSelectionReason>,
        adverseDomains: MutableSet<String>,
    ): Int =
        scoreContainerFlag(resolved, spaceName, reasons, adverseDomains) +
            scoreCompactWidth(resolved, reasons) +
            scoreHabitFit(resolved, reasons, adverseDomains)

    private fun scoreContainerFlag(
        resolved: ResolvedCultivarTraits,
        spaceName: String,
        reasons: MutableList<CultivarSelectionReason>,
        adverseDomains: MutableSet<String>,
    ): Int =
        when {
            !resolved.containerSuitable.isOverridden -> 0
            resolved.containerSuitable.value == true -> {
                reasons.add(CultivarSelectionReason("container-suited variety for $spaceName", COMPACT_BONUS, isStructuredTrait = true))
                COMPACT_BONUS
            }
            resolved.containerSuitable.value == false -> {
                adverseDomains.add(DOMAIN_COMPACT)
                reasons.add(CultivarSelectionReason("not suited for containers ($spaceName)", -STRUCTURED_PENALTY, isStructuredTrait = true))
                -STRUCTURED_PENALTY
            }
            else -> 0
        }

    private fun scoreCompactWidth(
        resolved: ResolvedCultivarTraits,
        reasons: MutableList<CultivarSelectionReason>,
    ): Int {
        val widthCm = resolved.matureWidthCm.value ?: resolved.spacingCm.value
        val hasOverride = resolved.matureWidthCm.isOverridden || resolved.spacingCm.isOverridden
        if (!hasOverride || widthCm == null || widthCm > COMPACT_WIDTH_CM) return 0
        reasons.add(CultivarSelectionReason("compact ${widthCm.toInt()}cm spread", STRUCTURED_BONUS, isStructuredTrait = true))
        return STRUCTURED_BONUS
    }

    private fun scoreHabitFit(
        resolved: ResolvedCultivarTraits,
        reasons: MutableList<CultivarSelectionReason>,
        adverseDomains: MutableSet<String>,
    ): Int {
        if (!resolved.growthHabit.isOverridden) return 0
        return when (resolved.growthHabit.value) {
            in COMPACT_HABITS -> {
                reasons.add(CultivarSelectionReason("compact growth habit", STRUCTURED_BONUS, isStructuredTrait = true))
                STRUCTURED_BONUS
            }
            in SPRAWLING_HABITS -> {
                adverseDomains.add(DOMAIN_COMPACT)
                reasons.add(
                    CultivarSelectionReason(
                        "sprawling habit needs extra container space",
                        -INDETERMINATE_CONTAINER_PENALTY,
                        isStructuredTrait = true,
                    ),
                )
                -INDETERMINATE_CONTAINER_PENALTY
            }
            else -> 0
        }
    }

    private fun scoreDiseaseResistance(
        bundle: PlantKnowledgeBundle,
        resistanceNotes: String?,
        context: GardenContextInput,
        reasons: MutableList<CultivarSelectionReason>,
    ): Int {
        val plantInstanceIds =
            context.plantInstances
                .filter { it.plantId == bundle.plant.id }
                .map { it.id }
                .toSet()
        val scopedProblems = collectScopedProblems(context, plantInstanceIds)
        val explicitResistantMatch =
            bundle.problemRelationships.any { rel ->
                rel.relationshipType == PlantProblemRelationshipType.RESISTANT_TO &&
                    scopedProblems.any { it.id == rel.problemId }
            }
        if (explicitResistantMatch) {
            reasons.add(
                CultivarSelectionReason(
                    "recorded disease resistance matches garden issues",
                    COMPACT_BONUS,
                    isStructuredTrait = true,
                ),
            )
            return COMPACT_BONUS
        }
        val note = resistanceNotes?.lowercase() ?: return 0
        val noteTokens =
            note
                .split(WORD_SPLIT_REGEX)
                .filter { it.length >= MIN_DISEASE_TOKEN_LENGTH && it !in RESISTANCE_STOPWORDS }
                .toSet()
        if (noteTokens.isEmpty()) return 0
        val scopedLosses =
            context.harvestLosses.filter { loss -> loss.plantInstanceId in plantInstanceIds }
        val gardenIssueTokens =
            (
                scopedProblems.map { "${it.name} ${it.description.orEmpty()}".lowercase() } +
                    scopedLosses.mapNotNull { it.notes?.lowercase() }
            ).flatMap { it.split(WORD_SPLIT_REGEX) }.toSet()
        val matched = noteTokens.any { it in gardenIssueTokens }
        return if (matched) {
            reasons.add(
                CultivarSelectionReason(
                    "disease resistance matches past garden issues ($resistanceNotes)",
                    COMPACT_BONUS,
                    isStructuredTrait = false,
                ),
            )
            COMPACT_BONUS
        } else {
            0
        }
    }

    private fun collectScopedProblems(
        context: GardenContextInput,
        plantInstanceIds: Set<String>,
    ) = context.problems.filter { problem ->
        problem.recordStatus != RecordStatus.ARCHIVED &&
            (
                problem.growingSpaceId == context.space.id ||
                    (problem.growingSpaceId == null && problem.plantInstanceId in plantInstanceIds) ||
                    (problem.growingSpaceId == null && problem.areaId != null && problem.areaId == context.space.areaId) ||
                    (problem.growingSpaceId == null && problem.areaId == null && problem.plantInstanceId == null)
            )
    }

    @Suppress("LongParameterList")
    private fun scoreKeywordFallbacks(
        cultivar: Cultivar,
        resolved: ResolvedCultivarTraits,
        context: GardenContextInput,
        condition: SpaceConditionSummary,
        isTightWindow: Boolean,
        adverseDomains: Set<String>,
        reasons: MutableList<CultivarSelectionReason>,
    ): Int {
        val text = "${cultivar.name} ${cultivar.description.orEmpty()} ${cultivar.notes.orEmpty()}".lowercase()
        var score = 0
        val isCompactSpace = RecommendationSiteEvaluators.isContainerSpace(context.space.spaceType)
        if (isCompactSpace &&
            !resolved.containerSuitable.isOverridden &&
            !resolved.growthHabit.isOverridden &&
            DOMAIN_COMPACT !in adverseDomains
        ) {
            when {
                INDETERMINATE_KEYWORDS.any { it in text } -> {
                    score -= INDETERMINATE_CONTAINER_PENALTY
                    reasons.add(
                        CultivarSelectionReason(
                            "description suggests vining/indeterminate habit",
                            -INDETERMINATE_CONTAINER_PENALTY,
                            isStructuredTrait = false,
                        ),
                    )
                }
                COMPACT_KEYWORDS.any { it in text } -> {
                    score += COMPACT_BONUS
                    reasons.add(
                        CultivarSelectionReason(
                            "compact/determinate habit suits ${context.space.name}",
                            COMPACT_BONUS,
                            isStructuredTrait = false,
                        ),
                    )
                }
            }
        }
        if (isTightWindow &&
            !resolved.daysToMaturity.isOverridden &&
            DOMAIN_MATURITY !in adverseDomains &&
            EARLY_KEYWORDS.any { it in text }
        ) {
            score += EARLY_BONUS
            reasons.add(CultivarSelectionReason("fast/early maturity fits timing", EARLY_BONUS, isStructuredTrait = false))
        }
        if (condition.currentSeason == Season.SUMMER &&
            DOMAIN_FROST !in adverseDomains &&
            WARM_KEYWORDS.any { it in text }
        ) {
            score += EARLY_BONUS
            reasons.add(CultivarSelectionReason("tolerates warm harvest cycles", EARLY_BONUS, isStructuredTrait = false))
        }
        return score
    }

    private fun buildMatchNote(
        selected: Cultivar,
        reasons: List<CultivarSelectionReason>,
    ): String? {
        val positives = reasons.filter { it.delta > 0 }.map { it.label }.distinct()
        val caveats = reasons.filter { it.delta < 0 }.map { it.label }.distinct()
        return when {
            positives.isNotEmpty() && caveats.isNotEmpty() ->
                "Suggested ${selected.name}: ${positives.joinToString("; ")}. Caveat: ${caveats.joinToString("; ")}."
            positives.isNotEmpty() -> "Suggested ${selected.name}: ${positives.joinToString("; ")}."
            caveats.isNotEmpty() -> "Selected ${selected.name} with caveats: ${caveats.joinToString("; ")}."
            !selected.notes.isNullOrBlank() -> "${selected.name}: ${selected.notes}"
            else -> selected.description?.let { "${selected.name}: $it" }
        }
    }

    fun evaluateExperiments(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        factors: MutableList<EvaluatedFactor>,
    ): String? {
        val related =
            context.experiments.filter { exp ->
                exp.status != ExperimentStatus.CANCELLED &&
                    exp.status != ExperimentStatus.ABANDONED &&
                    isExperimentRelevant(exp, context.experimentLinks[exp.id].orEmpty(), context, bundle)
            }
        if (related.isEmpty()) return null

        val completedFindings =
            related
                .filter { it.status == ExperimentStatus.COMPLETED || hasStructuredFindings(it.notes) }
                .sortedByDescending { it.updatedAt }
                .take(MAX_EXPERIMENTS_SHOWN)
        val activeTrials = related.filter { it.status == ExperimentStatus.ACTIVE || it.status == ExperimentStatus.PLANNED }

        val summaries = mutableListOf<String>()
        completedFindings.forEach { exp ->
            summaries.add(recordCompletedExperimentFactor(exp, factors))
        }
        activeTrials.take(MAX_EXPERIMENTS_SHOWN - summaries.size.coerceAtMost(MAX_EXPERIMENTS_SHOWN)).forEach { exp ->
            summaries.add("Active trial '${exp.name}': ${exp.question}")
        }
        return summaries.takeIf { it.isNotEmpty() }?.joinToString(" | ")
    }

    private fun recordCompletedExperimentFactor(
        exp: Experiment,
        factors: MutableList<EvaluatedFactor>,
    ): String {
        val (_, observed, conclusion) = parseNotes(exp.notes)
        val findingText = conclusion.ifBlank { observed }.ifBlank { exp.question }
        val lowered = findingText.lowercase()
        val hasNeg =
            NEGATIVE_KEYWORDS.any { SoilProfileInference.matchesAffirmativePhrase(lowered, it) } &&
                POSITIVE_KEYWORDS.none { SoilProfileInference.matchesAffirmativePhrase(lowered, it) }
        val result = if (hasNeg) RecommendationFactorResult.MARGINAL else RecommendationFactorResult.GOOD
        factors.add(
            EvaluatedFactor(
                dimension = SuitabilityDimension.HISTORY,
                result = result,
                confidence = Confidence.MODERATE,
                weight = WEIGHT_LOW,
                reasonType = if (hasNeg) RecommendationReasonType.NEGATIVE_HISTORY else RecommendationReasonType.POSITIVE_HISTORY,
                shortSummary = "Experiment '${exp.name}'",
                detailExplanation = findingText,
                evidenceRefs =
                    listOf(
                        EvidenceRef(
                            sourceType = RecommendationEvidenceSourceType.EXPERIMENT,
                            sourceId = exp.id,
                            role = if (hasNeg) RecommendationEvidenceRole.WEAKLY_CONTRADICTS else RecommendationEvidenceRole.SUPPORTS,
                            summary = "Experiment conclusion: ${findingText.take(MAX_EXPERIMENT_SUMMARY_LENGTH)}",
                        ),
                    ),
                ruleId = RecommendationRuleRegistry.RULE_EXPERIMENT_FINDING,
                ruleStatus = RecommendationRuleRegistry.statusOf(RecommendationRuleRegistry.RULE_EXPERIMENT_FINDING),
            ),
        )
        return "${exp.name}: $findingText"
    }

    fun isPlantInExperiments(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
    ): Boolean =
        context.experiments.any { exp ->
            exp.status in setOf(ExperimentStatus.ACTIVE, ExperimentStatus.COMPLETED, ExperimentStatus.PLANNED) &&
                isExperimentRelevant(exp, context.experimentLinks[exp.id].orEmpty(), context, bundle)
        }

    private fun isExperimentRelevant(
        exp: Experiment,
        links: List<ExperimentLink>,
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
    ): Boolean {
        val plantInstanceIds =
            context.plantInstances
                .filter { it.plantId == bundle.plant.id }
                .map { it.id }
                .toSet()
        if (links.any { linkMatchesContext(it, context, plantInstanceIds) }) return true
        val needleTerms =
            (listOf(bundle.plant.canonicalName) + bundle.cultivars.map { it.name })
                .map { it.lowercase() }
        val haystack = "${exp.name} ${exp.question} ${exp.hypothesis.orEmpty()} ${exp.notes.orEmpty()}".lowercase()
        return needleTerms.any { term ->
            term.isNotBlank() && Regex("""\b${Regex.escape(term)}\b""").containsMatchIn(haystack)
        }
    }

    private fun linkMatchesContext(
        link: ExperimentLink,
        context: GardenContextInput,
        plantInstanceIds: Set<String>,
    ): Boolean =
        when (link.linkedType) {
            ExperimentLinkType.ACTIVITY ->
                context.activities.any {
                    it.id == link.linkedId &&
                        (it.growingSpaceId == context.space.id || it.plantInstanceId in plantInstanceIds)
                }
            ExperimentLinkType.OBSERVATION ->
                context.observations.any {
                    it.id == link.linkedId &&
                        (it.growingSpaceId == context.space.id || it.plantInstanceId in plantInstanceIds)
                }
            ExperimentLinkType.MEASUREMENT ->
                context.measurements.any {
                    it.id == link.linkedId &&
                        (it.growingSpaceId == context.space.id || it.plantInstanceId in plantInstanceIds)
                }
            else -> false
        }

    private fun hasStructuredFindings(notes: String?): Boolean {
        val (_, obs, conc) = parseNotes(notes)
        return obs.isNotBlank() || conc.isNotBlank()
    }

    private fun parseNotes(raw: String?): Triple<String, String, String> {
        if (raw.isNullOrBlank()) return Triple("", "", "")
        val obsIdx = raw.indexOf(OBSERVED_HEADER)
        val concIdx = raw.indexOf(CONCLUSION_HEADER)
        if (obsIdx == -1 && concIdx == -1) return Triple(raw.trim(), "", "")
        val first = listOf(obsIdx, concIdx).filter { it >= 0 }.minOrNull() ?: raw.length
        val setup = raw.substring(0, first).trim()
        val obs =
            if (obsIdx >= 0) {
                val end = if (concIdx > obsIdx) concIdx else raw.length
                raw.substring(obsIdx + OBSERVED_HEADER.length, end).trim()
            } else {
                ""
            }
        val conc =
            if (concIdx >= 0) {
                val end = if (obsIdx > concIdx) obsIdx else raw.length
                raw.substring(concIdx + CONCLUSION_HEADER.length, end).trim()
            } else {
                ""
            }
        return Triple(setup, obs, conc)
    }
}
