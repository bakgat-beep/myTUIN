package com.mytuin.gardenplanner.domain.usecases.transfer

import com.mytuin.gardenplanner.domain.database.TransactionRunner
import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.ExperimentLink
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GardenPlantPreference
import com.mytuin.gardenplanner.domain.model.garden.GardenPreference
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpaceHistory
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.HarvestLoss
import com.mytuin.gardenplanner.domain.model.garden.InboxItem
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlanTarget
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.PlantInstanceHistory
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.garden.ProblemObservation
import com.mytuin.gardenplanner.domain.model.garden.SoilRecord
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.model.garden.SpatialObjectHistory
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantAlias
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.PlantNote
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.model.plant.PlantProblemRelationship
import com.mytuin.gardenplanner.domain.model.plant.PlantRelationship
import com.mytuin.gardenplanner.domain.model.plant.PlantSource
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.model.plant.RotationGroup
import com.mytuin.gardenplanner.domain.model.recommendation.Recommendation
import com.mytuin.gardenplanner.domain.model.recommendation.RecommendationEvidence
import com.mytuin.gardenplanner.domain.model.recommendation.RecommendationFactor
import com.mytuin.gardenplanner.domain.model.recommendation.UserDecision
import com.mytuin.gardenplanner.domain.repository.ActivityRepository
import com.mytuin.gardenplanner.domain.repository.AreaRepository
import com.mytuin.gardenplanner.domain.repository.ExperimentRepository
import com.mytuin.gardenplanner.domain.repository.GardenPreferenceRepository
import com.mytuin.gardenplanner.domain.repository.GardenRepository
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceHistoryRepository
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.repository.HarvestLossRepository
import com.mytuin.gardenplanner.domain.repository.HarvestRepository
import com.mytuin.gardenplanner.domain.repository.InboxItemRepository
import com.mytuin.gardenplanner.domain.repository.MeasurementRepository
import com.mytuin.gardenplanner.domain.repository.ObservationRepository
import com.mytuin.gardenplanner.domain.repository.PlanRepository
import com.mytuin.gardenplanner.domain.repository.PlantInstanceHistoryRepository
import com.mytuin.gardenplanner.domain.repository.PlantInstanceRepository
import com.mytuin.gardenplanner.domain.repository.PlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.repository.ProblemRepository
import com.mytuin.gardenplanner.domain.repository.RecommendationRepository
import com.mytuin.gardenplanner.domain.repository.RotationGroupRepository
import com.mytuin.gardenplanner.domain.repository.SoilRecordRepository
import com.mytuin.gardenplanner.domain.repository.SourceRepository
import com.mytuin.gardenplanner.domain.repository.SpatialObjectHistoryRepository
import com.mytuin.gardenplanner.domain.repository.SpatialObjectRepository
import com.mytuin.gardenplanner.domain.repository.UserDecisionRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.transfer.BackupSection
import com.mytuin.gardenplanner.domain.transfer.GardenBackupBundle
import com.mytuin.gardenplanner.domain.transfer.GardenBackupSerializer
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.GardenPlantPreferenceKind
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.RotationGroupType
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull

