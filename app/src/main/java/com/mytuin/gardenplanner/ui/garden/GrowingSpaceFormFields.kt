package com.mytuin.gardenplanner.ui.garden

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.validation.NumberInputParser
import com.mytuin.gardenplanner.domain.vocabulary.GeometryType
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.ui.components.DimensionPreviewBanner
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.util.Locale

@Suppress("LongParameterList")
@Composable
fun GrowingSpaceFormFields(
    formState: GrowingSpaceFormState,
    enabled: Boolean,
    mode: GrowingSpaceFormMode,
    existingGeometryType: GeometryType?,
    unitSystem: UnitSystem = UnitSystem.DEFAULT,
    areas: List<com.mytuin.gardenplanner.domain.model.garden.Area> = emptyList(),
) {
    val errors = formState.errors
    NameField(
        value = formState.name,
        onChange = { formState.name = it },
        isError = errors.nameBlank,
        enabled = enabled,
    )
    TypeDropdown(
        selected = formState.spaceType,
        enabled = enabled,
        onSelect = { formState.spaceType = it },
    )
    if (areas.isNotEmpty() || formState.areaId != null) {
        AreaDropdown(
            areas = areas,
            selectedAreaId = formState.areaId,
            onSelect = { formState.areaId = it },
            enabled = enabled,
            buttonTestTag = "growing_space_area_dropdown",
        )
    }
    PrimaryDimensionsSection(
        formState = formState,
        errors = errors,
        enabled = enabled,
        unitSystem = unitSystem,
    )
    SecondaryOptionsSection(
        formState = formState,
        errors = errors,
        enabled = enabled,
        mode = mode,
        existingGeometryType = existingGeometryType,
        unitSystem = unitSystem,
    )
}

