package com.mytuin.gardenplanner.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.transfer.BackupSection
import com.mytuin.gardenplanner.domain.transfer.ConflictPolicy
import com.mytuin.gardenplanner.domain.transfer.ImportPreviewSummary
import com.mytuin.gardenplanner.domain.transfer.ImportResultReport
import com.mytuin.gardenplanner.domain.transfer.IssueSeverity
import com.mytuin.gardenplanner.domain.transfer.MissingPlantAction
import com.mytuin.gardenplanner.domain.transfer.MissingPlantReference
import com.mytuin.gardenplanner.domain.transfer.MissingPlantResolution
import com.mytuin.gardenplanner.ui.theme.PaperCardDefaults
import com.mytuin.gardenplanner.ui.theme.Spacing
import com.mytuin.gardenplanner.ui.theme.TouchTarget

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportExportScreen(
    onNavigateBack: () -> Unit,
    onNavigateToPlantImportExport: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: ImportExportViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val createDocumentLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) viewModel.exportToUri(uri.toString())
        }
    val openDocumentLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) viewModel.inspectUri(uri.toString())
        }

    ObserveBackupMessages(
        statusMessage = uiState.statusMessage,
        errorMessage = uiState.errorMessage,
        snackbarHostState = snackbarHostState,
        onClearStatus = viewModel::clearStatusMessage,
        onClearError = viewModel::clearErrorMessage,
    )

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        containerColor = Color.Transparent,
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection).testTag("import_export_screen"),
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                title = { Text(stringResource(R.string.import_export_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("import_export_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back_action))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        ImportExportContent(
            uiState = uiState,
            onToggleSection = viewModel::toggleSection,
            onSelectComplete = viewModel::selectComplete,
            onRequestExport = { createDocumentLauncher.launch(viewModel.suggestedFileName()) },
            onRequestImportPick = {
                openDocumentLauncher.launch(arrayOf("application/json", "text/json", "text/plain"))
            },
            onSetPolicy = viewModel::setConflictPolicy,
            onSetMissingResolution = viewModel::setMissingPlantResolution,
            onConfirmImport = viewModel::confirmImport,
            onCancelPreview = viewModel::clearPreview,
            onOpenPlantTransfer = onNavigateToPlantImportExport,
            modifier = Modifier.padding(innerPadding),
        )
    }
}

@Suppress("SpreadOperator")
@Composable
private fun ObserveBackupMessages(
    statusMessage: BackupMessage?,
    errorMessage: BackupMessage?,
    snackbarHostState: SnackbarHostState,
    onClearStatus: () -> Unit,
    onClearError: () -> Unit,
) {
    val context = LocalContext.current
    LaunchedEffect(statusMessage, errorMessage) {
        val showingStatus = statusMessage != null
        val msg = statusMessage ?: errorMessage ?: return@LaunchedEffect
        val text =
            when (msg) {
                is BackupMessage.Resource -> context.getString(msg.resId, *msg.args.toTypedArray())
                is BackupMessage.Raw -> msg.text
            }
        try {
            snackbarHostState.showSnackbar(text)
        } finally {
            if (showingStatus) onClearStatus() else onClearError()
        }
    }
}

@Suppress("LongParameterList")
@Composable
fun ImportExportContent(
    uiState: ImportExportUiState,
    onToggleSection: (BackupSection) -> Unit,
    onSelectComplete: () -> Unit,
    onRequestExport: () -> Unit,
    onRequestImportPick: () -> Unit,
    onSetPolicy: (ConflictPolicy) -> Unit,
    onSetMissingResolution: (String, MissingPlantResolution) -> Unit = { _, _ -> },
    onConfirmImport: () -> Unit,
    onCancelPreview: () -> Unit,
    onOpenPlantTransfer: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (uiState.isLoading) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(Spacing.screenMargin),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        if (uiState.isBusy) {
            item(key = "backup_busy_indicator") {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().testTag("import_export_busy_indicator"),
                )
            }
        }
        item {
            ExportBackupCard(
                uiState = uiState,
                onToggleSection = onToggleSection,
                onSelectComplete = onSelectComplete,
                onRequestExport = onRequestExport,
            )
        }
        item {
            ImportBackupCard(
                isBusy = uiState.isBusy,
                onRequestImportPick = onRequestImportPick,
            )
        }
        uiState.preview?.let { preview ->
            item {
                ImportPreviewCard(
                    preview = preview,
                    conflictPolicy = uiState.conflictPolicy,
                    missingPlantResolutions = uiState.missingPlantResolutions,
                    catalogPlants = uiState.catalogPlants,
                    isBusy = uiState.isBusy,
                    onSetPolicy = onSetPolicy,
                    onSetMissingResolution = onSetMissingResolution,
                    onConfirmImport = onConfirmImport,
                    onCancel = onCancelPreview,
                )
            }
        }
        uiState.lastResult?.let { report ->
            item { ImportResultCard(report = report) }
        }
        item {
            PlantLibraryTransferLinkCard(onOpenPlantTransfer = onOpenPlantTransfer)
        }
    }
}

