package com.mytuin.gardenplanner.ui.soil

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Yard
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.recommendations.AssessedValue
import com.mytuin.gardenplanner.domain.recommendations.SpaceConditionSummary
import com.mytuin.gardenplanner.domain.recommendations.ValueProvenance
import com.mytuin.gardenplanner.ui.activity.EditLogDialog
import com.mytuin.gardenplanner.ui.activity.EditableLogRecord
import com.mytuin.gardenplanner.ui.components.EmptyState
import com.mytuin.gardenplanner.ui.components.ErrorState
import com.mytuin.gardenplanner.ui.components.labels.confidenceLabelRes
import com.mytuin.gardenplanner.ui.components.labels.evidenceSourceTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.measurementPropertyLabelRes
import com.mytuin.gardenplanner.ui.components.labels.observationTypeLabelRes
import com.mytuin.gardenplanner.ui.sources.SourceCitationBadge
import com.mytuin.gardenplanner.ui.theme.PaperCardDefaults
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.launch

private val SOIL_BOTTOM_CLEARANCE = 88.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoilOverviewScreen(
    onNavigateBack: () -> Unit,
    onOpenRecordSoil: (spaceId: String?, tab: SoilEntryTab) -> Unit,
    onNavigateToSpaceDetail: (spaceId: String) -> Unit,
    modifier: Modifier = Modifier,
    onSourceClick: (sourceId: String) -> Unit = {},
    viewModel: SoilOverviewViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var editingRecordKey by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    val editingRecord =
        remember(editingRecordKey, uiState) {
            val key = editingRecordKey ?: return@remember null
            val ready = uiState as? SoilOverviewUiState.Ready ?: return@remember null
            ready.entries
                .asSequence()
                .mapNotNull { it.editableRecord }
                .firstOrNull { it.savedKey == key }
        }
    val editedFeedback = stringResource(R.string.edit_log_saved_feedback)

    editingRecord?.let { record ->
        EditLogDialog(
            record = record,
            onDismiss = { editingRecordKey = null },
            onSaved = { coroutineScope.launch { snackbarHostState.showSnackbar(editedFeedback) } },
        )
    }

    val currentSpaceId = (uiState as? SoilOverviewUiState.Ready)?.selectedSpaceId

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        containerColor = Color.Transparent,
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection).testTag("soil_overview_screen"),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { SoilOverviewTopBar(scrollBehavior = scrollBehavior, onNavigateBack = onNavigateBack) },
        floatingActionButton = {
            if (uiState is SoilOverviewUiState.Ready) {
                FloatingActionButton(
                    onClick = { onOpenRecordSoil(currentSpaceId, SoilEntryTab.OBSERVATION) },
                    modifier = Modifier.testTag("soil_overview_add_fab"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.growing_space_record_soil_action))
                }
            }
        },
    ) { innerPadding ->
        SoilOverviewContent(
            uiState = uiState,
            onSelectSpace = viewModel::selectSpaceFilter,
            onSelectEntryFilter = viewModel::selectEntryFilter,
            onOpenRecordSoil = onOpenRecordSoil,
            onDismissTestingPrompt = viewModel::dismissTestingPrompt,
            onRestoreTestingPrompt = viewModel::restoreTestingPrompt,
            onNavigateToSpaceDetail = onNavigateToSpaceDetail,
            onEditLogRecord = { editingRecordKey = it.savedKey },
            onSourceClick = onSourceClick,
            onRetry = viewModel::retry,
            modifier = Modifier.padding(innerPadding),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SoilOverviewTopBar(
    scrollBehavior: androidx.compose.material3.TopAppBarScrollBehavior,
    onNavigateBack: () -> Unit,
) {
    TopAppBar(
        scrollBehavior = scrollBehavior,
        colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        title = { Text(stringResource(R.string.soil_overview_title)) },
        navigationIcon = {
            IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("soil_overview_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back_action))
            }
        },
    )
}

@Suppress("LongParameterList")
@Composable
internal fun SoilOverviewContent(
    uiState: SoilOverviewUiState,
    onSelectSpace: (String?) -> Unit,
    onSelectEntryFilter: (SoilOverviewEntryFilter) -> Unit,
    onOpenRecordSoil: (spaceId: String?, tab: SoilEntryTab) -> Unit,
    onDismissTestingPrompt: () -> Unit,
    onRestoreTestingPrompt: () -> Unit,
    onNavigateToSpaceDetail: (spaceId: String) -> Unit,
    onEditLogRecord: (EditableLogRecord) -> Unit,
    modifier: Modifier = Modifier,
    onSourceClick: (sourceId: String) -> Unit = {},
    onRetry: (() -> Unit)? = null,
) {
    when (uiState) {
        SoilOverviewUiState.Loading ->
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        SoilOverviewUiState.NoGarden ->
            EmptyState(
                title = stringResource(R.string.soil_overview_no_garden_title),
                description = stringResource(R.string.soil_overview_no_garden_desc),
                icon = Icons.Filled.Yard,
                modifier = modifier.fillMaxSize(),
            )
        SoilOverviewUiState.Error ->
            ErrorState(
                message = stringResource(R.string.soil_overview_error),
                onRetry = onRetry,
                modifier = modifier,
            )
        is SoilOverviewUiState.Ready ->
            SoilOverviewReadyBody(
                state = uiState,
                onSelectSpace = onSelectSpace,
                onSelectEntryFilter = onSelectEntryFilter,
                onOpenRecordSoil = onOpenRecordSoil,
                onDismissTestingPrompt = onDismissTestingPrompt,
                onRestoreTestingPrompt = onRestoreTestingPrompt,
                onNavigateToSpaceDetail = onNavigateToSpaceDetail,
                onEditLogRecord = onEditLogRecord,
                onSourceClick = onSourceClick,
                modifier = modifier,
            )
    }
}

@Suppress("LongParameterList")
@Composable
private fun SoilOverviewReadyBody(
    state: SoilOverviewUiState.Ready,
    onSelectSpace: (String?) -> Unit,
    onSelectEntryFilter: (SoilOverviewEntryFilter) -> Unit,
    onOpenRecordSoil: (spaceId: String?, tab: SoilEntryTab) -> Unit,
    onDismissTestingPrompt: () -> Unit,
    onRestoreTestingPrompt: () -> Unit,
    onNavigateToSpaceDetail: (spaceId: String) -> Unit,
    onEditLogRecord: (EditableLogRecord) -> Unit,
    onSourceClick: (sourceId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val zoneId = remember(state.garden) { state.garden.resolvedZoneId() }
    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("soil_overview_list"),
        contentPadding = PaddingValues(Spacing.screenMargin, Spacing.m, Spacing.screenMargin, SOIL_BOTTOM_CLEARANCE),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        item { SoilQuickActionsRow(selectedSpaceId = state.selectedSpaceId, onOpenRecordSoil = onOpenRecordSoil) }
        if (state.showTestingPrompt) {
            item {
                SoilTestingPromptCard(
                    onAddTestResult = { onOpenRecordSoil(state.selectedSpaceId, SoilEntryTab.MEASUREMENT) },
                    onDismiss = onDismissTestingPrompt,
                )
            }
        } else if (state.testingPromptDismissed) {
            item { SoilDismissedPromptRow(onRestoreTestingPrompt = onRestoreTestingPrompt) }
        }
        if (state.spaces.isNotEmpty()) {
            item { SoilSpaceFilterRow(state = state, onSelectSpace = onSelectSpace) }
        }
        item { Text(stringResource(R.string.soil_overview_profiles_header), style = MaterialTheme.typography.titleMedium) }
        if (state.spaceProfiles.isEmpty()) {
            item { SoilMutedHintText(R.string.soil_overview_no_spaces_hint) }
        } else {
            items(state.spaceProfiles, key = { "profile_${it.space.id}" }) { profile ->
                SoilSpaceProfileCard(
                    profile = profile,
                    onAddMeasurement = { onOpenRecordSoil(profile.space.id, SoilEntryTab.MEASUREMENT) },
                    onAddObservation = { onOpenRecordSoil(profile.space.id, SoilEntryTab.OBSERVATION) },
                    onInspectSpace = { onNavigateToSpaceDetail(profile.space.id) },
                )
            }
        }
        if (state.gardenWideSoilRecordCount > 0) {
            item {
                Text(
                    text = stringResource(R.string.soil_overview_garden_wide_count_format, state.gardenWideSoilRecordCount),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("soil_garden_wide_count"),
                )
            }
        }
        item { SoilEntriesHeaderRow(selectedFilter = state.entryFilter, onSelectEntryFilter = onSelectEntryFilter) }
        if (state.entries.isEmpty()) {
            item { SoilMutedHintText(R.string.soil_overview_entries_empty, Modifier.testTag("soil_overview_entries_empty")) }
        } else {
            items(state.entries, key = { it.id }) { entry ->
                SoilLogEntryCard(
                    entry = entry,
                    zoneId = zoneId,
                    onEdit = { entry.editableRecord?.let(onEditLogRecord) },
                    onSourceClick = onSourceClick,
                )
            }
        }
    }
}

@Composable
private fun SoilDismissedPromptRow(onRestoreTestingPrompt: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.soil_testing_optional_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onRestoreTestingPrompt, modifier = Modifier.testTag("soil_restore_prompt_button")) {
            Text(stringResource(R.string.soil_testing_show_guide_action))
        }
    }
}

