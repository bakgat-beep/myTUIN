package com.mytuin.gardenplanner.ui.soil

import androidx.annotation.StringRes
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.SoilDrainage
import com.mytuin.gardenplanner.domain.vocabulary.SoilTexture

enum class SoilEntryTab {
    MEASUREMENT,
    OBSERVATION,
}

enum class SoilMeasurementOption(
    val property: MeasurementProperty,
    val unit: QuantityUnit,
    @StringRes val labelRes: Int,
    @StringRes val hintRes: Int,
) {
    PH(MeasurementProperty.PH, QuantityUnit.PH, R.string.soil_measurement_ph_label, R.string.soil_measurement_ph_hint),
    MOISTURE(
        MeasurementProperty.MOISTURE,
        QuantityUnit.PERCENT,
        R.string.soil_measurement_moisture_label,
        R.string.soil_measurement_moisture_hint,
    ),
    SUNLIGHT(
        MeasurementProperty.SUNLIGHT_HOURS,
        QuantityUnit.HOUR,
        R.string.soil_measurement_sunlight_label,
        R.string.soil_measurement_sunlight_hint,
    ),
    TEMPERATURE(
        MeasurementProperty.TEMPERATURE,
        QuantityUnit.CELSIUS,
        R.string.soil_measurement_temp_c_label,
        R.string.soil_measurement_temp_c_hint,
    ),
    DRAINAGE(
        MeasurementProperty.DRAINAGE_TIME,
        QuantityUnit.MINUTE,
        R.string.soil_measurement_drainage_label,
        R.string.soil_measurement_drainage_hint,
    ),
}

enum class SoilConditionPreset(
    @StringRes val labelRes: Int,
    val noteTag: String,
    val light: LightRequirement? = null,
    val texture: SoilTexture? = null,
    val drainage: SoilDrainage? = null,
    val frostRisk: Boolean? = null,
) {
    FULL_SUN(R.string.soil_preset_full_sun, "Full sun", light = LightRequirement.FULL_SUN),
    PARTIAL_SHADE(R.string.soil_preset_partial_shade, "Partial shade", light = LightRequirement.PARTIAL_SHADE),
    FULL_SHADE(R.string.soil_preset_full_shade, "Full shade", light = LightRequirement.FULL_SHADE),
    LOAM(R.string.soil_preset_loam, "Loam soil", texture = SoilTexture.LOAM),
    SANDY(R.string.soil_preset_sandy, "Sandy soil", texture = SoilTexture.SAND),
    CLAY(R.string.soil_preset_clay, "Clay soil", texture = SoilTexture.CLAY),
    WELL_DRAINED(R.string.soil_preset_well_drained, "Well-drained", drainage = SoilDrainage.FAST),
    SLOW_DRAIN(R.string.soil_preset_slow_drain, "Water pools / slow drain", drainage = SoilDrainage.SLOW),
    FROST_POCKET(R.string.soil_preset_frost_pocket, "Frost pocket", frostRisk = true),
}

data class RecordSoilUiState(
    val garden: Garden? = null,
    val growingSpaces: List<GrowingSpace> = emptyList(),
    val areas: List<Area> = emptyList(),
    val selectedAreaId: String? = null,
    val selectedSpaceId: String? = null,
    val unitSystem: UnitSystem = UnitSystem.DEFAULT,
    val activeTab: SoilEntryTab = SoilEntryTab.MEASUREMENT,
    val selectedMeasurement: SoilMeasurementOption = SoilMeasurementOption.PH,
    val measurementValue: String = "",
    val observationType: ObservationType = ObservationType.SOIL,
    val selectedPresets: Set<SoilConditionPreset> = emptySet(),
    val notes: String = "",
    val availableSources: List<Source> = emptyList(),
    val selectedSourceId: String? = null,
    val isLoading: Boolean = false,
    @StringRes val loadErrorRes: Int? = null,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    @StringRes val errorMessageRes: Int? = null,
)
