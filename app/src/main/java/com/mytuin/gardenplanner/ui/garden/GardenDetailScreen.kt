package com.mytuin.gardenplanner.ui.garden

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.Yard
import androidx.compose.material.icons.outlined.HomeWork
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.mytuin.gardenplanner.ui.components.StatusPill
import com.mytuin.gardenplanner.ui.components.labels.hemisphereLabelRes
import com.mytuin.gardenplanner.ui.components.labels.recordStatusLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing
import com.mytuin.gardenplanner.ui.theme.TouchTarget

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

    LaunchedEffect(uiState.isArchived) { if (uiState.isArchived) onNavigateBack() }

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

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        containerColor = Color.Transparent,
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = { GardenDetailTopBar(uiState.garden?.name, onNavigateBack, scrollBehavior) },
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
            onRetry = viewModel::retry,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GardenDetailTopBar(
    title: String?,
    onNavigateBack: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior,
) {
    TopAppBar(
        scrollBehavior = scrollBehavior,
        colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        title = {
            Text(
                text = title ?: stringResource(R.string.nav_garden),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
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
    val onUndoLocation: (NewGardenLocation) -> Unit = { prior -> viewModel.undoLocation(prior) }
    val onActionErrorHandled = viewModel::clearActionError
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
    ActionErrorSnackbar(
        error = uiState.actionError,
        snackbarHostState = snackbarHostState,
        onHandled = onActionErrorHandled,
    )
    EditLocationSheetIfOpen(uiState = uiState, onSave = onSaveLocation, onDismiss = onDismissLocationSheet)
    if (uiState.showEditDetailsDialog && uiState.garden != null) {
        EditGardenDetailsDialog(
            garden = uiState.garden,
            errorText = uiState.editDetailsError?.let { stringResource(gardenDetailErrorMessageRes(it)) },
            onSave = onSaveDetails,
            onDismiss = onDismissDetails,
        )
    }
    GardenDetailAreaDialogs(
        uiState = uiState,
        onCreateArea = onCreateArea,
        onDismissAreaDialog = onDismissAreaDialog,
        onSaveEditedArea = onSaveEditedArea,
        onDismissEditAreaDialog = onDismissEditAreaDialog,
    )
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
private fun GardenDetailAreaDialogs(
    uiState: GardenDetailUiState,
    onCreateArea: (String, AreaType, String?) -> Unit,
    onDismissAreaDialog: () -> Unit,
    onSaveEditedArea: (String, String, AreaType, String?) -> Unit,
    onDismissEditAreaDialog: () -> Unit,
) {
    if (uiState.showAddAreaDialog) {
        AreaEditorDialog(
            titleRes = R.string.garden_detail_add_area_action,
            seedKey = "add_area",
            initialName = "",
            initialType = AreaType.ZONE,
            initialDescription = "",
            errorText = uiState.areaError?.let { stringResource(gardenDetailErrorMessageRes(it)) },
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
            errorText = uiState.editAreaError?.let { stringResource(gardenDetailErrorMessageRes(it)) },
            onSave = { name, type, desc -> onSaveEditedArea(area.id, name, type, desc) },
            onDismiss = onDismissEditAreaDialog,
        )
    }
}

@Composable
private fun LocationSavedSnackbar(
    savedEvent: GardenDetailUiState.SavedEvent?,
    snackbarHostState: SnackbarHostState,
    onHandled: () -> Unit,
    onUndo: (NewGardenLocation) -> Unit,
) {
    val locationUpdatedMessage = stringResource(R.string.location_updated_message)
    val undoLabel = stringResource(R.string.undo_action)
    LaunchedEffect(savedEvent) {
        val event = savedEvent ?: return@LaunchedEffect
        try {
            val result =
                snackbarHostState.showSnackbar(
                    message = locationUpdatedMessage,
                    actionLabel = undoLabel,
                    duration = SnackbarDuration.Short,
                )
            if (result == SnackbarResult.ActionPerformed) {
                onUndo(event.priorLocation)
            }
        } finally {
            onHandled()
        }
    }
}

@Composable
private fun ActionErrorSnackbar(
    error: GardenDetailError?,
    snackbarHostState: SnackbarHostState,
    onHandled: () -> Unit,
) {
    val message = error?.let { stringResource(gardenDetailErrorMessageRes(it)) }
    LaunchedEffect(error) {
        if (error == null || message == null) return@LaunchedEffect
        try {
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short,
            )
        } finally {
            onHandled()
        }
    }
}

@StringRes
private fun gardenDetailErrorMessageRes(error: GardenDetailError): Int =
    when (error) {
        GardenDetailError.GARDEN_NAME_EMPTY -> R.string.garden_detail_name_empty_error
        GardenDetailError.UPDATE_DETAILS_FAILED -> R.string.garden_detail_update_details_error
        GardenDetailError.ACTIVATE_FAILED -> R.string.garden_detail_activate_error
        GardenDetailError.SET_ACTIVE_FAILED -> R.string.garden_detail_set_active_error
        GardenDetailError.LOCATION_UNDO_FAILED -> R.string.garden_detail_location_undo_error
        GardenDetailError.AREA_NAME_EMPTY -> R.string.area_name_empty_error
        GardenDetailError.AREA_CREATE_FAILED -> R.string.area_create_error
        GardenDetailError.AREA_UPDATE_FAILED -> R.string.area_update_error
        GardenDetailError.AREA_ARCHIVE_FAILED -> R.string.area_archive_error
        GardenDetailError.AREA_RESTORE_FAILED -> R.string.area_restore_error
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
    onRetry: () -> Unit = {},
) {
    when {
        uiState.isLoading ->
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        uiState.loadError || uiState.garden == null ->
            ErrorState(message = stringResource(R.string.garden_detail_load_error), onRetry = onRetry, modifier = modifier)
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
            StatusPill(
                text = stringResource(R.string.garden_detail_active_badge),
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f),
                leadingIcon = {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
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
    val formattedCoords =
        if (garden.latitude != null && garden.longitude != null) {
            "${DeviceLocationMath.formatCoordinate(garden.latitude)}, ${DeviceLocationMath.formatCoordinate(garden.longitude)}"
        } else {
            null
        }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = stringResource(R.string.garden_detail_location_section), style = MaterialTheme.typography.titleMedium)
        OutlinedButton(onClick = onEditLocation, modifier = Modifier.testTag("garden_detail_edit_location_button")) {
            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(Spacing.xs))
            Text(stringResource(R.string.garden_detail_edit_location_action))
        }
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            DetailField(
                label = stringResource(R.string.garden_detail_country_label),
                value = resolvedCountry,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                Box(modifier = Modifier.weight(1f)) {
                    DetailField(label = stringResource(R.string.garden_detail_region_label), value = garden.region)
                }
                Box(modifier = Modifier.weight(1f)) {
                    DetailField(label = stringResource(R.string.garden_detail_locality_label), value = garden.locality)
                }
            }
            DetailField(label = stringResource(R.string.garden_detail_coordinates_summary_label), value = formattedCoords)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                Box(modifier = Modifier.weight(1f)) {
                    DetailField(label = stringResource(R.string.garden_detail_timezone_label), value = garden.timezone)
                }
                Box(modifier = Modifier.weight(1f)) {
                    DetailField(
                        label = stringResource(R.string.garden_detail_hemisphere_label),
                        value = stringResource(hemisphereLabelRes(garden.hemisphere)),
                    )
                }
            }
        }
    }
}

