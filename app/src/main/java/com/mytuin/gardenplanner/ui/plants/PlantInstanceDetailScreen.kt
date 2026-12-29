package com.mytuin.gardenplanner.ui.plants

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Yard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.vocabulary.MediaEntityType
import com.mytuin.gardenplanner.ui.components.PhotoAttachmentsSection
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.model.plant.isCatalogVisible
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.ui.activity.EditLogDialog
import com.mytuin.gardenplanner.ui.activity.EditableLogRecord
import com.mytuin.gardenplanner.ui.activity.QuickLogDialog
import com.mytuin.gardenplanner.ui.activity.QuickLogMode
import com.mytuin.gardenplanner.ui.activity.QuickLogSavedEvent
import com.mytuin.gardenplanner.ui.activity.QuickLogSnackbarEffect
import com.mytuin.gardenplanner.ui.components.ErrorState
import com.mytuin.gardenplanner.ui.components.PlantIcon
import com.mytuin.gardenplanner.ui.components.PlantIconResolver
import com.mytuin.gardenplanner.ui.components.StatusPill
import com.mytuin.gardenplanner.ui.components.labels.activityDetailMethodLabelRes
import com.mytuin.gardenplanner.ui.components.labels.activityTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.harvestLossCauseLabelRes
import com.mytuin.gardenplanner.ui.components.labels.harvestSizeCategoryLabelRes
import com.mytuin.gardenplanner.ui.components.labels.observationTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.plantInstanceLifecycleLabelRes
import com.mytuin.gardenplanner.ui.components.labels.plantingStockTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.preservationMethodLabelRes
import com.mytuin.gardenplanner.ui.garden.infrastructureTypeLabelRes
import com.mytuin.gardenplanner.ui.garden.spatialObjectDisplayName
import com.mytuin.gardenplanner.ui.problem.ProblemListSection
import com.mytuin.gardenplanner.ui.theme.Spacing
import com.mytuin.gardenplanner.ui.theme.TouchTarget
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
fun PlantInstanceDetailScreen(
    onNavigateBack: () -> Unit,
    onPlantClick: (plantId: String) -> Unit = {},
    onProblemClick: (problemId: String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: PlantInstanceDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var showArchiveDialog by rememberSaveable { mutableStateOf(false) }
    var showLocationDialog by rememberSaveable { mutableStateOf(false) }
    var showEditDialog by rememberSaveable { mutableStateOf(false) }
    var activeQuickLogMode by rememberSaveable(stateSaver = com.mytuin.gardenplanner.ui.garden.QuickLogModeSaver) {
        mutableStateOf<QuickLogMode?>(null)
    }
    var editingLogRecordKey by rememberSaveable { mutableStateOf<String?>(null) }
    val editingLogRecord =
        remember(editingLogRecordKey, uiState.historyItems) {
            val key = editingLogRecordKey ?: return@remember null
            uiState.historyItems
                .asSequence()
                .mapNotNull { it.editableRecord }
                .firstOrNull { it.savedKey == key }
        }

    PlantInstanceOverlays(
        uiState = uiState,
        viewModel = viewModel,
        showArchiveDialog = showArchiveDialog,
        showLocationDialog = showLocationDialog,
        showEditDialog = showEditDialog,
        activeQuickLogMode = activeQuickLogMode,
        editingLogRecord = editingLogRecord,
        snackbarHostState = snackbarHostState,
        onNavigateBack = onNavigateBack,
        onArchiveDismiss = { showArchiveDialog = false },
        onLocationDismiss = { showLocationDialog = false },
        onEditDismiss = { showEditDialog = false },
        onDismissQuickLog = { activeQuickLogMode = null },
        onDismissEditLog = { editingLogRecordKey = null },
    )

    PlantInstanceDetailScaffold(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        modifier = modifier,
        onNavigateBack = onNavigateBack,
        onRetry = viewModel::retry,
        onRequestEdit = {
            viewModel.clearDetailError()
            showEditDialog = true
        },
        onRequestArchive = { showArchiveDialog = true },
        onChangeLocationClick = { showLocationDialog = true },
        onUpdateLifecycle = viewModel::updateLifecycle,
        onQuickLog = { activeQuickLogMode = it },
        onEditLogRecord = { editingLogRecordKey = it.savedKey },
        onFeedbackMessage = { msg -> coroutineScope.launch { snackbarHostState.showSnackbar(msg) } },
        onPlantClick = onPlantClick,
        onProblemClick = onProblemClick,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Suppress("LongParameterList")
@Composable
private fun PlantInstanceDetailScaffold(
    uiState: PlantInstanceDetailUiState,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier,
    onNavigateBack: () -> Unit,
    onRetry: () -> Unit,
    onRequestEdit: () -> Unit,
    onRequestArchive: () -> Unit,
    onChangeLocationClick: () -> Unit,
    onUpdateLifecycle: (PlantInstanceLifecycle) -> Unit,
    onQuickLog: (QuickLogMode) -> Unit,
    onEditLogRecord: (EditableLogRecord) -> Unit,
    onFeedbackMessage: (String) -> Unit,
    onPlantClick: (String) -> Unit,
    onProblemClick: (String) -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        containerColor = Color.Transparent,
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection).testTag("plant_instance_detail_screen"),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            PlantInstanceTopBar(
                canEdit = uiState.instance != null && !uiState.isLoading,
                onNavigateBack = onNavigateBack,
                onRequestEdit = onRequestEdit,
                onRequestArchive = onRequestArchive,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        PlantInstanceScreenBody(
            uiState = uiState,
            onRetry = onRetry,
            onChangeLocationClick = onChangeLocationClick,
            onArchiveClick = onRequestArchive,
            onUpdateLifecycle = onUpdateLifecycle,
            onQuickLog = onQuickLog,
            onEditLogRecord = onEditLogRecord,
            onFeedbackMessage = onFeedbackMessage,
            onPlantClick = onPlantClick,
            onProblemClick = onProblemClick,
            modifier = Modifier.padding(innerPadding),
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun PlantInstanceOverlays(
    uiState: PlantInstanceDetailUiState,
    viewModel: PlantInstanceDetailViewModel,
    showArchiveDialog: Boolean,
    showLocationDialog: Boolean,
    showEditDialog: Boolean,
    activeQuickLogMode: QuickLogMode?,
    editingLogRecord: EditableLogRecord?,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    onArchiveDismiss: () -> Unit,
    onLocationDismiss: () -> Unit,
    onEditDismiss: () -> Unit,
    onDismissQuickLog: () -> Unit,
    onDismissEditLog: () -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    val editedFeedback = stringResource(R.string.edit_log_saved_feedback)
    var lastSavedEvent by remember { mutableStateOf<QuickLogSavedEvent?>(null) }

    val actionErrorMessage = uiState.actionErrorRes?.let { stringResource(it) } ?: uiState.actionError
    LaunchedEffect(actionErrorMessage) {
        val message = actionErrorMessage ?: return@LaunchedEffect
        try {
            snackbarHostState.showSnackbar(message)
        } finally {
            viewModel.clearActionError()
        }
    }
    LaunchedEffect(uiState.isArchived) {
        if (uiState.isArchived) onNavigateBack()
    }
    QuickLogSnackbarEffect(
        event = lastSavedEvent,
        snackbarHostState = snackbarHostState,
        onHandled = { lastSavedEvent = null },
    )

    PlantInstanceDialogs(
        uiState = uiState,
        viewModel = viewModel,
        showArchiveDialog = showArchiveDialog,
        showLocationDialog = showLocationDialog,
        showEditDialog = showEditDialog,
        activeQuickLogMode = activeQuickLogMode,
        editingLogRecord = editingLogRecord,
        onArchiveDismiss = onArchiveDismiss,
        onLocationDismiss = onLocationDismiss,
        onEditDismiss = onEditDismiss,
        onDismissQuickLog = onDismissQuickLog,
        onDismissEditLog = onDismissEditLog,
        onQuickLogSaved = { result, undo -> lastSavedEvent = QuickLogSavedEvent(result, undo) },
        onLogEdited = { coroutineScope.launch { snackbarHostState.showSnackbar(editedFeedback) } },
    )
}

@Suppress("LongParameterList")
@Composable
private fun PlantInstanceDialogs(
    uiState: PlantInstanceDetailUiState,
    viewModel: PlantInstanceDetailViewModel,
    showArchiveDialog: Boolean,
    showLocationDialog: Boolean,
    showEditDialog: Boolean,
    activeQuickLogMode: QuickLogMode?,
    editingLogRecord: EditableLogRecord?,
    onArchiveDismiss: () -> Unit,
    onLocationDismiss: () -> Unit,
    onEditDismiss: () -> Unit,
    onDismissQuickLog: () -> Unit,
    onDismissEditLog: () -> Unit,
    onQuickLogSaved: (com.mytuin.gardenplanner.ui.activity.QuickLogSavedResult, () -> Unit) -> Unit,
    onLogEdited: () -> Unit,
) {
    if (showArchiveDialog) {
        ArchivePlantConfirmDialog(
            onConfirm = {
                onArchiveDismiss()
                viewModel.archive()
            },
            onDismiss = onArchiveDismiss,
        )
    }
    if (showLocationDialog) {
        ChangeLocationDialog(
            currentSpaceId = uiState.instance?.growingSpaceId,
            hasCoordinates = uiState.instance?.geometry != null,
            spatialObject = uiState.spatialObject,
            availableSpaces = uiState.availableSpaces,
            onDismiss = onLocationDismiss,
            onSelectLocation = { newSpaceId, clearCoordinates, clearSpatialObject ->
                onLocationDismiss()
                viewModel.updateLocation(newSpaceId, clearCoordinates, clearSpatialObject)
            },
        )
    }
    val loadedInstance = uiState.instance
    if (showEditDialog && loadedInstance != null) {
        val detailErrorMessage = uiState.detailErrorRes?.let { stringResource(it) } ?: uiState.detailError
        EditPlantInstanceDialog(
            instance = loadedInstance,
            availableCultivars = uiState.availableCultivars,
            currentCultivar = uiState.cultivar,
            isSaving = uiState.isSavingDetails,
            errorMessage = detailErrorMessage,
            onDismiss = {
                viewModel.clearDetailError()
                onEditDismiss()
            },
            onSave = { name, qty, cultivarId, isPlanted, date, stock, notes, iconKey ->
                viewModel.saveDetails(name, qty, cultivarId, isPlanted, date, stock, notes, onEditDismiss, iconKey)
            },
            defaultDate =
                uiState.defaultDate.takeIf { it != java.time.LocalDate.EPOCH } ?: java.time.LocalDate.now(java.time.ZoneOffset.UTC),
            parentPlantName = uiState.plant?.canonicalName,
            parentPlantFamily = uiState.plant?.family,
            parentPlantIconKey = uiState.plant?.iconKey,
        )
    }
    activeQuickLogMode?.let { mode ->
        QuickLogDialog(
            mode = mode,
            onDismiss = onDismissQuickLog,
            initialSpaceId = uiState.instance?.growingSpaceId,
            initialPlantInstanceId = uiState.instance?.id,
            onSavedResult = onQuickLogSaved,
        )
    }
    editingLogRecord?.let { record ->
        EditLogDialog(record = record, onDismiss = onDismissEditLog, onSaved = onLogEdited)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlantInstanceTopBar(
    canEdit: Boolean,
    onNavigateBack: () -> Unit,
    onRequestEdit: () -> Unit,
    onRequestArchive: () -> Unit,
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
                text = stringResource(R.string.plant_instance_detail_title),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        navigationIcon = {
            IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("plant_instance_detail_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back_action))
            }
        },
        actions = {
            if (canEdit) {
                IconButton(onClick = onRequestEdit, modifier = Modifier.testTag("edit_plant_instance_button")) {
                    Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.plant_instance_edit_action))
                }
                IconButton(onClick = onRequestArchive, modifier = Modifier.testTag("archive_plant_instance_button")) {
                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.plant_instance_archive_action))
                }
            }
        },
    )
}

@Suppress("LongParameterList")
@Composable
private fun PlantInstanceScreenBody(
    uiState: PlantInstanceDetailUiState,
    onRetry: () -> Unit,
    onChangeLocationClick: () -> Unit,
    onArchiveClick: () -> Unit,
    onUpdateLifecycle: (PlantInstanceLifecycle) -> Unit,
    onQuickLog: (QuickLogMode) -> Unit,
    onEditLogRecord: (EditableLogRecord) -> Unit,
    onFeedbackMessage: (String) -> Unit,
    onPlantClick: (String) -> Unit,
    onProblemClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        uiState.isLoading ->
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        uiState.archivedInstance != null ->
            ErrorState(
                message = stringResource(R.string.plant_instance_archived_notice),
                modifier = modifier.fillMaxSize(),
            )
        uiState.loadError || uiState.instance == null ->
            ErrorState(
                message = stringResource(R.string.error_default_message),
                onRetry = onRetry,
                modifier = modifier.fillMaxSize(),
            )
        else ->
            PlantInstanceDetailContent(
                state = uiState,
                onChangeLocationClick = onChangeLocationClick,
                onArchiveClick = onArchiveClick,
                onUpdateLifecycle = onUpdateLifecycle,
                onQuickLog = onQuickLog,
                onEditLogRecord = onEditLogRecord,
                onFeedbackMessage = onFeedbackMessage,
                onPlantClick = onPlantClick,
                onProblemClick = onProblemClick,
                modifier = modifier,
            )
    }
}

@Suppress("LongParameterList")
@Composable
private fun PlantInstanceDetailContent(
    state: PlantInstanceDetailUiState,
    onChangeLocationClick: () -> Unit,
    onArchiveClick: () -> Unit,
    onUpdateLifecycle: (PlantInstanceLifecycle) -> Unit,
    onQuickLog: (QuickLogMode) -> Unit,
    onEditLogRecord: (EditableLogRecord) -> Unit,
    onFeedbackMessage: (String) -> Unit,
    onPlantClick: (String) -> Unit,
    onProblemClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val instance = state.instance ?: return
    val primaryTitle = instance.name ?: state.plant?.canonicalName ?: stringResource(R.string.create_plant_select_plant)

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.screenMargin),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        PlantInstanceHeader(
            primaryTitle = primaryTitle,
            state = state,
            instance = instance,
            onPlantClick = onPlantClick,
        )
        QuickLogActionsSection(onQuickLog = onQuickLog)
        LifecyclePickerSection(currentLifecycle = instance.lifecycle, onUpdateLifecycle = onUpdateLifecycle)
        PlantLocationCard(
            instance = instance,
            space = state.space,
            spatialObject = state.spatialObject,
            unitSystem = state.unitSystem,
            onChangeLocationClick = onChangeLocationClick,
        )
        ProblemListSection(
            gardenId = instance.gardenId,
            growingSpaceId = instance.growingSpaceId,
            plantInstanceId = instance.id,
            emptyText = stringResource(R.string.problems_empty_plant),
            onFeedbackMessage = onFeedbackMessage,
            onProblemClick = onProblemClick,
        )
        PlantDatesAndNotes(instance = instance)
        PhotoAttachmentsSection(
            gardenId = instance.gardenId,
            entityType = MediaEntityType.PLANT_INSTANCE,
            entityId = instance.id,
        )
        if (state.historyItems.isNotEmpty()) {
            PlantHistorySection(items = state.historyItems, onEditRecord = onEditLogRecord)
        }
        Spacer(modifier = Modifier.height(Spacing.s))
        OutlinedButton(
            onClick = onArchiveClick,
            modifier = Modifier.fillMaxWidth().testTag("archive_plant_button"),
        ) {
            Icon(imageVector = Icons.Filled.Delete, contentDescription = null)
            Spacer(modifier = Modifier.width(Spacing.xs))
            Text(stringResource(R.string.plant_instance_archive_action))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlantInstanceHeader(
    primaryTitle: String,
    state: PlantInstanceDetailUiState,
    instance: PlantInstance,
    onPlantClick: (String) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        PlantIcon(
            kind =
                PlantIconResolver.resolve(
                    plantId = instance.plantId,
                    plantName = primaryTitle,
                    canonicalName = state.plant?.canonicalName,
                    family = state.plant?.family,
                    plantIconKey = state.plant?.iconKey,
                    cultivarIconKey = state.cultivar?.iconKey,
                    instanceIconKey = instance.iconKey,
                ),
            modifier = Modifier.size(36.dp),
        )
        Text(text = primaryTitle, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
    }
    val subtext = listOfNotNull(state.plant?.canonicalName.takeIf { instance.name != null }, state.cultivar?.name).joinToString(" · ")
    if (subtext.isNotBlank()) {
        Text(text = subtext, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    }
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        instance.lifecycle?.let { lc ->
            StatusPill(text = stringResource(plantInstanceLifecycleLabelRes(lc)))
        }
        instance.quantity?.let { qty ->
            StatusPill(text = stringResource(R.string.plant_instance_quantity_format, qty))
        }
        instance.plantingStock?.let { stock ->
            StatusPill(text = stringResource(plantingStockTypeLabelRes(stock)))
        }
    }
    state.plant?.takeIf { it.isCatalogVisible() }?.let { plant ->
        TextButton(
            onClick = { onPlantClick(plant.id) },
            modifier = Modifier.testTag("plant_instance_view_species_button"),
        ) {
            Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.padding(end = Spacing.xs))
            Text(stringResource(R.string.plant_instance_view_species_action))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickLogActionsSection(onQuickLog: (QuickLogMode) -> Unit) {
    Text(text = stringResource(R.string.plant_instance_quick_log_section), style = MaterialTheme.typography.titleMedium)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        AssistChip(
            onClick = { onQuickLog(QuickLogMode.Water) },
            label = { Text(stringResource(R.string.add_option_water)) },
            leadingIcon = { Icon(Icons.Filled.WaterDrop, contentDescription = null) },
            modifier = Modifier.testTag("plant_quick_log_water"),
        )
        AssistChip(
            onClick = { onQuickLog(QuickLogMode.Observe) },
            label = { Text(stringResource(R.string.add_option_observe)) },
            leadingIcon = { Icon(Icons.Filled.Visibility, contentDescription = null) },
            modifier = Modifier.testTag("plant_quick_log_observe"),
        )
        AssistChip(
            onClick = { onQuickLog(QuickLogMode.Harvest) },
            label = { Text(stringResource(R.string.add_option_harvest)) },
            leadingIcon = { Icon(Icons.Filled.Agriculture, contentDescription = null) },
            modifier = Modifier.testTag("plant_quick_log_harvest"),
        )
        AssistChip(
            onClick = { onQuickLog(QuickLogMode.GeneralActivity(ActivityType.FEEDING)) },
            label = { Text(stringResource(R.string.add_option_feed)) },
            leadingIcon = { Icon(Icons.Filled.Science, contentDescription = null) },
            modifier = Modifier.testTag("plant_quick_log_feed"),
        )
        AssistChip(
            onClick = { onQuickLog(QuickLogMode.GeneralActivity(ActivityType.PRUNING)) },
            label = { Text(stringResource(R.string.add_option_prune)) },
            leadingIcon = { Icon(Icons.Filled.ContentCut, contentDescription = null) },
            modifier = Modifier.testTag("plant_quick_log_prune"),
        )
        AssistChip(
            onClick = { onQuickLog(QuickLogMode.GeneralActivity(ActivityType.INTERVENTION)) },
            label = { Text(stringResource(R.string.add_option_intervention)) },
            leadingIcon = { Icon(Icons.Filled.Build, contentDescription = null) },
            modifier = Modifier.testTag("plant_quick_log_intervention"),
        )
        AssistChip(
            onClick = { onQuickLog(QuickLogMode.HarvestLoss) },
            label = { Text(stringResource(R.string.add_option_harvest_loss)) },
            leadingIcon = { Icon(Icons.Filled.ReportProblem, contentDescription = null) },
            modifier = Modifier.testTag("plant_quick_log_loss"),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LifecyclePickerSection(
    currentLifecycle: PlantInstanceLifecycle?,
    onUpdateLifecycle: (PlantInstanceLifecycle) -> Unit,
) {
    Text(text = stringResource(R.string.plant_instance_lifecycle_section), style = MaterialTheme.typography.titleMedium)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        PlantInstanceLifecycle.entries.forEach { lifecycle ->
            FilterChip(
                selected = currentLifecycle == lifecycle,
                onClick = { onUpdateLifecycle(lifecycle) },
                label = { Text(stringResource(plantInstanceLifecycleLabelRes(lifecycle))) },
                modifier = Modifier.testTag("plant_lifecycle_${lifecycle.id}"),
            )
        }
    }
}

@Composable
private fun PlantLocationCard(
    instance: PlantInstance,
    space: GrowingSpace?,
    spatialObject: SpatialObject?,
    unitSystem: UnitSystem,
    onChangeLocationClick: () -> Unit,
) {
    val objectName =
        spatialObject?.let { obj ->
            spatialObjectDisplayName(obj.name, stringResource(infrastructureTypeLabelRes(obj.objectType)))
        }
    Card(
        modifier = Modifier.fillMaxWidth().testTag("plant_location_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(Spacing.m),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Yard, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    val primaryLocation =
                        when {
                            space != null -> stringResource(R.string.plant_instance_location_format, space.name)
                            objectName != null -> stringResource(R.string.plant_instance_linked_object_format, objectName)
                            else -> stringResource(R.string.plant_instance_unplaced)
                        }
                    Text(
                        text = primaryLocation,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (space != null && objectName != null) {
                        Text(
                            text = stringResource(R.string.plant_instance_linked_object_format, objectName),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val pointGeom = instance.geometry as? Geometry.Point
                    if (pointGeom != null) {
                        Text(
                            text = formatPlantSpotCaption(pointGeom, unitSystem),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            IconButton(onClick = onChangeLocationClick, modifier = Modifier.testTag("change_location_button")) {
                Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.plant_instance_change_location))
            }
        }
    }
}

@Composable
private fun formatPlantSpotCaption(
    pointGeom: Geometry.Point,
    unitSystem: UnitSystem,
): String =
    if (unitSystem == UnitSystem.METRIC) {
        stringResource(R.string.plant_instance_coordinates_format, pointGeom.at.x, pointGeom.at.y)
    } else {
        val dx = "%.2f".format(Locale.US, UnitConverter.lengthToDisplay(pointGeom.at.x, unitSystem))
        val dy = "%.2f".format(Locale.US, UnitConverter.lengthToDisplay(pointGeom.at.y, unitSystem))
        stringResource(R.string.plant_instance_coordinates_imperial_format, dx, dy)
    }

@Composable
private fun PlantDatesAndNotes(instance: PlantInstance) {
    val plantedDate = instance.plantedDate?.date
    val plannedDate = instance.plannedDate?.date
    if (plantedDate != null) {
        DetailItem(label = stringResource(R.string.plant_instance_planted_label), value = plantedDate.toString())
    } else if (plannedDate != null) {
        DetailItem(label = stringResource(R.string.plant_instance_planned_label), value = plannedDate.toString())
    }
    if (!instance.notes.isNullOrBlank()) {
        Text(
            text = stringResource(R.string.growing_space_detail_section_notes),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = Spacing.xs),
        )
        Text(text = instance.notes, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun PlantHistorySection(
    items: List<PlantInstanceHistoryItem>,
    onEditRecord: (EditableLogRecord) -> Unit,
) {
    Text(text = stringResource(R.string.plant_instance_history_section), style = MaterialTheme.typography.titleMedium)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        items.forEach { item ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(Spacing.s),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(plantHistoryTitle(item), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            plantHistorySubtitle(item),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    item.editableRecord?.let { record ->
                        IconButton(
                            onClick = { onEditRecord(record) },
                            modifier = Modifier.testTag("plant_history_edit_${item.id}"),
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.edit_log_action))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun plantHistoryTitle(item: PlantInstanceHistoryItem): String =
    when (val kind = item.kind) {
        PlantHistoryKind.MovedSpot -> stringResource(R.string.timeline_moved_spot)
        is PlantHistoryKind.ActivityEvent -> {
            val typeLabel = stringResource(activityTypeLabelRes(kind.type))
            val methodLabel = activityDetailMethodLabelRes(kind.detail)?.let { stringResource(it) }
            if (methodLabel != null) {
                stringResource(R.string.timeline_activity_with_method_format, typeLabel, methodLabel)
            } else {
                typeLabel
            }
        }
        is PlantHistoryKind.ObservationEvent ->
            stringResource(R.string.timeline_observation_format, stringResource(observationTypeLabelRes(kind.type)))
        is PlantHistoryKind.HarvestEvent ->
            stringResource(R.string.timeline_harvest_format, kind.formattedQuantity)
        is PlantHistoryKind.LossEvent -> {
            val causeLabel =
                kind.cause?.let { stringResource(harvestLossCauseLabelRes(it)) }
                    ?: stringResource(R.string.vocab_common_unspecified)
            stringResource(R.string.timeline_loss_format, causeLabel, kind.formattedQuantity)
        }
        null -> item.title
    }

@Composable
private fun plantHistorySubtitle(item: PlantInstanceHistoryItem): String {
    val kind = item.kind
    val extras =
        if (kind is PlantHistoryKind.HarvestEvent) {
            listOfNotNull(
                kind.sizeCategory?.let { stringResource(harvestSizeCategoryLabelRes(it)) },
                kind.preservationMethod?.let { stringResource(preservationMethodLabelRes(it)) },
            )
        } else {
            emptyList()
        }
    return (extras + item.subtitle).filter { it.isNotBlank() }.joinToString(" · ")
}

@Composable
private fun DetailItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun ArchivePlantConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.plant_instance_archive_confirm_title)) },
        text = { Text(stringResource(R.string.plant_instance_archive_confirm_message)) },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("confirm_archive_plant_button")) {
                Text(stringResource(R.string.growing_space_archive_confirm_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.growing_space_archive_confirm_cancel)) }
        },
    )
}

@Composable
private fun ChangeLocationDialog(
    currentSpaceId: String?,
    hasCoordinates: Boolean,
    spatialObject: SpatialObject?,
    availableSpaces: List<GrowingSpace>,
    onDismiss: () -> Unit,
    onSelectLocation: (String?, Boolean, Boolean) -> Unit,
) {
    var selectedId by rememberSaveable(currentSpaceId) { mutableStateOf(currentSpaceId) }
    var clearCoordinates by rememberSaveable(currentSpaceId) { mutableStateOf(false) }
    var clearSpatialObject by rememberSaveable(currentSpaceId) { mutableStateOf(false) }
    val sameAsCurrentSpace = selectedId == currentSpaceId
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.plant_instance_change_location)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                LocationOptionRow(
                    selected = selectedId == null,
                    label = stringResource(R.string.create_plant_location_none),
                    onSelect = { selectedId = null },
                )
                availableSpaces.forEach { space ->
                    LocationOptionRow(
                        selected = selectedId == space.id,
                        label = space.name,
                        onSelect = { selectedId = space.id },
                    )
                }
                ClearCoordinatesNoticeRow(
                    hasCoordinates = hasCoordinates,
                    sameAsCurrentSpace = sameAsCurrentSpace,
                    hasSpaceSelected = selectedId != null,
                    clearCoordinates = clearCoordinates,
                    onClearCoordinatesChange = { clearCoordinates = it },
                )
                if (spatialObject != null) {
                    SpatialObjectUnlinkNoticeRow(
                        sameAsCurrentSpace = sameAsCurrentSpace,
                        clearSpatialObject = clearSpatialObject,
                        onClearSpatialObjectChange = { clearSpatialObject = it },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSelectLocation(selectedId, clearCoordinates, clearSpatialObject) },
                modifier = Modifier.testTag("confirm_location_change_button"),
            ) {
                Text(stringResource(R.string.create_garden_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.create_garden_cancel)) }
        },
    )
}

@Composable
private fun SpatialObjectUnlinkNoticeRow(
    sameAsCurrentSpace: Boolean,
    clearSpatialObject: Boolean,
    onClearSpatialObjectChange: (Boolean) -> Unit,
) {
    if (sameAsCurrentSpace) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = TouchTarget.minimum)
                    .clickable { onClearSpatialObjectChange(!clearSpatialObject) }
                    .padding(top = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = clearSpatialObject,
                onCheckedChange = onClearSpatialObjectChange,
                modifier = Modifier.testTag("clear_spatial_object_checkbox"),
            )
            Text(
                text = stringResource(R.string.plant_instance_clear_object_option),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    } else {
        Text(
            text = stringResource(R.string.plant_instance_location_object_unlink_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Spacing.xs),
        )
    }
}

@Composable
private fun ClearCoordinatesNoticeRow(
    hasCoordinates: Boolean,
    sameAsCurrentSpace: Boolean,
    hasSpaceSelected: Boolean,
    clearCoordinates: Boolean,
    onClearCoordinatesChange: (Boolean) -> Unit,
) {
    if (hasCoordinates && hasSpaceSelected && sameAsCurrentSpace) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = TouchTarget.minimum)
                    .clickable { onClearCoordinatesChange(!clearCoordinates) }
                    .padding(top = Spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = clearCoordinates,
                onCheckedChange = onClearCoordinatesChange,
                modifier = Modifier.testTag("clear_spot_coordinates_checkbox"),
            )
            Text(
                text = stringResource(R.string.plant_instance_clear_coordinates_option),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    } else if (hasCoordinates && !sameAsCurrentSpace) {
        Text(
            text = stringResource(R.string.plant_instance_location_move_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Spacing.s),
        )
    }
}

@Composable
private fun LocationOptionRow(
    selected: Boolean,
    label: String,
    onSelect: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = TouchTarget.minimum)
                .clickable(onClick = onSelect)
                .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Text(text = label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 8.dp))
    }
}
