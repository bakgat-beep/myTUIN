package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import java.time.ZoneId
import java.time.ZoneOffset

sealed interface AreaTimelineKind {
    data class ActivityEntry(
        val type: ActivityType,
        val detail: ActivityDetail = ActivityDetail.Plain,
    ) : AreaTimelineKind

    data class ObservationEntry(
        val type: ObservationType,
    ) : AreaTimelineKind

    data class MeasurementEntry(
        val property: MeasurementProperty,
        val formattedValue: String,
    ) : AreaTimelineKind
}

data class AreaTimelineEntry(
    val id: String,
    val kind: AreaTimelineKind,
    val timestampMillis: Long,
    val dateLabel: String = "",
    val summary: String,
)

enum class AreaDetailError {
    NAME_EMPTY,
    UPDATE_FAILED,
    ARCHIVE_FAILED,
    RESTORE_FAILED,
}

data class AreaDetailUiState(
    val area: Area? = null,
    val growingSpaces: List<GrowingSpace> = emptyList(),
    val spatialObjects: List<SpatialObject> = emptyList(),
    val timelineEntries: List<AreaTimelineEntry> = emptyList(),
    val unitSystem: UnitSystem = UnitSystem.DEFAULT,
    val zoneId: ZoneId = ZoneOffset.UTC,
    val boundingWidthMetres: Double? = null,
    val boundingLengthMetres: Double? = null,
    val areaSquareMetres: Double? = null,
    val isLoading: Boolean = true,
    val loadError: Boolean = false,
    val showEditDialog: Boolean = false,
    val editError: AreaDetailError? = null,
    val actionError: AreaDetailError? = null,
)
