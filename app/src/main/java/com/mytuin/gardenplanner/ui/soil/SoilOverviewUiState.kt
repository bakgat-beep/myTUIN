package com.mytuin.gardenplanner.ui.soil

import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.SoilRecord
import com.mytuin.gardenplanner.domain.recommendations.SpaceConditionSummary
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import com.mytuin.gardenplanner.ui.activity.EditableLogRecord

enum class SoilOverviewEntryFilter {
    ALL,
    MEASUREMENTS,
    OBSERVATIONS,
}

data class SoilSpaceProfileItem(
    val space: GrowingSpace,
    val summary: SpaceConditionSummary,
    val measurementCount: Int,
    val observationCount: Int,
    val soilRecordNames: List<String>,
)

sealed interface SoilOverviewLogEntry {
    val id: String
    val timestampMillis: Long
    val spaceId: String?
    val spaceName: String?
    val editableRecord: EditableLogRecord?

    data class MeasurementItem(
        val measurement: Measurement,
        val formattedValue: String,
        override val spaceName: String?,
        override val timestampMillis: Long,
        val sourceTitle: String? = null,
        val sourceStatus: SourceStatus? = null,
    ) : SoilOverviewLogEntry {
        override val id: String = "meas_${measurement.id}"
        override val spaceId: String? = measurement.growingSpaceId
        override val editableRecord: EditableLogRecord = EditableLogRecord.MeasurementRecord(measurement)
    }

    data class ObservationItem(
        val observation: Observation,
        override val spaceName: String?,
    ) : SoilOverviewLogEntry {
        override val id: String = "obs_${observation.id}"
        override val timestampMillis: Long = observation.observedAt
        override val spaceId: String? = observation.growingSpaceId
        override val editableRecord: EditableLogRecord = EditableLogRecord.ObservationRecord(observation)
    }

    data class SoilContainerItem(
        val soilRecord: SoilRecord,
        override val spaceName: String?,
    ) : SoilOverviewLogEntry {
        override val id: String = "soil_${soilRecord.id}"
        override val timestampMillis: Long = soilRecord.updatedAt
        override val spaceId: String? = soilRecord.growingSpaceId
        override val editableRecord: EditableLogRecord? = null
    }
}

sealed interface SoilOverviewUiState {
    data object Loading : SoilOverviewUiState

    data object NoGarden : SoilOverviewUiState

    data class Ready(
        val garden: Garden,
        val spaces: List<GrowingSpace>,
        val selectedSpaceId: String?,
        val entryFilter: SoilOverviewEntryFilter,
        val unitSystem: UnitSystem,
        val showTestingPrompt: Boolean,
        val testingPromptDismissed: Boolean,
        val spaceProfiles: List<SoilSpaceProfileItem>,
        val entries: List<SoilOverviewLogEntry>,
        val gardenWideSoilRecordCount: Int,
    ) : SoilOverviewUiState

    data object Error : SoilOverviewUiState
}
