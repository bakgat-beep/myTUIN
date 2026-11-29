package com.mytuin.gardenplanner.data.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.GrowthHabit
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement

/**
 * Sparse cultivar-specific trait overrides layered over the parent Plant.
 */
@Entity(
    tableName = "cultivar_override",
    foreignKeys = [
        ForeignKey(
            entity = CultivarEntity::class,
            parentColumns = ["id"],
            childColumns = ["cultivar_id"],
            onDelete = ForeignKey.CASCADE,
            onUpdate = ForeignKey.RESTRICT,
        ),
    ],
)
data class CultivarOverrideEntity(
    @PrimaryKey
    val cultivar_id: String,
    val days_to_maturity_min: Int? = null,
    val days_to_maturity_max: Int? = null,
    val days_to_maturity_typical: Int? = null,
    val spacing_cm: Double? = null,
    val mature_height_cm: Double? = null,
    val mature_width_cm: Double? = null,
    val frost_sensitivity: FrostSensitivity? = null,
    val light_requirement: LightRequirement? = null,
    val growth_habit: GrowthHabit? = null,
    val container_suitable: Boolean? = null,
    val disease_resistance_notes: String? = null,
    val data_origin: DataOrigin? = null,
)
