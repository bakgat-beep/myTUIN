package com.mytuin.gardenplanner.domain.usecases.transfer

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
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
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
import javax.inject.Inject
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
        private val clock: Clock,
    ) {
        suspend operator fun invoke(
            gardenId: String,
            sections: Set<BackupSection> = BackupSection.entries.toSet(),
        ): Result<Pair<GardenBackupBundle, String>> {
            val garden =
                gardenRepository.getGarden(gardenId) ?: return Result.failure(IllegalArgumentException("Garden not found: $gardenId"))
            val bundle = collectBundle(garden, sections)
            val json = GardenBackupSerializer.serialize(bundle)
            return Result.success(bundle to json)
        }

        private suspend fun collectBundle(
            garden: Garden,
            sections: Set<BackupSection>,
        ): GardenBackupBundle {
            val gId = garden.id
            val isComplete = sections.containsAll(BackupSection.entries)
            val warning = if (isComplete) null else "Partial selective export — missing sections will not be included in backup."
            val prefs = collectPreferences(gId, BackupSection.PREFERENCES in sections)
            val spatial = collectSpatial(gId, BackupSection.SPATIAL_LAYOUT in sections)
            val plants = collectPlants(gId, BackupSection.PLANTS in sections)
            val records = collectRecords(gId, BackupSection.RECORDS_AND_SOIL in sections)
            val planning = collectPlanning(gId, BackupSection.PLANS_AND_DECISIONS in sections)
            val sources = collectSources(records.measurements, planning.evidence)
            val includePlants = BackupSection.PLANTS in sections
            val customKnowledge = collectCustomPlantKnowledge(plants.instances, prefs.second, planning.targets, includePlants)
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
            val areas = areaRepository.observeAreasInGarden(gardenId, includeArchived = true).firstOrNull().orEmpty()
            val spaces = growingSpaceRepository.observeGrowingSpacesInGarden(gardenId, includeArchived = true).firstOrNull().orEmpty()
            val objects = spatialObjectRepository.observeSpatialObjectsInGarden(gardenId, includeArchived = true).firstOrNull().orEmpty()
            val spaceHistory = spaces.flatMap { growingSpaceHistoryRepository.getHistoryForSpace(it.id) }
            val objectHistory = objects.flatMap { spatialObjectHistoryRepository.getHistoryForObject(it.id) }
            return SpatialBackupSlice(
                areas = areas,
                spaces = spaces,
                objects = objects,
                spaceHistory = spaceHistory,
                objectHistory = objectHistory,
            )
        }

        private suspend fun collectPlants(
            gardenId: String,
            included: Boolean,
        ): PlantsBackupSlice {
            if (!included) return PlantsBackupSlice()
            val instances = plantInstanceRepository.observePlantInstancesInGarden(gardenId, includeArchived = true).firstOrNull().orEmpty()
            val history = instances.flatMap { plantInstanceHistoryRepository.getHistoryFor(it.id) }
            return PlantsBackupSlice(instances = instances, history = history)
        }

        private suspend fun collectRecords(
            gardenId: String,
            included: Boolean,
        ): RecordsBackupSlice {
            if (!included) return RecordsBackupSlice()
            val problems = problemRepository.observeProblemsInGarden(gardenId, includeArchived = true).firstOrNull().orEmpty()
            val experiments = experimentRepository.observeExperimentsInGarden(gardenId).firstOrNull().orEmpty()
            val problemObservations =
                problems.flatMap { problemRepository.observeLinkedObservations(it.id).firstOrNull().orEmpty() }
            val experimentLinks =
                experiments.flatMap { experimentRepository.observeLinksForExperiment(it.id).firstOrNull().orEmpty() }
            return RecordsBackupSlice(
                soilRecords = soilRecordRepository.observeSoilRecordsInGarden(gardenId, includeArchived = true).firstOrNull().orEmpty(),
                measurements = measurementRepository.observeMeasurementsInGarden(gardenId).firstOrNull().orEmpty(),
                observations = observationRepository.observeObservationsInGarden(gardenId, includeArchived = true).firstOrNull().orEmpty(),
                activities = activityRepository.observeActivitiesInGarden(gardenId, includeArchived = true).firstOrNull().orEmpty(),
                harvests = harvestRepository.observeHarvestsInGarden(gardenId, includeArchived = true).firstOrNull().orEmpty(),
                losses = harvestLossRepository.observeHarvestLossesInGarden(gardenId).firstOrNull().orEmpty(),
                problems = problems,
                experiments = experiments,
                problemObservations = problemObservations,
                experimentLinks = experimentLinks,
            )
        }

        private suspend fun collectPlanning(
            gardenId: String,
            included: Boolean,
        ): PlanningBackupSlice {
            if (!included) return PlanningBackupSlice()
            val plans = planRepository.observePlansInGarden(gardenId, includeArchived = true).firstOrNull().orEmpty()
            val targets = plans.flatMap { planRepository.observeTargetsForPlan(it.id).firstOrNull().orEmpty() }
            val recs = recommendationRepository.observeRecommendationsInGarden(gardenId).firstOrNull().orEmpty()
            val factors = mutableListOf<RecommendationFactor>()
            val evidence = mutableListOf<RecommendationEvidence>()
            recs.forEach { rec ->
                factors += recommendationRepository.observeFactorsForRecommendation(rec.id).firstOrNull().orEmpty()
                evidence += recommendationRepository.observeEvidenceForRecommendation(rec.id).firstOrNull().orEmpty()
            }
            return PlanningBackupSlice(
                plans = plans,
                targets = targets,
                recommendations = recs,
                factors = factors,
                evidence = evidence,
                decisions = userDecisionRepository.observeUserDecisionsInGarden(gardenId).firstOrNull().orEmpty(),
                inboxItems = inboxItemRepository.observeInboxItemsInGarden(gardenId, includeClosed = true).firstOrNull().orEmpty(),
            )
        }

        private suspend fun collectSources(
            measurements: List<Measurement>,
            evidence: List<RecommendationEvidence>,
        ): List<Source> {
            val sourceIds =
                buildSet {
                    measurements.mapNotNullTo(this) { it.sourceId }
                    evidence
                        .filter { it.sourceType == RecommendationEvidenceSourceType.SOURCE }
                        .mapTo(this) { it.sourceId }
                }
            return sourceIds.mapNotNull { sourceRepository.getSource(it) }
        }

        private suspend fun collectCustomPlantKnowledge(
            instances: List<PlantInstance>,
            plantPrefs: List<GardenPlantPreference>,
            planTargets: List<PlanTarget>,
            includeAllCustomCatalog: Boolean,
        ): CustomPlantBackupSlice {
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
                return CustomPlantBackupSlice()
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
            val overrides = plantKnowledgeWriteRepository.getAllCultivarOverrides().filter { it.cultivarId in cultivarIds }
            val aliases = plantKnowledgeWriteRepository.getAllAliases().filter { it.plantId in customPlantIds }
            val multiValues = plantRepository.getAllMultiValues().filter { it.plantId in customPlantIds }
            val numericFacts = plantRepository.getAllNumericFacts().filter { it.plantId in customPlantIds }
            val temporalFacts = plantRepository.getAllTemporalFacts().filter { it.plantId in customPlantIds }
            val notes = plantKnowledgeWriteRepository.getAllNotes().filter { it.plantId in customPlantIds }

            return CustomPlantBackupSlice(
                plants = customPlants,
                aliases = aliases,
                cultivars = customCultivars,
                overrides = overrides,
                multiValues = multiValues,
                numericFacts = numericFacts,
                temporalFacts = temporalFacts,
                notes = notes,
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
