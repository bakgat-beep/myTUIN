package com.mytuin.gardenplanner.domain.recommendations

import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.ExperimentLink
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.plant.CultivarTraitResolver
import com.mytuin.gardenplanner.domain.plant.ResolvedCultivarTraits
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentLinkType
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GrowthHabit
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceRole
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationReasonType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.Season
import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension

internal data class CultivarMatchOutcome(
    val selected: Cultivar?,
    val activeCultivars: List<Cultivar>,
    val resolvedTraits: ResolvedCultivarTraits?,
    val hasOverrideApplied: Boolean,
    val matchNote: String?,
)

@Suppress("TooManyFunctions")
internal object RecommendationExperimentAndCultivarEvaluator {
    private const val WEIGHT_LOW = 0.5
    private const val COMPACT_BONUS = 3
    private const val STRUCTURED_PENALTY = 3
    private const val STRUCTURED_BONUS = 2
    private const val EARLY_DAYS_THRESHOLD = 65
    private const val COMPACT_WIDTH_CM = 45.0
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
    private val NEGATIVE_KEYWORDS = setOf("failed", "blight", "rot", "bolted", "poor", "stunted", "wilt", "died", "damaged")
    private val POSITIVE_KEYWORDS = setOf("thrived", "strong", "high yield", "successful", "improved", "healthy", "sweet")

    fun selectCultivar(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        cultivarOverrides: Map<String, CultivarTraitOverride>,
        timingDistance: Int?,
        forcedCultivarId: String? = null,
    ): CultivarMatchOutcome {
        val active = bundle.cultivars.filter { it.status == RecordStatus.ACTIVE }
        if (active.isEmpty()) return CultivarMatchOutcome(null, emptyList(), null, false, null)

        val forced = forcedCultivarId?.let { id -> active.firstOrNull { it.id == id } }
        if (forced != null) {
            val resolved = resolveTraits(forced, bundle, cultivarOverrides[forced.id])
            val note = forced.notes?.takeIf { it.isNotBlank() } ?: forced.description?.let { "${forced.name}: $it" }
            return CultivarMatchOutcome(
                selected = forced,
                activeCultivars = active,
                resolvedTraits = resolved,
                hasOverrideApplied = hasAnyOverride(resolved),
                matchNote = note,
            )
        }

        val scored =
            active.map { cultivar ->
                val resolved = resolveTraits(cultivar, bundle, cultivarOverrides[cultivar.id])
                scoreCultivar(cultivar, resolved, context, condition, timingDistance)
            }
        val best = scored.maxByOrNull { it.score } ?: return CultivarMatchOutcome(null, active, null, false, null)
        val reasonNote = buildMatchNote(best.cultivar, best.reasons)
        return CultivarMatchOutcome(
            selected = best.cultivar,
            activeCultivars = active,
            resolvedTraits = best.resolved,
            hasOverrideApplied = hasAnyOverride(best.resolved),
            matchNote = reasonNote,
        )
    }

