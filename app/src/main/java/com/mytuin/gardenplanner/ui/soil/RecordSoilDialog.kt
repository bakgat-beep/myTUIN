package com.mytuin.gardenplanner.ui.soil

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.NewSource
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.ui.components.ErrorState
import com.mytuin.gardenplanner.ui.components.labels.observationTypeLabelRes
import com.mytuin.gardenplanner.ui.sources.SourceCitationPickerRow
import com.mytuin.gardenplanner.ui.theme.Spacing

@Composable
fun RecordSoilDialog(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    initialSpaceId: String? = null,
    initialTab: SoilEntryTab? = null,
    initialAreaId: String? = null,
    viewModel: RecordSoilViewModel = hiltViewModel(),
) {
    var hasInitialized by rememberSaveable(initialSpaceId, initialTab, initialAreaId) { mutableStateOf(false) }
    LaunchedEffect(initialSpaceId, initialTab, initialAreaId) {
        if (!hasInitialized) {
            viewModel.initialize(initialSpaceId, initialTab, initialAreaId)
            hasInitialized = true
        }
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.soil_dialog_title), style = MaterialTheme.typography.titleLarge) },
        text = {
            val loadErrorRes = uiState.loadErrorRes
            when {
                uiState.isLoading ->
                    Box(
                        modifier = modifier.fillMaxWidth().padding(vertical = Spacing.xl),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                loadErrorRes != null ->
                    ErrorState(
                        message = stringResource(loadErrorRes),
                        onRetry = viewModel::retryLoad,
                        modifier = modifier.fillMaxWidth(),
                    )
                else ->
                    RecordSoilDialogBody(
                        uiState = uiState,
                        viewModel = viewModel,
                        modifier = modifier,
                    )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { viewModel.save(onSuccess = onDismiss) },
                enabled = !uiState.isSaving && !uiState.isLoading && uiState.loadErrorRes == null,
                modifier = Modifier.testTag("soil_dialog_save_button"),
            ) {
                if (uiState.isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(stringResource(R.string.form_action_save))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("soil_dialog_cancel_button")) {
                Text(stringResource(R.string.form_action_cancel))
            }
        },
    )
}

