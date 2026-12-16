package com.mytuin.gardenplanner.domain.recommendations

import com.mytuin.gardenplanner.domain.garden.BedCapacityCalculator
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.effectiveHemisphere
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantProblemRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceRole
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationFactorResult
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationReasonType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.ShadeTolerance
import com.mytuin.gardenplanner.domain.vocabulary.SuitabilityDimension
import java.util.Locale

/**
 * Evaluates spatial interactions with neighbouring beds/containers within
 * [ADJACENCY_RADIUS_METRES] using map geometry: cross-bed companions,
 * antagonists, tall-crop shade casting, and nearby disease spread risk.
 */
@Suppress("TooManyFunctions")
internal object RecommendationAdjacencyEvaluator {
    private const val ADJACENCY_RADIUS_METRES = 1.5
    private const val MAX_SHADE_SEARCH_METRES = 8.0
    private const val SHADE_HEIGHT_DIFF_CM = 80.0
    private const val MIN_SHADE_DISTANCE_M = 0.5
    private const val MAX_NEARBY_DISEASES = 3
    private const val WEIGHT_LOW = 0.5
    private const val WEIGHT_MEDIUM = 1.0
    private val PAST_LIFECYCLES =
        setOf(
            PlantInstanceLifecycle.HARVESTED,
            PlantInstanceLifecycle.REMOVED,
            PlantInstanceLifecycle.COMPLETED,
            PlantInstanceLifecycle.FAILED,
        )
    private val HIGH_SHADE_LEVELS = setOf(ShadeTolerance.HIGH, ShadeTolerance.VERY_HIGH)

    private data class NearbySpace(
        val space: GrowingSpace,
        val distanceM: Double,
    )

    @Suppress("LongParameterList")
    fun evaluateNearbySpaces(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
        effectiveInstances: List<PlantInstance> = context.plantInstances,
    ) {
        val targetGeom = context.space.geometry ?: return
        val allOtherSpaces =
            context.allSpacesInGarden
                .filter { it.id != context.space.id && it.status == RecordStatus.ACTIVE && it.geometry != null }
                .map { space ->
                    NearbySpace(space, SpatialAdjacencyCalculator.minDistanceMetres(targetGeom, space.geometry!!))
                }.sortedBy { it.distanceM }
        val nearby = allOtherSpaces.filter { it.distanceM <= ADJACENCY_RADIUS_METRES }
        val shadeCandidates = allOtherSpaces.filter { it.distanceM <= MAX_SHADE_SEARCH_METRES }

        if (nearby.isNotEmpty()) {
            evaluateNearbyRelationships(context, bundle, nearby, effectiveInstances, factors)
            evaluateNearbyDiseaseSpread(context, bundle, nearby, factors)
        }
        evaluateNearbyTallShade(context, bundle, condition, shadeCandidates, effectiveInstances, factors, conditions)
    }

    private fun evaluateNearbyRelationships(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        nearby: List<NearbySpace>,
        effectiveInstances: List<PlantInstance>,
        factors: MutableList<EvaluatedFactor>,
    ) {
        val targetGeom = context.space.geometry
        val seenPlantIds = mutableSetOf<String>()
        nearby.forEach { ns ->
            val activeInNeighbor =
                effectiveInstances
                    .filter {
                        it.growingSpaceId == ns.space.id &&
                            it.status == RecordStatus.ACTIVE &&
                            it.lifecycle !in PAST_LIFECYCLES
                    }.groupBy { it.plantId }
            activeInNeighbor.forEach { (plantId, instances) ->
                if (plantId == bundle.plant.id || !seenPlantIds.add(plantId)) return@forEach
                val rel = RecommendationPlanningEvaluators.resolveBidirectionalRelationship(bundle, context, plantId) ?: return@forEach
                val (closestInst, instDist) = closestInstanceWithDistance(targetGeom, instances, ns.distanceM)
                if (instDist > ADJACENCY_RADIUS_METRES) return@forEach
                val name = context.allPlantsById[plantId]?.canonicalName ?: "neighbor crop"
                buildNearbyRelationshipFactor(ns.copy(distanceM = instDist), rel, name, closestInst.id)?.let(factors::add)
            }
        }
    }

