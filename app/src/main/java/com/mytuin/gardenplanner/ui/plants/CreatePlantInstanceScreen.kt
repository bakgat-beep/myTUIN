package com.mytuin.gardenplanner.ui.plants

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.garden.BedCapacitySummary
import com.mytuin.gardenplanner.domain.garden.CropFitEstimate
import com.mytuin.gardenplanner.domain.garden.OccupancyStatus
import com.mytuin.gardenplanner.domain.garden.PlantSpacingSpec
import com.mytuin.gardenplanner.domain.garden.SpacingResolutionSource
import com.mytuin.gardenplanner.domain.vocabulary.PlantingStockType
import com.mytuin.gardenplanner.ui.components.CapacityProgressBar
import com.mytuin.gardenplanner.ui.components.DiscardChangesDialog
import com.mytuin.gardenplanner.ui.components.PlantIconPickerField
import com.mytuin.gardenplanner.ui.components.PlantIconResolver
import com.mytuin.gardenplanner.ui.components.labels.plantingStockTypeLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing
import com.mytuin.gardenplanner.ui.theme.TouchTarget
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatePlantInstanceScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CreatePlantInstanceViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
    var initialSnapshot by rememberSaveable(stateSaver = CreatePlantSnapshotSaver) {
        mutableStateOf<CreatePlantSnapshot?>(null)
    }
    LaunchedEffect(uiState.isLoading) {
        if (!uiState.isLoading && initialSnapshot == null) {
            initialSnapshot = CreatePlantSnapshot.from(uiState)
        }
    }
    val isDirty = uiState.hasUnsavedDraftEdits(initialSnapshot)
    val requestBack = { if (isDirty) showDiscardDialog = true else onNavigateBack() }
    BackHandler(enabled = isDirty) { showDiscardDialog = true }
    LaunchedEffect(uiState.saveSuccess) { if (uiState.saveSuccess) onNavigateBack() }

    if (showDiscardDialog) {
        DiscardChangesDialog(
            onConfirmDiscard = {
                showDiscardDialog = false
                onNavigateBack()
            },
            onDismiss = { showDiscardDialog = false },
        )
    }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        containerColor = Color.Transparent,
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = { CreatePlantInstanceTopBar(onNavigateBack = requestBack, scrollBehavior = scrollBehavior) },
    ) { innerPadding ->
        CreatePlantInstanceScaffoldBody(
            uiState = uiState,
            viewModel = viewModel,
            modifier = Modifier.padding(innerPadding),
        )
    }
}

private data class CreatePlantSnapshot(
    val gardenId: String?,
    val plantId: String?,
    val cultivarId: String?,
    val spaceId: String?,
    val coordX: Double?,
    val coordY: Double?,
    val isPlanted: Boolean,
    val dateEpochDay: Long,
) {
    companion object {
        fun from(state: CreatePlantInstanceUiState): CreatePlantSnapshot =
            CreatePlantSnapshot(
                gardenId = state.selectedGardenId,
                plantId = state.selectedPlantId,
                cultivarId = state.selectedCultivarId,
                spaceId = state.selectedGrowingSpaceId,
                coordX = state.coordX,
                coordY = state.coordY,
                isPlanted = state.isPlanted,
                dateEpochDay = state.date.toEpochDay(),
            )
    }
}

private val CreatePlantSnapshotSaver =
    androidx.compose.runtime.saveable.listSaver<CreatePlantSnapshot?, String>(
        save = { snap ->
            if (snap == null) {
                emptyList()
            } else {
                listOf(
                    snap.gardenId.orEmpty(),
                    snap.plantId.orEmpty(),
                    snap.cultivarId.orEmpty(),
                    snap.spaceId.orEmpty(),
                    snap.coordX?.toString().orEmpty(),
                    snap.coordY?.toString().orEmpty(),
                    snap.isPlanted.toString(),
                    snap.dateEpochDay.toString(),
                )
            }
        },
        restore = { list ->
            if (list.isEmpty()) {
                null
            } else {
                CreatePlantSnapshot(
                    gardenId = list[0].ifEmpty { null },
                    plantId = list[1].ifEmpty { null },
                    cultivarId = list[2].ifEmpty { null },
                    spaceId = list[3].ifEmpty { null },
                    coordX = list[4].toDoubleOrNull(),
                    coordY = list[5].toDoubleOrNull(),
                    isPlanted = list[6].toBooleanStrictOrNull() ?: true,
                    dateEpochDay = list[7].toLongOrNull() ?: LocalDate.EPOCH.toEpochDay(),
                )
            }
        },
    )

