package com.mytuin.gardenplanner.domain.recommendations

import com.mytuin.gardenplanner.domain.catalog.CatalogPlantProblems
import com.mytuin.gardenplanner.domain.garden.BedCapacitySummary
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantProblemRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceRole
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationReasonType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.concurrent.ConcurrentHashMap

/**
 * Evaluates crop-specific active problems (respecting host susceptibility and
 * resistance), historical soil-borne disease persistence after resolution, and
 * microclimate fungal/blight risk from humidity, wet soil, and crowding.
 */
@Suppress("TooManyFunctions")
internal object RecommendationDiseaseEvaluator {
    private const val WEIGHT_LOW = 0.5
    private const val WEIGHT_MEDIUM = 1.0
    private const val WEIGHT_HIGH = 1.5
    private const val WEIGHT_CRITICAL = 2.0
    private const val MAX_PROBLEMS_EVALUATED = 5
    private const val HIGH_HUMIDITY_PERCENT = 75.0
    private const val HIGH_MOISTURE_PERCENT = 70.0
    private const val CROWDING_THRESHOLD_PERCENT = 95.0
    private const val PERCENT_SCALE = 100.0
    private const val DAYS_PER_YEAR = 365.25
    private const val LONG_PERSISTENCE_DAYS = DAYS_PER_YEAR * 5.0
    private const val DEFAULT_PERSISTENCE_DAYS = DAYS_PER_YEAR * 4.0
    private const val SHORT_PERSISTENCE_DAYS = DAYS_PER_YEAR * 3.0
    private const val MIN_TOKEN_LENGTH = 4

    private val GUIDE_WORD_REGEX_CACHE = ConcurrentHashMap<String, Regex>()
    private val LONG_SOILBORNE_KEYWORDS = listOf("clubroot", "white rot", "nematode", "eelworm")
    private val MEDIUM_SOILBORNE_KEYWORDS =
        listOf("fusarium", "verticillium", "root rot", "phytophthora", "pythium", "sclerotinia", "damping off", "scab", "pink root")
    private val SHORT_SOILBORNE_KEYWORDS = listOf("blight", "wilt", "blackleg")
    private val FOLIAGE_DISEASE_KEYWORDS = listOf("blight", "mildew", "botrytis", "mould", "mold", "rust", "fungal", "leaf spot")
    private val MATCH_STOPWORDS =
        setOf(
            "from",
            "with",
            "over",
            "root",
            "leaf",
            "stem",
            "spot",
            "downy",
            "late",
            "early",
            "issue",
            "black",
            "white",
            "yellow",
            "brown",
            "green",
            "soft",
            "hard",
            "gray",
            "grey",
            "rot",
            "wilt",
            "canker",
            "garden",
            "plant",
            "fruit",
            "powder",
        )
    private val PAST_LIFECYCLES =
        setOf(
            PlantInstanceLifecycle.HARVESTED,
            PlantInstanceLifecycle.REMOVED,
            PlantInstanceLifecycle.COMPLETED,
            PlantInstanceLifecycle.FAILED,
        )
    private val TOKEN_SPLIT = Regex("[^a-z0-9]+")

    @Suppress("LongParameterList")
    fun evaluate(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        capacitySummary: BedCapacitySummary?,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
        candidateFootprintSqM: Double? = null,
    ) {
        evaluateOpenProblems(context, bundle, factors, conditions)
        evaluateHistoricalSoilborneDiseases(context, bundle, factors)
        evaluateMicroclimateDiseaseRisk(context, bundle, condition, capacitySummary, candidateFootprintSqM, factors, conditions)
    }

    private fun evaluateOpenProblems(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
    ) {
        val candidateInstanceIds =
            context.plantInstances
                .filter {
                    it.plantId == bundle.plant.id &&
                        it.growingSpaceId == context.space.id &&
                        it.status == RecordStatus.ACTIVE &&
                        it.lifecycle !in PAST_LIFECYCLES
                }.map { it.id }
                .toSet()
        val instanceById = context.plantInstances.associateBy { it.id }
        val openProblems =
            context.problems
                .filter { problem ->
                    problem.status != ProblemStatus.RESOLVED &&
                        problem.recordStatus != RecordStatus.ARCHIVED &&
                        isProblemInScope(problem, context, instanceById) &&
                        isRelevantToCandidate(problem, bundle, context, instanceById, candidateInstanceIds)
                }.sortedWith(
                    compareByDescending<Problem> { severityRank(it.severity) }
                        .thenByDescending { it.updatedAt },
                ).take(MAX_PROBLEMS_EVALUATED)

        openProblems.forEach { problem ->
            val explicitRel =
                bundle.problemRelationships.firstOrNull { it.problemId == problem.id }
            if (explicitRel?.relationshipType == PlantProblemRelationshipType.RESISTANT_TO) {
                addResistantFactor(problem, factors)
                return@forEach
            }
            addActiveProblemFactor(problem, context, bundle, factors, conditions)
        }
    }

