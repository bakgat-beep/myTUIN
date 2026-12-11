package com.mytuin.gardenplanner.ui.planner

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.PlanRecurrence
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.ui.components.labels.activityTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.planningPriorityLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun CreatePlanDialog(
    spaces: List<GrowingSpace>,
    plants: List<Plant>,
    initialSpaceId: String?,
    onDismiss: () -> Unit,
    onConfirm: (
        planType: ActivityType,
        notes: String,
        targetSpaceIds: List<String>,
        targetPlantIds: List<String>,
        priority: PlanningPriority,
        plannedStart: KnownDate?,
        recurrence: PlanRecurrence?,
    ) -> Unit,
    defaultDate: LocalDate = LocalDate.now(ZoneOffset.UTC),
) {
    val formState = remember(initialSpaceId) { CreatePlanFormState(initialSpaceId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.planner_new_plan_title)) },
        text = {
            CreatePlanFormContent(
                spaces = spaces,
                plants = plants,
                formState = formState,
                defaultDate = defaultDate,
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(
                        formState.selectedType,
                        formState.notes,
                        formState.selectedSpaceIds.toList(),
                        formState.selectedPlantIds.toList(),
                        formState.selectedPriority,
                        formState.plannedDate?.let { KnownDate(date = it) },
                        formState.selectedRecurrence,
                    )
                },
                modifier = Modifier.testTag("save_plan_button"),
            ) {
                Text(stringResource(R.string.form_action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.form_action_cancel))
            }
        },
    )
}

private class CreatePlanFormState(
    initialSpaceId: String?,
) {
    var selectedType by mutableStateOf(ActivityType.PLANTING)
    var selectedSpaceIds by mutableStateOf(setOfNotNull(initialSpaceId))
    var selectedPlantIds by mutableStateOf(emptySet<String>())
    var selectedPriority by mutableStateOf(PlanningPriority.NORMAL)
    var plannedDate by mutableStateOf<LocalDate?>(null)
    var selectedRecurrence by mutableStateOf<PlanRecurrence?>(null)
    var notes by mutableStateOf("")

    fun toggleSpace(id: String) {
        selectedSpaceIds = if (id in selectedSpaceIds) selectedSpaceIds - id else selectedSpaceIds + id
    }

    fun togglePlant(id: String) {
        selectedPlantIds = if (id in selectedPlantIds) selectedPlantIds - id else selectedPlantIds + id
    }
}

@Composable
private fun CreatePlanFormContent(
    spaces: List<GrowingSpace>,
    plants: List<Plant>,
    formState: CreatePlanFormState,
    defaultDate: LocalDate,
) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        Text(stringResource(R.string.planner_plan_type_label), style = MaterialTheme.typography.labelMedium)
        PlanTypeSelector(selectedType = formState.selectedType, onSelect = { formState.selectedType = it })
        if (spaces.isNotEmpty()) {
            Text(stringResource(R.string.quick_log_target_space_optional), style = MaterialTheme.typography.labelMedium)
            SpaceMultiChipRow(
                spaces = spaces,
                selectedSpaceIds = formState.selectedSpaceIds,
                onToggle = formState::toggleSpace,
                onClear = { formState.selectedSpaceIds = emptySet() },
            )
        }
        if (plants.isNotEmpty()) {
            Text(stringResource(R.string.quick_log_target_plant), style = MaterialTheme.typography.labelMedium)
            PlantMultiChipRow(
                plants = plants,
                selectedPlantIds = formState.selectedPlantIds,
                onToggle = formState::togglePlant,
                onClear = { formState.selectedPlantIds = emptySet() },
            )
        }
        PlannedDateSelectorRow(
            plannedDate = formState.plannedDate,
            defaultDate = defaultDate,
            onSelectDate = { formState.plannedDate = it },
        )
        Text(stringResource(R.string.planner_priority_label), style = MaterialTheme.typography.labelMedium)
        PriorityChipRow(selectedPriority = formState.selectedPriority, onSelect = { formState.selectedPriority = it })
        Text(stringResource(R.string.planner_recurrence_label), style = MaterialTheme.typography.labelMedium)
        RecurrenceChipRow(
            selectedRecurrence = formState.selectedRecurrence,
            onSelect = { formState.selectedRecurrence = it },
        )
        OutlinedTextField(
            value = formState.notes,
            onValueChange = { formState.notes = it },
            label = { Text(stringResource(R.string.quick_log_notes_label)) },
            modifier = Modifier.fillMaxWidth().testTag("create_plan_notes_input"),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlannedDateSelectorRow(
    plannedDate: LocalDate?,
    defaultDate: LocalDate,
    onSelectDate: (LocalDate?) -> Unit,
) {
    var showPicker by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(stringResource(R.string.planner_planned_date_label), style = MaterialTheme.typography.labelMedium)
            Text(
                text = plannedDate?.toString() ?: stringResource(R.string.planner_planned_date_unset),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            if (plannedDate != null) {
                TextButton(onClick = { onSelectDate(null) }) {
                    Text(stringResource(R.string.location_clear_selection))
                }
            }
            OutlinedButton(
                onClick = { showPicker = true },
                modifier = Modifier.testTag("create_plan_date_button"),
            ) {
                Text(stringResource(R.string.quick_log_date_change))
            }
        }
    }
    if (showPicker) {
        val initialMillis = (plannedDate ?: defaultDate).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            onSelectDate(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                        }
                        showPicker = false
                    },
                ) { Text(stringResource(R.string.form_action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text(stringResource(R.string.form_action_cancel)) }
            },
        ) {
            DatePicker(state = state)
        }
    }
}

