package com.mytuin.gardenplanner.domain.usecases.transfer

import com.mytuin.gardenplanner.domain.identifiers.IdGenerator
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.repository.PlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.repository.RotationGroupRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.transfer.ConflictPolicy
import com.mytuin.gardenplanner.domain.transfer.GardenBackupBundle
import com.mytuin.gardenplanner.domain.transfer.IssueSeverity
import com.mytuin.gardenplanner.domain.transfer.MissingPlantAction
import com.mytuin.gardenplanner.domain.transfer.MissingPlantReference
import com.mytuin.gardenplanner.domain.transfer.MissingPlantResolution
import com.mytuin.gardenplanner.domain.transfer.ValidationIssue
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.RotationGroupType
import kotlinx.coroutines.flow.first

internal class BackupCustomPlantImporter(
    private val plantRepository: PlantRepository,
    private val plantKnowledgeWriteRepository: PlantKnowledgeWriteRepository,
    private val rotationGroupRepository: RotationGroupRepository,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
) {
    suspend fun findMissingPlantReferences(
        bundle: GardenBackupBundle,
        issues: MutableList<ValidationIssue>,
    ): List<MissingPlantReference> {
        val catalogIds = plantRepository.observePlants().first().mapTo(HashSet()) { it.id }
        val bundledIds = bundle.customPlants.mapTo(HashSet()) { it.id }
        val knownIds = catalogIds + bundledIds
        val instancesByMissing =
            bundle.plantInstances
                .filter { it.plantId !in knownIds }
                .groupBy { it.plantId }
        val missingFromPrefs =
            bundle.plantPreferences
                .map { it.plantId }
                .filter { it !in knownIds && it !in instancesByMissing }
                .distinct()
        val missingRefs =
            instancesByMissing.map { (plantId, rows) ->
                MissingPlantReference(
                    plantId = plantId,
                    instanceCount = rows.size,
                    sampleName = rows.firstNotNullOfOrNull { it.name },
                )
            } + missingFromPrefs.map { plantId -> MissingPlantReference(plantId, 0, null) }
        if (missingRefs.isNotEmpty()) {
            issues +=
                ValidationIssue(
                    IssueSeverity.WARNING,
                    "$.plantInstances",
                    "${missingRefs.size} plant reference(s) are not in your catalog yet. Choose how to reconcile them below.",
                )
        }
        return missingRefs
    }

    suspend fun writeCustomRotationGroups(
        bundle: GardenBackupBundle,
        targetGardenId: String,
        policy: ConflictPolicy,
        context: BackupImportContext,
        warnings: MutableList<String>,
    ) {
        val existingById = rotationGroupRepository.getAllGroups().associateBy { it.id }
        bundle.customRotationGroups.forEach { group ->
            if (group.groupType != RotationGroupType.USER_DEFINED) {
                warnings += "Skipped system rotation group '${group.name}' in custom rotation groups."
                return@forEach
            }
            val existing = existingById[group.id]
            when {
                policy == ConflictPolicy.SKIP_EXISTING && existing != null -> {
                    context.knownRotationGroupIds += existing.id
                    context.recordSkipped("Rotation groups")
                }
                policy == ConflictPolicy.IMPORT_AS_NEW_COPY && existing != null -> {
                    val newGroupId = idGenerator.newRotationGroupId()
                    context.rotationGroupIdRemaps[group.id] = newGroupId
                    rotationGroupRepository.upsertGroup(group.copy(id = newGroupId, gardenId = targetGardenId))
                    context.knownRotationGroupIds += newGroupId
                    context.recordImported("Rotation groups")
                }
                else -> {
                    rotationGroupRepository.upsertGroup(group.copy(gardenId = targetGardenId))
                    context.knownRotationGroupIds += group.id
                    context.recordImported("Rotation groups")
                }
            }
        }
    }

    suspend fun writeCustomPlantKnowledge(
        bundle: GardenBackupBundle,
        policy: ConflictPolicy,
        missingPlantResolutions: Map<String, MissingPlantResolution>,
        context: BackupImportContext,
        warnings: MutableList<String>,
    ): Map<String, String> {
        val now = clock.nowMillis()
        val bundledPlantsById = bundle.customPlants.associateBy { it.id }
        val existingPlantsById = plantRepository.observePlants().first().associateBy { it.id }
        val writtenPlantTargetByOriginalId = linkedMapOf<String, String>()
        val blockedPlantIds = HashSet<String>()
        bundle.customPlants.forEach { plant ->
            val existing = existingPlantsById[plant.id]
            when {
                existing?.dataOrigin == DataOrigin.BUILT_IN -> {
                    blockedPlantIds += plant.id
                    warnings += "Kept built-in '${existing.canonicalName}' instead of overwriting from backup."
                }
                policy == ConflictPolicy.SKIP_EXISTING && existing != null -> {
                    blockedPlantIds += plant.id
                    context.recordSkipped("Custom plants")
                }
                policy == ConflictPolicy.IMPORT_AS_NEW_COPY && existing != null -> {
                    val safeOrigin = plant.dataOrigin.takeIf { it != DataOrigin.BUILT_IN } ?: DataOrigin.USER_IMPORTED
                    val newPlantId = idGenerator.newPlantId()
                    context.plantIdRemaps[plant.id] = newPlantId
                    plantKnowledgeWriteRepository.upsertPlant(plant.copy(id = newPlantId, dataOrigin = safeOrigin))
                    context.knownPlantIds += newPlantId
                    writtenPlantTargetByOriginalId[plant.id] = newPlantId
                    context.recordImported("Custom plants")
                }
                else -> {
                    val safeOrigin = plant.dataOrigin.takeIf { it != DataOrigin.BUILT_IN } ?: DataOrigin.USER_IMPORTED
                    plantKnowledgeWriteRepository.upsertPlant(plant.copy(dataOrigin = safeOrigin))
                    context.knownPlantIds += plant.id
                    writtenPlantTargetByOriginalId[plant.id] = plant.id
                    context.recordImported("Custom plants")
                }
            }
        }
        writeCultivarsAndOverrides(bundle, policy, writtenPlantTargetByOriginalId, blockedPlantIds, context, warnings)
        writePlantTraitChildren(bundle, writtenPlantTargetByOriginalId, context, warnings)
        applyMissingPlantResolutions(bundle, bundledPlantsById, missingPlantResolutions, context, now)
        return writtenPlantTargetByOriginalId
    }

    suspend fun writeCustomPlantProblemRelationships(
        bundle: GardenBackupBundle,
        idMap: Map<String, String>,
        writtenPlantTargetByOriginalId: Map<String, String>,
        context: BackupImportContext,
        warnings: MutableList<String>,
    ) {
        if (writtenPlantTargetByOriginalId.isEmpty()) return
        val grouped = bundle.customPlantProblemRelationships.groupBy { it.plantId }
        writtenPlantTargetByOriginalId.forEach { (origPlantId, targetPlantId) ->
            val remapped =
                grouped[origPlantId]
                    .orEmpty()
                    .mapNotNull { rel ->
                        val problemId = mapBackupId(rel.problemId, idMap)
                        if (!context.problemCache.exists(problemId)) {
                            warnings += "Skipped plant problem link for missing problem '${rel.problemId}'."
                            return@mapNotNull null
                        }
                        val mappedCultivarId = rel.cultivarId?.let { context.cultivarIdRemaps[it] ?: it }
                        val validCultivarId =
                            if (mappedCultivarId != null && mappedCultivarId !in context.knownCultivarIds) {
                                warnings += "Cleared missing cultivar reference '${rel.cultivarId}' on problem relationship."
                                null
                            } else {
                                mappedCultivarId
                            }
                        val validSourceId = context.validateOptionalRef(rel.sourceId, context.sourceCache, "source")
                        rel.copy(
                            plantId = targetPlantId,
                            problemId = problemId,
                            cultivarId = validCultivarId,
                            sourceId = validSourceId,
                        )
                    }
            plantKnowledgeWriteRepository.replaceProblemRelationshipsForPlant(targetPlantId, remapped)
        }
    }

    private suspend fun writeCultivarsAndOverrides(
        bundle: GardenBackupBundle,
        policy: ConflictPolicy,
        writtenPlantTargetByOriginalId: Map<String, String>,
        blockedPlantIds: Set<String>,
        context: BackupImportContext,
        warnings: MutableList<String>,
    ) {
        val existingCultivarsById = plantRepository.getAllCultivars().associateBy { it.id }.toMutableMap()
        val usedNamesByPlant = mutableMapOf<String, MutableMap<String, Cultivar>>()
        existingCultivarsById.values.forEach { cv ->
            usedNamesByPlant.getOrPut(cv.plantId) { mutableMapOf() }[cv.name.trim().lowercase()] = cv
        }
        val skippedCultivarIds = HashSet<String>()
        bundle.customCultivars.forEach { cultivar ->
            writeSingleCultivar(
                cultivar = cultivar,
                existingCultivarsById = existingCultivarsById,
                usedNamesByPlant = usedNamesByPlant,
                policy = policy,
                writtenPlantTargetByOriginalId = writtenPlantTargetByOriginalId,
                blockedPlantIds = blockedPlantIds,
                skippedCultivarIds = skippedCultivarIds,
                context = context,
                warnings = warnings,
            )
        }
        bundle.customCultivarOverrides.forEach { override ->
            if (override.cultivarId in skippedCultivarIds) return@forEach
            val targetCultivarId = context.cultivarIdRemaps[override.cultivarId] ?: override.cultivarId
            if (targetCultivarId !in context.knownCultivarIds) {
                warnings += "Skipped cultivar trait override for missing cultivar '${override.cultivarId}'."
            } else {
                plantKnowledgeWriteRepository.upsertCultivarOverride(override.copy(cultivarId = targetCultivarId))
            }
        }
    }

    @Suppress("LongParameterList")
    private suspend fun writeSingleCultivar(
        cultivar: Cultivar,
        existingCultivarsById: MutableMap<String, Cultivar>,
        usedNamesByPlant: MutableMap<String, MutableMap<String, Cultivar>>,
        policy: ConflictPolicy,
        writtenPlantTargetByOriginalId: Map<String, String>,
        blockedPlantIds: Set<String>,
        skippedCultivarIds: MutableSet<String>,
        context: BackupImportContext,
        warnings: MutableList<String>,
    ) {
        val targetPlantId = context.plantIdRemaps[cultivar.plantId] ?: cultivar.plantId
        val plantAllowed =
            targetPlantId in context.knownPlantIds &&
                (cultivar.plantId in writtenPlantTargetByOriginalId || cultivar.plantId !in blockedPlantIds)
        if (!plantAllowed) return
        val existing = existingCultivarsById[cultivar.id]
        val plantNames = usedNamesByPlant.getOrPut(targetPlantId) { mutableMapOf() }
        val trimmedName = cultivar.name.trim()
        val nameMatch = plantNames[trimmedName.lowercase()]
        val safeOrigin = cultivar.dataOrigin.takeIf { it != DataOrigin.BUILT_IN } ?: DataOrigin.USER_IMPORTED
        when {
            existing?.dataOrigin == DataOrigin.BUILT_IN -> {
                skippedCultivarIds += cultivar.id
                warnings += "Kept built-in cultivar '${existing.name}' instead of overwriting from backup."
            }
            policy == ConflictPolicy.SKIP_EXISTING && (existing != null || nameMatch != null) -> {
                skippedCultivarIds += cultivar.id
                if (existing == null && nameMatch != null) {
                    context.cultivarIdRemaps[cultivar.id] = nameMatch.id
                    warnings += "Kept existing cultivar '${nameMatch.name}' instead of importing duplicate '$trimmedName'."
                }
            }
            policy == ConflictPolicy.IMPORT_AS_NEW_COPY && (existing != null || nameMatch != null) -> {
                val finalName = uniqueCultivarName(trimmedName, plantNames.keys)
                val newCultivarId = idGenerator.newCultivarId()
                context.cultivarIdRemaps[cultivar.id] = newCultivarId
                val saved =
                    cultivar.copy(
                        id = newCultivarId,
                        plantId = targetPlantId,
                        name = finalName,
                        dataOrigin = safeOrigin,
                    )
                plantKnowledgeWriteRepository.upsertCultivar(saved)
                context.knownCultivarIds += newCultivarId
                existingCultivarsById[saved.id] = saved
                plantNames[finalName.lowercase()] = saved
                if (finalName != trimmedName) {
                    warnings += "Renamed imported cultivar '$trimmedName' to '$finalName' to avoid a name collision."
                }
            }
            existing == null && nameMatch != null -> {
                if (nameMatch.dataOrigin == DataOrigin.BUILT_IN) {
                    skippedCultivarIds += cultivar.id
                    context.cultivarIdRemaps[cultivar.id] = nameMatch.id
                    warnings += "Kept built-in cultivar '${nameMatch.name}' instead of overwriting from backup."
                } else {
                    context.cultivarIdRemaps[cultivar.id] = nameMatch.id
                    val saved =
                        cultivar.copy(
                            id = nameMatch.id,
                            plantId = targetPlantId,
                            name = trimmedName,
                            dataOrigin = safeOrigin,
                        )
                    plantKnowledgeWriteRepository.upsertCultivar(saved)
                    context.knownCultivarIds += nameMatch.id
                    existingCultivarsById[saved.id] = saved
                    plantNames[trimmedName.lowercase()] = saved
                    warnings += "Merged imported cultivar '$trimmedName' into existing cultivar '${nameMatch.id}'."
                }
            }
            else -> {
                val finalName =
                    if (existing != null && nameMatch != null && nameMatch.id != existing.id) {
                        uniqueCultivarName(trimmedName, plantNames.keys)
                    } else {
                        trimmedName
                    }
                if (existing != null) {
                    val oldKey = existing.name.trim().lowercase()
                    if (oldKey != finalName.lowercase() && usedNamesByPlant[existing.plantId]?.get(oldKey)?.id == existing.id) {
                        usedNamesByPlant[existing.plantId]?.remove(oldKey)
                    }
                }
                val saved = cultivar.copy(plantId = targetPlantId, name = finalName, dataOrigin = safeOrigin)
                plantKnowledgeWriteRepository.upsertCultivar(saved)
                context.knownCultivarIds += saved.id
                existingCultivarsById[saved.id] = saved
                plantNames[finalName.lowercase()] = saved
                if (finalName != trimmedName) {
                    warnings += "Renamed imported cultivar '$trimmedName' to '$finalName' to avoid a name collision."
                }
            }
        }
    }

    private suspend fun writePlantTraitChildren(
        bundle: GardenBackupBundle,
        writtenPlantTargetByOriginalId: Map<String, String>,
        context: BackupImportContext,
        warnings: MutableList<String>,
    ) {
        if (writtenPlantTargetByOriginalId.isEmpty()) return
        val aliasesByPlant = bundle.customPlantAliases.groupBy { it.plantId }
        val multiByPlant = bundle.customPlantMultiValues.groupBy { it.plantId }
        val numericByPlant = bundle.customPlantNumericFacts.groupBy { it.plantId }
        val temporalByPlant = bundle.customPlantTemporalFacts.groupBy { it.plantId }
        val notesByPlant = bundle.customPlantNotes.groupBy { it.plantId }
        val relsByPlant = bundle.customPlantRelationships.groupBy { it.plantId }
        val sourcesByPlant = bundle.customPlantSources.groupBy { it.plantId }

        writtenPlantTargetByOriginalId.forEach { (origPlantId, targetPlantId) ->
            val plantRemapped = targetPlantId != origPlantId
            val aliases =
                aliasesByPlant[origPlantId].orEmpty().map { alias ->
                    val aliasId = if (plantRemapped) idGenerator.newPlantAliasId() else alias.id
                    alias.copy(id = aliasId, plantId = targetPlantId)
                }
            plantKnowledgeWriteRepository.replaceAliasesForPlant(targetPlantId, aliases)

            val multiValues =
                multiByPlant[origPlantId].orEmpty().map { mv ->
                    mv.withTargetPlantAndGroup(targetPlantId, context.rotationGroupIdRemaps)
                }
            plantKnowledgeWriteRepository.replaceMultiValuesForPlant(targetPlantId, multiValues)

            plantKnowledgeWriteRepository.replaceNumericFactsForPlant(
                targetPlantId,
                numericByPlant[origPlantId].orEmpty().map { it.copy(plantId = targetPlantId) },
            )
            plantKnowledgeWriteRepository.replaceTemporalFactsForPlant(
                targetPlantId,
                temporalByPlant[origPlantId].orEmpty().map { it.copy(plantId = targetPlantId) },
            )
            plantKnowledgeWriteRepository.replaceNotesForPlant(
                targetPlantId,
                notesByPlant[origPlantId].orEmpty().map { it.copy(plantId = targetPlantId) },
            )

            val relationships =
                relsByPlant[origPlantId].orEmpty().mapNotNull { rel ->
                    val targetRelatedId = context.plantIdRemaps[rel.relatedPlantId] ?: rel.relatedPlantId
                    if (targetRelatedId !in context.knownPlantIds || targetRelatedId == targetPlantId) {
                        warnings += "Skipped plant relationship to missing plant '${rel.relatedPlantId}'."
                        return@mapNotNull null
                    }
                    val validSourceId = context.validateOptionalRef(rel.sourceId, context.sourceCache, "source")
                    rel.copy(plantId = targetPlantId, relatedPlantId = targetRelatedId, sourceId = validSourceId)
                }
            plantKnowledgeWriteRepository.replaceRelationshipsForPlant(targetPlantId, relationships)

            val plantSources =
                sourcesByPlant[origPlantId].orEmpty().mapNotNull { ps ->
                    if (!context.sourceCache.exists(ps.sourceId)) {
                        warnings += "Skipped plant source link for missing source '${ps.sourceId}'."
                        return@mapNotNull null
                    }
                    ps.copy(plantId = targetPlantId)
                }
            plantKnowledgeWriteRepository.replacePlantSourcesForPlant(targetPlantId, plantSources)
        }
    }

    private fun PlantMultiValue.withTargetPlantAndGroup(
        targetPlantId: String,
        rotationGroupRemaps: Map<String, String>,
    ): PlantMultiValue = withPrimaryTargetPlant(targetPlantId) ?: withSecondaryTargetPlantAndGroup(targetPlantId, rotationGroupRemaps)

    private fun PlantMultiValue.withPrimaryTargetPlant(targetPlantId: String): PlantMultiValue? =
        when (this) {
            is PlantMultiValue.Role -> copy(plantId = targetPlantId)
            is PlantMultiValue.FoodProduction -> copy(plantId = targetPlantId)
            is PlantMultiValue.Habit -> copy(plantId = targetPlantId)
            is PlantMultiValue.Root -> copy(plantId = targetPlantId)
            is PlantMultiValue.Growing -> copy(plantId = targetPlantId)
            is PlantMultiValue.Propagation -> copy(plantId = targetPlantId)
            is PlantMultiValue.Stock -> copy(plantId = targetPlantId)
            else -> null
        }

    private fun PlantMultiValue.withSecondaryTargetPlantAndGroup(
        targetPlantId: String,
        rotationGroupRemaps: Map<String, String>,
    ): PlantMultiValue =
        when (this) {
            is PlantMultiValue.WaterRequirementLevel -> copy(plantId = targetPlantId)
            is PlantMultiValue.PreferredSoil -> copy(plantId = targetPlantId)
            is PlantMultiValue.SoilDrainagePreference -> copy(plantId = targetPlantId)
            is PlantMultiValue.Rotation ->
                copy(
                    plantId = targetPlantId,
                    rotationGroupId = rotationGroupRemaps[rotationGroupId] ?: rotationGroupId,
                )
            is PlantMultiValue.Toxic -> copy(plantId = targetPlantId)
            is PlantMultiValue.Preservation -> copy(plantId = targetPlantId)
            is PlantMultiValue.Support -> copy(plantId = targetPlantId)
            else -> error("Unhandled PlantMultiValue: $this")
        }

    private suspend fun applyMissingPlantResolutions(
        bundle: GardenBackupBundle,
        bundledPlantsById: Map<String, Plant>,
        resolutions: Map<String, MissingPlantResolution>,
        context: BackupImportContext,
        now: Long,
    ) {
        val sampleNames =
            bundle.plantInstances
                .groupBy { it.plantId }
                .mapValues { (_, list) -> list.firstNotNullOfOrNull { it.name } }
        resolutions.forEach { (missingId, resolution) ->
            if (missingId in context.knownPlantIds || missingId in bundledPlantsById) return@forEach
            when (resolution.action) {
                MissingPlantAction.CREATE_PLACEHOLDER -> {
                    val displayName = sampleNames[missingId]?.takeIf { it.isNotBlank() } ?: missingId
                    plantKnowledgeWriteRepository.upsertPlant(createPlaceholderPlant(missingId, displayName, now))
                    context.knownPlantIds += missingId
                    context.recordImported("Placeholder plants")
                }
                MissingPlantAction.MAP_TO_EXISTING -> {
                    val targetId = resolution.targetPlantId
                    if (targetId != null && targetId in context.knownPlantIds) {
                        context.plantIdRemaps[missingId] = targetId
                    }
                }
                MissingPlantAction.SKIP -> Unit
            }
        }
    }

    private fun createPlaceholderPlant(
        id: String,
        canonicalName: String,
        now: Long,
    ): Plant =
        Plant(
            id = id,
            canonicalName = canonicalName,
            scientificName = null,
            genus = null,
            species = null,
            family = null,
            lifecycle = null,
            description = "Placeholder created during backup restore.",
            status = RecordStatus.ACTIVE,
            createdAt = now,
            updatedAt = now,
            growthRate = null,
            supportRequirement = null,
            lightRequirement = null,
            shadeTolerance = null,
            temperatureClass = null,
            frostSensitivity = null,
            heatTolerance = null,
            droughtTolerance = null,
            salinityTolerance = null,
            waterloggingTolerance = null,
            maturity = null,
            maintenanceDemand = null,
            pollinationRequirement = null,
            containerSuitable = null,
            fertilityRequirement = null,
            toxicity = null,
            dataOrigin = DataOrigin.USER_CREATED,
        )
}

internal fun uniqueCultivarName(
    baseName: String,
    usedLowerNames: Set<String>,
): String {
    if (baseName.lowercase() !in usedLowerNames) return baseName
    var suffix = 2
    while ("$baseName ($suffix)".lowercase() in usedLowerNames) {
        suffix++
    }
    return "$baseName ($suffix)"
}
