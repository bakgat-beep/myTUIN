package com.mytuin.gardenplanner.ui.plants

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.plant.RotationGroup
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.PlantLifecycle
import com.mytuin.gardenplanner.ui.components.labels.frostSensitivityLabelRes
import com.mytuin.gardenplanner.ui.components.labels.lightRequirementLabelRes
import com.mytuin.gardenplanner.ui.components.labels.plantLifecycleLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing
import java.util.Locale

@Composable
fun PlantsQuickFilterRow(
    filters: PlantFilterState,
    onOpenAllFilters: () -> Unit,
    onToggleCustomOnly: () -> Unit,
    onToggleContainerOnly: () -> Unit,
    onToggleSuitableNowOnly: () -> Unit,
    onResetFilters: () -> Unit,
    hasSearchOrCategory: Boolean = false,
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.s),
    ) {
        item(key = "all_filters") {
            val baseLabel = stringResource(R.string.plants_all_filters_action)
            val label =
                if (filters.activeCount > 0) {
                    stringResource(R.string.plants_all_filters_count_format, baseLabel, filters.activeCount)
                } else {
                    baseLabel
                }
            FilterChip(
                selected = filters.activeCount > 0,
                onClick = onOpenAllFilters,
                leadingIcon = { Icon(Icons.Filled.FilterList, contentDescription = null) },
                label = { Text(label) },
                modifier = Modifier.testTag("plants_open_filters_button"),
            )
        }
        item(key = "custom_only") {
            FilterChip(
                selected = filters.originFilter == PlantOriginFilter.CUSTOM_ONLY,
                onClick = onToggleCustomOnly,
                label = { Text(stringResource(R.string.plants_filter_origin_custom)) },
                modifier = Modifier.testTag("plants_filter_custom_chip"),
            )
        }
        item(key = "container_only") {
            FilterChip(
                selected = filters.containerOnly,
                onClick = onToggleContainerOnly,
                label = { Text(stringResource(R.string.plants_filter_container_only)) },
                modifier = Modifier.testTag("plants_filter_container_chip"),
            )
        }
        item(key = "suitable_now") {
            FilterChip(
                selected = filters.suitableNowOnly,
                onClick = onToggleSuitableNowOnly,
                label = { Text(stringResource(R.string.plants_filter_suitable_now)) },
                modifier = Modifier.testTag("plants_filter_suitable_chip"),
            )
        }
        if (filters.activeCount > 0 || hasSearchOrCategory) {
            item(key = "reset_filters") {
                AssistChip(
                    onClick = onResetFilters,
                    label = { Text(stringResource(R.string.plants_filter_reset_all)) },
                    modifier = Modifier.testTag("plants_filter_reset_chip"),
                )
            }
        }
    }
}

@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlantFilterBottomSheet(
    filters: PlantFilterState,
    availableRotationGroups: List<RotationGroup>,
    availableFamilies: List<String>,
    onSelectOrigin: (PlantOriginFilter) -> Unit,
    onSelectLight: (LightRequirement?) -> Unit,
    onSelectLifecycle: (PlantLifecycle?) -> Unit,
    onSelectFrost: (FrostSensitivity?) -> Unit,
    onSelectRotation: (String?) -> Unit,
    onSelectFamily: (String?) -> Unit,
    onToggleContainerOnly: () -> Unit,
    onToggleSuitableNowOnly: () -> Unit,
    onResetAll: () -> Unit,
    onDismiss: () -> Unit,
    hasSearchOrCategory: Boolean = false,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        PlantFilterBottomSheetContent(
            filters = filters,
            availableRotationGroups = availableRotationGroups,
            availableFamilies = availableFamilies,
            onSelectOrigin = onSelectOrigin,
            onSelectLight = onSelectLight,
            onSelectLifecycle = onSelectLifecycle,
            onSelectFrost = onSelectFrost,
            onSelectRotation = onSelectRotation,
            onSelectFamily = onSelectFamily,
            onToggleContainerOnly = onToggleContainerOnly,
            onToggleSuitableNowOnly = onToggleSuitableNowOnly,
            onResetAll = onResetAll,
            onDismiss = onDismiss,
            hasSearchOrCategory = hasSearchOrCategory,
        )
    }
}

@Suppress("LongParameterList")
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlantFilterBottomSheetContent(
    filters: PlantFilterState,
    availableRotationGroups: List<RotationGroup>,
    availableFamilies: List<String>,
    onSelectOrigin: (PlantOriginFilter) -> Unit,
    onSelectLight: (LightRequirement?) -> Unit,
    onSelectLifecycle: (PlantLifecycle?) -> Unit,
    onSelectFrost: (FrostSensitivity?) -> Unit,
    onSelectRotation: (String?) -> Unit,
    onSelectFamily: (String?) -> Unit,
    onToggleContainerOnly: () -> Unit,
    onToggleSuitableNowOnly: () -> Unit,
    onResetAll: () -> Unit,
    onDismiss: () -> Unit,
    hasSearchOrCategory: Boolean = false,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("plant_filter_sheet"),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.screenMargin),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            FilterSheetHeader(
                activeCount = filters.activeCount,
                hasSearchOrCategory = hasSearchOrCategory,
                onResetAll = onResetAll,
            )
            FilterSheetSection(stringResource(R.string.plants_filter_origin_label)) {
                OriginFilterChips(filters.originFilter, onSelectOrigin)
            }
            PlantFilterTraitSections(
                filters = filters,
                onSelectLight = onSelectLight,
                onSelectLifecycle = onSelectLifecycle,
                onSelectFrost = onSelectFrost,
            )
            PlantFilterGroupSections(
                filters = filters,
                availableRotationGroups = availableRotationGroups,
                availableFamilies = availableFamilies,
                onSelectRotation = onSelectRotation,
                onSelectFamily = onSelectFamily,
            )
            HorizontalDivider()
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                FilterChip(
                    selected = filters.containerOnly,
                    onClick = onToggleContainerOnly,
                    label = { Text(stringResource(R.string.plants_filter_container_only)) },
                    modifier = Modifier.testTag("filter_sheet_container_chip"),
                )
                FilterChip(
                    selected = filters.suitableNowOnly,
                    onClick = onToggleSuitableNowOnly,
                    label = { Text(stringResource(R.string.plants_filter_suitable_now)) },
                    modifier = Modifier.testTag("filter_sheet_suitable_chip"),
                )
            }
            Spacer(Modifier.height(Spacing.s))
        }
        HorizontalDivider()
        Button(
            onClick = onDismiss,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.screenMargin, vertical = Spacing.m)
                    .testTag("plant_filter_sheet_done"),
        ) {
            Text(stringResource(R.string.common_done))
        }
    }
}

