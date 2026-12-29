package com.mytuin.gardenplanner.ui.plants

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.ImportExport
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Yard
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.ui.components.DateFormatters
import com.mytuin.gardenplanner.ui.components.EmptyState
import com.mytuin.gardenplanner.ui.components.ErrorState
import com.mytuin.gardenplanner.ui.components.PlantIcon
import com.mytuin.gardenplanner.ui.components.PlantIconKind
import com.mytuin.gardenplanner.ui.components.PlantIconResolver
import com.mytuin.gardenplanner.ui.components.labels.dataOriginLabelRes
import com.mytuin.gardenplanner.ui.components.labels.lightRequirementLabelRes
import com.mytuin.gardenplanner.ui.components.labels.plantInstanceLifecycleLabelRes
import com.mytuin.gardenplanner.ui.theme.PaperCardDefaults
import com.mytuin.gardenplanner.ui.theme.Spacing

private val LIST_BOTTOM_PADDING = 88.dp
private val ACTION_BUTTON_ICON_SIZE = 18.dp

@Suppress("LongParameterList")
@Composable
fun PlantsScreen(
    onPlantClick: (plantId: String) -> Unit = {},
    onCultivarClick: (plantId: String, cultivarId: String) -> Unit = { plantId, _ -> onPlantClick(plantId) },
    onPlantInstanceClick: (instanceId: String) -> Unit = {},
    onAddPlantClick: () -> Unit = {},
    onCreateCustomPlantClick: () -> Unit = {},
    onPlantImportExportClick: () -> Unit = {},
    onSourcesClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: PlantsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showFilterSheet by rememberSaveable { mutableStateOf(false) }
    var showParentPicker by rememberSaveable { mutableStateOf(false) }
    var newCultivarParentId by rememberSaveable { mutableStateOf<String?>(null) }

    val onAddCultivarClick = {
        viewModel.clearCultivarSaveError()
        showParentPicker = true
    }
    PlantsScaffoldContent(
        uiState = uiState,
        viewModel = viewModel,
        onPlantClick = onPlantClick,
        onCultivarClick = onCultivarClick,
        onPlantInstanceClick = onPlantInstanceClick,
        onAddPlantClick = onAddPlantClick,
        onCreateCustomPlantClick = onCreateCustomPlantClick,
        onAddCultivarClick = onAddCultivarClick,
        onPlantImportExportClick = onPlantImportExportClick,
        onSourcesClick = onSourcesClick,
        onOpenAllFilters = { showFilterSheet = true },
        modifier = modifier,
    )
    PlantsOverlays(
        uiState = uiState,
        viewModel = viewModel,
        showFilterSheet = showFilterSheet,
        showParentPicker = showParentPicker,
        newCultivarParentId = newCultivarParentId,
        onDismissFilterSheet = { showFilterSheet = false },
        onSelectParentPlant = { parent ->
            showParentPicker = false
            viewModel.clearCultivarSaveError()
            newCultivarParentId = parent.id
        },
        onDismissParentPicker = { showParentPicker = false },
        onCultivarSaved = { saved ->
            newCultivarParentId = null
            onCultivarClick(saved.plantId, saved.id)
        },
        onDismissCultivarEditor = {
            newCultivarParentId = null
            viewModel.onCultivarEditorDismissed()
        },
    )
}

