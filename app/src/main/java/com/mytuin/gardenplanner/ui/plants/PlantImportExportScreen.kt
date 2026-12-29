package com.mytuin.gardenplanner.ui.plants

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import com.mytuin.gardenplanner.domain.transfer.ImportConflictChoice
import com.mytuin.gardenplanner.domain.transfer.IssueSeverity
import com.mytuin.gardenplanner.domain.transfer.PlantImportCandidate
import com.mytuin.gardenplanner.domain.transfer.PlantImportFormat
import com.mytuin.gardenplanner.domain.transfer.PlantImportPreview
import com.mytuin.gardenplanner.domain.transfer.PlantImportReport
import com.mytuin.gardenplanner.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlantImportExportScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlantImportExportViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val launchers = rememberTransferLaunchers(viewModel)

    val context = LocalContext.current
    LaunchedEffect(uiState.statusMessage, uiState.errorMessage) {
        val msg = uiState.statusMessage ?: uiState.errorMessage ?: return@LaunchedEffect
        val resolved =
            when (msg) {
                is TransferMessage.Resource ->
                    when (msg.args.size) {
                        0 -> context.getString(msg.resId)
                        1 -> context.getString(msg.resId, msg.args[0])
                        else -> context.getString(msg.resId, msg.args[0], msg.args[1])
                    }
                is TransferMessage.Raw -> msg.text
            }
        try {
            snackbarHostState.showSnackbar(resolved)
        } finally {
            viewModel.clearMessages()
        }
    }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        containerColor = Color.Transparent,
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection).testTag("plant_import_export_screen"),
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                title = { Text(stringResource(R.string.plant_transfer_screen_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("plant_import_export_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back_action))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        PlantImportExportBody(
            uiState = uiState,
            viewModel = viewModel,
            launchers = launchers,
            modifier = Modifier.padding(innerPadding),
        )
    }
}

internal class TransferLaunchers(
    val onPickFile: () -> Unit,
    val onExportJson: () -> Unit,
    val onExportCsv: () -> Unit,
    val onTemplateJson: () -> Unit,
    val onTemplateCsv: () -> Unit,
    val onSaveSchemaGuide: () -> Unit,
)

@Composable
private fun rememberTransferLaunchers(viewModel: PlantImportExportViewModel): TransferLaunchers {
    val pickFile =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) viewModel.inspectUri(uri.toString())
        }
    val exportJson =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) viewModel.exportCustomPlants(uri.toString(), PlantImportFormat.JSON_PACK)
        }
    val exportCsv =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
            if (uri != null) viewModel.exportCustomPlants(uri.toString(), PlantImportFormat.CSV_SPREADSHEET)
        }
    val templateJson =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) viewModel.exportStarterTemplate(uri.toString(), PlantImportFormat.JSON_PACK)
        }
    val templateCsv =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
            if (uri != null) viewModel.exportStarterTemplate(uri.toString(), PlantImportFormat.CSV_SPREADSHEET)
        }
    val saveSchemaGuide =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
            if (uri != null) viewModel.exportSchemaGuide(uri.toString())
        }
    return TransferLaunchers(
        onPickFile = {
            pickFile.launch(
                arrayOf(
                    "application/json",
                    "text/json",
                    "text/csv",
                    "text/comma-separated-values",
                    "text/plain",
                ),
            )
        },
        onExportJson = { exportJson.launch(viewModel.suggestedExportFileName(PlantImportFormat.JSON_PACK)) },
        onExportCsv = { exportCsv.launch(viewModel.suggestedExportFileName(PlantImportFormat.CSV_SPREADSHEET)) },
        onTemplateJson = { templateJson.launch(viewModel.suggestedTemplateFileName(PlantImportFormat.JSON_PACK)) },
        onTemplateCsv = { templateCsv.launch(viewModel.suggestedTemplateFileName(PlantImportFormat.CSV_SPREADSHEET)) },
        onSaveSchemaGuide = { saveSchemaGuide.launch(PlantImportExportViewModel.SCHEMA_GUIDE_FILE_NAME) },
    )
}