    private fun isProblemInScope(
        problem: Problem,
        context: GardenContextInput,
        instanceById: Map<String, com.mytuin.gardenplanner.domain.model.garden.PlantInstance>,
    ): Boolean =
        when {
            problem.growingSpaceId != null -> problem.growingSpaceId == context.space.id
            problem.plantInstanceId != null -> instanceById[problem.plantInstanceId]?.growingSpaceId == context.space.id
            problem.areaId != null -> context.space.areaId != null && problem.areaId == context.space.areaId
            else -> true
        }

    private fun isRelevantToCandidate(
        problem: Problem,
        bundle: PlantKnowledgeBundle,
        context: GardenContextInput,
        instanceById: Map<String, com.mytuin.gardenplanner.domain.model.garden.PlantInstance>,
        candidateInstanceIds: Set<String>,
    ): Boolean {
        val linkedPlantId = problem.plantInstanceId?.let { instanceById[it]?.plantId }
        val linkedPlant = linkedPlantId?.let { context.allPlantsById[it] }
        val directMatch =
            bundle.problemRelationships.any { it.problemId == problem.id } ||
                problem.plantInstanceId in candidateInstanceIds ||
                linkedPlantId == null ||
                linkedPlantId == bundle.plant.id
        val familyOrCatalogMatch =
            (bundle.plant.family != null && bundle.plant.family == linkedPlant?.family) ||
                matchesCatalogSusceptibility(problem, bundle.plant.id)
        return directMatch || familyOrCatalogMatch
    }

    private fun addResistantFactor(
        problem: Problem,
        factors: MutableList<EvaluatedFactor>,
    ) {
        factors.add(
            EvaluatedFactor(
                dimension = SuitabilityDimension.HISTORY,
                result = RecommendationFactorResult.GOOD,
                confidence = Confidence.MODERATE,
                weight = WEIGHT_LOW,
                reasonType = RecommendationReasonType.RELATIONSHIP_SUPPORT,
                shortSummary = "Resistant to active issue: ${problem.name}",
                detailExplanation = "Recorded resistance to ${problem.name} lowers crop risk in this bed.",
                evidenceRefs =
                    listOf(
                        EvidenceRef(
                            RecommendationEvidenceSourceType.PROBLEM,
                            problem.id,
                            RecommendationEvidenceRole.SUPPORTS,
                            "Resistant to ${problem.name}",
                        ),
                    ),
                ruleId = RecommendationRuleRegistry.RULE_GARDEN_PROBLEMS,
            ),
        )
    }

    private fun addActiveProblemFactor(
        problem: Problem,
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
    ) {
        val severe = problem.severity == ProblemSeverity.CRITICAL || problem.severity == ProblemSeverity.MAJOR
        val isCriticalDisease =
            problem.severity == ProblemSeverity.CRITICAL &&
                problem.problemType == ProblemCategory.DISEASE &&
                (
                    bundle.problemRelationships.any {
                        it.problemId == problem.id && it.relationshipType == PlantProblemRelationshipType.SUSCEPTIBLE_TO
                    } ||
                        matchesCatalogSusceptibility(problem, bundle.plant.id)
                )
        factors.add(
            EvaluatedFactor(
                dimension = SuitabilityDimension.HISTORY,
                result = if (isCriticalDisease) RecommendationFactorResult.POOR else RecommendationFactorResult.MARGINAL,
                confidence = problem.confidence ?: Confidence.MODERATE,
                weight =
                    when {
                        isCriticalDisease -> WEIGHT_CRITICAL
                        severe -> WEIGHT_HIGH
                        else -> WEIGHT_MEDIUM
                    },
                reasonType = RecommendationReasonType.ENVIRONMENTAL_CONSTRAINT,
                shortSummary = "Open issue: ${problem.name}",
                detailExplanation =
                    problem.description ?: problem.notes ?: "Unresolved issue linked to ${context.space.name} or crop.",
                evidenceRefs =
                    listOf(
                        EvidenceRef(
                            RecommendationEvidenceSourceType.PROBLEM,
                            problem.id,
                            RecommendationEvidenceRole.CONTRADICTS,
                            "${problem.name} (${problem.status.id})",
                        ),
                    ),
                ruleId = RecommendationRuleRegistry.RULE_GARDEN_PROBLEMS,
            ),
        )
        conditions.add(
            ConditionRequirement(
                title = "Address open issue: ${problem.name}",
                detail = "Inspect and treat before planting.",
                mitigatesDimension = SuitabilityDimension.HISTORY,
                mitigatesRuleId = RecommendationRuleRegistry.RULE_GARDEN_PROBLEMS,
                mitigatesEvidenceId = problem.id,
            ),
        )
    }

