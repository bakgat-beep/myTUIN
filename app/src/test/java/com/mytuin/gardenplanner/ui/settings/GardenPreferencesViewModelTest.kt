package com.mytuin.gardenplanner.ui.settings

import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.ReminderFrequency
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.reminders.EvaluateReminderCandidates
import com.mytuin.gardenplanner.domain.reminders.RunReminderCheckUseCase
import com.mytuin.gardenplanner.domain.model.weather.WeatherSnapshot
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.WeatherCacheRepository
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.inbox.CreateInboxItem
import com.mytuin.gardenplanner.domain.usecases.inbox.RefreshInboxItems
import com.mytuin.gardenplanner.domain.usecases.inbox.UpdateInboxItemStatus
import com.mytuin.gardenplanner.domain.vocabulary.GardenPlantPreferenceKind
import com.mytuin.gardenplanner.domain.vocabulary.GardenPreferenceKey
import com.mytuin.gardenplanner.domain.vocabulary.GardenPriority
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.testdoubles.FakeActiveGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeDisplayPreferencesRepository
import com.mytuin.gardenplanner.testdoubles.FakeExperimentRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenPreferenceRepository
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
import com.mytuin.gardenplanner.testdoubles.FakeReminderScheduler
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GardenPreferencesViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private lateinit var gardenRepo: FakeGardenRepository
    private lateinit var plantRepo: FakePlantRepository
    private lateinit var prefRepo: FakeGardenPreferenceRepository
    private lateinit var scheduler: FakeReminderScheduler
    private lateinit var notifier: FakeReminderNotifier
    private lateinit var clock: FakeClock

    @Before
    fun setUp() =
        runTest(testDispatcher) {
            Dispatchers.setMain(testDispatcher)
            val midday = ZonedDateTime.of(2026, 5, 11, 12, 0, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()
            clock = FakeClock(midday)
            gardenRepo = FakeGardenRepository()
            plantRepo = FakePlantRepository(initialPlants = listOf(samplePlant("plant_basil", "Basil")))
            prefRepo = FakeGardenPreferenceRepository()
            scheduler = FakeReminderScheduler()
            notifier = FakeReminderNotifier(canPost = true)

            gardenRepo.insert(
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
                    hemisphere = Hemisphere.NORTHERN,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1000L,
                    updatedAt = 1000L,
                ),
            )
        }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun setting_and_clearing_scalar_priority_and_plant_preferences_updates_uiState() =
        runTest(testDispatcher) {
            val displayPrefsRepo = FakeDisplayPreferencesRepository()
            val vm = createViewModel(gardenRepo, plantRepo, displayPrefsRepo)
            advanceUntilIdle()

            vm.setPriority(GardenPreferenceKey.WATER_CONSERVATION_PRIORITY, GardenPriority.HIGH)
            advanceUntilIdle()
            assertEquals(GardenPriority.HIGH, vm.uiState.value.scalarPriorities[GardenPreferenceKey.WATER_CONSERVATION_PRIORITY])

            vm.setPriority(GardenPreferenceKey.WATER_CONSERVATION_PRIORITY, null)
            advanceUntilIdle()
            assertNull(vm.uiState.value.scalarPriorities[GardenPreferenceKey.WATER_CONSERVATION_PRIORITY])

            vm.setPlantPreference("plant_basil", GardenPlantPreferenceKind.FAVOURITE)
            advanceUntilIdle()
            assertEquals(GardenPlantPreferenceKind.FAVOURITE, vm.uiState.value.plantPreferences["plant_basil"])

            vm.setPlantPreference("plant_basil", GardenPlantPreferenceKind.AVOID)
            advanceUntilIdle()
            assertEquals(GardenPlantPreferenceKind.AVOID, vm.uiState.value.plantPreferences["plant_basil"])
        }

    @Test
    fun display_preferences_work_without_garden_and_example_plants_are_filtered() =
        runTest(testDispatcher) {
            val emptyGardenRepo = FakeGardenRepository()
            val mixedPlantRepo =
                FakePlantRepository(
                    initialPlants =
                        listOf(
                            samplePlant("plant_example_a", "Example Plant A"),
                            samplePlant("plant_basil", "Basil"),
                        ),
                )
            val displayPrefsRepo = FakeDisplayPreferencesRepository()
            val vmNoGarden = createViewModel(emptyGardenRepo, mixedPlantRepo, displayPrefsRepo)
            advanceUntilIdle()

            assertNull(vmNoGarden.uiState.value.garden)
            vmNoGarden.setIncludeExperimentalRules(false)
            advanceUntilIdle()

            assertEquals(false, vmNoGarden.uiState.value.includeExperimentalRules)
            assertEquals(false, displayPrefsRepo.preferences.first().includeExperimentalRules)

            val vmWithGarden = createViewModel(gardenRepo, mixedPlantRepo, displayPrefsRepo)
            advanceUntilIdle()

            assertEquals(
                listOf("plant_basil"),
                vmWithGarden.uiState.value.plants
                    .map { it.id },
            )
        }

    @Test
    fun reminder_preferences_sync_scheduler_and_check_now_delivers() =
        runTest(testDispatcher) {
            val displayPrefsRepo = FakeDisplayPreferencesRepository()
            val vm = createViewModel(gardenRepo, plantRepo, displayPrefsRepo)
            advanceUntilIdle()

            vm.setRemindersEnabled(true)
            advanceUntilIdle()
            assertTrue(vm.uiState.value.remindersEnabled)
            assertEquals(listOf(true to ReminderFrequency.DAILY), scheduler.syncedSchedules)

            vm.setReminderFrequency(ReminderFrequency.WEEKLY)
            advanceUntilIdle()
            assertEquals(ReminderFrequency.WEEKLY, vm.uiState.value.reminderFrequency)
            assertEquals(true to ReminderFrequency.WEEKLY, scheduler.syncedSchedules.last())

            vm.setQuietHours(enabled = true, startHour = 20, endHour = 6)
            vm.toggleReminderCategory(InboxItemType.KNOWLEDGE)
            advanceUntilIdle()
            assertEquals(20, vm.uiState.value.quietHoursStartHour)
            assertEquals(6, vm.uiState.value.quietHoursEndHour)
            assertTrue(InboxItemType.KNOWLEDGE.id in vm.uiState.value.disabledReminderCategories)

            vm.checkRemindersNow()
            advanceUntilIdle()
            assertEquals(R.string.preferences_reminders_status_sent, vm.uiState.value.statusMessageRes)
            assertEquals(1, notifier.deliveredPlans.size)

            vm.setRemindersEnabled(false)
            advanceUntilIdle()
            assertEquals(1, notifier.cancelledCount)
            assertEquals(false to ReminderFrequency.WEEKLY, scheduler.syncedSchedules.last())
        }

    @Test
    fun checkRemindersNow_surfaces_failure_status_when_notifier_fails() =
        runTest(testDispatcher) {
            val displayPrefsRepo = FakeDisplayPreferencesRepository()
            val vm = createViewModel(gardenRepo, plantRepo, displayPrefsRepo)
            advanceUntilIdle()

            vm.setRemindersEnabled(true)
            notifier.forcedResult =
                com.mytuin.gardenplanner.domain.reminders.ReminderPostResult
                    .Failed("Post error")
            vm.checkRemindersNow()
            advanceUntilIdle()

            assertEquals(R.string.preferences_reminders_status_failed, vm.uiState.value.statusMessageRes)
            assertNull(displayPrefsRepo.preferences.first().lastReminderSentAtMillis)
        }

    @Test
    fun preference_write_failure_surfaces_localized_error_res_and_clearError_resets_it() =
        runTest(testDispatcher) {
            val failingPrefRepo =
                object : com.mytuin.gardenplanner.domain.repository.GardenPreferenceRepository by prefRepo {
                    override suspend fun setPreference(preference: com.mytuin.gardenplanner.domain.model.garden.GardenPreference) {
                        error("db unavailable")
                    }
                }
            val displayPrefsRepo = FakeDisplayPreferencesRepository()
            val inboxRepo = FakeInboxItemRepository()
            val problemRepo = FakeProblemRepository()
            val refreshInbox =
                RefreshInboxItems(
                    gardenRepository = gardenRepo,
                    growingSpaceRepository = FakeGrowingSpaceRepository(),
                    plantInstanceRepository = FakePlantInstanceRepository(),
                    plantInstanceHistoryRepository = FakePlantInstanceHistoryRepository(),
                    plantRepository = plantRepo,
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
            val vm =
                GardenPreferencesViewModel(
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    plantRepository = plantRepo,
                    preferenceRepository = failingPrefRepo,
                    displayPreferencesRepository = displayPrefsRepo,
                    reminderScheduler = scheduler,
                    reminderNotifier = notifier,
                    weatherCacheRepository = FakeWeatherCacheRepo(),
                    runReminderCheck =
                        RunReminderCheckUseCase(
                            observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                            refreshInboxItems = refreshInbox,
                            inboxItemRepository = inboxRepo,
                            problemRepository = problemRepo,
                            displayPreferencesRepository = displayPrefsRepo,
                            evaluator = EvaluateReminderCandidates(),
                            notifier = notifier,
                            clock = clock,
                        ),
                )
            advanceUntilIdle()

            vm.setPriority(GardenPreferenceKey.WATER_CONSERVATION_PRIORITY, GardenPriority.HIGH)
            advanceUntilIdle()
            assertEquals(R.string.preferences_error_update, vm.uiState.value.errorMessageRes)
            assertNull(vm.uiState.value.errorMessage)

            vm.clearError()
            assertNull(vm.uiState.value.errorMessageRes)
        }

    @Test
    fun checkRemindersNow_surfaces_disabled_status_when_reminders_turned_off() =
        runTest(testDispatcher) {
            val displayPrefsRepo = FakeDisplayPreferencesRepository()
            val vm = createViewModel(gardenRepo, plantRepo, displayPrefsRepo)
            advanceUntilIdle()

            vm.setRemindersEnabled(false)
            advanceUntilIdle()

            vm.checkRemindersNow()
            advanceUntilIdle()

            assertEquals(R.string.preferences_reminders_status_disabled, vm.uiState.value.statusMessageRes)
            assertEquals(0, notifier.deliveredPlans.size)
        }

    @Test
    fun toggleReminderCategory_concurrent_calls_preserve_both_updates() =
        runTest(testDispatcher) {
            val baseRepo = FakeDisplayPreferencesRepository()
            val writeGate = CompletableDeferred<Unit>()
            val gatedRepo =
                object : DisplayPreferencesRepository by baseRepo {
                    override suspend fun setDisabledReminderCategories(categories: Set<String>) {
                        writeGate.await()
                        baseRepo.setDisabledReminderCategories(categories)
                    }
                }
            val inboxRepo = FakeInboxItemRepository()
            val problemRepo = FakeProblemRepository()
            val refreshInbox =
                RefreshInboxItems(
                    gardenRepository = gardenRepo,
                    growingSpaceRepository = FakeGrowingSpaceRepository(),
                    plantInstanceRepository = FakePlantInstanceRepository(),
                    plantInstanceHistoryRepository = FakePlantInstanceHistoryRepository(),
                    plantRepository = plantRepo,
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
            val vm =
                GardenPreferencesViewModel(
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    plantRepository = plantRepo,
                    preferenceRepository = prefRepo,
                    displayPreferencesRepository = gatedRepo,
                    reminderScheduler = scheduler,
                    reminderNotifier = notifier,
                    weatherCacheRepository = FakeWeatherCacheRepo(),
                    runReminderCheck =
                        RunReminderCheckUseCase(
                            observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                            refreshInboxItems = refreshInbox,
                            inboxItemRepository = inboxRepo,
                            problemRepository = problemRepo,
                            displayPreferencesRepository = gatedRepo,
                            evaluator = EvaluateReminderCandidates(),
                            notifier = notifier,
                            clock = clock,
                        ),
                )
            advanceUntilIdle()

            vm.toggleReminderCategory(InboxItemType.KNOWLEDGE)
            vm.toggleReminderCategory(InboxItemType.WARNING)
            runCurrent()
            writeGate.complete(Unit)
            advanceUntilIdle()

            val disabled = baseRepo.preferences.first().disabledReminderCategories
            assertTrue(InboxItemType.KNOWLEDGE.id in disabled)
            assertTrue(InboxItemType.WARNING.id in disabled)
        }

    @Test
    fun checkRemindersNow_ignores_concurrent_calls_while_in_flight() =
        runTest(testDispatcher) {
            val baseRepo = FakeDisplayPreferencesRepository()
            val recordGate = CompletableDeferred<Unit>()
            val gatedRepo =
                object : DisplayPreferencesRepository by baseRepo {
                    override suspend fun recordReminderDelivery(
                        sentAtMillis: Long,
                        notifiedSignatures: Set<String>,
                    ) {
                        recordGate.await()
                        baseRepo.recordReminderDelivery(sentAtMillis, notifiedSignatures)
                    }
                }
            val inboxRepo = FakeInboxItemRepository()
            val problemRepo = FakeProblemRepository()
            val refreshInbox =
                RefreshInboxItems(
                    gardenRepository = gardenRepo,
                    growingSpaceRepository = FakeGrowingSpaceRepository(),
                    plantInstanceRepository = FakePlantInstanceRepository(),
                    plantInstanceHistoryRepository = FakePlantInstanceHistoryRepository(),
                    plantRepository = plantRepo,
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
            val vm =
                GardenPreferencesViewModel(
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    plantRepository = plantRepo,
                    preferenceRepository = prefRepo,
                    displayPreferencesRepository = gatedRepo,
                    reminderScheduler = scheduler,
                    reminderNotifier = notifier,
                    weatherCacheRepository = FakeWeatherCacheRepo(),
                    runReminderCheck =
                        RunReminderCheckUseCase(
                            observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                            refreshInboxItems = refreshInbox,
                            inboxItemRepository = inboxRepo,
                            problemRepository = problemRepo,
                            displayPreferencesRepository = gatedRepo,
                            evaluator = EvaluateReminderCandidates(),
                            notifier = notifier,
                            clock = clock,
                        ),
                )
            advanceUntilIdle()
            vm.setRemindersEnabled(true)
            advanceUntilIdle()

            vm.checkRemindersNow()
            runCurrent()
            assertTrue(vm.uiState.value.isCheckingReminders)

            // Re-entrant call while in flight must be ignored.
            vm.checkRemindersNow()
            recordGate.complete(Unit)
            advanceUntilIdle()

            assertFalse(vm.uiState.value.isCheckingReminders)
            assertEquals(1, notifier.deliveredPlans.size)
        }

    private fun createViewModel(
        targetGardenRepo: FakeGardenRepository,
        targetPlantRepo: FakePlantRepository,
        displayPrefsRepo: FakeDisplayPreferencesRepository,
    ): GardenPreferencesViewModel {
        val inboxRepo = FakeInboxItemRepository()
        val problemRepo = FakeProblemRepository()
        val refreshInbox =
            RefreshInboxItems(
                gardenRepository = targetGardenRepo,
                growingSpaceRepository = FakeGrowingSpaceRepository(),
                plantInstanceRepository = FakePlantInstanceRepository(),
                plantInstanceHistoryRepository = FakePlantInstanceHistoryRepository(),
                plantRepository = targetPlantRepo,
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
        val runReminderCheck =
            RunReminderCheckUseCase(
                observeActiveGarden = ObserveActiveGarden(targetGardenRepo, FakeActiveGardenRepository()),
                refreshInboxItems = refreshInbox,
                inboxItemRepository = inboxRepo,
                problemRepository = problemRepo,
                displayPreferencesRepository = displayPrefsRepo,
                evaluator = EvaluateReminderCandidates(),
                notifier = notifier,
                clock = clock,
            )
        return GardenPreferencesViewModel(
            observeActiveGarden = ObserveActiveGarden(targetGardenRepo, FakeActiveGardenRepository()),
            plantRepository = targetPlantRepo,
            preferenceRepository = prefRepo,
            displayPreferencesRepository = displayPrefsRepo,
            reminderScheduler = scheduler,
            reminderNotifier = notifier,
            runReminderCheck = runReminderCheck,
            weatherCacheRepository = FakeWeatherCacheRepo(),
        )
    }

    private fun samplePlant(
        id: String,
        name: String,
    ): Plant =
        Plant(
            id = id,
            canonicalName = name,
            scientificName = null,
            genus = null,
            species = null,
            family = null,
            lifecycle = null,
            description = null,
            status = RecordStatus.ACTIVE,
            createdAt = 1000L,
            updatedAt = 1000L,
            growthRate = null,
            supportRequirement = null,
            lightRequirement = null,
            shadeTolerance = null,
            temperatureClass = null,
            frostSensitivity = null,
            heatTolerance = null,
            droughtTolerance = null,
            salinityTolerance = null,
            waterloggingTolerance = null,
            maturity = null,
            maintenanceDemand = null,
            pollinationRequirement = null,
            containerSuitable = null,
            fertilityRequirement = null,
            toxicity = null,
        )

    private class FakeWeatherCacheRepo : WeatherCacheRepository {
        private val items = MutableStateFlow<Map<String, WeatherSnapshot>>(emptyMap())

        override fun observeForGarden(gardenId: String): Flow<WeatherSnapshot?> = items.map { it[gardenId] }

        override suspend fun getForGarden(gardenId: String): WeatherSnapshot? = items.value[gardenId]

        override suspend fun save(snapshot: WeatherSnapshot) {
            items.value = items.value + (snapshot.gardenId to snapshot)
        }

        override suspend fun deleteForGarden(gardenId: String) {
            items.value = items.value - gardenId
        }

        override suspend fun clearAll() {
            items.value = emptyMap()
        }
    }
}
