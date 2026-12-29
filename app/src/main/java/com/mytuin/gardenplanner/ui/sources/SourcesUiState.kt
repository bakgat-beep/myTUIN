package com.mytuin.gardenplanner.ui.sources

import androidx.annotation.StringRes
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.model.garden.SourceUsageSummary
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceType

data class SourceDetailUi(
    val source: Source,
    val usages: SourceUsageSummary,
    val isLoadingUsages: Boolean = false,
    val usagesError: Boolean = false,
    @StringRes val statusErrorRes: Int? = null,
)

data class SourcesUiState(
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val searchQuery: String = "",
    val selectedTypeFilter: SourceType? = null,
    val selectedStatusFilter: SourceStatus? = null,
    val allSources: List<Source> = emptyList(),
    val filteredSources: List<Source> = emptyList(),
    val usageCounts: Map<String, Int> = emptyMap(),
    val detail: SourceDetailUi? = null,
    val isEditorOpen: Boolean = false,
    val editingSource: Source? = null,
    val isSaving: Boolean = false,
    @StringRes val errorMessageRes: Int? = null,
)
