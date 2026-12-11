package com.mytuin.gardenplanner.ui.plants

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.files.FileAccess
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.transfer.ImportConflictChoice
import com.mytuin.gardenplanner.domain.transfer.PlantCsvCodec
import com.mytuin.gardenplanner.domain.transfer.PlantImportFormat
import com.mytuin.gardenplanner.domain.transfer.PlantPackSerializer
import com.mytuin.gardenplanner.domain.usecases.transfer.ExportPlantKnowledge
import com.mytuin.gardenplanner.domain.usecases.transfer.ImportPlantKnowledge
import com.mytuin.gardenplanner.domain.usecases.transfer.PlantExportScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import java.time.Instant
import java.time.ZoneOffset
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Suppress("TooManyFunctions")
@HiltViewModel
class PlantImportExportViewModel
    @Inject
    constructor(
        private val importPlantKnowledge: ImportPlantKnowledge,
        private val exportPlantKnowledge: ExportPlantKnowledge,
        private val fileAccess: FileAccess,
        private val clock: Clock,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(PlantImportExportUiState())
        val uiState: StateFlow<PlantImportExportUiState> = _uiState.asStateFlow()

        fun suggestedExportFileName(format: PlantImportFormat): String {
            val date = Instant.ofEpochMilli(clock.nowMillis()).atZone(ZoneOffset.UTC).toLocalDate()
            val ext = if (format == PlantImportFormat.JSON_PACK) "json" else "csv"
            return "mytuin-custom-plants-$date.$ext"
        }

        fun suggestedTemplateFileName(format: PlantImportFormat): String =
            if (format == PlantImportFormat.JSON_PACK) "mytuin-plant-pack-template.json" else "mytuin-plants-template.csv"

        fun inspectUri(uri: String) {
            if (_uiState.value.isBusy) return
            viewModelScope.launch {
                _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null, lastReport = null) }
                try {
                    val rawText = fileAccess.readText(uri)
                    val explicitFormat =
                        when {
                            uri.endsWith(".csv", ignoreCase = true) -> PlantImportFormat.CSV_SPREADSHEET
                            uri.endsWith(".json", ignoreCase = true) -> PlantImportFormat.JSON_PACK
                            else -> null
                        }
                    val preview = importPlantKnowledge.inspect(rawText, explicitFormat)
                    val initialChoices = preview.candidates.associate { it.key to it.defaultChoice }
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            preview = preview,
                            conflictChoices = initialChoices,
                        )
                    }
                } catch (e: IOException) {
                    handleFailure("Plant inspect failed", e, "Unable to read plant file.")
                } catch (e: SecurityException) {
                    handleFailure("Plant inspect failed", e, "Unable to read plant file.")
                } catch (e: IllegalArgumentException) {
                    handleFailure("Plant inspect failed", e, "Unable to parse plant file.")
                }
            }
        }

        fun setCandidateChoice(
            key: String,
            choice: ImportConflictChoice,
        ) {
            _uiState.update { state ->
                state.copy(conflictChoices = state.conflictChoices + (key to choice))
            }
        }

        fun setAllConflictChoices(choice: ImportConflictChoice) {
            _uiState.update { state ->
                val updated =
                    state.preview
                        ?.candidates
                        .orEmpty()
                        .filter { it.existingPlant != null }
                        .associate { it.key to choice }
                state.copy(conflictChoices = state.conflictChoices + updated)
            }
        }

        fun clearPreview() {
            _uiState.update { it.copy(preview = null, conflictChoices = emptyMap(), errorMessage = null) }
        }

        fun confirmImport() {
            val state = _uiState.value
            if (state.isBusy) return
            val preview = state.preview ?: return
            if (!preview.isValid) return
            viewModelScope.launch {
                _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
                try {
                    val report = importPlantKnowledge.apply(preview, state.conflictChoices)
                    val totalAdded = report.importedPlants + report.mergedPlants + report.copiedPlants
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            preview = null,
                            conflictChoices = emptyMap(),
                            lastReport = report,
                            statusMessage = "Processed $totalAdded plant(s), ${report.importedCultivars} cultivar(s).",
                        )
                    }
                } catch (e: DomainError) {
                    handleFailure("Plant import failed", e, "Plant import failed.")
                } catch (e: IllegalArgumentException) {
                    handleFailure("Plant import failed", e, "Plant import failed.")
                } catch (e: IllegalStateException) {
                    handleFailure("Plant import failed", e, "Plant import failed.")
                }
            }
        }

        fun exportCustomPlants(
            uri: String,
            format: PlantImportFormat,
        ) {
            if (_uiState.value.isBusy) return
            viewModelScope.launch {
                _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
                try {
                    val (pack, text) = exportPlantKnowledge(PlantExportScope.CUSTOM_ONLY, format).getOrThrow()
                    fileAccess.writeText(uri, text)
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            statusMessage = "Exported ${pack.entries.size} custom plant(s).",
                        )
                    }
                } catch (e: IOException) {
                    handleFailure("Plant export failed", e, "Plant export failed.")
                } catch (e: SecurityException) {
                    handleFailure("Plant export failed", e, "Plant export failed.")
                } catch (e: DomainError) {
                    handleFailure("Plant export failed", e, "Plant export failed.")
                } catch (e: IllegalStateException) {
                    handleFailure("Plant export failed", e, "Plant export failed.")
                }
            }
        }

        fun exportStarterTemplate(
            uri: String,
            format: PlantImportFormat,
        ) {
            if (_uiState.value.isBusy) return
            viewModelScope.launch {
                _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
                try {
                    val text =
                        when (format) {
                            PlantImportFormat.JSON_PACK -> PlantPackSerializer.starterTemplateJson()
                            PlantImportFormat.CSV_SPREADSHEET -> PlantCsvCodec.starterTemplateCsv()
                        }
                    fileAccess.writeText(uri, text)
                    _uiState.update {
                        it.copy(isBusy = false, statusMessage = "Starter template saved.")
                    }
                } catch (e: IOException) {
                    handleFailure("Template export failed", e, "Could not save starter template.")
                } catch (e: SecurityException) {
                    handleFailure("Template export failed", e, "Could not save starter template.")
                }
            }
        }

        fun clearMessages() {
            _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
        }

        private fun handleFailure(
            logMsg: String,
            error: Throwable,
            fallback: String,
        ) {
            Log.w(TAG, logMsg, error)
            _uiState.update { it.copy(isBusy = false, errorMessage = error.message ?: fallback) }
        }

        private companion object {
            const val TAG = "PlantTransferVM"
        }
    }
