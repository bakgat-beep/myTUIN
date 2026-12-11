package com.mytuin.gardenplanner.ui.planner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.recommendations.PersonalFinding
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.recommendation.DecisionHistoryEntry
import com.mytuin.gardenplanner.domain.usecases.recommendation.ObserveGardenFindings
import com.mytuin.gardenplanner.domain.usecases.recommendation.ObserveRecommendationHistory
import com.mytuin.gardenplanner.domain.usecases.recommendation.RecommendationHistoryEntry
import com.mytuin.gardenplanner.domain.usecases.recommendation.RecommendationSnapshot
import com.mytuin.gardenplanner.domain.vocabulary.UserDecisionType
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DecisionHistoryViewModel
    @Inject
    constructor(
        observeActiveGarden: ObserveActiveGarden,
        private val observeGardenFindings: ObserveGardenFindings,
        private val observeRecommendationHistory: ObserveRecommendationHistory,
        private val clock: Clock,
    ) : ViewModel() {
        private val activeTab = MutableStateFlow(DecisionHistoryTab.FINDINGS)
        private val decisionFilter = MutableStateFlow(DecisionHistoryFilter.ALL)
        private val inspectedRecommendationId = MutableStateFlow<String?>(null)

        val uiState: StateFlow<DecisionHistoryUiState> =
            observeActiveGarden()
                .flatMapLatest { garden ->
                    if (garden == null) {
                        flowOf(DecisionHistoryUiState.NoGarden)
                    } else {
                        val snapshotFlow =
                            inspectedRecommendationId.flatMapLatest { recId ->
                                if (recId == null) flowOf(null) else observeRecommendationHistory.observeRecommendationSnapshot(recId)
                            }
                        val dataFlow =
                            combine(
                                observeGardenFindings.observeFindingsInGarden(garden.id),
                                observeRecommendationHistory.observeDecisionsInGarden(garden.id),
                                observeRecommendationHistory.observeRecommendationsInGarden(garden.id),
                            ) { findings, decisions, recommendations ->
                                Triple(findings, decisions, recommendations)
                            }
                        combine(
                            dataFlow,
                            activeTab,
                            decisionFilter,
                            snapshotFlow,
                        ) {
                            data: Triple<List<PersonalFinding>, List<DecisionHistoryEntry>, List<RecommendationHistoryEntry>>,
                            tab: DecisionHistoryTab,
                            filter: DecisionHistoryFilter,
                            snapshot: RecommendationSnapshot?,
                            ->
                            val filteredDecisions = filterDecisions(data.second, filter)
                            DecisionHistoryUiState.Ready(
                                garden = garden,
                                activeTab = tab,
                                decisionFilter = filter,
                                findings = data.first,
                                decisions = filteredDecisions,
                                recommendations = data.third,
                                zoneId = garden.resolvedZoneId(),
                                nowMillis = clock.nowMillis(),
                                inspectedSnapshot = snapshot,
                            )
                        }
                    }
                }.catch { emit(DecisionHistoryUiState.Error) }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                    initialValue = DecisionHistoryUiState.Loading,
                )

        fun selectTab(tab: DecisionHistoryTab) {
            activeTab.value = tab
        }

        fun selectDecisionFilter(filter: DecisionHistoryFilter) {
            decisionFilter.value = filter
        }

        fun inspectRecommendation(recommendationId: String) {
            inspectedRecommendationId.value = recommendationId
        }

        fun dismissSnapshot() {
            inspectedRecommendationId.value = null
        }

        private fun filterDecisions(
            decisions: List<DecisionHistoryEntry>,
            filter: DecisionHistoryFilter,
        ): List<DecisionHistoryEntry> =
            when (filter) {
                DecisionHistoryFilter.ALL -> decisions
                DecisionHistoryFilter.OVERRIDDEN ->
                    decisions.filter { it.decision.decisionType == UserDecisionType.OVERRIDDEN }
                DecisionHistoryFilter.ACCEPTED ->
                    decisions.filter { it.decision.decisionType == UserDecisionType.ACCEPTED }
                DecisionHistoryFilter.DECLINED_DEFERRED ->
                    decisions.filter {
                        it.decision.decisionType == UserDecisionType.REJECTED ||
                            it.decision.decisionType == UserDecisionType.DEFERRED ||
                            it.decision.decisionType == UserDecisionType.CANCELLED
                    }
            }

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
        }
    }
