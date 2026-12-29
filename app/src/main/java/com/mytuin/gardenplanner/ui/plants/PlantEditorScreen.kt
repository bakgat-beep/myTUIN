package com.mytuin.gardenplanner.ui.plants

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.usecases.plant.BuiltInSaveMode
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GrowthHabit
import com.mytuin.gardenplanner.domain.vocabulary.GrowthRate
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.PlantLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.SupportRequirement
import com.mytuin.gardenplanner.domain.vocabulary.TemperatureClass
import com.mytuin.gardenplanner.domain.vocabulary.ToxicPart
import com.mytuin.gardenplanner.domain.vocabulary.Toxicity
import com.mytuin.gardenplanner.domain.vocabulary.WaterRequirement
import com.mytuin.gardenplanner.ui.components.PlantIconPickerField
import com.mytuin.gardenplanner.ui.components.PlantIconResolver
import com.mytuin.gardenplanner.ui.components.labels.frostSensitivityLabelRes
import com.mytuin.gardenplanner.ui.components.labels.growthHabitLabelRes
import com.mytuin.gardenplanner.ui.components.labels.growthRateLabelRes
import com.mytuin.gardenplanner.ui.components.labels.lightRequirementLabelRes
import com.mytuin.gardenplanner.ui.components.labels.plantLifecycleLabelRes
import com.mytuin.gardenplanner.ui.components.labels.supportRequirementLabelRes
import com.mytuin.gardenplanner.ui.components.labels.temperatureClassLabelRes
import com.mytuin.gardenplanner.ui.components.labels.toxicPartLabelRes
import com.mytuin.gardenplanner.ui.components.labels.toxicityLabelRes
import com.mytuin.gardenplanner.ui.components.labels.waterRequirementLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlantEditorScreen(
    onNavigateBack: () -> Unit,
    onPlantSaved: (Plant) -> Unit,
    modifier: Modifier = Modifier,
    onPlantDeleted: () -> Unit = onNavigateBack,
    viewModel: PlantEditorViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    var showCultivarDialog by rememberSaveable { mutableStateOf(false) }
    var editingCultivarLocalId by rememberSaveable { mutableStateOf<String?>(null) }

    val attemptBack = { if (uiState.hasUnsavedChanges) showDiscardDialog = true else onNavigateBack() }
    BackHandler(enabled = uiState.hasUnsavedChanges) { showDiscardDialog = true }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        containerColor = Color.Transparent,
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection).testTag("plant_editor_screen"),
        topBar = {
            PlantEditorTopBar(
                uiState = uiState,
                scrollBehavior = scrollBehavior,
                onBackClick = attemptBack,
                onSaveClick = { viewModel.save(onPlantSaved) },
                onDeleteClick = { showDeleteDialog = true },
            )
        },
    ) { innerPadding ->
        if (uiState.isLoading) {
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            PlantEditorFormBody(
                uiState = uiState,
                viewModel = viewModel,
                onSaveClick = { viewModel.save(onPlantSaved) },
                onAddCultivarClick = {
                    editingCultivarLocalId = null
                    showCultivarDialog = true
                },
                onEditCultivarClick = { item ->
                    editingCultivarLocalId = item.localId
                    showCultivarDialog = true
                },
                onRemoveCultivarClick = { item -> viewModel.removeInlineCultivar(item.localId) },
                modifier = Modifier.padding(innerPadding),
            )
        }
    }

    PlantEditorDialogs(
        uiState = uiState,
        showDiscardDialog = showDiscardDialog,
        showDeleteDialog = showDeleteDialog,
        onConfirmDiscard = {
            showDiscardDialog = false
            onNavigateBack()
        },
        onDismissDiscard = { showDiscardDialog = false },
        onConfirmDelete = {
            showDeleteDialog = false
            viewModel.delete(onPlantDeleted)
        },
        onDismissDelete = { showDeleteDialog = false },
    )

    if (showCultivarDialog) {
        val editingItem = editingCultivarLocalId?.let { id -> uiState.cultivars.firstOrNull { it.localId == id } }
        val previewPlant = uiState.toPreviewPlant()
        CultivarEditorDialog(
            plantId = previewPlant.id,
            initial = editingItem?.toResolvedTraits(previewPlant),
            initialOverride = editingItem?.toOverride(),
            isSaving = false,
            errorMessage = null,
            onSave = { draft ->
                viewModel.upsertInlineCultivar(editingCultivarLocalId, draft)
                showCultivarDialog = false
                editingCultivarLocalId = null
            },
            onDismiss = {
                showCultivarDialog = false
                editingCultivarLocalId = null
            },
            onDelete =
                editingItem?.let { target ->
                    {
                        viewModel.removeInlineCultivar(target.localId)
                        showCultivarDialog = false
                        editingCultivarLocalId = null
                    }
                },
            unitSystem = uiState.unitSystem,
            parentPlant = previewPlant,
        )
    }
}

