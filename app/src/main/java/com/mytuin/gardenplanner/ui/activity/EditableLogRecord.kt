package com.mytuin.gardenplanner.ui.activity

import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.HarvestLoss
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation

sealed interface EditableLogRecord {
    val id: String

    data class ActivityRecord(
        val activity: Activity,
    ) : EditableLogRecord {
        override val id: String = activity.id
    }

    data class ObservationRecord(
        val observation: Observation,
    ) : EditableLogRecord {
        override val id: String = observation.id
    }

    data class MeasurementRecord(
        val measurement: Measurement,
    ) : EditableLogRecord {
        override val id: String = measurement.id
    }

    data class HarvestRecord(
        val harvest: Harvest,
    ) : EditableLogRecord {
        override val id: String = harvest.id
    }

    data class HarvestLossRecord(
        val loss: HarvestLoss,
    ) : EditableLogRecord {
        override val id: String = loss.id
    }
}
