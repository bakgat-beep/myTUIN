package com.mytuin.gardenplanner.ui.settings

import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.R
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
import com.mytuin.gardenplanner.ui.components.safeUserErrorMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Suppress("LongParameterList", "TooManyFunctions")
@HiltViewModel
class ImportExportViewModel(
    private val observeActiveGarden: ObserveActiveGarden,
    private val setActiveGarden: SetActiveGarden,
    private val exportGardenBackup: ExportGardenBackup,
    private val importGardenBackup: ImportGardenBackup,
    private val plantRepository: PlantRepository,
    private val fileAccess: FileAccess,
    private val clock: Clock,
    private val ioDispatcher: CoroutineDispatcher,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {
    @Inject
    constructor(
        observeActiveGarden: ObserveActiveGarden,
        setActiveGarden: SetActiveGarden,
        exportGardenBackup: ExportGardenBackup,
        importGardenBackup: ImportGardenBackup,
        plantRepository: PlantRepository,
        fileAccess: FileAccess,
        clock: Clock,
        savedStateHandle: SavedStateHandle,
    ) : this(
        observeActiveGarden = observeActiveGarden,
        setActiveGarden = setActiveGarden,
        exportGardenBackup = exportGardenBackup,
        importGardenBackup = importGardenBackup,
        plantRepository = plantRepository,
        fileAccess = fileAccess,
        clock = clock,
        ioDispatcher = Dispatchers.IO,
        savedStateHandle = savedStateHandle,
    )

    private val _uiState =
        MutableStateFlow(
            ImportExportUiState(
                selectedSections =
                    savedStateHandle
                        .get<ArrayList<String>>(KEY_SELECTED_SECTIONS)
                        ?.mapNotNull { name -> BackupSection.entries.firstOrNull { it.name == name } }
                        ?.toSet()
                        ?: BackupSection.entries.toSet(),
                conflictPolicy =
                    savedStateHandle
                        .get<String>(KEY_CONFLICT_POLICY)
                        ?.let { name -> ConflictPolicy.entries.firstOrNull { it.name == name } }
                        ?: ConflictPolicy.SKIP_EXISTING,
            ),
        )
    val uiState: StateFlow<ImportExportUiState> = _uiState.asStateFlow()

    init {
        observeGarden()
        observeCatalogPlants()
    }

    private fun observeGarden() {
        viewModelScope.launch {
            observeActiveGarden()
                .catch { e ->
                    Log.w(TAG, "Failed to observe active garden", e)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = BackupMessage.Resource(R.string.import_export_error_load_garden),
                        )
                    }
                }.collect { activeGarden ->
                    _uiState.update { it.copy(isLoading = false, garden = activeGarden) }
                }
        }
    }

    private fun observeCatalogPlants() {
        viewModelScope.launch {
            plantRepository
                .observePlants()
                .map { plants ->
                    plants
                        .filter { it.isCatalogVisible() }
                        .sortedBy { it.canonicalName.lowercase() }
                }.flowOn(ioDispatcher)
                .catch { e ->
                    Log.w(TAG, "Failed to observe catalog plants", e)
                    _uiState.update {
                        it.copy(
                            errorMessage =
                                it.errorMessage ?: BackupMessage.Resource(R.string.plants_error_load),
                        )
                    }
                }.collect { usable ->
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
            savedStateHandle[KEY_SELECTED_SECTIONS] = ArrayList(next.map { it.name })
            state.copy(selectedSections = next, errorMessage = null)
        }
    }

    fun selectComplete() {
        val all = BackupSection.entries.toSet()
        savedStateHandle[KEY_SELECTED_SECTIONS] = ArrayList(all.map { it.name })
        _uiState.update { it.copy(selectedSections = all, errorMessage = null) }
    }

    fun exportToUri(uri: String) {
        val state = _uiState.value
        if (state.isBusy) return
        val garden = state.garden
        if (garden == null) {
            _uiState.update { it.copy(errorMessage = BackupMessage.Resource(R.string.import_export_error_no_garden)) }
            return
        }
        if (state.selectedSections.isEmpty()) {
            _uiState.update { it.copy(errorMessage = BackupMessage.Resource(R.string.import_export_error_no_sections)) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            try {
                val bundle =
                    withContext(ioDispatcher) {
                        val result = exportGardenBackup(garden.id, state.selectedSections)
                        val (exportedBundle, json) = result.getOrThrow()
                        fileAccess.writeText(uri, json)
                        exportedBundle
                    }
                val note =
                    if (bundle.isComplete) {
                        BackupMessage.Resource(
                            R.string.import_export_status_complete_exported,
                            listOf(bundle.growingSpaces.size, bundle.plantInstances.size),
                        )
                    } else {
                        BackupMessage.Resource(
                            R.string.import_export_status_selective_exported,
                            listOf(bundle.growingSpaces.size, bundle.plantInstances.size),
                        )
                    }
                _uiState.update { it.copy(isBusy = false, statusMessage = note) }
            } catch (e: IOException) {
                handleFailure("Export failed", e, R.string.import_export_error_export_failed)
            } catch (e: SecurityException) {
                handleFailure("Export failed", e, R.string.import_export_error_export_failed)
            } catch (e: DomainError) {
                handleFailure("Export failed", e, R.string.import_export_error_export_failed)
            } catch (e: IllegalArgumentException) {
                handleFailure("Export failed", e, R.string.import_export_error_export_failed)
            } catch (e: IllegalStateException) {
                handleFailure("Export failed", e, R.string.import_export_error_export_failed)
            }
        }
    }

    fun inspectUri(uri: String) {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null, lastResult = null) }
            try {
                val (summary, defaultResolutions) =
                    withContext(ioDispatcher) {
                        val json = fileAccess.readText(uri)
                        val inspected = importGardenBackup.inspect(json)
                        val defaults =
                            inspected.missingPlantReferences.associate { ref ->
                                ref.plantId to MissingPlantResolution(MissingPlantAction.CREATE_PLACEHOLDER)
                            }
                        inspected to defaults
                    }
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        preview = summary,
                        missingPlantResolutions = defaultResolutions,
                    )
                }
            } catch (e: IOException) {
                handleFailure("Import inspect failed", e, R.string.import_export_error_read_failed)
            } catch (e: SecurityException) {
                handleFailure("Import inspect failed", e, R.string.import_export_error_read_failed)
            } catch (e: IllegalArgumentException) {
                handleFailure("Import inspect failed", e, R.string.import_export_error_read_failed)
            }
        }
    }

    fun setConflictPolicy(policy: ConflictPolicy) {
        savedStateHandle[KEY_CONFLICT_POLICY] = policy.name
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
            val report =
                try {
                    withContext(ioDispatcher) {
                        importGardenBackup.apply(bundle, state.conflictPolicy, state.missingPlantResolutions)
                    }
                } catch (e: IOException) {
                    handleFailure("Import apply failed", e, R.string.import_export_error_import_failed)
                    return@launch
                } catch (e: DomainError) {
                    handleFailure("Import apply failed", e, R.string.import_export_error_import_failed)
                    return@launch
                } catch (e: IllegalArgumentException) {
                    handleFailure("Import apply failed", e, R.string.import_export_error_import_failed)
                    return@launch
                } catch (e: IllegalStateException) {
                    handleFailure("Import apply failed", e, R.string.import_export_error_import_failed)
                    return@launch
                }

            val totalImported = report.importedCounts.values.sum()
            val activateError =
                report.importedGardenId?.let { importedId ->
                    try {
                        setActiveGarden(importedId)
                        null
                    } catch (e: IOException) {
                        Log.w(TAG, "Failed to activate imported garden $importedId", e)
                        BackupMessage.Resource(R.string.import_export_error_activate_garden)
                    } catch (e: IllegalArgumentException) {
                        Log.w(TAG, "Failed to activate imported garden $importedId", e)
                        BackupMessage.Resource(R.string.import_export_error_activate_garden)
                    } catch (e: IllegalStateException) {
                        Log.w(TAG, "Failed to activate imported garden $importedId", e)
                        BackupMessage.Resource(R.string.import_export_error_activate_garden)
                    }
                }
            _uiState.update {
                it.copy(
                    isBusy = false,
                    preview = null,
                    missingPlantResolutions = emptyMap(),
                    lastResult = report,
                    statusMessage = BackupMessage.Resource(R.string.import_export_status_imported, listOf(totalImported)),
                    errorMessage = activateError,
                )
            }
        }
    }

    private fun handleFailure(
        logMsg: String,
        error: Throwable,
        @StringRes fallbackResId: Int,
    ) {
        Log.w(TAG, logMsg, error)
        val message = safeUserErrorMessage(error)?.let(BackupMessage::Raw) ?: BackupMessage.Resource(fallbackResId)
        _uiState.update { it.copy(isBusy = false, errorMessage = message) }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun clearErrorMessage() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    private companion object {
        const val TAG = "ImportExportViewModel"
        const val KEY_SELECTED_SECTIONS = "backup_selected_sections"
        const val KEY_CONFLICT_POLICY = "backup_conflict_policy"
    }
}
