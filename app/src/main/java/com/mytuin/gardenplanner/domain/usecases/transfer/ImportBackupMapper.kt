package com.mytuin.gardenplanner.domain.usecases.transfer

import com.mytuin.gardenplanner.domain.identifiers.IdGenerator
import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.HarvestLoss
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.transfer.ConflictPolicy
import com.mytuin.gardenplanner.domain.transfer.GardenBackupBundle
import com.mytuin.gardenplanner.domain.usecases.inbox.RefreshInboxItems
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationSubjectType

internal fun buildBackupIdMap(
    bundle: GardenBackupBundle,
    policy: ConflictPolicy,
    idGenerator: IdGenerator,
): Map<String, String> {
    if (policy == ConflictPolicy.SKIP_EXISTING) return emptyMap()
    val map = mutableMapOf<String, String>()
    map[bundle.garden.id] = idGenerator.newGardenId()
    mapSpatialAndPlantIds(bundle, map, idGenerator)
    mapRecordIds(bundle, map, idGenerator)
    mapPlanningIds(bundle, map, idGenerator)
    return map
}

private fun mapSpatialAndPlantIds(
    bundle: GardenBackupBundle,
    map: MutableMap<String, String>,
    idGenerator: IdGenerator,
) {
    bundle.areas.forEach { map[it.id] = idGenerator.newAreaId() }
    bundle.growingSpaces.forEach { map[it.id] = idGenerator.newGrowingSpaceId() }
    bundle.growingSpaceHistory.forEach { map[it.id] = idGenerator.newGrowingSpaceHistoryId() }
    bundle.spatialObjects.forEach { map[it.id] = idGenerator.newSpatialObjectId() }
    bundle.spatialObjectHistory.forEach { map[it.id] = idGenerator.newSpatialObjectHistoryId() }
    bundle.plantInstances.forEach { map[it.id] = idGenerator.newPlantInstanceId() }
    bundle.plantInstanceHistory.forEach { map[it.id] = idGenerator.newPlantInstanceHistoryId() }
    bundle.soilRecords.forEach { map[it.id] = idGenerator.newSoilRecordId() }
}

private fun mapRecordIds(
    bundle: GardenBackupBundle,
    map: MutableMap<String, String>,
    idGenerator: IdGenerator,
) {
    bundle.measurements.forEach { map[it.id] = idGenerator.newMeasurementId() }
    bundle.observations.forEach {
        map[it.id] = idGenerator.newObservationId()
        map.putIfAbsent(it.activityId, idGenerator.newActivityId())
    }
    bundle.harvests.forEach {
        map[it.id] = idGenerator.newHarvestId()
        map.putIfAbsent(it.activityId, idGenerator.newActivityId())
    }
    bundle.activities.forEach { map.putIfAbsent(it.id, idGenerator.newActivityId()) }
    bundle.harvestLosses.forEach { map[it.id] = idGenerator.newHarvestLossId() }
    bundle.problems.forEach { map[it.id] = idGenerator.newProblemId() }
    bundle.experiments.forEach { map[it.id] = idGenerator.newExperimentId() }
}

private fun mapPlanningIds(
    bundle: GardenBackupBundle,
    map: MutableMap<String, String>,
    idGenerator: IdGenerator,
) {
    bundle.plans.forEach { map[it.id] = idGenerator.newPlanId() }
    bundle.recommendations.forEach { map[it.id] = idGenerator.newRecommendationId() }
    bundle.recommendationFactors.forEach { map[it.id] = idGenerator.newRecommendationFactorId() }
    bundle.recommendationEvidence.forEach { map[it.id] = idGenerator.newRecommendationEvidenceId() }
    bundle.userDecisions.forEach { map[it.id] = idGenerator.newUserDecisionId() }
    bundle.inboxItems.forEach { map[it.id] = idGenerator.newInboxItemId() }
}

internal fun mapBackupId(
    oldId: String,
    idMap: Map<String, String>,
): String = idMap[oldId] ?: oldId

internal fun mapNullableBackupId(
    oldId: String?,
    idMap: Map<String, String>,
): String? = oldId?.let { idMap[it] ?: it }

