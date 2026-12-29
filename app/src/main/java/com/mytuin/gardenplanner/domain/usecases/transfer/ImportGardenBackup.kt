package com.mytuin.gardenplanner.domain.usecases.transfer

import com.mytuin.gardenplanner.domain.database.TransactionRunner
import com.mytuin.gardenplanner.domain.identifiers.IdGenerator
import com.mytuin.gardenplanner.domain.model.garden.Garden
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
import com.mytuin.gardenplanner.domain.transfer.ConflictPolicy
import com.mytuin.gardenplanner.domain.transfer.GardenBackupBundle
import com.mytuin.gardenplanner.domain.transfer.GardenBackupParser
import com.mytuin.gardenplanner.domain.transfer.ImportPreviewSummary
import com.mytuin.gardenplanner.domain.transfer.ImportResultReport
import com.mytuin.gardenplanner.domain.transfer.MissingPlantResolution
import com.mytuin.gardenplanner.domain.vocabulary.GardenPlantPreferenceKind
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * Two-stage backup importer:
 * 1) [inspect] validates structure, vocabularies, and existing ID collisions.
 * 2) [apply] writes validated entities atomically in dependency order according to [ConflictPolicy].
 */
@Suppress("LongParameterList", "TooManyFunctions")
class ImportGardenBackup
    @Inject
    constructor(
        private val gardenRepository: GardenRepository,
        private val plantRepository: PlantRepository,
        private val plantKnowledgeWriteRepository: PlantKnowledgeWriteRepository,
        private val preferenceRepository: GardenPreferenceRepository,
        private val areaRepository: AreaRepository,
        private val growingSpaceRepository: GrowingSpaceRepository,
        private val growingSpaceHistoryRepository: GrowingSpaceHistoryRepository,
        private val spatialObjectRepository: SpatialObjectRepository,
        private val spatialObjectHistoryRepository: SpatialObjectHistoryRepository,
        private val plantInstanceRepository: PlantInstanceRepository,
        private val plantInstanceHistoryRepository: PlantInstanceHistoryRepository,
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
        private val idGenerator: IdGenerator,
        private val clock: Clock,
        private val transactionRunner: TransactionRunner,
    ) {
        private val customPlantImporter =
            BackupCustomPlantImporter(
                plantRepository = plantRepository,
                plantKnowledgeWriteRepository = plantKnowledgeWriteRepository,
                rotationGroupRepository = rotationGroupRepository,
                idGenerator = idGenerator,
                clock = clock,
            )

        private val recordImporter =
            BackupRecordImporter(
                activityRepository = activityRepository,
                observationRepository = observationRepository,
                harvestRepository = harvestRepository,
                harvestLossRepository = harvestLossRepository,
                measurementRepository = measurementRepository,
                problemRepository = problemRepository,
                experimentRepository = experimentRepository,
            )

        suspend fun inspect(jsonText: String): ImportPreviewSummary {
            val parsed = GardenBackupParser.parse(jsonText)
            val bundle = parsed.bundle
            if (bundle == null) {
                return ImportPreviewSummary(
                    isValid = false,
                    formatVersion = parsed.formatVersion,
                    gardenName = null,
                    isCompleteBackup = false,
                    entityCounts = emptyMap(),
                    collisions = emptyList(),
                    issues = parsed.issues,
                    bundle = null,
                )
            }
            val collisions = detectCollisions(bundle)
            val issues = parsed.issues.toMutableList()
            val missingRefs = customPlantImporter.findMissingPlantReferences(bundle, issues)
            val counts =
                linkedMapOf(
                    "Custom plants" to bundle.customPlants.size,
                    "Growing spaces" to bundle.growingSpaces.size,
                    "Areas" to bundle.areas.size,
                    "Spatial objects" to bundle.spatialObjects.size,
                    "Plant records" to bundle.plantInstances.size,
                    "Activities" to bundle.activities.size,
                    "Observations" to bundle.observations.size,
                    "Measurements" to bundle.measurements.size,
                    "Harvests & losses" to (bundle.harvests.size + bundle.harvestLosses.size),
                    "Plans" to bundle.plans.size,
                ).filterValues { it > 0 }
            return ImportPreviewSummary(
                isValid = true,
                formatVersion = parsed.formatVersion,
                gardenName = bundle.garden.name,
                isCompleteBackup = bundle.isComplete,
                entityCounts = counts,
                collisions = collisions,
                issues = issues,
                missingPlantReferences = missingRefs,
                bundle = bundle,
            )
        }

        suspend fun apply(
            bundle: GardenBackupBundle,
            policy: ConflictPolicy,
            missingPlantResolutions: Map<String, MissingPlantResolution> = emptyMap(),
        ): ImportResultReport {
            val imported = linkedMapOf<String, Int>()
            val skipped = linkedMapOf<String, Int>()
            val warnings = mutableListOf<String>()
            val idMap = buildBackupIdMap(bundle, policy, idGenerator)
            val copyMode = policy == ConflictPolicy.IMPORT_AS_NEW_COPY
            val targetGardenId = if (copyMode) idMap.getValue(bundle.garden.id) else bundle.garden.id

            transactionRunner.runInTransaction {
                val context = createImportContext(imported, skipped, warnings)
                writeSources(bundle, context)
                writeGarden(bundle.garden, targetGardenId, policy, imported, skipped)
                customPlantImporter.writeCustomRotationGroups(bundle, targetGardenId, policy, context, warnings)
                val writtenPlants =
                    customPlantImporter.writeCustomPlantKnowledge(bundle, policy, missingPlantResolutions, context, warnings)
                writePreferences(bundle, targetGardenId, policy, context, imported, skipped, warnings)
                writeSpatialEntities(bundle, targetGardenId, idMap, policy, context)
                writePlantsAndSoil(bundle, targetGardenId, idMap, policy, context, warnings)
                writePlansAndRecommendations(bundle, targetGardenId, idMap, policy, context)
                recordImporter.writeRecords(bundle, targetGardenId, idMap, policy, context)
                customPlantImporter.writeCustomPlantProblemRelationships(bundle, idMap, writtenPlants, context, warnings)
            }

            return ImportResultReport(
                importedGardenId = targetGardenId,
                importedCounts = imported,
                skippedCounts = skipped,
                warnings = warnings,
            )
        }

        private suspend fun detectCollisions(bundle: GardenBackupBundle): List<String> {
            val hits = mutableListOf<String>()
            if (gardenRepository.getGarden(bundle.garden.id) != null) {
                hits += "Garden '${bundle.garden.name}' (${bundle.garden.id}) already exists."
            }
            val spaceHits = growingSpaceRepository.getExistingIds(bundle.growingSpaces.map { it.id }).size
            if (spaceHits > 0) hits += "$spaceHits growing space(s) share IDs with existing spaces."
            val plantHits = plantInstanceRepository.getExistingIds(bundle.plantInstances.map { it.id }).size
            if (plantHits > 0) hits += "$plantHits plant record(s) share IDs with existing records."
            return hits
        }

        private suspend fun writeSources(
            bundle: GardenBackupBundle,
            context: BackupImportContext,
        ) {
            bundle.sources.forEach { src ->
                if (context.sourceCache.exists(src.id)) {
                    context.recordSkipped("Sources")
                } else {
                    sourceRepository.insert(src)
                    context.sourceCache.markPresent(src.id)
                    context.recordImported("Sources")
                }
            }
        }

        private suspend fun writeGarden(
            garden: Garden,
            targetGardenId: String,
            policy: ConflictPolicy,
            imported: MutableMap<String, Int>,
            skipped: MutableMap<String, Int>,
        ) {
            if (policy == ConflictPolicy.SKIP_EXISTING && gardenRepository.getGarden(targetGardenId) != null) {
                inc(skipped, "Gardens")
                return
            }
            val copyName = if (policy == ConflictPolicy.IMPORT_AS_NEW_COPY) "${garden.name} (Imported)" else garden.name
            gardenRepository.insert(garden.copy(id = targetGardenId, name = copyName))
            inc(imported, "Gardens")
        }

        private suspend fun writePreferences(
            bundle: GardenBackupBundle,
            targetGardenId: String,
            policy: ConflictPolicy,
            context: BackupImportContext,
            imported: MutableMap<String, Int>,
            skipped: MutableMap<String, Int>,
            warnings: MutableList<String>,
        ) {
            bundle.preferences.forEach { pref ->
                val exists = policy == ConflictPolicy.SKIP_EXISTING && preferenceRepository.getPreference(targetGardenId, pref.key) != null
                if (exists) {
                    inc(skipped, "Preferences")
                } else {
                    preferenceRepository.setPreference(pref.copy(gardenId = targetGardenId))
                    inc(imported, "Preferences")
                }
            }
            val existingPlantPrefIds =
                if (policy == ConflictPolicy.SKIP_EXISTING) {
                    (
                        preferenceRepository.getPlantPreferences(targetGardenId, GardenPlantPreferenceKind.FAVOURITE) +
                            preferenceRepository.getPlantPreferences(targetGardenId, GardenPlantPreferenceKind.AVOID)
                    ).mapTo(HashSet()) { it.plantId }
                } else {
                    emptySet()
                }
            bundle.plantPreferences.forEach { plantPref ->
                val resolvedPlantId = context.plantIdRemaps[plantPref.plantId] ?: plantPref.plantId
                when {
                    resolvedPlantId !in context.knownPlantIds -> {
                        inc(skipped, "Plant preferences")
                        warnings += "Skipped preference for missing plant ${plantPref.plantId}."
                    }
                    policy == ConflictPolicy.SKIP_EXISTING && resolvedPlantId in existingPlantPrefIds -> {
                        inc(skipped, "Plant preferences")
                    }
                    else -> {
                        preferenceRepository.addPlantPreference(
                            plantPref.copy(gardenId = targetGardenId, plantId = resolvedPlantId),
                        )
                        inc(imported, "Plant preferences")
                    }
                }
            }
        }

        private suspend fun writeSpatialEntities(
            bundle: GardenBackupBundle,
            targetGardenId: String,
            idMap: Map<String, String>,
            policy: ConflictPolicy,
            context: BackupImportContext,
        ) {
            bundle.areas.forEach { area ->
                val newId = mapBackupId(area.id, idMap)
                context.importCached(newId, "Areas", policy, context.areaCache) {
                    areaRepository.insert(area.copy(id = newId, gardenId = targetGardenId))
                }
            }
            bundle.growingSpaces.forEach { space ->
                val newId = mapBackupId(space.id, idMap)
                context.importCached(newId, "Growing spaces", policy, context.spaceCache) {
                    val areaId = context.validateOptionalRef(mapNullableBackupId(space.areaId, idMap), context.areaCache, "area")
                    growingSpaceRepository.insert(space.copy(id = newId, gardenId = targetGardenId, areaId = areaId))
                }
            }
            bundle.spatialObjects.forEach { obj ->
                val newId = mapBackupId(obj.id, idMap)
                context.importCached(newId, "Spatial objects", policy, context.objectCache) {
                    val areaId = context.validateOptionalRef(mapNullableBackupId(obj.areaId, idMap), context.areaCache, "area")
                    spatialObjectRepository.insert(obj.copy(id = newId, gardenId = targetGardenId, areaId = areaId))
                }
            }
            writeSpatialHistory(bundle, idMap, policy, context)
        }

        private suspend fun writeSpatialHistory(
            bundle: GardenBackupBundle,
            idMap: Map<String, String>,
            policy: ConflictPolicy,
            context: BackupImportContext,
        ) {
            bundle.growingSpaceHistory.forEach { h ->
                val newId = mapBackupId(h.id, idMap)
                val spaceId = mapBackupId(h.growingSpaceId, idMap)
                val skip = policy == ConflictPolicy.SKIP_EXISTING && growingSpaceHistoryRepository.getHistoryById(newId) != null
                if (!skip && context.spaceCache.exists(spaceId)) {
                    growingSpaceHistoryRepository.insert(h.copy(id = newId, growingSpaceId = spaceId))
                }
            }
            bundle.spatialObjectHistory.forEach { h ->
                val newId = mapBackupId(h.id, idMap)
                val objId = mapBackupId(h.spatialObjectId, idMap)
                val skip = policy == ConflictPolicy.SKIP_EXISTING && spatialObjectHistoryRepository.getHistoryById(newId) != null
                if (!skip && context.objectCache.exists(objId)) {
                    spatialObjectHistoryRepository.insert(h.copy(id = newId, spatialObjectId = objId))
                }
            }
        }

        private suspend fun writePlantsAndSoil(
            bundle: GardenBackupBundle,
            targetGardenId: String,
            idMap: Map<String, String>,
            policy: ConflictPolicy,
            context: BackupImportContext,
            warnings: MutableList<String>,
        ) {
            val knownCultivarIdsById = plantRepository.getAllCultivars().associateBy { it.id }
            bundle.plantInstances.forEach { inst ->
                val newId = mapBackupId(inst.id, idMap)
                val resolvedPlantId = context.plantIdRemaps[inst.plantId] ?: inst.plantId
                if (resolvedPlantId !in context.knownPlantIds) {
                    context.recordSkipped("Plant records")
                    warnings += "Skipped plant instance '${inst.name ?: inst.id}': catalog plant ${inst.plantId} missing."
                } else {
                    val remappedCultivarId = inst.cultivarId?.let { context.cultivarIdRemaps[it] ?: it }
                    val resolvedCultivarId =
                        remappedCultivarId?.takeIf { cid ->
                            val cv = knownCultivarIdsById[cid]
                            cv != null && cv.plantId == resolvedPlantId
                        }
                    context.importCached(newId, "Plant records", policy, context.instanceCache) {
                        if (inst.cultivarId != null && resolvedCultivarId == null) {
                            warnings +=
                                "Cleared cultivar reference '${inst.cultivarId}' on plant instance " +
                                "'${inst.name ?: inst.id}': cultivar was missing or belongs to a different plant."
                        }
                        val spaceId =
                            context.validateOptionalRef(
                                id = mapNullableBackupId(inst.growingSpaceId, idMap),
                                cache = context.spaceCache,
                                label = "growing space",
                            )
                        val objectId =
                            context.validateOptionalRef(
                                id = mapNullableBackupId(inst.spatialObjectId, idMap),
                                cache = context.objectCache,
                                label = "spatial object",
                            )
                        plantInstanceRepository.insert(
                            inst.copy(
                                id = newId,
                                gardenId = targetGardenId,
                                plantId = resolvedPlantId,
                                cultivarId = resolvedCultivarId,
                                growingSpaceId = spaceId,
                                spatialObjectId = objectId,
                            ),
                        )
                    }
                }
            }
            writePlantInstanceHistorySection(bundle, idMap, policy, context)
            writeSoilRecordsSection(bundle, targetGardenId, idMap, policy, context)
        }

        private suspend fun writePlantInstanceHistorySection(
            bundle: GardenBackupBundle,
            idMap: Map<String, String>,
            policy: ConflictPolicy,
            context: BackupImportContext,
        ) {
            bundle.plantInstanceHistory.forEach { h ->
                val newId = mapBackupId(h.id, idMap)
                val instId = mapBackupId(h.plantInstanceId, idMap)
                val skip = policy == ConflictPolicy.SKIP_EXISTING && plantInstanceHistoryRepository.getHistoryById(newId) != null
                if (!skip && context.instanceCache.exists(instId)) {
                    val spaceId =
                        context.validateOptionalRef(mapNullableBackupId(h.growingSpaceId, idMap), context.spaceCache, "growing space")
                    val objectId =
                        context.validateOptionalRef(mapNullableBackupId(h.spatialObjectId, idMap), context.objectCache, "spatial object")
                    plantInstanceHistoryRepository.insert(
                        h.copy(
                            id = newId,
                            plantInstanceId = instId,
                            growingSpaceId = spaceId,
                            spatialObjectId = objectId,
                        ),
                    )
                }
            }
        }

        private suspend fun writeSoilRecordsSection(
            bundle: GardenBackupBundle,
            targetGardenId: String,
            idMap: Map<String, String>,
            policy: ConflictPolicy,
            context: BackupImportContext,
        ) {
            bundle.soilRecords.forEach { sr ->
                val newId = mapBackupId(sr.id, idMap)
                if (policy == ConflictPolicy.SKIP_EXISTING && soilRecordRepository.getSoilRecord(newId) != null) {
                    context.recordSkipped("Soil records")
                } else {
                    val areaId = context.validateOptionalRef(mapNullableBackupId(sr.areaId, idMap), context.areaCache, "area")
                    val spaceId =
                        context.validateOptionalRef(mapNullableBackupId(sr.growingSpaceId, idMap), context.spaceCache, "growing space")
                    soilRecordRepository.insert(
                        sr.copy(
                            id = newId,
                            gardenId = targetGardenId,
                            areaId = areaId,
                            growingSpaceId = spaceId,
                        ),
                    )
                    context.recordImported("Soil records")
                }
            }
        }

        private suspend fun writePlansAndRecommendations(
            bundle: GardenBackupBundle,
            targetGardenId: String,
            idMap: Map<String, String>,
            policy: ConflictPolicy,
            context: BackupImportContext,
        ) {
            writePlansAndTargets(bundle, targetGardenId, idMap, policy, context)
            writeRecommendationsSection(bundle, targetGardenId, idMap, policy, context)
            writeDecisionsAndInbox(bundle, targetGardenId, idMap, policy, context)
        }

        private suspend fun writePlansAndTargets(
            bundle: GardenBackupBundle,
            targetGardenId: String,
            idMap: Map<String, String>,
            policy: ConflictPolicy,
            context: BackupImportContext,
        ) {
            bundle.plans.forEach { plan ->
                val newId = mapBackupId(plan.id, idMap)
                context.importCached(newId, "Plans", policy, context.planCache) {
                    planRepository.insert(plan.copy(id = newId, gardenId = targetGardenId))
                }
            }
            bundle.planTargets.forEach { target ->
                val planId = mapBackupId(target.planId, idMap)
                val resolvedTargetId =
                    when (target.targetType) {
                        PlanTargetType.PLANT -> context.plantIdRemaps[target.targetId] ?: target.targetId
                        PlanTargetType.CULTIVAR -> context.cultivarIdRemaps[target.targetId] ?: target.targetId
                        else -> mapBackupId(target.targetId, idMap)
                    }
                if (context.planCache.exists(planId)) {
                    if (planTargetExists(target.targetType, resolvedTargetId, context)) {
                        planRepository.addTarget(planId, target.targetType, resolvedTargetId, target.notes)
                    } else {
                        context.warnings +=
                            "Skipped plan target (${target.targetType.id}) for missing entity '${target.targetId}'."
                    }
                }
            }
        }

        private suspend fun planTargetExists(
            targetType: PlanTargetType,
            targetId: String,
            context: BackupImportContext,
        ): Boolean =
            when (targetType) {
                PlanTargetType.PLANT -> targetId in context.knownPlantIds
                PlanTargetType.CULTIVAR -> targetId in context.knownCultivarIds
                PlanTargetType.PLANT_INSTANCE -> context.instanceCache.exists(targetId)
                PlanTargetType.GROWING_SPACE -> context.spaceCache.exists(targetId)
                PlanTargetType.AREA -> context.areaCache.exists(targetId)
                PlanTargetType.SPATIAL_OBJECT -> context.objectCache.exists(targetId)
            }

        private suspend fun writeRecommendationsSection(
            bundle: GardenBackupBundle,
            targetGardenId: String,
            idMap: Map<String, String>,
            policy: ConflictPolicy,
            context: BackupImportContext,
        ) {
            bundle.recommendations.forEach { rec ->
                val newId = mapBackupId(rec.id, idMap)
                context.importCached(newId, "Recommendations", policy, context.recommendationCache) {
                    recommendationRepository.insertRecommendation(
                        rec.copy(
                            id = newId,
                            gardenId = targetGardenId,
                            subjectId = remapRecommendationSubjectId(rec.subjectType, rec.subjectId, idMap, context),
                            context = remapRecommendationContext(rec.context, idMap),
                        ),
                    )
                }
            }
            bundle.recommendationFactors.forEach { f ->
                val recId = mapBackupId(f.recommendationId, idMap)
                if (context.recommendationCache.exists(recId)) {
                    recommendationRepository.insertFactor(f.copy(id = mapBackupId(f.id, idMap), recommendationId = recId))
                }
            }
            bundle.recommendationEvidence.forEach { e ->
                val recId = mapBackupId(e.recommendationId, idMap)
                if (context.recommendationCache.exists(recId)) {
                    recommendationRepository.insertEvidence(
                        e.copy(
                            id = mapBackupId(e.id, idMap),
                            recommendationId = recId,
                            sourceId = remapRecommendationEvidenceSourceId(e.sourceType, e.sourceId, idMap, context),
                        ),
                    )
                }
            }
        }

        private suspend fun writeDecisionsAndInbox(
            bundle: GardenBackupBundle,
            targetGardenId: String,
            idMap: Map<String, String>,
            policy: ConflictPolicy,
            context: BackupImportContext,
        ) {
            bundle.userDecisions.forEach { dec ->
                val newId = mapBackupId(dec.id, idMap)
                if (policy == ConflictPolicy.SKIP_EXISTING && userDecisionRepository.getUserDecision(newId) != null) {
                    context.recordSkipped("Decisions")
                } else {
                    val recId =
                        context.validateOptionalRef(
                            id = mapNullableBackupId(dec.recommendationId, idMap),
                            cache = context.recommendationCache,
                            label = "recommendation",
                        )
                    val planId = context.validateOptionalRef(mapNullableBackupId(dec.planId, idMap), context.planCache, "plan")
                    userDecisionRepository.insert(
                        dec.copy(
                            id = newId,
                            gardenId = targetGardenId,
                            recommendationId = recId,
                            planId = planId,
                        ),
                    )
                    context.recordImported("Decisions")
                }
            }
            bundle.inboxItems.forEach { item ->
                val newId = mapBackupId(item.id, idMap)
                if (policy == ConflictPolicy.SKIP_EXISTING && inboxItemRepository.getInboxItem(newId) != null) {
                    context.recordSkipped("Inbox items")
                } else {
                    inboxItemRepository.insert(
                        item.copy(
                            id = newId,
                            gardenId = targetGardenId,
                            relatedEntityId = remapInboxRelatedEntityId(item.relatedEntityId, idMap, context),
                        ),
                    )
                    context.recordImported("Inbox items")
                }
            }
        }

        private suspend fun createImportContext(
            imported: MutableMap<String, Int>,
            skipped: MutableMap<String, Int>,
            warnings: MutableList<String>,
        ): BackupImportContext =
            BackupImportContext(
                knownPlantIds = plantRepository.observePlants().first().mapTo(HashSet()) { it.id },
                knownCultivarIds = plantRepository.getAllCultivars().mapTo(HashSet()) { it.id },
                knownRotationGroupIds = rotationGroupRepository.getAllGroups().mapTo(HashSet()) { it.id },
                areaCache = ExistenceCache { areaRepository.getArea(it) != null },
                spaceCache = ExistenceCache { growingSpaceRepository.getGrowingSpace(it) != null },
                objectCache = ExistenceCache { spatialObjectRepository.getSpatialObject(it) != null },
                instanceCache = ExistenceCache { plantInstanceRepository.getPlantInstance(it) != null },
                sourceCache = ExistenceCache { sourceRepository.getSource(it) != null },
                activityCache = ExistenceCache { activityRepository.getActivity(it) != null },
                measurementCache = ExistenceCache { measurementRepository.getMeasurement(it) != null },
                planCache = ExistenceCache { planRepository.getPlan(it) != null },
                recommendationCache = ExistenceCache { recommendationRepository.getRecommendation(it) != null },
                problemCache = ExistenceCache { problemRepository.getProblem(it) != null },
                observationCache = ExistenceCache { observationRepository.getObservation(it) != null },
                experimentCache = ExistenceCache { experimentRepository.getExperiment(it) != null },
                harvestCache = ExistenceCache { harvestRepository.getHarvest(it) != null },
                harvestLossCache = ExistenceCache { harvestLossRepository.getHarvestLoss(it) != null },
                imported = imported,
                skipped = skipped,
                warnings = warnings,
            )

        private fun inc(
            map: MutableMap<String, Int>,
            key: String,
        ) {
            map[key] = (map[key] ?: 0) + 1
        }
    }
