package com.mytuin.gardenplanner.ui.soil

import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import com.mytuin.gardenplanner.domain.display.DisplayPreferences
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.repository.GardenRepository
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveAreasInGarden
import com.mytuin.gardenplanner.domain.usecases.measurement.CreateMeasurement
import com.mytuin.gardenplanner.domain.usecases.observation.CreateObservation
import com.mytuin.gardenplanner.domain.usecases.soil.CreateSoilRecord
import com.mytuin.gardenplanner.domain.usecases.source.CreateSource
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
import com.mytuin.gardenplanner.ui.theme.MyTuinTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class RecordSoilDialogErrorGuardTest {
    @Test(timeout = 15_000)
    fun dialog_renders_load_error_state_without_crashing() {
        val clock = FakeClock(1_700_000_000_000L)
        val idGen = FakeIdGenerator()
        val failingGardenRepo: GardenRepository =
            object : GardenRepository by FakeGardenRepository() {
                override fun observeGardens(includeArchived: Boolean): Flow<List<Garden>> =
                    flow { throw IllegalStateException("Garden load failed") }
            }
        val vm =
            RecordSoilViewModel(
                observeActiveGarden = ObserveActiveGarden(failingGardenRepo, FakeActiveGardenRepository()),
                growingSpaceRepository = FakeGrowingSpaceRepository(),
                soilRecordRepository = FakeSoilRecordRepository(),
                createMeasurement = CreateMeasurement(FakeMeasurementRepository(), idGen, clock),
                createObservation = CreateObservation(FakeObservationRepository(), idGen, clock),
                createSoilRecord = CreateSoilRecord(FakeSoilRecordRepository(), idGen, clock),
                displayPreferencesRepository =
                    FakeDisplayPreferencesRepository(DisplayPreferences.DEFAULTS.copy(unitSystem = UnitSystem.METRIC)),
                clock = clock,
                transactionRunner = FakeTransactionRunner(),
                observeAreasInGarden = ObserveAreasInGarden(FakeAreaRepository()),
                sourceRepository = FakeSourceRepository(),
                createSource = CreateSource(FakeSourceRepository(), idGen, clock),
            )

        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val composeView =
            ComposeView(activity).apply {
                setContent {
                    MyTuinTheme {
                        RecordSoilDialog(
                            onDismiss = {},
                            viewModel = vm,
                        )
                    }
                }
            }
        activity.setContentView(composeView)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        assertNotNull(vm.uiState.value.loadErrorRes)
        assertTrue(composeView.isAttachedToWindow)
    }
}
