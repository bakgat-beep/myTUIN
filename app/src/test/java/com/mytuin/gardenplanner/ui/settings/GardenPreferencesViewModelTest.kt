package com.mytuin.gardenplanner.ui.settings

import com.mytuin.gardenplanner.domain.display.ThemeMode
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.vocabulary.GardenPlantPreferenceKind
import com.mytuin.gardenplanner.domain.vocabulary.GardenPreferenceKey
import com.mytuin.gardenplanner.domain.vocabulary.GardenPriority
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.testdoubles.FakeActiveGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeDisplayPreferencesRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenPreferenceRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GardenPreferencesViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private lateinit var gardenRepo: FakeGardenRepository
    private lateinit var plantRepo: FakePlantRepository
    private lateinit var prefRepo: FakeGardenPreferenceRepository

    @Before
    fun setUp() =
        runTest(testDispatcher) {
            Dispatchers.setMain(testDispatcher)
            gardenRepo = FakeGardenRepository()
            plantRepo = FakePlantRepository(initialPlants = listOf(samplePlant("plant_basil", "Basil")))
            prefRepo = FakeGardenPreferenceRepository()

            gardenRepo.insert(
                Garden(
                    id = "garden-1",
                    name = "Patio",
                    description = null,
                    countryCode = "NL",
                    region = null,
                    locality = null,
                    latitude = null,
                    longitude = null,
                    timezone = null,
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
            val vm =
                GardenPreferencesViewModel(
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    plantRepository = plantRepo,
                    preferenceRepository = prefRepo,
                    displayPreferencesRepository = displayPrefsRepo,
                )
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
            val vmNoGarden =
                GardenPreferencesViewModel(
                    observeActiveGarden = ObserveActiveGarden(emptyGardenRepo, FakeActiveGardenRepository()),
                    plantRepository = mixedPlantRepo,
                    preferenceRepository = prefRepo,
                    displayPreferencesRepository = displayPrefsRepo,
                )
            advanceUntilIdle()

            assertNull(vmNoGarden.uiState.value.garden)
            vmNoGarden.setThemeMode(ThemeMode.DARK)
            vmNoGarden.setUnitSystem(UnitSystem.IMPERIAL)
            vmNoGarden.setIncludeExperimentalRules(false)
            advanceUntilIdle()

            assertEquals(ThemeMode.DARK, vmNoGarden.uiState.value.themeMode)
            assertEquals(UnitSystem.IMPERIAL, vmNoGarden.uiState.value.unitSystem)
            assertEquals(false, vmNoGarden.uiState.value.includeExperimentalRules)
            assertEquals(ThemeMode.DARK, displayPrefsRepo.preferences.first().themeMode)
            assertEquals(UnitSystem.IMPERIAL, displayPrefsRepo.preferences.first().unitSystem)
            assertEquals(false, displayPrefsRepo.preferences.first().includeExperimentalRules)

            val vmWithGarden =
                GardenPreferencesViewModel(
                    observeActiveGarden = ObserveActiveGarden(gardenRepo, FakeActiveGardenRepository()),
                    plantRepository = mixedPlantRepo,
                    preferenceRepository = prefRepo,
                    displayPreferencesRepository = displayPrefsRepo,
                )
            advanceUntilIdle()

            assertEquals(
                listOf("plant_basil"),
                vmWithGarden.uiState.value.plants
                    .map { it.id },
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
}