    private data class ScoredCultivar(
        val cultivar: Cultivar,
        val resolved: ResolvedCultivarTraits,
        val score: Int,
        val reasons: List<String>,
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

    private fun scoreCultivar(
        cultivar: Cultivar,
        resolved: ResolvedCultivarTraits,
        context: GardenContextInput,
        condition: SpaceConditionSummary,
        timingDistance: Int?,
    ): ScoredCultivar {
        val reasons = mutableListOf<String>()
        var score = scoreStructuredTraits(resolved, context, condition, timingDistance, reasons)
        score += scoreKeywordFallbacks(cultivar, resolved, context, condition, timingDistance, reasons)
        return ScoredCultivar(cultivar, resolved, score, reasons)
    }

    private fun scoreStructuredTraits(
        resolved: ResolvedCultivarTraits,
        context: GardenContextInput,
        condition: SpaceConditionSummary,
        timingDistance: Int?,
        reasons: MutableList<String>,
    ): Int {
        var score = 0
        if (RecommendationSiteEvaluators.isContainerSpace(context.space.spaceType)) {
            score += scoreCompactFit(resolved, context.space.name, reasons)
        }
        val dtm = resolved.daysToMaturity.value?.typical ?: resolved.daysToMaturity.value?.max
        val isTightTiming = (timingDistance ?: 0) >= 1
        if (isTightTiming && dtm != null && dtm <= EARLY_DAYS_THRESHOLD) {
            score += STRUCTURED_BONUS
            reasons.add("fast $dtm-day maturity fits tight window")
        }
        if (condition.frostRiskActive && resolved.frostSensitivity.isOverridden && resolved.frostSensitivity.value in FROST_HARDY_LEVELS) {
            score += STRUCTURED_BONUS
            reasons.add("hardier cultivar tolerates cool snaps")
        }
        val siteLight = condition.lightCondition.value
        if (resolved.lightRequirement.isOverridden && siteLight != null && resolved.lightRequirement.value == siteLight) {
            score += STRUCTURED_BONUS
            reasons.add("matches bed light")
        }
        score += scoreDiseaseResistance(resolved.diseaseResistanceNotes, context, reasons)
        return score
    }

    private fun scoreCompactFit(
        resolved: ResolvedCultivarTraits,
        spaceName: String,
        reasons: MutableList<String>,
    ): Int =
        scoreContainerFlag(resolved, spaceName, reasons) +
            scoreCompactWidth(resolved, reasons) +
            scoreHabitFit(resolved)

    private fun scoreContainerFlag(
        resolved: ResolvedCultivarTraits,
        spaceName: String,
        reasons: MutableList<String>,
    ): Int =
        when {
            !resolved.containerSuitable.isOverridden -> 0
            resolved.containerSuitable.value == true -> {
                reasons.add("container-suited variety for $spaceName")
                COMPACT_BONUS
            }
            resolved.containerSuitable.value == false -> -STRUCTURED_PENALTY
            else -> 0
        }

    private fun scoreCompactWidth(
        resolved: ResolvedCultivarTraits,
        reasons: MutableList<String>,
    ): Int {
        val widthCm = resolved.matureWidthCm.value ?: resolved.spacingCm.value
        val hasOverride = resolved.matureWidthCm.isOverridden || resolved.spacingCm.isOverridden
        if (!hasOverride || widthCm == null || widthCm > COMPACT_WIDTH_CM) return 0
        reasons.add("compact ${widthCm.toInt()}cm spread")
        return STRUCTURED_BONUS
    }

    private fun scoreHabitFit(resolved: ResolvedCultivarTraits): Int {
        if (!resolved.growthHabit.isOverridden) return 0
        return when (resolved.growthHabit.value) {
            in COMPACT_HABITS -> STRUCTURED_BONUS
            in SPRAWLING_HABITS -> -INDETERMINATE_CONTAINER_PENALTY
            else -> 0
        }
    }

    private fun scoreDiseaseResistance(
        resistanceNotes: String?,
        context: GardenContextInput,
        reasons: MutableList<String>,
    ): Int {
        val note = resistanceNotes?.lowercase() ?: return 0
        val gardenIssues =
            context.problems.map { "${it.name} ${it.description.orEmpty()}".lowercase() } +
                context.harvestLosses.mapNotNull { it.notes?.lowercase() }
        val matched =
            gardenIssues.any { issue ->
                note.split(',', ';', ' ').any { token -> token.length >= MIN_DISEASE_TOKEN_LENGTH && token in issue }
            }
        return if (matched) {
            reasons.add("disease resistance matches past garden issues ($resistanceNotes)")
            COMPACT_BONUS
        } else {
            0
        }
    }

    private fun scoreKeywordFallbacks(
        cultivar: Cultivar,
        resolved: ResolvedCultivarTraits,
        context: GardenContextInput,
        condition: SpaceConditionSummary,
        timingDistance: Int?,
        reasons: MutableList<String>,
    ): Int {
        val text = "${cultivar.name} ${cultivar.description.orEmpty()} ${cultivar.notes.orEmpty()}".lowercase()
        var score = 0
        val isCompactSpace = RecommendationSiteEvaluators.isContainerSpace(context.space.spaceType)
        if (isCompactSpace && !resolved.containerSuitable.isOverridden && !resolved.growthHabit.isOverridden) {
            when {
                INDETERMINATE_KEYWORDS.any { it in text } -> score -= INDETERMINATE_CONTAINER_PENALTY
                COMPACT_KEYWORDS.any { it in text } -> {
                    score += COMPACT_BONUS
                    reasons.add("compact/determinate habit suits ${context.space.name}")
                }
            }
        }
        val isTightWindow = timingDistance != null && timingDistance >= 1
        if (isTightWindow && !resolved.daysToMaturity.isOverridden && EARLY_KEYWORDS.any { it in text }) {
            score += EARLY_BONUS
            reasons.add("fast/early maturity fits timing")
        }
        if (condition.currentSeason == Season.SUMMER && WARM_KEYWORDS.any { it in text }) {
            score += EARLY_BONUS
            reasons.add("tolerates warm harvest cycles")
        }
        return score
    }

    private fun buildMatchNote(
        selected: Cultivar,
        reasons: List<String>,
    ): String? =
        when {
            reasons.isNotEmpty() -> "Suggested ${selected.name}: ${reasons.distinct().joinToString("; ")}."
            !selected.notes.isNullOrBlank() -> "${selected.name}: ${selected.notes}"
            else -> selected.description?.let { "${selected.name}: $it" }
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
        val hasNeg = NEGATIVE_KEYWORDS.any { it in lowered } && POSITIVE_KEYWORDS.none { it in lowered }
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
        return needleTerms.any { term -> term.isNotBlank() && term in haystack }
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
