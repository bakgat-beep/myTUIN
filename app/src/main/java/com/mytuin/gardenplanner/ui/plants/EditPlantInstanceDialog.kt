package com.mytuin.gardenplanner.ui.plants

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantingStockType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.ui.components.PlantIconPickerField
import com.mytuin.gardenplanner.ui.components.PlantIconResolver
import com.mytuin.gardenplanner.ui.components.labels.plantingStockTypeLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun EditPlantInstanceDialog(
    instance: PlantInstance,
    availableCultivars: List<Cultivar>,
    isSaving: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        quantityText: String,
        cultivarId: String?,
        isPlanted: Boolean,
        date: LocalDate,
        stock: PlantingStockType?,
        notes: String,
        iconKey: String?,
    ) -> Unit,
    defaultDate: LocalDate = LocalDate.now(ZoneOffset.UTC),
    currentCultivar: Cultivar? = null,
    parentPlantName: String? = null,
    parentPlantFamily: String? = null,
    parentPlantIconKey: String? = null,
) {
    var name by rememberSaveable(instance.id) { mutableStateOf(instance.name.orEmpty()) }
    var quantityText by rememberSaveable(instance.id) { mutableStateOf(instance.quantity?.toString().orEmpty()) }
    var selectedCultivarId by rememberSaveable(instance.id) { mutableStateOf(instance.cultivarId) }
    var isPlanted by rememberSaveable(instance.id) { mutableStateOf(instance.isInitiallyPlanted()) }
    var date by rememberSaveable(instance.id) { mutableStateOf(instance.initialEditableDate(defaultDate)) }
    var selectedStock by rememberSaveable(instance.id) { mutableStateOf(instance.plantingStock) }
    var notes by rememberSaveable(instance.id) { mutableStateOf(instance.notes.orEmpty()) }
    var selectedIconKey by rememberSaveable(instance.id) { mutableStateOf(instance.iconKey) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    val displayedCultivars =
        if (currentCultivar != null && availableCultivars.none { it.id == currentCultivar.id }) {
            listOf(currentCultivar) + availableCultivars
        } else {
            availableCultivars
        }

    if (showDatePicker) {
        EditPlantDatePickerModal(
            initialDate = date,
            onDismiss = { showDatePicker = false },
            onDateSelected = { picked ->
                showDatePicker = false
                date = picked
            },
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.plant_instance_edit_dialog_title)) },
        text = {
            EditPlantInstanceFormBody(
                name = name,
                onNameChange = { name = it },
                quantityText = quantityText,
                onQuantityChange = { quantityText = it },
                availableCultivars = displayedCultivars,
                selectedCultivarId = selectedCultivarId,
                onSelectCultivar = { selectedCultivarId = it },
                isPlanted = isPlanted,
                onIsPlantedChange = { isPlanted = it },
                date = date,
                onPickDate = { showDatePicker = true },
                selectedStock = selectedStock,
                onSelectStock = { selectedStock = it },
                notes = notes,
                onNotesChange = { notes = it },
                selectedIconKey = selectedIconKey,
                onSelectIconKey = { selectedIconKey = it },
                automaticIcon =
                    PlantIconResolver.resolve(
                        plantId = instance.plantId,
                        plantName = name.ifBlank { parentPlantName },
                        canonicalName = parentPlantName,
                        family = parentPlantFamily,
                        plantIconKey = parentPlantIconKey,
                        cultivarIconKey = displayedCultivars.firstOrNull { it.id == selectedCultivarId }?.iconKey,
                    ),
                errorMessage = errorMessage,
            )
        },
        confirmButton = {
            EditPlantSaveButton(
                isSaving = isSaving,
                onClick = { onSave(name, quantityText, selectedCultivarId, isPlanted, date, selectedStock, notes, selectedIconKey) },
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) { Text(stringResource(R.string.form_action_cancel)) }
        },
    )
}

private fun PlantInstance.isInitiallyPlanted(): Boolean =
    plantedDate != null || (plannedDate == null && lifecycle != PlantInstanceLifecycle.PLANNED)

private fun PlantInstance.initialEditableDate(defaultDate: LocalDate): LocalDate = plantedDate?.date ?: plannedDate?.date ?: defaultDate

