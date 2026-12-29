package com.mytuin.gardenplanner.ui.planner

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.DialogProperties
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.PlanRecurrence
import com.mytuin.gardenplanner.domain.vocabulary.PlanTargetType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.ui.components.DateFormatters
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

private const val MAX_VISIBLE_TARGETS = 25

private val ADD_TARGET_TYPES =
    listOf(
        PlanTargetType.GROWING_SPACE,
        PlanTargetType.PLANT,
        PlanTargetType.PLANT_INSTANCE,
        PlanTargetType.AREA,
        PlanTargetType.SPATIAL_OBJECT,
    )

private class EditPlanDraft(
    planType: ActivityType,
    status: PlanningStatus,
    priority: PlanningPriority,
    recurrence: PlanRecurrence?,
    recurrenceIntervalDays: Int,
    recurrenceDaysOfWeek: Int,
    startDate: LocalDate?,
    endDate: LocalDate?,
    notes: String,
    correctionReason: String,
) {
    constructor(plan: Plan) : this(
        planType = plan.planType,
        status = plan.status,
        priority = plan.priority ?: PlanningPriority.NORMAL,
        recurrence = plan.recurrence,
        recurrenceIntervalDays = plan.recurrenceIntervalDays ?: PlanRecurrence.DEFAULT_INTERVAL_DAYS,
        recurrenceDaysOfWeek = plan.recurrenceDaysOfWeek ?: 0,
        startDate = plan.plannedStart?.date,
        endDate = plan.plannedEnd?.date,
        notes = plan.notes.orEmpty(),
        correctionReason = "",
    )

    var planType by mutableStateOf(planType)
    var status by mutableStateOf(status)
    var priority by mutableStateOf(priority)
    var recurrence by mutableStateOf(recurrence)
    var recurrenceIntervalDays by mutableStateOf(recurrenceIntervalDays)
    var recurrenceDaysOfWeek by mutableStateOf(recurrenceDaysOfWeek)
    var startDate by mutableStateOf(startDate)
    var endDate by mutableStateOf(endDate)
    var notes by mutableStateOf(notes)
    var correctionReason by mutableStateOf(correctionReason)
}

private val EditPlanDraftSaver =
    listSaver<EditPlanDraft, String>(
        save = { draft ->
            listOf(
                draft.planType.name,
                draft.status.name,
                draft.priority.name,
                draft.recurrence?.name.orEmpty(),
                draft.startDate?.toString().orEmpty(),
                draft.endDate?.toString().orEmpty(),
                draft.notes,
                draft.correctionReason,
                draft.recurrenceIntervalDays.toString(),
                draft.recurrenceDaysOfWeek.toString(),
            )
        },
        restore = { saved ->
            EditPlanDraft(
                planType = runCatching { ActivityType.valueOf(saved[0]) }.getOrDefault(ActivityType.MAINTENANCE),
                status = runCatching { PlanningStatus.valueOf(saved[1]) }.getOrDefault(PlanningStatus.PLANNED),
                priority = runCatching { PlanningPriority.valueOf(saved[2]) }.getOrDefault(PlanningPriority.NORMAL),
                recurrence = saved[3].takeIf { it.isNotBlank() }?.let { runCatching { PlanRecurrence.valueOf(it) }.getOrNull() },
                startDate = saved[4].takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
                endDate = saved[5].takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
                notes = saved[6],
                correctionReason = saved[7],
                recurrenceIntervalDays =
                    saved.getOrNull(8)?.toIntOrNull()?.coerceIn(1, PlanRecurrence.MAX_INTERVAL_DAYS)
                        ?: PlanRecurrence.DEFAULT_INTERVAL_DAYS,
                recurrenceDaysOfWeek = saved.getOrNull(9)?.toIntOrNull() ?: 0,
            )
        },
    )

