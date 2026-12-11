package com.mytuin.gardenplanner.ui.activity

import com.mytuin.gardenplanner.domain.display.DisplayPreferences
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.ObservationStructuredValues
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.usecases.activity.ArchiveActivity
import com.mytuin.gardenplanner.domain.usecases.activity.CreateActivity
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.harvest.ArchiveHarvest
import com.mytuin.gardenplanner.domain.usecases.harvest.CreateHarvest
import com.mytuin.gardenplanner.domain.usecases.harvest.CreateHarvestLoss
import com.mytuin.gardenplanner.domain.usecases.harvest.DeleteHarvestLoss
import com.mytuin.gardenplanner.domain.usecases.observation.ArchiveObservation
import com.mytuin.gardenplanner.domain.usecases.observation.CreateObservation
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.FertilityRequirement
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossCause
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossSeverity
import com.mytuin.gardenplanner.domain.vocabulary.HarvestSizeCategory
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.InterventionType
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.PlantingMethod
import com.mytuin.gardenplanner.domain.vocabulary.PreservationMethod
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.SoilDrainage
import com.mytuin.gardenplanner.domain.vocabulary.SoilWorkMethod
import com.mytuin.gardenplanner.domain.vocabulary.WateringMethod
import com.mytuin.gardenplanner.testdoubles.FakeActiveGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeActivityRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeDisplayPreferencesRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestLossRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestRepository
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import com.mytuin.gardenplanner.testdoubles.FakeObservationRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantRepository
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class QuickLogViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    private val clock = FakeClock(1_700_000_000_000L)
    private val idGen = FakeIdGenerator()
    private val gardenRepo = FakeGardenRepository()
    private val spaceRepo = FakeGrowingSpaceRepository()
    private val plantInstanceRepo = FakePlantInstanceRepository()
    private val plantRepo =
        FakePlantRepository(
            initialPlants = listOf(sampleCatalogPlant("plant-1", "Tomato")),
        )
    private val activityRepo = FakeActivityRepository()
    private val harvestRepo = FakeHarvestRepository()
    private val harvestLossRepo = FakeHarvestLossRepository()
    private val observationRepo = FakeObservationRepository()

    private val createActivity = CreateActivity(activityRepo, idGen, clock)
    private val createHarvest = CreateHarvest(harvestRepo, idGen, clock)
    private val createHarvestLoss = CreateHarvestLoss(harvestLossRepo, idGen, clock)
    private val createObservation = CreateObservation(observationRepo, idGen, clock)
    private val archiveActivity = ArchiveActivity(activityRepo, clock)
    private val archiveObservation = ArchiveObservation(observationRepo, clock)
    private val archiveHarvest = ArchiveHarvest(harvestRepo, clock)
    private val deleteHarvestLoss = DeleteHarvestLoss(harvestLossRepo)

    private val sampleGarden =
        Garden(
            id = "garden-1",
            name = "Backyard",
            description = null,
            countryCode = "NL",
            region = "North Holland",
            locality = "Amsterdam",
            latitude = null,
            longitude = null,
            timezone = "Europe/Amsterdam",
            hemisphere = Hemisphere.NORTHERN,
            status = RecordStatus.ACTIVE,
            createdAt = 1000L,
            updatedAt = 1000L,
        )

    private val sampleSpace =
        GrowingSpace(
            id = "space-1",
            gardenId = "garden-1",
            name = "Raised Bed A",
            spaceType = GrowingSpaceType.RAISED_BED,
            status = RecordStatus.ACTIVE,
            geometry = null,
            lengthMetres = 2.0,
            widthMetres = 1.0,
            heightMetres = 0.4,
            diameterMetres = null,
            areaSquareMetres = 2.0,
            volumeCubicMetres = 0.8,
            description = null,
            areaId = null,
            notes = null,
            createdAt = 1000L,
            updatedAt = 1000L,
        )

    private val samplePlantInstance =
        PlantInstance(
            id = "inst-1",
            gardenId = "garden-1",
            plantId = "plant-1",
            status = RecordStatus.ACTIVE,
            cultivarId = null,
            growingSpaceId = "space-1",
            spatialObjectId = null,
            name = "Tomato Roma",
            quantity = 3,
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
        )

    @Before
    fun setUp() =
        runTest(testDispatcher) {
            Dispatchers.setMain(testDispatcher)
            gardenRepo.insert(sampleGarden)
            spaceRepo.insert(sampleSpace)
            plantInstanceRepo.insert(samplePlantInstance)
        }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(unitSystem: UnitSystem = UnitSystem.METRIC): QuickLogViewModel =
        QuickLogViewModel(
            observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
            growingSpaceRepository = spaceRepo,
            plantInstanceRepository = plantInstanceRepo,
            plantRepository = plantRepo,
            createActivity = createActivity,
            createHarvest = createHarvest,
            createHarvestLoss = createHarvestLoss,
            createObservation = createObservation,
            archiveActivity = archiveActivity,
            archiveObservation = archiveObservation,
            archiveHarvest = archiveHarvest,
            deleteHarvestLoss = deleteHarvestLoss,
            displayPreferencesRepository = FakeDisplayPreferencesRepository(DisplayPreferences.DEFAULTS.copy(unitSystem = unitSystem)),
            clock = clock,
        )

    @Test
    fun initial_state_loads_active_garden_and_entities() =
        runTest(testDispatcher) {
            val vm = createViewModel()
            advanceUntilIdle()

            val state = vm.uiState.value
            assertEquals("garden-1", state.currentGarden?.id)
            assertEquals(1, state.growingSpaces.size)
            assertEquals("space-1", state.growingSpaces.first().id)
            assertEquals(1, state.plantInstances.size)
            assertEquals("inst-1", state.plantInstances.first().id)
        }

    @Test
    fun save_watering_activity_creates_record_in_repository() =
        runTest(testDispatcher) {
            val vm = createViewModel()
            advanceUntilIdle()

            vm.setMode(QuickLogMode.Water)
            vm.selectGrowingSpace("space-1")
            vm.selectPlantInstance("inst-1")
            vm.setQuantity("10.5")
            vm.setUnit(QuantityUnit.LITRE)
            vm.setNotes("Evening watering")

            var successCalled = false
            vm.save(onSuccess = { successCalled = true })
            advanceUntilIdle()

            assertTrue(successCalled)
            val activities = activityRepo.snapshot()
            assertEquals(1, activities.size)
            val activity = activities.first()
            assertEquals(ActivityType.WATERING, activity.activityType)
            assertEquals("garden-1", activity.gardenId)
            assertEquals("space-1", activity.growingSpaceId)
            assertEquals("inst-1", activity.plantInstanceId)
            assertEquals(10.5, activity.quantity ?: 0.0, 0.001)
            assertEquals(QuantityUnit.LITRE, activity.unit)
            assertEquals("Evening watering", activity.notes)
            assertTrue(activity.detail is ActivityDetail.Watering)
        }

    @Test
    fun save_harvest_creates_record_in_repository() =
        runTest(testDispatcher) {
            val vm = createViewModel()
            advanceUntilIdle()

            vm.setMode(QuickLogMode.Harvest)
            vm.selectGrowingSpace("space-1")
            vm.selectPlantInstance("inst-1")
            vm.setQuantity("2.0")
            vm.setUnit(QuantityUnit.KILOGRAM)
            vm.setNotes("First harvest of the season")

            var successCalled = false
            vm.save(onSuccess = { successCalled = true })
            advanceUntilIdle()

            assertTrue(successCalled)
            val harvests = harvestRepo.snapshot()
            assertEquals(1, harvests.size)
            val harvest = harvests.first()
            assertEquals("garden-1", harvest.gardenId)
            assertEquals(2.0, harvest.quantity, 0.001)
            assertEquals(QuantityUnit.KILOGRAM, harvest.unit)
            assertEquals("inst-1", harvest.plantInstanceId)
            assertEquals("space-1", harvest.growingSpaceId)
            assertEquals("First harvest of the season", harvest.notes)
        }

    @Test
    fun save_harvest_loss_creates_record_in_repository() =
        runTest(testDispatcher) {
            val vm = createViewModel()
            advanceUntilIdle()

            vm.prefill(QuickLogMode.HarvestLoss, spaceId = "space-1", plantInstanceId = "inst-1")
            vm.setQuantity("0.75")
            vm.setUnit(QuantityUnit.KILOGRAM)
            vm.setLossCause(HarvestLossCause.PEST)
            vm.setLossSeverity(HarvestLossSeverity.MAJOR)
            vm.setNotes("Slug damage on lower fruits")

            var successCalled = false
            vm.save(onSuccess = { successCalled = true })
            advanceUntilIdle()

            assertTrue(successCalled)
            val losses = harvestLossRepo.snapshot()
            assertEquals(1, losses.size)
            val loss = losses.first()
            assertEquals("garden-1", loss.gardenId)
            assertEquals(0.75, loss.quantity, 0.001)
            assertEquals(HarvestLossCause.PEST, loss.cause)
            assertEquals(HarvestLossSeverity.MAJOR, loss.severity)
            assertEquals("inst-1", loss.plantInstanceId)
        }

    @Test
    fun save_observation_creates_record_in_repository() =
        runTest(testDispatcher) {
            val vm = createViewModel()
            advanceUntilIdle()

            vm.setMode(QuickLogMode.Observe)
            vm.selectGrowingSpace("space-1")
            vm.setObservationType(ObservationType.SOIL)
            vm.setNotes("Soil feels moist and well drained")

            var successCalled = false
            vm.save(onSuccess = { successCalled = true })
            advanceUntilIdle()

            assertTrue(successCalled)
            val observations = observationRepo.snapshot()
            assertEquals(1, observations.size)
            val obs = observations.first()
            assertEquals("garden-1", obs.gardenId)
            assertEquals(ObservationType.SOIL, obs.observationType)
            assertEquals("space-1", obs.growingSpaceId)
            assertEquals("Soil feels moist and well drained", obs.notes)
        }

    @Test
    fun imperial_gallon_and_pound_convert_to_canonical_metric_on_save() =
        runTest(testDispatcher) {
            val vm = createViewModel(UnitSystem.IMPERIAL)
            advanceUntilIdle()

            vm.setMode(QuickLogMode.Water)
            vm.selectGrowingSpace("space-1")
            vm.setQuantity("2.0")
            vm.setDisplayUnit(QuickLogDisplayUnit.US_GALLON)
            var waterOk = false
            vm.save(onSuccess = { waterOk = true })
            advanceUntilIdle()
            assertTrue(waterOk)
            val water = activityRepo.snapshot().single()
            assertEquals(QuantityUnit.LITRE, water.unit)
            assertEquals(7.5708, water.quantity ?: 0.0, 0.01)

            vm.setMode(QuickLogMode.Harvest)
            vm.selectGrowingSpace("space-1")
            vm.selectPlantInstance("inst-1")
            vm.setQuantity("2.0")
            vm.setDisplayUnit(QuickLogDisplayUnit.POUND)
            var harvestOk = false
            vm.save(onSuccess = { harvestOk = true })
            advanceUntilIdle()
            assertTrue(harvestOk)
            val harvest = harvestRepo.snapshot().single()
            assertEquals(QuantityUnit.KILOGRAM, harvest.unit)
            assertEquals(0.90718, harvest.quantity, 0.01)
        }

    @Test
    fun canonical_plant_labels_and_auto_space_resolution_work_correctly() =
        runTest(testDispatcher) {
            plantInstanceRepo.insert(
                samplePlantInstance.copy(id = "inst-2", name = null, growingSpaceId = "space-1"),
            )
            val vm = createViewModel()
            advanceUntilIdle()

            assertEquals("Tomato", vm.uiState.value.plantLabels["inst-2"])
            assertEquals("Tomato Roma", vm.uiState.value.plantLabels["inst-1"])

            vm.selectPlantInstance("inst-2")
            assertEquals("space-1", vm.uiState.value.selectedSpaceId)
        }

    @Test
    fun record_date_observation_findings_confidence_and_undo_work() =
        runTest(testDispatcher) {
            val vm = createViewModel()
            advanceUntilIdle()

            val customDate = LocalDate.of(2023, 11, 10)
            vm.setMode(QuickLogMode.Observe)
            vm.selectGrowingSpace("space-1")
            vm.setObservationType(ObservationType.SOIL)
            vm.toggleObservationFinding(ObservationQuickFinding.MOIST)
            vm.setObservationConfidence(Confidence.HIGH)
            vm.setRecordDate(customDate)
            vm.setNotes("Tested by hand")

            var obsResult: QuickLogSavedResult? = null
            vm.saveWithResult { obsResult = it }
            advanceUntilIdle()

            val obs = observationRepo.snapshot().single()
            assertEquals(Confidence.HIGH, obs.confidence)
            assertEquals("Moist soil · Tested by hand", obs.notes)
            assertEquals(obsResult?.recordId, obs.id)
            assertEquals(
                listOf("moist"),
                ObservationStructuredValues.fromJson(obs.structuredValues)?.findings,
            )

            vm.undoSavedRecord(obsResult!!)
            advanceUntilIdle()
            assertEquals(setOf(obs.id), observationRepo.archivedIds())

            vm.setMode(QuickLogMode.Water)
            vm.selectGrowingSpace("space-1")
            var actResult: QuickLogSavedResult? = null
            vm.saveWithResult { actResult = it }
            advanceUntilIdle()
            vm.undoSavedRecord(actResult!!)
            advanceUntilIdle()
            assertEquals(RecordStatus.ARCHIVED, activityRepo.snapshot().single().status)

            vm.setMode(QuickLogMode.Harvest)
            vm.selectGrowingSpace("space-1")
            vm.setQuantity("1.0")
            vm.setHarvestSizeCategory(HarvestSizeCategory.LARGE)
            var harResult: QuickLogSavedResult? = null
            vm.saveWithResult { harResult = it }
            advanceUntilIdle()
            val savedHar = requireNotNull(harResult)
            assertEquals(HarvestSizeCategory.LARGE, harvestRepo.snapshot().single().sizeCategory)
            vm.undoSavedRecord(savedHar)
            advanceUntilIdle()
            assertEquals(setOf(savedHar.recordId), harvestRepo.archivedIds())

            vm.setMode(QuickLogMode.HarvestLoss)
            vm.selectGrowingSpace("space-1")
            vm.setQuantity("0.5")
            var lossResult: QuickLogSavedResult? = null
            vm.saveWithResult { lossResult = it }
            advanceUntilIdle()
            val savedLoss = requireNotNull(lossResult)
            assertEquals(1, harvestLossRepo.snapshot().size)
            vm.undoSavedRecord(savedLoss)
            advanceUntilIdle()
            assertTrue(harvestLossRepo.snapshot().isEmpty())
        }

    @Test
    fun harvest_and_loss_reject_blank_or_non_positive_quantity() =
        runTest(testDispatcher) {
            val vm = createViewModel()
            advanceUntilIdle()

            vm.setMode(QuickLogMode.Harvest)
            vm.selectGrowingSpace("space-1")
            var savedCalled = false
            vm.save(onSuccess = { savedCalled = true })
            advanceUntilIdle()
            assertTrue(!savedCalled)
            assertTrue(vm.uiState.value.errorMessageRes != null)
            assertTrue(harvestRepo.snapshot().isEmpty())

            vm.setQuantity("0")
            vm.save(onSuccess = { savedCalled = true })
            advanceUntilIdle()
            assertTrue(!savedCalled)
            assertTrue(vm.uiState.value.errorMessageRes != null)
            assertTrue(harvestRepo.snapshot().isEmpty())
        }

    @Test
    fun prefill_planId_links_activity_and_populates_result_context() =
        runTest(testDispatcher) {
            val vm = createViewModel()
            advanceUntilIdle()

            vm.prefill(
                mode = QuickLogMode.Water,
                spaceId = "space-1",
                plantInstanceId = "inst-1",
                planId = "plan-42",
            )
            var result: QuickLogSavedResult? = null
            vm.saveWithResult { result = it }
            advanceUntilIdle()

            val activity = activityRepo.snapshot().single()
            assertEquals("plan-42", activity.planId)
            assertEquals("space-1", result?.spaceId)
            assertEquals("inst-1", result?.plantInstanceId)
            assertEquals("plan-42", result?.linkedPlanId)
        }

    @Test
    fun observation_quick_findings_emit_structured_drainage_fertility_and_frost_risk() =
        runTest(testDispatcher) {
            val vm = createViewModel()
            advanceUntilIdle()

            vm.setMode(QuickLogMode.Observe)
            vm.selectGrowingSpace("space-1")
            vm.setObservationType(ObservationType.SOIL)
            vm.toggleObservationFinding(ObservationQuickFinding.POOLING)
            vm.toggleObservationFinding(ObservationQuickFinding.COMPOST_RICH)
            vm.setObservationType(ObservationType.PLANT)
            vm.toggleObservationFinding(ObservationQuickFinding.FROST_STRESS)

            var ok = false
            vm.save(onSuccess = { ok = true })
            advanceUntilIdle()
            assertTrue(ok)

            val saved = observationRepo.snapshot().single()
            val parsed = ObservationStructuredValues.fromJson(saved.structuredValues)
            assertEquals(true, parsed?.frostRisk)

            vm.setMode(QuickLogMode.Observe)
            vm.setObservationType(ObservationType.SOIL)
            vm.toggleObservationFinding(ObservationQuickFinding.POOLING)
            vm.toggleObservationFinding(ObservationQuickFinding.COMPOST_RICH)
            vm.save(onSuccess = {})
            advanceUntilIdle()

            val soilObs = observationRepo.snapshot().last()
            val soilParsed = ObservationStructuredValues.fromJson(soilObs.structuredValues)
            assertEquals(SoilDrainage.VERY_SLOW, soilParsed?.soilDrainage)
            assertEquals(FertilityRequirement.HIGH, soilParsed?.soilFertility)
        }

    @Test
    fun plant_labels_reactively_update_when_catalog_or_instances_change() =
        runTest(testDispatcher) {
            plantInstanceRepo.insert(
                samplePlantInstance.copy(id = "inst-2", name = null, growingSpaceId = "space-1"),
            )
            val vm = createViewModel()
            advanceUntilIdle()

            assertEquals("Tomato", vm.uiState.value.plantLabels["inst-2"])

            plantRepo.upsertPlantRecord(sampleCatalogPlant("plant-1", "Heritage Tomato"))
            advanceUntilIdle()
            assertEquals("Heritage Tomato", vm.uiState.value.plantLabels["inst-2"])

            plantInstanceRepo.insert(
                samplePlantInstance.copy(id = "inst-3", name = "Sweet 100", growingSpaceId = "space-1"),
            )
            advanceUntilIdle()
            assertEquals("Sweet 100", vm.uiState.value.plantLabels["inst-3"])
        }

    @Test
    fun record_date_resolves_using_active_garden_timezone_across_utc_midnight() =
        runTest(testDispatcher) {
            val eveningUtcMillis = Instant.parse("2026-06-15T22:30:00Z").toEpochMilli()
            val tzClock = FakeClock(eveningUtcMillis)
            val tzGardenRepo =
                FakeGardenRepository().apply {
                    insert(sampleGarden.copy(id = "garden-tz", timezone = "Pacific/Auckland"))
                }
            val vm =
                QuickLogViewModel(
                    observeActiveGarden = ObserveActiveGarden(tzGardenRepo, FakeActiveGardenRepository()),
                    growingSpaceRepository = FakeGrowingSpaceRepository(),
                    plantInstanceRepository = FakePlantInstanceRepository(),
                    plantRepository = FakePlantRepository(),
                    createActivity = CreateActivity(activityRepo, idGen, tzClock),
                    createHarvest = CreateHarvest(harvestRepo, idGen, tzClock),
                    createHarvestLoss = CreateHarvestLoss(harvestLossRepo, idGen, tzClock),
                    createObservation = CreateObservation(observationRepo, idGen, tzClock),
                    archiveActivity = archiveActivity,
                    archiveObservation = archiveObservation,
                    archiveHarvest = archiveHarvest,
                    deleteHarvestLoss = deleteHarvestLoss,
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    clock = tzClock,
                )
            advanceUntilIdle()

            vm.setMode(QuickLogMode.Observe)
            assertEquals(LocalDate.of(2026, 6, 16), vm.uiState.value.recordDate)
        }

    @Test
    fun activity_methods_and_harvest_preservation_save_and_reset_correctly() =
        runTest(testDispatcher) {
            val vm = createViewModel()
            advanceUntilIdle()

            // Watering with method
            vm.setMode(QuickLogMode.Water)
            vm.selectGrowingSpace("space-1")
            vm.setWateringMethod(WateringMethod.DRIP)
            vm.save(onSuccess = {})
            advanceUntilIdle()
            assertEquals(
                ActivityDetail.Watering(WateringMethod.DRIP),
                activityRepo.snapshot().last().detail,
            )
            assertEquals(null, vm.uiState.value.wateringMethod)

            // GeneralActivity PLANTING (verifies detail matches activityType cleanly)
            vm.setMode(QuickLogMode.GeneralActivity(ActivityType.PLANTING))
            vm.selectGrowingSpace("space-1")
            vm.setPlantingMethod(PlantingMethod.DIRECT_SOW)
            vm.save(onSuccess = {})
            advanceUntilIdle()
            assertEquals(
                ActivityDetail.Planting(PlantingMethod.DIRECT_SOW),
                activityRepo.snapshot().last().detail,
            )

            // GeneralActivity SOIL_WORK
            vm.setMode(QuickLogMode.GeneralActivity(ActivityType.SOIL_WORK))
            vm.selectGrowingSpace("space-1")
            vm.setSoilWorkMethod(SoilWorkMethod.MULCHING)
            vm.save(onSuccess = {})
            advanceUntilIdle()
            assertEquals(
                ActivityDetail.SoilWork(SoilWorkMethod.MULCHING),
                activityRepo.snapshot().last().detail,
            )

            // GeneralActivity INTERVENTION
            vm.setMode(QuickLogMode.GeneralActivity(ActivityType.INTERVENTION))
            vm.selectGrowingSpace("space-1")
            vm.setInterventionType(InterventionType.PEST_CONTROL)
            vm.save(onSuccess = {})
            advanceUntilIdle()
            assertEquals(
                ActivityDetail.Intervention(InterventionType.PEST_CONTROL),
                activityRepo.snapshot().last().detail,
            )

            // Harvest with size category and preservation method + mode switch reset
            vm.setMode(QuickLogMode.Harvest)
            vm.selectGrowingSpace("space-1")
            vm.setQuantity("3.0")
            vm.setHarvestSizeCategory(HarvestSizeCategory.REGULAR)
            vm.setHarvestPreservationMethod(PreservationMethod.FERMENTING)
            vm.save(onSuccess = {})
            advanceUntilIdle()
            val savedHarvest = harvestRepo.snapshot().single()
            assertEquals(HarvestSizeCategory.REGULAR, savedHarvest.sizeCategory)
            assertEquals(PreservationMethod.FERMENTING, savedHarvest.preservationMethod)
            assertEquals(null, vm.uiState.value.harvestPreservationMethod)
        }

    private fun sampleCatalogPlant(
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
}