@Composable
private fun PlantEditorDialogs(
    uiState: PlantEditorUiState,
    showDiscardDialog: Boolean,
    showDeleteDialog: Boolean,
    onConfirmDiscard: () -> Unit,
    onDismissDiscard: () -> Unit,
    onConfirmDelete: () -> Unit,
    onDismissDelete: () -> Unit,
) {
    if (showDiscardDialog) {
        PlantEditorDiscardDialog(onConfirm = onConfirmDiscard, onDismiss = onDismissDiscard)
    }
    if (showDeleteDialog) {
        DeletePlantConfirmationDialog(
            plantName = uiState.canonicalName.ifBlank { stringResource(R.string.plant_detail_title) },
            activeInstanceCount = uiState.activeInstanceCount,
            onConfirm = onConfirmDelete,
            onDismiss = onDismissDelete,
            confirmTag = "plant_editor_delete_confirm_button",
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlantEditorTopBar(
    uiState: PlantEditorUiState,
    scrollBehavior: androidx.compose.material3.TopAppBarScrollBehavior,
    onBackClick: () -> Unit,
    onSaveClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val titleRes =
        when {
            uiState.isBuiltInCopy && uiState.builtInSaveMode == BuiltInSaveMode.ATTACH_PERSONAL_OVERLAY ->
                R.string.plant_editor_personalize_title
            uiState.isBuiltInCopy && uiState.builtInSaveMode == BuiltInSaveMode.CLONE_AS_CUSTOM ->
                R.string.plant_editor_copy_title
            uiState.isEditingExisting -> R.string.plant_editor_edit_title
            else -> R.string.plant_editor_create_title
        }
    TopAppBar(
        scrollBehavior = scrollBehavior,
        colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        title = {
            Text(
                text = stringResource(titleRes),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        navigationIcon = {
            IconButton(onClick = onBackClick, modifier = Modifier.testTag("plant_editor_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back_action))
            }
        },
        actions = {
            if (uiState.isEditingExisting && (!uiState.isBuiltInCopy || uiState.builtInSaveMode == BuiltInSaveMode.EDIT_IN_PLACE)) {
                IconButton(
                    onClick = onDeleteClick,
                    enabled = !uiState.isSaving && !uiState.isDeleting && !uiState.isLoading,
                    modifier = Modifier.testTag("plant_editor_delete_button"),
                ) {
                    Icon(
                        Icons.Filled.DeleteOutline,
                        contentDescription = stringResource(R.string.plant_delete_action),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
            TextButton(
                onClick = onSaveClick,
                enabled = !uiState.isSaving && !uiState.isDeleting && !uiState.isLoading,
                modifier = Modifier.testTag("plant_editor_save_top_button"),
            ) {
                Text(stringResource(R.string.form_action_save))
            }
        },
    )
}

@Composable
private fun PlantEditorDiscardDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.plant_editor_discard_title)) },
        text = { Text(stringResource(R.string.plant_editor_discard_message)) },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("plant_editor_discard_confirm")) {
                Text(stringResource(R.string.plant_editor_discard_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.form_action_cancel))
            }
        },
    )
}

@Composable
private fun PlantEditorFormBody(
    uiState: PlantEditorUiState,
    viewModel: PlantEditorViewModel,
    onSaveClick: () -> Unit,
    onAddCultivarClick: () -> Unit,
    onEditCultivarClick: (EditableCultivarItem) -> Unit,
    onRemoveCultivarClick: (EditableCultivarItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenMargin, vertical = Spacing.m),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        if (uiState.isBuiltInCopy) {
            BuiltInModeSelectorCard(mode = uiState.builtInSaveMode, onModeSelect = viewModel::setBuiltInSaveMode)
        }
        val resolvedError =
            uiState.errorMessageLocalized?.let { resolvePlantEditorError(it) }
                ?: uiState.errorMessage
        resolvedError?.let { PlantEditorErrorCard(it) }
        val isOverlayMode = uiState.isBuiltInCopy && uiState.builtInSaveMode == BuiltInSaveMode.ATTACH_PERSONAL_OVERLAY
        if (!isOverlayMode) {
            IdentitySection(uiState = uiState, viewModel = viewModel)
            HorizontalDivider()
            GrowingConditionsSection(uiState = uiState, viewModel = viewModel)
            HorizontalDivider()
            PlantRolesAndFoodSection(uiState = uiState, viewModel = viewModel)
            HorizontalDivider()
            PlantTolerancesAndCareSection(uiState = uiState, viewModel = viewModel)
            HorizontalDivider()
            TraitsAndCalendarSection(uiState = uiState, viewModel = viewModel)
            HorizontalDivider()
            PlantInlineCultivarsSection(
                uiState = uiState,
                onAddClick = onAddCultivarClick,
                onEditClick = onEditCultivarClick,
                onRemoveClick = onRemoveCultivarClick,
            )
            HorizontalDivider()
        }
        PlantEditorKnowledgeSectionsBlock(uiState = uiState, viewModel = viewModel, isOverlayMode = isOverlayMode)
        Button(
            onClick = onSaveClick,
            enabled = !uiState.isSaving && !uiState.isDeleting && !uiState.isLoading,
            modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.xl).testTag("plant_editor_save_button"),
        ) {
            Text(stringResource(R.string.plant_editor_save_action))
        }
    }
}

