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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.validation.NumberInputParser
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import com.mytuin.gardenplanner.ui.components.labels.areaTypeLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing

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
    val countLabel = stringResource(R.string.map_area_card_spaces_format, kind.spaceCount)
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
            )
            Text(
                text = "$typeLabel · $countLabel",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            kind.description?.takeIf { it.isNotBlank() }?.let { desc ->
                Text(
                    text = desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                .clickable(onClick = onPlace)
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
                )
                Text(
                    text = stringResource(areaTypeLabelRes(area.areaType)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onPlace) {
                Text(stringResource(R.string.map_unplaced_place_action))
            }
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
) {
    var name by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(AreaType.ZONE) }
    var description by remember { mutableStateOf("") }
    var widthText by remember { mutableStateOf(DEFAULT_AREA_WIDTH_M.toString()) }
    var lengthText by remember { mutableStateOf(DEFAULT_AREA_LENGTH_M.toString()) }
    val parsedWidth = parseValidAreaDimension(widthText)
    val parsedLength = parseValidAreaDimension(lengthText)
    val hasDimError = parsedWidth == null || parsedLength == null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.map_quick_create_area_title)) },
        text = {
            QuickCreateAreaFormFields(
                name = name,
                onNameChange = { name = it },
                selectedType = selectedType,
                onTypeSelect = { selectedType = it },
                description = description,
                onDescriptionChange = { description = it },
                widthText = widthText,
                widthError = parsedWidth == null,
                onWidthChange = { widthText = it },
                lengthText = lengthText,
                lengthError = parsedLength == null,
                onLengthChange = { lengthText = it },
                showDimError = hasDimError,
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    if (parsedWidth != null && parsedLength != null && name.isNotBlank()) {
                        onConfirm(name.trim(), selectedType, description.trim().ifBlank { null }, parsedWidth, parsedLength)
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
    onNameChange: (String) -> Unit,
    selectedType: AreaType,
    onTypeSelect: (AreaType) -> Unit,
    description: String,
    onDescriptionChange: (String) -> Unit,
    widthText: String,
    widthError: Boolean,
    onWidthChange: (String) -> Unit,
    lengthText: String,
    lengthError: Boolean,
    onLengthChange: (String) -> Unit,
    showDimError: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Text(
            text = stringResource(R.string.map_quick_create_tap_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            label = { Text(stringResource(R.string.garden_detail_area_name_label)) },
            placeholder = { Text(stringResource(R.string.map_quick_create_area_name_hint)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth().testTag("map_quick_create_area_name"),
        )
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
        OutlinedTextField(
            value = description,
            onValueChange = onDescriptionChange,
            label = { Text(stringResource(R.string.garden_detail_area_desc_label)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth().testTag("map_quick_create_area_desc"),
        )
        AreaPresetChips(onSelect = { w, l ->
            onWidthChange(w)
            onLengthChange(l)
        })
        AreaDimensionFields(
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

@Suppress("LongParameterList")
@Composable
private fun AreaDimensionFields(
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
            label = { Text(stringResource(R.string.map_quick_create_space_width_label)) },
            isError = widthError,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f).testTag("map_quick_create_area_width"),
        )
        OutlinedTextField(
            value = lengthText,
            onValueChange = onLengthChange,
            label = { Text(stringResource(R.string.map_quick_create_space_length_label)) },
            isError = lengthError,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f).testTag("map_quick_create_area_length"),
        )
    }
    if (showDimError) {
        Text(
            text = stringResource(R.string.map_quick_create_area_dim_error),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.testTag("map_quick_create_area_dim_error"),
        )
    }
}

@Composable
private fun AreaPresetChips(onSelect: (width: String, length: String) -> Unit) {
    val unitLabel = "m"
    val presets =
        listOf(
            stringResource(R.string.map_quick_size_preset_format, "3", "3", unitLabel) to ("3.0" to "3.0"),
            stringResource(R.string.map_quick_size_preset_format, "4", "3", unitLabel) to ("4.0" to "3.0"),
            stringResource(R.string.map_quick_size_preset_format, "6", "4", unitLabel) to ("6.0" to "4.0"),
        )
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        presets.forEach { (label, dims) ->
            AssistChip(
                onClick = { onSelect(dims.first, dims.second) },
                label = { Text(label) },
            )
        }
    }
}

private fun parseValidAreaDimension(raw: String): Double? = NumberInputParser.parseFiniteDouble(raw)?.takeIf { it >= MIN_AREA_DIMENSION_M }