@Composable
private fun RecordSoilDialogBody(
    uiState: RecordSoilUiState,
    viewModel: RecordSoilViewModel,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        if (uiState.areas.isNotEmpty()) {
            AreaTargetSelector(uiState = uiState, onSelectArea = viewModel::selectArea)
        }
        if (uiState.growingSpaces.isNotEmpty()) {
            SpaceTargetSelector(uiState = uiState, onSelectSpace = viewModel::selectSpace)
        }
        SoilTabSelector(activeTab = uiState.activeTab, onSelectTab = viewModel::selectTab)
        Text(
            text = stringResource(R.string.soil_record_guidance_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (uiState.activeTab == SoilEntryTab.MEASUREMENT) {
            MeasurementEntrySection(
                selectedOption = uiState.selectedMeasurement,
                value = uiState.measurementValue,
                unitSystem = uiState.unitSystem,
                availableSources = uiState.availableSources,
                selectedSourceId = uiState.selectedSourceId,
                onSelectOption = viewModel::selectMeasurement,
                onValueChange = viewModel::setMeasurementValue,
                onSelectSource = { source -> viewModel.selectSource(source.id) },
                onClearSource = { viewModel.selectSource(null) },
                onCreateNewSource = viewModel::createAndSelectSource,
            )
        } else {
            ObservationEntrySection(
                selectedType = uiState.observationType,
                selectedPresets = uiState.selectedPresets,
                onSelectType = viewModel::setObservationType,
                onTogglePreset = viewModel::togglePreset,
            )
        }
        OutlinedTextField(
            value = uiState.notes,
            onValueChange = viewModel::setNotes,
            label = { Text(stringResource(R.string.quick_log_notes_label)) },
            minLines = 2,
            maxLines = 3,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth().testTag("soil_dialog_notes_input"),
        )
        val resolvedError = uiState.errorMessageRes?.let { stringResource(it) } ?: uiState.errorMessage
        resolvedError?.let { err ->
            Text(text = err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun AreaTargetSelector(
    uiState: RecordSoilUiState,
    onSelectArea: (String?) -> Unit,
) {
    Text(text = stringResource(R.string.soil_target_area_optional), style = MaterialTheme.typography.labelMedium)
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        FilterChip(
            selected = uiState.selectedAreaId == null && uiState.selectedSpaceId == null,
            onClick = { onSelectArea(null) },
            label = { Text(stringResource(R.string.soil_target_whole_garden)) },
            modifier = Modifier.testTag("soil_area_none"),
        )
        uiState.areas.forEach { area ->
            FilterChip(
                selected = uiState.selectedAreaId == area.id && uiState.selectedSpaceId == null,
                onClick = { onSelectArea(area.id) },
                label = { Text(area.name) },
                modifier = Modifier.testTag("soil_area_${area.id}"),
            )
        }
    }
}

@Composable
private fun SpaceTargetSelector(
    uiState: RecordSoilUiState,
    onSelectSpace: (String?) -> Unit,
) {
    Text(text = stringResource(R.string.quick_log_target_space_optional), style = MaterialTheme.typography.labelMedium)
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        FilterChip(
            selected = uiState.selectedSpaceId == null,
            onClick = { onSelectSpace(null) },
            label = { Text(stringResource(R.string.soil_target_whole_garden)) },
            modifier = Modifier.testTag("soil_space_garden"),
        )
        uiState.growingSpaces.forEach { space ->
            FilterChip(
                selected = uiState.selectedSpaceId == space.id,
                onClick = { onSelectSpace(space.id) },
                label = { Text(space.name) },
                modifier = Modifier.testTag("soil_space_${space.id}"),
            )
        }
    }
}

@Composable
private fun SoilTabSelector(
    activeTab: SoilEntryTab,
    onSelectTab: (SoilEntryTab) -> Unit,
) {
    val tabs = SoilEntryTab.entries
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        tabs.forEachIndexed { index, tab ->
            val label =
                if (tab == SoilEntryTab.MEASUREMENT) {
                    stringResource(R.string.soil_tab_measurement)
                } else {
                    stringResource(R.string.soil_tab_observation)
                }
            SegmentedButton(
                selected = activeTab == tab,
                onClick = { onSelectTab(tab) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
                modifier = Modifier.testTag("soil_tab_${tab.name.lowercase()}"),
            ) {
                Text(label)
            }
        }
    }
}

@Suppress("LongParameterList")
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MeasurementEntrySection(
    selectedOption: SoilMeasurementOption,
    value: String,
    unitSystem: UnitSystem,
    availableSources: List<Source>,
    selectedSourceId: String?,
    onSelectOption: (SoilMeasurementOption) -> Unit,
    onValueChange: (String) -> Unit,
    onSelectSource: (Source) -> Unit,
    onClearSource: () -> Unit,
    onCreateNewSource: (NewSource) -> Unit,
) {
    Text(text = stringResource(R.string.soil_measurement_property_label), style = MaterialTheme.typography.labelMedium)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        SoilMeasurementOption.entries.forEach { opt ->
            FilterChip(
                selected = selectedOption == opt,
                onClick = { onSelectOption(opt) },
                label = { Text(measurementOptionLabel(opt, unitSystem)) },
                modifier = Modifier.testTag("soil_prop_${opt.property.id}"),
            )
        }
    }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(measurementOptionLabel(selectedOption, unitSystem)) },
        placeholder = { Text(measurementOptionHint(selectedOption, unitSystem)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("soil_measurement_value_input"),
    )
    SourceCitationPickerRow(
        labelRes = R.string.measurement_source_optional_label,
        pickActionRes = R.string.measurement_source_pick_action,
        clearContentDescRes = R.string.measurement_source_clear_cd,
        availableSources = availableSources,
        selectedSourceId = selectedSourceId,
        onSelectSource = onSelectSource,
        onClearSelection = onClearSource,
        onCreateNewSource = onCreateNewSource,
        testTagPrefix = "soil_measurement_source",
    )
}

@Composable
private fun measurementOptionLabel(
    option: SoilMeasurementOption,
    unitSystem: UnitSystem,
): String =
    if (option == SoilMeasurementOption.TEMPERATURE && unitSystem == UnitSystem.IMPERIAL) {
        stringResource(R.string.soil_measurement_temp_f)
    } else {
        stringResource(option.labelRes)
    }

@Composable
private fun measurementOptionHint(
    option: SoilMeasurementOption,
    unitSystem: UnitSystem,
): String =
    if (option == SoilMeasurementOption.TEMPERATURE && unitSystem == UnitSystem.IMPERIAL) {
        stringResource(R.string.soil_measurement_temp_f_hint)
    } else {
        stringResource(option.hintRes)
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ObservationEntrySection(
    selectedType: ObservationType,
    selectedPresets: Set<SoilConditionPreset>,
    onSelectType: (ObservationType) -> Unit,
    onTogglePreset: (SoilConditionPreset) -> Unit,
) {
    Text(text = stringResource(R.string.soil_observation_presets_label), style = MaterialTheme.typography.labelMedium)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        SoilConditionPreset.entries.forEach { preset ->
            FilterChip(
                selected = preset in selectedPresets,
                onClick = { onTogglePreset(preset) },
                label = { Text(stringResource(preset.labelRes)) },
                modifier = Modifier.testTag("soil_preset_${preset.name.lowercase()}"),
            )
        }
    }
    Text(text = stringResource(R.string.quick_log_observation_summary), style = MaterialTheme.typography.labelMedium)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        listOf(ObservationType.SOIL, ObservationType.ENVIRONMENT, ObservationType.WATER).forEach { type ->
            FilterChip(
                selected = selectedType == type,
                onClick = { onSelectType(type) },
                label = { Text(stringResource(observationTypeLabelRes(type))) },
                modifier = Modifier.testTag("soil_obs_type_${type.id}"),
            )
        }
    }
}