@Composable
private fun NameField(
    value: String,
    onChange: (String) -> Unit,
    isError: Boolean,
    enabled: Boolean,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(R.string.form_growing_space_name_label)) },
        placeholder = { Text(stringResource(R.string.form_growing_space_name_hint)) },
        isError = isError,
        supportingText =
            if (isError) {
                { Text(stringResource(R.string.form_growing_space_name_error_blank)) }
            } else {
                null
            },
        singleLine = true,
        enabled = enabled,
        keyboardOptions =
            KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next,
            ),
        modifier = Modifier.fillMaxWidth().testTag("growing_space_name_input"),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TypeDropdown(
    selected: GrowingSpaceType,
    enabled: Boolean,
    onSelect: (GrowingSpaceType) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { if (enabled) expanded = !expanded },
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = stringResource(spaceTypeLabelRes(selected)),
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.form_growing_space_type_label)) },
            enabled = enabled,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier =
                Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
                    .testTag("growing_space_type_dropdown"),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            GrowingSpaceType.entries.forEach { type ->
                DropdownMenuItem(
                    text = { Text(stringResource(spaceTypeLabelRes(type))) },
                    onClick = {
                        onSelect(type)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun PrimaryDimensionsSection(
    formState: GrowingSpaceFormState,
    errors: GrowingSpaceFormErrors,
    enabled: Boolean,
    unitSystem: UnitSystem,
) {
    val isContainer = formState.spaceType in CONTAINER_TYPES
    val lengthUnit = UnitConverter.lengthUnitLabel(unitSystem)
    Text(
        text = stringResource(R.string.form_growing_space_dimensions_header),
        style = MaterialTheme.typography.titleMedium,
    )
    SizePresetChipsRow(
        enabled = enabled,
        unitSystem = unitSystem,
        onSelectPreset = { w, l ->
            formState.widthText = w
            formState.lengthText = l
        },
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        DimensionField(
            value = formState.widthText,
            onChange = { formState.widthText = it },
            label = stringResource(R.string.form_growing_space_width_unit_label, lengthUnit),
            isError = errors.widthInvalid,
            enabled = enabled,
            modifier = Modifier.weight(1f),
        )
        DimensionField(
            value = formState.lengthText,
            onChange = { formState.lengthText = it },
            label = stringResource(R.string.form_growing_space_length_unit_label, lengthUnit),
            isError = errors.lengthInvalid,
            enabled = enabled,
            modifier = Modifier.weight(1f),
        )
    }
    if (isContainer) {
        DimensionField(
            value = formState.diameterText,
            onChange = { formState.diameterText = it },
            label = stringResource(R.string.form_growing_space_diameter_unit_label, lengthUnit),
            isError = errors.diameterInvalid,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    DimensionBannerPreview(formState = formState, unitSystem = unitSystem)
}

@Composable
private fun DimensionBannerPreview(
    formState: GrowingSpaceFormState,
    unitSystem: UnitSystem,
) {
    fun parseLengthMetres(raw: String): Double? =
        NumberInputParser.parseFiniteDouble(raw)?.takeIf { it > 0.0 }?.let { UnitConverter.lengthToMetres(it, unitSystem) }
    DimensionPreviewBanner(
        lengthMetres = parseLengthMetres(formState.lengthText),
        widthMetres = parseLengthMetres(formState.widthText),
        heightMetres = parseLengthMetres(formState.heightText),
        diameterMetres = parseLengthMetres(formState.diameterText),
        explicitAreaSqM =
            NumberInputParser
                .parseFiniteDouble(formState.areaText)
                ?.takeIf { it > 0.0 }
                ?.let { UnitConverter.areaToSqMetres(it, unitSystem) },
        unitSystem = unitSystem,
    )
}

@Composable
private fun SizePresetChipsRow(
    enabled: Boolean,
    unitSystem: UnitSystem,
    onSelectPreset: (width: String, length: String) -> Unit,
) {
    val presets =
        when (unitSystem) {
            UnitSystem.METRIC ->
                listOf(
                    "1 × 2 m" to ("1.0" to "2.0"),
                    "1.2 × 2.4 m" to ("1.2" to "2.4"),
                    "1 × 3 m" to ("1.0" to "3.0"),
                )
            UnitSystem.IMPERIAL ->
                listOf(
                    "3 × 6 ft" to ("3.0" to "6.0"),
                    "4 × 8 ft" to ("4.0" to "8.0"),
                    "4 × 10 ft" to ("4.0" to "10.0"),
                )
        }
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        presets.forEach { (label, dims) ->
            AssistChip(
                onClick = { onSelectPreset(dims.first, dims.second) },
                enabled = enabled,
                label = { Text(label) },
            )
        }
    }
}

@Composable
private fun SecondaryOptionsSection(
    formState: GrowingSpaceFormState,
    errors: GrowingSpaceFormErrors,
    enabled: Boolean,
    mode: GrowingSpaceFormMode,
    existingGeometryType: GeometryType?,
    unitSystem: UnitSystem,
) {
    val hasValuesOrErrors = formState.hasSecondaryValuesOrErrors(errors)
    var userExpanded by rememberSaveable { mutableStateOf(hasValuesOrErrors) }
    val expanded = userExpanded || hasValuesOrErrors

    TextButton(
        onClick = { userExpanded = !expanded },
        enabled = enabled,
        modifier = Modifier.testTag("growing_space_more_options_toggle"),
    ) {
        Text(
            stringResource(
                if (expanded) {
                    R.string.form_growing_space_more_options_hide
                } else {
                    R.string.form_growing_space_more_options_show
                },
            ),
        )
    }

    AnimatedVisibility(visible = expanded) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            SecondaryDetailsFields(
                formState = formState,
                errors = errors,
                enabled = enabled,
                unitSystem = unitSystem,
            )
            GeometrySection(
                formState = formState,
                isError = errors.geometryInvalid,
                enabled = enabled,
                mode = mode,
                existingGeometryType = existingGeometryType,
                unitSystem = unitSystem,
            )
        }
    }
}

private fun GrowingSpaceFormState.hasSecondaryValuesOrErrors(errors: GrowingSpaceFormErrors): Boolean =
    hasTextDetails() || hasSecondaryDimensions(errors) || hasGeometryInputs(errors)

private fun GrowingSpaceFormState.hasTextDetails(): Boolean = description.isNotBlank() || notes.isNotBlank()

private fun GrowingSpaceFormState.hasSecondaryDimensions(errors: GrowingSpaceFormErrors): Boolean {
    val nonContainerDiameter = spaceType !in CONTAINER_TYPES && (diameterText.isNotBlank() || errors.diameterInvalid)
    return heightText.isNotBlank() ||
        areaText.isNotBlank() ||
        volumeText.isNotBlank() ||
        errors.heightInvalid ||
        errors.areaInvalid ||
        errors.volumeInvalid ||
        nonContainerDiameter
}

private fun GrowingSpaceFormState.hasGeometryInputs(errors: GrowingSpaceFormErrors): Boolean =
    listOf(rectX1, rectY1, rectX2, rectY2).any { it.isNotBlank() } || errors.geometryInvalid

@Composable
private fun SecondaryDetailsFields(
    formState: GrowingSpaceFormState,
    errors: GrowingSpaceFormErrors,
    enabled: Boolean,
    unitSystem: UnitSystem,
) {
    val lengthUnit = UnitConverter.lengthUnitLabel(unitSystem)
    val areaUnit = UnitConverter.areaUnitLabel(unitSystem)
    val volumeUnit = UnitConverter.volumeUnitLabel(unitSystem)
    StandardField(
        value = formState.description,
        onChange = { formState.description = it },
        labelRes = R.string.form_growing_space_description_label,
        enabled = enabled,
    )
    StandardField(
        value = formState.notes,
        onChange = { formState.notes = it },
        labelRes = R.string.form_growing_space_notes_label,
        enabled = enabled,
    )
    SecondaryDimensionRows(
        formState = formState,
        errors = errors,
        enabled = enabled,
        lengthUnit = lengthUnit,
        areaUnit = areaUnit,
        volumeUnit = volumeUnit,
    )
}

@Suppress("LongParameterList")
@Composable
private fun SecondaryDimensionRows(
    formState: GrowingSpaceFormState,
    errors: GrowingSpaceFormErrors,
    enabled: Boolean,
    lengthUnit: String,
    areaUnit: String,
    volumeUnit: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        DimensionField(
            value = formState.heightText,
            onChange = { formState.heightText = it },
            label = stringResource(R.string.form_growing_space_height_unit_label, lengthUnit),
            isError = errors.heightInvalid,
            enabled = enabled,
            modifier = Modifier.weight(1f),
        )
        if (formState.spaceType !in CONTAINER_TYPES) {
            DimensionField(
                value = formState.diameterText,
                onChange = { formState.diameterText = it },
                label = stringResource(R.string.form_growing_space_diameter_unit_label, lengthUnit),
                isError = errors.diameterInvalid,
                enabled = enabled,
                modifier = Modifier.weight(1f),
            )
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        DimensionField(
            value = formState.areaText,
            onChange = { formState.areaText = it },
            label = stringResource(R.string.form_growing_space_area_unit_label, areaUnit),
            isError = errors.areaInvalid,
            enabled = enabled,
            modifier = Modifier.weight(1f),
        )
        DimensionField(
            value = formState.volumeText,
            onChange = { formState.volumeText = it },
            label = stringResource(R.string.form_growing_space_volume_unit_label, volumeUnit),
            isError = errors.volumeInvalid,
            enabled = enabled,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun StandardField(
    value: String,
    onChange: (String) -> Unit,
    @StringRes labelRes: Int,
    enabled: Boolean,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(labelRes)) },
        singleLine = true,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun DimensionField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    isError: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        isError = isError,
        supportingText =
            if (isError) {
                { Text(stringResource(R.string.form_growing_space_dimension_error)) }
            } else {
                null
            },
        singleLine = true,
        enabled = enabled,
        keyboardOptions =
            KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Next,
            ),
        modifier = modifier,
    )
}

@Composable
private fun GeometrySection(
    formState: GrowingSpaceFormState,
    isError: Boolean,
    enabled: Boolean,
    mode: GrowingSpaceFormMode,
    existingGeometryType: GeometryType?,
    unitSystem: UnitSystem,
) {
    GeometryHeader(mode = mode, existingGeometryType = existingGeometryType)
    OutlinedButton(
        onClick = {
            val wMetres =
                NumberInputParser
                    .parsePositiveDouble(formState.widthText)
                    ?.let { UnitConverter.lengthToMetres(it, unitSystem) }
                    ?: 1.0
            val lMetres =
                NumberInputParser
                    .parsePositiveDouble(formState.lengthText)
                    ?.let { UnitConverter.lengthToMetres(it, unitSystem) }
                    ?: 2.0
            formState.rectX1 = "0"
            formState.rectY1 = "0"
            formState.rectX2 = formatMetreCoord(wMetres)
            formState.rectY2 = formatMetreCoord(lMetres)
        },
        enabled = enabled,
        modifier = Modifier.testTag("growing_space_auto_geometry_button"),
    ) {
        Text(stringResource(R.string.form_growing_space_auto_geometry_action))
    }
    RectangleFields(formState = formState, enabled = enabled)
    if (isError) {
        Text(
            text = stringResource(R.string.form_growing_space_geometry_error),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

private fun formatMetreCoord(value: Double): String =
    if (value % 1.0 == 0.0) {
        value.toInt().toString()
    } else {
        "%.2f".format(Locale.US, value).trimEnd('0').trimEnd('.')
    }

@Composable
private fun GeometryHeader(
    mode: GrowingSpaceFormMode,
    existingGeometryType: GeometryType?,
) {
    Text(
        text = stringResource(R.string.form_growing_space_geometry_header),
        style = MaterialTheme.typography.titleMedium,
    )
    if (mode == GrowingSpaceFormMode.EDIT) {
        Text(
            text =
                stringResource(
                    R.string.form_growing_space_geometry_current_format,
                    stringResource(geometryTypeLabelRes(existingGeometryType)),
                ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Text(
        text =
            stringResource(
                if (mode == GrowingSpaceFormMode.EDIT) {
                    R.string.form_growing_space_geometry_help_edit
                } else {
                    R.string.form_growing_space_geometry_help_create
                },
            ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun RectangleFields(
    formState: GrowingSpaceFormState,
    enabled: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        RectField(
            value = formState.rectX1,
            onChange = { formState.rectX1 = it },
            labelRes = R.string.form_growing_space_geometry_x1_label,
            enabled = enabled,
            modifier = Modifier.weight(1f),
        )
        RectField(
            value = formState.rectY1,
            onChange = { formState.rectY1 = it },
            labelRes = R.string.form_growing_space_geometry_y1_label,
            enabled = enabled,
            modifier = Modifier.weight(1f),
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        RectField(
            value = formState.rectX2,
            onChange = { formState.rectX2 = it },
            labelRes = R.string.form_growing_space_geometry_x2_label,
            enabled = enabled,
            modifier = Modifier.weight(1f),
        )
        RectField(
            value = formState.rectY2,
            onChange = { formState.rectY2 = it },
            labelRes = R.string.form_growing_space_geometry_y2_label,
            enabled = enabled,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun RectField(
    value: String,
    onChange: (String) -> Unit,
    @StringRes labelRes: Int,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(labelRes)) },
        singleLine = true,
        enabled = enabled,
        keyboardOptions =
            KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Next,
            ),
        modifier = modifier,
    )
}

@Composable
fun GrowingSpaceFormActions(
    isSaving: Boolean,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.m, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(
            onClick = onCancel,
            enabled = !isSaving,
            modifier = Modifier.testTag("growing_space_cancel_button"),
        ) {
            Text(stringResource(R.string.form_action_cancel))
        }
        Button(
            onClick = onSave,
            enabled = !isSaving,
            modifier = Modifier.testTag("growing_space_save_button"),
        ) {
            Text(stringResource(R.string.form_action_save))
        }
    }
}

private val CONTAINER_TYPES =
    setOf(
        GrowingSpaceType.POT,
        GrowingSpaceType.CONTAINER,
        GrowingSpaceType.PLANTER,
    )

@StringRes
private fun geometryTypeLabelRes(type: GeometryType?): Int =
    when (type) {
        GeometryType.POINT -> R.string.growing_space_detail_geometry_point
        GeometryType.LINE -> R.string.growing_space_detail_geometry_line
        GeometryType.POLYGON -> R.string.growing_space_detail_geometry_polygon
        null -> R.string.growing_space_detail_geometry_not_set
    }
