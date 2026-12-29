package com.mytuin.gardenplanner.ui.inbox

import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.DisplayPreferences
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.InboxItem
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.ExperimentRepository
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.repository.InboxItemRepository
import com.mytuin.gardenplanner.domain.repository.PlanRepository
import com.mytuin.gardenplanner.domain.repository.PlantInstanceRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.repository.ProblemRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.inbox.MuteInboxItem
import com.mytuin.gardenplanner.domain.usecases.inbox.RefreshInboxItems
import com.mytuin.gardenplanner.domain.usecases.inbox.UpdateInboxItemStatus
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemRelatedEntityType
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemStatus
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.ui.components.safeUserErrorMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("LongParameterList", "TooManyFunctions")
@HiltViewModel
class InboxViewModel
    @Inject
    constructor(
        private val savedStateHandle: SavedStateHandle,
        private val observeActiveGarden: ObserveActiveGarden,
        private val inboxItemRepository: InboxItemRepository,
        private val growingSpaceRepository: GrowingSpaceRepository,
        private val problemRepository: ProblemRepository,
        private val planRepository: PlanRepository,
        private val experimentRepository: ExperimentRepository,
        private val plantInstanceRepository: PlantInstanceRepository,
        private val plantRepository: PlantRepository,
        private val displayPreferencesRepository: DisplayPreferencesRepository,
        private val refreshInboxItems: RefreshInboxItems,
        private val updateInboxItemStatus: UpdateInboxItemStatus,
        private val muteInboxItem: MuteInboxItem,
        private val clock: Clock,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(InboxUiState(selectedTab = restoreTab(savedStateHandle)))
        val uiState: StateFlow<InboxUiState> = _uiState.asStateFlow()
        private val mutePreferencesMutex = Mutex()
        private val refreshMutex = Mutex()
        private val activeItemMutations = mutableSetOf<String>()
        private var observeJob: Job? = null
        private var lastAutoRefreshedGardenId: String? = null
        internal var computeDispatcher: CoroutineDispatcher = Dispatchers.Default

        init {
            observeInbox()
        }

        fun nowMillis(): Long = clock.nowMillis()

        private data class CoreGardenData(
            val items: List<InboxItem>,
            val spaces: List<GrowingSpace>,
            val problems: List<Problem>,
        )

        private data class ExtraGardenData(
            val plans: List<Plan>,
            val experiments: List<Experiment>,
            val instances: List<PlantInstance>,
        )

        private data class GardenInboxStreams(
            val garden: Garden?,
            val core: CoreGardenData,
            val extra: ExtraGardenData,
        )

        private data class GardenInboxBundle(
            val streams: GardenInboxStreams,
            val plants: List<Plant>,
            val prefs: DisplayPreferences,
        )

        private fun observeInbox() {
            observeJob?.cancel()
            observeJob =
                viewModelScope.launch {
                    combine(
                        observeActiveGarden().flatMapLatest { garden ->
                            if (garden == null) {
                                lastAutoRefreshedGardenId = null
                                flowOf(emptyGardenStreams())
                            } else {
                                if (lastAutoRefreshedGardenId != garden.id) {
                                    lastAutoRefreshedGardenId = garden.id
                                    launchAutoRefresh(garden.id)
                                }
                                combine(
                                    combine(
                                        inboxItemRepository.observeInboxItemsInGarden(garden.id, includeClosed = true),
                                        growingSpaceRepository.observeGrowingSpacesInGarden(garden.id),
                                        problemRepository.observeProblemsInGarden(garden.id, includeArchived = false),
                                        ::CoreGardenData,
                                    ),
                                    combine(
                                        planRepository.observePlansInGarden(garden.id),
                                        experimentRepository.observeExperimentsInGarden(garden.id),
                                        plantInstanceRepository.observePlantInstancesInGarden(garden.id, includeArchived = false),
                                        ::ExtraGardenData,
                                    ),
                                ) { core, extra ->
                                    GardenInboxStreams(garden = garden, core = core, extra = extra)
                                }
                            }
                        },
                        plantRepository.observePlants(),
                        displayPreferencesRepository.preferences,
                        ::GardenInboxBundle,
                    ).flowOn(computeDispatcher).catch { e ->
                        if (e is CancellationException) throw e
                        Log.w(TAG, "Failed to observe inbox", e)
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                loadFailed = true,
                                errorMessage = null,
                                errorMessageRes = R.string.inbox_error_load,
                            )
                        }
                    }.collect { bundle ->
                        applyBundle(bundle)
                    }
                }
        }

        fun retryLoad() {
            lastAutoRefreshedGardenId = null
            _uiState.update {
                it.copy(
                    isLoading = true,
                    loadFailed = false,
                    errorMessage = null,
                    errorMessageRes = null,
                )
            }
            observeInbox()
        }

        private fun launchAutoRefresh(gardenId: String) {
            viewModelScope.launch {
                runRefresh(gardenId, clearError = false)
            }
        }

        private suspend fun runRefresh(
            gardenId: String,
            clearError: Boolean,
        ) {
            refreshMutex.withLock {
                _uiState.update { state ->
                    state.copy(
                        isRefreshing = true,
                        errorMessage = if (clearError) null else state.errorMessage,
                        errorMessageRes = if (clearError) null else state.errorMessageRes,
                    )
                }
                try {
                    refreshInboxItems(gardenId)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: DomainError) {
                    setRefreshError(e)
                } catch (e: IllegalArgumentException) {
                    setRefreshError(e)
                } catch (e: IllegalStateException) {
                    setRefreshError(e)
                } finally {
                    _uiState.update { it.copy(isRefreshing = false) }
                }
            }
        }

        private fun setRefreshError(error: Throwable) {
            Log.w(TAG, "Failed to refresh inbox", error)
            val safe = safeUserErrorMessage(error)
            _uiState.update {
                it.copy(
                    errorMessage = safe,
                    errorMessageRes = if (safe == null) R.string.inbox_error_refresh else null,
                )
            }
        }

        private fun applyBundle(bundle: GardenInboxBundle) {
            val garden = bundle.streams.garden
            if (garden == null) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        loadFailed = false,
                        garden = null,
                        activeItems = emptyList(),
                        mutedItems = emptyList(),
                        historyItems = emptyList(),
                        activeFilteredByMutesCount = 0,
                        itemSpaceIds = emptyMap(),
                        spaceNamesById = emptyMap(),
                        plansById = emptyMap(),
                        problemsById = emptyMap(),
                        experimentsById = emptyMap(),
                        plantNamesById = emptyMap(),
                        unplacedPlantCount = 0,
                        mutedCategoryIds = bundle.prefs.mutedInboxCategories,
                        mutedSpaceIds = bundle.prefs.mutedInboxSpaceIds,
                    )
                }
                return
            }
            val now = clock.nowMillis()
            val items = bundle.streams.core.items
            val problemsById = bundle.streams.core.problems.associateBy { it.id }
            val spaceNamesById = bundle.streams.core.spaces.associate { it.id to it.name }
            val plansById = bundle.streams.extra.plans.associateBy { it.id }
            val experimentsById = bundle.streams.extra.experiments.associateBy { it.id }
            val plantNamesById = bundle.plants.associate { it.id to it.canonicalName }
            val unplacedPlantCount =
                bundle.streams.extra.instances.count { it.status == RecordStatus.ACTIVE && it.growingSpaceId == null }
            val itemSpaceIds =
                items
                    .mapNotNull { item ->
                        resolveSpaceId(item, problemsById)?.let { item.id to it }
                    }.toMap()
            val comparator =
                compareByDescending<InboxItem> { priorityWeight(it.priority) }
                    .thenByDescending { it.createdAt }
            val pending = items.filter { it.status == InboxItemStatus.PENDING }
            val unmutedPending = pending.filter { it.mutedUntil == null || it.mutedUntil <= now }
            val active =
                unmutedPending
                    .filter {
                        it.itemType.id !in bundle.prefs.mutedInboxCategories &&
                            itemSpaceIds[it.id] !in bundle.prefs.mutedInboxSpaceIds
                    }.sortedWith(comparator)
            val filteredByMutesCount = unmutedPending.size - active.size
            val muted = pending.filter { it.mutedUntil != null && it.mutedUntil > now }.sortedWith(comparator)
            val history = items.filter { it.status != InboxItemStatus.PENDING }.sortedByDescending { it.updatedAt }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    loadFailed = false,
                    garden = garden,
                    activeItems = active,
                    mutedItems = muted,
                    historyItems = history,
                    activeFilteredByMutesCount = filteredByMutesCount,
                    itemSpaceIds = itemSpaceIds,
                    spaceNamesById = spaceNamesById,
                    plansById = plansById,
                    problemsById = problemsById,
                    experimentsById = experimentsById,
                    plantNamesById = plantNamesById,
                    unplacedPlantCount = unplacedPlantCount,
                    mutedCategoryIds = bundle.prefs.mutedInboxCategories,
                    mutedSpaceIds = bundle.prefs.mutedInboxSpaceIds,
                )
            }
        }

        private fun resolveSpaceId(
            item: InboxItem,
            problemsById: Map<String, Problem>,
        ): String? =
            RefreshInboxItems.extractSpaceId(item)
                ?: if (item.relatedEntityType == InboxItemRelatedEntityType.PROBLEM) {
                    problemsById[item.relatedEntityId]?.growingSpaceId
                } else {
                    null
                }

        fun selectTab(tab: InboxTab) {
            savedStateHandle[KEY_SELECTED_TAB] = tab.name
            _uiState.update { it.copy(selectedTab = tab) }
        }

        fun refresh() {
            val gardenId = _uiState.value.garden?.id ?: return
            viewModelScope.launch {
                runRefresh(gardenId, clearError = true)
            }
        }

        fun complete(itemId: String) {
            launchItemMutation("item_$itemId", R.string.inbox_error_complete) {
                val previous = inboxItemRepository.getInboxItem(itemId)
                updateInboxItemStatus(itemId, InboxItemStatus.COMPLETED)
                if (previous != null) {
                    _uiState.update {
                        it.copy(
                            pendingUndo =
                                InboxUndoAction(
                                    itemId = itemId,
                                    previousStatus = previous.status,
                                    previousMutedUntil = previous.mutedUntil,
                                    kind = InboxUndoKind.COMPLETED,
                                ),
                        )
                    }
                }
            }
        }

        fun dismiss(itemId: String) {
            launchItemMutation("item_$itemId", R.string.inbox_error_dismiss) {
                val previous = inboxItemRepository.getInboxItem(itemId)
                updateInboxItemStatus(itemId, InboxItemStatus.DISMISSED)
                if (previous != null) {
                    _uiState.update {
                        it.copy(
                            pendingUndo =
                                InboxUndoAction(
                                    itemId = itemId,
                                    previousStatus = previous.status,
                                    previousMutedUntil = previous.mutedUntil,
                                    kind = InboxUndoKind.DISMISSED,
                                ),
                        )
                    }
                }
            }
        }

        fun reopen(itemId: String) {
            launchItemMutation("item_$itemId", R.string.inbox_error_reopen) {
                updateInboxItemStatus(itemId, InboxItemStatus.PENDING)
                _uiState.update { state ->
                    if (state.pendingUndo?.itemId == itemId) state.copy(pendingUndo = null) else state
                }
            }
        }

        fun muteDays(
            itemId: String,
            days: Int,
        ) {
            muteWithTimestamp(itemId) { clock.nowMillis() + days.toLong() * MILLIS_PER_DAY }
        }

        fun muteUntilEpochMillis(
            itemId: String,
            untilMillis: Long,
        ) {
            muteWithTimestamp(itemId) { untilMillis }
        }

        fun mutePermanently(itemId: String) {
            muteWithTimestamp(itemId) { clock.nowMillis() + PERMANENT_MUTE_MILLIS }
        }

        private fun muteWithTimestamp(
            itemId: String,
            untilProvider: () -> Long,
        ) {
            launchItemMutation("item_$itemId", R.string.inbox_error_mute) {
                val previous = inboxItemRepository.getInboxItem(itemId)
                muteInboxItem(itemId, untilProvider())
                if (previous != null) {
                    _uiState.update {
                        it.copy(
                            pendingUndo =
                                InboxUndoAction(
                                    itemId = itemId,
                                    previousStatus = previous.status,
                                    previousMutedUntil = previous.mutedUntil,
                                    kind = InboxUndoKind.MUTED,
                                ),
                        )
                    }
                }
            }
        }

        fun unmute(itemId: String) {
            launchItemMutation("item_$itemId", R.string.inbox_error_unmute) {
                muteInboxItem(itemId, null)
                _uiState.update { state ->
                    if (state.pendingUndo?.itemId == itemId) state.copy(pendingUndo = null) else state
                }
            }
        }

        fun undoLastAction() {
            val undo = _uiState.value.pendingUndo ?: return
            _uiState.update { it.copy(pendingUndo = null) }
            launchItemMutation("undo_${undo.itemId}", R.string.inbox_error_undo) {
                when (undo.kind) {
                    InboxUndoKind.COMPLETED, InboxUndoKind.DISMISSED ->
                        updateInboxItemStatus(undo.itemId, undo.previousStatus)
                    InboxUndoKind.MUTED ->
                        muteInboxItem(undo.itemId, undo.previousMutedUntil)
                }
            }
        }

        fun clearUndo() {
            _uiState.update { it.copy(pendingUndo = null) }
        }

        fun muteCategory(type: InboxItemType) {
            launchPreferenceMutation("mute_cat_${type.id}", R.string.inbox_error_mute) {
                mutePreferencesMutex.withLock {
                    val current = displayPreferencesRepository.preferences.first().mutedInboxCategories
                    displayPreferencesRepository.setMutedInboxCategories(current + type.id)
                }
            }
        }

        fun unmuteCategory(categoryId: String) {
            launchPreferenceMutation("unmute_cat_$categoryId", R.string.inbox_error_unmute) {
                mutePreferencesMutex.withLock {
                    val current = displayPreferencesRepository.preferences.first().mutedInboxCategories
                    displayPreferencesRepository.setMutedInboxCategories(current - categoryId)
                }
            }
        }

        fun muteSpace(spaceId: String) {
            launchPreferenceMutation("mute_space_$spaceId", R.string.inbox_error_mute) {
                mutePreferencesMutex.withLock {
                    val current = displayPreferencesRepository.preferences.first().mutedInboxSpaceIds
                    displayPreferencesRepository.setMutedInboxSpaceIds(current + spaceId)
                }
            }
        }

        fun unmuteSpace(spaceId: String) {
            launchPreferenceMutation("unmute_space_$spaceId", R.string.inbox_error_unmute) {
                mutePreferencesMutex.withLock {
                    val current = displayPreferencesRepository.preferences.first().mutedInboxSpaceIds
                    displayPreferencesRepository.setMutedInboxSpaceIds(current - spaceId)
                }
            }
        }

        fun clearError() {
            _uiState.update { it.copy(errorMessage = null, errorMessageRes = null) }
        }

        private fun launchItemMutation(
            key: String,
            @StringRes fallbackErrorRes: Int,
            block: suspend () -> Unit,
        ) {
            if (!activeItemMutations.add(key)) return
            viewModelScope.launch {
                try {
                    block()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: DomainError) {
                    handleMutationError(key, e, fallbackErrorRes)
                } catch (e: IllegalArgumentException) {
                    handleMutationError(key, e, fallbackErrorRes)
                } catch (e: IllegalStateException) {
                    handleMutationError(key, e, fallbackErrorRes)
                } finally {
                    activeItemMutations.remove(key)
                }
            }
        }

        private fun launchPreferenceMutation(
            key: String,
            @StringRes fallbackErrorRes: Int,
            block: suspend () -> Unit,
        ) = launchItemMutation(key, fallbackErrorRes, block)

        private fun handleMutationError(
            action: String,
            error: Throwable,
            @StringRes fallbackErrorRes: Int,
        ) {
            Log.w(TAG, "Failed mutation $action", error)
            val safe = safeUserErrorMessage(error)
            _uiState.update {
                it.copy(
                    errorMessage = safe,
                    errorMessageRes = if (safe == null) fallbackErrorRes else null,
                )
            }
        }

        private fun priorityWeight(priority: PlanningPriority): Int =
            when (priority) {
                PlanningPriority.CRITICAL -> WEIGHT_CRITICAL
                PlanningPriority.HIGH -> WEIGHT_HIGH
                PlanningPriority.NORMAL -> WEIGHT_NORMAL
                PlanningPriority.LOW -> WEIGHT_LOW
            }

        private fun emptyGardenStreams(): GardenInboxStreams =
            GardenInboxStreams(
                garden = null,
                core = CoreGardenData(emptyList(), emptyList(), emptyList()),
                extra = ExtraGardenData(emptyList(), emptyList(), emptyList()),
            )

        companion object {
            private const val TAG = "InboxViewModel"
            private const val KEY_SELECTED_TAB = "inbox_selected_tab"
            internal const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L
            internal const val PERMANENT_MUTE_MILLIS = 100L * 365L * MILLIS_PER_DAY
            internal const val PERMANENT_MUTE_THRESHOLD_MILLIS = 50L * 365L * MILLIS_PER_DAY
            private const val WEIGHT_CRITICAL = 4
            private const val WEIGHT_HIGH = 3
            private const val WEIGHT_NORMAL = 2
            private const val WEIGHT_LOW = 1

            private fun restoreTab(savedStateHandle: SavedStateHandle): InboxTab {
                val raw = savedStateHandle.get<String>(KEY_SELECTED_TAB) ?: return InboxTab.ACTIVE
                return InboxTab.entries.firstOrNull { it.name == raw } ?: InboxTab.ACTIVE
            }
        }
    }