@Composable
private fun resolvePlantEditorError(spec: PlantEditorErrorSpec): String {
    val args =
        buildList<Any> {
            spec.labelResId?.let { add(stringResource(it)) }
            addAll(spec.rawArgs)
        }
    return if (args.isEmpty()) {
        stringResource(spec.resId)
    } else {
        @Suppress("SpreadOperator")
        stringResource(spec.resId, *args.toTypedArray())
    }
}

@Composable
private fun PlantEditorErrorCard(message: String) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Text(
            text = message,
            color = MaterialTheme.colorScheme.onErrorContainer,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(Spacing.m),
        )
    }
}

@Composable
private fun PlantEditorKnowledgeSectionsBlock(
    uiState: PlantEditorUiState,
    viewModel: PlantEditorViewModel,
    isOverlayMode: Boolean,
) {
    SoilPhAndTemperatureFields(uiState = uiState, viewModel = viewModel)
    HorizontalDivider()
    RelationshipsAuthoringSection(
        uiState = uiState,
        onAddRelationship = viewModel::addRelationship,
        onRemoveRelationship = viewModel::removeRelationship,
        onCreateSource = viewModel::createLibrarySource,
    )
    HorizontalDivider()
    ProblemsAuthoringSection(
        uiState = uiState,
        onAddProblem = viewModel::addProblemLink,
        onRemoveProblem = viewModel::removeProblemLink,
        onCreateSource = viewModel::createLibrarySource,
    )
    HorizontalDivider()
    SourcesAuthoringSection(
        uiState = uiState,
        onAddSource = viewModel::addSourceAttribution,
        onRemoveSource = viewModel::removeSourceAttribution,
        onAddExistingSource = viewModel::addExistingSourceAttribution,
        onUpdateSourceRelationship = viewModel::updateSourceAttributionRelationship,
        onCreateLibrarySource = viewModel::createLibrarySource,
    )
    HorizontalDivider()
    SafetyAndNotesSection(uiState = uiState, viewModel = viewModel, isOverlayMode = isOverlayMode)
}