internal fun remapBackupActivity(
    act: Activity,
    newId: String,
    targetGardenId: String,
    idMap: Map<String, String>,
): Activity =
    act.copy(
        id = newId,
        gardenId = targetGardenId,
        areaId = mapNullableBackupId(act.areaId, idMap),
        growingSpaceId = mapNullableBackupId(act.growingSpaceId, idMap),
        spatialObjectId = mapNullableBackupId(act.spatialObjectId, idMap),
        plantInstanceId = mapNullableBackupId(act.plantInstanceId, idMap),
        planId = mapNullableBackupId(act.planId, idMap),
    )

internal fun remapBackupObservation(
    obs: Observation,
    newId: String,
    newActId: String,
    targetGardenId: String,
    idMap: Map<String, String>,
): Observation =
    obs.copy(
        id = newId,
        activityId = newActId,
        gardenId = targetGardenId,
        areaId = mapNullableBackupId(obs.areaId, idMap),
        growingSpaceId = mapNullableBackupId(obs.growingSpaceId, idMap),
        spatialObjectId = mapNullableBackupId(obs.spatialObjectId, idMap),
        plantInstanceId = mapNullableBackupId(obs.plantInstanceId, idMap),
    )

internal fun remapBackupHarvest(
    har: Harvest,
    newId: String,
    targetGardenId: String,
    idMap: Map<String, String>,
): Harvest =
    har.copy(
        id = newId,
        activityId = mapBackupId(har.activityId, idMap),
        gardenId = targetGardenId,
        plantInstanceId = mapNullableBackupId(har.plantInstanceId, idMap),
        growingSpaceId = mapNullableBackupId(har.growingSpaceId, idMap),
    )

internal fun remapBackupHarvestLoss(
    loss: HarvestLoss,
    newId: String,
    targetGardenId: String,
    idMap: Map<String, String>,
): HarvestLoss =
    loss.copy(
        id = newId,
        gardenId = targetGardenId,
        activityId = mapNullableBackupId(loss.activityId, idMap),
        plantInstanceId = mapNullableBackupId(loss.plantInstanceId, idMap),
        growingSpaceId = mapNullableBackupId(loss.growingSpaceId, idMap),
    )

internal fun remapBackupMeasurement(
    m: Measurement,
    newId: String,
    targetGardenId: String,
    idMap: Map<String, String>,
): Measurement =
    m.copy(
        id = newId,
        gardenId = targetGardenId,
        areaId = mapNullableBackupId(m.areaId, idMap),
        growingSpaceId = mapNullableBackupId(m.growingSpaceId, idMap),
        spatialObjectId = mapNullableBackupId(m.spatialObjectId, idMap),
        plantInstanceId = mapNullableBackupId(m.plantInstanceId, idMap),
        sourceId = mapNullableBackupId(m.sourceId, idMap),
    )

internal fun remapBackupProblem(
    p: Problem,
    newId: String,
    targetGardenId: String,
    idMap: Map<String, String>,
): Problem =
    p.copy(
        id = newId,
        gardenId = targetGardenId,
        areaId = mapNullableBackupId(p.areaId, idMap),
        growingSpaceId = mapNullableBackupId(p.growingSpaceId, idMap),
        plantInstanceId = mapNullableBackupId(p.plantInstanceId, idMap),
    )

internal fun remapRecommendationSubjectId(
    subjectType: RecommendationSubjectType,
    subjectId: String,
    idMap: Map<String, String>,
    context: BackupImportContext,
): String =
    when (subjectType) {
        RecommendationSubjectType.PLANT -> context.plantIdRemaps[subjectId] ?: subjectId
        RecommendationSubjectType.CULTIVAR -> context.cultivarIdRemaps[subjectId] ?: subjectId
        RecommendationSubjectType.PLANT_INSTANCE,
        RecommendationSubjectType.GROWING_SPACE,
        RecommendationSubjectType.AREA,
        RecommendationSubjectType.SPATIAL_OBJECT,
        -> mapBackupId(subjectId, idMap)
    }

internal fun remapRecommendationContext(
    recContext: String?,
    idMap: Map<String, String>,
): String? {
    if (recContext == null) return null
    val prefix = "growing_space:"
    return if (recContext.startsWith(prefix)) {
        val spaceId = recContext.removePrefix(prefix)
        if (spaceId.isBlank()) recContext else "$prefix${mapBackupId(spaceId, idMap)}"
    } else {
        recContext
    }
}