@Composable
internal fun EditPlanDialog(
    plan: Plan,
    onDismiss: () -> Unit,
    onSave: (
        planType: ActivityType,
        status: PlanningStatus,
        priority: PlanningPriority,
        recurrence: PlanRecurrence?,
        recurrenceIntervalDays: Int?,
        recurrenceDaysOfWeek: Int?,
        plannedStart: KnownDate?,
        plannedEnd: KnownDate?,
        notes: String?,
        correctionReason: String?,
    ) -> Unit,
    gardenZoneId: ZoneId = ZoneOffset.UTC,
    isSaving: Boolean = false,
    errorMessage: String? = null,
) {
    val draft = rememberSaveable(plan.id, saver = EditPlanDraftSaver) { EditPlanDraft(plan) }
    val hasInvalidDateRange =
        draft.startDate != null &&
            draft.endDate != null &&
            draft.endDate?.isBefore(draft.startDate) == true
    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        modifier = Modifier.padding(horizontal = Spacing.screenMargin),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(stringResource(R.string.plan_detail_edit_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    EditPlanBody(draft = draft, gardenZoneId = gardenZoneId, hasInvalidDateRange = hasInvalidDateRange)
                }
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("edit_plan_save_error"),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val rec = draft.recurrence
                    onSave(
                        draft.planType,
                        draft.status,
                        draft.priority,
                        rec,
                        if (rec == PlanRecurrence.EVERY_N_DAYS) draft.recurrenceIntervalDays else null,
                        if (rec == PlanRecurrence.SPECIFIC_WEEKDAYS) draft.recurrenceDaysOfWeek.takeIf { it != 0 } else null,
                        draft.startDate?.let { KnownDate(date = it) },
                        draft.endDate?.let { KnownDate(date = it) },
                        draft.notes,
                        draft.correctionReason,
                    )
                },
                enabled = !isSaving && !hasInvalidDateRange,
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
    hasInvalidDateRange: Boolean,
) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        EditPlanChipSelectors(draft = draft)
        EditPlanRecurrenceAndDates(draft = draft, gardenZoneId = gardenZoneId)
        if (hasInvalidDateRange) {
            Text(
                text = stringResource(R.string.plan_detail_error_end_before_start),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("edit_plan_date_error"),
            )
        }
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
private fun EditPlanChipSelectors(draft: EditPlanDraft) {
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
    FlexibleRecurrenceExtras(
        recurrence = draft.recurrence,
        intervalDays = draft.recurrenceIntervalDays,
        daysOfWeekMask = draft.recurrenceDaysOfWeek,
        anchorDate = draft.startDate ?: LocalDate.now(gardenZoneId),
        onIntervalDaysChange = { draft.recurrenceIntervalDays = it },
        onDaysOfWeekMaskChange = { draft.recurrenceDaysOfWeek = it },
    )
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
    var showPicker by rememberSaveable(label) { mutableStateOf(false) }
    val formattedDate =
        date?.let {
            DateFormatters.rememberMediumDate(
                it.atStartOfDay(gardenZoneId).toInstant().toEpochMilli(),
                gardenZoneId,
            )
        }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.labelMedium)
            Text(
                text = formattedDate ?: stringResource(R.string.planner_planned_date_unset),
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

private data class TargetPickerOption(
    val type: PlanTargetType,
    val id: String,
    val label: String,
)

@Suppress("LongParameterList")
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AddPlanTargetDialog(
    spaces: List<GrowingSpace>,
    plants: List<Plant>,
    existingTargets: List<PlanTargetUi>,
    onDismiss: () -> Unit,
    onAddTarget: (PlanTargetType, String, String?) -> Unit,
    plantInstances: List<PlantInstance> = emptyList(),
    areas: List<Area> = emptyList(),
    spatialObjects: List<SpatialObject> = emptyList(),
    isSaving: Boolean = false,
    errorMessage: String? = null,
) {
    var targetTypeName by rememberSaveable { mutableStateOf(PlanTargetType.GROWING_SPACE.name) }
    val targetType = runCatching { PlanTargetType.valueOf(targetTypeName) }.getOrDefault(PlanTargetType.GROWING_SPACE)
    var query by rememberSaveable { mutableStateOf("") }
    val existingIds =
        remember(existingTargets, targetType) {
            existingTargets.filter { it.target.targetType == targetType }.map { it.target.targetId }.toSet()
        }
    val plantNameById = remember(plants) { plants.associate { it.id to it.canonicalName } }
    val fallbackObjectLabel = stringResource(R.string.plan_detail_target_type_object)
    val fallbackInstanceLabel = stringResource(R.string.plan_detail_target_type_instance)
    val allCandidates =
        remember(
            targetType,
            spaces,
            plants,
            plantInstances,
            areas,
            spatialObjects,
            existingIds,
            plantNameById,
            fallbackObjectLabel,
            fallbackInstanceLabel,
        ) {
            when (targetType) {
                PlanTargetType.GROWING_SPACE ->
                    spaces.filter { it.id !in existingIds }.map { TargetPickerOption(targetType, it.id, it.name) }
                PlanTargetType.PLANT ->
                    plants.filter { it.id !in existingIds }.map { TargetPickerOption(targetType, it.id, it.canonicalName) }
                PlanTargetType.PLANT_INSTANCE ->
                    plantInstances
                        .filter { it.id !in existingIds }
                        .map { instance ->
                            val label =
                                instance.name?.takeIf { it.isNotBlank() }
                                    ?: plantNameById[instance.plantId]
                                    ?: fallbackInstanceLabel
                            TargetPickerOption(targetType, instance.id, label)
                        }
                PlanTargetType.AREA ->
                    areas.filter { it.id !in existingIds }.map { TargetPickerOption(targetType, it.id, it.name) }
                PlanTargetType.SPATIAL_OBJECT ->
                    spatialObjects.filter { it.id !in existingIds }.map { spatialObject ->
                        val label = spatialObject.name?.takeIf { it.isNotBlank() } ?: fallbackObjectLabel
                        TargetPickerOption(targetType, spatialObject.id, label)
                    }
                PlanTargetType.CULTIVAR -> emptyList()
            }
        }
    val filteredCandidates =
        remember(allCandidates, query) {
            val trimmed = query.trim()
            if (trimmed.isBlank()) {
                allCandidates
            } else {
                allCandidates.filter { it.label.contains(trimmed, ignoreCase = true) }
            }
        }
    val visibleCandidates = filteredCandidates.take(MAX_VISIBLE_TARGETS)
    val overflowCount = (filteredCandidates.size - visibleCandidates.size).coerceAtLeast(0)

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        modifier = Modifier.padding(horizontal = Spacing.screenMargin),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(stringResource(R.string.plan_detail_add_target_title)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    ADD_TARGET_TYPES.forEach { optionType ->
                        FilterChip(
                            selected = targetType == optionType,
                            onClick = { targetTypeName = optionType.name },
                            enabled = !isSaving,
                            label = { Text(stringResource(addTargetTypeLabelRes(optionType))) },
                            modifier = Modifier.testTag("add_target_type_${optionType.name.lowercase()}"),
                        )
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.plan_detail_target_search_hint)) },
                    modifier = Modifier.fillMaxWidth().testTag("add_target_search_input"),
                )
                Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    if (visibleCandidates.isEmpty()) {
                        Text(
                            text = stringResource(R.string.plan_detail_target_no_matches),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                        ) {
                            visibleCandidates.forEach { candidate ->
                                FilterChip(
                                    selected = false,
                                    enabled = !isSaving,
                                    onClick = { onAddTarget(candidate.type, candidate.id, candidate.label) },
                                    label = { Text(candidate.label) },
                                    modifier = Modifier.testTag("add_target_option_${candidate.id}"),
                                )
                            }
                        }
                        if (overflowCount > 0) {
                            Text(
                                text = stringResource(R.string.plan_detail_target_more_count, overflowCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("add_target_error"),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) { Text(stringResource(R.string.form_action_cancel)) }
        },
    )
}

private fun addTargetTypeLabelRes(type: PlanTargetType): Int =
    when (type) {
        PlanTargetType.GROWING_SPACE -> R.string.plan_detail_target_type_space
        PlanTargetType.PLANT -> R.string.plan_detail_target_type_plant
        PlanTargetType.PLANT_INSTANCE -> R.string.plan_detail_target_type_instance
        PlanTargetType.AREA -> R.string.plan_detail_target_type_area
        PlanTargetType.SPATIAL_OBJECT -> R.string.plan_detail_target_type_object
        PlanTargetType.CULTIVAR -> R.string.plan_detail_target_type_plant
    }