    private fun evaluateHistoricalSoilborneDiseases(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        factors: MutableList<EvaluatedFactor>,
    ) {
        val nowDate = Instant.ofEpochMilli(context.nowMillis).atZone(context.garden.resolvedZoneId()).toLocalDate()
        val instanceById = context.plantInstances.associateBy { it.id }
        val resolvedSoilborne =
            context.problems.filter { problem ->
                isResolvedSoilborneInSpace(problem, context, instanceById)
            }
        resolvedSoilborne.forEach { problem ->
            val persistenceDays = soilbornePersistenceDays(problem) ?: return@forEach
            val resolvedTimestamp = problem.resolvedAt ?: problem.updatedAt
            val resolvedDate = Instant.ofEpochMilli(resolvedTimestamp).atZone(context.garden.resolvedZoneId()).toLocalDate()
            val ageDays =
                ChronoUnit.DAYS
                    .between(resolvedDate, nowDate)
                    .coerceAtLeast(0L)
                    .toDouble()
            if (ageDays <= persistenceDays && matchesSoilborneHost(problem, bundle, context, instanceById)) {
                factors.add(buildSoilborneFactor(problem, context.space.name, ageDays, persistenceDays))
            }
        }
    }

    private fun isResolvedSoilborneInSpace(
        problem: Problem,
        context: GardenContextInput,
        instanceById: Map<String, com.mytuin.gardenplanner.domain.model.garden.PlantInstance>,
    ): Boolean {
        val activeResolved = problem.status == ProblemStatus.RESOLVED && problem.recordStatus != RecordStatus.ARCHIVED
        val inSpace = isProblemInScope(problem, context, instanceById)
        return activeResolved && inSpace && soilbornePersistenceDays(problem) != null
    }

    private fun matchesSoilborneHost(
        problem: Problem,
        bundle: PlantKnowledgeBundle,
        context: GardenContextInput,
        instanceById: Map<String, com.mytuin.gardenplanner.domain.model.garden.PlantInstance>,
    ): Boolean {
        val explicitResistant =
            bundle.problemRelationships.any {
                it.problemId == problem.id && it.relationshipType == PlantProblemRelationshipType.RESISTANT_TO
            }
        if (explicitResistant) return false
        val explicitSusceptible =
            bundle.problemRelationships.any {
                it.problemId == problem.id && it.relationshipType == PlantProblemRelationshipType.SUSCEPTIBLE_TO
            }
        if (explicitSusceptible) return true
        val linkedPlant = problem.plantInstanceId?.let { instanceById[it]?.plantId }?.let { context.allPlantsById[it] }
        return if (linkedPlant != null) {
            linkedPlant.id == bundle.plant.id ||
                (bundle.plant.family != null && bundle.plant.family == linkedPlant.family) ||
                matchesCatalogSusceptibility(problem, bundle.plant.id)
        } else {
            matchesCatalogSusceptibility(problem, bundle.plant.id) ||
                !matchesAnyOtherCatalogHost(problem, bundle.plant.id)
        }
    }

    private fun matchesAnyOtherCatalogHost(
        problem: Problem,
        excludedPlantId: String,
    ): Boolean {
        val probText = "${problem.name} ${problem.description.orEmpty()}".lowercase()
        val probTokens = meaningfulTokens(probText)
        if (probTokens.isEmpty()) return false
        return CatalogPlantProblems.allEntries().any { (plantId, guides) ->
            plantId != excludedPlantId &&
                guides.any { guide ->
                    guide.relationshipType != PlantProblemRelationshipType.RESISTANT_TO &&
                        matchesNameTokens(probText, guide.problemName.lowercase(), probTokens)
                }
        }
    }

