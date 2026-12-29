package com.mytuin.gardenplanner.ui

import com.mytuin.gardenplanner.domain.display.DisplayPreferences
import com.mytuin.gardenplanner.domain.display.ThemeMode
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.testdoubles.FakeDisplayPreferencesRepository
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun preference_flow_failure_falls_back_to_defaults_without_crashing() =
        runTest(dispatcher) {
            val failingRepo: DisplayPreferencesRepository =
                object : DisplayPreferencesRepository by FakeDisplayPreferencesRepository() {
                    override val preferences: Flow<DisplayPreferences> =
                        flow { throw IOException("DataStore read failure") }
                }

            val viewModel = MainViewModel(failingRepo)
            val themeJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.themeMode.collect {} }
            val langJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.languageCode.collect {} }
            advanceUntilIdle()

            assertEquals(ThemeMode.DEFAULT, viewModel.themeMode.value)
            assertNull(viewModel.languageCode.value)

            themeJob.cancel()
            langJob.cancel()
        }
}
