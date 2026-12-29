package com.mytuin.gardenplanner.ui.plants

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantAlias
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.PlantNote
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.plant.ResolvedCultivarTraits
import com.mytuin.gardenplanner.domain.rules.SeasonResolver
import com.mytuin.gardenplanner.domain.vocabulary.PlantNoteKind
import com.mytuin.gardenplanner.domain.vocabulary.Toxicity
import com.mytuin.gardenplanner.ui.components.ErrorState
import com.mytuin.gardenplanner.ui.components.PlantIcon
import com.mytuin.gardenplanner.ui.components.PlantIconResolver
import com.mytuin.gardenplanner.ui.components.labels.dataOriginLabelRes
import com.mytuin.gardenplanner.ui.components.labels.droughtToleranceLabelRes
import com.mytuin.gardenplanner.ui.components.labels.fertilityRequirementLabelRes
import com.mytuin.gardenplanner.ui.components.labels.frostSensitivityLabelRes
import com.mytuin.gardenplanner.ui.components.labels.geographicScopeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.growingSpaceTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.growthHabitLabelRes
import com.mytuin.gardenplanner.ui.components.labels.growthRateLabelRes
import com.mytuin.gardenplanner.ui.components.labels.heatToleranceLabelRes
import com.mytuin.gardenplanner.ui.components.labels.hemisphereLabelRes
import com.mytuin.gardenplanner.ui.components.labels.lightRequirementLabelRes
import com.mytuin.gardenplanner.ui.components.labels.maintenanceDemandLabelRes
import com.mytuin.gardenplanner.ui.components.labels.maturityLabelRes
import com.mytuin.gardenplanner.ui.components.labels.monthShortLabelRes
import com.mytuin.gardenplanner.ui.components.labels.numericFactKindLabelRes
import com.mytuin.gardenplanner.ui.components.labels.plantInstanceLifecycleLabelRes
import com.mytuin.gardenplanner.ui.components.labels.plantLifecycleLabelRes
import com.mytuin.gardenplanner.ui.components.labels.plantNoteKindLabelRes
import com.mytuin.gardenplanner.ui.components.labels.plantRelationshipTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.pollinationRequirementLabelRes
import com.mytuin.gardenplanner.ui.components.labels.preservationMethodLabelRes
import com.mytuin.gardenplanner.ui.components.labels.problemCategoryLabelRes
import com.mytuin.gardenplanner.ui.components.labels.problemSeverityLabelRes
import com.mytuin.gardenplanner.ui.components.labels.propagationMethodLabelRes
import com.mytuin.gardenplanner.ui.components.labels.salinityToleranceLabelRes
import com.mytuin.gardenplanner.ui.components.labels.seasonLabelRes
import com.mytuin.gardenplanner.ui.components.labels.shadeToleranceLabelRes
import com.mytuin.gardenplanner.ui.components.labels.soilDrainageLabelRes
import com.mytuin.gardenplanner.ui.components.labels.soilTextureLabelRes
import com.mytuin.gardenplanner.ui.components.labels.sourceRelationshipLabelRes
import com.mytuin.gardenplanner.ui.components.labels.sourceTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.supportRequirementLabelRes
import com.mytuin.gardenplanner.ui.components.labels.temperatureClassLabelRes
import com.mytuin.gardenplanner.ui.components.labels.temporalFactKindLabelRes
import com.mytuin.gardenplanner.ui.components.labels.toxicPartLabelRes
import com.mytuin.gardenplanner.ui.components.labels.toxicityLabelRes
import com.mytuin.gardenplanner.ui.components.labels.waterRequirementLabelRes
import com.mytuin.gardenplanner.ui.components.labels.waterloggingToleranceLabelRes
import com.mytuin.gardenplanner.ui.planner.RecommendationDetailSheet
import com.mytuin.gardenplanner.ui.planner.SuitabilityStatusBadge
import com.mytuin.gardenplanner.ui.sources.SourceStatusPill
import com.mytuin.gardenplanner.ui.theme.Spacing

private const val HERO_SUBTITLE_ALPHA = 0.8f

