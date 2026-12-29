package com.mytuin.gardenplanner.ui.experiment

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.ui.components.EmptyState
import com.mytuin.gardenplanner.ui.components.StatusPill
import com.mytuin.gardenplanner.ui.components.labels.experimentStatusLabelRes
import com.mytuin.gardenplanner.ui.theme.PaperCardDefaults
import com.mytuin.gardenplanner.ui.theme.Spacing

private val FAB_BOTTOM_CLEARANCE = 88.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExperimentsScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    initialExperimentId: String? = null,
    viewModel: ExperimentsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var handledInitialId by rememberSaveable(initialExperimentId) { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val selectedExperiment = uiState.experiments.firstOrNull { it.id == uiState.selectedExperimentId }

    LaunchedEffect(initialExperimentId, handledInitialId) {
        if (!handledInitialId && !initialExperimentId.isNullOrBlank()) {
            handledInitialId = true
            viewModel.selectExperiment(initialExperimentId)
        }
    }

    val resolvedError = uiState.errorMessageRes?.let { stringResource(it) } ?: uiState.errorMessage
    LaunchedEffect(resolvedError, showCreateDialog, selectedExperiment) {
        val msg = resolvedError
        if (msg != null && !showCreateDialog && selectedExperiment == null) {
            try {
                snackbarHostState.showSnackbar(msg)
            } finally {
                viewModel.clearError()
            }
        }
    }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        containerColor = Color.Transparent,
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection).testTag("experiments_screen"),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = { ExperimentsTopBar(onNavigateBack = onNavigateBack, scrollBehavior = scrollBehavior) },
        floatingActionButton = {
            if (uiState.gardenId != null) {
                FloatingActionButton(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.testTag("experiments_add_fab"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.experiments_new_action))
                }
            }
        },
    ) { innerPadding ->
        ExperimentsContent(
            uiState = uiState,
            onCreateClick = { showCreateDialog = true },
            onSelectExperiment = { id -> viewModel.selectExperiment(id) },
            onUpdateStatus = viewModel::updateStatus,
            modifier = Modifier.padding(innerPadding),
        )
    }

    ExperimentsDialogsOverlay(
        uiState = uiState,
        selectedExperiment = selectedExperiment,
        showCreateDialog = showCreateDialog,
        onDismissCreate = {
            viewModel.clearError()
            showCreateDialog = false
        },
        onSaveNew = { name, question, hypothesis, notes, startNow ->
            viewModel.create(
                name = name,
                question = question,
                hypothesis = hypothesis,
                notes = notes,
                startImmediately = startNow,
                onSuccess = { showCreateDialog = false },
            )
        },
        viewModel = viewModel,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExperimentsTopBar(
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
        title = { Text(stringResource(R.string.experiments_screen_title)) },
        navigationIcon = {
            IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("experiments_back_button")) {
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
private fun ExperimentsDialogsOverlay(
    uiState: ExperimentsUiState,
    selectedExperiment: Experiment?,
    showCreateDialog: Boolean,
    onDismissCreate: () -> Unit,
    onSaveNew: (name: String, question: String, hypothesis: String?, notes: String?, startNow: Boolean) -> Unit,
    viewModel: ExperimentsViewModel,
) {
    val resolvedError = uiState.errorMessageRes?.let { stringResource(it) } ?: uiState.errorMessage
    if (showCreateDialog) {
        CreateExperimentDialog(
            isSaving = uiState.isSaving,
            errorMessage = resolvedError,
            onDismiss = onDismissCreate,
            onSave = onSaveNew,
        )
    }

    selectedExperiment?.let { exp ->
        ExperimentDetailDialog(
            experiment = exp,
            links = uiState.selectedLinks,
            candidates = uiState.linkCandidates,
            isSaving = uiState.isSaving,
            errorMessage = resolvedError,
            onDismiss = { viewModel.selectExperiment(null) },
            onSaveFindings = { setupNotes, observedResult, conclusion ->
                viewModel.saveFindings(
                    experimentId = exp.id,
                    setupNotes = setupNotes,
                    observedResult = observedResult,
                    conclusion = conclusion,
                    onSuccess = { viewModel.selectExperiment(null) },
                )
            },
            onAddLink = { candidate -> viewModel.addLink(exp.id, candidate) },
            onRemoveLink = { type, linkedId, onRemoved -> viewModel.removeLink(exp.id, type, linkedId, onRemoved) },
            onRestoreLink = viewModel::restoreLink,
        )
    }
}

@Composable
private fun ExperimentsContent(
    uiState: ExperimentsUiState,
    onCreateClick: () -> Unit,
    onSelectExperiment: (String) -> Unit,
    onUpdateStatus: (experimentId: String, ExperimentStatus) -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        uiState.isLoading ->
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        uiState.gardenId == null ->
            EmptyState(
                title = stringResource(R.string.experiments_empty_title),
                description = stringResource(R.string.preferences_no_garden_description),
                icon = Icons.Filled.Science,
                modifier = modifier.fillMaxSize(),
            )
        uiState.experiments.isEmpty() ->
            EmptyState(
                title = stringResource(R.string.experiments_empty_title),
                description = stringResource(R.string.experiments_empty_description),
                icon = Icons.Filled.Science,
                actionLabel = stringResource(R.string.experiments_new_action),
                onAction = onCreateClick,
                modifier = modifier.fillMaxSize(),
            )
        else ->
            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding =
                    PaddingValues(
                        start = Spacing.screenMargin,
                        end = Spacing.screenMargin,
                        top = Spacing.screenMargin,
                        bottom = FAB_BOTTOM_CLEARANCE,
                    ),
                verticalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                items(uiState.experiments, key = { it.id }) { experiment ->
                    ExperimentCard(
                        experiment = experiment,
                        onClick = { onSelectExperiment(experiment.id) },
                        onUpdateStatus = { status -> onUpdateStatus(experiment.id, status) },
                    )
                }
            }
    }
}

@Composable
private fun ExperimentCard(
    experiment: Experiment,
    onClick: () -> Unit,
    onUpdateStatus: (ExperimentStatus) -> Unit,
) {
    val parsedNotes = remember(experiment.notes) { ExperimentNotesFormat.parse(experiment.notes) }
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().testTag("experiment_card_${experiment.id}"),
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
                Text(text = experiment.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                StatusPill(
                    text = stringResource(experimentStatusLabelRes(experiment.status)),
                )
            }
            Text(text = experiment.question, style = MaterialTheme.typography.bodyMedium)
            experiment.hypothesis?.let { hyp ->
                Text(
                    text = stringResource(R.string.common_label_value_format, stringResource(R.string.experiments_detail_hypothesis), hyp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            parsedNotes.observedResult.takeIf { it.isNotEmpty() }?.let { obs ->
                Text(
                    text = stringResource(R.string.common_label_value_format, stringResource(R.string.experiments_detail_observed_result), obs),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            parsedNotes.conclusion.takeIf { it.isNotEmpty() }?.let { conc ->
                Text(
                    text = stringResource(R.string.common_label_value_format, stringResource(R.string.experiments_detail_conclusion), conc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = stringResource(R.string.experiments_tap_for_details),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ExperimentStatusActions(status = experiment.status, onUpdateStatus = onUpdateStatus)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExperimentStatusActions(
    status: ExperimentStatus,
    onUpdateStatus: (ExperimentStatus) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        when (status) {
            ExperimentStatus.DRAFT, ExperimentStatus.PLANNED -> {
                AssistChip(
                    onClick = { onUpdateStatus(ExperimentStatus.ACTIVE) },
                    label = { Text(stringResource(R.string.experiments_start_action)) },
                )
                AssistChip(
                    onClick = { onUpdateStatus(ExperimentStatus.CANCELLED) },
                    label = { Text(stringResource(R.string.experiments_cancel_action)) },
                )
            }
            ExperimentStatus.ACTIVE -> {
                AssistChip(
                    onClick = { onUpdateStatus(ExperimentStatus.COMPLETED) },
                    label = { Text(stringResource(R.string.experiments_complete_action)) },
                )
                AssistChip(
                    onClick = { onUpdateStatus(ExperimentStatus.ABANDONED) },
                    label = { Text(stringResource(R.string.experiments_abandon_action)) },
                )
            }
            ExperimentStatus.COMPLETED, ExperimentStatus.CANCELLED, ExperimentStatus.ABANDONED -> {
                AssistChip(
                    onClick = { onUpdateStatus(ExperimentStatus.ACTIVE) },
                    label = { Text(stringResource(R.string.experiments_reopen_action)) },
                )
            }
        }
    }
}

@Composable
private fun CreateExperimentDialog(
    isSaving: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (name: String, question: String, hypothesis: String?, notes: String?, startNow: Boolean) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var question by rememberSaveable { mutableStateOf("") }
    var hypothesis by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var startNow by rememberSaveable { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.experiments_dialog_title)) },
        text = {
            CreateExperimentForm(
                name = name,
                onNameChange = { name = it },
                question = question,
                onQuestionChange = { question = it },
                hypothesis = hypothesis,
                onHypothesisChange = { hypothesis = it },
                notes = notes,
                onNotesChange = { notes = it },
                startNow = startNow,
                onStartNowChange = { startNow = it },
                errorMessage = errorMessage,
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name, question, hypothesis.ifBlank { null }, notes.ifBlank { null }, startNow) },
                enabled = !isSaving,
                modifier = Modifier.testTag("experiment_save_button"),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(Spacing.m))
                } else {
                    Text(stringResource(R.string.form_action_save))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.form_action_cancel)) }
        },
    )
}

@Suppress("LongParameterList")
@Composable
private fun CreateExperimentForm(
    name: String,
    onNameChange: (String) -> Unit,
    question: String,
    onQuestionChange: (String) -> Unit,
    hypothesis: String,
    onHypothesisChange: (String) -> Unit,
    notes: String,
    onNotesChange: (String) -> Unit,
    startNow: Boolean,
    onStartNowChange: (Boolean) -> Unit,
    errorMessage: String?,
) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            label = { Text(stringResource(R.string.experiments_name_label)) },
            placeholder = { Text(stringResource(R.string.experiments_name_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("experiment_name_input"),
        )
        OutlinedTextField(
            value = question,
            onValueChange = onQuestionChange,
            label = { Text(stringResource(R.string.experiments_question_label)) },
            placeholder = { Text(stringResource(R.string.experiments_question_hint)) },
            minLines = 2,
            modifier = Modifier.fillMaxWidth().testTag("experiment_question_input"),
        )
        OutlinedTextField(
            value = hypothesis,
            onValueChange = onHypothesisChange,
            label = { Text(stringResource(R.string.experiments_hypothesis_label)) },
            minLines = 2,
            modifier = Modifier.fillMaxWidth().testTag("experiment_hypothesis_input"),
        )
        OutlinedTextField(
            value = notes,
            onValueChange = onNotesChange,
            label = { Text(stringResource(R.string.experiments_notes_label)) },
            minLines = 2,
            modifier = Modifier.fillMaxWidth().testTag("experiment_notes_input"),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = startNow, onCheckedChange = onStartNowChange)
            Text(stringResource(R.string.experiments_start_now), style = MaterialTheme.typography.bodyMedium)
        }
        errorMessage?.let { err ->
            Text(text = err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}
