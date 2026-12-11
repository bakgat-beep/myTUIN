package com.mytuin.gardenplanner.ui.planner

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.PlanRecurrence
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.ui.components.labels.activityTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.planRecurrenceLabelRes
import com.mytuin.gardenplanner.ui.components.labels.planningPriorityLabelRes
import com.mytuin.gardenplanner.ui.components.labels.planningStatusLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

private val EDIT_PLAN_TYPES =
    listOf(
        ActivityType.PLANTING,
        ActivityType.WATERING,
        ActivityType.FEEDING,
        ActivityType.SOIL_WORK,
        ActivityType.PRUNING,
        ActivityType.MAINTENANCE,
    )

private val EDIT_PLAN_STATUSES =
    listOf(
        PlanningStatus.IDEA,
        PlanningStatus.PLANNED,
        PlanningStatus.SCHEDULED,
        PlanningStatus.IN_PROGRESS,
        PlanningStatus.PARTIALLY_COMPLETED,
        PlanningStatus.COMPLETED,
        PlanningStatus.SKIPPED,
        PlanningStatus.CANCELLED,
    )

private class EditPlanDraft(
    plan: Plan,
) {
    var planType by mutableStateOf(plan.planType)
    var status by mutableStateOf(plan.status)
    var priority by mutableStateOf(plan.priority ?: PlanningPriority.NORMAL)
    var recurrence by mutableStateOf(plan.recurrence)
    var startDate by mutableStateOf(plan.plannedStart?.date)
    var endDate by mutableStateOf(plan.plannedEnd?.date)
    var notes by mutableStateOf(plan.notes.orEmpty())
    var correctionReason by mutableStateOf("")
}

@Composable
internal fun EditPlanDialog(
    plan: Plan,
    onDismiss: () -> Unit,
    onSave: (
        planType: ActivityType,
        status: PlanningStatus,
        priority: PlanningPriority,
        recurrence: PlanRecurrence?,
        plannedStart: KnownDate?,
        plannedEnd: KnownDate?,
        notes: String?,
        correctionReason: String?,
    ) -> Unit,
    gardenZoneId: ZoneId = ZoneOffset.UTC,
    isSaving: Boolean = false,
) {
    val draft = remember(plan.id) { EditPlanDraft(plan) }
    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text(stringResource(R.string.plan_detail_edit_title)) },
        text = { EditPlanBody(draft = draft, gardenZoneId = gardenZoneId) },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        draft.planType,
                        draft.status,
                        draft.priority,
                        draft.recurrence,
                        draft.startDate?.let { KnownDate(date = it) },
                        draft.endDate?.let { KnownDate(date = it) },
                        draft.notes,
                        draft.correctionReason,
                    )
                },
                enabled = !isSaving,
                modifier = Modifier.testTag("edit_plan_save_button"),
            ) {
                Text(stringResource(R.string.form_action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text(stringResource(R.string.form_action_cancel))
            }
        },
    )
}

@Composable
private fun EditPlanBody(
    draft: EditPlanDraft,
    gardenZoneId: ZoneId,
) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        Text(stringResource(R.string.planner_plan_type_label), style = MaterialTheme.typography.labelMedium)
        EditPlanHorizontalRow {
            EDIT_PLAN_TYPES.forEach { type ->
                FilterChip(
                    selected = draft.planType == type,
                    onClick = { draft.planType = type },
                    label = { Text(stringResource(activityTypeLabelRes(type))) },
                )
            }
        }
        Text(stringResource(R.string.plan_detail_status_label), style = MaterialTheme.typography.labelMedium)
        EditPlanHorizontalRow {
            EDIT_PLAN_STATUSES.forEach { st ->
                FilterChip(
                    selected = draft.status == st,
                    onClick = { draft.status = st },
                    label = { Text(stringResource(planningStatusLabelRes(st))) },
                )
            }
        }
        Text(stringResource(R.string.planner_priority_label), style = MaterialTheme.typography.labelMedium)
        EditPlanHorizontalRow {
            PlanningPriority.entries.forEach { prio ->
                FilterChip(
                    selected = draft.priority == prio,
                    onClick = { draft.priority = prio },
                    label = { Text(stringResource(planningPriorityLabelRes(prio))) },
                )
            }
        }
        EditPlanRecurrenceAndDates(draft = draft, gardenZoneId = gardenZoneId)
        OutlinedTextField(
            value = draft.notes,
            onValueChange = { draft.notes = it },
            label = { Text(stringResource(R.string.quick_log_notes_label)) },
            minLines = 2,
            modifier = Modifier.fillMaxWidth().testTag("edit_plan_notes_input"),
        )
        OutlinedTextField(
            value = draft.correctionReason,
            onValueChange = { draft.correctionReason = it },
            label = { Text(stringResource(R.string.edit_log_correction_reason_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("edit_plan_reason_input"),
        )
    }
}

@Composable
private fun EditPlanHorizontalRow(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        content = content,
    )
}

