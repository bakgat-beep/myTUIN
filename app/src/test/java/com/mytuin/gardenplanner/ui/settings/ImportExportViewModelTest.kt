package com.mytuin.gardenplanner.ui.settings

import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.files.FileAccess
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.transfer.BackupSection
import com.mytuin.gardenplanner.domain.transfer.ConflictPolicy
import com.mytuin.gardenplanner.domain.transfer.GardenBackupParser
import com.mytuin.gardenplanner.domain.transfer.GardenBackupSerializer
import com.mytuin.gardenplanner.domain.transfer.MissingPlantAction
import com.mytuin.gardenplanner.domain.transfer.MissingPlantResolution
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.garden.SetActiveGarden
import com.mytuin.gardenplanner.domain.usecases.transfer.ExportGardenBackup
import com.mytuin.gardenplanner.domain.usecases.transfer.ImportGardenBackup
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.GrowingSpaceType
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.testdoubles.FakeActiveGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeActivityRepository
import com.mytuin.gardenplanner.testdoubles.FakeAreaRepository
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeExperimentRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenPreferenceRepository
import com.mytuin.gardenplanner.testdoubles.FakeGardenRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceHistoryRepository
import com.mytuin.gardenplanner.testdoubles.FakeGrowingSpaceRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestLossRepository
import com.mytuin.gardenplanner.testdoubles.FakeHarvestRepository
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import com.mytuin.gardenplanner.testdoubles.FakeInboxItemRepository
import com.mytuin.gardenplanner.testdoubles.FakeMeasurementRepository
import com.mytuin.gardenplanner.testdoubles.FakeObservationRepository
import com.mytuin.gardenplanner.testdoubles.FakePlanRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceHistoryRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantInstanceRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantRepository
import com.mytuin.gardenplanner.testdoubles.FakeProblemRepository
import com.mytuin.gardenplanner.testdoubles.FakeRecommendationRepository
import com.mytuin.gardenplanner.testdoubles.FakeRotationGroupRepository
import com.mytuin.gardenplanner.testdoubles.FakeSoilRecordRepository
import com.mytuin.gardenplanner.testdoubles.FakeSourceRepository
import com.mytuin.gardenplanner.testdoubles.FakeSpatialObjectHistoryRepository
import com.mytuin.gardenplanner.testdoubles.FakeSpatialObjectRepository
import com.mytuin.gardenplanner.testdoubles.FakeTransactionRunner
import com.mytuin.gardenplanner.testdoubles.FakeUserDecisionRepository
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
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

