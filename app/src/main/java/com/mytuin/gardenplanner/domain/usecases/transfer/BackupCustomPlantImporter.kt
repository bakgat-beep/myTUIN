package com.mytuin.gardenplanner.domain.usecases.transfer

import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.repository.PlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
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
import kotlinx.coroutines.flow.first

internal class BackupCustomPlantImporter(
    private val plantRepository: PlantRepository,
    private val plantKnowledgeWriteRepository: PlantKnowledgeWriteRepository,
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

    suspend fun writeCustomPlantKnowledge(
        bundle: GardenBackupBundle,
        policy: ConflictPolicy,
        missingPlantResolutions: Map<String, MissingPlantResolution>,
        context: BackupImportContext,
        warnings: MutableList<String>,
    ) {
        val now = clock.nowMillis()
        val bundledPlantsById = bundle.customPlants.associateBy { it.id }
        val existingPlantsById = plantRepository.observePlants().first().associateBy { it.id }
        val writablePlantIds = HashSet<String>()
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
                else -> {
                    val safeOrigin = plant.dataOrigin.takeIf { it != DataOrigin.BUILT_IN } ?: DataOrigin.USER_IMPORTED
                    plantKnowledgeWriteRepository.upsertPlant(plant.copy(dataOrigin = safeOrigin))
                    context.knownPlantIds += plant.id
                    writablePlantIds += plant.id
                    context.recordImported("Custom plants")
                }
            }
        }
        writeCultivarsAndOverrides(bundle, policy, writablePlantIds, blockedPlantIds, context, warnings)
        writePlantTraitChildren(bundle, writablePlantIds)
        applyMissingPlantResolutions(bundle, bundledPlantsById, missingPlantResolutions, context, now)
    }

    private suspend fun writeCultivarsAndOverrides(
        bundle: GardenBackupBundle,
        policy: ConflictPolicy,
        writablePlantIds: Set<String>,
        blockedPlantIds: Set<String>,
        context: BackupImportContext,
        warnings: MutableList<String>,
    ) {
        val existingCultivarsById = plantRepository.getAllCultivars().associateBy { it.id }
        val skippedCultivarIds = HashSet<String>()
        bundle.customCultivars.forEach { cultivar ->
            val existing = existingCultivarsById[cultivar.id]
            val plantAllowed =
                cultivar.plantId in context.knownPlantIds &&
                    (cultivar.plantId in writablePlantIds || cultivar.plantId !in blockedPlantIds)
            when {
                !plantAllowed -> Unit
                existing?.dataOrigin == DataOrigin.BUILT_IN -> {
                    skippedCultivarIds += cultivar.id
                    warnings += "Kept built-in cultivar '${existing.name}' instead of overwriting from backup."
                }
                policy == ConflictPolicy.SKIP_EXISTING && existing != null -> {
                    skippedCultivarIds += cultivar.id
                }
                else -> {
                    val safeOrigin = cultivar.dataOrigin.takeIf { it != DataOrigin.BUILT_IN } ?: DataOrigin.USER_IMPORTED
                    plantKnowledgeWriteRepository.upsertCultivar(cultivar.copy(dataOrigin = safeOrigin))
                    context.knownCultivarIds += cultivar.id
                }
            }
        }
        bundle.customCultivarOverrides.forEach { override ->
            when {
                override.cultivarId in skippedCultivarIds -> Unit
                override.cultivarId !in context.knownCultivarIds -> {
                    warnings += "Skipped cultivar trait override for missing cultivar '${override.cultivarId}'."
                }
                else -> plantKnowledgeWriteRepository.upsertCultivarOverride(override)
            }
        }
    }

    private suspend fun writePlantTraitChildren(
        bundle: GardenBackupBundle,
        writablePlantIds: Set<String>,
    ) {
        bundle.customPlantAliases
            .groupBy { it.plantId }
            .forEach { (plantId, aliases) ->
                if (plantId in writablePlantIds) {
                    plantKnowledgeWriteRepository.replaceAliasesForPlant(plantId, aliases)
                }
            }
        bundle.customPlantMultiValues.forEach { mv ->
            if (mv.plantId in writablePlantIds) plantKnowledgeWriteRepository.upsertMultiValue(mv)
        }
        bundle.customPlantNumericFacts.forEach { nf ->
            if (nf.plantId in writablePlantIds) plantKnowledgeWriteRepository.upsertNumericFact(nf)
        }
        bundle.customPlantTemporalFacts.forEach { tf ->
            if (tf.plantId in writablePlantIds) plantKnowledgeWriteRepository.upsertTemporalFact(tf)
        }
        bundle.customPlantNotes.forEach { note ->
            if (note.plantId in writablePlantIds) plantKnowledgeWriteRepository.upsertNote(note)
        }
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
