package com.mytuin.gardenplanner.domain.model.plant

import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GrowthHabit
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement

/**
 * Sparse cultivar-level trait overrides overlaid on top of the parent [Plant].
 *
 * Null fields inherit the parent species trait without duplicating it
 * (KNOWLEDGE_BASE_STRATEGY §16, V1_SCREEN_SPECIFICATION §17).
 */
data class CultivarTraitOverride(
    val cultivarId: String,
    val daysToMaturityMin: Int? = null,
    val daysToMaturityMax: Int? = null,
    val daysToMaturityTypical: Int? = null,
    val spacingCm: Double? = null,
    val matureHeightCm: Double? = null,
    val matureWidthCm: Double? = null,
    val frostSensitivity: FrostSensitivity? = null,
    val lightRequirement: LightRequirement? = null,
    val growthHabit: GrowthHabit? = null,
    val containerSuitable: Boolean? = null,
    val diseaseResistanceNotes: String? = null,
    val dataOrigin: DataOrigin = DataOrigin.USER_CREATED,
) {
    fun hasAnyOverride(): Boolean =
        daysToMaturityMin != null ||
            daysToMaturityMax != null ||
            daysToMaturityTypical != null ||
            spacingCm != null ||
            matureHeightCm != null ||
            matureWidthCm != null ||
            frostSensitivity != null ||
            lightRequirement != null ||
            growthHabit != null ||
            containerSuitable != null ||
            !diseaseResistanceNotes.isNullOrBlank()
}