    private fun closestInstanceWithDistance(
        targetGeom: com.mytuin.gardenplanner.domain.model.garden.Geometry?,
        instances: List<PlantInstance>,
        fallbackDistanceM: Double,
    ): Pair<PlantInstance, Double> {
        if (targetGeom == null) return instances.first() to fallbackDistanceM
        val closest =
            instances.minByOrNull { inst ->
                inst.geometry?.let { SpatialAdjacencyCalculator.minDistanceMetres(targetGeom, it) } ?: fallbackDistanceM
            } ?: instances.first()
        val dist =
            closest.geometry?.let { SpatialAdjacencyCalculator.minDistanceMetres(targetGeom, it) } ?: fallbackDistanceM
        return closest to dist
    }

    private fun buildNearbyRelationshipFactor(
        ns: NearbySpace,
        rel: com.mytuin.gardenplanner.domain.model.plant.PlantRelationship,
        name: String,
        instanceId: String,
    ): EvaluatedFactor? {
        val distLabel = formatDistance(ns.distanceM)
        return when (rel.relationshipType) {
            PlantRelationshipType.COMPANION, PlantRelationshipType.POLLINATION_PARTNER ->
                EvaluatedFactor(
                    dimension = SuitabilityDimension.RELATIONSHIPS,
                    result = RecommendationFactorResult.GOOD,
                    confidence = Confidence.LOW,
                    weight = WEIGHT_LOW,
                    reasonType = RecommendationReasonType.RELATIONSHIP_SUPPORT,
                    shortSummary = "Nearby companion $name in ${ns.space.name}",
                    detailExplanation = rel.reason ?: "Beneficial neighbour $name sits ~$distLabel away in ${ns.space.name}.",
                    evidenceRefs =
                        listOf(
                            EvidenceRef(
                                RecommendationEvidenceSourceType.PLANT_INSTANCE,
                                instanceId,
                                RecommendationEvidenceRole.SUPPORTS,
                                "Active $name ~$distLabel away",
                            ),
                        ),
                    ruleId = RecommendationRuleRegistry.RULE_NEARBY_ADJACENCY,
                )
            PlantRelationshipType.AVOID, PlantRelationshipType.COMPETITIVE ->
                EvaluatedFactor(
                    dimension = SuitabilityDimension.RELATIONSHIPS,
                    result = RecommendationFactorResult.MARGINAL,
                    confidence = Confidence.LOW,
                    weight = WEIGHT_LOW,
                    reasonType = RecommendationReasonType.ENVIRONMENTAL_CONSTRAINT,
                    shortSummary = "Antagonist $name in nearby ${ns.space.name}",
                    detailExplanation = rel.reason ?: "Avoid close placement: $name is ~$distLabel away in ${ns.space.name}.",
                    evidenceRefs =
                        listOf(
                            EvidenceRef(
                                RecommendationEvidenceSourceType.PLANT_INSTANCE,
                                instanceId,
                                RecommendationEvidenceRole.WEAKLY_CONTRADICTS,
                                "Active $name ~$distLabel away",
                            ),
                        ),
                    ruleId = RecommendationRuleRegistry.RULE_NEARBY_ADJACENCY,
                )
            else -> null
        }
    }