@Composable
private fun SoilMutedHintText(
    @androidx.annotation.StringRes textRes: Int,
    modifier: Modifier = Modifier,
) {
    Text(
        text = stringResource(textRes),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SoilQuickActionsRow(
    selectedSpaceId: String?,
    onOpenRecordSoil: (spaceId: String?, tab: SoilEntryTab) -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Button(
            onClick = { onOpenRecordSoil(selectedSpaceId, SoilEntryTab.OBSERVATION) },
            modifier = Modifier.testTag("soil_overview_add_observation_button"),
        ) {
            Icon(Icons.Filled.Layers, contentDescription = null, modifier = Modifier.size(Spacing.l))
            Spacer(Modifier.size(Spacing.xs))
            Text(stringResource(R.string.soil_overview_add_observation_action))
        }
        OutlinedButton(
            onClick = { onOpenRecordSoil(selectedSpaceId, SoilEntryTab.MEASUREMENT) },
            modifier = Modifier.testTag("soil_overview_add_measurement_button"),
        ) {
            Icon(Icons.Filled.Science, contentDescription = null, modifier = Modifier.size(Spacing.l))
            Spacer(Modifier.size(Spacing.xs))
            Text(stringResource(R.string.soil_overview_add_measurement_action))
        }
    }
}

@Composable
private fun SoilTestingPromptCard(
    onAddTestResult: () -> Unit,
    onDismiss: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("soil_testing_prompt_card"),
        colors = PaperCardDefaults.sandstoneWashColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Text(
                text = stringResource(R.string.soil_testing_prompt_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                text = stringResource(R.string.soil_testing_prompt_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Button(onClick = onAddTestResult, modifier = Modifier.testTag("soil_testing_add_result_button")) {
                    Text(stringResource(R.string.soil_testing_add_result_action))
                }
                TextButton(onClick = onDismiss, modifier = Modifier.testTag("soil_testing_continue_without_button")) {
                    Text(stringResource(R.string.soil_testing_continue_without_action))
                }
            }
        }
    }
}

@Composable
private fun SoilSpaceFilterRow(
    state: SoilOverviewUiState.Ready,
    onSelectSpace: (String?) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        FilterChip(
            selected = state.selectedSpaceId == null,
            onClick = { onSelectSpace(null) },
            label = { Text(stringResource(R.string.soil_overview_all_spaces)) },
            modifier = Modifier.testTag("soil_filter_all_spaces"),
        )
        state.spaces.forEach { space ->
            FilterChip(
                selected = state.selectedSpaceId == space.id,
                onClick = { onSelectSpace(space.id) },
                label = { Text(space.name) },
                modifier = Modifier.testTag("soil_filter_space_${space.id}"),
            )
        }
    }
}

