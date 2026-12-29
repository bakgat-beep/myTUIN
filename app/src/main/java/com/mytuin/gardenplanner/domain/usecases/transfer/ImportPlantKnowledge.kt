package com.mytuin.gardenplanner.domain.usecases.transfer

import com.mytuin.gardenplanner.domain.database.TransactionRunner
import com.mytuin.gardenplanner.domain.identifiers.IdGenerator
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.isCatalogVisible
import com.mytuin.gardenplanner.domain.repository.PlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.repository.ProblemRepository
import com.mytuin.gardenplanner.domain.repository.RotationGroupRepository
import com.mytuin.gardenplanner.domain.repository.SourceRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.transfer.ImportConflictChoice
import com.mytuin.gardenplanner.domain.transfer.IssueSeverity
import com.mytuin.gardenplanner.domain.transfer.PlantCsvCodec
import com.mytuin.gardenplanner.domain.transfer.PlantImportCandidate
import com.mytuin.gardenplanner.domain.transfer.PlantImportFormat
import com.mytuin.gardenplanner.domain.transfer.PlantImportMatchReason
import com.mytuin.gardenplanner.domain.transfer.PlantImportPreview
import com.mytuin.gardenplanner.domain.transfer.PlantImportReport
import com.mytuin.gardenplanner.domain.transfer.PlantPackEntry
import com.mytuin.gardenplanner.domain.transfer.PlantPackMetadata
import com.mytuin.gardenplanner.domain.transfer.PlantPackParser
import com.mytuin.gardenplanner.domain.transfer.ValidationIssue
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * Multi-stage importer for JSON plant knowledge packs (v1/v2) and CSV
 * plant/cultivar lists:
 * 1) [inspect] validates structure, vocabularies, bounds, rotation groups, and diffs.
 * 2) [apply] executes chosen Skip / Merge / Copy resolutions in an atomic transaction.
 */