@Composable
private fun PlanTypeSelector(
    selectedType: ActivityType,
    onSelect: (ActivityType) -> Unit,
) {
    val types =
        listOf(
            ActivityType.PLANTING,
            ActivityType.WATERING,
            ActivityType.FEEDING,
            ActivityType.SOIL_WORK,
            ActivityType.PRUNING,
            ActivityType.MAINTENANCE,
        )
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        types.forEach { type ->
            FilterChip(
                selected = selectedType == type,
                onClick = { onSelect(type) },
                label = { Text(stringResource(activityTypeLabelRes(type))) },
            )
        }
    }
}

@Composable
private fun SpaceMultiChipRow(
    spaces: List<GrowingSpace>,
    selectedSpaceIds: Set<String>,
    onToggle: (String) -> Unit,
    onClear: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        FilterChip(
            selected = selectedSpaceIds.isEmpty(),
            onClick = onClear,
            label = { Text(stringResource(R.string.common_none)) },
        )
        spaces.forEach { space ->
            FilterChip(
                selected = space.id in selectedSpaceIds,
                onClick = { onToggle(space.id) },
                label = { Text(space.name) },
            )
        }
    }
}

@Composable
private fun PlantMultiChipRow(
    plants: List<Plant>,
    selectedPlantIds: Set<String>,
    onToggle: (String) -> Unit,
    onClear: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        FilterChip(
            selected = selectedPlantIds.isEmpty(),
            onClick = onClear,
            label = { Text(stringResource(R.string.common_none)) },
        )
        plants.forEach { plant ->
            FilterChip(
                selected = plant.id in selectedPlantIds,
                onClick = { onToggle(plant.id) },
                label = { Text(plant.canonicalName) },
            )
        }
    }
}

@Composable
private fun PriorityChipRow(
    selectedPriority: PlanningPriority,
    onSelect: (PlanningPriority) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        PlanningPriority.entries.forEach { priority ->
            FilterChip(
                selected = selectedPriority == priority,
                onClick = { onSelect(priority) },
                label = { Text(stringResource(planningPriorityLabelRes(priority))) },
            )
        }
    }
}

@Composable
private fun RecurrenceChipRow(
    selectedRecurrence: PlanRecurrence?,
    onSelect: (PlanRecurrence?) -> Unit,
) {
    val options =
        listOf(
            null to R.string.plan_recurrence_none,
            PlanRecurrence.WEEKLY to R.string.plan_recurrence_weekly,
            PlanRecurrence.FORTNIGHTLY to R.string.plan_recurrence_fortnightly,
            PlanRecurrence.MONTHLY to R.string.plan_recurrence_monthly,
            PlanRecurrence.SEASONAL to R.string.plan_recurrence_seasonal,
        )
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        options.forEach { (recurrence, labelRes) ->
            FilterChip(
                selected = selectedRecurrence == recurrence,
                onClick = { onSelect(recurrence) },
                label = { Text(stringResource(labelRes)) },
                modifier = Modifier.testTag("create_plan_recurrence_${recurrence?.id ?: "none"}"),
            )
        }
    }
}
