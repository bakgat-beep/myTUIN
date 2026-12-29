package com.mytuin.gardenplanner.ui.plants

import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.files.FileAccess
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.RotationGroup
import com.mytuin.gardenplanner.domain.transfer.ImportConflictChoice
import com.mytuin.gardenplanner.domain.transfer.PlantCsvCodec
import com.mytuin.gardenplanner.domain.transfer.PlantImportFormat
import com.mytuin.gardenplanner.domain.usecases.transfer.ExportPlantKnowledge
import com.mytuin.gardenplanner.domain.usecases.transfer.ImportPlantKnowledge
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.RotationGroupType
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import com.mytuin.gardenplanner.testdoubles.FakePlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantRepository
import com.mytuin.gardenplanner.testdoubles.FakeProblemRepository
import com.mytuin.gardenplanner.testdoubles.FakeRotationGroupRepository
import com.mytuin.gardenplanner.testdoubles.FakeSourceRepository
import com.mytuin.gardenplanner.testdoubles.FakeTransactionRunner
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
class PlantImportExportViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private lateinit var plantRepo: FakePlantRepository
    private lateinit var writeRepo: FakePlantKnowledgeWriteRepository
    private lateinit var rotationGroupRepo: FakeRotationGroupRepository
    private lateinit var sourceRepo: FakeSourceRepository
    private lateinit var problemRepo: FakeProblemRepository
    private lateinit var fileAccess: InMemoryFileAccess
    private lateinit var clock: FakeClock
    private lateinit var viewModel: PlantImportExportViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        plantRepo =
            FakePlantRepository(
                initialPlants = listOf(samplePlant("plant_tomato", "Tomato", DataOrigin.BUILT_IN)),
            )
        writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
        rotationGroupRepo =
            FakeRotationGroupRepository(
                listOf(
                    RotationGroup(
                        id = "rotationgroup_brassicaceae",
                        name = "Brassicas",
                        groupType = RotationGroupType.SYSTEM,
                        status = RecordStatus.ACTIVE,
                        createdAt = 0L,
                        updatedAt = 0L,
                        gardenId = null,
                        description = null,
                    ),
                ),
            )
        sourceRepo = FakeSourceRepository()
        problemRepo = FakeProblemRepository()
        fileAccess = InMemoryFileAccess()
        clock = FakeClock(1_778_371_200_000L) // 2026-05-10T00:00:00Z
        viewModel =
            PlantImportExportViewModel(
                importPlantKnowledge =
                    ImportPlantKnowledge(
                        plantRepository = plantRepo,
                        writeRepository = writeRepo,
                        idGenerator = FakeIdGenerator(),
                        clock = clock,
                        transactionRunner = FakeTransactionRunner(),
                        rotationGroupRepository = rotationGroupRepo,
                        sourceRepository = sourceRepo,
                        problemRepository = problemRepo,
                    ),
                exportPlantKnowledge =
                    ExportPlantKnowledge(
                        plantRepository = plantRepo,
                        writeRepository = writeRepo,
                        sourceRepository = sourceRepo,
                    ),
                rotationGroupRepository = rotationGroupRepo,
                fileAccess = fileAccess,
                clock = clock,
                ioDispatcher = testDispatcher,
            )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun suggestedFileNames_starterTemplates_and_schemaGuide_export() =
        runTest(testDispatcher) {
            assertEquals("mytuin-custom-plants-2026-05-10.json", viewModel.suggestedExportFileName(PlantImportFormat.JSON_PACK))
            assertEquals("mytuin-custom-plants-2026-05-10.csv", viewModel.suggestedExportFileName(PlantImportFormat.CSV_SPREADSHEET))
            assertEquals("mytuin-plant-pack-template.json", viewModel.suggestedTemplateFileName(PlantImportFormat.JSON_PACK))
            assertEquals("mytuin-plants-template.csv", viewModel.suggestedTemplateFileName(PlantImportFormat.CSV_SPREADSHEET))
            assertEquals("mytuin-plant-schema-guide.md", PlantImportExportViewModel.SCHEMA_GUIDE_FILE_NAME)

            viewModel.exportStarterTemplate("content://tpl/plants.csv", PlantImportFormat.CSV_SPREADSHEET)
            advanceUntilIdle()
            assertEquals(
                TransferMessage.Resource(R.string.plant_transfer_status_template_saved),
                viewModel.uiState.value.statusMessage,
            )
            assertEquals(PlantCsvCodec.starterTemplateCsv(), fileAccess.files["content://tpl/plants.csv"])

            viewModel.exportStarterTemplate("content://tpl/plants.json", PlantImportFormat.JSON_PACK)
            advanceUntilIdle()
            assertTrue(fileAccess.files.containsKey("content://tpl/plants.json"))

            viewModel.exportSchemaGuide("content://tpl/guide.md")
            advanceUntilIdle()
            assertEquals(
                TransferMessage.Resource(R.string.plant_transfer_status_guide_saved),
                viewModel.uiState.value.statusMessage,
            )
            assertTrue(fileAccess.files.getValue("content://tpl/guide.md").contains("rotationgroup_brassicaceae"))
        }

    @Test
    fun inspect_confirmImport_and_exportCustomPlants_round_trips_plants() =
        runTest(testDispatcher) {
            fileAccess.files["content://in/template.csv"] = PlantCsvCodec.starterTemplateCsv()
            viewModel.inspectUri("content://in/template.csv")
            advanceUntilIdle()

            val preview = viewModel.uiState.value.preview
            assertNotNull(preview)
            assertTrue(preview!!.isValid)
            assertEquals(PlantImportFormat.CSV_SPREADSHEET, preview.format)
            assertTrue(preview.candidates.isNotEmpty())

            viewModel.confirmImport()
            advanceUntilIdle()
            assertNull(viewModel.uiState.value.preview)
            assertNotNull(viewModel.uiState.value.lastReport)
            val status = viewModel.uiState.value.statusMessage as TransferMessage.Resource
            assertEquals(R.string.plant_transfer_status_processed_format, status.resId)

            val allPlants = plantRepo.observePlants().first()
            assertTrue(allPlants.size > 1)

            viewModel.exportCustomPlants("content://out/custom.json", PlantImportFormat.JSON_PACK)
            advanceUntilIdle()
            val exportStatus = viewModel.uiState.value.statusMessage as TransferMessage.Resource
            assertEquals(R.string.plant_transfer_status_exported_format, exportStatus.resId)
            assertTrue(fileAccess.files.getValue("content://out/custom.json").contains("mytuin_plant_pack"))
        }

    @Test
    fun conflict_choices_can_be_updated_per_candidate_or_bulk_applied() =
        runTest(testDispatcher) {
            val csv =
                """
                canonical_name,family
                Tomato,Solanaceae
                Calendula,Asteraceae
                """.trimIndent()
            fileAccess.files["content://in/conflict.csv"] = csv
            viewModel.inspectUri("content://in/conflict.csv")
            advanceUntilIdle()

            val preview = viewModel.uiState.value.preview!!
            val tomatoCandidate = preview.candidates.first { it.existingPlant != null }
            val calendulaCandidate = preview.candidates.first { it.existingPlant == null }

            viewModel.setAllConflictChoices(ImportConflictChoice.CREATE_COPY)
            assertEquals(ImportConflictChoice.CREATE_COPY, viewModel.uiState.value.conflictChoices[tomatoCandidate.key])

            viewModel.setCandidateChoice(tomatoCandidate.key, ImportConflictChoice.SKIP)
            assertEquals(ImportConflictChoice.SKIP, viewModel.uiState.value.conflictChoices[tomatoCandidate.key])

            viewModel.confirmImport()
            advanceUntilIdle()
            val report = viewModel.uiState.value.lastReport!!
            assertEquals(1, report.skippedPlants)
            assertEquals(1, report.importedPlants)
            assertNotNull(calendulaCandidate)
        }

    @Test
    fun invalid_file_and_io_errors_report_messages_and_can_be_cleared() =
        runTest(testDispatcher) {
            fileAccess.files["content://in/bad.json"] = "{not valid json"
            viewModel.inspectUri("content://in/bad.json")
            advanceUntilIdle()
            val badPreview = viewModel.uiState.value.preview
            if (badPreview != null) {
                assertFalse(badPreview.isValid)
                viewModel.confirmImport()
                assertNull(viewModel.uiState.value.lastReport)
            }
            viewModel.clearPreview()
            assertNull(viewModel.uiState.value.preview)

            fileAccess.failNextRead = true
            viewModel.inspectUri("content://in/missing.csv")
            advanceUntilIdle()
            assertEquals(
                TransferMessage.Resource(com.mytuin.gardenplanner.R.string.plant_transfer_error_read_file),
                viewModel.uiState.value.errorMessage,
            )

            viewModel.clearMessages()
            assertNull(viewModel.uiState.value.errorMessage)
            assertNull(viewModel.uiState.value.statusMessage)

            fileAccess.failNextWrite = true
            viewModel.exportCustomPlants("content://out/fail.csv", PlantImportFormat.CSV_SPREADSHEET)
            advanceUntilIdle()
            assertEquals(
                TransferMessage.Resource(com.mytuin.gardenplanner.R.string.plant_transfer_error_export_failed),
                viewModel.uiState.value.errorMessage,
            )
        }

    @Test
    fun busy_guard_ignores_concurrent_exports_and_inspections() =
        runTest(testDispatcher) {
            val gate = CompletableDeferred<Unit>()
            fileAccess.writeGate = gate

            viewModel.exportStarterTemplate("content://tpl/first.csv", PlantImportFormat.CSV_SPREADSHEET)
            runCurrent()
            assertTrue(viewModel.uiState.value.isBusy)

            viewModel.exportStarterTemplate("content://tpl/second.csv", PlantImportFormat.CSV_SPREADSHEET)
            viewModel.exportCustomPlants("content://out/custom.json", PlantImportFormat.JSON_PACK)
            viewModel.inspectUri("content://tpl/first.csv")

            gate.complete(Unit)
            advanceUntilIdle()

            assertFalse(viewModel.uiState.value.isBusy)
            assertTrue(fileAccess.files.containsKey("content://tpl/first.csv"))
            assertFalse(fileAccess.files.containsKey("content://tpl/second.csv"))
            assertFalse(fileAccess.files.containsKey("content://out/custom.json"))
            assertNull(viewModel.uiState.value.preview)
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
                throw IOException("Simulated read failure")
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
                throw IOException("Simulated write failure")
            }
            files[uri] = content
        }
    }
}
