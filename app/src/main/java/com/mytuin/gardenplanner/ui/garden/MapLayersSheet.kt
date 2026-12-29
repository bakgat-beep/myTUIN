package com.mytuin.gardenplanner.ui.garden

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.style.TextOverflow
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.InfrastructureType
import com.mytuin.gardenplanner.ui.theme.Spacing

/**
 * Bottom sheet containing thematic overlays, layer toggles, plant
 * lifecycle switches, and per-type filters.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapLayersSheet(
    filterState: MapFilterState,
    onDismiss: () -> Unit,
    onNavigateToHistory: () -> Unit,
    callbacks: MapLayersCallbacks,
    modifier: Modifier = Modifier,
    areas: List<Area> = emptyList(),
    filterOptions: MapFilterOptions = MapFilterOptions(),
    suitabilityPlantOptions: List<MapFilterOption> = emptyList(),
    basemapState: BasemapSheetState? = null,
) {
    val sheetState = rememberModalBottomSheetState()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            MapLayersScrollContent(
                filterState = filterState,
                areas = areas,
                filterOptions = filterOptions,
                suitabilityPlantOptions = suitabilityPlantOptions,
                basemapState = basemapState,
                callbacks = callbacks,
                onDismiss = onDismiss,
                onNavigateToHistory = onNavigateToHistory,
                modifier = Modifier.weight(1f, fill = false),
            )
            HorizontalDivider()
            MapLayersFooter(
                filterState = filterState,
                onReset = callbacks.onReset,
                onDone = onDismiss,
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun MapLayersScrollContent(
    filterState: MapFilterState,
    areas: List<Area>,
    filterOptions: MapFilterOptions,
    suitabilityPlantOptions: List<MapFilterOption>,
    basemapState: BasemapSheetState?,
    callbacks: MapLayersCallbacks,
    onDismiss: () -> Unit,
    onNavigateToHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenMargin)
                .padding(bottom = Spacing.m),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Text(
            text = stringResource(R.string.map_layers_title),
            style = MaterialTheme.typography.titleLarge,
        )
        basemapState?.let {
            MapBasemapSection(state = it, onDismissSheet = onDismiss)
        }
        ThematicOverlaySection(filterState = filterState, callbacks = callbacks)
        if (filterState.activeOverlay == MapThematicOverlay.SUITABILITY) {
            SuitabilityCropPickerSection(
                options = suitabilityPlantOptions,
                selectedPlantId = filterState.selectedSuitabilityPlantId,
                onSelectPlant = callbacks.onSelectSuitabilityPlant,
            )
        }
        if (areas.isNotEmpty()) {
            AreasFilterSection(
                areas = areas,
                selectedAreaId = filterState.selectedAreaId,
                onSelectArea = callbacks.onSelectAreaFilter,
            )
        }
        PlantContentFiltersSection(
            filterState = filterState,
            options = filterOptions,
            callbacks = callbacks,
        )
        LayersSection(filterState = filterState, callbacks = callbacks)
        if (filterState.showPlants) {
            PlantLifecycleSection(filterState = filterState, callbacks = callbacks)
        }
        GrowingSpaceTypesSection(filterState = filterState, callbacks = callbacks)
        InfrastructureTypesSection(filterState = filterState, callbacks = callbacks)
        HistoryRow(onNavigateToHistory = onNavigateToHistory, onDismiss = onDismiss)
    }
}

data class MapLayersCallbacks(
    val onShowAreasChange: (Boolean) -> Unit,
    val onShowGrowingSpacesChange: (Boolean) -> Unit,
    val onShowSpatialObjectsChange: (Boolean) -> Unit,
    val onShowPlantsChange: (Boolean) -> Unit,
    val onToggleGrowingSpaceType: (GrowingSpaceType) -> Unit,
    val onToggleInfrastructureType: (InfrastructureType) -> Unit,
    val onReset: () -> Unit,
    val onShowPlannedPlantsChange: (Boolean) -> Unit = {},
    val onShowActivePlantsChange: (Boolean) -> Unit = {},
    val onShowHistoricalPlantsChange: (Boolean) -> Unit = {},
    val onSelectOverlay: (MapThematicOverlay) -> Unit = {},
    val onSelectSuitabilityPlant: (String?) -> Unit = {},
    val onSelectAreaFilter: (String?) -> Unit = {},
    val onSelectPlantFilter: (String?) -> Unit = {},
    val onSelectPlantFamilyFilter: (String?) -> Unit = {},
    val onSelectCultivarFilter: (String?) -> Unit = {},
    val onSelectSeasonFilter: (MapSeasonFilter) -> Unit = {},
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AreasFilterSection(
    areas: List<Area>,
    selectedAreaId: String?,
    onSelectArea: (String?) -> Unit,
) {
    Text(
        text = stringResource(R.string.map_layers_area_filter_header),
        style = MaterialTheme.typography.titleMedium,
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        FilterChip(
            selected = selectedAreaId == null,
            onClick = { onSelectArea(null) },
            label = { Text(stringResource(R.string.map_layers_area_filter_all)) },
            modifier = Modifier.testTag("map_area_filter_all"),
        )
        areas.forEach { area ->
            val selected = selectedAreaId == area.id
            FilterChip(
                selected = selected,
                onClick = { onSelectArea(if (selected) null else area.id) },
                label = { Text(area.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("map_area_filter_${area.id}"),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlantContentFiltersSection(
    filterState: MapFilterState,
    options: MapFilterOptions,
    callbacks: MapLayersCallbacks,
) {
    SeasonFilterRow(selected = filterState.seasonFilter, onSelect = callbacks.onSelectSeasonFilter)
    if (options.plants.isNotEmpty()) {
        OptionFilterRow(
            headerRes = R.string.map_layers_plant_filter_header,
            allTag = "map_plant_filter_all",
            tagPrefix = "map_plant_filter_",
            options = options.plants,
            selectedId = filterState.selectedPlantId,
            onSelect = callbacks.onSelectPlantFilter,
        )
    }
    if (options.families.isNotEmpty()) {
        val familyOptions = options.families.map { MapFilterOption(id = it, label = it) }
        OptionFilterRow(
            headerRes = R.string.map_layers_family_filter_header,
            allTag = "map_family_filter_all",
            tagPrefix = "map_family_filter_",
            options = familyOptions,
            selectedId = filterState.selectedPlantFamily,
            onSelect = callbacks.onSelectPlantFamilyFilter,
        )
    }
    if (options.cultivars.isNotEmpty()) {
        OptionFilterRow(
            headerRes = R.string.map_layers_cultivar_filter_header,
            allTag = "map_cultivar_filter_all",
            tagPrefix = "map_cultivar_filter_",
            options = options.cultivars,
            selectedId = filterState.selectedCultivarId,
            onSelect = callbacks.onSelectCultivarFilter,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SeasonFilterRow(
    selected: MapSeasonFilter,
    onSelect: (MapSeasonFilter) -> Unit,
) {
    Text(text = stringResource(R.string.map_layers_season_filter_header), style = MaterialTheme.typography.titleMedium)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        MapSeasonFilter.entries.forEach { season ->
            FilterChip(
                selected = selected == season,
                onClick = { onSelect(season) },
                label = { Text(stringResource(seasonFilterLabelRes(season))) },
                modifier = Modifier.testTag("map_season_filter_${season.name.lowercase()}"),
            )
        }
    }
}

@StringRes
internal fun seasonFilterLabelRes(filter: MapSeasonFilter): Int =
    when (filter) {
        MapSeasonFilter.ANY -> R.string.map_season_filter_any
        MapSeasonFilter.ACTIVE_THIS_MONTH -> R.string.map_season_filter_active
        MapSeasonFilter.UPCOMING -> R.string.map_season_filter_upcoming
    }

@Suppress("LongParameterList")
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OptionFilterRow(
    @StringRes headerRes: Int,
    allTag: String,
    tagPrefix: String,
    options: List<MapFilterOption>,
    selectedId: String?,
    onSelect: (String?) -> Unit,
) {
    Text(text = stringResource(headerRes), style = MaterialTheme.typography.titleMedium)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        FilterChip(
            selected = selectedId == null,
            onClick = { onSelect(null) },
            label = { Text(stringResource(R.string.map_filter_any)) },
            modifier = Modifier.testTag(allTag),
        )
        options.forEach { option ->
            val isSelected = selectedId == option.id
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(if (isSelected) null else option.id) },
                label = { Text(option.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("$tagPrefix${option.id}"),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThematicOverlaySection(
    filterState: MapFilterState,
    callbacks: MapLayersCallbacks,
) {
    Text(
        text = stringResource(R.string.map_layers_overlays_header),
        style = MaterialTheme.typography.titleMedium,
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        MapThematicOverlay.entries.forEach { overlay ->
            FilterChip(
                selected = filterState.activeOverlay == overlay,
                onClick = { callbacks.onSelectOverlay(overlay) },
                label = { Text(stringResource(overlayLabelRes(overlay))) },
                modifier = Modifier.testTag("map_overlay_chip_${overlay.name.lowercase()}"),
            )
        }
    }
}

@StringRes
internal fun overlayLabelRes(overlay: MapThematicOverlay): Int =
    when (overlay) {
        MapThematicOverlay.NONE -> R.string.map_overlay_none
        MapThematicOverlay.SOIL -> R.string.map_overlay_soil
        MapThematicOverlay.LIGHT -> R.string.map_overlay_light
        MapThematicOverlay.WATER -> R.string.map_overlay_water
        MapThematicOverlay.ROTATION -> R.string.map_overlay_rotation
        MapThematicOverlay.PROBLEMS -> R.string.map_overlay_problems
        MapThematicOverlay.EXPERIMENTS -> R.string.map_overlay_experiments
        MapThematicOverlay.CAPACITY -> R.string.map_overlay_capacity
        MapThematicOverlay.SUITABILITY -> R.string.map_overlay_suitability
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SuitabilityCropPickerSection(
    options: List<MapFilterOption>,
    selectedPlantId: String?,
    onSelectPlant: (String?) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val filteredOptions =
        remember(options, query) {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) options else options.filter { it.label.contains(trimmed, ignoreCase = true) }
        }
    Text(
        text = stringResource(R.string.map_suitability_picker_header),
        style = MaterialTheme.typography.titleMedium,
    )
    if (selectedPlantId == null) {
        Text(
            text = stringResource(R.string.map_suitability_picker_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (options.size > SUITABILITY_SEARCH_THRESHOLD) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            label = { Text(stringResource(R.string.map_suitability_picker_search)) },
            modifier = Modifier.fillMaxWidth().testTag("map_suitability_search_field"),
        )
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        filteredOptions.forEach { option ->
            val isSelected = selectedPlantId == option.id
            FilterChip(
                selected = isSelected,
                onClick = { onSelectPlant(if (isSelected) null else option.id) },
                label = { Text(option.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("map_suitability_plant_${option.id}"),
            )
        }
    }
}

private const val SUITABILITY_SEARCH_THRESHOLD = 8

@Composable
private fun LayersSection(
    filterState: MapFilterState,
    callbacks: MapLayersCallbacks,
) {
    Text(
        text = stringResource(R.string.map_layers_kinds_header),
        style = MaterialTheme.typography.titleMedium,
    )
    LayerSwitch(
        label = stringResource(R.string.map_layers_kind_areas),
        checked = filterState.showAreas,
        onCheckedChange = callbacks.onShowAreasChange,
        switchModifier = Modifier.testTag("map_switch_layer_areas"),
    )
    LayerSwitch(
        label = stringResource(R.string.map_layers_kind_growing_spaces),
        checked = filterState.showGrowingSpaces,
        onCheckedChange = callbacks.onShowGrowingSpacesChange,
        switchModifier = Modifier.testTag("map_switch_layer_spaces"),
    )
    LayerSwitch(
        label = stringResource(R.string.map_layers_kind_spatial_objects),
        checked = filterState.showSpatialObjects,
        onCheckedChange = callbacks.onShowSpatialObjectsChange,
        switchModifier = Modifier.testTag("map_switch_layer_objects"),
    )
    LayerSwitch(
        label = stringResource(R.string.map_layers_kind_plants),
        checked = filterState.showPlants,
        onCheckedChange = callbacks.onShowPlantsChange,
        switchModifier = Modifier.testTag("map_switch_layer_plants"),
    )
}

@Composable
private fun PlantLifecycleSection(
    filterState: MapFilterState,
    callbacks: MapLayersCallbacks,
) {
    Text(
        text = stringResource(R.string.map_layers_plant_lifecycle_header),
        style = MaterialTheme.typography.titleMedium,
    )
    LayerSwitch(
        label = stringResource(R.string.map_layers_plants_planned),
        checked = filterState.showPlannedPlants,
        onCheckedChange = callbacks.onShowPlannedPlantsChange,
        switchModifier = Modifier.testTag("map_switch_planned_plants"),
    )
    LayerSwitch(
        label = stringResource(R.string.map_layers_plants_active),
        checked = filterState.showActivePlants,
        onCheckedChange = callbacks.onShowActivePlantsChange,
        switchModifier = Modifier.testTag("map_switch_active_plants"),
    )
    LayerSwitch(
        label = stringResource(R.string.map_layers_plants_historical),
        checked = filterState.showHistoricalPlants,
        onCheckedChange = callbacks.onShowHistoricalPlantsChange,
        switchModifier = Modifier.testTag("map_switch_historical_plants"),
    )
}

@Composable
private fun LayerSwitch(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchModifier: Modifier = Modifier,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = Spacing.s),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = switchModifier,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GrowingSpaceTypesSection(
    filterState: MapFilterState,
    callbacks: MapLayersCallbacks,
) {
    Text(
        text = stringResource(R.string.map_layers_growing_space_types_header),
        style = MaterialTheme.typography.titleMedium,
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        GrowingSpaceType.entries.forEach { type ->
            FilterChip(
                selected = type !in filterState.hiddenGrowingSpaceTypes,
                onClick = { callbacks.onToggleGrowingSpaceType(type) },
                label = { Text(stringResource(spaceTypeLabelRes(type))) },
                modifier = Modifier.testTag("map_filter_space_type_${type.id}"),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InfrastructureTypesSection(
    filterState: MapFilterState,
    callbacks: MapLayersCallbacks,
) {
    Text(
        text = stringResource(R.string.map_layers_spatial_object_types_header),
        style = MaterialTheme.typography.titleMedium,
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        InfrastructureType.entries.forEach { type ->
            FilterChip(
                selected = type !in filterState.hiddenInfrastructureTypes,
                onClick = { callbacks.onToggleInfrastructureType(type) },
                label = { Text(stringResource(infrastructureTypeLabelRes(type))) },
                modifier = Modifier.testTag("map_filter_infra_type_${type.id}"),
            )
        }
    }
}

@Composable
private fun MapLayersFooter(
    filterState: MapFilterState,
    onReset: () -> Unit,
    onDone: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.screenMargin, vertical = Spacing.s),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(
            onClick = onReset,
            enabled = !filterState.isDefault,
            modifier = Modifier.testTag("map_layers_reset_button"),
        ) {
            Text(stringResource(R.string.map_layers_reset_action))
        }
        Button(
            onClick = onDone,
            modifier = Modifier.testTag("map_layers_done_button"),
        ) {
            Text(stringResource(R.string.map_layers_done_action))
        }
    }
}

@Composable
private fun HistoryRow(
    onNavigateToHistory: () -> Unit,
    onDismiss: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
    ) {
        TextButton(
            onClick = {
                onDismiss()
                onNavigateToHistory()
            },
            modifier = Modifier.testTag("map_layers_history_button"),
        ) {
            Text(stringResource(R.string.map_layers_history_action))
        }
    }
}
