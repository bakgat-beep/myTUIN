package com.mytuin.gardenplanner.domain.transfer

import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantAlias
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.PlantNote
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin

const val PLANT_PACK_FORMAT = "mytuin_plant_pack"
const val PLANT_PACK_VERSION = 1

enum class PlantImportFormat {
    JSON_PACK,
    CSV_SPREADSHEET,
}

enum class ImportConflictChoice {
    SKIP,
    MERGE,
    CREATE_COPY,
}

enum class PlantImportMatchReason {
    NEW_PLANT,
    ID_MATCH,
    SCIENTIFIC_NAME_MATCH,
    CANONICAL_NAME_MATCH,
}

data class PlantPackMetadata(
    val packId: String? = null,
    val packName: String? = null,
    val packVersion: String? = null,
    val origin: DataOrigin = DataOrigin.USER_IMPORTED,
)

data class PlantPackEntry(
    val plant: Plant,
    val aliases: List<PlantAlias> = emptyList(),
    val cultivars: List<Cultivar> = emptyList(),
    val cultivarOverrides: List<CultivarTraitOverride> = emptyList(),
    val multiValues: List<PlantMultiValue> = emptyList(),
    val numericFacts: List<PlantNumericFact> = emptyList(),
    val temporalFacts: List<PlantTemporalFact> = emptyList(),
    val notes: List<PlantNote> = emptyList(),
)

data class PlantPack(
    val metadata: PlantPackMetadata = PlantPackMetadata(),
    val entries: List<PlantPackEntry> = emptyList(),
)

data class PlantImportCandidate(
    val key: String,
    val entry: PlantPackEntry,
    val existingPlant: Plant?,
    val matchReason: PlantImportMatchReason,
    val isBuiltInTarget: Boolean,
    val diffSummary: List<String>,
    val defaultChoice: ImportConflictChoice,
)

data class PlantImportPreview(
    val format: PlantImportFormat,
    val packMetadata: PlantPackMetadata,
    val isValid: Boolean,
    val candidates: List<PlantImportCandidate>,
    val issues: List<ValidationIssue>,
)

data class PlantImportReport(
    val importedPlants: Int,
    val mergedPlants: Int,
    val copiedPlants: Int,
    val skippedPlants: Int,
    val importedCultivars: Int,
    val warnings: List<String> = emptyList(),
)

enum class MissingPlantAction {
    CREATE_PLACEHOLDER,
    MAP_TO_EXISTING,
    SKIP,
}

data class MissingPlantResolution(
    val action: MissingPlantAction,
    val targetPlantId: String? = null,
)