    private fun buildSoilborneFactor(
        problem: Problem,
        spaceName: String,
        ageDays: Double,
        persistenceDays: Double,
    ): EvaluatedFactor {
        val yearsAgo = String.format(java.util.Locale.US, "%.1f", ageDays / DAYS_PER_YEAR)
        val breakYears = (persistenceDays / DAYS_PER_YEAR).toInt()
        return EvaluatedFactor(
            dimension = SuitabilityDimension.HISTORY,
            result = RecommendationFactorResult.MARGINAL,
            confidence = problem.confidence ?: Confidence.MODERATE,
            weight = WEIGHT_MEDIUM,
            reasonType = RecommendationReasonType.ROTATION_RISK,
            shortSummary = "Past soil-borne risk: ${problem.name}",
            detailExplanation =
                "${problem.name} was resolved $yearsAgo yr ago in $spaceName; soil-borne pathogens can persist ~$breakYears years.",
            evidenceRefs =
                listOf(
                    EvidenceRef(
                        RecommendationEvidenceSourceType.PROBLEM,
                        problem.id,
                        RecommendationEvidenceRole.WEAKLY_CONTRADICTS,
                        "Resolved soil-borne ${problem.name}",
                    ),
                ),
            ruleId = RecommendationRuleRegistry.RULE_SOILBORNE_DISEASE_HISTORY,
        )
    }

    private fun computeProjectedUtilization(
        capacitySummary: BedCapacitySummary?,
        candidateFootprintSqM: Double?,
    ): Double? {
        val bedArea = capacitySummary?.dimensions?.areaSquareMetres
        return when {
            candidateFootprintSqM != null && bedArea != null && bedArea > 0.0 ->
                ((capacitySummary.totalCommittedSqM + candidateFootprintSqM) / bedArea) * PERCENT_SCALE
            else -> capacitySummary?.utilizationPercent
        }
    }

    @Suppress("LongParameterList")
    private fun evaluateMicroclimateDiseaseRisk(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        capacitySummary: BedCapacitySummary?,
        candidateFootprintSqM: Double?,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
    ) {
        val problemsById = context.problems.associateBy { it.id }
        val fungalSusceptible = isSusceptibleToFoliageDisease(bundle, problemsById)
        if (!fungalSusceptible) return

        val humidity = condition.humidityPercent.value
        val moisture = condition.moisturePercent.value
        val utilPct = computeProjectedUtilization(capacitySummary, candidateFootprintSqM)
        val isHumid = humidity != null && humidity >= HIGH_HUMIDITY_PERCENT
        val isCrowded = utilPct != null && utilPct >= CROWDING_THRESHOLD_PERCENT
        val isWet = moisture != null && moisture >= HIGH_MOISTURE_PERCENT

        val triggers =
            buildList {
                if (isHumid) add("high humidity (${humidity.toInt()}%)")
                if (isCrowded) add("dense canopy (~${utilPct.toInt()}% full)")
                if (isWet) add("high soil moisture (${moisture.toInt()}%)")
            }
        if (!isHumid && !isCrowded) return

        factors.add(
            EvaluatedFactor(
                dimension = SuitabilityDimension.HISTORY,
                result = RecommendationFactorResult.MARGINAL,
                confidence = if (isHumid) condition.humidityPercent.confidence else Confidence.MODERATE,
                weight = if (triggers.size >= 2) WEIGHT_MEDIUM else WEIGHT_LOW,
                reasonType = RecommendationReasonType.ENVIRONMENTAL_CONSTRAINT,
                shortSummary = "Elevated fungal/blight risk",
                detailExplanation =
                    "${bundle.plant.canonicalName} is prone to foliar disease; ${triggers.joinToString(" + ")} increases risk.",
                evidenceRefs = if (isHumid) condition.humidityPercent.sourceEvidence else emptyList(),
                ruleId = RecommendationRuleRegistry.RULE_MICROCLIMATE_DISEASE_RISK,
            ),
        )
        conditions.add(
            ConditionRequirement(
                title = "Boost airflow & water base",
                detail = "Space plants generously, prune lower foliage, and avoid overhead evening watering.",
                mitigatesDimension = SuitabilityDimension.HISTORY,
                mitigatesRuleId = RecommendationRuleRegistry.RULE_MICROCLIMATE_DISEASE_RISK,
            ),
        )
    }