@Composable
private fun IdentitySection(
    uiState: PlantEditorUiState,
    viewModel: PlantEditorViewModel,
) {
    OutlinedTextField(
        value = uiState.canonicalName,
        onValueChange = { value -> viewModel.updateTextFields { it.copy(canonicalName = value) } },
        label = { Text(stringResource(R.string.plant_editor_name_label)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("plant_editor_name_input"),
    )
    OutlinedTextField(
        value = uiState.scientificName,
        onValueChange = { value -> viewModel.updateTextFields { it.copy(scientificName = value) } },
        label = { Text(stringResource(R.string.plant_editor_scientific_label)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("plant_editor_scientific_input"),
    )
    TaxonomyExtraFields(uiState = uiState, viewModel = viewModel)
    OutlinedTextField(
        value = uiState.family,
        onValueChange = { value -> viewModel.updateTextFields { it.copy(family = value) } },
        label = { Text(stringResource(R.string.plant_editor_family_label)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = uiState.aliasesText,
        onValueChange = { value -> viewModel.updateTextFields { it.copy(aliasesText = value) } },
        label = { Text(stringResource(R.string.plant_editor_aliases_label)) },
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = uiState.description,
        onValueChange = { value -> viewModel.updateTextFields { it.copy(description = value) } },
        label = { Text(stringResource(R.string.plant_editor_description_label)) },
        minLines = 2,
        modifier = Modifier.fillMaxWidth(),
    )
    PlantIconPickerField(
        selectedIconKey = uiState.iconKey,
        automaticIcon =
            PlantIconResolver.resolve(
                plantId = uiState.plantId,
                plantName = uiState.canonicalName.ifBlank { null },
                family = uiState.family.ifBlank { null },
            ),
        onSelect = viewModel::setIconKey,
        testTagPrefix = "plant_editor_icon",
    )
}

@Composable
private fun GrowingConditionsSection(
    uiState: PlantEditorUiState,
    viewModel: PlantEditorViewModel,
) {
    Text(stringResource(R.string.plant_detail_section_growing), style = MaterialTheme.typography.titleMedium)
    GrowingPrimaryChips(uiState = uiState, viewModel = viewModel)
    GrowingSecondaryChips(uiState = uiState, viewModel = viewModel)
}

@Composable
private fun GrowingPrimaryChips(
    uiState: PlantEditorUiState,
    viewModel: PlantEditorViewModel,
) {
    EnumChipSection(stringResource(R.string.plant_detail_light_label)) {
        LightRequirement.entries.filter { it != LightRequirement.UNKNOWN }.forEach { opt ->
            FilterChip(
                selected = uiState.lightRequirement == opt,
                onClick = { viewModel.toggleLight(opt) },
                label = { Text(stringResource(lightRequirementLabelRes(opt))) },
            )
        }
    }
    EnumChipSection(stringResource(R.string.plant_detail_lifecycle_label)) {
        PlantLifecycle.entries.filter { it != PlantLifecycle.UNKNOWN }.forEach { opt ->
            FilterChip(
                selected = uiState.lifecycle == opt,
                onClick = { viewModel.toggleLifecycle(opt) },
                label = { Text(stringResource(plantLifecycleLabelRes(opt))) },
            )
        }
    }
    EnumChipSection(stringResource(R.string.plant_detail_temperature_label)) {
        TemperatureClass.entries.filter { it != TemperatureClass.UNKNOWN }.forEach { opt ->
            FilterChip(
                selected = uiState.temperatureClass == opt,
                onClick = { viewModel.toggleTemperature(opt) },
                label = { Text(stringResource(temperatureClassLabelRes(opt))) },
            )
        }
    }
}

@Composable
private fun GrowingSecondaryChips(
    uiState: PlantEditorUiState,
    viewModel: PlantEditorViewModel,
) {
    EnumChipSection(stringResource(R.string.plant_detail_frost_label)) {
        FrostSensitivity.entries.filter { it != FrostSensitivity.UNKNOWN }.forEach { opt ->
            FilterChip(
                selected = uiState.frostSensitivity == opt,
                onClick = { viewModel.toggleFrost(opt) },
                label = { Text(stringResource(frostSensitivityLabelRes(opt))) },
            )
        }
    }
    EnumChipSection(stringResource(R.string.plant_detail_water_label)) {
        WaterRequirement.entries.filter { it != WaterRequirement.UNKNOWN }.forEach { opt ->
            FilterChip(
                selected = uiState.waterRequirement == opt,
                onClick = { viewModel.toggleWater(opt) },
                label = { Text(stringResource(waterRequirementLabelRes(opt))) },
            )
        }
    }
    EnumChipSection(stringResource(R.string.plant_detail_container_label)) {
        FilterChip(
            selected = uiState.containerSuitable == true,
            onClick = { viewModel.toggleContainer(true) },
            label = { Text(stringResource(R.string.common_yes)) },
        )
        FilterChip(
            selected = uiState.containerSuitable == false,
            onClick = { viewModel.toggleContainer(false) },
            label = { Text(stringResource(R.string.common_no)) },
        )
    }
    if (uiState.availableRotationGroups.isNotEmpty()) {
        EnumChipSection(stringResource(R.string.plants_filter_rotation_label)) {
            uiState.availableRotationGroups.forEach { group ->
                FilterChip(
                    selected = uiState.selectedRotationGroupId == group.id,
                    onClick = { viewModel.toggleRotationGroup(group.id) },
                    label = { Text(group.name) },
                )
            }
        }
    }
}

@Composable
private fun TraitsAndCalendarSection(
    uiState: PlantEditorUiState,
    viewModel: PlantEditorViewModel,
) {
    GrowthTraitChips(uiState = uiState, viewModel = viewModel)
    PropagationAndPreservationSections(
        selectedPropagationMethods = uiState.selectedPropagationMethods,
        selectedPreservationMethods = uiState.selectedPreservationMethods,
        onTogglePropagation = viewModel::togglePropagationMethod,
        onTogglePreservation = viewModel::togglePreservationMethod,
    )
    PlantMetricsFields(uiState = uiState, viewModel = viewModel)
    PlantCalendarFields(uiState = uiState, viewModel = viewModel)
}

@Composable
private fun GrowthTraitChips(
    uiState: PlantEditorUiState,
    viewModel: PlantEditorViewModel,
) {
    EnumChipSection(stringResource(R.string.plant_detail_growth_rate_label)) {
        GrowthRate.entries.filter { it != GrowthRate.UNKNOWN }.forEach { opt ->
            FilterChip(
                selected = uiState.growthRate == opt,
                onClick = { viewModel.toggleGrowthRate(opt) },
                label = { Text(stringResource(growthRateLabelRes(opt))) },
            )
        }
    }
    EnumChipSection(stringResource(R.string.plant_detail_support_label)) {
        SupportRequirement.entries.filter { it != SupportRequirement.UNKNOWN }.forEach { opt ->
            FilterChip(
                selected = uiState.supportRequirement == opt,
                onClick = { viewModel.toggleSupport(opt) },
                label = { Text(stringResource(supportRequirementLabelRes(opt))) },
            )
        }
    }
    EnumChipSection(stringResource(R.string.plant_detail_habit_label)) {
        GrowthHabit.entries.filter { it != GrowthHabit.UNKNOWN }.forEach { habit ->
            FilterChip(
                selected = habit in uiState.selectedHabits,
                onClick = { viewModel.toggleHabit(habit) },
                label = { Text(stringResource(growthHabitLabelRes(habit))) },
            )
        }
    }
}

@Composable
private fun PlantMetricsFields(
    uiState: PlantEditorUiState,
    viewModel: PlantEditorViewModel,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        OutlinedTextField(
            value = uiState.spacingCm,
            onValueChange = { value -> viewModel.updateTextFields { it.copy(spacingCm = value) } },
            label = { Text(stringResource(R.string.plant_editor_spacing_label)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = uiState.matureHeightCm,
            onValueChange = { value -> viewModel.updateTextFields { it.copy(matureHeightCm = value) } },
            label = { Text(stringResource(R.string.plant_editor_height_label)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f),
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        OutlinedTextField(
            value = uiState.daysToMaturityMin,
            onValueChange = { value -> viewModel.updateTextFields { it.copy(daysToMaturityMin = value) } },
            label = { Text(stringResource(R.string.plant_editor_dtm_min_label)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = uiState.daysToMaturityMax,
            onValueChange = { value -> viewModel.updateTextFields { it.copy(daysToMaturityMax = value) } },
            label = { Text(stringResource(R.string.plant_editor_dtm_max_label)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun PlantCalendarFields(
    uiState: PlantEditorUiState,
    viewModel: PlantEditorViewModel,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        OutlinedTextField(
            value = uiState.sowingStartMonth,
            onValueChange = { value -> viewModel.updateTextFields { it.copy(sowingStartMonth = value) } },
            label = { Text(stringResource(R.string.plant_editor_sow_start_label)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = uiState.sowingEndMonth,
            onValueChange = { value -> viewModel.updateTextFields { it.copy(sowingEndMonth = value) } },
            label = { Text(stringResource(R.string.plant_editor_sow_end_label)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        OutlinedTextField(
            value = uiState.transplantStartMonth,
            onValueChange = { value -> viewModel.updateTextFields { it.copy(transplantStartMonth = value) } },
            label = { Text(stringResource(R.string.plant_editor_transplant_start_label)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f).testTag("plant_editor_transplant_start_input"),
        )
        OutlinedTextField(
            value = uiState.transplantEndMonth,
            onValueChange = { value -> viewModel.updateTextFields { it.copy(transplantEndMonth = value) } },
            label = { Text(stringResource(R.string.plant_editor_transplant_end_label)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f).testTag("plant_editor_transplant_end_input"),
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        OutlinedTextField(
            value = uiState.harvestStartMonth,
            onValueChange = { value -> viewModel.updateTextFields { it.copy(harvestStartMonth = value) } },
            label = { Text(stringResource(R.string.plant_editor_harvest_start_label)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = uiState.harvestEndMonth,
            onValueChange = { value -> viewModel.updateTextFields { it.copy(harvestEndMonth = value) } },
            label = { Text(stringResource(R.string.plant_editor_harvest_end_label)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SafetyAndNotesSection(
    uiState: PlantEditorUiState,
    viewModel: PlantEditorViewModel,
    isOverlayMode: Boolean = false,
) {
    if (!isOverlayMode) {
        EnumChipSection(stringResource(R.string.plant_editor_toxicity_label)) {
            Toxicity.entries.filter { it != Toxicity.UNKNOWN }.forEach { opt ->
                FilterChip(
                    selected = uiState.toxicity == opt,
                    onClick = { viewModel.toggleToxicity(opt) },
                    label = { Text(stringResource(toxicityLabelRes(opt))) },
                )
            }
        }
        if (uiState.toxicity != null && uiState.toxicity != Toxicity.NON_TOXIC) {
            EnumChipSection(stringResource(R.string.plant_editor_toxic_parts_label)) {
                ToxicPart.entries.filter { it != ToxicPart.UNKNOWN }.forEach { part ->
                    FilterChip(
                        selected = part in uiState.selectedToxicParts,
                        onClick = { viewModel.toggleToxicPart(part) },
                        label = { Text(stringResource(toxicPartLabelRes(part))) },
                    )
                }
            }
        }
    }
    OutlinedTextField(
        value = uiState.safetyNotes,
        onValueChange = { value -> viewModel.updateTextFields { it.copy(safetyNotes = value) } },
        label = { Text(stringResource(R.string.plant_note_safety)) },
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = uiState.careNotes,
        onValueChange = { value -> viewModel.updateTextFields { it.copy(careNotes = value) } },
        label = { Text(stringResource(R.string.plant_note_other_maintenance)) },
        minLines = 2,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = uiState.culinaryNotes,
        onValueChange = { value -> viewModel.updateTextFields { it.copy(culinaryNotes = value) } },
        label = { Text(stringResource(R.string.plant_note_culinary_uses)) },
        modifier = Modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EnumChipSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(text = title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            content()
        }
    }
}
