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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarVisuals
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossCause
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossSeverity
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.ui.components.DateFormatters
import com.mytuin.gardenplanner.ui.components.labels.activityTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.harvestLossCauseLabelRes
import com.mytuin.gardenplanner.ui.components.labels.harvestLossSeverityLabelRes
import com.mytuin.gardenplanner.ui.components.labels.observationTypeLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private const val ID_SUFFIX_CHARS = 4

data class QuickLogSavedEvent(
    val result: QuickLogSavedResult,
    val undoAction: () -> Unit,
)

private data class QuickLogSnackbarVisuals(
    override val message: String,
    override val actionLabel: String?,
    override val duration: SnackbarDuration = SnackbarDuration.Short,
    override val withDismissAction: Boolean = false,
    val savedResult: QuickLogSavedResult,
) : SnackbarVisuals

@Composable
fun QuickLogSnackbarHost(
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    onViewSaved: ((QuickLogSavedResult) -> Unit)? = null,
) {
    SnackbarHost(hostState = snackbarHostState, modifier = modifier) { data ->
        val visuals = data.visuals
        if (visuals is QuickLogSnackbarVisuals) {
            val canView =
                onViewSaved != null &&
                    (
                        visuals.savedResult.plantInstanceId != null ||
                            visuals.savedResult.spaceId != null ||
                            visuals.savedResult.areaId != null
                    )
            Snackbar(
                action = {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        if (canView) {
                            TextButton(
                                onClick = {
                                    data.dismiss()
                                    onViewSaved?.invoke(visuals.savedResult)
                                },
                                modifier = Modifier.testTag("quick_log_snackbar_view"),
                            ) {
                                Text(stringResource(R.string.view_action))
                            }
                        }
                        visuals.actionLabel?.let { label ->
                            TextButton(
                                onClick = { data.performAction() },
                                modifier = Modifier.testTag("quick_log_snackbar_undo"),
                            ) {
                                Text(label)
                            }
                        }
                    }
                },
            ) {
                Text(visuals.message)
            }
        } else {
            Snackbar(snackbarData = data)
        }
    }
}

@Composable
fun QuickLogSnackbarEffect(
    event: QuickLogSavedEvent?,
    snackbarHostState: SnackbarHostState,
    onHandled: () -> Unit,
) {
    if (event == null) return
    val savedMsg = quickLogSavedMessage(event.result.mode)
    val undoLabel = if (event.result.recordId != null) stringResource(R.string.undo_action) else null
    val undoneMsg = stringResource(R.string.quick_log_undone_message)
    LaunchedEffect(event) {
        try {
            val snackbarResult =
                snackbarHostState.showSnackbar(
                    QuickLogSnackbarVisuals(
                        message = savedMsg,
                        actionLabel = undoLabel,
                        savedResult = event.result,
                    ),
                )
            if (snackbarResult == SnackbarResult.ActionPerformed) {
                event.undoAction()
                snackbarHostState.showSnackbar(undoneMsg)
            }
        } finally {
            onHandled()
        }
    }
}

@Suppress("LongParameterList")
@Composable
fun QuickLogDialog(
    mode: QuickLogMode,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    initialSpaceId: String? = null,
    initialPlantInstanceId: String? = null,
    initialPlanId: String? = null,
    initialAreaId: String? = null,
    onSaved: (QuickLogMode) -> Unit = {},
    onSavedResult: (QuickLogSavedResult, () -> Unit) -> Unit = { _, _ -> },
    viewModel: QuickLogViewModel = hiltViewModel(),
) {
    LaunchedEffect(mode, initialSpaceId, initialPlantInstanceId, initialPlanId, initialAreaId) {
        if (hasAnyPrefill(initialSpaceId, initialPlantInstanceId, initialPlanId, initialAreaId)) {
            viewModel.prefill(mode, initialSpaceId, initialPlantInstanceId, initialPlanId, initialAreaId)
        } else {
            viewModel.setMode(mode)
        }
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.padding(horizontal = Spacing.screenMargin).widthIn(max = 560.dp),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(text = quickLogTitle(mode), style = MaterialTheme.typography.titleLarge) },
        text = { QuickLogBody(mode = mode, uiState = uiState, viewModel = viewModel, modifier = modifier) },
        confirmButton = {
            TextButton(
                onClick = {
                    viewModel.saveWithResult { result ->
                        onSaved(mode)
                        onSavedResult(result) { viewModel.undoSavedRecord(result) }
                        onDismiss()
                    }
                },
                enabled = !uiState.isSaving,
                modifier = Modifier.testTag("quick_log_save_button"),
            ) {
                if (uiState.isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(stringResource(R.string.form_action_save))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("quick_log_cancel_button")) {
                Text(stringResource(R.string.form_action_cancel))
            }
        },
    )
}

