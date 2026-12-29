package com.mytuin.gardenplanner.domain.usecases.inbox

import com.mytuin.gardenplanner.domain.model.garden.NewInboxItem
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemRelatedEntityType
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemStatus
import com.mytuin.gardenplanner.domain.vocabulary.InboxItemType
import com.mytuin.gardenplanner.domain.vocabulary.PlanningPriority
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import com.mytuin.gardenplanner.testdoubles.FakeInboxItemRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InboxUseCasesTest {
    private val repository = FakeInboxItemRepository()
    private val idGenerator = FakeIdGenerator(nextInboxItemIdValue = "inboxitem_test_0001")
    private val clock = FakeClock(nowMillisValue = 1_700_000_000_000L)

    @Test
    fun createInboxItem_persistsDefaultsAndMetadata() =
        runBlocking {
            val create = CreateInboxItem(repository, idGenerator, clock)
            val id =
                create(
                    NewInboxItem(
                        gardenId = "garden_test_0001",
                        itemType = InboxItemType.ACTION,
                        priority = PlanningPriority.HIGH,
                        title = "Water the tomato bed",
                        description = "Check soil moisture first.",
                        relatedEntityType = InboxItemRelatedEntityType.PLAN,
                        relatedEntityId = "plan_test_0001",
                        dueAt = 1_700_003_600_000L,
                    ),
                )

            assertEquals("inboxitem_test_0001", id)
            val item = repository.snapshot().single()
            assertEquals(InboxItemStatus.PENDING, item.status)
            assertNull(item.mutedUntil)
            assertEquals(InboxItemRelatedEntityType.PLAN, item.relatedEntityType)
            assertEquals("plan_test_0001", item.relatedEntityId)
            assertEquals("Water the tomato bed", item.title)
            assertEquals(1_700_003_600_000L, item.dueAt)
        }

    @Test
    fun muteAndUpdateStatus_preserveOrthogonalFieldsAndStampClock() =
        runBlocking {
            val create = CreateInboxItem(repository, idGenerator, clock)
            val id =
                create(
                    NewInboxItem(
                        gardenId = "garden_test_0001",
                        itemType = InboxItemType.ACTION,
                        priority = PlanningPriority.HIGH,
                    ),
                )
            val laterClock = FakeClock(nowMillisValue = 1_700_000_500_000L)
            val mute = MuteInboxItem(repository, laterClock)
            val updateStatus = UpdateInboxItemStatus(repository, laterClock)

            mute(id, 1_700_007_200_000L)
            assertEquals(1_700_007_200_000L, repository.snapshot().single().mutedUntil)
            assertEquals(InboxItemStatus.PENDING, repository.snapshot().single().status)
            assertEquals(1_700_000_500_000L, repository.snapshot().single().updatedAt)

            mute(id, null)
            assertNull(repository.snapshot().single().mutedUntil)

            updateStatus(id, InboxItemStatus.DISMISSED)
            assertEquals(InboxItemStatus.DISMISSED, repository.snapshot().single().status)
            updateStatus(id, InboxItemStatus.COMPLETED)
            assertEquals(InboxItemStatus.COMPLETED, repository.snapshot().single().status)
        }

    @Test
    fun refreshInboxItems_respects_caps_without_completing_preexisting_items_beyond_cap() =
        runBlocking {
            val may10 =
                java.time.ZonedDateTime
                    .of(2026, 5, 10, 12, 0, 0, 0, java.time.ZoneOffset.UTC)
                    .toInstant()
                    .toEpochMilli()
            val refClock = FakeClock(nowMillisValue = may10)
            val gardenRepo =
                com.mytuin.gardenplanner.testdoubles
                    .FakeGardenRepository()
            val spaceRepo =
                com.mytuin.gardenplanner.testdoubles
                    .FakeGrowingSpaceRepository()
            val instanceRepo =
                com.mytuin.gardenplanner.testdoubles
                    .FakePlantInstanceRepository()
            val historyRepo =
                com.mytuin.gardenplanner.testdoubles
                    .FakePlantInstanceHistoryRepository()
            val obsRepo =
                com.mytuin.gardenplanner.testdoubles
                    .FakeObservationRepository()
            val measRepo =
                com.mytuin.gardenplanner.testdoubles
                    .FakeMeasurementRepository()
            val planRepo =
                com.mytuin.gardenplanner.testdoubles
                    .FakePlanRepository()
            val problemRepo =
                com.mytuin.gardenplanner.testdoubles
                    .FakeProblemRepository()
            val expRepo =
                com.mytuin.gardenplanner.testdoubles
                    .FakeExperimentRepository()

            val juneSowingPlants =
                (1..7).map { i ->
                    com.mytuin.gardenplanner.domain.model.plant.Plant(
                        id = "p_$i",
                        canonicalName = "Crop $i",
                        scientificName = null,
                        genus = null,
                        species = null,
                        family = "Asteraceae",
                        lifecycle = null,
                        description = null,
                        status = com.mytuin.gardenplanner.domain.vocabulary.RecordStatus.ACTIVE,
                        createdAt = 1L,
                        updatedAt = 1L,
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
                }
            val temporalFacts =
                (1..7).map { i ->
                    com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact(
                        plantId = "p_$i",
                        factKind = com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind.SOWING_PERIOD,
                        startMonth = 6,
                        startDay = null,
                        endMonth = 8,
                        endDay = null,
                        season = com.mytuin.gardenplanner.domain.vocabulary.Season.SUMMER,
                        hemisphere = com.mytuin.gardenplanner.domain.vocabulary.Hemisphere.NORTHERN,
                        geographicScope = null,
                        notes = null,
                    )
                }
            val plantRepo =
                com.mytuin.gardenplanner.testdoubles.FakePlantRepository(
                    initialPlants = juneSowingPlants,
                    initialTemporalFacts = temporalFacts,
                )

            gardenRepo.insert(
                com.mytuin.gardenplanner.domain.model.garden.Garden(
                    id = "g1",
                    name = "Plot",
                    description = null,
                    countryCode = "NL",
                    region = null,
                    locality = null,
                    latitude = null,
                    longitude = null,
                    timezone = "UTC",
                    hemisphere = com.mytuin.gardenplanner.domain.vocabulary.Hemisphere.NORTHERN,
                    status = com.mytuin.gardenplanner.domain.vocabulary.RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                ),
            )
            // 4 empty ready spaces with measurements (no active plants, no plans)
            (1..4).forEach { i ->
                spaceRepo.insert(
                    com.mytuin.gardenplanner.domain.model.garden.GrowingSpace(
                        id = "space_$i",
                        gardenId = "g1",
                        name = "Bed $i",
                        spaceType = com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType.RAISED_BED,
                        status = com.mytuin.gardenplanner.domain.vocabulary.RecordStatus.ACTIVE,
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
                        createdAt = 1L,
                        updatedAt = 1L,
                    ),
                )
                measRepo.insert(
                    com.mytuin.gardenplanner.domain.model.garden.Measurement(
                        id = "meas_$i",
                        gardenId = "g1",
                        property = com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty.PH,
                        value = 6.5,
                        unit = com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit.PH,
                        measuredAt =
                            com.mytuin.gardenplanner.domain.model.garden
                                .KnownDate(java.time.LocalDate.of(2026, 5, 1)),
                        confidence = com.mytuin.gardenplanner.domain.vocabulary.Confidence.HIGH,
                        createdAt = 1L,
                        areaId = null,
                        growingSpaceId = "space_$i",
                        spatialObjectId = null,
                        plantInstanceId = null,
                        sourceId = null,
                        notes = null,
                    ),
                )
            }
            // 7 overdue plans & 7 upcoming plans
            (1..7).forEach { i ->
                planRepo.insert(
                    com.mytuin.gardenplanner.domain.model.garden.Plan(
                        id = "plan_ov_$i",
                        gardenId = "g1",
                        planType = com.mytuin.gardenplanner.domain.vocabulary.ActivityType.WATERING,
                        status = com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus.PLANNED,
                        recordStatus = com.mytuin.gardenplanner.domain.vocabulary.RecordStatus.ACTIVE,
                        createdAt = 1L,
                        updatedAt = 1L,
                        plannedStart =
                            com.mytuin.gardenplanner.domain.model.garden
                                .KnownDate(java.time.LocalDate.of(2026, 5, 1)),
                        plannedEnd = null,
                        quantity = null,
                        unit = null,
                        priority = PlanningPriority.HIGH,
                        notes = null,
                    ),
                )
                planRepo.insert(
                    com.mytuin.gardenplanner.domain.model.garden.Plan(
                        id = "plan_up_$i",
                        gardenId = "g1",
                        planType = com.mytuin.gardenplanner.domain.vocabulary.ActivityType.SOIL_WORK,
                        status = com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus.PLANNED,
                        recordStatus = com.mytuin.gardenplanner.domain.vocabulary.RecordStatus.ACTIVE,
                        createdAt = 1L,
                        updatedAt = 1L,
                        plannedStart =
                            com.mytuin.gardenplanner.domain.model.garden
                                .KnownDate(java.time.LocalDate.of(2026, 5, 20)),
                        plannedEnd = null,
                        quantity = null,
                        unit = null,
                        priority = PlanningPriority.NORMAL,
                        notes = null,
                    ),
                )
                // 7 planned instances approaching June sowing window (placed elsewhere / unplaced)
                instanceRepo.insert(
                    com.mytuin.gardenplanner.domain.model.garden.PlantInstance(
                        id = "inst_$i",
                        gardenId = "g1",
                        plantId = "p_$i",
                        status = com.mytuin.gardenplanner.domain.vocabulary.RecordStatus.ACTIVE,
                        cultivarId = null,
                        growingSpaceId = null,
                        spatialObjectId = null,
                        name = "Planned $i",
                        quantity = 1,
                        plannedDate = null,
                        plantedDate = null,
                        expectedEndDate = null,
                        removedDate = null,
                        plantingStock = null,
                        lifecycle = com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle.PLANNED,
                        geometry = null,
                        notes = null,
                        createdAt = 1L,
                        updatedAt = 1L,
                    ),
                )
            }
            // Seed pre-existing PENDING inbox items beyond the cap (#7 / #4)
            val tailRules =
                listOf(
                    "existing_ov_7" to RefreshInboxItems.planOverdueRuleId("plan_ov_7"),
                    "existing_up_7" to "plan_up_7",
                    "existing_opp_4" to RefreshInboxItems.spaceOpportunityRuleId("space_4"),
                    "existing_win_7" to RefreshInboxItems.plantingWindowRuleId("p_7", 6),
                )
            tailRules.forEach { (itemId, ruleId) ->
                repository.insert(
                    com.mytuin.gardenplanner.domain.model.garden.InboxItem(
                        id = itemId,
                        gardenId = "g1",
                        itemType = InboxItemType.ACTION,
                        priority = PlanningPriority.NORMAL,
                        status = InboxItemStatus.PENDING,
                        createdAt = 1L,
                        updatedAt = 1L,
                        title = "Existing $ruleId",
                        description = null,
                        relatedEntityType =
                            if (ruleId == "plan_up_7" || ruleId.startsWith(RefreshInboxItems.PREFIX_PLAN_OVERDUE)) {
                                InboxItemRelatedEntityType.PLAN
                            } else {
                                InboxItemRelatedEntityType.RECOMMENDATION
                            },
                        relatedEntityId = ruleId,
                        dueAt = null,
                        mutedUntil = null,
                    ),
                )
            }

            val seqIdGen = FakeIdGenerator()
            val refresh =
                RefreshInboxItems(
                    gardenRepository = gardenRepo,
                    growingSpaceRepository = spaceRepo,
                    plantInstanceRepository = instanceRepo,
                    plantInstanceHistoryRepository = historyRepo,
                    plantRepository = plantRepo,
                    observationRepository = obsRepo,
                    measurementRepository = measRepo,
                    soilRecordRepository =
                        com.mytuin.gardenplanner.testdoubles
                            .FakeSoilRecordRepository(),
                    planRepository = planRepo,
                    problemRepository = problemRepo,
                    experimentRepository = expRepo,
                    inboxItemRepository = repository,
                    createInboxItem = CreateInboxItem(repository, seqIdGen, refClock),
                    updateInboxItemStatus = UpdateInboxItemStatus(repository, refClock),
                    clock = refClock,
                )

            refresh("g1")
            val byRule = repository.snapshot().associateBy { it.relatedEntityId }
            // Cap limits creation for item #6 in each scanner category
            assertNull(byRule[RefreshInboxItems.planOverdueRuleId("plan_ov_6")])
            assertNull(byRule["plan_up_6"])
            assertNull(byRule[RefreshInboxItems.spaceOpportunityRuleId("space_3")])
            assertNull(byRule[RefreshInboxItems.plantingWindowRuleId("p_6", 6)])

            // Pre-existing #7/#4 PENDING items must NOT be auto-completed by cap pruning
            tailRules.forEach { (_, ruleId) ->
                assertEquals(InboxItemStatus.PENDING, byRule[ruleId]?.status)
            }
        }

    @Test
    fun refreshInboxItems_surfaces_partiallyCompleted_overdue_plan_and_infers_southern_hemisphere() =
        runBlocking {
            val may10 =
                java.time.ZonedDateTime
                    .of(2026, 5, 10, 12, 0, 0, 0, java.time.ZoneOffset.UTC)
                    .toInstant()
                    .toEpochMilli()
            val refClock = FakeClock(nowMillisValue = may10)
            val gardenRepo =
                com.mytuin.gardenplanner.testdoubles
                    .FakeGardenRepository()
            val spaceRepo =
                com.mytuin.gardenplanner.testdoubles
                    .FakeGrowingSpaceRepository()
            val instanceRepo =
                com.mytuin.gardenplanner.testdoubles
                    .FakePlantInstanceRepository()
            val historyRepo =
                com.mytuin.gardenplanner.testdoubles
                    .FakePlantInstanceHistoryRepository()
            val obsRepo =
                com.mytuin.gardenplanner.testdoubles
                    .FakeObservationRepository()
            val measRepo =
                com.mytuin.gardenplanner.testdoubles
                    .FakeMeasurementRepository()
            val planRepo =
                com.mytuin.gardenplanner.testdoubles
                    .FakePlanRepository()
            val problemRepo =
                com.mytuin.gardenplanner.testdoubles
                    .FakeProblemRepository()
            val expRepo =
                com.mytuin.gardenplanner.testdoubles
                    .FakeExperimentRepository()

            val winterCrop =
                com.mytuin.gardenplanner.domain.model.plant.Plant(
                    id = "p_winter",
                    canonicalName = "Broad Bean",
                    scientificName = null,
                    genus = null,
                    species = null,
                    family = "Fabaceae",
                    lifecycle = null,
                    description = null,
                    status = com.mytuin.gardenplanner.domain.vocabulary.RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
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
            val southJuneFact =
                com.mytuin.gardenplanner.domain.model.plant.PlantTemporalFact(
                    plantId = "p_winter",
                    factKind = com.mytuin.gardenplanner.domain.vocabulary.PlantTemporalFactKind.SOWING_PERIOD,
                    startMonth = 6,
                    startDay = null,
                    endMonth = 7,
                    endDay = null,
                    season = com.mytuin.gardenplanner.domain.vocabulary.Season.WINTER,
                    hemisphere = com.mytuin.gardenplanner.domain.vocabulary.Hemisphere.SOUTHERN,
                    geographicScope = null,
                    notes = null,
                )
            val plantRepo =
                com.mytuin.gardenplanner.testdoubles.FakePlantRepository(
                    initialPlants = listOf(winterCrop),
                    initialTemporalFacts = listOf(southJuneFact),
                )

            // Hemisphere intentionally null, southern latitude -> effectiveHemisphere() must infer SOUTHERN.
            gardenRepo.insert(
                com.mytuin.gardenplanner.domain.model.garden.Garden(
                    id = "g_south",
                    name = "Cape Plot",
                    description = null,
                    countryCode = "ZA",
                    region = null,
                    locality = null,
                    latitude = -33.92,
                    longitude = 18.42,
                    timezone = "UTC",
                    hemisphere = com.mytuin.gardenplanner.domain.vocabulary.Hemisphere.UNKNOWN,
                    status = com.mytuin.gardenplanner.domain.vocabulary.RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                ),
            )
            planRepo.insert(
                com.mytuin.gardenplanner.domain.model.garden.Plan(
                    id = "plan_partial",
                    gardenId = "g_south",
                    planType = com.mytuin.gardenplanner.domain.vocabulary.ActivityType.WATERING,
                    status = com.mytuin.gardenplanner.domain.vocabulary.PlanningStatus.PARTIALLY_COMPLETED,
                    recordStatus = com.mytuin.gardenplanner.domain.vocabulary.RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                    plannedStart =
                        com.mytuin.gardenplanner.domain.model.garden
                            .KnownDate(java.time.LocalDate.of(2026, 5, 1)),
                    plannedEnd = null,
                    quantity = null,
                    unit = null,
                    priority = PlanningPriority.HIGH,
                    notes = "Finish watering beds",
                ),
            )
            instanceRepo.insert(
                com.mytuin.gardenplanner.domain.model.garden.PlantInstance(
                    id = "inst_winter",
                    gardenId = "g_south",
                    plantId = "p_winter",
                    status = com.mytuin.gardenplanner.domain.vocabulary.RecordStatus.ACTIVE,
                    cultivarId = null,
                    growingSpaceId = null,
                    spatialObjectId = null,
                    name = "Beans",
                    quantity = 1,
                    plannedDate = null,
                    plantedDate = null,
                    expectedEndDate = null,
                    removedDate = null,
                    plantingStock = null,
                    lifecycle = com.mytuin.gardenplanner.domain.vocabulary.PlantInstanceLifecycle.PLANNED,
                    geometry = null,
                    notes = null,
                    createdAt = 1L,
                    updatedAt = 1L,
                ),
            )

            val seqIdGen = FakeIdGenerator()
            val refresh =
                RefreshInboxItems(
                    gardenRepository = gardenRepo,
                    growingSpaceRepository = spaceRepo,
                    plantInstanceRepository = instanceRepo,
                    plantInstanceHistoryRepository = historyRepo,
                    plantRepository = plantRepo,
                    observationRepository = obsRepo,
                    measurementRepository = measRepo,
                    soilRecordRepository =
                        com.mytuin.gardenplanner.testdoubles
                            .FakeSoilRecordRepository(),
                    planRepository = planRepo,
                    problemRepository = problemRepo,
                    experimentRepository = expRepo,
                    inboxItemRepository = repository,
                    createInboxItem = CreateInboxItem(repository, seqIdGen, refClock),
                    updateInboxItemStatus = UpdateInboxItemStatus(repository, refClock),
                    clock = refClock,
                )

            refresh("g_south")
            val ruleIds = repository.snapshot().mapNotNull { it.relatedEntityId }.toSet()
            assertEquals(
                true,
                RefreshInboxItems.planOverdueRuleId("plan_partial") in ruleIds,
            )
            assertEquals(
                true,
                RefreshInboxItems.plantingWindowRuleId("p_winter", 6) in ruleIds,
            )
        }
}