    internal fun isSusceptibleToFoliageDisease(
        bundle: PlantKnowledgeBundle,
        problemsById: Map<String, Problem> = emptyMap(),
    ): Boolean {
        val resistantTexts =
            bundle.problemRelationships
                .filter { it.relationshipType == PlantProblemRelationshipType.RESISTANT_TO }
                .map { rel ->
                    val linkedName = problemsById[rel.problemId]?.name.orEmpty()
                    "$linkedName ${rel.notes.orEmpty()}".lowercase()
                }
        val catalogMatch =
            CatalogPlantProblems.forPlant(bundle.plant.id).any { guide ->
                if (guide.category != ProblemCategory.DISEASE ||
                    guide.relationshipType != PlantProblemRelationshipType.SUSCEPTIBLE_TO
                ) {
                    return@any false
                }
                val guideNameLower = guide.problemName.lowercase()
                val overriddenByResistance =
                    resistantTexts.any { text -> text.isNotBlank() && matchesNameTokens(text, guideNameLower) }
                !overriddenByResistance && FOLIAGE_DISEASE_KEYWORDS.any { kw -> kw in guideNameLower }
            }
        if (catalogMatch) return true
        return bundle.problemRelationships.any { rel ->
            if (rel.relationshipType != PlantProblemRelationshipType.SUSCEPTIBLE_TO) return@any false
            val linked = problemsById[rel.problemId]
            val linkedCategoryOk = linked == null || linked.problemType == ProblemCategory.DISEASE
            val text = "${linked?.name.orEmpty()} ${rel.notes.orEmpty()}".lowercase()
            linkedCategoryOk && FOLIAGE_DISEASE_KEYWORDS.any { kw -> kw in text }
        }
    }

    internal fun matchesCatalogSusceptibility(
        problem: Problem,
        plantId: String,
    ): Boolean {
        val probText = "${problem.name} ${problem.description.orEmpty()}".lowercase()
        val probTokens = meaningfulTokens(probText)
        if (probTokens.isEmpty()) return false
        return CatalogPlantProblems.forPlant(plantId).any { guide ->
            if (guide.relationshipType == PlantProblemRelationshipType.RESISTANT_TO) return@any false
            matchesNameTokens(probText, guide.problemName.lowercase(), probTokens)
        }
    }

    private fun matchesNameTokens(
        haystackLower: String,
        guideNameLower: String,
        haystackTokens: Set<String> = meaningfulTokens(haystackLower),
    ): Boolean {
        val trimmedGuide = guideNameLower.trim()
        if (trimmedGuide.length >= MIN_TOKEN_LENGTH) {
            val regex =
                GUIDE_WORD_REGEX_CACHE.getOrPut(trimmedGuide) {
                    Regex("""\b${Regex.escape(trimmedGuide)}\b""")
                }
            if (regex.containsMatchIn(haystackLower)) {
                return true
            }
        }
        val guideTokens = meaningfulTokens(trimmedGuide)
        if (guideTokens.isEmpty()) return false
        val overlap = haystackTokens.intersect(guideTokens).size
        return overlap >= 2 || (guideTokens.size == 1 && overlap == 1)
    }

    private fun meaningfulTokens(text: String): Set<String> =
        text
            .split(TOKEN_SPLIT)
            .filter { it.length >= MIN_TOKEN_LENGTH && it !in MATCH_STOPWORDS }
            .toSet()

    internal fun soilbornePersistenceDays(problem: Problem): Double? {
        if (problem.problemType != ProblemCategory.DISEASE && problem.problemType != ProblemCategory.SOIL_PROBLEM) return null
        val text = "${problem.name} ${problem.description.orEmpty()} ${problem.notes.orEmpty()}".lowercase()
        return when {
            LONG_SOILBORNE_KEYWORDS.any { it in text } -> LONG_PERSISTENCE_DAYS
            MEDIUM_SOILBORNE_KEYWORDS.any { it in text } -> DEFAULT_PERSISTENCE_DAYS
            SHORT_SOILBORNE_KEYWORDS.any { it in text } -> SHORT_PERSISTENCE_DAYS
            else -> null
        }
    }

    private val SEVERITY_ASC_ORDER =
        listOf(
            ProblemSeverity.UNKNOWN,
            ProblemSeverity.MINOR,
            ProblemSeverity.MODERATE,
            ProblemSeverity.MAJOR,
            ProblemSeverity.CRITICAL,
        )

    private fun severityRank(severity: ProblemSeverity?): Int = severity?.let { SEVERITY_ASC_ORDER.indexOf(it) } ?: -1
}