@Composable
private fun SoilSpaceProfileCard(
    profile: SoilSpaceProfileItem,
    onAddMeasurement: () -> Unit,
    onAddObservation: () -> Unit,
    onInspectSpace: () -> Unit,
) {
    var expanded by rememberSaveable(profile.space.id) { mutableStateOf(false) }
    val summary = profile.summary
    Card(
        modifier = Modifier.fillMaxWidth().testTag("soil_profile_card_${profile.space.id}"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = profile.space.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text =
                            stringResource(
                                R.string.soil_profile_counts_format,
                                profile.measurementCount,
                                profile.observationCount,
                            ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = { expanded = !expanded }, modifier = Modifier.testTag("soil_profile_why_${profile.space.id}")) {
                    Text(stringResource(if (expanded) R.string.soil_why_hide_action else R.string.soil_why_action))
                }
            }
            OrderedSoilTraits(summary = summary)
            if (summary.hasConflict && !summary.conflictNote.isNullOrBlank()) {
                SoilProfileConflictWarning(conflictNote = summary.conflictNote)
            }
            if (expanded) SoilProfileEvidenceDetails(summary = summary)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                TextButton(onClick = onAddObservation) { Text(stringResource(R.string.soil_overview_add_observation_short)) }
                TextButton(onClick = onAddMeasurement) { Text(stringResource(R.string.soil_overview_add_measurement_short)) }
                TextButton(onClick = onInspectSpace) { Text(stringResource(R.string.plant_detail_inspect_space_action)) }
            }
        }
    }
}

