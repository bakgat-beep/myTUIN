package com.mytuin.gardenplanner.domain.usecases.observation

import com.mytuin.gardenplanner.domain.error.NotFoundError
import com.mytuin.gardenplanner.domain.repository.ObservationRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.usecases.appendHistoricalCorrectionNote
import com.mytuin.gardenplanner.domain.usecases.toLocalDate
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import java.time.ZoneId
import java.time.ZoneOffset
import javax.inject.Inject

data class UpdateObservationInput(
    val id: String,
    val observedAt: Long,
    val observationType: ObservationType,
    val confidence: Confidence,
    val areaId: String?,
    val growingSpaceId: String?,
    val spatialObjectId: String?,
    val plantInstanceId: String?,
    val structuredValues: String?,
    val notes: String?,
    val correctionReason: String? = null,
    val zoneId: ZoneId = ZoneOffset.UTC,
)

class UpdateObservation
    @Inject
    constructor(
        private val repository: ObservationRepository,
        private val clock: Clock,
    ) {
        suspend operator fun invoke(input: UpdateObservationInput) {
            val existing =
                repository.getObservation(input.id)
                    ?: throw NotFoundError("Observation", input.id)
            val materialChanged =
                existing.observedAt != input.observedAt ||
                    existing.observationType != input.observationType ||
                    existing.confidence != input.confidence ||
                    existing.growingSpaceId != input.growingSpaceId ||
                    existing.plantInstanceId != input.plantInstanceId ||
                    existing.structuredValues != input.structuredValues
            val priorSummary =
                if (materialChanged) {
                    "${existing.observationType.id} on ${existing.observedAt.toLocalDate(input.zoneId)}"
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
                    observedAt = input.observedAt,
                    observationType = input.observationType,
                    confidence = input.confidence,
                    areaId = input.areaId,
                    growingSpaceId = input.growingSpaceId,
                    spatialObjectId = input.spatialObjectId,
                    plantInstanceId = input.plantInstanceId,
                    structuredValues = input.structuredValues,
                    notes = updatedNotes,
                ),
            )
        }
    }
