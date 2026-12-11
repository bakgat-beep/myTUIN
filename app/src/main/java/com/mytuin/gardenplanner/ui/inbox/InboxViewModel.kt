package com.mytuin.gardenplanner.ui.inbox

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.display.DisplayPreferences
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.InboxItem
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.repository.InboxItemRepository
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
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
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
        private val observeActiveGarden: ObserveActiveGarden,
        private val inboxItemRepository: InboxItemRepository,
        private val growingSpaceRepository: GrowingSpaceRepository,
        private val problemRepository: ProblemRepository,
        private val displayPreferencesRepository: DisplayPreferencesRepository,
        private val refreshInboxItems: RefreshInboxItems,
        private val updateInboxItemStatus: UpdateInboxItemStatus,
        private val muteInboxItem: MuteInboxItem,
        private val clock: Clock,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(InboxUiState())
        val uiState: StateFlow<InboxUiState> = _uiState.asStateFlow()
        private val mutePreferencesMutex = Mutex()

        init {
            observeInbox()
        }

        private data class GardenInboxStreams(
            val garden: Garden?,
            val items: List<InboxItem>,
            val spaces: List<GrowingSpace>,
            val problems: List<Problem>,
        )

        private data class GardenInboxBundle(
            val garden: Garden?,
            val items: List<InboxItem>,
            val spaces: List<GrowingSpace>,
            val problems: List<Problem>,
            val prefs: DisplayPreferences,
        )

        private fun observeInbox() {
            viewModelScope.launch {
                combine(
                    observeActiveGarden().flatMapLatest { garden ->
                        if (garden == null) {
                            flowOf(GardenInboxStreams(null, emptyList(), emptyList(), emptyList()))
                        } else {
                            combine(
                                inboxItemRepository.observeInboxItemsInGarden(garden.id, includeClosed = true),
                                growingSpaceRepository.observeGrowingSpacesInGarden(garden.id),
                                problemRepository.observeProblemsInGarden(garden.id, includeArchived = false),
                            ) { items, spaces, problems ->
                                GardenInboxStreams(garden, items, spaces, problems)
                            }.onStart { triggerSafeRefresh(garden.id) }
                        }
                    },
                    displayPreferencesRepository.preferences,
                ) { streams, prefs ->
                    GardenInboxBundle(
                        garden = streams.garden,
                        items = streams.items,
                        spaces = streams.spaces,
                        problems = streams.problems,
                        prefs = prefs,
                    )
                }.catch { e ->
                    Log.w(TAG, "Failed to observe inbox", e)
                    _uiState.update { it.copy(isLoading = false, errorMessage = "Unable to load inbox") }
                }.collect { bundle ->
                    applyBundle(bundle)
                }
            }
        }

        private suspend fun triggerSafeRefresh(gardenId: String) {
            try {
                refreshInboxItems(gardenId)
            } catch (e: DomainError) {
                Log.w(TAG, "Failed to refresh inbox", e)
            } catch (e: IllegalArgumentException) {
                Log.w(TAG, "Failed to refresh inbox", e)
            } catch (e: IllegalStateException) {
                Log.w(TAG, "Failed to refresh inbox", e)
            }
        }

        private fun applyBundle(bundle: GardenInboxBundle) {
            val garden = bundle.garden
            if (garden == null) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        garden = null,
                        activeItems = emptyList(),
                        mutedItems = emptyList(),
                        historyItems = emptyList(),
                        itemSpaceIds = emptyMap(),
                        spaceNamesById = emptyMap(),
                        mutedCategoryIds = bundle.prefs.mutedInboxCategories,
                        mutedSpaceIds = bundle.prefs.mutedInboxSpaceIds,
                    )
                }
                return
            }
            val now = clock.nowMillis()
            val problemsById = bundle.problems.associateBy { it.id }
            val spaceNamesById = bundle.spaces.associate { it.id to it.name }
            val itemSpaceIds =
                bundle.items
                    .mapNotNull { item ->
                        resolveSpaceId(item, problemsById)?.let { item.id to it }
                    }.toMap()
            val comparator =
                compareByDescending<InboxItem> { priorityWeight(it.priority) }
                    .thenByDescending { it.createdAt }
            val pending = bundle.items.filter { it.status == InboxItemStatus.PENDING }
            val active =
                pending
                    .filter {
                        (it.mutedUntil == null || it.mutedUntil <= now) &&
                            it.itemType.id !in bundle.prefs.mutedInboxCategories &&
                            itemSpaceIds[it.id] !in bundle.prefs.mutedInboxSpaceIds
                    }.sortedWith(comparator)
            val muted = pending.filter { it.mutedUntil != null && it.mutedUntil > now }.sortedWith(comparator)
            val history = bundle.items.filter { it.status != InboxItemStatus.PENDING }.sortedByDescending { it.updatedAt }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    garden = garden,
                    activeItems = active,
                    mutedItems = muted,
                    historyItems = history,
                    itemSpaceIds = itemSpaceIds,
                    spaceNamesById = spaceNamesById,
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
            _uiState.update { it.copy(selectedTab = tab) }
        }

        fun refresh() {
            val gardenId = _uiState.value.garden?.id ?: return
            viewModelScope.launch {
                _uiState.update { it.copy(isRefreshing = true, errorMessage = null) }
                try {
                    refreshInboxItems(gardenId)
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to refresh inbox", e)
                    _uiState.update { it.copy(errorMessage = e.message ?: "Failed to refresh inbox") }
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to refresh inbox", e)
                    _uiState.update { it.copy(errorMessage = e.message ?: "Failed to refresh inbox") }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to refresh inbox", e)
                    _uiState.update { it.copy(errorMessage = "Failed to refresh inbox") }
                } finally {
                    _uiState.update { it.copy(isRefreshing = false) }
                }
            }
        }

        fun complete(itemId: String) {
            launchMutation("complete item") {
                updateInboxItemStatus(itemId, InboxItemStatus.COMPLETED)
            }
        }

        fun dismiss(itemId: String) {
            launchMutation("dismiss item") {
                updateInboxItemStatus(itemId, InboxItemStatus.DISMISSED)
            }
        }

        fun reopen(itemId: String) {
            launchMutation("reopen item") {
                updateInboxItemStatus(itemId, InboxItemStatus.PENDING)
            }
        }

        fun muteDays(
            itemId: String,
            days: Int,
        ) {
            launchMutation("mute item") {
                val until = clock.nowMillis() + days.toLong() * MILLIS_PER_DAY
                muteInboxItem(itemId, until)
            }
        }

        fun muteUntilEpochMillis(
            itemId: String,
            untilMillis: Long,
        ) {
            launchMutation("mute item") {
                muteInboxItem(itemId, untilMillis)
            }
        }

        fun mutePermanently(itemId: String) {
            launchMutation("mute item") {
                muteInboxItem(itemId, clock.nowMillis() + PERMANENT_MUTE_MILLIS)
            }
        }

        fun unmute(itemId: String) {
            launchMutation("unmute item") {
                muteInboxItem(itemId, null)
            }
        }

        fun muteCategory(type: InboxItemType) {
            launchMutation("mute category") {
                mutePreferencesMutex.withLock {
                    val current = displayPreferencesRepository.preferences.first().mutedInboxCategories
                    displayPreferencesRepository.setMutedInboxCategories(current + type.id)
                }
            }
        }

        fun unmuteCategory(categoryId: String) {
            launchMutation("unmute category") {
                mutePreferencesMutex.withLock {
                    val current = displayPreferencesRepository.preferences.first().mutedInboxCategories
                    displayPreferencesRepository.setMutedInboxCategories(current - categoryId)
                }
            }
        }

        fun muteSpace(spaceId: String) {
            launchMutation("mute space") {
                mutePreferencesMutex.withLock {
                    val current = displayPreferencesRepository.preferences.first().mutedInboxSpaceIds
                    displayPreferencesRepository.setMutedInboxSpaceIds(current + spaceId)
                }
            }
        }

        fun unmuteSpace(spaceId: String) {
            launchMutation("unmute space") {
                mutePreferencesMutex.withLock {
                    val current = displayPreferencesRepository.preferences.first().mutedInboxSpaceIds
                    displayPreferencesRepository.setMutedInboxSpaceIds(current - spaceId)
                }
            }
        }

        fun clearError() {
            _uiState.update { it.copy(errorMessage = null) }
        }

        private fun launchMutation(
            action: String,
            block: suspend () -> Unit,
        ) {
            viewModelScope.launch {
                try {
                    block()
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to $action", e)
                    _uiState.update { it.copy(errorMessage = e.message ?: "Failed to $action") }
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to $action", e)
                    _uiState.update { it.copy(errorMessage = e.message ?: "Failed to $action") }
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to $action", e)
                    _uiState.update { it.copy(errorMessage = "Failed to $action") }
                }
            }
        }

        private fun priorityWeight(priority: PlanningPriority): Int =
            when (priority) {
                PlanningPriority.CRITICAL -> WEIGHT_CRITICAL
                PlanningPriority.HIGH -> WEIGHT_HIGH
                PlanningPriority.NORMAL -> WEIGHT_NORMAL
                PlanningPriority.LOW -> WEIGHT_LOW
            }

        private companion object {
            const val TAG = "InboxViewModel"
            const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L
            const val PERMANENT_MUTE_MILLIS = 100L * 365L * MILLIS_PER_DAY
            const val WEIGHT_CRITICAL = 4
            const val WEIGHT_HIGH = 3
            const val WEIGHT_NORMAL = 2
            const val WEIGHT_LOW = 1
        }
    }