@Suppress("LongParameterList")
@Composable
private fun PlantsScaffoldContent(
    uiState: PlantsUiState,
    viewModel: PlantsViewModel,
    onPlantClick: (plantId: String) -> Unit,
    onCultivarClick: (plantId: String, cultivarId: String) -> Unit,
    onPlantInstanceClick: (instanceId: String) -> Unit,
    onAddPlantClick: () -> Unit,
    onCreateCustomPlantClick: () -> Unit,
    onAddCultivarClick: () -> Unit,
    onPlantImportExportClick: () -> Unit,
    onSourcesClick: () -> Unit,
    onOpenAllFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.testTag("plants_screen"),
        containerColor = Color.Transparent,
        topBar = {
            PlantsTopBar(
                selectedTab = uiState.selectedTab,
                onSourcesClick = onSourcesClick,
                onPlantImportExportClick = onPlantImportExportClick,
                onPrimaryAddClick =
                    if (uiState.selectedTab == PlantsTab.LIBRARY) onCreateCustomPlantClick else onAddPlantClick,
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            PlantsTabRow(
                selectedTab = uiState.selectedTab,
                myPlantsCount = uiState.myPlants.size,
                onSelectTab = viewModel::onSelectTab,
            )
            PlantsScreenBody(
                uiState = uiState,
                viewModel = viewModel,
                onPlantClick = onPlantClick,
                onCultivarClick = onCultivarClick,
                onPlantInstanceClick = onPlantInstanceClick,
                onAddPlantClick = onAddPlantClick,
                onCreateCustomPlantClick = onCreateCustomPlantClick,
                onAddCultivarClick = onAddCultivarClick,
                onOpenAllFilters = onOpenAllFilters,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun PlantsOverlays(
    uiState: PlantsUiState,
    viewModel: PlantsViewModel,
    showFilterSheet: Boolean,
    showParentPicker: Boolean,
    newCultivarParentId: String?,
    onDismissFilterSheet: () -> Unit,
    onSelectParentPlant: (Plant) -> Unit,
    onDismissParentPicker: () -> Unit,
    onCultivarSaved: (Cultivar) -> Unit,
    onDismissCultivarEditor: () -> Unit,
) {
    if (showFilterSheet) {
        PlantFilterBottomSheet(
            filters = uiState.filters,
            availableRotationGroups = uiState.availableRotationGroups,
            availableFamilies = uiState.availableFamilies,
            onSelectOrigin = viewModel::onFilterOriginSelected,
            onSelectLight = viewModel::onFilterLightSelected,
            onSelectLifecycle = viewModel::onFilterLifecycleSelected,
            onSelectFrost = viewModel::onFilterFrostSelected,
            onSelectRotation = viewModel::onFilterRotationSelected,
            onSelectFamily = viewModel::onFilterFamilySelected,
            onToggleContainerOnly = viewModel::onToggleContainerOnly,
            onToggleSuitableNowOnly = viewModel::onToggleSuitableNowOnly,
            onResetAll = viewModel::onResetFilters,
            onDismiss = onDismissFilterSheet,
            hasSearchOrCategory = uiState.searchQuery.isNotEmpty() || uiState.selectedCategory != PlantCategory.ALL,
        )
    }

    if (showParentPicker) {
        SelectParentPlantForCultivarDialog(
            plants = uiState.allPlants,
            onPlantSelected = onSelectParentPlant,
            onDismiss = onDismissParentPicker,
        )
    }

    if (newCultivarParentId != null) {
        val parentPlant = uiState.allPlants.firstOrNull { it.id == newCultivarParentId }
        LaunchedEffect(newCultivarParentId, uiState.isLoading, parentPlant) {
            if (!uiState.isLoading && parentPlant == null) {
                onDismissCultivarEditor()
            }
        }
        if (parentPlant != null) {
            CultivarEditorDialog(
                plantId = newCultivarParentId,
                initial = null,
                initialOverride = null,
                isSaving = uiState.isSavingCultivar,
                errorMessage = uiState.cultivarSaveErrorRes?.let { stringResource(it) } ?: uiState.cultivarSaveError,
                onSave = { draft -> viewModel.saveCultivar(draft, onCultivarSaved) },
                onDismiss = onDismissCultivarEditor,
                unitSystem = uiState.unitSystem,
                parentPlant = parentPlant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlantsTopBar(
    selectedTab: PlantsTab,
    onSourcesClick: () -> Unit,
    onPlantImportExportClick: () -> Unit,
    onPrimaryAddClick: () -> Unit,
) {
    val addContentDescriptionRes =
        if (selectedTab == PlantsTab.LIBRARY) R.string.plants_create_custom_cd else R.string.action_add_plant
    TopAppBar(
        title = { Text(stringResource(R.string.nav_plants)) },
        colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        actions = {
            IconButton(
                onClick = onSourcesClick,
                modifier = Modifier.testTag("plants_sources_button"),
            ) {
                Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = stringResource(R.string.sources_screen_title))
            }
            IconButton(
                onClick = onPlantImportExportClick,
                modifier = Modifier.testTag("plants_import_export_button"),
            ) {
                Icon(Icons.Filled.ImportExport, contentDescription = stringResource(R.string.plants_import_export_cd))
            }
            IconButton(
                onClick = onPrimaryAddClick,
                modifier = Modifier.testTag("plants_add_button"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(addContentDescriptionRes))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlantsTabRow(
    selectedTab: PlantsTab,
    myPlantsCount: Int,
    onSelectTab: (PlantsTab) -> Unit,
) {
    Column {
        SecondaryTabRow(
            selectedTabIndex = selectedTab.ordinal,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier.testTag("plants_tab_row"),
        ) {
            Tab(
                selected = selectedTab == PlantsTab.MY_PLANTS,
                onClick = { onSelectTab(PlantsTab.MY_PLANTS) },
                text = {
                    val baseLabel = stringResource(R.string.tab_my_plants)
                    Text(
                        text =
                            if (myPlantsCount > 0) {
                                stringResource(R.string.plants_tab_my_plants_count_format, baseLabel, myPlantsCount)
                            } else {
                                baseLabel
                            },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                modifier = Modifier.testTag("tab_my_plants"),
            )
            Tab(
                selected = selectedTab == PlantsTab.LIBRARY,
                onClick = { onSelectTab(PlantsTab.LIBRARY) },
                text = {
                    Text(
                        text = stringResource(R.string.tab_plant_library),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                modifier = Modifier.testTag("tab_plant_library"),
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Suppress("LongParameterList")
@Composable
private fun PlantsScreenBody(
    uiState: PlantsUiState,
    viewModel: PlantsViewModel,
    onPlantClick: (String) -> Unit,
    onCultivarClick: (String, String) -> Unit,
    onPlantInstanceClick: (String) -> Unit,
    onAddPlantClick: () -> Unit,
    onCreateCustomPlantClick: () -> Unit,
    onAddCultivarClick: () -> Unit,
    onOpenAllFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        uiState.isLoading ->
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        (uiState.selectedTab == PlantsTab.LIBRARY && uiState.hasError && uiState.allPlants.isEmpty()) ||
            (uiState.selectedTab == PlantsTab.MY_PLANTS && uiState.myPlantsError) ->
            ErrorState(
                message = stringResource(R.string.error_default_message),
                onRetry = viewModel::retry,
                modifier = modifier.fillMaxSize(),
            )
        uiState.selectedTab == PlantsTab.LIBRARY ->
            PlantLibraryContent(
                uiState = uiState,
                viewModel = viewModel,
                onPlantClick = onPlantClick,
                onCultivarClick = onCultivarClick,
                onPlantInstanceClick = onPlantInstanceClick,
                onCreateCustomPlantClick = onCreateCustomPlantClick,
                onAddCultivarClick = onAddCultivarClick,
                onOpenAllFilters = onOpenAllFilters,
                modifier = modifier,
            )
        else ->
            MyPlantsContent(
                totalMyPlantsCount = uiState.myPlants.size,
                myPlants = uiState.filteredMyPlants,
                searchQuery = uiState.myPlantsQuery,
                onSearchQueryChange = viewModel::onMyPlantsQueryChange,
                selectedFilter = uiState.selectedMyPlantsFilter,
                onFilterSelected = viewModel::onMyPlantsFilterSelected,
                onPlantInstanceClick = onPlantInstanceClick,
                onAddPlantClick = onAddPlantClick,
                modifier = modifier,
            )
    }
}

@Suppress("LongParameterList")
@Composable
internal fun PlantLibraryContent(
    uiState: PlantsUiState,
    viewModel: PlantsViewModel,
    onPlantClick: (String) -> Unit,
    onCultivarClick: (String, String) -> Unit,
    onPlantInstanceClick: (String) -> Unit,
    onCreateCustomPlantClick: () -> Unit,
    onAddCultivarClick: () -> Unit = {},
    onOpenAllFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize().padding(horizontal = Spacing.screenMargin)) {
        PlantLibraryActionRow(
            canAddCultivar = uiState.allPlants.isNotEmpty(),
            onAddPlantClick = onCreateCustomPlantClick,
            onAddCultivarClick = onAddCultivarClick,
        )
        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = viewModel::onSearchQueryChange,
            modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.s).testTag("plants_search_field"),
            placeholder = { Text(stringResource(R.string.search_plants_hint)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (uiState.searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { viewModel.onSearchQueryChange("") },
                        modifier = Modifier.testTag("plants_search_clear_button"),
                    ) {
                        Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.plants_clear_search_cd))
                    }
                }
            },
            singleLine = true,
        )
        PlantCategoryChipsRow(selectedCategory = uiState.selectedCategory, onCategorySelected = viewModel::onCategorySelected)
        PlantsQuickFilterRow(
            filters = uiState.filters,
            onOpenAllFilters = onOpenAllFilters,
            onToggleCustomOnly = {
                val next =
                    if (uiState.filters.originFilter == PlantOriginFilter.CUSTOM_ONLY) {
                        PlantOriginFilter.ALL
                    } else {
                        PlantOriginFilter.CUSTOM_ONLY
                    }
                viewModel.onFilterOriginSelected(next)
            },
            onToggleContainerOnly = viewModel::onToggleContainerOnly,
            onToggleSuitableNowOnly = viewModel::onToggleSuitableNowOnly,
            onResetFilters = viewModel::onResetFilters,
            hasSearchOrCategory = uiState.searchQuery.isNotEmpty() || uiState.selectedCategory != PlantCategory.ALL,
        )
        if (uiState.isEvaluatingSuitability) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.xs))
        }
        if (uiState.hasError || uiState.rotationGroupsError) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.xs).testTag("plants_stale_error_banner"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.s, vertical = Spacing.xs),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.plants_stale_data_error),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f).padding(end = Spacing.xs),
                    )
                    TextButton(onClick = viewModel::retry) {
                        Text(stringResource(R.string.error_retry))
                    }
                }
            }
        }
        PlantLibraryResultsList(
            uiState = uiState,
            onPlantClick = onPlantClick,
            onCultivarClick = onCultivarClick,
            onPlantInstanceClick = onPlantInstanceClick,
            onCreateCustomPlantClick = onCreateCustomPlantClick,
            onRetry = viewModel::retry,
        )
    }
}

@Composable
private fun PlantLibraryActionRow(
    canAddCultivar: Boolean,
    onAddPlantClick: () -> Unit,
    onAddCultivarClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.s),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        OutlinedButton(
            onClick = onAddPlantClick,
            modifier = Modifier.weight(1f).testTag("library_add_plant_button"),
        ) {
            Icon(
                Icons.Filled.Add,
                contentDescription = null,
                modifier = Modifier.padding(end = Spacing.xs).size(ACTION_BUTTON_ICON_SIZE),
            )
            Text(
                text = stringResource(R.string.plants_library_add_plant_action),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        OutlinedButton(
            onClick = onAddCultivarClick,
            enabled = canAddCultivar,
            modifier = Modifier.weight(1f).testTag("library_add_cultivar_button"),
        ) {
            Icon(
                Icons.Filled.Add,
                contentDescription = null,
                modifier = Modifier.padding(end = Spacing.xs).size(ACTION_BUTTON_ICON_SIZE),
            )
            Text(
                text = stringResource(R.string.plants_library_add_cultivar_action),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PlantLibraryResultsList(
    uiState: PlantsUiState,
    onPlantClick: (String) -> Unit,
    onCultivarClick: (String, String) -> Unit,
    onPlantInstanceClick: (String) -> Unit,
    onCreateCustomPlantClick: () -> Unit,
    onRetry: () -> Unit,
) {
    val grouped = uiState.groupedSearchResults
    when {
        uiState.filters.suitableNowOnly && uiState.suitabilityError ->
            ErrorState(
                message = stringResource(R.string.plants_suitability_evaluation_error),
                onRetry = onRetry,
                modifier = Modifier.fillMaxSize().testTag("plants_suitability_error_state"),
            )
        uiState.isEvaluatingSuitability &&
            ((grouped != null && grouped.isEmpty) || (grouped == null && uiState.filteredPlants.isEmpty())) ->
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        grouped != null && grouped.isEmpty -> LibraryEmptyState(onCreateCustomPlantClick = onCreateCustomPlantClick)
        grouped != null ->
            GroupedSearchList(
                grouped = grouped,
                matchedHintsByPlantId = uiState.matchedHintsByPlantId,
                onPlantClick = onPlantClick,
                onCultivarClick = onCultivarClick,
                onPlantInstanceClick = onPlantInstanceClick,
            )
        uiState.filteredPlants.isEmpty() -> LibraryEmptyState(onCreateCustomPlantClick = onCreateCustomPlantClick)
        else ->
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(Spacing.s),
                contentPadding = PaddingValues(bottom = LIST_BOTTOM_PADDING),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(uiState.filteredPlants, key = { it.id }) { plant ->
                    PlantLibraryCard(
                        plant = plant,
                        matchedHint = uiState.matchedHintsByPlantId[plant.id],
                        onClick = { onPlantClick(plant.id) },
                        modifier = Modifier.testTag("plant_card_${plant.id}"),
                    )
                }
            }
    }
}

@Composable
private fun LibraryEmptyState(onCreateCustomPlantClick: () -> Unit) {
    EmptyState(
        title = stringResource(R.string.empty_plants_title),
        description = stringResource(R.string.empty_plants_description),
        icon = Icons.Filled.Eco,
        actionLabel = stringResource(R.string.plants_empty_create_action),
        onAction = onCreateCustomPlantClick,
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun GroupedSearchList(
    grouped: GroupedSearchResults,
    matchedHintsByPlantId: Map<String, String>,
    onPlantClick: (String) -> Unit,
    onCultivarClick: (String, String) -> Unit,
    onPlantInstanceClick: (String) -> Unit,
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
        contentPadding = PaddingValues(bottom = LIST_BOTTOM_PADDING),
        modifier = Modifier.fillMaxSize().testTag("grouped_search_list"),
    ) {
        if (grouped.plants.isNotEmpty()) {
            item(key = "header_plants") {
                SearchGroupHeader(stringResource(R.string.plants_search_group_plants), grouped.plants.size)
            }
            items(grouped.plants, key = { "search_plant_${it.id}" }) { plant ->
                PlantLibraryCard(
                    plant = plant,
                    matchedHint = matchedHintsByPlantId[plant.id],
                    onClick = { onPlantClick(plant.id) },
                    modifier = Modifier.testTag("plant_card_${plant.id}"),
                )
            }
        }
        if (grouped.cultivars.isNotEmpty()) {
            item(key = "header_cultivars") {
                SearchGroupHeader(stringResource(R.string.plants_search_group_cultivars), grouped.cultivars.size)
            }
            items(grouped.cultivars, key = { "search_cultivar_${it.cultivar.id}" }) { hit ->
                CultivarSearchCard(
                    result = hit,
                    onClick = { onCultivarClick(hit.parentPlant.id, hit.cultivar.id) },
                )
            }
        }
        if (grouped.myPlants.isNotEmpty()) {
            item(key = "header_my_plants") {
                SearchGroupHeader(stringResource(R.string.plants_search_group_my_plants), grouped.myPlants.size)
            }
            items(grouped.myPlants, key = { "search_my_${it.instance.id}" }) { item ->
                MyPlantCard(
                    item = item,
                    onClick = { onPlantInstanceClick(item.instance.id) },
                    modifier = Modifier.testTag("search_my_plant_card_${item.instance.id}"),
                )
            }
        }
    }
}

@Composable
private fun SearchGroupHeader(
    title: String,
    count: Int,
) {
    Text(
        text = "$title ($count)",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = Spacing.xs),
    )
}

@Composable
private fun CultivarSearchCard(
    result: CultivarSearchResult,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().testTag("cultivar_search_card_${result.cultivar.id}"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m)) {
            PlantCardHeader(
                name = result.cultivar.name,
                iconKind =
                    PlantIconResolver.resolve(
                        plantId = result.parentPlant.id,
                        plantName = result.parentPlant.canonicalName,
                        family = result.parentPlant.family,
                        plantIconKey = result.parentPlant.iconKey,
                        cultivarIconKey = result.cultivar.iconKey,
                    ),
                badgeLabel =
                    if (result.cultivar.dataOrigin != DataOrigin.BUILT_IN) {
                        stringResource(dataOriginLabelRes(result.cultivar.dataOrigin))
                    } else {
                        null
                    },
            )
            Text(
                text = stringResource(R.string.plants_search_cultivar_subtitle_format, result.parentPlant.canonicalName),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            result.cultivar.description?.takeIf { it.isNotBlank() }?.let { desc ->
                Spacer(Modifier.height(Spacing.xs))
                Text(
                    text = desc,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PlantCategoryChipsRow(
    selectedCategory: PlantCategory,
    onCategorySelected: (PlantCategory) -> Unit,
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.xs),
    ) {
        items(PlantCategory.entries, key = { it.name }) { category ->
            val label =
                when (category) {
                    PlantCategory.ALL -> stringResource(R.string.filter_all)
                    PlantCategory.VEGETABLES -> stringResource(R.string.filter_vegetables)
                    PlantCategory.HERBS -> stringResource(R.string.filter_herbs)
                    PlantCategory.FRUIT -> stringResource(R.string.filter_fruit)
                }
            FilterChip(
                selected = selectedCategory == category,
                onClick = { onCategorySelected(category) },
                label = { Text(label) },
                modifier = Modifier.testTag("filter_chip_${category.name.lowercase()}"),
            )
        }
    }
}

@Composable
private fun PlantLibraryCard(
    plant: Plant,
    matchedHint: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m)) {
            PlantCardHeader(
                name = plant.canonicalName,
                iconKind =
                    PlantIconResolver.resolve(
                        plantId = plant.id,
                        plantName = plant.canonicalName,
                        family = plant.family,
                        plantIconKey = plant.iconKey,
                    ),
                badgeLabel = plant.lightRequirement?.let { stringResource(lightRequirementLabelRes(it)) },
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                plant.scientificName?.let { sci ->
                    Text(
                        text = sci,
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                if (plant.dataOrigin != DataOrigin.BUILT_IN) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.extraSmall,
                    ) {
                        Text(
                            text = stringResource(dataOriginLabelRes(plant.dataOrigin)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            matchedHint?.let { hint ->
                Text(
                    text = stringResource(R.string.plant_matches_alias_format, hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!plant.description.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(Spacing.xs))
                Text(
                    text = plant.description,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun MyPlantsContent(
    totalMyPlantsCount: Int,
    myPlants: List<UserPlantSummaryItem>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedFilter: MyPlantsFilter,
    onFilterSelected: (MyPlantsFilter) -> Unit,
    onPlantInstanceClick: (String) -> Unit,
    onAddPlantClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (totalMyPlantsCount == 0) {
        EmptyState(
            title = stringResource(R.string.my_plants_empty_title),
            description = stringResource(R.string.my_plants_empty_description),
            icon = Icons.Filled.Yard,
            actionLabel = stringResource(R.string.my_plants_empty_action),
            onAction = onAddPlantClick,
            modifier = modifier.fillMaxSize().padding(Spacing.screenMargin),
        )
        return
    }
    Column(modifier = modifier.fillMaxSize().padding(horizontal = Spacing.screenMargin)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.s).testTag("my_plants_search_field"),
            placeholder = { Text(stringResource(R.string.my_plants_search_hint)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier.testTag("my_plants_search_clear_button"),
                    ) {
                        Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.plants_clear_search_cd))
                    }
                }
            },
            singleLine = true,
        )
        MyPlantsFilterRow(selectedFilter = selectedFilter, onFilterSelected = onFilterSelected)
        if (myPlants.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.my_plants_filter_empty_title),
                description = stringResource(R.string.my_plants_filter_empty_description),
                icon = Icons.Filled.Eco,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(Spacing.s),
                contentPadding = PaddingValues(top = Spacing.s, bottom = LIST_BOTTOM_PADDING),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(myPlants, key = { it.instance.id }) { item ->
                    MyPlantCard(
                        item = item,
                        onClick = { onPlantInstanceClick(item.instance.id) },
                        modifier = Modifier.testTag("my_plant_card_${item.instance.id}"),
                    )
                }
            }
        }
    }
}

@Composable
private fun MyPlantsFilterRow(
    selectedFilter: MyPlantsFilter,
    onFilterSelected: (MyPlantsFilter) -> Unit,
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.xs),
    ) {
        items(MyPlantsFilter.entries, key = { it.name }) { filter ->
            val label =
                when (filter) {
                    MyPlantsFilter.ALL -> stringResource(R.string.my_plants_filter_all)
                    MyPlantsFilter.GROWING -> stringResource(R.string.my_plants_filter_growing)
                    MyPlantsFilter.PLANNED -> stringResource(R.string.my_plants_filter_planned)
                    MyPlantsFilter.PAST -> stringResource(R.string.my_plants_filter_past)
                }
            FilterChip(
                selected = selectedFilter == filter,
                onClick = { onFilterSelected(filter) },
                label = { Text(label) },
                modifier = Modifier.testTag("my_plants_filter_${filter.name.lowercase()}"),
            )
        }
    }
}

@Composable
private fun MyPlantCard(
    item: UserPlantSummaryItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(modifier = Modifier.padding(Spacing.m)) {
            val displayName = item.plantName.ifBlank { stringResource(R.string.map_shape_kind_plant) }
            PlantCardHeader(
                name = displayName,
                iconKind =
                    PlantIconResolver.resolve(
                        plantId = item.instance.plantId,
                        plantName = displayName,
                        canonicalName = item.canonicalPlantName,
                        family = item.parentPlantFamily,
                        plantIconKey = item.parentPlantIconKey,
                        cultivarIconKey = item.cultivarIconKey,
                        instanceIconKey = item.instance.iconKey,
                    ),
                badgeLabel = item.instance.lifecycle?.let { stringResource(plantInstanceLifecycleLabelRes(it)) },
            )
            if (item.cultivarName != null) {
                Text(
                    text = item.cultivarName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.height(Spacing.xs))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text =
                        if (item.spaceName != null) {
                            stringResource(R.string.plant_instance_location_format, item.spaceName)
                        } else {
                            stringResource(R.string.plant_instance_unplaced)
                        },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false).padding(end = Spacing.s),
                )
                val date = item.instance.plantedDate?.date ?: item.instance.plannedDate?.date
                if (date != null) {
                    Text(
                        text = DateFormatters.rememberMediumDate(date),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlantCardHeader(
    name: String,
    iconKind: PlantIconKind,
    badgeLabel: String?,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f, fill = false).padding(end = Spacing.s),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlantIcon(kind = iconKind, modifier = Modifier.size(24.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        badgeLabel?.let { label ->
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = Spacing.s, vertical = Spacing.xs),
                )
            }
        }
    }
}
