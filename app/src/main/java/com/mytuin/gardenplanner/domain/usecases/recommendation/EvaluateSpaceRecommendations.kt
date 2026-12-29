package com.mytuin.gardenplanner.domain.usecases.recommendation

import com.mytuin.gardenplanner.domain.garden.BedCapacityCalculator
import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.ExperimentLink
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GardenPlantPreference
import com.mytuin.gardenplanner.domain.model.garden.GardenPreference
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.HarvestLoss
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.PlantInstanceHistory
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.garden.SoilRecord
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.model.plant.PlantProblemRelationship
import com.mytuin.gardenplanner.domain.model.plant.PlantRelationship
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.model.plant.RotationGroup
import com.mytuin.gardenplanner.domain.model.plant.isCatalogVisible
import com.mytuin.gardenplanner.domain.model.recommendation.Recommendation
import com.mytuin.gardenplanner.domain.model.recommendation.UserDecision
import com.mytuin.gardenplanner.domain.recommendations.GardenContextInput
import com.mytuin.gardenplanner.domain.recommendations.PLANT_KNOWLEDGE_VERSION
import com.mytuin.gardenplanner.domain.recommendations.PlantKnowledgeBundle
import com.mytuin.gardenplanner.domain.recommendations.PlantRecommendationEvaluation
import com.mytuin.gardenplanner.domain.recommendations.RecommendationEngine
import com.mytuin.gardenplanner.domain.recommendations.SpaceConditionSummary
import com.mytuin.gardenplanner.domain.recommendations.SpaceEvaluationReport
import com.mytuin.gardenplanner.domain.repository.ActivityRepository
import com.mytuin.gardenplanner.domain.repository.AreaRepository
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.ExperimentRepository
import com.mytuin.gardenplanner.domain.repository.GardenPreferenceRepository
import com.mytuin.gardenplanner.domain.repository.GardenRepository
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.repository.HarvestLossRepository
import com.mytuin.gardenplanner.domain.repository.HarvestRepository
import com.mytuin.gardenplanner.domain.repository.MeasurementRepository
import com.mytuin.gardenplanner.domain.repository.ObservationRepository
import com.mytuin.gardenplanner.domain.repository.PlantInstanceHistoryRepository
import com.mytuin.gardenplanner.domain.repository.PlantInstanceRepository
import com.mytuin.gardenplanner.domain.repository.PlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.repository.ProblemRepository
import com.mytuin.gardenplanner.domain.repository.RecommendationRepository
import com.mytuin.gardenplanner.domain.repository.RotationGroupRepository
import com.mytuin.gardenplanner.domain.repository.SoilRecordRepository
import com.mytuin.gardenplanner.domain.repository.SpatialObjectRepository
import com.mytuin.gardenplanner.domain.repository.UserDecisionRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.GardenPlantPreferenceKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationSubjectType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

data class SpacePlantEvaluation(
    val space: GrowingSpace,
    val evaluation: PlantRecommendationEvaluation,
    val spaceCondition: SpaceConditionSummary,
)

