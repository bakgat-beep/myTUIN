package com.mytuin.gardenplanner.ui.planner

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.DialogProperties
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.PlanRecurrence
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.ui.components.DateFormatters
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
        recurrenceIntervalDays: Int?,
        recurrenceDaysOfWeek: Int?,
    ) -> Unit,
    defaultDate: LocalDate = LocalDate.now(ZoneOffset.UTC),
    isSaving: Boolean = false,
) {
    val formState =
        rememberSaveable(saver = CreatePlanFormState.saver()) {
            CreatePlanFormState(initialSpaceId)
        }
    val canSave = formState.canSave
    val showError = formState.showValidationError && !canSave

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.padding(horizontal = Spacing.screenMargin),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(stringResource(R.string.planner_new_plan_title)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                CreatePlanFormContent(
                    spaces = spaces,
                    plants = plants,
                    formState = formState,
                    showError = showError,
                    defaultDate = defaultDate,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (showError) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(top = Spacing.s)
                                .testTag("create_plan_pinned_error"),
                    ) {
                        Text(
                            text = stringResource(R.string.planner_create_plan_validation_error),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = Spacing.s, vertical = Spacing.xs),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (!canSave) {
                        formState.showValidationError = true
                    } else {
                        val rec = formState.selectedRecurrence
                        onConfirm(
                            formState.selectedType,
                            formState.notes,
                            formState.selectedSpaceIds.toList(),
                            formState.selectedPlantIds.toList(),
                            formState.selectedPriority,
                            formState.plannedDate?.let { KnownDate(date = it) },
                            rec,
                            if (rec == PlanRecurrence.EVERY_N_DAYS) formState.recurrenceIntervalDays else null,
                            if (rec == PlanRecurrence.SPECIFIC_WEEKDAYS) formState.recurrenceDaysOfWeek.takeIf { it != 0 } else null,
                        )
                    }
                },
                enabled = !isSaving,
                modifier = Modifier.testTag("save_plan_button"),
            ) {
                Text(stringResource(R.string.form_action_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_plan_button"),
            ) {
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
    var recurrenceIntervalDays by mutableStateOf(PlanRecurrence.DEFAULT_INTERVAL_DAYS)
    var recurrenceDaysOfWeek by mutableStateOf(0)
    var notes by mutableStateOf("")
    var showValidationError by mutableStateOf(false)

    val canSave: Boolean
        get() = notes.isNotBlank() || selectedSpaceIds.isNotEmpty() || selectedPlantIds.isNotEmpty()

    fun toggleSpace(id: String) {
        selectedSpaceIds = if (id in selectedSpaceIds) selectedSpaceIds - id else selectedSpaceIds + id
        if (canSave) showValidationError = false else showValidationError = true
    }

    fun togglePlant(id: String) {
        selectedPlantIds = if (id in selectedPlantIds) selectedPlantIds - id else selectedPlantIds + id
        if (canSave) showValidationError = false else showValidationError = true
    }

    companion object {
        private const val IDX_TYPE = 0
        private const val IDX_SPACES = 1
        private const val IDX_PLANTS = 2
        private const val IDX_PRIORITY = 3
        private const val IDX_DATE = 4
        private const val IDX_RECURRENCE = 5
        private const val IDX_NOTES = 6
        private const val IDX_SHOW_ERROR = 7
        private const val IDX_INTERVAL_DAYS = 8
        private const val IDX_DAYS_MASK = 9

        fun saver() =
            listSaver<CreatePlanFormState, Any?>(
                save = { state ->
                    listOf(
                        state.selectedType.id,
                        state.selectedSpaceIds.toList(),
                        state.selectedPlantIds.toList(),
                        state.selectedPriority.id,
                        state.plannedDate?.toString(),
                        state.selectedRecurrence?.id,
                        state.notes,
                        state.showValidationError,
                        state.recurrenceIntervalDays,
                        state.recurrenceDaysOfWeek,
                    )
                },
                restore = { saved ->
                    CreatePlanFormState(null).apply {
                        selectedType = (saved.getOrNull(IDX_TYPE) as? String)?.let(ActivityType::fromId) ?: ActivityType.PLANTING
                        selectedSpaceIds = (saved.getOrNull(IDX_SPACES) as? List<*>)?.filterIsInstance<String>()?.toSet().orEmpty()
                        selectedPlantIds = (saved.getOrNull(IDX_PLANTS) as? List<*>)?.filterIsInstance<String>()?.toSet().orEmpty()
                        selectedPriority =
                            (saved.getOrNull(IDX_PRIORITY) as? String)?.let(PlanningPriority::fromId) ?: PlanningPriority.NORMAL
                        plannedDate = (saved.getOrNull(IDX_DATE) as? String)?.let { raw -> runCatching { LocalDate.parse(raw) }.getOrNull() }
                        selectedRecurrence = (saved.getOrNull(IDX_RECURRENCE) as? String)?.let(PlanRecurrence::fromId)
                        notes = saved.getOrNull(IDX_NOTES) as? String ?: ""
                        showValidationError = saved.getOrNull(IDX_SHOW_ERROR) as? Boolean ?: false
                        recurrenceIntervalDays =
                            (saved.getOrNull(IDX_INTERVAL_DAYS) as? Int)?.coerceIn(1, PlanRecurrence.MAX_INTERVAL_DAYS)
                                ?: PlanRecurrence.DEFAULT_INTERVAL_DAYS
                        recurrenceDaysOfWeek = (saved.getOrNull(IDX_DAYS_MASK) as? Int) ?: 0
                    }
                },
            )
    }
}

@Composable
private fun CreatePlanFormContent(
    spaces: List<GrowingSpace>,
    plants: List<Plant>,
    formState: CreatePlanFormState,
    showError: Boolean,
    defaultDate: LocalDate,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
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
                onClear = {
                    formState.selectedSpaceIds = emptySet()
                    formState.showValidationError = !formState.canSave
                },
            )
        }
        if (plants.isNotEmpty()) {
            Text(stringResource(R.string.quick_log_target_plant), style = MaterialTheme.typography.labelMedium)
            PlantMultiChipRow(
                plants = plants,
                selectedPlantIds = formState.selectedPlantIds,
                onToggle = formState::togglePlant,
                onClear = {
                    formState.selectedPlantIds = emptySet()
                    formState.showValidationError = !formState.canSave
                },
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
        FlexibleRecurrenceExtras(
            recurrence = formState.selectedRecurrence,
            intervalDays = formState.recurrenceIntervalDays,
            daysOfWeekMask = formState.recurrenceDaysOfWeek,
            anchorDate = formState.plannedDate ?: defaultDate,
            onIntervalDaysChange = { formState.recurrenceIntervalDays = it },
            onDaysOfWeekMaskChange = { formState.recurrenceDaysOfWeek = it },
        )
        OutlinedTextField(
            value = formState.notes,
            onValueChange = {
                formState.notes = it
                if (formState.canSave) formState.showValidationError = false
            },
            label = { Text(stringResource(R.string.quick_log_notes_label)) },
            isError = showError,
            supportingText =
                if (showError) {
                    {
                        Text(
                            text = stringResource(R.string.planner_create_plan_validation_error),
                            modifier = Modifier.testTag("create_plan_validation_error"),
                        )
                    }
                } else {
                    null
                },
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
    var showPicker by rememberSaveable { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = Spacing.s)) {
            Text(
                text = stringResource(R.string.planner_planned_date_label),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = plannedDate?.let { DateFormatters.rememberMediumDate(it) } ?: stringResource(R.string.planner_planned_date_unset),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            if (plannedDate != null) {
                TextButton(
                    onClick = { onSelectDate(null) },
                    modifier = Modifier.testTag("create_plan_date_clear_button"),
                ) {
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
                modifier = Modifier.testTag("create_plan_type_${type.id}"),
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
            modifier = Modifier.testTag("create_plan_space_none"),
        )
        spaces.forEach { space ->
            FilterChip(
                selected = space.id in selectedSpaceIds,
                onClick = { onToggle(space.id) },
                label = { Text(space.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("create_plan_space_${space.id}"),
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
            modifier = Modifier.testTag("create_plan_plant_none"),
        )
        plants.forEach { plant ->
            FilterChip(
                selected = plant.id in selectedPlantIds,
                onClick = { onToggle(plant.id) },
                label = { Text(plant.canonicalName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("create_plan_plant_${plant.id}"),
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
                modifier = Modifier.testTag("create_plan_priority_${priority.id}"),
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
            PlanRecurrence.DAILY to R.string.plan_recurrence_daily,
            PlanRecurrence.EVERY_N_DAYS to R.string.plan_recurrence_every_n_days,
            PlanRecurrence.SPECIFIC_WEEKDAYS to R.string.plan_recurrence_weekdays,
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
