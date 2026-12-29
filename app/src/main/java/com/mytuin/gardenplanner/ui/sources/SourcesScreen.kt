package com.mytuin.gardenplanner.ui.sources

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceType
import com.mytuin.gardenplanner.ui.components.EmptyState
import com.mytuin.gardenplanner.ui.components.ErrorState
import com.mytuin.gardenplanner.ui.components.StatusPill
import com.mytuin.gardenplanner.ui.components.labels.geographicScopeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.sourceStatusLabelRes
import com.mytuin.gardenplanner.ui.components.labels.sourceTypeLabelRes
import com.mytuin.gardenplanner.ui.theme.PaperCardDefaults
import com.mytuin.gardenplanner.ui.theme.Spacing

@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SourcesScreen(
    onNavigateBack: () -> Unit,
    onPlantClick: (String) -> Unit = {},
    onSpaceClick: (String) -> Unit = {},
    onOpenDecisionHistory: () -> Unit = {},
    onOpenExperiments: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: SourcesViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    SourcesOverlays(
        uiState = uiState,
        viewModel = viewModel,
        onPlantClick = onPlantClick,
        onSpaceClick = onSpaceClick,
        onOpenDecisionHistory = onOpenDecisionHistory,
        onOpenExperiments = onOpenExperiments,
    )

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        containerColor = Color.Transparent,
        modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection).testTag("sources_screen"),
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                title = { Text(stringResource(R.string.sources_screen_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("sources_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.sources_nav_cd_back),
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = viewModel::openCreateEditor,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("sources_add_fab"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.sources_add_action))
            }
        },
    ) { innerPadding ->
        SourcesScreenBody(
            uiState = uiState,
            onRetry = viewModel::retry,
            onSearchQueryChange = viewModel::onSearchQueryChanged,
            onTypeFilterSelected = viewModel::onTypeFilterSelected,
            onStatusFilterSelected = viewModel::onStatusFilterSelected,
            onClearFilters = viewModel::clearFilters,
            onAddSource = viewModel::openCreateEditor,
            onSelectSource = viewModel::openDetail,
            modifier = Modifier.padding(innerPadding),
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun SourcesOverlays(
    uiState: SourcesUiState,
    viewModel: SourcesViewModel,
    onPlantClick: (String) -> Unit,
    onSpaceClick: (String) -> Unit,
    onOpenDecisionHistory: () -> Unit,
    onOpenExperiments: () -> Unit,
) {
    uiState.detail?.let { detail ->
        SourceDetailSheet(
            detail = detail,
            onDismiss = viewModel::dismissDetail,
            onEdit = viewModel::openEditEditor,
            onStatusChange = { newStatus -> viewModel.changeSourceStatus(detail.source.id, newStatus) },
            onPlantClick = { plantId ->
                viewModel.dismissDetail()
                onPlantClick(plantId)
            },
            onSpaceClick = { spaceId ->
                viewModel.dismissDetail()
                onSpaceClick(spaceId)
            },
            onDecisionHistoryClick = {
                viewModel.dismissDetail()
                onOpenDecisionHistory()
            },
            onExperimentsClick = {
                viewModel.dismissDetail()
                onOpenExperiments()
            },
        )
    }

    if (uiState.isEditorOpen) {
        SourceEditorDialog(
            initialSource = uiState.editingSource,
            isSaving = uiState.isSaving,
            errorMessageRes = uiState.errorMessageRes,
            onDismiss = viewModel::dismissEditor,
            onSave = viewModel::saveSource,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun SourcesScreenBody(
    uiState: SourcesUiState,
    onRetry: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onTypeFilterSelected: (SourceType?) -> Unit,
    onStatusFilterSelected: (SourceStatus?) -> Unit,
    onClearFilters: () -> Unit,
    onAddSource: () -> Unit,
    onSelectSource: (Source) -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        uiState.isLoading ->
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        uiState.hasError ->
            ErrorState(
                message = stringResource(R.string.sources_error_load),
                onRetry = onRetry,
                modifier = modifier,
            )
        else ->
            Column(modifier = modifier.fillMaxSize()) {
                SourcesFilterBar(
                    searchQuery = uiState.searchQuery,
                    selectedType = uiState.selectedTypeFilter,
                    selectedStatus = uiState.selectedStatusFilter,
                    onSearchQueryChange = onSearchQueryChange,
                    onTypeSelected = onTypeFilterSelected,
                    onStatusSelected = onStatusFilterSelected,
                )
                when {
                    uiState.allSources.isEmpty() ->
                        EmptyState(
                            title = stringResource(R.string.sources_empty_title),
                            description = stringResource(R.string.sources_empty_desc),
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            actionLabel = stringResource(R.string.sources_add_action),
                            onAction = onAddSource,
                            modifier = Modifier.weight(1f),
                        )
                    uiState.filteredSources.isEmpty() ->
                        EmptyState(
                            title = stringResource(R.string.sources_filtered_empty_title),
                            description = stringResource(R.string.sources_filtered_empty_desc),
                            icon = Icons.Filled.Search,
                            actionLabel = stringResource(R.string.sources_clear_filters_action),
                            onAction = onClearFilters,
                            modifier = Modifier.weight(1f),
                        )
                    else ->
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth().testTag("sources_list"),
                            contentPadding = PaddingValues(Spacing.screenMargin),
                            verticalArrangement = Arrangement.spacedBy(Spacing.s),
                        ) {
                            items(uiState.filteredSources, key = { it.id }) { source ->
                                SourceLibraryCard(
                                    source = source,
                                    citationCount = uiState.usageCounts[source.id],
                                    onClick = { onSelectSource(source) },
                                )
                            }
                        }
                }
            }
    }
}

@Suppress("LongParameterList")
@Composable
private fun SourcesFilterBar(
    searchQuery: String,
    selectedType: SourceType?,
    selectedStatus: SourceStatus?,
    onSearchQueryChange: (String) -> Unit,
    onTypeSelected: (SourceType?) -> Unit,
    onStatusSelected: (SourceStatus?) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screenMargin, vertical = Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text(stringResource(R.string.sources_search_hint)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.sources_clear_filters_action))
                    }
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("sources_search_input"),
        )
        SourceStatusFilterRow(selectedStatus = selectedStatus, onStatusSelected = onStatusSelected)
        SourceTypeFilterRow(selectedType = selectedType, onTypeSelected = onTypeSelected)
    }
}