@OptIn(ExperimentalCoroutinesApi::class)
class ImportExportViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    private lateinit var gardenRepo: FakeGardenRepository
    private lateinit var activeGardenRepo: FakeActiveGardenRepository
    private lateinit var spaceRepo: FakeGrowingSpaceRepository
    private lateinit var plantRepo: FakePlantRepository
    private lateinit var fileAccess: InMemoryFileAccess
    private lateinit var clock: FakeClock

    @Before
    fun setUp() =
        runTest(testDispatcher) {
            Dispatchers.setMain(testDispatcher)
            gardenRepo = FakeGardenRepository()
            activeGardenRepo = FakeActiveGardenRepository()
            spaceRepo = FakeGrowingSpaceRepository()
            plantRepo =
                FakePlantRepository(
                    initialPlants = listOf(samplePlant("plant_tomato", "Tomato", DataOrigin.BUILT_IN)),
                )
            fileAccess = InMemoryFileAccess()
            clock = FakeClock(1_778_371_200_000L) // 2026-05-10T00:00:00Z
        }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun suggestedFileName_and_complete_vs_selective_export_work() =
        runTest(testDispatcher) {
            seedGardenAndSpace()
            val vm = createViewModel()
            advanceUntilIdle()

            assertEquals("mytuin-sunny-patch-2026-05-10.json", vm.suggestedFileName())
            assertTrue(vm.uiState.value.isCompleteBackup)

            vm.exportToUri("content://backup/complete.json")
            advanceUntilIdle()

            val exportedJson = fileAccess.files["content://backup/complete.json"]
            assertNotNull(exportedJson)
            assertEquals(
                BackupMessage.Resource(R.string.import_export_status_complete_exported, listOf(1, 0)),
                vm.uiState.value.statusMessage,
            )
            assertNull(vm.uiState.value.errorMessage)

            vm.toggleSection(BackupSection.PREFERENCES)
            assertFalse(vm.uiState.value.isCompleteBackup)
            vm.exportToUri("content://backup/selective.json")
            advanceUntilIdle()
            assertEquals(
                BackupMessage.Resource(R.string.import_export_status_selective_exported, listOf(1, 0)),
                vm.uiState.value.statusMessage,
            )

            vm.selectComplete()
            assertTrue(vm.uiState.value.isCompleteBackup)
        }

    @Test
    fun export_validates_missing_garden_and_empty_section_selection() =
        runTest(testDispatcher) {
            val vmNoGarden = createViewModel()
            advanceUntilIdle()

            vmNoGarden.exportToUri("content://backup/fail.json")
            assertEquals(
                BackupMessage.Resource(R.string.import_export_error_no_garden),
                vmNoGarden.uiState.value.errorMessage,
            )

            seedGardenAndSpace()
            val vm = createViewModel()
            advanceUntilIdle()

            BackupSection.entries.forEach { vm.toggleSection(it) }
            vm.exportToUri("content://backup/empty.json")
            assertEquals(
                BackupMessage.Resource(R.string.import_export_error_no_sections),
                vm.uiState.value.errorMessage,
            )
        }

    @Test
    fun inspect_and_confirmImport_imports_backup_with_conflict_policy_and_resolutions() =
        runTest(testDispatcher) {
            seedGardenAndSpace()
            val exporterVm = createViewModel()
            advanceUntilIdle()

            exporterVm.exportToUri("content://backup/export.json")
            advanceUntilIdle()
            val exportedText = fileAccess.files.getValue("content://backup/export.json")

            // Modify exported bundle into a second garden with a missing plant reference to test preview/resolution wiring.
            val parsed = GardenBackupParser.parse(exportedText).bundle!!
            val remappedJson =
                GardenBackupSerializer.serialize(
                    parsed.copy(
                        garden = parsed.garden.copy(id = "garden-2", name = "Backyard Clone"),
                        growingSpaces = parsed.growingSpaces.map { it.copy(id = "space-2", gardenId = "garden-2") },
                    ),
                )
            fileAccess.files["content://backup/import.json"] = remappedJson

            exporterVm.inspectUri("content://backup/import.json")
            advanceUntilIdle()

            val preview = exporterVm.uiState.value.preview
            assertNotNull(preview)
            assertTrue(preview!!.isValid)
            assertEquals("Backyard Clone", preview.gardenName)

            exporterVm.setConflictPolicy(ConflictPolicy.IMPORT_AS_NEW_COPY)
            assertEquals(ConflictPolicy.IMPORT_AS_NEW_COPY, exporterVm.uiState.value.conflictPolicy)

            exporterVm.setMissingPlantResolution(
                "missing_custom",
                MissingPlantResolution(MissingPlantAction.MAP_TO_EXISTING, "plant_tomato"),
            )
            assertEquals(
                MissingPlantAction.MAP_TO_EXISTING,
                exporterVm.uiState.value.missingPlantResolutions["missing_custom"]
                    ?.action,
            )

            exporterVm.confirmImport()
            advanceUntilIdle()

            assertNull(exporterVm.uiState.value.preview)
            assertNotNull(exporterVm.uiState.value.lastResult)
            val status = exporterVm.uiState.value.statusMessage
            assertTrue(status is BackupMessage.Resource && status.resId == R.string.import_export_status_imported)
            assertEquals(2, gardenRepo.observeGardens(includeArchived = true).first().size)
        }

    @Test
    fun inspect_and_export_surface_io_errors_and_clearMessages_resets_state() =
        runTest(testDispatcher) {
            seedGardenAndSpace()
            fileAccess.failNextRead = true
            val vm = createViewModel()
            advanceUntilIdle()

            vm.inspectUri("content://backup/unreadable.json")
            advanceUntilIdle()
            assertEquals(BackupMessage.Resource(R.string.import_export_error_read_failed), vm.uiState.value.errorMessage)

            vm.clearMessages()
            assertNull(vm.uiState.value.errorMessage)
            assertNull(vm.uiState.value.statusMessage)

            fileAccess.failNextWrite = true
            vm.exportToUri("content://backup/unwritable.json")
            advanceUntilIdle()
            assertEquals(BackupMessage.Resource(R.string.import_export_error_export_failed), vm.uiState.value.errorMessage)

            vm.clearPreview()
            assertNull(vm.uiState.value.preview)
        }

    @Test
    fun busy_guard_ignores_concurrent_export_and_inspect_calls() =
        runTest(testDispatcher) {
            seedGardenAndSpace()
            val gate = CompletableDeferred<Unit>()
            fileAccess.writeGate = gate
            val vm = createViewModel()
            advanceUntilIdle()

            vm.exportToUri("content://backup/first.json")
            runCurrent()
            assertTrue(vm.uiState.value.isBusy)

            // Re-entrant calls while busy should be ignored.
            vm.exportToUri("content://backup/second.json")
            vm.inspectUri("content://backup/first.json")

            gate.complete(Unit)
            advanceUntilIdle()

            assertFalse(vm.uiState.value.isBusy)
            assertTrue(fileAccess.files.containsKey("content://backup/first.json"))
            assertFalse(fileAccess.files.containsKey("content://backup/second.json"))
            assertNull(vm.uiState.value.preview)
        }

    private suspend fun seedGardenAndSpace() {
        gardenRepo.insert(
            Garden(
                id = "garden-1",
                name = "Sunny Patch",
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
        spaceRepo.insert(
            GrowingSpace(
                id = "space-1",
                gardenId = "garden-1",
                name = "Bed A",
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

    private fun createViewModel(): ImportExportViewModel {
        val prefRepo = FakeGardenPreferenceRepository()
        val areaRepo = FakeAreaRepository()
        val spaceHistoryRepo = FakeGrowingSpaceHistoryRepository()
        val spatialObjectRepo = FakeSpatialObjectRepository()
        val spatialHistoryRepo = FakeSpatialObjectHistoryRepository()
        val plantInstanceRepo = FakePlantInstanceRepository()
        val plantHistoryRepo = FakePlantInstanceHistoryRepository()
        val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
        val soilRepo = FakeSoilRecordRepository()
        val measurementRepo = FakeMeasurementRepository()
        val observationRepo = FakeObservationRepository()
        val activityRepo = FakeActivityRepository()
        val harvestRepo = FakeHarvestRepository()
        val lossRepo = FakeHarvestLossRepository()
        val problemRepo = FakeProblemRepository()
        val planRepo = FakePlanRepository()
        val recRepo = FakeRecommendationRepository()
        val decisionRepo = FakeUserDecisionRepository()
        val inboxRepo = FakeInboxItemRepository()
        val experimentRepo = FakeExperimentRepository()
        val sourceRepo = FakeSourceRepository()
        val rotationGroupRepo = FakeRotationGroupRepository()

        return ImportExportViewModel(
            observeActiveGarden = ObserveActiveGarden(gardenRepo, activeGardenRepo),
            setActiveGarden = SetActiveGarden(activeGardenRepo),
            exportGardenBackup =
                ExportGardenBackup(
                    gardenRepo,
                    prefRepo,
                    areaRepo,
                    spaceRepo,
                    spaceHistoryRepo,
                    spatialObjectRepo,
                    spatialHistoryRepo,
                    plantInstanceRepo,
                    plantHistoryRepo,
                    plantRepo,
                    writeRepo,
                    soilRepo,
                    measurementRepo,
                    observationRepo,
                    activityRepo,
                    harvestRepo,
                    lossRepo,
                    problemRepo,
                    planRepo,
                    recRepo,
                    decisionRepo,
                    inboxRepo,
                    experimentRepo,
                    sourceRepo,
                    rotationGroupRepo,
                    clock,
                    FakeTransactionRunner(),
                ),
            importGardenBackup =
                ImportGardenBackup(
                    gardenRepo,
                    plantRepo,
                    writeRepo,
                    prefRepo,
                    areaRepo,
                    spaceRepo,
                    spaceHistoryRepo,
                    spatialObjectRepo,
                    spatialHistoryRepo,
                    plantInstanceRepo,
                    plantHistoryRepo,
                    soilRepo,
                    measurementRepo,
                    observationRepo,
                    activityRepo,
                    harvestRepo,
                    lossRepo,
                    problemRepo,
                    planRepo,
                    recRepo,
                    decisionRepo,
                    inboxRepo,
                    experimentRepo,
                    sourceRepo,
                    rotationGroupRepo,
                    FakeIdGenerator(),
                    clock,
                    FakeTransactionRunner(),
                ),
            plantRepository = plantRepo,
            fileAccess = fileAccess,
            clock = clock,
            ioDispatcher = testDispatcher,
        )
    }

    private fun samplePlant(
        id: String,
        name: String,
        origin: DataOrigin,
    ): Plant =
        Plant(
            id = id,
            canonicalName = name,
            scientificName = null,
            genus = null,
            species = null,
            family = "Solanaceae",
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
            containerSuitable = true,
            fertilityRequirement = null,
            toxicity = null,
            dataOrigin = origin,
        )

    private class InMemoryFileAccess : FileAccess {
        val files = linkedMapOf<String, String>()
        var failNextRead = false
        var failNextWrite = false
        var writeGate: CompletableDeferred<Unit>? = null

        override suspend fun readText(uri: String): String {
            if (failNextRead) {
                failNextRead = false
                throw IOException("Simulated read error")
            }
            return files[uri] ?: throw IOException("Missing file: $uri")
        }

        override suspend fun writeText(
            uri: String,
            content: String,
        ) {
            writeGate?.await()
            if (failNextWrite) {
                failNextWrite = false
                throw IOException("Simulated write error")
            }
            files[uri] = content
        }
    }
}
