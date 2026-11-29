package com.mytuin.gardenplanner.ui.plants

import com.mytuin.gardenplanner.domain.transfer.ImportConflictChoice
import com.mytuin.gardenplanner.domain.transfer.PlantImportPreview
import com.mytuin.gardenplanner.domain.transfer.PlantImportReport

data class PlantImportExportUiState(
    val isBusy: Boolean = false,
    val preview: PlantImportPreview? = null,
    val conflictChoices: Map<String, ImportConflictChoice> = emptyMap(),
    val lastReport: PlantImportReport? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)
