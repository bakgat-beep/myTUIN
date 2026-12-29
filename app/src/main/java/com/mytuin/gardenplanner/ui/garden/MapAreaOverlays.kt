package com.mytuin.gardenplanner.ui.garden

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.validation.NumberInputParser
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import com.mytuin.gardenplanner.ui.components.labels.areaTypeLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.util.Locale

private const val MIN_AREA_DIMENSION_M = 0.5
private const val DEFAULT_AREA_WIDTH_M = 4.0
private const val DEFAULT_AREA_LENGTH_M = 3.0
private val AREA_CARD_MAX_WIDTH = 480.dp
private val AREA_CARD_ELEVATION = 3.dp
private val AREA_CHIP_ICON_SIZE = 18.dp
private val AREA_INLINE_SPACER = 6.dp

@Suppress("LongParameterList")
@Composable
internal fun SelectedAreaCard(
    shapeId: String,
    kind: MapShapeKind.Area,
    isFiltered: Boolean,
    onToggleFilter: (String) -> Unit,
    onViewAreaDetail: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val typeLabel = stringResource(areaTypeLabelRes(kind.areaType))
    val title = kind.name.ifBlank { typeLabel }
    val countLabel = pluralStringResource(R.plurals.map_area_card_spaces_count, kind.spaceCount, kind.spaceCount)
    Card(
        modifier = modifier.widthIn(max = AREA_CARD_MAX_WIDTH),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = AREA_CARD_ELEVATION),
    ) {
        Column(
            modifier = Modifier.padding(Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "$typeLabel · $countLabel",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            kind.description?.takeIf { it.isNotBlank() }?.let { desc ->
                Text(
                    text = desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = { onToggleFilter(shapeId) },
                    modifier = Modifier.testTag("map_selected_area_filter"),
                ) {
                    Icon(Icons.Filled.FilterAlt, contentDescription = null, modifier = Modifier.size(AREA_CHIP_ICON_SIZE))
                    Spacer(Modifier.size(AREA_INLINE_SPACER))
                    Text(
                        stringResource(
                            if (isFiltered) R.string.map_area_clear_filter_action else R.string.map_area_filter_action,
                        ),
                    )
                }
                OutlinedButton(
                    onClick = { onViewAreaDetail(shapeId) },
                    modifier = Modifier.testTag("map_selected_area_details"),
                ) {
                    Text(stringResource(R.string.map_selected_details_action))
                }
            }
        }
    }
}

