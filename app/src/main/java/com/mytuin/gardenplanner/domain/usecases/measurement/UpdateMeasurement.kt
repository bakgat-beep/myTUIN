package com.mytuin.gardenplanner.domain.usecases.measurement

import com.mytuin.gardenplanner.domain.error.NotFoundError
import com.mytuin.gardenplanner.domain.error.ValidationError
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.repository.MeasurementRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.usecases.appendHistoricalCorrectionNote
import com.mytuin.gardenplanner.domain.usecases.toIsoString
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import java.time.ZoneId
import java.time.ZoneOffset
import javax.inject.Inject

data class UpdateMeasurementInput(
    val id: String,
    val property: MeasurementProperty,
    val value: Double,
    val unit: QuantityUnit,
    val measuredAt: KnownDate,
    val confidence: Confidence,
    val areaId: String?,
    val growingSpaceId: String?,
    val spatialObjectId: String?,
    val plantInstanceId: String?,
    val notes: String?,
    val correctionReason: String? = null,
    val sourceId: String? = null,
    val preserveExistingSourceId: Boolean = true,
    val zoneId: ZoneId = ZoneOffset.UTC,
)

class UpdateMeasurement
    @Inject
    constructor(
        private val repository: MeasurementRepository,
        private val clock: Clock,
    ) {
        suspend operator fun invoke(input: UpdateMeasurementInput) {
            if (!input.value.isFinite()) {
                throw ValidationError(
                    field = "value",
                    reason = "Measurement value must be a finite number",
                )
            }
            val existing =
                repository.getMeasurement(input.id)
                    ?: throw NotFoundError("Measurement", input.id)
            val resolvedSourceId =
                if (input.preserveExistingSourceId) {
                    existing.sourceId
                } else {
                    input.sourceId
                }
            val materialChanged =
                existing.property != input.property ||
                    existing.value != input.value ||
                    existing.unit != input.unit ||
                    existing.measuredAt != input.measuredAt ||
                    existing.confidence != input.confidence ||
                    existing.growingSpaceId != input.growingSpaceId ||
                    existing.plantInstanceId != input.plantInstanceId
            val priorSummary =
                if (materialChanged) {
                    "${existing.property.id} ${existing.value} ${existing.unit.id} on ${existing.measuredAt.toIsoString()}"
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
                    property = input.property,
                    value = input.value,
                    unit = input.unit,
                    measuredAt = input.measuredAt,
                    confidence = input.confidence,
                    areaId = input.areaId,
                    growingSpaceId = input.growingSpaceId,
                    spatialObjectId = input.spatialObjectId,
                    plantInstanceId = input.plantInstanceId,
                    sourceId = resolvedSourceId,
                    notes = updatedNotes,
                ),
            )
        }
    }
