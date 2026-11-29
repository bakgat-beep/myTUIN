package com.mytuin.gardenplanner.domain.usecases.transfer

import com.mytuin.gardenplanner.domain.database.TransactionRunner
import com.mytuin.gardenplanner.domain.identifiers.IdGenerator
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.repository.PlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.transfer.ImportConflictChoice
import com.mytuin.gardenplanner.domain.transfer.PlantCsvCodec
import com.mytuin.gardenplanner.domain.transfer.PlantImportCandidate
import com.mytuin.gardenplanner.domain.transfer.PlantImportFormat
import com.mytuin.gardenplanner.domain.transfer.PlantImportMatchReason
import com.mytuin.gardenplanner.domain.transfer.PlantImportPreview
import com.mytuin.gardenplanner.domain.transfer.PlantImportReport
import com.mytuin.gardenplanner.domain.transfer.PlantPackEntry
import com.mytuin.gardenplanner.domain.transfer.PlantPackMetadata
import com.mytuin.gardenplanner.domain.transfer.PlantPackParser
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * Multi-stage importer for JSON plant knowledge packs and CSV plant/cultivar lists:
 * 1) [inspect] validates structure, vocabularies, bounds, and produces per-plant diffs.
 * 2) [apply] executes chosen Skip / Merge / Copy resolutions in an atomic transaction.
 */
