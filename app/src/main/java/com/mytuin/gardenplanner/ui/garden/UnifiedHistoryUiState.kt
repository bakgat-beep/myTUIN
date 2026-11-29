package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossCause
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossSeverity
import com.mytuin.gardenplanner.domain.vocabulary.HarvestSizeCategory
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.PlanRecurrence
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.ui.activity.EditableLogRecord

enum class UnifiedHistoryCategory {
    ALL,
    PLANTINGS,
    ACTIVITIES,
    OBSERVATIONS,
    HARVESTS_AND_LOSSES,
    SOIL,
    PLANS,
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
    ) : UnifiedHistoryKind

    data class ObservationEntry(
        val observationType: ObservationType,
        val confidence: Confidence,
    ) : UnifiedHistoryKind

    data class HarvestEntry(
        val quantityText: String,
        val sizeCategory: HarvestSizeCategory?,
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
    ) : UnifiedHistoryKind

    data class PlanEntry(
        val planType: ActivityType,
        val status: PlanningStatus,
        val recurrence: PlanRecurrence?,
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
    ) : UnifiedHistoryUiState

    data object Error : UnifiedHistoryUiState
}
