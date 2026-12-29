package com.mytuin.gardenplanner.domain.usecases.transfer

import com.mytuin.gardenplanner.domain.error.runSuspendCatching
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.isCatalogVisible
import com.mytuin.gardenplanner.domain.repository.PlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.repository.SourceRepository
import com.mytuin.gardenplanner.domain.transfer.PlantCsvCodec
import com.mytuin.gardenplanner.domain.transfer.PlantImportFormat
import com.mytuin.gardenplanner.domain.transfer.PlantPack
import com.mytuin.gardenplanner.domain.transfer.PlantPackEntry
import com.mytuin.gardenplanner.domain.transfer.PlantPackMetadata
import com.mytuin.gardenplanner.domain.transfer.PlantPackSerializer
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import javax.inject.Inject
import kotlinx.coroutines.flow.first

enum class PlantExportScope {
    CUSTOM_ONLY,
    ALL_CATALOG,
}

/**
 * Exports custom/imported plant knowledge (or the entire catalog) into either a
 * structured JSON plant knowledge pack (v2, including sources and relationships)
 * or an RFC-4180 CSV spreadsheet.
 */
class ExportPlantKnowledge
    @Inject
    constructor(
        private val plantRepository: PlantRepository,
        private val writeRepository: PlantKnowledgeWriteRepository,
        private val sourceRepository: SourceRepository,
    ) {
        suspend operator fun invoke(
            scope: PlantExportScope,
            format: PlantImportFormat,
            packName: String = "MyTuin Plant Pack",
        ): Result<Pair<PlantPack, String>> =
            runSuspendCatching {
                val allPlants = plantRepository.observePlants().first().filter { it.isCatalogVisible() }
                val selectedPlants =
                    when (scope) {
                        PlantExportScope.CUSTOM_ONLY -> allPlants.filter { it.dataOrigin != DataOrigin.BUILT_IN }
                        PlantExportScope.ALL_CATALOG -> allPlants
                    }
                val entries = assembleEntries(selectedPlants)
                val referencedSourceIds = collectReferencedSourceIds(entries)
                val allSources = sourceRepository.observeAllSources().first()
                val sources = allSources.filter { it.id in referencedSourceIds }
                val pack =
                    PlantPack(
                        metadata =
                            PlantPackMetadata(
                                packId = "mytuin_export",
                                packName = packName,
                                packVersion = "1.0.0",
                                origin = DataOrigin.USER_CREATED,
                            ),
                        entries = entries,
                        sources = sources,
                    )
                val text =
                    when (format) {
                        PlantImportFormat.JSON_PACK -> PlantPackSerializer.serialize(pack)
                        PlantImportFormat.CSV_SPREADSHEET -> PlantCsvCodec.serialize(entries)
                    }
                pack to text
            }

        private suspend fun assembleEntries(plants: List<Plant>): List<PlantPackEntry> {
            val aliasesByPlant = writeRepository.getAllAliases().groupBy { it.plantId }
            val cultivarsByPlant = plantRepository.getAllCultivars().groupBy { it.plantId }
            val overrideByCultivar = writeRepository.getAllCultivarOverrides().associateBy { it.cultivarId }
            val multiByPlant = plantRepository.getAllMultiValues().groupBy { it.plantId }
            val numericByPlant = plantRepository.getAllNumericFacts().groupBy { it.plantId }
            val temporalByPlant = plantRepository.getAllTemporalFacts().groupBy { it.plantId }
            val notesByPlant = writeRepository.getAllNotes().groupBy { it.plantId }
            val plantSourcesByPlant = writeRepository.getAllSources().groupBy { it.plantId }
            val relationshipsByPlant = plantRepository.getAllRelationships().groupBy { it.plantId }
            val problemRelationshipsByPlant = plantRepository.getAllProblemRelationships().groupBy { it.plantId }

            return plants.map { plant ->
                val cultivars = cultivarsByPlant[plant.id].orEmpty().filter { it.isCatalogVisible() }
                val overrides = cultivars.mapNotNull { overrideByCultivar[it.id] }
                PlantPackEntry(
                    plant = plant,
                    aliases = aliasesByPlant[plant.id].orEmpty(),
                    cultivars = cultivars,
                    cultivarOverrides = overrides,
                    multiValues = multiByPlant[plant.id].orEmpty(),
                    numericFacts = numericByPlant[plant.id].orEmpty(),
                    temporalFacts = temporalByPlant[plant.id].orEmpty(),
                    notes = notesByPlant[plant.id].orEmpty(),
                    plantSources = plantSourcesByPlant[plant.id].orEmpty(),
                    relationships = relationshipsByPlant[plant.id].orEmpty(),
                    problemRelationships = problemRelationshipsByPlant[plant.id].orEmpty(),
                )
            }
        }

        private fun collectReferencedSourceIds(entries: List<PlantPackEntry>): Set<String> =
            buildSet {
                entries.forEach { entry ->
                    entry.plantSources.forEach { add(it.sourceId) }
                    entry.relationships.forEach { it.sourceId?.let(::add) }
                    entry.problemRelationships.forEach { it.sourceId?.let(::add) }
                }
            }
    }
