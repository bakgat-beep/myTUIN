package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.garden.BedCapacitySummary
import com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.recommendations.PlantRecommendationEvaluation
import com.mytuin.gardenplanner.domain.recommendations.SpaceConditionSummary
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossCause
import com.mytuin.gardenplanner.domain.vocabulary.HarvestSizeCategory
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.PreservationMethod
import com.mytuin.gardenplanner.ui.activity.EditableLogRecord
import java.time.ZoneId
import java.time.ZoneOffset

data class GrowingSpacePlantItem(
    val instance: PlantInstance,
    val plantName: String,
    val cultivarName: String?,
)

enum class SpaceTimelineFilter {
    ALL,
    ACTIVITIES,
    SOIL,
    HARVESTS,
    OBSERVATIONS,
}

sealed interface SpaceTimelineEventKind {
    data class ActivityEvent(
        val type: ActivityType,
        val detail: ActivityDetail = ActivityDetail.Plain,
    ) : SpaceTimelineEventKind

    data class ObservationEvent(
        val type: ObservationType,
    ) : SpaceTimelineEventKind

    data class MeasurementEvent(
        val property: MeasurementProperty,
        val formattedValue: String,
    ) : SpaceTimelineEventKind

    data class HarvestEvent(
        val formattedQuantity: String,
        val sizeCategory: HarvestSizeCategory? = null,
        val preservationMethod: PreservationMethod? = null,
    ) : SpaceTimelineEventKind

    data class HarvestLossEvent(
        val cause: HarvestLossCause?,
        val formattedQuantity: String,
    ) : SpaceTimelineEventKind
}

data class SpaceTimelineEvent(
    val id: String,
    val title: String,
    val subtitle: String,
    val timestampMillis: Long,
    val category: SpaceTimelineFilter = SpaceTimelineFilter.ACTIVITIES,
    val kind: SpaceTimelineEventKind? = null,
    val editableRecord: EditableLogRecord? = null,
)

data class GrowingSpaceDetailUiState(
    val space: GrowingSpace? = null,
    val area: Area? = null,
    val plants: List<GrowingSpacePlantItem> = emptyList(),
    val isLoading: Boolean = true,
    val loadError: Boolean = false,
    val finishedEvent: FinishedEvent? = null,
    val conditionSummary: SpaceConditionSummary? = null,
    val bedCapacity: BedCapacitySummary? = null,
    val topMatches: List<PlantRecommendationEvaluation> = emptyList(),
    val timelineEvents: List<SpaceTimelineEvent> = emptyList(),
    val selectedTimelineFilter: SpaceTimelineFilter = SpaceTimelineFilter.ALL,
    val totalTimelineEventsCount: Int = 0,
    val hasMoreTimelineEvents: Boolean = false,
    val lastWateredMillis: Long? = null,
    val unitSystem: UnitSystem = UnitSystem.DEFAULT,
    val zoneId: ZoneId = ZoneOffset.UTC,
    val actionError: ActionError? = null,
) {
    enum class FinishedEvent {
        ARCHIVED,
        RESTORED,
    }

    enum class ActionError {
        ARCHIVE_FAILED,
        RESTORE_FAILED,
    }
}
