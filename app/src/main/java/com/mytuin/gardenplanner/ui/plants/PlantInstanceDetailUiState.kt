package com.mytuin.gardenplanner.ui.plants

import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossCause
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.ui.activity.EditableLogRecord

sealed interface PlantHistoryKind {
    data object MovedSpot : PlantHistoryKind

    data class ActivityEvent(
        val type: ActivityType,
    ) : PlantHistoryKind

    data class ObservationEvent(
        val type: ObservationType,
    ) : PlantHistoryKind

    data class HarvestEvent(
        val formattedQuantity: String,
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
    val availableSpaces: List<GrowingSpace> = emptyList(),
    val historyItems: List<PlantInstanceHistoryItem> = emptyList(),
    val unitSystem: UnitSystem = UnitSystem.DEFAULT,
    val isSavingDetails: Boolean = false,
    val detailError: String? = null,
    val isArchived: Boolean = false,
    val loadError: Boolean = false,
)
