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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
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
) {
    val sheetState = rememberModalBottomSheetState()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = modifier,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.screenMargin)
                    .padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Text(
                text = stringResource(R.string.map_layers_title),
                style = MaterialTheme.typography.titleLarge,
            )
            ThematicOverlaySection(filterState = filterState, callbacks = callbacks)
            if (areas.isNotEmpty()) {
                AreasFilterSection(
                    areas = areas,
                    selectedAreaId = filterState.selectedAreaId,
                    onSelectArea = callbacks.onSelectAreaFilter,
                )
            }
            LayersSection(filterState = filterState, callbacks = callbacks)
            if (filterState.showPlants) {
                PlantLifecycleSection(filterState = filterState, callbacks = callbacks)
            }
            GrowingSpaceTypesSection(filterState = filterState, callbacks = callbacks)
            InfrastructureTypesSection(filterState = filterState, callbacks = callbacks)
            ResetRow(filterState = filterState, callbacks = callbacks)
            HistoryRow(onNavigateToHistory = onNavigateToHistory, onDismiss = onDismiss)
        }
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
    val onSelectAreaFilter: (String?) -> Unit = {},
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
                label = { Text(area.name) },
                modifier = Modifier.testTag("map_area_filter_${area.id}"),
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
    }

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
    )
    LayerSwitch(
        label = stringResource(R.string.map_layers_kind_growing_spaces),
        checked = filterState.showGrowingSpaces,
        onCheckedChange = callbacks.onShowGrowingSpacesChange,
    )
    LayerSwitch(
        label = stringResource(R.string.map_layers_kind_spatial_objects),
        checked = filterState.showSpatialObjects,
        onCheckedChange = callbacks.onShowSpatialObjectsChange,
    )
    LayerSwitch(
        label = stringResource(R.string.map_layers_kind_plants),
        checked = filterState.showPlants,
        onCheckedChange = callbacks.onShowPlantsChange,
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
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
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
            )
        }
    }
}

@Composable
private fun ResetRow(
    filterState: MapFilterState,
    callbacks: MapLayersCallbacks,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        TextButton(
            onClick = callbacks.onReset,
            enabled = !filterState.isDefault,
        ) {
            Text(stringResource(R.string.map_layers_reset_action))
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
        horizontalArrangement = Arrangement.End,
    ) {
        TextButton(
            onClick = {
                onDismiss()
                onNavigateToHistory()
            },
        ) {
            Text(stringResource(R.string.map_layers_history_action))
        }
    }
}
