package com.mytuin.gardenplanner.ui.activity

import androidx.annotation.StringRes
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossCause
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossSeverity
import com.mytuin.gardenplanner.domain.vocabulary.HarvestSizeCategory
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import java.time.LocalDate

data class EditLogUiState(
    val source: EditableLogRecord? = null,
    val growingSpaces: List<GrowingSpace> = emptyList(),
    val plantInstances: List<PlantInstance> = emptyList(),
    val plantLabels: Map<String, String> = emptyMap(),
    val unitSystem: UnitSystem = UnitSystem.DEFAULT,
    val recordDate: LocalDate = LocalDate.EPOCH,
    val selectedSpaceId: String? = null,
    val selectedPlantInstanceId: String? = null,
    val activityType: ActivityType = ActivityType.WATERING,
    val observationType: ObservationType = ObservationType.GENERAL,
    val measurementProperty: MeasurementProperty = MeasurementProperty.PH,
    val confidence: Confidence = Confidence.NOT_ASSESSED,
    val quantityText: String = "",
    val selectedDisplayUnit: QuickLogDisplayUnit? = null,
    val selectedUnit: QuantityUnit? = null,
    val harvestSizeCategory: HarvestSizeCategory? = null,
    val lossCause: HarvestLossCause = HarvestLossCause.PEST,
    val lossSeverity: HarvestLossSeverity = HarvestLossSeverity.MODERATE,
    val notes: String = "",
    val correctionReason: String = "",
    val hasMaterialChange: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    @StringRes val errorMessageRes: Int? = null,
)