private fun hasAnyPrefill(
    spaceId: String?,
    plantInstanceId: String?,
    planId: String?,
    areaId: String?,
): Boolean = listOf(spaceId, plantInstanceId, planId, areaId).any { it != null }

@Composable
fun quickLogSavedMessage(mode: QuickLogMode): String =
    when (mode) {
        QuickLogMode.Water -> stringResource(R.string.quick_log_saved_water)
        QuickLogMode.Harvest -> stringResource(R.string.quick_log_saved_harvest)
        QuickLogMode.HarvestLoss -> stringResource(R.string.quick_log_saved_harvest_loss)
        QuickLogMode.Observe -> stringResource(R.string.quick_log_saved_observe)
        is QuickLogMode.GeneralActivity ->
            when (mode.activityType) {
                ActivityType.FEEDING -> stringResource(R.string.quick_log_saved_feed)
                ActivityType.PRUNING -> stringResource(R.string.quick_log_saved_prune)
                ActivityType.INTERVENTION -> stringResource(R.string.quick_log_saved_intervention)
                else -> stringResource(R.string.quick_log_saved_activity)
            }
    }

@Composable
private fun quickLogTitle(mode: QuickLogMode): String =
    when (mode) {
        QuickLogMode.Water -> stringResource(R.string.quick_log_water_title)
        QuickLogMode.Harvest -> stringResource(R.string.quick_log_harvest_title)
        QuickLogMode.HarvestLoss -> stringResource(R.string.quick_log_harvest_loss_title)
        QuickLogMode.Observe -> stringResource(R.string.quick_log_observe_title)
        is QuickLogMode.GeneralActivity ->
            stringResource(
                R.string.common_label_value_format,
                stringResource(R.string.quick_log_activity_title),
                stringResource(activityTypeLabelRes(mode.activityType)),
            )
    }