    @Suppress("LongParameterList")
    private fun evaluateNearbyTallShade(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        condition: SpaceConditionSummary,
        nearby: List<NearbySpace>,
        effectiveInstances: List<PlantInstance>,
        factors: MutableList<EvaluatedFactor>,
        conditions: MutableList<ConditionRequirement>,
    ) {
        if (condition.lightCondition.value == LightRequirement.FULL_SHADE) return
        val targetGeom = context.space.geometry
        val candHeightCm = matureHeightCm(bundle.numericFacts)
        val sunLoving =
            bundle.plant.lightRequirement == LightRequirement.FULL_SUN &&
                bundle.plant.shadeTolerance !in HIGH_SHADE_LEVELS
        val shading =
            if (!sunLoving || targetGeom == null || candHeightCm == null) {
                null
            } else {
                listOfNotNull(
                    findTallestSunSideNeighbor(context, condition, targetGeom, candHeightCm, nearby, effectiveInstances),
                    findTallestSameBedSunSideCrop(context, condition, targetGeom, candHeightCm, effectiveInstances),
                ).maxByOrNull { it.impactRatio }
            } ?: return

        factors.add(
            EvaluatedFactor(
                dimension = SuitabilityDimension.LIGHT,
                result = RecommendationFactorResult.MARGINAL,
                confidence = Confidence.LOW,
                weight = WEIGHT_LOW,
                reasonType = RecommendationReasonType.ENVIRONMENTAL_CONSTRAINT,
                shortSummary = "Potential shade from ${shading.label}",
                detailExplanation =
                    "${shading.label} in ${shading.spaceName} (~${formatDistance(shading.distanceM)} away) sits on the sun-facing side " +
                        "(${condition.currentSeason.id} geometric estimate).",
                evidenceRefs =
                    listOf(
                        EvidenceRef(
                            RecommendationEvidenceSourceType.PLANT_INSTANCE,
                            shading.instance.id,
                            RecommendationEvidenceRole.WEAKLY_CONTRADICTS,
                            "Taller neighbour on sun-facing side",
                        ),
                    ),
                ruleId = RecommendationRuleRegistry.RULE_NEARBY_ADJACENCY,
            ),
        )
        conditions.add(
            ConditionRequirement(
                title = "Verify sun exposure",
                detail = "Check whether ${shading.label} in ${shading.spaceName} shades this spot at peak sun.",
                mitigatesDimension = SuitabilityDimension.LIGHT,
                mitigatesRuleId = RecommendationRuleRegistry.RULE_NEARBY_ADJACENCY,
            ),
        )
    }

    private data class ShadingMatch(
        val spaceName: String,
        val distanceM: Double,
        val instance: PlantInstance,
        val label: String,
        val impactRatio: Double,
    )

    @Suppress("LongParameterList")
    private fun findTallestSunSideNeighbor(
        context: GardenContextInput,
        condition: SpaceConditionSummary,
        targetGeom: com.mytuin.gardenplanner.domain.model.garden.Geometry,
        candHeightCm: Double,
        nearby: List<NearbySpace>,
        effectiveInstances: List<PlantInstance>,
    ): ShadingMatch? {
        val hemisphere = context.garden.effectiveHemisphere()
        return nearby
            .mapNotNull { ns ->
                val neighborGeom = ns.space.geometry ?: return@mapNotNull null
                val tallest =
                    effectiveInstances
                        .filter {
                            it.growingSpaceId == ns.space.id &&
                                it.status == RecordStatus.ACTIVE &&
                                it.lifecycle !in PAST_LIFECYCLES
                        }.mapNotNull { inst ->
                            val instGeom = inst.geometry ?: neighborGeom
                            if (!SpatialAdjacencyCalculator.isOnSunSide(targetGeom, instGeom, hemisphere)) {
                                return@mapNotNull null
                            }
                            val h = matureHeightCm(context.numericFactsByPlantId[inst.plantId].orEmpty()) ?: return@mapNotNull null
                            val dist = SpatialAdjacencyCalculator.minDistanceMetres(targetGeom, instGeom)
                            Triple(inst, h to dist, context.allPlantsById[inst.plantId]?.canonicalName ?: "tall crop")
                        }.maxByOrNull { it.second.first }
                if (tallest != null && tallest.second.first - candHeightCm >= SHADE_HEIGHT_DIFF_CM) {
                    val diffCm = tallest.second.first - candHeightCm
                    val distM = tallest.second.second
                    val reach = SpatialAdjacencyCalculator.shadeReachMetres(diffCm, condition.currentSeason, context.garden.latitude)
                    if (distM > maxOf(reach, ADJACENCY_RADIUS_METRES)) return@mapNotNull null
                    val ratio = diffCm / maxOf(MIN_SHADE_DISTANCE_M, distM)
                    ratio to
                        ShadingMatch(
                            ns.space.name,
                            distM,
                            tallest.first,
                            "${tallest.third} (~${tallest.second.first.toInt()}cm)",
                            ratio,
                        )
                } else {
                    null
                }
            }.maxByOrNull { it.first }
            ?.second
    }

