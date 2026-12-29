package com.mytuin.gardenplanner.ui.garden

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Yard
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.ui.components.EmptyState
import com.mytuin.gardenplanner.ui.components.ErrorState
import com.mytuin.gardenplanner.ui.components.StatusPill
import com.mytuin.gardenplanner.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GrowingSpacesListScreen(
    onNavigateBack: () -> Unit,
    onCreateSpace: () -> Unit,
    onSpaceClick: (growingSpaceId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GrowingSpacesListViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        containerColor = Color.Transparent,
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                title = { Text(stringResource(R.string.growing_spaces_list_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_action),
                        )
                    }
                },
                actions = {
                    if (uiState is GrowingSpacesListUiState.Ready) {
                        IconButton(onClick = onCreateSpace) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription =
                                    stringResource(R.string.growing_spaces_list_create_action),
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        GrowingSpacesListContent(
            uiState = uiState,
            onCreateSpace = onCreateSpace,
            onSpaceClick = onSpaceClick,
            onSelectAreaFilter = viewModel::selectAreaFilter,
            onRetry = viewModel::retry,
            modifier = Modifier.padding(innerPadding),
        )
    }
}

@Composable
fun GrowingSpacesListContent(
    uiState: GrowingSpacesListUiState,
    onCreateSpace: () -> Unit,
    onSpaceClick: (growingSpaceId: String) -> Unit,
    modifier: Modifier = Modifier,
    onSelectAreaFilter: (String?) -> Unit = {},
    onRetry: () -> Unit = {},
) {
    when (uiState) {
        GrowingSpacesListUiState.Loading ->
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        GrowingSpacesListUiState.NoSpaces ->
            EmptyState(
                title = stringResource(R.string.growing_spaces_list_empty_title),
                description = stringResource(R.string.growing_spaces_list_empty_description),
                icon = Icons.Filled.Yard,
                actionLabel = stringResource(R.string.growing_spaces_list_empty_action),
                onAction = onCreateSpace,
                modifier = modifier,
            )
        is GrowingSpacesListUiState.Ready ->
            GrowingSpacesList(
                spaces = uiState.spaces,
                areas = uiState.areas,
                selectedAreaFilter = uiState.selectedAreaFilter,
                hasUnassignedSpaces = uiState.hasUnassignedSpaces,
                unitSystem = uiState.unitSystem,
                onSelectAreaFilter = onSelectAreaFilter,
                onSpaceClick = onSpaceClick,
                modifier = modifier,
            )
        GrowingSpacesListUiState.Error ->
            ErrorState(
                message = stringResource(R.string.growing_spaces_list_error),
                onRetry = onRetry,
                modifier = modifier,
            )
    }
}

@Suppress("LongParameterList")
@Composable
private fun GrowingSpacesList(
    spaces: List<GrowingSpace>,
    areas: List<Area>,
    selectedAreaFilter: String?,
    hasUnassignedSpaces: Boolean,
    unitSystem: UnitSystem,
    onSelectAreaFilter: (String?) -> Unit,
    onSpaceClick: (growingSpaceId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val areaNameById = areas.associate { it.id to it.name }
    Column(modifier = modifier.fillMaxSize()) {
        if (areas.isNotEmpty()) {
            AreaFilterChipsRow(
                areas = areas,
                selectedAreaFilter = selectedAreaFilter,
                hasUnassignedSpaces = hasUnassignedSpaces,
                onSelectAreaFilter = onSelectAreaFilter,
            )
            HorizontalDivider()
        }
        if (spaces.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.growing_spaces_list_filter_empty),
                description = stringResource(R.string.growing_spaces_list_filter_empty_description),
                icon = Icons.Filled.Yard,
                actionLabel = stringResource(R.string.growing_spaces_show_all_action),
                onAction = { onSelectAreaFilter(null) },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(spaces, key = { it.id }) { space ->
                    GrowingSpaceRow(
                        space = space,
                        areaName = space.areaId?.let { areaNameById[it] },
                        unitSystem = unitSystem,
                        onClick = { onSpaceClick(space.id) },
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun AreaFilterChipsRow(
    areas: List<Area>,
    selectedAreaFilter: String?,
    hasUnassignedSpaces: Boolean,
    onSelectAreaFilter: (String?) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenMargin, vertical = Spacing.s),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        FilterChip(
            selected = selectedAreaFilter == null,
            onClick = { onSelectAreaFilter(null) },
            label = { Text(stringResource(R.string.growing_spaces_area_filter_all)) },
            modifier = Modifier.testTag("spaces_area_filter_all"),
        )
        areas.forEach { area ->
            FilterChip(
                selected = selectedAreaFilter == area.id,
                onClick = { onSelectAreaFilter(area.id) },
                label = { Text(area.name) },
                modifier = Modifier.testTag("spaces_area_filter_${area.id}"),
            )
        }
        if (hasUnassignedSpaces) {
            FilterChip(
                selected = selectedAreaFilter == GrowingSpacesListUiState.UNASSIGNED_AREA_FILTER,
                onClick = { onSelectAreaFilter(GrowingSpacesListUiState.UNASSIGNED_AREA_FILTER) },
                label = { Text(stringResource(R.string.growing_spaces_area_filter_unassigned)) },
                modifier = Modifier.testTag("spaces_area_filter_unassigned"),
            )
        }
    }
}

@Composable
private fun GrowingSpaceRow(
    space: GrowingSpace,
    areaName: String?,
    unitSystem: UnitSystem,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = Spacing.screenMargin, vertical = Spacing.m)
                .testTag("growing_space_row_${space.id}"),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Text(
                text = space.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = secondaryLine(space, areaName, unitSystem),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            StatusPill(text = stringResource(statusLabelRes(space.status)))
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun secondaryLine(
    space: GrowingSpace,
    areaName: String?,
    unitSystem: UnitSystem,
): String {
    val typeLabel = stringResource(spaceTypeLabelRes(space.spaceType))
    val dimensions = dimensionSummary(space, unitSystem)
    return listOfNotNull(
        typeLabel,
        dimensions.ifBlank { null },
        areaName,
    ).joinToString(" · ")
}

private fun dimensionSummary(
    space: GrowingSpace,
    unitSystem: UnitSystem,
): String {
    val length = space.lengthMetres
    val width = space.widthMetres
    val unitLabel = UnitConverter.lengthUnitLabel(unitSystem)
    return when {
        length != null && width != null -> {
            val lStr = formatDimension(UnitConverter.lengthToDisplay(length, unitSystem))
            val wStr = formatDimension(UnitConverter.lengthToDisplay(width, unitSystem))
            "$lStr × $wStr $unitLabel"
        }
        length != null -> "${formatDimension(UnitConverter.lengthToDisplay(length, unitSystem))} $unitLabel"
        else -> ""
    }
}
