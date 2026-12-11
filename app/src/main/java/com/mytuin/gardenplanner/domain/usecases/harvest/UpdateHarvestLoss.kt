package com.mytuin.gardenplanner.domain.usecases.harvest

import com.mytuin.gardenplanner.domain.error.NotFoundError
import com.mytuin.gardenplanner.domain.error.ValidationError
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.repository.HarvestLossRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.usecases.appendHistoricalCorrectionNote
import com.mytuin.gardenplanner.domain.usecases.toIsoString
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossCause
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossSeverity
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import java.time.ZoneId
import java.time.ZoneOffset
import javax.inject.Inject

data class UpdateHarvestLossInput(
    val id: String,
    val date: KnownDate,
    val quantity: Double,
    val unit: QuantityUnit,
    val cause: HarvestLossCause?,
    val severity: HarvestLossSeverity?,
    val plantInstanceId: String?,
    val growingSpaceId: String?,
    val notes: String?,
    val correctionReason: String? = null,
    val zoneId: ZoneId = ZoneOffset.UTC,
)

class UpdateHarvestLoss
    @Inject
    constructor(
        private val repository: HarvestLossRepository,
        private val clock: Clock,
    ) {
        suspend operator fun invoke(input: UpdateHarvestLossInput) {
            if (!input.quantity.isFinite() || input.quantity <= 0.0) {
                throw ValidationError(
                    field = "quantity",
                    reason = "Loss quantity must be greater than zero",
                )
            }
            val existing =
                repository.getHarvestLoss(input.id)
                    ?: throw NotFoundError("HarvestLoss", input.id)
            val materialChanged =
                existing.date != input.date ||
                    existing.quantity != input.quantity ||
                    existing.unit != input.unit ||
                    existing.cause != input.cause ||
                    existing.severity != input.severity ||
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
                    cause = input.cause,
                    severity = input.severity,
                    plantInstanceId = input.plantInstanceId,
                    growingSpaceId = input.growingSpaceId,
                    notes = updatedNotes,
                ),
            )
        }
    }
