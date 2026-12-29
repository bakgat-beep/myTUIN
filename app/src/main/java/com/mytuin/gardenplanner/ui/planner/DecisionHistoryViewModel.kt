package com.mytuin.gardenplanner.ui.planner

import android.util.Log
import androidx.lifecycle.SavedStateHandle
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DecisionHistoryViewModel
    @Inject
    constructor(
        private val savedStateHandle: SavedStateHandle,
        observeActiveGarden: ObserveActiveGarden,
        private val observeGardenFindings: ObserveGardenFindings,
        private val observeRecommendationHistory: ObserveRecommendationHistory,
        private val clock: Clock,
    ) : ViewModel() {
        constructor(
            observeActiveGarden: ObserveActiveGarden,
            observeGardenFindings: ObserveGardenFindings,
            observeRecommendationHistory: ObserveRecommendationHistory,
            clock: Clock,
        ) : this(
            savedStateHandle = SavedStateHandle(),
            observeActiveGarden = observeActiveGarden,
            observeGardenFindings = observeGardenFindings,
            observeRecommendationHistory = observeRecommendationHistory,
            clock = clock,
        )

        private val activeTabName: StateFlow<String> =
            savedStateHandle.getStateFlow(KEY_ACTIVE_TAB, DecisionHistoryTab.FINDINGS.name)
        private val decisionFilterName: StateFlow<String> =
            savedStateHandle.getStateFlow(KEY_DECISION_FILTER, DecisionHistoryFilter.ALL.name)
        private val inspectedRecommendationId: StateFlow<String?> =
            savedStateHandle.getStateFlow(KEY_INSPECTED_RECOMMENDATION_ID, null)
        private val reloadTrigger = MutableStateFlow(0)
        internal var computeDispatcher: CoroutineDispatcher = Dispatchers.Default

        val uiState: StateFlow<DecisionHistoryUiState> =
            reloadTrigger
                .flatMapLatest {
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
                                val tabFlow =
                                    activeTabName.map { name ->
                                        runCatching { DecisionHistoryTab.valueOf(name) }.getOrDefault(DecisionHistoryTab.FINDINGS)
                                    }
                                val filterFlow =
                                    decisionFilterName.map { name ->
                                        runCatching { DecisionHistoryFilter.valueOf(name) }.getOrDefault(DecisionHistoryFilter.ALL)
                                    }
                                combine(
                                    dataFlow,
                                    tabFlow,
                                    filterFlow,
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
                                }.flowOn(computeDispatcher)
                            }
                        }.catch { e ->
                            if (e is CancellationException) throw e
                            Log.w("DecisionHistoryVM", "Failed to observe decision history", e)
                            emit(DecisionHistoryUiState.Error)
                        }
                }.stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                    initialValue = DecisionHistoryUiState.Loading,
                )

        fun retryLoad() {
            reloadTrigger.value += 1
        }

        fun selectTab(tab: DecisionHistoryTab) {
            savedStateHandle[KEY_ACTIVE_TAB] = tab.name
        }

        fun selectDecisionFilter(filter: DecisionHistoryFilter) {
            savedStateHandle[KEY_DECISION_FILTER] = filter.name
        }

        fun inspectRecommendation(recommendationId: String) {
            savedStateHandle[KEY_INSPECTED_RECOMMENDATION_ID] = recommendationId
        }

        fun dismissSnapshot() {
            savedStateHandle[KEY_INSPECTED_RECOMMENDATION_ID] = null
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
            const val KEY_ACTIVE_TAB = "decision_history_active_tab"
            const val KEY_DECISION_FILTER = "decision_history_filter"
            const val KEY_INSPECTED_RECOMMENDATION_ID = "decision_history_inspected_rec_id"
        }
    }