@Composable
internal fun PlantImportExportBody(
    uiState: PlantImportExportUiState,
    viewModel: PlantImportExportViewModel,
    launchers: TransferLaunchers,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(Spacing.screenMargin),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        if (uiState.isBusy) {
            item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
        }
        item { ImportPlantsCard(isBusy = uiState.isBusy, onPickFile = launchers.onPickFile) }
        uiState.preview?.let { preview ->
            item {
                PlantImportPreviewCard(
                    preview = preview,
                    choices = uiState.conflictChoices,
                    isBusy = uiState.isBusy,
                    onSetChoice = viewModel::setCandidateChoice,
                    onBulkChoice = viewModel::setAllConflictChoices,
                    onConfirmImport = viewModel::confirmImport,
                    onCancel = viewModel::clearPreview,
                )
            }
        }
        uiState.lastReport?.let { report ->
            item { PlantImportReportCard(report = report) }
        }
        item {
            ExportAndTemplatesCard(
                isBusy = uiState.isBusy,
                onExportJson = launchers.onExportJson,
                onExportCsv = launchers.onExportCsv,
                onTemplateJson = launchers.onTemplateJson,
                onTemplateCsv = launchers.onTemplateCsv,
                onSaveSchemaGuide = launchers.onSaveSchemaGuide,
            )
        }
    }
}

