package com.mytuin.gardenplanner.domain.model.plant

import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus

/**
 * Cultivar — domain model.
 *
 * V1_DATABASE_SCHEMA.md §18. DATA_MODEL.md §14.
 *
 * A Cultivar belongs to exactly one Plant. Cultivar-specific trait
 * overrides are stored separately in [CultivarTraitOverride] rather
 * than duplicating species defaults.
 */
data class Cultivar(
    val id: String,
    val plantId: String,
    val name: String,
    val description: String?,
    val notes: String?,
    val status: RecordStatus,
    val createdAt: Long,
    val updatedAt: Long,
    val dataOrigin: DataOrigin = DataOrigin.BUILT_IN,
    val packId: String? = null,
    val iconKey: String? = null,
)

fun Cultivar.isCatalogVisible(): Boolean = status != RecordStatus.ARCHIVED