@Suppress("LongParameterList", "TooManyFunctions")
class EvaluateSpaceRecommendations(
    private val gardenRepository: GardenRepository,
    private val areaRepository: AreaRepository,
    private val growingSpaceRepository: GrowingSpaceRepository,
    private val plantRepository: PlantRepository,
    private val plantKnowledgeWriteRepository: PlantKnowledgeWriteRepository,
    private val plantInstanceRepository: PlantInstanceRepository,
    private val plantInstanceHistoryRepository: PlantInstanceHistoryRepository,
    private val measurementRepository: MeasurementRepository,
    private val observationRepository: ObservationRepository,
    private val soilRecordRepository: SoilRecordRepository,
    private val harvestRepository: HarvestRepository,
    private val harvestLossRepository: HarvestLossRepository,
    private val problemRepository: ProblemRepository,
    private val spatialObjectRepository: SpatialObjectRepository,
    private val gardenPreferenceRepository: GardenPreferenceRepository,
    private val rotationGroupRepository: RotationGroupRepository,
    private val activityRepository: ActivityRepository,
    private val experimentRepository: ExperimentRepository,
    private val recommendationRepository: RecommendationRepository,
    private val userDecisionRepository: UserDecisionRepository,
    private val displayPreferencesRepository: DisplayPreferencesRepository,
    private val engine: RecommendationEngine,
    private val clock: Clock,
    private val computeDispatcher: CoroutineDispatcher,
) {
    @Inject
    constructor(
        gardenRepository: GardenRepository,
        areaRepository: AreaRepository,
        growingSpaceRepository: GrowingSpaceRepository,
        plantRepository: PlantRepository,
        plantKnowledgeWriteRepository: PlantKnowledgeWriteRepository,
        plantInstanceRepository: PlantInstanceRepository,
        plantInstanceHistoryRepository: PlantInstanceHistoryRepository,
        measurementRepository: MeasurementRepository,
        observationRepository: ObservationRepository,
        soilRecordRepository: SoilRecordRepository,
        harvestRepository: HarvestRepository,
        harvestLossRepository: HarvestLossRepository,
        problemRepository: ProblemRepository,
        spatialObjectRepository: SpatialObjectRepository,
        gardenPreferenceRepository: GardenPreferenceRepository,
        rotationGroupRepository: RotationGroupRepository,
        activityRepository: ActivityRepository,
        experimentRepository: ExperimentRepository,
        recommendationRepository: RecommendationRepository,
        userDecisionRepository: UserDecisionRepository,
        displayPreferencesRepository: DisplayPreferencesRepository,
        engine: RecommendationEngine,
        clock: Clock,
    ) : this(
        gardenRepository = gardenRepository,
        areaRepository = areaRepository,
        growingSpaceRepository = growingSpaceRepository,
        plantRepository = plantRepository,
        plantKnowledgeWriteRepository = plantKnowledgeWriteRepository,
        plantInstanceRepository = plantInstanceRepository,
        plantInstanceHistoryRepository = plantInstanceHistoryRepository,
        measurementRepository = measurementRepository,
        observationRepository = observationRepository,
        soilRecordRepository = soilRecordRepository,
        harvestRepository = harvestRepository,
        harvestLossRepository = harvestLossRepository,
        problemRepository = problemRepository,
        spatialObjectRepository = spatialObjectRepository,
        gardenPreferenceRepository = gardenPreferenceRepository,
        rotationGroupRepository = rotationGroupRepository,
        activityRepository = activityRepository,
        experimentRepository = experimentRepository,
        recommendationRepository = recommendationRepository,
        userDecisionRepository = userDecisionRepository,
        displayPreferencesRepository = displayPreferencesRepository,
        engine = engine,
        clock = clock,
        computeDispatcher = Dispatchers.Default,
    )

    @OptIn(FlowPreview::class)
    fun observeSpaceEvaluationTriggers(gardenId: String): Flow<Long> =
        kotlinx.coroutines.flow.flow {
            val seq = AtomicLong(0L)
            combine(
                gardenRepository.observeGarden(gardenId),
                areaRepository.observeAreasInGarden(gardenId),
                growingSpaceRepository.observeGrowingSpacesInGarden(gardenId),
                measurementRepository.observeMeasurementsInGarden(gardenId),
                observationRepository.observeObservationsInGarden(gardenId),
                soilRecordRepository.observeSoilRecordsInGarden(gardenId),
                plantInstanceRepository.observePlantInstancesInGarden(gardenId, includeArchived = true),
                harvestRepository.observeHarvestsInGarden(gardenId),
                harvestLossRepository.observeHarvestLossesInGarden(gardenId),
                activityRepository.observeActivitiesInGarden(gardenId),
                problemRepository.observeProblemsInGarden(gardenId, includeArchived = false),
                spatialObjectRepository.observeSpatialObjectsInGarden(gardenId),
                experimentRepository.observeExperimentsInGarden(gardenId),
                experimentRepository.observeLinksInGarden(gardenId),
                recommendationRepository.observeRecommendationsInGarden(gardenId),
                userDecisionRepository.observeUserDecisionsInGarden(gardenId),
                gardenPreferenceRepository.observePreferences(gardenId),
                gardenPreferenceRepository.observePlantPreferences(gardenId, GardenPlantPreferenceKind.FAVOURITE),
                gardenPreferenceRepository.observePlantPreferences(gardenId, GardenPlantPreferenceKind.AVOID),
                plantRepository.observePlants(),
                plantRepository.observeAllCultivars(),
                plantRepository.observeAllMultiValues(),
                plantRepository.observeAllNumericFacts(),
                plantRepository.observeAllTemporalFacts(),
                plantRepository.observeAllRelationships(),
                plantRepository.observeAllProblemRelationships(),
                plantKnowledgeWriteRepository.observeAllCultivarOverrides(),
                rotationGroupRepository.observeAvailableGroupsForGarden(gardenId),
                displayPreferencesRepository.preferences
                    .map { it.includeExperimentalRules }
                    .distinctUntilChanged(),
            ) { _ ->
                seq.incrementAndGet()
            }.debounce { tick -> if (tick == 1L) 0L else EVALUATION_TRIGGER_DEBOUNCE_MS }
                .collect { emit(it) }
        }

    private data class SingleSpaceContext(
        val batch: PlantKnowledgeBatch,
        val context: GardenContextInput,
    )

    private suspend fun prepareSingleSpaceContext(
        gardenId: String,
        growingSpaceId: String,
        targetMonth: Int?,
    ): SingleSpaceContext? {
        val garden = gardenRepository.getGarden(gardenId) ?: return null
        val space = growingSpaceRepository.getGrowingSpace(growingSpaceId) ?: return null
        val batch = fetchPlantKnowledge(gardenId)
        val shared = fetchSharedGardenContext(gardenId)
        val historyInSpace = plantInstanceHistoryRepository.getHistoryForSpace(space.id)
        val allSpaces =
            growingSpaceRepository
                .observeGrowingSpacesInGarden(gardenId)
                .first()
                .filter { it.status == RecordStatus.ACTIVE }
        val context =
            shared.toInput(
                garden = garden,
                space = space,
                nowMillis = clock.nowMillis(),
                historyInSpace = historyInSpace,
                batch = batch,
                targetMonth = targetMonth,
                allSpacesInGarden = allSpaces,
            )
        return SingleSpaceContext(batch = batch, context = context)
    }

    suspend operator fun invoke(
        gardenId: String,
        growingSpaceId: String,
        targetMonth: Int? = null,
    ): SpaceEvaluationReport? {
        val prepared = prepareSingleSpaceContext(gardenId, growingSpaceId, targetMonth) ?: return null
        return withContext(computeDispatcher) {
            val bundles = buildBundles(prepared.batch)
            engine.evaluateSpace(prepared.context, bundles)
        }
    }

    suspend fun evaluatePlantCultivarInSpace(
        gardenId: String,
        growingSpaceId: String,
        plantId: String,
        cultivarId: String,
        targetMonth: Int? = null,
    ): PlantRecommendationEvaluation? {
        val prepared = prepareSingleSpaceContext(gardenId, growingSpaceId, targetMonth) ?: return null
        val targetPlant = prepared.batch.plants.firstOrNull { it.id == plantId } ?: return null
        return withContext(computeDispatcher) {
            val targetBundle = buildBundleForPlant(prepared.batch, targetPlant)
            engine.evaluateForCultivar(prepared.context, targetBundle, cultivarId)
        }
    }

    suspend fun evaluatePlantAcrossSpaces(
        gardenId: String,
        plantId: String,
        targetMonth: Int? = null,
    ): List<SpacePlantEvaluation> {
        val garden = gardenRepository.getGarden(gardenId) ?: return emptyList()
        val activeSpaces =
            growingSpaceRepository
                .observeGrowingSpacesInGarden(gardenId)
                .first()
                .filter { it.status == RecordStatus.ACTIVE }
        if (activeSpaces.isEmpty()) return emptyList()

        val batch = fetchPlantKnowledge(gardenId)
        val targetPlant = batch.plants.firstOrNull { it.id == plantId } ?: return emptyList()
        val targetBundle = withContext(computeDispatcher) { buildBundleForPlant(batch, targetPlant) }
        val shared = fetchSharedGardenContext(gardenId)
        val nowMillis = clock.nowMillis()

        return coroutineScope {
            activeSpaces
                .map { space ->
                    async {
                        val history = plantInstanceHistoryRepository.getHistoryForSpace(space.id)
                        val context =
                            shared.toInput(
                                garden = garden,
                                space = space,
                                nowMillis = nowMillis,
                                historyInSpace = history,
                                batch = batch,
                                targetMonth = targetMonth,
                                allSpacesInGarden = activeSpaces,
                            )
                        val report =
                            withContext(computeDispatcher) {
                                engine.evaluateSpace(context, listOf(targetBundle))
                            }
                        val evaluation = report.evaluations.single()
                        SpacePlantEvaluation(space = space, evaluation = evaluation, spaceCondition = report.spaceCondition)
                    }
                }.awaitAll()
                .sortedWith(
                    compareBy<SpacePlantEvaluation>(
                        { statusRank(it.evaluation.status) },
                        { it.space.name.lowercase() },
                    ),
                )
        }
    }

    private suspend fun fetchPlantKnowledge(gardenId: String): PlantKnowledgeBatch =
        coroutineScope {
            val allPlantsDeferred = async { plantRepository.observePlants().first() }
            val groupsDeferred =
                async {
                    rotationGroupRepository.observeAvailableGroupsForGarden(gardenId).first().associateBy { it.id }
                }
            val multiDeferred = async { plantRepository.getAllMultiValues().groupBy { it.plantId } }
            val allCultivarsDeferred = async { plantRepository.getAllCultivars() }
            val overridesDeferred = async { plantKnowledgeWriteRepository.getAllCultivarOverrides().associateBy { it.cultivarId } }
            val numericDeferred = async { plantRepository.getAllNumericFacts().groupBy { it.plantId } }
            val temporalDeferred = async { plantRepository.getAllTemporalFacts().groupBy { it.plantId } }
            val relDeferred = async { plantRepository.getAllRelationships().groupBy { it.plantId } }
            val probRelDeferred = async { plantRepository.getAllProblemRelationships().groupBy { it.plantId } }

            val allPlants = allPlantsDeferred.await()
            val catalogPlants =
                allPlants.filter {
                    it.status == RecordStatus.ACTIVE && it.isCatalogVisible()
                }
            val numericFactsByPlant = numericDeferred.await()
            val overridesByCultivar = overridesDeferred.await()
            val customOrImported = catalogPlants.count { it.dataOrigin != DataOrigin.BUILT_IN }
            val knowledgeVersion =
                if (customOrImported == 0 && overridesByCultivar.isEmpty()) {
                    PLANT_KNOWLEDGE_VERSION
                } else {
                    "catalog_${catalogPlants.size}p_${customOrImported}u_${overridesByCultivar.size}o"
                }
            val spacingCmByPlantId =
                buildMap(numericFactsByPlant.size) {
                    for ((plantId, facts) in numericFactsByPlant) {
                        facts
                            .firstOrNull { it.factKind == PlantNumericFactKind.SPACING }
                            ?.let(BedCapacityCalculator::resolvePrimaryFactCentimetres)
                            ?.let { put(plantId, it) }
                    }
                }

            val allCultivars = allCultivarsDeferred.await()
            val visibleCultivarsByPlant =
                allCultivars
                    .filter { it.isCatalogVisible() }
                    .groupBy { it.plantId }
            val cultivarsById = allCultivars.associateBy { it.id }

            PlantKnowledgeBatch(
                plants = catalogPlants,
                plantsById = allPlants.associateBy { it.id },
                rotationGroupsById = groupsDeferred.await(),
                multiValuesByPlant = multiDeferred.await(),
                cultivarsByPlant = visibleCultivarsByPlant,
                cultivarsById = cultivarsById,
                cultivarOverridesById = overridesByCultivar,
                numericFactsByPlant = numericFactsByPlant,
                temporalFactsByPlant = temporalDeferred.await(),
                relationshipsByPlant = relDeferred.await(),
                problemRelationshipsByPlant = probRelDeferred.await(),
                spacingCmByPlantId = spacingCmByPlantId,
                knowledgeVersion = knowledgeVersion,
            )
        }

    private fun buildBundles(batch: PlantKnowledgeBatch): List<PlantKnowledgeBundle> =
        batch.plants.map { plant -> buildBundleForPlant(batch, plant) }

    private fun buildBundleForPlant(
        batch: PlantKnowledgeBatch,
        plant: Plant,
    ): PlantKnowledgeBundle {
        val mvs = batch.multiValuesByPlant[plant.id].orEmpty()
        val cultivars = batch.cultivarsByPlant[plant.id].orEmpty()
        val overrides =
            buildMap(cultivars.size) {
                for (cv in cultivars) {
                    batch.cultivarOverridesById[cv.id]?.let { put(cv.id, it) }
                }
            }
        val rotNames =
            mvs.filterIsInstance<PlantMultiValue.Rotation>().mapNotNull {
                batch.rotationGroupsById[it.rotationGroupId]?.name
            }
        return PlantKnowledgeBundle(
            plant = plant,
            cultivars = cultivars,
            cultivarOverrides = overrides,
            numericFacts = batch.numericFactsByPlant[plant.id].orEmpty(),
            temporalFacts = batch.temporalFactsByPlant[plant.id].orEmpty(),
            multiValues = mvs,
            relationships = batch.relationshipsByPlant[plant.id].orEmpty(),
            problemRelationships = batch.problemRelationshipsByPlant[plant.id].orEmpty(),
            rotationGroupNames = rotNames,
        )
    }

    private suspend fun fetchSharedGardenContext(gardenId: String): SharedGardenContext =
        coroutineScope {
            val instancesDeferred =
                async {
                    plantInstanceRepository.observePlantInstancesInGarden(gardenId, includeArchived = true).first()
                }
            val measurementsDeferred = async { measurementRepository.observeMeasurementsInGarden(gardenId).first() }
            val observationsDeferred = async { observationRepository.observeObservationsInGarden(gardenId).first() }
            val soilDeferred = async { soilRecordRepository.observeSoilRecordsInGarden(gardenId).first() }
            val harvestsDeferred = async { harvestRepository.observeHarvestsInGarden(gardenId).first() }
            val lossesDeferred = async { harvestLossRepository.observeHarvestLossesInGarden(gardenId).first() }
            val problemsDeferred = async { problemRepository.observeProblemsInGarden(gardenId).first() }
            val objectsDeferred = async { spatialObjectRepository.observeSpatialObjectsInGarden(gardenId).first() }
            val prefsDeferred = async { gardenPreferenceRepository.getPreferences(gardenId) }
            val favPrefsDeferred =
                async {
                    gardenPreferenceRepository.getPlantPreferences(gardenId, GardenPlantPreferenceKind.FAVOURITE)
                }
            val avoidPrefsDeferred =
                async {
                    gardenPreferenceRepository.getPlantPreferences(gardenId, GardenPlantPreferenceKind.AVOID)
                }
            val activitiesDeferred = async { activityRepository.observeActivitiesInGarden(gardenId).first() }
            val experimentsDeferred = async { experimentRepository.observeExperimentsInGarden(gardenId).first() }
            val experimentLinksDeferred = async { experimentRepository.observeLinksInGarden(gardenId).first() }
            val recommendationsDeferred = async { recommendationRepository.observeRecommendationsInGarden(gardenId).first() }
            val decisionsDeferred = async { userDecisionRepository.observeUserDecisionsInGarden(gardenId).first() }
            val displayPrefsDeferred = async { displayPreferencesRepository.preferences.first() }
            val experiments = experimentsDeferred.await()
            val links = experimentLinksDeferred.await().groupBy { it.experimentId }

            SharedGardenContext(
                plantInstances = instancesDeferred.await(),
                measurements = measurementsDeferred.await(),
                observations = observationsDeferred.await(),
                soilRecords = soilDeferred.await(),
                harvests = harvestsDeferred.await(),
                harvestLosses = lossesDeferred.await(),
                problems = problemsDeferred.await(),
                spatialObjects = objectsDeferred.await(),
                preferences = prefsDeferred.await(),
                plantPreferences = favPrefsDeferred.await() + avoidPrefsDeferred.await(),
                activities = activitiesDeferred.await(),
                experiments = experiments,
                experimentLinks = links,
                recommendations = recommendationsDeferred.await(),
                userDecisions = decisionsDeferred.await(),
                includeExperimentalRules = displayPrefsDeferred.await().includeExperimentalRules,
            )
        }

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

    private class SharedGardenContext(
        val plantInstances: List<PlantInstance>,
        val measurements: List<Measurement>,
        val observations: List<Observation>,
        val soilRecords: List<SoilRecord>,
        val harvests: List<Harvest>,
        val harvestLosses: List<HarvestLoss>,
        val problems: List<Problem>,
        val spatialObjects: List<SpatialObject>,
        val preferences: List<GardenPreference>,
        val plantPreferences: List<GardenPlantPreference>,
        val activities: List<Activity>,
        val experiments: List<Experiment>,
        val experimentLinks: Map<String, List<ExperimentLink>>,
        val recommendations: List<Recommendation>,
        val userDecisions: List<UserDecision>,
        val includeExperimentalRules: Boolean,
    ) {
        fun toInput(
            garden: Garden,
            space: GrowingSpace,
            nowMillis: Long,
            historyInSpace: List<PlantInstanceHistory>,
            batch: PlantKnowledgeBatch,
            targetMonth: Int?,
            allSpacesInGarden: List<GrowingSpace> = emptyList(),
        ): GardenContextInput {
            val spaceContextTag = "growing_space:${space.id}"
            val spaceRecs =
                recommendations.filter {
                    it.subjectType == RecommendationSubjectType.PLANT &&
                        (it.context == spaceContextTag || it.context.isNullOrBlank())
                }
            val latestRecsByPlant =
                spaceRecs
                    .groupBy { it.subjectId }
                    .mapValues { (_, list) -> list.maxBy { it.createdAt } }
            val recIdToPlantId = spaceRecs.associate { it.id to it.subjectId }
            val latestDecisionsByPlant =
                userDecisions
                    .mapNotNull { dec ->
                        val plantId = dec.recommendationId?.let { recIdToPlantId[it] } ?: return@mapNotNull null
                        plantId to dec
                    }.groupBy({ it.first }, { it.second })
                    .mapValues { (_, list) -> list.maxBy { it.decidedAt } }

            return GardenContextInput(
                garden = garden,
                space = space,
                nowMillis = nowMillis,
                measurements = measurements,
                observations = observations,
                soilRecords = soilRecords,
                plantInstances = plantInstances,
                plantHistoryInSpace = historyInSpace,
                allPlantsById = batch.plantsById,
                multiValuesByPlantId = batch.multiValuesByPlant,
                rotationGroupsById = batch.rotationGroupsById,
                spacingCmByPlantId = batch.spacingCmByPlantId,
                harvests = harvests,
                harvestLosses = harvestLosses,
                problems = problems,
                spatialObjects = spatialObjects,
                preferences = preferences,
                plantPreferences = plantPreferences,
                targetMonth = targetMonth,
                activities = activities,
                experiments = experiments,
                experimentLinks = experimentLinks,
                knowledgeVersion = batch.knowledgeVersion,
                latestDecisionsByPlantId = latestDecisionsByPlant,
                latestRecommendationsByPlantId = latestRecsByPlant,
                includeExperimentalRules = includeExperimentalRules,
                numericFactsByPlantId = batch.numericFactsByPlant,
                cultivarsById = batch.cultivarsById,
                cultivarOverridesById = batch.cultivarOverridesById,
                relationshipsByPlantId = batch.relationshipsByPlant,
                allSpacesInGarden = allSpacesInGarden,
                temporalFactsByPlantId = batch.temporalFactsByPlant,
            )
        }
    }

    private data class PlantKnowledgeBatch(
        val plants: List<Plant>,
        val plantsById: Map<String, Plant>,
        val rotationGroupsById: Map<String, RotationGroup>,
        val multiValuesByPlant: Map<String, List<PlantMultiValue>>,
        val cultivarsByPlant: Map<String, List<Cultivar>>,
        val cultivarsById: Map<String, Cultivar>,
        val cultivarOverridesById: Map<String, CultivarTraitOverride>,
        val numericFactsByPlant: Map<String, List<PlantNumericFact>>,
        val temporalFactsByPlant: Map<String, List<PlantTemporalFact>>,
        val relationshipsByPlant: Map<String, List<PlantRelationship>>,
        val problemRelationshipsByPlant: Map<String, List<PlantProblemRelationship>>,
        val spacingCmByPlantId: Map<String, Double>,
        val knowledgeVersion: String,
    )

    private companion object {
        const val EVALUATION_TRIGGER_DEBOUNCE_MS = 100L
        const val RANK_MARGINAL = 3
        const val RANK_INSUFFICIENT = 4
        const val RANK_NOT_REC = 5
        const val RANK_UNSUITABLE = 6
        const val RANK_EXPIRED = 7
    }
}