@Composable
private fun SoilProfileConflictWarning(conflictNote: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
        Text(text = conflictNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun OrderedSoilTraits(summary: SpaceConditionSummary) {
    val traits =
        listOf(
            stringResource(R.string.soil_ph_label) to summary.ph,
            stringResource(R.string.soil_moisture_label) to summary.moisturePercent,
            stringResource(R.string.soil_drainage_label) to summary.drainage,
            stringResource(R.string.soil_texture_label) to summary.soilTexture,
            stringResource(R.string.soil_fertility_label) to summary.soilFertility,
            stringResource(R.string.soil_light_label) to summary.lightCondition,
        ).sortedBy { (_, assessed) ->
            when (assessed.provenance) {
                ValueProvenance.MEASURED -> 0
                ValueProvenance.ESTIMATED -> 1
                ValueProvenance.UNKNOWN -> 2
            }
        }
    traits.forEach { (label, assessed) ->
        TraitRow(label = label, assessed = assessed)
    }
}

@Composable
private fun <T> TraitRow(
    label: String,
    assessed: AssessedValue<T>,
) {
    val valueText =
        when (assessed.provenance) {
            ValueProvenance.MEASURED -> assessed.summary ?: stringResource(R.string.provenance_measured)
            ValueProvenance.ESTIMATED -> assessed.summary ?: stringResource(R.string.provenance_estimated)
            ValueProvenance.UNKNOWN -> stringResource(R.string.vocab_common_unknown)
        }
    val provenanceLabel =
        when (assessed.provenance) {
            ValueProvenance.MEASURED -> stringResource(R.string.provenance_measured)
            ValueProvenance.ESTIMATED -> stringResource(R.string.provenance_estimated)
            ValueProvenance.UNKNOWN -> stringResource(R.string.provenance_unknown)
        }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = Spacing.s)) {
            Text(text = label, style = MaterialTheme.typography.labelMedium)
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Surface(
            shape = MaterialTheme.shapes.small,
            color =
                when (assessed.provenance) {
                    ValueProvenance.MEASURED -> MaterialTheme.colorScheme.primaryContainer
                    ValueProvenance.ESTIMATED -> MaterialTheme.colorScheme.secondaryContainer
                    ValueProvenance.UNKNOWN -> MaterialTheme.colorScheme.surface
                },
        ) {
            Text(
                text = provenanceLabel,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = Spacing.s, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun SoilProfileEvidenceDetails(summary: SpaceConditionSummary) {
    HorizontalDivider(modifier = Modifier.padding(vertical = Spacing.xs))
    Text(
        text = stringResource(R.string.soil_evidence_header),
        style = MaterialTheme.typography.labelLarge,
    )
    val assessedList =
        listOf(
            stringResource(R.string.soil_ph_label) to summary.ph,
            stringResource(R.string.soil_moisture_label) to summary.moisturePercent,
            stringResource(R.string.soil_drainage_label) to summary.drainage,
            stringResource(R.string.soil_texture_label) to summary.soilTexture,
            stringResource(R.string.soil_fertility_label) to summary.soilFertility,
            stringResource(R.string.soil_light_label) to summary.lightCondition,
        )
    val hasEstimated = assessedList.any { it.second.provenance == ValueProvenance.ESTIMATED }
    if (hasEstimated) {
        Text(
            text = stringResource(R.string.soil_estimate_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    val lines =
        assessedList.flatMap { (traitLabel, assessed) ->
            val conf = stringResource(confidenceLabelRes(assessed.confidence))
            assessed.sourceEvidence.map { ref ->
                val src = stringResource(evidenceSourceTypeLabelRes(ref.sourceType))
                stringResource(R.string.soil_evidence_line_format, traitLabel, conf, src, ref.summary)
            }
        }
    if (lines.isEmpty()) {
        Text(
            text = stringResource(R.string.soil_no_evidence_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        lines.forEach { line ->
            Text(
                text = stringResource(R.string.common_bullet_item_format, line),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SoilEntriesHeaderRow(
    selectedFilter: SoilOverviewEntryFilter,
    onSelectEntryFilter: (SoilOverviewEntryFilter) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            text = stringResource(R.string.soil_overview_entries_header),
            style = MaterialTheme.typography.titleMedium,
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            SoilOverviewEntryFilter.entries.forEach { filter ->
                val labelRes =
                    when (filter) {
                        SoilOverviewEntryFilter.ALL -> R.string.space_timeline_filter_all
                        SoilOverviewEntryFilter.MEASUREMENTS -> R.string.soil_overview_filter_measurements
                        SoilOverviewEntryFilter.OBSERVATIONS -> R.string.soil_overview_filter_observations
                    }
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { onSelectEntryFilter(filter) },
                    label = { Text(stringResource(labelRes)) },
                    modifier = Modifier.testTag("soil_entry_filter_${filter.name.lowercase()}"),
                )
            }
        }
    }
}

@Composable
private fun SoilLogEntryCard(
    entry: SoilOverviewLogEntry,
    zoneId: ZoneId,
    onEdit: () -> Unit,
    onSourceClick: (String) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("soil_log_entry_${entry.id}"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(Spacing.m),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SoilEntryTitle(entry = entry)
                Text(
                    text = entry.spaceName ?: stringResource(R.string.soil_target_whole_garden),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                SoilEntryDetails(entry = entry, zoneId = zoneId, onSourceClick = onSourceClick)
            }
            if (entry.editableRecord != null) {
                IconButton(onClick = onEdit, modifier = Modifier.testTag("soil_entry_edit_${entry.id}")) {
                    Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.edit_log_action))
                }
            }
        }
    }
}

@Composable
private fun SoilEntryTitle(entry: SoilOverviewLogEntry) {
    when (entry) {
        is SoilOverviewLogEntry.MeasurementItem ->
            Text(
                text =
                    stringResource(
                        R.string.common_label_value_format,
                        stringResource(measurementPropertyLabelRes(entry.measurement.property)),
                        entry.formattedValue,
                    ),
                style = MaterialTheme.typography.titleSmall,
            )
        is SoilOverviewLogEntry.ObservationItem ->
            Text(
                text = stringResource(observationTypeLabelRes(entry.observation.observationType)),
                style = MaterialTheme.typography.titleSmall,
            )
        is SoilOverviewLogEntry.SoilContainerItem ->
            Text(
                text = entry.soilRecord.name ?: stringResource(R.string.soil_overview_container_default),
                style = MaterialTheme.typography.titleSmall,
            )
    }
}

@Composable
private fun SoilEntryDetails(
    entry: SoilOverviewLogEntry,
    zoneId: ZoneId = ZoneOffset.UTC,
    onSourceClick: (String) -> Unit = {},
) {
    val dateText =
        com.mytuin.gardenplanner.ui.components.DateFormatters
            .rememberMediumDate(entry.timestampMillis, zoneId)
    val subLine =
        when (entry) {
            is SoilOverviewLogEntry.MeasurementItem -> {
                val conf = stringResource(confidenceLabelRes(entry.measurement.confidence))
                stringResource(R.string.common_dot_pair_format, dateText, conf)
            }
            is SoilOverviewLogEntry.ObservationItem -> {
                val conf = stringResource(confidenceLabelRes(entry.observation.confidence))
                stringResource(R.string.common_dot_pair_format, dateText, conf)
            }
            is SoilOverviewLogEntry.SoilContainerItem -> dateText
        }
    Text(text = subLine, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (entry is SoilOverviewLogEntry.MeasurementItem &&
        entry.measurement.sourceId != null &&
        entry.sourceTitle != null
    ) {
        Spacer(Modifier.size(Spacing.xs))
        SourceCitationBadge(
            sourceTitle = entry.sourceTitle,
            sourceStatus = entry.sourceStatus,
            onClick = { onSourceClick(entry.measurement.sourceId) },
            testTag = "soil_entry_source_${entry.id}",
        )
    }
    val notes =
        when (entry) {
            is SoilOverviewLogEntry.MeasurementItem -> entry.measurement.notes
            is SoilOverviewLogEntry.ObservationItem -> entry.observation.notes
            is SoilOverviewLogEntry.SoilContainerItem -> entry.soilRecord.notes
        }
    if (!notes.isNullOrBlank()) {
        Text(text = notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
