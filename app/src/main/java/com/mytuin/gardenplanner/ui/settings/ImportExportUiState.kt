package com.mytuin.gardenplanner.ui.settings

import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.transfer.BackupSection
import com.mytuin.gardenplanner.domain.transfer.ConflictPolicy
import com.mytuin.gardenplanner.domain.transfer.ImportPreviewSummary
import com.mytuin.gardenplanner.domain.transfer.ImportResultReport
import com.mytuin.gardenplanner.domain.transfer.MissingPlantResolution

data class ImportExportUiState(
    val isLoading: Boolean = true,
    val garden: Garden? = null,
    val selectedSections: Set<BackupSection> = BackupSection.entries.toSet(),
    val isBusy: Boolean = false,
    val preview: ImportPreviewSummary? = null,
    val conflictPolicy: ConflictPolicy = ConflictPolicy.SKIP_EXISTING,
    val missingPlantResolutions: Map<String, MissingPlantResolution> = emptyMap(),
    val catalogPlants: List<Plant> = emptyList(),
    val lastResult: ImportResultReport? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
) {
    val isCompleteBackup: Boolean
        get() = selectedSections.containsAll(BackupSection.entries)
}
