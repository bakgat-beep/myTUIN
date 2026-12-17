package com.mytuin.gardenplanner.ui.plants

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.plant.DaysToMaturityRange
import com.mytuin.gardenplanner.domain.plant.ResolvedCultivarTraits
import com.mytuin.gardenplanner.domain.plant.ResolvedTrait
import com.mytuin.gardenplanner.domain.usecases.plant.CultivarDraft
import com.mytuin.gardenplanner.domain.validation.NumberInputParser
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GrowthHabit
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.ui.components.labels.dataOriginLabelRes
import com.mytuin.gardenplanner.ui.components.labels.frostSensitivityLabelRes
import com.mytuin.gardenplanner.ui.components.labels.growthHabitLabelRes
import com.mytuin.gardenplanner.ui.components.labels.lightRequirementLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing
import com.mytuin.gardenplanner.ui.theme.TouchTarget

@Composable
fun CultivarsCard(
    cultivarDetails: List<ResolvedCultivarTraits>,
    onCultivarClick: (ResolvedCultivarTraits) -> Unit,
    onAddCultivarClick: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth().testTag("plant_detail_cultivars_card")) {
        Column(modifier = Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.plant_detail_section_cultivars),
                    style = MaterialTheme.typography.titleMedium,
                )
                TextButton(
                    onClick = onAddCultivarClick,
                    modifier = Modifier.testTag("plant_detail_add_cultivar_button"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.padding(end = Spacing.xs))
                    Text(stringResource(R.string.plant_detail_add_cultivar_action))
                }
            }
            if (cultivarDetails.isEmpty()) {
                Text(
                    text = stringResource(R.string.plant_detail_no_cultivars),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                cultivarDetails.forEach { resolved ->
                    CultivarListRow(resolved = resolved, onClick = { onCultivarClick(resolved) })
                }
            }
        }
    }
}