@Composable
private fun EditPlanRecurrenceAndDates(
    draft: EditPlanDraft,
    gardenZoneId: ZoneId,
) {
    Text(stringResource(R.string.planner_recurrence_label), style = MaterialTheme.typography.labelMedium)
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        FilterChip(
            selected = draft.recurrence == null,
            onClick = { draft.recurrence = null },
            label = { Text(stringResource(R.string.plan_recurrence_none)) },
        )
        PlanRecurrence.entries.forEach { cadence ->
            FilterChip(
                selected = draft.recurrence == cadence,
                onClick = { draft.recurrence = cadence },
                label = { Text(stringResource(planRecurrenceLabelRes(cadence))) },
            )
        }
    }
    PlanDatePickerField(
        label = stringResource(R.string.plan_detail_start_date_label),
        date = draft.startDate,
        gardenZoneId = gardenZoneId,
        onDateSelected = { draft.startDate = it },
    )
    PlanDatePickerField(
        label = stringResource(R.string.plan_detail_end_date_label),
        date = draft.endDate,
        gardenZoneId = gardenZoneId,
        onDateSelected = { draft.endDate = it },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlanDatePickerField(
    label: String,
    date: LocalDate?,
    gardenZoneId: ZoneId,
    onDateSelected: (LocalDate?) -> Unit,
) {
    var showPicker by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.labelMedium)
            Text(
                text = date?.toString() ?: stringResource(R.string.planner_planned_date_unset),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            if (date != null) {
                TextButton(onClick = { onDateSelected(null) }) {
                    Text(stringResource(R.string.form_action_clear))
                }
            }
            OutlinedButton(onClick = { showPicker = true }) {
                Text(stringResource(R.string.quick_log_date_change))
            }
        }
    }
    if (showPicker) {
        val initialMillis = (date ?: LocalDate.now(gardenZoneId)).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            onDateSelected(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                        }
                        showPicker = false
                    },
                ) { Text(stringResource(R.string.form_action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text(stringResource(R.string.form_action_cancel)) }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Suppress("LongParameterList")
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AddPlanTargetDialog(
    spaces: List<GrowingSpace>,
    plants: List<Plant>,
    existingTargets: List<PlanTargetUi>,
    onDismiss: () -> Unit,
    onAddTarget: (PlanTargetType, String, String?) -> Unit,
    isSaving: Boolean = false,
) {
    var targetType by remember { mutableStateOf(PlanTargetType.GROWING_SPACE) }
    val existingIds =
        remember(existingTargets, targetType) {
            existingTargets.filter { it.target.targetType == targetType }.map { it.target.targetId }.toSet()
        }
    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text(stringResource(R.string.plan_detail_add_target_title)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    FilterChip(
                        selected = targetType == PlanTargetType.GROWING_SPACE,
                        onClick = { targetType = PlanTargetType.GROWING_SPACE },
                        enabled = !isSaving,
                        label = { Text(stringResource(R.string.plan_detail_target_type_space)) },
                    )
                    FilterChip(
                        selected = targetType == PlanTargetType.PLANT,
                        onClick = { targetType = PlanTargetType.PLANT },
                        enabled = !isSaving,
                        label = { Text(stringResource(R.string.plan_detail_target_type_plant)) },
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    if (targetType == PlanTargetType.GROWING_SPACE) {
                        spaces.filter { it.id !in existingIds }.forEach { space ->
                            FilterChip(
                                selected = false,
                                enabled = !isSaving,
                                onClick = { onAddTarget(PlanTargetType.GROWING_SPACE, space.id, space.name) },
                                label = { Text(space.name) },
                            )
                        }
                    } else {
                        plants.filter { it.id !in existingIds }.forEach { plant ->
                            FilterChip(
                                selected = false,
                                enabled = !isSaving,
                                onClick = { onAddTarget(PlanTargetType.PLANT, plant.id, plant.canonicalName) },
                                label = { Text(plant.canonicalName) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) { Text(stringResource(R.string.form_action_cancel)) }
        },
    )
}
