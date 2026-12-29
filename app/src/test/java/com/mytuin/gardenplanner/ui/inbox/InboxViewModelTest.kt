package com.mytuin.gardenplanner.ui.inbox

import androidx.lifecycle.SavedStateHandle
import com.mytuin.gardenplanner.domain.identifiers.IdGenerator
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.NewGardenLocation
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.PlantInstanceHistory
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantMultiValue
import com.mytuin.gardenplanner.domain.model.plant.PlantRelationship
import com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.inbox.CreateInboxItem
import com.mytuin.gardenplanner.domain.usecases.inbox.MuteInboxItem
import com.mytuin.gardenplanner.domain.usecases.inbox.RefreshInboxItems
import com.mytuin.gardenplanner.domain.usecases.inbox.UpdateInboxItemStatus
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentStatus
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemRelatedEntityType
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemStatus
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemType
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus
import com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantRelationshipType
import com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind
import com.mytuin.gardenplanner.domain.vocabulary.ProblemCategory
import com.mytuin.gardenplanner.domain.vocabulary.ProblemPriority
import com.mytuin.gardenplanner.domain.vocabulary.ProblemSeverity
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.Season
import com.mytuin.gardenplanner.testdoubles.FakeActiveGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeDisplayPreferencesRepository
import com.mytuin.gardenplanner.testdoubles.FakeExperimentRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeInboxItemRepository
import com.mytuin.gardenplanner.testdoubles.FakeMeasurementRepository
import com.mytuin.gardenplanner.testdoubles.FakeObservationRepository
import com.mytuin.gardenplanner.testdoubles.FakePlanRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceHistoryRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantRepository
import com.mytuin.gardenplanner.testdoubles.FakeProblemRepository
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class InboxViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private val clock = FakeClock(1_700_000_000_000L)
    private val seq = AtomicInteger(1)
    private val idGen =
        object : IdGenerator {
            private fun next(p: String) = "${p}_${seq.incrementAndGet()}"

            override fun newGardenId() = next("g")

            override fun newGrowingSpaceId() = next("gs")

            override fun newGrowingSpaceHistoryId() = next("gsh")

            override fun newAreaId() = next("a")

            override fun newSpatialObjectId() = next("so")

            override fun newSpatialObjectHistoryId() = next("soh")

            override fun newPlantInstanceId() = next("pi")

            override fun newPlantInstanceHistoryId() = next("pih")

            override fun newActivityId() = next("ac")

            override fun newObservationId() = next("ob")

            override fun newMeasurementId() = next("me")

            override fun newHarvestId() = next("ha")

            override fun newHarvestLossId() = next("hl")

            override fun newProblemId() = next("pr")

            override fun newPlanId() = next("pl")

            override fun newSourceId() = next("sr")

            override fun newSoilRecordId() = next("so")

            override fun newRecommendationId() = next("re")

            override fun newRecommendationFactorId() = next("rf")

            override fun newRecommendationEvidenceId() = next("rev")

            override fun newUserDecisionId() = next("ud")

            override fun newExperimentId() = next("ex")

            override fun newInboxItemId() = next("inb")

            override fun newPlantId() = next("plnt")

            override fun newPlantAliasId() = next("pa")

            override fun newCultivarId() = next("cv")
        }

    private lateinit var gardenRepo: FakeGardenRepository
    private lateinit var spaceRepo: FakeGrowingSpaceRepository
    private lateinit var inboxRepo: FakeInboxItemRepository
    private lateinit var measurementRepo: FakeMeasurementRepository
    private lateinit var planRepo: FakePlanRepository
    private lateinit var problemRepo: FakeProblemRepository
    private lateinit var experimentRepo: FakeExperimentRepository
    private lateinit var plantInstanceRepo: FakePlantInstanceRepository
    private lateinit var plantInstanceHistoryRepo: FakePlantInstanceHistoryRepository
    private lateinit var plantRepo: FakePlantRepository
    private lateinit var prefsRepo: FakeDisplayPreferencesRepository

    @Before
    fun setUp() =
        runTest(testDispatcher) {
            Dispatchers.setMain(testDispatcher)
            gardenRepo = FakeGardenRepository()
            spaceRepo = FakeGrowingSpaceRepository()
            inboxRepo = FakeInboxItemRepository()
            measurementRepo = FakeMeasurementRepository()
            planRepo = FakePlanRepository()
            problemRepo = FakeProblemRepository()
            experimentRepo = FakeExperimentRepository()
            plantInstanceRepo = FakePlantInstanceRepository()
            plantInstanceHistoryRepo = FakePlantInstanceHistoryRepository()
            plantRepo = FakePlantRepository()
            prefsRepo = FakeDisplayPreferencesRepository()

            gardenRepo.insert(
                Garden(
                    id = "garden-1",
                    name = "Test Garden",
                    description = null,
                    countryCode = null,
                    region = null,
                    locality = null,
                    latitude = null,
                    longitude = null,
                    timezone = null,
                    hemisphere = Hemisphere.UNKNOWN,
                    status = RecordStatus.DRAFT,
                    createdAt = 1000L,
                    updatedAt = 1000L,
                ),
            )
            spaceRepo.insert(
                GrowingSpace(
                    id = "space-1",
                    gardenId = "garden-1",
                    name = "North Bed",
                    spaceType = GrowingSpaceType.RAISED_BED,
                    status = RecordStatus.ACTIVE,
                    geometry = null,
                    lengthMetres = 2.0,
                    widthMetres = 1.0,
                    heightMetres = null,
                    diameterMetres = null,
                    areaSquareMetres = 2.0,
                    volumeCubicMetres = null,
                    description = null,
                    areaId = null,
                    notes = null,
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
    fun refresh_is_idempotent_and_auto_resolves_when_location_is_added() =
        runTest(testDispatcher) {
            val vm = buildViewModel(buildRefresher())
            advanceUntilIdle()

            val initialActive = vm.uiState.value.activeItems
            assertTrue(initialActive.any { it.relatedEntityId == RefreshInboxItems.RULE_GARDEN_LOCATION })
            val initialCount = inboxRepo.snapshot().size

            vm.refresh()
            advanceUntilIdle()
            assertEquals(initialCount, inboxRepo.snapshot().size)

            gardenRepo.updateLocation(
                id = "garden-1",
                location =
                    NewGardenLocation(
                        countryCode = "NL",
                        region = null,
                        locality = null,
                        latitude = null,
                        longitude = null,
                        timezone = null,
                        hemisphere = Hemisphere.NORTHERN,
                    ),
                updatedAt = clock.nowMillis(),
            )
            vm.refresh()
            advanceUntilIdle()

            val locationItem = inboxRepo.snapshot().first { it.relatedEntityId == RefreshInboxItems.RULE_GARDEN_LOCATION }
            assertEquals(InboxItemStatus.COMPLETED, locationItem.status)
        }

    @Test
    fun mute_unmute_and_dismiss_reopen_move_items_between_tabs() =
        runTest(testDispatcher) {
            val vm = buildViewModel(buildRefresher())
            advanceUntilIdle()

            val item =
                vm.uiState.value.activeItems
                    .first()
            vm.muteDays(item.id, 7)
            advanceUntilIdle()

            assertEquals(1, vm.uiState.value.mutedItems.size)
            assertTrue(
                vm.uiState.value.mutedItems
                    .single()
                    .mutedUntil != null,
            )

            vm.unmute(item.id)
            advanceUntilIdle()
            assertEquals(0, vm.uiState.value.mutedItems.size)
            assertNull(inboxRepo.getInboxItem(item.id)?.mutedUntil)

            vm.dismiss(item.id)
            advanceUntilIdle()
            assertEquals(
                InboxItemStatus.DISMISSED,
                vm.uiState.value.historyItems
                    .single { it.id == item.id }
                    .status,
            )
        }

    @Test
    fun muteUntilEpochMillis_and_mutePermanently_move_items_to_muted_tab() =
        runTest(testDispatcher) {
            val vm = buildViewModel(buildRefresher())
            advanceUntilIdle()

            val first =
                vm.uiState.value.activeItems
                    .first()
            val targetUntil = clock.nowMillis() + 14L * 24L * 60L * 60L * 1000L
            vm.muteUntilEpochMillis(first.id, targetUntil)
            advanceUntilIdle()

            assertEquals(targetUntil, inboxRepo.getInboxItem(first.id)?.mutedUntil)

            val second =
                vm.uiState.value.activeItems
                    .first()
            vm.mutePermanently(second.id)
            advanceUntilIdle()

            val permMuted = inboxRepo.getInboxItem(second.id)?.mutedUntil ?: 0L
            assertTrue(permMuted > clock.nowMillis() + 50L * 365L * 24L * 60L * 60L * 1000L)
        }

    @Test
    fun refresh_retriggers_dismissed_item_only_when_context_updates() =
        runTest(testDispatcher) {
            val vm = buildViewModel(buildRefresher())
            advanceUntilIdle()

            val locationItem =
                vm.uiState.value.activeItems
                    .first { it.relatedEntityId == RefreshInboxItems.RULE_GARDEN_LOCATION }
            vm.dismiss(locationItem.id)
            advanceUntilIdle()

            vm.refresh()
            advanceUntilIdle()
            assertTrue(
                vm.uiState.value.activeItems
                    .none { it.relatedEntityId == RefreshInboxItems.RULE_GARDEN_LOCATION },
            )

            clock.nowMillisValue += 10_000L
            gardenRepo.updateDetails("garden-1", "Test Garden", "Updated", updatedAt = clock.nowMillis())
            vm.refresh()
            advanceUntilIdle()
            assertTrue(
                vm.uiState.value.activeItems
                    .any { it.relatedEntityId == RefreshInboxItems.RULE_GARDEN_LOCATION },
            )

            val pendingCount =
                vm.uiState.value.activeItems
                    .count { it.relatedEntityId == RefreshInboxItems.RULE_GARDEN_LOCATION }
            vm.refresh()
            advanceUntilIdle()
            assertEquals(
                pendingCount,
                vm.uiState.value.activeItems
                    .count { it.relatedEntityId == RefreshInboxItems.RULE_GARDEN_LOCATION },
            )
        }

    @Test
    fun mutations_on_missing_item_capture_error_and_clearError_resets_it() =
        runTest(testDispatcher) {
            val vm = buildViewModel(buildRefresher())
            advanceUntilIdle()

            vm.complete("missing-item")
            advanceUntilIdle()
            assertNotNull(vm.uiState.value.errorMessage)

            vm.clearError()
            assertNull(vm.uiState.value.errorMessage)

            vm.muteDays("missing-item", 7)
            advanceUntilIdle()
            assertNotNull(vm.uiState.value.errorMessage)
        }

    @Test
    fun new_triggers_create_and_auto_complete_overdue_plan_window_problem_and_experiment() =
        runTest(testDispatcher) {
            // Nov 2023 in FakeClock (1_700_000_000_000L is Nov 14, 2023 UTC) -> month = 11, nextMonth = 12
            val today =
                Instant
                    .ofEpochMilli(clock.nowMillis())
                    .atZone(ZoneOffset.UTC)
                    .toLocalDate()
            gardenRepo.updateLocation(
                id = "garden-1",
                location = NewGardenLocation("NL", null, null, null, null, null, Hemisphere.NORTHERN),
                updatedAt = clock.nowMillis(),
            )
            planRepo.insert(
                Plan(
                    id = "plan-late",
                    gardenId = "garden-1",
                    planType = ActivityType.PLANTING,
                    status = PlanningStatus.SCHEDULED,
                    recordStatus = RecordStatus.ACTIVE,
                    createdAt = 1000L,
                    updatedAt = 1000L,
                    plannedStart = KnownDate(today.minusDays(10)),
                    plannedEnd = null,
                    quantity = null,
                    unit = null,
                    priority = PlanningPriority.NORMAL,
                    notes = "Garlic planting",
                ),
            )
            plantRepo =
                FakePlantRepository(
                    initialPlants = listOf(samplePlant("p-garlic", "Garlic")),
                    initialTemporalFacts =
                        listOf(
                            PlantTemporalFact(
                                plantId = "p-garlic",
                                factKind = PlantTemporalFactKind.PLANTING_PERIOD,
                                startMonth = 12,
                                startDay = null,
                                endMonth = 1,
                                endDay = null,
                                season = Season.WINTER,
                                hemisphere = Hemisphere.NORTHERN,
                                geographicScope = null,
                                notes = null,
                            ),
                        ),
                )
            plantInstanceRepo.insert(
                PlantInstance(
                    id = "pi-garlic",
                    gardenId = "garden-1",
                    plantId = "p-garlic",
                    status = RecordStatus.ACTIVE,
                    cultivarId = null,
                    growingSpaceId = "space-1",
                    spatialObjectId = null,
                    name = "Garlic row",
                    quantity = 10,
                    plannedDate = null,
                    plantedDate = null,
                    expectedEndDate = null,
                    removedDate = null,
                    plantingStock = null,
                    lifecycle = PlantInstanceLifecycle.PLANNED,
                    geometry = null,
                    notes = null,
                    createdAt = 1000L,
                    updatedAt = 1000L,
                ),
            )
            problemRepo.insert(
                Problem(
                    id = "prob-severe",
                    gardenId = "garden-1",
                    name = "Late blight",
                    problemType = ProblemCategory.DISEASE,
                    status = ProblemStatus.ACTIVE,
                    createdAt = 1000L,
                    updatedAt = 1000L,
                    severity = ProblemSeverity.CRITICAL,
                    confidence = null,
                    recordStatus = RecordStatus.ACTIVE,
                    description = "Fast spreading",
                    areaId = null,
                    growingSpaceId = "space-1",
                    plantInstanceId = null,
                    notes = null,
                    priority = ProblemPriority.URGENT,
                ),
            )
            experimentRepo.insert(
                Experiment(
                    id = "exp-stalled",
                    gardenId = "garden-1",
                    name = "Mulch moisture test",
                    question = "Does bark retain moisture?",
                    status = ExperimentStatus.ACTIVE,
                    createdAt = 1000L,
                    updatedAt = clock.nowMillis() - 20L * 24L * 60L * 60L * 1000L,
                    hypothesis = null,
                    startDate = null,
                    endDate = null,
                    notes = null,
                ),
            )

            val vm = buildViewModel(buildRefresher())
            advanceUntilIdle()

            val active = vm.uiState.value.activeItems
            assertTrue(
                active.any {
                    it.relatedEntityId == RefreshInboxItems.planOverdueRuleId("plan-late") &&
                        it.priority == PlanningPriority.CRITICAL
                },
            )
            assertTrue(active.any { it.relatedEntityId == RefreshInboxItems.plantingWindowRuleId("p-garlic", 12) })
            assertTrue(active.any { it.relatedEntityType == InboxItemRelatedEntityType.PROBLEM && it.relatedEntityId == "prob-severe" })
            assertTrue(active.any { it.relatedEntityType == InboxItemRelatedEntityType.EXPERIMENT && it.relatedEntityId == "exp-stalled" })

            // Resolve problem and complete plan + experiment -> items auto-complete on refresh
            planRepo.updateStatus("plan-late", PlanningStatus.COMPLETED, clock.nowMillis())
            problemRepo.updateStatus("prob-severe", ProblemStatus.RESOLVED, clock.nowMillis())
            experimentRepo.updateStatus("exp-stalled", ExperimentStatus.COMPLETED, clock.nowMillis())
            vm.refresh()
            advanceUntilIdle()

            val remaining = vm.uiState.value.activeItems
            assertTrue(remaining.none { it.relatedEntityId == RefreshInboxItems.planOverdueRuleId("plan-late") })
            assertTrue(remaining.none { it.relatedEntityId == "prob-severe" })
            assertTrue(remaining.none { it.relatedEntityId == "exp-stalled" })
        }

    @Test
    fun muteCategory_and_muteSpace_filter_active_items_and_unmute_restores_them() =
        runTest(testDispatcher) {
            val vm = buildViewModel(buildRefresher())
            advanceUntilIdle()

            val infoCount =
                vm.uiState.value.activeItems
                    .count { it.itemType == InboxItemType.INFORMATION_REQUEST }
            assertTrue(infoCount >= 2)

            vm.muteCategory(InboxItemType.INFORMATION_REQUEST)
            advanceUntilIdle()
            assertTrue(
                vm.uiState.value.activeItems
                    .none { it.itemType == InboxItemType.INFORMATION_REQUEST },
            )
            assertTrue(InboxItemType.INFORMATION_REQUEST.id in vm.uiState.value.mutedCategoryIds)

            vm.unmuteCategory(InboxItemType.INFORMATION_REQUEST.id)
            advanceUntilIdle()
            assertEquals(
                infoCount,
                vm.uiState.value.activeItems
                    .count { it.itemType == InboxItemType.INFORMATION_REQUEST },
            )

            vm.muteSpace("space-1")
            advanceUntilIdle()
            assertTrue(
                vm.uiState.value.activeItems
                    .none { vm.uiState.value.itemSpaceIds[it.id] == "space-1" },
            )
            assertTrue("space-1" in vm.uiState.value.mutedSpaceIds)

            vm.unmuteSpace("space-1")
            advanceUntilIdle()
            assertTrue(
                vm.uiState.value.activeItems
                    .any { vm.uiState.value.itemSpaceIds[it.id] == "space-1" },
            )
        }

    @Test
    fun rotationGroup_companionConflict_and_readySpaceOpportunity_trigger_and_autoComplete() =
        runTest(testDispatcher) {
            gardenRepo.updateLocation(
                id = "garden-1",
                location = NewGardenLocation("NL", null, null, null, null, null, Hemisphere.NORTHERN),
                updatedAt = clock.nowMillis(),
            )
            spaceRepo.insert(
                GrowingSpace(
                    id = "space-empty",
                    gardenId = "garden-1",
                    name = "South Measured Bed",
                    spaceType = GrowingSpaceType.RAISED_BED,
                    status = RecordStatus.ACTIVE,
                    geometry = null,
                    lengthMetres = 2.0,
                    widthMetres = 1.0,
                    heightMetres = null,
                    diameterMetres = null,
                    areaSquareMetres = 2.0,
                    volumeCubicMetres = null,
                    description = null,
                    areaId = null,
                    notes = null,
                    createdAt = 1000L,
                    updatedAt = 1000L,
                ),
            )
            measurementRepo.insert(
                Measurement(
                    id = "meas-ready",
                    gardenId = "garden-1",
                    property = MeasurementProperty.PH,
                    value = 6.5,
                    unit = QuantityUnit.PH,
                    measuredAt = KnownDate(Instant.ofEpochMilli(clock.nowMillis()).atZone(ZoneOffset.UTC).toLocalDate()),
                    confidence = Confidence.HIGH,
                    createdAt = clock.nowMillis(),
                    areaId = null,
                    growingSpaceId = "space-empty",
                    spatialObjectId = null,
                    plantInstanceId = null,
                    sourceId = null,
                    notes = null,
                ),
            )
            plantRepo =
                FakePlantRepository(
                    initialPlants =
                        listOf(
                            samplePlant("p-tomato", "Tomato").copy(family = "Solanaceae"),
                            samplePlant("p-potato", "Potato").copy(family = "Solanaceae"),
                            samplePlant("p-fennel", "Fennel").copy(family = "Apiaceae"),
                        ),
                    initialMultiValues =
                        listOf(
                            PlantMultiValue.Rotation("p-tomato", "rot_solanaceae", notes = null),
                            PlantMultiValue.Rotation("p-potato", "rot_solanaceae", notes = null),
                        ),
                    initialRelationships =
                        listOf(
                            PlantRelationship("p-tomato", "p-fennel", PlantRelationshipType.AVOID, "Allelopathic", null, null, null, null),
                        ),
                )
            plantInstanceRepo.insert(
                PlantInstance(
                    id = "pi-old-pot",
                    gardenId = "garden-1",
                    plantId = "p-potato",
                    status = RecordStatus.ACTIVE,
                    cultivarId = null,
                    growingSpaceId = "space-1",
                    spatialObjectId = null,
                    name = null,
                    quantity = 2,
                    plannedDate = null,
                    plantedDate =
                        KnownDate(
                            Instant
                                .ofEpochMilli(clock.nowMillis())
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                                .minusMonths(4),
                        ),
                    expectedEndDate = null,
                    removedDate = null,
                    plantingStock = null,
                    lifecycle = PlantInstanceLifecycle.COMPLETED,
                    geometry = null,
                    notes = null,
                    createdAt = 1000L,
                    updatedAt = 1000L,
                ),
            )
            plantInstanceRepo.insert(
                PlantInstance(
                    id = "pi-cur-tom",
                    gardenId = "garden-1",
                    plantId = "p-tomato",
                    status = RecordStatus.ACTIVE,
                    cultivarId = null,
                    growingSpaceId = "space-1",
                    spatialObjectId = null,
                    name = null,
                    quantity = 2,
                    plannedDate = null,
                    plantedDate = null,
                    expectedEndDate = null,
                    removedDate = null,
                    plantingStock = null,
                    lifecycle = PlantInstanceLifecycle.PLANTED,
                    geometry = null,
                    notes = null,
                    createdAt = 1000L,
                    updatedAt = 1000L,
                ),
            )
            plantInstanceRepo.insert(
                PlantInstance(
                    id = "pi-cur-fennel",
                    gardenId = "garden-1",
                    plantId = "p-fennel",
                    status = RecordStatus.ACTIVE,
                    cultivarId = null,
                    growingSpaceId = "space-1",
                    spatialObjectId = null,
                    name = null,
                    quantity = 1,
                    plannedDate = null,
                    plantedDate = null,
                    expectedEndDate = null,
                    removedDate = null,
                    plantingStock = null,
                    lifecycle = PlantInstanceLifecycle.PLANTED,
                    geometry = null,
                    notes = null,
                    createdAt = 1000L,
                    updatedAt = 1000L,
                ),
            )

            val vm = buildViewModel(buildRefresher())
            advanceUntilIdle()

            val active = vm.uiState.value.activeItems
            assertTrue(active.any { it.relatedEntityId == RefreshInboxItems.rotationRuleId("space-1", "Solanaceae") })
            assertTrue(
                active.any {
                    it.relatedEntityId == RefreshInboxItems.companionConflictRuleId("space-1", "p-fennel", "p-tomato") &&
                        it.itemType == InboxItemType.WARNING
                },
            )
            assertTrue(
                active.any {
                    it.relatedEntityId == RefreshInboxItems.spaceOpportunityRuleId("space-empty") &&
                        it.itemType == InboxItemType.ACTION
                },
            )

            // Harvest fennel & plant into South Measured Bed -> conflict and opportunity auto-complete
            plantInstanceRepo.updateLifecycle("pi-cur-fennel", PlantInstanceLifecycle.HARVESTED, clock.nowMillis())
            plantInstanceRepo.insert(
                PlantInstance(
                    id = "pi-south",
                    gardenId = "garden-1",
                    plantId = "p-tomato",
                    status = RecordStatus.ACTIVE,
                    cultivarId = null,
                    growingSpaceId = "space-empty",
                    spatialObjectId = null,
                    name = null,
                    quantity = 1,
                    plannedDate = null,
                    plantedDate = null,
                    expectedEndDate = null,
                    removedDate = null,
                    plantingStock = null,
                    lifecycle = PlantInstanceLifecycle.PLANNED,
                    geometry = null,
                    notes = null,
                    createdAt = 1000L,
                    updatedAt = 1000L,
                ),
            )
            vm.refresh()
            advanceUntilIdle()

            val remaining = vm.uiState.value.activeItems
            assertTrue(remaining.none { it.relatedEntityId?.startsWith(RefreshInboxItems.PREFIX_COMPANION_CONFLICT) == true })
            assertTrue(remaining.none { it.relatedEntityId == RefreshInboxItems.spaceOpportunityRuleId("space-empty") })
        }

    @Test
    fun `rotation scanner detects failed instances moved history and multiple overlapping keys`() =
        runTest(testDispatcher) {
            val tomato = samplePlant("p-tom", "Tomato").copy(family = "Solanaceae")
            val oldPotato = samplePlant("p-pot", "Potato").copy(family = "Solanaceae")
            val cabbage = samplePlant("p-cab", "Cabbage").copy(family = "Brassicaceae")
            val kale = samplePlant("p-kale", "Kale").copy(family = "Brassicaceae")
            plantRepo.setPlants(listOf(tomato, oldPotato, cabbage, kale))
            measurementRepo.insert(
                Measurement(
                    id = "m-1",
                    gardenId = "garden-1",
                    property = MeasurementProperty.PH,
                    value = 6.5,
                    unit = QuantityUnit.PH,
                    measuredAt = KnownDate(Instant.ofEpochMilli(clock.nowMillis()).atZone(ZoneOffset.UTC).toLocalDate()),
                    confidence = Confidence.HIGH,
                    createdAt = 1000L,
                    areaId = null,
                    growingSpaceId = "space-1",
                    spatialObjectId = null,
                    plantInstanceId = null,
                    sourceId = null,
                    notes = null,
                ),
            )
            // Failed Brassicaceae in space-1 + Solanaceae that moved away from space-1 in history
            plantInstanceRepo.insert(
                PlantInstance(
                    id = "pi-failed-kale",
                    gardenId = "garden-1",
                    plantId = "p-kale",
                    status = RecordStatus.ACTIVE,
                    cultivarId = null,
                    growingSpaceId = "space-1",
                    spatialObjectId = null,
                    name = null,
                    quantity = 1,
                    plannedDate = null,
                    plantedDate = null,
                    expectedEndDate = null,
                    removedDate = null,
                    plantingStock = null,
                    lifecycle = PlantInstanceLifecycle.FAILED,
                    geometry = null,
                    notes = null,
                    createdAt = 1000L,
                    updatedAt = 1000L,
                ),
            )
            plantInstanceRepo.insert(
                PlantInstance(
                    id = "pi-moved-potato",
                    gardenId = "garden-1",
                    plantId = "p-pot",
                    status = RecordStatus.ACTIVE,
                    cultivarId = null,
                    growingSpaceId = "space-empty",
                    spatialObjectId = null,
                    name = null,
                    quantity = 1,
                    plannedDate = null,
                    plantedDate = null,
                    expectedEndDate = null,
                    removedDate = null,
                    plantingStock = null,
                    lifecycle = PlantInstanceLifecycle.PLANTED,
                    geometry = null,
                    notes = null,
                    createdAt = 1000L,
                    updatedAt = 1000L,
                ),
            )
            plantInstanceHistoryRepo.insert(
                PlantInstanceHistory(
                    id = "hist-pot-1",
                    plantInstanceId = "pi-moved-potato",
                    growingSpaceId = "space-1",
                    spatialObjectId = null,
                    geometry = null,
                    validFrom = 500L,
                    validTo = 900L,
                    recordedAt = 900L,
                    reason = "Moved",
                ),
            )
            // Active Solanaceae and Brassicaceae in space-1
            plantInstanceRepo.insert(
                PlantInstance(
                    id = "pi-active-tom",
                    gardenId = "garden-1",
                    plantId = "p-tom",
                    status = RecordStatus.ACTIVE,
                    cultivarId = null,
                    growingSpaceId = "space-1",
                    spatialObjectId = null,
                    name = null,
                    quantity = 1,
                    plannedDate = null,
                    plantedDate = null,
                    expectedEndDate = null,
                    removedDate = null,
                    plantingStock = null,
                    lifecycle = PlantInstanceLifecycle.PLANTED,
                    geometry = null,
                    notes = null,
                    createdAt = 1000L,
                    updatedAt = 1000L,
                ),
            )
            plantInstanceRepo.insert(
                PlantInstance(
                    id = "pi-active-cab",
                    gardenId = "garden-1",
                    plantId = "p-cab",
                    status = RecordStatus.ACTIVE,
                    cultivarId = null,
                    growingSpaceId = "space-1",
                    spatialObjectId = null,
                    name = null,
                    quantity = 1,
                    plannedDate = null,
                    plantedDate = null,
                    expectedEndDate = null,
                    removedDate = null,
                    plantingStock = null,
                    lifecycle = PlantInstanceLifecycle.PLANTED,
                    geometry = null,
                    notes = null,
                    createdAt = 1000L,
                    updatedAt = 1000L,
                ),
            )

            val vm = buildViewModel(buildRefresher())
            advanceUntilIdle()

            val active = vm.uiState.value.activeItems
            assertTrue(active.any { it.relatedEntityId == RefreshInboxItems.rotationRuleId("space-1", "Solanaceae") })
            assertTrue(active.any { it.relatedEntityId == RefreshInboxItems.rotationRuleId("space-1", "Brassicaceae") })
        }

    @Test
    fun concurrent_refresh_calls_are_serialized_without_duplicates() =
        runTest(testDispatcher) {
            val vm = buildViewModel(buildRefresher())
            advanceUntilIdle()
            val baseline = inboxRepo.snapshot().size

            val j1 = launch { vm.refresh() }
            val j2 = launch { vm.refresh() }
            j1.join()
            j2.join()
            advanceUntilIdle()

            assertEquals(baseline, inboxRepo.snapshot().size)
        }

    @Test
    fun selectedTab_persists_in_savedStateHandle() =
        runTest(testDispatcher) {
            val handle = SavedStateHandle()
            val vm1 = buildViewModel(buildRefresher(), savedStateHandle = handle)
            advanceUntilIdle()

            vm1.selectTab(InboxTab.HISTORY)
            assertEquals(InboxTab.HISTORY, vm1.uiState.value.selectedTab)

            val vm2 = buildViewModel(buildRefresher(), savedStateHandle = handle)
            advanceUntilIdle()
            assertEquals(InboxTab.HISTORY, vm2.uiState.value.selectedTab)
        }

    @Test
    fun undoLastAction_restores_completed_dismissed_and_muted_items() =
        runTest(testDispatcher) {
            val vm = buildViewModel(buildRefresher())
            advanceUntilIdle()

            val item = vm.uiState.value.activeItems.first()
            vm.complete(item.id)
            advanceUntilIdle()
            assertEquals(InboxUndoKind.COMPLETED, vm.uiState.value.pendingUndo?.kind)
            assertEquals(InboxItemStatus.COMPLETED, inboxRepo.getInboxItem(item.id)?.status)

            vm.undoLastAction()
            advanceUntilIdle()
            assertEquals(InboxItemStatus.PENDING, inboxRepo.getInboxItem(item.id)?.status)
            assertNull(vm.uiState.value.pendingUndo)

            vm.muteDays(item.id, 7)
            advanceUntilIdle()
            assertEquals(InboxUndoKind.MUTED, vm.uiState.value.pendingUndo?.kind)
            assertNotNull(inboxRepo.getInboxItem(item.id)?.mutedUntil)

            vm.undoLastAction()
            advanceUntilIdle()
            assertNull(inboxRepo.getInboxItem(item.id)?.mutedUntil)
        }

    @Test
    fun activeFilteredByMutesCount_tracks_hidden_pending_items() =
        runTest(testDispatcher) {
            val vm = buildViewModel(buildRefresher())
            advanceUntilIdle()
            val initialInfo = vm.uiState.value.activeItems.count { it.itemType == InboxItemType.INFORMATION_REQUEST }
            assertTrue(initialInfo >= 1)

            vm.muteCategory(InboxItemType.INFORMATION_REQUEST)
            advanceUntilIdle()
            assertEquals(initialInfo, vm.uiState.value.activeFilteredByMutesCount)
        }

    @Test
    fun soilRecord_only_space_triggers_ready_opportunity_and_null_lifecycle_triggers_window() =
        runTest(testDispatcher) {
            val soilRepo =
                com.mytuin.gardenplanner.testdoubles
                    .FakeSoilRecordRepository()
            gardenRepo.updateLocation(
                id = "garden-1",
                location = NewGardenLocation("NL", null, null, null, null, null, Hemisphere.NORTHERN),
                updatedAt = clock.nowMillis(),
            )
            soilRepo.insert(
                com.mytuin.gardenplanner.domain.model.garden.SoilRecord(
                    id = "soil-1",
                    gardenId = "garden-1",
                    status = RecordStatus.ACTIVE,
                    createdAt = clock.nowMillis(),
                    updatedAt = clock.nowMillis(),
                    areaId = null,
                    growingSpaceId = "space-1",
                    name = "Bed loam",
                    notes = null,
                ),
            )
            plantRepo =
                FakePlantRepository(
                    initialPlants = listOf(samplePlant("p-carrot", "Carrot")),
                    initialTemporalFacts =
                        listOf(
                            PlantTemporalFact(
                                plantId = "p-carrot",
                                factKind = PlantTemporalFactKind.SOWING_PERIOD,
                                startMonth = 12,
                                startDay = null,
                                endMonth = 2,
                                endDay = null,
                                season = Season.WINTER,
                                hemisphere = Hemisphere.NORTHERN,
                                geographicScope = null,
                                notes = null,
                            ),
                        ),
                )
            plantInstanceRepo.insert(
                PlantInstance(
                    id = "pi-carrot-null",
                    gardenId = "garden-1",
                    plantId = "p-carrot",
                    status = RecordStatus.ACTIVE,
                    cultivarId = null,
                    growingSpaceId = null,
                    spatialObjectId = null,
                    name = "Carrots",
                    quantity = 1,
                    plannedDate = null,
                    plantedDate = null,
                    expectedEndDate = null,
                    removedDate = null,
                    plantingStock = null,
                    lifecycle = null,
                    geometry = null,
                    notes = null,
                    createdAt = 1000L,
                    updatedAt = 1000L,
                ),
            )

            val vm = buildViewModel(buildRefresher(soilRepo))
            advanceUntilIdle()

            val ruleIds = vm.uiState.value.activeItems.mapNotNull { it.relatedEntityId }.toSet()
            assertTrue(RefreshInboxItems.spaceOpportunityRuleId("space-1") in ruleIds)
            assertTrue(RefreshInboxItems.plantingWindowRuleId("p-carrot", 12) in ruleIds)
        }

    @Test
    fun overdue_plans_sort_oldest_first_before_cap_and_use_planned_date_as_dueAt() =
        runTest(testDispatcher) {
            val today =
                Instant
                    .ofEpochMilli(clock.nowMillis())
                    .atZone(ZoneOffset.UTC)
                    .toLocalDate()
            gardenRepo.updateLocation(
                id = "garden-1",
                location = NewGardenLocation("NL", null, null, null, null, null, Hemisphere.NORTHERN),
                updatedAt = clock.nowMillis(),
            )
            // Insert 6 overdue plans newest-first so unsorted take(5) would drop the oldest one
            listOf(1L, 2L, 3L, 4L, 5L, 20L).forEachIndexed { idx, daysAgo ->
                planRepo.insert(
                    Plan(
                        id = "plan_d_$daysAgo",
                        gardenId = "garden-1",
                        planType = ActivityType.WATERING,
                        status = PlanningStatus.PLANNED,
                        recordStatus = RecordStatus.ACTIVE,
                        createdAt = idx.toLong(),
                        updatedAt = idx.toLong(),
                        plannedStart = KnownDate(today.minusDays(daysAgo)),
                        plannedEnd = null,
                        quantity = null,
                        unit = null,
                        priority = PlanningPriority.NORMAL,
                        notes = null,
                    ),
                )
            }
            val dueToday =
                Plan(
                    id = "plan_today",
                    gardenId = "garden-1",
                    planType = ActivityType.FEEDING,
                    status = PlanningStatus.PLANNED,
                    recordStatus = RecordStatus.ACTIVE,
                    createdAt = 10L,
                    updatedAt = 10L,
                    plannedStart = KnownDate(today),
                    plannedEnd = null,
                    quantity = null,
                    unit = null,
                    priority = PlanningPriority.NORMAL,
                    notes = null,
                )
            planRepo.insert(dueToday)

            val vm = buildViewModel(buildRefresher())
            advanceUntilIdle()

            val byRule = vm.uiState.value.activeItems.associateBy { it.relatedEntityId }
            val oldest = byRule[RefreshInboxItems.planOverdueRuleId("plan_d_20")]
            assertNotNull(oldest)
            assertFalse(byRule.containsKey(RefreshInboxItems.planOverdueRuleId("plan_d_1")))
            assertEquals(
                today.minusDays(20).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
                oldest?.dueAt,
            )
            assertEquals(
                today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
                byRule["plan_today"]?.dueAt,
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

    private fun buildRefresher(
        soilRecordRepository: com.mytuin.gardenplanner.domain.repository.SoilRecordRepository =
            com.mytuin.gardenplanner.testdoubles
                .FakeSoilRecordRepository(),
    ): RefreshInboxItems =
        RefreshInboxItems(
            gardenRepository = gardenRepo,
            growingSpaceRepository = spaceRepo,
            plantInstanceRepository = plantInstanceRepo,
            plantInstanceHistoryRepository = plantInstanceHistoryRepo,
            plantRepository = plantRepo,
            observationRepository = FakeObservationRepository(),
            measurementRepository = measurementRepo,
            soilRecordRepository = soilRecordRepository,
            planRepository = planRepo,
            problemRepository = problemRepo,
            experimentRepository = experimentRepo,
            inboxItemRepository = inboxRepo,
            createInboxItem = CreateInboxItem(inboxRepo, idGen, clock),
            updateInboxItemStatus = UpdateInboxItemStatus(inboxRepo, clock),
            clock = clock,
        )

    private fun buildViewModel(
        refresher: RefreshInboxItems,
        savedStateHandle: SavedStateHandle = SavedStateHandle(),
    ): InboxViewModel =
        InboxViewModel(
            savedStateHandle = savedStateHandle,
            observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
            inboxItemRepository = inboxRepo,
            growingSpaceRepository = spaceRepo,
            problemRepository = problemRepo,
            planRepository = planRepo,
            experimentRepository = experimentRepo,
            plantInstanceRepository = plantInstanceRepo,
            plantRepository = plantRepo,
            displayPreferencesRepository = prefsRepo,
            refreshInboxItems = refresher,
            updateInboxItemStatus = UpdateInboxItemStatus(inboxRepo, clock),
            muteInboxItem = MuteInboxItem(inboxRepo, clock),
            clock = clock,
        ).also { it.computeDispatcher = testDispatcher }
}
