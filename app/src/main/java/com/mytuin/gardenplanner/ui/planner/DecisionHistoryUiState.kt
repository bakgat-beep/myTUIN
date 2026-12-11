package com.mytuin.gardenplanner.ui.planner

import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.recommendations.PersonalFinding
import com.mytuin.gardenplanner.domain.usecases.recommendation.DecisionHistoryEntry
import com.mytuin.gardenplanner.domain.usecases.recommendation.RecommendationHistoryEntry
import com.mytuin.gardenplanner.domain.usecases.recommendation.RecommendationSnapshot
import java.time.ZoneId
import java.time.ZoneOffset

enum class DecisionHistoryTab {
    FINDINGS,
    DECISIONS,
    ASSESSMENTS,
}

enum class DecisionHistoryFilter {
    ALL,
    OVERRIDDEN,
    ACCEPTED,
    DECLINED_DEFERRED,
}

sealed interface DecisionHistoryUiState {
    data object Loading : DecisionHistoryUiState

    data object NoGarden : DecisionHistoryUiState

    data class Ready(
        val garden: Garden,
        val activeTab: DecisionHistoryTab,
        val decisionFilter: DecisionHistoryFilter,
        val findings: List<PersonalFinding>,
        val decisions: List<DecisionHistoryEntry>,
        val recommendations: List<RecommendationHistoryEntry>,
        val zoneId: ZoneId = ZoneOffset.UTC,
        val nowMillis: Long = 0L,
        val inspectedSnapshot: RecommendationSnapshot? = null,
    ) : DecisionHistoryUiState

    data object Error : DecisionHistoryUiState
}
