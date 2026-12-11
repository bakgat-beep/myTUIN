package com.mytuin.gardenplanner.ui.planner

import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.garden.BedCapacitySummary
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlanTarget
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.recommendations.PersonalFinding
import com.mytuin.gardenplanner.domain.recommendations.PlantRecommendationEvaluation
import com.mytuin.gardenplanner.domain.recommendations.SpaceEvaluationReport
import com.mytuin.gardenplanner.domain.usecases.recommendation.DecisionHistoryEntry
import com.mytuin.gardenplanner.domain.usecases.recommendation.RecommendationSnapshot
import java.time.LocalDate

enum class PlannerSection {
    GROW_HERE,
    FORWARD_PLAN,
    PLANS,
}

enum class ForwardPlanGroupBy {
    BY_SPACE,
    BY_MONTH,
}

enum class SuitabilityFilter {
    READY_NOW,
    ALL_SUITABLE,
    SHOW_ALL,
}

data class ForwardMonthSlice(
    val month: Int,
    val topEvaluations: List<PlantRecommendationEvaluation>,
)

data class ForwardSpaceForecast(
    val space: GrowingSpace,
    val activePlantCount: Int,
    val plannedCount: Int,
    val isUnplanned: Boolean,
    val monthSlices: List<ForwardMonthSlice>,
    val bedCapacity: BedCapacitySummary? = null,
)

data class PlanTargetUi(
    val target: PlanTarget,
    val label: String,
)

data class PlanItemUi(
    val plan: Plan,
    val targets: List<PlanTargetUi>,
    val isOverdue: Boolean = false,
)

data class PlannerUiState(
    val isLoading: Boolean = true,
    val unitSystem: UnitSystem = UnitSystem.DEFAULT,
    val garden: Garden? = null,
    val growingSpaces: List<GrowingSpace> = emptyList(),
    val selectedSpaceId: String? = null,
    val currentMonth: Int = 1,
    val gardenToday: LocalDate = LocalDate.EPOCH,
    val selectedTargetMonth: Int? = null,
    val activeSection: PlannerSection = PlannerSection.GROW_HERE,
    val suitabilityFilter: SuitabilityFilter = SuitabilityFilter.READY_NOW,
    val evaluationReport: SpaceEvaluationReport? = null,
    val isEvaluating: Boolean = false,
    val forwardPlanHorizonMonths: Int = 3,
    val forwardPlanGroupBy: ForwardPlanGroupBy = ForwardPlanGroupBy.BY_SPACE,
    val forwardUnplannedOnly: Boolean = false,
    val forwardSpaceForecasts: List<ForwardSpaceForecast> = emptyList(),
    val isLoadingForwardPlan: Boolean = false,
    val selectedEvaluation: PlantRecommendationEvaluation? = null,
    val overrideTarget: PlantRecommendationEvaluation? = null,
    val overrideCultivar: Cultivar? = null,
    val plans: List<PlanItemUi> = emptyList(),
    val availablePlants: List<Plant> = emptyList(),
    val showCreatePlanDialog: Boolean = false,
    val compareCandidateIds: List<String> = emptyList(),
    val showCompareSheet: Boolean = false,
    val gardenFindings: List<PersonalFinding> = emptyList(),
    val pastDecisions: List<DecisionHistoryEntry> = emptyList(),
    val inspectedSnapshot: RecommendationSnapshot? = null,
    val actionMessage: String? = null,
    val errorMessage: String? = null,
)
