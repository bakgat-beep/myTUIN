package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.usecases.garden.CreateGarden
import com.mytuin.gardenplanner.domain.usecases.garden.SetActiveGarden
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.testdoubles.FakeActiveGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeCountryRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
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
class CreateGardenViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repository: FakeGardenRepository
    private lateinit var activeGardenRepository: FakeActiveGardenRepository
    private lateinit var viewModel: CreateGardenViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = FakeGardenRepository()
        activeGardenRepository = FakeActiveGardenRepository()
        val createGarden =
            CreateGarden(
                repository = repository,
                idGenerator = FakeIdGenerator(nextGardenIdValue = "garden_test_0001"),
                clock = FakeClock(nowMillisValue = 1_700_000_000_000L),
            )
        viewModel = CreateGardenViewModel(createGarden, FakeCountryRepository(), SetActiveGarden(activeGardenRepository))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun initial_state_has_empty_fields_and_no_errors() {
        val state = viewModel.uiState.value
        assertEquals("", state.name)
        assertEquals("", state.description)
        assertNull(state.nameError)
        assertNull(state.saveError)
        assertNull(state.savedGardenId)
        assertEquals(false, state.isSaving)
    }

    @Test
    fun init_loads_countries_list() =
        runTest(testDispatcher) {
            advanceUntilIdle()
            assertEquals(3, viewModel.uiState.value.countries.size)
        }

    @Test
    fun onNameChange_updates_name_and_clears_nameError() {
        viewModel.onSave()
        assertEquals(CreateGardenUiState.NameError.BLANK, viewModel.uiState.value.nameError)
        viewModel.onNameChange("Garden")
        assertEquals("Garden", viewModel.uiState.value.name)
        assertNull(viewModel.uiState.value.nameError)
    }

    @Test
    fun onDescriptionChange_updates_description() {
        viewModel.onDescriptionChange("Main plot")
        assertEquals("Main plot", viewModel.uiState.value.description)
    }

    @Test
    fun onCountrySelected_infers_hemisphere_and_timezone_and_resets_mismatched_region() {
        viewModel.onCountrySelected("AU")
        viewModel.onRegionChange("Victoria")
        assertEquals("AU", viewModel.uiState.value.countryCode)
        assertEquals(Hemisphere.SOUTHERN, viewModel.uiState.value.hemisphere)
        assertEquals("Australia/Sydney", viewModel.uiState.value.timezone)

        viewModel.onCountrySelected("GB")
        assertEquals("GB", viewModel.uiState.value.countryCode)
        assertEquals(Hemisphere.NORTHERN, viewModel.uiState.value.hemisphere)
        assertEquals("Europe/London", viewModel.uiState.value.timezone)
        assertEquals("", viewModel.uiState.value.region)
    }

    @Test
    fun onSave_with_blank_name_sets_nameError_and_does_not_call_repository() =
        runTest(testDispatcher) {
            viewModel.onSave()
            advanceUntilIdle()

            assertEquals(CreateGardenUiState.NameError.BLANK, viewModel.uiState.value.nameError)
            assertEquals(0, repository.snapshot().size)
            assertNull(viewModel.uiState.value.savedGardenId)
        }

    @Test
    fun onSave_with_valid_name_saves_and_sets_savedGardenId() =
        runTest(testDispatcher) {
            viewModel.onNameChange("Back Garden")
            viewModel.onCountrySelected("NZ")
            viewModel.onRegionChange("Canterbury")
            viewModel.onLocalityChange("Christchurch")
            viewModel.onSave()
            advanceUntilIdle()

            val saved = repository.snapshot().single()
            assertEquals("garden_test_0001", viewModel.uiState.value.savedGardenId)
            assertEquals("garden_test_0001", activeGardenRepository.activeGardenId.first())
            assertEquals("NZ", saved.countryCode)
            assertEquals("Canterbury", saved.region)
            assertEquals("Christchurch", saved.locality)
            assertEquals("Pacific/Auckland", saved.timezone)
            assertEquals(Hemisphere.SOUTHERN, saved.hemisphere)
            assertEquals(false, viewModel.uiState.value.isSaving)
            assertNull(viewModel.uiState.value.nameError)
            assertNull(viewModel.uiState.value.saveError)
        }

    @Test
    fun onSaveHandled_clears_savedGardenId() =
        runTest(testDispatcher) {
            viewModel.onNameChange("Back Garden")
            viewModel.onSave()
            advanceUntilIdle()
            assertEquals("garden_test_0001", viewModel.uiState.value.savedGardenId)

            viewModel.onSaveHandled()

            assertNull(viewModel.uiState.value.savedGardenId)
        }

    @Test
    fun onUseCurrentLocation_populates_coordinates_metadata_and_persists_on_save() =
        runTest(testDispatcher) {
            viewModel.onNameChange("Home Plot")
            viewModel.onUseCurrentLocation(
                DeviceLocationResult(
                    latitude = -33.9249,
                    longitude = 18.4241,
                    accuracyMetres = 5f,
                    countryCode = "za",
                    region = "Western Cape",
                    locality = "Cape Town",
                ),
            )
            viewModel.onSave()
            advanceUntilIdle()

            val saved = repository.snapshot().single()
            assertEquals(-33.9249, saved.latitude!!, 1e-6)
            assertEquals(18.4241, saved.longitude!!, 1e-6)
            assertEquals("ZA", saved.countryCode)
            assertEquals("Western Cape", saved.region)
            assertEquals("Cape Town", saved.locality)
            assertEquals(Hemisphere.SOUTHERN, saved.hemisphere)
        }

    @Test
    fun onClearCoordinates_removes_captured_coordinates() {
        viewModel.onUseCurrentLocation(DeviceLocationResult(latitude = 52.0907, longitude = 5.1214))
        assertEquals(52.0907, viewModel.uiState.value.latitude!!, 1e-6)
        assertEquals(5.1214, viewModel.uiState.value.longitude!!, 1e-6)

        viewModel.onClearCoordinates()

        assertNull(viewModel.uiState.value.latitude)
        assertNull(viewModel.uiState.value.longitude)
    }

    @Test
    fun deviceLocationMath_formats_coordinates_infers_hemisphere_and_checks_freshness() {
        assertEquals("-33.924900", DeviceLocationMath.formatCoordinate(-33.9249))
        assertEquals("5.121400", DeviceLocationMath.formatCoordinate(5.1214))

        assertEquals(Hemisphere.SOUTHERN, DeviceLocationMath.inferHemisphere(-33.9249))
        assertEquals(Hemisphere.NORTHERN, DeviceLocationMath.inferHemisphere(52.0907))
        assertEquals(Hemisphere.EQUATORIAL, DeviceLocationMath.inferHemisphere(0.1))
        assertEquals(Hemisphere.UNKNOWN, DeviceLocationMath.inferHemisphere(Double.NaN))

        assertEquals(true, DeviceLocationMath.isFresh(locationTimeMs = 1_000L, nowMs = 60_000L, maxAgeMs = 300_000L))
        assertEquals(false, DeviceLocationMath.isFresh(locationTimeMs = 1_000L, nowMs = 500_000L, maxAgeMs = 300_000L))
        assertEquals(false, DeviceLocationMath.isFresh(locationTimeMs = 0L, nowMs = 60_000L, maxAgeMs = 300_000L))
    }

    @Test
    fun deviceLocationMath_isUsableCachedFix_requires_freshness_and_accuracy() {
        val now = 200_000L
        assertEquals(true, DeviceLocationMath.isUsableCachedFix(now - 30_000L, now, 25f))
        assertEquals(true, DeviceLocationMath.isUsableCachedFix(now - 30_000L, now, 50f))
        assertEquals(false, DeviceLocationMath.isUsableCachedFix(now - 30_000L, now, 51f))
        assertEquals(false, DeviceLocationMath.isUsableCachedFix(now - 30_000L, now, null))
        assertEquals(false, DeviceLocationMath.isUsableCachedFix(now - 30_000L, now, Float.NaN))
        assertEquals(false, DeviceLocationMath.isUsableCachedFix(now - 180_000L, now, 10f))
    }

    @Test
    fun deviceLocationMath_isBetterFix_balances_recency_and_accuracy() {
        val base = 500_000L
        // Significantly newer fix wins even if slightly less accurate
        assertEquals(true, DeviceLocationMath.isBetterFix(base + 180_000L, 40f, base, 10f))
        // Significantly older fix loses even if more accurate
        assertEquals(false, DeviceLocationMath.isBetterFix(base - 180_000L, 5f, base, 100f))
        // Within 2 minutes, better accuracy wins
        assertEquals(true, DeviceLocationMath.isBetterFix(base + 30_000L, 10f, base, 30f))
        assertEquals(false, DeviceLocationMath.isBetterFix(base + 30_000L, 40f, base, 15f))
        // Equal accuracy prefers newer
        assertEquals(true, DeviceLocationMath.isBetterFix(base + 10_000L, 15f, base, 15f))
        assertEquals(false, DeviceLocationMath.isBetterFix(base - 10_000L, 15f, base, 15f))
    }

    @Test
    fun deviceLocationMath_matchCuratedRegion_handles_exact_substring_and_fallback() {
        assertEquals("Western Cape", DeviceLocationMath.matchCuratedRegion("ZA", "western cape"))
        assertEquals("Western Cape", DeviceLocationMath.matchCuratedRegion("ZA", "Western Cape Province"))
        assertEquals("Custom District", DeviceLocationMath.matchCuratedRegion("ZA", "  Custom District  "))
        assertNull(DeviceLocationMath.matchCuratedRegion("ZA", "   "))
        assertNull(DeviceLocationMath.matchCuratedRegion("ZA", null))
    }

    @Test
    fun onUseCurrentLocation_updates_timezone_and_clears_stale_region_when_country_changes() {
        viewModel.onCountrySelected("AU")
        viewModel.onRegionChange("Victoria")
        assertEquals("Australia/Sydney", viewModel.uiState.value.timezone)
        assertEquals("Victoria", viewModel.uiState.value.region)

        viewModel.onUseCurrentLocation(
            DeviceLocationResult(
                latitude = 51.5074,
                longitude = -0.1278,
                countryCode = "GB",
                region = null,
            ),
        )

        assertEquals("GB", viewModel.uiState.value.countryCode)
        assertEquals("", viewModel.uiState.value.region)
        assertEquals("Europe/London", viewModel.uiState.value.timezone)
        assertEquals(Hemisphere.NORTHERN, viewModel.uiState.value.hemisphere)
    }
}
