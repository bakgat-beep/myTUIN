package com.mytuin.gardenplanner.domain.usecases.plan

import com.mytuin.gardenplanner.domain.database.TransactionRunner
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.repository.PlanRepository
import com.mytuin.gardenplanner.domain.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import javax.inject.Inject

/**
 * Skips the current occurrence of a recurring plan by advancing its planned dates
 * to the next scheduled date and incrementing skippedOccurrenceCount, leaving the
 * recurring series intact.
 */
class SkipPlanOccurrence
    @Inject
    constructor(
        private val repository: PlanRepository,
        private val transactionRunner: TransactionRunner,
        private val clock: Clock,
    ) {
        suspend operator fun invoke(
            planId: String,
            zoneId: ZoneId = ZoneOffset.UTC,
        ): LocalDate? =
            transactionRunner.runInTransaction {
                val now = clock.nowMillis()
                val plan = repository.getPlan(planId) ?: return@runInTransaction null
                val recurrence = plan.recurrence ?: return@runInTransaction null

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
                repository.update(
                    plan.copy(
                        plannedStart = nextStart,
                        plannedEnd = nextEnd,
                        skippedOccurrenceCount = plan.skippedOccurrenceCount + 1,
                        updatedAt = now,
                    ),
                )
                nextStart.date
            }
    }