@Composable
private fun PlantFilterTraitSections(
    filters: PlantFilterState,
    onSelectLight: (LightRequirement?) -> Unit,
    onSelectLifecycle: (PlantLifecycle?) -> Unit,
    onSelectFrost: (FrostSensitivity?) -> Unit,
) {
    FilterSheetSection(stringResource(R.string.plants_filter_light_label)) {
        LightRequirement.entries.filter { it != LightRequirement.UNKNOWN }.forEach { light ->
            FilterChip(
                selected = filters.lightRequirement == light,
                onClick = { onSelectLight(light) },
                label = { Text(stringResource(lightRequirementLabelRes(light))) },
                modifier = Modifier.testTag("filter_light_${light.name.lowercase(Locale.ROOT)}"),
            )
        }
    }
    FilterSheetSection(stringResource(R.string.plants_filter_lifecycle_label)) {
        PlantLifecycle.entries.filter { it != PlantLifecycle.UNKNOWN }.forEach { lc ->
            FilterChip(
                selected = filters.lifecycle == lc,
                onClick = { onSelectLifecycle(lc) },
                label = { Text(stringResource(plantLifecycleLabelRes(lc))) },
                modifier = Modifier.testTag("filter_lifecycle_${lc.name.lowercase(Locale.ROOT)}"),
            )
        }
    }
    FilterSheetSection(stringResource(R.string.plants_filter_frost_label)) {
        FrostSensitivity.entries.filter { it != FrostSensitivity.UNKNOWN }.forEach { frost ->
            FilterChip(
                selected = filters.frostSensitivity == frost,
                onClick = { onSelectFrost(frost) },
                label = { Text(stringResource(frostSensitivityLabelRes(frost))) },
                modifier = Modifier.testTag("filter_frost_${frost.name.lowercase(Locale.ROOT)}"),
            )
        }
    }
}

@Composable
private fun PlantFilterGroupSections(
    filters: PlantFilterState,
    availableRotationGroups: List<RotationGroup>,
    availableFamilies: List<String>,
    onSelectRotation: (String?) -> Unit,
    onSelectFamily: (String?) -> Unit,
) {
    if (availableRotationGroups.isNotEmpty()) {
        FilterSheetSection(stringResource(R.string.plants_filter_rotation_label)) {
            availableRotationGroups.forEach { group ->
                FilterChip(
                    selected = filters.rotationGroupId == group.id,
                    onClick = { onSelectRotation(group.id) },
                    label = { Text(group.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("filter_rotation_${group.id}"),
                )
            }
        }
    }
    if (availableFamilies.isNotEmpty()) {
        FilterSheetSection(stringResource(R.string.plant_detail_family_label)) {
            availableFamilies.forEach { fam ->
                FilterChip(
                    selected = filters.family == fam,
                    onClick = { onSelectFamily(fam) },
                    label = { Text(fam, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("filter_family_${fam.lowercase(Locale.ROOT)}"),
                )
            }
        }
    }
}

@Composable
private fun FilterSheetHeader(
    activeCount: Int,
    hasSearchOrCategory: Boolean,
    onResetAll: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.plants_filters_sheet_title),
            style = MaterialTheme.typography.titleLarge,
        )
        if (activeCount > 0 || hasSearchOrCategory) {
            TextButton(onClick = onResetAll, modifier = Modifier.testTag("filter_sheet_reset_all")) {
                Text(stringResource(R.string.plants_filter_reset_all))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterSheetSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(text = title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            content()
        }
    }
}

@Composable
private fun OriginFilterChips(
    selected: PlantOriginFilter,
    onSelect: (PlantOriginFilter) -> Unit,
) {
    val items =
        listOf(
            PlantOriginFilter.ALL to R.string.plants_filter_origin_all,
            PlantOriginFilter.BUILT_IN to R.string.plants_filter_origin_built_in,
            PlantOriginFilter.CUSTOM_ONLY to R.string.plants_filter_origin_custom,
        )
    items.forEach { (value, labelRes) ->
        FilterChip(
            selected = selected == value,
            onClick = { onSelect(value) },
            label = { Text(stringResource(labelRes)) },
            modifier = Modifier.testTag("filter_origin_${value.name.lowercase(Locale.ROOT)}"),
        )
    }
}