@Composable
private fun GrowingSpacesSection(onNavigateToGrowingSpaces: () -> Unit) {
    Text(text = stringResource(R.string.garden_detail_growing_spaces_section), style = MaterialTheme.typography.titleMedium)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        DetailNavRow(
            icon = Icons.Filled.GridView,
            label = stringResource(R.string.garden_detail_view_growing_spaces_action),
            onClick = onNavigateToGrowingSpaces,
            testTag = "garden_detail_growing_spaces_button",
        )
    }
}

@Composable
private fun SpatialObjectsSection(onNavigateToSpatialObjects: () -> Unit) {
    Text(text = stringResource(R.string.garden_detail_spatial_objects_section), style = MaterialTheme.typography.titleMedium)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        DetailNavRow(
            icon = Icons.Outlined.HomeWork,
            label = stringResource(R.string.garden_detail_view_spatial_objects_action),
            onClick = onNavigateToSpatialObjects,
            testTag = "garden_detail_spatial_objects_button",
        )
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column {
            DetailNavRow(Icons.Filled.Terrain, stringResource(R.string.soil_overview_title), onNavigateToSoil, "garden_detail_soil_button")
            HorizontalDivider(modifier = Modifier.padding(horizontal = Spacing.m))
            DetailNavRow(
                Icons.Filled.History,
                stringResource(R.string.unified_history_title),
                onNavigateToHistory,
                "garden_detail_history_button",
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = Spacing.m))
            DetailNavRow(
                Icons.Filled.Science,
                stringResource(R.string.experiments_screen_title),
                onNavigateToExperiments,
                "garden_detail_experiments_button",
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = Spacing.m))
            DetailNavRow(
                Icons.Filled.Settings,
                stringResource(R.string.garden_detail_preferences_action),
                onNavigateToPreferences,
                "garden_detail_preferences_button",
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = Spacing.m))
            DetailNavRow(
                Icons.Filled.Backup,
                stringResource(R.string.garden_detail_backup_action),
                onNavigateToBackup,
                "garden_detail_backup_button",
            )
        }
    }
}

@Composable
private fun DetailNavRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = TouchTarget.minimum)
                .clickable(onClick = onClick)
                .padding(horizontal = Spacing.m, vertical = Spacing.s)
                .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
        Icon(Icons.Filled.Yard, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(Spacing.xs))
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
    val showNameError = errorText != null || name.isBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.garden_detail_edit_details_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.create_garden_name_label)) },
                    isError = errorText != null,
                    supportingText =
                        if (errorText != null) {
                            { Text(errorText) }
                        } else if (name.isBlank()) {
                            { Text(stringResource(R.string.garden_detail_name_empty_error)) }
                        } else {
                            null
                        },
                    singleLine = true,
                    keyboardOptions =
                        KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Next,
                        ),
                    modifier = Modifier.fillMaxWidth().testTag("edit_garden_name_field"),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.create_garden_description_label)) },
                    minLines = 2,
                    keyboardOptions =
                        KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Done,
                        ),
                    modifier = Modifier.fillMaxWidth().testTag("edit_garden_description_field"),
                )
                if (showNameError && errorText != null && name.isNotBlank()) {
                    Text(text = errorText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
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