private fun CreatePlantInstanceUiState.hasUnsavedDraftEdits(initial: CreatePlantSnapshot?): Boolean {
    if (isLoading || saveSuccess) return false
    val textOrOptionChanged =
        customName.isNotBlank() ||
            notes.isNotBlank() ||
            quantity != "1" ||
            selectedStock != PlantingStockType.SEEDLING ||
            iconKey != null
    if (textOrOptionChanged) return true
    val baseline = initial ?: return false
    return selectedGardenId != baseline.gardenId ||
        selectedPlantId != baseline.plantId ||
        selectedCultivarId != baseline.cultivarId ||
        selectedGrowingSpaceId != baseline.spaceId ||
        coordX != baseline.coordX ||
        coordY != baseline.coordY ||
        isPlanted != baseline.isPlanted ||
        date.toEpochDay() != baseline.dateEpochDay
}

@Composable
private fun CreatePlantInstanceScaffoldBody(
    uiState: CreatePlantInstanceUiState,
    viewModel: CreatePlantInstanceViewModel,
    modifier: Modifier = Modifier,
) {
    if (uiState.isLoading) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    } else {
        CreatePlantInstanceContent(
            uiState = uiState,
            callbacks =
                CreatePlantFormCallbacks(
                    onGardenSelected = viewModel::onGardenSelected,
                    onPlantSelected = viewModel::onPlantSelected,
                    onCultivarSelected = viewModel::onCultivarSelected,
                    onGrowingSpaceSelected = viewModel::onGrowingSpaceSelected,
                    onCoordinateSelected = viewModel::onCoordinateSelected,
                    onClearCoordinate = viewModel::onClearCoordinate,
                    onCustomNameChanged = viewModel::onCustomNameChanged,
                    onQuantityChanged = viewModel::onQuantityChanged,
                    onUseRecommendedQuantity = viewModel::onUseRecommendedQuantity,
                    onIsPlantedChanged = viewModel::onIsPlantedChanged,
                    onDateChanged = viewModel::onDateChanged,
                    onStockChanged = viewModel::onStockChanged,
                    onNotesChanged = viewModel::onNotesChanged,
                    onIconKeyChanged = viewModel::onIconKeyChanged,
                    onSave = viewModel::savePlantInstance,
                ),
            modifier = modifier,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreatePlantInstanceTopBar(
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
        title = { Text(stringResource(R.string.create_plant_title)) },
        navigationIcon = {
            IconButton(
                onClick = onNavigateBack,
                modifier = Modifier.testTag("create_plant_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back_action),
                )
            }
        },
    )
}

private data class CreatePlantFormCallbacks(
    val onGardenSelected: (String) -> Unit,
    val onPlantSelected: (String) -> Unit,
    val onCultivarSelected: (String?) -> Unit,
    val onGrowingSpaceSelected: (String?) -> Unit,
    val onCoordinateSelected: (Double, Double) -> Unit,
    val onClearCoordinate: () -> Unit,
    val onCustomNameChanged: (String) -> Unit,
    val onQuantityChanged: (String) -> Unit,
    val onUseRecommendedQuantity: (Int) -> Unit,
    val onIsPlantedChanged: (Boolean) -> Unit,
    val onDateChanged: (LocalDate) -> Unit,
    val onStockChanged: (PlantingStockType) -> Unit,
    val onNotesChanged: (String) -> Unit,
    val onIconKeyChanged: (String?) -> Unit,
    val onSave: () -> Unit,
)

@Composable
private fun CreatePlantInstanceContent(
    uiState: CreatePlantInstanceUiState,
    callbacks: CreatePlantFormCallbacks,
    modifier: Modifier = Modifier,
) {
    val selectedSpace = uiState.growingSpaces.firstOrNull { it.id == uiState.selectedGrowingSpaceId }
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenMargin, vertical = Spacing.m)
                .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        if (uiState.gardens.size > 1) {
            GardenDropdownField(uiState = uiState, onGardenSelected = callbacks.onGardenSelected)
        }
        PlantDropdownField(uiState = uiState, onPlantSelected = callbacks.onPlantSelected)
        if (uiState.cultivars.isNotEmpty()) {
            CultivarDropdownField(uiState = uiState, onCultivarSelected = callbacks.onCultivarSelected)
        }
        CreatePlantInstanceSpaceAndGuide(
            uiState = uiState,
            selectedSpace = selectedSpace,
            callbacks = callbacks,
        )
        PlantTimingSection(
            isPlanted = uiState.isPlanted,
            date = uiState.date,
            onIsPlantedChanged = callbacks.onIsPlantedChanged,
            onDateChanged = callbacks.onDateChanged,
        )
        OutlinedTextField(
            value = uiState.quantity,
            onValueChange = callbacks.onQuantityChanged,
            label = { Text(stringResource(R.string.create_plant_quantity_label)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().testTag("create_plant_quantity_field"),
            singleLine = true,
        )
        OutlinedTextField(
            value = uiState.customName,
            onValueChange = callbacks.onCustomNameChanged,
            label = { Text(stringResource(R.string.create_plant_name_label)) },
            modifier = Modifier.fillMaxWidth().testTag("create_plant_custom_name_field"),
            singleLine = true,
        )
        val selectedPlant = uiState.plants.firstOrNull { it.id == uiState.selectedPlantId }
        PlantIconPickerField(
            selectedIconKey = uiState.iconKey,
            automaticIcon =
                PlantIconResolver.resolve(
                    plantId = selectedPlant?.id,
                    plantName = uiState.customName.ifBlank { selectedPlant?.canonicalName },
                    canonicalName = selectedPlant?.canonicalName,
                    family = selectedPlant?.family,
                    plantIconKey = selectedPlant?.iconKey,
                    cultivarIconKey = uiState.cultivars.firstOrNull { it.id == uiState.selectedCultivarId }?.iconKey,
                ),
            onSelect = callbacks.onIconKeyChanged,
            inheritedLabel = true,
            testTagPrefix = "create_plant_icon",
        )
        PlantStockSection(selectedStock = uiState.selectedStock, onStockChanged = callbacks.onStockChanged)
        PlantNotesAndSaveSection(uiState = uiState, callbacks = callbacks)
    }
}

@Composable
private fun CreatePlantInstanceSpaceAndGuide(
    uiState: CreatePlantInstanceUiState,
    selectedSpace: com.mytuin.gardenplanner.domain.model.garden.GrowingSpace?,
    callbacks: CreatePlantFormCallbacks,
) {
    GrowingSpaceDropdownField(uiState = uiState, onGrowingSpaceSelected = callbacks.onGrowingSpaceSelected)
    uiState.selectedPlantSpacingSpec?.let { spec ->
        SpacingAndFitGuideCard(
            spec = spec,
            capacity = uiState.selectedSpaceCapacity,
            fitEstimate = uiState.selectedCropFit,
            unitSystem = uiState.unitSystem,
            onUseRecommendedQuantity = callbacks.onUseRecommendedQuantity,
        )
    }
    if (selectedSpace != null && selectedSpace.geometry != null) {
        BedLocationPickerCard(
            space = selectedSpace,
            existingPlantsInSpace = uiState.existingInstances.filter { it.growingSpaceId == selectedSpace.id },
            coordX = uiState.coordX,
            coordY = uiState.coordY,
            onCoordinateSelected = callbacks.onCoordinateSelected,
            onClearCoordinate = callbacks.onClearCoordinate,
            unitSystem = uiState.unitSystem,
        )
    } else if (uiState.coordX != null && uiState.coordY != null) {
        val spotText =
            if (uiState.unitSystem == UnitSystem.METRIC) {
                stringResource(R.string.plant_instance_coordinates_format, uiState.coordX, uiState.coordY)
            } else {
                val dx = "%.2f".format(Locale.US, UnitConverter.lengthToDisplay(uiState.coordX, uiState.unitSystem))
                val dy = "%.2f".format(Locale.US, UnitConverter.lengthToDisplay(uiState.coordY, uiState.unitSystem))
                stringResource(R.string.plant_instance_coordinates_imperial_format, dx, dy)
            }
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = Spacing.xs)
                    .testTag("create_plant_detached_coords_row"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = spotText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(
                onClick = callbacks.onClearCoordinate,
                modifier = Modifier.testTag("create_plant_clear_detached_coords"),
            ) {
                Text(stringResource(R.string.create_plant_coordinates_clear))
            }
        }
    }
}