@Composable
private fun SourceStatusFilterRow(
    selectedStatus: SourceStatus?,
    onStatusSelected: (SourceStatus?) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        FilterChip(
            selected = selectedStatus == null,
            onClick = { onStatusSelected(null) },
            label = { Text(stringResource(R.string.sources_filter_all_status)) },
            modifier = Modifier.testTag("sources_filter_status_all"),
        )
        SourceStatus.entries.forEach { status ->
            FilterChip(
                selected = selectedStatus == status,
                onClick = { onStatusSelected(status) },
                label = { Text(stringResource(sourceStatusLabelRes(status))) },
                modifier = Modifier.testTag("sources_filter_status_${status.id}"),
            )
        }
    }
}

@Composable
private fun SourceTypeFilterRow(
    selectedType: SourceType?,
    onTypeSelected: (SourceType?) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        FilterChip(
            selected = selectedType == null,
            onClick = { onTypeSelected(null) },
            label = { Text(stringResource(R.string.sources_filter_all_types)) },
            modifier = Modifier.testTag("sources_filter_type_all"),
        )
        SourceType.entries.forEach { type ->
            FilterChip(
                selected = selectedType == type,
                onClick = { onTypeSelected(type) },
                label = { Text(stringResource(sourceTypeLabelRes(type))) },
                modifier = Modifier.testTag("sources_filter_type_${type.id}"),
            )
        }
    }
}

@Composable
private fun SourceLibraryCard(
    source: Source,
    citationCount: Int?,
    onClick: () -> Unit,
) {
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .testTag("source_card_${source.id}"),
        colors = PaperCardDefaults.sheetColors(),
        border = PaperCardDefaults.hairlineBorder(),
        elevation = PaperCardDefaults.cardElevation(),
    ) {
        Column(
            modifier = Modifier.padding(Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = sourceDisplayTitle(source),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = Spacing.xs),
                )
                SourceStatusPill(status = source.status)
            }
            val metaParts =
                buildList {
                    source.authorOrOrganisation?.takeIf { it.isNotBlank() }?.let(::add)
                    add(stringResource(sourceTypeLabelRes(source.sourceType)))
                    source.geographicScope?.let { add(stringResource(geographicScopeLabelRes(it))) }
                }
            Text(
                text = metaParts.joinToString(stringResource(R.string.common_dot_separator)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            source.url?.takeIf { it.isNotBlank() }?.let { ref ->
                Text(
                    text = ref,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (citationCount != null && citationCount > 0) {
                StatusPill(text = stringResource(R.string.sources_citation_count_format, citationCount))
            }
        }
    }
}
