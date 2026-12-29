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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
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
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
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
import com.mytuin.gardenplanner.ui.components.PlantIcon
import com.mytuin.gardenplanner.ui.components.PlantIconPickerField
import com.mytuin.gardenplanner.ui.components.PlantIconResolver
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
        PlantIcon(
            kind =
                PlantIconResolver.resolve(
                    plantId = resolved.parentPlant.id,
                    plantName = resolved.parentPlant.canonicalName,
                    family = resolved.parentPlant.family,
                    plantIconKey = resolved.parentPlant.iconKey,
                    cultivarIconKey = cultivar.iconKey,
                ),
            modifier = Modifier.padding(end = Spacing.s).size(28.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = cultivar.name,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (cultivar.dataOrigin != DataOrigin.BUILT_IN) {
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.extraSmall) {
                        Text(
                            text = stringResource(dataOriginLabelRes(cultivar.dataOrigin)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            cultivar.description?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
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
        CultivarSheetHeader(cultivar = cultivar, parentPlant = resolved.parentPlant)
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
private fun CultivarSheetHeader(
    cultivar: Cultivar,
    parentPlant: Plant,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlantIcon(
            kind =
                PlantIconResolver.resolve(
                    plantId = parentPlant.id,
                    plantName = parentPlant.canonicalName,
                    family = parentPlant.family,
                    plantIconKey = parentPlant.iconKey,
                    cultivarIconKey = cultivar.iconKey,
                ),
            modifier = Modifier.size(32.dp),
        )
        Text(
            text = cultivar.name,
            style = MaterialTheme.typography.headlineSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.small) {
            Text(
                text = stringResource(dataOriginLabelRes(cultivar.dataOrigin)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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
    unitSystem: UnitSystem = UnitSystem.DEFAULT,
    parentPlant: Plant? = null,
) {
    val existing = initial?.cultivar
    val resolvedParent = parentPlant ?: initial?.parentPlant
    var form by rememberSaveable(
        existing?.id,
        stateSaver = CultivarEditorFormState.Saver,
    ) {
        mutableStateOf(CultivarEditorFormState.from(existing, initialOverride, unitSystem))
    }
    var fieldError by rememberSaveable(
        existing?.id,
        stateSaver = CultivarFieldError.Saver,
    ) {
        mutableStateOf<CultivarFieldError?>(null)
    }
    val resolvedError = fieldError?.let { stringResource(it.messageRes) } ?: errorMessage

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
            Column(modifier = Modifier.fillMaxWidth()) {
                CultivarEditorDialogBody(
                    form = form,
                    parentPlant = resolvedParent,
                    unitSystem = form.formUnitSystem,
                    fieldError = fieldError,
                    onDelete = if (existing != null) onDelete else null,
                    onFormChange = {
                        fieldError = null
                        form = it
                    },
                    modifier = Modifier.weight(1f, fill = false),
                )
                resolvedError?.let { err ->
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(top = Spacing.s)
                                .testTag("cultivar_editor_pinned_error"),
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = Spacing.s, vertical = Spacing.xs),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving,
                modifier = Modifier.testTag("cultivar_editor_save_button"),
                onClick = {
                    val error = form.validateFieldError()
                    if (error != null) {
                        fieldError = error
                    } else {
                        onSave(
                            form.toDraft(
                                plantId = plantId,
                                existingId = existing?.id,
                                unitSystem = form.formUnitSystem,
                            ),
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

private enum class CultivarErrorField {
    NAME,
    DTM_MIN,
    DTM_TYPICAL,
    DTM_MAX,
    DTM_ORDER,
    SPACING,
    HEIGHT,
    WIDTH,
}

private data class CultivarFieldError(
    val field: CultivarErrorField,
    val messageRes: Int,
) {
    companion object {
        val Saver =
            listSaver<CultivarFieldError?, String>(
                save = { err ->
                    if (err == null) emptyList() else listOf(err.field.name, err.messageRes.toString())
                },
                restore = { list ->
                    if (list.size != 2) {
                        null
                    } else {
                        val field = CultivarErrorField.entries.firstOrNull { it.name == list[0] }
                        val res = list[1].toIntOrNull()
                        if (field != null && res != null) CultivarFieldError(field, res) else null
                    }
                },
            )
    }
}

private data class CultivarEditorFormState(
    val name: String,
    val description: String,
    val notes: String,
    val iconKey: String?,
    val dtmMin: String,
    val dtmTypical: String,
    val dtmMax: String,
    val spacing: String,
    val height: String,
    val width: String,
    val resistance: String,
    val light: LightRequirement?,
    val frost: FrostSensitivity?,
    val growthHabit: GrowthHabit?,
    val containerSuitable: Boolean?,
    val initialSpacingText: String = "",
    val initialHeightText: String = "",
    val initialWidthText: String = "",
    val initialSpacingCm: Double? = null,
    val initialHeightCm: Double? = null,
    val initialWidthCm: Double? = null,
    val formUnitSystem: UnitSystem = UnitSystem.DEFAULT,
) {
    fun validateFieldError(): CultivarFieldError? {
        val minDtm = dtmMin.takeIf { it.isNotBlank() }?.let(NumberInputParser::parsePositiveInt)
        val typDtm = dtmTypical.takeIf { it.isNotBlank() }?.let(NumberInputParser::parsePositiveInt)
        val maxDtm = dtmMax.takeIf { it.isNotBlank() }?.let(NumberInputParser::parsePositiveInt)
        return when {
            name.isBlank() -> CultivarFieldError(CultivarErrorField.NAME, R.string.cultivar_error_name_required)
            dtmMin.isNotBlank() && minDtm == null ->
                CultivarFieldError(CultivarErrorField.DTM_MIN, R.string.cultivar_error_dtm_min_positive)
            dtmTypical.isNotBlank() && typDtm == null ->
                CultivarFieldError(CultivarErrorField.DTM_TYPICAL, R.string.cultivar_error_dtm_typical_positive)
            dtmMax.isNotBlank() && maxDtm == null ->
                CultivarFieldError(CultivarErrorField.DTM_MAX, R.string.cultivar_error_dtm_max_positive)
            minDtm != null && maxDtm != null && minDtm > maxDtm ->
                CultivarFieldError(CultivarErrorField.DTM_ORDER, R.string.cultivar_error_dtm_order)
            spacing.isNotBlank() && NumberInputParser.parsePositiveDouble(spacing) == null ->
                CultivarFieldError(CultivarErrorField.SPACING, R.string.cultivar_error_spacing_positive)
            height.isNotBlank() && NumberInputParser.parsePositiveDouble(height) == null ->
                CultivarFieldError(CultivarErrorField.HEIGHT, R.string.cultivar_error_height_positive)
            width.isNotBlank() && NumberInputParser.parsePositiveDouble(width) == null ->
                CultivarFieldError(CultivarErrorField.WIDTH, R.string.cultivar_error_width_positive)
            else -> null
        }
    }

    fun toDraft(
        plantId: String,
        existingId: String?,
        unitSystem: UnitSystem,
    ): CultivarDraft {
        val parsedDtmMin = NumberInputParser.parsePositiveInt(dtmMin)
        val parsedDtmTypical = NumberInputParser.parsePositiveInt(dtmTypical)
        val parsedDtmMax = NumberInputParser.parsePositiveInt(dtmMax)
        val spacingCm = resolveLengthCm(spacing, initialSpacingText, initialSpacingCm, unitSystem)
        val matureHeightCm = resolveLengthCm(height, initialHeightText, initialHeightCm, unitSystem)
        val matureWidthCm = resolveLengthCm(width, initialWidthText, initialWidthCm, unitSystem)
        return CultivarDraft(
            cultivarId = existingId,
            plantId = plantId,
            name = name,
            description = description,
            notes = notes,
            iconKey = iconKey,
            daysToMaturityMin = parsedDtmMin,
            daysToMaturityMax = parsedDtmMax,
            daysToMaturityTypical = parsedDtmTypical,
            spacingCm = spacingCm,
            matureHeightCm = matureHeightCm,
            matureWidthCm = matureWidthCm,
            frostSensitivity = frost,
            lightRequirement = light,
            growthHabit = growthHabit,
            containerSuitable = containerSuitable,
            diseaseResistanceNotes = resistance,
        )
    }

    private fun resolveLengthCm(
        raw: String,
        initialText: String,
        initialCm: Double?,
        unitSystem: UnitSystem,
    ): Double? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed == initialText && initialCm != null) return initialCm
        val parsed = NumberInputParser.parsePositiveDouble(trimmed) ?: return null
        return when (unitSystem) {
            UnitSystem.METRIC -> parsed
            UnitSystem.IMPERIAL -> UnitConverter.inchesToCm(parsed)
        }
    }

    companion object {
        val Saver =
            listSaver<CultivarEditorFormState, String>(
                save = { state ->
                    listOf(
                        state.name,
                        state.description,
                        state.notes,
                        state.iconKey.orEmpty(),
                        state.dtmMin,
                        state.dtmTypical,
                        state.dtmMax,
                        state.spacing,
                        state.height,
                        state.width,
                        state.resistance,
                        state.light?.id.orEmpty(),
                        state.frost?.id.orEmpty(),
                        state.growthHabit?.id.orEmpty(),
                        state.containerSuitable?.toString().orEmpty(),
                        state.initialSpacingText,
                        state.initialHeightText,
                        state.initialWidthText,
                        state.initialSpacingCm?.toString().orEmpty(),
                        state.initialHeightCm?.toString().orEmpty(),
                        state.initialWidthCm?.toString().orEmpty(),
                        state.formUnitSystem.name,
                    )
                },
                restore = { list ->
                    CultivarEditorFormState(
                        name = list[0],
                        description = list[1],
                        notes = list[2],
                        iconKey = list[3].takeIf { it.isNotEmpty() },
                        dtmMin = list[4],
                        dtmTypical = list[5],
                        dtmMax = list[6],
                        spacing = list[7],
                        height = list[8],
                        width = list[9],
                        resistance = list[10],
                        light = list[11].takeIf { it.isNotEmpty() }?.let { id -> LightRequirement.entries.firstOrNull { it.id == id } },
                        frost = list[12].takeIf { it.isNotEmpty() }?.let { id -> FrostSensitivity.entries.firstOrNull { it.id == id } },
                        growthHabit = list[13].takeIf { it.isNotEmpty() }?.let { id -> GrowthHabit.entries.firstOrNull { it.id == id } },
                        containerSuitable = list[14].takeIf { it.isNotEmpty() }?.toBooleanStrictOrNull(),
                        initialSpacingText = list[15],
                        initialHeightText = list[16],
                        initialWidthText = list[17],
                        initialSpacingCm = list[18].toDoubleOrNull(),
                        initialHeightCm = list[19].toDoubleOrNull(),
                        initialWidthCm = list[20].toDoubleOrNull(),
                        formUnitSystem =
                            list.getOrNull(21)?.let { saved ->
                                UnitSystem.entries.firstOrNull { it.name == saved }
                            } ?: UnitSystem.DEFAULT,
                    )
                },
            )

        fun from(
            existing: Cultivar?,
            override: CultivarTraitOverride?,
            unitSystem: UnitSystem = UnitSystem.DEFAULT,
        ): CultivarEditorFormState {
            val spacingText = formatLengthForEditor(override?.spacingCm, unitSystem)
            val heightText = formatLengthForEditor(override?.matureHeightCm, unitSystem)
            val widthText = formatLengthForEditor(override?.matureWidthCm, unitSystem)
            return CultivarEditorFormState(
                name = existing?.name.orEmpty(),
                description = existing?.description.orEmpty(),
                notes = existing?.notes.orEmpty(),
                iconKey = existing?.iconKey,
                dtmMin = override?.daysToMaturityMin?.toString().orEmpty(),
                dtmTypical = override?.daysToMaturityTypical?.toString().orEmpty(),
                dtmMax = override?.daysToMaturityMax?.toString().orEmpty(),
                spacing = spacingText,
                height = heightText,
                width = widthText,
                resistance = override?.diseaseResistanceNotes.orEmpty(),
                light = override?.lightRequirement,
                frost = override?.frostSensitivity,
                growthHabit = override?.growthHabit,
                containerSuitable = override?.containerSuitable,
                initialSpacingText = spacingText,
                initialHeightText = heightText,
                initialWidthText = widthText,
                initialSpacingCm = override?.spacingCm,
                initialHeightCm = override?.matureHeightCm,
                initialWidthCm = override?.matureWidthCm,
                formUnitSystem = unitSystem,
            )
        }

        private fun formatLengthForEditor(
            cmValue: Double?,
            unitSystem: UnitSystem,
        ): String {
            if (cmValue == null) return ""
            return when (unitSystem) {
                UnitSystem.METRIC -> if (cmValue % 1.0 == 0.0) cmValue.toInt().toString() else cmValue.toString()
                UnitSystem.IMPERIAL -> UnitConverter.formatNumber(UnitConverter.cmToInches(cmValue))
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun CultivarEditorDialogBody(
    form: CultivarEditorFormState,
    parentPlant: Plant?,
    unitSystem: UnitSystem,
    fieldError: CultivarFieldError?,
    onDelete: (() -> Unit)?,
    onFormChange: (CultivarEditorFormState) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        if (parentPlant != null && parentPlant.canonicalName.isNotBlank()) {
            CultivarParentHeader(parentPlant = parentPlant)
        }
        CultivarEditorIdentitySection(
            form = form,
            parentPlant = parentPlant,
            fieldError = fieldError,
            onFormChange = onFormChange,
        )
        HorizontalDivider()
        Text(stringResource(R.string.cultivar_editor_section_metrics), style = MaterialTheme.typography.titleSmall)
        CultivarEditorMetricFields(
            form = form,
            unitSystem = unitSystem,
            fieldError = fieldError,
            onFormChange = onFormChange,
        )
        HorizontalDivider()
        Text(stringResource(R.string.cultivar_editor_section_traits), style = MaterialTheme.typography.titleSmall)
        CultivarEditorTraitChips(form = form, onFormChange = onFormChange)
        HorizontalDivider()
        OutlinedTextField(
            value = form.resistance,
            onValueChange = { onFormChange(form.copy(resistance = it)) },
            label = { Text(stringResource(R.string.cultivar_editor_resistance_label)) },
            minLines = 2,
            modifier = Modifier.fillMaxWidth().testTag("cultivar_resistance_input"),
        )
        OutlinedTextField(
            value = form.notes,
            onValueChange = { onFormChange(form.copy(notes = it)) },
            label = { Text(stringResource(R.string.cultivar_editor_notes_label)) },
            minLines = 2,
            modifier = Modifier.fillMaxWidth().testTag("cultivar_notes_input"),
        )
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
private fun CultivarParentHeader(parentPlant: Plant) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.s, vertical = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            PlantIcon(
                kind =
                    PlantIconResolver.resolve(
                        plantId = parentPlant.id,
                        plantName = parentPlant.canonicalName,
                        family = parentPlant.family,
                        plantIconKey = parentPlant.iconKey,
                    ),
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = stringResource(R.string.cultivar_editor_parent_format, parentPlant.canonicalName),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CultivarEditorIdentitySection(
    form: CultivarEditorFormState,
    parentPlant: Plant?,
    fieldError: CultivarFieldError?,
    onFormChange: (CultivarEditorFormState) -> Unit,
) {
    val nameError = fieldError?.takeIf { it.field == CultivarErrorField.NAME }
    OutlinedTextField(
        value = form.name,
        onValueChange = { onFormChange(form.copy(name = it)) },
        label = { Text(stringResource(R.string.cultivar_editor_name_label)) },
        isError = nameError != null,
        supportingText = nameError?.let { err -> { Text(stringResource(err.messageRes)) } },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("cultivar_name_input"),
    )
    OutlinedTextField(
        value = form.description,
        onValueChange = { onFormChange(form.copy(description = it)) },
        label = { Text(stringResource(R.string.cultivar_editor_description_label)) },
        minLines = 2,
        modifier = Modifier.fillMaxWidth().testTag("cultivar_description_input"),
    )
    PlantIconPickerField(
        selectedIconKey = form.iconKey,
        automaticIcon =
            PlantIconResolver.resolve(
                plantId = parentPlant?.id,
                plantName = parentPlant?.canonicalName ?: form.name.ifBlank { null },
                family = parentPlant?.family,
                plantIconKey = parentPlant?.iconKey,
            ),
        onSelect = { onFormChange(form.copy(iconKey = it)) },
        inheritedLabel = true,
        testTagPrefix = "cultivar_editor_icon",
    )
}

@Composable
private fun CultivarEditorMetricFields(
    form: CultivarEditorFormState,
    unitSystem: UnitSystem,
    fieldError: CultivarFieldError?,
    onFormChange: (CultivarEditorFormState) -> Unit,
) {
    val spacingLabelRes =
        if (unitSystem == UnitSystem.IMPERIAL) {
            R.string.cultivar_editor_spacing_in_label
        } else {
            R.string.cultivar_editor_spacing_label
        }
    val heightLabelRes =
        if (unitSystem == UnitSystem.IMPERIAL) {
            R.string.cultivar_editor_height_in_label
        } else {
            R.string.cultivar_editor_height_label
        }
    val widthLabelRes =
        if (unitSystem == UnitSystem.IMPERIAL) {
            R.string.cultivar_editor_width_in_label
        } else {
            R.string.cultivar_editor_width_label
        }
    val dtmRowError =
        fieldError?.takeIf {
            it.field == CultivarErrorField.DTM_MIN ||
                it.field == CultivarErrorField.DTM_TYPICAL ||
                it.field == CultivarErrorField.DTM_MAX ||
                it.field == CultivarErrorField.DTM_ORDER
        }
    val spacingError = fieldError?.takeIf { it.field == CultivarErrorField.SPACING }
    val heightError = fieldError?.takeIf { it.field == CultivarErrorField.HEIGHT }
    val widthError = fieldError?.takeIf { it.field == CultivarErrorField.WIDTH }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        OutlinedTextField(
            value = form.dtmMin,
            onValueChange = { onFormChange(form.copy(dtmMin = it)) },
            label = { Text(stringResource(R.string.cultivar_editor_dtm_min_label)) },
            isError = fieldError?.field == CultivarErrorField.DTM_MIN || fieldError?.field == CultivarErrorField.DTM_ORDER,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f).testTag("cultivar_dtm_min_input"),
        )
        OutlinedTextField(
            value = form.dtmTypical,
            onValueChange = { onFormChange(form.copy(dtmTypical = it)) },
            label = { Text(stringResource(R.string.cultivar_editor_dtm_typical_label)) },
            isError = fieldError?.field == CultivarErrorField.DTM_TYPICAL,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f).testTag("cultivar_dtm_typical_input"),
        )
        OutlinedTextField(
            value = form.dtmMax,
            onValueChange = { onFormChange(form.copy(dtmMax = it)) },
            label = { Text(stringResource(R.string.cultivar_editor_dtm_max_label)) },
            isError = fieldError?.field == CultivarErrorField.DTM_MAX || fieldError?.field == CultivarErrorField.DTM_ORDER,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f).testTag("cultivar_dtm_max_input"),
        )
    }
    dtmRowError?.let { err ->
        Text(
            text = stringResource(err.messageRes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(horizontal = Spacing.xs),
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        OutlinedTextField(
            value = form.spacing,
            onValueChange = { onFormChange(form.copy(spacing = it)) },
            label = { Text(stringResource(spacingLabelRes)) },
            isError = spacingError != null,
            supportingText = spacingError?.let { err -> { Text(stringResource(err.messageRes)) } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f).testTag("cultivar_spacing_input"),
        )
        OutlinedTextField(
            value = form.height,
            onValueChange = { onFormChange(form.copy(height = it)) },
            label = { Text(stringResource(heightLabelRes)) },
            isError = heightError != null,
            supportingText = heightError?.let { err -> { Text(stringResource(err.messageRes)) } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f).testTag("cultivar_height_input"),
        )
    }
    OutlinedTextField(
        value = form.width,
        onValueChange = { onFormChange(form.copy(width = it)) },
        label = { Text(stringResource(widthLabelRes)) },
        isError = widthError != null,
        supportingText = widthError?.let { err -> { Text(stringResource(err.messageRes)) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth().testTag("cultivar_width_input"),
    )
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
                modifier = Modifier.testTag("cultivar_light_chip_${opt.id}"),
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
                modifier = Modifier.testTag("cultivar_frost_chip_${opt.id}"),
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
    Text(stringResource(R.string.plant_detail_container_label), style = MaterialTheme.typography.labelMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        FilterChip(
            selected = form.containerSuitable == null,
            onClick = { onFormChange(form.copy(containerSuitable = null)) },
            label = { Text(stringResource(R.string.cultivar_container_inherit)) },
            modifier = Modifier.testTag("cultivar_container_inherit_chip"),
        )
        FilterChip(
            selected = form.containerSuitable == true,
            onClick = { onFormChange(form.copy(containerSuitable = true)) },
            label = { Text(stringResource(R.string.common_yes)) },
            modifier = Modifier.testTag("cultivar_container_yes_chip"),
        )
        FilterChip(
            selected = form.containerSuitable == false,
            onClick = { onFormChange(form.copy(containerSuitable = false)) },
            label = { Text(stringResource(R.string.common_no)) },
            modifier = Modifier.testTag("cultivar_container_no_chip"),
        )
    }
}
