package com.mytuin.gardenplanner.ui.activity

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossCause
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossSeverity
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.ui.components.DateFormatters
import com.mytuin.gardenplanner.ui.components.ErrorState
import com.mytuin.gardenplanner.ui.components.labels.activityTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.confidenceLabelRes
import com.mytuin.gardenplanner.ui.components.labels.harvestLossCauseLabelRes
import com.mytuin.gardenplanner.ui.components.labels.harvestLossSeverityLabelRes
import com.mytuin.gardenplanner.ui.components.labels.measurementPropertyLabelRes
import com.mytuin.gardenplanner.ui.components.labels.observationTypeLabelRes
import com.mytuin.gardenplanner.ui.sources.SourceCitationPickerRow
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private const val EDIT_LOG_ID_SUFFIX_CHARS = 4

@Composable
fun EditLogDialog(
    record: EditableLogRecord,
    onDismiss: () -> Unit,
    onSaved: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: EditLogViewModel = hiltViewModel(),
) {
    LaunchedEffect(record) {
        viewModel.initialize(record)
    }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.padding(horizontal = Spacing.screenMargin),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = {
            Text(
                text = editLogTitle(record),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            EditLogBody(
                record = record,
                uiState = uiState,
                viewModel = viewModel,
                modifier = modifier,
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    viewModel.save {
                        onSaved()
                        onDismiss()
                    }
                },
                enabled = !uiState.isSaving && !uiState.isLoading && uiState.loadErrorRes == null,
                modifier = Modifier.testTag("edit_log_save_button"),
            ) {
                if (uiState.isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(Spacing.m))
                } else {
                    Text(stringResource(R.string.form_action_save))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("edit_log_cancel_button")) {
                Text(stringResource(R.string.form_action_cancel))
            }
        },
    )
}

@Composable
private fun editLogTitle(record: EditableLogRecord): String =
    when (record) {
        is EditableLogRecord.ActivityRecord -> stringResource(R.string.edit_log_activity_title)
        is EditableLogRecord.ObservationRecord -> stringResource(R.string.edit_log_observation_title)
        is EditableLogRecord.MeasurementRecord -> stringResource(R.string.edit_log_measurement_title)
        is EditableLogRecord.HarvestRecord -> stringResource(R.string.edit_log_harvest_title)
        is EditableLogRecord.HarvestLossRecord -> stringResource(R.string.edit_log_loss_title)
    }

