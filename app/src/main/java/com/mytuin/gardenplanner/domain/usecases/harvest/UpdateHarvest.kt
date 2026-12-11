package com.mytuin.gardenplanner.domain.usecases.harvest

import com.mytuin.gardenplanner.domain.error.NotFoundError
import com.mytuin.gardenplanner.domain.error.ValidationError
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.repository.HarvestRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.usecases.appendHistoricalCorrectionNote
import com.mytuin.gardenplanner.domain.usecases.toIsoString
import com.mytuin.gardenplanner.domain.vocabulary.HarvestSizeCategory
import com.mytuin.gardenplanner.domain.vocabulary.PreservationMethod
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import java.time.ZoneId
import java.time.ZoneOffset
import javax.inject.Inject

data class UpdateHarvestInput(
    val id: String,
    val date: KnownDate,
    val quantity: Double,
    val unit: QuantityUnit,
    val sizeCategory: HarvestSizeCategory?,
    val plantInstanceId: String?,
    val growingSpaceId: String?,
    val notes: String?,
    val correctionReason: String? = null,
    val zoneId: ZoneId = ZoneOffset.UTC,
    val preservationMethod: PreservationMethod? = null,
)

class UpdateHarvest
    @Inject
    constructor(
        private val repository: HarvestRepository,
        private val clock: Clock,
    ) {
        suspend operator fun invoke(input: UpdateHarvestInput) {
            if (!input.quantity.isFinite() || input.quantity <= 0.0) {
                throw ValidationError(
                    field = "quantity",
                    reason = "Harvest quantity must be greater than zero",
                )
            }
            val existing =
                repository.getHarvest(input.id)
                    ?: throw NotFoundError("Harvest", input.id)
            val materialChanged =
                existing.date != input.date ||
                    existing.quantity != input.quantity ||
                    existing.unit != input.unit ||
                    existing.sizeCategory != input.sizeCategory ||
                    existing.preservationMethod != input.preservationMethod ||
                    existing.plantInstanceId != input.plantInstanceId ||
                    existing.growingSpaceId != input.growingSpaceId
            val priorSummary =
                if (materialChanged) {
                    "${existing.quantity} ${existing.unit.id} on ${existing.date.toIsoString()}"
                } else {
                    null
                }
            val updatedNotes =
                appendHistoricalCorrectionNote(
                    baseNotes = input.notes,
                    correctedAtMillis = clock.nowMillis(),
                    priorSummary = priorSummary,
                    reason = input.correctionReason,
                    zoneId = input.zoneId,
                )
            repository.update(
                existing.copy(
                    date = input.date,
                    quantity = input.quantity,
                    unit = input.unit,
                    sizeCategory = input.sizeCategory,
                    preservationMethod = input.preservationMethod,
                    plantInstanceId = input.plantInstanceId,
                    growingSpaceId = input.growingSpaceId,
                    notes = updatedNotes,
                ),
            )
        }
    }
