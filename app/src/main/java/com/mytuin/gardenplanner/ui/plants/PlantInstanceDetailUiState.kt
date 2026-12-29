package com.mytuin.gardenplanner.ui.plants

import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossCause
import com.mytuin.gardenplanner.domain.vocabulary.HarvestSizeCategory
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.PreservationMethod
import com.mytuin.gardenplanner.ui.activity.EditableLogRecord
import java.time.LocalDate

sealed interface PlantHistoryKind {
    data object MovedSpot : PlantHistoryKind

    data class ActivityEvent(
        val type: ActivityType,
        val detail: ActivityDetail = ActivityDetail.Plain,
    ) : PlantHistoryKind

    data class ObservationEvent(
        val type: ObservationType,
    ) : PlantHistoryKind

    data class HarvestEvent(
        val formattedQuantity: String,
        val sizeCategory: HarvestSizeCategory? = null,
        val preservationMethod: PreservationMethod? = null,
    ) : PlantHistoryKind

    data class LossEvent(
        val cause: HarvestLossCause?,
        val formattedQuantity: String,
    ) : PlantHistoryKind
}

data class PlantInstanceHistoryItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val timestampMillis: Long,
    val kind: PlantHistoryKind? = null,
    val editableRecord: EditableLogRecord? = null,
)

data class PlantInstanceDetailUiState(
    val isLoading: Boolean = true,
    val instance: PlantInstance? = null,
    val plant: Plant? = null,
    val cultivar: Cultivar? = null,
    val availableCultivars: List<Cultivar> = emptyList(),
    val space: GrowingSpace? = null,
    val spatialObject: SpatialObject? = null,
    val availableSpaces: List<GrowingSpace> = emptyList(),
    val historyItems: List<PlantInstanceHistoryItem> = emptyList(),
    val unitSystem: UnitSystem = UnitSystem.DEFAULT,
    val defaultDate: LocalDate = LocalDate.EPOCH,
    val isSavingDetails: Boolean = false,
    val detailError: String? = null,
    val detailErrorRes: Int? = null,
    val actionError: String? = null,
    val actionErrorRes: Int? = null,
    val isArchived: Boolean = false,
    val archivedInstance: PlantInstance? = null,
    val loadError: Boolean = false,
)