@Suppress("LongParameterList")
class ExportGardenBackup
    @Inject
    constructor(
        private val gardenRepository: GardenRepository,
        private val preferenceRepository: GardenPreferenceRepository,
        private val areaRepository: AreaRepository,
        private val growingSpaceRepository: GrowingSpaceRepository,
        private val growingSpaceHistoryRepository: GrowingSpaceHistoryRepository,
        private val spatialObjectRepository: SpatialObjectRepository,
        private val spatialObjectHistoryRepository: SpatialObjectHistoryRepository,
        private val plantInstanceRepository: PlantInstanceRepository,
        private val plantInstanceHistoryRepository: PlantInstanceHistoryRepository,
        private val plantRepository: PlantRepository,
        private val plantKnowledgeWriteRepository: PlantKnowledgeWriteRepository,
        private val soilRecordRepository: SoilRecordRepository,
        private val measurementRepository: MeasurementRepository,
        private val observationRepository: ObservationRepository,
        private val activityRepository: ActivityRepository,
        private val harvestRepository: HarvestRepository,
        private val harvestLossRepository: HarvestLossRepository,
        private val problemRepository: ProblemRepository,
        private val planRepository: PlanRepository,
        private val recommendationRepository: RecommendationRepository,
        private val userDecisionRepository: UserDecisionRepository,
        private val inboxItemRepository: InboxItemRepository,
        private val experimentRepository: ExperimentRepository,
        private val sourceRepository: SourceRepository,
        private val rotationGroupRepository: RotationGroupRepository,
        private val clock: Clock,
        private val transactionRunner: TransactionRunner,
    ) {
        suspend operator fun invoke(
            gardenId: String,
            sections: Set<BackupSection> = BackupSection.entries.toSet(),
        ): Result<Pair<GardenBackupBundle, String>> {
            val bundle =
                transactionRunner.runInTransaction {
                    val garden =
                        gardenRepository.getGarden(gardenId) ?: return@runInTransaction null
                    collectBundle(garden, sections)
                } ?: return Result.failure(IllegalArgumentException("Garden not found: $gardenId"))
            val json = GardenBackupSerializer.serialize(bundle)
            return Result.success(bundle to json)
        }

        private suspend fun collectBundle(
            garden: Garden,
            sections: Set<BackupSection>,
        ): GardenBackupBundle =
            coroutineScope {
                val gId = garden.id
                val prefsDeferred = async { collectPreferences(gId, BackupSection.PREFERENCES in sections) }
                val spatialDeferred = async { collectSpatial(gId, BackupSection.SPATIAL_LAYOUT in sections) }
                val plantsDeferred = async { collectPlants(gId, BackupSection.PLANTS in sections) }
                val recordsDeferred = async { collectRecords(gId, BackupSection.RECORDS_AND_SOIL in sections) }
                val planningDeferred = async { collectPlanning(gId, BackupSection.PLANS_AND_DECISIONS in sections) }

                val prefs = prefsDeferred.await()
                val spatial = spatialDeferred.await()
                val plants = plantsDeferred.await()
                val records = recordsDeferred.await()
                val planning = planningDeferred.await()

                val customKnowledgeDeferred =
                    async {
                        collectCustomPlantKnowledge(
                            gardenId = gId,
                            instances = plants.instances,
                            plantPrefs = prefs.second,
                            planTargets = planning.targets,
                            includeAllCustomCatalog = BackupSection.PLANTS in sections,
                        )
                    }
                val customKnowledge = customKnowledgeDeferred.await()
                val resolvedRecords =
                    if (BackupSection.RECORDS_AND_SOIL in sections) {
                        includeReferencedCatalogProblems(records, customKnowledge.problemRelationships)
                    } else {
                        records
                    }
                val sources =
                    collectSources(
                        measurements = resolvedRecords.measurements,
                        evidence = planning.evidence,
                        customKnowledge = customKnowledge,
                    )

                assembleBundle(
                    garden = garden,
                    sections = sections,
                    prefs = prefs,
                    spatial = spatial,
                    plants = plants,
                    records = resolvedRecords,
                    planning = planning,
                    sources = sources,
                    customKnowledge = customKnowledge,
                )
            }

        @Suppress("LongParameterList")
        private fun assembleBundle(
            garden: Garden,
            sections: Set<BackupSection>,
            prefs: Pair<List<GardenPreference>, List<GardenPlantPreference>>,
            spatial: SpatialBackupSlice,
            plants: PlantsBackupSlice,
            records: RecordsBackupSlice,
            planning: PlanningBackupSlice,
            sources: List<Source>,
            customKnowledge: CustomPlantBackupSlice,
        ): GardenBackupBundle {
            val isComplete = sections.containsAll(BackupSection.entries)
            val warning = if (isComplete) null else "Partial selective export — missing sections will not be included in backup."
            return GardenBackupBundle(
                isComplete = isComplete,
                exportedAt = clock.nowMillis(),
                includedSections = sections,
                warningNote = warning,
                garden = garden,
                preferences = prefs.first,
                plantPreferences = prefs.second,
                areas = spatial.areas,
                growingSpaces = spatial.spaces,
                spatialObjects = spatial.objects,
                plantInstances = plants.instances,
                soilRecords = records.soilRecords,
                measurements = records.measurements,
                observations = records.observations,
                activities = records.activities,
                harvests = records.harvests,
                harvestLosses = records.losses,
                problems = records.problems,
                plans = planning.plans,
                planTargets = planning.targets,
                recommendations = planning.recommendations,
                recommendationFactors = planning.factors,
                recommendationEvidence = planning.evidence,
                userDecisions = planning.decisions,
                inboxItems = planning.inboxItems,
                experiments = records.experiments,
                sources = sources,
                growingSpaceHistory = spatial.spaceHistory,
                spatialObjectHistory = spatial.objectHistory,
                plantInstanceHistory = plants.history,
                problemObservations = records.problemObservations,
                experimentLinks = records.experimentLinks,
                customPlants = customKnowledge.plants,
                customPlantAliases = customKnowledge.aliases,
                customCultivars = customKnowledge.cultivars,
                customCultivarOverrides = customKnowledge.overrides,
                customPlantMultiValues = customKnowledge.multiValues,
                customPlantNumericFacts = customKnowledge.numericFacts,
                customPlantTemporalFacts = customKnowledge.temporalFacts,
                customPlantNotes = customKnowledge.notes,
                customRotationGroups = customKnowledge.rotationGroups,
                customPlantRelationships = customKnowledge.relationships,
                customPlantProblemRelationships = customKnowledge.problemRelationships,
                customPlantSources = customKnowledge.plantSources,
            )
        }

        private suspend fun collectPreferences(
            gardenId: String,
            included: Boolean,
        ): Pair<List<GardenPreference>, List<GardenPlantPreference>> {
            if (!included) return emptyList<GardenPreference>() to emptyList()
            val prefs = preferenceRepository.getPreferences(gardenId)
            val plantPrefs =
                preferenceRepository.getPlantPreferences(gardenId, GardenPlantPreferenceKind.FAVOURITE) +
                    preferenceRepository.getPlantPreferences(gardenId, GardenPlantPreferenceKind.AVOID)
            return prefs to plantPrefs
        }

        private suspend fun collectSpatial(
            gardenId: String,
            included: Boolean,
        ): SpatialBackupSlice {
            if (!included) return SpatialBackupSlice()
            return coroutineScope {
                val areasDeferred = async { areaRepository.observeAreasInGarden(gardenId, includeArchived = true).firstOrNull().orEmpty() }
                val spacesDeferred =
                    async { growingSpaceRepository.observeGrowingSpacesInGarden(gardenId, includeArchived = true).firstOrNull().orEmpty() }
                val objectsDeferred =
                    async {
                        spatialObjectRepository.observeSpatialObjectsInGarden(gardenId, includeArchived = true).firstOrNull().orEmpty()
                    }
                val spaces = spacesDeferred.await()
                val objects = objectsDeferred.await()
                val spaceHistoryDeferred = async { flattenAsync(spaces) { growingSpaceHistoryRepository.getHistoryForSpace(it.id) } }
                val objectHistoryDeferred = async { flattenAsync(objects) { spatialObjectHistoryRepository.getHistoryForObject(it.id) } }
                SpatialBackupSlice(
                    areas = areasDeferred.await(),
                    spaces = spaces,
                    objects = objects,
                    spaceHistory = spaceHistoryDeferred.await(),
                    objectHistory = objectHistoryDeferred.await(),
                )
            }
        }

        private suspend fun collectPlants(
            gardenId: String,
            included: Boolean,
        ): PlantsBackupSlice {
            if (!included) return PlantsBackupSlice()
            return coroutineScope {
                val instances =
                    plantInstanceRepository.observePlantInstancesInGarden(gardenId, includeArchived = true).firstOrNull().orEmpty()
                val history = flattenAsync(instances) { plantInstanceHistoryRepository.getHistoryFor(it.id) }
                PlantsBackupSlice(instances = instances, history = history)
            }
        }

        private suspend fun collectRecords(
            gardenId: String,
            included: Boolean,
        ): RecordsBackupSlice {
            if (!included) return RecordsBackupSlice()
            return coroutineScope {
                val problemsDeferred = async { problemRepository.observeProblemsInGarden(gardenId, true).firstOrNull().orEmpty() }
                val experimentsDeferred = async { experimentRepository.observeExperimentsInGarden(gardenId).firstOrNull().orEmpty() }
                val soilDeferred = async { soilRecordRepository.observeSoilRecordsInGarden(gardenId, true).firstOrNull().orEmpty() }
                val measDeferred = async { measurementRepository.observeMeasurementsInGarden(gardenId).firstOrNull().orEmpty() }
                val obsDeferred = async { observationRepository.observeObservationsInGarden(gardenId, true).firstOrNull().orEmpty() }
                val actDeferred = async { activityRepository.observeActivitiesInGarden(gardenId, true).firstOrNull().orEmpty() }
                val harvDeferred = async { harvestRepository.observeHarvestsInGarden(gardenId, true).firstOrNull().orEmpty() }
                val lossDeferred = async { harvestLossRepository.observeHarvestLossesInGarden(gardenId).firstOrNull().orEmpty() }

                val problems = problemsDeferred.await()
                val experiments = experimentsDeferred.await()
                val problemObsDeferred =
                    async {
                        flattenAsync(problems) {
                            problemRepository.observeLinkedObservations(it.id).firstOrNull().orEmpty()
                        }
                    }
                val expLinksDeferred =
                    async {
                        flattenAsync(experiments) {
                            experimentRepository.observeLinksForExperiment(it.id).firstOrNull().orEmpty()
                        }
                    }
                RecordsBackupSlice(
                    soilRecords = soilDeferred.await(),
                    measurements = measDeferred.await(),
                    observations = obsDeferred.await(),
                    activities = actDeferred.await(),
                    harvests = harvDeferred.await(),
                    losses = lossDeferred.await(),
                    problems = problems,
                    experiments = experiments,
                    problemObservations = problemObsDeferred.await(),
                    experimentLinks = expLinksDeferred.await(),
                )
            }
        }

        private suspend fun collectPlanning(
            gardenId: String,
            included: Boolean,
        ): PlanningBackupSlice {
            if (!included) return PlanningBackupSlice()
            return coroutineScope {
                val plansDeferred = async { planRepository.observePlansInGarden(gardenId, true).firstOrNull().orEmpty() }
                val recsDeferred = async { recommendationRepository.observeRecommendationsInGarden(gardenId).firstOrNull().orEmpty() }
                val decisionsDeferred = async { userDecisionRepository.observeUserDecisionsInGarden(gardenId).firstOrNull().orEmpty() }
                val inboxDeferred = async { inboxItemRepository.observeInboxItemsInGarden(gardenId, true).firstOrNull().orEmpty() }

                val plans = plansDeferred.await()
                val recs = recsDeferred.await()
                val targetsDeferred = async { flattenAsync(plans) { planRepository.observeTargetsForPlan(it.id).firstOrNull().orEmpty() } }
                val factorsDeferred =
                    async {
                        flattenAsync(recs) {
                            recommendationRepository.observeFactorsForRecommendation(it.id).firstOrNull().orEmpty()
                        }
                    }
                val evidenceDeferred =
                    async {
                        flattenAsync(recs) {
                            recommendationRepository.observeEvidenceForRecommendation(it.id).firstOrNull().orEmpty()
                        }
                    }

                PlanningBackupSlice(
                    plans = plans,
                    targets = targetsDeferred.await(),
                    recommendations = recs,
                    factors = factorsDeferred.await(),
                    evidence = evidenceDeferred.await(),
                    decisions = decisionsDeferred.await(),
                    inboxItems = inboxDeferred.await(),
                )
            }
        }

        private suspend fun <T, R> flattenAsync(
            items: List<T>,
            loader: suspend (T) -> List<R>,
        ): List<R> {
            if (items.isEmpty()) return emptyList()
            val result = ArrayList<R>(items.size)
            for (item in items) {
                result.addAll(loader(item))
            }
            return result
        }

        private suspend fun includeReferencedCatalogProblems(
            records: RecordsBackupSlice,
            problemRelationships: List<PlantProblemRelationship>,
        ): RecordsBackupSlice {
            if (problemRelationships.isEmpty()) return records
            val existingIds = records.problems.mapTo(HashSet()) { it.id }
            val extraProblems =
                problemRelationships
                    .map { it.problemId }
                    .distinct()
                    .filter { it !in existingIds }
                    .mapNotNull { problemId ->
                        problemRepository.getProblem(problemId)?.takeIf { it.recordStatus == RecordStatus.ARCHIVED }
                    }
            return if (extraProblems.isEmpty()) records else records.copy(problems = records.problems + extraProblems)
        }

        private suspend fun collectSources(
            measurements: List<Measurement>,
            evidence: List<RecommendationEvidence>,
            customKnowledge: CustomPlantBackupSlice,
        ): List<Source> {
            val sourceIds =
                buildSet {
                    measurements.mapNotNullTo(this) { it.sourceId }
                    evidence
                        .filter { it.sourceType == RecommendationEvidenceSourceType.SOURCE }
                        .mapTo(this) { it.sourceId }
                    customKnowledge.plantSources.mapTo(this) { it.sourceId }
                    customKnowledge.relationships.mapNotNullTo(this) { it.sourceId }
                    customKnowledge.problemRelationships.mapNotNullTo(this) { it.sourceId }
                }
            if (sourceIds.isEmpty()) return emptyList()
            return sourceIds.mapNotNull { sourceRepository.getSource(it) }
        }

        private suspend fun collectCustomPlantKnowledge(
            gardenId: String,
            instances: List<PlantInstance>,
            plantPrefs: List<GardenPlantPreference>,
            planTargets: List<PlanTarget>,
            includeAllCustomCatalog: Boolean,
        ): CustomPlantBackupSlice {
            val allGroups = rotationGroupRepository.getAllGroups()
            val gardenRotationGroups =
                allGroups.filter { it.groupType == RotationGroupType.USER_DEFINED && it.gardenId == gardenId }
            val refPlantIds =
                (
                    instances.map { it.plantId } +
                        plantPrefs.map { it.plantId } +
                        planTargets.filter { it.targetType == PlanTargetType.PLANT }.map { it.targetId }
                ).toMutableSet()
            val refCultivarIds =
                (
                    instances.mapNotNull { it.cultivarId } +
                        planTargets.filter { it.targetType == PlanTargetType.CULTIVAR }.map { it.targetId }
                ).toSet()
            if (!includeAllCustomCatalog && refPlantIds.isEmpty() && refCultivarIds.isEmpty()) {
                return CustomPlantBackupSlice(rotationGroups = gardenRotationGroups)
            }

            val allCultivars = plantRepository.getAllCultivars()
            allCultivars
                .filter { it.id in refCultivarIds }
                .forEach { refPlantIds += it.plantId }

            val customPlants =
                plantRepository
                    .observePlants()
                    .first()
                    .filter {
                        it.dataOrigin != DataOrigin.BUILT_IN && (includeAllCustomCatalog || it.id in refPlantIds)
                    }
            return buildCustomPlantSlice(
                gardenId = gardenId,
                customPlants = customPlants,
                allCultivars = allCultivars,
                allGroups = allGroups,
                refCultivarIds = refCultivarIds,
                includeAllCustomCatalog = includeAllCustomCatalog,
            )
        }

        @Suppress("LongParameterList")
        private suspend fun buildCustomPlantSlice(
            gardenId: String,
            customPlants: List<com.mytuin.gardenplanner.domain.model.plant.Plant>,
            allCultivars: List<com.mytuin.gardenplanner.domain.model.plant.Cultivar>,
            allGroups: List<com.mytuin.gardenplanner.domain.model.plant.RotationGroup>,
            refCultivarIds: Set<String>,
            includeAllCustomCatalog: Boolean,
        ): CustomPlantBackupSlice {
            val customPlantIds = customPlants.mapTo(HashSet()) { it.id }
            val customCultivars =
                allCultivars.filter {
                    it.plantId in customPlantIds ||
                        (
                            it.dataOrigin != DataOrigin.BUILT_IN &&
                                (includeAllCustomCatalog || it.id in refCultivarIds)
                        )
                }
            val cultivarIds = customCultivars.mapTo(HashSet()) { it.id }
            val multiValues =
                if (customPlantIds.isEmpty()) {
                    emptyList()
                } else {
                    plantRepository.getAllMultiValues().filter { it.plantId in customPlantIds }
                }
            val referencedGroupIds = multiValues.filterIsInstance<PlantMultiValue.Rotation>().mapTo(HashSet()) { it.rotationGroupId }
            val customRotationGroups =
                allGroups.filter {
                    it.groupType == RotationGroupType.USER_DEFINED &&
                        (it.gardenId == gardenId || it.id in referencedGroupIds)
                }
            if (customPlantIds.isEmpty() && cultivarIds.isEmpty()) {
                return CustomPlantBackupSlice(rotationGroups = customRotationGroups)
            }
            val overrides =
                if (cultivarIds.isEmpty()) {
                    emptyList()
                } else {
                    plantKnowledgeWriteRepository.getAllCultivarOverrides().filter { it.cultivarId in cultivarIds }
                }
            if (customPlantIds.isEmpty()) {
                return CustomPlantBackupSlice(
                    cultivars = customCultivars,
                    overrides = overrides,
                    rotationGroups = customRotationGroups,
                )
            }
            return CustomPlantBackupSlice(
                plants = customPlants,
                aliases = plantKnowledgeWriteRepository.getAllAliases().filter { it.plantId in customPlantIds },
                cultivars = customCultivars,
                overrides = overrides,
                multiValues = multiValues,
                numericFacts = plantRepository.getAllNumericFacts().filter { it.plantId in customPlantIds },
                temporalFacts = plantRepository.getAllTemporalFacts().filter { it.plantId in customPlantIds },
                notes = plantKnowledgeWriteRepository.getAllNotes().filter { it.plantId in customPlantIds },
                rotationGroups = customRotationGroups,
                relationships = plantRepository.getAllRelationships().filter { it.plantId in customPlantIds },
                problemRelationships = plantRepository.getAllProblemRelationships().filter { it.plantId in customPlantIds },
                plantSources = plantKnowledgeWriteRepository.getAllSources().filter { it.plantId in customPlantIds },
            )
        }

        private data class CustomPlantBackupSlice(
            val plants: List<Plant> = emptyList(),
            val aliases: List<PlantAlias> = emptyList(),
            val cultivars: List<Cultivar> = emptyList(),
            val overrides: List<CultivarTraitOverride> = emptyList(),
            val multiValues: List<PlantMultiValue> = emptyList(),
            val numericFacts: List<PlantNumericFact> = emptyList(),
            val temporalFacts: List<PlantTemporalFact> = emptyList(),
            val notes: List<PlantNote> = emptyList(),
            val rotationGroups: List<RotationGroup> = emptyList(),
            val relationships: List<PlantRelationship> = emptyList(),
            val problemRelationships: List<PlantProblemRelationship> = emptyList(),
            val plantSources: List<PlantSource> = emptyList(),
        )

        private data class SpatialBackupSlice(
            val areas: List<Area> = emptyList(),
            val spaces: List<GrowingSpace> = emptyList(),
            val objects: List<SpatialObject> = emptyList(),
            val spaceHistory: List<GrowingSpaceHistory> = emptyList(),
            val objectHistory: List<SpatialObjectHistory> = emptyList(),
        )

        private data class PlantsBackupSlice(
            val instances: List<PlantInstance> = emptyList(),
            val history: List<PlantInstanceHistory> = emptyList(),
        )

        private data class RecordsBackupSlice(
            val soilRecords: List<SoilRecord> = emptyList(),
            val measurements: List<Measurement> = emptyList(),
            val observations: List<Observation> = emptyList(),
            val activities: List<Activity> = emptyList(),
            val harvests: List<Harvest> = emptyList(),
            val losses: List<HarvestLoss> = emptyList(),
            val problems: List<Problem> = emptyList(),
            val experiments: List<Experiment> = emptyList(),
            val problemObservations: List<ProblemObservation> = emptyList(),
            val experimentLinks: List<ExperimentLink> = emptyList(),
        )

        private data class PlanningBackupSlice(
            val plans: List<Plan> = emptyList(),
            val targets: List<PlanTarget> = emptyList(),
            val recommendations: List<Recommendation> = emptyList(),
            val factors: List<RecommendationFactor> = emptyList(),
            val evidence: List<RecommendationEvidence> = emptyList(),
            val decisions: List<UserDecision> = emptyList(),
            val inboxItems: List<InboxItem> = emptyList(),
        )
    }
