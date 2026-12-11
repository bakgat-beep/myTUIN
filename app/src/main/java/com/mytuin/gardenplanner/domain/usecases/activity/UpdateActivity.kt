package com.mytuin.gardenplanner.domain.usecases.activity

import com.mytuin.gardenplanner.domain.error.NotFoundError
import com.mytuin.gardenplanner.domain.error.ValidationError
import com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
import com.mytuin.gardenplanner.domain.repository.ActivityRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.usecases.appendHistoricalCorrectionNote
import com.mytuin.gardenplanner.domain.usecases.toLocalDate
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import java.time.ZoneId
import java.time.ZoneOffset
import javax.inject.Inject

data class UpdateActivityInput(
    val id: String,
    val activityType: ActivityType,
    val occurredAt: Long,
    val detail: ActivityDetail,
    val quantity: Double?,
    val unit: QuantityUnit?,
    val areaId: String?,
    val growingSpaceId: String?,
    val spatialObjectId: String?,
    val plantInstanceId: String?,
    val planId: String?,
    val notes: String?,
    val correctionReason: String? = null,
    val zoneId: ZoneId = ZoneOffset.UTC,
)

/**
 * Updates an existing [com.mytuin.gardenplanner.domain.model.garden.Activity]
 * while preserving immutable `createdAt`, `gardenId`, `status`, and `dataOrigin`.
 * Appends a dated historical correction tag when material fields change or a reason is provided.
 */
class UpdateActivity
    @Inject
    constructor(
        private val repository: ActivityRepository,
        private val clock: Clock,
    ) {
        suspend operator fun invoke(input: UpdateActivityInput) {
            validateInput(input)
            val existing =
                repository.getActivity(input.id)
                    ?: throw NotFoundError("Activity", input.id)
            val updatedNotes =
                appendHistoricalCorrectionNote(
                    baseNotes = input.notes,
                    correctedAtMillis = clock.nowMillis(),
                    priorSummary = buildPriorSummary(existing, input),
                    reason = input.correctionReason,
                    zoneId = input.zoneId,
                )
            repository.update(
                existing.copy(
                    activityType = input.activityType,
                    occurredAt = input.occurredAt,
                    areaId = input.areaId,
                    growingSpaceId = input.growingSpaceId,
                    spatialObjectId = input.spatialObjectId,
                    plantInstanceId = input.plantInstanceId,
                    planId = input.planId,
                    quantity = input.quantity,
                    unit = input.unit,
                    detail = input.detail,
                    notes = updatedNotes,
                ),
            )
        }

        private fun validateInput(input: UpdateActivityInput) {
            if ((input.quantity == null) != (input.unit == null)) {
                throw ValidationError(
                    field = "quantity",
                    reason = "Quantity and unit must both be set or both be null",
                )
            }
            if (input.quantity != null && (!input.quantity.isFinite() || input.quantity <= 0.0)) {
                throw ValidationError(
                    field = "quantity",
                    reason = "Quantity must be greater than zero",
                )
            }
        }

        private fun buildPriorSummary(
            existing: com.mytuin.gardenplanner.domain.model.garden.Activity,
            input: UpdateActivityInput,
        ): String? {
            val materialChanged =
                existing.activityType != input.activityType ||
                    existing.occurredAt != input.occurredAt ||
                    existing.detail != input.detail ||
                    existing.quantity != input.quantity ||
                    existing.unit != input.unit ||
                    existing.growingSpaceId != input.growingSpaceId ||
                    existing.plantInstanceId != input.plantInstanceId
            if (!materialChanged) return null
            return buildString {
                append(existing.activityType.id)
                append(" on ")
                append(existing.occurredAt.toLocalDate(input.zoneId))
                if (existing.quantity != null && existing.unit != null) {
                    append(" (${existing.quantity} ${existing.unit.id})")
                }
            }
        }
    }
