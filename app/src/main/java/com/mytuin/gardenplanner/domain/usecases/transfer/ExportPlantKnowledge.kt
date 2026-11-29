package com.mytuin.gardenplanner.domain.usecases.transfer

import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.repository.PlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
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
 * structured JSON plant knowledge pack or an RFC-4180 CSV spreadsheet.
 */
class ExportPlantKnowledge
    @Inject
    constructor(
        private val plantRepository: PlantRepository,
        private val writeRepository: PlantKnowledgeWriteRepository,
    ) {
        suspend operator fun invoke(
            scope: PlantExportScope,
            format: PlantImportFormat,
            packName: String = "MyTuin Plant Pack",
        ): Result<Pair<PlantPack, String>> =
            runCatching {
                val allPlants = plantRepository.observePlants().first()
                val selectedPlants =
                    when (scope) {
                        PlantExportScope.CUSTOM_ONLY -> allPlants.filter { it.dataOrigin != DataOrigin.BUILT_IN }
                        PlantExportScope.ALL_CATALOG -> allPlants
                    }
                val entries = assembleEntries(selectedPlants)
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

            return plants.map { plant ->
                val cultivars = cultivarsByPlant[plant.id].orEmpty()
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
                )
            }
        }
    }
