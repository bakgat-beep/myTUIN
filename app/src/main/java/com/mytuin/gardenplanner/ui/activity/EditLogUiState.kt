package com.mytuin.gardenplanner.ui.activity

import androidx.annotation.StringRes
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.FeedingMethod
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossCause
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossSeverity
import com.mytuin.gardenplanner.domain.vocabulary.HarvestSizeCategory
import com.mytuin.gardenplanner.domain.vocabulary.InterventionType
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.PlantingMethod
import com.mytuin.gardenplanner.domain.vocabulary.PreservationMethod
import com.mytuin.gardenplanner.domain.vocabulary.PruningMethod
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.SoilWorkMethod
import com.mytuin.gardenplanner.domain.vocabulary.WateringMethod
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

data class EditLogUiState(
    val source: EditableLogRecord? = null,
    val growingSpaces: List<GrowingSpace> = emptyList(),
    val plantInstances: List<PlantInstance> = emptyList(),
    val plantLabels: Map<String, String> = emptyMap(),
    val unitSystem: UnitSystem = UnitSystem.DEFAULT,
    val gardenZoneId: ZoneId = ZoneOffset.UTC,
    val recordDate: LocalDate = LocalDate.EPOCH,
    val selectedSpaceId: String? = null,
    val selectedPlantInstanceId: String? = null,
    val activityType: ActivityType = ActivityType.WATERING,
    val plantingMethod: PlantingMethod? = null,
    val wateringMethod: WateringMethod? = null,
    val feedingMethod: FeedingMethod? = null,
    val pruningMethod: PruningMethod? = null,
    val soilWorkMethod: SoilWorkMethod? = null,
    val interventionType: InterventionType? = null,
    val observationType: ObservationType = ObservationType.GENERAL,
    val measurementProperty: MeasurementProperty = MeasurementProperty.PH,
    val confidence: Confidence = Confidence.NOT_ASSESSED,
    val quantityText: String = "",
    val selectedDisplayUnit: QuickLogDisplayUnit? = null,
    val selectedUnit: QuantityUnit? = null,
    val harvestSizeCategory: HarvestSizeCategory? = null,
    val preservationMethod: PreservationMethod? = null,
    val lossCause: HarvestLossCause = HarvestLossCause.PEST,
    val lossSeverity: HarvestLossSeverity = HarvestLossSeverity.MODERATE,
    val notes: String = "",
    val correctionReason: String = "",
    val availableSources: List<Source> = emptyList(),
    val selectedSourceId: String? = null,
    val hasMaterialChange: Boolean = false,
    val isLoading: Boolean = false,
    @StringRes val loadErrorRes: Int? = null,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    @StringRes val errorMessageRes: Int? = null,
)
