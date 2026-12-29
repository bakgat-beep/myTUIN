package com.mytuin.gardenplanner.ui.plants

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.NewSource
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.usecases.plant.BuiltInSaveMode
import com.mytuin.gardenplanner.domain.vocabulary.PlantProblemRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.SourceRelationship
import com.mytuin.gardenplanner.domain.vocabulary.SourceType
import com.mytuin.gardenplanner.ui.components.labels.plantProblemRelationshipTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.plantRelationshipTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.problemCategoryLabelRes
import com.mytuin.gardenplanner.ui.components.labels.problemSeverityLabelRes
import com.mytuin.gardenplanner.ui.components.labels.sourceRelationshipLabelRes
import com.mytuin.gardenplanner.ui.components.labels.sourceTypeLabelRes
import com.mytuin.gardenplanner.ui.sources.SourceCitationPickerRow
import com.mytuin.gardenplanner.ui.sources.SourcePickerDialog
import com.mytuin.gardenplanner.ui.sources.SourceStatusPill
import com.mytuin.gardenplanner.ui.theme.Spacing
import com.mytuin.gardenplanner.ui.theme.TouchTarget

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BuiltInModeSelectorCard(
    mode: BuiltInSaveMode,
    onModeSelect: (BuiltInSaveMode) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth().testTag("plant_editor_builtin_banner"),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                Text(
                    text = stringResource(R.string.plant_editor_mode_label),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                FilterChip(
                    selected = mode == BuiltInSaveMode.EDIT_IN_PLACE,
                    onClick = { onModeSelect(BuiltInSaveMode.EDIT_IN_PLACE) },
                    label = { Text(stringResource(R.string.plant_editor_mode_edit_direct)) },
                    modifier = Modifier.testTag("plant_editor_mode_edit_direct_chip"),
                )
                FilterChip(
                    selected = mode == BuiltInSaveMode.ATTACH_PERSONAL_OVERLAY,
                    onClick = { onModeSelect(BuiltInSaveMode.ATTACH_PERSONAL_OVERLAY) },
                    label = { Text(stringResource(R.string.plant_editor_mode_overlay)) },
                    modifier = Modifier.testTag("plant_editor_mode_overlay_chip"),
                )
                FilterChip(
                    selected = mode == BuiltInSaveMode.CLONE_AS_CUSTOM,
                    onClick = { onModeSelect(BuiltInSaveMode.CLONE_AS_CUSTOM) },
                    label = { Text(stringResource(R.string.plant_editor_mode_clone)) },
                    modifier = Modifier.testTag("plant_editor_mode_clone_chip"),
                )
            }
            Text(
                text =
                    stringResource(
                        when (mode) {
                            BuiltInSaveMode.EDIT_IN_PLACE -> R.string.plant_editor_edit_direct_banner
                            BuiltInSaveMode.ATTACH_PERSONAL_OVERLAY -> R.string.plant_editor_overlay_banner
                            BuiltInSaveMode.CLONE_AS_CUSTOM -> R.string.plant_editor_builtin_copy_banner
                        },
                    ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

@Composable
fun SoilPhAndTemperatureFields(
    uiState: PlantEditorUiState,
    viewModel: PlantEditorViewModel,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        OutlinedTextField(
            value = uiState.preferredPhMin,
            onValueChange = { value -> viewModel.updateTextFields { it.copy(preferredPhMin = value) } },
            label = { Text(stringResource(R.string.plant_editor_ph_min_label)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f).testTag("plant_editor_ph_min_input"),
        )
        OutlinedTextField(
            value = uiState.preferredPhMax,
            onValueChange = { value -> viewModel.updateTextFields { it.copy(preferredPhMax = value) } },
            label = { Text(stringResource(R.string.plant_editor_ph_max_label)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f).testTag("plant_editor_ph_max_input"),
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        OutlinedTextField(
            value = uiState.temperatureMinC,
            onValueChange = { value -> viewModel.updateTextFields { it.copy(temperatureMinC = value) } },
            label = { Text(stringResource(R.string.plant_editor_temp_min_label)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f).testTag("plant_editor_temp_min_input"),
        )
        OutlinedTextField(
            value = uiState.temperatureMaxC,
            onValueChange = { value -> viewModel.updateTextFields { it.copy(temperatureMaxC = value) } },
            label = { Text(stringResource(R.string.plant_editor_temp_max_label)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f).testTag("plant_editor_temp_max_input"),
        )
    }
}

@Composable
fun RelationshipsAuthoringSection(
    uiState: PlantEditorUiState,
    onAddRelationship: (Plant, PlantRelationshipType, String, String?) -> Unit,
    onRemoveRelationship: (Int) -> Unit,
    onCreateSource: (NewSource, (Source) -> Unit) -> Unit = { _, _ -> },
) {
    var showAddDialog by rememberSaveable { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.plant_editor_relationships_title), style = MaterialTheme.typography.titleMedium)
            if (uiState.availableRelatedPlants.isNotEmpty()) {
                OutlinedButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("plant_editor_add_relationship_button"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.padding(end = Spacing.xs))
                    Text(stringResource(R.string.plant_editor_relationships_add))
                }
            }
        }
        uiState.relationships.forEachIndexed { index, rel ->
            RelationshipAuthoringItemCard(
                index = index,
                rel = rel,
                onRemove = { onRemoveRelationship(index) },
            )
        }
    }

    if (showAddDialog) {
        AddRelationshipDialog(
            availablePlants = uiState.availableRelatedPlants,
            availableSources = uiState.availableSources,
            onCreateSource = onCreateSource,
            onDismiss = { showAddDialog = false },
            onConfirm = { target, type, reason, sourceId ->
                onAddRelationship(target, type, reason, sourceId)
                showAddDialog = false
            },
        )
    }
}

@Composable
private fun RelationshipAuthoringItemCard(
    index: Int,
    rel: EditableRelationshipItem,
    onRemove: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth().testTag("plant_editor_relationship_item_$index")) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(Spacing.s),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${stringResource(plantRelationshipTypeLabelRes(rel.relationshipType))}: ${rel.relatedPlantName}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (rel.reason.isNotBlank()) {
                    Text(rel.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                rel.sourceTitle?.let { srcTitle ->
                    Text(
                        text = stringResource(R.string.plant_editor_selected_source_format, srcTitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.plant_editor_remove_item))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddRelationshipDialog(
    availablePlants: List<Plant>,
    availableSources: List<Source>,
    onCreateSource: (NewSource, (Source) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (Plant, PlantRelationshipType, String, String?) -> Unit,
) {
    var selectedPlantId by rememberSaveable { mutableStateOf(availablePlants.firstOrNull()?.id) }
    val selectedPlant = availablePlants.firstOrNull { it.id == selectedPlantId }
    var selectedType by rememberSaveable { mutableStateOf(PlantRelationshipType.COMPANION) }
    var reason by rememberSaveable { mutableStateOf("") }
    var selectedSourceId by rememberSaveable { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.plant_editor_relationships_add)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                RelationshipTargetPlantPicker(
                    availablePlants = availablePlants,
                    selectedPlant = selectedPlant,
                    onSelectPlant = { selectedPlantId = it.id },
                )
                RelationshipTypeChips(
                    selectedType = selectedType,
                    onSelectType = { selectedType = it },
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(stringResource(R.string.plant_editor_relationships_reason_label)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                SourceCitationPickerRow(
                    labelRes = R.string.plant_editor_citation_optional_label,
                    pickActionRes = R.string.plant_editor_pick_existing_source,
                    clearContentDescRes = R.string.plant_editor_citation_clear_cd,
                    availableSources = availableSources,
                    selectedSourceId = selectedSourceId,
                    onSelectSource = { selectedSourceId = it.id },
                    onClearSelection = { selectedSourceId = null },
                    onCreateNewSource = { newSrc -> onCreateSource(newSrc) { created -> selectedSourceId = created.id } },
                    testTagPrefix = "plant_editor_rel_source",
                )
            }
        },
        confirmButton = {
            Button(
                enabled = selectedPlant != null,
                onClick = { selectedPlant?.let { onConfirm(it, selectedType, reason, selectedSourceId) } },
            ) {
                Text(stringResource(R.string.form_action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.form_action_cancel)) }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RelationshipTypeChips(
    selectedType: PlantRelationshipType,
    onSelectType: (PlantRelationshipType) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        listOf(
            PlantRelationshipType.COMPANION,
            PlantRelationshipType.AVOID,
            PlantRelationshipType.POLLINATION_PARTNER,
            PlantRelationshipType.SUPPORTS,
        ).forEach { relType ->
            FilterChip(
                selected = selectedType == relType,
                onClick = { onSelectType(relType) },
                label = { Text(stringResource(plantRelationshipTypeLabelRes(relType))) },
            )
        }
    }
}

@Composable
private fun RelationshipTargetPlantPicker(
    availablePlants: List<Plant>,
    selectedPlant: Plant?,
    onSelectPlant: (Plant) -> Unit,
) {
    var plantQuery by rememberSaveable { mutableStateOf("") }
    val filteredPlants =
        remember(availablePlants, plantQuery) {
            val query = plantQuery.trim()
            if (query.isEmpty()) {
                availablePlants
            } else {
                availablePlants.filter { plant ->
                    plant.canonicalName.contains(query, ignoreCase = true) ||
                        plant.scientificName?.contains(query, ignoreCase = true) == true
                }
            }
        }
    Text(stringResource(R.string.plant_editor_relationships_pick_target), style = MaterialTheme.typography.labelMedium)
    OutlinedTextField(
        value = plantQuery,
        onValueChange = { plantQuery = it },
        placeholder = { Text(stringResource(R.string.plant_picker_search_hint)) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("plant_editor_relationship_search_input"),
    )
    if (filteredPlants.isEmpty()) {
        Text(
            text = stringResource(R.string.plant_picker_empty_results),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp)) {
            items(filteredPlants, key = { it.id }) { plant ->
                val isSelected = selectedPlant?.id == plant.id
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = TouchTarget.minimum)
                            .clickable { onSelectPlant(plant) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = isSelected, onClick = { onSelectPlant(plant) })
                    Text(
                        text = plant.canonicalName,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
fun ProblemsAuthoringSection(
    uiState: PlantEditorUiState,
    onAddProblem: (String, ProblemCategory, PlantProblemRelationshipType, ProblemSeverity, String, String?) -> Unit,
    onRemoveProblem: (Int) -> Unit,
    onCreateSource: (NewSource, (Source) -> Unit) -> Unit = { _, _ -> },
) {
    var showAddDialog by rememberSaveable { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.plant_editor_problems_title), style = MaterialTheme.typography.titleMedium)
            OutlinedButton(
                enabled = uiState.activeGardenId != null,
                onClick = { showAddDialog = true },
                modifier = Modifier.testTag("plant_editor_add_problem_button"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.padding(end = Spacing.xs))
                Text(stringResource(R.string.plant_editor_problems_add))
            }
        }
        if (uiState.activeGardenId == null) {
            Text(
                text = stringResource(R.string.plant_editor_problems_need_garden),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        uiState.problemLinks.forEachIndexed { index, item ->
            ProblemLinkItemCard(index = index, item = item, onRemove = { onRemoveProblem(index) })
        }
    }

    if (showAddDialog) {
        AddProblemLinkDialog(
            availableSources = uiState.availableSources,
            onCreateSource = onCreateSource,
            onDismiss = { showAddDialog = false },
            onConfirm = { title, cat, relType, severity, prevention, sourceId ->
                onAddProblem(title, cat, relType, severity, prevention, sourceId)
                showAddDialog = false
            },
        )
    }
}

@Composable
private fun ProblemLinkItemCard(
    index: Int,
    item: EditableProblemItem,
    onRemove: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth().testTag("plant_editor_problem_item_$index")) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(Spacing.s),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.bodyMedium)
                Text(
                    text =
                        listOf(
                            stringResource(plantProblemRelationshipTypeLabelRes(item.relationshipType)),
                            stringResource(problemCategoryLabelRes(item.category)),
                            stringResource(problemSeverityLabelRes(item.severity)),
                        ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                item.sourceTitle?.let { srcTitle ->
                    Text(
                        text = stringResource(R.string.plant_editor_selected_source_format, srcTitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.plant_editor_remove_item))
            }
        }
    }
}

@Composable
private fun AddProblemLinkDialog(
    availableSources: List<Source>,
    onCreateSource: (NewSource, (Source) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (String, ProblemCategory, PlantProblemRelationshipType, ProblemSeverity, String, String?) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(ProblemCategory.PEST) }
    var relType by rememberSaveable { mutableStateOf(PlantProblemRelationshipType.SUSCEPTIBLE_TO) }
    var severity by rememberSaveable { mutableStateOf(ProblemSeverity.MODERATE) }
    var prevention by rememberSaveable { mutableStateOf("") }
    var selectedSourceId by rememberSaveable { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.plant_editor_problems_add)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.plant_editor_problems_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                ProblemLinkChipPickers(
                    category = category,
                    onCategoryChange = { category = it },
                    relType = relType,
                    onRelTypeChange = { relType = it },
                    severity = severity,
                    onSeverityChange = { severity = it },
                )
                OutlinedTextField(
                    value = prevention,
                    onValueChange = { prevention = it },
                    label = { Text(stringResource(R.string.plant_editor_problems_prevention_label)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                SourceCitationPickerRow(
                    labelRes = R.string.plant_editor_citation_optional_label,
                    pickActionRes = R.string.plant_editor_pick_existing_source,
                    clearContentDescRes = R.string.plant_editor_citation_clear_cd,
                    availableSources = availableSources,
                    selectedSourceId = selectedSourceId,
                    onSelectSource = { selectedSourceId = it.id },
                    onClearSelection = { selectedSourceId = null },
                    onCreateNewSource = { newSrc -> onCreateSource(newSrc) { created -> selectedSourceId = created.id } },
                    testTagPrefix = "plant_editor_prob_source",
                )
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = { onConfirm(title, category, relType, severity, prevention, selectedSourceId) },
            ) {
                Text(stringResource(R.string.form_action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.form_action_cancel)) }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProblemLinkChipPickers(
    category: ProblemCategory,
    onCategoryChange: (ProblemCategory) -> Unit,
    relType: PlantProblemRelationshipType,
    onRelTypeChange: (PlantProblemRelationshipType) -> Unit,
    severity: ProblemSeverity,
    onSeverityChange: (ProblemSeverity) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        listOf(
            ProblemCategory.PEST,
            ProblemCategory.DISEASE,
            ProblemCategory.NUTRIENT_ISSUE,
            ProblemCategory.ENVIRONMENTAL_STRESS,
        ).forEach { cat ->
            FilterChip(
                selected = category == cat,
                onClick = { onCategoryChange(cat) },
                label = { Text(stringResource(problemCategoryLabelRes(cat))) },
            )
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        PlantProblemRelationshipType.entries.forEach { rel ->
            FilterChip(
                selected = relType == rel,
                onClick = { onRelTypeChange(rel) },
                label = { Text(stringResource(plantProblemRelationshipTypeLabelRes(rel))) },
            )
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        listOf(ProblemSeverity.MINOR, ProblemSeverity.MODERATE, ProblemSeverity.MAJOR).forEach { sev ->
            FilterChip(
                selected = severity == sev,
                onClick = { onSeverityChange(sev) },
                label = { Text(stringResource(problemSeverityLabelRes(sev))) },
            )
        }
    }
}

@Composable
fun SourcesAuthoringSection(
    uiState: PlantEditorUiState,
    onAddSource: (String, String, SourceType, SourceRelationship, String) -> Unit,
    onRemoveSource: (Int) -> Unit,
    onAddExistingSource: (Source) -> Unit = {},
    onUpdateSourceRelationship: (Int, SourceRelationship) -> Unit = { _, _ -> },
    onCreateLibrarySource: (NewSource, (Source) -> Unit) -> Unit = { _, _ -> },
) {
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var showLibraryPicker by rememberSaveable { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        SourcesAuthoringHeader(
            onPickExisting = { showLibraryPicker = true },
            onAddNew = { showAddDialog = true },
        )
        uiState.sourceAttributions.forEachIndexed { index, src ->
            SourceAuthoringItemCard(
                index = index,
                src = src,
                onRemoveSource = { onRemoveSource(index) },
                onUpdateSourceRelationship = { rel -> onUpdateSourceRelationship(index, rel) },
            )
        }
    }

    if (showLibraryPicker) {
        SourcePickerDialog(
            sources = uiState.availableSources,
            selectedSourceId = null,
            onSelectSource = onAddExistingSource,
            onCreateNewSourceAction = { newSrc ->
                onCreateLibrarySource(newSrc) { created -> onAddExistingSource(created) }
            },
            onDismiss = { showLibraryPicker = false },
        )
    }

    if (showAddDialog) {
        AddSourceAttributionDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { title, author, type, rel, url ->
                onAddSource(title, author, type, rel, url)
                showAddDialog = false
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourcesAuthoringHeader(
    onPickExisting: () -> Unit,
    onAddNew: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.plant_editor_sources_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f).padding(end = Spacing.s),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            OutlinedButton(
                onClick = onPickExisting,
                modifier = Modifier.testTag("plant_editor_pick_source_button"),
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.MenuBook,
                    contentDescription = null,
                    modifier = Modifier.padding(end = Spacing.xs),
                )
                Text(stringResource(R.string.plant_editor_pick_existing_source))
            }
            OutlinedButton(
                onClick = onAddNew,
                modifier = Modifier.testTag("plant_editor_add_source_button"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.padding(end = Spacing.xs))
                Text(stringResource(R.string.plant_editor_sources_add))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourceAuthoringItemCard(
    index: Int,
    src: EditableSourceItem,
    onRemoveSource: () -> Unit,
    onUpdateSourceRelationship: (SourceRelationship) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth().testTag("plant_editor_source_item_$index")) {
        Column(modifier = Modifier.fillMaxWidth().padding(Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                    ) {
                        Text(src.title.ifBlank { src.authorOrOrganisation }, style = MaterialTheme.typography.bodyMedium)
                        SourceStatusPill(status = src.status)
                    }
                    Text(
                        text =
                            listOfNotNull(
                                src.authorOrOrganisation.takeIf { it.isNotBlank() && src.title.isNotBlank() },
                                stringResource(sourceTypeLabelRes(src.sourceType)),
                                stringResource(sourceRelationshipLabelRes(src.sourceRelationship)),
                            ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onRemoveSource) {
                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.plant_editor_remove_item))
                }
            }
            if (src.existingSourceId != null) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    listOf(
                        SourceRelationship.DIRECT,
                        SourceRelationship.ADAPTED,
                        SourceRelationship.DERIVED,
                        SourceRelationship.SUMMARISED,
                    ).forEach { rel ->
                        FilterChip(
                            selected = src.sourceRelationship == rel,
                            onClick = { onUpdateSourceRelationship(rel) },
                            label = { Text(stringResource(sourceRelationshipLabelRes(rel))) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AddSourceAttributionDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, SourceType, SourceRelationship, String) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var author by rememberSaveable { mutableStateOf("") }
    var sourceType by rememberSaveable { mutableStateOf(SourceType.USER) }
    var sourceRel by rememberSaveable { mutableStateOf(SourceRelationship.DIRECT) }
    var url by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.plant_editor_sources_add)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.plant_editor_sources_title_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = author,
                    onValueChange = { author = it },
                    label = { Text(stringResource(R.string.plant_editor_sources_author_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                SourceChipPickers(
                    sourceType = sourceType,
                    onSourceTypeChange = { sourceType = it },
                    sourceRel = sourceRel,
                    onSourceRelChange = { sourceRel = it },
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text(stringResource(R.string.plant_editor_sources_url_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank() || author.isNotBlank(),
                onClick = { onConfirm(title, author, sourceType, sourceRel, url) },
            ) {
                Text(stringResource(R.string.form_action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.form_action_cancel)) }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourceChipPickers(
    sourceType: SourceType,
    onSourceTypeChange: (SourceType) -> Unit,
    sourceRel: SourceRelationship,
    onSourceRelChange: (SourceRelationship) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        listOf(SourceType.USER, SourceType.EXTENSION_SERVICE, SourceType.EXPERT, SourceType.RESEARCH, SourceType.COMMUNITY)
            .forEach { st ->
                FilterChip(
                    selected = sourceType == st,
                    onClick = { onSourceTypeChange(st) },
                    label = { Text(stringResource(sourceTypeLabelRes(st))) },
                )
            }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        listOf(SourceRelationship.DIRECT, SourceRelationship.ADAPTED, SourceRelationship.DERIVED, SourceRelationship.SUMMARISED)
            .forEach { sr ->
                FilterChip(
                    selected = sourceRel == sr,
                    onClick = { onSourceRelChange(sr) },
                    label = { Text(stringResource(sourceRelationshipLabelRes(sr))) },
                )
            }
    }
}
