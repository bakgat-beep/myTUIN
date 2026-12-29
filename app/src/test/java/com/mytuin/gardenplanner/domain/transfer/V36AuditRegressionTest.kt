package com.mytuin.gardenplanner.domain.transfer

import com.mytuin.gardenplanner.domain.display.ReminderTimeSlot
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.usecases.plan.UpdatePlan
import com.mytuin.gardenplanner.domain.usecases.plan.UpdatePlanInput
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.PlanRecurrence
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.platform.notifications.WorkManagerReminderScheduler
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakePlanRepository
import com.mytuin.gardenplanner.ui.calendar.PlantingCalendarViewModel
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V36AuditRegressionTest {
    @Test
    fun reminder_time_slot_initial_delay_targets_next_occurrence() {
        val nowMorning = ZonedDateTime.of(2026, 4, 10, 6, 30, 0, 0, ZoneOffset.UTC)
        assertEquals(0L, WorkManagerReminderScheduler.computeInitialDelayMillis(nowMorning, ReminderTimeSlot.ANY_TIME))
        assertEquals(
            Duration.ofMinutes(30).toMillis(),
            WorkManagerReminderScheduler.computeInitialDelayMillis(nowMorning, ReminderTimeSlot.MORNING),
        )

        val afterEvening = ZonedDateTime.of(2026, 4, 10, 19, 0, 0, 0, ZoneOffset.UTC)
        assertEquals(
            Duration.ofHours(23).toMillis(),
            WorkManagerReminderScheduler.computeInitialDelayMillis(afterEvening, ReminderTimeSlot.EVENING),
        )
    }

    @Test
    fun update_plan_preserves_flexible_recurrence_and_clears_when_cadence_changes() =
        runTest {
            val repo = FakePlanRepository()
            val clock = FakeClock(2_000L)
            val existing =
                Plan(
                    id = "p1",
                    gardenId = "g1",
                    planType = ActivityType.WATERING,
                    status = PlanningStatus.PLANNED,
                    createdAt = 1_000L,
                    updatedAt = 1_000L,
                    plannedStart = KnownDate(LocalDate.of(2026, 4, 10)),
                    plannedEnd = null,
                    quantity = null,
                    unit = null,
                    priority = PlanningPriority.NORMAL,
                    recurrence = PlanRecurrence.EVERY_N_DAYS,
                    notes = "Water herbs",
                    recordStatus = RecordStatus.ACTIVE,
                    recurrenceIntervalDays = 5,
                    recurrenceDaysOfWeek = null,
                    skippedOccurrenceCount = 2,
                )
            repo.insert(existing)
            val updatePlan = UpdatePlan(repo, clock)

            // Updating notes without re-specifying interval preserves existing 5-day interval
            updatePlan(
                UpdatePlanInput(
                    id = "p1",
                    planType = ActivityType.WATERING,
                    status = PlanningStatus.PLANNED,
                    plannedStart = KnownDate(LocalDate.of(2026, 4, 10)),
                    plannedEnd = null,
                    quantity = null,
                    unit = null,
                    priority = PlanningPriority.NORMAL,
                    recurrence = PlanRecurrence.EVERY_N_DAYS,
                    notes = "Water herbs well",
                    recurrenceIntervalDays = null,
                    recurrenceDaysOfWeek = null,
                ),
            )
            val preserved = repo.getPlan("p1")!!
            assertEquals(5, preserved.recurrenceIntervalDays)
            assertEquals(2, preserved.skippedOccurrenceCount)

            // Switching to SPECIFIC_WEEKDAYS clears interval and keeps weekday bitmask
            updatePlan(
                UpdatePlanInput(
                    id = "p1",
                    planType = ActivityType.WATERING,
                    status = PlanningStatus.PLANNED,
                    plannedStart = KnownDate(LocalDate.of(2026, 4, 10)),
                    plannedEnd = null,
                    quantity = null,
                    unit = null,
                    priority = PlanningPriority.NORMAL,
                    recurrence = PlanRecurrence.SPECIFIC_WEEKDAYS,
                    notes = "Water Mon/Thu",
                    recurrenceIntervalDays = 5,
                    recurrenceDaysOfWeek = 0b0001001,
                ),
            )
            val switched = repo.getPlan("p1")!!
            assertNull(switched.recurrenceIntervalDays)
            assertEquals(0b0001001, switched.recurrenceDaysOfWeek)
        }

    @Test
    fun frost_profile_validation_checks_pairs_and_calendar_days() {
        assertTrue(PlantingCalendarViewModel.isValidFrostProfile(null, null, null, null))
        assertTrue(PlantingCalendarViewModel.isValidFrostProfile(9, 15, 5, 1))
        assertTrue(PlantingCalendarViewModel.isValidFrostProfile(2, 29, null, null))
        assertFalse(PlantingCalendarViewModel.isValidFrostProfile(2, 30, null, null))
        assertFalse(PlantingCalendarViewModel.isValidFrostProfile(9, null, null, null))
        assertFalse(PlantingCalendarViewModel.isValidFrostProfile(null, 10, 5, 1))
        assertFalse(PlantingCalendarViewModel.isValidFrostProfile(13, 1, null, null))
    }

    @Test
    fun backup_serializer_and_parser_round_trip_frost_profile_and_flexible_recurrence() {
        val garden =
            Garden(
                id = "g1",
                name = "Homestead",
                description = null,
                countryCode = null,
                region = null,
                locality = null,
                latitude = null,
                longitude = null,
                timezone = null,
                hemisphere = Hemisphere.SOUTHERN,
                status = RecordStatus.ACTIVE,
                createdAt = 100L,
                updatedAt = 200L,
                lastSpringFrostMonth = 9,
                lastSpringFrostDay = 20,
                firstAutumnFrostMonth = 5,
                firstAutumnFrostDay = 10,
                hardinessZone = "9b",
                frostDatesUserConfirmed = true,
            )
        val plan =
            Plan(
                id = "p1",
                gardenId = "g1",
                planType = ActivityType.WATERING,
                status = PlanningStatus.PLANNED,
                createdAt = 100L,
                updatedAt = 200L,
                plannedStart = KnownDate(LocalDate.of(2026, 4, 10)),
                plannedEnd = null,
                quantity = null,
                unit = null,
                priority = PlanningPriority.NORMAL,
                recurrence = PlanRecurrence.EVERY_N_DAYS,
                notes = "Deep water",
                recordStatus = RecordStatus.ACTIVE,
                recurrenceIntervalDays = 4,
                recurrenceDaysOfWeek = null,
                skippedOccurrenceCount = 3,
            )
        val bundle =
            GardenBackupBundle(
                isComplete = false,
                exportedAt = 500L,
                includedSections = setOf(BackupSection.PLANS_AND_DECISIONS),
                warningNote = null,
                garden = garden,
                preferences = emptyList(),
                plantPreferences = emptyList(),
                areas = emptyList(),
                growingSpaces = emptyList(),
                spatialObjects = emptyList(),
                plantInstances = emptyList(),
                soilRecords = emptyList(),
                measurements = emptyList(),
                observations = emptyList(),
                activities = emptyList(),
                harvests = emptyList(),
                harvestLosses = emptyList(),
                problems = emptyList(),
                plans = listOf(plan),
                planTargets = emptyList(),
                recommendations = emptyList(),
                recommendationFactors = emptyList(),
                recommendationEvidence = emptyList(),
                userDecisions = emptyList(),
                inboxItems = emptyList(),
                experiments = emptyList(),
            )

        val json = GardenBackupSerializer.serialize(bundle)
        val parsed = GardenBackupParser.parse(json)
        assertTrue("Unexpected errors: ${parsed.issues}", parsed.issues.none { it.severity == IssueSeverity.ERROR })
        val roundTripped = parsed.bundle!!
        assertEquals(9, roundTripped.garden.lastSpringFrostMonth)
        assertEquals(20, roundTripped.garden.lastSpringFrostDay)
        assertEquals(5, roundTripped.garden.firstAutumnFrostMonth)
        assertEquals(10, roundTripped.garden.firstAutumnFrostDay)
        assertEquals("9b", roundTripped.garden.hardinessZone)
        assertTrue(roundTripped.garden.frostDatesUserConfirmed)

        val rtPlan = roundTripped.plans.single()
        assertEquals(4, rtPlan.recurrenceIntervalDays)
        assertNull(rtPlan.recurrenceDaysOfWeek)
        assertEquals(3, rtPlan.skippedOccurrenceCount)
    }
}
