package com.mytuin.gardenplanner.ui.inbox

import androidx.annotation.StringRes
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.InboxItem
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemStatus

enum class InboxTab {
    ACTIVE,
    MUTED,
    HISTORY,
}

enum class InboxUndoKind {
    COMPLETED,
    DISMISSED,
    MUTED,
}

data class InboxUndoAction(
    val itemId: String,
    val previousStatus: InboxItemStatus,
    val previousMutedUntil: Long?,
    val kind: InboxUndoKind,
)

data class InboxUiState(
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val garden: Garden? = null,
    val selectedTab: InboxTab = InboxTab.ACTIVE,
    val activeItems: List<InboxItem> = emptyList(),
    val mutedItems: List<InboxItem> = emptyList(),
    val historyItems: List<InboxItem> = emptyList(),
    val activeFilteredByMutesCount: Int = 0,
    val itemSpaceIds: Map<String, String> = emptyMap(),
    val spaceNamesById: Map<String, String> = emptyMap(),
    val plansById: Map<String, Plan> = emptyMap(),
    val problemsById: Map<String, Problem> = emptyMap(),
    val experimentsById: Map<String, Experiment> = emptyMap(),
    val plantNamesById: Map<String, String> = emptyMap(),
    val unplacedPlantCount: Int = 0,
    val mutedCategoryIds: Set<String> = emptySet(),
    val mutedSpaceIds: Set<String> = emptySet(),
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    @StringRes val errorMessageRes: Int? = null,
    val pendingUndo: InboxUndoAction? = null,
)
