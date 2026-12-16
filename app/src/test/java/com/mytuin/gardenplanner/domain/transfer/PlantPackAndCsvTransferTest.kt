package com.mytuin.gardenplanner.domain.transfer

import com.mytuin.gardenplanner.domain.database.TransactionRunner
import com.mytuin.gardenplanner.domain.model.plant.Cultivar
import com.mytuin.gardenplanner.domain.model.plant.CultivarTraitOverride
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.plant.PlantAlias
import com.mytuin.gardenplanner.domain.model.plant.PlantNote
import com.mytuin.gardenplanner.domain.model.plant.PlantNumericFact
import com.mytuin.gardenplanner.domain.usecases.transfer.ExportPlantKnowledge
import com.mytuin.gardenplanner.domain.usecases.transfer.ImportPlantKnowledge
import com.mytuin.gardenplanner.domain.usecases.transfer.PlantExportScope
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin
import com.mytuin.gardenplanner.domain.vocabulary.FrostSensitivity
import com.mytuin.gardenplanner.domain.vocabulary.LightRequirement
import com.mytuin.gardenplanner.domain.vocabulary.PlantAliasType
import com.mytuin.gardenplanner.domain.vocabulary.PlantLifecycle
import com.mytuin.gardenplanner.domain.vocabulary.PlantNoteKind
import com.mytuin.gardenplanner.domain.vocabulary.PlantNumericFactKind
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.testdoubles.FakeClock
import com.mytuin.gardenplanner.testdoubles.FakeIdGenerator
import com.mytuin.gardenplanner.testdoubles.FakePlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.testdoubles.FakePlantRepository
import com.mytuin.gardenplanner.testdoubles.FakeProblemRepository
import com.mytuin.gardenplanner.testdoubles.FakeRotationGroupRepository
import com.mytuin.gardenplanner.testdoubles.FakeSourceRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PlantPackAndCsvTransferTest {
    private val txRunner =
        object : TransactionRunner {
            override suspend fun <T> runInTransaction(block: suspend () -> T): T = block()
        }

    @Test
    fun `json plant pack export and import round-trips plants cultivars overrides and notes`() =
        runTest {
            val customPlant =
                Plant(
                    id = "plant_custom_borage",
                    canonicalName = "Borage",
                    scientificName = "Borago officinalis",
                    genus = "Borago",
                    species = "officinalis",
                    family = "Boraginaceae",
                    lifecycle = PlantLifecycle.ANNUAL,
                    description = "Edible star-shaped blue flowers",
                    status = RecordStatus.ACTIVE,
                    createdAt = 1_000L,
                    updatedAt = 1_000L,
                    growthRate = null,
                    supportRequirement = null,
                    lightRequirement = LightRequirement.FULL_SUN,
                    shadeTolerance = null,
                    temperatureClass = null,
                    frostSensitivity = FrostSensitivity.MODERATELY_SENSITIVE,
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
                    dataOrigin = DataOrigin.USER_CREATED,
                )
            val cultivar =
                Cultivar(
                    id = "cult_white_borage",
                    plantId = "plant_custom_borage",
                    name = "Alba",
                    description = "White flowering selection",
                    notes = null,
                    status = RecordStatus.ACTIVE,
                    createdAt = 1_000L,
                    updatedAt = 1_000L,
                    dataOrigin = DataOrigin.USER_CREATED,
                )
            val override = CultivarTraitOverride(cultivarId = "cult_white_borage", daysToMaturityTypical = 52, spacingCm = 35.0)
            val sourcePlantRepo =
                FakePlantRepository(
                    initialPlants = listOf(customPlant),
                    initialCultivars = listOf(cultivar),
                    initialAliases = listOf(PlantAlias("al_1", "plant_custom_borage", "Starflower", PlantAliasType.COMMON_NAME, "en")),
                    initialNumericFacts =
                        listOf(
                            PlantNumericFact(
                                "plant_custom_borage",
                                PlantNumericFactKind.SPACING,
                                30.0,
                                45.0,
                                35.0,
                                QuantityUnit.CENTIMETRE,
                                null,
                            ),
                        ),
                    initialNotes = listOf(PlantNote("plant_custom_borage", PlantNoteKind.OTHER_MAINTENANCE, "Attracts pollinators")),
                )
            val sourceWriteRepo = FakePlantKnowledgeWriteRepository(sourcePlantRepo, initialOverrides = listOf(override))
            val exporter = ExportPlantKnowledge(sourcePlantRepo, sourceWriteRepo, FakeSourceRepository())

            val (_, json) = exporter(PlantExportScope.CUSTOM_ONLY, PlantImportFormat.JSON_PACK).getOrThrow()

            val targetPlantRepo = FakePlantRepository()
            val targetWriteRepo = FakePlantKnowledgeWriteRepository(targetPlantRepo)
            val importer =
                ImportPlantKnowledge(
                    targetPlantRepo,
                    targetWriteRepo,
                    FakeIdGenerator(),
                    FakeClock(5_000L),
                    txRunner,
                    FakeRotationGroupRepository(),
                    FakeSourceRepository(),
                    FakeProblemRepository(),
                )

            val preview = importer.inspect(json, PlantImportFormat.JSON_PACK)
            assertTrue(preview.isValid)
            assertEquals(1, preview.candidates.size)

            val report =
                importer.apply(
                    preview = preview,
                    choices = preview.candidates.associate { it.key to ImportConflictChoice.CREATE_COPY },
                )
            assertEquals(1, report.importedPlants)
            assertEquals(1, report.importedCultivars)
            assertEquals("Borage", targetPlantRepo.getPlant("plant_custom_borage")?.canonicalName)
            assertEquals(52, targetWriteRepo.getCultivarOverride("cult_white_borage")?.daysToMaturityTypical)
            assertEquals(
                listOf("Attracts pollinators"),
                targetPlantRepo.observeNotesForPlant("plant_custom_borage").first().map { it.text },
            )
        }

    @Test
    fun `csv codec exports and parses species with cultivar rows and reports invalid vocabularies`() =
        runTest {
            val plantRepo = FakePlantRepository()
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val importer =
                ImportPlantKnowledge(
                    plantRepo,
                    writeRepo,
                    FakeIdGenerator(),
                    FakeClock(2_000L),
                    txRunner,
                    FakeRotationGroupRepository(),
                    FakeSourceRepository(),
                    FakeProblemRepository(),
                )

            val starterPreview = importer.inspect(PlantCsvCodec.starterTemplateCsv(), PlantImportFormat.CSV_SPREADSHEET)
            assertTrue(starterPreview.isValid)
            assertTrue(starterPreview.candidates.isNotEmpty())
            assertTrue(
                starterPreview.candidates
                    .first()
                    .entry.cultivars
                    .isNotEmpty(),
            )

            importer.apply(
                preview = starterPreview,
                choices = starterPreview.candidates.associate { it.key to ImportConflictChoice.CREATE_COPY },
            )
            val exportedCsv =
                ExportPlantKnowledge(plantRepo, writeRepo, FakeSourceRepository())
                    .invoke(PlantExportScope.ALL_CATALOG, PlantImportFormat.CSV_SPREADSHEET)
                    .getOrThrow()
                    .second
            assertTrue(exportedCsv.contains("canonical_name"))
            assertTrue(exportedCsv.contains("cultivar"))

            val badCsv =
                """
                row_type,canonical_name,light_requirement
                plant,Mystery Herb,nuclear_sunlight
                """.trimIndent()
            val badPreview = importer.inspect(badCsv, PlantImportFormat.CSV_SPREADSHEET)
            assertFalse(badPreview.isValid)
            assertTrue(badPreview.issues.any { it.severity == IssueSeverity.ERROR && it.path.contains("light_requirement") })
        }

    @Test
    fun `merge onto built-in species appends custom cultivars without overwriting species fields and copy creates distinct plant`() =
        runTest {
            val builtInTomato =
                Plant(
                    id = "plant_tomato",
                    canonicalName = "Tomato",
                    scientificName = "Solanum lycopersicum",
                    genus = "Solanum",
                    species = "lycopersicum",
                    family = "Solanaceae",
                    lifecycle = PlantLifecycle.ANNUAL,
                    description = "Core built-in description",
                    status = RecordStatus.ACTIVE,
                    createdAt = 1L,
                    updatedAt = 1L,
                    growthRate = null,
                    supportRequirement = null,
                    lightRequirement = LightRequirement.FULL_SUN,
                    shadeTolerance = null,
                    temperatureClass = null,
                    frostSensitivity = FrostSensitivity.SENSITIVE,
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
                    dataOrigin = DataOrigin.BUILT_IN,
                )
            val plantRepo = FakePlantRepository(initialPlants = listOf(builtInTomato))
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val importer =
                ImportPlantKnowledge(
                    plantRepo,
                    writeRepo,
                    FakeIdGenerator(),
                    FakeClock(9_000L),
                    txRunner,
                    FakeRotationGroupRepository(),
                    FakeSourceRepository(),
                    FakeProblemRepository(),
                )

            val incomingPack =
                PlantPack(
                    entries =
                        listOf(
                            PlantPackEntry(
                                plant = builtInTomato.copy(description = "Mutated description", dataOrigin = DataOrigin.USER_IMPORTED),
                                cultivars =
                                    listOf(
                                        Cultivar(
                                            id = "cult_black_krim",
                                            plantId = "plant_tomato",
                                            name = "Black Krim",
                                            description = "Dark heirloom beefsteak",
                                            notes = null,
                                            status = RecordStatus.ACTIVE,
                                            createdAt = 9_000L,
                                            updatedAt = 9_000L,
                                            dataOrigin = DataOrigin.USER_IMPORTED,
                                        ),
                                    ),
                            ),
                        ),
                )
            val packJson = PlantPackSerializer.serialize(incomingPack)
            val preview = importer.inspect(packJson, PlantImportFormat.JSON_PACK)
            val candidate = preview.candidates.single()
            assertTrue(candidate.isBuiltInTarget)

            // Merge keeps built-in species intact while importing the new cultivar
            val mergeReport = importer.apply(preview, mapOf(candidate.key to ImportConflictChoice.MERGE))
            assertEquals(1, mergeReport.mergedPlants)
            assertEquals(1, mergeReport.importedCultivars)
            assertEquals("Core built-in description", plantRepo.getPlant("plant_tomato")?.description)
            assertEquals(1, plantRepo.getAllCultivars().size)

            // Save as copy creates a separate plant ID and imports another copy
            val copyReport = importer.apply(preview, mapOf(candidate.key to ImportConflictChoice.CREATE_COPY))
            assertEquals(1, copyReport.copiedPlants)
            val allPlants = plantRepo.observePlants().first()
            assertEquals(2, allPlants.size)
            val copiedPlant = allPlants.first { it.id != "plant_tomato" }
            assertNotEquals("plant_tomato", copiedPlant.id)
            assertEquals(DataOrigin.USER_IMPORTED, copiedPlant.dataOrigin)
        }

    @Test
    fun `orphan cultivar trait override is skipped with warning during plant pack import`() =
        runTest {
            val plantRepo = FakePlantRepository()
            val writeRepo = FakePlantKnowledgeWriteRepository(plantRepo)
            val importer =
                ImportPlantKnowledge(
                    plantRepo,
                    writeRepo,
                    FakeIdGenerator(),
                    FakeClock(4_000L),
                    txRunner,
                    FakeRotationGroupRepository(),
                    FakeSourceRepository(),
                    FakeProblemRepository(),
                )
            val pack =
                PlantPack(
                    entries =
                        listOf(
                            PlantPackEntry(
                                plant =
                                    Plant(
                                        id = "plant_orphan_test",
                                        canonicalName = "Kale",
                                        scientificName = null,
                                        genus = null,
                                        species = null,
                                        family = "Brassicaceae",
                                        lifecycle = PlantLifecycle.BIENNIAL,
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
                                        dataOrigin = DataOrigin.USER_IMPORTED,
                                    ),
                                cultivarOverrides = listOf(CultivarTraitOverride("cult_does_not_exist", daysToMaturityTypical = 55)),
                            ),
                        ),
                )
            val preview = importer.inspect(PlantPackSerializer.serialize(pack), PlantImportFormat.JSON_PACK)
            val report = importer.apply(preview, emptyMap())
            assertEquals(1, report.importedPlants)
            assertTrue(report.warnings.any { it.contains("cult_does_not_exist") })
            assertEquals(null, writeRepo.getCultivarOverride("cult_does_not_exist"))
        }

    @Test
    fun `csv codec rejects Infinity in numeric columns`() =
        runTest {
            val badCsv =
                """
                row_type,canonical_name,spacing_cm
                plant,Tomato,Infinity
                """.trimIndent()
            val result = PlantCsvCodec.parse(badCsv)
            assertNull(result.pack)
            assertTrue(result.issues.any { it.severity == IssueSeverity.ERROR && it.path.contains("spacing_cm") })
        }
}