@Suppress("TooManyFunctions", "LongParameterList")
class ImportPlantKnowledge
    @Inject
    constructor(
        private val plantRepository: PlantRepository,
        private val writeRepository: PlantKnowledgeWriteRepository,
        private val idGenerator: IdGenerator,
        private val clock: Clock,
        private val transactionRunner: TransactionRunner,
        private val rotationGroupRepository: RotationGroupRepository,
        private val sourceRepository: SourceRepository,
        private val problemRepository: ProblemRepository,
    ) {
        private val relationWriter =
            PlantImportRelationWriter(plantRepository, writeRepository, sourceRepository, problemRepository)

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
            val existingPlants = plantRepository.observePlants().first().filter { it.isCatalogVisible() }
            val parsed =
                when (format) {
                    PlantImportFormat.JSON_PACK -> PlantPackParser.parse(rawText)
                    PlantImportFormat.CSV_SPREADSHEET ->
                        PlantCsvCodec.parse(rawText) { ref -> findMatchingPlant(ref, existingPlants) }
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
            val allIssues = parsed.issues + validateRotationGroups(pack.entries)
            val candidates = pack.entries.mapIndexed { idx, entry -> buildCandidate(idx, entry, existingPlants) }
            return PlantImportPreview(
                format = format,
                packMetadata = pack.metadata,
                isValid = true,
                candidates = candidates,
                issues = allIssues,
                sources = pack.sources,
            )
        }

        private class ApplyContext(
            val existingCultivars: MutableList<Cultivar>,
            val existingCultivarIds: MutableSet<String>,
            val knownPlantIds: MutableSet<String>,
            val knownSourceIds: MutableSet<String>,
            val now: Long,
            val warnings: MutableList<String> = mutableListOf(),
            val plantIdRemap: MutableMap<String, String> = mutableMapOf(),
            val deferredLinks: MutableList<DeferredPlantLinks> = mutableListOf(),
            var importedPlants: Int = 0,
            var mergedPlants: Int = 0,
            var copiedPlants: Int = 0,
            var skippedPlants: Int = 0,
            var importedCultivars: Int = 0,
        )

        suspend fun apply(
            preview: PlantImportPreview,
            choices: Map<String, ImportConflictChoice>,
        ): PlantImportReport {
            val allCultivars = plantRepository.getAllCultivars()
            val existingCultivars = allCultivars.filter { it.isCatalogVisible() }.toMutableList()
            val ctx =
                ApplyContext(
                    existingCultivars = existingCultivars,
                    existingCultivarIds = allCultivars.mapTo(HashSet()) { it.id },
                    knownPlantIds = plantRepository.observePlants().first().mapTo(HashSet()) { it.id },
                    knownSourceIds = sourceRepository.observeAllSources().first().mapTo(HashSet()) { it.id },
                    now = clock.nowMillis(),
                )
            var importedSources = 0
            var linkCounts = LinkImportCounts()
            transactionRunner.runInTransaction {
                importedSources = relationWriter.insertMissingSources(preview.sources, ctx.now, ctx.knownSourceIds)
                preview.candidates.forEach { applyCandidate(it, choices[it.key] ?: it.defaultChoice, ctx) }
                linkCounts =
                    relationWriter.writeDeferredLinks(
                        deferred = ctx.deferredLinks,
                        knownPlantIds = ctx.knownPlantIds,
                        plantIdRemap = ctx.plantIdRemap,
                        knownSourceIds = ctx.knownSourceIds,
                        knownCultivarIds = ctx.existingCultivarIds,
                        warnings = ctx.warnings,
                    )
            }
            return PlantImportReport(
                importedPlants = ctx.importedPlants,
                mergedPlants = ctx.mergedPlants,
                copiedPlants = ctx.copiedPlants,
                skippedPlants = ctx.skippedPlants,
                importedCultivars = ctx.importedCultivars,
                warnings = ctx.warnings,
                importedSources = importedSources,
                importedPlantSources = linkCounts.plantSources,
                importedRelationships = linkCounts.relationships,
                importedProblemRelationships = linkCounts.problemRelationships,
            )
        }

        private suspend fun applyCandidate(
            candidate: PlantImportCandidate,
            choice: ImportConflictChoice,
            ctx: ApplyContext,
        ) {
            when {
                candidate.existingPlant == null -> {
                    val result =
                        writeNewPlant(
                            entry = candidate.entry,
                            knownPlantIds = ctx.knownPlantIds,
                            existingCultivarIds = ctx.existingCultivarIds,
                            now = ctx.now,
                            warnings = ctx.warnings,
                        )
                    ctx.knownPlantIds += result.targetPlantId
                    if (result.targetPlantId != candidate.entry.plant.id &&
                        candidate.entry.plant.id
                            .isNotBlank()
                    ) {
                        ctx.plantIdRemap[candidate.entry.plant.id] = result.targetPlantId
                    }
                    ctx.deferredLinks += result
                    ctx.importedPlants++
                    ctx.importedCultivars += candidate.entry.cultivars.size
                }
                choice == ImportConflictChoice.SKIP -> ctx.skippedPlants++
                choice == ImportConflictChoice.CREATE_COPY -> {
                    val result =
                        writeCopiedPlant(candidate.entry, candidate.existingPlant, ctx.existingCultivarIds, ctx.now, ctx.warnings)
                    ctx.knownPlantIds += result.targetPlantId
                    ctx.plantIdRemap[candidate.entry.plant.id] = result.targetPlantId
                    ctx.deferredLinks += result
                    ctx.copiedPlants++
                    ctx.importedCultivars += candidate.entry.cultivars.size
                }
                choice == ImportConflictChoice.MERGE -> {
                    val (added, links) =
                        mergeIntoExisting(
                            candidate.entry,
                            candidate.existingPlant,
                            ctx.existingCultivars,
                            ctx.existingCultivarIds,
                            ctx.now,
                            ctx.warnings,
                        )
                    ctx.plantIdRemap[candidate.entry.plant.id] = links.targetPlantId
                    ctx.deferredLinks += links
                    ctx.mergedPlants++
                    ctx.importedCultivars += added
                }
            }
        }

        private suspend fun validateRotationGroups(entries: List<PlantPackEntry>): List<ValidationIssue> {
            val systemIds = rotationGroupRepository.observeSystemGroups().first().mapTo(HashSet()) { it.id }
            if (systemIds.isEmpty()) return emptyList()
            val warnings = mutableListOf<ValidationIssue>()
            val hint = systemIds.sorted().take(MAX_ROTATION_HINT_COUNT).joinToString(", ")
            entries.forEach { entry ->
                entry.multiValues.filterIsInstance<PlantMultiValue.Rotation>().forEach { rot ->
                    if (rot.rotationGroupId !in systemIds) {
                        warnings +=
                            ValidationIssue(
                                IssueSeverity.WARNING,
                                "${entry.plant.id}.rotation_group",
                                "Unknown rotation group '${rot.rotationGroupId}' on '${entry.plant.canonicalName}'. " +
                                    "Known system groups include: $hint.",
                            )
                    }
                }
            }
            return warnings
        }

        private fun findMatchingPlant(
            ref: String,
            existingPlants: List<Plant>,
        ): Plant? {
            val trimmed = ref.trim()
            return existingPlants.firstOrNull { it.id == trimmed }
                ?: existingPlants.firstOrNull { it.scientificName.equals(trimmed, ignoreCase = true) }
                ?: existingPlants.firstOrNull { it.canonicalName.equals(trimmed, ignoreCase = true) }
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
            return PlantImportCandidate(
                key = "${entry.plant.id}_$index",
                entry = entry,
                existingPlant = existing,
                matchReason = reason,
                isBuiltInTarget = isBuiltIn,
                diffSummary = buildDiffSummary(entry, existing),
                defaultChoice = if (existing == null) ImportConflictChoice.CREATE_COPY else ImportConflictChoice.MERGE,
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
            val totalLinks = entry.plantSources.size + entry.relationships.size + entry.problemRelationships.size
            if (totalLinks > 0) notes += "$totalLinks link(s)"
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
            knownPlantIds: Set<String>,
            existingCultivarIds: MutableSet<String>,
            now: Long,
            warnings: MutableList<String>,
        ): DeferredPlantLinks {
            val targetId =
                entry.plant.id.takeIf { it.isNotBlank() && it !in knownPlantIds }
                    ?: idGenerator.newPlantId()
            val remapChildren = targetId != entry.plant.id
            val plant =
                entry.plant.copy(
                    id = targetId,
                    createdAt = entry.plant.createdAt.takeIf { it > 0L } ?: now,
                    updatedAt = now,
                    dataOrigin = entry.plant.dataOrigin.takeIf { it != DataOrigin.BUILT_IN } ?: DataOrigin.USER_IMPORTED,
                )
            writeRepository.upsertPlant(plant)
            val cultivarMap = writeChildrenForPlant(entry, targetId, remapChildren, existingCultivarIds, now, warnings)
            return DeferredPlantLinks(entry, targetId, preserveExisting = false, cultivarMap = cultivarMap)
        }

        private suspend fun writeCopiedPlant(
            entry: PlantPackEntry,
            existing: Plant,
            existingCultivarIds: MutableSet<String>,
            now: Long,
            warnings: MutableList<String>,
        ): DeferredPlantLinks {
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
            val cultivarMap = writeChildrenForPlant(entry, newPlantId, true, existingCultivarIds, now, warnings)
            return DeferredPlantLinks(entry, newPlantId, preserveExisting = false, cultivarMap = cultivarMap)
        }

        @Suppress("LongParameterList")
        private suspend fun mergeIntoExisting(
            entry: PlantPackEntry,
            existing: Plant,
            existingCultivars: MutableList<Cultivar>,
            existingCultivarIds: MutableSet<String>,
            now: Long,
            warnings: MutableList<String>,
        ): Pair<Int, DeferredPlantLinks> {
            val targetId = existing.id
            val isBuiltIn = existing.dataOrigin == DataOrigin.BUILT_IN
            if (isBuiltIn) {
                warnings +=
                    "Protected built-in '${existing.canonicalName}': kept existing species defaults and facts; " +
                    "added missing facts, notes, and cultivars."
            } else {
                writeRepository.upsertPlant(mergePlantFields(existing, entry.plant, now))
            }
            val (addedCultivars, cultivarMap, protectedCultivarIds) =
                mergeCultivarsForPlant(entry, targetId, existingCultivars, existingCultivarIds, now, warnings)
            entry.cultivarOverrides.forEach { ov ->
                val resolvedCid = cultivarMap[ov.cultivarId] ?: ov.cultivarId
                when {
                    resolvedCid in protectedCultivarIds ||
                        existingCultivars.any { it.id == resolvedCid && it.dataOrigin == DataOrigin.BUILT_IN } ->
                        warnings += "Protected built-in cultivar override for '$resolvedCid' was kept unchanged."
                    resolvedCid in existingCultivarIds ->
                        writeRepository.upsertCultivarOverride(ov.copy(cultivarId = resolvedCid))
                    else ->
                        warnings += "Skipped trait override for missing cultivar '${ov.cultivarId}'."
                }
            }
            mergeAliases(entry, targetId)
            relationWriter.writeFactsAndNotes(entry, targetId, preserveExisting = isBuiltIn)
            return addedCultivars to DeferredPlantLinks(entry, targetId, preserveExisting = isBuiltIn, cultivarMap = cultivarMap)
        }

        @Suppress("LongParameterList")
        private suspend fun mergeCultivarsForPlant(
            entry: PlantPackEntry,
            targetId: String,
            existingCultivars: MutableList<Cultivar>,
            existingCultivarIds: MutableSet<String>,
            now: Long,
            warnings: MutableList<String>,
        ): Triple<Int, Map<String, String>, Set<String>> {
            val cultivarMap = mutableMapOf<String, String>()
            val protectedCultivarIds = mutableSetOf<String>()
            var added = 0
            val cultivarsForPlant = existingCultivars.filter { it.plantId == targetId }.toMutableList()
            entry.cultivars.forEach { cv ->
                val matched =
                    cultivarsForPlant.firstOrNull { it.id == cv.id }
                        ?: cultivarsForPlant.firstOrNull { it.name.equals(cv.name.trim(), ignoreCase = true) }
                val fallbackId =
                    cv.id.takeIf { it.isNotBlank() && it !in existingCultivarIds } ?: idGenerator.newCultivarId()
                val resolvedId = matched?.id ?: fallbackId
                cultivarMap[cv.id] = resolvedId
                existingCultivarIds += resolvedId
                if (matched?.dataOrigin == DataOrigin.BUILT_IN) {
                    protectedCultivarIds += resolvedId
                    return@forEach
                }
                val trimmedName = cv.name.trim()
                val otherNames =
                    cultivarsForPlant
                        .filter { it.id != resolvedId }
                        .mapTo(HashSet()) { it.name.trim().lowercase() }
                val finalName = uniqueCultivarName(trimmedName, otherNames)
                if (finalName != trimmedName) {
                    warnings += "Renamed merged cultivar '$trimmedName' to '$finalName' to avoid a name collision."
                }
                val updated = mergeSingleCultivar(cv.copy(name = finalName), matched, resolvedId, targetId, now)
                writeRepository.upsertCultivar(updated)
                if (matched == null) {
                    cultivarsForPlant += updated
                    existingCultivars += updated
                    added++
                } else {
                    val plantIdx = cultivarsForPlant.indexOfFirst { it.id == matched.id }
                    if (plantIdx >= 0) cultivarsForPlant[plantIdx] = updated
                    val allIdx = existingCultivars.indexOfFirst { it.id == matched.id }
                    if (allIdx >= 0) existingCultivars[allIdx] = updated
                }
            }
            return Triple(added, cultivarMap, protectedCultivarIds)
        }

        private fun mergeSingleCultivar(
            incoming: Cultivar,
            matched: Cultivar?,
            resolvedId: String,
            targetId: String,
            now: Long,
        ): Cultivar =
            incoming.copy(
                id = resolvedId,
                plantId = targetId,
                name = incoming.name.trim(),
                description = incoming.description ?: matched?.description,
                notes = incoming.notes ?: matched?.notes,
                createdAt = matched?.createdAt ?: incoming.createdAt.takeIf { it > 0L } ?: now,
                updatedAt = now,
                dataOrigin = incoming.dataOrigin.takeIf { it != DataOrigin.BUILT_IN } ?: DataOrigin.USER_IMPORTED,
                iconKey = incoming.iconKey ?: matched?.iconKey,
            )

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

        @Suppress("LongParameterList")
        private suspend fun writeChildrenForPlant(
            entry: PlantPackEntry,
            targetPlantId: String,
            remapIds: Boolean,
            existingCultivarIds: MutableSet<String>,
            now: Long,
            warnings: MutableList<String>,
        ): Map<String, String> {
            val aliases =
                entry.aliases.map { alias ->
                    val id = if (remapIds || alias.id.isBlank()) idGenerator.newPlantAliasId() else alias.id
                    alias.copy(id = id, plantId = targetPlantId)
                }
            if (aliases.isNotEmpty()) {
                writeRepository.replaceAliasesForPlant(targetPlantId, aliases)
            }
            val cultivarMap = writeCultivarsAndOverrides(entry, targetPlantId, remapIds, existingCultivarIds, now, warnings)
            relationWriter.writeFactsAndNotes(entry, targetPlantId, preserveExisting = false)
            return cultivarMap
        }

        @Suppress("LongParameterList")
        private suspend fun writeCultivarsAndOverrides(
            entry: PlantPackEntry,
            targetPlantId: String,
            remapIds: Boolean,
            existingCultivarIds: MutableSet<String>,
            now: Long,
            warnings: MutableList<String>,
        ): Map<String, String> {
            val cultivarMap = mutableMapOf<String, String>()
            val usedLowerNames = mutableSetOf<String>()
            entry.cultivars.forEach { cv ->
                val newCid =
                    if (remapIds || cv.id.isBlank() || cv.id in existingCultivarIds) {
                        idGenerator.newCultivarId()
                    } else {
                        cv.id
                    }
                val trimmedName = cv.name.trim()
                val finalName = uniqueCultivarName(trimmedName, usedLowerNames)
                if (finalName != trimmedName) {
                    warnings += "Renamed duplicate cultivar '$trimmedName' to '$finalName' on '${entry.plant.canonicalName}'."
                }
                usedLowerNames += finalName.lowercase()
                cultivarMap[cv.id] = newCid
                existingCultivarIds += newCid
                writeRepository.upsertCultivar(
                    Cultivar(
                        id = newCid,
                        plantId = targetPlantId,
                        name = finalName,
                        description = cv.description,
                        notes = cv.notes,
                        status = cv.status,
                        createdAt = if (remapIds || cv.createdAt <= 0L) now else cv.createdAt,
                        updatedAt = now,
                        dataOrigin = cv.dataOrigin.takeIf { it != DataOrigin.BUILT_IN } ?: DataOrigin.USER_IMPORTED,
                        packId = cv.packId,
                        iconKey = cv.iconKey,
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
            return cultivarMap
        }

        private fun mergePlantFields(
            existing: Plant,
            incoming: Plant,
            now: Long,
        ): Plant = mergeSecondaryTraits(mergeEnvironment(mergeTaxonomy(existing, incoming, now), incoming), incoming)

        private fun mergeTaxonomy(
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
                updatedAt = now,
            )

        private fun mergeEnvironment(
            existing: Plant,
            incoming: Plant,
        ): Plant =
            existing.copy(
                lightRequirement = incoming.lightRequirement ?: existing.lightRequirement,
                shadeTolerance = incoming.shadeTolerance ?: existing.shadeTolerance,
                temperatureClass = incoming.temperatureClass ?: existing.temperatureClass,
                frostSensitivity = incoming.frostSensitivity ?: existing.frostSensitivity,
                heatTolerance = incoming.heatTolerance ?: existing.heatTolerance,
                droughtTolerance = incoming.droughtTolerance ?: existing.droughtTolerance,
                salinityTolerance = incoming.salinityTolerance ?: existing.salinityTolerance,
                waterloggingTolerance = incoming.waterloggingTolerance ?: existing.waterloggingTolerance,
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
                fertilityRequirement = incoming.fertilityRequirement ?: existing.fertilityRequirement,
                toxicity = incoming.toxicity ?: existing.toxicity,
            )

        private companion object {
            const val MAX_ROTATION_HINT_COUNT = 4
        }
    }
