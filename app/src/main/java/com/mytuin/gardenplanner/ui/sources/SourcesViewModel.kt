package com.mytuin.gardenplanner.ui.sources

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.error.runSuspendCatching
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.NewSource
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.model.garden.SourceUsageSummary
import com.mytuin.gardenplanner.domain.repository.SourceRepository
import com.mytuin.gardenplanner.domain.usecases.source.CreateSource
import com.mytuin.gardenplanner.domain.usecases.source.ObserveSourceUsages
import com.mytuin.gardenplanner.domain.usecases.source.UpdateSource
import com.mytuin.gardenplanner.domain.usecases.source.UpdateSourceInput
import com.mytuin.gardenplanner.domain.usecases.source.UpdateSourceStatus
import com.mytuin.gardenplanner.domain.vocabulary.GeographicScope
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceType
import com.mytuin.gardenplanner.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class SourcesViewModel
    @Inject
    constructor(
        private val savedStateHandle: SavedStateHandle,
        private val sourceRepository: SourceRepository,
        private val createSource: CreateSource,
        private val updateSource: UpdateSource,
        private val updateSourceStatus: UpdateSourceStatus,
        private val observeSourceUsages: ObserveSourceUsages,
    ) : ViewModel() {
        private val initialSourceId: String? =
            savedStateHandle.get<String>(Routes.SOURCES_ARG_SOURCE_ID)?.takeIf { it.isNotBlank() }

        private val _uiState =
            MutableStateFlow(
                SourcesUiState(
                    searchQuery = savedStateHandle.get<String>(KEY_SEARCH_QUERY).orEmpty(),
                    selectedTypeFilter =
                        savedStateHandle
                            .get<String>(KEY_TYPE_FILTER)
                            ?.let { name -> SourceType.entries.firstOrNull { it.name == name } },
                    selectedStatusFilter =
                        savedStateHandle
                            .get<String>(KEY_STATUS_FILTER)
                            ?.let { name -> SourceStatus.entries.firstOrNull { it.name == name } },
                ),
            )
        val uiState: StateFlow<SourcesUiState> = _uiState.asStateFlow()

        private var observeJob: Job? = null
        private var usageCountsJob: Job? = null
        private var detailUsagesJob: Job? = null
        private var pendingInitialFocusId: String? = initialSourceId
        private val inFlightStatusSourceIds = mutableSetOf<String>()

        init {
            startObserving()
        }

        fun retry() {
            startObserving()
        }

        private fun startObserving() {
            observeJob?.cancel()
            observeJob =
                viewModelScope.launch {
                    sourceRepository
                        .observeAllSources()
                        .catch { err ->
                            if (err is CancellationException) throw err
                            Log.w(TAG, "Failed to observe sources", err)
                            _uiState.update { it.copy(isLoading = false, hasError = true) }
                        }.collect { sources ->
                            val focusId = pendingInitialFocusId
                            val focusedSource = focusId?.let { target -> sources.firstOrNull { it.id == target } }
                            _uiState.update { current ->
                                val refreshedDetail =
                                    current.detail?.let { detail ->
                                        val latestSource = sources.firstOrNull { it.id == detail.source.id }
                                        latestSource?.let { detail.copy(source = it) }
                                    }
                                current.copy(
                                    isLoading = false,
                                    hasError = false,
                                    allSources = sources,
                                    filteredSources =
                                        applyFilters(
                                            sources,
                                            current.searchQuery,
                                            current.selectedTypeFilter,
                                            current.selectedStatusFilter,
                                        ),
                                    detail = refreshedDetail,
                                )
                            }
                            if (focusedSource != null) {
                                pendingInitialFocusId = null
                                openDetail(focusedSource)
                            }
                            refreshUsageCounts(sources)
                        }
                }
        }

        private fun refreshUsageCounts(sources: List<Source>) {
            usageCountsJob?.cancel()
            usageCountsJob =
                viewModelScope.launch {
                    val counts =
                        coroutineScope {
                            sources
                                .map { source ->
                                    async {
                                        val count =
                                            runSuspendCatching { observeSourceUsages(source.id).totalCount }
                                                .onFailure { err ->
                                                    if (err is CancellationException) throw err
                                                    Log.w(TAG, "Failed to load usage count for source ${source.id}", err)
                                                }.getOrNull()
                                        if (count != null) source.id to count else null
                                    }
                                }.awaitAll()
                                .filterNotNull()
                                .toMap()
                        }
                    _uiState.update { it.copy(usageCounts = counts) }
                }
        }

        fun onSearchQueryChanged(query: String) {
            savedStateHandle[KEY_SEARCH_QUERY] = query
            _uiState.update { current ->
                current.copy(
                    searchQuery = query,
                    filteredSources = applyFilters(current.allSources, query, current.selectedTypeFilter, current.selectedStatusFilter),
                )
            }
        }

        fun onTypeFilterSelected(type: SourceType?) {
            _uiState.update { current ->
                val nextType = if (current.selectedTypeFilter == type) null else type
                savedStateHandle[KEY_TYPE_FILTER] = nextType?.name
                current.copy(
                    selectedTypeFilter = nextType,
                    filteredSources = applyFilters(current.allSources, current.searchQuery, nextType, current.selectedStatusFilter),
                )
            }
        }

        fun onStatusFilterSelected(status: SourceStatus?) {
            _uiState.update { current ->
                val nextStatus = if (current.selectedStatusFilter == status) null else status
                savedStateHandle[KEY_STATUS_FILTER] = nextStatus?.name
                current.copy(
                    selectedStatusFilter = nextStatus,
                    filteredSources = applyFilters(current.allSources, current.searchQuery, current.selectedTypeFilter, nextStatus),
                )
            }
        }

        fun clearFilters() {
            savedStateHandle[KEY_SEARCH_QUERY] = ""
            savedStateHandle[KEY_TYPE_FILTER] = null
            savedStateHandle[KEY_STATUS_FILTER] = null
            _uiState.update { current ->
                current.copy(
                    searchQuery = "",
                    selectedTypeFilter = null,
                    selectedStatusFilter = null,
                    filteredSources = applyFilters(current.allSources, "", null, null),
                )
            }
        }

        fun openDetail(source: Source) {
            detailUsagesJob?.cancel()
            _uiState.update {
                it.copy(
                    detail =
                        SourceDetailUi(
                            source = source,
                            usages = SourceUsageSummary(sourceId = source.id),
                            isLoadingUsages = true,
                            usagesError = false,
                            statusErrorRes = null,
                        ),
                )
            }
            detailUsagesJob =
                viewModelScope.launch {
                    val result = runSuspendCatching { observeSourceUsages(source.id) }
                    result
                        .onSuccess { usages ->
                            _uiState.update { current ->
                                val currentDetail = current.detail
                                if (currentDetail != null && currentDetail.source.id == source.id) {
                                    current.copy(
                                        detail =
                                            currentDetail.copy(
                                                usages = usages,
                                                isLoadingUsages = false,
                                                usagesError = false,
                                            ),
                                        usageCounts = current.usageCounts + (source.id to usages.totalCount),
                                    )
                                } else {
                                    current
                                }
                            }
                        }.onFailure { err ->
                            Log.w(TAG, "Failed to load usages for source ${source.id}", err)
                            _uiState.update { current ->
                                val currentDetail = current.detail
                                if (currentDetail != null && currentDetail.source.id == source.id) {
                                    current.copy(
                                        detail = currentDetail.copy(isLoadingUsages = false, usagesError = true),
                                    )
                                } else {
                                    current
                                }
                            }
                        }
                }
        }

        fun dismissDetail() {
            detailUsagesJob?.cancel()
            _uiState.update { it.copy(detail = null) }
        }

        fun openCreateEditor() {
            _uiState.update {
                it.copy(isEditorOpen = true, editingSource = null, errorMessageRes = null)
            }
        }

        fun openEditEditor(source: Source) {
            _uiState.update {
                it.copy(isEditorOpen = true, editingSource = source, errorMessageRes = null)
            }
        }

        fun dismissEditor() {
            _uiState.update { it.copy(isEditorOpen = false, editingSource = null, errorMessageRes = null) }
        }

        @Suppress("LongParameterList")
        fun saveSource(
            existingId: String?,
            title: String,
            authorOrOrganisation: String,
            sourceType: SourceType,
            status: SourceStatus,
            publicationDate: KnownDate?,
            accessDate: KnownDate?,
            url: String,
            geographicScope: GeographicScope?,
            hemisphere: Hemisphere?,
            context: String,
            notes: String,
        ) {
            if (_uiState.value.isSaving) return
            val cleanTitle = title.trim().takeIf { it.isNotEmpty() }
            val cleanAuthor = authorOrOrganisation.trim().takeIf { it.isNotEmpty() }
            if (cleanTitle == null && cleanAuthor == null) {
                _uiState.update { it.copy(errorMessageRes = R.string.source_editor_error_title_or_author) }
                return
            }
            val cleanUrl = url.trim().takeIf { it.isNotEmpty() }
            if (cleanUrl != null && !isValidSourceUrl(cleanUrl)) {
                _uiState.update { it.copy(errorMessageRes = R.string.source_editor_error_invalid_url) }
                return
            }
            viewModelScope.launch {
                _uiState.update { it.copy(isSaving = true, errorMessageRes = null) }
                val result =
                    runSuspendCatching {
                        if (existingId == null) {
                            createSource(
                                NewSource(
                                    sourceType = sourceType,
                                    status = status,
                                    title = cleanTitle,
                                    authorOrOrganisation = cleanAuthor,
                                    publicationDate = publicationDate,
                                    accessDate = accessDate,
                                    url = url.trim().takeIf { it.isNotEmpty() },
                                    geographicScope = geographicScope,
                                    hemisphere = hemisphere,
                                    context = context.trim().takeIf { it.isNotEmpty() },
                                    notes = notes.trim().takeIf { it.isNotEmpty() },
                                ),
                            )
                        } else {
                            updateSource(
                                UpdateSourceInput(
                                    id = existingId,
                                    sourceType = sourceType,
                                    status = status,
                                    title = cleanTitle,
                                    authorOrOrganisation = cleanAuthor,
                                    publicationDate = publicationDate,
                                    accessDate = accessDate,
                                    url = url.trim().takeIf { it.isNotEmpty() },
                                    geographicScope = geographicScope,
                                    hemisphere = hemisphere,
                                    context = context.trim().takeIf { it.isNotEmpty() },
                                    notes = notes.trim().takeIf { it.isNotEmpty() },
                                ),
                            )
                        }
                    }
                result
                    .onSuccess {
                        _uiState.update {
                            it.copy(isSaving = false, isEditorOpen = false, editingSource = null)
                        }
                    }.onFailure { err ->
                        Log.w(TAG, "Failed to save source", err)
                        _uiState.update {
                            it.copy(isSaving = false, errorMessageRes = R.string.source_editor_error_save_failed)
                        }
                    }
            }
        }

        fun changeSourceStatus(
            sourceId: String,
            newStatus: SourceStatus,
        ) {
            if (!inFlightStatusSourceIds.add(sourceId)) return
            viewModelScope.launch {
                try {
                    runSuspendCatching {
                        updateSourceStatus(sourceId = sourceId, status = newStatus)
                    }.onSuccess {
                        _uiState.update { current ->
                            val updatedDetail =
                                current.detail?.takeIf { it.source.id == sourceId }?.let { detail ->
                                    detail.copy(source = detail.source.copy(status = newStatus), statusErrorRes = null)
                                }
                            current.copy(detail = updatedDetail)
                        }
                    }.onFailure { err ->
                        Log.w(TAG, "Failed to update status for source $sourceId", err)
                        _uiState.update { current ->
                            val updatedDetail =
                                current.detail?.takeIf { it.source.id == sourceId }?.let { detail ->
                                    detail.copy(statusErrorRes = R.string.source_detail_error_status_update)
                                }
                            current.copy(detail = updatedDetail)
                        }
                    }
                } finally {
                    inFlightStatusSourceIds.remove(sourceId)
                }
            }
        }

        private fun applyFilters(
            sources: List<Source>,
            query: String,
            typeFilter: SourceType?,
            statusFilter: SourceStatus?,
        ): List<Source> {
            val trimmed = query.trim().lowercase()
            return sources.filter { source ->
                val matchesType = typeFilter == null || source.sourceType == typeFilter
                val matchesStatus = statusFilter == null || source.status == statusFilter
                val matchesQuery =
                    trimmed.isEmpty() ||
                        source.title
                            .orEmpty()
                            .lowercase()
                            .contains(trimmed) ||
                        source.authorOrOrganisation
                            .orEmpty()
                            .lowercase()
                            .contains(trimmed) ||
                        source.notes
                            .orEmpty()
                            .lowercase()
                            .contains(trimmed) ||
                        source.url
                            .orEmpty()
                            .lowercase()
                            .contains(trimmed) ||
                        source.context
                            .orEmpty()
                            .lowercase()
                            .contains(trimmed)
                matchesType && matchesStatus && matchesQuery
            }
        }

        private companion object {
            const val TAG = "SourcesViewModel"
            const val KEY_SEARCH_QUERY = "sources_search_query"
            const val KEY_TYPE_FILTER = "sources_type_filter"
            const val KEY_STATUS_FILTER = "sources_status_filter"
        }
    }
