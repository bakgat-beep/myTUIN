package com.mytuin.gardenplanner.domain.usecases.recommendation

import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlanTarget
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.recommendation.Recommendation
import com.mytuin.gardenplanner.domain.model.recommendation.RecommendationEvidence
import com.mytuin.gardenplanner.domain.model.recommendation.RecommendationFactor
import com.mytuin.gardenplanner.domain.model.recommendation.UserDecision
import com.mytuin.gardenplanner.domain.recommendations.PersonalFindingsEngine
import com.mytuin.gardenplanner.domain.repository.ExperimentRepository
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.repository.PlanRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.repository.ProblemRepository
import com.mytuin.gardenplanner.domain.repository.RecommendationRepository
import com.mytuin.gardenplanner.domain.repository.SourceRepository
import com.mytuin.gardenplanner.domain.repository.UserDecisionRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationSubjectType
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

data class ResolvedRecommendationEvidence(
    val evidence: RecommendationEvidence,
    val title: String,
    val sourceStatus: SourceStatus? = null,
    val targetSourceId: String? = null,
)

data class RecommendationSnapshot(
    val recommendation: Recommendation,
    val subjectLabel: String?,
    val spaceId: String?,
    val spaceName: String?,
    val factors: List<RecommendationFactor>,
    val evidence: List<RecommendationEvidence>,
    val decisions: List<UserDecision>,
    val resolvedEvidence: List<ResolvedRecommendationEvidence> = emptyList(),
)

data class DecisionHistoryEntry(
    val decision: UserDecision,
    val recommendation: Recommendation?,
    val linkedPlan: Plan?,
    val subjectLabel: String?,
    val plantId: String?,
    val spaceId: String?,
    val spaceName: String?,
)

data class RecommendationHistoryEntry(
    val recommendation: Recommendation,
    val subjectLabel: String?,
    val plantId: String?,
    val spaceId: String?,
    val spaceName: String?,
    val latestDecision: UserDecision?,
    val isExpired: Boolean,
)

private data class SnapshotCoreData(
    val factors: List<RecommendationFactor>,
    val evidence: List<RecommendationEvidence>,
    val decisions: List<UserDecision>,
    val spaces: List<GrowingSpace>,
    val plants: List<Plant>,
)

