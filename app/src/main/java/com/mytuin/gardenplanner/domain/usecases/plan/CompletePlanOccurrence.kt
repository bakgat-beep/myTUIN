package com.mytuin.gardenplanner.domain.usecases.plan

import com.mytuin.gardenplanner.domain.database.TransactionRunner
import com.mytuin.gardenplanner.domain.identifiers.IdGenerator
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlanTarget
import com.mytuin.gardenplanner.domain.repository.PlanRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import javax.inject.Inject
import kotlinx.coroutines.flow.firstOrNull

/**
 * Marks a Plan completed inside a transaction, and if the Plan has a structured
 * recurrence cadence, schedules the next occurrence with copies of its targets.
 *
 * Returns the newly created follow-up plan ID if a recurring occurrence was generated.
 */
class CompletePlanOccurrence
    @Inject
    constructor(
        private val repository: PlanRepository,
        private val transactionRunner: TransactionRunner,
        private val idGenerator: IdGenerator,
        private val clock: Clock,
    ) {
        suspend operator fun invoke(
            planId: String,
            targets: List<PlanTarget>? = null,
            zoneId: ZoneId = ZoneOffset.UTC,
        ): String? =
            transactionRunner.runInTransaction {
                val now = clock.nowMillis()
                val plan = repository.getPlan(planId) ?: return@runInTransaction null
                val resolvedTargets = targets ?: repository.observeTargetsForPlan(planId).firstOrNull().orEmpty()
                repository.updateStatus(planId, PlanningStatus.COMPLETED, now)

                val recurrence = plan.recurrence ?: return@runInTransaction null
                if (plan.status == PlanningStatus.COMPLETED) return@runInTransaction null

                val baseStart =
                    plan.plannedStart?.date
                        ?: Instant.ofEpochMilli(now).atZone(zoneId).toLocalDate()
                val nextStart =
                    KnownDate(
                        date = recurrence.nextDate(baseStart, plan.recurrenceIntervalDays, plan.recurrenceDaysOfWeek),
                        time = plan.plannedStart?.time,
                    )
                val nextEnd =
                    plan.plannedEnd?.let { end ->
                        KnownDate(
                            date = recurrence.nextDate(end.date, plan.recurrenceIntervalDays, plan.recurrenceDaysOfWeek),
                            time = end.time,
                        )
                    }
                val nextId = idGenerator.newPlanId()
                repository.insert(
                    Plan(
                        id = nextId,
                        gardenId = plan.gardenId,
                        planType = plan.planType,
                        status = PlanningStatus.PLANNED,
                        recordStatus = RecordStatus.ACTIVE,
                        createdAt = now,
                        updatedAt = now,
                        plannedStart = nextStart,
                        plannedEnd = nextEnd,
                        quantity = plan.quantity,
                        unit = plan.unit,
                        priority = plan.priority,
                        notes = plan.notes,
                        recurrence = recurrence,
                        recurrenceIntervalDays = plan.recurrenceIntervalDays,
                        recurrenceDaysOfWeek = plan.recurrenceDaysOfWeek,
                        skippedOccurrenceCount = 0,
                    ),
                )
                resolvedTargets.forEach { target ->
                    repository.addTarget(
                        planId = nextId,
                        targetType = target.targetType,
                        targetId = target.targetId,
                        notes = target.notes,
                    )
                }
                nextId
            }
    }