@Composable
internal fun UnplacedAreaCard(
    area: Area,
    onPlace: () -> Unit,
) {
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onPlace)
                .testTag("map_unplaced_area_${area.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(Spacing.m),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = area.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(areaTypeLabelRes(area.areaType)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = stringResource(R.string.map_unplaced_place_action),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = Spacing.s),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuickCreateAreaOnMapDialog(
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        type: AreaType,
        description: String?,
        widthMetres: Double,
        lengthMetres: Double,
    ) -> Unit,
    unitSystem: UnitSystem = UnitSystem.DEFAULT,
) {
    val defaultWidth = formatQuickAreaDim(UnitConverter.lengthToDisplay(DEFAULT_AREA_WIDTH_M, unitSystem))
    val defaultLength = formatQuickAreaDim(UnitConverter.lengthToDisplay(DEFAULT_AREA_LENGTH_M, unitSystem))
    var name by rememberSaveable { mutableStateOf("") }
    var nameTouched by rememberSaveable { mutableStateOf(false) }
    var selectedType by rememberSaveable { mutableStateOf(AreaType.ZONE) }
    var description by rememberSaveable { mutableStateOf("") }
    var widthText by rememberSaveable(unitSystem) { mutableStateOf(defaultWidth) }
    var lengthText by rememberSaveable(unitSystem) { mutableStateOf(defaultLength) }
    val parsedWidthM = parseValidAreaDimensionMetres(widthText, unitSystem)
    val parsedLengthM = parseValidAreaDimensionMetres(lengthText, unitSystem)
    val hasDimError = parsedWidthM == null || parsedLengthM == null
    val showNameError = nameTouched && name.isBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.map_quick_create_area_title)) },
        text = {
            QuickCreateAreaFormFields(
                name = name,
                showNameError = showNameError,
                onNameChange = {
                    nameTouched = true
                    name = it
                },
                selectedType = selectedType,
                onTypeSelect = { selectedType = it },
                description = description,
                onDescriptionChange = { description = it },
                unitSystem = unitSystem,
                widthText = widthText,
                widthError = parsedWidthM == null,
                onWidthChange = { widthText = it },
                lengthText = lengthText,
                lengthError = parsedLengthM == null,
                onLengthChange = { lengthText = it },
                showDimError = hasDimError,
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    nameTouched = true
                    if (parsedWidthM != null && parsedLengthM != null && name.isNotBlank()) {
                        onConfirm(name.trim(), selectedType, description.trim().ifBlank { null }, parsedWidthM, parsedLengthM)
                    }
                },
                enabled = name.isNotBlank() && !hasDimError,
                modifier = Modifier.testTag("map_quick_create_area_save"),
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

@Suppress("LongParameterList")
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickCreateAreaFormFields(
    name: String,
    showNameError: Boolean,
    onNameChange: (String) -> Unit,
    selectedType: AreaType,
    onTypeSelect: (AreaType) -> Unit,
    description: String,
    onDescriptionChange: (String) -> Unit,
    unitSystem: UnitSystem,
    widthText: String,
    widthError: Boolean,
    onWidthChange: (String) -> Unit,
    lengthText: String,
    lengthError: Boolean,
    onLengthChange: (String) -> Unit,
    showDimError: Boolean,
) {
    val unitLabel = UnitConverter.lengthUnitLabel(unitSystem)
    val minDisplay = formatQuickAreaDim(UnitConverter.lengthToDisplay(MIN_AREA_DIMENSION_M, unitSystem))
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Text(
            text = stringResource(R.string.map_quick_create_tap_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        QuickCreateAreaNameField(
            name = name,
            showNameError = showNameError,
            onNameChange = onNameChange,
        )
        QuickCreateAreaTypeRow(
            selectedType = selectedType,
            onTypeSelect = onTypeSelect,
        )
        OutlinedTextField(
            value = description,
            onValueChange = onDescriptionChange,
            label = { Text(stringResource(R.string.garden_detail_area_desc_label)) },
            singleLine = true,
            keyboardOptions =
                KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next,
                ),
            modifier = Modifier.fillMaxWidth().testTag("map_quick_create_area_desc"),
        )
        AreaPresetChips(
            unitSystem = unitSystem,
            onSelect = { w, l ->
                onWidthChange(w)
                onLengthChange(l)
            },
        )
        AreaDimensionFields(
            unitLabel = unitLabel,
            minDisplay = minDisplay,
            widthText = widthText,
            widthError = widthError,
            onWidthChange = onWidthChange,
            lengthText = lengthText,
            lengthError = lengthError,
            onLengthChange = onLengthChange,
            showDimError = showDimError,
        )
    }
}

@Composable
private fun QuickCreateAreaNameField(
    name: String,
    showNameError: Boolean,
    onNameChange: (String) -> Unit,
) {
    val supportingTextRes =
        if (showNameError) R.string.map_quick_create_name_error_blank else R.string.map_quick_create_name_required_hint
    OutlinedTextField(
        value = name,
        onValueChange = onNameChange,
        label = { Text(stringResource(R.string.garden_detail_area_name_label)) },
        placeholder = { Text(stringResource(R.string.map_quick_create_area_name_hint)) },
        isError = showNameError,
        supportingText = { Text(text = stringResource(supportingTextRes)) },
        singleLine = true,
        keyboardOptions =
            KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next,
            ),
        modifier = Modifier.fillMaxWidth().testTag("map_quick_create_area_name"),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickCreateAreaTypeRow(
    selectedType: AreaType,
    onTypeSelect: (AreaType) -> Unit,
) {
    Text(text = stringResource(R.string.garden_detail_area_type_label), style = MaterialTheme.typography.labelMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        AreaType.entries.forEach { type ->
            FilterChip(
                selected = selectedType == type,
                onClick = { onTypeSelect(type) },
                label = { Text(stringResource(areaTypeLabelRes(type))) },
                modifier = Modifier.testTag("map_quick_create_area_type_${type.id}"),
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun AreaDimensionFields(
    unitLabel: String,
    minDisplay: String,
    widthText: String,
    widthError: Boolean,
    onWidthChange: (String) -> Unit,
    lengthText: String,
    lengthError: Boolean,
    onLengthChange: (String) -> Unit,
    showDimError: Boolean,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        OutlinedTextField(
            value = widthText,
            onValueChange = onWidthChange,
            label = { Text(stringResource(R.string.map_quick_create_space_width_unit_label, unitLabel)) },
            isError = widthError,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
            modifier = Modifier.weight(1f).testTag("map_quick_create_area_width"),
        )
        OutlinedTextField(
            value = lengthText,
            onValueChange = onLengthChange,
            label = { Text(stringResource(R.string.map_quick_create_space_length_unit_label, unitLabel)) },
            isError = lengthError,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            modifier = Modifier.weight(1f).testTag("map_quick_create_area_length"),
        )
    }
    if (showDimError) {
        Text(
            text = stringResource(R.string.map_quick_create_area_dim_error_unit, minDisplay, unitLabel),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.testTag("map_quick_create_area_dim_error"),
        )
    }
}

@Composable
private fun AreaPresetChips(
    unitSystem: UnitSystem,
    onSelect: (width: String, length: String) -> Unit,
) {
    val unitLabel = UnitConverter.lengthUnitLabel(unitSystem)
    val presets =
        when (unitSystem) {
            UnitSystem.METRIC ->
                listOf(
                    Triple("3", "3", "3.0" to "3.0"),
                    Triple("4", "3", "4.0" to "3.0"),
                    Triple("6", "4", "6.0" to "4.0"),
                )
            UnitSystem.IMPERIAL ->
                listOf(
                    Triple("10", "10", "10.0" to "10.0"),
                    Triple("12", "10", "12.0" to "10.0"),
                    Triple("20", "12", "20.0" to "12.0"),
                )
        }
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        presets.forEach { (wLabel, lLabel, dims) ->
            AssistChip(
                onClick = { onSelect(dims.first, dims.second) },
                label = { Text(stringResource(R.string.map_quick_size_preset_format, wLabel, lLabel, unitLabel)) },
            )
        }
    }
}

private fun parseValidAreaDimensionMetres(
    raw: String,
    unitSystem: UnitSystem,
): Double? =
    NumberInputParser
        .parseFiniteDouble(raw)
        ?.let { UnitConverter.lengthToMetres(it, unitSystem) }
        ?.takeIf { it >= MIN_AREA_DIMENSION_M }

private fun formatQuickAreaDim(value: Double): String = String.format(Locale.US, "%.1f", value).removeSuffix(".0")
