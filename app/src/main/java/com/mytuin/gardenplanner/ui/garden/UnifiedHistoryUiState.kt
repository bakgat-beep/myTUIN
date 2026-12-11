package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.recommendations.PersonalFinding
import com.mytuin.gardenplanner.domain.usecases.recommendation.RecommendationSnapshot
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossCause
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossSeverity
import com.mytuin.gardenplanner.domain.vocabulary.HarvestSizeCategory
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.PlanRecurrence
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PreservationMethod
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import com.mytuin.gardenplanner.domain.vocabulary.UserDecisionType
import com.mytuin.gardenplanner.ui.activity.EditableLogRecord
import java.time.ZoneId
import java.time.ZoneOffset

enum class UnifiedHistoryCategory {
    ALL,
    PLANTINGS,
    ACTIVITIES,
    OBSERVATIONS,
    HARVESTS_AND_LOSSES,
    SOIL,
    PLANS,
    DECISIONS,
    EXPERIMENTS,
}

data class UnifiedHistoryPlantFilterOption(
    val plantId: String,
    val displayName: String,
)

sealed interface UnifiedHistoryKind {
    data class Planting(
        val plantName: String,
        val lifecycle: PlantInstanceLifecycle?,
        val quantity: Int?,
    ) : UnifiedHistoryKind

    data class ActivityEntry(
        val activityType: ActivityType,
        val quantityText: String?,
        val detail: ActivityDetail = ActivityDetail.Plain,
    ) : UnifiedHistoryKind

    data class ObservationEntry(
        val observationType: ObservationType,
        val confidence: Confidence,
    ) : UnifiedHistoryKind

    data class HarvestEntry(
        val quantityText: String,
        val sizeCategory: HarvestSizeCategory?,
        val preservationMethod: PreservationMethod? = null,
    ) : UnifiedHistoryKind

    data class HarvestLossEntry(
        val quantityText: String,
        val cause: HarvestLossCause?,
        val severity: HarvestLossSeverity?,
    ) : UnifiedHistoryKind

    data class MeasurementEntry(
        val property: MeasurementProperty,
        val valueText: String,
        val confidence: Confidence,
        val sourceId: String? = null,
        val sourceTitle: String? = null,
        val sourceStatus: SourceStatus? = null,
    ) : UnifiedHistoryKind

    data class PlanEntry(
        val planType: ActivityType,
        val status: PlanningStatus,
        val recurrence: PlanRecurrence?,
    ) : UnifiedHistoryKind

    data class DecisionEntry(
        val decisionType: UserDecisionType,
        val subjectLabel: String?,
        val recommendationStatus: RecommendationStatus?,
        val confidence: Confidence?,
        val reason: String?,
    ) : UnifiedHistoryKind

    data class RecommendationEntry(
        val status: RecommendationStatus,
        val confidence: Confidence,
        val subjectLabel: String?,
        val summary: String?,
        val isExpired: Boolean,
    ) : UnifiedHistoryKind

    data class ExperimentEntry(
        val name: String,
        val question: String,
        val status: ExperimentStatus,
    ) : UnifiedHistoryKind
}

data class UnifiedHistoryItem(
    val id: String,
    val primaryCategory: UnifiedHistoryCategory,
    val isSoilRelated: Boolean,
    val year: Int,
    val timestampMillis: Long,
    val kind: UnifiedHistoryKind,
    val spaceId: String?,
    val spaceName: String?,
    val plantInstanceId: String?,
    val plantId: String?,
    val plantLabel: String?,
    val planId: String?,
    val notes: String?,
    val isArchived: Boolean,
    val editableRecord: EditableLogRecord?,
    val recommendationId: String? = null,
)

data class UnifiedHistoryYearGroup(
    val year: Int,
    val items: List<UnifiedHistoryItem>,
)

sealed interface UnifiedHistoryUiState {
    data object Loading : UnifiedHistoryUiState

    data object NoGarden : UnifiedHistoryUiState

    data class Ready(
        val garden: Garden,
        val spaces: List<GrowingSpace>,
        val plantFilterOptions: List<UnifiedHistoryPlantFilterOption>,
        val availableYears: List<Int>,
        val selectedCategory: UnifiedHistoryCategory,
        val selectedYear: Int?,
        val selectedSpaceId: String?,
        val selectedPlantId: String?,
        val searchQuery: String,
        val includeArchived: Boolean,
        val totalCount: Int,
        val yearGroups: List<UnifiedHistoryYearGroup>,
        val zoneId: ZoneId = ZoneOffset.UTC,
        val findings: List<PersonalFinding> = emptyList(),
        val inspectedSnapshot: RecommendationSnapshot? = null,
    ) : UnifiedHistoryUiState

    data object Error : UnifiedHistoryUiState
}
