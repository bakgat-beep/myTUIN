package com.mytuin.gardenplanner.domain.usecases.transfer

import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.repository.ActivityRepository
import com.mytuin.gardenplanner.domain.repository.ExperimentRepository
import com.mytuin.gardenplanner.domain.repository.HarvestLossRepository
import com.mytuin.gardenplanner.domain.repository.HarvestRepository
import com.mytuin.gardenplanner.domain.repository.MeasurementRepository
import com.mytuin.gardenplanner.domain.repository.ObservationRepository
import com.mytuin.gardenplanner.domain.repository.ProblemRepository
import com.mytuin.gardenplanner.domain.transfer.ConflictPolicy
import com.mytuin.gardenplanner.domain.transfer.GardenBackupBundle
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentLinkType

@Suppress("LongParameterList")
internal class BackupRecordImporter(
    private val activityRepository: ActivityRepository,
    private val observationRepository: ObservationRepository,
    private val harvestRepository: HarvestRepository,
    private val harvestLossRepository: HarvestLossRepository,
    private val measurementRepository: MeasurementRepository,
    private val problemRepository: ProblemRepository,
    private val experimentRepository: ExperimentRepository,
) {
    suspend fun writeRecords(
        bundle: GardenBackupBundle,
        targetGardenId: String,
        idMap: Map<String, String>,
        policy: ConflictPolicy,
        context: BackupImportContext,
    ) {
        val linkedActivitiesById = bundle.activities.associateBy { it.id }
        writeActivitiesAndObservations(bundle, targetGardenId, idMap, policy, linkedActivitiesById, context)
        writeHarvestsAndLosses(bundle, targetGardenId, idMap, policy, linkedActivitiesById, context)
        writeMeasurementsAndProblems(bundle, targetGardenId, idMap, policy, context)
        writeRecordLinks(bundle, idMap, context)
    }

    private suspend fun insertActivityRecord(
        activity: Activity,
        newId: String,
        targetGardenId: String,
        idMap: Map<String, String>,
        context: BackupImportContext,
    ) {
        val remapped = remapBackupActivity(activity, newId, targetGardenId, idMap)
        activityRepository.insert(
            remapped.copy(
                areaId = context.validateOptionalRef(remapped.areaId, context.areaCache, "area"),
                growingSpaceId = context.validateOptionalRef(remapped.growingSpaceId, context.spaceCache, "growing space"),
                spatialObjectId = context.validateOptionalRef(remapped.spatialObjectId, context.objectCache, "spatial object"),
                plantInstanceId = context.validateOptionalRef(remapped.plantInstanceId, context.instanceCache, "plant record"),
                planId = context.validateOptionalRef(remapped.planId, context.planCache, "plan"),
            ),
        )
    }

    private suspend fun insertLinkedActivityIfPresent(
        linkedActivity: Activity?,
        newActId: String,
        targetGardenId: String,
        idMap: Map<String, String>,
        context: BackupImportContext,
    ): Boolean {
        if (linkedActivity == null) return false
        if (!context.activityCache.exists(newActId)) {
            insertActivityRecord(linkedActivity, newActId, targetGardenId, idMap, context)
            context.activityCache.markPresent(newActId)
        }
        return true
    }

    private suspend fun writeActivitiesAndObservations(
        bundle: GardenBackupBundle,
        targetGardenId: String,
        idMap: Map<String, String>,
        policy: ConflictPolicy,
        linkedActivitiesById: Map<String, Activity>,
        context: BackupImportContext,
    ) {
        val excludedIds = bundle.observations.map { it.activityId }.toSet() + bundle.harvests.map { it.activityId }.toSet()
        bundle.activities.filter { it.id !in excludedIds }.forEach { act ->
            val newId = mapBackupId(act.id, idMap)
            context.importCached(newId, "Activities", policy, context.activityCache) {
                insertActivityRecord(act, newId, targetGardenId, idMap, context)
            }
        }
        bundle.observations.forEach { obs ->
            val newId = mapBackupId(obs.id, idMap)
            val newActId = mapBackupId(obs.activityId, idMap)
            context.importCached(newId, "Observations", policy, context.observationCache) {
                insertLinkedActivityIfPresent(linkedActivitiesById[obs.activityId], newActId, targetGardenId, idMap, context)
                val remapped = remapBackupObservation(obs, newId, newActId, targetGardenId, idMap)
                observationRepository.insert(
                    remapped.copy(
                        areaId = context.validateOptionalRef(remapped.areaId, context.areaCache, "area"),
                        growingSpaceId = context.validateOptionalRef(remapped.growingSpaceId, context.spaceCache, "growing space"),
                        spatialObjectId = context.validateOptionalRef(remapped.spatialObjectId, context.objectCache, "spatial object"),
                        plantInstanceId = context.validateOptionalRef(remapped.plantInstanceId, context.instanceCache, "plant record"),
                    ),
                )
                context.activityCache.markPresent(newActId)
            }
        }
    }

    private suspend fun writeHarvestsAndLosses(
        bundle: GardenBackupBundle,
        targetGardenId: String,
        idMap: Map<String, String>,
        policy: ConflictPolicy,
        linkedActivitiesById: Map<String, Activity>,
        context: BackupImportContext,
    ) {
        bundle.harvests.forEach { har ->
            val newId = mapBackupId(har.id, idMap)
            context.importCached(newId, "Harvests", policy, context.harvestCache) {
                val remapped = remapBackupHarvest(har, newId, targetGardenId, idMap)
                insertLinkedActivityIfPresent(linkedActivitiesById[har.activityId], remapped.activityId, targetGardenId, idMap, context)
                harvestRepository.insert(
                    remapped.copy(
                        plantInstanceId = context.validateOptionalRef(remapped.plantInstanceId, context.instanceCache, "plant record"),
                        growingSpaceId = context.validateOptionalRef(remapped.growingSpaceId, context.spaceCache, "growing space"),
                    ),
                )
                context.activityCache.markPresent(remapped.activityId)
            }
        }
        bundle.harvestLosses.forEach { loss ->
            val newId = mapBackupId(loss.id, idMap)
            context.importCached(newId, "Harvest losses", policy, context.harvestLossCache) {
                val remapped = remapBackupHarvestLoss(loss, newId, targetGardenId, idMap)
                harvestLossRepository.insert(
                    remapped.copy(
                        activityId = context.validateOptionalRef(remapped.activityId, context.activityCache, "activity"),
                        plantInstanceId = context.validateOptionalRef(remapped.plantInstanceId, context.instanceCache, "plant record"),
                        growingSpaceId = context.validateOptionalRef(remapped.growingSpaceId, context.spaceCache, "growing space"),
                    ),
                )
            }
        }
    }

    private suspend fun writeMeasurementsAndProblems(
        bundle: GardenBackupBundle,
        targetGardenId: String,
        idMap: Map<String, String>,
        policy: ConflictPolicy,
        context: BackupImportContext,
    ) {
        bundle.measurements.forEach { m ->
            val newId = mapBackupId(m.id, idMap)
            context.importCached(newId, "Measurements", policy, context.measurementCache) {
                val remapped = remapBackupMeasurement(m, newId, targetGardenId, idMap)
                measurementRepository.insert(
                    remapped.copy(
                        areaId = context.validateOptionalRef(remapped.areaId, context.areaCache, "area"),
                        growingSpaceId = context.validateOptionalRef(remapped.growingSpaceId, context.spaceCache, "growing space"),
                        spatialObjectId = context.validateOptionalRef(remapped.spatialObjectId, context.objectCache, "spatial object"),
                        plantInstanceId = context.validateOptionalRef(remapped.plantInstanceId, context.instanceCache, "plant record"),
                        sourceId = context.validateOptionalRef(remapped.sourceId, context.sourceCache, "source"),
                    ),
                )
            }
        }
        bundle.problems.forEach { p ->
            val newId = mapBackupId(p.id, idMap)
            context.importCached(newId, "Problems", policy, context.problemCache) {
                val remapped = remapBackupProblem(p, newId, targetGardenId, idMap)
                problemRepository.insert(
                    remapped.copy(
                        areaId = context.validateOptionalRef(remapped.areaId, context.areaCache, "area"),
                        growingSpaceId = context.validateOptionalRef(remapped.growingSpaceId, context.spaceCache, "growing space"),
                        plantInstanceId = context.validateOptionalRef(remapped.plantInstanceId, context.instanceCache, "plant record"),
                    ),
                )
            }
        }
        bundle.experiments.forEach { ex ->
            val newId = mapBackupId(ex.id, idMap)
            context.importCached(newId, "Experiments", policy, context.experimentCache) {
                experimentRepository.insert(ex.copy(id = newId, gardenId = targetGardenId))
            }
        }
    }

    private suspend fun writeRecordLinks(
        bundle: GardenBackupBundle,
        idMap: Map<String, String>,
        context: BackupImportContext,
    ) {
        bundle.problemObservations.forEach { link ->
            val problemId = mapBackupId(link.problemId, idMap)
            val observationId = mapBackupId(link.observationId, idMap)
            if (context.problemCache.exists(problemId) && context.observationCache.exists(observationId)) {
                problemRepository.linkObservation(
                    problemId = problemId,
                    observationId = observationId,
                    evidenceDirection = link.evidenceDirection,
                    notes = link.notes,
                )
            }
        }
        bundle.experimentLinks.forEach { link ->
            val experimentId = mapBackupId(link.experimentId, idMap)
            val linkedId = mapBackupId(link.linkedId, idMap)
            if (context.experimentCache.exists(experimentId)) {
                if (experimentTargetExists(link.linkedType, linkedId, context)) {
                    experimentRepository.addLink(
                        link.copy(
                            experimentId = experimentId,
                            linkedId = linkedId,
                        ),
                    )
                } else {
                    context.warnings +=
                        "Skipped experiment link (${link.linkedType.id}) for missing record '${link.linkedId}'."
                }
            }
        }
    }

    private suspend fun experimentTargetExists(
        linkedType: ExperimentLinkType,
        linkedId: String,
        context: BackupImportContext,
    ): Boolean =
        when (linkedType) {
            ExperimentLinkType.ACTIVITY -> context.activityCache.exists(linkedId)
            ExperimentLinkType.OBSERVATION -> context.observationCache.exists(linkedId)
            ExperimentLinkType.MEASUREMENT -> context.measurementCache.exists(linkedId)
            ExperimentLinkType.PLAN -> context.planCache.exists(linkedId)
            ExperimentLinkType.RECOMMENDATION -> context.recommendationCache.exists(linkedId)
        }
}
