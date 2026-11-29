package com.mytuin.gardenplanner.ui.soil

import com.mytuin.gardenplanner.domain.display.DisplayPreferences
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.ObservationStructuredValues
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.measurement.CreateMeasurement
import com.mytuin.gardenplanner.domain.usecases.observation.CreateObservation
import com.mytuin.gardenplanner.domain.usecases.soil.CreateSoilRecord
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.SoilDrainage
import com.mytuin.gardenplanner.domain.vocabulary.SoilTexture
import com.mytuin.gardenplanner.testdoubles.FakeActiveGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeDisplayPreferencesRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import com.mytuin.gardenplanner.testdoubles.FakeMeasurementRepository
import com.mytuin.gardenplanner.testdoubles.FakeObservationRepository
import com.mytuin.gardenplanner.testdoubles.FakeSoilRecordRepository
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
class RecordSoilViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun imperial_temperature_converts_fahrenheit_to_canonical_celsius_on_save() =
        runTest(testDispatcher) {
            val clock = FakeClock(1_700_000_000_000L)
            val idGen = FakeIdGenerator()
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(sampleSpace()) }
            val measRepo = FakeMeasurementRepository()
            val obsRepo = FakeObservationRepository()
            val soilRepo = FakeSoilRecordRepository()

            val vm =
                RecordSoilViewModel(
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    growingSpaceRepository = spaceRepo,
                    soilRecordRepository = soilRepo,
                    createMeasurement = CreateMeasurement(measRepo, idGen, clock),
                    createObservation = CreateObservation(obsRepo, idGen, clock),
                    createSoilRecord = CreateSoilRecord(soilRepo, idGen, clock),
                    displayPreferencesRepository =
                        FakeDisplayPreferencesRepository(DisplayPreferences.DEFAULTS.copy(unitSystem = UnitSystem.IMPERIAL)),
                    clock = clock,
                )
            advanceUntilIdle()

            vm.selectTab(SoilEntryTab.MEASUREMENT)
            vm.selectMeasurement(SoilMeasurementOption.TEMPERATURE)
            vm.setMeasurementValue("68")

            var ok = false
            vm.save(onSuccess = { ok = true })
            advanceUntilIdle()

            assertTrue(ok)
            val saved = measRepo.snapshot().single()
            assertEquals(QuantityUnit.CELSIUS, saved.unit)
            assertEquals(20.0, saved.value, 0.01)
        }

    @Test
    fun soil_condition_presets_emit_canonical_structuredValues_and_environment_type() =
        runTest(testDispatcher) {
            val clock = FakeClock(1_700_000_000_000L)
            val idGen = FakeIdGenerator()
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(sampleSpace()) }
            val measRepo = FakeMeasurementRepository()
            val obsRepo = FakeObservationRepository()
            val soilRepo = FakeSoilRecordRepository()

            val vm =
                RecordSoilViewModel(
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    growingSpaceRepository = spaceRepo,
                    soilRecordRepository = soilRepo,
                    createMeasurement = CreateMeasurement(measRepo, idGen, clock),
                    createObservation = CreateObservation(obsRepo, idGen, clock),
                    createSoilRecord = CreateSoilRecord(soilRepo, idGen, clock),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    clock = clock,
                )
            advanceUntilIdle()

            vm.selectTab(SoilEntryTab.OBSERVATION)
            vm.togglePreset(SoilConditionPreset.FULL_SUN)
            vm.togglePreset(SoilConditionPreset.CLAY)
            vm.togglePreset(SoilConditionPreset.SLOW_DRAIN)
            vm.togglePreset(SoilConditionPreset.FROST_POCKET)

            var ok = false
            vm.save(onSuccess = { ok = true })
            advanceUntilIdle()

            assertTrue(ok)
            val saved = obsRepo.snapshot().single()
            assertEquals(ObservationType.ENVIRONMENT, saved.observationType)
            val parsed = ObservationStructuredValues.fromJson(saved.structuredValues)
            assertEquals(LightRequirement.FULL_SUN, parsed?.lightCondition)
            assertEquals(SoilTexture.CLAY, parsed?.soilTexture)
            assertEquals(SoilDrainage.SLOW, parsed?.soilDrainage)
            assertEquals(true, parsed?.frostRisk)
        }

    private fun sampleGarden() =
        Garden(
            id = "garden_1",
            name = "Home Garden",
            description = null,
            countryCode = "US",
            region = null,
            locality = null,
            latitude = null,
            longitude = null,
            timezone = null,
            hemisphere = Hemisphere.NORTHERN,
            status = RecordStatus.ACTIVE,
            createdAt = 1L,
            updatedAt = 1L,
        )

    private fun sampleSpace() =
        GrowingSpace(
            id = "space_1",
            gardenId = "garden_1",
            name = "Bed 1",
            spaceType = GrowingSpaceType.RAISED_BED,
            status = RecordStatus.ACTIVE,
            geometry = null,
            lengthMetres = null,
            widthMetres = null,
            heightMetres = null,
            diameterMetres = null,
            areaSquareMetres = null,
            volumeCubicMetres = null,
            description = null,
            areaId = null,
            notes = null,
            createdAt = 1L,
            updatedAt = 1L,
        )
}
