package com.mytuin.gardenplanner.ui.garden

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.NewGardenLocation
import com.mytuin.gardenplanner.domain.model.location.Country
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.ui.components.ErrorState
import com.mytuin.gardenplanner.ui.components.labels.hemisphereLabelRes
import com.mytuin.gardenplanner.ui.components.labels.recordStatusLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GardenDetailScreen(
    onNavigateBack: () -> Unit,
    onNavigateToGrowingSpaces: () -> Unit,
    onNavigateToSpatialObjects: () -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToPreferences: () -> Unit = {},
    onNavigateToBackup: () -> Unit = {},
    onNavigateToExperiments: () -> Unit = {},
    onNavigateToSoil: () -> Unit = {},
    onNavigateToHistory: () -> Unit = {},
    onNavigateToAreaDetail: (areaId: String) -> Unit = {},
    viewModel: GardenDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showArchiveConfirm by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(uiState.isArchived) {
        if (uiState.isArchived) {
            onNavigateBack()
        }
    }

    GardenDetailOverlays(
        uiState = uiState,
        showArchiveConfirm = showArchiveConfirm,
        snackbarHostState = snackbarHostState,
        viewModel = viewModel,
        onNavigateToBackup = {
            showArchiveConfirm = false
            onNavigateToBackup()
        },
        onConfirmArchive = {
            showArchiveConfirm = false
            viewModel.archive()
        },
        onDismissArchive = { showArchiveConfirm = false },
    )

    Scaffold(
        modifier = modifier,
        topBar = { GardenDetailTopBar(title = uiState.garden?.name, onNavigateBack = onNavigateBack) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        GardenDetailContent(
            uiState = uiState,
            onEditLocation = viewModel::openEditSheet,
            onSetAsActive = viewModel::setAsActive,
            onRequestArchive = { showArchiveConfirm = true },
            onNavigateToGrowingSpaces = onNavigateToGrowingSpaces,
            onNavigateToSpatialObjects = onNavigateToSpatialObjects,
            modifier = Modifier.padding(innerPadding),
            onNavigateToPreferences = onNavigateToPreferences,
            onNavigateToBackup = onNavigateToBackup,
            onNavigateToExperiments = onNavigateToExperiments,
            onNavigateToSoil = onNavigateToSoil,
            onNavigateToHistory = onNavigateToHistory,
            onOpenEditDetails = viewModel::openEditDetailsDialog,
            onActivateGarden = viewModel::activateGarden,
            onToggleShowArchivedAreas = viewModel::toggleShowArchivedAreas,
            onOpenAddArea = viewModel::openAddAreaDialog,
            onAreaClick = onNavigateToAreaDetail,
            onEditArea = viewModel::openEditAreaDialog,
            onArchiveArea = viewModel::archiveArea,
            onRestoreArea = viewModel::restoreArea,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GardenDetailTopBar(
    title: String?,
    onNavigateBack: () -> Unit,
) {
    TopAppBar(
        title = { Text(title ?: stringResource(R.string.nav_garden)) },
        navigationIcon = {
            IconButton(onClick = onNavigateBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back_action),
                )
            }
        },
    )
}

@Composable
private fun GardenDetailOverlays(
    uiState: GardenDetailUiState,
    showArchiveConfirm: Boolean,
    snackbarHostState: SnackbarHostState,
    viewModel: GardenDetailViewModel,
    onNavigateToBackup: () -> Unit,
    onConfirmArchive: () -> Unit,
    onDismissArchive: () -> Unit,
) {
    val onSavedHandled = viewModel::onSavedEventHandled
    val onUndoLocation = viewModel::undoLocation
    val onSaveLocation = viewModel::saveLocation
    val onDismissLocationSheet = viewModel::closeEditSheet
    val onSaveDetails = viewModel::saveGardenDetails
    val onDismissDetails = viewModel::closeEditDetailsDialog
    val onCreateArea = viewModel::createArea
    val onDismissAreaDialog = viewModel::closeAddAreaDialog
    val onSaveEditedArea = viewModel::saveEditedArea
    val onDismissEditAreaDialog = viewModel::closeEditAreaDialog
    LocationSavedSnackbar(
        savedEvent = uiState.savedEvent,
        snackbarHostState = snackbarHostState,
        onHandled = onSavedHandled,
        onUndo = onUndoLocation,
    )
    EditLocationSheetIfOpen(uiState = uiState, onSave = onSaveLocation, onDismiss = onDismissLocationSheet)
    if (uiState.showEditDetailsDialog && uiState.garden != null) {
        EditGardenDetailsDialog(
            garden = uiState.garden,
            errorText = uiState.editDetailsError,
            onSave = onSaveDetails,
            onDismiss = onDismissDetails,
        )
    }
    if (uiState.showAddAreaDialog) {
        AreaEditorDialog(
            titleRes = R.string.garden_detail_add_area_action,
            seedKey = "add_area",
            initialName = "",
            initialType = AreaType.ZONE,
            initialDescription = "",
            errorText = uiState.areaError,
            onSave = onCreateArea,
            onDismiss = onDismissAreaDialog,
        )
    }
    uiState.editingArea?.let { area ->
        AreaEditorDialog(
            titleRes = R.string.area_edit_title,
            seedKey = "edit_area_${area.id}",
            initialName = area.name,
            initialType = area.areaType,
            initialDescription = area.description.orEmpty(),
            errorText = uiState.editAreaError,
            onSave = { name, type, desc -> onSaveEditedArea(area.id, name, type, desc) },
            onDismiss = onDismissEditAreaDialog,
        )
    }
    if (showArchiveConfirm && uiState.garden != null) {
        ArchiveGardenConfirmDialog(
            gardenName = uiState.garden.name,
            onExportBackupFirst = onNavigateToBackup,
            onConfirmArchive = onConfirmArchive,
            onDismiss = onDismissArchive,
        )
    }
}

@Composable
private fun LocationSavedSnackbar(
    savedEvent: GardenDetailUiState.SavedEvent?,
    snackbarHostState: SnackbarHostState,
    onHandled: () -> Unit,
    onUndo: () -> Unit,
) {
    val locationUpdatedMessage = stringResource(R.string.location_updated_message)
    val undoLabel = stringResource(R.string.undo_action)
    LaunchedEffect(savedEvent) {
        if (savedEvent == null) return@LaunchedEffect
        onHandled()
        val result =
            snackbarHostState.showSnackbar(
                message = locationUpdatedMessage,
                actionLabel = undoLabel,
                duration = SnackbarDuration.Short,
            )
        if (result == SnackbarResult.ActionPerformed) {
            onUndo()
        }
    }
}

@Composable
private fun EditLocationSheetIfOpen(
    uiState: GardenDetailUiState,
    onSave: (NewGardenLocation) -> Unit,
    onDismiss: () -> Unit,
) {
    val garden = uiState.garden
    if (uiState.isEditSheetOpen && garden != null) {
        EditGardenLocationSheet(
            garden = garden,
            countries = uiState.countries,
            isSaving = uiState.isEditSaving,
            saveError = uiState.editSaveError,
            onSave = onSave,
            onDismiss = onDismiss,
        )
    }
}

@Suppress("LongParameterList")
@Composable
fun GardenDetailContent(
    uiState: GardenDetailUiState,
    onEditLocation: () -> Unit,
    onNavigateToGrowingSpaces: () -> Unit,
    onNavigateToSpatialObjects: () -> Unit,
    modifier: Modifier = Modifier,
    onSetAsActive: () -> Unit = {},
    onRequestArchive: () -> Unit = {},
    onNavigateToPreferences: () -> Unit = {},
    onNavigateToBackup: () -> Unit = {},
    onNavigateToExperiments: () -> Unit = {},
    onNavigateToSoil: () -> Unit = {},
    onNavigateToHistory: () -> Unit = {},
    onOpenEditDetails: () -> Unit = {},
    onActivateGarden: () -> Unit = {},
    onToggleShowArchivedAreas: () -> Unit = {},
    onOpenAddArea: () -> Unit = {},
    onAreaClick: (String) -> Unit = {},
    onEditArea: (Area) -> Unit = {},
    onArchiveArea: (String) -> Unit = {},
    onRestoreArea: (String) -> Unit = {},
) {
    when {
        uiState.isLoading ->
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        uiState.loadError || uiState.garden == null ->
            ErrorState(message = stringResource(R.string.garden_detail_load_error), modifier = modifier)
        else ->
            LoadedGardenDetail(
                garden = uiState.garden,
                areas = uiState.areas,
                areaChildCounts = uiState.areaChildCounts,
                hasArchivedAreas = uiState.hasArchivedAreas,
                showArchivedAreas = uiState.showArchivedAreas,
                countries = uiState.countries,
                isActiveGarden = uiState.isActiveGarden,
                archiveError = uiState.archiveError,
                onEditLocation = onEditLocation,
                onSetAsActive = onSetAsActive,
                onRequestArchive = onRequestArchive,
                onNavigateToGrowingSpaces = onNavigateToGrowingSpaces,
                onNavigateToSpatialObjects = onNavigateToSpatialObjects,
                onNavigateToPreferences = onNavigateToPreferences,
                onNavigateToBackup = onNavigateToBackup,
                onNavigateToExperiments = onNavigateToExperiments,
                onNavigateToSoil = onNavigateToSoil,
                onNavigateToHistory = onNavigateToHistory,
                onOpenEditDetails = onOpenEditDetails,
                onActivateGarden = onActivateGarden,
                onToggleShowArchivedAreas = onToggleShowArchivedAreas,
                onOpenAddArea = onOpenAddArea,
                onAreaClick = onAreaClick,
                onEditArea = onEditArea,
                onArchiveArea = onArchiveArea,
                onRestoreArea = onRestoreArea,
                modifier = modifier,
            )
    }
}

@Suppress("LongParameterList")
@Composable
private fun LoadedGardenDetail(
    garden: Garden,
    areas: List<Area>,
    areaChildCounts: Map<String, AreaChildCounts>,
    hasArchivedAreas: Boolean,
    showArchivedAreas: Boolean,
    countries: List<Country>,
    isActiveGarden: Boolean,
    archiveError: Boolean,
    onEditLocation: () -> Unit,
    onSetAsActive: () -> Unit,
    onRequestArchive: () -> Unit,
    onNavigateToGrowingSpaces: () -> Unit,
    onNavigateToSpatialObjects: () -> Unit,
    onNavigateToPreferences: () -> Unit,
    onNavigateToBackup: () -> Unit,
    onNavigateToExperiments: () -> Unit,
    onNavigateToSoil: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onOpenEditDetails: () -> Unit,
    onActivateGarden: () -> Unit,
    onToggleShowArchivedAreas: () -> Unit,
    onOpenAddArea: () -> Unit,
    onAreaClick: (String) -> Unit,
    onEditArea: (Area) -> Unit,
    onArchiveArea: (String) -> Unit,
    onRestoreArea: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.screenMargin),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        GardenHeaderSection(
            garden = garden,
            isActiveGarden = isActiveGarden,
            onSetAsActive = onSetAsActive,
            onActivateGarden = onActivateGarden,
            onOpenEditDetails = onOpenEditDetails,
        )
        LocationSection(garden = garden, countries = countries, onEditLocation = onEditLocation)
        GardenAreasSection(
            areas = areas,
            areaChildCounts = areaChildCounts,
            hasArchivedAreas = hasArchivedAreas,
            showArchivedAreas = showArchivedAreas,
            onToggleShowArchived = onToggleShowArchivedAreas,
            onOpenAddArea = onOpenAddArea,
            onAreaClick = onAreaClick,
            onEditArea = onEditArea,
            onArchiveArea = onArchiveArea,
            onRestoreArea = onRestoreArea,
        )
        GrowingSpacesSection(onNavigateToGrowingSpaces = onNavigateToGrowingSpaces)
        SpatialObjectsSection(onNavigateToSpatialObjects = onNavigateToSpatialObjects)
        SettingsAndBackupSection(
            onNavigateToPreferences = onNavigateToPreferences,
            onNavigateToBackup = onNavigateToBackup,
            onNavigateToExperiments = onNavigateToExperiments,
            onNavigateToSoil = onNavigateToSoil,
            onNavigateToHistory = onNavigateToHistory,
        )
        GardenLifecycleSection(gardenStatus = garden.status, archiveError = archiveError, onRequestArchive = onRequestArchive)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GardenHeaderSection(
    garden: Garden,
    isActiveGarden: Boolean,
    onSetAsActive: () -> Unit,
    onActivateGarden: () -> Unit,
    onOpenEditDetails: () -> Unit,
) {
    val statusText = stringResource(recordStatusLabelRes(garden.status))
    Text(
        text = stringResource(R.string.garden_detail_status_format, statusText),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        if (isActiveGarden) {
            AssistChip(
                onClick = {},
                label = { Text(stringResource(R.string.garden_detail_active_badge)) },
                leadingIcon = { Icon(Icons.Filled.CheckCircle, contentDescription = null) },
                modifier = Modifier.testTag("garden_detail_active_badge"),
            )
        } else if (garden.status == RecordStatus.ACTIVE) {
            OutlinedButton(onClick = onSetAsActive, modifier = Modifier.testTag("garden_detail_set_active_button")) {
                Text(stringResource(R.string.garden_detail_set_active_action))
            }
        }
        if (garden.status == RecordStatus.DRAFT) {
            Button(onClick = onActivateGarden, modifier = Modifier.testTag("garden_detail_activate_button")) {
                Text(stringResource(R.string.garden_detail_activate_action))
            }
        }
        OutlinedButton(onClick = onOpenEditDetails, modifier = Modifier.testTag("garden_detail_edit_details_button")) {
            Text(stringResource(R.string.garden_detail_edit_details_action))
        }
    }
    if (!garden.description.isNullOrBlank()) {
        Text(text = garden.description, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun LocationSection(
    garden: Garden,
    countries: List<Country>,
    onEditLocation: () -> Unit,
) {
    val resolvedCountry =
        garden.countryCode?.let { code ->
            countries.firstOrNull { it.code == code }?.name?.let { "$it ($code)" } ?: code
        }
    Text(text = stringResource(R.string.garden_detail_location_section), style = MaterialTheme.typography.titleMedium)
    DetailField(label = stringResource(R.string.garden_detail_country_label), value = resolvedCountry)
    DetailField(label = stringResource(R.string.garden_detail_region_label), value = garden.region)
    DetailField(label = stringResource(R.string.garden_detail_locality_label), value = garden.locality)
    DetailField(label = stringResource(R.string.garden_detail_latitude_label), value = garden.latitude?.toString())
    DetailField(label = stringResource(R.string.garden_detail_longitude_label), value = garden.longitude?.toString())
    DetailField(label = stringResource(R.string.garden_detail_timezone_label), value = garden.timezone)
    DetailField(
        label = stringResource(R.string.garden_detail_hemisphere_label),
        value = stringResource(hemisphereLabelRes(garden.hemisphere)),
    )
    Button(onClick = onEditLocation) {
        Text(stringResource(R.string.garden_detail_edit_location_action))
    }
}

@Composable
private fun GrowingSpacesSection(onNavigateToGrowingSpaces: () -> Unit) {
    Text(text = stringResource(R.string.garden_detail_growing_spaces_section), style = MaterialTheme.typography.titleMedium)
    Button(onClick = onNavigateToGrowingSpaces) {
        Text(stringResource(R.string.garden_detail_view_growing_spaces_action))
    }
}

@Composable
private fun SpatialObjectsSection(onNavigateToSpatialObjects: () -> Unit) {
    Text(text = stringResource(R.string.garden_detail_spatial_objects_section), style = MaterialTheme.typography.titleMedium)
    Button(onClick = onNavigateToSpatialObjects) {
        Text(stringResource(R.string.garden_detail_view_spatial_objects_action))
    }
}

@Composable
private fun SettingsAndBackupSection(
    onNavigateToPreferences: () -> Unit,
    onNavigateToBackup: () -> Unit,
    onNavigateToExperiments: () -> Unit,
    onNavigateToSoil: () -> Unit,
    onNavigateToHistory: () -> Unit,
) {
    Text(text = stringResource(R.string.garden_detail_settings_section), style = MaterialTheme.typography.titleMedium)
    Button(onClick = onNavigateToSoil, modifier = Modifier.testTag("garden_detail_soil_button")) {
        Text(stringResource(R.string.soil_overview_title))
    }
    Button(onClick = onNavigateToHistory, modifier = Modifier.testTag("garden_detail_history_button")) {
        Text(stringResource(R.string.unified_history_title))
    }
    Button(onClick = onNavigateToPreferences, modifier = Modifier.testTag("garden_detail_preferences_button")) {
        Text(stringResource(R.string.garden_detail_preferences_action))
    }
    Button(onClick = onNavigateToBackup, modifier = Modifier.testTag("garden_detail_backup_button")) {
        Text(stringResource(R.string.garden_detail_backup_action))
    }
    Button(onClick = onNavigateToExperiments, modifier = Modifier.testTag("garden_detail_experiments_button")) {
        Text(stringResource(R.string.experiments_screen_title))
    }
}

@Composable
private fun GardenLifecycleSection(
    gardenStatus: RecordStatus,
    archiveError: Boolean,
    onRequestArchive: () -> Unit,
) {
    if (gardenStatus == RecordStatus.ARCHIVED) return
    Text(text = stringResource(R.string.garden_detail_lifecycle_section), style = MaterialTheme.typography.titleMedium)
    if (archiveError) {
        Text(
            text = stringResource(R.string.garden_detail_archive_error),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
    OutlinedButton(onClick = onRequestArchive, modifier = Modifier.testTag("garden_detail_archive_button")) {
        Text(stringResource(R.string.garden_detail_archive_action))
    }
}

@Composable
private fun EditGardenDetailsDialog(
    garden: Garden,
    errorText: String?,
    onSave: (String, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable(garden.id) { mutableStateOf(garden.name) }
    var description by rememberSaveable(garden.id) { mutableStateOf(garden.description.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.garden_detail_edit_details_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.create_garden_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_garden_name_field"),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.create_garden_description_label)) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("edit_garden_description_field"),
                )
                errorText?.let { Text(text = it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, description) }, modifier = Modifier.testTag("save_garden_details_button")) {
                Text(stringResource(R.string.form_action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.form_action_cancel)) }
        },
    )
}

@Composable
private fun ArchiveGardenConfirmDialog(
    gardenName: String,
    onExportBackupFirst: () -> Unit,
    onConfirmArchive: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.garden_archive_confirm_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Text(stringResource(R.string.garden_archive_confirm_message, gardenName))
                TextButton(onClick = onExportBackupFirst, modifier = Modifier.testTag("garden_archive_export_first_button")) {
                    Text(stringResource(R.string.garden_archive_export_first))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirmArchive, modifier = Modifier.testTag("confirm_archive_garden_button")) {
                Text(stringResource(R.string.garden_archive_confirm_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.form_action_cancel)) }
        },
    )
}

@Composable
private fun DetailField(
    label: String,
    value: String?,
) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value ?: stringResource(R.string.garden_detail_not_set), style = MaterialTheme.typography.bodyLarge)
    }
}
