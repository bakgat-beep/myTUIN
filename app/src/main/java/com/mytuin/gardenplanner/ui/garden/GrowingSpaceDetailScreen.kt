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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Grass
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.vocabulary.MediaEntityType
import com.mytuin.gardenplanner.ui.components.PhotoAttachmentsSection
import java.time.Instant
import java.time.temporal.ChronoUnit
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.recommendations.AssessedValue
import com.mytuin.gardenplanner.domain.recommendations.PlantRecommendationEvaluation
import com.mytuin.gardenplanner.domain.recommendations.SpaceConditionSummary
import com.mytuin.gardenplanner.domain.recommendations.ValueProvenance
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.GeometryType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.ui.activity.EditLogDialog
import com.mytuin.gardenplanner.ui.activity.EditableLogRecord
import com.mytuin.gardenplanner.ui.activity.QuickLogDialog
import com.mytuin.gardenplanner.ui.activity.QuickLogMode
import com.mytuin.gardenplanner.ui.activity.QuickLogSavedEvent
import com.mytuin.gardenplanner.ui.activity.QuickLogSnackbarEffect
import com.mytuin.gardenplanner.ui.components.BedCapacityDetailCard
import com.mytuin.gardenplanner.ui.components.DateFormatters
import com.mytuin.gardenplanner.ui.components.ErrorState
import com.mytuin.gardenplanner.ui.components.StatusPill
import com.mytuin.gardenplanner.ui.components.labels.activityDetailMethodLabelRes
import com.mytuin.gardenplanner.ui.components.labels.activityTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.confidenceLabelRes
import com.mytuin.gardenplanner.ui.components.labels.evidenceSourceTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.harvestLossCauseLabelRes
import com.mytuin.gardenplanner.ui.components.labels.harvestSizeCategoryLabelRes
import com.mytuin.gardenplanner.ui.components.labels.measurementPropertyLabelRes
import com.mytuin.gardenplanner.ui.components.labels.observationTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.preservationMethodLabelRes
import com.mytuin.gardenplanner.ui.planner.SuitabilityStatusBadge
import com.mytuin.gardenplanner.ui.problem.ProblemListSection
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.time.ZoneId
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GrowingSpaceDetailScreen(
    onNavigateBack: () -> Unit,
    onEdit: () -> Unit,
    onAddPlant: (spaceId: String) -> Unit = {},
    onPlantClick: (instanceId: String) -> Unit = {},
    onWhatToGrowHere: (spaceId: String) -> Unit = {},
    onRecordSoil: (spaceId: String) -> Unit = {},
    onNavigateToSoilOverview: () -> Unit = {},
    onNavigateToArea: (areaId: String) -> Unit = {},
    onProblemClick: (problemId: String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: GrowingSpaceDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var activeQuickLogMode by rememberSaveable(stateSaver = QuickLogModeSaver) { mutableStateOf<QuickLogMode?>(null) }
    var editingLogRecordKey by rememberSaveable { mutableStateOf<String?>(null) }
    val editingLogRecord =
        remember(editingLogRecordKey, uiState.timelineEvents) {
            val key = editingLogRecordKey ?: return@remember null
            uiState.timelineEvents
                .asSequence()
                .mapNotNull { it.editableRecord }
                .firstOrNull { it.savedKey == key }
        }
    val editedFeedback = stringResource(R.string.edit_log_saved_feedback)

    GrowingSpaceDetailOverlays(
        uiState = uiState,
        activeQuickLogMode = activeQuickLogMode,
        editingLogRecord = editingLogRecord,
        snackbarHostState = snackbarHostState,
        onFinishedHandled = viewModel::onFinishedHandled,
        onActionErrorHandled = viewModel::onActionErrorHandled,
        onNavigateBack = onNavigateBack,
        onDismissQuickLog = { activeQuickLogMode = null },
        onDismissEditLog = { editingLogRecordKey = null },
        onLogEdited = { coroutineScope.launch { snackbarHostState.showSnackbar(editedFeedback) } },
    )

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        containerColor = Color.Transparent,
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection).testTag("growing_space_detail_screen"),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            GrowingSpaceDetailTopBar(
                title = uiState.space?.name ?: stringResource(R.string.nav_garden),
                onNavigateBack = onNavigateBack,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        GrowingSpaceDetailContent(
            uiState = uiState,
            onEdit = onEdit,
            onArchive = viewModel::archive,
            onRestore = viewModel::restore,
            onAddPlant = { uiState.space?.let { onAddPlant(it.id) } },
            onPlantClick = onPlantClick,
            onWhatToGrowHere = { uiState.space?.let { onWhatToGrowHere(it.id) } },
            onRecordSoil = { uiState.space?.let { onRecordSoil(it.id) } },
            onNavigateToSoilOverview = onNavigateToSoilOverview,
            onNavigateToArea = onNavigateToArea,
            onQuickLog = { activeQuickLogMode = it },
            onEditLogRecord = { editingLogRecordKey = it.savedKey },
            onSelectTimelineFilter = viewModel::selectTimelineFilter,
            onShowMoreTimeline = viewModel::showMoreTimelineEvents,
            onFeedbackMessage = { msg -> coroutineScope.launch { snackbarHostState.showSnackbar(msg) } },
            onProblemClick = onProblemClick,
            photosSection =
                uiState.space?.let { space ->
                    {
                        PhotoAttachmentsSection(
                            gardenId = space.gardenId,
                            entityType = MediaEntityType.GROWING_SPACE,
                            entityId = space.id,
                        )
                    }
                },
            onRetry = viewModel::retry,
            modifier = Modifier.padding(innerPadding),
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun GrowingSpaceDetailOverlays(
    uiState: GrowingSpaceDetailUiState,
    activeQuickLogMode: QuickLogMode?,
    editingLogRecord: EditableLogRecord?,
    snackbarHostState: SnackbarHostState,
    onFinishedHandled: () -> Unit,
    onActionErrorHandled: () -> Unit,
    onNavigateBack: () -> Unit,
    onDismissQuickLog: () -> Unit,
    onDismissEditLog: () -> Unit,
    onLogEdited: () -> Unit,
) {
    var lastSavedEvent by remember { mutableStateOf<QuickLogSavedEvent?>(null) }
    val archiveErrorMsg = stringResource(R.string.space_archive_error)
    val restoreErrorMsg = stringResource(R.string.space_restore_error)

    LaunchedEffect(uiState.finishedEvent) {
        if (uiState.finishedEvent != null) {
            onFinishedHandled()
            onNavigateBack()
        }
    }

    LaunchedEffect(uiState.actionError) {
        val error = uiState.actionError ?: return@LaunchedEffect
        val message =
            when (error) {
                GrowingSpaceDetailUiState.ActionError.ARCHIVE_FAILED -> archiveErrorMsg
                GrowingSpaceDetailUiState.ActionError.RESTORE_FAILED -> restoreErrorMsg
            }
        try {
            snackbarHostState.showSnackbar(message)
        } finally {
            onActionErrorHandled()
        }
    }

    QuickLogSnackbarEffect(
        event = lastSavedEvent,
        snackbarHostState = snackbarHostState,
        onHandled = { lastSavedEvent = null },
    )

    activeQuickLogMode?.let { mode ->
        QuickLogDialog(
            mode = mode,
            onDismiss = onDismissQuickLog,
            initialSpaceId = uiState.space?.id,
            onSavedResult = { result, undo -> lastSavedEvent = QuickLogSavedEvent(result, undo) },
        )
    }

    editingLogRecord?.let { record ->
        EditLogDialog(
            record = record,
            onDismiss = onDismissEditLog,
            onSaved = onLogEdited,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GrowingSpaceDetailTopBar(
    title: String,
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
                text = title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        navigationIcon = {
            IconButton(
                onClick = onNavigateBack,
                modifier = Modifier.testTag("growing_space_detail_back_button"),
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
fun GrowingSpaceDetailContent(
    uiState: GrowingSpaceDetailUiState,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    onRestore: () -> Unit,
    onAddPlant: () -> Unit = {},
    onPlantClick: (String) -> Unit = {},
    onWhatToGrowHere: () -> Unit = {},
    onRecordSoil: () -> Unit = {},
    onNavigateToSoilOverview: () -> Unit = {},
    onNavigateToArea: (areaId: String) -> Unit = {},
    onQuickLog: (QuickLogMode) -> Unit = {},
    onEditLogRecord: (EditableLogRecord) -> Unit = {},
    onSelectTimelineFilter: (SpaceTimelineFilter) -> Unit = {},
    onShowMoreTimeline: () -> Unit = {},
    onFeedbackMessage: (String) -> Unit = {},
    onProblemClick: (String) -> Unit = {},
    problemsSection: (@Composable () -> Unit)? = null,
    photosSection: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit = {},
) {
    when {
        uiState.isLoading ->
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        uiState.loadError || uiState.space == null ->
            ErrorState(message = stringResource(R.string.growing_space_detail_load_error), onRetry = onRetry, modifier = modifier)
        else ->
            LoadedGrowingSpaceDetail(
                uiState = uiState,
                space = uiState.space,
                onEdit = onEdit,
                onArchive = onArchive,
                onRestore = onRestore,
                onAddPlant = onAddPlant,
                onPlantClick = onPlantClick,
                onWhatToGrowHere = onWhatToGrowHere,
                onRecordSoil = onRecordSoil,
                onNavigateToSoilOverview = onNavigateToSoilOverview,
                onNavigateToArea = onNavigateToArea,
                onQuickLog = onQuickLog,
                onEditLogRecord = onEditLogRecord,
                onSelectTimelineFilter = onSelectTimelineFilter,
                onShowMoreTimeline = onShowMoreTimeline,
                onFeedbackMessage = onFeedbackMessage,
                onProblemClick = onProblemClick,
                problemsSection = problemsSection,
                photosSection = photosSection,
                modifier = modifier,
            )
    }
}

@Suppress("LongParameterList")
@Composable
private fun LoadedGrowingSpaceDetail(
    uiState: GrowingSpaceDetailUiState,
    space: GrowingSpace,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    onRestore: () -> Unit,
    onAddPlant: () -> Unit,
    onPlantClick: (String) -> Unit,
    onWhatToGrowHere: () -> Unit,
    onRecordSoil: () -> Unit,
    onNavigateToSoilOverview: () -> Unit,
    onNavigateToArea: (areaId: String) -> Unit,
    onQuickLog: (QuickLogMode) -> Unit,
    onEditLogRecord: (EditableLogRecord) -> Unit,
    onSelectTimelineFilter: (SpaceTimelineFilter) -> Unit,
    onShowMoreTimeline: () -> Unit,
    onFeedbackMessage: (String) -> Unit,
    onProblemClick: (String) -> Unit,
    problemsSection: (@Composable () -> Unit)?,
    photosSection: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
) {
    var showArchiveConfirm by rememberSaveable { mutableStateOf(false) }

    if (showArchiveConfirm) {
        ArchiveConfirmDialog(
            onConfirm = {
                showArchiveConfirm = false
                onArchive()
            },
            onDismiss = { showArchiveConfirm = false },
        )
    }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.screenMargin),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Text(
            text = typeAndStatusLine(space),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        uiState.area?.let { area ->
            AssistChip(
                onClick = { onNavigateToArea(area.id) },
                label = { Text(stringResource(R.string.growing_space_area_badge_format, area.name)) },
                modifier = Modifier.testTag("growing_space_area_chip"),
            )
        }
        val lastWateredDays =
            remember(uiState.lastWateredMillis, uiState.zoneId) {
                uiState.lastWateredMillis?.let {
                    val lastDate = Instant.ofEpochMilli(it).atZone(uiState.zoneId).toLocalDate()
                    val today = Instant.now().atZone(uiState.zoneId).toLocalDate()
                    ChronoUnit.DAYS.between(lastDate, today).coerceAtLeast(0L)
                }
            }
        lastWateredDays?.let { days ->
            Text(
                text =
                    if (days == 0L) {
                        stringResource(R.string.space_last_watered_today)
                    } else {
                        stringResource(R.string.space_last_watered_days_ago, days)
                    },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("space_last_watered_label"),
            )
        }
        SpacePlannerShortcutRow(onWhatToGrowHere = onWhatToGrowHere, onRecordSoil = onRecordSoil, onQuickLog = onQuickLog)
        SpaceSummaryCardsSection(
            uiState = uiState,
            space = space,
            onEdit = onEdit,
            onAddPlant = onAddPlant,
            onWhatToGrowHere = onWhatToGrowHere,
            onRecordSoil = onRecordSoil,
            onNavigateToSoilOverview = onNavigateToSoilOverview,
        )
        photosSection?.invoke()
        PlantsSection(plants = uiState.plants, onAddPlant = onAddPlant, onPlantClick = onPlantClick)
        SpaceSecondaryDetailSections(
            uiState = uiState,
            space = space,
            onEditLogRecord = onEditLogRecord,
            onSelectTimelineFilter = onSelectTimelineFilter,
            onShowMoreTimeline = onShowMoreTimeline,
            onFeedbackMessage = onFeedbackMessage,
            onProblemClick = onProblemClick,
            problemsSection = problemsSection,
        )
        DetailActions(space = space, onEdit = onEdit, onRequestArchive = { showArchiveConfirm = true }, onRestore = onRestore)
    }
}

@Suppress("LongParameterList")
@Composable
private fun SpaceSecondaryDetailSections(
    uiState: GrowingSpaceDetailUiState,
    space: GrowingSpace,
    onEditLogRecord: (EditableLogRecord) -> Unit,
    onSelectTimelineFilter: (SpaceTimelineFilter) -> Unit,
    onShowMoreTimeline: () -> Unit,
    onFeedbackMessage: (String) -> Unit,
    onProblemClick: (String) -> Unit,
    problemsSection: (@Composable () -> Unit)?,
) {
    if (problemsSection != null) {
        problemsSection()
    } else {
        ProblemListSection(
            gardenId = space.gardenId,
            growingSpaceId = space.id,
            plantInstanceId = null,
            emptyText = stringResource(R.string.problems_empty_space),
            onFeedbackMessage = onFeedbackMessage,
            onProblemClick = onProblemClick,
        )
    }
    DimensionsSection(
        space = space,
        computedDimensions = uiState.bedCapacity?.dimensions,
        unitSystem = uiState.unitSystem,
    )
    GeometrySection(space)
    NotesSection(space)
    if (uiState.totalTimelineEventsCount > 0 || uiState.timelineEvents.isNotEmpty()) {
        SpaceTimelineSection(
            events = uiState.timelineEvents,
            zoneId = uiState.zoneId,
            selectedFilter = uiState.selectedTimelineFilter,
            hasMore = uiState.hasMoreTimelineEvents,
            onSelectFilter = onSelectTimelineFilter,
            onShowMore = onShowMoreTimeline,
            onEditRecord = onEditLogRecord,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun SpaceSummaryCardsSection(
    uiState: GrowingSpaceDetailUiState,
    space: GrowingSpace,
    onEdit: () -> Unit,
    onAddPlant: () -> Unit,
    onWhatToGrowHere: () -> Unit,
    onRecordSoil: () -> Unit,
    onNavigateToSoilOverview: () -> Unit,
) {
    uiState.bedCapacity?.let { capacity ->
        BedCapacityDetailCard(
            summary = capacity,
            unitSystem = uiState.unitSystem,
            fitPreviews = uiState.topMatches.mapNotNull { it.cropFitEstimate },
            onEditSpace = onEdit,
            onAddPlant = onAddPlant,
        )
    }
    uiState.conditionSummary?.let {
        SoilConditionCard(
            summary = it,
            onRecordSoil = onRecordSoil,
            onNavigateToSoilOverview = onNavigateToSoilOverview,
        )
    }
    TopMatchesCard(matches = uiState.topMatches, onWhatToGrowHere = onWhatToGrowHere)
    DescriptionSection(space)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpacePlannerShortcutRow(
    onWhatToGrowHere: () -> Unit,
    onRecordSoil: () -> Unit,
    onQuickLog: (QuickLogMode) -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        AssistChip(
            onClick = onWhatToGrowHere,
            label = { Text(stringResource(R.string.growing_space_what_to_grow_action)) },
            leadingIcon = { Icon(Icons.Filled.EditCalendar, contentDescription = null) },
            modifier = Modifier.testTag("growing_space_what_to_grow_button"),
        )
        AssistChip(
            onClick = onRecordSoil,
            label = { Text(stringResource(R.string.growing_space_record_soil_action)) },
            leadingIcon = { Icon(Icons.Filled.Science, contentDescription = null) },
            modifier = Modifier.testTag("growing_space_record_soil_button"),
        )
        AssistChip(
            onClick = { onQuickLog(QuickLogMode.Water) },
            label = { Text(stringResource(R.string.add_option_water)) },
            leadingIcon = { Icon(Icons.Filled.WaterDrop, contentDescription = null) },
            modifier = Modifier.testTag("growing_space_quick_log_water"),
        )
        AssistChip(
            onClick = { onQuickLog(QuickLogMode.Observe) },
            label = { Text(stringResource(R.string.add_option_observe)) },
            leadingIcon = { Icon(Icons.Filled.Visibility, contentDescription = null) },
            modifier = Modifier.testTag("growing_space_quick_log_observe"),
        )
        AssistChip(
            onClick = { onQuickLog(QuickLogMode.Harvest) },
            label = { Text(stringResource(R.string.add_option_harvest)) },
            leadingIcon = { Icon(Icons.Filled.Grass, contentDescription = null) },
            modifier = Modifier.testTag("growing_space_quick_log_harvest"),
        )
        AssistChip(
            onClick = { onQuickLog(QuickLogMode.GeneralActivity(ActivityType.FEEDING)) },
            label = { Text(stringResource(R.string.add_option_feed)) },
            leadingIcon = { Icon(Icons.Filled.Science, contentDescription = null) },
            modifier = Modifier.testTag("growing_space_quick_log_feed"),
        )
    }
}

@Composable
private fun SoilConditionCard(
    summary: SpaceConditionSummary,
    onRecordSoil: () -> Unit,
    onNavigateToSoilOverview: () -> Unit,
) {
    var showWhy by rememberSaveable { mutableStateOf(false) }
    Card(
        modifier = Modifier.fillMaxWidth().testTag("growing_space_soil_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.growing_space_soil_section), style = MaterialTheme.typography.titleMedium)
                Row {
                    TextButton(onClick = onNavigateToSoilOverview, modifier = Modifier.testTag("soil_overview_shortcut_button")) {
                        Text(stringResource(R.string.soil_overview_action_short))
                    }
                    TextButton(onClick = { showWhy = !showWhy }, modifier = Modifier.testTag("soil_why_button")) {
                        Text(stringResource(if (showWhy) R.string.soil_why_hide_action else R.string.soil_why_action))
                    }
                    TextButton(onClick = onRecordSoil) { Text(stringResource(R.string.growing_space_soil_add_short)) }
                }
            }
            ConditionLine(label = stringResource(R.string.soil_light_label), assessed = summary.lightCondition)
            ConditionLine(label = stringResource(R.string.soil_drainage_label), assessed = summary.drainage)
            ConditionLine(label = stringResource(R.string.soil_texture_label), assessed = summary.soilTexture)
            ConditionLine(label = stringResource(R.string.soil_ph_label), assessed = summary.ph)
            ConditionLine(label = stringResource(R.string.soil_moisture_label), assessed = summary.moisturePercent)
            summary.conflictNote?.let { note ->
                Text(text = note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            if (showWhy) {
                SoilEvidenceSection(summary = summary)
            }
            val needsMeasuredData =
                listOf(
                    summary.ph.provenance,
                    summary.moisturePercent.provenance,
                    summary.soilTexture.provenance,
                    summary.drainage.provenance,
                ).any { it != ValueProvenance.MEASURED }
            if (needsMeasuredData) {
                Text(
                    text = stringResource(R.string.soil_test_guidance_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TopMatchesCard(
    matches: List<PlantRecommendationEvaluation>,
    onWhatToGrowHere: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("growing_space_top_matches_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.growing_space_top_matches_title), style = MaterialTheme.typography.titleMedium)
                TextButton(
                    onClick = onWhatToGrowHere,
                    modifier = Modifier.testTag("growing_space_top_matches_planner_button"),
                ) {
                    Text(stringResource(R.string.growing_space_top_matches_see_all))
                }
            }
            if (matches.isEmpty()) {
                Text(
                    text = stringResource(R.string.growing_space_top_matches_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                matches.forEachIndexed { index, eval ->
                    if (index > 0) HorizontalDivider()
                    TopMatchRow(eval)
                }
            }
        }
    }
}

@Composable
private fun TopMatchRow(evaluation: PlantRecommendationEvaluation) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xs),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = Spacing.s)) {
            Text(text = evaluation.plant.canonicalName, style = MaterialTheme.typography.titleSmall)
            evaluation.matchedCultivar?.let { cultivar ->
                Text(
                    text = stringResource(R.string.planner_matched_cultivar_format, cultivar.name),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text = evaluation.summaryLine,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SuitabilityStatusBadge(evaluation.status)
    }
}

@Composable
private fun SoilEvidenceSection(summary: SpaceConditionSummary) {
    HorizontalDivider(modifier = Modifier.padding(vertical = Spacing.xs))
    Text(
        text = stringResource(R.string.soil_evidence_header),
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.testTag("soil_evidence_section"),
    )
    val assessedPairs =
        listOf(
            stringResource(R.string.soil_light_label) to summary.lightCondition,
            stringResource(R.string.soil_drainage_label) to summary.drainage,
            stringResource(R.string.soil_texture_label) to summary.soilTexture,
            stringResource(R.string.soil_ph_label) to summary.ph,
            stringResource(R.string.soil_moisture_label) to summary.moisturePercent,
        )
    val evidenceLines =
        assessedPairs.flatMap { (traitLabel, assessed) ->
            val confLabel = stringResource(confidenceLabelRes(assessed.confidence))
            assessed.sourceEvidence.map { ref ->
                val sourceLabel = stringResource(evidenceSourceTypeLabelRes(ref.sourceType))
                stringResource(R.string.soil_evidence_line_format, traitLabel, confLabel, sourceLabel, ref.summary)
            }
        }
    if (evidenceLines.isEmpty()) {
        Text(
            text = stringResource(R.string.soil_no_evidence_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        evidenceLines.forEach { line ->
            Text(text = "• $line", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun <T> ConditionLine(
    label: String,
    assessed: AssessedValue<T>,
) {
    val valueText =
        when (assessed.provenance) {
            ValueProvenance.MEASURED -> assessed.summary ?: stringResource(R.string.provenance_measured)
            ValueProvenance.ESTIMATED -> assessed.summary ?: stringResource(R.string.provenance_estimated)
            ValueProvenance.UNKNOWN -> stringResource(R.string.garden_detail_not_set)
        }
    val tag =
        when (assessed.provenance) {
            ValueProvenance.MEASURED -> stringResource(R.string.provenance_measured)
            ValueProvenance.ESTIMATED -> stringResource(R.string.provenance_estimated)
            ValueProvenance.UNKNOWN -> stringResource(R.string.provenance_unknown)
        }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text = "$label ($tag)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = valueText, style = MaterialTheme.typography.bodySmall)
    }
}

@Suppress("LongParameterList")
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpaceTimelineSection(
    events: List<SpaceTimelineEvent>,
    zoneId: ZoneId,
    selectedFilter: SpaceTimelineFilter,
    hasMore: Boolean,
    onSelectFilter: (SpaceTimelineFilter) -> Unit,
    onShowMore: () -> Unit,
    onEditRecord: (EditableLogRecord) -> Unit,
) {
    Text(text = stringResource(R.string.growing_space_history_section), style = MaterialTheme.typography.titleMedium)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        SpaceTimelineFilter.entries.forEach { filter ->
            FilterChip(
                selected = selectedFilter == filter,
                onClick = { onSelectFilter(filter) },
                label = { Text(stringResource(timelineFilterLabelRes(filter))) },
                modifier = Modifier.testTag("space_timeline_filter_${filter.name.lowercase()}"),
            )
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        events.forEach { event ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(Spacing.s),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(spaceTimelineTitle(event), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            spaceTimelineSubtitle(event, zoneId),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    event.editableRecord?.let { record ->
                        IconButton(
                            onClick = { onEditRecord(record) },
                            modifier = Modifier.testTag("space_timeline_edit_${event.id}"),
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.edit_log_action))
                        }
                    }
                }
            }
        }
    }
    if (hasMore) {
        OutlinedButton(
            onClick = onShowMore,
            modifier = Modifier.fillMaxWidth().testTag("space_timeline_show_more_button"),
        ) {
            Text(stringResource(R.string.space_timeline_show_more))
        }
    }
}

@Composable
private fun spaceTimelineTitle(event: SpaceTimelineEvent): String =
    when (val kind = event.kind) {
        is SpaceTimelineEventKind.ActivityEvent -> {
            val typeLabel = stringResource(activityTypeLabelRes(kind.type))
            val methodLabel = activityDetailMethodLabelRes(kind.detail)?.let { stringResource(it) }
            if (methodLabel != null) {
                stringResource(R.string.timeline_activity_with_method_format, typeLabel, methodLabel)
            } else {
                typeLabel
            }
        }
        is SpaceTimelineEventKind.ObservationEvent ->
            stringResource(R.string.timeline_observation_format, stringResource(observationTypeLabelRes(kind.type)))
        is SpaceTimelineEventKind.MeasurementEvent ->
            stringResource(
                R.string.timeline_measured_format,
                stringResource(measurementPropertyLabelRes(kind.property)),
                kind.formattedValue,
            )
        is SpaceTimelineEventKind.HarvestEvent ->
            stringResource(R.string.timeline_harvest_format, kind.formattedQuantity)
        is SpaceTimelineEventKind.HarvestLossEvent -> {
            val causeLabel =
                kind.cause?.let { stringResource(harvestLossCauseLabelRes(it)) }
                    ?: stringResource(R.string.vocab_common_unspecified)
            stringResource(R.string.timeline_harvest_loss_format, causeLabel, kind.formattedQuantity)
        }
        null -> event.title
    }

@Composable
private fun spaceTimelineSubtitle(
    event: SpaceTimelineEvent,
    zoneId: ZoneId,
): String {
    val kind = event.kind
    val extras =
        if (kind is SpaceTimelineEventKind.HarvestEvent) {
            listOfNotNull(
                kind.sizeCategory?.let { stringResource(harvestSizeCategoryLabelRes(it)) },
                kind.preservationMethod?.let { stringResource(preservationMethodLabelRes(it)) },
            )
        } else {
            emptyList()
        }
    val dateText = DateFormatters.rememberMediumDate(event.timestampMillis, zoneId)
    return (extras + dateText + event.subtitle).filter { it.isNotBlank() }.joinToString(" · ")
}

@StringRes
private fun timelineFilterLabelRes(filter: SpaceTimelineFilter): Int =
    when (filter) {
        SpaceTimelineFilter.ALL -> R.string.space_timeline_filter_all
        SpaceTimelineFilter.ACTIVITIES -> R.string.space_timeline_filter_activities
        SpaceTimelineFilter.SOIL -> R.string.space_timeline_filter_soil
        SpaceTimelineFilter.HARVESTS -> R.string.space_timeline_filter_harvests
        SpaceTimelineFilter.OBSERVATIONS -> R.string.space_timeline_filter_observations
    }

@Composable
private fun PlantsSection(
    plants: List<GrowingSpacePlantItem>,
    onAddPlant: () -> Unit,
    onPlantClick: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = stringResource(R.string.growing_space_plants_section), style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = onAddPlant, modifier = Modifier.testTag("growing_space_add_plant_button")) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Spacer(modifier = Modifier.padding(2.dp))
            Text(stringResource(R.string.action_add_plant))
        }
    }
    if (plants.isEmpty()) {
        Text(
            text = stringResource(R.string.growing_space_no_plants),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            plants.forEach { item -> GrowingSpacePlantCard(item = item, onClick = { onPlantClick(item.instance.id) }) }
        }
    }
}

@Composable
private fun GrowingSpacePlantCard(
    item: GrowingSpacePlantItem,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).testTag("growing_space_plant_${item.instance.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(Spacing.m),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = item.plantName.ifBlank { stringResource(R.string.map_shape_kind_plant) },
                    style = MaterialTheme.typography.titleSmall,
                )
                if (item.cultivarName != null) {
                    Text(text = item.cultivarName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            item.instance.quantity?.let { qty ->
                StatusPill(text = stringResource(R.string.plant_instance_quantity_format, qty))
            }
        }
    }
}

@Composable
private fun DetailActions(
    space: GrowingSpace,
    onEdit: () -> Unit,
    onRequestArchive: () -> Unit,
    onRestore: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m, Alignment.Start)) {
        Button(onClick = onEdit, modifier = Modifier.testTag("growing_space_edit_button")) {
            Text(stringResource(R.string.growing_space_detail_edit_action))
        }
        if (space.status == RecordStatus.ARCHIVED) {
            OutlinedButton(onClick = onRestore) { Text(stringResource(R.string.growing_space_detail_restore_action)) }
        } else {
            OutlinedButton(onClick = onRequestArchive) { Text(stringResource(R.string.growing_space_detail_archive_action)) }
        }
    }
}

@Composable
private fun ArchiveConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.growing_space_archive_confirm_title)) },
        text = { Text(stringResource(R.string.growing_space_archive_confirm_message)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.growing_space_archive_confirm_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.growing_space_archive_confirm_cancel)) }
        },
    )
}

@Composable
private fun typeAndStatusLine(space: GrowingSpace): String =
    stringResource(
        R.string.growing_space_detail_type_and_status_format,
        stringResource(spaceTypeLabelRes(space.spaceType)),
        stringResource(statusLabelRes(space.status)),
    )

@Composable
private fun DescriptionSection(space: GrowingSpace) {
    val description = space.description
    if (description.isNullOrBlank()) return
    Text(text = stringResource(R.string.growing_space_detail_section_description), style = MaterialTheme.typography.titleMedium)
    Text(text = description, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun DimensionsSection(
    space: GrowingSpace,
    computedDimensions: com.mytuin.gardenplanner.domain.garden.SpaceDimensionsSummary?,
    unitSystem: UnitSystem,
) {
    val effectiveLength = space.lengthMetres ?: computedDimensions?.lengthMetres
    val effectiveWidth = space.widthMetres ?: computedDimensions?.widthMetres
    val effectiveArea = space.areaSquareMetres ?: computedDimensions?.areaSquareMetres
    val effectiveVolume = space.volumeCubicMetres ?: computedDimensions?.volumeCubicMetres
    val hasEffective =
        hasAnyDimension(space) ||
            listOf(effectiveLength, effectiveWidth, effectiveArea, effectiveVolume).any { it != null }
    if (!hasEffective) return
    val lengthUnit = UnitConverter.lengthUnitLabel(unitSystem)
    Text(text = stringResource(R.string.growing_space_detail_section_dimensions), style = MaterialTheme.typography.titleMedium)
    LengthDimensionText(R.string.growing_space_detail_length_unit_format, effectiveLength, unitSystem, lengthUnit)
    LengthDimensionText(R.string.growing_space_detail_width_unit_format, effectiveWidth, unitSystem, lengthUnit)
    LengthDimensionText(R.string.growing_space_detail_height_unit_format, space.heightMetres, unitSystem, lengthUnit)
    LengthDimensionText(R.string.growing_space_detail_diameter_unit_format, space.diameterMetres, unitSystem, lengthUnit)
    DerivedDimensionText(
        formatRes = R.string.growing_space_detail_area_unit_format,
        value = effectiveArea?.let { UnitConverter.areaToDisplay(it, unitSystem) },
        unitLabel = UnitConverter.areaUnitLabel(unitSystem),
        isComputed = space.areaSquareMetres == null && computedDimensions?.areaIsComputed == true,
    )
    DerivedDimensionText(
        formatRes = R.string.growing_space_detail_volume_unit_format,
        value = effectiveVolume?.let { UnitConverter.volumeToDisplay(it, unitSystem) },
        unitLabel = UnitConverter.volumeUnitLabel(unitSystem),
        isComputed = space.volumeCubicMetres == null && computedDimensions?.volumeIsComputed == true,
    )
}

@Composable
private fun LengthDimensionText(
    @StringRes formatRes: Int,
    metres: Double?,
    unitSystem: UnitSystem,
    unitLabel: String,
) {
    metres ?: return
    val formatted = formatDimension(UnitConverter.lengthToDisplay(metres, unitSystem))
    Text(stringResource(formatRes, formatted, unitLabel))
}

@Composable
private fun DerivedDimensionText(
    @StringRes formatRes: Int,
    value: Double?,
    unitLabel: String,
    isComputed: Boolean,
) {
    value ?: return
    val formatted = formatDimension(value)
    val suffix = if (isComputed) " (${stringResource(R.string.growing_space_dimension_computed_tag)})" else ""
    Text("${stringResource(formatRes, formatted, unitLabel)}$suffix")
}

@Composable
private fun GeometrySection(space: GrowingSpace) {
    Text(text = stringResource(R.string.growing_space_detail_section_geometry), style = MaterialTheme.typography.titleMedium)
    Text(text = stringResource(geometryLabelRes(space.geometry?.geometryType)), style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun NotesSection(space: GrowingSpace) {
    val notes = space.notes
    if (notes.isNullOrBlank()) return
    Text(text = stringResource(R.string.growing_space_detail_section_notes), style = MaterialTheme.typography.titleMedium)
    Text(text = notes, style = MaterialTheme.typography.bodyMedium)
}

private fun hasAnyDimension(space: GrowingSpace): Boolean =
    space.lengthMetres != null ||
        space.widthMetres != null ||
        space.heightMetres != null ||
        space.diameterMetres != null ||
        space.areaSquareMetres != null ||
        space.volumeCubicMetres != null

@StringRes
private fun geometryLabelRes(type: GeometryType?): Int =
    when (type) {
        GeometryType.POINT -> R.string.growing_space_detail_geometry_point
        GeometryType.LINE -> R.string.growing_space_detail_geometry_line
        GeometryType.POLYGON -> R.string.growing_space_detail_geometry_polygon
        null -> R.string.growing_space_detail_geometry_not_set
    }