@OptIn(ExperimentalMaterial3Api::class)
@Suppress("LongParameterList", "LongMethod")
@Composable
fun PlantDetailScreen(
    onNavigateBack: () -> Unit,
    onAddPlant: (plantId: String, cultivarId: String?) -> Unit,
    onInstanceClick: (instanceId: String) -> Unit,
    modifier: Modifier = Modifier,
    onPlantInSpace: (plantId: String, spaceId: String) -> Unit = { plantId, _ -> onAddPlant(plantId, null) },
    onPlantCultivarInSpace: (plantId: String, spaceId: String, cultivarId: String?) -> Unit = { pid, sid, cid ->
        if (cid == null) onPlantInSpace(pid, sid) else onAddPlant(pid, cid)
    },
    onOpenPlannerForSpace: (spaceId: String) -> Unit = {},
    onOpenSoilDialog: (spaceId: String) -> Unit = {},
    onEditPlantClick: (plantId: String) -> Unit = {},
    onRelatedPlantClick: (plantId: String) -> Unit = {},
    onSourceClick: (sourceId: String) -> Unit = {},
    onOpenSourcesLibrary: () -> Unit = {},
    viewModel: PlantDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedCultivarId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingCultivarId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDeleteCultivarId by rememberSaveable { mutableStateOf<String?>(null) }
    var showCultivarEditor by rememberSaveable { mutableStateOf(false) }
    var showDeletePlantDialog by rememberSaveable { mutableStateOf(false) }
    var inspectedSpaceId by rememberSaveable { mutableStateOf<String?>(null) }
    var initialHandled by rememberSaveable(uiState.initialCultivarId) { mutableStateOf(false) }
    val pendingDeleteCultivar = pendingDeleteCultivarId?.let { id -> uiState.cultivarDetails.firstOrNull { it.cultivar.id == id } }
    val snackbarHostState = remember { SnackbarHostState() }
    val deleteErrorText = uiState.deleteErrorRes?.let { stringResource(it) } ?: uiState.deleteError

    LaunchedEffect(deleteErrorText) {
        if (deleteErrorText != null) {
            try {
                snackbarHostState.showSnackbar(deleteErrorText)
            } finally {
                viewModel.clearDeleteError()
            }
        }
    }

    LaunchedEffect(uiState.initialCultivarId, uiState.cultivarDetails) {
        val targetId = uiState.initialCultivarId
        if (!initialHandled && targetId != null && uiState.cultivarDetails.any { it.cultivar.id == targetId }) {
            selectedCultivarId = targetId
            initialHandled = true
        }
    }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        containerColor = Color.Transparent,
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            PlantDetailTopBar(
                plant = uiState.plant,
                isDeleting = uiState.isDeleting,
                onNavigateBack = onNavigateBack,
                onEditPlantClick = onEditPlantClick,
                onDeletePlantClick = { showDeletePlantDialog = true },
                scrollBehavior = scrollBehavior,
            )
        },
        bottomBar = { uiState.plant?.let { PlantDetailBottomBar(onAddClick = { onAddPlant(it.id, null) }) } },
    ) { innerPadding ->
        PlantDetailScaffoldBody(
            uiState = uiState,
            onCultivarClick = { selectedCultivarId = it.cultivar.id },
            onAddCultivarClick = {
                viewModel.clearCultivarSaveError()
                editingCultivarId = null
                showCultivarEditor = true
            },
            onInstanceClick = onInstanceClick,
            onPlantInSpace = onPlantInSpace,
            onInspectSpace = { spaceId -> inspectedSpaceId = spaceId },
            onRelatedPlantClick = onRelatedPlantClick,
            onSourceClick = onSourceClick,
            onOpenSourcesLibrary = onOpenSourcesLibrary,
            onRetry = viewModel::retry,
            modifier = Modifier.padding(innerPadding),
        )
    }

    PlantDetailDialogs(
        uiState = uiState,
        selectedCultivarId = selectedCultivarId,
        editingCultivarId = editingCultivarId,
        pendingDeleteCultivar = pendingDeleteCultivar,
        showCultivarEditor = showCultivarEditor,
        showDeletePlantDialog = showDeletePlantDialog,
        inspectedSpaceId = inspectedSpaceId,
        onDismissSheet = { selectedCultivarId = null },
        onEditCultivar = { id ->
            viewModel.clearCultivarSaveError()
            editingCultivarId = id
            selectedCultivarId = null
            showCultivarEditor = true
        },
        onRequestDeleteCultivar = { resolved ->
            selectedCultivarId = null
            showCultivarEditor = false
            pendingDeleteCultivarId = resolved.cultivar.id
        },
        onConfirmDeleteCultivar = { resolved ->
            pendingDeleteCultivarId = null
            viewModel.deleteCultivar(resolved.cultivar.id)
        },
        onDismissDeleteCultivar = { pendingDeleteCultivarId = null },
        onConfirmDeletePlant = {
            showDeletePlantDialog = false
            viewModel.deletePlant(onDeleted = onNavigateBack)
        },
        onDismissDeletePlant = { showDeletePlantDialog = false },
        onAddCultivar = { plantId, cultivarId ->
            selectedCultivarId = null
            onAddPlant(plantId, cultivarId)
        },
        onSaveCultivar = { draft ->
            viewModel.saveCultivar(draft) { saved ->
                showCultivarEditor = false
                selectedCultivarId = saved.id
            }
        },
        onDismissEditor = { showCultivarEditor = false },
        onDismissSpaceSheet = { inspectedSpaceId = null },
        onPlantCultivarInSpace = onPlantCultivarInSpace,
        onOpenPlannerForSpace = onOpenPlannerForSpace,
        onOpenSoilDialog = onOpenSoilDialog,
        onSelectSpaceCultivar = viewModel::selectCultivarForSpace,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Suppress("LongParameterList")
@Composable
private fun PlantDetailTopBar(
    plant: Plant?,
    isDeleting: Boolean,
    onNavigateBack: () -> Unit,
    onEditPlantClick: (String) -> Unit,
    onDeletePlantClick: () -> Unit,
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
                text = plant?.canonicalName ?: stringResource(R.string.plant_detail_title),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        navigationIcon = {
            IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("plant_detail_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back_action))
            }
        },
        actions = {
            if (plant != null) {
                IconButton(
                    onClick = onDeletePlantClick,
                    enabled = !isDeleting,
                    modifier = Modifier.testTag("plant_detail_delete_button"),
                ) {
                    Icon(
                        Icons.Filled.DeleteOutline,
                        contentDescription = stringResource(R.string.plant_delete_action),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
                TextButton(
                    onClick = { onEditPlantClick(plant.id) },
                    enabled = !isDeleting,
                    modifier = Modifier.testTag("plant_detail_edit_button"),
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.padding(end = Spacing.xs))
                    Text(stringResource(R.string.plant_detail_edit_action))
                }
            }
        },
    )
}

@Suppress("LongParameterList")
@Composable
private fun PlantDetailScaffoldBody(
    uiState: PlantDetailUiState,
    onCultivarClick: (ResolvedCultivarTraits) -> Unit,
    onAddCultivarClick: () -> Unit,
    onInstanceClick: (String) -> Unit,
    onPlantInSpace: (plantId: String, spaceId: String) -> Unit,
    onInspectSpace: (spaceId: String) -> Unit,
    onRelatedPlantClick: (plantId: String) -> Unit,
    onSourceClick: (sourceId: String) -> Unit,
    onOpenSourcesLibrary: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val loadedPlant = uiState.plant
    when {
        uiState.isLoading ->
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        uiState.loadError || loadedPlant == null ->
            ErrorState(
                message = stringResource(R.string.error_default_message),
                onRetry = onRetry,
                modifier = modifier,
            )
        else ->
            PlantDetailContent(
                plant = loadedPlant,
                uiState = uiState,
                onCultivarClick = onCultivarClick,
                onAddCultivarClick = onAddCultivarClick,
                onInstanceClick = onInstanceClick,
                onPlantInSpace = { spaceId -> onPlantInSpace(loadedPlant.id, spaceId) },
                onInspectSpace = onInspectSpace,
                onRelatedPlantClick = onRelatedPlantClick,
                onSourceClick = onSourceClick,
                onOpenSourcesLibrary = onOpenSourcesLibrary,
                modifier = modifier,
            )
    }
}

@Suppress("LongParameterList")
@Composable
private fun PlantDetailDialogs(
    uiState: PlantDetailUiState,
    selectedCultivarId: String?,
    editingCultivarId: String?,
    pendingDeleteCultivar: ResolvedCultivarTraits?,
    showCultivarEditor: Boolean,
    showDeletePlantDialog: Boolean,
    inspectedSpaceId: String?,
    onDismissSheet: () -> Unit,
    onEditCultivar: (String) -> Unit,
    onRequestDeleteCultivar: (ResolvedCultivarTraits) -> Unit,
    onConfirmDeleteCultivar: (ResolvedCultivarTraits) -> Unit,
    onDismissDeleteCultivar: () -> Unit,
    onConfirmDeletePlant: () -> Unit,
    onDismissDeletePlant: () -> Unit,
    onAddCultivar: (plantId: String, cultivarId: String) -> Unit,
    onSaveCultivar: (com.mytuin.gardenplanner.domain.usecases.plant.CultivarDraft) -> Unit,
    onDismissEditor: () -> Unit,
    onDismissSpaceSheet: () -> Unit,
    onPlantCultivarInSpace: (plantId: String, spaceId: String, cultivarId: String?) -> Unit,
    onOpenPlannerForSpace: (spaceId: String) -> Unit,
    onOpenSoilDialog: (spaceId: String) -> Unit,
    onSelectSpaceCultivar: (spaceId: String, cultivarId: String) -> Unit,
) {
    val currentPlant = uiState.plant ?: return
    val activeResolved = selectedCultivarId?.let { id -> uiState.cultivarDetails.firstOrNull { it.cultivar.id == id } }
    if (activeResolved != null) {
        CultivarDetailSheet(
            resolved = activeResolved,
            unitSystem = uiState.unitSystem,
            onDismiss = onDismissSheet,
            onEditCultivar = { onEditCultivar(activeResolved.cultivar.id) },
            onAddCultivar = { onAddCultivar(currentPlant.id, activeResolved.cultivar.id) },
            onDeleteCultivar = { onRequestDeleteCultivar(activeResolved) },
        )
    }
    if (showCultivarEditor) {
        val editingResolved = editingCultivarId?.let { id -> uiState.cultivarDetails.firstOrNull { it.cultivar.id == id } }
        CultivarEditorDialog(
            plantId = currentPlant.id,
            initial = editingResolved,
            initialOverride = editingCultivarId?.let { uiState.cultivarOverridesById[it] },
            isSaving = uiState.isSavingCultivar,
            errorMessage = uiState.cultivarSaveErrorRes?.let { stringResource(it) } ?: uiState.cultivarSaveError,
            onSave = onSaveCultivar,
            onDismiss = onDismissEditor,
            onDelete = editingResolved?.let { target -> { onRequestDeleteCultivar(target) } },
            unitSystem = uiState.unitSystem,
            parentPlant = currentPlant,
        )
    }
    PlantDetailDeleteDialogs(
        plantName = currentPlant.canonicalName,
        activeInstanceCount = uiState.userInstances.size,
        pendingDeleteCultivar = pendingDeleteCultivar,
        showDeletePlantDialog = showDeletePlantDialog,
        onConfirmDeleteCultivar = onConfirmDeleteCultivar,
        onDismissDeleteCultivar = onDismissDeleteCultivar,
        onConfirmDeletePlant = onConfirmDeletePlant,
        onDismissDeletePlant = onDismissDeletePlant,
    )
    PlantDetailSpaceSheet(
        plantId = currentPlant.id,
        spaceSuitabilities = uiState.spaceSuitabilities,
        inspectedSpaceId = inspectedSpaceId,
        onDismissSpaceSheet = onDismissSpaceSheet,
        onPlantCultivarInSpace = onPlantCultivarInSpace,
        onOpenPlannerForSpace = onOpenPlannerForSpace,
        onOpenSoilDialog = onOpenSoilDialog,
        onSelectSpaceCultivar = onSelectSpaceCultivar,
    )
}

@Suppress("LongParameterList")
@Composable
private fun PlantDetailDeleteDialogs(
    plantName: String,
    activeInstanceCount: Int,
    pendingDeleteCultivar: ResolvedCultivarTraits?,
    showDeletePlantDialog: Boolean,
    onConfirmDeleteCultivar: (ResolvedCultivarTraits) -> Unit,
    onDismissDeleteCultivar: () -> Unit,
    onConfirmDeletePlant: () -> Unit,
    onDismissDeletePlant: () -> Unit,
) {
    if (pendingDeleteCultivar != null) {
        DeleteCultivarConfirmationDialog(
            cultivarName = pendingDeleteCultivar.cultivar.name,
            onConfirm = { onConfirmDeleteCultivar(pendingDeleteCultivar) },
            onDismiss = onDismissDeleteCultivar,
        )
    }
    if (showDeletePlantDialog) {
        DeletePlantConfirmationDialog(
            plantName = plantName,
            activeInstanceCount = activeInstanceCount,
            onConfirm = onConfirmDeletePlant,
            onDismiss = onDismissDeletePlant,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun PlantDetailSpaceSheet(
    plantId: String,
    spaceSuitabilities: List<SpaceSuitabilityUi>,
    inspectedSpaceId: String?,
    onDismissSpaceSheet: () -> Unit,
    onPlantCultivarInSpace: (plantId: String, spaceId: String, cultivarId: String?) -> Unit,
    onOpenPlannerForSpace: (spaceId: String) -> Unit,
    onOpenSoilDialog: (spaceId: String) -> Unit,
    onSelectSpaceCultivar: (spaceId: String, cultivarId: String) -> Unit,
) {
    val inspectedSpot = inspectedSpaceId?.let { id -> spaceSuitabilities.firstOrNull { it.spaceId == id } } ?: return
    val evaluation = inspectedSpot.evaluation ?: return
    RecommendationDetailSheet(
        evaluation = evaluation,
        onDismiss = onDismissSpaceSheet,
        onPlanCrop = { _ ->
            onDismissSpaceSheet()
            onOpenPlannerForSpace(inspectedSpot.spaceId)
        },
        onPlantNow = { cultivar ->
            onDismissSpaceSheet()
            onPlantCultivarInSpace(plantId, inspectedSpot.spaceId, cultivar?.id)
        },
        onRequestOverride = { cultivar ->
            onDismissSpaceSheet()
            onPlantCultivarInSpace(plantId, inspectedSpot.spaceId, cultivar?.id)
        },
        onRecordSoilConditions = {
            onDismissSpaceSheet()
            onOpenSoilDialog(inspectedSpot.spaceId)
        },
        onSelectCultivar = { cultivar -> onSelectSpaceCultivar(inspectedSpot.spaceId, cultivar.id) },
    )
}

@Composable
private fun PlantDetailBottomBar(onAddClick: () -> Unit) {
    Surface(tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.padding(Spacing.m)) {
            Button(
                onClick = onAddClick,
                modifier = Modifier.fillMaxWidth().testTag("plant_detail_add_button"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.padding(end = Spacing.xs))
                Text(stringResource(R.string.plant_detail_add_action))
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
internal fun PlantDetailContent(
    plant: Plant,
    uiState: PlantDetailUiState,
    onCultivarClick: (ResolvedCultivarTraits) -> Unit,
    onAddCultivarClick: () -> Unit,
    onInstanceClick: (instanceId: String) -> Unit,
    onPlantInSpace: (spaceId: String) -> Unit,
    onInspectSpace: (spaceId: String) -> Unit,
    onRelatedPlantClick: (plantId: String) -> Unit,
    onSourceClick: (sourceId: String) -> Unit = {},
    onOpenSourcesLibrary: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenMargin, vertical = Spacing.m),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        PlantHeroCard(plant = plant, aliases = uiState.aliases)
        ToxicityWarningBanner(plant = plant, multiValues = uiState.multiValues, notes = uiState.notes)
        plant.description?.let { AboutPlantCard(it) }
        uiState.seasonalGuidance?.let { SeasonalGuidanceCard(it) }
        WhereToGrowCard(
            suitabilities = uiState.spaceSuitabilities,
            onPlantInSpace = onPlantInSpace,
            onInspectSpace = onInspectSpace,
        )
        GrowingRequirementsCard(plant = plant, multiValues = uiState.multiValues, rotationNames = uiState.rotationGroupNames)
        PlantDetailKnowledgeCards(
            plant = plant,
            uiState = uiState,
            onCultivarClick = onCultivarClick,
            onAddCultivarClick = onAddCultivarClick,
            onInstanceClick = onInstanceClick,
            onRelatedPlantClick = onRelatedPlantClick,
            onSourceClick = onSourceClick,
            onOpenSourcesLibrary = onOpenSourcesLibrary,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun PlantDetailKnowledgeCards(
    plant: Plant,
    uiState: PlantDetailUiState,
    onCultivarClick: (ResolvedCultivarTraits) -> Unit,
    onAddCultivarClick: () -> Unit,
    onInstanceClick: (instanceId: String) -> Unit,
    onRelatedPlantClick: (plantId: String) -> Unit,
    onSourceClick: (sourceId: String) -> Unit,
    onOpenSourcesLibrary: () -> Unit,
) {
    if (uiState.numericFacts.isNotEmpty() || uiState.temporalFacts.isNotEmpty()) {
        FactsAndCalendarCard(
            numericFacts = uiState.numericFacts,
            temporalFacts = uiState.temporalFacts,
            unitSystem = uiState.unitSystem,
        )
    }
    val showsToxicityBanner = isPlantToxic(plant = plant, multiValues = uiState.multiValues)
    val displayNotes =
        if (showsToxicityBanner) {
            uiState.notes.filter { it.noteKind != PlantNoteKind.SAFETY_NOTES }
        } else {
            uiState.notes
        }
    if (displayNotes.isNotEmpty()) {
        PlantNotesCard(notes = displayNotes)
    }
    if (uiState.relationships.isNotEmpty()) {
        RelationshipsCard(relationships = uiState.relationships, onRelatedPlantClick = onRelatedPlantClick)
    }
    if (uiState.commonProblems.isNotEmpty()) {
        CommonProblemsCard(problems = uiState.commonProblems)
    }
    CultivarsCard(
        cultivarDetails = uiState.cultivarDetails,
        onCultivarClick = onCultivarClick,
        onAddCultivarClick = onAddCultivarClick,
    )
    UserPlantInstancesCard(plantName = plant.canonicalName, userInstances = uiState.userInstances, onInstanceClick = onInstanceClick)
    if (uiState.sources.isNotEmpty()) {
        SourcesCard(
            sources = uiState.sources,
            onSourceClick = onSourceClick,
            onOpenSourcesLibrary = onOpenSourcesLibrary,
        )
    }
}

private fun isPlantToxic(
    plant: Plant,
    multiValues: List<PlantMultiValue>,
): Boolean =
    plant.toxicity != Toxicity.NON_TOXIC &&
        (
            (plant.toxicity != null && plant.toxicity != Toxicity.UNKNOWN) ||
                multiValues.any { it is PlantMultiValue.Toxic }
        )

@Composable
private fun ToxicityWarningBanner(
    plant: Plant,
    multiValues: List<PlantMultiValue>,
    notes: List<PlantNote>,
) {
    val toxicParts = multiValues.filterIsInstance<PlantMultiValue.Toxic>()
    if (!isPlantToxic(plant = plant, multiValues = multiValues)) return
    val toxicityLabel = stringResource(toxicityLabelRes(plant.toxicity ?: Toxicity.TOXIC))
    val partsText = toxicParts.map { stringResource(toxicPartLabelRes(it.part)) }.distinct().joinToString()
    val safetyNotes =
        notes
            .filter { it.noteKind == PlantNoteKind.SAFETY_NOTES }
            .map { it.text.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(separator = "\n\n")
            .takeIf { it.isNotEmpty() }

    Card(
        modifier = Modifier.fillMaxWidth().testTag("plant_detail_toxicity_banner"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                Text(
                    text = stringResource(R.string.toxicity_banner_title_format, toxicityLabel),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            if (partsText.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.toxicity_parts_format, partsText),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            safetyNotes?.let { note ->
                Text(text = note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
    }
}

@Composable
private fun PlantNotesCard(notes: List<PlantNote>) {
    Card(modifier = Modifier.fillMaxWidth().testTag("plant_detail_notes_card")) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Text(text = stringResource(R.string.plant_detail_notes_title), style = MaterialTheme.typography.titleMedium)
            notes.forEachIndexed { index, note ->
                if (index > 0) HorizontalDivider()
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(
                        text = stringResource(plantNoteKindLabelRes(note.noteKind)),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(text = note.text, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun WhereToGrowCard(
    suitabilities: List<SpaceSuitabilityUi>,
    onPlantInSpace: (spaceId: String) -> Unit,
    onInspectSpace: (spaceId: String) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth().testTag("plant_detail_where_to_grow_card")) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Text(text = stringResource(R.string.plant_detail_where_to_grow_title), style = MaterialTheme.typography.titleMedium)
            if (suitabilities.isEmpty()) {
                Text(
                    text = stringResource(R.string.plant_detail_where_to_grow_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                suitabilities.forEachIndexed { index, spot ->
                    if (index > 0) HorizontalDivider()
                    SpaceSuitabilityRow(
                        spot = spot,
                        onPlantHere = { onPlantInSpace(spot.spaceId) },
                        onInspect = { onInspectSpace(spot.spaceId) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SpaceSuitabilityRow(
    spot: SpaceSuitabilityUi,
    onPlantHere: () -> Unit,
    onInspect: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .let { base -> if (spot.evaluation != null) base.clickable(onClick = onInspect) else base },
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = Spacing.s)) {
                Text(text = spot.spaceName, style = MaterialTheme.typography.titleSmall)
                val spaceTypeText = spot.spaceType?.let { stringResource(growingSpaceTypeLabelRes(it)) } ?: spot.spaceTypeLabel
                Text(text = spaceTypeText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            SuitabilityStatusBadge(spot.status)
        }
        Text(text = spot.summaryLine, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            OutlinedButton(
                onClick = onPlantHere,
                modifier = Modifier.testTag("plant_detail_plant_space_${spot.spaceId}"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.padding(end = Spacing.xs))
                Text(stringResource(R.string.plant_detail_plant_here_action))
            }
            if (spot.evaluation != null) {
                TextButton(
                    onClick = onInspect,
                    modifier = Modifier.testTag("plant_detail_inspect_space_${spot.spaceId}"),
                ) {
                    Text(stringResource(R.string.plant_detail_inspect_space_action))
                }
            }
        }
    }
}

@Composable
private fun CommonProblemsCard(problems: List<PlantCommonProblemUi>) {
    Card(modifier = Modifier.fillMaxWidth().testTag("plant_detail_common_problems_card")) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Text(text = stringResource(R.string.plant_detail_common_problems_title), style = MaterialTheme.typography.titleMedium)
            problems.forEachIndexed { index, problem ->
                if (index > 0) HorizontalDivider()
                CommonProblemItem(problem)
            }
        }
    }
}

@Composable
private fun CommonProblemItem(problem: PlantCommonProblemUi) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = problem.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).padding(end = Spacing.s))
            CommonProblemBadge(isReportedInGarden = problem.isReportedInGarden)
        }
        val categoryText = problem.category?.let { stringResource(problemCategoryLabelRes(it)) } ?: problem.categoryLabel
        val severityText = problem.severity?.let { stringResource(problemSeverityLabelRes(it)) } ?: problem.severityLabel
        val meta = listOfNotNull(categoryText, severityText, problem.spaceName).filter { it.isNotBlank() }.joinToString(" · ")
        if (meta.isNotEmpty()) {
            Text(text = meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (problem.description.isNotBlank()) {
            Text(text = problem.description, style = MaterialTheme.typography.bodySmall)
        }
        problem.prevention?.takeIf { it.isNotBlank() }?.let { prevention ->
            Text(
                text = stringResource(R.string.plant_detail_problem_prevention_format, prevention),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun CommonProblemBadge(isReportedInGarden: Boolean) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = if (isReportedInGarden) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Text(
            text =
                stringResource(
                    if (isReportedInGarden) R.string.plant_detail_problem_reported_badge else R.string.plant_detail_problem_guide_badge,
                ),
            style = MaterialTheme.typography.labelSmall,
            color = if (isReportedInGarden) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun PlantHeroCard(
    plant: Plant,
    aliases: List<PlantAlias>,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(modifier = Modifier.padding(Spacing.m)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                PlantIcon(
                    kind =
                        PlantIconResolver.resolve(
                            plantId = plant.id,
                            plantName = plant.canonicalName,
                            family = plant.family,
                            plantIconKey = plant.iconKey,
                        ),
                    modifier = Modifier.size(40.dp),
                )
                Text(
                    text = plant.canonicalName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                )
            }
            plant.scientificName?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.titleSmall,
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = HERO_SUBTITLE_ALPHA),
                )
            }
            if (aliases.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.plant_aka_format, aliases.joinToString { it.alias }),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = HERO_SUBTITLE_ALPHA),
                    modifier = Modifier.padding(top = Spacing.xs),
                )
            }
            Row(modifier = Modifier.padding(top = Spacing.s), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                HeroBadge(stringResource(dataOriginLabelRes(plant.dataOrigin)))
                plant.lifecycle?.let { HeroBadge(stringResource(plantLifecycleLabelRes(it))) }
                plant.family?.let { HeroBadge(it) }
            }
        }
    }
}

@Composable
private fun HeroBadge(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        modifier =
            Modifier
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun AboutPlantCard(description: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(Spacing.m)) {
            Text(
                text = stringResource(R.string.plant_detail_section_about),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = Spacing.xs),
            )
            Text(text = description, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun SeasonalGuidanceCard(guidance: SeasonalGuidanceUi) {
    val currentMonthName =
        monthShortLabelRes(guidance.currentMonth)?.let { stringResource(it) }
            ?: SeasonResolver.monthName(guidance.currentMonth)
    Card(
        modifier = Modifier.fillMaxWidth().testTag("plant_detail_seasonal_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(
                text = stringResource(R.string.plant_detail_for_your_garden_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                text =
                    stringResource(
                        R.string.plant_detail_season_month_format,
                        currentMonthName,
                        stringResource(seasonLabelRes(guidance.currentSeason)),
                    ),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            (guidance.activeWindows + guidance.upcomingWindows).forEach { window ->
                val kindLabel = stringResource(temporalFactKindLabelRes(window.factKind))
                val rangeLabel =
                    localizedMonthRangeOrFallback(
                        startMonth = window.startMonth,
                        endMonth = window.endMonth,
                        fallback = window.monthRangeLabel,
                    )
                Text(
                    text = stringResource(R.string.plant_detail_seasonal_window_bullet_format, kindLabel, rangeLabel),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            SeasonalHemisphereShiftNote(guidance = guidance)
        }
    }
}

@Composable
private fun SeasonalHemisphereShiftNote(guidance: SeasonalGuidanceUi) {
    val targetHemisphere = guidance.adaptationTargetHemisphere
    if (
        targetHemisphere != null &&
        guidance.adaptedWindowStartMonth in 1..12 &&
        guidance.adaptedWindowEndMonth in 1..12
    ) {
        val sourceLabel =
            guidance.adaptationSourceHemisphere?.let { stringResource(hemisphereLabelRes(it)) }
                ?: stringResource(R.string.plant_detail_hemisphere_reference)
        val targetLabel = stringResource(hemisphereLabelRes(targetHemisphere))
        val adaptedRange =
            localizedMonthRangeOrFallback(
                startMonth = guidance.adaptedWindowStartMonth,
                endMonth = guidance.adaptedWindowEndMonth,
                fallback = SeasonResolver.monthRangeLabel(guidance.adaptedWindowStartMonth, guidance.adaptedWindowEndMonth),
            )
        Text(
            text = stringResource(R.string.plant_detail_hemisphere_shift_format, sourceLabel, targetLabel, adaptedRange),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    } else {
        guidance.hemisphereNote?.let { note ->
            Text(text = note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}

@Composable
private fun localizedMonthRangeOrFallback(
    startMonth: Int,
    endMonth: Int,
    fallback: String,
): String {
    val startRes = monthShortLabelRes(startMonth)
    val endRes = monthShortLabelRes(endMonth)
    return if (startRes != null && endRes != null) {
        stringResource(R.string.month_range_format, stringResource(startRes), stringResource(endRes))
    } else {
        fallback
    }
}

@Composable
private fun localizedMonthName(month: Int): String =
    monthShortLabelRes(month)?.let { stringResource(it) } ?: SeasonResolver.monthName(month)

@Composable
private fun GrowingRequirementsCard(
    plant: Plant,
    multiValues: List<PlantMultiValue>,
    rotationNames: List<String>,
) {
    var showMore by rememberSaveable { mutableStateOf(false) }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Text(text = stringResource(R.string.plant_detail_section_growing), style = MaterialTheme.typography.titleMedium)
            plant.lightRequirement?.let {
                FactRow(
                    stringResource(R.string.plant_detail_light_label),
                    stringResource(lightRequirementLabelRes(it)),
                )
            }
            plant.family?.let { FactRow(stringResource(R.string.plant_detail_family_label), it) }
            plant.lifecycle?.let {
                FactRow(
                    stringResource(R.string.plant_detail_lifecycle_label),
                    stringResource(plantLifecycleLabelRes(it)),
                )
            }
            plant.temperatureClass?.let {
                FactRow(stringResource(R.string.plant_detail_temperature_label), stringResource(temperatureClassLabelRes(it)))
            }
            plant.frostSensitivity?.let {
                FactRow(stringResource(R.string.plant_detail_frost_label), stringResource(frostSensitivityLabelRes(it)))
            }
            plant.containerSuitable?.let {
                FactRow(
                    stringResource(R.string.plant_detail_container_label),
                    stringResource(if (it) R.string.common_yes else R.string.common_no),
                )
            }
            MultiValueTraitRows(multiValues = multiValues, rotationNames = rotationNames)
            if (hasExtendedTraits(plant, multiValues)) {
                TextButton(
                    onClick = { showMore = !showMore },
                    modifier = Modifier.testTag("plant_detail_more_traits_toggle"),
                ) {
                    Text(
                        stringResource(
                            if (showMore) R.string.plant_detail_more_traits_hide else R.string.plant_detail_more_traits_show,
                        ),
                    )
                }
                if (showMore) {
                    ExtendedTraitsSection(plant = plant, multiValues = multiValues)
                }
            }
        }
    }
}

@Composable
private fun MultiValueTraitRows(
    multiValues: List<PlantMultiValue>,
    rotationNames: List<String>,
) {
    val water =
        multiValues
            .filterIsInstance<PlantMultiValue.WaterRequirementLevel>()
            .map { stringResource(waterRequirementLabelRes(it.requirement)) }
            .joinToString()
    if (water.isNotEmpty()) FactRow(stringResource(R.string.plant_detail_water_label), water)
    val soils =
        multiValues
            .filterIsInstance<PlantMultiValue.PreferredSoil>()
            .map { stringResource(soilTextureLabelRes(it.texture)) }
            .joinToString()
    if (soils.isNotEmpty()) FactRow(stringResource(R.string.plant_detail_soil_label), soils)
    val drainage =
        multiValues
            .filterIsInstance<PlantMultiValue.SoilDrainagePreference>()
            .map { stringResource(soilDrainageLabelRes(it.drainage)) }
            .joinToString()
    if (drainage.isNotEmpty()) FactRow(stringResource(R.string.plant_detail_drainage_label), drainage)
    val propagation =
        multiValues
            .filterIsInstance<PlantMultiValue.Propagation>()
            .map { stringResource(propagationMethodLabelRes(it.method)) }
            .joinToString()
    if (propagation.isNotEmpty()) FactRow(stringResource(R.string.plant_detail_propagation_label), propagation)
    val preservation =
        multiValues
            .filterIsInstance<PlantMultiValue.Preservation>()
            .map { stringResource(preservationMethodLabelRes(it.method)) }
            .joinToString()
    if (preservation.isNotEmpty()) FactRow(stringResource(R.string.plant_detail_preservation_label), preservation)
    if (rotationNames.isNotEmpty()) FactRow(stringResource(R.string.plant_detail_rotation_label), rotationNames.joinToString())
}

private fun hasExtendedTraits(
    plant: Plant,
    multiValues: List<PlantMultiValue>,
): Boolean =
    listOfNotNull(
        plant.growthRate,
        plant.supportRequirement,
        plant.maturity,
        plant.maintenanceDemand,
        plant.pollinationRequirement,
        plant.fertilityRequirement,
        plant.shadeTolerance,
        plant.heatTolerance,
        plant.droughtTolerance,
        plant.salinityTolerance,
        plant.waterloggingTolerance,
    ).isNotEmpty() ||
        multiValues.any { it is PlantMultiValue.Habit }

@Composable
private fun ExtendedTraitsSection(
    plant: Plant,
    multiValues: List<PlantMultiValue>,
) {
    val habits = multiValues.filterIsInstance<PlantMultiValue.Habit>().map { stringResource(growthHabitLabelRes(it.habit)) }.joinToString()
    if (habits.isNotEmpty()) FactRow(stringResource(R.string.plant_detail_habit_label), habits)
    plant.growthRate?.let { FactRow(stringResource(R.string.plant_detail_growth_rate_label), stringResource(growthRateLabelRes(it))) }
    plant.supportRequirement?.let {
        FactRow(stringResource(R.string.plant_detail_support_label), stringResource(supportRequirementLabelRes(it)))
    }
    plant.maturity?.let { FactRow(stringResource(R.string.plant_detail_maturity_label), stringResource(maturityLabelRes(it))) }
    plant.maintenanceDemand?.let {
        FactRow(stringResource(R.string.plant_detail_maintenance_label), stringResource(maintenanceDemandLabelRes(it)))
    }
    plant.pollinationRequirement?.let {
        FactRow(stringResource(R.string.plant_detail_pollination_label), stringResource(pollinationRequirementLabelRes(it)))
    }
    plant.fertilityRequirement?.let {
        FactRow(stringResource(R.string.plant_detail_fertility_label), stringResource(fertilityRequirementLabelRes(it)))
    }
    plant.shadeTolerance?.let { FactRow(stringResource(R.string.plant_detail_shade_label), stringResource(shadeToleranceLabelRes(it))) }
    plant.heatTolerance?.let { FactRow(stringResource(R.string.plant_detail_heat_label), stringResource(heatToleranceLabelRes(it))) }
    plant.droughtTolerance?.let {
        FactRow(
            stringResource(R.string.plant_detail_drought_label),
            stringResource(droughtToleranceLabelRes(it)),
        )
    }
    plant.salinityTolerance?.let {
        FactRow(stringResource(R.string.plant_detail_salinity_label), stringResource(salinityToleranceLabelRes(it)))
    }
    plant.waterloggingTolerance?.let {
        FactRow(stringResource(R.string.plant_detail_waterlogging_label), stringResource(waterloggingToleranceLabelRes(it)))
    }
}

@Composable
private fun FactsAndCalendarCard(
    numericFacts: List<PlantNumericFact>,
    temporalFacts: List<PlantTemporalFact>,
    unitSystem: UnitSystem,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Text(text = stringResource(R.string.plant_detail_section_calendar), style = MaterialTheme.typography.titleMedium)
            temporalFacts.forEach { fact ->
                val valueText = formatTemporalFactValue(fact)
                if (valueText.isNotEmpty()) FactRow(stringResource(temporalFactKindLabelRes(fact.factKind)), valueText)
            }
            numericFacts.forEach { fact ->
                FactRow(stringResource(numericFactKindLabelRes(fact.factKind)), formatNumericFactValue(fact, unitSystem))
            }
        }
    }
}

@Composable
private fun formatTemporalFactValue(fact: PlantTemporalFact): String =
    when {
        fact.startMonth != null && fact.endMonth != null ->
            localizedMonthRangeOrFallback(
                startMonth = fact.startMonth,
                endMonth = fact.endMonth,
                fallback = SeasonResolver.monthRangeLabel(fact.startMonth, fact.endMonth),
            )
        fact.startMonth != null -> localizedMonthName(fact.startMonth)
        fact.endMonth != null -> localizedMonthName(fact.endMonth)
        fact.season != null -> stringResource(seasonLabelRes(fact.season))
        else -> fact.notes.orEmpty()
    }

private fun formatNumericFactValue(
    fact: PlantNumericFact,
    unitSystem: UnitSystem,
): String {
    val rawUnit = fact.unit
    if (rawUnit == null) {
        return when {
            fact.minValue != null && fact.maxValue != null -> "${formatFactNumber(fact.minValue)}–${formatFactNumber(fact.maxValue)}"
            fact.typicalValue != null -> formatFactNumber(fact.typicalValue)
            else -> (fact.minValue ?: fact.maxValue)?.let(::formatFactNumber).orEmpty()
        }
    }
    var displayUnitLabel = UnitConverter.metricLabel(rawUnit)

    fun convert(v: Double): String {
        val (converted, label) = UnitConverter.convertForDisplay(v, rawUnit, unitSystem)
        displayUnitLabel = label
        return formatFactNumber(converted)
    }
    val range =
        when {
            fact.minValue != null && fact.maxValue != null -> "${convert(fact.minValue)}–${convert(fact.maxValue)}"
            fact.typicalValue != null -> convert(fact.typicalValue)
            else -> (fact.minValue ?: fact.maxValue)?.let(::convert).orEmpty()
        }
    return if (range.isEmpty()) "" else "$range $displayUnitLabel"
}

private fun formatFactNumber(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else UnitConverter.formatNumber(value)

@Composable
private fun RelationshipsCard(
    relationships: List<RelatedPlantUi>,
    onRelatedPlantClick: (plantId: String) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth().testTag("plant_detail_relationships_card")) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(text = stringResource(R.string.plant_detail_section_relationships), style = MaterialTheme.typography.titleMedium)
            relationships.forEachIndexed { index, rel ->
                if (index > 0) HorizontalDivider()
                val relLabel = rel.type?.let { stringResource(plantRelationshipTypeLabelRes(it)) } ?: rel.relationshipType
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .let { base ->
                                if (rel.isNavigable) {
                                    base.clickable { onRelatedPlantClick(rel.relatedPlantId) }
                                } else {
                                    base
                                }
                            }.padding(vertical = Spacing.xs)
                            .testTag("related_plant_row_${rel.relatedPlantId}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = Spacing.s)) {
                        Text(
                            text = "$relLabel: ${rel.relatedPlantName}",
                            style = MaterialTheme.typography.bodyMedium,
                            color =
                                if (rel.isNavigable) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                        )
                        rel.reason?.takeIf { it.isNotBlank() }?.let { reason ->
                            Text(
                                text = reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (rel.isNavigable) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = rel.relatedPlantName,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UserPlantInstancesCard(
    plantName: String,
    userInstances: List<UserPlantInstanceItem>,
    onInstanceClick: (instanceId: String) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(
                text = stringResource(R.string.plant_detail_section_my_plants),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = Spacing.xs),
            )
            if (userInstances.isEmpty()) {
                Text(
                    text = stringResource(R.string.plant_detail_no_user_plants),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                userInstances.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { onInstanceClick(item.instance.id) }.padding(vertical = Spacing.s),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(text = item.instance.name ?: plantName, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = item.spaceName ?: stringResource(R.string.plant_instance_unplaced),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        item.instance.lifecycle?.let {
                            Text(
                                text = stringResource(plantInstanceLifecycleLabelRes(it)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SourcesCard(
    sources: List<PlantSourceUi>,
    onSourceClick: (String) -> Unit,
    onOpenSourcesLibrary: () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Card(modifier = Modifier.fillMaxWidth().testTag("plant_detail_sources_card")) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = stringResource(R.string.plant_detail_sources_title, sources.size), style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = onOpenSourcesLibrary,
                        modifier = Modifier.testTag("plant_detail_open_sources_library"),
                    ) {
                        Text(stringResource(R.string.plant_detail_open_sources_library))
                    }
                    TextButton(
                        onClick = { expanded = !expanded },
                        modifier = Modifier.testTag("plant_detail_sources_toggle"),
                    ) {
                        Text(
                            stringResource(
                                if (expanded) R.string.plant_detail_sources_hide else R.string.plant_detail_sources_show,
                            ),
                        )
                    }
                }
            }
            if (expanded) {
                Text(
                    text = stringResource(R.string.plant_detail_sources_scope_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                sources.forEachIndexed { index, src ->
                    if (index > 0) HorizontalDivider()
                    PlantDetailSourceRow(src = src, onSourceClick = onSourceClick)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlantDetailSourceRow(
    src: PlantSourceUi,
    onSourceClick: (String) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clickable { onSourceClick(src.id) }
                .padding(vertical = Spacing.xs)
                .testTag("plant_detail_source_${src.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier.weight(1f).padding(end = Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Text(text = src.title, style = MaterialTheme.typography.bodyMedium)
                SourceStatusPill(status = src.status)
            }
            PlantSourceMetaText(src = src)
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = src.title,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PlantSourceMetaText(src: PlantSourceUi) {
    val typeLabel = src.typeEnum?.let { stringResource(sourceTypeLabelRes(it)) } ?: src.sourceType
    val relLabel = src.relationshipEnum?.let { stringResource(sourceRelationshipLabelRes(it)) } ?: src.relationship
    val scopeLabel = src.geographicScope?.let { stringResource(geographicScopeLabelRes(it)) }
    val dateLabel = src.publicationDate?.date?.toString()
    val meta =
        listOfNotNull(src.authorOrOrg, typeLabel, relLabel, scopeLabel, dateLabel)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
    if (meta.isNotEmpty()) {
        Text(
            text = meta,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    src.url?.takeIf { it.isNotBlank() }?.let { url ->
        Text(text = url, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
    }
    src.linkNotes?.takeIf { it.isNotBlank() }?.let { linkNote ->
        Text(
            text = linkNote,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
    src.notes?.takeIf { it.isNotBlank() }?.let { notes ->
        Text(
            text = notes,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun FactRow(
    label: String,
    value: String,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall)
    }
}