@Composable
private fun EditPlantSaveButton(
    isSaving: Boolean,
    onClick: () -> Unit,
) {
    TextButton(
        onClick = onClick,
        enabled = !isSaving,
        modifier = Modifier.testTag("edit_plant_save_button"),
    ) {
        if (isSaving) {
            CircularProgressIndicator(modifier = Modifier.size(Spacing.m))
        } else {
            Text(stringResource(R.string.form_action_save))
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun EditPlantInstanceFormBody(
    name: String,
    onNameChange: (String) -> Unit,
    quantityText: String,
    onQuantityChange: (String) -> Unit,
    availableCultivars: List<Cultivar>,
    selectedCultivarId: String?,
    onSelectCultivar: (String?) -> Unit,
    isPlanted: Boolean,
    onIsPlantedChange: (Boolean) -> Unit,
    date: LocalDate,
    onPickDate: () -> Unit,
    selectedStock: PlantingStockType?,
    onSelectStock: (PlantingStockType?) -> Unit,
    notes: String,
    onNotesChange: (String) -> Unit,
    selectedIconKey: String?,
    onSelectIconKey: (String?) -> Unit,
    automaticIcon: com.mytuin.gardenplanner.ui.components.PlantIconKind,
    errorMessage: String?,
) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            label = { Text(stringResource(R.string.create_plant_name_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("edit_plant_name_field"),
        )
        if (availableCultivars.isNotEmpty()) {
            EditCultivarDropdown(availableCultivars, selectedCultivarId, onSelectCultivar)
        }
        OutlinedTextField(
            value = quantityText,
            onValueChange = onQuantityChange,
            label = { Text(stringResource(R.string.create_plant_quantity_label)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("edit_plant_quantity_field"),
        )
        EditTimingAndStockSection(
            isPlanted = isPlanted,
            onIsPlantedChange = onIsPlantedChange,
            date = date,
            onPickDate = onPickDate,
            selectedStock = selectedStock,
            onSelectStock = onSelectStock,
        )
        OutlinedTextField(
            value = notes,
            onValueChange = onNotesChange,
            label = { Text(stringResource(R.string.create_plant_notes_label)) },
            minLines = 2,
            modifier = Modifier.fillMaxWidth().testTag("edit_plant_notes_field"),
        )
        PlantIconPickerField(
            selectedIconKey = selectedIconKey,
            automaticIcon = automaticIcon,
            onSelect = onSelectIconKey,
            inheritedLabel = true,
            testTagPrefix = "edit_plant_icon",
        )
        errorMessage?.let { msg ->
            Text(text = msg, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditTimingAndStockSection(
    isPlanted: Boolean,
    onIsPlantedChange: (Boolean) -> Unit,
    date: LocalDate,
    onPickDate: () -> Unit,
    selectedStock: PlantingStockType?,
    onSelectStock: (PlantingStockType?) -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        FilterChip(
            selected = isPlanted,
            onClick = { onIsPlantedChange(true) },
            label = { Text(stringResource(R.string.create_plant_status_planted)) },
            leadingIcon = if (isPlanted) ({ Icon(Icons.Filled.Check, null) }) else null,
            modifier = Modifier.testTag("edit_plant_status_planted_chip"),
        )
        FilterChip(
            selected = !isPlanted,
            onClick = { onIsPlantedChange(false) },
            label = { Text(stringResource(R.string.create_plant_status_planned)) },
            leadingIcon = if (!isPlanted) ({ Icon(Icons.Filled.Check, null) }) else null,
            modifier = Modifier.testTag("edit_plant_status_planned_chip"),
        )
    }
    OutlinedButton(
        onClick = onPickDate,
        modifier = Modifier.fillMaxWidth().testTag("edit_plant_date_button"),
    ) {
        Icon(Icons.Filled.CalendarToday, contentDescription = null, modifier = Modifier.padding(end = Spacing.xs))
        Text("${stringResource(R.string.create_plant_date_label)}: $date")
    }
    Text(text = stringResource(R.string.create_plant_stock_label), style = MaterialTheme.typography.labelMedium)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        PlantingStockType.entries.filter { it != PlantingStockType.UNKNOWN }.forEach { stock ->
            FilterChip(
                selected = selectedStock == stock,
                onClick = { onSelectStock(if (selectedStock == stock) null else stock) },
                label = { Text(stringResource(plantingStockTypeLabelRes(stock))) },
                modifier = Modifier.testTag("edit_plant_stock_${stock.id}"),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditCultivarDropdown(
    cultivars: List<Cultivar>,
    selectedCultivarId: String?,
    onSelectCultivar: (String?) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val selected = cultivars.firstOrNull { it.id == selectedCultivarId }
    val selectedLabel =
        selected?.let { cultivarLabel(it) } ?: stringResource(R.string.create_plant_cultivar_none)
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }, modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.create_plant_cultivar_label)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth().testTag("edit_plant_cultivar_field"),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.create_plant_cultivar_none)) },
                onClick = {
                    onSelectCultivar(null)
                    expanded = false
                },
            )
            cultivars.forEach { cultivar ->
                DropdownMenuItem(
                    text = { Text(cultivarLabel(cultivar)) },
                    onClick = {
                        onSelectCultivar(cultivar.id)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun cultivarLabel(cultivar: Cultivar): String =
    if (cultivar.status == RecordStatus.ARCHIVED) {
        stringResource(R.string.cultivar_archived_suffix_format, cultivar.name)
    } else {
        cultivar.name
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditPlantDatePickerModal(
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
                    onDateSelected(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                },
                modifier = Modifier.testTag("edit_plant_date_confirm"),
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
