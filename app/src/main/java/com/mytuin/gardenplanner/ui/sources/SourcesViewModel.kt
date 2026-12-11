package com.mytuin.gardenplanner.ui.sources

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.R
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
        savedStateHandle: SavedStateHandle,
        private val sourceRepository: SourceRepository,
        private val createSource: CreateSource,
        private val updateSource: UpdateSource,
        private val updateSourceStatus: UpdateSourceStatus,
        private val observeSourceUsages: ObserveSourceUsages,
    ) : ViewModel() {
        private val initialSourceId: String? =
            savedStateHandle.get<String>(Routes.SOURCES_ARG_SOURCE_ID)?.takeIf { it.isNotBlank() }

        private val _uiState = MutableStateFlow(SourcesUiState())
        val uiState: StateFlow<SourcesUiState> = _uiState.asStateFlow()

        private var observeJob: Job? = null
        private var pendingInitialFocusId: String? = initialSourceId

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
            viewModelScope.launch {
                val counts = mutableMapOf<String, Int>()
                for (source in sources) {
                    runCatching { observeSourceUsages(source.id).totalCount }
                        .onSuccess { count -> counts[source.id] = count }
                }
                _uiState.update { it.copy(usageCounts = counts) }
            }
        }

        fun onSearchQueryChanged(query: String) {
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
                current.copy(
                    selectedTypeFilter = nextType,
                    filteredSources = applyFilters(current.allSources, current.searchQuery, nextType, current.selectedStatusFilter),
                )
            }
        }

        fun onStatusFilterSelected(status: SourceStatus?) {
            _uiState.update { current ->
                val nextStatus = if (current.selectedStatusFilter == status) null else status
                current.copy(
                    selectedStatusFilter = nextStatus,
                    filteredSources = applyFilters(current.allSources, current.searchQuery, current.selectedTypeFilter, nextStatus),
                )
            }
        }

        fun clearFilters() {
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
            _uiState.update {
                it.copy(
                    detail =
                        SourceDetailUi(
                            source = source,
                            usages = SourceUsageSummary(sourceId = source.id),
                            isLoadingUsages = true,
                        ),
                )
            }
            viewModelScope.launch {
                val usages =
                    runCatching { observeSourceUsages(source.id) }
                        .getOrElse { SourceUsageSummary(sourceId = source.id) }
                _uiState.update { current ->
                    val currentDetail = current.detail
                    if (currentDetail != null && currentDetail.source.id == source.id) {
                        current.copy(
                            detail = currentDetail.copy(usages = usages, isLoadingUsages = false),
                            usageCounts = current.usageCounts + (source.id to usages.totalCount),
                        )
                    } else {
                        current
                    }
                }
            }
        }

        fun dismissDetail() {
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
            val cleanTitle = title.trim().takeIf { it.isNotEmpty() }
            val cleanAuthor = authorOrOrganisation.trim().takeIf { it.isNotEmpty() }
            if (cleanTitle == null && cleanAuthor == null) {
                _uiState.update { it.copy(errorMessageRes = R.string.source_editor_error_title_or_author) }
                return
            }
            viewModelScope.launch {
                _uiState.update { it.copy(isSaving = true, errorMessageRes = null) }
                val result =
                    runCatching {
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
                        if (err is CancellationException) throw err
                        _uiState.update {
                            it.copy(isSaving = false, errorMessageRes = R.string.source_editor_error_title_or_author)
                        }
                    }
            }
        }

        fun changeSourceStatus(
            sourceId: String,
            newStatus: SourceStatus,
        ) {
            viewModelScope.launch {
                runCatching {
                    updateSourceStatus(sourceId = sourceId, status = newStatus)
                }.onSuccess {
                    _uiState.update { current ->
                        val updatedDetail =
                            current.detail?.takeIf { it.source.id == sourceId }?.let { detail ->
                                detail.copy(source = detail.source.copy(status = newStatus))
                            }
                        current.copy(detail = updatedDetail)
                    }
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
    }