    private fun findTallestSameBedSunSideCrop(
        context: GardenContextInput,
        condition: SpaceConditionSummary,
        targetGeom: com.mytuin.gardenplanner.domain.model.garden.Geometry,
        candHeightCm: Double,
        effectiveInstances: List<PlantInstance>,
    ): ShadingMatch? {
        val hemisphere = context.garden.effectiveHemisphere()
        return effectiveInstances
            .filter {
                it.growingSpaceId == context.space.id &&
                    it.geometry != null &&
                    it.status == RecordStatus.ACTIVE &&
                    it.lifecycle !in PAST_LIFECYCLES
            }.mapNotNull { inst ->
                val instGeom = inst.geometry ?: return@mapNotNull null
                if (!SpatialAdjacencyCalculator.isOnSunSide(targetGeom, instGeom, hemisphere)) {
                    return@mapNotNull null
                }
                val h = matureHeightCm(context.numericFactsByPlantId[inst.plantId].orEmpty()) ?: return@mapNotNull null
                val diffCm = h - candHeightCm
                if (diffCm < SHADE_HEIGHT_DIFF_CM) return@mapNotNull null
                val distM = computeSameBedDistanceM(targetGeom, instGeom)
                val reach = SpatialAdjacencyCalculator.shadeReachMetres(diffCm, condition.currentSeason, context.garden.latitude)
                if (distM > maxOf(reach, ADJACENCY_RADIUS_METRES)) return@mapNotNull null
                val ratio = diffCm / maxOf(MIN_SHADE_DISTANCE_M, distM)
                val name = context.allPlantsById[inst.plantId]?.canonicalName ?: "tall crop"
                ratio to ShadingMatch(context.space.name, distM, inst, "$name (~${h.toInt()}cm)", ratio)
            }.maxByOrNull { it.first }
            ?.second
    }

    private fun computeSameBedDistanceM(
        targetGeom: com.mytuin.gardenplanner.domain.model.garden.Geometry,
        instGeom: com.mytuin.gardenplanner.domain.model.garden.Geometry,
    ): Double {
        val targetCentroid = SpatialAdjacencyCalculator.centroidOrNull(targetGeom) ?: return 0.0
        val instCentroid = SpatialAdjacencyCalculator.centroidOrNull(instGeom) ?: return 0.0
        return kotlin.math.hypot(targetCentroid.x - instCentroid.x, targetCentroid.y - instCentroid.y)
    }