@Composable
private fun ImportPlantsCard(
    isBusy: Boolean,
    onPickFile: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth().testTag("plant_import_card")) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Icon(Icons.Filled.UploadFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(text = stringResource(R.string.plant_transfer_import_section), style = MaterialTheme.typography.titleMedium)
            }
            Text(text = stringResource(R.string.plant_transfer_import_desc), style = MaterialTheme.typography.bodyMedium)
            Button(
                onClick = onPickFile,
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth().testTag("plant_import_choose_file_button"),
            ) {
                Text(stringResource(R.string.plant_transfer_pick_file_action))
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun PlantImportPreviewCard(
    preview: PlantImportPreview,
    choices: Map<String, ImportConflictChoice>,
    isBusy: Boolean,
    onSetChoice: (String, ImportConflictChoice) -> Unit,
    onBulkChoice: (ImportConflictChoice) -> Unit,
    onConfirmImport: () -> Unit,
    onCancel: () -> Unit,
) {
    val container = if (preview.isValid) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.errorContainer
    Card(
        modifier = Modifier.fillMaxWidth().testTag("plant_import_preview_card"),
        colors = CardDefaults.cardColors(containerColor = container),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Icon(
                    imageVector = if (preview.isValid) Icons.Filled.CheckCircle else Icons.Filled.Error,
                    contentDescription = null,
                    tint = if (preview.isValid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
                Text(
                    text = preview.packMetadata.packName ?: stringResource(R.string.plant_transfer_preview_default_title),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            if (preview.issues.isNotEmpty()) {
                ImportDiagnosticsList(preview)
            }
            if (preview.isValid) {
                val hasConflicts = preview.candidates.any { it.existingPlant != null }
                if (hasConflicts) {
                    BulkConflictActionsRow(onBulkChoice = onBulkChoice)
                }
                preview.candidates.forEach { candidate ->
                    HorizontalDivider()
                    CandidateDiffRow(
                        candidate = candidate,
                        selectedChoice = choices[candidate.key] ?: candidate.defaultChoice,
                        onSelectChoice = { onSetChoice(candidate.key, it) },
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onCancel, modifier = Modifier.testTag("plant_import_cancel_button")) {
                    Text(stringResource(R.string.form_action_cancel))
                }
                if (preview.isValid && preview.candidates.isNotEmpty()) {
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = onConfirmImport,
                        enabled = !isBusy,
                        modifier = Modifier.testTag("plant_import_confirm_button"),
                    ) {
                        Text(stringResource(R.string.plant_transfer_apply_action))
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportDiagnosticsList(preview: PlantImportPreview) {
    var showPaths by rememberSaveable(preview) { mutableStateOf(false) }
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
        val line = if (showPaths) "• [${issue.path}] ${issue.message}" else "• ${issue.message}"
        Text(text = line, style = MaterialTheme.typography.bodySmall, color = color)
    }
    TextButton(onClick = { showPaths = !showPaths }) {
        Text(stringResource(if (showPaths) R.string.backup_hide_technical_details else R.string.backup_show_technical_details))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BulkConflictActionsRow(onBulkChoice: (ImportConflictChoice) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        TextButton(onClick = { onBulkChoice(ImportConflictChoice.SKIP) }) {
            Text(stringResource(R.string.plant_transfer_skip_all_action))
        }
        TextButton(onClick = { onBulkChoice(ImportConflictChoice.MERGE) }) {
            Text(stringResource(R.string.plant_transfer_merge_all_action))
        }
        TextButton(onClick = { onBulkChoice(ImportConflictChoice.CREATE_COPY) }) {
            Text(stringResource(R.string.plant_transfer_copy_all_action))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CandidateDiffRow(
    candidate: PlantImportCandidate,
    selectedChoice: ImportConflictChoice,
    onSelectChoice: (ImportConflictChoice) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = candidate.entry.plant.canonicalName,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = Spacing.s),
            )
            Surface(
                color =
                    if (candidate.existingPlant == null) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                shape = MaterialTheme.shapes.extraSmall,
            ) {
                Text(
                    text =
                        stringResource(
                            if (candidate.existingPlant == null) {
                                R.string.plant_transfer_status_new
                            } else {
                                R.string.plant_transfer_status_conflict
                            },
                        ),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
        candidate.diffSummary.forEach { line ->
            Text(text = "• $line", style = MaterialTheme.typography.bodySmall)
        }
        if (candidate.existingPlant != null) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                ConflictChoiceChip(
                    selected = selectedChoice == ImportConflictChoice.SKIP,
                    label = stringResource(R.string.plant_transfer_conflict_skip),
                    onClick = { onSelectChoice(ImportConflictChoice.SKIP) },
                )
                ConflictChoiceChip(
                    selected = selectedChoice == ImportConflictChoice.MERGE,
                    label = stringResource(R.string.plant_transfer_conflict_merge),
                    onClick = { onSelectChoice(ImportConflictChoice.MERGE) },
                )
                ConflictChoiceChip(
                    selected = selectedChoice == ImportConflictChoice.CREATE_COPY,
                    label = stringResource(R.string.plant_transfer_conflict_copy),
                    onClick = { onSelectChoice(ImportConflictChoice.CREATE_COPY) },
                )
            }
        }
    }
}

@Composable
private fun ConflictChoiceChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label) })
}

@Composable
private fun PlantImportReportCard(report: PlantImportReport) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("plant_import_report_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(text = stringResource(R.string.backup_import_complete_header), style = MaterialTheme.typography.titleMedium)
            Text(
                text =
                    stringResource(
                        R.string.plant_transfer_report_counts_format,
                        report.importedPlants,
                        report.mergedPlants,
                        report.copiedPlants,
                        report.skippedPlants,
                        report.importedCultivars,
                    ),
                style = MaterialTheme.typography.bodySmall,
            )
            report.warnings.forEach { warn ->
                Text(text = "! $warn", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun ExportAndTemplatesCard(
    isBusy: Boolean,
    onExportJson: () -> Unit,
    onExportCsv: () -> Unit,
    onTemplateJson: () -> Unit,
    onTemplateCsv: () -> Unit,
    onSaveSchemaGuide: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth().testTag("plant_export_card")) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Icon(Icons.Filled.Download, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(text = stringResource(R.string.plant_transfer_export_section), style = MaterialTheme.typography.titleMedium)
            }
            Button(
                onClick = onExportJson,
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth().testTag("plant_export_json_button"),
            ) {
                Text(stringResource(R.string.plant_transfer_export_custom_json))
            }
            OutlinedButton(
                onClick = onExportCsv,
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth().testTag("plant_export_csv_button"),
            ) {
                Text(stringResource(R.string.plant_transfer_export_custom_csv))
            }
            HorizontalDivider()
            Text(
                text = stringResource(R.string.plant_transfer_templates_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = onTemplateJson,
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth().testTag("plant_template_json_button"),
            ) {
                Text(stringResource(R.string.plant_transfer_template_json))
            }
            OutlinedButton(
                onClick = onTemplateCsv,
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth().testTag("plant_template_csv_button"),
            ) {
                Text(stringResource(R.string.plant_transfer_template_csv))
            }
            TextButton(
                onClick = onSaveSchemaGuide,
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth().testTag("plant_schema_guide_button"),
            ) {
                Text(stringResource(R.string.plant_transfer_schema_guide))
            }
        }
    }
}