@Suppress("LongParameterList")
@OptIn(ExperimentalCoroutinesApi::class)
class ObserveRecommendationHistory
    @Inject
    constructor(
        private val recommendationRepository: RecommendationRepository,
        private val userDecisionRepository: UserDecisionRepository,
        private val planRepository: PlanRepository,
        private val growingSpaceRepository: GrowingSpaceRepository,
        private val plantRepository: PlantRepository,
        private val sourceRepository: SourceRepository,
        private val problemRepository: ProblemRepository,
        private val experimentRepository: ExperimentRepository,
        private val clock: Clock,
    ) {
        fun observeDecisionsInGarden(gardenId: String): Flow<List<DecisionHistoryEntry>> =
            combine(
                userDecisionRepository.observeUserDecisionsInGarden(gardenId),
                recommendationRepository.observeRecommendationsInGarden(gardenId),
                observePlansWithTargets(gardenId),
                growingSpaceRepository.observeGrowingSpacesInGarden(gardenId, includeArchived = true),
                plantRepository.observePlants(),
            ) { decisions, recommendations, plansWithTargets, spaces, plants ->
                val recById = recommendations.associateBy { it.id }
                val spaceById = spaces.associateBy { it.id }
                val plantById = plants.associateBy { it.id }
                val planMap = plansWithTargets.associateBy({ it.first.id }, { it })

                decisions
                    .sortedByDescending { it.decidedAt }
                    .map { decision ->
                        val rec = decision.recommendationId?.let { recById[it] }
                        val planPair = decision.planId?.let { planMap[it] }
                        val targets = planPair?.second.orEmpty()
                        val plantId = resolvePlantId(rec, targets)
                        val spaceId = resolveSpaceId(rec, targets)
                        DecisionHistoryEntry(
                            decision = decision,
                            recommendation = rec,
                            linkedPlan = planPair?.first,
                            subjectLabel = resolveSubjectLabel(rec, plantId, spaceId, spaceById, plantById),
                            plantId = plantId,
                            spaceId = spaceId,
                            spaceName = spaceId?.let { spaceById[it]?.name },
                        )
                    }
            }

        fun observeRecommendationsInGarden(gardenId: String): Flow<List<RecommendationHistoryEntry>> =
            combine(
                recommendationRepository.observeRecommendationsInGarden(gardenId),
                userDecisionRepository.observeUserDecisionsInGarden(gardenId),
                growingSpaceRepository.observeGrowingSpacesInGarden(gardenId, includeArchived = true),
                plantRepository.observePlants(),
            ) { recommendations, decisions, spaces, plants ->
                val spaceById = spaces.associateBy { it.id }
                val plantById = plants.associateBy { it.id }
                val decisionsByRec =
                    decisions
                        .mapNotNull { decision -> decision.recommendationId?.let { recId -> recId to decision } }
                        .groupBy(keySelector = { it.first }, valueTransform = { it.second })
                val now = clock.nowMillis()

                recommendations
                    .sortedByDescending { it.createdAt }
                    .map { rec ->
                        val plantId = if (rec.subjectType == RecommendationSubjectType.PLANT) rec.subjectId else null
                        val spaceId = resolveSpaceId(rec, emptyList())
                        val isExpired =
                            rec.status == RecommendationStatus.EXPIRED ||
                                (rec.expiresAt != null && rec.expiresAt <= now)
                        RecommendationHistoryEntry(
                            recommendation = rec,
                            subjectLabel = resolveSubjectLabel(rec, plantId, spaceId, spaceById, plantById),
                            plantId = plantId,
                            spaceId = spaceId,
                            spaceName = spaceId?.let { spaceById[it]?.name },
                            latestDecision = decisionsByRec[rec.id]?.maxByOrNull { it.decidedAt },
                            isExpired = isExpired,
                        )
                    }
            }

        fun observeRecommendationSnapshot(recommendationId: String): Flow<RecommendationSnapshot?> =
            recommendationRepository.observeRecommendation(recommendationId).flatMapLatest { rec ->
                if (rec == null) {
                    flowOf(null)
                } else {
                    val coreFlow =
                        combine(
                            recommendationRepository.observeFactorsForRecommendation(rec.id),
                            recommendationRepository.observeEvidenceForRecommendation(rec.id),
                            userDecisionRepository.observeUserDecisionsForRecommendation(rec.id),
                            growingSpaceRepository.observeGrowingSpacesInGarden(rec.gardenId, includeArchived = true),
                            plantRepository.observePlants(),
                        ) { factors, evidence, decisions, spaces, plants ->
                            SnapshotCoreData(factors, evidence, decisions, spaces, plants)
                        }
                    val referenceFlow =
                        combine(
                            sourceRepository.observeAllSources(),
                            problemRepository.observeProblemsInGarden(rec.gardenId, includeArchived = true),
                            experimentRepository.observeExperimentsInGarden(rec.gardenId),
                        ) { sources, problems, experiments ->
                            Triple(sources, problems, experiments)
                        }
                    combine(coreFlow, referenceFlow) { core, refs ->
                        val spaceById = core.spaces.associateBy { it.id }
                        val plantById = core.plants.associateBy { it.id }
                        val sourceById = refs.first.associateBy { it.id }
                        val problemById = refs.second.associateBy { it.id }
                        val experimentById = refs.third.associateBy { it.id }
                        val spaceId = resolveSpaceId(rec, emptyList())
                        val plantId = if (rec.subjectType == RecommendationSubjectType.PLANT) rec.subjectId else null
                        RecommendationSnapshot(
                            recommendation = rec,
                            subjectLabel = resolveSubjectLabel(rec, plantId, spaceId, spaceById, plantById),
                            spaceId = spaceId,
                            spaceName = spaceId?.let { spaceById[it]?.name },
                            factors = core.factors,
                            evidence = core.evidence,
                            decisions = core.decisions.sortedByDescending { it.decidedAt },
                            resolvedEvidence =
                                resolveEvidence(
                                    evidence = core.evidence,
                                    sourceById = sourceById,
                                    plantById = plantById,
                                    spaceById = spaceById,
                                    problemById = problemById,
                                    experimentById = experimentById,
                                ),
                        )
                    }
                }
            }

        @Suppress("LongParameterList")
        private fun resolveEvidence(
            evidence: List<RecommendationEvidence>,
            sourceById: Map<String, Source>,
            plantById: Map<String, Plant>,
            spaceById: Map<String, GrowingSpace>,
            problemById: Map<String, Problem>,
            experimentById: Map<String, Experiment>,
        ): List<ResolvedRecommendationEvidence> =
            evidence.map { item ->
                resolveEvidenceItem(
                    item = item,
                    sourceById = sourceById,
                    plantById = plantById,
                    spaceById = spaceById,
                    problemById = problemById,
                    experimentById = experimentById,
                )
            }

        @Suppress("LongParameterList")
        private fun resolveEvidenceItem(
            item: RecommendationEvidence,
            sourceById: Map<String, Source>,
            plantById: Map<String, Plant>,
            spaceById: Map<String, GrowingSpace>,
            problemById: Map<String, Problem>,
            experimentById: Map<String, Experiment>,
        ): ResolvedRecommendationEvidence {
            val noteFallback = item.notes?.takeIf { it.isNotBlank() } ?: item.sourceId
            if (item.sourceType == RecommendationEvidenceSourceType.SOURCE) {
                val source = sourceById[item.sourceId]
                val title =
                    source?.title?.takeIf { it.isNotBlank() }
                        ?: source?.authorOrOrganisation?.takeIf { it.isNotBlank() }
                        ?: noteFallback
                return ResolvedRecommendationEvidence(
                    evidence = item,
                    title = title,
                    sourceStatus = source?.status,
                    targetSourceId = item.sourceId,
                )
            }
            val title =
                when (item.sourceType) {
                    RecommendationEvidenceSourceType.PLANT -> plantById[item.sourceId]?.canonicalName
                    RecommendationEvidenceSourceType.GROWING_SPACE -> spaceById[item.sourceId]?.name
                    RecommendationEvidenceSourceType.PROBLEM -> problemById[item.sourceId]?.name
                    RecommendationEvidenceSourceType.EXPERIMENT -> experimentById[item.sourceId]?.name
                    else -> null
                } ?: noteFallback
            return ResolvedRecommendationEvidence(evidence = item, title = title)
        }

        private fun observePlansWithTargets(gardenId: String): Flow<List<Pair<Plan, List<PlanTarget>>>> =
            combine(
                planRepository.observePlansInGarden(gardenId, includeArchived = true),
                planRepository.observeTargetsInGarden(gardenId),
            ) { plans, targets ->
                val targetsByPlanId = targets.groupBy { it.planId }
                plans.map { plan -> plan to targetsByPlanId[plan.id].orEmpty() }
            }

        private fun resolvePlantId(
            rec: Recommendation?,
            targets: List<PlanTarget>,
        ): String? =
            rec?.takeIf { it.subjectType == RecommendationSubjectType.PLANT }?.subjectId
                ?: targets.firstOrNull { it.targetType == PlanTargetType.PLANT }?.targetId

        private fun resolveSpaceId(
            rec: Recommendation?,
            targets: List<PlanTarget>,
        ): String? =
            when {
                rec?.subjectType == RecommendationSubjectType.GROWING_SPACE -> rec.subjectId
                rec != null -> PersonalFindingsEngine.parseSpaceIdFromContext(rec.context)
                else -> null
            } ?: targets.firstOrNull { it.targetType == PlanTargetType.GROWING_SPACE }?.targetId

        private fun resolveSubjectLabel(
            rec: Recommendation?,
            plantId: String?,
            spaceId: String?,
            spaceById: Map<String, GrowingSpace>,
            plantById: Map<String, Plant>,
        ): String? =
            when {
                rec?.subjectType == RecommendationSubjectType.PLANT ->
                    plantById[rec.subjectId]?.canonicalName ?: rec.subjectId
                rec?.subjectType == RecommendationSubjectType.GROWING_SPACE ->
                    spaceById[rec.subjectId]?.name ?: rec.subjectId
                plantId != null ->
                    plantById[plantId]?.canonicalName ?: plantId
                spaceId != null ->
                    spaceById[spaceId]?.name ?: spaceId
                else -> null
            }
    }
