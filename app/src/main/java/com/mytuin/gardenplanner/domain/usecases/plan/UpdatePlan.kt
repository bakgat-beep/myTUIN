package com.mytuin.gardenplanner.domain.usecases.plan

import com.mytuin.gardenplanner.domain.error.NotFoundError
import com.mytuin.gardenplanner.domain.error.ValidationError
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.repository.PlanRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.PlanRecurrence
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import javax.inject.Inject

data class UpdatePlanInput(
    val id: String,
    val planType: ActivityType,
    val status: PlanningStatus,
    val plannedStart: KnownDate?,
    val plannedEnd: KnownDate?,
    val quantity: Double?,
    val unit: QuantityUnit?,
    val priority: PlanningPriority?,
    val recurrence: PlanRecurrence?,
    val notes: String?,
    val recurrenceIntervalDays: Int? = null,
    val recurrenceDaysOfWeek: Int? = null,
)

class UpdatePlan
    @Inject
    constructor(
        private val repository: PlanRepository,
        private val clock: Clock,
    ) {
        suspend operator fun invoke(input: UpdatePlanInput) {
            validateInput(input)
            val existing =
                repository.getPlan(input.id)
                    ?: throw NotFoundError("Plan", input.id)
            val resolvedIntervalDays =
                if (input.recurrence == PlanRecurrence.EVERY_N_DAYS) {
                    (input.recurrenceIntervalDays ?: existing.recurrenceIntervalDays ?: PlanRecurrence.DEFAULT_INTERVAL_DAYS)
                        .coerceIn(1, PlanRecurrence.MAX_INTERVAL_DAYS)
                } else {
                    null
                }
            val resolvedDaysMask =
                if (input.recurrence == PlanRecurrence.SPECIFIC_WEEKDAYS) {
                    input.recurrenceDaysOfWeek ?: existing.recurrenceDaysOfWeek
                } else {
                    null
                }
            repository.update(
                existing.copy(
                    planType = input.planType,
                    status = input.status,
                    updatedAt = clock.nowMillis(),
                    plannedStart = input.plannedStart,
                    plannedEnd = input.plannedEnd,
                    quantity = input.quantity,
                    unit = input.unit,
                    priority = input.priority,
                    recurrence = input.recurrence,
                    recurrenceIntervalDays = resolvedIntervalDays,
                    recurrenceDaysOfWeek = resolvedDaysMask,
                    notes = input.notes,
                ),
            )
        }

        private fun validateInput(input: UpdatePlanInput) {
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
            if (input.plannedStart != null && input.plannedEnd != null && input.plannedEnd.date.isBefore(input.plannedStart.date)) {
                throw ValidationError(
                    field = "plannedEnd",
                    reason = "Planned end date must not be before planned start date",
                )
            }
        }
    }
