package com.mytuin.gardenplanner.domain.reminders

import com.mytuin.gardenplanner.domain.display.DisplayPreferences
import com.mytuin.gardenplanner.domain.display.ReminderFrequency
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.InboxItem
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.inbox.CreateInboxItem
import com.mytuin.gardenplanner.domain.usecases.inbox.RefreshInboxItems
import com.mytuin.gardenplanner.domain.usecases.inbox.UpdateInboxItemStatus
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemRelatedEntityType
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemStatus
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.testdoubles.FakeActiveGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeDisplayPreferencesRepository
import com.mytuin.gardenplanner.testdoubles.FakeExperimentRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import com.mytuin.gardenplanner.testdoubles.FakeInboxItemRepository
import com.mytuin.gardenplanner.testdoubles.FakeMeasurementRepository
import com.mytuin.gardenplanner.testdoubles.FakeObservationRepository
import com.mytuin.gardenplanner.testdoubles.FakePlanRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceHistoryRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantRepository
import com.mytuin.gardenplanner.testdoubles.FakeProblemRepository
import com.mytuin.gardenplanner.testdoubles.FakeReminderNotifier
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EvaluateReminderCandidatesTest {
    private val evaluator = EvaluateReminderCandidates()
    private val garden =
        Garden(
            id = "garden-1",
            name = "Backyard Patch",
            description = null,
            countryCode = "ZA",
            region = null,
            locality = null,
            latitude = null,
            longitude = null,
            timezone = "UTC",
            hemisphere = Hemisphere.SOUTHERN,
            status = RecordStatus.ACTIVE,
            createdAt = 1_000L,
            updatedAt = 1_000L,
        )

    @Test
    fun quietHours_handlesMidnightWraparoundAndDisabledStates() {
        val prefs =
            DisplayPreferences.DEFAULTS.copy(
                quietHoursEnabled = true,
                quietHoursStartHour = 21,
                quietHoursEndHour = 7,
            )
        val nightLate = ZonedDateTime.of(2026, 5, 10, 22, 30, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()
        val earlyMorning = ZonedDateTime.of(2026, 5, 11, 5, 15, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()
        val midday = ZonedDateTime.of(2026, 5, 11, 12, 0, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()

        assertTrue(evaluator.isWithinQuietHours(nightLate, ZoneOffset.UTC, prefs))
        assertTrue(evaluator.isWithinQuietHours(earlyMorning, ZoneOffset.UTC, prefs))
        assertFalse(evaluator.isWithinQuietHours(midday, ZoneOffset.UTC, prefs))
        assertFalse(evaluator.isWithinQuietHours(nightLate, ZoneOffset.UTC, prefs.copy(quietHoursEnabled = false)))
        assertFalse(evaluator.isWithinQuietHours(midday, ZoneOffset.UTC, prefs.copy(quietHoursStartHour = 10, quietHoursEndHour = 10)))
    }

    @Test
    fun cooldown_respectsConfiguredCadenceInterval() {
        val dayMillis = 24L * 60L * 60L * 1000L
        val lastSent = 1_700_000_000_000L
        val prefsThreeDay =
            DisplayPreferences.DEFAULTS.copy(
                reminderFrequency = ReminderFrequency.EVERY_THREE_DAYS,
                lastReminderSentAtMillis = lastSent,
            )

        assertTrue(evaluator.isCooldownActive(lastSent + dayMillis, prefsThreeDay))
        assertFalse(evaluator.isCooldownActive(lastSent + 3 * dayMillis, prefsThreeDay))
        assertFalse(evaluator.isCooldownActive(lastSent + dayMillis, prefsThreeDay.copy(lastReminderSentAtMillis = null)))
    }

    @Test
    fun evaluate_scoresAndCapsTopThreePlusOverflow() {
        val now = 1_700_000_000_000L
        val items =
            listOf(
                sampleItem(
                    id = "low-1",
                    type = InboxItemType.KNOWLEDGE,
                    priority = PlanningPriority.LOW,
                    createdAt = now,
                ),
                sampleItem(
                    id = "high-1",
                    type = InboxItemType.ACTION,
                    priority = PlanningPriority.HIGH,
                    dueAt = now + 60_000L,
                    createdAt = now,
                ),
                sampleItem(
                    id = "high-2",
                    type = InboxItemType.WARNING,
                    priority = PlanningPriority.HIGH,
                    createdAt = now - 10_000L,
                ),
                sampleItem(
                    id = "crit-1",
                    type = InboxItemType.WARNING,
                    priority = PlanningPriority.CRITICAL,
                    createdAt = now - 20_000L,
                ),
            )

        val plan = evaluator.evaluate(garden, items, emptyMap(), DisplayPreferences.DEFAULTS, now)

        assertEquals(listOf("crit-1", "high-1", "high-2"), plan.candidates.map { it.inboxItemId })
        assertEquals(4, plan.totalEligibleCount)
        assertEquals(1, plan.overflowCount)
        assertEquals(3, plan.updatedNotifiedSignatures.size)
    }

    @Test
    fun evaluate_respectsMutesCategoryTogglesAndDeduplication() {
        val now = 1_700_000_000_000L
        val itemMuted =
            sampleItem(
                id = "muted-1",
                type = InboxItemType.WARNING,
                priority = PlanningPriority.CRITICAL,
                mutedUntil = now + 50_000L,
            )
        val itemDisabledCategory =
            sampleItem(
                id = "cat-off",
                type = InboxItemType.EXPERIMENT,
                priority = PlanningPriority.HIGH,
            )
        val itemMutedSpace =
            sampleItem(
                id = "space-muted",
                type = InboxItemType.ACTION,
                priority = PlanningPriority.HIGH,
            )
        val eligibleItem =
            sampleItem(
                id = "ok-1",
                type = InboxItemType.ACTION,
                priority = PlanningPriority.NORMAL,
            )
        val prefs =
            DisplayPreferences.DEFAULTS.copy(
                mutedInboxSpaceIds = setOf("space-1"),
                disabledReminderCategories = setOf(InboxItemType.EXPERIMENT.id),
            )

        val firstPlan =
            evaluator.evaluate(
                garden = garden,
                items = listOf(itemMuted, itemDisabledCategory, itemMutedSpace, eligibleItem),
                spaceIdByItemId = mapOf("space-muted" to "space-1"),
                preferences = prefs,
                nowMillis = now,
            )
        assertEquals(listOf("ok-1"), firstPlan.candidates.map { it.inboxItemId })

        val secondPlan =
            evaluator.evaluate(
                garden = garden,
                items = listOf(eligibleItem),
                spaceIdByItemId = emptyMap(),
                preferences = prefs.copy(notifiedItemSignatures = firstPlan.updatedNotifiedSignatures),
                nowMillis = now + 10_000L,
            )
        assertTrue(secondPlan.candidates.isEmpty())

        val upgradedPlan =
            evaluator.evaluate(
                garden = garden,
                items = listOf(eligibleItem.copy(priority = PlanningPriority.CRITICAL, updatedAt = now + 20_000L)),
                spaceIdByItemId = emptyMap(),
                preferences = prefs.copy(notifiedItemSignatures = firstPlan.updatedNotifiedSignatures),
                nowMillis = now + 20_000L,
            )
        assertEquals(listOf("ok-1"), upgradedPlan.candidates.map { it.inboxItemId })
    }

    @Test
    fun evaluate_resolvesDeepLinkTargets() {
        val now = 1_700_000_000_000L
        val items =
            listOf(
                sampleItem(
                    id = "loc",
                    type = InboxItemType.INFORMATION_REQUEST,
                    priority = PlanningPriority.HIGH,
                    entityId = RefreshInboxItems.RULE_GARDEN_LOCATION,
                ),
                sampleItem(
                    id = "soil",
                    type = InboxItemType.INFORMATION_REQUEST,
                    priority = PlanningPriority.NORMAL,
                    entityId = RefreshInboxItems.spaceConditionsRuleId("bed-7"),
                ),
                sampleItem(
                    id = "prob",
                    type = InboxItemType.WARNING,
                    priority = PlanningPriority.CRITICAL,
                    entityType = InboxItemRelatedEntityType.PROBLEM,
                    entityId = "prob-9",
                ),
            )

        val plan =
            evaluator.evaluate(
                garden = garden,
                items = items,
                spaceIdByItemId = mapOf("prob" to "bed-9"),
                preferences = DisplayPreferences.DEFAULTS,
                nowMillis = now,
            )
        val targetsById = plan.candidates.associate { it.inboxItemId to it.routeTarget }
        assertEquals(ReminderRouteTarget.GardenDetail("garden-1"), targetsById["loc"])
        assertEquals(ReminderRouteTarget.SoilDialog("bed-7"), targetsById["soil"])
        assertEquals(ReminderRouteTarget.SpaceDetail("bed-9"), targetsById["prob"])
    }

    @Test
    fun runReminderCheck_enforcesGatesAndPersistsDelivery() =
        runTest {
            val midday = ZonedDateTime.of(2026, 5, 11, 12, 0, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()
            val clock = FakeClock(midday)
            val gardenRepo = FakeGardenRepository().apply { insert(garden.copy(countryCode = null)) }
            val activeGardenRepo = FakeActiveGardenRepository(garden.id)
            val inboxRepo = FakeInboxItemRepository()
            val problemRepo = FakeProblemRepository()
            val displayPrefsRepo =
                FakeDisplayPreferencesRepository(
                    DisplayPreferences.DEFAULTS.copy(remindersEnabled = false, quietHoursEnabled = true),
                )
            val notifier = FakeReminderNotifier(canPost = true)
            val refreshInbox =
                RefreshInboxItems(
                    gardenRepository = gardenRepo,
                    growingSpaceRepository = FakeGrowingSpaceRepository(),
                    plantInstanceRepository = FakePlantInstanceRepository(),
                    plantInstanceHistoryRepository = FakePlantInstanceHistoryRepository(),
                    plantRepository = FakePlantRepository(),
                    observationRepository = FakeObservationRepository(),
                    measurementRepository = FakeMeasurementRepository(),
                    soilRecordRepository =
                        com.mytuin.gardenplanner.testdoubles
                            .FakeSoilRecordRepository(),
                    planRepository = FakePlanRepository(),
                    problemRepository = problemRepo,
                    experimentRepository = FakeExperimentRepository(),
                    inboxItemRepository = inboxRepo,
                    createInboxItem = CreateInboxItem(inboxRepo, FakeIdGenerator(), clock),
                    updateInboxItemStatus = UpdateInboxItemStatus(inboxRepo, clock),
                    clock = clock,
                )
            val useCase =
                RunReminderCheckUseCase(
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, activeGardenRepo),
                    refreshInboxItems = refreshInbox,
                    inboxItemRepository = inboxRepo,
                    problemRepository = problemRepo,
                    displayPreferencesRepository = displayPrefsRepo,
                    evaluator = evaluator,
                    notifier = notifier,
                    clock = clock,
                )

            assertEquals(ReminderRunOutcome.SKIPPED_DISABLED, useCase().outcome)

            displayPrefsRepo.setRemindersEnabled(true)
            notifier.canPost = false
            assertEquals(ReminderRunOutcome.SKIPPED_NO_PERMISSION, useCase().outcome)

            notifier.canPost = true
            val delivered = useCase()
            assertEquals(ReminderRunOutcome.DELIVERED, delivered.outcome)
            assertEquals(1, delivered.sentCount)
            assertEquals(1, notifier.deliveredPlans.size)
            assertEquals(midday, displayPrefsRepo.preferences.first().lastReminderSentAtMillis)
            assertTrue(
                displayPrefsRepo.preferences
                    .first()
                    .notifiedItemSignatures
                    .isNotEmpty(),
            )

            assertEquals(ReminderRunOutcome.SKIPPED_COOLDOWN, useCase().outcome)
        }

    @Test
    fun runReminderCheck_doesNotRecordDeliveryWhenNotifierFailsOrDeniesPermissionOrPostsZero() =
        runTest {
            val midday = ZonedDateTime.of(2026, 5, 11, 12, 0, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()
            val clock = FakeClock(midday)
            val gardenRepo = FakeGardenRepository().apply { insert(garden.copy(countryCode = null)) }
            val activeGardenRepo = FakeActiveGardenRepository(garden.id)
            val inboxRepo = FakeInboxItemRepository()
            val problemRepo = FakeProblemRepository()
            val displayPrefsRepo = FakeDisplayPreferencesRepository(DisplayPreferences.DEFAULTS.copy(remindersEnabled = true))
            val notifier = FakeReminderNotifier(canPost = true)
            val refreshInbox =
                RefreshInboxItems(
                    gardenRepository = gardenRepo,
                    growingSpaceRepository = FakeGrowingSpaceRepository(),
                    plantInstanceRepository = FakePlantInstanceRepository(),
                    plantInstanceHistoryRepository = FakePlantInstanceHistoryRepository(),
                    plantRepository = FakePlantRepository(),
                    observationRepository = FakeObservationRepository(),
                    measurementRepository = FakeMeasurementRepository(),
                    soilRecordRepository =
                        com.mytuin.gardenplanner.testdoubles
                            .FakeSoilRecordRepository(),
                    planRepository = FakePlanRepository(),
                    problemRepository = problemRepo,
                    experimentRepository = FakeExperimentRepository(),
                    inboxItemRepository = inboxRepo,
                    createInboxItem = CreateInboxItem(inboxRepo, FakeIdGenerator(), clock),
                    updateInboxItemStatus = UpdateInboxItemStatus(inboxRepo, clock),
                    clock = clock,
                )
            val useCase =
                RunReminderCheckUseCase(
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, activeGardenRepo),
                    refreshInboxItems = refreshInbox,
                    inboxItemRepository = inboxRepo,
                    problemRepository = problemRepo,
                    displayPreferencesRepository = displayPrefsRepo,
                    evaluator = evaluator,
                    notifier = notifier,
                    clock = clock,
                )

            notifier.forcedResult = ReminderPostResult.Failed("SecurityException")
            val failed = useCase()
            assertEquals(ReminderRunOutcome.FAILED, failed.outcome)
            assertEquals(null, displayPrefsRepo.preferences.first().lastReminderSentAtMillis)
            assertTrue(
                displayPrefsRepo.preferences
                    .first()
                    .notifiedItemSignatures
                    .isEmpty(),
            )

            notifier.forcedResult = ReminderPostResult.SkippedPermissionDenied
            val deniedAfterGate = useCase()
            assertEquals(ReminderRunOutcome.SKIPPED_NO_PERMISSION, deniedAfterGate.outcome)
            assertEquals(null, displayPrefsRepo.preferences.first().lastReminderSentAtMillis)
            assertTrue(
                displayPrefsRepo.preferences
                    .first()
                    .notifiedItemSignatures
                    .isEmpty(),
            )

            notifier.forcedResult = ReminderPostResult.Posted(deliveredCount = 0)
            val postedZero = useCase()
            assertEquals(ReminderRunOutcome.SKIPPED_NO_CANDIDATES, postedZero.outcome)
            assertEquals(null, displayPrefsRepo.preferences.first().lastReminderSentAtMillis)

            notifier.forcedResult = null
            val retriedSuccess = useCase()
            assertEquals(ReminderRunOutcome.DELIVERED, retriedSuccess.outcome)
            assertEquals(midday, displayPrefsRepo.preferences.first().lastReminderSentAtMillis)
            assertTrue(
                displayPrefsRepo.preferences
                    .first()
                    .notifiedItemSignatures
                    .isNotEmpty(),
            )
        }

    @Test
    fun evaluate_leavesBlankTitleAndBodyEmptyForPlatformLocalization() {
        val now = 1_700_000_000_000L
        val blankItem =
            sampleItem(
                id = "blank-1",
                type = InboxItemType.WARNING,
                priority = PlanningPriority.HIGH,
            ).copy(title = "   ", description = null)

        val plan = evaluator.evaluate(garden, listOf(blankItem), emptyMap(), DisplayPreferences.DEFAULTS, now)
        val candidate = plan.candidates.single()
        assertEquals("", candidate.title)
        assertEquals("", candidate.body)
        assertEquals(InboxItemType.WARNING, candidate.itemType)
    }

    private fun sampleItem(
        id: String,
        type: InboxItemType,
        priority: PlanningPriority,
        createdAt: Long = 1_700_000_000_000L,
        dueAt: Long? = null,
        mutedUntil: Long? = null,
        entityType: InboxItemRelatedEntityType? = null,
        entityId: String? = null,
    ): InboxItem =
        InboxItem(
            id = id,
            gardenId = garden.id,
            itemType = type,
            priority = priority,
            status = InboxItemStatus.PENDING,
            createdAt = createdAt,
            updatedAt = createdAt,
            title = "Title $id",
            description = "Description $id",
            relatedEntityType = entityType,
            relatedEntityId = entityId,
            dueAt = dueAt,
            mutedUntil = mutedUntil,
        )
}