@Composable
private fun EditLogBody(
    record: EditableLogRecord,
    uiState: EditLogUiState,
    viewModel: EditLogViewModel,
    modifier: Modifier = Modifier,
) {
    if (uiState.isLoading) {
        Column(
            modifier = modifier.fillMaxWidth().padding(vertical = Spacing.l),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator()
        }
        return
    }
    uiState.loadErrorRes?.let { errorRes ->
        ErrorState(
            message = stringResource(errorRes),
            onRetry = { viewModel.initialize(record) },
            modifier = modifier.fillMaxWidth(),
        )
        return
    }
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        EditDateRow(recordDate = uiState.recordDate, onSelectDate = viewModel::setRecordDate)
        EditTargetSelectors(uiState = uiState, viewModel = viewModel)
        when (record) {
            is EditableLogRecord.ActivityRecord -> EditActivitySection(record, uiState, viewModel)
            is EditableLogRecord.ObservationRecord -> EditObservationSection(uiState, viewModel)
            is EditableLogRecord.MeasurementRecord -> EditMeasurementSection(uiState, viewModel)
            is EditableLogRecord.HarvestRecord -> EditHarvestSection(uiState, viewModel)
            is EditableLogRecord.HarvestLossRecord -> EditLossSection(uiState, viewModel)
        }
        OutlinedTextField(
            value = uiState.notes,
            onValueChange = viewModel::setNotes,
            label = { Text(stringResource(R.string.quick_log_notes_label)) },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth().testTag("edit_log_notes_input"),
        )
        OutlinedTextField(
            value = uiState.correctionReason,
            onValueChange = viewModel::setCorrectionReason,
            label = { Text(stringResource(R.string.edit_log_correction_reason_label)) },
            supportingText = {
                val hintRes =
                    if (uiState.hasMaterialChange) {
                        R.string.edit_log_material_change_hint
                    } else {
                        R.string.edit_log_created_at_preserved_hint
                    }
                Text(stringResource(hintRes))
            },
            maxLines = 2,
            modifier = Modifier.fillMaxWidth().testTag("edit_log_correction_reason_input"),
        )
        val resolvedError = uiState.errorMessageRes?.let { stringResource(it) } ?: uiState.errorMessage
        resolvedError?.let { err ->
            Text(text = err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditDateRow(
    recordDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
) {
    var showPicker by rememberSaveable { mutableStateOf(false) }
    val locale = DateFormatters.currentLocale()
    val formattedDate =
        remember(recordDate, locale) {
            DateFormatters.formatMediumDate(recordDate, locale)
        }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(text = stringResource(R.string.quick_log_date_label), style = MaterialTheme.typography.labelMedium)
            Text(text = formattedDate, style = MaterialTheme.typography.bodyMedium)
        }
        OutlinedButton(
            onClick = { showPicker = true },
            modifier = Modifier.testTag("edit_log_date_change_button"),
        ) {
            Text(stringResource(R.string.quick_log_date_change))
        }
    }
    if (showPicker) {
        val initialMillis = recordDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            onSelectDate(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                        }
                        showPicker = false
                    },
                ) {
                    Text(stringResource(R.string.form_action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text(stringResource(R.string.form_action_cancel)) }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun EditTargetSelectors(
    uiState: EditLogUiState,
    viewModel: EditLogViewModel,
) {
    if (uiState.growingSpaces.isNotEmpty()) {
        Text(text = stringResource(R.string.quick_log_target_space_optional), style = MaterialTheme.typography.labelMedium)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            FilterChip(
                selected = uiState.selectedSpaceId == null,
                onClick = { viewModel.selectSpace(null) },
                label = { Text(stringResource(R.string.quick_log_none)) },
                modifier = Modifier.testTag("edit_log_space_none"),
            )
            uiState.growingSpaces.forEach { space ->
                FilterChip(
                    selected = uiState.selectedSpaceId == space.id,
                    onClick = { viewModel.selectSpace(space.id) },
                    label = { Text(space.name) },
                    modifier = Modifier.testTag("edit_log_space_${space.id}"),
                )
            }
        }
    }
    if (uiState.plantInstances.isNotEmpty()) {
        Text(text = stringResource(R.string.quick_log_target_plant), style = MaterialTheme.typography.labelMedium)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            FilterChip(
                selected = uiState.selectedPlantInstanceId == null,
                onClick = { viewModel.selectPlantInstance(null) },
                label = { Text(stringResource(R.string.quick_log_none)) },
                modifier = Modifier.testTag("edit_log_plant_none"),
            )
            uiState.plantInstances.forEach { plant ->
                val label =
                    uiState.plantLabels[plant.id]
                        ?: plant.name
                        ?: stringResource(R.string.quick_log_plant_fallback_format, plant.id.takeLast(EDIT_LOG_ID_SUFFIX_CHARS))
                FilterChip(
                    selected = uiState.selectedPlantInstanceId == plant.id,
                    onClick = { viewModel.selectPlantInstance(plant.id) },
                    label = { Text(label) },
                    modifier = Modifier.testTag("edit_log_plant_${plant.id}"),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditActivitySection(
    record: EditableLogRecord.ActivityRecord,
    uiState: EditLogUiState,
    viewModel: EditLogViewModel,
) {
    val editableTypes =
        listOf(
            ActivityType.WATERING,
            ActivityType.FEEDING,
            ActivityType.PRUNING,
            ActivityType.INTERVENTION,
            ActivityType.SOIL_WORK,
            ActivityType.MAINTENANCE,
            ActivityType.PLANTING,
            ActivityType.MOVING,
            ActivityType.REMOVAL,
        )
    if (record.activity.activityType in editableTypes) {
        Text(text = stringResource(R.string.edit_log_type_label), style = MaterialTheme.typography.labelMedium)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            editableTypes.forEach { type ->
                FilterChip(
                    selected = uiState.activityType == type,
                    onClick = { viewModel.setActivityType(type) },
                    label = { Text(stringResource(activityTypeLabelRes(type))) },
                    modifier = Modifier.testTag("edit_log_activity_type_${type.id}"),
                )
            }
        }
    }
    ActivityMethodSelectorSection(
        activityType = uiState.activityType,
        plantingMethod = uiState.plantingMethod,
        wateringMethod = uiState.wateringMethod,
        feedingMethod = uiState.feedingMethod,
        pruningMethod = uiState.pruningMethod,
        soilWorkMethod = uiState.soilWorkMethod,
        interventionType = uiState.interventionType,
        onSelectPlantingMethod = viewModel::setPlantingMethod,
        onSelectWateringMethod = viewModel::setWateringMethod,
        onSelectFeedingMethod = viewModel::setFeedingMethod,
        onSelectPruningMethod = viewModel::setPruningMethod,
        onSelectSoilWorkMethod = viewModel::setSoilWorkMethod,
        onSelectInterventionType = viewModel::setInterventionType,
        testTagPrefix = "edit_log_method",
    )
    EditQuantityAndUnit(
        mode = QuickLogMode.GeneralActivity(uiState.activityType),
        uiState = uiState,
        viewModel = viewModel,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditObservationSection(
    uiState: EditLogUiState,
    viewModel: EditLogViewModel,
) {
    Text(text = stringResource(R.string.quick_log_observation_summary), style = MaterialTheme.typography.labelMedium)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        ObservationType.entries.forEach { type ->
            FilterChip(
                selected = uiState.observationType == type,
                onClick = { viewModel.setObservationType(type) },
                label = { Text(stringResource(observationTypeLabelRes(type))) },
            )
        }
    }
    ConfidenceChips(selected = uiState.confidence, onSelect = viewModel::setConfidence)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditMeasurementSection(
    uiState: EditLogUiState,
    viewModel: EditLogViewModel,
) {
    val commonProps =
        listOf(
            MeasurementProperty.PH,
            MeasurementProperty.MOISTURE,
            MeasurementProperty.SUNLIGHT_HOURS,
            MeasurementProperty.TEMPERATURE,
            MeasurementProperty.DRAINAGE_TIME,
        )
    Text(text = stringResource(R.string.edit_log_property_label), style = MaterialTheme.typography.labelMedium)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        commonProps.forEach { prop ->
            FilterChip(
                selected = uiState.measurementProperty == prop,
                onClick = { viewModel.setMeasurementProperty(prop) },
                label = { Text(stringResource(measurementPropertyLabelRes(prop))) },
            )
        }
    }
    val unitSuffix =
        uiState.selectedUnit?.let { unit ->
            if (uiState.unitSystem == UnitSystem.IMPERIAL && unit == QuantityUnit.CELSIUS) {
                "°F"
            } else {
                UnitConverter.metricLabel(unit)
            }
        }
    OutlinedTextField(
        value = uiState.quantityText,
        onValueChange = viewModel::setQuantityText,
        label = { Text(stringResource(R.string.soil_measurement_value_label)) },
        suffix = unitSuffix?.let { label -> { Text(label) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth().testTag("edit_log_value_input"),
    )
    ConfidenceChips(selected = uiState.confidence, onSelect = viewModel::setConfidence)
    SourceCitationPickerRow(
        labelRes = R.string.measurement_source_optional_label,
        pickActionRes = R.string.measurement_source_pick_action,
        clearContentDescRes = R.string.measurement_source_clear_cd,
        availableSources = uiState.availableSources,
        selectedSourceId = uiState.selectedSourceId,
        onSelectSource = { source -> viewModel.selectMeasurementSource(source.id) },
        onClearSelection = { viewModel.selectMeasurementSource(null) },
        onCreateNewSource = viewModel::createAndSelectMeasurementSource,
        testTagPrefix = "edit_log_measurement_source",
    )
}

@Composable
private fun EditHarvestSection(
    uiState: EditLogUiState,
    viewModel: EditLogViewModel,
) {
    EditQuantityAndUnit(
        mode = QuickLogMode.Harvest,
        uiState = uiState,
        viewModel = viewModel,
    )
    HarvestSizeSelectorSection(
        selectedSize = uiState.harvestSizeCategory,
        onSelectSize = viewModel::setHarvestSize,
        testTagPrefix = "edit_log_harvest_size",
    )
    HarvestPreservationSelectorSection(
        selectedMethod = uiState.preservationMethod,
        onSelectMethod = viewModel::setPreservationMethod,
        testTagPrefix = "edit_log_harvest_preservation",
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditLossSection(
    uiState: EditLogUiState,
    viewModel: EditLogViewModel,
) {
    EditQuantityAndUnit(
        mode = QuickLogMode.HarvestLoss,
        uiState = uiState,
        viewModel = viewModel,
    )
    Text(text = stringResource(R.string.quick_log_loss_cause_label), style = MaterialTheme.typography.labelMedium)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        HarvestLossCause.entries.forEach { cause ->
            FilterChip(
                selected = uiState.lossCause == cause,
                onClick = { viewModel.setLossCause(cause) },
                label = { Text(stringResource(harvestLossCauseLabelRes(cause))) },
            )
        }
    }
    Text(text = stringResource(R.string.quick_log_loss_severity_label), style = MaterialTheme.typography.labelMedium)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        HarvestLossSeverity.entries.forEach { sev ->
            FilterChip(
                selected = uiState.lossSeverity == sev,
                onClick = { viewModel.setLossSeverity(sev) },
                label = { Text(stringResource(harvestLossSeverityLabelRes(sev))) },
            )
        }
    }
}

@Composable
private fun EditQuantityAndUnit(
    mode: QuickLogMode,
    uiState: EditLogUiState,
    viewModel: EditLogViewModel,
) {
    val allowedUnits =
        remember(mode, uiState.unitSystem, uiState.selectedDisplayUnit) {
            val base = unitOptionsForMode(mode, uiState.unitSystem)
            val current = uiState.selectedDisplayUnit
            if (current != null && current !in base) base + current else base
        }
    OutlinedTextField(
        value = uiState.quantityText,
        onValueChange = viewModel::setQuantityText,
        label = { Text(stringResource(R.string.quick_log_quantity_label)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth().testTag("edit_log_quantity_input"),
    )
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        allowedUnits.forEach { option ->
            FilterChip(
                selected = uiState.selectedDisplayUnit == option,
                onClick = { viewModel.setDisplayUnit(option) },
                label = { Text(stringResource(option.labelRes)) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConfidenceChips(
    selected: Confidence,
    onSelect: (Confidence) -> Unit,
) {
    Text(text = stringResource(R.string.quick_log_confidence_label), style = MaterialTheme.typography.labelMedium)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        listOf(Confidence.HIGH, Confidence.MODERATE, Confidence.LOW, Confidence.NOT_ASSESSED).forEach { conf ->
            FilterChip(
                selected = selected == conf,
                onClick = { onSelect(conf) },
                label = { Text(stringResource(confidenceLabelRes(conf))) },
            )
        }
    }
}