@Composable
private fun PlantNotesAndSaveSection(
    uiState: CreatePlantInstanceUiState,
    callbacks: CreatePlantFormCallbacks,
) {
    OutlinedTextField(
        value = uiState.notes,
        onValueChange = callbacks.onNotesChanged,
        label = { Text(stringResource(R.string.create_plant_notes_label)) },
        modifier = Modifier.fillMaxWidth().testTag("create_plant_notes_field"),
        minLines = 2,
    )
    val resolvedError = uiState.errorMessage ?: uiState.errorRes?.let { stringResource(it) }
    resolvedError?.let { msg ->
        Text(text = msg, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
    Button(
        onClick = callbacks.onSave,
        enabled = !uiState.isSaving && uiState.selectedPlantId != null,
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.m).testTag("create_plant_save_button"),
    ) {
        Text(stringResource(R.string.create_plant_save_button))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GardenDropdownField(
    uiState: CreatePlantInstanceUiState,
    onGardenSelected: (String) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val selectedGarden = uiState.gardens.firstOrNull { it.id == uiState.selectedGardenId }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = selectedGarden?.name.orEmpty(),
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.create_plant_garden_label)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth().testTag("create_plant_garden_field"),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            uiState.gardens.forEach { garden ->
                DropdownMenuItem(
                    text = { Text(garden.name) },
                    onClick = {
                        onGardenSelected(garden.id)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun PlantDropdownField(
    uiState: CreatePlantInstanceUiState,
    onPlantSelected: (String) -> Unit,
) {
    var showPicker by rememberSaveable { mutableStateOf(false) }
    val selectedPlant = uiState.plants.firstOrNull { it.id == uiState.selectedPlantId }
    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = selectedPlant?.canonicalName ?: stringResource(R.string.create_plant_select_plant_prompt),
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.create_plant_select_plant)) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
            modifier = Modifier.fillMaxWidth().testTag("create_plant_select_field"),
        )
        Box(
            modifier =
                Modifier
                    .matchParentSize()
                    .clickable { showPicker = true }
                    .testTag("create_plant_select_trigger"),
        )
    }

    if (showPicker) {
        CreatePlantSearchablePickerDialog(
            plants = uiState.plants,
            selectedPlantId = uiState.selectedPlantId,
            onDismiss = { showPicker = false },
            onSelectPlant = { plant ->
                onPlantSelected(plant.id)
                showPicker = false
            },
        )
    }
}

@Composable
private fun CreatePlantSearchablePickerDialog(
    plants: List<com.mytuin.gardenplanner.domain.model.plant.Plant>,
    selectedPlantId: String?,
    onDismiss: () -> Unit,
    onSelectPlant: (com.mytuin.gardenplanner.domain.model.plant.Plant) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val filtered =
        remember(query, plants) {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) {
                plants
            } else {
                plants.filter { plant ->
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
                    modifier = Modifier.fillMaxWidth().testTag("create_plant_picker_search_input"),
                )
                if (filtered.isEmpty()) {
                    Text(
                        text = stringResource(R.string.plant_picker_empty_results),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
                        items(filtered, key = { it.id }) { plant ->
                            CreatePlantPickerRow(
                                plant = plant,
                                selected = plant.id == selectedPlantId,
                                onSelect = { onSelectPlant(plant) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.form_action_cancel)) }
        },
    )
}

@Composable
private fun CreatePlantPickerRow(
    plant: com.mytuin.gardenplanner.domain.model.plant.Plant,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = TouchTarget.minimum)
                .clickable(onClick = onSelect)
                .testTag("create_plant_picker_option_${plant.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = plant.canonicalName, style = MaterialTheme.typography.bodyLarge)
            plant.scientificName?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CultivarDropdownField(
    uiState: CreatePlantInstanceUiState,
    onCultivarSelected: (String?) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val selectedCultivar = uiState.cultivars.firstOrNull { it.id == uiState.selectedCultivarId }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = selectedCultivar?.name ?: stringResource(R.string.create_plant_cultivar_none),
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.create_plant_cultivar_label)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth().testTag("create_plant_cultivar_field"),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.create_plant_cultivar_none)) },
                onClick = {
                    onCultivarSelected(null)
                    expanded = false
                },
            )
            uiState.cultivars.forEach { cultivar ->
                DropdownMenuItem(
                    text = { Text(cultivar.name) },
                    onClick = {
                        onCultivarSelected(cultivar.id)
                        expanded = false
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GrowingSpaceDropdownField(
    uiState: CreatePlantInstanceUiState,
    onGrowingSpaceSelected: (String?) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val selectedSpace = uiState.growingSpaces.firstOrNull { it.id == uiState.selectedGrowingSpaceId }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = selectedSpace?.name ?: stringResource(R.string.create_plant_location_none),
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.create_plant_location_label)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth().testTag("create_plant_location_field"),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.create_plant_location_none)) },
                onClick = {
                    onGrowingSpaceSelected(null)
                    expanded = false
                },
            )
            uiState.growingSpaces.forEach { space ->
                DropdownMenuItem(
                    text = { Text(space.name) },
                    onClick = {
                        onGrowingSpaceSelected(space.id)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun PlantTimingSection(
    isPlanted: Boolean,
    date: LocalDate,
    onIsPlantedChanged: (Boolean) -> Unit,
    onDateChanged: (LocalDate) -> Unit,
) {
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    Text(
        text = stringResource(R.string.create_plant_timing_label),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        FilterChip(
            selected = isPlanted,
            onClick = { onIsPlantedChanged(true) },
            label = { Text(stringResource(R.string.create_plant_status_planted)) },
            leadingIcon = if (isPlanted) ({ Icon(Icons.Filled.Check, null) }) else null,
            modifier = Modifier.testTag("status_planted_chip"),
        )
        FilterChip(
            selected = !isPlanted,
            onClick = { onIsPlantedChanged(false) },
            label = { Text(stringResource(R.string.create_plant_status_planned)) },
            leadingIcon = if (!isPlanted) ({ Icon(Icons.Filled.Check, null) }) else null,
            modifier = Modifier.testTag("status_planned_chip"),
        )
    }
    OutlinedButton(
        onClick = { showDatePicker = true },
        modifier = Modifier.fillMaxWidth().testTag("create_plant_date_button"),
    ) {
        Icon(Icons.Filled.CalendarToday, contentDescription = null, modifier = Modifier.padding(end = Spacing.xs))
        Text("${stringResource(R.string.create_plant_date_label)}: $date")
    }
    if (showDatePicker) {
        PlantDatePickerModal(
            initialDate = date,
            onDismiss = { showDatePicker = false },
            onDateSelected = { selected ->
                showDatePicker = false
                onDateChanged(selected)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlantDatePickerModal(
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onDateSelected: (LocalDate) -> Unit,
) {
    val initialMillis = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = pickerState.selectedDateMillis ?: initialMillis
                    val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                    onDateSelected(picked)
                },
                modifier = Modifier.testTag("create_plant_date_confirm"),
            ) {
                Text(stringResource(R.string.form_action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.form_action_cancel))
            }
        },
    ) {
        DatePicker(state = pickerState)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlantStockSection(
    selectedStock: PlantingStockType,
    onStockChanged: (PlantingStockType) -> Unit,
) {
    Text(
        text = stringResource(R.string.create_plant_stock_label),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        PlantingStockType.entries.filter { it != PlantingStockType.UNKNOWN }.forEach { stock ->
            FilterChip(
                selected = selectedStock == stock,
                onClick = { onStockChanged(stock) },
                label = { Text(stringResource(plantingStockTypeLabelRes(stock))) },
                modifier = Modifier.testTag("create_plant_stock_${stock.id}"),
            )
        }
    }
}

private const val PERCENT_SCALE_F = 100f
private const val OVER_CAPACITY_PCT = 100.01

@Composable
private fun SpacingAndFitGuideCard(
    spec: PlantSpacingSpec,
    capacity: BedCapacitySummary?,
    fitEstimate: CropFitEstimate?,
    unitSystem: UnitSystem,
    onUseRecommendedQuantity: (Int) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("create_plant_spacing_fit_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.GridView,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.create_plant_spacing_guide_title),
                    style = MaterialTheme.typography.titleSmall,
                )
            }

            val spacingFormatted = UnitConverter.formatSpacingCm(spec.spacingCm, unitSystem)
            val isGenericFallback = spec.resolutionSource == SpacingResolutionSource.DEFAULT_FALLBACK
            val estSuffix =
                when {
                    isGenericFallback -> " (${stringResource(R.string.bed_capacity_source_default_fallback)})"
                    spec.isEstimatedFallback -> " (${stringResource(R.string.bed_capacity_estimated_spacing_short)})"
                    else -> ""
                }
            val rowSuffix =
                spec.rowSpacingCm
                    ?.let { rowCm ->
                        " · ${stringResource(R.string.create_plant_row_spacing_format, UnitConverter.formatSpacingCm(rowCm, unitSystem))}"
                    }.orEmpty()
            Text(
                text = "${stringResource(R.string.create_plant_spacing_value_format, spacingFormatted)}$estSuffix$rowSuffix",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = if (isGenericFallback) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
            if (isGenericFallback) {
                Text(
                    text = stringResource(R.string.bed_capacity_generic_fallback_warning),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (capacity != null && fitEstimate != null) {
                SpacingFitBedMetrics(
                    capacity = capacity,
                    fitEstimate = fitEstimate,
                    onUseRecommendedQuantity = onUseRecommendedQuantity,
                )
            }
        }
    }
}

@Composable
private fun SpacingFitBedMetrics(
    capacity: BedCapacitySummary,
    fitEstimate: CropFitEstimate,
    onUseRecommendedQuantity: (Int) -> Unit,
) {
    val bedArea = capacity.dimensions.areaSquareMetres
    if (bedArea == null || bedArea <= 0.0) {
        Text(
            text = stringResource(R.string.create_plant_space_no_dimensions_hint, capacity.spaceName),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }

    val activeFrac = ((capacity.activeUtilizationPercent ?: 0.0) / PERCENT_SCALE_F).toFloat()
    val plannedFrac = ((capacity.plannedUtilizationPercent ?: 0.0) / PERCENT_SCALE_F).toFloat()
    val candFrac = ((fitEstimate.selectedQuantityUsagePercent ?: 0.0) / PERCENT_SCALE_F).toFloat()
    val projectedPct = fitEstimate.projectedTotalUtilizationPercent ?: 0.0
    val isProjectedOver = projectedPct > OVER_CAPACITY_PCT || capacity.status == OccupancyStatus.OVERCROWDED
    val remainingFit = fitEstimate.additionalFitRemaining ?: 0

    CapacityProgressBar(
        activeFraction = activeFrac,
        plannedFraction = plannedFrac,
        candidateFraction = candFrac,
        isOvercrowded = isProjectedOver,
        modifier = Modifier.testTag("create_plant_capacity_bar"),
    )
    SpacingFitSummaryLines(
        spaceName = capacity.spaceName,
        fitEstimate = fitEstimate,
        remainingFit = remainingFit,
        projectedPct = projectedPct,
        isProjectedOver = isProjectedOver,
    )
    SpacingFitWarningAndAction(
        fitEstimate = fitEstimate,
        remainingFit = remainingFit,
        onUseRecommendedQuantity = onUseRecommendedQuantity,
    )
}

@Composable
private fun SpacingFitSummaryLines(
    spaceName: String,
    fitEstimate: CropFitEstimate,
    remainingFit: Int,
    projectedPct: Double,
    isProjectedOver: Boolean,
) {
    val maxFit = fitEstimate.maxInEmptyBed ?: 0
    val grid = fitEstimate.gridLayout
    val maxSummary =
        when {
            maxFit <= 0 -> stringResource(R.string.bed_capacity_fit_none)
            grid != null -> stringResource(R.string.bed_capacity_fit_grid_format, maxFit, grid.rows, grid.plantsPerRow)
            else -> stringResource(R.string.create_plant_max_fit_format, maxFit)
        }
    Text(
        text = stringResource(R.string.create_plant_bed_capacity_line_format, spaceName, maxSummary),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    fitEstimate.hexFitInEmptyBed?.let { hexCount ->
        Text(
            text = stringResource(R.string.create_plant_staggered_fit_hint_format, hexCount),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    val projectedPctInt = kotlin.math.round(projectedPct).toInt()
    val remainingText =
        if (remainingFit > 0) {
            stringResource(R.string.create_plant_remaining_fit_format, remainingFit, projectedPctInt)
        } else {
            stringResource(R.string.create_plant_bed_full_format, projectedPctInt)
        }
    Text(
        text = remainingText,
        style = MaterialTheme.typography.labelMedium,
        color = if (isProjectedOver) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun SpacingFitWarningAndAction(
    fitEstimate: CropFitEstimate,
    remainingFit: Int,
    onUseRecommendedQuantity: (Int) -> Unit,
) {
    if (fitEstimate.selectedQuantityFits == false) {
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth().testTag("create_plant_overcrowded_warning"),
        ) {
            Row(
                modifier = Modifier.padding(Spacing.s),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                )
                Text(
                    text =
                        stringResource(
                            R.string.create_plant_exceeds_capacity_warning,
                            fitEstimate.candidateQuantity,
                            remainingFit,
                        ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
    }

    if (remainingFit > 0 && fitEstimate.candidateQuantity != remainingFit) {
        AssistChip(
            onClick = { onUseRecommendedQuantity(remainingFit) },
            label = { Text(stringResource(R.string.create_plant_fill_remaining_action, remainingFit)) },
            modifier = Modifier.testTag("create_plant_fill_remaining_chip"),
        )
    }
}
