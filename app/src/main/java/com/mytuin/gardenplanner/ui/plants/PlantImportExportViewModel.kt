package com.mytuin.gardenplanner.ui.plants

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.files.FileAccess
import com.mytuin.gardenplanner.domain.repository.RotationGroupRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.transfer.ImportConflictChoice
import com.mytuin.gardenplanner.domain.transfer.PlantCsvCodec
import com.mytuin.gardenplanner.domain.transfer.PlantImportFormat
import com.mytuin.gardenplanner.domain.transfer.PlantPackSerializer
import com.mytuin.gardenplanner.domain.transfer.PlantSchemaGuide
import com.mytuin.gardenplanner.domain.usecases.transfer.ExportPlantKnowledge
import com.mytuin.gardenplanner.domain.usecases.transfer.ImportPlantKnowledge
import com.mytuin.gardenplanner.domain.usecases.transfer.PlantExportScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import java.time.Instant
import java.time.ZoneOffset
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Suppress("TooManyFunctions")
@HiltViewModel
class PlantImportExportViewModel(
    private val importPlantKnowledge: ImportPlantKnowledge,
    private val exportPlantKnowledge: ExportPlantKnowledge,
    private val rotationGroupRepository: RotationGroupRepository,
    private val fileAccess: FileAccess,
    private val clock: Clock,
    private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {
    @Inject
    constructor(
        importPlantKnowledge: ImportPlantKnowledge,
        exportPlantKnowledge: ExportPlantKnowledge,
        rotationGroupRepository: RotationGroupRepository,
        fileAccess: FileAccess,
        clock: Clock,
    ) : this(
        importPlantKnowledge = importPlantKnowledge,
        exportPlantKnowledge = exportPlantKnowledge,
        rotationGroupRepository = rotationGroupRepository,
        fileAccess = fileAccess,
        clock = clock,
        ioDispatcher = Dispatchers.IO,
    )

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
                val preview =
                    withContext(ioDispatcher) {
                        val rawText = fileAccess.readText(uri)
                        val explicitFormat =
                            when {
                                uri.endsWith(".csv", ignoreCase = true) -> PlantImportFormat.CSV_SPREADSHEET
                                uri.endsWith(".json", ignoreCase = true) -> PlantImportFormat.JSON_PACK
                                else -> null
                            }
                        importPlantKnowledge.inspect(rawText, explicitFormat)
                    }
                val initialChoices = preview.candidates.associate { it.key to it.defaultChoice }
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        preview = preview,
                        conflictChoices = initialChoices,
                    )
                }
            } catch (e: IOException) {
                handleFailure("Plant inspect failed", e, R.string.plant_transfer_error_read_file)
            } catch (e: SecurityException) {
                handleFailure("Plant inspect failed", e, R.string.plant_transfer_error_read_file)
            } catch (e: IllegalArgumentException) {
                handleFailure("Plant inspect failed", e, R.string.plant_transfer_error_parse_file)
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
                val report = withContext(ioDispatcher) { importPlantKnowledge.apply(preview, state.conflictChoices) }
                val totalAdded = report.importedPlants + report.mergedPlants + report.copiedPlants
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        preview = null,
                        conflictChoices = emptyMap(),
                        lastReport = report,
                        statusMessage =
                            TransferMessage.Resource(
                                R.string.plant_transfer_status_processed_format,
                                listOf(totalAdded, report.importedCultivars),
                            ),
                    )
                }
            } catch (e: DomainError) {
                handleFailure("Plant import failed", e, R.string.plant_transfer_error_import_failed)
            } catch (e: IllegalArgumentException) {
                handleFailure("Plant import failed", e, R.string.plant_transfer_error_import_failed)
            } catch (e: IllegalStateException) {
                handleFailure("Plant import failed", e, R.string.plant_transfer_error_import_failed)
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
                val pack =
                    withContext(ioDispatcher) {
                        val (exportedPack, text) = exportPlantKnowledge(PlantExportScope.CUSTOM_ONLY, format).getOrThrow()
                        fileAccess.writeText(uri, text)
                        exportedPack
                    }
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        statusMessage =
                            TransferMessage.Resource(
                                R.string.plant_transfer_status_exported_format,
                                listOf(pack.entries.size),
                            ),
                    )
                }
            } catch (e: IOException) {
                handleFailure("Plant export failed", e, R.string.plant_transfer_error_export_failed)
            } catch (e: SecurityException) {
                handleFailure("Plant export failed", e, R.string.plant_transfer_error_export_failed)
            } catch (e: DomainError) {
                handleFailure("Plant export failed", e, R.string.plant_transfer_error_export_failed)
            } catch (e: IllegalStateException) {
                handleFailure("Plant export failed", e, R.string.plant_transfer_error_export_failed)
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
                withContext(ioDispatcher) {
                    val text =
                        when (format) {
                            PlantImportFormat.JSON_PACK -> PlantPackSerializer.starterTemplateJson()
                            PlantImportFormat.CSV_SPREADSHEET -> PlantCsvCodec.starterTemplateCsv()
                        }
                    fileAccess.writeText(uri, text)
                }
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        statusMessage = TransferMessage.Resource(R.string.plant_transfer_status_template_saved),
                    )
                }
            } catch (e: IOException) {
                handleFailure("Template export failed", e, R.string.plant_transfer_error_template_failed)
            } catch (e: SecurityException) {
                handleFailure("Template export failed", e, R.string.plant_transfer_error_template_failed)
            }
        }
    }

    fun exportSchemaGuide(uri: String) {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            try {
                withContext(ioDispatcher) {
                    val rotationIds = rotationGroupRepository.observeSystemGroups().first().map { it.id }
                    val guide = PlantSchemaGuide.generateMarkdown(rotationIds)
                    fileAccess.writeText(uri, guide)
                }
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        statusMessage = TransferMessage.Resource(R.string.plant_transfer_status_guide_saved),
                    )
                }
            } catch (e: IOException) {
                handleFailure("Schema guide export failed", e, R.string.plant_transfer_error_guide_failed)
            } catch (e: SecurityException) {
                handleFailure("Schema guide export failed", e, R.string.plant_transfer_error_guide_failed)
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    private fun handleFailure(
        logMsg: String,
        error: Throwable,
        fallbackResId: Int,
    ) {
        Log.w(TAG, logMsg, error)
        val msg =
            error.message?.takeIf { it.isNotBlank() }?.let { TransferMessage.Raw(it) }
                ?: TransferMessage.Resource(fallbackResId)
        _uiState.update { it.copy(isBusy = false, errorMessage = msg) }
    }

    companion object {
        const val SCHEMA_GUIDE_FILE_NAME = "mytuin-plant-schema-guide.md"
        private const val TAG = "PlantTransferVM"
    }
}
