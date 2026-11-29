package com.mytuin.gardenplanner.ui.inbox

import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.InboxItem

enum class InboxTab {
    ACTIVE,
    MUTED,
    HISTORY,
}

data class InboxUiState(
    val isLoading: Boolean = true,
    val garden: Garden? = null,
    val selectedTab: InboxTab = InboxTab.ACTIVE,
    val activeItems: List<InboxItem> = emptyList(),
    val mutedItems: List<InboxItem> = emptyList(),
    val historyItems: List<InboxItem> = emptyList(),
    val itemSpaceIds: Map<String, String> = emptyMap(),
    val spaceNamesById: Map<String, String> = emptyMap(),
    val mutedCategoryIds: Set<String> = emptySet(),
    val mutedSpaceIds: Set<String> = emptySet(),
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
)
