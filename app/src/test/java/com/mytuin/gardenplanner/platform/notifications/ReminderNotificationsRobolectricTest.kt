package com.mytuin.gardenplanner.platform.notifications

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.mytuin.gardenplanner.domain.display.DisplayPreferences
import com.mytuin.gardenplanner.domain.display.ReminderFrequency
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.reminders.EvaluateReminderCandidates
import com.mytuin.gardenplanner.domain.reminders.ReminderCandidate
import com.mytuin.gardenplanner.domain.reminders.ReminderPlan
import com.mytuin.gardenplanner.domain.reminders.ReminderPostResult
import com.mytuin.gardenplanner.domain.reminders.ReminderRouteTarget
import com.mytuin.gardenplanner.domain.reminders.RunReminderCheckUseCase
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.inbox.CreateInboxItem
import com.mytuin.gardenplanner.domain.usecases.inbox.RefreshInboxItems
import com.mytuin.gardenplanner.domain.usecases.inbox.UpdateInboxItemStatus
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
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
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class ReminderNotificationsRobolectricTest {
    private val appContext: Application = ApplicationProvider.getApplicationContext()

    @Test
    fun androidReminderNotifier_postsGroupedNotificationsAndCancelsAll() {
        Shadows.shadowOf(appContext).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val notifier = AndroidReminderNotifier(appContext)
        assertTrue(notifier.canPostNotifications())

        val plan =
            ReminderPlan(
                candidates =
                    listOf(
                        ReminderCandidate(
                            inboxItemId = "item-1",
                            signature = "sig-1",
                            itemType = InboxItemType.WARNING,
                            priority = PlanningPriority.CRITICAL,
                            title = "Overdue: Water Tomatoes",
                            body = "Bed A needs watering today",
                            routeTarget = ReminderRouteTarget.Planner,
                            score = 450,
                        ),
                        ReminderCandidate(
                            inboxItemId = "item-2",
                            signature = "sig-2",
                            itemType = InboxItemType.INFORMATION_REQUEST,
                            priority = PlanningPriority.NORMAL,
                            title = "Record soil pH",
                            body = "Add light & soil data for Bed B",
                            routeTarget = ReminderRouteTarget.SoilDialog("bed-b"),
                            score = 220,
                        ),
                    ),
                totalEligibleCount = 4,
                overflowCount = 2,
                updatedNotifiedSignatures = setOf("sig-1", "sig-2"),
            )

        val notificationManager = appContext.getSystemService(NotificationManager::class.java)
        Shadows.shadowOf(notificationManager).setNotificationsEnabled(false)
        assertEquals(
            ReminderPostResult.SkippedPermissionDenied,
            notifier.notify(gardenName = "Home Patch", plan = plan),
        )
        Shadows.shadowOf(notificationManager).setNotificationsEnabled(true)

        assertEquals(
            ReminderPostResult.SkippedNoCandidates,
            notifier.notify(
                gardenName = "Home Patch",
                plan = plan.copy(candidates = emptyList(), totalEligibleCount = 0, overflowCount = 0),
            ),
        )

        val postedResult = notifier.notify(gardenName = "Home Patch", plan = plan)
        assertEquals(ReminderPostResult.Posted(deliveredCount = 2), postedResult)

        val posted = Shadows.shadowOf(notificationManager).allNotifications
        assertEquals(3, posted.size)
        assertTrue(posted.any { it.flags and Notification.FLAG_GROUP_SUMMARY != 0 })
        assertTrue(posted.all { it.group == ReminderChannels.GROUP_KEY })
        assertTrue(posted.all { it.contentIntent != null })

        notifier.cancelAll()
        assertEquals(0, Shadows.shadowOf(notificationManager).allNotifications.size)
    }

    @Test
    @Config(sdk = [33])
    fun androidReminderNotifier_returnsSkippedPermissionDeniedWhenPostNotificationsMissingOnApi33() {
        Shadows.shadowOf(appContext).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val notifier = AndroidReminderNotifier(appContext)
        assertFalse(notifier.canPostNotifications())

        val plan =
            ReminderPlan(
                candidates =
                    listOf(
                        ReminderCandidate(
                            inboxItemId = "item-1",
                            signature = "sig-1",
                            itemType = InboxItemType.WARNING,
                            priority = PlanningPriority.CRITICAL,
                            title = "Water Tomatoes",
                            body = "Needs watering",
                            routeTarget = ReminderRouteTarget.Planner,
                            score = 450,
                        ),
                    ),
                totalEligibleCount = 1,
                overflowCount = 0,
                updatedNotifiedSignatures = setOf("sig-1"),
            )

        assertEquals(
            ReminderPostResult.SkippedPermissionDenied,
            notifier.notify(gardenName = "Home Patch", plan = plan),
        )
    }

    @Test
    fun reminderNotificationIntents_roundTripsAllRouteTargets() {
        val targets =
            listOf(
                ReminderRouteTarget.GardenDetail("garden-1"),
                ReminderRouteTarget.SpaceDetail("space-2"),
                ReminderRouteTarget.SoilDialog("space-3"),
                ReminderRouteTarget.SoilDialog(null),
                ReminderRouteTarget.Plants,
                ReminderRouteTarget.Planner,
                ReminderRouteTarget.Experiments,
                ReminderRouteTarget.Inbox,
            )

        targets.forEach { target ->
            val intent = ReminderNotificationIntents.createLaunchIntent(appContext, target)
            assertEquals(target, ReminderNotificationIntents.extractRouteTarget(intent))
        }
    }

    @Test
    fun workManagerReminderScheduler_enqueuesCancelsAndWorkerExecutes() =
        runTest {
            val midday = ZonedDateTime.of(2026, 5, 11, 12, 0, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()
            val clock = FakeClock(midday)
            val garden =
                Garden(
                    id = "garden-1",
                    name = "Patio",
                    description = null,
                    countryCode = null,
                    region = null,
                    locality = null,
                    latitude = null,
                    longitude = null,
                    timezone = "UTC",
                    hemisphere = Hemisphere.SOUTHERN,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                )
            val gardenRepo = FakeGardenRepository().apply { insert(garden) }
            val inboxRepo = FakeInboxItemRepository()
            val problemRepo = FakeProblemRepository()
            val fakeNotifier = FakeReminderNotifier(canPost = true)
            val displayPrefsRepo = FakeDisplayPreferencesRepository(DisplayPreferences.DEFAULTS.copy(remindersEnabled = true))
            val runCheck =
                RunReminderCheckUseCase(
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository(garden.id)),
                    refreshInboxItems =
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
                        ),
                    inboxItemRepository = inboxRepo,
                    problemRepository = problemRepo,
                    displayPreferencesRepository = displayPrefsRepo,
                    evaluator = EvaluateReminderCandidates(),
                    notifier = fakeNotifier,
                    clock = clock,
                )

            val factory =
                object : WorkerFactory() {
                    override fun createWorker(
                        appContext: Context,
                        workerClassName: String,
                        workerParameters: WorkerParameters,
                    ): ListenableWorker = GardenReminderWorker(appContext, workerParameters, runCheck)
                }

            val config =
                Configuration
                    .Builder()
                    .setExecutor(Executors.newSingleThreadExecutor())
                    .setWorkerFactory(factory)
                    .build()
            WorkManagerTestInitHelper.initializeTestWorkManager(appContext, config)

            val scheduler = WorkManagerReminderScheduler(appContext)
            val workManager = WorkManager.getInstance(appContext)

            scheduler.syncSchedule(enabled = true, frequency = ReminderFrequency.EVERY_THREE_DAYS)
            val scheduled =
                workManager
                    .getWorkInfosForUniqueWork(WorkManagerReminderScheduler.UNIQUE_PERIODIC_WORK_NAME)
                    .get()
            assertEquals(1, scheduled.size)
            assertFalse(scheduled.single().state.isFinished)

            scheduler.syncSchedule(enabled = false, frequency = ReminderFrequency.EVERY_THREE_DAYS)
            val cancelled =
                workManager
                    .getWorkInfosForUniqueWork(WorkManagerReminderScheduler.UNIQUE_PERIODIC_WORK_NAME)
                    .get()
            assertEquals(WorkInfo.State.CANCELLED, cancelled.single().state)

            val worker =
                TestListenableWorkerBuilder<GardenReminderWorker>(appContext)
                    .setWorkerFactory(factory)
                    .build()
            val result = worker.doWork()
            assertEquals(ListenableWorker.Result.success(), result)
            assertNotNull(fakeNotifier.deliveredPlans.singleOrNull())
        }

    @Test
    fun gardenReminderWorker_retriesAndSkipsRecordingDeliveryWhenNotifierFails() =
        runTest {
            val midday = ZonedDateTime.of(2026, 5, 11, 12, 0, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()
            val clock = FakeClock(midday)
            val garden =
                Garden(
                    id = "garden-1",
                    name = "Patio",
                    description = null,
                    countryCode = null,
                    region = null,
                    locality = null,
                    latitude = null,
                    longitude = null,
                    timezone = "UTC",
                    hemisphere = Hemisphere.SOUTHERN,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                )
            val gardenRepo = FakeGardenRepository().apply { insert(garden) }
            val inboxRepo = FakeInboxItemRepository()
            val problemRepo = FakeProblemRepository()
            val fakeNotifier =
                FakeReminderNotifier(
                    canPost = true,
                    forcedResult = ReminderPostResult.Failed("Permission revoked during post"),
                )
            val displayPrefsRepo = FakeDisplayPreferencesRepository(DisplayPreferences.DEFAULTS.copy(remindersEnabled = true))
            val runCheck =
                RunReminderCheckUseCase(
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository(garden.id)),
                    refreshInboxItems =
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
                        ),
                    inboxItemRepository = inboxRepo,
                    problemRepository = problemRepo,
                    displayPreferencesRepository = displayPrefsRepo,
                    evaluator = EvaluateReminderCandidates(),
                    notifier = fakeNotifier,
                    clock = clock,
                )
            val factory =
                object : WorkerFactory() {
                    override fun createWorker(
                        appContext: Context,
                        workerClassName: String,
                        workerParameters: WorkerParameters,
                    ): ListenableWorker = GardenReminderWorker(appContext, workerParameters, runCheck)
                }
            val worker =
                TestListenableWorkerBuilder<GardenReminderWorker>(appContext)
                    .setWorkerFactory(factory)
                    .build()

            val result = worker.doWork()
            assertEquals(ListenableWorker.Result.retry(), result)
            assertEquals(null, displayPrefsRepo.preferences.first().lastReminderSentAtMillis)
            assertTrue(
                displayPrefsRepo.preferences
                    .first()
                    .notifiedItemSignatures
                    .isEmpty(),
            )
        }

    @Test
    fun gardenReminderWorker_returnsFailureAfterMaxRetryAttempts() =
        runTest {
            val midday = ZonedDateTime.of(2026, 5, 11, 12, 0, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()
            val clock = FakeClock(midday)
            val garden =
                Garden(
                    id = "garden-1",
                    name = "Patio",
                    description = null,
                    countryCode = null,
                    region = null,
                    locality = null,
                    latitude = null,
                    longitude = null,
                    timezone = "UTC",
                    hemisphere = Hemisphere.SOUTHERN,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                )
            val gardenRepo = FakeGardenRepository().apply { insert(garden) }
            val inboxRepo = FakeInboxItemRepository()
            val problemRepo = FakeProblemRepository()
            val fakeNotifier =
                FakeReminderNotifier(
                    canPost = true,
                    forcedResult = ReminderPostResult.Failed("Permission revoked during post"),
                )
            val displayPrefsRepo = FakeDisplayPreferencesRepository(DisplayPreferences.DEFAULTS.copy(remindersEnabled = true))
            val runCheck =
                RunReminderCheckUseCase(
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository(garden.id)),
                    refreshInboxItems =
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
                        ),
                    inboxItemRepository = inboxRepo,
                    problemRepository = problemRepo,
                    displayPreferencesRepository = displayPrefsRepo,
                    evaluator = EvaluateReminderCandidates(),
                    notifier = fakeNotifier,
                    clock = clock,
                )
            val factory =
                object : WorkerFactory() {
                    override fun createWorker(
                        appContext: Context,
                        workerClassName: String,
                        workerParameters: WorkerParameters,
                    ): ListenableWorker = GardenReminderWorker(appContext, workerParameters, runCheck)
                }

            val secondAttemptWorker =
                TestListenableWorkerBuilder<GardenReminderWorker>(appContext)
                    .setWorkerFactory(factory)
                    .setRunAttemptCount(2)
                    .build()
            assertEquals(ListenableWorker.Result.retry(), secondAttemptWorker.doWork())

            val cappedAttemptWorker =
                TestListenableWorkerBuilder<GardenReminderWorker>(appContext)
                    .setWorkerFactory(factory)
                    .setRunAttemptCount(3)
                    .build()
            assertEquals(ListenableWorker.Result.failure(), cappedAttemptWorker.doWork())
        }
}
