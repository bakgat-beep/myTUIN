package com.mytuin.gardenplanner.ui.plants

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.vocabulary.PlantingStockType
import com.mytuin.gardenplanner.ui.components.labels.plantingStockTypeLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatePlantInstanceScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CreatePlantInstanceViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.saveSuccess) {
        if (uiState.saveSuccess) {
            onNavigateBack()
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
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
        },
    ) { innerPadding ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        } else {
            CreatePlantInstanceContent(
                uiState = uiState,
                callbacks =
                    CreatePlantFormCallbacks(
                        onPlantSelected = viewModel::onPlantSelected,
                        onCultivarSelected = viewModel::onCultivarSelected,
                        onGrowingSpaceSelected = viewModel::onGrowingSpaceSelected,
                        onCoordinateSelected = viewModel::onCoordinateSelected,
                        onClearCoordinate = viewModel::onClearCoordinate,
                        onCustomNameChanged = viewModel::onCustomNameChanged,
                        onQuantityChanged = viewModel::onQuantityChanged,
                        onIsPlantedChanged = viewModel::onIsPlantedChanged,
                        onDateChanged = viewModel::onDateChanged,
                        onStockChanged = viewModel::onStockChanged,
                        onNotesChanged = viewModel::onNotesChanged,
                        onSave = viewModel::savePlantInstance,
                    ),
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}

private data class CreatePlantFormCallbacks(
    val onPlantSelected: (String) -> Unit,
    val onCultivarSelected: (String?) -> Unit,
    val onGrowingSpaceSelected: (String?) -> Unit,
    val onCoordinateSelected: (Double, Double) -> Unit,
    val onClearCoordinate: () -> Unit,
    val onCustomNameChanged: (String) -> Unit,
    val onQuantityChanged: (String) -> Unit,
    val onIsPlantedChanged: (Boolean) -> Unit,
    val onDateChanged: (LocalDate) -> Unit,
    val onStockChanged: (PlantingStockType) -> Unit,
    val onNotesChanged: (String) -> Unit,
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenMargin, vertical = Spacing.m)
                .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        PlantDropdownField(uiState = uiState, onPlantSelected = callbacks.onPlantSelected)
        if (uiState.cultivars.isNotEmpty()) {
            CultivarDropdownField(uiState = uiState, onCultivarSelected = callbacks.onCultivarSelected)
        }
        GrowingSpaceDropdownField(uiState = uiState, onGrowingSpaceSelected = callbacks.onGrowingSpaceSelected)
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
        }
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
        PlantStockSection(selectedStock = uiState.selectedStock, onStockChanged = callbacks.onStockChanged)
        PlantNotesAndSaveSection(uiState = uiState, callbacks = callbacks)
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
    uiState.errorMessage?.let { msg ->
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
private fun PlantDropdownField(
    uiState: CreatePlantInstanceUiState,
    onPlantSelected: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedPlant = uiState.plants.firstOrNull { it.id == uiState.selectedPlantId }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = selectedPlant?.canonicalName ?: stringResource(R.string.create_plant_select_plant_prompt),
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.create_plant_select_plant)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth().testTag("create_plant_select_field"),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            uiState.plants.forEach { plant ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(plant.canonicalName, style = MaterialTheme.typography.bodyLarge)
                            plant.scientificName?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    },
                    onClick = {
                        onPlantSelected(plant.id)
                        expanded = false
                    },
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
    var expanded by remember { mutableStateOf(false) }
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
    var expanded by remember { mutableStateOf(false) }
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
    var showDatePicker by remember { mutableStateOf(false) }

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
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        listOf(PlantingStockType.SEEDLING, PlantingStockType.SEED, PlantingStockType.ESTABLISHED_PLANT).forEach { stock ->
            FilterChip(
                selected = selectedStock == stock,
                onClick = { onStockChanged(stock) },
                label = { Text(stringResource(plantingStockTypeLabelRes(stock))) },
            )
        }
    }
}
