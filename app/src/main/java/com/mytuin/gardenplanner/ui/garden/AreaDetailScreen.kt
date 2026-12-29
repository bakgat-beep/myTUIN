package com.mytuin.gardenplanner.ui.garden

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.ui.activity.QuickLogDialog
import com.mytuin.gardenplanner.ui.activity.QuickLogMode
import com.mytuin.gardenplanner.ui.activity.QuickLogSavedEvent
import com.mytuin.gardenplanner.ui.activity.QuickLogSavedResult
import com.mytuin.gardenplanner.ui.activity.QuickLogSnackbarEffect
import com.mytuin.gardenplanner.ui.components.DateFormatters
import com.mytuin.gardenplanner.ui.components.ErrorState
import com.mytuin.gardenplanner.ui.components.StatusPill
import com.mytuin.gardenplanner.ui.components.labels.activityDetailMethodLabelRes
import com.mytuin.gardenplanner.ui.components.labels.activityTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.areaTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.measurementPropertyLabelRes
import com.mytuin.gardenplanner.ui.components.labels.observationTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.recordStatusLabelRes
import com.mytuin.gardenplanner.ui.problem.ProblemListSection
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.time.ZoneId
import kotlinx.coroutines.launch

@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AreaDetailScreen(
    onNavigateBack: () -> Unit,
    onAddGrowingSpace: (gardenId: String, areaId: String) -> Unit = { _, _ -> },
    onSpaceClick: (spaceId: String) -> Unit = {},
    onSpatialObjectClick: (spatialObjectId: String) -> Unit = {},
    onProblemClick: (problemId: String) -> Unit = {},
    onRecordSoil: (areaId: String) -> Unit = {},
    onViewOnMap: (areaId: String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: AreaDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var activeQuickLogMode by rememberSaveable(stateSaver = QuickLogModeSaver) { mutableStateOf<QuickLogMode?>(null) }
    var lastSavedEvent by remember { mutableStateOf<QuickLogSavedEvent?>(null) }
    var showArchiveConfirm by rememberSaveable { mutableStateOf(false) }

    val actionErrorMsg = uiState.actionError?.let { stringResource(areaDetailErrorRes(it)) }
    LaunchedEffect(uiState.actionError) {
        val err = actionErrorMsg
        if (err != null) {
            try {
                snackbarHostState.showSnackbar(err)
            } finally {
                viewModel.clearActionError()
            }
        }
    }

    QuickLogSnackbarEffect(
        event = lastSavedEvent,
        snackbarHostState = snackbarHostState,
        onHandled = { lastSavedEvent = null },
    )

    AreaDetailDialogsOverlay(
        uiState = uiState,
        showArchiveConfirm = showArchiveConfirm,
        onDismissArchive = { showArchiveConfirm = false },
        onConfirmArchive = {
            showArchiveConfirm = false
            viewModel.archive()
        },
        activeQuickLogMode = activeQuickLogMode,
        onDismissQuickLog = { activeQuickLogMode = null },
        onQuickLogSaved = { result, undo -> lastSavedEvent = QuickLogSavedEvent(result, undo) },
        onSaveEdit = viewModel::saveEdit,
        onCloseEdit = viewModel::closeEditDialog,
    )

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        containerColor = Color.Transparent,
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection).testTag("area_detail_screen"),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { AreaDetailTopBar(uiState.area?.name, onNavigateBack, scrollBehavior) },
    ) { innerPadding ->
        AreaDetailContent(
            uiState = uiState,
            onEdit = viewModel::openEditDialog,
            onRequestArchive = { showArchiveConfirm = true },
            onRestore = viewModel::restore,
            onViewOnMap = onViewOnMap,
            onAddGrowingSpace = onAddGrowingSpace,
            onSpaceClick = onSpaceClick,
            onSpatialObjectClick = onSpatialObjectClick,
            onRecordSoil = onRecordSoil,
            onQuickLog = { activeQuickLogMode = it },
            onProblemClick = onProblemClick,
            onFeedbackMessage = { msg -> coroutineScope.launch { snackbarHostState.showSnackbar(msg) } },
            onRetry = viewModel::retry,
            modifier = Modifier.padding(innerPadding),
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun AreaDetailDialogsOverlay(
    uiState: AreaDetailUiState,
    showArchiveConfirm: Boolean,
    onDismissArchive: () -> Unit,
    onConfirmArchive: () -> Unit,
    activeQuickLogMode: QuickLogMode?,
    onDismissQuickLog: () -> Unit,
    onQuickLogSaved: (QuickLogSavedResult, () -> Unit) -> Unit,
    onSaveEdit: (String, AreaType, String?) -> Unit,
    onCloseEdit: () -> Unit,
) {
    activeQuickLogMode?.let { mode ->
        QuickLogDialog(
            mode = mode,
            onDismiss = onDismissQuickLog,
            initialAreaId = uiState.area?.id,
            onSavedResult = onQuickLogSaved,
        )
    }

    val area = uiState.area ?: return
    if (uiState.showEditDialog) {
        AreaEditorDialog(
            titleRes = R.string.area_edit_title,
            seedKey = "area_detail_edit_${area.id}",
            initialName = area.name,
            initialType = area.areaType,
            initialDescription = area.description.orEmpty(),
            errorText = uiState.editError?.let { stringResource(areaDetailErrorRes(it)) },
            onSave = onSaveEdit,
            onDismiss = onCloseEdit,
        )
    }

    if (showArchiveConfirm) {
        ArchiveAreaConfirmDialog(
            areaName = area.name,
            onConfirm = onConfirmArchive,
            onDismiss = onDismissArchive,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AreaDetailTopBar(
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
                text = title ?: stringResource(R.string.area_detail_title),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        navigationIcon = {
            IconButton(
                onClick = onNavigateBack,
                modifier = Modifier.testTag("area_detail_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back_action),
                )
            }
        },
    )
}

@Suppress("LongParameterList")
@Composable
private fun AreaDetailContent(
    uiState: AreaDetailUiState,
    onEdit: () -> Unit,
    onRequestArchive: () -> Unit,
    onRestore: () -> Unit,
    onViewOnMap: (String) -> Unit,
    onAddGrowingSpace: (String, String) -> Unit,
    onSpaceClick: (String) -> Unit,
    onSpatialObjectClick: (String) -> Unit,
    onRecordSoil: (String) -> Unit,
    onQuickLog: (QuickLogMode) -> Unit,
    onProblemClick: (String) -> Unit,
    onFeedbackMessage: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        uiState.isLoading ->
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        uiState.loadError || uiState.area == null ->
            ErrorState(message = stringResource(R.string.area_detail_load_error), onRetry = onRetry, modifier = modifier)
        else -> {
            val area = uiState.area
            Column(
                modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.screenMargin),
                verticalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                AreaHeaderCard(
                    area = area,
                    uiState = uiState,
                    onEdit = onEdit,
                    onViewOnMap = { onViewOnMap(area.id) },
                    onRequestArchive = onRequestArchive,
                    onRestore = onRestore,
                )
                AreaLogShortcutsRow(
                    onRecordSoil = { onRecordSoil(area.id) },
                    onQuickLog = onQuickLog,
                )
                AreaGrowingSpacesSection(
                    spaces = uiState.growingSpaces,
                    onAddGrowingSpace = { onAddGrowingSpace(area.gardenId, area.id) },
                    onSpaceClick = onSpaceClick,
                )
                AreaSpatialObjectsSection(
                    spatialObjects = uiState.spatialObjects,
                    onSpatialObjectClick = onSpatialObjectClick,
                )
                ProblemListSection(
                    gardenId = area.gardenId,
                    growingSpaceId = null,
                    plantInstanceId = null,
                    emptyText = stringResource(R.string.problems_empty_area),
                    onFeedbackMessage = onFeedbackMessage,
                    onProblemClick = onProblemClick,
                    areaId = area.id,
                )
                AreaTimelineSection(entries = uiState.timelineEntries, zoneId = uiState.zoneId)
            }
        }
    }
}

@Composable
private fun AreaHeaderCard(
    area: Area,
    uiState: AreaDetailUiState,
    onEdit: () -> Unit,
    onViewOnMap: () -> Unit,
    onRequestArchive: () -> Unit,
    onRestore: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(areaTypeLabelRes(area.areaType)),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                area.status?.let { status ->
                    StatusPill(text = stringResource(recordStatusLabelRes(status)))
                }
            }
            area.description?.let { desc ->
                Text(text = desc, style = MaterialTheme.typography.bodyMedium)
            }
            val mapStatus =
                if (area.geometry == null) {
                    stringResource(R.string.area_not_on_map_badge)
                } else {
                    val dimsText =
                        formatAreaDimensions(
                            uiState.boundingWidthMetres,
                            uiState.boundingLengthMetres,
                            uiState.areaSquareMetres,
                            uiState.unitSystem,
                        )
                    dimsText?.let { "${stringResource(R.string.area_on_map_badge)} · $it" }
                        ?: stringResource(R.string.area_on_map_badge)
                }
            Text(
                text = mapStatus,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AreaHeaderActionsRow(
                isArchived = area.status == RecordStatus.ARCHIVED,
                onEdit = onEdit,
                onViewOnMap = onViewOnMap,
                onRequestArchive = onRequestArchive,
                onRestore = onRestore,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AreaHeaderActionsRow(
    isArchived: Boolean,
    onEdit: () -> Unit,
    onViewOnMap: () -> Unit,
    onRequestArchive: () -> Unit,
    onRestore: () -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Button(onClick = onEdit, modifier = Modifier.testTag("area_detail_edit_button")) {
            Icon(Icons.Filled.Edit, contentDescription = null)
            Spacer(modifier = Modifier.width(Spacing.xs))
            Text(stringResource(R.string.area_edit_action))
        }
        OutlinedButton(onClick = onViewOnMap, modifier = Modifier.testTag("area_detail_view_on_map_button")) {
            Icon(Icons.Filled.Map, contentDescription = null)
            Spacer(modifier = Modifier.width(Spacing.xs))
            Text(stringResource(R.string.area_view_on_map_action))
        }
        if (isArchived) {
            OutlinedButton(onClick = onRestore, modifier = Modifier.testTag("area_detail_restore_button")) {
                Icon(Icons.Filled.RestoreFromTrash, contentDescription = null)
                Spacer(modifier = Modifier.width(Spacing.xs))
                Text(stringResource(R.string.area_restore_action))
            }
        } else {
            OutlinedButton(onClick = onRequestArchive, modifier = Modifier.testTag("area_detail_archive_button")) {
                Icon(Icons.Filled.Archive, contentDescription = null)
                Spacer(modifier = Modifier.width(Spacing.xs))
                Text(stringResource(R.string.garden_detail_archive_action))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AreaLogShortcutsRow(
    onRecordSoil: () -> Unit,
    onQuickLog: (QuickLogMode) -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        AssistChip(
            onClick = onRecordSoil,
            label = { Text(stringResource(R.string.growing_space_record_soil_action)) },
            leadingIcon = { Icon(Icons.Filled.Science, contentDescription = null) },
            modifier = Modifier.testTag("area_detail_record_soil_button"),
        )
        AssistChip(
            onClick = { onQuickLog(QuickLogMode.Water) },
            label = { Text(stringResource(R.string.add_option_water)) },
            leadingIcon = { Icon(Icons.Filled.WaterDrop, contentDescription = null) },
            modifier = Modifier.testTag("area_detail_quick_log_water"),
        )
        AssistChip(
            onClick = { onQuickLog(QuickLogMode.Observe) },
            label = { Text(stringResource(R.string.add_option_observe)) },
            leadingIcon = { Icon(Icons.Filled.Visibility, contentDescription = null) },
            modifier = Modifier.testTag("area_detail_quick_log_observe"),
        )
        AssistChip(
            onClick = { onQuickLog(QuickLogMode.GeneralActivity(ActivityType.FEEDING)) },
            label = { Text(stringResource(R.string.add_option_feed)) },
            leadingIcon = { Icon(Icons.Filled.Science, contentDescription = null) },
            modifier = Modifier.testTag("area_detail_quick_log_feed"),
        )
    }
}

@Composable
private fun AreaGrowingSpacesSection(
    spaces: List<GrowingSpace>,
    onAddGrowingSpace: () -> Unit,
    onSpaceClick: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = stringResource(R.string.garden_detail_growing_spaces_section), style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = onAddGrowingSpace, modifier = Modifier.testTag("area_detail_add_space_button")) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(Spacing.xs))
            Text(stringResource(R.string.growing_spaces_add_action))
        }
    }
    if (spaces.isEmpty()) {
        Text(
            text = stringResource(R.string.area_detail_spaces_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            spaces.forEach { space ->
                Card(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable { onSpaceClick(space.id) }
                            .testTag("area_detail_space_${space.id}"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(Spacing.m),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = space.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = stringResource(spaceTypeLabelRes(space.spaceType)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StatusPill(text = stringResource(statusLabelRes(space.status)))
                    }
                }
            }
        }
    }
}

@Composable
private fun AreaSpatialObjectsSection(
    spatialObjects: List<SpatialObject>,
    onSpatialObjectClick: (String) -> Unit,
) {
    Text(text = stringResource(R.string.garden_detail_spatial_objects_section), style = MaterialTheme.typography.titleMedium)
    if (spatialObjects.isEmpty()) {
        Text(
            text = stringResource(R.string.area_detail_objects_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            spatialObjects.forEach { obj ->
                Card(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable { onSpatialObjectClick(obj.id) }
                            .testTag("area_detail_object_${obj.id}"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(Spacing.m)) {
                        Text(
                            text = obj.name?.takeIf { it.isNotBlank() } ?: stringResource(infrastructureTypeLabelRes(obj.objectType)),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = stringResource(infrastructureTypeLabelRes(obj.objectType)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AreaTimelineSection(
    entries: List<AreaTimelineEntry>,
    zoneId: ZoneId,
) {
    Text(text = stringResource(R.string.area_detail_history_section), style = MaterialTheme.typography.titleMedium)
    if (entries.isEmpty()) {
        Text(
            text = stringResource(R.string.area_detail_history_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            entries.forEach { entry ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(Spacing.s)) {
                        val title =
                            when (val kind = entry.kind) {
                                is AreaTimelineKind.ActivityEntry -> {
                                    val typeLabel = stringResource(activityTypeLabelRes(kind.type))
                                    val methodLabel = activityDetailMethodLabelRes(kind.detail)?.let { stringResource(it) }
                                    if (methodLabel != null) {
                                        stringResource(R.string.timeline_activity_with_method_format, typeLabel, methodLabel)
                                    } else {
                                        typeLabel
                                    }
                                }
                                is AreaTimelineKind.ObservationEntry ->
                                    stringResource(
                                        R.string.timeline_observation_format,
                                        stringResource(observationTypeLabelRes(kind.type)),
                                    )
                                is AreaTimelineKind.MeasurementEntry ->
                                    stringResource(
                                        R.string.timeline_measured_format,
                                        stringResource(measurementPropertyLabelRes(kind.property)),
                                        kind.formattedValue,
                                    )
                            }
                        Text(text = title, style = MaterialTheme.typography.bodyMedium)
                        val dateText = DateFormatters.rememberMediumDate(entry.timestampMillis, zoneId)
                        val subtitle = listOf(dateText, entry.summary).filter { it.isNotBlank() }.joinToString(" · ")
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ArchiveAreaConfirmDialog(
    areaName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.area_archive_confirm_title)) },
        text = { Text(stringResource(R.string.area_archive_confirm_message, areaName)) },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("confirm_archive_area_button")) {
                Text(stringResource(R.string.area_archive_confirm_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.form_action_cancel)) }
        },
    )
}

private fun formatAreaDimensions(
    widthMetres: Double?,
    lengthMetres: Double?,
    areaSquareMetres: Double?,
    unitSystem: UnitSystem,
): String? {
    val lengthLabel = UnitConverter.lengthUnitLabel(unitSystem)
    val areaLabel = UnitConverter.areaUnitLabel(unitSystem)
    val dimsPart =
        if (widthMetres != null && lengthMetres != null) {
            val w = UnitConverter.formatNumber(UnitConverter.lengthToDisplay(widthMetres, unitSystem))
            val l = UnitConverter.formatNumber(UnitConverter.lengthToDisplay(lengthMetres, unitSystem))
            "$w × $l $lengthLabel"
        } else {
            null
        }
    val areaPart =
        areaSquareMetres?.let {
            "${UnitConverter.formatNumber(UnitConverter.areaToDisplay(it, unitSystem))} $areaLabel"
        }
    return listOfNotNull(dimsPart, areaPart).joinToString(" · ").ifBlank { null }
}

private fun areaDetailErrorRes(error: AreaDetailError): Int =
    when (error) {
        AreaDetailError.NAME_EMPTY -> R.string.area_name_empty_error
        AreaDetailError.UPDATE_FAILED -> R.string.area_update_error
        AreaDetailError.ARCHIVE_FAILED -> R.string.area_archive_error
        AreaDetailError.RESTORE_FAILED -> R.string.area_restore_error
    }