@Composable
private fun QuickLogBody(
    mode: QuickLogMode,
    uiState: QuickLogUiState,
    viewModel: QuickLogViewModel,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        RecordDateRow(recordDate = uiState.recordDate, onSelectDate = viewModel::setRecordDate)
        TargetSelectorsSection(uiState = uiState, viewModel = viewModel)
        if (mode == QuickLogMode.Observe) {
            ObserveDetailsSection(uiState = uiState, viewModel = viewModel)
        } else {
            QuantityAndUnitSection(mode = mode, uiState = uiState, viewModel = viewModel)
        }
        QuickLogModeSpecificSections(mode = mode, uiState = uiState, viewModel = viewModel)
        OutlinedTextField(
            value = uiState.notes,
            onValueChange = viewModel::setNotes,
            label = { Text(stringResource(R.string.quick_log_notes_label)) },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth().testTag("quick_log_notes_input"),
        )
        val resolvedError = uiState.errorMessageRes?.let { stringResource(it) } ?: uiState.errorMessage
        resolvedError?.let { err ->
            Text(text = err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun QuickLogModeSpecificSections(
    mode: QuickLogMode,
    uiState: QuickLogUiState,
    viewModel: QuickLogViewModel,
) {
    val methodActivityType =
        when (mode) {
            QuickLogMode.Water -> ActivityType.WATERING
            is QuickLogMode.GeneralActivity -> mode.activityType
            else -> null
        }
    if (methodActivityType != null) {
        ActivityMethodSelectorSection(
            activityType = methodActivityType,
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
            testTagPrefix = "quick_log_method",
        )
    }
    if (mode == QuickLogMode.Harvest) {
        HarvestSizeSelectorSection(
            selectedSize = uiState.harvestSizeCategory,
            onSelectSize = viewModel::setHarvestSizeCategory,
            testTagPrefix = "quick_log_harvest_size",
        )
        HarvestPreservationSelectorSection(
            selectedMethod = uiState.harvestPreservationMethod,
            onSelectMethod = viewModel::setHarvestPreservationMethod,
            testTagPrefix = "quick_log_harvest_preservation",
        )
    }
    if (mode == QuickLogMode.HarvestLoss) {
        HarvestLossDetailsSection(
            selectedCause = uiState.lossCause,
            selectedSeverity = uiState.lossSeverity,
            onSelectCause = viewModel::setLossCause,
            onSelectSeverity = viewModel::setLossSeverity,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecordDateRow(
    recordDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
) {
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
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
            onClick = { showDatePicker = true },
            modifier = Modifier.testTag("quick_log_date_change_button"),
        ) {
            Text(stringResource(R.string.quick_log_date_change))
        }
    }
    if (showDatePicker) {
        val initialMillis = recordDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            onSelectDate(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                        }
                        showDatePicker = false
                    },
                ) {
                    Text(stringResource(R.string.form_action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.form_action_cancel)) }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun TargetSelectorsSection(
    uiState: QuickLogUiState,
    viewModel: QuickLogViewModel,
) {
    if (uiState.growingSpaces.isNotEmpty()) {
        Text(text = stringResource(R.string.quick_log_target_space_optional), style = MaterialTheme.typography.labelMedium)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            FilterChip(
                selected = uiState.selectedSpaceId == null,
                onClick = { viewModel.selectGrowingSpace(null) },
                label = { Text(stringResource(R.string.quick_log_none)) },
                modifier = Modifier.testTag("quick_log_space_none"),
            )
            uiState.growingSpaces.forEach { space ->
                FilterChip(
                    selected = uiState.selectedSpaceId == space.id,
                    onClick = { viewModel.selectGrowingSpace(space.id) },
                    label = { Text(space.name) },
                    modifier = Modifier.testTag("quick_log_space_${space.id}"),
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
                modifier = Modifier.testTag("quick_log_plant_none"),
            )
            uiState.plantInstances.forEach { plant ->
                val label =
                    uiState.plantLabels[plant.id]
                        ?: plant.name
                        ?: stringResource(R.string.quick_log_plant_fallback_format, plant.id.takeLast(ID_SUFFIX_CHARS))
                FilterChip(
                    selected = uiState.selectedPlantInstanceId == plant.id,
                    onClick = { viewModel.selectPlantInstance(plant.id) },
                    label = { Text(label) },
                    modifier = Modifier.testTag("quick_log_plant_${plant.id}"),
                )
            }
        }
    }
}

@Composable
private fun ObserveDetailsSection(
    uiState: QuickLogUiState,
    viewModel: QuickLogViewModel,
) {
    ObservationTypeSection(selected = uiState.observationType, onSelect = viewModel::setObservationType)
    val findings = ObservationQuickFinding.forType(uiState.observationType)
    if (findings.isNotEmpty()) {
        ObservationFindingsSection(
            findings = findings,
            selected = uiState.observationFindings,
            onToggle = viewModel::toggleObservationFinding,
        )
    }
    ObservationConfidenceSection(
        selected = uiState.observationConfidence,
        onSelect = viewModel::setObservationConfidence,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ObservationTypeSection(
    selected: ObservationType,
    onSelect: (ObservationType) -> Unit,
) {
    Text(text = stringResource(R.string.quick_log_observation_summary), style = MaterialTheme.typography.labelMedium)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        listOf(
            ObservationType.PLANT,
            ObservationType.SOIL,
            ObservationType.WATER,
            ObservationType.PEST,
            ObservationType.DISEASE,
            ObservationType.GENERAL,
        ).forEach { type ->
            FilterChip(
                selected = selected == type,
                onClick = { onSelect(type) },
                label = { Text(stringResource(observationTypeLabelRes(type))) },
                modifier = Modifier.testTag("quick_log_obs_type_${type.id}"),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ObservationFindingsSection(
    findings: List<ObservationQuickFinding>,
    selected: Set<ObservationQuickFinding>,
    onToggle: (ObservationQuickFinding) -> Unit,
) {
    Text(text = stringResource(R.string.quick_log_quick_findings_label), style = MaterialTheme.typography.labelMedium)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        findings.forEach { finding ->
            FilterChip(
                selected = finding in selected,
                onClick = { onToggle(finding) },
                label = { Text(stringResource(finding.labelRes)) },
                modifier = Modifier.testTag("quick_log_finding_${finding.name.lowercase()}"),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ObservationConfidenceSection(
    selected: Confidence,
    onSelect: (Confidence) -> Unit,
) {
    val options =
        listOf(
            Confidence.HIGH to R.string.quick_log_confidence_high,
            Confidence.MODERATE to R.string.quick_log_confidence_moderate,
            Confidence.LOW to R.string.quick_log_confidence_low,
            Confidence.NOT_ASSESSED to R.string.quick_log_confidence_not_assessed,
        )
    Text(text = stringResource(R.string.quick_log_confidence_label), style = MaterialTheme.typography.labelMedium)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        options.forEach { (confidence, labelRes) ->
            FilterChip(
                selected = selected == confidence,
                onClick = { onSelect(confidence) },
                label = { Text(stringResource(labelRes)) },
                modifier = Modifier.testTag("quick_log_confidence_${confidence.id}"),
            )
        }
    }
}

@Composable
private fun QuantityAndUnitSection(
    mode: QuickLogMode,
    uiState: QuickLogUiState,
    viewModel: QuickLogViewModel,
) {
    OutlinedTextField(
        value = uiState.quantity,
        onValueChange = viewModel::setQuantity,
        label = { Text(stringResource(R.string.quick_log_quantity_label)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth().testTag("quick_log_quantity_input"),
    )
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        val units = unitOptionsForMode(mode, uiState.unitSystem)
        units.forEach { option ->
            FilterChip(
                selected = uiState.selectedDisplayUnit == option,
                onClick = { viewModel.setDisplayUnit(option) },
                label = { Text(stringResource(option.labelRes)) },
                modifier = Modifier.testTag("quick_log_unit_${option.id}"),
            )
        }
    }
}

internal fun unitOptionsForMode(
    mode: QuickLogMode,
    unitSystem: UnitSystem,
): List<QuickLogDisplayUnit> =
    when (mode) {
        QuickLogMode.Water ->
            if (unitSystem == UnitSystem.IMPERIAL) {
                listOf(QuickLogDisplayUnit.US_GALLON, QuickLogDisplayUnit.CONTAINER, QuickLogDisplayUnit.LITRE)
            } else {
                listOf(QuickLogDisplayUnit.LITRE, QuickLogDisplayUnit.MILLILITRE, QuickLogDisplayUnit.CONTAINER)
            }
        QuickLogMode.Harvest, QuickLogMode.HarvestLoss ->
            if (unitSystem == UnitSystem.IMPERIAL) {
                listOf(
                    QuickLogDisplayUnit.POUND,
                    QuickLogDisplayUnit.OUNCE,
                    QuickLogDisplayUnit.COUNT,
                    QuickLogDisplayUnit.BASKET,
                    QuickLogDisplayUnit.BUNCH,
                )
            } else {
                listOf(
                    QuickLogDisplayUnit.KILOGRAM,
                    QuickLogDisplayUnit.GRAM,
                    QuickLogDisplayUnit.COUNT,
                    QuickLogDisplayUnit.BASKET,
                    QuickLogDisplayUnit.BUNCH,
                )
            }
        else ->
            if (unitSystem == UnitSystem.IMPERIAL) {
                listOf(
                    QuickLogDisplayUnit.COUNT,
                    QuickLogDisplayUnit.US_GALLON,
                    QuickLogDisplayUnit.OUNCE,
                    QuickLogDisplayUnit.POUND,
                )
            } else {
                listOf(
                    QuickLogDisplayUnit.COUNT,
                    QuickLogDisplayUnit.LITRE,
                    QuickLogDisplayUnit.GRAM,
                    QuickLogDisplayUnit.KILOGRAM,
                )
            }
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HarvestLossDetailsSection(
    selectedCause: HarvestLossCause,
    selectedSeverity: HarvestLossSeverity,
    onSelectCause: (HarvestLossCause) -> Unit,
    onSelectSeverity: (HarvestLossSeverity) -> Unit,
) {
    Text(text = stringResource(R.string.quick_log_loss_cause_label), style = MaterialTheme.typography.labelMedium)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        HarvestLossCause.entries.forEach { cause ->
            FilterChip(
                selected = selectedCause == cause,
                onClick = { onSelectCause(cause) },
                label = { Text(stringResource(harvestLossCauseLabelRes(cause))) },
                modifier = Modifier.testTag("quick_log_loss_cause_${cause.id}"),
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
                selected = selectedSeverity == sev,
                onClick = { onSelectSeverity(sev) },
                label = { Text(stringResource(harvestLossSeverityLabelRes(sev))) },
                modifier = Modifier.testTag("quick_log_loss_severity_${sev.id}"),
            )
        }
    }
}