    private fun evaluateNearbyDiseaseSpread(
        context: GardenContextInput,
        bundle: PlantKnowledgeBundle,
        nearby: List<NearbySpace>,
        factors: MutableList<EvaluatedFactor>,
    ) {
        val nearbySpaceIds = nearby.associateBy { it.space.id }
        val instanceById = context.plantInstances.associateBy { it.id }
        val activeDiseases =
            context.problems
                .mapNotNull { problem ->
                    val matchedSpace =
                        resolveNearbyProblemSpace(problem, nearby, nearbySpaceIds, instanceById)
                            ?: return@mapNotNull null
                    if (!isNearbySusceptibleDisease(problem, bundle)) return@mapNotNull null
                    problem to matchedSpace
                }.sortedWith(
                    compareBy<Pair<com.mytuin.gardenplanner.domain.model.garden.Problem, NearbySpace>>(
                        { if (it.first.severity == ProblemSeverity.CRITICAL) 0 else 1 },
                        { it.second.distanceM },
                    ),
                ).take(MAX_NEARBY_DISEASES)
        activeDiseases.forEach { (activeSevere, ns) ->
            factors.add(
                EvaluatedFactor(
                    dimension = SuitabilityDimension.HISTORY,
                    result = RecommendationFactorResult.MARGINAL,
                    confidence = Confidence.LOW,
                    weight = WEIGHT_MEDIUM,
                    reasonType = RecommendationReasonType.ENVIRONMENTAL_CONSTRAINT,
                    shortSummary = "Nearby disease: ${activeSevere.name} (${ns.space.name})",
                    detailExplanation =
                        "${activeSevere.name} is active ~${formatDistance(ns.distanceM)} away in ${ns.space.name}; " +
                            "${bundle.plant.canonicalName} is susceptible.",
                    evidenceRefs =
                        listOf(
                            EvidenceRef(
                                RecommendationEvidenceSourceType.PROBLEM,
                                activeSevere.id,
                                RecommendationEvidenceRole.WEAKLY_CONTRADICTS,
                                "Active disease in nearby ${ns.space.name}",
                            ),
                        ),
                    ruleId = RecommendationRuleRegistry.RULE_NEARBY_ADJACENCY,
                ),
            )
        }
    }

    private fun resolveNearbyProblemSpace(
        problem: com.mytuin.gardenplanner.domain.model.garden.Problem,
        nearby: List<NearbySpace>,
        nearbySpaceIds: Map<String, NearbySpace>,
        instanceById: Map<String, PlantInstance>,
    ): NearbySpace? =
        when {
            problem.growingSpaceId != null -> nearbySpaceIds[problem.growingSpaceId]
            problem.plantInstanceId != null ->
                instanceById[problem.plantInstanceId]?.growingSpaceId?.let { nearbySpaceIds[it] }
            problem.areaId != null ->
                nearby.firstOrNull { it.space.areaId == problem.areaId }
            else -> null
        }

    private fun isNearbySusceptibleDisease(
        problem: com.mytuin.gardenplanner.domain.model.garden.Problem,
        bundle: PlantKnowledgeBundle,
    ): Boolean {
        val isResistant =
            bundle.problemRelationships.any {
                it.problemId == problem.id && it.relationshipType == PlantProblemRelationshipType.RESISTANT_TO
            }
        val isExplicitSusceptible =
            bundle.problemRelationships.any {
                it.problemId == problem.id && it.relationshipType == PlantProblemRelationshipType.SUSCEPTIBLE_TO
            }
        val activeSevere =
            problem.status != ProblemStatus.RESOLVED &&
                problem.recordStatus != RecordStatus.ARCHIVED &&
                problem.problemType == ProblemCategory.DISEASE &&
                (problem.severity == ProblemSeverity.CRITICAL || problem.severity == ProblemSeverity.MAJOR)
        val matchesHost =
            isExplicitSusceptible ||
                RecommendationDiseaseEvaluator.matchesCatalogSusceptibility(problem, bundle.plant.id)
        return !isResistant && activeSevere && matchesHost
    }

    private fun matureHeightCm(facts: List<com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact>): Double? {
        val fact = facts.firstOrNull { it.factKind == PlantNumericFactKind.MATURE_HEIGHT } ?: return null
        return BedCapacityCalculator.resolvePrimaryFactCentimetres(fact)
    }

    private fun formatDistance(metres: Double): String = String.format(Locale.US, "%.1fm", metres)
}