@Suppress("TooManyFunctions")
class ImportPlantKnowledge
    @Inject
    constructor(
        private val plantRepository: PlantRepository,
        private val writeRepository: PlantKnowledgeWriteRepository,
        private val idGenerator: IdGenerator,
        private val clock: Clock,
        private val transactionRunner: TransactionRunner,
    ) {
        suspend fun inspect(
            rawText: String,
            explicitFormat: PlantImportFormat? = null,
        ): PlantImportPreview {
            val format =
                explicitFormat ?: if (rawText.trimStart().startsWith("{")) {
                    PlantImportFormat.JSON_PACK
                } else {
                    PlantImportFormat.CSV_SPREADSHEET
                }
            val parsed =
                when (format) {
                    PlantImportFormat.JSON_PACK -> PlantPackParser.parse(rawText)
                    PlantImportFormat.CSV_SPREADSHEET -> PlantCsvCodec.parse(rawText)
                }
            val pack = parsed.pack
            if (pack == null) {
                return PlantImportPreview(
                    format = format,
                    packMetadata = PlantPackMetadata(),
                    isValid = false,
                    candidates = emptyList(),
                    issues = parsed.issues,
                )
            }
            val existingPlants = plantRepository.observePlants().first()
            val candidates = pack.entries.mapIndexed { idx, entry -> buildCandidate(idx, entry, existingPlants) }
            return PlantImportPreview(
                format = format,
                packMetadata = pack.metadata,
                isValid = true,
                candidates = candidates,
                issues = parsed.issues,
            )
        }

        suspend fun apply(
            preview: PlantImportPreview,
            choices: Map<String, ImportConflictChoice>,
        ): PlantImportReport {
            var importedPlants = 0
            var mergedPlants = 0
            var copiedPlants = 0
            var skippedPlants = 0
            var importedCultivars = 0
            val warnings = mutableListOf<String>()
            val now = clock.nowMillis()
            val existingCultivarIds = plantRepository.getAllCultivars().mapTo(HashSet()) { it.id }

            transactionRunner.runInTransaction {
                preview.candidates.forEach { candidate ->
                    val choice = choices[candidate.key] ?: candidate.defaultChoice
                    when {
                        candidate.existingPlant == null -> {
                            writeNewPlant(candidate.entry, existingCultivarIds, now, warnings)
                            importedPlants++
                            importedCultivars += candidate.entry.cultivars.size
                        }
                        choice == ImportConflictChoice.SKIP -> skippedPlants++
                        choice == ImportConflictChoice.CREATE_COPY -> {
                            writeCopiedPlant(candidate.entry, candidate.existingPlant, existingCultivarIds, now, warnings)
                            copiedPlants++
                            importedCultivars += candidate.entry.cultivars.size
                        }
                        choice == ImportConflictChoice.MERGE -> {
                            val addedCultivars =
                                mergeIntoExisting(
                                    entry = candidate.entry,
                                    existing = candidate.existingPlant,
                                    existingCultivarIds = existingCultivarIds,
                                    now = now,
                                    warnings = warnings,
                                )
                            mergedPlants++
                            importedCultivars += addedCultivars
                        }
                    }
                }
            }
            return PlantImportReport(
                importedPlants = importedPlants,
                mergedPlants = mergedPlants,
                copiedPlants = copiedPlants,
                skippedPlants = skippedPlants,
                importedCultivars = importedCultivars,
                warnings = warnings,
            )
        }

        private fun buildCandidate(
            index: Int,
            entry: PlantPackEntry,
            existingPlants: List<Plant>,
        ): PlantImportCandidate {
            val byId = existingPlants.firstOrNull { it.id == entry.plant.id }
            val bySci =
                entry.plant.scientificName
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { sci -> existingPlants.firstOrNull { it.scientificName.equals(sci, ignoreCase = true) } }
            val byName =
                existingPlants.firstOrNull {
                    it.canonicalName.equals(entry.plant.canonicalName.trim(), ignoreCase = true)
                }
            val (existing, reason) =
                when {
                    byId != null -> byId to PlantImportMatchReason.ID_MATCH
                    bySci != null -> bySci to PlantImportMatchReason.SCIENTIFIC_NAME_MATCH
                    byName != null -> byName to PlantImportMatchReason.CANONICAL_NAME_MATCH
                    else -> null to PlantImportMatchReason.NEW_PLANT
                }
            val isBuiltIn = existing?.dataOrigin == DataOrigin.BUILT_IN
            val defaultChoice =
                when {
                    existing == null -> ImportConflictChoice.CREATE_COPY
                    isBuiltIn -> ImportConflictChoice.MERGE
                    else -> ImportConflictChoice.MERGE
                }
            return PlantImportCandidate(
                key = "${entry.plant.id}_$index",
                entry = entry,
                existingPlant = existing,
                matchReason = reason,
                isBuiltInTarget = isBuiltIn,
                diffSummary = buildDiffSummary(entry, existing),
                defaultChoice = defaultChoice,
            )
        }

        private fun buildDiffSummary(
            entry: PlantPackEntry,
            existing: Plant?,
        ): List<String> {
            val notes = mutableListOf<String>()
            val incoming = entry.plant
            if (existing == null) {
                notes += "New species"
                incoming.family?.let { notes += "Family: $it" }
            } else {
                addTraitDiff(notes, "Light", existing.lightRequirement?.id, incoming.lightRequirement?.id)
                addTraitDiff(notes, "Lifecycle", existing.lifecycle?.id, incoming.lifecycle?.id)
                addTraitDiff(notes, "Frost", existing.frostSensitivity?.id, incoming.frostSensitivity?.id)
                addTraitDiff(notes, "Toxicity", existing.toxicity?.id, incoming.toxicity?.id)
            }
            if (entry.cultivars.isNotEmpty()) notes += "${entry.cultivars.size} cultivar(s)"
            val totalFacts = entry.numericFacts.size + entry.temporalFacts.size
            if (totalFacts > 0) notes += "$totalFacts fact(s)"
            if (entry.notes.isNotEmpty()) notes += "${entry.notes.size} note(s)"
            return notes
        }

        private fun addTraitDiff(
            notes: MutableList<String>,
            label: String,
            existingId: String?,
            incomingId: String?,
        ) {
            if (incomingId != null && incomingId != existingId) {
                notes += "$label: ${existingId ?: "unset"} -> $incomingId"
            }
        }

        private suspend fun writeNewPlant(
            entry: PlantPackEntry,
            existingCultivarIds: MutableSet<String>,
            now: Long,
            warnings: MutableList<String>,
        ) {
            val targetId = entry.plant.id.ifBlank { idGenerator.newPlantId() }
            val plant =
                entry.plant.copy(
                    id = targetId,
                    createdAt = entry.plant.createdAt.takeIf { it > 0L } ?: now,
                    updatedAt = now,
                    dataOrigin = entry.plant.dataOrigin.takeIf { it != DataOrigin.BUILT_IN } ?: DataOrigin.USER_IMPORTED,
                )
            writeRepository.upsertPlant(plant)
            writeChildrenForPlant(
                entry = entry,
                targetPlantId = targetId,
                remapIds = false,
                existingCultivarIds = existingCultivarIds,
                now = now,
                warnings = warnings,
            )
        }

        private suspend fun writeCopiedPlant(
            entry: PlantPackEntry,
            existing: Plant,
            existingCultivarIds: MutableSet<String>,
            now: Long,
            warnings: MutableList<String>,
        ) {
            val newPlantId = idGenerator.newPlantId()
            val copyName =
                if (entry.plant.canonicalName.equals(existing.canonicalName, ignoreCase = true)) {
                    "${entry.plant.canonicalName} (Imported)"
                } else {
                    entry.plant.canonicalName
                }
            val copied =
                entry.plant.copy(
                    id = newPlantId,
                    canonicalName = copyName,
                    createdAt = now,
                    updatedAt = now,
                    dataOrigin = DataOrigin.USER_IMPORTED,
                )
            writeRepository.upsertPlant(copied)
            writeChildrenForPlant(
                entry = entry,
                targetPlantId = newPlantId,
                remapIds = true,
                existingCultivarIds = existingCultivarIds,
                now = now,
                warnings = warnings,
            )
        }

        private suspend fun mergeIntoExisting(
            entry: PlantPackEntry,
            existing: Plant,
            existingCultivarIds: MutableSet<String>,
            now: Long,
            warnings: MutableList<String>,
        ): Int {
            val targetId = existing.id
            if (existing.dataOrigin == DataOrigin.BUILT_IN) {
                warnings += "Protected built-in '${existing.canonicalName}': kept species defaults and merged cultivars/notes."
            } else {
                writeRepository.upsertPlant(mergePlantFields(existing, entry.plant, now))
            }
            val cultivarMap = mutableMapOf<String, String>()
            var addedCultivars = 0
            entry.cultivars.forEach { cv ->
                val resolvedId = resolveCultivarId(cv, existingCultivarIds)
                cultivarMap[cv.id] = resolvedId
                existingCultivarIds += resolvedId
                writeRepository.upsertCultivar(
                    cv.copy(
                        id = resolvedId,
                        plantId = targetId,
                        createdAt = cv.createdAt.takeIf { it > 0L } ?: now,
                        updatedAt = now,
                        dataOrigin = cv.dataOrigin.takeIf { it != DataOrigin.BUILT_IN } ?: DataOrigin.USER_IMPORTED,
                    ),
                )
                addedCultivars++
            }
            entry.cultivarOverrides.forEach { ov ->
                val resolvedCid = cultivarMap[ov.cultivarId] ?: ov.cultivarId
                if (resolvedCid in existingCultivarIds) {
                    writeRepository.upsertCultivarOverride(ov.copy(cultivarId = resolvedCid))
                } else {
                    warnings += "Skipped trait override for missing cultivar '${ov.cultivarId}'."
                }
            }
            mergeAliases(entry, targetId)
            writeFactsAndNotes(entry, targetId)
            return addedCultivars
        }

        private fun resolveCultivarId(
            cv: Cultivar,
            existingCultivarIds: Set<String>,
        ): String =
            if (cv.id in existingCultivarIds) {
                idGenerator.newCultivarId()
            } else {
                cv.id.ifBlank { idGenerator.newCultivarId() }
            }

        private suspend fun mergeAliases(
            entry: PlantPackEntry,
            targetId: String,
        ) {
            if (entry.aliases.isEmpty()) return
            val existing = plantRepository.observeAliasesForPlant(targetId).first()
            val merged =
                (
                    existing +
                        entry.aliases.map { alias ->
                            val aliasId = alias.id.takeIf { it.isNotBlank() } ?: idGenerator.newPlantAliasId()
                            alias.copy(id = aliasId, plantId = targetId)
                        }
                ).distinctBy { it.alias.lowercase() }
            writeRepository.replaceAliasesForPlant(targetId, merged)
        }

        private suspend fun writeChildrenForPlant(
            entry: PlantPackEntry,
            targetPlantId: String,
            remapIds: Boolean,
            existingCultivarIds: MutableSet<String>,
            now: Long,
            warnings: MutableList<String>,
        ) {
            val aliases =
                entry.aliases.map { alias ->
                    val id = if (remapIds || alias.id.isBlank()) idGenerator.newPlantAliasId() else alias.id
                    alias.copy(id = id, plantId = targetPlantId)
                }
            if (aliases.isNotEmpty()) {
                writeRepository.replaceAliasesForPlant(targetPlantId, aliases)
            }
            writeCultivarsAndOverrides(entry, targetPlantId, remapIds, existingCultivarIds, now, warnings)
            writeFactsAndNotes(entry, targetPlantId)
        }

        private suspend fun writeCultivarsAndOverrides(
            entry: PlantPackEntry,
            targetPlantId: String,
            remapIds: Boolean,
            existingCultivarIds: MutableSet<String>,
            now: Long,
            warnings: MutableList<String>,
        ) {
            val cultivarMap = mutableMapOf<String, String>()
            entry.cultivars.forEach { cv ->
                val newCid = if (remapIds || cv.id.isBlank()) idGenerator.newCultivarId() else cv.id
                cultivarMap[cv.id] = newCid
                existingCultivarIds += newCid
                writeRepository.upsertCultivar(
                    Cultivar(
                        id = newCid,
                        plantId = targetPlantId,
                        name = cv.name,
                        description = cv.description,
                        notes = cv.notes,
                        status = cv.status,
                        createdAt = if (remapIds || cv.createdAt <= 0L) now else cv.createdAt,
                        updatedAt = now,
                        dataOrigin = cv.dataOrigin.takeIf { it != DataOrigin.BUILT_IN } ?: DataOrigin.USER_IMPORTED,
                        packId = cv.packId,
                    ),
                )
            }
            val createdCultivarIds = cultivarMap.values.toSet()
            entry.cultivarOverrides.forEach { ov ->
                val cid = cultivarMap[ov.cultivarId] ?: ov.cultivarId
                if (cid in createdCultivarIds || (!remapIds && cid in existingCultivarIds)) {
                    writeRepository.upsertCultivarOverride(ov.copy(cultivarId = cid))
                } else {
                    warnings += "Skipped trait override for missing cultivar '${ov.cultivarId}'."
                }
            }
        }

        private suspend fun writeFactsAndNotes(
            entry: PlantPackEntry,
            targetPlantId: String,
        ) {
            entry.multiValues.forEach { mv -> writeRepository.upsertMultiValue(retargetMultiValue(mv, targetPlantId)) }
            entry.numericFacts.forEach { nf -> writeRepository.upsertNumericFact(nf.copy(plantId = targetPlantId)) }
            entry.temporalFacts.forEach { tf -> writeRepository.upsertTemporalFact(tf.copy(plantId = targetPlantId)) }
            entry.notes.forEach { n -> writeRepository.upsertNote(n.copy(plantId = targetPlantId)) }
        }

        private fun mergePlantFields(
            existing: Plant,
            incoming: Plant,
            now: Long,
        ): Plant = mergeSecondaryTraits(mergeIdentityAndLight(existing, incoming, now), incoming)

        private fun mergeIdentityAndLight(
            existing: Plant,
            incoming: Plant,
            now: Long,
        ): Plant =
            existing.copy(
                scientificName = incoming.scientificName ?: existing.scientificName,
                genus = incoming.genus ?: existing.genus,
                species = incoming.species ?: existing.species,
                family = incoming.family ?: existing.family,
                lifecycle = incoming.lifecycle ?: existing.lifecycle,
                description = incoming.description ?: existing.description,
                lightRequirement = incoming.lightRequirement ?: existing.lightRequirement,
                temperatureClass = incoming.temperatureClass ?: existing.temperatureClass,
                frostSensitivity = incoming.frostSensitivity ?: existing.frostSensitivity,
                updatedAt = now,
            )

        private fun mergeSecondaryTraits(
            existing: Plant,
            incoming: Plant,
        ): Plant =
            existing.copy(
                containerSuitable = incoming.containerSuitable ?: existing.containerSuitable,
                growthRate = incoming.growthRate ?: existing.growthRate,
                supportRequirement = incoming.supportRequirement ?: existing.supportRequirement,
                maturity = incoming.maturity ?: existing.maturity,
                maintenanceDemand = incoming.maintenanceDemand ?: existing.maintenanceDemand,
                pollinationRequirement = incoming.pollinationRequirement ?: existing.pollinationRequirement,
                toxicity = incoming.toxicity ?: existing.toxicity,
            )

        private fun retargetMultiValue(
            mv: com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue,
            plantId: String,
        ): com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue =
            retargetGrowthMultiValue(mv, plantId) ?: retargetEnvironmentMultiValue(mv, plantId)

        private fun retargetGrowthMultiValue(
            mv: com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue,
            plantId: String,
        ): com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue? =
            when (mv) {
                is com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue.Role -> mv.copy(plantId = plantId)
                is com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue.FoodProduction -> mv.copy(plantId = plantId)
                is com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue.Habit -> mv.copy(plantId = plantId)
                is com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue.Root -> mv.copy(plantId = plantId)
                is com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue.Growing -> mv.copy(plantId = plantId)
                is com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue.Propagation -> mv.copy(plantId = plantId)
                is com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue.Stock -> mv.copy(plantId = plantId)
                else -> null
            }

        private fun retargetEnvironmentMultiValue(
            mv: com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue,
            plantId: String,
        ): com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue =
            when (mv) {
                is com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue.WaterRequirementLevel -> mv.copy(plantId = plantId)
                is com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue.PreferredSoil -> mv.copy(plantId = plantId)
                is com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue.SoilDrainagePreference -> mv.copy(plantId = plantId)
                is com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue.Rotation -> mv.copy(plantId = plantId)
                is com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue.Toxic -> mv.copy(plantId = plantId)
                is com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue.Preservation -> mv.copy(plantId = plantId)
                is com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue.Support -> mv.copy(plantId = plantId)
                else -> mv
            }
    }