internal fun remapRecommendationEvidenceSourceId(
    sourceType: RecommendationEvidenceSourceType,
    sourceId: String,
    idMap: Map<String, String>,
    context: BackupImportContext,
): String =
    when (sourceType) {
        RecommendationEvidenceSourceType.PLANT -> context.plantIdRemaps[sourceId] ?: sourceId
        RecommendationEvidenceSourceType.CULTIVAR -> context.cultivarIdRemaps[sourceId] ?: sourceId
        RecommendationEvidenceSourceType.SOURCE,
        RecommendationEvidenceSourceType.GARDEN_PREFERENCE,
        -> sourceId
        RecommendationEvidenceSourceType.GROWING_SPACE,
        RecommendationEvidenceSourceType.OBSERVATION,
        RecommendationEvidenceSourceType.MEASUREMENT,
        RecommendationEvidenceSourceType.PLANT_INSTANCE,
        RecommendationEvidenceSourceType.ACTIVITY,
        RecommendationEvidenceSourceType.PROBLEM,
        RecommendationEvidenceSourceType.HARVEST,
        RecommendationEvidenceSourceType.EXPERIMENT,
        RecommendationEvidenceSourceType.SPATIAL_OBJECT,
        -> mapBackupId(sourceId, idMap)
    }

private const val COMPANION_CONFLICT_PARTS = 3

internal fun remapInboxRelatedEntityId(
    relatedEntityId: String?,
    idMap: Map<String, String>,
    context: BackupImportContext,
): String? {
    val id = relatedEntityId ?: return null
    if (id == RefreshInboxItems.RULE_GARDEN_LOCATION || id == RefreshInboxItems.RULE_UNPLACED_PLANTS) return id
    return remapSingleIdRule(id, idMap) ?: remapCompositeRule(id, idMap, context) ?: mapBackupId(id, idMap)
}

private fun remapSingleIdRule(
    id: String,
    idMap: Map<String, String>,
): String? =
    when {
        id.startsWith(RefreshInboxItems.PREFIX_PLAN_OVERDUE) ->
            RefreshInboxItems.planOverdueRuleId(mapBackupId(id.removePrefix(RefreshInboxItems.PREFIX_PLAN_OVERDUE), idMap))
        id.startsWith(RefreshInboxItems.PREFIX_SPACE_CONDITIONS) ->
            RefreshInboxItems.spaceConditionsRuleId(mapBackupId(id.removePrefix(RefreshInboxItems.PREFIX_SPACE_CONDITIONS), idMap))
        id.startsWith(RefreshInboxItems.PREFIX_SPACE_OPPORTUNITY) ->
            RefreshInboxItems.spaceOpportunityRuleId(mapBackupId(id.removePrefix(RefreshInboxItems.PREFIX_SPACE_OPPORTUNITY), idMap))
        else -> null
    }

private fun remapCompositeRule(
    id: String,
    idMap: Map<String, String>,
    context: BackupImportContext,
): String? =
    when {
        id.startsWith(RefreshInboxItems.PREFIX_ROTATION) -> {
            val rest = id.removePrefix(RefreshInboxItems.PREFIX_ROTATION)
            val spaceId = rest.substringBefore(':')
            val family = rest.substringAfter(':', "")
            if (family.isEmpty()) id else RefreshInboxItems.rotationRuleId(mapBackupId(spaceId, idMap), family)
        }
        id.startsWith(RefreshInboxItems.PREFIX_COMPANION_CONFLICT) -> {
            val parts = id.removePrefix(RefreshInboxItems.PREFIX_COMPANION_CONFLICT).split(':')
            if (parts.size == COMPANION_CONFLICT_PARTS) {
                val spaceId = mapBackupId(parts[0], idMap)
                val plantA = context.plantIdRemaps[parts[1]] ?: parts[1]
                val plantB = context.plantIdRemaps[parts[2]] ?: parts[2]
                RefreshInboxItems.companionConflictRuleId(spaceId, plantA, plantB)
            } else {
                id
            }
        }
        id.startsWith(RefreshInboxItems.PREFIX_PLANTING_WINDOW) -> {
            val rest = id.removePrefix(RefreshInboxItems.PREFIX_PLANTING_WINDOW)
            val plantId = rest.substringBefore(':')
            val month = rest.substringAfter(':', "").toIntOrNull()
            val mappedPlantId = context.plantIdRemaps[plantId] ?: plantId
            if (month != null) RefreshInboxItems.plantingWindowRuleId(mappedPlantId, month) else id
        }
        else -> null
    }