@Composable
private fun CultivarListRow(
    resolved: ResolvedCultivarTraits,
    onClick: () -> Unit,
) {
    val cultivar = resolved.cultivar
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = TouchTarget.minimum)
                .clickable(onClick = onClick)
                .padding(vertical = Spacing.xs)
                .testTag("cultivar_row_${cultivar.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Filled.Eco,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(end = Spacing.s),
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(cultivar.name, style = MaterialTheme.typography.bodyLarge)
                if (cultivar.dataOrigin != DataOrigin.BUILT_IN) {
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.extraSmall) {
                        Text(
                            text = stringResource(dataOriginLabelRes(cultivar.dataOrigin)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            cultivar.description?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CultivarDetailSheet(
    resolved: ResolvedCultivarTraits,
    unitSystem: UnitSystem,
    onDismiss: () -> Unit,
    onEditCultivar: () -> Unit,
    onAddCultivar: () -> Unit,
    onDeleteCultivar: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        CultivarDetailSheetBody(
            resolved = resolved,
            unitSystem = unitSystem,
            onEditCultivar = onEditCultivar,
            onAddCultivar = onAddCultivar,
            onDeleteCultivar = onDeleteCultivar,
        )
    }
}

@Composable
private fun CultivarDetailSheetBody(
    resolved: ResolvedCultivarTraits,
    unitSystem: UnitSystem,
    onEditCultivar: () -> Unit,
    onAddCultivar: () -> Unit,
    onDeleteCultivar: (() -> Unit)? = null,
) {
    val cultivar = resolved.cultivar
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenMargin)
                .padding(bottom = Spacing.xl)
                .testTag("cultivar_detail_sheet"),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        CultivarSheetHeader(cultivar = cultivar)
        cultivar.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        cultivar.notes?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        HorizontalDivider()
        CultivarResolvedTraitsList(resolved = resolved, parentName = resolved.parentPlant.canonicalName, unitSystem = unitSystem)
        resolved.diseaseResistanceNotes?.let { CultivarResistanceBanner(notes = it) }
        Spacer(Modifier.height(Spacing.xs))
        CultivarSheetActions(
            onEditCultivar = onEditCultivar,
            onAddCultivar = onAddCultivar,
            onDeleteCultivar = onDeleteCultivar,
        )
    }
}

@Composable
private fun CultivarSheetHeader(cultivar: Cultivar) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(cultivar.name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.small) {
            Text(
                text = stringResource(dataOriginLabelRes(cultivar.dataOrigin)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun CultivarResistanceBanner(notes: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(Spacing.s)) {
            Text(
                text = stringResource(R.string.cultivar_disease_resistance_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(text = notes, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun CultivarSheetActions(
    onEditCultivar: () -> Unit,
    onAddCultivar: () -> Unit,
    onDeleteCultivar: (() -> Unit)? = null,
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Button(
            onClick = onAddCultivar,
            modifier = Modifier.fillMaxWidth().testTag("cultivar_add_button"),
        ) {
            Text(stringResource(R.string.cultivar_add_to_garden_action))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            OutlinedButton(
                onClick = onEditCultivar,
                modifier = Modifier.weight(1f).testTag("cultivar_edit_button"),
            ) {
                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.padding(end = Spacing.xs))
                Text(stringResource(R.string.plant_detail_edit_cultivar_action))
            }
            if (onDeleteCultivar != null) {
                OutlinedButton(
                    onClick = onDeleteCultivar,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.weight(1f).testTag("cultivar_delete_button"),
                ) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.padding(end = Spacing.xs))
                    Text(stringResource(R.string.cultivar_delete_action))
                }
            }
        }
    }
}

@Composable
private fun CultivarResolvedTraitsList(
    resolved: ResolvedCultivarTraits,
    parentName: String,
    unitSystem: UnitSystem,
) {
    resolved.daysToMaturity.value?.let { dtm ->
        CultivarTraitRow(
            label = stringResource(R.string.plant_num_days_maturity),
            value = formatDaysRange(dtm),
            isOverridden = resolved.daysToMaturity.isOverridden,
            parentName = parentName,
        )
    }
    CultivarLengthRow(
        label = stringResource(R.string.plant_num_spacing),
        trait = resolved.spacingCm,
        unitSystem = unitSystem,
        parentName = parentName,
    )
    CultivarLengthRow(
        label = stringResource(R.string.plant_num_mature_height),
        trait = resolved.matureHeightCm,
        unitSystem = unitSystem,
        parentName = parentName,
    )
    resolved.lightRequirement.value?.let { light ->
        CultivarTraitRow(
            label = stringResource(R.string.plant_detail_light_label),
            value = stringResource(lightRequirementLabelRes(light)),
            isOverridden = resolved.lightRequirement.isOverridden,
            parentName = parentName,
        )
    }
    resolved.frostSensitivity.value?.let { frost ->
        CultivarTraitRow(
            label = stringResource(R.string.plant_detail_frost_label),
            value = stringResource(frostSensitivityLabelRes(frost)),
            isOverridden = resolved.frostSensitivity.isOverridden,
            parentName = parentName,
        )
    }
    resolved.growthHabit.value?.let { habit ->
        CultivarTraitRow(
            label = stringResource(R.string.plant_detail_habit_label),
            value = stringResource(growthHabitLabelRes(habit)),
            isOverridden = resolved.growthHabit.isOverridden,
            parentName = parentName,
        )
    }
    resolved.containerSuitable.value?.let { suitable ->
        CultivarTraitRow(
            label = stringResource(R.string.plant_detail_container_label),
            value = stringResource(if (suitable) R.string.common_yes else R.string.common_no),
            isOverridden = resolved.containerSuitable.isOverridden,
            parentName = parentName,
        )
    }
}

@Composable
private fun CultivarLengthRow(
    label: String,
    trait: ResolvedTrait<Double>,
    unitSystem: UnitSystem,
    parentName: String,
) {
    val valueCm = trait.value ?: return
    val (converted, unitLabel) = UnitConverter.convertForDisplay(valueCm, QuantityUnit.CENTIMETRE, unitSystem)
    val text = "${UnitConverter.formatNumber(converted)} $unitLabel"
    CultivarTraitRow(label = label, value = text, isOverridden = trait.isOverridden, parentName = parentName)
}

@Composable
private fun CultivarTraitRow(
    label: String,
    value: String,
    isOverridden: Boolean,
    parentName: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text =
                    if (isOverridden) {
                        stringResource(R.string.cultivar_badge_override)
                    } else {
                        stringResource(R.string.cultivar_badge_inherited, parentName)
                    },
                style = MaterialTheme.typography.labelSmall,
                color = if (isOverridden) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun formatDaysRange(range: DaysToMaturityRange): String =
    when {
        range.min != null && range.max != null -> stringResource(R.string.cultivar_days_range_format, range.min, range.max)
        range.typical != null -> stringResource(R.string.cultivar_days_single_format, range.typical)
        else -> stringResource(R.string.cultivar_days_single_format, range.min ?: range.max ?: 0)
    }

@Suppress("LongParameterList")
@Composable
fun CultivarEditorDialog(
    plantId: String,
    initial: ResolvedCultivarTraits?,
    initialOverride: CultivarTraitOverride?,
    isSaving: Boolean,
    errorMessage: String?,
    onSave: (CultivarDraft) -> Unit,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val existing = initial?.cultivar
    var form by remember(existing?.id) {
        mutableStateOf(CultivarEditorFormState.from(existing, initialOverride))
    }
    var validationErrorRes by remember(existing?.id) { mutableStateOf<Int?>(null) }
    val resolvedError = validationErrorRes?.let { stringResource(it) } ?: errorMessage

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (existing == null) R.string.cultivar_editor_create_title else R.string.cultivar_editor_edit_title,
                ),
            )
        },
        text = {
            CultivarEditorDialogBody(
                form = form,
                errorMessage = resolvedError,
                onDelete = if (existing != null) onDelete else null,
                onFormChange = {
                    validationErrorRes = null
                    form = it
                },
            )
        },
        confirmButton = {
            Button(
                enabled = !isSaving,
                modifier = Modifier.testTag("cultivar_editor_save_button"),
                onClick = {
                    val errorRes = form.validateErrorRes()
                    if (errorRes != null) {
                        validationErrorRes = errorRes
                    } else {
                        onSave(
                            form.toDraft(plantId = plantId, existingId = existing?.id),
                        )
                    }
                },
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

private data class CultivarEditorFormState(
    val name: String,
    val description: String,
    val notes: String,
    val dtmMin: String,
    val dtmMax: String,
    val spacing: String,
    val height: String,
    val resistance: String,
    val light: LightRequirement?,
    val frost: FrostSensitivity?,
    val growthHabit: GrowthHabit?,
    val containerSuitable: Boolean?,
) {
    fun validateErrorRes(): Int? {
        val minDtm = dtmMin.takeIf { it.isNotBlank() }?.let(NumberInputParser::parsePositiveInt)
        val maxDtm = dtmMax.takeIf { it.isNotBlank() }?.let(NumberInputParser::parsePositiveInt)
        return when {
            name.isBlank() -> R.string.cultivar_error_name_required
            dtmMin.isNotBlank() && minDtm == null -> R.string.cultivar_error_dtm_min_positive
            dtmMax.isNotBlank() && maxDtm == null -> R.string.cultivar_error_dtm_max_positive
            minDtm != null && maxDtm != null && minDtm > maxDtm -> R.string.cultivar_error_dtm_order
            spacing.isNotBlank() && NumberInputParser.parsePositiveDouble(spacing) == null -> R.string.cultivar_error_spacing_positive
            height.isNotBlank() && NumberInputParser.parsePositiveDouble(height) == null -> R.string.cultivar_error_height_positive
            else -> null
        }
    }

    fun toDraft(
        plantId: String,
        existingId: String?,
    ): CultivarDraft =
        CultivarDraft(
            cultivarId = existingId,
            plantId = plantId,
            name = name,
            description = description,
            notes = notes,
            daysToMaturityMin = NumberInputParser.parsePositiveInt(dtmMin),
            daysToMaturityMax = NumberInputParser.parsePositiveInt(dtmMax),
            spacingCm = NumberInputParser.parsePositiveDouble(spacing),
            matureHeightCm = NumberInputParser.parsePositiveDouble(height),
            frostSensitivity = frost,
            lightRequirement = light,
            growthHabit = growthHabit,
            containerSuitable = containerSuitable,
            diseaseResistanceNotes = resistance,
        )

    companion object {
        fun from(
            existing: Cultivar?,
            override: CultivarTraitOverride?,
        ): CultivarEditorFormState =
            CultivarEditorFormState(
                name = existing?.name.orEmpty(),
                description = existing?.description.orEmpty(),
                notes = existing?.notes.orEmpty(),
                dtmMin = override?.daysToMaturityMin?.toString().orEmpty(),
                dtmMax = override?.daysToMaturityMax?.toString().orEmpty(),
                spacing = override?.spacingCm?.toString().orEmpty(),
                height = override?.matureHeightCm?.toString().orEmpty(),
                resistance = override?.diseaseResistanceNotes.orEmpty(),
                light = override?.lightRequirement,
                frost = override?.frostSensitivity,
                growthHabit = override?.growthHabit,
                containerSuitable = override?.containerSuitable,
            )
    }
}

@Composable
private fun CultivarEditorDialogBody(
    form: CultivarEditorFormState,
    errorMessage: String?,
    onDelete: (() -> Unit)?,
    onFormChange: (CultivarEditorFormState) -> Unit,
) {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        CultivarEditorMetricFields(form = form, onFormChange = onFormChange)
        CultivarEditorTraitChips(form = form, onFormChange = onFormChange)
        OutlinedTextField(
            value = form.resistance,
            onValueChange = { onFormChange(form.copy(resistance = it)) },
            label = { Text(stringResource(R.string.cultivar_editor_resistance_label)) },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = form.notes,
            onValueChange = { onFormChange(form.copy(notes = it)) },
            label = { Text(stringResource(R.string.cultivar_editor_notes_label)) },
            modifier = Modifier.fillMaxWidth(),
        )
        errorMessage?.let { err ->
            Text(text = err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        if (onDelete != null) {
            TextButton(
                onClick = onDelete,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("cultivar_editor_delete_button"),
            ) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.padding(end = Spacing.xs))
                Text(stringResource(R.string.cultivar_delete_action))
            }
        }
    }
}

@Composable
private fun CultivarEditorMetricFields(
    form: CultivarEditorFormState,
    onFormChange: (CultivarEditorFormState) -> Unit,
) {
    OutlinedTextField(
        value = form.name,
        onValueChange = { onFormChange(form.copy(name = it)) },
        label = { Text(stringResource(R.string.cultivar_editor_name_label)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("cultivar_name_input"),
    )
    OutlinedTextField(
        value = form.description,
        onValueChange = { onFormChange(form.copy(description = it)) },
        label = { Text(stringResource(R.string.cultivar_editor_description_label)) },
        modifier = Modifier.fillMaxWidth(),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        OutlinedTextField(
            value = form.dtmMin,
            onValueChange = { onFormChange(form.copy(dtmMin = it)) },
            label = { Text(stringResource(R.string.cultivar_editor_dtm_min_label)) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = form.dtmMax,
            onValueChange = { onFormChange(form.copy(dtmMax = it)) },
            label = { Text(stringResource(R.string.cultivar_editor_dtm_max_label)) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        OutlinedTextField(
            value = form.spacing,
            onValueChange = { onFormChange(form.copy(spacing = it)) },
            label = { Text(stringResource(R.string.cultivar_editor_spacing_label)) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = form.height,
            onValueChange = { onFormChange(form.copy(height = it)) },
            label = { Text(stringResource(R.string.cultivar_editor_height_label)) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CultivarEditorTraitChips(
    form: CultivarEditorFormState,
    onFormChange: (CultivarEditorFormState) -> Unit,
) {
    Text(stringResource(R.string.plant_detail_light_label), style = MaterialTheme.typography.labelMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        LightRequirement.entries.filter { it != LightRequirement.UNKNOWN }.forEach { opt ->
            FilterChip(
                selected = form.light == opt,
                onClick = { onFormChange(form.copy(light = if (form.light == opt) null else opt)) },
                label = { Text(stringResource(lightRequirementLabelRes(opt))) },
            )
        }
    }
    Text(stringResource(R.string.plant_detail_frost_label), style = MaterialTheme.typography.labelMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        FrostSensitivity.entries.filter { it != FrostSensitivity.UNKNOWN }.forEach { opt ->
            FilterChip(
                selected = form.frost == opt,
                onClick = { onFormChange(form.copy(frost = if (form.frost == opt) null else opt)) },
                label = { Text(stringResource(frostSensitivityLabelRes(opt))) },
            )
        }
    }
    Text(stringResource(R.string.plant_detail_habit_label), style = MaterialTheme.typography.labelMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        GrowthHabit.entries.filter { it != GrowthHabit.UNKNOWN }.forEach { opt ->
            FilterChip(
                selected = form.growthHabit == opt,
                onClick = { onFormChange(form.copy(growthHabit = if (form.growthHabit == opt) null else opt)) },
                label = { Text(stringResource(growthHabitLabelRes(opt))) },
                modifier = Modifier.testTag("cultivar_habit_chip_${opt.id}"),
            )
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        FilterChip(
            selected = form.containerSuitable == true,
            onClick = { onFormChange(form.copy(containerSuitable = if (form.containerSuitable == true) null else true)) },
            label = { Text(stringResource(R.string.plants_filter_container_only)) },
        )
    }
}
