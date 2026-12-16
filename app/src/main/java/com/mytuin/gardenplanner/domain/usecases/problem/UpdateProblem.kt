package com.mytuin.gardenplanner.domain.usecases.problem

import com.mytuin.gardenplanner.domain.error.NotFoundError
import com.mytuin.gardenplanner.domain.error.ValidationError
import com.mytuin.gardenplanner.domain.repository.ProblemRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemPriority
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import javax.inject.Inject

data class UpdateProblemInput(
    val id: String,
    val name: String,
    val problemType: ProblemCategory,
    val status: ProblemStatus,
    val severity: ProblemSeverity?,
    val confidence: Confidence?,
    val priority: ProblemPriority?,
    val description: String?,
    val growingSpaceId: String?,
    val plantInstanceId: String?,
    val notes: String?,
)

class UpdateProblem
    @Inject
    constructor(
        private val repository: ProblemRepository,
        private val clock: Clock,
    ) {
        suspend operator fun invoke(input: UpdateProblemInput) {
            val trimmedName = input.name.trim()
            if (trimmedName.isEmpty()) {
                throw ValidationError(
                    field = "name",
                    reason = "Problem name is required",
                )
            }
            val existing =
                repository.getProblem(input.id)
                    ?: throw NotFoundError("Problem", input.id)
            val now = clock.nowMillis()
            val nextResolvedAt =
                if (input.status == ProblemStatus.RESOLVED) {
                    existing.resolvedAt ?: now
                } else {
                    null
                }
            repository.update(
                existing.copy(
                    name = trimmedName,
                    problemType = input.problemType,
                    status = input.status,
                    updatedAt = now,
                    severity = input.severity,
                    confidence = input.confidence,
                    priority = input.priority,
                    description = input.description?.trim()?.ifBlank { null },
                    growingSpaceId = input.growingSpaceId,
                    plantInstanceId = input.plantInstanceId,
                    notes = input.notes?.trim()?.ifBlank { null },
                    resolvedAt = nextResolvedAt,
                ),
            )
        }
    }
