package com.mytuin.gardenplanner.ui.settings

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.files.FileAccess
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.model.plant.isCatalogVisible
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.transfer.BackupSection
import com.mytuin.gardenplanner.domain.transfer.ConflictPolicy
import com.mytuin.gardenplanner.domain.transfer.MissingPlantAction
import com.mytuin.gardenplanner.domain.transfer.MissingPlantResolution
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.SetActiveGarden
import com.mytuin.gardenplanner.domain.usecases.transfer.ExportGardenBackup
import com.mytuin.gardenplanner.domain.usecases.transfer.ImportGardenBackup
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Suppress("LongParameterList", "TooManyFunctions")
@HiltViewModel
class ImportExportViewModel
    @Inject
    constructor(
        private val observeActiveGarden: ObserveActiveGarden,
        private val setActiveGarden: SetActiveGarden,
        private val exportGardenBackup: ExportGardenBackup,
        private val importGardenBackup: ImportGardenBackup,
        private val plantRepository: PlantRepository,
        private val fileAccess: FileAccess,
        private val clock: Clock,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(ImportExportUiState())
        val uiState: StateFlow<ImportExportUiState> = _uiState.asStateFlow()

        init {
            observeGarden()
            observeCatalogPlants()
        }

        private fun observeGarden() {
            viewModelScope.launch {
                observeActiveGarden().collect { activeGarden ->
                    _uiState.update { it.copy(isLoading = false, garden = activeGarden) }
                }
            }
        }

        private fun observeCatalogPlants() {
            viewModelScope.launch {
                plantRepository.observePlants().collect { plants ->
                    val usable =
                        plants
                            .filter { it.isCatalogVisible() }
                            .sortedBy { it.canonicalName.lowercase() }
                    _uiState.update { it.copy(catalogPlants = usable) }
                }
            }
        }

        fun suggestedFileName(): String {
            val date = Instant.ofEpochMilli(clock.nowMillis()).atZone(uiState.value.garden.resolvedZoneId()).toLocalDate()
            val slug =
                uiState.value.garden
                    ?.name
                    ?.lowercase()
                    ?.replace(Regex("[^a-z0-9]+"), "-")
                    ?.trim('-')
                    ?.ifBlank { "garden" }
                    ?: "garden"
            return "mytuin-$slug-$date.json"
        }

        fun toggleSection(section: BackupSection) {
            _uiState.update { state ->
                val next =
                    if (section in state.selectedSections) {
                        state.selectedSections - section
                    } else {
                        state.selectedSections + section
                    }
                state.copy(selectedSections = next, errorMessage = null)
            }
        }

        fun selectComplete() {
            _uiState.update { it.copy(selectedSections = BackupSection.entries.toSet(), errorMessage = null) }
        }

        fun exportToUri(uri: String) {
            val state = _uiState.value
            if (state.isBusy) return
            val garden = state.garden
            if (garden == null) {
                _uiState.update { it.copy(errorMessage = "Create a garden before exporting a backup.") }
                return
            }
            if (state.selectedSections.isEmpty()) {
                _uiState.update { it.copy(errorMessage = "Select at least one section to export.") }
                return
            }
            viewModelScope.launch {
                _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
                try {
                    val result = exportGardenBackup(garden.id, state.selectedSections)
                    val (bundle, json) = result.getOrThrow()
                    fileAccess.writeText(uri, json)
                    val note =
                        if (bundle.isComplete) {
                            "Complete backup exported (${bundle.growingSpaces.size} spaces, ${bundle.plantInstances.size} plants)."
                        } else {
                            val spacesCount = bundle.growingSpaces.size
                            val plantsCount = bundle.plantInstances.size
                            "Selective export saved ($spacesCount spaces, $plantsCount plants). Not a complete backup."
                        }
                    _uiState.update { it.copy(isBusy = false, statusMessage = note) }
                } catch (e: IOException) {
                    handleFailure("Export failed", e, "Export failed.")
                } catch (e: SecurityException) {
                    handleFailure("Export failed", e, "Export failed.")
                } catch (e: DomainError) {
                    handleFailure("Export failed", e, "Export failed.")
                } catch (e: IllegalArgumentException) {
                    handleFailure("Export failed", e, "Export failed.")
                } catch (e: IllegalStateException) {
                    handleFailure("Export failed", e, "Export failed.")
                }
            }
        }

        fun inspectUri(uri: String) {
            if (_uiState.value.isBusy) return
            viewModelScope.launch {
                _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null, lastResult = null) }
                try {
                    val json = fileAccess.readText(uri)
                    val summary = importGardenBackup.inspect(json)
                    val defaultResolutions =
                        summary.missingPlantReferences.associate { ref ->
                            ref.plantId to MissingPlantResolution(MissingPlantAction.CREATE_PLACEHOLDER)
                        }
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            preview = summary,
                            missingPlantResolutions = defaultResolutions,
                        )
                    }
                } catch (e: IOException) {
                    handleFailure("Import inspect failed", e, "Unable to read backup file.")
                } catch (e: SecurityException) {
                    handleFailure("Import inspect failed", e, "Unable to read backup file.")
                } catch (e: IllegalArgumentException) {
                    handleFailure("Import inspect failed", e, "Unable to read backup file.")
                }
            }
        }

        fun setConflictPolicy(policy: ConflictPolicy) {
            _uiState.update { it.copy(conflictPolicy = policy) }
        }

        fun setMissingPlantResolution(
            missingPlantId: String,
            resolution: MissingPlantResolution,
        ) {
            _uiState.update { state ->
                state.copy(missingPlantResolutions = state.missingPlantResolutions + (missingPlantId to resolution))
            }
        }

        fun clearPreview() {
            _uiState.update { it.copy(preview = null, missingPlantResolutions = emptyMap(), errorMessage = null) }
        }

        fun confirmImport() {
            val state = _uiState.value
            if (state.isBusy) return
            val bundle = state.preview?.bundle ?: return
            viewModelScope.launch {
                _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
                try {
                    val report = importGardenBackup.apply(bundle, state.conflictPolicy, state.missingPlantResolutions)
                    report.importedGardenId?.let { setActiveGarden(it) }
                    val totalImported = report.importedCounts.values.sum()
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            preview = null,
                            missingPlantResolutions = emptyMap(),
                            lastResult = report,
                            statusMessage = "Imported $totalImported records.",
                        )
                    }
                } catch (e: DomainError) {
                    handleFailure("Import apply failed", e, "Import failed.")
                } catch (e: IllegalArgumentException) {
                    handleFailure("Import apply failed", e, "Import failed.")
                } catch (e: IllegalStateException) {
                    handleFailure("Import apply failed", e, "Import failed.")
                }
            }
        }

        private fun handleFailure(
            logMsg: String,
            error: Throwable,
            fallback: String,
        ) {
            Log.w(TAG, logMsg, error)
            _uiState.update { it.copy(isBusy = false, errorMessage = error.message ?: fallback) }
        }

        fun clearMessages() {
            _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
        }

        private companion object {
            const val TAG = "ImportExportViewModel"
        }
    }