@Composable
private fun PlantLibraryTransferLinkCard(onOpenPlantTransfer: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("open_plant_transfer_card"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Icon(Icons.Filled.Eco, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(text = stringResource(R.string.settings_open_plant_transfer_action), style = MaterialTheme.typography.titleMedium)
            }
            Text(text = stringResource(R.string.plant_transfer_import_desc), style = MaterialTheme.typography.bodySmall)
            OutlinedButton(
                onClick = onOpenPlantTransfer,
                modifier = Modifier.fillMaxWidth().testTag("open_plant_transfer_button"),
            ) {
                Text(stringResource(R.string.settings_open_plant_transfer_action))
            }
        }
    }
}

@Composable
private fun ExportBackupCard(
    uiState: ImportExportUiState,
    onToggleSection: (BackupSection) -> Unit,
    onSelectComplete: () -> Unit,
    onRequestExport: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("export_backup_card"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Icon(Icons.Filled.Download, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(text = stringResource(R.string.backup_export_header), style = MaterialTheme.typography.titleMedium)
            }
            if (uiState.garden == null) {
                Text(text = stringResource(R.string.backup_no_garden_hint), style = MaterialTheme.typography.bodyMedium)
            } else {
                Text(
                    text = stringResource(R.string.backup_export_garden_format, uiState.garden.name),
                    style = MaterialTheme.typography.bodyMedium,
                )
                BackupSection.entries.forEach { section ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { onToggleSection(section) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = section in uiState.selectedSections,
                            onCheckedChange = { onToggleSection(section) },
                            modifier = Modifier.testTag("export_section_${section.name.lowercase()}"),
                        )
                        Text(text = stringResource(backupSectionLabelRes(section)), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (!uiState.isCompleteBackup) {
                    SelectiveExportWarningCard(onSelectComplete = onSelectComplete)
                }
                Button(
                    onClick = onRequestExport,
                    enabled = !uiState.isBusy && uiState.selectedSections.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().testTag("export_backup_button"),
                ) {
                    Text(
                        text =
                            if (uiState.isCompleteBackup) {
                                stringResource(R.string.backup_export_complete_action)
                            } else {
                                stringResource(R.string.backup_export_selective_action)
                            },
                    )
                }
                if (uiState.garden.latitude != null || uiState.garden.longitude != null) {
                    Text(
                        text = stringResource(R.string.backup_coordinates_privacy_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("backup_coordinates_privacy_note"),
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectiveExportWarningCard(onSelectComplete: () -> Unit) {
    Card(
        colors = PaperCardDefaults.sandstoneWashColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
        modifier = Modifier.fillMaxWidth().testTag("export_selective_warning"),
    ) {
        Row(
            modifier = Modifier.padding(Spacing.s),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.backup_selective_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            TextButton(onClick = onSelectComplete) {
                Text(stringResource(R.string.backup_select_all_action))
            }
        }
    }
}

@Composable
private fun ImportBackupCard(
    isBusy: Boolean,
    onRequestImportPick: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("import_backup_card"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Icon(Icons.Filled.UploadFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(text = stringResource(R.string.backup_import_header), style = MaterialTheme.typography.titleMedium)
            }
            Text(text = stringResource(R.string.backup_import_description), style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(
                onClick = onRequestImportPick,
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth().testTag("import_choose_file_button"),
            ) {
                Text(stringResource(R.string.backup_import_choose_file))
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun ImportPreviewCard(
    preview: ImportPreviewSummary,
    conflictPolicy: ConflictPolicy,
    missingPlantResolutions: Map<String, MissingPlantResolution>,
    catalogPlants: List<Plant>,
    isBusy: Boolean,
    onSetPolicy: (ConflictPolicy) -> Unit,
    onSetMissingResolution: (String, MissingPlantResolution) -> Unit,
    onConfirmImport: () -> Unit,
    onCancel: () -> Unit,
) {
    val containerColor =
        if (preview.isValid) MaterialTheme.colorScheme.surfaceContainerLowest else MaterialTheme.colorScheme.errorContainer
    Card(
        modifier = Modifier.fillMaxWidth().testTag("import_preview_card"),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            ImportPreviewHeader(isValid = preview.isValid, gardenName = preview.gardenName)
            ImportPreviewDetails(preview = preview)
            if (preview.isValid && preview.missingPlantReferences.isNotEmpty()) {
                MissingPlantReferencesSection(
                    refs = preview.missingPlantReferences,
                    resolutions = missingPlantResolutions,
                    catalogPlants = catalogPlants,
                    onSetResolution = onSetMissingResolution,
                )
            }
            if (preview.isValid) {
                ImportPolicySection(conflictPolicy = conflictPolicy, onSetPolicy = onSetPolicy)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onCancel, modifier = Modifier.testTag("import_cancel_button")) {
                    Text(stringResource(R.string.form_action_cancel))
                }
                if (preview.isValid) {
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = onConfirmImport,
                        enabled = !isBusy,
                        modifier = Modifier.testTag("import_confirm_button"),
                    ) {
                        Text(stringResource(R.string.backup_import_confirm_action))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MissingPlantReferencesSection(
    refs: List<MissingPlantReference>,
    resolutions: Map<String, MissingPlantResolution>,
    catalogPlants: List<Plant>,
    onSetResolution: (String, MissingPlantResolution) -> Unit,
) {
    HorizontalDivider()
    Text(
        text = stringResource(R.string.plant_transfer_missing_plants_title, refs.size),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.tertiary,
    )
    refs.forEach { ref ->
        val current = resolutions[ref.plantId] ?: MissingPlantResolution(MissingPlantAction.CREATE_PLACEHOLDER)
        var showPlantPicker by rememberSaveable(ref.plantId) { mutableStateOf(false) }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            val label = ref.sampleName?.takeIf { it.isNotBlank() } ?: stringResource(R.string.backup_missing_plant_unnamed_format, ref.plantId)
            Text(
                text = stringResource(R.string.backup_missing_plant_count_format, label, ref.instanceCount),
                style = MaterialTheme.typography.bodySmall,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                FilterChip(
                    selected = current.action == MissingPlantAction.CREATE_PLACEHOLDER,
                    onClick = { onSetResolution(ref.plantId, MissingPlantResolution(MissingPlantAction.CREATE_PLACEHOLDER)) },
                    label = { Text(stringResource(R.string.plant_transfer_missing_placeholder)) },
                )
                val mappedName = catalogPlants.firstOrNull { it.id == current.targetPlantId }?.canonicalName
                FilterChip(
                    selected = current.action == MissingPlantAction.MAP_TO_EXISTING,
                    onClick = { showPlantPicker = true },
                    label = { Text(mappedName ?: stringResource(R.string.plant_transfer_missing_map_prefix)) },
                )
                FilterChip(
                    selected = current.action == MissingPlantAction.SKIP,
                    onClick = { onSetResolution(ref.plantId, MissingPlantResolution(MissingPlantAction.SKIP)) },
                    label = { Text(stringResource(R.string.plant_transfer_missing_skip)) },
                )
            }
        }
        if (showPlantPicker) {
            SearchableCatalogPlantPickerDialog(
                catalogPlants = catalogPlants,
                selectedPlantId = current.targetPlantId,
                onDismiss = { showPlantPicker = false },
                onSelectPlant = { plant ->
                    showPlantPicker = false
                    onSetResolution(
                        ref.plantId,
                        MissingPlantResolution(MissingPlantAction.MAP_TO_EXISTING, plant.id),
                    )
                },
            )
        }
    }
}

@Composable
private fun SearchableCatalogPlantPickerDialog(
    catalogPlants: List<Plant>,
    selectedPlantId: String?,
    onDismiss: () -> Unit,
    onSelectPlant: (Plant) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val filtered =
        remember(catalogPlants, query) {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) {
                catalogPlants
            } else {
                catalogPlants.filter { plant ->
                    plant.canonicalName.contains(trimmed, ignoreCase = true) ||
                        plant.scientificName?.contains(trimmed, ignoreCase = true) == true
                }
            }
        }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.plant_picker_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.plant_picker_search_hint)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("import_plant_picker_search_input"),
                )
                if (filtered.isEmpty()) {
                    Text(
                        text = stringResource(R.string.plant_picker_empty_results),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    CatalogPlantPickerList(
                        plants = filtered,
                        selectedPlantId = selectedPlantId,
                        onSelectPlant = onSelectPlant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.form_action_cancel)) }
        },
    )
}

@Composable
private fun CatalogPlantPickerList(
    plants: List<Plant>,
    selectedPlantId: String?,
    onSelectPlant: (Plant) -> Unit,
) {
    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
        items(plants, key = { it.id }) { plant ->
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = TouchTarget.minimum)
                        .clickable { onSelectPlant(plant) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(
                    selected = plant.id == selectedPlantId,
                    onClick = { onSelectPlant(plant) },
                )
                Text(
                    text = plant.canonicalName,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ImportPreviewHeader(
    isValid: Boolean,
    gardenName: String?,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Icon(
            imageVector = if (isValid) Icons.Filled.CheckCircle else Icons.Filled.Error,
            contentDescription = null,
            tint = if (isValid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        )
        Text(text = gardenName ?: stringResource(R.string.backup_preview_invalid_title), style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun ImportPreviewDetails(preview: ImportPreviewSummary) {
    if (preview.isValid && !preview.isCompleteBackup) {
        Text(
            text = stringResource(R.string.backup_preview_partial_warning),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.tertiary,
        )
    }
    preview.entityCounts.filter { it.value > 0 }.forEach { (label, count) ->
        Text(
            text = stringResource(R.string.common_bullet_label_value_format, label, count.toString()),
            style = MaterialTheme.typography.bodySmall,
        )
    }
    if (preview.collisions.isNotEmpty()) {
        Text(text = stringResource(R.string.backup_collisions_header), style = MaterialTheme.typography.labelLarge)
        preview.collisions.forEach { hit ->
            Text(
                text = stringResource(R.string.common_bullet_item_format, hit),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
    if (preview.issues.isNotEmpty()) {
        var showTechnicalDetails by rememberSaveable(preview) { mutableStateOf(false) }
        Text(text = stringResource(R.string.backup_issues_summary_format, preview.issues.size), style = MaterialTheme.typography.labelLarge)
        preview.issues.forEach { issue ->
            val color =
                if (issue.severity ==
                    IssueSeverity.ERROR
                ) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            val line =
                if (showTechnicalDetails) {
                    stringResource(R.string.backup_issue_technical_format, issue.path, issue.message)
                } else {
                    stringResource(R.string.common_bullet_item_format, issue.message)
                }
            Text(text = line, style = MaterialTheme.typography.bodySmall, color = color)
        }
        TextButton(
            onClick = { showTechnicalDetails = !showTechnicalDetails },
            modifier = Modifier.testTag("backup_technical_details_button"),
        ) {
            Text(
                stringResource(
                    if (showTechnicalDetails) R.string.backup_hide_technical_details else R.string.backup_show_technical_details,
                ),
            )
        }
    }
}

@Composable
private fun ImportPolicySection(
    conflictPolicy: ConflictPolicy,
    onSetPolicy: (ConflictPolicy) -> Unit,
) {
    Text(text = stringResource(R.string.backup_conflict_policy_header), style = MaterialTheme.typography.labelLarge)
    ConflictPolicyRow(
        selected = conflictPolicy == ConflictPolicy.SKIP_EXISTING,
        label = stringResource(R.string.backup_policy_skip_existing),
        tag = "policy_skip_existing",
        onSelect = { onSetPolicy(ConflictPolicy.SKIP_EXISTING) },
    )
    ConflictPolicyRow(
        selected = conflictPolicy == ConflictPolicy.IMPORT_AS_NEW_COPY,
        label = stringResource(R.string.backup_policy_new_copy),
        tag = "policy_new_copy",
        onSelect = { onSetPolicy(ConflictPolicy.IMPORT_AS_NEW_COPY) },
    )
}

@Composable
private fun ConflictPolicyRow(
    selected: Boolean,
    label: String,
    tag: String,
    onSelect: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onSelect).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ImportResultCard(report: ImportResultReport) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("import_result_card"),
        colors = PaperCardDefaults.sandstoneWashColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(text = stringResource(R.string.backup_import_complete_header), style = MaterialTheme.typography.titleMedium)
            report.importedCounts.filter { it.value > 0 }.forEach { (k, v) ->
                Text(
                    text = stringResource(R.string.backup_import_added_format, k, v),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            report.skippedCounts.filter { it.value > 0 }.forEach { (k, v) ->
                Text(text = stringResource(R.string.backup_import_skipped_format, k, v), style = MaterialTheme.typography.bodySmall)
            }
            report.warnings.forEach { w ->
                Text(
                    text = stringResource(R.string.backup_import_warning_format, w),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }
    }
}

private fun backupSectionLabelRes(section: BackupSection): Int =
    when (section) {
        BackupSection.SPATIAL_LAYOUT -> R.string.backup_section_spatial_layout
        BackupSection.PLANTS -> R.string.backup_section_plants
        BackupSection.RECORDS_AND_SOIL -> R.string.backup_section_records_and_soil
        BackupSection.PLANS_AND_DECISIONS -> R.string.backup_section_plans_and_decisions
        BackupSection.PREFERENCES -> R.string.backup_section_preferences
    }
