package com.mytuin.gardenplanner.ui.soil

import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.DisplayPreferences
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.NewSource
import com.mytuin.gardenplanner.domain.model.garden.ObservationStructuredValues
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveAreasInGarden
import com.mytuin.gardenplanner.domain.usecases.measurement.CreateMeasurement
import com.mytuin.gardenplanner.domain.usecases.observation.CreateObservation
import com.mytuin.gardenplanner.domain.usecases.soil.CreateSoilRecord
import com.mytuin.gardenplanner.domain.usecases.source.CreateSource
import com.mytuin.gardenplanner.domain.vocabulary.AreaType
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.SoilDrainage
import com.mytuin.gardenplanner.domain.vocabulary.SoilTexture
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceType
import com.mytuin.gardenplanner.testdoubles.FakeActiveGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeAreaRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeDisplayPreferencesRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import com.mytuin.gardenplanner.testdoubles.FakeMeasurementRepository
import com.mytuin.gardenplanner.testdoubles.FakeObservationRepository
import com.mytuin.gardenplanner.testdoubles.FakeSoilRecordRepository
import com.mytuin.gardenplanner.testdoubles.FakeSourceRepository
import com.mytuin.gardenplanner.testdoubles.FakeTransactionRunner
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
                    transactionRunner = FakeTransactionRunner(),
                    observeAreasInGarden = ObserveAreasInGarden(FakeAreaRepository()),
                    sourceRepository = FakeSourceRepository(),
                    createSource = CreateSource(FakeSourceRepository(), idGen, clock),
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
                    transactionRunner = FakeTransactionRunner(),
                    observeAreasInGarden = ObserveAreasInGarden(FakeAreaRepository()),
                    sourceRepository = FakeSourceRepository(),
                    createSource = CreateSource(FakeSourceRepository(), idGen, clock),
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

    @Test
    fun measurement_validation_rejects_out_of_bounds_percent_and_uses_garden_timezone() =
        runTest(testDispatcher) {
            // 2025-06-15T03:00:00Z is 2025-06-14 20:00 PDT in America/Los_Angeles
            val instantMillis = Instant.parse("2025-06-15T03:00:00Z").toEpochMilli()
            val clock = FakeClock(instantMillis)
            val idGen = FakeIdGenerator()
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden().copy(timezone = "America/Los_Angeles")) }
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
                    transactionRunner = FakeTransactionRunner(),
                    observeAreasInGarden = ObserveAreasInGarden(FakeAreaRepository()),
                    sourceRepository = FakeSourceRepository(),
                    createSource = CreateSource(FakeSourceRepository(), idGen, clock),
                )
            advanceUntilIdle()

            vm.selectTab(SoilEntryTab.MEASUREMENT)
            vm.selectMeasurement(SoilMeasurementOption.MOISTURE)
            vm.setMeasurementValue("125")
            var ok = false
            vm.save(onSuccess = { ok = true })
            advanceUntilIdle()

            assertFalse(ok)
            assertEquals(R.string.measurement_error_invalid_percent, vm.uiState.value.errorMessageRes)

            vm.setMeasurementValue("45")
            vm.save(onSuccess = { ok = true })
            advanceUntilIdle()

            assertTrue(ok)
            val saved = measRepo.snapshot().single()
            assertEquals(45.0, saved.value, 0.01)
            assertEquals(LocalDate.of(2025, 6, 14), saved.measuredAt.date)
        }

    @Test
    fun initialize_with_areaId_saves_measurement_scoped_to_area() =
        runTest(testDispatcher) {
            val clock = FakeClock(1_700_000_000_000L)
            val idGen = FakeIdGenerator()
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val areaRepo =
                FakeAreaRepository().apply {
                    insert(
                        Area(
                            id = "area_1",
                            gardenId = "garden_1",
                            name = "South Zone",
                            areaType = AreaType.ZONE,
                            description = null,
                            geometry = null,
                            status = RecordStatus.ACTIVE,
                            createdAt = 1L,
                            updatedAt = 1L,
                        ),
                    )
                }
            val measRepo = FakeMeasurementRepository()
            val obsRepo = FakeObservationRepository()
            val soilRepo = FakeSoilRecordRepository()

            val vm =
                RecordSoilViewModel(
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    growingSpaceRepository = FakeGrowingSpaceRepository(),
                    soilRecordRepository = soilRepo,
                    createMeasurement = CreateMeasurement(measRepo, idGen, clock),
                    createObservation = CreateObservation(obsRepo, idGen, clock),
                    createSoilRecord = CreateSoilRecord(soilRepo, idGen, clock),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    clock = clock,
                    transactionRunner = FakeTransactionRunner(),
                    observeAreasInGarden = ObserveAreasInGarden(areaRepo),
                    sourceRepository = FakeSourceRepository(),
                    createSource = CreateSource(FakeSourceRepository(), idGen, clock),
                )
            vm.initialize(initialSpaceId = null, initialAreaId = "area_1")
            advanceUntilIdle()

            vm.selectTab(SoilEntryTab.MEASUREMENT)
            vm.selectMeasurement(SoilMeasurementOption.PH)
            vm.setMeasurementValue("6.4")
            var ok = false
            vm.save(onSuccess = { ok = true })
            advanceUntilIdle()

            assertTrue(ok)
            val saved = measRepo.snapshot().single()
            assertEquals("area_1", saved.areaId)
            assertEquals(null, saved.growingSpaceId)
        }

    @Test
    fun selecting_and_creating_source_persists_sourceId_and_resets_after_save() =
        runTest(testDispatcher) {
            val clock = FakeClock(1_700_000_000_000L)
            val idGen = FakeIdGenerator()
            val gardenRepo = FakeGardenRepository().apply { insert(sampleGarden()) }
            val spaceRepo = FakeGrowingSpaceRepository().apply { insert(sampleSpace()) }
            val measRepo = FakeMeasurementRepository()
            val sourceRepo =
                FakeSourceRepository().apply {
                    insert(
                        Source(
                            id = "src_lab",
                            sourceType = SourceType.INSTITUTION,
                            status = SourceStatus.VERIFIED,
                            createdAt = 1_700_000_000_000L,
                            title = "AgriLab Soil Report",
                            authorOrOrganisation = "AgriLab",
                            publicationDate = KnownDate(LocalDate.of(2026, 1, 1)),
                            accessDate = null,
                            url = null,
                            geographicScope = null,
                            hemisphere = null,
                            context = null,
                            notes = null,
                        ),
                    )
                }

            val vm =
                RecordSoilViewModel(
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    growingSpaceRepository = spaceRepo,
                    soilRecordRepository = FakeSoilRecordRepository(),
                    createMeasurement = CreateMeasurement(measRepo, idGen, clock),
                    createObservation = CreateObservation(FakeObservationRepository(), idGen, clock),
                    createSoilRecord = CreateSoilRecord(FakeSoilRecordRepository(), idGen, clock),
                    displayPreferencesRepository = FakeDisplayPreferencesRepository(),
                    clock = clock,
                    transactionRunner = FakeTransactionRunner(),
                    observeAreasInGarden = ObserveAreasInGarden(FakeAreaRepository()),
                    sourceRepository = sourceRepo,
                    createSource = CreateSource(sourceRepo, idGen, clock),
                )
            advanceUntilIdle()

            vm.selectTab(SoilEntryTab.MEASUREMENT)
            vm.selectMeasurement(SoilMeasurementOption.PH)
            vm.setMeasurementValue("6.5")
            vm.selectSource("src_lab")
            assertEquals("src_lab", vm.uiState.value.selectedSourceId)

            var firstSaved = false
            vm.save(onSuccess = { firstSaved = true })
            advanceUntilIdle()
            assertTrue(firstSaved)
            assertEquals("src_lab", measRepo.snapshot().last().sourceId)
            assertNull(vm.uiState.value.selectedSourceId)

            vm.createAndSelectSource(
                NewSource(
                    sourceType = SourceType.USER,
                    title = "Home Strip Kit",
                ),
            )
            advanceUntilIdle()
            val createdSourceId = vm.uiState.value.selectedSourceId
            assertEquals(sourceRepo.snapshot().first { it.title == "Home Strip Kit" }.id, createdSourceId)

            vm.setMeasurementValue("6.8")
            var secondSaved = false
            vm.save(onSuccess = { secondSaved = true })
            advanceUntilIdle()
            assertTrue(secondSaved)
            assertEquals(createdSourceId, measRepo.snapshot().last().sourceId)
            assertNull(vm.uiState.value.selectedSourceId)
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
